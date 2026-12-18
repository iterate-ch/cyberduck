package ch.cyberduck.core.cryptomator.impl;

/*
 * Copyright (c) 2002-2020 iterate GmbH. All rights reserved.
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
import ch.cyberduck.core.features.Read;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.vault.VaultCredentials;

import org.apache.commons.io.IOUtils;
import org.cryptomator.cryptolib.api.CipherCombo;
import org.cryptomator.cryptolib.api.VaultDirectory;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.security.SecureRandom;
import java.util.EnumSet;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class CryptoDirectoryV8ProviderTest {

    @Test(expected = NotfoundException.class)
    public void testToEncryptedInvalidArgument() throws Exception {
        final Path home = new Path("/vault", EnumSet.of(Path.Type.directory));
        final SecureRandom random = new SecureRandom();
        final NullSession session = new NullSession(new Host(new TestProtocol()));
        final CryptomatorVault vault = new CryptomatorVault(home);
        final CryptoDirectory provider = new CryptoDirectoryV8Provider(vault, new CryptoFilenameV7Provider(vault));
        provider.toEncrypted(session, new Path("/vault/f", EnumSet.of(Path.Type.file)));
    }

    @Test(expected = NotfoundException.class)
    public void testToEncryptedInvalidPath() throws Exception {
        final Path home = new Path("/vault", EnumSet.of(Path.Type.directory));
        final SecureRandom random = new SecureRandom();
        final NullSession session = new NullSession(new Host(new TestProtocol()));
        final CryptomatorVault vault = new CryptomatorVault(home);
        final CryptoDirectory provider = new CryptoDirectoryV8Provider(vault, new CryptoFilenameV7Provider(vault));
        provider.toEncrypted(session, new Path("/", EnumSet.of(Path.Type.directory)));
    }

    @Test
    public void testToEncryptedDirectory() throws Exception {
        final NullSession session = new NullSession(new Host(new TestProtocol())) {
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
                                return IOUtils.toInputStream(CryptomatorVaultTest.createJWT(masterKey, CryptomatorVault.VAULT_VERSION, CipherCombo.SIV_GCM, "vault123"), Charset.defaultCharset());
                            }
                            if("dir.c9r".equals(file.getName())) {
                                return IOUtils.toInputStream("1d4e1b46-7b31-4a5e-9e3a-6c7d2b8f0a11", StandardCharsets.UTF_8);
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
        final Path home = new Path("/vault", EnumSet.of((Path.Type.directory)));
        final CryptomatorVault vault = new CryptomatorVault(home);
        vault.load(session, new MasterkeyVaultMetadataProvider(new VaultCredentials("vault123")));
        final CryptoDirectory provider = new CryptoDirectoryV8Provider(vault, new CryptoFilenameV7Provider(vault));
        assertNotNull(provider.toEncrypted(session, home));
        final Path f = new Path("/vault/f", EnumSet.of(Path.Type.directory));
        assertNotNull(provider.toEncrypted(session, f));
        assertEquals(provider.toEncrypted(session, f), provider.toEncrypted(session, f));
    }

    private static NullSession session(final AtomicBoolean found) {
        return session(found, new AtomicInteger());
    }

    /**
     * @param reads Number of directory metadata files read
     */
    private static NullSession session(final AtomicBoolean found, final AtomicInteger reads) {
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
                                return IOUtils.toInputStream(CryptomatorVaultTest.createJWT(masterKey, CryptomatorVault.VAULT_VERSION, CipherCombo.SIV_GCM, "vault123"), Charset.defaultCharset());
                            }
                            if("dir.c9r".equals(file.getName()) && found.get()) {
                                reads.incrementAndGet();
                                return IOUtils.toInputStream("1d4e1b46-7b31-4a5e-9e3a-6c7d2b8f0a11", StandardCharsets.UTF_8);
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

    @Test
    public void testDeleteRemovesNotFound() throws Exception {
        final AtomicBoolean found = new AtomicBoolean(false);
        final NullSession session = session(found);
        final Path home = new Path("/vault", EnumSet.of((Path.Type.directory)));
        final CryptomatorVault vault = new CryptomatorVault(home);
        vault.load(session, new MasterkeyVaultMetadataProvider(new VaultCredentials("vault123")));
        final CryptoDirectory provider = new CryptoDirectoryV8Provider(vault, new CryptoFilenameV7Provider(vault));
        final Path f = new Path("/vault/f", EnumSet.of(Path.Type.directory));
        assertThrows(NotfoundException.class, () -> provider.getDirectory(session, f));
        found.set(true);
        // Cached not found
        assertThrows(NotfoundException.class, () -> provider.getDirectory(session, new Path(f)));
        provider.delete(f);
        assertNotNull(provider.getDirectory(session, new Path(f)));
    }

    @Test
    public void testCacheDirectory() throws Exception {
        final AtomicInteger reads = new AtomicInteger();
        final NullSession session = session(new AtomicBoolean(true), reads);
        final Path home = new Path("/vault", EnumSet.of((Path.Type.directory)));
        final CryptomatorVault vault = new CryptomatorVault(home);
        vault.load(session, new MasterkeyVaultMetadataProvider(new VaultCredentials("vault123")));
        final CryptoDirectory provider = new CryptoDirectoryV8Provider(vault, new CryptoFilenameV7Provider(vault));
        final Path folder = new Path("/vault/f", EnumSet.of(Path.Type.directory));
        final VaultDirectory directory = provider.getDirectory(session, folder);
        assertEquals(1, reads.get());
        // Cached without reading metadata file again
        assertSame(directory, provider.getDirectory(session, new Path(folder)));
        assertSame(directory, provider.createDirectory(new Path(folder)));
        assertEquals(1, reads.get());
        // New directory cached without reading metadata file
        final Path created = new Path("/vault/c", EnumSet.of(Path.Type.directory));
        final VaultDirectory createdDirectory = provider.createDirectory(created);
        assertSame(createdDirectory, provider.getDirectory(session, new Path(created)));
        assertEquals(1, reads.get());
        provider.destroy();
        final VaultDirectory reloaded = provider.getDirectory(session, new Path(folder));
        assertEquals(2, reads.get());
        assertNotSame(directory, reloaded);
        assertEquals(directory, reloaded);
    }

    @Test
    public void testDeleteRemovesChildren() throws Exception {
        final NullSession session = session(new AtomicBoolean(true));
        final Path home = new Path("/vault", EnumSet.of((Path.Type.directory)));
        final CryptomatorVault vault = new CryptomatorVault(home);
        vault.load(session, new MasterkeyVaultMetadataProvider(new VaultCredentials("vault123")));
        final CryptoDirectory provider = new CryptoDirectoryV8Provider(vault, new CryptoFilenameV7Provider(vault));
        final Path folder = new Path("/vault/a", EnumSet.of(Path.Type.directory));
        final Path child = new Path("/vault/a/b", EnumSet.of(Path.Type.directory));
        final Path sibling = new Path("/vault/ab", EnumSet.of(Path.Type.directory));
        final String childDirPath = provider.createDirectory(child).dirPath();
        final String siblingDirPath = provider.createDirectory(sibling).dirPath();
        provider.createDirectory(folder);
        assertEquals(childDirPath, provider.createDirectory(new Path(child)).dirPath());
        provider.delete(folder);
        // New directory ID for former child path
        assertNotEquals(childDirPath, provider.createDirectory(new Path(child)).dirPath());
        // Unrelated sibling with same prefix kept
        assertEquals(siblingDirPath, provider.createDirectory(new Path(sibling)).dirPath());
    }
}
