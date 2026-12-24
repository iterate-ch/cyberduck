package ch.cyberduck.core.pcloud;

/*
 * Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.http.AbstractHttpWriteFeature;
import ch.cyberduck.core.http.DelayedHttpEntityCallable;
import ch.cyberduck.core.http.HttpResponseOutputStream;
import ch.cyberduck.core.pcloud.model.PcloudMetadata;
import ch.cyberduck.core.pcloud.model.PcloudUploadResponse;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.io.output.NullOutputStream;
import org.apache.http.HttpEntity;
import org.apache.http.client.methods.HttpEntityEnclosingRequestBase;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpPut;
import org.apache.http.client.utils.URIBuilder;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.mime.MultipartEntityBuilder;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.EnumSet;

/**
 * Upload with file contents as request body. Existing files are overwritten and kept as revision.
 *
 * @see <a href="https://docs.pcloud.com/methods/file/uploadfile.html">uploadfile</a>
 */
public class PcloudWriteFeature extends AbstractHttpWriteFeature<PcloudMetadata> {
    private static final Logger log = LogManager.getLogger(PcloudWriteFeature.class);

    private final PcloudSession session;
    private final PcloudFileidProvider fileid;

    public PcloudWriteFeature(final PcloudSession session, final PcloudFileidProvider fileid) {
        super(session.getHost(), new PcloudAttributesFinderFeature(session, fileid));
        this.session = session;
        this.fileid = fileid;
    }

    @Override
    public HttpResponseOutputStream<PcloudMetadata> write(final Path file, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
        // Fail early for missing parent folder before opening the stream
        final String folderid = fileid.getNumericId(file.getParent());
        final DelayedHttpEntityCallable<PcloudMetadata> command = new DelayedHttpEntityCallable<PcloudMetadata>(file) {
            @Override
            public PcloudMetadata call(final HttpEntity entity) throws BackgroundException {
                try {
                    final PcloudApiClient client = new PcloudApiClient(session);
                    final URIBuilder builder = client.builder("uploadfile")
                            .addParameter("folderid", folderid)
                            .addParameter("filename", file.getName())
                            // Do not save partially uploaded files on failure
                            .addParameter("nopartial", "1");
                    if(null != status.getModified()) {
                        builder.addParameter("mtime", String.valueOf(status.getModified() / 1000L));
                        if(null != status.getCreated()) {
                            // Requires mtime to be set
                            builder.addParameter("ctime", String.valueOf(status.getCreated() / 1000L));
                        }
                    }
                    final HttpEntityEnclosingRequestBase request;
                    if(0L == status.getLength()) {
                        // Wait for stream to be closed
                        entity.writeTo(NullOutputStream.INSTANCE);
                        // Zero length body is rejected with PUT
                        request = new HttpPost(PcloudApiClient.build(builder));
                        request.setEntity(MultipartEntityBuilder.create()
                                .addBinaryBody("file", new byte[0], ContentType.APPLICATION_OCTET_STREAM, file.getName()).build());
                    }
                    else {
                        request = new HttpPut(PcloudApiClient.build(builder));
                        request.setEntity(entity);
                    }
                    final PcloudUploadResponse response = client.execute(request, PcloudUploadResponse.class);
                    log.debug("Received response {} for upload of {}", response, file);
                    if(null == response.metadata || response.metadata.isEmpty()) {
                        throw new NotfoundException(file.getAbsolute());
                    }
                    final PcloudMetadata metadata = response.metadata.get(0);
                    fileid.cache(file, PcloudAttributesFinderFeature.toFileId(metadata));
                    return metadata;
                }
                catch(IOException e) {
                    throw new PcloudExceptionMappingService(fileid).map("Upload {0} failed", e, file);
                }
            }

            @Override
            public long getContentLength() {
                return status.getLength();
            }
        };
        return this.write(file, status, command);
    }

    @Override
    public EnumSet<Flags> features(final Path file) {
        return EnumSet.of(Flags.timestamp);
    }
}
