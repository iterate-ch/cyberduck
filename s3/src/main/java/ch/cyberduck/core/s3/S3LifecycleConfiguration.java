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

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Lifecycle;
import ch.cyberduck.core.lifecycle.LifecycleConfiguration;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.preferences.PreferencesFactory;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.BucketLifecycleConfiguration;
import software.amazon.awssdk.services.s3.model.DeleteBucketLifecycleRequest;
import software.amazon.awssdk.services.s3.model.ExpirationStatus;
import software.amazon.awssdk.services.s3.model.GetBucketLifecycleConfigurationRequest;
import software.amazon.awssdk.services.s3.model.GetBucketLifecycleConfigurationResponse;
import software.amazon.awssdk.services.s3.model.LifecycleExpiration;
import software.amazon.awssdk.services.s3.model.LifecycleRule;
import software.amazon.awssdk.services.s3.model.PutBucketLifecycleConfigurationRequest;
import software.amazon.awssdk.services.s3.model.Transition;

public class S3LifecycleConfiguration implements Lifecycle {
    private static final Logger log = LogManager.getLogger(S3LifecycleConfiguration.class);

    private final S3Session session;
    private final PathContainerService containerService;

    public S3LifecycleConfiguration(final S3Session session) {
        this.session = session;
        this.containerService = new S3PathContainerService(session.getHost());
    }

    @Override
    public void setConfiguration(final Path file, final LifecycleConfiguration configuration) throws BackgroundException {
        final Path bucket = containerService.getContainer(file);
        try {
            if(configuration.getTransition() != null || configuration.getExpiration() != null) {
                // Unique identifier for the rule. The value cannot be longer than 255 characters. When you specify an empty prefix, the rule applies to all objects in the bucket
                final LifecycleRule.Builder rule = LifecycleRule.builder()
                        .id(String.format("%s-%s", PreferencesFactory.get().getProperty("application.name"), new AlphanumericRandomStringService().random()))
                        .prefix(StringUtils.EMPTY)
                        .status(ExpirationStatus.ENABLED);
                if(configuration.getTransition() != null) {
                    rule.transitions(Transition.builder()
                            .days(configuration.getTransition())
                            .storageClass(HostPreferencesFactory.get(session.getHost()).getProperty("s3.lifecycle.transition.class")).build());
                }
                if(configuration.getExpiration() != null) {
                    rule.expiration(LifecycleExpiration.builder().days(configuration.getExpiration()).build());
                }
                session.getClient().putBucketLifecycleConfiguration(PutBucketLifecycleConfigurationRequest.builder()
                        .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                        .lifecycleConfiguration(BucketLifecycleConfiguration.builder().rules(rule.build()).build()).build());
            }
            else {
                session.getClient().deleteBucketLifecycle(DeleteBucketLifecycleRequest.builder()
                        .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket)).build());
            }
        }
        catch(SdkException e) {
            throw new S3ExceptionMappingService().map("Failure to write attributes of {0}", e, bucket);
        }
    }


    @Override
    public LifecycleConfiguration getConfiguration(final Path file) throws BackgroundException {
        final Path bucket = containerService.getContainer(file);
        if(file.getType().contains(Path.Type.upload)) {
            return LifecycleConfiguration.empty();
        }
        try {
            final GetBucketLifecycleConfigurationResponse status = session.getClient().getBucketLifecycleConfiguration(GetBucketLifecycleConfigurationRequest.builder()
                    .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket)).build());
            Integer transition = null;
            Integer expiration = null;
            for(LifecycleRule rule : status.rules()) {
                if(StringUtils.isBlank(rule.prefix()) && (null == rule.filter() || StringUtils.isBlank(rule.filter().prefix()))) {
                    for(Transition t : rule.transitions()) {
                        transition = t.days();
                    }
                    if(rule.expiration() != null) {
                        expiration = rule.expiration().days();
                    }
                }
            }
            return new LifecycleConfiguration(transition, expiration);
        }
        catch(SdkException e) {
            try {
                throw new S3ExceptionMappingService().map("Failure to read attributes of {0}", e, bucket);
            }
            catch(NotfoundException n) {
                log.debug("No lifecycle configuration for {}", bucket);
                return LifecycleConfiguration.empty();
            }
            catch(AccessDeniedException | InteroperabilityException l) {
                log.warn("Missing permission to read lifecycle configuration for {} {}", bucket, e.getMessage());
                return LifecycleConfiguration.empty();
            }
        }
    }
}
