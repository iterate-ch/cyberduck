package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2023 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.preferences.HostPreferencesFactory;

import org.apache.commons.codec.binary.Base64;
import org.apache.commons.codec.digest.HmacAlgorithms;
import org.apache.commons.codec.digest.HmacUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.Header;
import org.apache.http.HttpHeaders;
import org.apache.http.HttpHost;
import org.apache.http.HttpRequest;
import org.apache.http.HttpRequestInterceptor;
import org.apache.http.protocol.HttpContext;
import org.apache.http.protocol.HttpCoreContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

import software.amazon.awssdk.auth.credentials.AwsCredentials;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.http.SdkHttpRequest;
import software.amazon.awssdk.utils.http.SdkHttpUtils;

public class S3AWS2SignatureRequestInterceptor implements HttpRequestInterceptor {
    private static final Logger log = LogManager.getLogger(S3AWS2SignatureRequestInterceptor.class);

    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'", Locale.ROOT).withZone(ZoneOffset.UTC);

    /**
     * Parameters identifying a resource to include in signature
     */
    private static final Set<String> parameters = new HashSet<>(Arrays.asList(
            "acl", "policy", "torrent", "logging", "location", "requestPayment", "versions", "versioning", "versionId",
            "uploads", "uploadId", "partNumber", "website", "notification", "lifecycle", "delete", "restore",
            "response-content-type", "response-content-language", "response-expires", "response-cache-control",
            "response-content-disposition", "response-content-encoding"));

    private final S3Session session;

    public S3AWS2SignatureRequestInterceptor(final S3Session session) {
        this.session = session;
    }

    @Override
    public void process(final HttpRequest request, final HttpContext context) throws IOException {
        final String prefix = session.getRestHeaderPrefix();
        request.setHeader(String.format("%sdate", prefix), TIMESTAMP.format(Instant.now()));
        try {
            final Credentials credentials = session.getAuthentication().get();
            if(credentials.isAnonymousLogin()) {
                log.warn("Skip authentication request {}", request);
                return;
            }
            if(StringUtils.isNotBlank(credentials.getToken())) {
                request.setHeader(String.format("%ssecurity-token", prefix), credentials.getToken());
            }
            final AwsCredentials identity = S3CredentialsProvider.toCredentials(credentials);
            // URI encoded
            final String bucket = (String) context.getAttribute(CyberduckSdkHttpClient.CONTEXT_BUCKET);
            log.debug("Use bucket name {} from context", bucket);
            final URI uri;
            try {
                uri = new URI(request.getRequestLine().getUri());
            }
            catch(URISyntaxException e) {
                throw new IOException(e);
            }
            final HttpHost target = (HttpHost) context.getAttribute(HttpCoreContext.HTTP_TARGET_HOST);
            String path = StringUtils.defaultIfEmpty(uri.getRawPath(), "/");
            // If the request specifies a bucket using the HTTP Host header (virtual hosted-style), append
            // the bucket name preceded by a "/"
            if(StringUtils.isNotBlank(bucket) && null != target && StringUtils.startsWithIgnoreCase(target.getHostName(), String.format("%s.", bucket))) {
                path = String.format("/%s%s", bucket, path);
            }
            final List<String> excludes = HostPreferencesFactory.get(session.getHost()).getList("s3.signature.headers.exclude");
            final Map<String, String> headers = new HashMap<>();
            for(Header header : request.getAllHeaders()) {
                if(excludes.stream().noneMatch(name -> StringUtils.equalsIgnoreCase(name, header.getName()))) {
                    headers.put(StringUtils.lowerCase(StringUtils.trim(header.getName()), Locale.ROOT), StringUtils.trim(header.getValue()));
                }
            }
            // Generate a canonical string representing the operation.
            final String canonical = toCanonicalString(request.getRequestLine().getMethod(), path, uri.getRawQuery(), headers, null, prefix);
            log.debug("Canonical string {}", canonical);
            // Add encoded authorization to connection as HTTP Authorization header.
            request.setHeader(HttpHeaders.AUTHORIZATION, authorize(session.getSignatureIdentifier(), identity.accessKeyId(), identity.secretAccessKey(), canonical));
        }
        catch(BackgroundException e) {
            log.warn("Error {} retrieving credentials", e.toString());
            throw new IOException(e);
        }
    }

