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
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.concurrency.Interruptibles;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.http.HttpRange;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.threading.ThreadPool;
import ch.cyberduck.core.threading.ThreadPoolFactory;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.CompleteMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.CompleteMultipartUploadResponse;
import software.amazon.awssdk.services.s3.model.CompletedMultipartUpload;
import software.amazon.awssdk.services.s3.model.CompletedPart;
import software.amazon.awssdk.services.s3.model.CreateMultipartUploadResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.UploadPartCopyRequest;
import software.amazon.awssdk.services.s3.model.UploadPartCopyResponse;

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
    protected CopyResult copy(final Path source, final PutObjectRequest destination, final TransferStatus status, final StreamListener listener) throws BackgroundException {
        try {
            final List<CompletedPart> completed = new ArrayList<>();
            // Metadata is not copied from source for multipart upload
            final PutObjectRequest object = S3RequestMapper.withMetadata(destination.toBuilder().contentType(null),
                    new S3MetadataFeature(session, acl).getMetadata(source)).build();
            // ID for the initiated multipart upload.
            final CreateMultipartUploadResponse multipart = session.getClient().createMultipartUpload(S3RequestMapper.toMultipartUpload(object));
            log.debug("Multipart upload started for {} with ID {}", multipart.key(), multipart.uploadId());
            final long size = status.getLength();
            long remaining = size;
            long offset = 0;
            final List<Future<CompletedPart>> parts = new ArrayList<>();
            final List<Long> sizes = new ArrayList<>();
            for(int partNumber = 1; remaining > 0; partNumber++) {
                // Last part can be less than 5 MB. Adjust part size.
                final long length = Math.min(Math.max((size / S3DefaultMultipartService.MAXIMUM_UPLOAD_PARTS), partsize), remaining);
                // Submit to queue
                parts.add(this.submit(source, destination, multipart.uploadId(), partNumber, offset, length));
                sizes.add(length);
                remaining -= length;
                offset += length;
            }
            for(Future<CompletedPart> f : parts) {
                final CompletedPart part = Interruptibles.await(f);
                completed.add(part);
                listener.sent(sizes.get(part.partNumber() - 1));
            }
            // Combining all the given parts into the final object. Processing of a Complete Multipart Upload request
            // could take several minutes to complete. Because a request could fail after the initial 200 OK response
            // has been sent, it is important that you check the response body to determine whether the request succeeded.
            final CompleteMultipartUploadResponse complete = session.getClient().completeMultipartUpload(CompleteMultipartUploadRequest.builder()
                    .bucket(destination.bucket())
                    .key(destination.key())
                    .uploadId(multipart.uploadId())
                    .multipartUpload(CompletedMultipartUpload.builder().parts(completed).build()).build());
            log.debug("Completed multipart upload for {} with checksum {}", complete.key(), complete.eTag());
            return new CopyResult(complete.versionId(), complete.eTag());
        }
        catch(SdkException e) {
            throw new S3ExceptionMappingService().map("Cannot copy {0}", e, source);
        }
        finally {
            pool.shutdown(false);
        }
    }

    private Future<CompletedPart> submit(final Path source,
                                         final PutObjectRequest destination, final String uploadId,
                                         final int partNumber, final long offset, final long length) {
        log.info("Submit part {} of {} to queue with offset {} and length {}", partNumber, source, offset, length);
        return pool.execute(new Callable<CompletedPart>() {
            @Override
            public CompletedPart call() throws BackgroundException {
                try {
                    final HttpRange range = HttpRange.byLength(offset, length);
                    final UploadPartCopyResponse part = session.getClient().uploadPartCopy(UploadPartCopyRequest.builder()
                            .destinationBucket(destination.bucket())
                            .destinationKey(destination.key())
                            .uploadId(uploadId)
                            .partNumber(partNumber)
                            .sourceBucket(toSourceBucketName(session.getHost(), containerService.getContainer(source)))
                            .sourceKey(containerService.getKey(source))
                            .sourceVersionId(source.attributes().getVersionId())
                            .copySourceRange(String.format("bytes=%d-%d", range.getStart(), range.getEnd())).build());
                    log.info("Received response {} for part number {}", part, partNumber);
                    return CompletedPart.builder().partNumber(partNumber).eTag(part.copyPartResult().eTag()).build();
                }
                catch(SdkException e) {
                    throw new S3ExceptionMappingService().map("Cannot copy {0}", e, source);
                }
            }
        });
    }
}
