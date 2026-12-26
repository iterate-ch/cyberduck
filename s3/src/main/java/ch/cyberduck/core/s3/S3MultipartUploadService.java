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
import ch.cyberduck.core.BytecountStreamListener;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.concurrency.Interruptibles;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.http.HttpUploadFeature;
import ch.cyberduck.core.io.BandwidthThrottle;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.io.HashAlgorithm;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.threading.BackgroundExceptionCallable;
import ch.cyberduck.core.threading.ThreadPool;
import ch.cyberduck.core.threading.ThreadPoolFactory;
import ch.cyberduck.core.transfer.SegmentRetryCallable;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpHeaders;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.CompleteMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.CompleteMultipartUploadResponse;
import software.amazon.awssdk.services.s3.model.CompletedMultipartUpload;
import software.amazon.awssdk.services.s3.model.CompletedPart;
import software.amazon.awssdk.services.s3.model.CreateMultipartUploadResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.MultipartUpload;
import software.amazon.awssdk.services.s3.model.Part;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

public class S3MultipartUploadService extends HttpUploadFeature<HeadObjectResponse> {

    private static final Logger log = LogManager.getLogger(S3MultipartUploadService.class);

    private final S3Session session;
    private final PathContainerService containerService;
    private final S3MultipartService multipartService;
    private final S3AccessControlListFeature acl;

    /**
     * A split smaller than 5M is not allowed
     */
    private final Long partsize;
    private final Integer concurrency;

    public S3MultipartUploadService(final S3Session session, final S3AccessControlListFeature acl) {
        this(session, acl, HostPreferencesFactory.get(session.getHost()).getLong("s3.upload.multipart.size"),
                HostPreferencesFactory.get(session.getHost()).getInteger("s3.upload.multipart.concurrency"));
    }

    public S3MultipartUploadService(final S3Session session, final S3AccessControlListFeature acl, final Long partsize, final Integer concurrency) {
        this.session = session;
        this.multipartService = new S3DefaultMultipartService(session);
        this.containerService = new S3PathContainerService(session.getHost());
        this.acl = acl;
        this.partsize = Math.max(HostPreferencesFactory.get(session.getHost()).getLong("s3.upload.multipart.partsize.minimum"), partsize);
        this.concurrency = concurrency;
    }

    @Override
    public HeadObjectResponse upload(final Write<HeadObjectResponse> write, final Path file, final Local local, final BandwidthThrottle throttle, final ProgressListener progress, final StreamListener listener,
                                final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
        final ThreadPool pool = ThreadPoolFactory.get("multipart", concurrency);
        try {
            final Acl permission = status.getAcl();
            final PutObjectRequest object = new S3WriteFeature(session, acl).getDetails(file, status);
            MultipartUpload multipart = null;
            try {
                if(status.isAppend()) {
                    final List<MultipartUpload> list = multipartService.find(file);
                    if(!list.isEmpty()) {
                        multipart = list.iterator().next();
                        log.debug("Resume multipart upload {}", multipart);
                    }
                }
            }
            catch(AccessDeniedException | InteroperabilityException e) {
                log.warn("Ignore failure listing incomplete multipart uploads. {}", e.getMessage());
            }
            final List<Part> completed = new ArrayList<>();
            // Not found or new upload
            if(null == multipart) {
                log.info("No pending multipart upload found");
                // ID for the initiated multipart upload.
                final CreateMultipartUploadResponse response = session.getClient().createMultipartUpload(S3RequestMapper.toMultipartUpload(object));
                multipart = MultipartUpload.builder().key(object.key()).uploadId(response.uploadId()).build();
                log.debug("Multipart upload started for {} with ID {}", multipart.key(), multipart.uploadId());
            }
            else {
                // Not known if applied when multipart upload was initiated
                status.setAcl(permission);
                if(status.isAppend()) {
                    // Add already completed parts
                    completed.addAll(multipartService.list(file, multipart));
                    log.debug("Add completed parts {} for multipart upload {}", completed, multipart);
                }
            }
            // Full size of file
            final long size = status.getOffset() + status.getLength();
            final List<Future<Part>> parts = new ArrayList<>();
            long remaining = status.getLength();
            long offset = 0;
            for(int partNumber = 1; remaining > 0; partNumber++) {
                boolean skip = false;
                if(status.isAppend()) {
                    log.info("Determine if part number {} can be skipped", partNumber);
                    for(Part c : completed) {
                        if(c.partNumber().equals(partNumber)) {
                            log.info("Skip completed part number {}", partNumber);
                            skip = true;
                            offset += c.size();
                            break;
                        }
                    }
                }
                if(!skip) {
                    // Last part can be less than 5 MB. Adjust part size.
                    final long length = Math.min(Math.max((size / (S3DefaultMultipartService.MAXIMUM_UPLOAD_PARTS - 1)), partsize), remaining);
                    // Submit to queue
                    parts.add(this.submit(pool, write, file, local, throttle, listener, status, multipart, partNumber, offset, length, callback));
                    remaining -= length;
                    offset += length;
                }
            }
            completed.addAll(Interruptibles.awaitAll(parts));
            // Combining all the given parts into the final object. Processing of a Complete Multipart Upload request
            // could take several minutes to complete. Because a request could fail after the initial 200 OK response
            // has been sent, it is important that you check the response body to determine whether the request succeeded.
            progress.message(MessageFormat.format(LocaleFactory.localizedString("Finalize {0}", "Status"),
                    file.getName()));
            final CompleteMultipartUploadResponse complete = session.getClient().completeMultipartUpload(CompleteMultipartUploadRequest.builder()
                    .bucket(object.bucket())
                    .key(object.key())
                    .uploadId(multipart.uploadId())
                    .multipartUpload(CompletedMultipartUpload.builder().parts(completed.stream()
                            .sorted(Comparator.comparing(Part::partNumber))
                            .map(part -> CompletedPart.builder().partNumber(part.partNumber()).eTag(part.eTag()).build())
                            .collect(Collectors.toList())).build()).build());
            log.info("Completed multipart upload for {} with {} parts and checksum {}", complete.key(), completed.size(), complete.eTag());
            final HeadObjectResponse reply = S3RequestMapper.toReply(object)
                    .eTag(complete.eTag())
                    .versionId(complete.versionId())
                    .contentLength(size).build();
            // Mark parent status as complete
            status.setResponse(new S3AttributesAdapter(session.getHost()).toAttributes(reply)).setComplete();
            return reply;
        }
        catch(SdkException e) {
            throw new S3ExceptionMappingService().map("Upload {0} failed", e, file);
        }
        finally {
            // Cancel future tasks
            pool.shutdown(false);
        }
    }

