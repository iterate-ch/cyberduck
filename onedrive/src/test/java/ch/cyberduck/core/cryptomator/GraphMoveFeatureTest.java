package ch.cyberduck.core.cryptomator;

/*
 * Copyright (c) 2002-2017 iterate GmbH. All rights reserved.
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
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DisabledPasswordCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.onedrive.GraphItemListService;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.cryptomator.features.CryptoListService;
import ch.cyberduck.core.ListService;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.cryptomator.features.CryptoTouchFeature;
import ch.cyberduck.core.features.AttributesFinder;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.features.Find;
import ch.cyberduck.core.features.Move;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.onedrive.AbstractOneDriveTest;
import ch.cyberduck.core.onedrive.OneDriveHomeFinderService;
import ch.cyberduck.core.onedrive.features.GraphAttributesFinderFeature;
import ch.cyberduck.core.onedrive.features.GraphDeleteFeature;
import ch.cyberduck.core.onedrive.features.GraphDirectoryFeature;
import ch.cyberduck.core.onedrive.features.GraphFindFeature;
import ch.cyberduck.core.onedrive.features.GraphMoveFeature;
import ch.cyberduck.core.onedrive.features.GraphWriteFeature;
import ch.cyberduck.core.shared.DefaultFindFeature;
import ch.cyberduck.core.shared.DefaultTouchFeature;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.vault.DefaultVaultRegistry;
import ch.cyberduck.core.vault.VaultCredentials;
import ch.cyberduck.core.vault.VaultVersion;
import ch.cyberduck.test.IntegrationTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.nuxeo.onedrive.client.types.DriveItem;

import java.util.Arrays;
import java.util.EnumSet;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
@RunWith(value = Parameterized.class)
public class GraphMoveFeatureTest extends AbstractOneDriveTest {

    @Test
    public void testMove() throws Exception {
        final Path home = new OneDriveHomeFinderService().find();
        final Path vault = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        final Path folder = new Path(vault, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        final DefaultVaultProvider provider = new DefaultVaultProvider(session);
        provider.create(session, null, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        final AbstractVault cryptomator = provider.load(session, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        session.withRegistry(new DefaultVaultRegistry(new DisabledPasswordCallback(), cryptomator));
        cryptomator.getFeature(session, Directory.class, new GraphDirectoryFeature(session, fileid)).mkdir(
                cryptomator.getFeature(session, Write.class, new GraphWriteFeature(session, fileid)), folder, new TransferStatus());
        final String filename = new AlphanumericRandomStringService().random();
        final Path file = new CryptoTouchFeature<>(session, new DefaultTouchFeature<DriveItem.Metadata>(
                session), cryptomator).touch(
                cryptomator.getFeature(session, Write.class, new GraphWriteFeature(session, fileid)), new Path(folder, filename, EnumSet.of(Path.Type.file)), new TransferStatus());
        assertTrue(cryptomator.getFeature(session, Find.class, new DefaultFindFeature(session)).find(file));
        final Move move = cryptomator.getFeature(session, Move.class, new GraphMoveFeature(session, fileid));
        // rename file
        final Path fileRenamed = move.move(file, new Path(folder, "f1", EnumSet.of(Path.Type.file)), new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertEquals(file.attributes().getFileId(), fileRenamed.attributes().getFileId());
        assertFalse(cryptomator.getFeature(session, Find.class, new GraphFindFeature(session, fileid)).find(new Path(folder, filename, EnumSet.of(Path.Type.file))));
        assertTrue(cryptomator.getFeature(session, Find.class, new GraphFindFeature(session, fileid)).find(fileRenamed));
        assertEquals(fileRenamed.attributes().getModificationDate(), cryptomator.getFeature(session, AttributesFinder.class, new GraphAttributesFinderFeature(session, fileid)).find(fileRenamed).getModificationDate());
        // rename folder
        final Path folderRenamed = new Path(vault, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        move.move(folder, folderRenamed, new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertFalse(cryptomator.getFeature(session, Find.class, new GraphFindFeature(session, fileid)).find(folder));
        assertTrue(cryptomator.getFeature(session, Find.class, new GraphFindFeature(session, fileid)).find(folderRenamed));
        final Path fileRenamedInRenamedFolder = new Path(folderRenamed, "f1", EnumSet.of(Path.Type.file));
        assertTrue(cryptomator.getFeature(session, Find.class, new GraphFindFeature(session, fileid)).find(fileRenamedInRenamedFolder));
        cryptomator.getFeature(session, Delete.class, new GraphDeleteFeature(session, fileid)).delete(Arrays.asList(
                fileRenamedInRenamedFolder, folderRenamed, vault), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Folder moved to target path previously looked up as not found must be listed at target
     */
    @Test
    public void testMoveFolderToTargetPreviouslyNotFound() throws Exception {
        final Path home = new OneDriveHomeFinderService().find();
        final Path vault = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        final DefaultVaultProvider provider = new DefaultVaultProvider(session);
        provider.create(session, null, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        final AbstractVault cryptomator = provider.load(session, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        session.withRegistry(new DefaultVaultRegistry(new DisabledPasswordCallback(), cryptomator));
        final Directory<DriveItem.Metadata> directory = cryptomator.getFeature(session, Directory.class, new GraphDirectoryFeature(session, fileid));
        final Write<DriveItem.Metadata> write = cryptomator.getFeature(session, Write.class, new GraphWriteFeature(session, fileid));
        final Path a = directory.mkdir(write, new Path(vault, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path b = directory.mkdir(write, new Path(vault, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = directory.mkdir(write, new Path(a, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path file = new CryptoTouchFeature<>(session, new DefaultTouchFeature<DriveItem.Metadata>(session), cryptomator).touch(
                write, new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        final ListService list = new CryptoListService(session, new GraphItemListService(session, fileid), cryptomator);
        // Lookup of target not yet existing
        assertThrows(NotfoundException.class, () -> list.list(new Path(b, name, EnumSet.of(Path.Type.directory)), new DisabledListProgressListener()));
        final Move move = cryptomator.getFeature(session, Move.class, new GraphMoveFeature(session, fileid));
        move.move(folder, new Path(b, name, EnumSet.of(Path.Type.directory)), new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        final AttributedList<Path> children = list.list(new Path(b, name, EnumSet.of(Path.Type.directory)), new DisabledListProgressListener());
        assertEquals(1, children.size());
        assertEquals(file.getName(), children.get(0).getName());
        cryptomator.getFeature(session, Delete.class, new GraphDeleteFeature(session, fileid)).delete(Arrays.asList(
                new Path(new Path(b, name, EnumSet.of(Path.Type.directory)), file.getName(), EnumSet.of(Path.Type.file)),
                new Path(b, name, EnumSet.of(Path.Type.directory)), a, b, vault), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Folder created at former path of subfolder of moved folder must not reuse directory ID of moved subfolder
     */
    @Test
    public void testMkdirAtFormerSubfolderPathAfterMove() throws Exception {
        final Path home = new OneDriveHomeFinderService().find();
        final Path vault = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        final DefaultVaultProvider provider = new DefaultVaultProvider(session);
        provider.create(session, null, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        final AbstractVault cryptomator = provider.load(session, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        session.withRegistry(new DefaultVaultRegistry(new DisabledPasswordCallback(), cryptomator));
        final Directory<DriveItem.Metadata> directory = cryptomator.getFeature(session, Directory.class, new GraphDirectoryFeature(session, fileid));
        final Write<DriveItem.Metadata> write = cryptomator.getFeature(session, Write.class, new GraphWriteFeature(session, fileid));
        final Path a = directory.mkdir(write, new Path(vault, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path b = directory.mkdir(write, new Path(vault, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String name = new AlphanumericRandomStringService().random();
        final String subfolder = new AlphanumericRandomStringService().random();
        final Path folder = directory.mkdir(write, new Path(a, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path sub = directory.mkdir(write, new Path(folder, subfolder, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path file = new CryptoTouchFeature<>(session, new DefaultTouchFeature<DriveItem.Metadata>(session), cryptomator).touch(
                write, new Path(sub, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        final Move move = cryptomator.getFeature(session, Move.class, new GraphMoveFeature(session, fileid));
        move.move(folder, new Path(b, name, EnumSet.of(Path.Type.directory)), new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        // Create folders again at previous paths
        directory.mkdir(write, new Path(a, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        directory.mkdir(write, new Path(new Path(a, name, EnumSet.of(Path.Type.directory)), subfolder, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path recreated = new Path(new Path(new Path(a, name, EnumSet.of(Path.Type.directory)), subfolder, EnumSet.of(Path.Type.directory)).getAbsolute(), EnumSet.of(Path.Type.directory));
        final Path moved = new Path(new Path(new Path(b, name, EnumSet.of(Path.Type.directory)), subfolder, EnumSet.of(Path.Type.directory)).getAbsolute(), EnumSet.of(Path.Type.directory));
        assertNotEquals(cryptomator.encrypt(session, moved).getAbsolute(), cryptomator.encrypt(session, recreated).getAbsolute());
        final ListService list = new CryptoListService(session, new GraphItemListService(session, fileid), cryptomator);
        assertTrue(list.list(recreated, new DisabledListProgressListener()).isEmpty());
        assertEquals(1, list.list(moved, new DisabledListProgressListener()).size());
        cryptomator.getFeature(session, Delete.class, new GraphDeleteFeature(session, fileid)).delete(Arrays.asList(
                new Path(moved, file.getName(), EnumSet.of(Path.Type.file)), moved, new Path(b, name, EnumSet.of(Path.Type.directory)),
                recreated, new Path(a, name, EnumSet.of(Path.Type.directory)), a, b, vault), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
