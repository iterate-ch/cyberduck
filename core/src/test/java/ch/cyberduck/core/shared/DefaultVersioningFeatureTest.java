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

import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.TestProtocol;

import org.junit.Test;

import java.util.Arrays;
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

    @Test
    public void testListExactMatch() throws Exception {
        final Path directory = new Path("/d", EnumSet.of(Path.Type.directory));
        final Path versions = new Path(directory, ".duckversions", EnumSet.of(Path.Type.directory));
        final Path fileVersion = new Path(versions, "a-20261202120000.000.txt", EnumSet.of(Path.Type.file));
        final Path directoryVersion = new Path(versions, "a-20261202120000.000", EnumSet.of(Path.Type.directory));
        final DefaultVersioningFeature feature = new DefaultVersioningFeature(new NullSession(new Host(new TestProtocol())) {
            @Override
            public AttributedList<Path> list(final Path folder, final ListProgressListener listener) {
                if(folder.equals(directory)) {
                    return new AttributedList<>(Arrays.asList(versions));
                }
                if(folder.equals(versions)) {
                    return new AttributedList<>(Arrays.asList(
                            fileVersion,
                            directoryVersion,
                            // Same name with timestamp removed but different type
                            new Path(versions, "a-20261202120000.000.txt", EnumSet.of(Path.Type.directory)),
                            new Path(versions, "a-20261202120000.000", EnumSet.of(Path.Type.file)),
                            new Path(versions, "a-20261202120000.000.pdf", EnumSet.of(Path.Type.file)),
                            new Path(versions, "apple-20261202120000.000.txt", EnumSet.of(Path.Type.file)),
                            new Path(versions, "a.txt", EnumSet.of(Path.Type.file)),
                            new Path(versions, "archive-20261202120000.000", EnumSet.of(Path.Type.directory))
                    ));
                }
                return AttributedList.emptyList();
            }
        });
        assertEquals(new AttributedList<>(Arrays.asList(fileVersion)),
                feature.list(new Path(directory, "a.txt", EnumSet.of(Path.Type.file)), new DisabledListProgressListener()));
        assertEquals(new AttributedList<>(Arrays.asList(directoryVersion)),
                feature.list(new Path(directory, "a", EnumSet.of(Path.Type.directory)), new DisabledListProgressListener()));
        assertTrue(feature.list(new Path(directory, "b.txt", EnumSet.of(Path.Type.file)), new DisabledListProgressListener()).isEmpty());
    }
}
