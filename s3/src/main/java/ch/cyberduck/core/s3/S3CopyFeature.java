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
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.UnsupportedException;
import ch.cyberduck.core.features.Copy;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.text.MessageFormat;
import java.util.Optional;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.CopyObjectResponse;
import software.amazon.awssdk.services.s3.model.MetadataDirective;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

public class S3CopyFeature implements Copy {
    private static final Logger log = LogManager.getLogger(S3CopyFeature.class);

    private final S3Session session;
    private final PathContainerService containerService;
    private final S3AccessControlListFeature acl;

    public S3CopyFeature(final S3Session session, final S3AccessControlListFeature acl) {
        this.session = session;
        this.acl = acl;
        this.containerService = new S3PathContainerService(session.getHost());
    }

    @Override
    public Path copy(final Path source, final Path target, final TransferStatus status, final ConnectionCallback callback, final StreamListener listener) throws BackgroundException {
        final Path bucket = containerService.getContainer(target);
        PutObjectRequest destination = new S3WriteFeature(session, acl).getDetails(target, status);
        // Canned ACL is already set in request and reset in status
        Acl custom = Acl.EMPTY;
        if(acl.getPermission(bucket).isEditable()) {
            custom = status.getAcl();
            destination = destination.toBuilder().acl(S3AccessControlListFeature.toObjectCannedAcl(custom)).build();
        }
        final CopyResult result = this.copy(source, destination, status, listener);
        if(!Acl.EMPTY.equals(custom) && null == S3AccessControlListFeature.toObjectCannedAcl(custom)) {
            try {
                acl.putObjectAcl(bucket, destination.key(), custom);
            }
            catch(SdkException e) {
                throw new S3ExceptionMappingService().map("Cannot change permissions of {0}", e, target);
            }
        }
        return new Path(target).withAttributes(new DefaultPathAttributes(source.attributes())
                .setVersionId(HostPreferencesFactory.get(session.getHost()).getBoolean("s3.listing.versioning.enable") ? result.versionId : null)
                .setETag(StringUtils.remove(result.etag, '"')));
    }

    /**
     * @param destination Description of object to write
     */
    protected CopyResult copy(final Path source, final PutObjectRequest destination, final TransferStatus status, final StreamListener listener) throws BackgroundException {
        try {
            // Copying object applying the metadata of the original
            final CopyObjectResponse response = session.getClient().copyObject(S3RequestMapper.toCopy(destination, MetadataDirective.COPY)
                    .sourceBucket(toSourceBucketName(session.getHost(), containerService.getContainer(source)))
                    .sourceKey(containerService.getKey(source))
                    .sourceVersionId(source.attributes().getVersionId()).build());
            listener.sent(status.getLength());
            return new CopyResult(response.versionId(), null == response.copyObjectResult() ? null : response.copyObjectResult().eTag());
        }
        catch(SdkException e) {
            throw new S3ExceptionMappingService().map("Cannot copy {0}", e, source);
        }
    }

    /**
     * @return Actual name of bucket also when part of the hostname
     */
    protected static String toSourceBucketName(final Host host, final Path bucket) {
        return bucket.isRoot() ? S3EndpointResolver.findBucketInHostname(host) : bucket.getName();
    }

    @Override
    public void preflight(final Path source, final Optional<Path> target) throws BackgroundException {
        if(containerService.isContainer(source)) {
            throw new UnsupportedException(MessageFormat.format(LocaleFactory.localizedString("Cannot copy {0}", "Error"), source.getName())).withFile(source);
        }
        if(target.isPresent()) {
            if(containerService.isContainer(target.get())) {
                throw new UnsupportedException(MessageFormat.format(LocaleFactory.localizedString("Cannot copy {0}", "Error"), source.getName())).withFile(source);
            }
        }
    }

    protected static final class CopyResult {
        public final String versionId;
        public final String etag;

        public CopyResult(final String versionId, final String length) {
            this.versionId = versionId;
            this.etag = length;
        }
    }
}
