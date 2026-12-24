package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2013 David Kocher. All rights reserved.
 * http://cyberduck.ch/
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
 * Bug fixes, suggestions and comments should be sent to feedback@cyberduck.ch
 */

import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DescriptiveUrl;
import ch.cyberduck.core.DescriptiveUrlBag;
import ch.cyberduck.core.HostWebUrlProvider;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.SimplePathPredicate;
import ch.cyberduck.core.URIEncoder;
import ch.cyberduck.core.UrlProvider;
import ch.cyberduck.core.UserDateFormatterFactory;
import ch.cyberduck.core.cdn.Distribution;
import ch.cyberduck.core.cdn.DistributionUrlProvider;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.shared.DefaultUrlProvider;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.conn.util.InetAddressUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jets3t.service.utils.ServiceUtils;

import java.text.MessageFormat;
import java.util.Calendar;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

public class S3UrlProvider implements UrlProvider {
    private static final Logger log = LogManager.getLogger(S3UrlProvider.class);

    private final S3Session session;
    private final PathContainerService containerService;
    private final Map<Path, Set<Distribution>> distributions;

    public S3UrlProvider(final S3Session session, final Map<Path, Set<Distribution>> distributions) {
        this.session = session;
        this.distributions = distributions;
        this.containerService = new S3PathContainerService(session.getHost());
    }

    @Override
    public DescriptiveUrlBag toUrl(final Path file, final EnumSet<DescriptiveUrl.Type> types) {
        final DescriptiveUrlBag list = new DescriptiveUrlBag();
        if(HostPreferencesFactory.get(session.getHost()).getBoolean("s3.bucket.virtualhost.disable")) {
            list.addAll(new DefaultUrlProvider(session.getHost()).toUrl(file, types));
        }
        else {
            if(types.contains(DescriptiveUrl.Type.http)) {
                list.add(this.toUrl(file, session.getHost().getProtocol().getScheme(), session.getHost().getPort()));
                list.add(this.toUrl(file, Scheme.http, 80));
                if(StringUtils.isNotBlank(session.getHost().getWebURL())) {
                    // Only include when custom domain is configured
                    list.addAll(new HostWebUrlProvider(session.getHost()).toUrl(file, types));
                }
            }
        }
        if(types.contains(DescriptiveUrl.Type.signed)) {
            if(file.isFile()) {
                if(!session.getHost().getCredentials().isAnonymousLogin()) {
                    // X-Amz-Expires must be less than a week (in seconds); that is, the given X-Amz-Expires must be less
                    // than 604800 seconds
                    // In one hour
                    list.add(this.toSignedUrl(file, (int) TimeUnit.HOURS.toSeconds(1)));
                    // Default signed URL expiring in 24 hours.
                    list.add(this.toSignedUrl(file, (int) TimeUnit.SECONDS.toSeconds(
                            HostPreferencesFactory.get(session.getHost()).getInteger("s3.url.expire.seconds"))));
                    // 1 Week
                    list.add(this.toSignedUrl(file, (int) TimeUnit.DAYS.toSeconds(7)));
                    switch(session.getSignatureVersion()) {
                        case AWS2:
                            // 1 Month
                            list.add(this.toSignedUrl(file, (int) TimeUnit.DAYS.toSeconds(30)));
                            // 1 Year
                            list.add(this.toSignedUrl(file, (int) TimeUnit.DAYS.toSeconds(365)));
                            break;
                        case AWS4HMACSHA256:
                            break;
                    }
                }
            }
        }
        if(types.contains(DescriptiveUrl.Type.provider)) {
            // AWS services require specifying an Amazon S3 bucket using S3://bucket
            list.add(new DescriptiveUrl(String.format("s3://%s%s",
                    containerService.getContainer(file).getName(),
                    file.isRoot() ? Path.DELIMITER : containerService.isContainer(file) ? Path.DELIMITER : String.format("/%s", containerService.getKey(file))),
                    DescriptiveUrl.Type.provider,
                    MessageFormat.format(LocaleFactory.localizedString("{0} URL"), "AWS CLI")));
        }
        if(types.contains(DescriptiveUrl.Type.cdn)) {
            // Filter by matching container name
            final Optional<Set<Distribution>> filtered = distributions.entrySet().stream().filter(entry ->
                            new SimplePathPredicate(containerService.getContainer(file)).test(entry.getKey()))
                    .map(Map.Entry::getValue).findFirst();
            if(filtered.isPresent()) {
                // Add CloudFront distributions
                for(Distribution distribution : filtered.get()) {
                    list.addAll(new DistributionUrlProvider(distribution).toUrl(file, types));
                }
            }
        }
        return list;
    }

