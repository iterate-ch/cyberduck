package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 */

import ch.cyberduck.core.Host;
import ch.cyberduck.core.preferences.HostPreferencesFactory;

import org.apache.commons.codec.binary.Base64;
import org.apache.commons.codec.binary.Hex;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.codec.digest.HmacAlgorithms;
import org.apache.commons.codec.digest.HmacUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpHeaders;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import software.amazon.awssdk.http.ContentStreamProvider;
import software.amazon.awssdk.http.SdkHttpRequest;
import software.amazon.awssdk.http.auth.aws.scheme.AwsV4AuthScheme;
import software.amazon.awssdk.http.auth.aws.signer.AwsV4HttpSigner;
import software.amazon.awssdk.http.auth.spi.signer.AsyncSignRequest;
import software.amazon.awssdk.http.auth.spi.signer.AsyncSignedRequest;
import software.amazon.awssdk.http.auth.spi.signer.SignRequest;
import software.amazon.awssdk.http.auth.spi.signer.SignedRequest;
import software.amazon.awssdk.identity.spi.AwsCredentialsIdentity;
import software.amazon.awssdk.identity.spi.AwsSessionCredentialsIdentity;
import software.amazon.awssdk.identity.spi.IdentityProvider;
import software.amazon.awssdk.identity.spi.IdentityProviders;
import software.amazon.awssdk.utils.http.SdkHttpUtils;

/**
 * Sign requests with <code>AWS4-HMAC-SHA256</code>. As opposed to the default implementation of the SDK
 * <ul>
 * <li>Allows a payload hash calculated prior to the transfer in <code>x-amz-content-sha256</code></li>
 * <li>Never reads the content when the payload is not signed regardless if the connection is secure as uploads are not
 * repeatable</li>
 * <li>Excludes headers from the signature as configured in <code>s3.signature.headers.exclude</code></li>
 * <li>Removes headers not known to third party providers</li>
 * </ul>
 * Requests are not signed for anonymous connections or when using <code>AWS2</code> signatures added in
 * {@link S3AWS2SignatureRequestInterceptor}.
 */
public class S3RequestSigner implements AwsV4HttpSigner, AwsV4AuthScheme {
    private static final Logger log = LogManager.getLogger(S3RequestSigner.class);

    public static final String AMZ_HEADER_PREFIX = "x-amz-";
    public static final String X_AMZ_CONTENT_SHA256 = "x-amz-content-sha256";
    public static final String X_AMZ_DATE = "x-amz-date";
    public static final String X_AMZ_SECURITY_TOKEN = "x-amz-security-token";
    /**
     * Value for header {@code x-amz-content-sha256} to exclude the payload from the request signature. No hash of the
     * file contents must be calculated prior to the transfer.
     */
    public static final String UNSIGNED_PAYLOAD = "UNSIGNED-PAYLOAD";

    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'", Locale.ROOT).withZone(ZoneOffset.UTC);

    /**
     * Added by SDK for telemetry or default checksums not expected by third party providers
     */
    private static final Set<String> unsupported = new HashSet<>(Arrays.asList(
            "amz-sdk-invocation-id", "amz-sdk-request", "x-amz-sdk-checksum-algorithm", "x-amz-te"));

    /**
     * Set or replaced in HTTP client
     */
    private static final Set<String> unsigned = new HashSet<>(Arrays.asList(
            "connection", "content-length", "expect", "transfer-encoding", "user-agent", CyberduckSdkHttpClient.HEADER_BUCKET));

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private final Host host;
    private final S3Protocol.AuthenticationHeaderSignatureVersion version;
    private final String prefix;

    public S3RequestSigner(final Host host, final S3Protocol.AuthenticationHeaderSignatureVersion version) {
        this(host, version, AMZ_HEADER_PREFIX);
    }

    /**
     * @param prefix Vendor specific header prefix
     */
    public S3RequestSigner(final Host host, final S3Protocol.AuthenticationHeaderSignatureVersion version, final String prefix) {
        this.host = host;
        this.version = version;
        this.prefix = prefix;
    }

    @Override
    public String schemeId() {
        return AwsV4AuthScheme.SCHEME_ID;
    }

    @Override
    public IdentityProvider<AwsCredentialsIdentity> identityProvider(final IdentityProviders providers) {
        return providers.identityProvider(AwsCredentialsIdentity.class);
    }

    @Override
    public AwsV4HttpSigner signer() {
        return this;
    }

    @Override
    public CompletableFuture<AsyncSignedRequest> signAsync(final AsyncSignRequest<? extends AwsCredentialsIdentity> request) {
        throw new UnsupportedOperationException();
    }

