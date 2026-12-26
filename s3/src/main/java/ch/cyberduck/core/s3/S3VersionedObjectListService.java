package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2017 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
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
 */

import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.ListService;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.PathNormalizer;
import ch.cyberduck.core.SimplePathPredicate;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.threading.BackgroundExceptionCallable;
import ch.cyberduck.core.threading.ThreadPool;
import ch.cyberduck.core.threading.ThreadPoolFactory;
import ch.cyberduck.core.worker.DefaultExceptionMappingService;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

import com.google.common.base.Throwables;
import com.google.common.util.concurrent.Uninterruptibles;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.CommonPrefix;
import software.amazon.awssdk.services.s3.model.EncodingType;
import software.amazon.awssdk.services.s3.model.ListObjectVersionsRequest;
import software.amazon.awssdk.services.s3.model.ListObjectVersionsResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsResponse;
import software.amazon.awssdk.services.s3.model.ObjectVersion;

public class S3VersionedObjectListService extends S3AbstractListService implements ListService {
    private static final Logger log = LogManager.getLogger(S3VersionedObjectListService.class);

    private final PathContainerService containerService;
    private final S3Session session;
    private final S3AttributesFinderFeature attributes;
    private final Integer concurrency;

    /**
     * Use HEAD request for every object found to add complete metadata in file attributes
     */
    private final boolean metadata;

    public S3VersionedObjectListService(final S3Session session, final S3AccessControlListFeature acl) {
        this(session, acl, HostPreferencesFactory.get(session.getHost()).getInteger("s3.listing.concurrency"));
    }

    public S3VersionedObjectListService(final S3Session session, final S3AccessControlListFeature acl, final Integer concurrency) {
        this(session, acl, concurrency, HostPreferencesFactory.get(session.getHost()).getBoolean("s3.listing.metadata.enable"));
    }

    /**
     * @param session     Connection
     * @param acl
     * @param concurrency Number of threads to handle prefixes
     */
    public S3VersionedObjectListService(final S3Session session, final S3AccessControlListFeature acl, final Integer concurrency, final boolean metadata) {
        super(session);
        this.session = session;
        this.attributes = new S3AttributesFinderFeature(session, acl);
        this.concurrency = concurrency;
        this.containerService = new S3PathContainerService(session.getHost());
        this.metadata = metadata;
    }

    @Override
    public AttributedList<Path> list(final Path directory, final ListProgressListener listener) throws BackgroundException {
        final ThreadPool pool = ThreadPoolFactory.get("list", concurrency);
        try {
            final String prefix = this.createPrefix(directory);
            log.debug("List with prefix {}", prefix);
            final Path bucket = containerService.getContainer(directory);
            final AttributedList<Path> objects = new AttributedList<>();
            String priorLastKey = null;
            String priorLastVersionId = null;
            long revision = 0L;
            String lastKey = null;
            boolean hasDirectoryPlaceholder = directory.isRoot() || containerService.isContainer(directory);
            do {
                final ListObjectVersionsResponse chunk = session.getClient().listObjectVersions(ListObjectVersionsRequest.builder()
                        .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                        .prefix(prefix)
                        .delimiter(String.valueOf(Path.DELIMITER))
                        .maxKeys(HostPreferencesFactory.get(session.getHost()).getInteger("s3.listing.chunksize"))
                        .keyMarker(priorLastKey)
                        .versionIdMarker(priorLastVersionId)
                        // Decoded in response by client
                        .encodingType(EncodingType.URL).build());
                // Amazon S3 returns object versions in the order in which they were stored, with the most recently stored returned first.
                for(S3ObjectVersion marker : S3ObjectVersion.merge(chunk.versions(), chunk.deleteMarkers())) {
                    final String key = marker.getKey();
                    if(new SimplePathPredicate(PathNormalizer.compose(bucket, key)).test(directory)) {
                        log.debug("Skip placeholder key {}", key);
                        hasDirectoryPlaceholder = true;
                        continue;
                    }
                    final PathAttributes attr = new DefaultPathAttributes();
                    attr.setVersionId(marker.getVersionId());
                    if(!StringUtils.equals(lastKey, key)) {
                        // Reset revision for next file
                        revision = 0L;
                    }
                    attr.setRevision(++revision);
                    attr.setDuplicate(!marker.isLatest());
                    attr.setTrashed(marker.isDeleteMarker());
                    if(null != marker.getLastModified()) {
                        attr.setModificationDate(marker.getLastModified().toEpochMilli());
                    }
                    attr.setRegion(bucket.attributes().getRegion());
                    if(!marker.isDeleteMarker()) {
                        final ObjectVersion object = marker.getVersion();
                        attr.setSize(null == object.size() ? 0L : object.size());
                        if(StringUtils.isNotBlank(object.eTag())) {
                            attr.setETag(StringUtils.remove(object.eTag(), "\""));
                            // The ETag will only be the MD5 of the object data when the object is stored as plaintext or encrypted
                            // using SSE-S3. If the object is encrypted using another method (such as SSE-C or SSE-KMS) the ETag is
                            // not the MD5 of the object data.
                            attr.setChecksum(Checksum.parse(StringUtils.remove(object.eTag(), "\"")));
                        }
                        if(StringUtils.isNotBlank(object.storageClassAsString())) {
                            attr.setStorageClass(object.storageClassAsString());
                        }
                    }
                    final Path f = new Path(directory.isDirectory() ? directory : directory.getParent(),
                            PathNormalizer.name(key), EnumSet.of(Path.Type.file), attr);
                    if(metadata) {
                        // Method Not Allowed for delete marker
                        if(!marker.isDeleteMarker()) {
                            f.withAttributes(attributes.find(f));
                        }
                    }
                    objects.add(f);
                    lastKey = key;
                }
                final List<Future<Path>> folders = new ArrayList<>();
                for(CommonPrefix common : chunk.commonPrefixes()) {
                    if(new SimplePathPredicate(PathNormalizer.compose(bucket, common.prefix())).test(directory)) {
                        continue;
                    }
                    log.debug("Handle common prefix {}", common);
                    folders.add(this.submit(pool, bucket, directory, common.prefix()));
                }
                for(Future<Path> f : folders) {
                    try {
                        final Path resolved = Uninterruptibles.getUninterruptibly(f);
                        log.debug("Resolved common prefix {}", resolved);
                        objects.add(resolved);
                    }
                    catch(ExecutionException e) {
                        log.warn("Listing versioned objects failed with execution failure {}", e.getMessage());
                        for(Throwable cause : ExceptionUtils.getThrowableList(e)) {
                            Throwables.throwIfInstanceOf(cause, BackgroundException.class);
                        }
                        throw new DefaultExceptionMappingService().map(Throwables.getRootCause(e));
                    }
                }
                priorLastKey = Boolean.TRUE.equals(chunk.isTruncated()) ? StringUtils.trimToNull(chunk.nextKeyMarker()) : null;
                priorLastVersionId = StringUtils.trimToNull(chunk.nextVersionIdMarker());
                listener.chunk(directory, objects);
            }
            while(priorLastKey != null);
            if(!hasDirectoryPlaceholder && objects.isEmpty()) {
                // Only for AWS
                if(S3Session.isAwsHostname(session.getHost().getHostname())) {
                    log.warn("No placeholder found for directory {}", directory);
                    throw new NotfoundException(directory.getAbsolute());
                }
                // Handle missing prefix for directory placeholders in Minio
                final ListObjectVersionsResponse chunk = session.getClient().listObjectVersions(ListObjectVersionsRequest.builder()
                        .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                        .prefix(String.format("%s%s", this.createPrefix(directory.getParent()), directory.getName()))
                        .delimiter(String.valueOf(Path.DELIMITER))
                        .maxKeys(1)
                        .encodingType(EncodingType.URL).build());
                if(chunk.commonPrefixes().stream().map(CommonPrefix::prefix).noneMatch(common -> common.equals(prefix))) {
                    throw new NotfoundException(directory.getAbsolute());
                }
            }
            return objects;
        }
        catch(SdkException e) {
            throw new S3ExceptionMappingService().map("Listing directory {0} failed", e, directory);
        }
        finally {
            // Cancel future tasks
            pool.shutdown(false);
        }
    }

