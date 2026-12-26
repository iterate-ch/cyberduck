/*
 * Copyright (c) 2015-2016 Spectra Logic Corporation. All rights reserved.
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

package ch.cyberduck.core.spectra;

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Read;
import ch.cyberduck.core.s3.S3EndpointResolver;
import ch.cyberduck.core.s3.S3ExceptionMappingService;
import ch.cyberduck.core.s3.S3PathContainerService;
import ch.cyberduck.core.s3.S3ResponseInputStream;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferStatus;

import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;

public class SpectraReadFeature implements Read {

    private final PathContainerService containerService;
    private final SpectraSession session;
    private final SpectraBulkService bulk;

    public SpectraReadFeature(final SpectraSession session) {
        this(session, new SpectraBulkService(session));
    }

    public SpectraReadFeature(final SpectraSession session, final SpectraBulkService bulk) {
        this.session = session;
        this.bulk = bulk;
        this.containerService = new S3PathContainerService(session.getHost());
    }

    @Override
    public InputStream read(final Path file, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
        // Make sure file is available in cache
        final List<TransferStatus> chunks = bulk.query(Transfer.Type.download, file, status);
        // Sort chunks by offset
        chunks.sort(Comparator.comparingLong(TransferStatus::getOffset));
        final List<LazyInputStream> streams = new ArrayList<>();
        for(TransferStatus chunk : chunks) {
            final LazyInputStream in = new LazyInputStream(new LazyInputStream.OpenCallback() {
                @Override
                public InputStream open() throws IOException {
                    try {
                        return new S3ResponseInputStream(session.getClient().getObject(GetObjectRequest.builder()
                                .bucket(S3EndpointResolver.toBucketName(session.getHost(), containerService.getContainer(file)))
                                .key(containerService.getKey(file))
                                .versionId(file.attributes().getVersionId())
                                .overrideConfiguration(configuration -> chunk.getParameters().forEach(
                                        (name, value) -> configuration.putRawQueryParameter(name, value.toString()))).build(), ResponseTransformer.toInputStream()), chunk);
                    }
                    catch(SdkException e) {
                        final BackgroundException failure = new S3ExceptionMappingService().map("Download {0} failed", e, file);
                        throw new IOException(failure.getDetail(), failure);
                    }
                }
            });
            streams.add(in);
        }
        // Concatenate streams
        return new SequenceInputStream(Collections.enumeration(streams));
    }

    @Override
    public EnumSet<Flags> features(final Path file) {
        return EnumSet.noneOf(Flags.class);
    }
}
