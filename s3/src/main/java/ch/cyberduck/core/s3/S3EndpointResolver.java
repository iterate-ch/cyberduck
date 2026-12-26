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

import ch.cyberduck.core.BucketNameValidator;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathNormalizer;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.URIEncoder;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Location;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.preferences.PreferencesReader;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.conn.util.InetAddressUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Collections;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import software.amazon.awssdk.awscore.endpoints.AwsEndpointAttribute;
import software.amazon.awssdk.awscore.endpoints.authscheme.SigV4AuthScheme;
import software.amazon.awssdk.endpoints.Endpoint;
import software.amazon.awssdk.endpoints.EndpointUrl;
import software.amazon.awssdk.services.s3.endpoints.S3EndpointParams;
import software.amazon.awssdk.services.s3.endpoints.S3EndpointProvider;

/**
 * Determine endpoint for requests with support for third party providers, region specific endpoints, transfer
 * acceleration, virtual host style and path style requests and context paths.
 */
public class S3EndpointResolver implements S3EndpointProvider {
    private static final Logger log = LogManager.getLogger(S3EndpointResolver.class);

    private final S3Session session;
    private final Host host;
    private final PreferencesReader preferences;
    private final S3RegionCache regions;

    public S3EndpointResolver(final S3Session session, final S3RegionCache regions) {
        this.session = session;
        this.host = session.getHost();
        this.preferences = HostPreferencesFactory.get(host);
        this.regions = regions;
    }

    @Override
    public CompletableFuture<Endpoint> resolveEndpoint(final S3EndpointParams params) {
        final String hostname = this.resolveHostname(params.bucket(), true);
        return this.toEndpoint(params.bucket(), this.toUrl(params.bucket(), hostname), hostname);
    }

    /**
     * @return Endpoint provider that does not attempt to determine the region of the bucket. For use when querying the
     * location of the bucket.
     */
    public S3EndpointProvider withoutRegionLookup() {
        return params -> {
            final String hostname = this.resolveHostname(params.bucket(), false);
            return this.toEndpoint(params.bucket(), this.toUrl(params.bucket(), hostname), hostname);
        };
    }

    /**
     * @param bucket   Bucket name or null
     * @param url      Endpoint including bucket name
     * @param hostname Service endpoint to determine region for signature
     */
    protected CompletableFuture<Endpoint> toEndpoint(final String bucket, final String url, final String hostname) {
        log.debug("Set URL to {} for bucket {}", url, bucket);
        final String region = this.resolveSigningRegion(bucket, hostname);
        final Endpoint.Builder endpoint = Endpoint.builder()
                .endpointUrl(EndpointUrl.fromString(url))
                .putAttribute(AwsEndpointAttribute.AUTH_SCHEMES, Collections.singletonList(SigV4AuthScheme.builder()
                        .signingName("s3")
                        .signingRegion(region)
                        .disableDoubleEncoding(true).build()));
        final String name = this.isBucketInHostname(bucket) ? findBucketInHostname(host) : bucket;
        if(StringUtils.isNotBlank(name)) {
            endpoint.putHeader(CyberduckSdkHttpClient.HEADER_BUCKET, URIEncoder.encode(name));
        }
        return CompletableFuture.completedFuture(endpoint.build());
    }

    /**
     * @param bucket   Bucket name or null
     * @param hostname Service endpoint with no bucket name
     * @return URL including bucket name either prepended to the hostname or as path component with no trailing delimiter
     */
    protected String toUrl(final String bucket, final String hostname) {
        final String authority;
        if(StringUtils.isBlank(bucket)) {
            authority = hostname;
        }
        else if(this.isBucketInHostname(bucket)) {
            final String name = findBucketInHostname(host);
            // Prepend bucket name when endpoint has been replaced with region specific hostname
            authority = StringUtils.equals(hostname, host.getHostname()) || StringUtils.isBlank(name) ? hostname : String.format("%s.%s", name, hostname);
        }
        else if(this.isVirtualHostStyle(bucket)) {
            authority = String.format("%s.%s", bucket, hostname);
        }
        else {
            // Add bucket name to path
            authority = hostname;
        }
        return String.format("%s://%s:%d%s", host.getProtocol().getScheme(),
                InetAddressUtils.isIPv6Address(authority) ? String.format("[%s]", authority) : authority, host.getPort(), this.toPath(bucket));
    }