    /**
     * Determine path from prefix. Path will have duplicate marker set in attributes when all containing files for the
     * prefix have a delete marker set.
     *
     * @param pool      Thread pool to run task with
     * @param bucket    Bucket
     * @param directory The directory for which contents are listed
     * @param prefix    URI decoded common prefix found in directory
     * @return Path to add to directory list
     */
    private Future<Path> submit(final ThreadPool pool, final Path bucket, final Path directory, final String prefix) {
        return pool.execute(new BackgroundExceptionCallable<Path>() {
            @Override
            public Path call() throws BackgroundException {
                final PathAttributes attr = new DefaultPathAttributes();
                attr.setRegion(bucket.attributes().getRegion());
                final String key = StringUtils.removeEnd(prefix, String.valueOf(Path.DELIMITER));
                try {
                    final ListObjectVersionsResponse chunk = session.getClient().listObjectVersions(ListObjectVersionsRequest.builder()
                            .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                            .prefix(prefix)
                            .maxKeys(1)
                            .encodingType(EncodingType.URL).build());
                    final List<S3ObjectVersion> versions = S3ObjectVersion.merge(chunk.versions(), chunk.deleteMarkers());
                    if(versions.size() == 1) {
                        final S3ObjectVersion version = versions.get(0);
                        if(version.getKey().equals(prefix)) {
                            attr.setVersionId(version.getVersionId());
                            if(version.isDeleteMarker()) {
                                log.debug("Set trashed attribute for prefix {}", key);
                                attr.setTrashed(true);
                            }
                        }
                        // No placeholder but objects inside; need to check if all of them are deleted
                        final ListObjectsResponse unversioned = session.getClient().listObjects(ListObjectsRequest.builder()
                                .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                                .prefix(prefix)
                                .maxKeys(1)
                                .encodingType(EncodingType.URL).build());
                        if(unversioned.contents().isEmpty()) {
                            log.debug("Set duplicate attribute for prefix {}", key);
                            attr.setDuplicate(true);
                        }
                    }
                    return new Path(directory, PathNormalizer.name(key), EnumSet.of(Path.Type.directory, Path.Type.placeholder), attr);
                }
                catch(SdkException e) {
                    throw new S3ExceptionMappingService().map("Listing directory {0} failed", e, directory);
                }
            }
        });
    }

    @Override
    public EnumSet<Flags> features(final Path directory) {
        // Metadata of every object found read with HEAD request
        return metadata ? EnumSet.of(Flags.metadata) : EnumSet.noneOf(Flags.class);
    }
}
