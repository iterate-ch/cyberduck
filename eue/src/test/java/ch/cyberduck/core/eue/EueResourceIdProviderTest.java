package ch.cyberduck.core.eue;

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

import ch.cyberduck.core.AbstractPath;
import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.apache.commons.lang3.RandomUtils;
import org.apache.commons.lang3.StringUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Collections;
import java.util.EnumSet;

import static ch.cyberduck.core.AbstractPath.Type.directory;
import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class EueResourceIdProviderTest extends AbstractEueSessionTest {

    @Test
    public void getFileIdRoot() throws Exception {
        assertEquals(EueResourceIdProvider.ROOT, new EueResourceIdProvider(session).getFileId(
                new Path("/", EnumSet.of(Path.Type.directory))));
    }

    @Test
    public void getFileIdTrash() throws Exception {
        assertEquals(EueResourceIdProvider.TRASH, new EueResourceIdProvider(session).getFileId(new Path("Gelöschte Dateien", EnumSet.of(directory))));
    }

    @Test
    public void testParseResourceUri() throws Exception {
        assertEquals("1030364733607248477", EueResourceIdProvider.getResourceIdFromResourceUri("../../resource/1030364733607248477"));
        assertEquals("1030365219475424239", EueResourceIdProvider.getResourceIdFromResourceUri("1030365219475424239"));
    }

    @Test
    public void testFindCaseInsensitive() throws Exception {
        final EueResourceIdProvider fileid = new EueResourceIdProvider(session);
        final Path folder = new EueDirectoryFeature(session, fileid).mkdir(new EueWriteFeature(session, fileid), new Path(new AlphanumericRandomStringService().random(), EnumSet.of(AbstractPath.Type.directory)), new TransferStatus());
        folder.withAttributes(new EueAttributesFinderFeature(session, fileid).find(folder));
        assertEquals(folder.attributes().getFileId(), fileid.getFileId(folder));
        assertEquals(folder.attributes().getFileId(), fileid.getFileId(new Path(StringUtils.lowerCase(folder.getAbsolute()), folder.getType())));
        assertEquals(folder.attributes().getFileId(), fileid.getFileId(new Path(StringUtils.upperCase(folder.getAbsolute()), folder.getType())));
        final Path file = createFile(fileid, new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(124));
        fileid.clear();
        assertEquals(file.attributes().getFileId(), fileid.getFileId(file));
        assertEquals(file.attributes().getFileId(), fileid.getFileId(new Path(StringUtils.lowerCase(file.getAbsolute()), file.getType())));
        assertEquals(file.attributes().getFileId(), fileid.getFileId(new Path(StringUtils.upperCase(file.getAbsolute()), file.getType())));
        new EueDeleteFeature(session, fileid).delete(Collections.singletonList(folder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Folder deleted and created again with the same name. Parent reference of subfolder still has the file id of
     * the deleted folder (MD-23606).
     */
    @Test
    public void testMkdirInReplacedFolder() throws Exception {
        final EueResourceIdProvider fileid = new EueResourceIdProvider(session);
        final Path home = new Path(String.valueOf(Path.DELIMITER), EnumSet.of(Path.Type.directory));
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new EueDirectoryFeature(session, fileid).mkdir(new EueWriteFeature(session, fileid), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String deletedFileId = folder.attributes().getFileId();
        assertNotNull(deletedFileId);
        new EueDeleteFeature(session, fileid).delete(Collections.singletonList(new Path(folder)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new EueDirectoryFeature(session, fileid).mkdir(new EueWriteFeature(session, fileid), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(deletedFileId, replaced.attributes().getFileId());
        // Parent reference with stale file id of deleted folder
        assertEquals(deletedFileId, folder.attributes().getFileId());
        assertEquals(replaced.attributes().getFileId(), fileid.getFileId(folder));
        final Path child = new EueDirectoryFeature(session, fileid).mkdir(new EueWriteFeature(session, fileid), new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotNull(child.attributes().getFileId());
        assertEquals(child.attributes().getFileId(), new EueResourceIdProvider(session).getFileId(new Path(new Path(home, name, EnumSet.of(Path.Type.directory)), child.getName(), EnumSet.of(Path.Type.directory))));
        new EueDeleteFeature(session, fileid).delete(Collections.singletonList(replaced), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Folder deleted and created again by another client. Listing must replace previously cached file id.
     */
    @Test
    public void testListUpdatesCachedFileId() throws Exception {
        final EueResourceIdProvider fileid = new EueResourceIdProvider(session);
        final Path home = new Path(String.valueOf(Path.DELIMITER), EnumSet.of(Path.Type.directory));
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new EueDirectoryFeature(session, fileid).mkdir(new EueWriteFeature(session, fileid), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String deletedFileId = folder.attributes().getFileId();
        assertEquals(deletedFileId, fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        // Other client with separate cache
        final EueResourceIdProvider other = new EueResourceIdProvider(session);
        new EueDeleteFeature(session, other).delete(Collections.singletonList(new Path(folder)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new EueDirectoryFeature(session, other).mkdir(new EueWriteFeature(session, other), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(deletedFileId, replaced.attributes().getFileId());
        // Stale cache until listing
        assertEquals(deletedFileId, fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        new EueListService(session, fileid).list(home, new DisabledListProgressListener());
        assertEquals(replaced.attributes().getFileId(), fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        new EueDeleteFeature(session, fileid).delete(Collections.singletonList(replaced), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Folder deleted and created again by another client. Not found failure must invalidate previously cached file id.
     */
    @Test
    public void testNotfoundInvalidatesCachedFileId() throws Exception {
        final EueResourceIdProvider fileid = new EueResourceIdProvider(session);
        final Path home = new Path(String.valueOf(Path.DELIMITER), EnumSet.of(Path.Type.directory));
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new EueDirectoryFeature(session, fileid).mkdir(new EueWriteFeature(session, fileid), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String deletedFileId = folder.attributes().getFileId();
        // Other client with separate cache
        final EueResourceIdProvider other = new EueResourceIdProvider(session);
        new EueDeleteFeature(session, other).delete(Collections.singletonList(new Path(folder)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new EueDirectoryFeature(session, other).mkdir(new EueWriteFeature(session, other), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(deletedFileId, replaced.attributes().getFileId());
        assertThrows(NotfoundException.class, () -> new EueAttributesFinderFeature(session, fileid).find(new Path(home, name, EnumSet.of(Path.Type.directory))));
        // Lookup by path after cache invalidated
        assertEquals(replaced.attributes().getFileId(), fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        assertEquals(replaced.attributes().getFileId(), new EueAttributesFinderFeature(session, fileid).find(new Path(home, name, EnumSet.of(Path.Type.directory))).getFileId());
        new EueDeleteFeature(session, fileid).delete(Collections.singletonList(replaced), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