    /**
     * @param bucket Bucket name or null
     * @return Context path followed by bucket name when not included in hostname
     */
    protected String toPath(final String bucket) {
        final String context = this.getContext();
        if(StringUtils.isBlank(bucket) || this.isBucketInHostname(bucket) || this.isVirtualHostStyle(bucket)) {
            return context;
        }
        // Add bucket name to path
        return String.format("%s%s%s", context, Path.DELIMITER, URIEncoder.encode(bucket));
    }

    /**
     * Allow for non-standard virtual directory paths on the server-side
     *
     * @return Normalized path with no trailing delimiter or empty string
     */
    public String getContext() {
        final String context = host.getProtocol().getContext();
        if(StringUtils.isNotBlank(context) && !Scheme.isURL(context)) {
            final String normalized = PathNormalizer.normalize(context);
            if(!StringUtils.equals(String.valueOf(Path.DELIMITER), normalized)) {
                return normalized;
            }
        }
        return StringUtils.EMPTY;
    }

    /**
     * @return Service endpoint taking into account transfer acceleration and bucket region
     */
    protected String resolveHostname(final String bucket, final boolean lookup) {
        if(!S3Session.isAwsStandardHostname(host.getHostname())) {
            return host.getHostname();
        }
        // Apply default configuration
        if(StringUtils.isBlank(bucket) || this.isBucketInHostname(bucket)) {
            // Only attempt to use region specific endpoint if virtual host style requests are enabled
            if(StringUtils.isNotBlank(host.getRegion()) && !this.isVirtualHostDisabled()) {
                // Prefer region from previous redirect
                final String region = StringUtils.isBlank(bucket) ? null : regions.get(findBucketInHostname(host));
                log.debug("Apply default region {} to endpoint", host.getRegion());
                return createRegionSpecificEndpoint(host, null == region ? host.getRegion() : region);
            }
            return host.getHostname();
        }
        // Only for AWS set endpoint to region specific
        if(preferences.getBoolean(String.format("s3.transferacceleration.%s.enable", bucket))) {
            // Already set to accelerated endpoint
            log.debug("Use accelerated endpoint {}", S3TransferAccelerationService.S3_ACCELERATE_DUALSTACK_HOSTNAME);
            return S3TransferAccelerationService.S3_ACCELERATE_DUALSTACK_HOSTNAME;
        }
        // Only attempt to determine region specific endpoint if virtual host style requests are enabled
        if(this.isVirtualHostDisabled() || !lookup) {
            return host.getHostname();
        }
        if(regions.contains(bucket)) {
            return createRegionSpecificEndpoint(host, regions.get(bucket));
        }
        try {
            final Location.Name region = new S3LocationFeature(session, regions).getLocation(bucket);
            if(Location.unknown == region) {
                // Missing permission or not supported
                log.warn("Failure determining bucket location for {}", bucket);
                return host.getHostname();
            }
            log.debug("Determined region {} for bucket {}", region, bucket);
            return createRegionSpecificEndpoint(host, region.getIdentifier());
        }
        catch(BackgroundException e) {
            // Ignore failure reading location for bucket
            log.error("Failure {} determining bucket location for {}", e, bucket);
            return createRegionSpecificEndpoint(host, preferences.getProperty("s3.location"));
        }
    }

    /**
     * @param bucket   Bucket name or null
     * @param hostname Service endpoint with no bucket name
     * @return Region for credential scope in signature
     */
    protected String resolveSigningRegion(final String bucket, final String hostname) {
        final String name = null == bucket ? StringUtils.EMPTY : this.isBucketInHostname(bucket) ? StringUtils.defaultString(findBucketInHostname(host)) : bucket;
        String region = regions.get(name);
        if(null == region) {
            region = findRegionInHostname(hostname);
            if(region != null) {
                log.debug("Cache region {} for bucket {}", region, name);
                cacheRegion(host, regions, name, region);
            }
        }
        if(null == region) {
            region = host.getRegion();
            log.debug("Determined region {} from {}", region, host);
        }
        if(null == region) {
            region = preferences.getProperty("s3.location");
            log.debug("Determined region {} from defaults", region);
        }
        return region;
    }

    /**
     * @return True if all requests must have the bucket name included in the path
     */
    public boolean isVirtualHostDisabled() {
        if(InetAddressUtils.isIPv4Address(host.getHostname()) || InetAddressUtils.isIPv6Address(host.getHostname())) {
            log.debug("Disable virtual host style requests for hostname {}", host.getHostname());
            return true;
        }
        return preferences.getBoolean("s3.bucket.virtualhost.disable");
    }

