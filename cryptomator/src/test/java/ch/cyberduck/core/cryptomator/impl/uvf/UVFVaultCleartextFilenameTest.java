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

import ch.cyberduck.core.Factory;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.cryptomator.CryptoAuthenticationException;
import ch.cyberduck.core.cryptomator.CryptoInvalidFilenameException;
import ch.cyberduck.core.vault.VaultCredentials;

import org.cryptomator.cryptolib.api.NameShortener;
import org.junit.Test;

import java.util.EnumSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assume.assumeTrue;

/**
 * Decrypted names are untrusted input
 */
public class UVFVaultCleartextFilenameTest {

    private static final Path HOME = new Path("/vault", EnumSet.of(Path.Type.directory));

    @Test
    public void testDecrypt() throws Exception {
        assertEquals(new Path(HOME, "valid", EnumSet.of(Path.Type.file)), decrypt("valid"));
        // Rejected by cryptolib on all platforms
        assertThrows(CryptoAuthenticationException.class, () -> decrypt("../file"));
    }

    @Test
    public void testDecryptInvalidOnWindows() throws Exception {
        assumeTrue(Factory.Platform.getDefault().equals(Factory.Platform.Name.windows));
        assertThrows(CryptoInvalidFilenameException.class, () -> decrypt("file:stream"));
    }

    private static Path decrypt(final String filename) throws Exception {
        final NullSession session = new NullSession(new Host(new TestProtocol()));
        final UVFVault vault = new MemoryUVFVault(HOME, MemoryUVFVault.metadata(NameShortener.DISABLED));
        vault.load(session, new DefaultUVFVaultMetadataProvider(new VaultCredentials(MemoryUVFVault.PASSPHRASE)));
        try {
            return vault.decrypt(session, new Path(vault.encrypt(session, HOME),
                    vault.getDirectoryProvider().toEncrypted(session, HOME, filename, EnumSet.of(Path.Type.file)),
                    EnumSet.of(Path.Type.file, Path.Type.encrypted)));
        }
        finally {
            vault.close();
        }
    }
}
