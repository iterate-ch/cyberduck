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
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.DisabledPasswordCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.dav.AbstractDAVTest;
import ch.cyberduck.core.dav.DAVAttributesFinderFeature;
import ch.cyberduck.core.dav.DAVDeleteFeature;
import ch.cyberduck.core.dav.DAVDirectoryFeature;
import ch.cyberduck.core.dav.DAVFindFeature;
import ch.cyberduck.core.dav.DAVListService;
import ch.cyberduck.core.dav.DAVWriteFeature;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.features.Find;
import ch.cyberduck.core.features.Versioning;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.shared.DefaultHomeFinderService;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.vault.DefaultVaultRegistry;
import ch.cyberduck.core.vault.VaultCredentials;
import ch.cyberduck.core.vault.VaultVersion;

import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.util.Arrays;
import java.util.EnumSet;

import static org.junit.Assert.*;

@RunWith(value = Parameterized.class)
public class DAVVersioningFeatureTest extends AbstractDAVTest {

    @Parameterized.Parameters(name = "server = {0}, vaultVersion = {1}")
    public static Object[][] configurations() {
        return parameterMatrix();
    }

    @Test
    public void testSaveRevertCustomVersioning() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final Path vault = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        final Path folder = new Path(vault, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        final DefaultVaultProvider provider = new DefaultVaultProvider(session);
        provider.create(session, null, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        final AbstractVault cryptomator = provider.load(session, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        session.withRegistry(new DefaultVaultRegistry(new DisabledPasswordCallback(), cryptomator));
        session.getFeature(Directory.class).mkdir(session.getFeature(Write.class), folder, new TransferStatus());
        final Path file = new Path(folder, String.format("%s.txt", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(40500);
        VaultTestContent.write(session, cryptomator, file, content);
        final Find find = session.getFeature(Find.class);
        assertTrue(find.find(file));
        final Versioning feature = session.getFeature(Versioning.class);
        assertTrue(feature.getConfiguration(file).isEnabled());
        // Save previous version when overwriting existing file in vault
        assertTrue(feature.save(file));
        assertFalse(find.find(file));
        final AttributedList<Path> versions = feature.list(file, new DisabledListProgressListener());
        assertEquals(1, versions.size());
        final Path version = versions.get(0);
        assertEquals(".duckversions", version.getParent().getName());
        assertEquals(folder, version.getParent().getParent());
        assertTrue(version.getName().startsWith(file.getName().substring(0, file.getName().lastIndexOf('.'))));
        assertTrue(find.find(version));
        assertTrue(feature.isRevertable(version));
        // Previous version is stored encrypted on server
        final Path encryptedFolder = cryptomator.encrypt(session, folder);
        final Path encryptedVersions = cryptomator.encrypt(session, version.getParent());
        final Path encryptedVersion = cryptomator.encrypt(session, version);
        assertNotEquals(version.getName(), encryptedVersion.getName());
        assertTrue(new DAVFindFeature(session).find(encryptedVersion));
        assertEquals(cryptomator.toCiphertextSize(0L, content.length), new DAVAttributesFinderFeature(session).find(encryptedVersion).getSize());
        VaultTestContent.verify(session, cryptomator, version, content);
        assertFalse(new DAVFindFeature(session).find(new Path(encryptedFolder, version.getParent().getName(), EnumSet.of(Path.Type.directory))));
        for(Path f : new DAVListService(session).list(encryptedFolder, new DisabledListProgressListener())) {
            assertNotEquals(version.getParent().getName(), f.getName());
        }
        for(Path f : new DAVListService(session).list(encryptedVersions, new DisabledListProgressListener())) {
            assertNotEquals(version.getName(), f.getName());
        }
        // Restore previous version
        feature.revert(version);
        assertTrue(find.find(file));
        assertFalse(find.find(version));
        VaultTestContent.verify(session, cryptomator, file, content);
        assertTrue(feature.list(file, new DisabledListProgressListener()).isEmpty());
        session.getFeature(Delete.class).delete(Arrays.asList(file, version.getParent(), folder, vault),
                LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testSaveVault() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final Path parent = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        new DAVDirectoryFeature(session).mkdir(new DAVWriteFeature(session), parent, new TransferStatus());
        final Path vault = new Path(parent, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        final DefaultVaultProvider provider = new DefaultVaultProvider(session);
        provider.create(session, null, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        final AbstractVault cryptomator = provider.load(session, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        final DefaultVaultRegistry registry = new DefaultVaultRegistry(new DisabledPasswordCallback(), cryptomator);
        session.withRegistry(registry);
        final Path file = new Path(vault, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(40500);
        VaultTestContent.write(session, cryptomator, file, content);
        // Save version of vault when deleting vault folder
        final Versioning feature = session.getFeature(Versioning.class);
        assertTrue(feature.getConfiguration(vault).isEnabled());
        assertTrue(feature.save(vault));
        assertFalse(registry.contains(vault));
        assertFalse(new DAVFindFeature(session).find(vault));
        final Path versions = new Path(parent, ".duckversions", EnumSet.of(Path.Type.directory));
        final AttributedList<Path> list = new DAVListService(session).list(versions, new DisabledListProgressListener());
        assertEquals(1, list.size());
        final Path version = list.get(0);
        // Vault moved with contents still encrypted
        assertFalse(new DAVFindFeature(session).find(new Path(version, file.getName(), EnumSet.of(Path.Type.file))));
        assertTrue(new DAVFindFeature(session).find(new Path(version, "d", EnumSet.of(Path.Type.directory))));
        final AbstractVault reopened = provider.load(session, version, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        final Path moved = new Path(version, file.getName(), EnumSet.of(Path.Type.file));
        assertTrue(reopened.getFeature(session, Find.class, new DAVFindFeature(session)).find(moved));
        VaultTestContent.verify(session, reopened, moved, content);
        new DAVDeleteFeature(session).delete(Arrays.asList(version, versions, parent), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
