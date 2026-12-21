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
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.shared.DefaultFindFeature;
import ch.cyberduck.core.shared.DefaultHomeFinderService;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class PcloudMoveCopyFeatureTest extends AbstractPcloudTest {

    @Test
    public void testRenameFile() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final Path test = this.write(new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(10));
        final Path target = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final String id = test.attributes().getFileId();
        assertNotNull(id);
        final Path renamed = new PcloudMoveFeature(session, fileid).move(test, target, new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertEquals(id, renamed.attributes().getFileId());
        await(() -> !new DefaultFindFeature(session).find(new Path(test).withAttributes(new ch.cyberduck.core.DefaultPathAttributes())));
        await(() -> new DefaultFindFeature(session).find(target));
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(renamed), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testMoveFolderReplace() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final Path source = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path file = this.write(new Path(source, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(10));
        final Path target = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String id = source.attributes().getFileId();
        assertNotNull(id);
        final Path moved = new PcloudMoveFeature(session, fileid).move(source, target, new TransferStatus().setExists(true), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertEquals(id, moved.attributes().getFileId());
        await(() -> new DefaultFindFeature(session).find(new Path(target, file.getName(), EnumSet.of(Path.Type.file))));
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(moved), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testCopyFile() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final Path test = this.write(new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(10));
        final Path target = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final Path copy = new PcloudCopyFeature(session, fileid).copy(test, target, new TransferStatus(), ConnectionCallback.noop, StreamListener.noop);
        assertNotEquals(test.attributes().getFileId(), copy.attributes().getFileId());
        assertEquals(10L, copy.attributes().getSize());
        await(() -> new DefaultFindFeature(session).find(test));
        await(() -> new DefaultFindFeature(session).find(target));
        new PcloudDeleteFeature(session, fileid).delete(Arrays.asList(test, copy), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testCopyFolderWithNewName() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final Path source = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path file = this.write(new Path(source, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(10));
        // Server side copy of folder contents may briefly lag behind upload
        await(() -> new DefaultFindFeature(session).find(file));
        final Path target = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        final Path copy = new PcloudCopyFeature(session, fileid).copy(source, target, new TransferStatus(), ConnectionCallback.noop, StreamListener.noop);
        assertNotEquals(source.attributes().getFileId(), copy.attributes().getFileId());
        await(() -> new DefaultFindFeature(session).find(new Path(target, file.getName(), EnumSet.of(Path.Type.file))));
        await(() -> new DefaultFindFeature(session).find(file));
        new PcloudDeleteFeature(session, fileid).delete(Arrays.asList(source, copy), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testMoveFileToFolder() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final Path folder = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path test = this.write(new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(10));
        final String id = test.attributes().getFileId();
        final Path target = new Path(folder, test.getName(), EnumSet.of(Path.Type.file));
        final Path moved = new PcloudMoveFeature(session, fileid).move(test, target, new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertEquals(id, moved.attributes().getFileId());
        assertEquals(10L, new PcloudAttributesFinderFeature(session, fileid).find(target).getSize());
        await(() -> new DefaultFindFeature(session).find(target));
        await(() -> !new DefaultFindFeature(session).find(new Path(home, test.getName(), EnumSet.of(Path.Type.file))));
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(folder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testMoveFileReplace() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final Path test = this.write(new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(10));
        final String id = test.attributes().getFileId();
        final Path target = this.write(new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(20));
        final Path moved = new PcloudMoveFeature(session, fileid).move(test, target, new TransferStatus().setExists(true), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertEquals(id, moved.attributes().getFileId());
        assertEquals(10L, new PcloudAttributesFinderFeature(session, fileid).find(moved).getSize());
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(moved), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test(expected = NotfoundException.class)
    public void testMoveNotFound() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        new PcloudMoveFeature(session, fileid).move(new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)),
                new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
    }

    @Test
    public void testCopyFileReplace() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final Path test = this.write(new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(10));
        final Path target = this.write(new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(20));
        final Path copy = new PcloudCopyFeature(session, fileid).copy(test, target, new TransferStatus().setExists(true), ConnectionCallback.noop, StreamListener.noop);
        assertEquals(10L, copy.attributes().getSize());
        assertEquals(10L, new PcloudAttributesFinderFeature(session, fileid).find(copy).getSize());
        await(() -> 1 == new PcloudListService(session, fileid).list(home, new DisabledListProgressListener()).filter(
                f -> f.getName().equals(target.getName())).size());
        new PcloudDeleteFeature(session, fileid).delete(Arrays.asList(test, copy), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testCopyFolderMerge() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final Path source = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path file = this.write(new Path(source, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(10));
        final String same = new AlphanumericRandomStringService().random();
        final byte[] content = RandomUtils.nextBytes(20);
        this.write(new Path(source, same, EnumSet.of(Path.Type.file)), content);
        final Path target = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path existing = this.write(new Path(target, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(10));
        this.write(new Path(target, same, EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(30));
        final String id = target.attributes().getFileId();
        assertNotNull(id);
        await(() -> new DefaultFindFeature(session).find(new Path(source, same, EnumSet.of(Path.Type.file))));
        final Path copy = new PcloudCopyFeature(session, fileid).copy(source, target, new TransferStatus().setExists(true), ConnectionCallback.noop, StreamListener.noop);
        // Existing folder is kept
        assertEquals(id, copy.attributes().getFileId());
        await(() -> new DefaultFindFeature(session).find(new Path(copy, file.getName(), EnumSet.of(Path.Type.file))));
        // File only in target is kept
        assertTrue(new DefaultFindFeature(session).find(new Path(copy, existing.getName(), EnumSet.of(Path.Type.file))));
        // File with same name is overwritten with source
        await(() -> content.length == new PcloudAttributesFinderFeature(session, fileid).find(new Path(copy, same, EnumSet.of(Path.Type.file))).getSize());
        new PcloudDeleteFeature(session, fileid).delete(Arrays.asList(source, copy), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test(expected = NotfoundException.class)
    public void testCopyNotFound() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        new PcloudCopyFeature(session, fileid).copy(new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)),
                new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus(), ConnectionCallback.noop, StreamListener.noop);
    }

    @Test
    public void testCopyFolderOntoItself() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final Path source = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path file = this.write(new Path(source, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(10));
        final Path copy = new PcloudCopyFeature(session, fileid).copy(source, new Path(source), new TransferStatus().setExists(true), ConnectionCallback.noop, StreamListener.noop);
        assertEquals(source.attributes().getFileId(), copy.attributes().getFileId());
        assertEquals(10L, new PcloudAttributesFinderFeature(session, fileid).find(file).getSize());
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(source), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