    /**
     * @return True if bucket name is prepended to the hostname in requests
     */
    public boolean isVirtualHostStyle(final String bucket) {
        return !this.isVirtualHostDisabled() && BucketNameValidator.isValidDNSName(bucket);
    }

    /**
     * @return True if bucket name is a placeholder from {@link #toBucketName(Host, Path)} for connections with no
     * container in paths
     */
    private boolean isBucketInHostname(final String bucket) {
        return StringUtils.equals(host.getHostname(), bucket);
    }

    /**
     * @param container Bucket or root
     * @return Name to use as parameter in requests. Must not be empty when connected to a single bucket with the name part of
     * the hostname or resolved in a custom domain.
     */
    public static String toBucketName(final Host host, final Path container) {
        return container.isRoot() ? host.getHostname() : container.getName();
    }

    /**
     * When the bucket name is part of the hostname the region is saved for both the name of the bucket and the empty name
     * used for requests with no container in path.
     *
     * @param bucket Bucket name or empty string
     */
    protected static void cacheRegion(final Host host, final S3RegionCache regions, final String bucket, final String region) {
        regions.put(bucket, region);
        final String container = findBucketInHostname(host);
        if(StringUtils.isNotBlank(container)) {
            if(StringUtils.isBlank(bucket) || StringUtils.equals(container, bucket)) {
                regions.put(container, region);
                regions.put(StringUtils.EMPTY, region);
            }
        }
    }

    public static String createRegionSpecificEndpoint(final Host host, final String region) {
        final PreferencesReader preferences = HostPreferencesFactory.get(host);
        final String endpoint = preferences.getBoolean("s3.endpoint.dualstack.enable")
                ? preferences.getProperty("s3.endpoint.format.ipv6") : preferences.getProperty("s3.endpoint.format.ipv4");
        log.debug("Apply region {} to endpoint {}", region, endpoint);
        return String.format(endpoint, region);
    }

    /**
     * @return Null if no container component in hostname prepended
     */
    public static String findBucketInHostname(final Host host) {
        if(StringUtils.isBlank(host.getProtocol().getDefaultHostname())) {
            log.debug("No default hostname set in {}", host.getProtocol());
            return null;
        }
        final String hostname = StringUtils.lowerCase(host.getHostname());
        final String defaultHostname = StringUtils.lowerCase(host.getProtocol().getDefaultHostname());
        if(hostname.equals(defaultHostname)) {
            return null;
        }
        if(hostname.endsWith(defaultHostname)) {
            log.debug("Find bucket name in {}", hostname);
            return findBucketInHostname(hostname, defaultHostname);
        }
        // Bucket prefixed to region specific endpoint
        return S3Session.findBucketInAwsHostname(hostname);
    }

    /**
     * @return Hostname with bucket name prepended if DNS compatible and virtual host style requests are not disabled
     */
    public static String toHostname(final String bucket, final boolean disabled, final String endpoint) {
        return !disabled && BucketNameValidator.isValidDNSName(bucket) ? String.format("%s.%s", bucket, endpoint) : endpoint;
    }

    /**
     * @return Label prepended to endpoint or hostname
     */
    public static String findBucketInHostname(final String hostname, final String endpoint) {
        return StringUtils.removeEnd(hostname, String.format(".%s", endpoint));
    }

    /**
     * @return Region name in AWS endpoint or null
     */
    protected static String findRegionInHostname(final String hostname) {
        final String host = StringUtils.lowerCase(hostname, Locale.ROOT);
        // Recognise default and legacy endpoints that do not include the region name
        if(StringUtils.endsWithAny(host, "s3.amazonaws.com", "s3-accelerate.amazonaws.com",
                "s3-accelerate.dualstack.amazonaws.com", "s3-external-1.amazonaws.com")) {
            return null;
        }
        if(!StringUtils.endsWith(host, ".amazonaws.com") && !StringUtils.contains(host, ".amazonaws.com.")) {
            // No mapping available
            return null;
        }
        String candidate = null;
        boolean service = false;
        for(String label : StringUtils.split(host, '.')) {
            if(StringUtils.equalsAny(label, "amazonaws", "vpce")) {
                break;
            }
            if("s3".equals(label)) {
                service = true;
            }
            candidate = label;
        }
        if(StringUtils.startsWith(candidate, "s3-")) {
            return StringUtils.removeStart(candidate, "s3-");
        }
        return service ? candidate : null;
    }
}
