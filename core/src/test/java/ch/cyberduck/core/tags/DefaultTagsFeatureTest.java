package ch.cyberduck.core.tags;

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
import ch.cyberduck.core.Local;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.features.Tags;
import ch.cyberduck.core.shared.DefaultTagsFeature;

import org.junit.Test;

import java.util.Collections;
import java.util.EnumSet;
import java.util.UUID;

import static org.junit.Assert.*;

public class DefaultTagsFeatureTest {

    @Test
    public void testMoveAndDelete() throws Exception {
        final Host host = new Host(new TestProtocol(), "localhost");
        final Local folder = new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
        final Tags feature = new DefaultTagsFeature(new NullSession(host), new TagsCollection(folder));
        final Path file = new Path("/a", EnumSet.of(Path.Type.file));
        final Path renamed = new Path("/b", EnumSet.of(Path.Type.file));
        feature.set(file, Collections.singleton("Red"));
        assertEquals(Collections.singleton("Red"), feature.get(file));
        feature.move(file, renamed);
        assertTrue(feature.get(file).isEmpty());
        assertEquals(Collections.singleton("Red"), feature.get(renamed));
        feature.delete(renamed);
        assertTrue(feature.get(renamed).isEmpty());
    }
}
