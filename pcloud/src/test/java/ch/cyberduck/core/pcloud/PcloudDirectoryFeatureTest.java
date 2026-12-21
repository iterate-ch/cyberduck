package ch.cyberduck.core.pcloud;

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
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.ConflictException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Home;
import ch.cyberduck.core.shared.DefaultFindFeature;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class PcloudDirectoryFeatureTest extends AbstractPcloudTest {

    @Test
    public void testCreateDirectory() throws Exception {
        final Path folder = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotNull(folder.attributes().getFileId());
        assertTrue(folder.attributes().getFileId().startsWith("d"));
        await(() -> new DefaultFindFeature(session).find(folder));
        assertEquals(folder.attributes().getFileId(), new PcloudAttributesFinderFeature(session, fileid).find(folder).getFileId());
        assertTrue(new PcloudListService(session, fileid).list(folder, new DisabledListProgressListener()).isEmpty());
        assertThrows(ConflictException.class, () -> new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid), folder, new TransferStatus()));
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(folder), LoginCallback.noop, new Delete.DisabledCallback());
        await(() -> !new DefaultFindFeature(session).find(folder));
    }

    @Test
    public void testIsSupported() {
        final PcloudDirectoryFeature feature = new PcloudDirectoryFeature(session, fileid);
        assertTrue(feature.isSupported(Home.root(), Optional.of(new AlphanumericRandomStringService().random())));
        assertFalse(feature.isSupported(Home.root(), Optional.of(String.format("%s/", new AlphanumericRandomStringService().random()))));
        assertFalse(feature.isSupported(Home.root(), Optional.of(String.format("%s\\", new AlphanumericRandomStringService().random()))));
        assertFalse(feature.isSupported(Home.root(), Optional.of(".")));
        assertFalse(feature.isSupported(Home.root(), Optional.of("..")));
    }

    @Test
    public void testDirectoriesDifferingInCase() throws Exception {
        final Path container = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String name = String.format("case-%s", new AlphanumericRandomStringService().random()).toLowerCase(Locale.ROOT);
        final Path lower = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(container, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path upper = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(container, name.toUpperCase(Locale.ROOT), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(lower.attributes().getFileId(), upper.attributes().getFileId());
        await(() -> 2 == new PcloudListService(session, fileid).list(container, new DisabledListProgressListener()).size());
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(container), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
