package ch.cyberduck.core.box;

/*
 * Copyright (c) 2002-2021 iterate GmbH. All rights reserved.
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
import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.exception.ListCanceledException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.shared.DefaultHomeFinderService;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.apache.commons.lang3.StringUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Collections;
import java.util.EnumSet;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class BoxFileidProviderTest extends AbstractBoxTest {

    @Test
    public void getFileIdRoot() throws Exception {
        assertEquals(BoxFileidProvider.ROOT, new BoxFileidProvider(session).getFileId(
                new Path("/", EnumSet.of(Path.Type.directory))));
    }

    @Test
    public void getFileIdFile() throws Exception {
        final BoxFileidProvider nodeid = new BoxFileidProvider(session);
        final Path home = new DefaultHomeFinderService(session).find();
        final String name = String.format("%s%s", new AlphanumericRandomStringService().random(), new AlphanumericRandomStringService().random());
        final Path file = new BoxTouchFeature(session, nodeid).touch(new BoxWriteFeature(session, nodeid), new Path(home, name, EnumSet.of(Path.Type.file)), new TransferStatus());
        nodeid.clear();
        final String nodeId = nodeid.getFileId(new Path(home, name, EnumSet.of(Path.Type.file)));
        assertNotNull(nodeId);
        nodeid.clear();
        assertEquals(nodeId, nodeid.getFileId(new Path(home.withAttributes(PathAttributes.EMPTY), name, EnumSet.of(Path.Type.file))));
        nodeid.clear();
        assertEquals(nodeId, nodeid.getFileId(new Path(home, StringUtils.upperCase(name), EnumSet.of(Path.Type.file))));
        nodeid.clear();
        assertEquals(nodeId, nodeid.getFileId(new Path(home, StringUtils.lowerCase(name), EnumSet.of(Path.Type.file))));
        try {
            assertNull(nodeid.getFileId(new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file))));
            fail();
        }
        catch(NotfoundException e) {
            // Expected
        }
        new BoxDeleteFeature(session, nodeid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Folder deleted and created again with the same name. Parent reference of subfolder still has the file id of
     * the deleted folder (MD-23606).
     */
    @Test
    public void testMkdirInReplacedFolder() throws Exception {
        final BoxFileidProvider fileid = new BoxFileidProvider(session);
        final Path home = new DefaultHomeFinderService(session).find();
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new BoxDirectoryFeature(session, fileid).mkdir(new BoxWriteFeature(session, fileid), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String deletedFileId = folder.attributes().getFileId();
        assertNotNull(deletedFileId);
        new BoxDeleteFeature(session, fileid).delete(Collections.singletonList(new Path(folder)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new BoxDirectoryFeature(session, fileid).mkdir(new BoxWriteFeature(session, fileid), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(deletedFileId, replaced.attributes().getFileId());
        // Parent reference with stale file id of deleted folder
        assertEquals(deletedFileId, folder.attributes().getFileId());
        assertEquals(replaced.attributes().getFileId(), fileid.getFileId(folder));
        final Path child = new BoxDirectoryFeature(session, fileid).mkdir(new BoxWriteFeature(session, fileid), new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotNull(child.attributes().getFileId());
        assertEquals(child.attributes().getFileId(), new BoxFileidProvider(session).getFileId(new Path(new Path(home, name, EnumSet.of(Path.Type.directory)), child.getName(), EnumSet.of(Path.Type.directory))));
        new BoxDeleteFeature(session, fileid).delete(Collections.singletonList(replaced), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Folder deleted and created again by another client. Listing must replace previously cached file id.
     */
    @Test
    public void testListUpdatesCachedFileId() throws Exception {
        final BoxFileidProvider fileid = new BoxFileidProvider(session);
        final Path home = new DefaultHomeFinderService(session).find();
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new BoxDirectoryFeature(session, fileid).mkdir(new BoxWriteFeature(session, fileid), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String deletedFileId = folder.attributes().getFileId();
        assertEquals(deletedFileId, fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        // Other client with separate cache
        final BoxFileidProvider other = new BoxFileidProvider(session);
        new BoxDeleteFeature(session, other).delete(Collections.singletonList(new Path(folder)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new BoxDirectoryFeature(session, other).mkdir(new BoxWriteFeature(session, other), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(deletedFileId, replaced.attributes().getFileId());
        // Stale cache until listing
        assertEquals(deletedFileId, fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        new BoxListService(session, fileid).list(home, new DisabledListProgressListener());
        assertEquals(replaced.attributes().getFileId(), fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        new BoxDeleteFeature(session, fileid).delete(Collections.singletonList(replaced), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Folder deleted and created again by another client. Listing canceled by callback must still replace previously cached file id.
     */
    @Test
    public void testCanceledListUpdatesCachedFileId() throws Exception {
        final BoxFileidProvider fileid = new BoxFileidProvider(session);
        final Path container = new BoxDirectoryFeature(session, fileid).mkdir(new BoxWriteFeature(session, fileid), new Path(new DefaultHomeFinderService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new BoxDirectoryFeature(session, fileid).mkdir(new BoxWriteFeature(session, fileid), new Path(container, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String deletedFileId = folder.attributes().getFileId();
        // Other client with separate cache
        final BoxFileidProvider other = new BoxFileidProvider(session);
        new BoxDeleteFeature(session, other).delete(Collections.singletonList(new Path(folder)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new BoxDirectoryFeature(session, other).mkdir(new BoxWriteFeature(session, other), new Path(container, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(deletedFileId, replaced.attributes().getFileId());
        assertEquals(deletedFileId, fileid.getFileId(new Path(container, name, EnumSet.of(Path.Type.directory))));
        assertThrows(ListCanceledException.class, () -> new BoxListService(session, fileid).list(container, new DisabledListProgressListener() {
            @Override
            public void chunk(final Path directory, final AttributedList<Path> list) throws ListCanceledException {
                throw new ListCanceledException(list);
            }
        }));
        assertEquals(replaced.attributes().getFileId(), fileid.getFileId(new Path(container, name, EnumSet.of(Path.Type.directory))));
        new BoxDeleteFeature(session, fileid).delete(Collections.singletonList(container), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
