package ch.cyberduck.core.cryptomator.features;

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
import ch.cyberduck.core.Host;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.cryptomator.impl.uvf.DefaultUVFVaultMetadataProvider;
import ch.cyberduck.core.cryptomator.impl.uvf.UVFSeedPins;
import ch.cyberduck.core.cryptomator.impl.uvf.UVFVault;
import ch.cyberduck.core.cryptomator.random.FastSecureRandomProvider;
import ch.cyberduck.core.exception.InvalidFilenameException;
import ch.cyberduck.core.vault.VaultCredentials;

import org.apache.commons.lang3.StringUtils;
import org.cryptomator.cryptolib.api.UvfKeyEncryptionKey;
import org.cryptomator.cryptolib.api.UvfRecoveryKey;
import org.cryptomator.cryptolib.api.UvfUnlockedVault;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.EnumSet;
import java.util.Optional;

/**
 * Reject names hidden when listing the vault or exceeding the name shortening threshold before creating any metadata
 */
public class CryptoPreflightFilenameTest {

    private static final String INVALID = ".";
    private static final String TOO_LONG = StringUtils.repeat("a", 200);

    private final NullSession session = new NullSession(new Host(new TestProtocol()));
    private final Path home = new Path("/vault", EnumSet.of(Path.Type.directory));
    private UVFVault vault;

    @Before
    public void unlock() throws Exception {
        // Name shortening enabled to reject names exceeding the threshold
        final UvfUnlockedVault fixture = UvfUnlockedVault.create(FastSecureRandomProvider.get().provide(),
                UvfKeyEncryptionKey.password("test"), UvfRecoveryKey.generate(FastSecureRandomProvider.get().provide()), 220);
        final byte[] metadata = fixture.serializeConfig();
        fixture.destroy();
        vault = new UVFVault(home, new UVFSeedPins(new DisabledPasswordStore())) {
            @Override
            protected byte[] readMetadata(final Session<?> session) {
                return metadata;
            }
        };
        vault.load(session, new DefaultUVFVaultMetadataProvider(new VaultCredentials("test")));
    }

    @After
    public void close() {
        vault.close();
    }

    @Test(expected = InvalidFilenameException.class)
    public void testDirectoryInvalidName() throws Exception {
        new CryptoDirectoryFeature<>(session, null, vault).preflight(home, Optional.of(INVALID));
    }

    @Test(expected = InvalidFilenameException.class)
    public void testDirectoryNameTooLong() throws Exception {
        new CryptoDirectoryFeature<>(session, null, vault).preflight(home, Optional.of(TOO_LONG));
    }

    @Test(expected = InvalidFilenameException.class)
    public void testCopyInvalidName() throws Exception {
        new CryptoCopyFeature(session, null, vault).preflight(new Path(home, "f", EnumSet.of(Path.Type.file)),
                Optional.of(new Path(home, INVALID, EnumSet.of(Path.Type.file))));
    }

    @Test(expected = InvalidFilenameException.class)
    public void testCopyNameTooLong() throws Exception {
        new CryptoCopyFeature(session, null, vault).preflight(new Path(home, "f", EnumSet.of(Path.Type.file)),
                Optional.of(new Path(home, TOO_LONG, EnumSet.of(Path.Type.file))));
    }
}
