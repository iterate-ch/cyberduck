package ch.cyberduck.core.cryptomator.features;

/*
 * Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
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
import ch.cyberduck.core.DisabledConnectionCallback;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.cryptomator.CryptoDirectory;
import ch.cyberduck.core.cryptomator.impl.v8.CryptomatorVault;
import ch.cyberduck.core.cryptomator.impl.v8.CryptomatorVaultTest;
import ch.cyberduck.core.cryptomator.impl.v8.MasterkeyVaultMetadataProvider;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Move;
import ch.cyberduck.core.features.Read;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.vault.VaultCredentials;

import org.apache.commons.io.IOUtils;
import org.cryptomator.cryptolib.api.CryptorProvider;
import org.junit.Test;

import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.EnumSet;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;

public class CryptoMoveFeatureTest {

    @Test
    public void testMoveDirectoryInvalidatesMissingTarget() throws Exception {
        final AtomicReference<String> directoryId = new AtomicReference<>();
        final NullSession session = createSession(directoryId);
        final CryptomatorVault vault = createVault(session);
        final CryptoDirectory provider = vault.getDirectoryProvider();
        final Path source = new Path("/vault/a", EnumSet.of(Path.Type.directory));
        final Path target = new Path("/vault/b", EnumSet.of(Path.Type.directory));
        // Lookup of target prior to move caches missing directory ID
        assertThrows(NotfoundException.class, () -> provider.getDirectoryId(session, target));
        // Directory metadata of moved folder is now found at target
        directoryId.set("a");
        move(session, vault, source, target);
        assertNotNull(provider.getDirectoryId(session, target));
    }

    @Test
    public void testMoveDirectoryInvalidatesDescendantsOfSource() throws Exception {
        final AtomicReference<String> directoryId = new AtomicReference<>("x");
        final NullSession session = createSession(directoryId);
        final CryptomatorVault vault = createVault(session);
        final CryptoDirectory provider = vault.getDirectoryProvider();
        final Path source = new Path("/vault/a", EnumSet.of(Path.Type.directory));
        final Path target = new Path("/vault/b", EnumSet.of(Path.Type.directory));
        final Path child = new Path(source, "x", EnumSet.of(Path.Type.directory));
        assertNotNull(provider.getDirectoryId(session, child));
        // No directory metadata left at source after move
        directoryId.set(null);
        move(session, vault, source, target);
        // Must not return directory ID of moved child for its previous path
        assertThrows(NotfoundException.class, () -> provider.getDirectoryId(session, child));
    }

    private static void move(final NullSession session, final CryptomatorVault vault, final Path source, final Path target) throws BackgroundException {
        new CryptoMoveFeature(session, new Move() {
            @Override
            public Path move(final Path file, final Path renamed, final TransferStatus status, final Delete.Callback delete, final ConnectionCallback prompt) {
                return renamed;
            }
        }, vault).move(source, target, new TransferStatus(), new Delete.DisabledCallback(), new DisabledConnectionCallback());
    }

    private static CryptomatorVault createVault(final NullSession session) throws BackgroundException {
        final CryptomatorVault vault = new CryptomatorVault(new Path("/vault", EnumSet.of(Path.Type.directory)));
        vault.load(session, new MasterkeyVaultMetadataProvider(new VaultCredentials("vault123")));
        return vault;
    }

    /**
     * @param directoryId Content returned for any directory metadata file or not found when null
     */
    public static NullSession createSession(final AtomicReference<String> directoryId) {
        return new NullSession(new Host(new TestProtocol())) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Read.class) {
                    return (T) new Read() {
                        @Override
                        public InputStream read(final Path file, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
                            final String masterKey = "{\n" +
                                    "  \"version\": 8,\n" +
                                    "  \"scryptSalt\": \"RVAAirkArDU=\",\n" +
                                    "  \"scryptCostParam\": 32768,\n" +
                                    "  \"scryptBlockSize\": 8,\n" +
                                    "  \"primaryMasterKey\": \"+03NkJNWVsJ9Tb1CTpKhXyfINzjDirFFI+iJLOWIOySyxB+abpx34Q==\",\n" +
                                    "  \"hmacMasterKey\": \"aMoDtn7Y6kIXxyHo2zl47p5jCYTlRnfx3l3AMgULmIDSYAxVAraSgg==\",\n" +
                                    "  \"versionMac\": \"FzirA8UhwCmS5RsC4JvxbO+ZBxaCbIkzqD2Ocagd+A8=\"\n" +
                                    "}";
                            if("masterkey.cryptomator".equals(file.getName())) {
                                return IOUtils.toInputStream(masterKey, Charset.defaultCharset());
                            }
                            if("vault.cryptomator".equals(file.getName())) {
                                return IOUtils.toInputStream(CryptomatorVaultTest.createJWT(masterKey, CryptomatorVault.VAULT_VERSION, CryptorProvider.Scheme.SIV_GCM, "vault123"), Charset.defaultCharset());
                            }
                            if("dir.c9r".equals(file.getName()) && directoryId.get() != null) {
                                return IOUtils.toInputStream(directoryId.get(), Charset.defaultCharset());
                            }
                            throw new NotfoundException(String.format("%s not found", file.getName()));
                        }

                        @Override
                        public boolean offset(final Path file) {
                            return false;
                        }
                    };
                }
                return super._getFeature(type);
            }
        };
    }
}
