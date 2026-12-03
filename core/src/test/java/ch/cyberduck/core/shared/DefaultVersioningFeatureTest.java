package ch.cyberduck.core.shared;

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

import ch.cyberduck.core.Host;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.TestProtocol;

import org.junit.Test;

import java.util.EnumSet;

import static org.junit.Assert.*;

public class DefaultVersioningFeatureTest {

    @Test
    public void testConfigurationVersionsDirectory() throws Exception {
        final DefaultVersioningFeature feature = new DefaultVersioningFeature(new NullSession(new Host(new TestProtocol())));
        final Path directory = new Path("/d", EnumSet.of(Path.Type.directory));
        final Path versions = new Path(directory, ".duckversions", EnumSet.of(Path.Type.directory));
        assertTrue(feature.getConfiguration(directory).isEnabled());
        assertTrue(feature.getConfiguration(new Path(directory, "f.txt", EnumSet.of(Path.Type.file))).isEnabled());
        // No versioning of previous versions
        assertFalse(feature.getConfiguration(new Path(versions, "f-20261202120000.000.txt", EnumSet.of(Path.Type.file))).isEnabled());
        // No versioning of directory containing previous versions
        assertFalse(feature.getConfiguration(versions).isEnabled());
        // File with same name is not a versions directory
        assertTrue(feature.getConfiguration(new Path(directory, ".duckversions", EnumSet.of(Path.Type.file))).isEnabled());
    }
}
