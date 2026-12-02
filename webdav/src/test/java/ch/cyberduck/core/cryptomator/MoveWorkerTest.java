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
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.DisabledPasswordCallback;
import ch.cyberduck.core.ListService;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathCache;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.cryptomator.features.CryptoBulkFeature;
import ch.cyberduck.core.cryptomator.features.CryptoReadFeature;
import ch.cyberduck.core.cryptomator.features.CryptoWriteFeature;
import ch.cyberduck.core.dav.AbstractDAVTest;
import ch.cyberduck.core.dav.DAVFindFeature;
import ch.cyberduck.core.dav.DAVReadFeature;
import ch.cyberduck.core.dav.DAVWriteFeature;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.features.Find;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.pool.SessionPool;
import ch.cyberduck.core.shared.DefaultHomeFinderService;
import ch.cyberduck.core.shared.DisabledBulkFeature;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferItem;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.vault.DefaultVaultRegistry;
import ch.cyberduck.core.vault.VaultCredentials;
import ch.cyberduck.core.vault.VaultVersion;
import ch.cyberduck.core.worker.DeleteWorker;
import ch.cyberduck.core.worker.MoveWorker;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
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
        final TransferStatus status = new TransferStatus();
        new CryptoBulkFeature<>(session, new DisabledBulkFeature(), source).pre(Transfer.Type.upload, Collections.singletonMap(new TransferItem(file), status), ConnectionCallback.noop);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(new ByteArrayInputStream(content),
                new CryptoWriteFeature<>(session, new DAVWriteFeature(session), source).write(file, status.setLength(content.length), ConnectionCallback.noop));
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
        final ByteArrayOutputStream out = new ByteArrayOutputStream(content.length);
        assertEquals(content.length, IOUtils.copy(new CryptoReadFeature(session, new DAVReadFeature(session), target).read(movedFile,
                new TransferStatus().setLength(content.length), ConnectionCallback.noop), out));
        assertArrayEquals(content, out.toByteArray());
        new DeleteWorker(LoginCallback.noop, Collections.singletonList(targetVault), ProgressListener.noop).run(session);
        session.getRegistry().clear();
    }
}
