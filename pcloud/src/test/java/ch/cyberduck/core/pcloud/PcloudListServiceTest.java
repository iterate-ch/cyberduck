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
import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.SimplePathPredicate;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Home;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Collections;
import java.util.EnumSet;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class PcloudListServiceTest extends AbstractPcloudTest {

    @Test
    public void testListRoot() throws Exception {
        final Path folder = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        await(() -> null != new PcloudListService(session, fileid).list(Home.root(), new DisabledListProgressListener()).find(new SimplePathPredicate(folder)));
        final Path found = new PcloudListService(session, fileid).list(Home.root(), new DisabledListProgressListener()).find(new SimplePathPredicate(folder));
        assertTrue(found.isDirectory());
        assertEquals(folder.attributes().getFileId(), found.attributes().getFileId());
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(folder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListEmpty() throws Exception {
        final Path folder = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertTrue(new PcloudListService(session, fileid).list(folder, new DisabledListProgressListener()).isEmpty());
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(folder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListFilesAndFolders() throws Exception {
        final Path folder = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path file = this.write(new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(5));
        final Path subfolder = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        fileid.clear();
        await(() -> 2 == new PcloudListService(session, fileid).list(folder, new DisabledListProgressListener()).size());
        final AttributedList<Path> list = new PcloudListService(session, fileid).list(folder, new DisabledListProgressListener());
        final Path f = list.find(new SimplePathPredicate(file));
        assertNotNull(f);
        assertTrue(f.isFile());
        assertEquals(5L, f.attributes().getSize());
        assertEquals(file.attributes().getFileId(), f.attributes().getFileId());
        assertEquals(file.attributes().getModificationDate(), f.attributes().getModificationDate());
        assertNotNull(f.attributes().getETag());
        final Path d = list.find(new SimplePathPredicate(subfolder));
        assertNotNull(d);
        assertTrue(d.isDirectory());
        assertEquals(subfolder.attributes().getFileId(), d.attributes().getFileId());
        // Listing caches file ids
        assertEquals(file.attributes().getFileId(), fileid.getFileId(new Path(file).withAttributes(new ch.cyberduck.core.DefaultPathAttributes())));
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(folder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test(expected = NotfoundException.class)
    public void testListNotFound() throws Exception {
        new PcloudListService(session, fileid).list(new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new DisabledListProgressListener());
    }
}
