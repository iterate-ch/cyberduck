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

import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ExpiredTokenException;
import ch.cyberduck.core.exception.LoginFailureException;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpHeaders;
import org.apache.http.HttpStatus;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.EnumSet;
import java.util.function.Function;

import software.amazon.awssdk.awscore.AwsRequestOverrideConfiguration;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.http.SdkHttpResponse;
import software.amazon.awssdk.services.s3.DelegatingS3Client;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.endpoints.S3EndpointProvider;
import software.amazon.awssdk.services.s3.model.S3Request;

/**
 * Repeat a request once after refreshing temporary credentials, learning the region of a bucket or receiving a redirect.
 * Both credentials and endpoint are determined again prior to signing the request.
 */
public class S3RecoveringClient extends DelegatingS3Client {
    private static final Logger log = LogManager.getLogger(S3RecoveringClient.class);

    private final S3Session session;
    private final Host host;
    private final S3EndpointResolver resolver;
    private final S3RegionCache regions;

    private enum Recovery {
        credentials,
        region,
        redirect
    }

    public S3RecoveringClient(final S3Client delegate, final S3Session session, final S3EndpointResolver resolver, final S3RegionCache regions) {
        super(delegate);
        this.session = session;
        this.host = session.getHost();
        this.resolver = resolver;
        this.regions = regions;
    }

    @Override
    protected <T extends S3Request, R> R invokeOperation(final T request, final Function<T, R> operation) {
        final EnumSet<Recovery> attempted = EnumSet.noneOf(Recovery.class);
        T next = request;
        while(true) {
            try {
                return operation.apply(next);
            }
            catch(AwsServiceException e) {
                final SdkHttpResponse response = null == e.awsErrorDetails() ? null : e.awsErrorDetails().sdkHttpResponse();
                if(null == response) {
                    throw e;
                }
                if(response.firstMatchingHeader(CyberduckSdkHttpClient.HEADER_CONSUMED).isPresent()) {
                    log.debug("Skip recovery from failure {} for request {} with content not repeatable", e, request);
                    this.updateRegion(request, e, response);
                    throw e;
                }
                if(this.updateRegion(request, e, response)) {
                    if(attempted.add(Recovery.region)) {
                        log.warn("Repeat request {} with region {}", request, regions.get(this.toBucketName(request)));
                        continue;
                    }
                }
                else if(this.updateCredentials(e)) {
                    if(attempted.add(Recovery.credentials)) {
                        log.warn("Repeat request {} with refreshed credentials", request);
                        continue;
                    }
                }
                else {
                    final S3EndpointProvider redirect = this.toRedirect(request, e, response);
                    if(null != redirect) {
                        if(attempted.add(Recovery.redirect)) {
                            next = withEndpointProvider(request, redirect);
                            continue;
                        }
                    }
                }
                throw e;
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends S3Request> T withEndpointProvider(final T request, final S3EndpointProvider provider) {
        return (T) request.toBuilder().overrideConfiguration(request.overrideConfiguration()
                .map(AwsRequestOverrideConfiguration::toBuilder).orElseGet(AwsRequestOverrideConfiguration::builder)
                .endpointProvider(provider).build()).build();
    }

    private String toBucketName(final S3Request request) {
        final String bucket = request.getValueForField("Bucket", String.class).orElse(StringUtils.EMPTY);
        if(StringUtils.equals(host.getHostname(), bucket)) {
            return StringUtils.defaultString(S3EndpointResolver.findBucketInHostname(host));
        }
        return bucket;
    }

    /**
     * @return True if region of bucket is different from the region used for the request
     */
    private boolean updateRegion(final S3Request request, final AwsServiceException failure, final SdkHttpResponse response) {
        String region = null;
        switch(failure.statusCode()) {
            case HttpStatus.SC_MOVED_PERMANENTLY:
            case HttpStatus.SC_TEMPORARY_REDIRECT:
                if(resolver.isVirtualHostDisabled() && S3Session.isAwsHostname(host.getHostname())) {
                    log.warn("Virtual host style requests are disabled but received redirect response {}", response);
                    return false;
                }
            case HttpStatus.SC_BAD_REQUEST:
                region = response.firstMatchingHeader(CyberduckSdkHttpClient.HEADER_BUCKET_REGION).orElse(null);
        }
        if(StringUtils.isBlank(region)) {
            return false;
        }
        final String bucket = this.toBucketName(request);
        final String previous = regions.get(bucket);
        if(StringUtils.equals(previous, region)) {
            return false;
        }
        log.warn("Update region for bucket {} from {} to {}", bucket, previous, region);
        S3EndpointResolver.cacheRegion(host, regions, bucket, region);
        return true;
    }

    private boolean updateCredentials(final AwsServiceException failure) {
        switch(failure.statusCode()) {
            case HttpStatus.SC_FORBIDDEN:
            case HttpStatus.SC_BAD_REQUEST:
                final BackgroundException reason = new S3ExceptionMappingService().map(failure);
                if(reason instanceof LoginFailureException) {
                    // 403 Forbidden (InvalidAccessKeyId) The provided token has expired
                    // 400 Bad Request (ExpiredToken) The provided token has expired
                    // 400 Bad Request (InvalidToken) The provided token is malformed or otherwise not valid
                    // 400 Bad Request (TokenRefreshRequired) The provided token must be refreshed.
                    try {
                        final Credentials credentials = session.getAuthentication().get();
                        log.debug("Reconfigure client with credentials {}", credentials);
                        // Skip for static credentials not accepted by server
                        return reason instanceof ExpiredTokenException || StringUtils.isNotBlank(credentials.getTokens().getSessionToken());
                    }
                    catch(BackgroundException e) {
                        log.warn("Failure {} retrieving credentials", e.getMessage());
                    }
                }
        }
        return false;
    }

    /**
     * @return Endpoint from location in response
     */
    private S3EndpointProvider toRedirect(final S3Request request, final AwsServiceException failure, final SdkHttpResponse response) {
        switch(failure.statusCode()) {
            case HttpStatus.SC_MOVED_PERMANENTLY:
            case HttpStatus.SC_MOVED_TEMPORARILY:
            case HttpStatus.SC_TEMPORARY_REDIRECT:
            case 308:
                break;
            default:
                return null;
        }
        final String location = response.firstMatchingHeader(HttpHeaders.LOCATION).orElse(null);
        if(StringUtils.isBlank(location)) {
            return null;
        }
        final URI target;
        try {
            target = new URI(location);
        }
        catch(URISyntaxException e) {
            log.warn("Ignore invalid location {}", location);
            return null;
        }
        if(!target.isAbsolute() || !StringUtils.equalsIgnoreCase(target.getScheme(), host.getProtocol().getScheme().name())) {
            log.warn("Ignore redirect to {}", location);
            return null;
        }
        final String bucket = request.getValueForField("Bucket", String.class).orElse(null);
        // Keep path prefix with context and bucket name
        String prefix = resolver.toPath(bucket);
        if(!StringUtils.equals(target.getRawPath(), prefix) && !StringUtils.startsWith(target.getRawPath(), String.format("%s/", prefix))) {
            prefix = StringUtils.EMPTY;
        }
        final String url = String.format("%s://%s%s", target.getScheme(), target.getRawAuthority(), prefix);
        log.warn("Follow redirect to {} for request {}", url, request);
        return params -> resolver.toEndpoint(bucket, url, target.getHost());
    }
}
