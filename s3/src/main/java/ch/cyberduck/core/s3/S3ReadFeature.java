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
 * Bug fixes, suggestions and comments should be sent to:
 * feedback@cyberduck.ch
 */

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Read;
import ch.cyberduck.core.http.HttpRange;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.io.input.NullInputStream;
import org.apache.http.HttpStatus;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.InputStream;

import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;

public class S3ReadFeature implements Read {
    private static final Logger log = LogManager.getLogger(S3ReadFeature.class);

    private final PathContainerService containerService;
    private final S3Session session;

    public S3ReadFeature(final S3Session session) {
        this.session = session;
        this.containerService = new S3PathContainerService(session.getHost());
    }

    @Override
    public InputStream read(final Path file, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
        try {
            if(file.getType().contains(Path.Type.upload)) {
                return new NullInputStream(0L);
            }
            final HttpRange range = HttpRange.withStatus(status);
            final GetObjectRequest.Builder request = GetObjectRequest.builder()
                    .bucket(S3EndpointResolver.toBucketName(session.getHost(), containerService.getContainer(file)))
                    .key(containerService.getKey(file))
                    .versionId(file.attributes().getVersionId());
            if(status.isAppend()) {
                final String header;
                if(TransferStatus.UNKNOWN_LENGTH == range.getEnd()) {
                    header = String.format("bytes=%d-", range.getStart());
                }
                else {
                    header = String.format("bytes=%d-%d", range.getStart(), range.getEnd());
                }
                log.debug("Add range header {} for file {}", header, file);
                request.range(header);
            }
            return new S3ResponseInputStream(session.getClient().getObject(request.build(), ResponseTransformer.toInputStream()), status);
        }
        catch(SdkException e) {
            if(e instanceof AwsServiceException && ((AwsServiceException) e).statusCode() == HttpStatus.SC_REQUESTED_RANGE_NOT_SATISFIABLE) {
                // Offset beyond length of file. File may be shorter on server than expected
                log.warn("Return EOF for range not satisfiable with offset {} for file {}", status.getOffset(), file);
                return new NullInputStream(0L);
            }
            throw new S3ExceptionMappingService().map("Download {0} failed", e, file);
        }
    }
}
