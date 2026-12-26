package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2013 David Kocher. All rights reserved.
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
 * Bug fixes, suggestions and comments should be sent to:
 * feedback@cyberduck.ch
 */

import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.PathNormalizer;
import ch.cyberduck.core.RootListService;
import ch.cyberduck.core.exception.BackgroundException;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.EnumSet;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.Bucket;

public class S3BucketListService implements RootListService {
    private static final Logger log = LogManager.getLogger(S3BucketListService.class);

    private final S3Session session;
    private final S3LocationFeature.S3Region region;

    public S3BucketListService(final S3Session session) {
        this(session, new S3LocationFeature.S3Region(session.getHost().getRegion()));
    }

    public S3BucketListService(final S3Session session, final S3LocationFeature.S3Region region) {
        this.session = session;
        this.region = region;
    }

    @Override
    public AttributedList<Path> list(final Path directory, final ListProgressListener listener) throws BackgroundException {
        log.debug("List containers for {}", session);
        try {
            final AttributedList<Path> buckets = new AttributedList<>();
            // List all buckets owned
            for(Bucket b : session.getClient().listBuckets().buckets()) {
                final PathAttributes attr = new DefaultPathAttributes();
                final Path bucket = new Path(PathNormalizer.normalize(b.name()), EnumSet.of(Path.Type.volume, Path.Type.directory), attr);
                if(b.creationDate() != null) {
                    attr.setCreationDate(b.creationDate().toEpochMilli());
                }
                if(StringUtils.isNotBlank(b.bucketRegion())) {
                    attr.setRegion(b.bucketRegion());
                }
                else {
                    attr.setRegion(region.getIdentifier());
                }
                buckets.add(bucket);
            }
            listener.chunk(directory, buckets);
            return buckets;
        }
        catch(SdkException e) {
            throw new S3ExceptionMappingService().map("Listing directory {0} failed", e, directory);
        }
    }
}
