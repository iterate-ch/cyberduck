package ch.cyberduck.core.b2;

/*
 * Copyright (c) 2002-2019 iterate GmbH. All rights reserved.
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
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.synchronization.Comparison;
import ch.cyberduck.core.synchronization.ComparisonService;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class B2MoveFeatureTest extends AbstractB2Test {

    @Test
    public void testMove() throws Exception {
        final B2VersionIdProvider fileid = new B2VersionIdProvider(session);
        final Path container = new Path("test-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final String name = new AlphanumericRandomStringService().random();
        final Path test = new B2TouchFeature(session, fileid).touch(new B2WriteFeature(session, fileid), new Path(container, name, EnumSet.of(Path.Type.file)), new TransferStatus());
        assertTrue(new B2FindFeature(session, fileid).find(test));
        final Path target = new B2MoveFeature(session, fileid).move(test,
                new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertNotEquals(test.attributes().getVersionId(), target.attributes().getVersionId());
        assertFalse(new B2FindFeature(session, fileid).find(new Path(container, name, EnumSet.of(Path.Type.file))));
        assertTrue(new B2FindFeature(session, fileid).find(target));
        assertEquals(target.attributes(), new B2AttributesFinderFeature(session, fileid).find(target));
        assertEquals(Comparison.equal, session.getHost().getProtocol().getFeature(ComparisonService.class).compare(Path.Type.file, test.attributes(), target.attributes()));
        new B2DeleteFeature(session, fileid).delete(Collections.<Path>singletonList(target), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testMoveDirectoryWithPlaceholder() throws Exception {
        final B2VersionIdProvider fileid = new B2VersionIdProvider(session);
        final Path container = new Path("test-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path directory = new B2DirectoryFeature(session, fileid).mkdir(new B2WriteFeature(session, fileid),
                new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertTrue(directory.isPlaceholder());
        assertNotNull(new B2VersionIdProvider(session).getVersionId(directory));
        final Path target = new B2MoveFeature(session, fileid).move(directory,
                new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertNotNull(target.attributes().getVersionId());
        assertFalse(new B2FindFeature(session, new B2VersionIdProvider(session)).find(directory));
        assertTrue(new B2FindFeature(session, new B2VersionIdProvider(session)).find(target));
        new B2DeleteFeature(session, fileid).delete(Collections.singletonList(target), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testMoveDirectoryWithoutPlaceholder() throws Exception {
        final B2VersionIdProvider fileid = new B2VersionIdProvider(session);
        final Path container = new Path("test-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        // Common prefix only with no .bzEmpty placeholder file
        final Path directory = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.placeholder));
        final Path file = new B2TouchFeature(session, fileid).touch(new B2WriteFeature(session, fileid),
                new Path(directory, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        assertNull(new B2VersionIdProvider(session).getVersionId(directory));
        assertTrue(new B2FindFeature(session, new B2VersionIdProvider(session)).find(directory));
        final Path target = new B2MoveFeature(session, fileid).move(directory,
                new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertTrue(target.isPlaceholder());
        assertNotNull(target.attributes().getVersionId());
        assertTrue(new B2FindFeature(session, new B2VersionIdProvider(session)).find(target));
        // Source prefix remains until contained file is moved
        assertTrue(new B2FindFeature(session, new B2VersionIdProvider(session)).find(file));
        final Path moved = new B2MoveFeature(session, fileid).move(file,
                new Path(target, file.getName(), EnumSet.of(Path.Type.file)), new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertFalse(new B2FindFeature(session, new B2VersionIdProvider(session)).find(file));
        assertFalse(new B2FindFeature(session, new B2VersionIdProvider(session)).find(directory));
        assertTrue(new B2FindFeature(session, new B2VersionIdProvider(session)).find(moved));
        new B2DeleteFeature(session, fileid).delete(Arrays.asList(moved, target), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
