package ch.cyberduck.core.cryptomator.impl.uvf;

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

import ch.cyberduck.core.DisabledPasswordStore;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.cryptomator.random.FastSecureRandomProvider;

import org.cryptomator.cryptolib.api.UvfKeyEncryptionKey;
import org.cryptomator.cryptolib.api.UvfRecoveryKey;
import org.cryptomator.cryptolib.api.UvfUnlockedVault;

/**
 * Vault in Universal Vault Format loaded from vault metadata in memory with seed pins not saved
 */
public class MemoryUVFVault extends UVFVault {

    /**
     * Passphrase of vault metadata created with {@link #metadata(int)}
     */
    public static final String PASSPHRASE = "test";

    private final byte[] metadata;

    /**
     * @param metadata Contents of vault.uvf
     */
    public MemoryUVFVault(final Path home, final byte[] metadata) {
        super(home, new UVFSeedPins(new DisabledPasswordStore()));
        this.metadata = metadata;
    }

    @Override
    protected byte[] readMetadata(final Session<?> session) {
        return metadata;
    }

    /**
     * @param threshold Name shortening threshold or {@link org.cryptomator.cryptolib.api.NameShortener#DISABLED}
     * @return Contents of vault.uvf for new vault protected with {@link #PASSPHRASE}
     */
    public static byte[] metadata(final int threshold) {
        final UvfUnlockedVault vault = UvfUnlockedVault.create(FastSecureRandomProvider.get().provide(),
                UvfKeyEncryptionKey.password(PASSPHRASE), UvfRecoveryKey.generate(FastSecureRandomProvider.get().provide()), threshold);
        try {
            return vault.serializeConfig();
        }
        finally {
            vault.destroy();
        }
    }
}
