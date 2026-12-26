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

import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.features.Home;
import ch.cyberduck.core.features.Logging;
import ch.cyberduck.core.logging.LoggingConfiguration;
import ch.cyberduck.core.preferences.HostPreferencesFactory;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.AccessControlPolicy;
import software.amazon.awssdk.services.s3.model.BucketLoggingStatus;
import software.amazon.awssdk.services.s3.model.GetBucketAclRequest;
import software.amazon.awssdk.services.s3.model.GetBucketAclResponse;
import software.amazon.awssdk.services.s3.model.GetBucketLoggingRequest;
import software.amazon.awssdk.services.s3.model.Grant;
import software.amazon.awssdk.services.s3.model.Grantee;
import software.amazon.awssdk.services.s3.model.LoggingEnabled;
import software.amazon.awssdk.services.s3.model.Permission;
import software.amazon.awssdk.services.s3.model.PutBucketAclRequest;
import software.amazon.awssdk.services.s3.model.PutBucketLoggingRequest;
import software.amazon.awssdk.services.s3.model.Type;

public class S3LoggingFeature implements Logging {
    private static final Logger log = LogManager.getLogger(S3LoggingFeature.class);

    private static final String GROUP_LOG_DELIVERY = "http://acs.amazonaws.com/groups/s3/LogDelivery";

    private final S3Session session;
    private final PathContainerService containerService;

    public S3LoggingFeature(final S3Session session) {
        this.session = session;
        this.containerService = new S3PathContainerService(session.getHost());
    }

    @Override
    public LoggingConfiguration getConfiguration(final Path file) throws BackgroundException {
        final Path bucket = containerService.getContainer(file);
        if(file.getType().contains(Path.Type.upload)) {
            return LoggingConfiguration.empty();
        }
        try {
            final LoggingEnabled status = session.getClient().getBucketLogging(GetBucketLoggingRequest.builder()
                    .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket)).build()).loggingEnabled();
            final LoggingConfiguration configuration = new LoggingConfiguration(null != status,
                    null == status ? null : status.targetBucket());
            if(bucket.isRoot()) {
                configuration.setContainers(Collections.singletonList(
                        new Path(S3EndpointResolver.findBucketInHostname(session.getHost()), EnumSet.of(Path.Type.volume, Path.Type.directory)))
                );
            }
            else {
                try {
                    configuration.setContainers(new S3BucketListService(session).list(Home.root(), new DisabledListProgressListener()).toList());
                }
                catch(AccessDeniedException | InteroperabilityException e) {
                    log.warn("Failure listing buckets. {}", e.getMessage());
                    configuration.setContainers(Collections.singletonList(bucket));
                }
            }
            return configuration;
        }
        catch(SdkException e) {
            try {
                throw new S3ExceptionMappingService().map("Failure to read attributes of {0}", e, file);
            }
            catch(AccessDeniedException | InteroperabilityException l) {
                log.warn("Missing permission to read logging configuration for {} {}", bucket.getName(), e.getMessage());
                return LoggingConfiguration.empty();
            }
        }
    }

    @Override
    public void setConfiguration(final Path file, final LoggingConfiguration configuration) throws BackgroundException {
        // Logging target bucket
        final Path bucket = containerService.getContainer(file);
        try {
            final BucketLoggingStatus.Builder status = BucketLoggingStatus.builder();
            if(configuration.isEnabled()) {
                final String target = StringUtils.isNotBlank(configuration.getLoggingTarget()) ? configuration.getLoggingTarget() :
                        bucket.isRoot() ? S3EndpointResolver.findBucketInHostname(session.getHost()) : bucket.getName();
                try {
                    this.grantLogDelivery(target);
                }
                catch(SdkException e) {
                    // ACLs may be disabled with permission granted in bucket policy instead
                    log.warn("Failure {} updating ACL of target logging bucket {}", e.getMessage(), target);
                }
                status.loggingEnabled(LoggingEnabled.builder()
                        .targetBucket(target)
                        .targetPrefix(HostPreferencesFactory.get(session.getHost()).getProperty("s3.logging.prefix")).build());
            }
            session.getClient().putBucketLogging(PutBucketLoggingRequest.builder()
                    .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                    .bucketLoggingStatus(status.build()).build());
        }
        catch(SdkException e) {
            throw new S3ExceptionMappingService().map("Failure to write attributes of {0}", e, file);
        }
    }

    /**
     * Allow log delivery group to write to target bucket if not already granted
     *
     * @param target Bucket receiving logs
     */
    private void grantLogDelivery(final String target) {
        // Bucket name in hostname
        final String bucket = StringUtils.equals(S3EndpointResolver.findBucketInHostname(session.getHost()), target) ? session.getHost().getHostname() : target;
        final GetBucketAclResponse acl = session.getClient().getBucketAcl(GetBucketAclRequest.builder().bucket(bucket).build());
        final List<Grant> grants = new ArrayList<>(acl.grants());
        for(Permission permission : Arrays.asList(Permission.WRITE, Permission.READ_ACP)) {
            if(acl.grants().stream().filter(grant -> null != grant.grantee() && GROUP_LOG_DELIVERY.equals(grant.grantee().uri()))
                    .noneMatch(grant -> permission == grant.permission())) {
                grants.add(Grant.builder().grantee(Grantee.builder().type(Type.GROUP).uri(GROUP_LOG_DELIVERY).build()).permission(permission).build());
            }
        }
        if(grants.size() == acl.grants().size()) {
            log.debug("Target logging bucket {} has the necessary ACL settings", target);
            return;
        }
        log.warn("Update ACL of target logging bucket {}", target);
        session.getClient().putBucketAcl(PutBucketAclRequest.builder().bucket(bucket)
                .accessControlPolicy(AccessControlPolicy.builder().owner(acl.owner()).grants(grants).build()).build());
    }
}
