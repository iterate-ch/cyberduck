package ch.cyberduck.core.sds;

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

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Copy;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Optional;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class SDSMoveFeatureTest extends AbstractSDSTest {

    @Test
    public void testMoveDirectory() throws Exception {
        final SDSNodeIdProvider nodeid = new SDSNodeIdProvider(session);
        final Path room = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final String foldername = new AlphanumericRandomStringService().random();
        final Path test = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(room, foldername, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path target = new Path(room, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        new SDSMoveFeature(session, nodeid).move(test, target, new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertThrows(NotfoundException.class, () -> new SDSMoveFeature(session, nodeid).move(test, target, new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop));
        assertEquals(0, session.getMetrics().get(Copy.class));
        assertFalse(new SDSFindFeature(session, nodeid).find(new Path(room, foldername, EnumSet.of(Path.Type.directory))));
        assertTrue(new SDSFindFeature(session, nodeid).find(target));
        new SDSDeleteFeature(session, nodeid).delete(Collections.singletonList(room), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test(expected = InteroperabilityException.class)
    public void testMoveDirectoryToRoot() throws Exception {
        final SDSNodeIdProvider nodeid = new SDSNodeIdProvider(session);
        final Path room = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final Path test = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(room, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path target = new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        final SDSMoveFeature move = new SDSMoveFeature(session, nodeid);
        assertFalse(move.isSupported(test, Optional.of(target)));
        move.move(test, target, new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertEquals(0, session.getMetrics().get(Copy.class));
        assertFalse(new SDSFindFeature(session, nodeid).find(test));
        assertTrue(new SDSFindFeature(session, nodeid).find(target));
        new SDSDeleteFeature(session, nodeid).delete(Collections.singletonList(room), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testMoveRoomToDirectory() throws Exception {
        final SDSNodeIdProvider nodeid = new SDSNodeIdProvider(session);
        final Path room = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final Path target = new Path(room, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        final Path test = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final SDSMoveFeature move = new SDSMoveFeature(session, nodeid);
        assertFalse(move.isSupported(test, Optional.of(target)));
    }

    @Test
    public void testMoveSubroom() throws Exception {
        final SDSNodeIdProvider nodeid = new SDSNodeIdProvider(session);
        final Path room = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final Path target = new Path(room, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        final Path subroom = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(room,
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final SDSMoveFeature move = new SDSMoveFeature(session, nodeid);
        assertTrue(move.isSupported(subroom, Optional.of(target)));
        move.move(subroom, target, new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertEquals(0, session.getMetrics().get(Copy.class));
        subroom.attributes().setVersionId(null);
        assertFalse(new SDSFindFeature(session, nodeid).find(subroom));
        assertTrue(new SDSFindFeature(session, nodeid).find(target));
        new SDSDeleteFeature(session, nodeid).delete(Collections.singletonList(room), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testMoveDataRoom() throws Exception {
        final SDSNodeIdProvider nodeid = new SDSNodeIdProvider(session);
        final String directoryname = new AlphanumericRandomStringService().random();
        final Path test = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(directoryname, EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final Path target = new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume));
        new SDSMoveFeature(session, nodeid).move(test, target, new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertEquals(0, session.getMetrics().get(Copy.class));
        assertFalse(new SDSFindFeature(session, nodeid).find(new Path(directoryname, EnumSet.of(Path.Type.directory, Path.Type.volume))));
        assertTrue(new SDSFindFeature(session, nodeid).find(target));
        new SDSDeleteFeature(session, nodeid).delete(Collections.singletonList(target), LoginCallback.noop, new Delete.DisabledCallback());
    }


    @Test
    public void testMoveOverride() throws Exception {
        final SDSNodeIdProvider nodeid = new SDSNodeIdProvider(session);
        final Path room = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final String filename = new AlphanumericRandomStringService().random();
        final Path test = new SDSTouchFeature(session, nodeid).touch(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(room, filename, EnumSet.of(Path.Type.file)), new TransferStatus());
        final Path target = new SDSTouchFeature(session, nodeid).touch(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(room, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        new SDSMoveFeature(session, nodeid).move(test, target, new TransferStatus().setExists(true), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertFalse(new SDSFindFeature(session, nodeid).find(new Path(room, filename, EnumSet.of(Path.Type.file))));
        assertTrue(new SDSFindFeature(session, nodeid).find(target));
        new SDSDeleteFeature(session, nodeid).delete(Collections.singletonList(room), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testMoveToDifferentParentAndRename() throws Exception {
        final SDSNodeIdProvider nodeid = new SDSNodeIdProvider(session);
        final Path room = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final String filename = new AlphanumericRandomStringService().random();
        final Path test = new SDSTouchFeature(session, nodeid).touch(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(room, filename, EnumSet.of(Path.Type.file)), new TransferStatus());
        final Path target = new SDSTouchFeature(session, nodeid).touch(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(room, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        new SDSMoveFeature(session, nodeid).move(test, target, new TransferStatus().setExists(true), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertFalse(new SDSFindFeature(session, nodeid).find(new Path(room, filename, EnumSet.of(Path.Type.file))));
        assertTrue(new SDSFindFeature(session, nodeid).find(target));
        new SDSDeleteFeature(session, nodeid).delete(Collections.singletonList(room), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test(expected = NotfoundException.class)
    public void testMoveNotFound() throws Exception {
        final Path room = new Path(
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path test = new Path(room, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final SDSNodeIdProvider nodeid = new SDSNodeIdProvider(session);
        new SDSMoveFeature(session, nodeid).move(test, new Path(room, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
    }

    /**
     * Rename folder replaced after source path was obtained. Must cache node id of replaced folder for target.
     */
    @Test
    public void testRenameReplacedFolder() throws Exception {
        final SDSNodeIdProvider nodeid = new SDSNodeIdProvider(session);
        final Path room = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(room, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String deletedNodeId = folder.attributes().getVersionId();
        new SDSDeleteFeature(session, nodeid).delete(Collections.singletonList(new Path(folder)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(room, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(deletedNodeId, replaced.attributes().getVersionId());
        // Source with stale node id of deleted folder
        assertEquals(deletedNodeId, folder.attributes().getVersionId());
        final Path target = new Path(room, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        final Path renamed = new SDSMoveFeature(session, nodeid).move(folder, target, new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertEquals(replaced.attributes().getVersionId(), renamed.attributes().getVersionId());
        assertEquals(replaced.attributes().getVersionId(), nodeid.getVersionId(new Path(target)));
        assertEquals(replaced.attributes().getVersionId(), new SDSNodeIdProvider(session).getVersionId(new Path(target)));
        new SDSDeleteFeature(session, nodeid).delete(Collections.singletonList(room), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Move folder replaced after source path was obtained to different parent. Must cache node id of replaced folder for target.
     */
    @Test
    public void testMoveReplacedFolderToDifferentParent() throws Exception {
        final SDSNodeIdProvider nodeid = new SDSNodeIdProvider(session);
        final Path room = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final Path parent = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(room,
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(room, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String deletedNodeId = folder.attributes().getVersionId();
        new SDSDeleteFeature(session, nodeid).delete(Collections.singletonList(new Path(folder)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(room, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(deletedNodeId, replaced.attributes().getVersionId());
        final Path target = new Path(parent, name, EnumSet.of(Path.Type.directory));
        final Path moved = new SDSMoveFeature(session, nodeid).move(folder, target, new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertEquals(replaced.attributes().getVersionId(), moved.attributes().getVersionId());
        assertEquals(replaced.attributes().getVersionId(), nodeid.getVersionId(new Path(target)));
        assertEquals(replaced.attributes().getVersionId(), new SDSNodeIdProvider(session).getVersionId(new Path(target)));
        new SDSDeleteFeature(session, nodeid).delete(Collections.singletonList(room), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Rename room replaced after source path was obtained. Must cache node id of replaced room for target.
     */
    @Test
    public void testRenameReplacedRoom() throws Exception {
        final SDSNodeIdProvider nodeid = new SDSNodeIdProvider(session);
        final String name = new AlphanumericRandomStringService().random();
        final Path room = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(
                name, EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final String deletedNodeId = room.attributes().getVersionId();
        new SDSDeleteFeature(session, nodeid).delete(Collections.singletonList(new Path(room)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new SDSDirectoryFeature(session, nodeid).mkdir(new SDSDirectS3MultipartWriteFeature(session, nodeid), new Path(
                name, EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        assertNotEquals(deletedNodeId, replaced.attributes().getVersionId());
        final Path target = new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path renamed = new SDSMoveFeature(session, nodeid).move(room, target, new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertEquals(replaced.attributes().getVersionId(), renamed.attributes().getVersionId());
        assertEquals(replaced.attributes().getVersionId(), nodeid.getVersionId(new Path(target)));
        new SDSDeleteFeature(session, nodeid).delete(Collections.singletonList(renamed), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
