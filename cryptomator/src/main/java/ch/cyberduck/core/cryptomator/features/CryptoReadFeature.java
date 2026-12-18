package ch.cyberduck.core.cryptomator.features;

/*
 * Copyright (c) 2002-2017 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DefaultIOExceptionMappingService;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.cryptomator.AbstractVault;
import ch.cyberduck.core.cryptomator.CryptoInputStream;
import ch.cyberduck.core.cryptomator.CryptoTransferStatus;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Read;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.io.IOUtils;
import org.cryptomator.cryptolib.api.VaultFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

public class CryptoReadFeature implements Read {

    private final Session<?> session;
    private final Read proxy;
    private final AbstractVault vault;

    public CryptoReadFeature(final Session<?> session, final Read proxy, final AbstractVault vault) {
        this.session = session;
        this.proxy = proxy;
        this.vault = vault;
    }

    @Override
    public InputStream read(final Path file, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
        try {
            // Header
            final TransferStatus headerStatus = new TransferStatus(status);
            headerStatus.setOffset(0);
            final InputStream in = proxy.read(vault.encrypt(session, file), headerStatus.setLength(status.isAppend() ?
                vault.getHeaderSize() :
                vault.toCiphertextSize(0L, status.getLength())), callback);
            final VaultFile header;
            try {
                final ByteBuffer headerBuffer = ByteBuffer.allocate(vault.getHeaderSize());
                IOUtils.read(in, headerBuffer.array());
                header = vault.openFile(headerBuffer);
            }
            catch(IOException | BackgroundException e) {
                // Release connection when failing to read or decrypt file header
                IOUtils.closeQuietly(in);
                throw e;
            }
            if(status.isAppend()) {
                IOUtils.closeQuietly(in);
                final TransferStatus s = new TransferStatus(status).setLength(-1L);
                s.setOffset(this.align(status.getOffset()));
                final InputStream ciphertext;
                try {
                    ciphertext = proxy.read(vault.encrypt(session, file), s, callback);
                }
                catch(BackgroundException e) {
                    // Destroy file key
                    header.close();
                    throw e;
                }
                final CryptoInputStream crypto = new CryptoInputStream(ciphertext, vault, header, this.chunk(status.getOffset()),
                        this.end(status, this.position(status.getOffset())));
                try {
                    crypto.skip(this.position(status.getOffset()));
                }
                catch(IOException e) {
                    // Closes ciphertext and file
                    IOUtils.closeQuietly(crypto);
                    throw e;
                }
                return crypto;
            }
            else {
                return new CryptoInputStream(in, vault, header, vault.chunkIndex(status.getOffset()), this.end(status, 0L));
            }
        }
        catch(IOException e) {
            throw new DefaultIOExceptionMappingService().map(e);
        }
    }

    /**
     * @param status   Read status
     * @param position Cleartext bytes skipped at the beginning of the stream
     * @return Position of the end of the file in the stream or unknown if the read ends before the end of the file
     */
    protected long end(final TransferStatus status, final long position) {
        if(TransferStatus.UNKNOWN_LENGTH == status.getLength()) {
            // Read until end of ciphertext
            return TransferStatus.UNKNOWN_LENGTH;
        }
        if(!CryptoTransferStatus.isLastSegment(status)) {
            return TransferStatus.UNKNOWN_LENGTH;
        }
        return position + status.getLength();
    }

    protected long chunk(final long offset) {
        return vault.chunkIndex(offset);
    }

    protected long align(final long offset) {
        return vault.getHeaderSize() + this.chunk(offset) * vault.getCiphertextChunkSize();
    }

    protected long position(final long offset) {
        return offset % vault.getCleartextChunkSize();
    }

    @Override
    public boolean offset(final Path file) throws BackgroundException {
        return proxy.offset(file);
    }

    @Override
    public void preflight(final Path file) throws BackgroundException {
        proxy.preflight(vault.encrypt(session, file));
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("CryptoReadFeature{");
        sb.append("proxy=").append(proxy);
        sb.append('}');
        return sb.toString();
    }
}