    /**
     * Query string authentication
     *
     * @param bucket Bucket name if part of hostname or null
     * @param expiry Expiration date
     * @return Request with signature in query parameters
     */
    public static SdkHttpRequest presign(final SdkHttpRequest request, final AwsCredentials credentials, final String bucket, final Instant expiry) {
        final String expires = String.valueOf(expiry.getEpochSecond());
        final SdkHttpRequest.Builder signed = request.toBuilder()
                .putRawQueryParameter("AWSAccessKeyId", credentials.accessKeyId())
                .putRawQueryParameter("Expires", expires);
        final Map<String, String> headers = new HashMap<>();
        if(credentials instanceof AwsSessionCredentials) {
            final String token = ((AwsSessionCredentials) credentials).sessionToken();
            signed.putRawQueryParameter("x-amz-security-token", token);
            headers.put("x-amz-security-token", token);
        }
        final String path = StringUtils.defaultIfEmpty(request.encodedPath(), "/");
        return signed.putRawQueryParameter("Signature", sign(credentials.secretAccessKey(), toCanonicalString(request.method().name(),
                null == bucket ? path : String.format("/%s%s", bucket, path), null, headers, expires, S3RequestSigner.AMZ_HEADER_PREFIX))).build();
    }

    /**
     * @param path    Encoded path including bucket name
     * @param query   Encoded query string or null
     * @param headers Headers with lowercase name
     * @param expires Expiration date in seconds or null to use date from headers
     * @param prefix  Vendor specific header prefix
     */
    protected static String toCanonicalString(final String method, final String path, final String query,
                                              final Map<String, String> headers, final String expires, final String prefix) {
        final StringBuilder canonical = new StringBuilder(method).append('\n');
        canonical.append(headers.getOrDefault("content-md5", StringUtils.EMPTY)).append('\n');
        canonical.append(headers.getOrDefault("content-type", StringUtils.EMPTY)).append('\n');
        if(null != expires) {
            canonical.append(expires);
        }
        else if(!headers.containsKey(String.format("%sdate", prefix))) {
            canonical.append(headers.getOrDefault("date", StringUtils.EMPTY));
        }
        canonical.append('\n');
        new TreeMap<>(headers).forEach((name, value) -> {
            if(name.startsWith(prefix)) {
                canonical.append(name).append(':').append(value).append('\n');
            }
        });
        canonical.append(path);
        if(StringUtils.isNotBlank(query)) {
            final SortedMap<String, String> resources = new TreeMap<>();
            for(String parameter : StringUtils.split(query, '&')) {
                final String name = SdkHttpUtils.urlDecode(StringUtils.substringBefore(parameter, "="));
                if(parameters.contains(name)) {
                    resources.put(name, SdkHttpUtils.urlDecode(StringUtils.substringAfter(parameter, "=")));
                }
            }
            if(!resources.isEmpty()) {
                canonical.append('?').append(resources.entrySet().stream()
                        .map(entry -> StringUtils.isEmpty(entry.getValue()) ? entry.getKey() : String.format("%s=%s", entry.getKey(), entry.getValue()))
                        .collect(Collectors.joining("&")));
            }
        }
        return canonical.toString();
    }

    /**
     * @return Value for authorization header
     */
    protected static String authorize(final String identifier, final String accessKey, final String secret, final String canonical) {
        return String.format("%s %s:%s", identifier, accessKey, sign(secret, canonical));
    }

    private static String sign(final String secret, final String canonical) {
        return Base64.encodeBase64String(new HmacUtils(HmacAlgorithms.HMAC_SHA_1, secret.getBytes(StandardCharsets.UTF_8)).hmac(canonical.getBytes(StandardCharsets.UTF_8)));
    }
}
