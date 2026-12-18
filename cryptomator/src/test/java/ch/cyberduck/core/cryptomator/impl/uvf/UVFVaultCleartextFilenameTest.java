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

import ch.cyberduck.core.Host;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.cryptomator.CryptoInvalidFilenameException;
import ch.cyberduck.core.vault.VaultCredentials;

import org.cryptomator.cryptolib.api.NameShortener;
import org.junit.Test;

import java.util.EnumSet;

import static org.junit.Assert.*;

/**
 * Decrypted names are untrusted input
 */
public class UVFVaultCleartextFilenameTest {

    private static final Path HOME = new Path("/vault", EnumSet.of(Path.Type.directory));

    @Test
    public void testDecrypt() throws Exception {
        final NullSession session = new NullSession(new Host(new TestProtocol()));
        final UVFVault vault = new MemoryUVFVault(HOME, MemoryUVFVault.metadata(NameShortener.DISABLED)) {
            @Override
            protected boolean isValidCleartextFilename(final String filename) {
                return super.isValidCleartextFilename(filename) && !"invalid".equals(filename);
            }
        };
        vault.load(session, new DefaultUVFVaultMetadataProvider(new VaultCredentials(MemoryUVFVault.PASSPHRASE)));
        try {
            final Path parent = vault.encrypt(session, HOME);
            final Path valid = new Path(parent, vault.getDirectoryProvider().toEncrypted(session, HOME, "valid", EnumSet.of(Path.Type.file)),
                    EnumSet.of(Path.Type.file, Path.Type.encrypted));
            assertEquals(new Path(HOME, "valid", EnumSet.of(Path.Type.file)), vault.decrypt(session, valid));
            final Path invalid = new Path(parent, vault.getDirectoryProvider().toEncrypted(session, HOME, "invalid", EnumSet.of(Path.Type.file)),
                    EnumSet.of(Path.Type.file, Path.Type.encrypted));
            try {
                vault.decrypt(session, invalid);
                fail();
            }
            catch(CryptoInvalidFilenameException e) {
                assertEquals(invalid, e.getFile());
            }
        }
        finally {
            vault.close();
        }
    }
}
