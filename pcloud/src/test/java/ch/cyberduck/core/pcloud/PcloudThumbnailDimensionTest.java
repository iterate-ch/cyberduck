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

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class PcloudThumbnailDimensionTest {

    @Test
    public void testToDimension() {
        assertEquals(16, PcloudThumbnailFeature.toDimension(-1));
        assertEquals(16, PcloudThumbnailFeature.toDimension(1));
        assertEquals(32, PcloudThumbnailFeature.toDimension(32));
        assertEquals(36, PcloudThumbnailFeature.toDimension(33));
        assertEquals(256, PcloudThumbnailFeature.toDimension(256));
        assertEquals(1024, PcloudThumbnailFeature.toDimension(1024));
        assertEquals(1024, PcloudThumbnailFeature.toDimension(4096));
    }
}
