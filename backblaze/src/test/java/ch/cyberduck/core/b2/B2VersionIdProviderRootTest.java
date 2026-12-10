package ch.cyberduck.core.b2;

/*
 * Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 */

import ch.cyberduck.core.Host;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;

import org.junit.Test;

import java.util.EnumSet;

import static org.junit.Assert.assertThrows;

public class B2VersionIdProviderRootTest {

    @Test
    public void testFileInRoot() {
        final B2VersionIdProvider fileid = new B2VersionIdProvider(
                new B2Session(new Host(new B2Protocol()), new DisabledX509TrustManager(), new DefaultX509KeyManager()));
        // Must fail instead of recursing infinitely looking up the version id of the root container
        assertThrows(NotfoundException.class, () -> fileid.getVersionId(new Path("/f", EnumSet.of(Path.Type.file))));
    }

    @Test
    public void testRoot() {
        final B2VersionIdProvider fileid = new B2VersionIdProvider(
                new B2Session(new Host(new B2Protocol()), new DisabledX509TrustManager(), new DefaultX509KeyManager()));
        assertThrows(NotfoundException.class, () -> fileid.getVersionId(new Path("/", EnumSet.of(Path.Type.directory, Path.Type.volume))));
    }
}
