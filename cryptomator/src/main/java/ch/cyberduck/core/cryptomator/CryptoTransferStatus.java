package ch.cyberduck.core.cryptomator;

/*
 * Copyright (c) 2002-2023 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Vault;
import ch.cyberduck.core.io.StreamCancelation;
import ch.cyberduck.core.io.StreamProgress;
import ch.cyberduck.core.transfer.ProxyTransferStatus;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class CryptoTransferStatus extends ProxyTransferStatus implements StreamCancelation, StreamProgress {
    private static final Logger log = LogManager.getLogger(CryptoTransferStatus.class);

    private final Vault vault;
    private final Path file;

    public CryptoTransferStatus(final Vault vault, final Path file, final TransferStatus proxy) {
        super(proxy);
        this.vault = vault;
        this.file = file;
        if(vault instanceof AbstractVault) {
            final AbstractVault cryptomator = (AbstractVault) vault;
            validateSegment(cryptomator, proxy);
            // Segments must start at the beginning of a chunk. Trailing empty chunk only for last segment
            this.setLength(cryptomator.toCiphertextSize(proxy.getOffset(), proxy.getLength(), isLastSegment(proxy)))
                    .setOffset(cryptomator.toCiphertextOffset(proxy.getOffset()));
        }
        else {
            this.setLength(vault.toCiphertextSize(proxy.getOffset(), proxy.getLength()))
                    // Assume single chunk upload
                    .setOffset(0L == proxy.getOffset() ? 0L : vault.toCiphertextSize(0L, proxy.getOffset()));
        }
        this.setMime(null);
        if(proxy.isSegment()) {
            // Retrieve plaintext overall status
            final TransferStatus plaintext = proxy.getParent();
            // Set ciphertext overall status attached in CryptoUploadFeature
            this.setParent(plaintext.getParent());
        }
        else {
            // Ciphertext status is overall status
            this.setParent(null);
        }
    }

    /**
     * @param status Cleartext transfer status
     * @return False for a segment that is followed by other segments of the same file
     */
    public static boolean isLastSegment(final TransferStatus status) {
        if(!status.isSegment()) {
            return true;
        }
        final TransferStatus overall = status.getParent();
        if(null == overall || TransferStatus.UNKNOWN_LENGTH == overall.getLength() || TransferStatus.UNKNOWN_LENGTH == status.getLength()) {
            return true;
        }
        return status.getOffset() + status.getLength() >= overall.getOffset() + overall.getLength();
    }

    /**
     * Chunks are encrypted independently for each segment
     *
     * @param vault  Vault with chunk size
     * @param status Cleartext status
     * @throws IllegalArgumentException Segment does not start at the beginning of a chunk or segment other than last
     *                                  segment does not end at the end of a chunk
     */
    private static void validateSegment(final AbstractVault vault, final TransferStatus status) {
        if(!status.isSegment()) {
            return;
        }
        final int chunk = vault.getCleartextChunkSize();
        if(status.getOffset() % chunk != 0) {
            throw new IllegalArgumentException(String.format("Offset %d of segment not aligned to chunk size %d", status.getOffset(), chunk));
        }
        if(!isLastSegment(status) && status.getLength() % chunk != 0) {
            throw new IllegalArgumentException(String.format("Length %d of segment not aligned to chunk size %d", status.getLength(), chunk));
        }
    }

    @Override
    public TransferStatus setResponse(final PathAttributes attributes) {
        try {
            if(this.isSegment()) {
                // Response for a segment only has ciphertext of a part of the file without header and trailing chunk
                attributes.setSize(TransferStatus.UNKNOWN_LENGTH);
            }
            else {
                attributes.setSize(vault.toCleartextSize(0L, attributes.getSize()));
            }
            attributes.setDisplayname(null);
            if(file.getType().contains(Path.Type.vault)) {
                attributes.setVaultVersion(vault.getVersion());
            }
            super.setResponse(attributes);
        }
        catch(BackgroundException e) {
            log.warn("Failure {} translating file size from response {}", e, attributes);
        }
        return this;
    }
}
