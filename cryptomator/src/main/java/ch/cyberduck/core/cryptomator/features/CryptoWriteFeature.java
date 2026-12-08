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
import ch.cyberduck.core.cryptomator.CryptoOutputStream;
import ch.cyberduck.core.cryptomator.CryptoTransferStatus;
import ch.cyberduck.core.cryptomator.random.RandomNonceGenerator;
import ch.cyberduck.core.cryptomator.random.RotatingNonceGenerator;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.io.ChecksumCompute;
import ch.cyberduck.core.io.ChecksumComputeFactory;
import ch.cyberduck.core.io.StatusOutputStream;
import ch.cyberduck.core.random.NonceGenerator;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.cryptomator.cryptolib.api.FileHeader;

import java.io.IOException;
import java.io.OutputStream;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.util.EnumSet;

public class CryptoWriteFeature<Reply> implements Write<Reply> {
    private static final Logger log = LogManager.getLogger(CryptoWriteFeature.class);

    private final Session<?> session;
    private final Write<Reply> proxy;
    private final AbstractVault vault;

    public CryptoWriteFeature(final Session<?> session, final Write<Reply> proxy, final AbstractVault vault) {
        this.session = session;
        this.proxy = proxy;
        this.vault = vault;
    }

    @Override
    public StatusOutputStream<Reply> write(final Path file, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
        try {
            if(file.isDirectory()) {
                // When creating directory placeholder files, no content must be added
                return proxy.write(vault.encrypt(session, file), status, callback);
            }
            if(null == status.getHeader()) {
                final FileHeader header = vault.getFileHeaderCryptor().create();
                status.setHeader(vault.getFileHeaderCryptor().encryptHeader(header));
            }
            if(null == status.getNonces()) {
                final NonceGenerator nonces = status.getLength() == TransferStatus.UNKNOWN_LENGTH ?
                        new RandomNonceGenerator(vault.getNonceSize()) :
                        new RotatingNonceGenerator(vault.getNonceSize(), vault.numberOfChunks(status.getLength()));
                log.debug("Using {}", nonces);
                status.setNonces(nonces);
            }
            // Segment paths are derived from the already encrypted file path by the upload feature
            final Path target = status.isSegment() ? file : vault.encrypt(session, file);
            final StatusOutputStream<Reply> stream = proxy.write(target,
                    new CryptoTransferStatus(vault, file, status), callback);
            // The checksum must be calculated for the encrypted content sent to the server and not for the content
            // read from the local file. Therefore the digest is applied here, below encryption.
            final MessageDigest digest = status.isVerify() ? ChecksumComputeFactory.get(status.getVerify()).digest() : null;
            final OutputStream ciphertext = null == digest ? stream : new DigestOutputStream(stream, digest);
            if(status.getOffset() == 0L) {
                ciphertext.write(status.getHeader().array());
            }
            return new StatusOutputStream<Reply>(new CryptoOutputStream(ciphertext,
                    vault.getFileContentCryptor(), vault.getFileHeaderCryptor().decryptHeader(status.getHeader()),
                    status.getNonces(), vault.numberOfChunks(status.getOffset()))) {
                // Digest can only be completed once. Cleared when the stream is closed.
                private MessageDigest pending = digest;

                @Override
                public void close() throws IOException {
                    super.close();
                    if(pending != null) {
                        status.setDigest(new Checksum(status.getVerify(), pending.digest()));
                        pending = null;
                    }
                }

                @Override
                public Reply getStatus() throws BackgroundException {
                    return stream.getStatus();
                }
            };
        }
        catch(IOException e) {
            throw new DefaultIOExceptionMappingService().map(e);
        }
    }

    /**
     * @return Features of proxy without support for random writes, which requires the file header of the existing
     * file and offsets aligned to chunk boundaries
     */
    @Override
    public EnumSet<Flags> features(final Path file) {
        final EnumSet<Flags> features = EnumSet.copyOf(proxy.features(file));
        features.remove(Flags.random);
        return features;
    }

    @Override
    public void preflight(final Path file) throws BackgroundException {
        proxy.preflight(vault.encrypt(session, file));
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("CryptoWriteFeature{");
        sb.append("proxy=").append(proxy);
        sb.append('}');
        return sb.toString();
    }
}
