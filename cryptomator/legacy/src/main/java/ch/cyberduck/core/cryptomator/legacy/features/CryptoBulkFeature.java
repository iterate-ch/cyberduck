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
import ch.cyberduck.core.Session;
import ch.cyberduck.core.cryptomator.legacy.CryptomatorVault;
import ch.cyberduck.core.cryptomator.random.RandomNonceGenerator;
import ch.cyberduck.core.cryptomator.random.RotatingNonceGenerator;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Bulk;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferItem;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.transfer.download.PathPriorityComparator;

import org.cryptomator.cryptolib.api.FileHeader;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CryptoBulkFeature<R> implements Bulk<R> {

    private final Session<?> session;
    private final Bulk<R> delegate;
    private final CryptomatorVault cryptomator;

    public CryptoBulkFeature(final Session<?> session, final Bulk<R> delegate, final CryptomatorVault cryptomator) {
        this.session = session;
        this.delegate = delegate;
        this.cryptomator = cryptomator;
    }

    @Override
    public R pre(final Transfer.Type type, final Map<TransferItem, TransferStatus> files, final ConnectionCallback callback) throws BackgroundException {
        final Map<TransferItem, TransferStatus> encrypted = new HashMap<>(files.size());
        final ArrayList<Map.Entry<TransferItem, TransferStatus>> sorted = new ArrayList<>(files.entrySet());
        // Sort with folder first in list
        sorted.sort(new Comparator<Map.Entry<TransferItem, TransferStatus>>() {
            @Override
            public int compare(final Map.Entry<TransferItem, TransferStatus> o1, final Map.Entry<TransferItem, TransferStatus> o2) {
                return new PathPriorityComparator().compare(o1.getKey().remote, o2.getKey().remote);
            }
        });
        for(Map.Entry<TransferItem, TransferStatus> entry : sorted) {
            final TransferItem item = this.encrypt(type, entry.getKey(), entry.getValue());
            if(null != item) {
                encrypted.put(item, entry.getValue());
            }
        }
        return delegate.pre(type, encrypted, callback);
    }

    @Override
    public void prepare(final Transfer.Type type, final TransferItem file, final TransferStatus status, final TransferStatus parent,
            final ConnectionCallback callback) throws BackgroundException {
        final TransferItem item = this.encrypt(type, file, status);
        if(null != item) {
            delegate.prepare(type, item, status, parent, callback);
        }
    }

    /**
     * Set file header and nonces for files and create directory ID for new directories to upload
     *
     * @return Item with encrypted path or null when neither file nor directory
     */
    private TransferItem encrypt(final Transfer.Type type, final TransferItem item, final TransferStatus status) throws BackgroundException {
        final Path file = item.remote;
        final Local local = item.local;
        if(file.isFile()) {
            if(null == status.getHeader()) {
                // Write header to be reused in writer
                final FileHeader header = cryptomator.getFileHeaderCryptor().create();
                status.setHeader(cryptomator.getFileHeaderCryptor().encryptHeader(header));
            }
            if(null == status.getNonces()) {
                status.setNonces(status.getLength() == TransferStatus.UNKNOWN_LENGTH ?
                        new RandomNonceGenerator(cryptomator.getNonceSize()) :
                        new RotatingNonceGenerator(cryptomator.getNonceSize(), cryptomator.numberOfChunks(status.getLength())));
            }
            return new TransferItem(cryptomator.encrypt(session, file), local);
        }
        if(file.isDirectory()) {
            if(!status.isExists()) {
                switch(type) {
                    case upload:
                        // Preset directory ID for new folders to avert lookup with not found failure in directory ID provider
                        final byte[] directoryId = cryptomator.getDirectoryProvider().createDirectoryId(file);
                        return new TransferItem(cryptomator.encrypt(session, file, directoryId, false), local);
                    default:
                        return new TransferItem(cryptomator.encrypt(session, file), local);
                }
            }
            else {
                return new TransferItem(cryptomator.encrypt(session, file), local);
            }
        }
        return null;
    }

    @Override
    public EnumSet<Flags> features(final Transfer.Type type, final List<TransferItem> roots) throws BackgroundException {
        // File header and directory identifiers set for files found while listing in #prepare
        return delegate.features(type, roots);
    }

    @Override
    public void post(final Transfer.Type type, final Map<TransferItem, TransferStatus> files, final ConnectionCallback callback) throws BackgroundException {
        final Map<TransferItem, TransferStatus> encrypted = new HashMap<>(files.size());
        for(Map.Entry<TransferItem, TransferStatus> entry : files.entrySet()) {
            final TransferStatus status = entry.getValue();
            encrypted.put(new TransferItem(cryptomator.encrypt(session, entry.getKey().remote), entry.getKey().local), status);
        }
        delegate.post(type, encrypted, callback);
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("CryptoBulkFeature{");
        sb.append("proxy=").append(delegate);
        sb.append('}');
        return sb.toString();
    }
}
