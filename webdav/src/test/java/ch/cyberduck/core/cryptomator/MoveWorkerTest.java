package ch.cyberduck.core.cryptomator;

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

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.DisabledLoginCallback;
import ch.cyberduck.core.DisabledPasswordCallback;
import ch.cyberduck.core.DisabledPasswordStore;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.ListService;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.LoginConnectionService;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathCache;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.dav.AbstractDAVTest;
import ch.cyberduck.core.dav.DAVDirectoryFeature;
import ch.cyberduck.core.dav.DAVFindFeature;
import ch.cyberduck.core.dav.DAVProtocol;
import ch.cyberduck.core.dav.DAVSession;
import ch.cyberduck.core.dav.DAVTestServer;
import ch.cyberduck.core.dav.DAVWriteFeature;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.features.Find;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.pool.SessionPool;
import ch.cyberduck.core.shared.DefaultHomeFinderService;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.vault.DefaultVaultRegistry;
import ch.cyberduck.core.vault.VaultCredentials;
import ch.cyberduck.core.vault.VaultVersion;
import ch.cyberduck.core.worker.DeleteWorker;
import ch.cyberduck.core.worker.MoveWorker;

import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.util.Collections;
import java.util.EnumSet;

import static org.junit.Assert.*;

@RunWith(value = Parameterized.class)
public class MoveWorkerTest extends AbstractDAVTest {

    @Parameterized.Parameters(name = "server = {0}, vaultVersion = {1}")
    public static Object[][] configurations() {
        return parameterMatrix();
    }

    @Test
    public void testMoveVaultIntoVault() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final DefaultVaultProvider provider = new DefaultVaultProvider(session);
        final Path sourceVault = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        provider.create(session, null, sourceVault, new VaultVersion(vaultVersion), new VaultCredentials("source"));
        final AbstractVault source = provider.load(session, sourceVault, new VaultVersion(vaultVersion), new VaultCredentials("source"));
        final Path targetVault = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        provider.create(session, null, targetVault, new VaultVersion(vaultVersion), new VaultCredentials("target"));
        final AbstractVault target = provider.load(session, targetVault, new VaultVersion(vaultVersion), new VaultCredentials("target"));
        session.withRegistry(new DefaultVaultRegistry(new DisabledPasswordCallback(), source, target));
        final Path folder = new Path(sourceVault, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        session.getFeature(Directory.class).mkdir(session.getFeature(Write.class), folder, new TransferStatus());
        final Path file = new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(40500);
        VaultTestContent.write(session, source, file, content);
        VaultTestContent.verify(session, source, file, content);
        assertTrue(session.getFeature(Find.class).find(file));
        // Move source vault into target vault
        final Path moved = new Path(targetVault, sourceVault.getName(), EnumSet.of(Path.Type.directory));
        new MoveWorker(Collections.singletonMap(sourceVault, moved), new SessionPool.SingleSessionPool(session, session.getRegistry()),
                PathCache.empty(), ProgressListener.noop, ConnectionCallback.noop).run(session);
        // Source vault is removed
        assertFalse(new DAVFindFeature(session).find(sourceVault));
        // Contents are stored encrypted in target vault
        assertFalse(new DAVFindFeature(session).find(new Path(targetVault, sourceVault.getName(), EnumSet.of(Path.Type.directory))));
        final Path movedFolder = new Path(moved, folder.getName(), EnumSet.of(Path.Type.directory));
        final Path movedFile = new Path(movedFolder, file.getName(), EnumSet.of(Path.Type.file));
        assertTrue(session.getFeature(Find.class).find(moved));
        assertTrue(session.getFeature(Find.class).find(movedFolder));
        assertTrue(session.getFeature(Find.class).find(movedFile));
        assertTrue(new DAVFindFeature(session).find(target.encrypt(session, movedFile)));
        // Vault metadata of source vault is not copied
        final AttributedList<Path> list = session.getFeature(ListService.class).list(moved, new DisabledListProgressListener());
        assertEquals(1, list.size());
        assertEquals(folder.getName(), list.get(0).getName());
        // Content decrypted from source and re-encrypted with keys of target vault
        VaultTestContent.verify(session, target, movedFile, content);
        new DeleteWorker(LoginCallback.noop, Collections.singletonList(targetVault), ProgressListener.noop).run(session);
        session.getRegistry().clear();
    }

