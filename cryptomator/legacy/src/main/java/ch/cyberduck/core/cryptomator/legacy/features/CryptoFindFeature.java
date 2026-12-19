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

import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.MemoryListProgressListener;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.cryptomator.legacy.CryptomatorVault;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Find;
import ch.cyberduck.core.vault.DecryptingListProgressListener;

public class CryptoFindFeature implements Find {

    private final Session<?> session;
    private final Find delegate;
    private final CryptomatorVault vault;

    public CryptoFindFeature(final Session<?> session, final Find delegate, final CryptomatorVault vault) {
        this.session = session;
        this.delegate = delegate;
        this.vault = vault;
    }

    @Override
    public boolean find(final Path file, final ListProgressListener listener) throws BackgroundException {
        final MemoryListProgressListener memory = new MemoryListProgressListener();
        // Fetch with any directory listing stored in memory encrypted
        final Path encrypted;
        try {
            encrypted = vault.encrypt(session, file, true);
        }
        catch(NotfoundException e) {
            return false;
        }
        final boolean found = delegate.find(encrypted, memory);
        final Path directory = file.getParent();
        // Decrypt directory listing and forward to proxy
        new DecryptingListProgressListener(session, vault, directory, listener).chunk(directory, memory.getContents());
        return found;
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("CryptoFindFeature{");
        sb.append("delegate=").append(delegate);
        sb.append('}');
        return sb.toString();
    }
}
