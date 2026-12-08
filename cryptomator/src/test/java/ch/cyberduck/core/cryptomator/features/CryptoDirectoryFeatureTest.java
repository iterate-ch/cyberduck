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
import ch.cyberduck.core.Host;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.cryptomator.impl.v8.CryptomatorVault;
import ch.cyberduck.core.cryptomator.impl.v8.MasterkeyVaultMetadataProvider;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConflictException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.features.Find;
import ch.cyberduck.core.features.Read;
import ch.cyberduck.core.features.Upload;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.io.StatusOutputStream;
import ch.cyberduck.core.shared.DefaultUploadFeature;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.vault.VaultCredentials;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

public class CryptoDirectoryFeatureTest {

    private static final Directory<Void> conflict = new Directory<Void>() {
        @Override
        public Path mkdir(final Write<Void> writer, final Path folder, final TransferStatus status) throws ConflictException {
            throw new ConflictException(folder.getAbsolute());
        }
    };

    private static NullSession session(final boolean exists) {
        return new NullSession(new Host(new TestProtocol())) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Find.class) {
                    return (T) (Find) (file, listener) -> exists;
                }
                return super._getFeature(type);
            }
        };
    }

    @Test
    public void testMkdirExistingAfterConflict() throws Exception {
        final Path directory = new Path("/d/AB/CDEFGH", EnumSet.of(Path.Type.directory));
        assertSame(directory, new CryptoDirectoryFeature<>(session(true), conflict, null).mkdir(session(true), conflict, null, directory, new TransferStatus()));
    }

    @Test(expected = ConflictException.class)
    public void testMkdirConflictNotFound() throws Exception {
        final Path directory = new Path("/d/AB/CDEFGH", EnumSet.of(Path.Type.directory));
        new CryptoDirectoryFeature<>(session(false), conflict, null).mkdir(session(false), conflict, null, directory, new TransferStatus());
    }

    /**
     * Server recording folders created and files written in order
     */
    private static final class RecordingSession extends NullSession {
        final List<String> log = new ArrayList<>();
        final Map<String, byte[]> store = new HashMap<>();
        final Set<String> folders = new HashSet<>();
        /**
         * Folders rejected with conflict when created
         */
        final Set<String> conflicts = new HashSet<>();

        RecordingSession() {
            super(new Host(new TestProtocol()));
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T _getFeature(final Class<T> type) {
            if(type == Directory.class) {
                return (T) new Directory<Void>() {
                    @Override
                    public Path mkdir(final Write<Void> writer, final Path folder, final TransferStatus status) throws BackgroundException {
                        if(conflicts.contains(folder.getAbsolute())) {
                            throw new ConflictException(folder.getAbsolute());
                        }
                        log.add("mkdir " + folder.getAbsolute());
                        folders.add(folder.getAbsolute());
                        return folder;
                    }
                };
            }
            if(type == Write.class) {
                return (T) new Write<Void>() {
                    @Override
                    public StatusOutputStream<Void> write(final Path file, final TransferStatus status, final ConnectionCallback callback) {
                        final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                        return new StatusOutputStream<Void>(buffer) {
                            @Override
                            public void close() throws IOException {
                                super.close();
                                log.add("write " + file.getAbsolute());
                                store.put(file.getAbsolute(), buffer.toByteArray());
                            }

                            @Override
                            public Void getStatus() {
                                return null;
                            }
                        };
                    }
                };
            }
            if(type == Read.class) {
                return (T) new Read() {
                    @Override
                    public InputStream read(final Path file, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
                        if(store.containsKey(file.getAbsolute())) {
                            return new ByteArrayInputStream(store.get(file.getAbsolute()));
                        }
                        throw new NotfoundException(file.getAbsolute());
                    }
                };
            }
            if(type == Find.class) {
                return (T) (Find) (file, listener) -> folders.contains(file.getAbsolute()) || store.containsKey(file.getAbsolute());
            }
            if(type == Upload.class) {
                return (T) new DefaultUploadFeature<>();
            }
            return super._getFeature(type);
        }
    }

    private static final Path home = new Path("/vault", EnumSet.of(Path.Type.directory));

    private static CryptomatorVault vault(final RecordingSession session) throws BackgroundException {
        final CryptomatorVault vault = new CryptomatorVault(home);
        vault.create(session, null, new MasterkeyVaultMetadataProvider(new VaultCredentials("test")));
        session.log.clear();
        return vault;
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testMkdirCreatesDataDirectoryBeforeMetadata() throws Exception {
        final RecordingSession session = new RecordingSession();
        final CryptomatorVault vault = vault(session);
        final Path folder = new Path(home, "folder", EnumSet.of(Path.Type.directory));
        new CryptoDirectoryFeature<Void>(session, session._getFeature(Directory.class), vault)
                .mkdir(session._getFeature(Write.class), folder, new TransferStatus());
        final Path data = vault.encrypt(session, folder, false);
        final Path metadataFolder = vault.encrypt(session, folder, true);
        final List<String> expected = new ArrayList<>();
        expected.add("mkdir " + data.getParent().getAbsolute());
        expected.add("mkdir " + data.getAbsolute());
        expected.add("write " + new Path(data, vault.getBackupDirectoryMetadataFilename(), EnumSet.of(Path.Type.file)).getAbsolute());
        expected.add("mkdir " + metadataFolder.getAbsolute());
        // Metadata file written last
        expected.add("write " + new Path(metadataFolder, vault.getDirectoryMetadataFilename(), EnumSet.of(Path.Type.file)).getAbsolute());
        assertEquals(expected, session.log);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testMkdirExistingIntermediateDirectory() throws Exception {
        final RecordingSession session = new RecordingSession();
        final CryptomatorVault vault = vault(session);
        final Path folder = new Path(home, "folder", EnumSet.of(Path.Type.directory));
        // Directory ID cached from previous attempt
        vault.getDirectoryProvider().createDirectoryId(folder);
        final Path data = vault.encrypt(session, folder, false);
        session.folders.add(data.getParent().getAbsolute());
        new CryptoDirectoryFeature<Void>(session, session._getFeature(Directory.class), vault)
                .mkdir(session._getFeature(Write.class), folder, new TransferStatus());
        assertFalse(session.log.contains("mkdir " + data.getParent().getAbsolute()));
        assertTrue(session.log.contains("mkdir " + data.getAbsolute()));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testMkdirExistingDataDirectoryFromInterruptedAttempt() throws Exception {
        final RecordingSession session = new RecordingSession();
        final CryptomatorVault vault = vault(session);
        final Path folder = new Path(home, "folder", EnumSet.of(Path.Type.directory));
        // Directory ID cached from previous attempt
        vault.getDirectoryProvider().createDirectoryId(folder);
        final Path data = vault.encrypt(session, folder, false);
        // Data directory created in previous attempt
        session.folders.add(data.getParent().getAbsolute());
        session.folders.add(data.getAbsolute());
        session.conflicts.add(data.getAbsolute());
        new CryptoDirectoryFeature<Void>(session, session._getFeature(Directory.class), vault)
                .mkdir(session._getFeature(Write.class), folder, new TransferStatus());
        final Path metadataFolder = vault.encrypt(session, folder, true);
        assertTrue(session.store.containsKey(new Path(data, vault.getBackupDirectoryMetadataFilename(), EnumSet.of(Path.Type.file)).getAbsolute()));
        assertTrue(session.store.containsKey(new Path(metadataFolder, vault.getDirectoryMetadataFilename(), EnumSet.of(Path.Type.file)).getAbsolute()));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testMkdirExistingMetadataFolderFromInterruptedAttempt() throws Exception {
        final RecordingSession session = new RecordingSession();
        final CryptomatorVault vault = vault(session);
        final Path folder = new Path(home, "folder", EnumSet.of(Path.Type.directory));
        final Path metadataFolder = vault.encrypt(session, folder, true);
        // Metadata folder left without metadata file in previous attempt
        session.folders.add(metadataFolder.getAbsolute());
        session.conflicts.add(metadataFolder.getAbsolute());
        new CryptoDirectoryFeature<Void>(session, session._getFeature(Directory.class), vault)
                .mkdir(session._getFeature(Write.class), folder, new TransferStatus());
        final Path metadataFile = new Path(metadataFolder, vault.getDirectoryMetadataFilename(), EnumSet.of(Path.Type.file));
        assertFalse(session.log.contains("mkdir " + metadataFolder.getAbsolute()));
        assertEquals("write " + metadataFile.getAbsolute(), session.log.get(session.log.size() - 1));
        // Folder found with directory ID written to metadata file
        assertArrayEquals(session.store.get(new Path(vault.encrypt(session, folder, false), vault.getBackupDirectoryMetadataFilename(), EnumSet.of(Path.Type.file)).getAbsolute()),
                session.store.get(metadataFile.getAbsolute()));
    }
}
