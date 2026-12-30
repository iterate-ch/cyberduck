package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2015 David Kocher. All rights reserved.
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

import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.concurrency.Interruptibles;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.http.HttpRange;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.threading.ThreadPool;
import ch.cyberduck.core.threading.ThreadPoolFactory;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jets3t.service.S3ServiceException;
import org.jets3t.service.ServiceException;
import org.jets3t.service.model.MultipartCompleted;
import org.jets3t.service.model.MultipartPart;
import org.jets3t.service.model.MultipartUpload;
import org.jets3t.service.model.S3Object;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;

public class S3MultipartCopyFeature extends S3CopyFeature {
    private static final Logger log = LogManager.getLogger(S3MultipartCopyFeature.class);

    private final S3Session session;
    private final PathContainerService containerService;

    private final ThreadPool pool;

    /**
     * A split smaller than 5M is not allowed
     */
    private final Long partsize;
    private final S3AccessControlListFeature acl;

    public S3MultipartCopyFeature(final S3Session session, final S3AccessControlListFeature acl) {
        super(session, acl);
        this.session = session;
        this.containerService = new S3PathContainerService(session.getHost());
        this.pool = ThreadPoolFactory.get("multipart", HostPreferencesFactory.get(session.getHost()).getInteger("s3.upload.multipart.concurrency"));
        this.partsize = HostPreferencesFactory.get(session.getHost()).getLong("s3.copy.multipart.size");
        this.acl = acl;
    }

    @Override
    protected CopyResult copy(final Path source, final S3Object destination, final TransferStatus status, final StreamListener listener) throws BackgroundException {
        try {
            final PathAttributes attributes = new S3AttributesFinderFeature(session, acl).find(source);
            // Length in status is the cleartext size for files in vault. Make sure to always copy all of source
            final long size = attributes.getSize();
            final List<MultipartPart> completed = new ArrayList<>();
            destination.replaceAllMetadata(new HashMap<>(attributes.getMetadata()));
            // ID for the initiated multipart upload.
            final MultipartUpload multipart = session.getClient().multipartStartUpload(destination.getBucketName(), destination);
            log.debug("Multipart upload started for {} with ID {}", multipart.getObjectKey(), multipart.getUploadId());
            long remaining = size;
            long offset = 0;
            final List<Future<MultipartPart>> parts = new ArrayList<>();
            for(int partNumber = 1; remaining > 0; partNumber++) {
                // Last part can be less than 5 MB. Adjust part size.
                final long length = Math.min(Math.max((size / S3DefaultMultipartService.MAXIMUM_UPLOAD_PARTS), partsize), remaining);
                // Submit to queue
                parts.add(this.submit(source, multipart, partNumber, offset, length));
                remaining -= length;
                offset += length;
            }
            for(Future<MultipartPart> f : parts) {
                final MultipartPart part = Interruptibles.await(f);
                completed.add(part);
                listener.sent(part.getSize());
            }
            // Combining all the given parts into the final object. Processing of a Complete Multipart Upload request
            // could take several minutes to complete. Because a request could fail after the initial 200 OK response
            // has been sent, it is important that you check the response body to determine whether the request succeeded.
            final MultipartCompleted complete = session.getClient().multipartCompleteUpload(multipart, completed);
            log.debug("Completed multipart upload for {} with checksum {}", complete.getObjectKey(), complete.getEtag());
            return new CopyResult(complete.getVersionId(), complete.getEtag());
        }
        catch(ServiceException e) {
            throw new S3ExceptionMappingService().map("Cannot copy {0}", e, source);
        }
        finally {
            pool.shutdown(false);
        }
    }

    private Future<MultipartPart> submit(final Path source,
                                         final MultipartUpload multipart,
                                         final int partNumber, final long offset, final long length) {
        log.info("Submit part {} of {} to queue with offset {} and length {}", partNumber, source, offset, length);
        return pool.execute(new Callable<MultipartPart>() {
            @Override
            public MultipartPart call() throws BackgroundException {
                try {
                    final HttpRange range = HttpRange.byLength(offset, length);
                    final Path bucket = containerService.getContainer(source);
                    final MultipartPart part = session.getClient().multipartUploadPartCopy(multipart, partNumber,
                            bucket.isRoot() ? RequestEntityRestStorageService.findBucketInHostname(session.getHost()) : bucket.getName(), containerService.getKey(source),
                            null, null, null, null, range.getStart(), range.getEnd(), source.attributes().getVersionId());
                    log.info("Received response {} for part number {}", part, partNumber);
                    // Populate part with response data that is accessible via the object's metadata
                    return new MultipartPart(partNumber,
                            null == part.getLastModified() ? new Date(System.currentTimeMillis()) : part.getLastModified(),
                            null == part.getEtag() ? StringUtils.EMPTY : part.getEtag(),
                            part.getSize());
                }
                catch(S3ServiceException e) {
                    throw new S3ExceptionMappingService().map("Cannot copy {0}", e, source);
                }
            }
        });
    }
}
