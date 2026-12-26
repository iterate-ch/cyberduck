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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.features.Move;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.transfer.TransferStatus;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.EncodingType;
import software.amazon.awssdk.services.s3.model.ListObjectVersionsRequest;
import software.amazon.awssdk.services.s3.model.ListObjectVersionsResponse;

public class S3MoveFeature implements Move {

    private final S3Session session;
    private final PathContainerService containerService;
    private final S3ThresholdCopyFeature proxy;
    private final S3DefaultDeleteFeature delete;

    public S3MoveFeature(final S3Session session, final S3AccessControlListFeature acl) {
        this.session = session;
        this.containerService = new S3PathContainerService(session.getHost());
        this.proxy = new S3ThresholdCopyFeature(session, acl);
        this.delete = new S3DefaultDeleteFeature(session, acl);
    }

    @Override
    public Path move(final Path source, final Path renamed, final TransferStatus status, final Delete.Callback callback, final ConnectionCallback connectionCallback) throws BackgroundException {
        Path target;
        if(source.attributes().isTrashed()) {
            // Delete marker, copy not supported but we have to retain the delete marker at the target
            target = new Path(renamed);
            target.attributes().setVersionId(null);
            delete.delete(Collections.singletonMap(target, status), connectionCallback, callback);
            try {
                // Find version id of moved delete marker
                final Path bucket = containerService.getContainer(renamed);
                final ListObjectVersionsResponse chunk = session.getClient().listObjectVersions(ListObjectVersionsRequest.builder()
                        .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                        .prefix(containerService.getKey(renamed))
                        .delimiter(String.valueOf(Path.DELIMITER))
                        .maxKeys(1)
                        .encodingType(EncodingType.URL).build());
                final List<S3ObjectVersion> versions = S3ObjectVersion.merge(chunk.versions(), chunk.deleteMarkers());
                if(versions.size() == 1) {
                    final S3ObjectVersion markerObject = versions.get(0);
                    target.attributes().setVersionId(markerObject.getVersionId()).setTrashed(true);
                    delete.delete(Collections.singletonMap(source, status), connectionCallback, callback);
                }
                else {
                    throw new NotfoundException(String.format("Unable to find delete marker %s", renamed.getName()));
                }
            }
            catch(SdkException e) {
                throw new S3ExceptionMappingService().map("Failure to read attributes of {0}", e, renamed);
            }
        }
        else {
            try {
                target = proxy.copy(source, renamed, status, connectionCallback, StreamListener.noop);
                // Copy source path and nullify version id to add a delete marker
                delete.delete(Collections.singletonMap(new Path(source).withAttributes(new DefaultPathAttributes(source.attributes()).setVersionId(null)), status),
                        connectionCallback, callback);
            }
            catch(NotfoundException e) {
                if(source.getType().contains(Path.Type.placeholder)) {
                    // No placeholder object to copy, create a new one at the target
                    target = session.getFeature(Directory.class).mkdir(session.getFeature(Write.class), renamed, status);
                }
                else {
                    throw e;
                }
            }
        }
        return target;
    }

    @Override
    public void preflight(final Path source, final Optional<Path> target) throws BackgroundException {
        proxy.preflight(source, target);
        delete.preflight(source);
    }
}
