package ch.cyberduck.core;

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

import java.util.EnumSet;

import static org.junit.Assert.*;

public class CachingVersionIdProviderTest {

    private static final class TestVersionIdProvider extends CachingVersionIdProvider {
        public TestVersionIdProvider() {
            super(Protocol.Case.sensitive);
        }
    }

    @Test
    public void testPreferCacheOverAttributes() throws Exception {
        final CachingVersionIdProvider provider = new TestVersionIdProvider();
        final Path folder = new Path("/f", EnumSet.of(Path.Type.directory), new DefaultPathAttributes().setVersionId("deleted"));
        // Folder replaced with new file id
        provider.cache(new Path("/f", EnumSet.of(Path.Type.directory)), "replaced");
        assertEquals("replaced", provider.getVersionId(folder));
        assertEquals("replaced", provider.getVersionId(new Path(new Path(folder, "c", EnumSet.of(Path.Type.file)).getParent())));
    }

    @Test
    public void testAttributesWhenNotCached() throws Exception {
        final CachingVersionIdProvider provider = new TestVersionIdProvider();
        assertEquals("a", provider.getVersionId(new Path("/f", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setVersionId("a"))));
        assertNull(provider.getVersionId(new Path("/f", EnumSet.of(Path.Type.file))));
    }

    @Test
    public void testDeleteInvalidatesCache() throws Exception {
        final CachingVersionIdProvider provider = new TestVersionIdProvider();
        provider.cache(new Path("/f", EnumSet.of(Path.Type.file)), "a");
        provider.cache(new Path("/f", EnumSet.of(Path.Type.file)), null);
        assertNull(provider.getVersionId(new Path("/f", EnumSet.of(Path.Type.file))));
    }

    @Test
    public void testPreviousVersionFromAttributes() throws Exception {
        final CachingVersionIdProvider provider = new TestVersionIdProvider();
        provider.cache(new Path("/f", EnumSet.of(Path.Type.file)), "a");
        final Path previous = new Path("/f", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setVersionId("b").setDuplicate(true));
        assertEquals("b", provider.getVersionId(previous));
        // Not cached
        provider.cache(previous, "b");
        assertEquals("a", provider.getVersionId(new Path("/f", EnumSet.of(Path.Type.file))));
    }

    @Test
    public void testTrashedFromAttributes() throws Exception {
        final CachingVersionIdProvider provider = new TestVersionIdProvider();
        provider.cache(new Path("/f", EnumSet.of(Path.Type.file)), "a");
        final Path trashed = new Path("/f", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setVersionId("t").setTrashed(true));
        assertEquals("t", provider.getVersionId(trashed));
        provider.cache(trashed, "t");
        assertEquals("a", provider.getVersionId(new Path("/f", EnumSet.of(Path.Type.file))));
    }

}
