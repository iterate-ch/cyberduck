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
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.shared.DefaultFindFeature;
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
public class PcloudDeleteFeatureTest extends AbstractPcloudTest {

    @Test
    public void testDeleteFile() throws Exception {
        final Path file = this.write(new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(1));
        final String id = file.attributes().getFileId();
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
        await(() -> !new DefaultFindFeature(session).find(new Path(file).withAttributes(new DefaultPathAttributes())));
        assertThrows(NotfoundException.class, () -> new PcloudAttributesFinderFeature(session, fileid).find(new Path(file).withAttributes(new DefaultPathAttributes().setFileId(id))));
    }

    @Test
    public void testDeleteFolderRecursive() throws Exception {
        final Path folder = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path subfolder = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        this.write(new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(1));
        this.write(new Path(subfolder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(1));
        final String id = folder.attributes().getFileId();
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(folder), LoginCallback.noop, new Delete.DisabledCallback());
        await(() -> !new DefaultFindFeature(session).find(new Path(folder).withAttributes(new DefaultPathAttributes())));
        assertThrows(NotfoundException.class, () -> new PcloudAttributesFinderFeature(session, fileid).find(new Path(folder).withAttributes(new DefaultPathAttributes().setFileId(id))));
    }

    @Test
    public void testDeleteMultiple() throws Exception {
        final Path a = this.write(new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(1));
        final Path b = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        new PcloudDeleteFeature(session, fileid).delete(Arrays.asList(a, b), LoginCallback.noop, new Delete.DisabledCallback());
        await(() -> !new DefaultFindFeature(session).find(new Path(a).withAttributes(new DefaultPathAttributes())));
        await(() -> !new DefaultFindFeature(session).find(new Path(b).withAttributes(new DefaultPathAttributes())));
    }

    @Test(expected = NotfoundException.class)
    public void testDeleteNotFound() throws Exception {
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(
                new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file))), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
