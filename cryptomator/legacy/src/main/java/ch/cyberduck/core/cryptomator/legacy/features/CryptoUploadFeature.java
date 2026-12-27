package ch.cyberduck.core.cryptomator.legacy.features;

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
import ch.cyberduck.core.Local;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.cryptomator.CryptoTransferStatus;
import ch.cyberduck.core.cryptomator.legacy.CryptomatorVault;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Upload;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.io.BandwidthThrottle;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.io.ChecksumCompute;
import ch.cyberduck.core.io.ChecksumComputeFactory;
import ch.cyberduck.core.io.HashAlgorithm;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.transfer.TransferStatus;

import java.io.InputStream;
import java.security.MessageDigest;
import java.util.EnumSet;

public class CryptoUploadFeature<Reply> implements Upload<Reply> {

    private final Session<?> session;
    private final Upload<Reply> proxy;
    private final CryptomatorVault cryptomator;

    public CryptoUploadFeature(final Session<?> session, final Upload<Reply> delegate, final CryptomatorVault cryptomator) {
        this.session = session;
        this.proxy = delegate;
        this.cryptomator = cryptomator;
    }

    @Override
    public Reply upload(final Write<Reply> write, final Path file, final Local local, final BandwidthThrottle throttle, final ProgressListener progress, final StreamListener listener, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
        // Segments are encrypted independently and must contain whole chunks
        status.setSegmentAlignment(cryptomator.getFileContentCryptor().cleartextChunkSize());
        return proxy.upload(write, cryptomator.encrypt(session, file), local, throttle, progress, listener, status.setParent(new CryptoTransferStatus(cryptomator, file, status) {
            @Override
            public Checksum compute(final InputStream local, final HashAlgorithm algorithm, final TransferStatus segment) throws BackgroundException {
                // Checksum of the content after it is encrypted
                return new CryptoChecksumCompute(ChecksumComputeFactory.get(algorithm), cryptomator).compute(local, segment);
            }

            @Override
            public MessageDigest digest(final HashAlgorithm algorithm) {
                // Digest is applied by the write feature to the encrypted content
                return null;
            }
        }), callback);
    }

    /**
     * Resuming an upload is not supported. The content of the existing file is encrypted with the key of its file
     * header, which is not known to a new transfer, and appending requires offsets aligned to chunk boundaries.
     *
     * @return Always override existing file
     */
    @Override
    public Write.Append append(final Path file, final TransferStatus status) throws BackgroundException {
        return Upload.super.append(file, status);
    }

    @Override
    public ChecksumCompute checksum(final Path file, final TransferStatus status) {
        if(file.isDirectory()) {
            return proxy.checksum(file, status);
        }
        return new CryptoChecksumCompute(proxy.checksum(file, status), cryptomator);
    }

    @Override
    public EnumSet<Flags> features(final Path file, final TransferStatus status) throws BackgroundException {
        return proxy.features(file, status);
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("CryptoUploadFeature{");
        sb.append("proxy=").append(proxy);
        sb.append('}');
        return sb.toString();
    }
}
