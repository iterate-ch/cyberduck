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

import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.NotfoundException;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.AbortMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.ListMultipartUploadsRequest;
import software.amazon.awssdk.services.s3.model.ListMultipartUploadsResponse;
import software.amazon.awssdk.services.s3.model.ListPartsRequest;
import software.amazon.awssdk.services.s3.model.ListPartsResponse;
import software.amazon.awssdk.services.s3.model.MultipartUpload;
import software.amazon.awssdk.services.s3.model.Part;

public class S3DefaultMultipartService implements S3MultipartService {
    /**
     * The maximum allowed parts in a multipart upload.
     */
    public static final int MAXIMUM_UPLOAD_PARTS = 10000;

    private static final Logger log = LogManager.getLogger(S3DefaultMultipartService.class);

    private final S3Session session;
    private final PathContainerService containerService;

    public S3DefaultMultipartService(final S3Session session) {
        this.session = session;
        this.containerService = new S3PathContainerService(session.getHost());
    }

    @Override
    public List<MultipartUpload> find(final Path file) throws BackgroundException {
        log.debug("Finding multipart uploads for {}", file);
        final List<MultipartUpload> uploads = new ArrayList<>();
        // This operation lists in-progress multipart uploads. An in-progress multipart upload is a
        // multipart upload that has been initiated, using the Initiate Multipart Upload request, but has
        // not yet been completed or aborted.
        String nextUploadIdMarker = null;
        String nextKeyMarker = null;
        boolean isTruncated;
        do {
            final Path bucket = containerService.getContainer(file);
            final ListMultipartUploadsResponse chunk;
            try {
                chunk = session.getClient().listMultipartUploads(ListMultipartUploadsRequest.builder()
                        .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                        .prefix(containerService.getKey(file))
                        .delimiter(String.valueOf(Path.DELIMITER))
                        .keyMarker(nextKeyMarker)
                        .uploadIdMarker(nextUploadIdMarker).build());
            }
            catch(SdkException e) {
                final BackgroundException failure = new S3ExceptionMappingService().map("Upload {0} failed", e, file);
                if(failure instanceof NotfoundException) {
                    return Collections.emptyList();
                }
                if(failure instanceof InteroperabilityException) {
                    return Collections.emptyList();
                }
                throw failure;
            }
            uploads.addAll(chunk.uploads());
            log.info("Found {} previous multipart uploads for {}", uploads.size(), file);
            // Sort with newest upload first in list
            uploads.sort(Comparator.comparing(MultipartUpload::initiated, Comparator.nullsFirst(Comparator.naturalOrder())).reversed());
            nextKeyMarker = StringUtils.trimToNull(chunk.nextKeyMarker());
            nextUploadIdMarker = StringUtils.trimToNull(chunk.nextUploadIdMarker());
            isTruncated = Boolean.TRUE.equals(chunk.isTruncated());
        }
        while(isTruncated && nextUploadIdMarker != null);
        if(log.isInfoEnabled()) {
            for(MultipartUpload upload : uploads) {
                log.info("Found multipart upload {} for {}", upload, file);
            }
        }
        return uploads;
    }

    @Override
    public List<Part> list(final Path file, final MultipartUpload upload) throws BackgroundException {
        log.info("List completed parts of {}", upload.uploadId());
        // This operation lists the parts that have been uploaded for a specific multipart upload.
        try {
            final List<Part> parts = new ArrayList<>();
            Integer marker = null;
            do {
                final ListPartsResponse chunk = session.getClient().listParts(ListPartsRequest.builder()
                        .bucket(S3EndpointResolver.toBucketName(session.getHost(), containerService.getContainer(file)))
                        .key(upload.key())
                        .uploadId(upload.uploadId())
                        .partNumberMarker(marker).build());
                parts.addAll(chunk.parts());
                marker = Boolean.TRUE.equals(chunk.isTruncated()) ? chunk.nextPartNumberMarker() : null;
            }
            while(marker != null);
            return parts;
        }
        catch(SdkException e) {
            throw new S3ExceptionMappingService().map(MessageFormat.format("Upload {0} failed", upload.key()), e);
        }
    }

    @Override
    public void delete(final Path file, final MultipartUpload upload) throws BackgroundException {
        log.info("Delete multipart upload {}", upload.uploadId());
        try {
            session.getClient().abortMultipartUpload(AbortMultipartUploadRequest.builder()
                    .bucket(S3EndpointResolver.toBucketName(session.getHost(), containerService.getContainer(file)))
                    .key(upload.key())
                    .uploadId(upload.uploadId()).build());
        }
        catch(SdkException e) {
            throw new S3ExceptionMappingService().map("Cannot delete {0}", e, file);
        }
    }
}
