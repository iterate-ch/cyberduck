package ch.cyberduck.core.deepbox;

/*
 * Copyright (c) 2002-2024 iterate GmbH. All rights reserved.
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
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.SimplePathPredicate;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Collections;
import java.util.EnumSet;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class DeepboxIdProviderTest extends AbstractDeepboxTest {

    @Test
    public void testRoot() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path directory = new Path("/", EnumSet.of(Path.Type.directory, Path.Type.volume));
        assertNull(nodeid.getFileId(directory));
        assertThrows(NotfoundException.class, () -> nodeid.getDeepBoxNodeId(directory));
        assertThrows(NotfoundException.class, () -> nodeid.getBoxNodeId(directory));
        assertThrows(NotfoundException.class, () -> nodeid.getFourthLevelId(directory));
    }

    @Test
    public void testCompany() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path directory = new Path("/ORG 4 - DeepBox Desktop App/", EnumSet.of(Path.Type.directory, Path.Type.volume));
        assertEquals(ORG4, nodeid.getFileId(directory));
        assertEquals(ORG4, nodeid.getCompanyNodeId(directory));
        assertThrows(NotfoundException.class, () -> nodeid.getDeepBoxNodeId(directory));
        assertThrows(NotfoundException.class, () -> nodeid.getBoxNodeId(directory));
        assertThrows(NotfoundException.class, () -> nodeid.getFourthLevelId(directory));
    }

    @Test
    public void testDeepBox() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path directory = new Path("/ORG 4 - DeepBox Desktop App/ORG 4 - DeepBox Desktop App/", EnumSet.of(Path.Type.directory, Path.Type.volume));
        assertEquals(ORG4_DEEPBOX4, nodeid.getFileId(directory));
        assertEquals(ORG4, nodeid.getCompanyNodeId(directory));
        assertEquals(ORG4_DEEPBOX4, nodeid.getDeepBoxNodeId(directory));
        assertThrows(NotfoundException.class, () -> nodeid.getBoxNodeId(directory));
        assertThrows(NotfoundException.class, () -> nodeid.getFourthLevelId(directory));
    }

    @Test
    public void testSharedWithMe() {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path directory = new Path(String.format("/ORG 1 - DeepBox Desktop App/%s", DeepboxListService.SHARED), EnumSet.of(Path.Type.directory, Path.Type.volume));
        assertThrows(NotfoundException.class, () -> nodeid.getFileId(directory));
        assertThrows(NotfoundException.class, () -> nodeid.getDeepBoxNodeId(directory));
        assertThrows(NotfoundException.class, () -> nodeid.getBoxNodeId(directory));
        assertThrows(NotfoundException.class, () -> nodeid.getFourthLevelId(directory));
    }

    @Test
    public void testBox() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path directory = new Path("/ORG 4 - DeepBox Desktop App/ORG 4 - DeepBox Desktop App/ORG3:Box1/", EnumSet.of(Path.Type.directory, Path.Type.volume));
        assertEquals(ORG4_DEEPBOX4_BOX1, nodeid.getFileId(directory));
        assertEquals(ORG4_DEEPBOX4, nodeid.getDeepBoxNodeId(directory));
        assertEquals(ORG4_DEEPBOX4_BOX1, nodeid.getBoxNodeId(directory));
        assertThrows(NotfoundException.class, () -> nodeid.getFourthLevelId(directory));
    }

    @Test
    public void testSharedWithMe_Box() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path directory = new Path(String.format("/ORG 1 - DeepBox Desktop App/%s/Demo 1 (TEST) (1 Christian Gruber)", DeepboxListService.SHARED), EnumSet.of(Path.Type.directory, Path.Type.volume, AbstractPath.Type.shared));
        assertEquals(SHARED_DEEPBOX_BOX, nodeid.getFileId(directory));
        // Testing
        assertEquals(SHARED_DEEPBOX, nodeid.getDeepBoxNodeId(directory));
        assertEquals(SHARED_DEEPBOX_BOX, nodeid.getBoxNodeId(directory));
        assertThrows(NotfoundException.class, () -> nodeid.getFourthLevelId(directory));
    }

    @Test
    public void testSharedWithMe_BoxNameParentheses() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path directory = new Path(String.format("/ORG 1 - DeepBox Desktop App/%s/Demo 1 (TEST) (V2023 sp next (25.07.2023))", DeepboxListService.SHARED), EnumSet.of(Path.Type.directory, Path.Type.volume, AbstractPath.Type.shared));
        assertNotNull(nodeid.getFileId(directory));
        // Testing
        assertEquals(SHARED_DEEPBOX, nodeid.getDeepBoxNodeId(directory));
        assertThrows(NotfoundException.class, () -> nodeid.getFourthLevelId(directory));
    }

    @Test
    public void testInbox() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path directory = new Path("/ORG 4 - DeepBox Desktop App/ORG 4 - DeepBox Desktop App/ORG3:Box1/Inbox/", EnumSet.of(Path.Type.directory, Path.Type.volume));
        assertEquals("dc37e9db-36e9-4330-881c-730789aaa8ce", nodeid.getFileId(directory));
        assertEquals(ORG4, nodeid.getCompanyNodeId(directory));
        assertEquals(ORG4_DEEPBOX4, nodeid.getDeepBoxNodeId(directory));
        assertEquals(ORG4_DEEPBOX4_BOX1, nodeid.getBoxNodeId(directory));
        // Inbox
        assertEquals("dc37e9db-36e9-4330-881c-730789aaa8ce", nodeid.getFourthLevelId(directory));
    }

    @Test
    public void testSharedWithMe_Inbox() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path directory = new Path(String.format("/ORG 1 - DeepBox Desktop App/%s/Demo 1 (TEST) (1 Christian Gruber)/Inbox", DeepboxListService.SHARED), EnumSet.of(Path.Type.directory, Path.Type.volume, AbstractPath.Type.shared));
        assertEquals("b13b6754-2b9a-4867-888c-cbd72fe353c3", nodeid.getFileId(directory));
        assertEquals(ORG1, nodeid.getCompanyNodeId(directory));
        // Testing
        assertEquals(SHARED_DEEPBOX, nodeid.getDeepBoxNodeId(directory));
        assertEquals(SHARED_DEEPBOX_BOX, nodeid.getBoxNodeId(directory));
        // Inbox
        assertEquals("b13b6754-2b9a-4867-888c-cbd72fe353c3", nodeid.getFourthLevelId(directory));
    }

    @Test
    public void testTrash() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path directory = new Path("/ORG 4 - DeepBox Desktop App/ORG 4 - DeepBox Desktop App/ORG3:Box1/Trash/", EnumSet.of(Path.Type.directory, Path.Type.volume));
        assertEquals("1fc77175-f2a7-4b65-bd38-9aaeb9272a90", nodeid.getFileId(directory));
        assertEquals(ORG4, nodeid.getCompanyNodeId(directory));
        assertEquals(ORG4_DEEPBOX4, nodeid.getDeepBoxNodeId(directory));
        assertEquals(ORG4_DEEPBOX4_BOX1, nodeid.getBoxNodeId(directory));
        // Trash
        assertEquals("1fc77175-f2a7-4b65-bd38-9aaeb9272a90", nodeid.getFourthLevelId(directory));
    }

    @Test
    public void testDocuments() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path directory = new Path("/ORG 4 - DeepBox Desktop App/ORG 4 - DeepBox Desktop App/ORG3:Box1/Documents/", EnumSet.of(Path.Type.directory, Path.Type.volume));
        assertEquals("ec5f9666-f99e-47ad-bc8c-41da9f1324e2", nodeid.getFileId(directory));
        assertEquals(ORG4, nodeid.getCompanyNodeId(directory));
        assertEquals(ORG4_DEEPBOX4, nodeid.getDeepBoxNodeId(directory));
        assertEquals(ORG4_DEEPBOX4_BOX1, nodeid.getBoxNodeId(directory));
        // Documents
        assertEquals("ec5f9666-f99e-47ad-bc8c-41da9f1324e2", nodeid.getFourthLevelId(directory));
    }

    @Test
    public void testAuditing() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path directory = new Path("/ORG 4 - DeepBox Desktop App/ORG 4 - DeepBox Desktop App/ORG3:Box1/Documents/Invoices : Receipts/", EnumSet.of(Path.Type.directory, Path.Type.volume));
        assertEquals("e9ad9677-0883-4751-817f-8407a590dc9d", nodeid.getFileId(directory));
        assertEquals(ORG4, nodeid.getCompanyNodeId(directory));
        assertEquals(ORG4_DEEPBOX4, nodeid.getDeepBoxNodeId(directory));
        assertEquals(ORG4_DEEPBOX4_BOX1, nodeid.getBoxNodeId(directory));
        // Documents
        assertEquals("ec5f9666-f99e-47ad-bc8c-41da9f1324e2", nodeid.getFourthLevelId(directory));
    }

    @Test
    public void testFile() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path file = new Path("/ORG 4 - DeepBox Desktop App/ORG 4 - DeepBox Desktop App/ORG3:Box1/Documents/Invoices : Receipts/RE-IN - Copy1.pdf", EnumSet.of(Path.Type.file));
        assertEquals("c38d7abf-4d37-4303-8061-d76efd4e77b0", nodeid.getFileId(file));
        assertEquals(ORG4, nodeid.getCompanyNodeId(file));
        assertEquals(ORG4_DEEPBOX4, nodeid.getDeepBoxNodeId(file));
        assertEquals(ORG4_DEEPBOX4_BOX1, nodeid.getBoxNodeId(file));
        // Documents
        assertEquals("ec5f9666-f99e-47ad-bc8c-41da9f1324e2", nodeid.getFourthLevelId(file));
    }

    @Test
    public void testSharedWithMe_File() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path file = new Path(String.format("/ORG 1 - DeepBox Desktop App/%s/Demo 1 (TEST) (1 Christian Gruber)/Documents/Bookkeeping/screenshot.png", DeepboxListService.SHARED), EnumSet.of(Path.Type.directory, Path.Type.volume, AbstractPath.Type.shared));
        assertEquals("0fb9536b-391c-4d07-bcff-0d6d0e7cd2d7", nodeid.getFileId(file));
        assertEquals(ORG1, nodeid.getCompanyNodeId(file));
        // Testing
        assertEquals(SHARED_DEEPBOX, nodeid.getDeepBoxNodeId(file));
        assertEquals(SHARED_DEEPBOX_BOX, nodeid.getBoxNodeId(file));
        // Documents
        assertEquals("8e40548c-6367-4e19-9ee3-2590a89c8f1a", nodeid.getFourthLevelId(file));
    }

    @Test
    public void testNormalizeSharedWithMe() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path directory = new Path(String.format("/ORG 1 - DeepBox Desktop App/%s/Demo 1 (TEST) (1 Christian Gruber)/", DeepboxListService.SHARED), EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path reference = new Path("/ORG 1 - DeepBox Desktop App/Testing/1 Christian Gruber/", EnumSet.of(Path.Type.directory, Path.Type.volume, AbstractPath.Type.shared));
        final Path normalized = nodeid.normalize(directory);
        assertNull(normalized.attributes().getFileId());
        assertEquals(new SimplePathPredicate(reference), new SimplePathPredicate(normalized));
    }

    @Test
    public void testNormalizeInboxInSharedWithMe() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final Path directory = new Path(String.format("/ORG 1 - DeepBox Desktop App/%s/Demo 1 (TEST) (1 Christian Gruber)/Inbox/", DeepboxListService.SHARED), EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path reference = new Path("/ORG 1 - DeepBox Desktop App/Testing/1 Christian Gruber/Inbox/", EnumSet.of(Path.Type.directory, Path.Type.volume, AbstractPath.Type.shared));
        final Path normalized = nodeid.normalize(directory);
        assertEquals(new SimplePathPredicate(reference), new SimplePathPredicate(normalized));
    }

    /**
     * Folder deleted and created again with the same name. Parent reference of subfolder still has the file id of
     * the deleted folder (MD-23606).
     */
    @Test
    public void testMkdirInReplacedFolder() throws Exception {
        final DeepboxIdProvider fileid = new DeepboxIdProvider(session);
        final Path home = new Path("/ORG 4 - DeepBox Desktop App/ORG 4 - DeepBox Desktop App/ORG3:Box1/Documents", EnumSet.of(Path.Type.directory));
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new DeepboxDirectoryFeature(session, fileid).mkdir(new DeepboxWriteFeature(session, fileid), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String deletedFileId = folder.attributes().getFileId();
        assertNotNull(deletedFileId);
        new DeepboxDeleteFeature(session, fileid).delete(Collections.singletonList(new Path(folder)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new DeepboxDirectoryFeature(session, fileid).mkdir(new DeepboxWriteFeature(session, fileid), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(deletedFileId, replaced.attributes().getFileId());
        // Parent reference with stale file id of deleted folder
        assertEquals(deletedFileId, folder.attributes().getFileId());
        assertEquals(replaced.attributes().getFileId(), fileid.getFileId(folder));
        final Path child = new DeepboxDirectoryFeature(session, fileid).mkdir(new DeepboxWriteFeature(session, fileid), new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotNull(child.attributes().getFileId());
        assertEquals(child.attributes().getFileId(), new DeepboxIdProvider(session).getFileId(new Path(new Path(home, name, EnumSet.of(Path.Type.directory)), child.getName(), EnumSet.of(Path.Type.directory))));
        new DeepboxDeleteFeature(session, fileid).delete(Collections.singletonList(replaced), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Folder deleted and created again by another client. Listing must replace previously cached file id.
     */
    @Test
    public void testListUpdatesCachedFileId() throws Exception {
        final DeepboxIdProvider fileid = new DeepboxIdProvider(session);
        final Path home = new Path("/ORG 4 - DeepBox Desktop App/ORG 4 - DeepBox Desktop App/ORG3:Box1/Documents", EnumSet.of(Path.Type.directory));
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new DeepboxDirectoryFeature(session, fileid).mkdir(new DeepboxWriteFeature(session, fileid), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String deletedFileId = folder.attributes().getFileId();
        assertEquals(deletedFileId, fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        // Other client with separate cache
        final DeepboxIdProvider other = new DeepboxIdProvider(session);
        new DeepboxDeleteFeature(session, other).delete(Collections.singletonList(new Path(folder)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new DeepboxDirectoryFeature(session, other).mkdir(new DeepboxWriteFeature(session, other), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(deletedFileId, replaced.attributes().getFileId());
        // Stale cache until listing
        assertEquals(deletedFileId, fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        new DeepboxListService(session, fileid).list(home, new DisabledListProgressListener());
        assertEquals(replaced.attributes().getFileId(), fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        new DeepboxDeleteFeature(session, fileid).delete(Collections.singletonList(replaced), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Item in box shared with me deleted and created again using original path must update cache entry with
     * normalized path used for lookup
     */
    @Test
    public void testCacheSharedWithMeNormalized() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final String name = new AlphanumericRandomStringService().random();
        final Path file = new Path(String.format("/ORG 1 - DeepBox Desktop App/%s/Demo 1 (TEST) (1 Christian Gruber)/Documents/%s", DeepboxListService.SHARED, name), EnumSet.of(Path.Type.file));
        final Path normalized = new Path(String.format("/ORG 1 - DeepBox Desktop App/Testing/1 Christian Gruber/Documents/%s", name), EnumSet.of(Path.Type.file));
        assertEquals(new SimplePathPredicate(normalized), new SimplePathPredicate(nodeid.normalize(file)));
        // Cached with normalized path from listing
        nodeid.cache(new Path(normalized), "deleted");
        assertEquals("deleted", nodeid.getFileId(new Path(file)));
        // Delete with original path
        nodeid.cache(new Path(file), null);
        assertEquals("fresh", nodeid.getFileId(new Path(file.getParent(), name, EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("fresh"))));
        assertEquals("fresh", nodeid.getFileId(new Path(normalized.getParent(), name, EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("fresh"))));
        // Create with original path
        final Path created = new Path(file);
        nodeid.cache(created, "replaced");
        assertEquals("replaced", created.attributes().getFileId());
        assertEquals("replaced", nodeid.getFileId(new Path(file)));
        assertEquals("replaced", nodeid.getFileId(new Path(normalized)));
        assertEquals("replaced", nodeid.getFileId(new Path(file.getParent(), name, EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("deleted"))));
    }

    /**
     * Folder in box shared with me deleted using original path must invalidate cached children with normalized path
     */
    @Test
    public void testCacheSharedWithMeNormalizedChildren() throws Exception {
        final DeepboxIdProvider nodeid = new DeepboxIdProvider(session);
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new Path(String.format("/ORG 1 - DeepBox Desktop App/%s/Demo 1 (TEST) (1 Christian Gruber)/Documents/%s", DeepboxListService.SHARED, name), EnumSet.of(Path.Type.directory));
        final Path normalized = new Path(String.format("/ORG 1 - DeepBox Desktop App/Testing/1 Christian Gruber/Documents/%s", name), EnumSet.of(Path.Type.directory));
        nodeid.cache(new Path(normalized), "folder");
        nodeid.cache(new Path(normalized, "child", EnumSet.of(Path.Type.file)), "child");
        nodeid.cache(new Path(folder), null);
        assertEquals("fresh", nodeid.getFileId(new Path(folder, "child", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("fresh"))));
        assertEquals("fresh", nodeid.getFileId(new Path(normalized, "child", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("fresh"))));
    }
}