    @Test
    public void testMoveVaultIntoFolder() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        // Plain folder outside of any vault
        final Path parent = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        new DAVDirectoryFeature(session).mkdir(new DAVWriteFeature(session), parent, new TransferStatus());
        final DefaultVaultProvider provider = new DefaultVaultProvider(session);
        final Path vault = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        provider.create(session, null, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        final AbstractVault cryptomator = provider.load(session, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        final DefaultVaultRegistry registry = new DefaultVaultRegistry(new DisabledPasswordCallback(), cryptomator);
        session.withRegistry(registry);
        // Mark as vault as done when unlocked from browser
        vault.setType(EnumSet.of(Path.Type.directory, Path.Type.vault));
        vault.attributes().setVaultVersion(cryptomator.getVersion());
        final Path folder = new Path(vault, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        session.getFeature(Directory.class).mkdir(session.getFeature(Write.class), folder, new TransferStatus());
        final Path file = new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(40500);
        VaultTestContent.write(session, cryptomator, file, content);
        // Move vault into plain folder keeping its name
        final Path moved = new Path(parent, vault.getName(), EnumSet.of(Path.Type.directory));
        new MoveWorker(Collections.singletonMap(vault, moved), new SessionPool.SingleSessionPool(session, session.getRegistry()),
                PathCache.empty(), ProgressListener.noop, ConnectionCallback.noop).run(session);
        // Vault is closed after move
        assertFalse(registry.contains(vault));
        assertFalse(new DAVFindFeature(session).find(vault));
        assertTrue(new DAVFindFeature(session).find(moved));
        // Contents are not decrypted to target
        assertFalse(new DAVFindFeature(session).find(new Path(moved, folder.getName(), EnumSet.of(Path.Type.directory))));
        assertTrue(new DAVFindFeature(session).find(new Path(moved, "d", EnumSet.of(Path.Type.directory))));
        // Unlock vault in new location
        final AbstractVault reopened = provider.load(session, moved, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        final Path movedFile = new Path(new Path(moved, folder.getName(), EnumSet.of(Path.Type.directory)), file.getName(), EnumSet.of(Path.Type.file));
        assertTrue(reopened.getFeature(session, Find.class, new DAVFindFeature(session)).find(movedFile));
        VaultTestContent.verify(session, reopened, movedFile, content);
        session.getRegistry().clear();
        new DeleteWorker(LoginCallback.noop, Collections.singletonList(parent), ProgressListener.noop).run(session);
    }

    @Test
    public void testRenameVaultWithVersioning() throws Exception {
        // Dedicated connection to not change preferences of shared connection
        final Host host = new Host(new DAVProtocol(), server.host(), server.port(), new Credentials(DAVTestServer.USER, DAVTestServer.PASSWORD));
        host.setProperty("versioning.enable", String.valueOf(true));
        host.setProperty("versioning.move.enable", String.valueOf(true));
        final DAVSession connection = new DAVSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        new LoginConnectionService(new DisabledLoginCallback(), HostKeyCallback.noop, new DisabledPasswordStore(), ProgressListener.noop)
                .check(connection, CancelCallback.noop);
        try {
            final Path home = new DefaultHomeFinderService(connection).find();
            final DefaultVaultProvider provider = new DefaultVaultProvider(connection);
            final Path vault = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
            provider.create(connection, null, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
            final AbstractVault cryptomator = provider.load(connection, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
            final DefaultVaultRegistry registry = new DefaultVaultRegistry(new DisabledPasswordCallback(), cryptomator);
            connection.withRegistry(registry);
            // Mark as vault as done when unlocked from browser
            vault.setType(EnumSet.of(Path.Type.directory, Path.Type.vault));
            vault.attributes().setVaultVersion(cryptomator.getVersion());
            final Path file = new Path(vault, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
            final byte[] content = RandomUtils.nextBytes(40500);
            VaultTestContent.write(connection, cryptomator, file, content);
            final Path renamed = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
            // Previous versions of renamed vault are looked up after the move completed
            new MoveWorker(Collections.singletonMap(vault, renamed), new SessionPool.SingleSessionPool(connection, connection.getRegistry()),
                    PathCache.empty(), ProgressListener.noop, ConnectionCallback.noop).run(connection);
            assertFalse(registry.contains(vault));
            assertFalse(new DAVFindFeature(connection).find(vault));
            assertTrue(new DAVFindFeature(connection).find(renamed));
            final AbstractVault reopened = provider.load(connection, renamed, new VaultVersion(vaultVersion), new VaultCredentials("test"));
            VaultTestContent.verify(connection, reopened, new Path(renamed, file.getName(), EnumSet.of(Path.Type.file)), content);
            new DeleteWorker(LoginCallback.noop, Collections.singletonList(renamed), ProgressListener.noop).run(connection);
            connection.getRegistry().clear();
        }
        finally {
            connection.close();
        }
    }
}
