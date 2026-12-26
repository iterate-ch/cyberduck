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

import ch.cyberduck.core.Host;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.s3.S3AccessControlListFeature;
import ch.cyberduck.core.s3.S3EndpointResolver;
import ch.cyberduck.core.s3.S3PathContainerService;
import ch.cyberduck.core.s3.S3RequestSigner;
import ch.cyberduck.core.s3.S3WriteFeature;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.lang3.StringUtils;

import java.util.EnumSet;

import software.amazon.awssdk.services.s3.model.PutObjectRequest;

public class SpectraWriteFeature extends S3WriteFeature {

    private final Host host;
    private final PathContainerService containerService;

    public SpectraWriteFeature(final SpectraSession session) {
        super(session, new S3AccessControlListFeature(session));
        this.host = session.getHost();
        this.containerService = new S3PathContainerService(session.getHost());
    }

    /**
     * Add default metadata. Do not add checksum as object metadata must remain constant for all chunks.
     */
    @Override
    protected PutObjectRequest getDetails(final Path file, final TransferStatus status) {
        final PutObjectRequest.Builder object = PutObjectRequest.builder()
                .bucket(S3EndpointResolver.toBucketName(host, containerService.getContainer(file)))
                .key(containerService.getKey(file))
                .contentType(StringUtils.trimToNull(status.getMime()))
                .overrideConfiguration(configuration -> configuration.putHeader(S3RequestSigner.X_AMZ_CONTENT_SHA256, S3RequestSigner.UNSIGNED_PAYLOAD));
        final Checksum checksum = status.getChecksum();
        switch(checksum.algorithm) {
            case md5:
                // Set checksum only without additional metadata as metadata must remain constant for all chunks
                object.contentMD5(checksum.base64);
                break;
        }
        return object.build();
    }

    @Override
    public EnumSet<Flags> features(final Path file) {
        return EnumSet.of(Flags.mime);
    }

}
