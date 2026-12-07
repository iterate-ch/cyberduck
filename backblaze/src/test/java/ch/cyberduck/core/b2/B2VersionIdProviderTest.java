package ch.cyberduck.core.b2;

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
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.DisabledPasswordCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class B2VersionIdProviderTest extends AbstractB2Test {

    @Test
    public void getFileIdFile() throws Exception {
        final B2VersionIdProvider fileid = new B2VersionIdProvider(session);
        final Path bucket = new B2DirectoryFeature(session, fileid).mkdir(new B2WriteFeature(session, fileid), new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final Path file = new B2TouchFeature(session, fileid).touch(new B2WriteFeature(session, fileid), new Path(bucket, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        final String versionId = fileid.getVersionId(file);
        assertNotNull(versionId);
        assertEquals(file.attributes().getVersionId(), versionId);
        try {
            assertNull(fileid.getVersionId(new Path(bucket, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file))));
            fail();
        }
        catch(NotfoundException e) {
            // Expected
        }
        final PathAttributes duplicate = new DefaultPathAttributes();
        duplicate.setVersionId("d");
        duplicate.setDuplicate(true);
        fileid.cache(new Path(file).withAttributes(duplicate), "d");
        assertEquals(versionId, fileid.getVersionId(file));
        new B2DeleteFeature(session, fileid).delete(Arrays.asList(bucket, file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void getFileIdDirectory() throws Exception {
        final B2VersionIdProvider fileid = new B2VersionIdProvider(session);
        final Path bucket = new B2DirectoryFeature(session, fileid).mkdir(new B2WriteFeature(session, fileid), new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final Path folder = new B2DirectoryFeature(session, fileid).mkdir(new B2WriteFeature(session, fileid), new Path(bucket, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotNull(fileid.getVersionId(folder));
        new B2DeleteFeature(session, fileid).delete(Arrays.asList(folder, bucket), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testFileIdCollision() throws Exception {
        final B2VersionIdProvider idProvider = new B2VersionIdProvider(session);
        final Path bucket = new B2DirectoryFeature(session, idProvider).mkdir(new B2WriteFeature(session, idProvider), new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final Path path2R = new Path(bucket, "2R", EnumSet.of(Path.Type.directory));
        final Path path33 = new Path(bucket, "33", EnumSet.of(Path.Type.directory));

        final Directory directoryFeature = new B2DirectoryFeature(session, idProvider);
        final Path path2RWithId = directoryFeature.mkdir(new B2WriteFeature(session, idProvider), path2R, new TransferStatus());
        assertNotNull(path2RWithId.attributes().getVersionId());
        final Path path33WithId = directoryFeature.mkdir(new B2WriteFeature(session, idProvider), path33, new TransferStatus());
        assertNotNull(path33WithId.attributes().getVersionId());
        assertNotEquals(path2RWithId.attributes().getVersionId(), path33WithId.attributes().getVersionId());

        final String fileId = idProvider.getVersionId(path33);

        assertEquals(fileId, path33WithId.attributes().getVersionId());
        assertNotEquals(fileId, path2RWithId.attributes().getVersionId());

        new B2DeleteFeature(session, idProvider).delete(Arrays.asList(path2RWithId, path33WithId, bucket), new DisabledPasswordCallback(), new Delete.DisabledCallback());
    }

    /**
     * File deleted and uploaded again with the same name. Stale reference still has the version id of the deleted
     * file (MD-23606).
     */
    @Test
    public void testReplacedFile() throws Exception {
        final B2VersionIdProvider fileid = new B2VersionIdProvider(session);
        final Path bucket = new B2DirectoryFeature(session, fileid).mkdir(new B2WriteFeature(session, fileid), new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final String name = new AlphanumericRandomStringService().random();
        final Path file = new B2TouchFeature(session, fileid).touch(new B2WriteFeature(session, fileid), new Path(bucket, name, EnumSet.of(Path.Type.file)), new TransferStatus());
        final String deletedVersionId = file.attributes().getVersionId();
        assertNotNull(deletedVersionId);
        new B2DeleteFeature(session, fileid).delete(Collections.singletonList(new Path(file)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new B2TouchFeature(session, fileid).touch(new B2WriteFeature(session, fileid), new Path(bucket, name, EnumSet.of(Path.Type.file)), new TransferStatus());
        assertNotEquals(deletedVersionId, replaced.attributes().getVersionId());
        // Stale reference with version id of deleted file
        assertEquals(deletedVersionId, file.attributes().getVersionId());
        assertEquals(replaced.attributes().getVersionId(), fileid.getVersionId(file));
        assertTrue(new B2FindFeature(session, fileid).find(new Path(file)));
        new B2DeleteFeature(session, fileid).delete(Arrays.asList(replaced, bucket), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Version id from attributes for previous version of file
     */
    @Test
    public void testPreviousVersion() throws Exception {
        final B2VersionIdProvider fileid = new B2VersionIdProvider(session);
        final Path bucket = new B2DirectoryFeature(session, fileid).mkdir(new B2WriteFeature(session, fileid), new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final String name = new AlphanumericRandomStringService().random();
        final Path previous = new B2TouchFeature(session, fileid).touch(new B2WriteFeature(session, fileid), new Path(bucket, name, EnumSet.of(Path.Type.file)), new TransferStatus());
        final Path current = new B2TouchFeature(session, fileid).touch(new B2WriteFeature(session, fileid), new Path(bucket, name, EnumSet.of(Path.Type.file)), new TransferStatus());
        assertNotEquals(previous.attributes().getVersionId(), current.attributes().getVersionId());
        assertEquals(current.attributes().getVersionId(), fileid.getVersionId(new Path(bucket, name, EnumSet.of(Path.Type.file))));
        final Path version = new B2VersioningFeature(session, fileid).list(new Path(bucket, name, EnumSet.of(Path.Type.file)), new DisabledListProgressListener())
                .find(f -> f.attributes().getVersionId().equals(previous.attributes().getVersionId()));
        assertNotNull(version);
        assertTrue(version.attributes().isDuplicate());
        assertEquals(previous.attributes().getVersionId(), fileid.getVersionId(version));
        new B2DeleteFeature(session, fileid).delete(Arrays.asList(version, current, bucket), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
