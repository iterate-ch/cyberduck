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

import ch.cyberduck.core.Acl;
import ch.cyberduck.core.BucketNameValidator;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.InvalidFilenameException;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.text.MessageFormat;
import java.util.EnumSet;
import java.util.Optional;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.CreateBucketConfiguration;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

public class S3DirectoryFeature implements Directory<HeadObjectResponse> {
    private static final Logger log = LogManager.getLogger(S3DirectoryFeature.class);

    private static final String MIMETYPE = "application/x-directory";

    private final S3Session session;
    private final PathContainerService containerService;

    public S3DirectoryFeature(final S3Session session) {
        this.session = session;
        this.containerService = new S3PathContainerService(session.getHost());
    }

    @Override
    public Path mkdir(final Write<HeadObjectResponse> writer, final Path folder, final TransferStatus status) throws BackgroundException {
        if(containerService.isContainer(folder)) {
            final String region = StringUtils.isBlank(status.getRegion()) ?
                    new S3LocationFeature(session, session.getRegionCache()).getDefault(folder).getIdentifier() : status.getRegion();
            log.debug("Create bucket {} in region {}", folder, region);
            if(!HostPreferencesFactory.get(session.getHost()).getBoolean("s3.bucket.virtualhost.disable")) {
                if(!BucketNameValidator.isValidDNSName(folder.getName())) {
                    throw new InteroperabilityException(LocaleFactory.localizedString("Bucket name is not DNS compatible", "S3"));
                }
            }
            try {
                if(StringUtils.isNotBlank(region)) {
                    if(S3Session.isAwsHostname(session.getHost().getHostname())) {
                        // Adjust default region to be used when searching for existing bucket will return 404
                        HostPreferencesFactory.get(session.getHost()).setProperty("s3.location", region);
                    }
                }
                else {
                    log.warn("Missing region for bucket location");
                }
                // Create bucket
                final Path bucket = containerService.getContainer(folder);
                final CreateBucketRequest.Builder request = CreateBucketRequest.builder()
                        .bucket(bucket.getName())
                        // ACLs are disabled with Bucket Owner Enforced and requests setting an ACL other than bucket-owner-full-control are rejected
                        .acl(S3AccessControlListFeature.toBucketCannedAcl(status.getAcl()));
                if(StringUtils.isNotBlank(region) && !S3LocationFeature.DEFAULT_REGION.getIdentifier().equals(region)) {
                    request.createBucketConfiguration(CreateBucketConfiguration.builder().locationConstraint(region).build());
                }
                if(!BucketNameValidator.isValidDNSName(bucket.getName())) {
                    request.bucket(S3BucketNameInterceptor.PLACEHOLDER).overrideConfiguration(configuration -> configuration
                            .putExecutionAttribute(S3BucketNameInterceptor.BUCKET_NAME, bucket.getName()));
                }
                session.getClient().createBucket(request.build());
                if(!Acl.EMPTY.equals(status.getAcl()) && !status.getAcl().isCanned()) {
                    new S3AccessControlListFeature(session).putBucketAcl(bucket, status.getAcl());
                }
                // Reset in status to skip setting ACL in upload filter already applied as canned ACL
                status.setAcl(Acl.EMPTY);
            }
            catch(SdkException e) {
                throw new S3ExceptionMappingService().map("Cannot create folder {0}", e, folder);
            }
            return folder;
        }
        else {
            final EnumSet<Path.Type> type = EnumSet.copyOf(folder.getType());
            type.add(Path.Type.placeholder);
            return new S3TouchFeature(session).touch(writer, folder
                    .withType(type), status
                    // Add placeholder object
                    .setMime(MIMETYPE));
        }
    }


    @Override
    public void preflight(final Path workdir, final Optional<String> filename) throws BackgroundException {
        if(StringUtils.isEmpty(S3EndpointResolver.findBucketInHostname(session.getHost()))) {
            if(workdir.isRoot()) {
                if(filename.isPresent()) {
                    if(!BucketNameValidator.isValidDNSName(filename.get())) {
                        throw new InvalidFilenameException(MessageFormat.format(LocaleFactory.localizedString("Cannot create folder {0}", "Error"), filename));
                    }
                }
            }
        }
    }

}