    @Override
    public SignedRequest sign(final SignRequest<? extends AwsCredentialsIdentity> request) {
        final SdkHttpRequest.Builder message = request.request().toBuilder();
        final ContentStreamProvider payload = request.payload().orElse(null);
        for(String header : unsupported) {
            message.removeHeader(header);
        }
        final boolean precalculated = message.firstMatchingHeader(X_AMZ_CONTENT_SHA256).isPresent();
        if(null != payload && !precalculated && request.hasProperty(CHECKSUM_ALGORITHM)) {
            // Operation requires checksum. Use MD5 for interoperability instead of default CRC32
            if(!message.firstMatchingHeader(HttpHeaders.CONTENT_MD5).isPresent()) {
                message.putHeader(HttpHeaders.CONTENT_MD5, Base64.encodeBase64String(digest(payload, Digest.md5)));
            }
        }
        final AwsCredentialsIdentity credentials = request.identity();
        if(StringUtils.isBlank(credentials.accessKeyId()) || StringUtils.isBlank(credentials.secretAccessKey())) {
            log.warn("Skip authentication for request {}", message);
        }
        else {
            switch(version) {
                case AWS4HMACSHA256:
                    if(!precalculated) {
                        message.putHeader(X_AMZ_CONTENT_SHA256, null == payload ?
                                DigestUtils.sha256Hex(new byte[0]) : Hex.encodeHexString(digest(payload, Digest.sha256)));
                    }
                    if(credentials instanceof AwsSessionCredentialsIdentity) {
                        message.putHeader(X_AMZ_SECURITY_TOKEN, ((AwsSessionCredentialsIdentity) credentials).sessionToken());
                    }
                    final Clock clock = request.requireProperty(SIGNING_CLOCK, Clock.systemUTC());
                    this.authorize(this.rename(message), credentials, clock.instant(),
                            request.requireProperty(REGION_NAME), request.requireProperty(SERVICE_SIGNING_NAME));
                    return SignedRequest.builder().request(message.build()).payload(payload).build();
            }
        }
        // Only applicable to AWS4 signature
        message.removeHeader(X_AMZ_CONTENT_SHA256);
        return SignedRequest.builder().request(this.rename(message).build()).payload(payload).build();
    }

    private enum Digest {
        md5,
        sha256
    }

