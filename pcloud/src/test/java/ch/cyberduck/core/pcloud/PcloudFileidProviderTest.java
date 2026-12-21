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
public class PcloudFileidProviderTest extends AbstractPcloudTest {

    @Test
    public void testRoot() throws Exception {
        assertEquals("d0", fileid.getFileId(Home.root()));
        assertEquals("0", fileid.getNumericId(Home.root()));
    }

    @Test
    public void testFileIdFromListing() throws Exception {
        final Path folder = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path file = this.write(new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(1));
        final String folderId = folder.attributes().getFileId();
        final String fileId = file.attributes().getFileId();
        fileid.clear();
        await(() -> {
            try {
                return fileId.equals(fileid.getFileId(new Path(file).withAttributes(new DefaultPathAttributes())));
            }
            catch(NotfoundException e) {
                return false;
            }
        });
        assertEquals(folderId, fileid.getFileId(new Path(folder).withAttributes(new DefaultPathAttributes())));
        assertEquals(fileId.substring(1), fileid.getNumericId(new Path(file).withAttributes(new DefaultPathAttributes())));
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(folder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testCacheClearedOnDelete() throws Exception {
        final Path file = this.write(new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(1));
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
        assertNull(file.attributes().getFileId());
        await(() -> {
            try {
                fileid.getFileId(new Path(file).withAttributes(new DefaultPathAttributes()));
                fileid.clear();
                return false;
            }
            catch(NotfoundException e) {
                return true;
            }
        });
    }

    @Test(expected = NotfoundException.class)
    public void testNotFound() throws Exception {
        fileid.getFileId(new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)));
    }

    @Test
    public void testToNumeric() {
        assertEquals("123", PcloudFileidProvider.toNumeric("f123"));
        assertEquals("456", PcloudFileidProvider.toNumeric("d456"));
    }
}
