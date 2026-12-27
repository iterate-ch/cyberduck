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
import ch.cyberduck.core.PathNormalizer;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.preferences.HostPreferences;
import ch.cyberduck.core.preferences.HostPreferencesFactory;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.client.utils.URIBuilder;
import org.apache.http.conn.util.InetAddressUtils;
import org.jets3t.service.utils.ServiceUtils;

import java.util.Date;

import com.amazonaws.HttpMethod;
import com.amazonaws.client.builder.AwsClientBuilder;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.AmazonS3ClientBuilder;

import static ch.cyberduck.core.s3.S3CredentialsStrategy.toCredentialsProvider;

public class S3PresignedUrlProvider {

    private final Host host;
    private final HostPreferences preferences;

    public S3PresignedUrlProvider(final S3Session session) {
        this.host = session.getHost();
        this.preferences = HostPreferencesFactory.get(session.getHost());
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
        // Allow for non-standard virtual directory paths on the server-side. Credential endpoints and "/" are not a path prefix.
        String context = host.getProtocol().getContext();
        if(StringUtils.isNotBlank(context) && !Scheme.isURL(context)) {
            context = PathNormalizer.normalize(context);
            if(StringUtils.equals(context, "/")) {
                context = StringUtils.EMPTY;
            }
        }
        else {
            context = StringUtils.EMPTY;
        }
        // Keep FIPS and access point endpoints
        final boolean regional = S3Session.isAwsStandardHostname(host.getHostname()) || S3Session.isAwsChinaHostname(host.getHostname());
        final String endpoint = regional ?
                RequestEntityRestStorageService.createRegionSpecificEndpoint(host, region) : new URIBuilder()
                        .setScheme(host.getProtocol().getScheme().name())
                        .setHost(host.getHostname())
                        .setPort(host.getPort() == host.getProtocol().getScheme().getPort() ? -1 : host.getPort())
                        .toString();
        final String serviceEndpoint;
        final String signingKey;
        if(!preferences.getBoolean("s3.bucket.virtualhost.disable")
                && ServiceUtils.isBucketNameValidDNSName(bucketname)
                && !InetAddressUtils.isIPv4Address(host.getHostname()) && !InetAddressUtils.isIPv6Address(host.getHostname())) {
            // Virtual-host addressing rewrites the endpoint to bucket.authority and drops any path, so the context has to be part of the key.
            serviceEndpoint = endpoint;
            if(StringUtils.isNotEmpty(context)) {
                final String prefix = StringUtils.removeStart(context, "/");
                signingKey = StringUtils.isEmpty(key) ? prefix : prefix + "/" + key;
            }
            else {
                signingKey = key;
            }
        }
        else {
            // Path-style keeps a custom endpoint path and canonicalizes it with the resource path.
            signingKey = key;
            serviceEndpoint = StringUtils.isEmpty(context) ? endpoint : endpoint + context;
        }
        final AmazonS3 client = AmazonS3ClientBuilder.standard()
                // Dualstack resolution replaces the configured endpoint and would drop a context path.
                .withDualstackEnabled(StringUtils.isEmpty(context)
                        && regional
                        && preferences.getBoolean("s3.endpoint.dualstack.enable"))
                .withPathStyleAccessEnabled(preferences.getBoolean("s3.bucket.virtualhost.disable"))
                .withEndpointConfiguration(new AwsClientBuilder.EndpointConfiguration(serviceEndpoint, region))
                .withCredentials(toCredentialsProvider(credentials)).build();
        return client.generatePresignedUrl(bucketname, signingKey, new Date(expiry), HttpMethod.valueOf(method))
                .toExternalForm();
    }
}