    /**
     * Properly URI encode and prepend the bucket name.
     *
     * @param scheme Protocol
     * @return URL to be displayed in browser
     */
    protected DescriptiveUrl toUrl(final Path file, final Scheme scheme, final int port) {
        final StringBuilder url = new StringBuilder(scheme.name());
        url.append("://");
        if(file.isRoot()) {
            url.append(session.getHost().getHostname());
            if(port != scheme.getPort()) {
                url.append(":").append(port);
            }
        }
        else {
            final String hostname = this.getHostnameForBucket(containerService.getContainer(file));
            if(!StringUtils.equals(hostname, session.getHost().getHostname())) {
                url.append(hostname);
                if(port != scheme.getPort()) {
                    url.append(":").append(port);
                }
                if(!containerService.isContainer(file)) {
                    url.append(Path.DELIMITER);
                    url.append(URIEncoder.encode(containerService.getKey(file)));
                }
            }
            else {
                url.append(session.getHost().getHostname());
                if(port != scheme.getPort()) {
                    url.append(":").append(port);
                }
                url.append(URIEncoder.encode(file.getAbsolute()));
            }
        }
        return new DescriptiveUrl(url.toString(), DescriptiveUrl.Type.http,
                MessageFormat.format(LocaleFactory.localizedString("{0} URL"), scheme.name().toUpperCase(Locale.ROOT)));
    }

    /**
     * Query string authentication. Query string authentication is useful for giving HTTP or browser access to resources
     * that would normally require authentication. The signature in the query string secures the request.
     *
     * @param seconds Expire in n seconds from now in default timezone
     * @return A signed URL with a limited validity over time.
     */
    protected DescriptiveUrl toSignedUrl(final Path file, final int seconds) {
        // Determine expiry time for URL
        final Calendar expiry = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        expiry.add(Calendar.SECOND, seconds);
        return new PresignedUrl(file, expiry);
    }

    /**
     * Lookup region from cache only to avoid blocking requests when building URLs
     *
     * @return Null when unknown
     */
    private String getRegionForBucket(final Path bucket) {
        if(session.isConnected()) {
            final String bucketname = bucket.isRoot() ? RequestEntityRestStorageService.findBucketInHostname(session.getHost()) : bucket.getName();
            final String region = session.getClient().getRegionEndpointCache().getRegionForBucketName(bucketname);
            if(StringUtils.isNotBlank(region)) {
                return region;
            }
        }
        return session.getHost().getRegion();
    }

    private String getHostnameForBucket(final Path bucket) {
        final String hostname = session.getHost().getHostname();
        if(!ServiceUtils.isBucketNameValidDNSName(bucket.getName())) {
            return hostname;
        }
        if(InetAddressUtils.isIPv4Address(hostname) || InetAddressUtils.isIPv6Address(hostname)) {
            // Virtual host style requests are disabled for IP addresses
            return hostname;
        }
        if(StringUtils.isNotBlank(RequestEntityRestStorageService.findBucketInHostname(session.getHost()))) {
            // Bucket name is already part of hostname
            return hostname;
        }
        // Not applicable to AWS China partition
        if(S3Session.isAwsStandardHostname(hostname)) {
            final String region = this.getRegionForBucket(bucket);
            if(StringUtils.isNotBlank(region)) {
                return String.format("%s.%s", bucket.getName(), RequestEntityRestStorageService.createRegionSpecificEndpoint(session.getHost(), region));
            }
        }
        // Virtual host style matching requests to any endpoint
        return String.format("%s.%s", bucket.getName(), hostname);
    }

    private final class PresignedUrl extends DescriptiveUrl {
        private final Path file;
        private final Calendar expiry;

        public PresignedUrl(final Path file, final Calendar expiry) {
            super(EMPTY);
            this.file = file;
            this.expiry = expiry;
        }

        @Override
        public String getUrl() {
            final Credentials credentials;
            try {
                credentials = session.getAuthentication().get();
            }
            catch(BackgroundException e) {
                log.error("Failure retrieving secret required to sign temporary URL", e);
                return DescriptiveUrl.EMPTY.getUrl();
            }
            final Path bucket = containerService.getContainer(file);
            final String bucketname = bucket.isRoot() ? RequestEntityRestStorageService.findBucketInHostname(session.getHost()) : bucket.getName();
            String region = getRegionForBucket(bucket);
            if(StringUtils.isBlank(region)) {
                // Only for AWS
                switch(session.getSignatureVersion()) {
                    case AWS4HMACSHA256:
                        // Region is required for AWS4-HMAC-SHA256 signature
                        region = S3LocationFeature.DEFAULT_REGION.getIdentifier();
                }
            }
            return new S3PresignedUrlProvider(session).create(
                    credentials,
                    bucketname,
                    region, containerService.getKey(file),
                    "GET", expiry.getTimeInMillis());
        }

        @Override
        public String getHelp() {
            return MessageFormat.format(LocaleFactory.localizedString("Expires {0}", "S3"),
                    UserDateFormatterFactory.get().getMediumFormat(expiry.getTimeInMillis()));
        }

        @Override
        public Type getType() {
            return DescriptiveUrl.Type.signed;
        }

        @Override
        public String getPreview() {
            return MessageFormat.format(LocaleFactory.localizedString("{0} URL"), LocaleFactory.localizedString("Pre-Signed", "S3"));
        }

        @Override
        public boolean equals(final Object o) {
            if(this == o) {
                return true;
            }
            if(o == null || getClass() != o.getClass()) {
                return false;
            }
            if(!super.equals(o)) {
                return false;
            }
            final PresignedUrl that = (PresignedUrl) o;
            return Objects.equals(file, that.file) && Objects.equals(expiry, that.expiry);
        }

        @Override
        public int hashCode() {
            return Objects.hash(super.hashCode(), file, expiry);
        }
    }
}
