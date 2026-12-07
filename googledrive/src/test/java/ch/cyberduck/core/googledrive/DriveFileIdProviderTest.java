package ch.cyberduck.core.googledrive;

/*
 * Copyright (c) 2002-2016 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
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
import ch.cyberduck.core.DisabledPasswordCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.ListCanceledException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.features.Home;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.UUID;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class DriveFileIdProviderTest extends AbstractDriveTest {

    @Test
    public void testGetFileidRoot() throws Exception {
        assertNull(new DriveFileIdProvider(session).getFileId(Home.root()));
        assertEquals("root", new DriveFileIdProvider(session).getFileId(DriveHomeFinderService.MYDRIVE_FOLDER));
    }

    @Test
    public void testGetFileid() throws Exception {
        final Path test = new Path(DriveHomeFinderService.MYDRIVE_FOLDER, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final DriveFileIdProvider fileid = new DriveFileIdProvider(session);
        new DriveTouchFeature(session, fileid).touch(new DriveWriteFeature(session, fileid), test, new TransferStatus());
        assertNotNull(fileid.getFileId(test));
        new DriveDeleteFeature(session, fileid).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testGetFileidAccentCharacter() throws Exception {
        final Path test = new Path(DriveHomeFinderService.MYDRIVE_FOLDER, String.format("%sà", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file));
        final DriveFileIdProvider fileid = new DriveFileIdProvider(session);
        new DriveTouchFeature(session, fileid).touch(new DriveWriteFeature(session, fileid), test, new TransferStatus());
        assertNotNull(fileid.getFileId(test));
        new DriveDeleteFeature(session, fileid).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testGetFileidSingleQuoteCharacter() throws Exception {
        final Path test = new Path(DriveHomeFinderService.MYDRIVE_FOLDER, String.format("%s'", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file));
        final DriveFileIdProvider driveFileIdProvider = new DriveFileIdProvider(session);
        new DriveTouchFeature(session, driveFileIdProvider).touch(new DriveWriteFeature(session, driveFileIdProvider), test, new TransferStatus());
        assertNotNull(driveFileIdProvider.getFileId(test));
        new DriveDeleteFeature(session, driveFileIdProvider).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testGetFileidBackslashCharacter() throws Exception {
        final Path test = new Path(DriveHomeFinderService.MYDRIVE_FOLDER, String.format("%s\\", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file));
        final DriveFileIdProvider fileid = new DriveFileIdProvider(session);
        new DriveTouchFeature(session, fileid).touch(new DriveWriteFeature(session, fileid), test, new TransferStatus());
        assertNotNull(fileid.getFileId(test));
        new DriveDeleteFeature(session, fileid).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testGetFileidDoubleBackslashCharacter() throws Exception {
        final Path test = new Path(DriveHomeFinderService.MYDRIVE_FOLDER, String.format("%s\\\\", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file));
        final DriveFileIdProvider fileid = new DriveFileIdProvider(session);
        new DriveTouchFeature(session, fileid).touch(new DriveWriteFeature(session, fileid), test, new TransferStatus());
        assertNotNull(fileid.getFileId(test));
        new DriveDeleteFeature(session, fileid).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testGetFileidSameName() throws Exception {
        final String filename = new AlphanumericRandomStringService().random();
        final Path test1 = new Path(DriveHomeFinderService.MYDRIVE_FOLDER, filename, EnumSet.of(Path.Type.file));
        final DriveFileIdProvider fileid = new DriveFileIdProvider(session);
        final Path p1 = new DriveTouchFeature(session, fileid).touch(new DriveWriteFeature(session, fileid), test1, new TransferStatus());
        assertEquals(p1.attributes().getFileId(), fileid.getFileId(test1));
        new DriveDeleteFeature(session, fileid).delete(Collections.singletonList(test1), new DisabledPasswordCallback(), new Delete.DisabledCallback());
        final Path test2 = new Path(DriveHomeFinderService.MYDRIVE_FOLDER, filename, EnumSet.of(Path.Type.file));
        final Path p2 = new DriveTouchFeature(session, fileid).touch(new DriveWriteFeature(session, fileid), test2, new TransferStatus());
        assertEquals(p2.attributes().getFileId(), fileid.getFileId(test2));
        session.getClient().files().delete(p2.attributes().getFileId());
    }

    @Test
    public void testFileIdCollision() throws Exception {
        final DriveFileIdProvider fileid = new DriveFileIdProvider(session);
        final Path directory = new DriveDirectoryFeature(session, fileid).mkdir(
                new DriveWriteFeature(session, fileid), new Path(DriveHomeFinderService.MYDRIVE_FOLDER, UUID.randomUUID().toString(), EnumSet.of(Path.Type.directory)), new TransferStatus());

        final Path path2R = new Path(directory, "2R", EnumSet.of(Path.Type.directory));
        final Path path33 = new Path(directory, "33", EnumSet.of(Path.Type.directory));

        final Directory directoryFeature = new DriveDirectoryFeature(session, fileid);
        final Path path2RWithId = directoryFeature.mkdir(new DriveWriteFeature(session, fileid), path2R, new TransferStatus());
        assertNotNull(path2RWithId.attributes().getFileId());
        final Path path33WithId = directoryFeature.mkdir(new DriveWriteFeature(session, fileid), path33, new TransferStatus());
        assertNotNull(path33WithId.attributes().getFileId());
        assertNotEquals(path2RWithId.attributes().getFileId(), path33WithId.attributes().getFileId());

        final String fileId = fileid.getFileId(path33);

        assertEquals(fileId, path33WithId.attributes().getFileId());
        assertNotEquals(fileId, path2RWithId.attributes().getFileId());
        new DriveDeleteFeature(session, fileid).delete(Arrays.asList(path2RWithId, path33WithId, directory), new DisabledPasswordCallback(), new Delete.DisabledCallback());
    }

    /**
     * Folder deleted and created again with the same name. Parent reference of subfolder still has the file id of
     * the deleted folder (MD-23606).
     */
    @Test
    public void testMkdirInReplacedFolder() throws Exception {
        final DriveFileIdProvider fileid = new DriveFileIdProvider(session);
        final Path home = DriveHomeFinderService.MYDRIVE_FOLDER;
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new DriveDirectoryFeature(session, fileid).mkdir(new DriveWriteFeature(session, fileid), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String deletedFileId = folder.attributes().getFileId();
        assertNotNull(deletedFileId);
        new DriveDeleteFeature(session, fileid).delete(Collections.singletonList(new Path(folder)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new DriveDirectoryFeature(session, fileid).mkdir(new DriveWriteFeature(session, fileid), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(deletedFileId, replaced.attributes().getFileId());
        // Parent reference with stale file id of deleted folder
        assertEquals(deletedFileId, folder.attributes().getFileId());
        assertEquals(replaced.attributes().getFileId(), fileid.getFileId(folder));
        final Path child = new DriveDirectoryFeature(session, fileid).mkdir(new DriveWriteFeature(session, fileid), new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotNull(child.attributes().getFileId());
        assertEquals(child.attributes().getFileId(), new DriveFileIdProvider(session).getFileId(new Path(new Path(home, name, EnumSet.of(Path.Type.directory)), child.getName(), EnumSet.of(Path.Type.directory))));
        new DriveDeleteFeature(session, fileid).delete(Collections.singletonList(replaced), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Folder deleted and created again by another client. Listing must replace previously cached file id.
     */
    @Test
    public void testListUpdatesCachedFileId() throws Exception {
        final DriveFileIdProvider fileid = new DriveFileIdProvider(session);
        final Path home = DriveHomeFinderService.MYDRIVE_FOLDER;
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new DriveDirectoryFeature(session, fileid).mkdir(new DriveWriteFeature(session, fileid), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String deletedFileId = folder.attributes().getFileId();
        assertEquals(deletedFileId, fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        // Other client with separate cache
        final DriveFileIdProvider other = new DriveFileIdProvider(session);
        new DriveDeleteFeature(session, other).delete(Collections.singletonList(new Path(folder)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new DriveDirectoryFeature(session, other).mkdir(new DriveWriteFeature(session, other), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(deletedFileId, replaced.attributes().getFileId());
        // Stale cache until listing
        assertEquals(deletedFileId, fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        new DriveListService(session, fileid).list(home, new DisabledListProgressListener());
        assertEquals(replaced.attributes().getFileId(), fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        new DriveDeleteFeature(session, fileid).delete(Collections.singletonList(replaced), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Folder deleted and created again by another client. Listing canceled by callback must still replace previously cached file id.
     */
    @Test
    public void testCanceledListUpdatesCachedFileId() throws Exception {
        final DriveFileIdProvider fileid = new DriveFileIdProvider(session);
        final Path container = new DriveDirectoryFeature(session, fileid).mkdir(new DriveWriteFeature(session, fileid), new Path(DriveHomeFinderService.MYDRIVE_FOLDER, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new DriveDirectoryFeature(session, fileid).mkdir(new DriveWriteFeature(session, fileid), new Path(container, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String deletedFileId = folder.attributes().getFileId();
        // Other client with separate cache
        final DriveFileIdProvider other = new DriveFileIdProvider(session);
        new DriveDeleteFeature(session, other).delete(Collections.singletonList(new Path(folder)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new DriveDirectoryFeature(session, other).mkdir(new DriveWriteFeature(session, other), new Path(container, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(deletedFileId, replaced.attributes().getFileId());
        assertEquals(deletedFileId, fileid.getFileId(new Path(container, name, EnumSet.of(Path.Type.directory))));
        assertThrows(ListCanceledException.class, () -> new DriveListService(session, fileid).list(container, new DisabledListProgressListener() {
            @Override
            public void chunk(final Path directory, final AttributedList<Path> list) throws ListCanceledException {
                throw new ListCanceledException(list);
            }
        }));
        assertEquals(replaced.attributes().getFileId(), fileid.getFileId(new Path(container, name, EnumSet.of(Path.Type.directory))));
        new DriveDeleteFeature(session, fileid).delete(Collections.singletonList(container), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
