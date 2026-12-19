package ch.cyberduck.core.features;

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

import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.Path;

import org.junit.Test;

import java.util.EnumSet;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TagsTest {

    @Test
    public void testSupported() {
        assertTrue(Tags.isSupported(new Path("/file", EnumSet.of(Path.Type.file))));
        assertFalse(Tags.isSupported(new Path("/file", EnumSet.of(Path.Type.file, Path.Type.upload))));
        assertFalse(Tags.isSupported(new Path("/file", EnumSet.of(Path.Type.file),
                new DefaultPathAttributes().setVersionId("v").setDuplicate(true))));
    }
}
