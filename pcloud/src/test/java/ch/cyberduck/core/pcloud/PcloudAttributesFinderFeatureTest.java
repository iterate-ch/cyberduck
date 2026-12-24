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
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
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
public class PcloudAttributesFinderFeatureTest extends AbstractPcloudTest {

    @Test
    public void testFindFile() throws Exception {
        final Path file = this.write(new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(42));
        final PathAttributes attributes = new PcloudAttributesFinderFeature(session, fileid).find(file);
        assertEquals(42L, attributes.getSize());
        assertEquals(file.attributes().getFileId(), attributes.getFileId());
        assertTrue(attributes.getFileId().startsWith("f"));
        assertTrue(attributes.getModificationDate() > 0L);
        assertTrue(attributes.getCreationDate() > 0L);
        assertNotNull(attributes.getETag());
        assertEquals(file.attributes().getETag(), attributes.getETag());
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testFindFileChangedContent() throws Exception {
        final Path file = this.write(new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(42));
        final String etag = new PcloudAttributesFinderFeature(session, fileid).find(file).getETag();
        this.write(file, RandomUtils.nextBytes(42));
        assertNotEquals(etag, new PcloudAttributesFinderFeature(session, fileid).find(file).getETag());
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testFindDirectory() throws Exception {
        final Path folder = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final PathAttributes attributes = new PcloudAttributesFinderFeature(session, fileid).find(folder);
        assertEquals(folder.attributes().getFileId(), attributes.getFileId());
        assertTrue(attributes.getFileId().startsWith("d"));
        assertTrue(attributes.getModificationDate() > 0L);
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(folder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testFindRoot() throws Exception {
        assertEquals(PcloudFileidProvider.ROOT, new PcloudAttributesFinderFeature(session, fileid).find(Home.root()).getFileId());
    }

    @Test(expected = NotfoundException.class)
    public void testFindNotFound() throws Exception {
        new PcloudAttributesFinderFeature(session, fileid).find(new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)));
    }

    @Test(expected = NotfoundException.class)
    public void testFindNotFoundDirectory() throws Exception {
        new PcloudAttributesFinderFeature(session, fileid).find(new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)));
    }
}
