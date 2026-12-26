package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2014 David Kocher. All rights reserved.
 * http://cyberduck.io/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * Bug fixes, suggestions and comments should be sent to:
 * feedback@cyberduck.io
 */

import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.Host;

import org.apache.commons.lang3.StringUtils;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;

import software.amazon.awssdk.auth.credentials.AwsCredentials;
import software.amazon.awssdk.http.SdkHttpMethod;
import software.amazon.awssdk.http.SdkHttpRequest;
import software.amazon.awssdk.utils.http.SdkHttpUtils;

import static ch.cyberduck.core.s3.S3CredentialsStrategy.toCredentialsProvider;

public class S3PresignedUrlProvider {

    private final S3Session session;
    private final Host host;

    public S3PresignedUrlProvider(final S3Session session) {
        this.session = session;
        this.host = session.getHost();
    }

    /**
     * Generates a signed URL string that will grant access to an S3 resource (bucket or object) to whoever uses the URL
     * up until the time specified.
     *
     * @param bucketname the name of the bucket to include in the URL, must be a valid bucket name.
     * @param key        the name of the object to include in the URL, if null only the bucket name is used.
     * @param method     HTTP method
     * @param expiry     Milliseconds
     * @return a URL signed in such a way as to grant access to an S3 resource to whoever uses it.
     */
    public String create(final Credentials credentials, final String bucketname, final String region, final String key, final String method, final long expiry) {
        final S3EndpointResolver resolver = new S3EndpointResolver(session, session.getRegionCache());
        final String endpoint;
        if(S3Session.isAwsStandardHostname(host.getHostname())) {
            endpoint = S3EndpointResolver.createRegionSpecificEndpoint(host, region);
        }
        else if(S3Session.isAwsChinaHostname(host.getHostname())) {
            endpoint = String.format("%s.cn", S3EndpointResolver.createRegionSpecificEndpoint(host, region));
        }
        else {
            // Keep FIPS and access point endpoints
            endpoint = host.getHostname();
        }
        final URI uri = URI.create(SdkHttpUtils.appendUri(resolver.toUrl(bucketname, endpoint),
                StringUtils.isEmpty(key) ? StringUtils.EMPTY : SdkHttpUtils.urlEncodeIgnoreSlashes(key)));
        final SdkHttpRequest request = SdkHttpRequest.builder().method(SdkHttpMethod.fromValue(method)).uri(uri).build();
        final AwsCredentials identity = S3CredentialsProvider.toCredentials(credentials);
        if(StringUtils.isBlank(identity.accessKeyId()) || StringUtils.isBlank(identity.secretAccessKey())) {
            return request.getUri().toString();
        }
        final Instant now = Instant.now();
        switch(session.getSignatureVersion()) {
            case AWS2:
                return S3AWS2SignatureRequestInterceptor.presign(request, identity, StringUtils.isBlank(bucketname) || !resolver.isVirtualHostStyle(bucketname) ?
                        null : bucketname, Instant.ofEpochMilli(expiry)).getUri().toString();
            default:
                // Round up for time elapsed since expiry was calculated
                return S3RequestSigner.presign(request, identity, region, now,
                        Duration.ofSeconds((long) Math.ceil(Duration.between(now, Instant.ofEpochMilli(expiry)).toMillis() / 1000d))).getUri().toString();
        }
    }
}
