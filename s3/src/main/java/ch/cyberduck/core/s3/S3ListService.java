package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2018 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.ListService;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.PathNormalizer;
import ch.cyberduck.core.VersioningConfiguration;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.features.Versioning;
import ch.cyberduck.core.preferences.HostPreferencesFactory;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.EnumSet;

import software.amazon.awssdk.services.s3.model.MultipartUpload;

public class S3ListService implements ListService {
    private static final Logger log = LogManager.getLogger(S3ListService.class);

    private final S3Session session;
    private final S3AccessControlListFeature acl;

    public S3ListService(final S3Session session, final S3AccessControlListFeature acl) {
        this.session = session;
        this.acl = acl;
    }

    @Override
    public AttributedList<Path> list(final Path directory, final ListProgressListener listener) throws BackgroundException {
        if(directory.isRoot()) {
            final String bucket = S3EndpointResolver.findBucketInHostname(session.getHost());
            if(StringUtils.isEmpty(bucket)) {
                log.debug("No bucket name in host {}", session.getHost().getHostname());
                // List all buckets
                try {
                    return new S3BucketListService(session).list(directory, listener);
                }
                catch(InteroperabilityException e) {
                    // Bucket set in hostname that leads to parser failure for XML reply
                    log.warn("Failure {} listing buckets", e.toString());
                    try {
                        return this.listObjects(directory, listener);
                    }
                    catch(BackgroundException ignored) {
                        log.warn("Ignore failure {} listing objects", ignored.toString());
                        // Throw original failure
                        throw e;
                    }
                }
            }
            // If bucket is specified in hostname, try to connect to this particular bucket only.
        }
        return this.listObjects(directory, listener);
    }

    private AttributedList<Path> listObjects(final Path directory, final ListProgressListener listener) throws BackgroundException {
        AttributedList<Path> objects;
        final VersioningConfiguration versioning = HostPreferencesFactory.get(session.getHost()).getBoolean("s3.listing.versioning.enable")
                && null != session.getFeature(Versioning.class) ? session.getFeature(Versioning.class)
                .getConfiguration(directory) : VersioningConfiguration.empty();
        if(versioning.isEnabled()) {
            try {
                objects = new S3VersionedObjectListService(session, acl).list(directory, listener);
            }
            catch(AccessDeniedException | InteroperabilityException e) {
                log.warn("Ignore failure {} listing versioned objects", e.toString());
                objects = new S3ObjectListService(session, acl).list(directory, listener);
            }
        }
        else {
            objects = new S3ObjectListService(session, acl).list(directory, listener);
        }
        if(HostPreferencesFactory.get(session.getHost()).getBoolean("s3.upload.multipart.lookup")) {
            final int size = objects.size();
            try {
                for(MultipartUpload upload : new S3DefaultMultipartService(session).find(directory)) {
                    final PathAttributes attributes = new DefaultPathAttributes();
                    attributes.setHidden(true);
                    attributes.setVersionId(upload.uploadId());
                    if(null != upload.initiated()) {
                        attributes.setModificationDate(upload.initiated().toEpochMilli());
                    }
                    objects.add(new Path(directory, PathNormalizer.name(upload.key()), EnumSet.of(Path.Type.file, Path.Type.upload), attributes));
                }
            }
            catch(AccessDeniedException | InteroperabilityException e) {
                log.warn("Ignore failure {} listing incomplete multipart uploads", e.toString());
            }
            if(objects.size() > size) {
                // Notify listener with uploads appended to listing such as for decrypting in vault
                listener.chunk(directory, objects);
            }
        }
        return objects;
    }

    @Override
    public EnumSet<Flags> features(final Path directory) {
        if(directory.isRoot()) {
            if(StringUtils.isEmpty(S3EndpointResolver.findBucketInHostname(session.getHost()))) {
                // Listing of buckets without metadata
                return EnumSet.noneOf(Flags.class);
            }
        }
        // Metadata of every object found read with HEAD request
        return HostPreferencesFactory.get(session.getHost()).getBoolean("s3.listing.metadata.enable") ?
                EnumSet.of(Flags.metadata) : EnumSet.noneOf(Flags.class);
    }
}