    private static byte[] digest(final ContentStreamProvider payload, final Digest algorithm) {
        try(InputStream in = payload.newStream()) {
            switch(algorithm) {
                case md5:
                    return DigestUtils.md5(in);
                default:
                    return DigestUtils.sha256(in);
            }
        }
        catch(IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Replace header prefix when configured different from default
     */
    private SdkHttpRequest.Builder rename(final SdkHttpRequest.Builder message) {
        if(AMZ_HEADER_PREFIX.equals(prefix)) {
            return message;
        }
        for(Map.Entry<String, List<String>> header : new ArrayList<>(message.headers().entrySet())) {
            if(StringUtils.startsWithIgnoreCase(header.getKey(), AMZ_HEADER_PREFIX)) {
                message.removeHeader(header.getKey());
                message.putHeader(String.format("%s%s", prefix, header.getKey().substring(AMZ_HEADER_PREFIX.length())), header.getValue());
            }
        }
        return message;
    }

    private void authorize(final SdkHttpRequest.Builder message, final AwsCredentialsIdentity credentials,
                           final Instant date, final String region, final String service) {
        final String timestamp = TIMESTAMP.format(date);
        message.putHeader(String.format("%sdate", prefix), timestamp);
        // Matches header set in HTTP client
        message.putHeader(HttpHeaders.HOST, toHostHeader(message));
        final SortedMap<String, String> headers = this.canonicalHeaders(message);
        final String names = String.join(";", headers.keySet());
        final String canonical = String.join("\n",
                message.method().name(),
                StringUtils.isEmpty(message.encodedPath()) ? "/" : message.encodedPath(),
                canonicalQuery(message.rawQueryParameters()),
                headers.entrySet().stream().map(header -> String.format("%s:%s\n", header.getKey(), header.getValue())).collect(Collectors.joining()),
                names,
                message.firstMatchingHeader(String.format("%scontent-sha256", prefix)).orElse(UNSIGNED_PAYLOAD));
        log.debug("Canonical request {}", canonical);
        final String scope = toScope(timestamp, region, service);
        message.putHeader(HttpHeaders.AUTHORIZATION, String.format("%s Credential=%s/%s, SignedHeaders=%s, Signature=%s",
                version, StringUtils.trim(credentials.accessKeyId()), scope, names, sign(credentials, version.toString(), timestamp, scope, canonical)));
    }

    /**
     * Query string authentication
     *
     * @param validity Expiration limited to 7 days
     * @return Request with signature in query parameters
     */
    public static SdkHttpRequest presign(final SdkHttpRequest request, final AwsCredentialsIdentity credentials, final String region,
                                         final Instant date, final Duration validity) {
        final String timestamp = TIMESTAMP.format(date);
        final String scope = toScope(timestamp, region, "s3");
        final String algorithm = S3Protocol.AuthenticationHeaderSignatureVersion.AWS4HMACSHA256.toString();
        final SdkHttpRequest.Builder message = request.toBuilder()
                .putRawQueryParameter("X-Amz-Algorithm", algorithm)
                .putRawQueryParameter("X-Amz-Date", timestamp)
                .putRawQueryParameter("X-Amz-SignedHeaders", "host")
                .putRawQueryParameter("X-Amz-Expires", String.valueOf(validity.getSeconds()))
                .putRawQueryParameter("X-Amz-Credential", String.format("%s/%s", StringUtils.trim(credentials.accessKeyId()), scope));
        if(credentials instanceof AwsSessionCredentialsIdentity) {
            message.putRawQueryParameter("X-Amz-Security-Token", ((AwsSessionCredentialsIdentity) credentials).sessionToken());
        }
        final String canonical = String.join("\n", message.method().name(),
                StringUtils.defaultIfEmpty(message.encodedPath(), "/"),
                canonicalQuery(message.rawQueryParameters()),
                String.format("host:%s\n", toHostHeader(message)), "host", UNSIGNED_PAYLOAD);
        return message.putRawQueryParameter("X-Amz-Signature", sign(credentials, algorithm, timestamp, scope, canonical)).build();
    }

    private static String toHostHeader(final SdkHttpRequest.Builder message) {
        return null == message.port() || SdkHttpUtils.isUsingStandardPort(message.protocol(), message.port()) ?
                message.host() : String.format("%s:%d", message.host(), message.port());
    }

    private static String toScope(final String timestamp, final String region, final String service) {
        return String.format("%s/%s/%s/aws4_request", StringUtils.substring(timestamp, 0, 8), region, service);
    }

    private static String sign(final AwsCredentialsIdentity credentials, final String algorithm, final String timestamp, final String scope, final String canonical) {
        byte[] key = String.format("AWS4%s", StringUtils.trim(credentials.secretAccessKey())).getBytes(StandardCharsets.UTF_8);
        for(String component : StringUtils.split(scope, '/')) {
            key = hmac(key, component);
        }
        return Hex.encodeHexString(hmac(key, String.join("\n", algorithm, timestamp, scope, DigestUtils.sha256Hex(canonical))));
    }

    private static byte[] hmac(final byte[] key, final String data) {
        return new HmacUtils(HmacAlgorithms.HMAC_SHA_256, key).hmac(data.getBytes(StandardCharsets.UTF_8));
    }

    private SortedMap<String, String> canonicalHeaders(final SdkHttpRequest.Builder message) {
        final Set<String> excludes = HostPreferencesFactory.get(host).getList("s3.signature.headers.exclude").stream()
                .map(name -> StringUtils.lowerCase(name, Locale.ROOT)).collect(Collectors.toSet());
        final SortedMap<String, String> headers = new TreeMap<>();
        message.forEachHeader((name, values) -> {
            final String key = StringUtils.lowerCase(StringUtils.trim(name), Locale.ROOT);
            if(excludes.contains(key) || unsigned.contains(key)) {
                return;
            }
            headers.put(key, values.stream()
                    .map(value -> WHITESPACE.matcher(StringUtils.trimToEmpty(value)).replaceAll(" ")).collect(Collectors.joining(",")));
        });
        return headers;
    }

    private static String canonicalQuery(final Map<String, List<String>> parameters) {
        final List<String> pairs = new ArrayList<>();
        parameters.forEach((name, values) -> {
            final List<String> list = null == values || values.isEmpty() ? Collections.singletonList(null) : values;
            for(String value : list) {
                pairs.add(String.format("%s=%s", SdkHttpUtils.urlEncode(name), null == value ? StringUtils.EMPTY : SdkHttpUtils.urlEncode(value)));
            }
        });
        pairs.sort((left, right) -> {
            final int name = StringUtils.substringBefore(left, "=").compareTo(StringUtils.substringBefore(right, "="));
            return 0 != name ? name : StringUtils.substringAfter(left, "=").compareTo(StringUtils.substringAfter(right, "="));
        });
        return String.join("&", pairs);
    }
}
