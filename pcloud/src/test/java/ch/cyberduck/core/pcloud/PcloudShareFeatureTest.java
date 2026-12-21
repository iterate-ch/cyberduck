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
import ch.cyberduck.core.DescriptiveUrl;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.PasswordCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.exception.UnsupportedException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Share;
import ch.cyberduck.core.shared.DefaultHomeFinderService;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Arrays;
import java.util.EnumSet;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class PcloudShareFeatureTest extends AbstractPcloudTest {

    @Test
    public void testDownloadUrl() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final Path folder = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path file = this.write(new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(10));
        final PcloudShareFeature feature = new PcloudShareFeature(session, fileid);
        assertTrue(feature.isSupported(file, Share.Type.download));
        assertFalse(feature.isSupported(file, Share.Type.upload));
        final DescriptiveUrl fileUrl = feature.toDownloadUrl(file, Share.Sharee.world, null, PasswordCallback.noop);
        assertNotEquals(DescriptiveUrl.EMPTY, fileUrl);
        assertTrue(fileUrl.getUrl().startsWith("https://"));
        final DescriptiveUrl folderUrl = feature.toDownloadUrl(folder, Share.Sharee.world, null, PasswordCallback.noop);
        assertTrue(folderUrl.getUrl().startsWith("https://"));
        new PcloudDeleteFeature(session, fileid).delete(Arrays.asList(folder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testNotSupported() throws Exception {
        final PcloudShareFeature feature = new PcloudShareFeature(session, fileid);
        assertFalse(feature.isSupported(new DefaultHomeFinderService(session).find(), Share.Type.download));
        assertThrows(UnsupportedException.class, () -> feature.toUploadUrl(new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)),
                Share.Sharee.world, null, PasswordCallback.noop));
    }

    @Test(expected = NotfoundException.class)
    public void testDownloadUrlNotFound() throws Exception {
        new PcloudShareFeature(session, fileid).toDownloadUrl(new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)),
                Share.Sharee.world, null, PasswordCallback.noop);
    }
}
