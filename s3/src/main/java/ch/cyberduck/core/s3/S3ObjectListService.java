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
import ch.cyberduck.core.preferences.HostPreferencesFactory;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.EnumSet;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.CommonPrefix;
import software.amazon.awssdk.services.s3.model.EncodingType;
import software.amazon.awssdk.services.s3.model.ListObjectsRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsResponse;
import software.amazon.awssdk.services.s3.model.S3Object;

public class S3ObjectListService extends S3AbstractListService implements ListService {
    private static final Logger log = LogManager.getLogger(S3ObjectListService.class);

    private final PathContainerService containerService;
    private final S3Session session;
    private final S3AttributesFinderFeature attributes;

    private final boolean metadata;

    public S3ObjectListService(final S3Session session, final S3AccessControlListFeature acl) {
        this(session, acl, HostPreferencesFactory.get(session.getHost()).getBoolean("s3.listing.metadata.enable"));
    }

    public S3ObjectListService(final S3Session session, final S3AccessControlListFeature acl, final boolean metadata) {
        super(session);
        this.session = session;
        this.attributes = new S3AttributesFinderFeature(session, acl);
        this.containerService = new S3PathContainerService(session.getHost());
        this.metadata = metadata;
    }

    @Override
    public AttributedList<Path> list(final Path directory, final ListProgressListener listener) throws BackgroundException {
        return this.list(directory, listener, String.valueOf(Path.DELIMITER));
    }

    protected AttributedList<Path> list(final Path directory, final ListProgressListener listener, final String delimiter) throws BackgroundException {
        return this.list(directory, listener, delimiter, HostPreferencesFactory.get(session.getHost()).getInteger("s3.listing.chunksize"));
    }

    protected AttributedList<Path> list(final Path directory, final ListProgressListener listener, final String delimiter, final int chunksize) throws BackgroundException {
        try {
            final String prefix = this.createPrefix(directory);
            log.debug("List with prefix {}", prefix);
            // If this optional, Unicode string parameter is included with your request,
            // then keys that contain the same string between the prefix and the first
            // occurrence of the delimiter will be rolled up into a single result
            // element in the CommonPrefixes collection. These rolled-up keys are
            // not returned elsewhere in the response.
            final Path bucket = containerService.getContainer(directory);
            final AttributedList<Path> objects = new AttributedList<>();
            // Null if listing is complete
            String priorLastKey = null;
            boolean hasDirectoryPlaceholder = directory.isRoot() || containerService.isContainer(directory);
            do {
                // Read directory listing in chunks. List results are always returned
                // in lexicographic (alphabetical) order.
                final ListObjectsResponse chunk = session.getClient().listObjects(ListObjectsRequest.builder()
                        .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                        .prefix(prefix)
                        .delimiter(delimiter)
                        .maxKeys(chunksize)
                        .marker(priorLastKey)
                        // Decoded in response by client
                        .encodingType(EncodingType.URL).build());

                for(S3Object object : chunk.contents()) {
                    final String key = object.key();
                    if(new SimplePathPredicate(PathNormalizer.compose(bucket, key)).test(directory)) {
                        log.debug("Skip placeholder key {}", key);
                        hasDirectoryPlaceholder = true;
                        continue;
                    }
                    final EnumSet<Path.Type> types = key.endsWith(String.valueOf(Path.DELIMITER))
                            ? EnumSet.of(Path.Type.directory) : EnumSet.of(Path.Type.file);
                    final Path f;
                    final PathAttributes attr = new S3AttributesAdapter(session.getHost()).toAttributes(object);
                    // Copy bucket location
                    attr.setRegion(bucket.attributes().getRegion());
                    if(null == delimiter) {
                        f = new Path(String.format("%s/%s", bucket.getAbsolute(), key), types, attr);
                    }
                    else {
                        f = new Path(directory.isDirectory() ? directory : directory.getParent(), PathNormalizer.name(key), types, attr);
                    }
                    if(metadata) {
                        f.withAttributes(attributes.find(f));
                    }
                    objects.add(f);
                }
                for(CommonPrefix common : chunk.commonPrefixes()) {
                    log.debug("Handle common prefix {}", common);
                    final String key = StringUtils.removeEnd(common.prefix(), String.valueOf(Path.DELIMITER));
                    if(new SimplePathPredicate(PathNormalizer.compose(bucket, key)).test(directory)) {
                        continue;
                    }
                    final Path f;
                    final PathAttributes attr = new DefaultPathAttributes();
                    attr.setRegion(bucket.attributes().getRegion());
                    if(null == delimiter) {
                        f = new Path(String.format("%s/%s", bucket.getAbsolute(), key),
                                EnumSet.of(Path.Type.directory, Path.Type.placeholder), attr);
                    }
                    else {
                        f = new Path(directory.isDirectory() ? directory : directory.getParent(), PathNormalizer.name(key),
                                EnumSet.of(Path.Type.directory, Path.Type.placeholder), attr);
                    }
                    objects.add(f);
                }
                priorLastKey = toMarker(chunk);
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
                final ListObjectsResponse chunk = session.getClient().listObjects(ListObjectsRequest.builder()
                        .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                        .prefix(String.format("%s%s", this.createPrefix(directory.getParent()), directory.getName()))
                        .delimiter(delimiter)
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
    }

    /**
     * @return Marker to request next chunk or null if listing is complete
     */
    private static String toMarker(final ListObjectsResponse chunk) {
        if(!Boolean.TRUE.equals(chunk.isTruncated())) {
            return null;
        }
        if(StringUtils.isNotEmpty(chunk.nextMarker())) {
            return chunk.nextMarker();
        }
        // Only returned when delimiter is set. Use last key returned
        if(chunk.contents().isEmpty()) {
            log.warn("Unable to determine next marker for truncated listing {}", chunk);
            return null;
        }
        return chunk.contents().get(chunk.contents().size() - 1).key();
    }

    @Override
    public EnumSet<Flags> features(final Path directory) {
        // Metadata of every object found read with HEAD request
        return metadata ? EnumSet.of(Flags.metadata) : EnumSet.noneOf(Flags.class);
    }
}