    private Future<Part> submit(final ThreadPool pool, final Write<HeadObjectResponse> write, final Path file, final Local local,
                                         final BandwidthThrottle throttle, final StreamListener listener,
                                         final TransferStatus overall, final MultipartUpload multipart,
                                         final int partNumber, final long offset, final long length, final ConnectionCallback callback) throws ConnectionCanceledException {
        overall.validate();
        log.info("Submit part {} of {} to queue with offset {} and length {}", partNumber, file, offset, length);
        final BytecountStreamListener counter = new BytecountStreamListener(listener);
        return pool.execute(new SegmentRetryCallable<>(session.getHost(), new BackgroundExceptionCallable<Part>() {
            @Override
            public Part call() throws BackgroundException {
                overall.validate();
                final TransferStatus status = new TransferStatus()
                        .setParent(overall)
                        .setSegment(true)
                        .setLength(length)
                        .setOffset(offset);
                final Map<String, String> requestParameters = new HashMap<>();
                requestParameters.put("uploadId", multipart.uploadId());
                requestParameters.put("partNumber", String.valueOf(partNumber));
                status.setParameters(requestParameters);
                status.setPart(partNumber);
                status.setHeader(overall.getHeader());
                final HashMap<String, String> metadata = new HashMap<>(status.getMetadata());
                // Content-MD5 is required for upload to a bucket with Object Lock. The payload is not signed.
                final Checksum md5 = status.compute(local, HashAlgorithm.md5);
                metadata.put(HttpHeaders.CONTENT_MD5, md5.base64);
                status.setMetadata(metadata);
                final HeadObjectResponse part = S3MultipartUploadService.this.upload(
                        write, file, local, throttle, ProgressListener.noop, counter, status, overall, status, callback);
                log.info("Received response {} for part number {}", part, partNumber);
                // Populate part with response data that is accessible via the object's metadata
                return Part.builder()
                        .partNumber(partNumber)
                        .eTag(StringUtils.defaultString(part.eTag()))
                        .size(part.contentLength()).build();
            }
        }, overall, counter));
    }

    @Override
    public Write.Append append(final Path file, final TransferStatus status) throws BackgroundException {
        try {
            final S3DefaultMultipartService multipartService = new S3DefaultMultipartService(session);
            final List<MultipartUpload> upload = multipartService.find(file);
            if(!upload.isEmpty()) {
                Long size = 0L;
                for(Part completed : multipartService.list(file, upload.iterator().next())) {
                    size += completed.size();
                }
                return new Write.Append(true).withStatus(status).withOffset(size);
            }
        }
        catch(AccessDeniedException | InteroperabilityException e) {
            log.warn("Ignore failure listing incomplete multipart uploads. {}", e.getMessage());
        }
        return Write.override;
    }
}
