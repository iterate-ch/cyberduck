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
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.shared.DefaultHomeFinderService;
import ch.cyberduck.test.IntegrationTest;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.EnumSet;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class PcloudThumbnailFeatureTest extends AbstractPcloudTest {

    @Test
    public void testThumbnail() throws Exception {
        final BufferedImage image = new BufferedImage(400, 200, BufferedImage.TYPE_INT_RGB);
        final ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);
        final Path home = new DefaultHomeFinderService(session).find();
        final Path file = this.write(new Path(home, String.format("%s.png", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file)), png.toByteArray());
        final PcloudThumbnailFeature feature = new PcloudThumbnailFeature(session, fileid);
        try(InputStream in = feature.thumbnail(file, 64)) {
            final BufferedImage thumbnail = ImageIO.read(new ByteArrayInputStream(IOUtils.toByteArray(in)));
            assertNotNull(thumbnail);
            assertEquals(64, Math.max(thumbnail.getWidth(), thumbnail.getHeight()));
        }
        final Path text = this.write(new Path(home, String.format("%s.txt", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(10));
        assertThrows(NotfoundException.class, () -> feature.thumbnail(text, 64));
        new PcloudDeleteFeature(session, fileid).delete(Arrays.asList(file, text), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testIsSupported() throws Exception {
        final PcloudThumbnailFeature feature = new PcloudThumbnailFeature(session, fileid);
        assertFalse(feature.isSupported(new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory))));
        final Path home = new DefaultHomeFinderService(session).find();
        final Path text = this.write(new Path(home, String.format("%s.txt", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(10));
        // Metadata flags no thumbnail available for text file
        assertFalse(feature.isSupported(text));
        new PcloudDeleteFeature(session, fileid).delete(Arrays.asList(text), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test(expected = NotfoundException.class)
    public void testThumbnailNotFound() throws Exception {
        new PcloudThumbnailFeature(session, fileid).thumbnail(new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), 64);
    }
}
