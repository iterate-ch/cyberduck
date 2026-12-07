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

import java.util.Arrays;
import java.util.EnumSet;

import static org.junit.Assert.*;

public class CachingFileIdProviderTest {

    private static final class TestFileIdProvider extends CachingFileIdProvider {
        public TestFileIdProvider() {
            super(Protocol.Case.sensitive);
        }
    }

    @Test
    public void testPreferCacheOverAttributes() throws Exception {
        final CachingFileIdProvider provider = new TestFileIdProvider();
        final Path folder = new Path("/f", EnumSet.of(Path.Type.directory), new DefaultPathAttributes().setFileId("deleted"));
        // Folder replaced with new file id
        provider.cache(new Path("/f", EnumSet.of(Path.Type.directory)), "replaced");
        assertEquals("replaced", provider.getFileId(folder));
        assertEquals("replaced", provider.getFileId(new Path(new Path(folder, "c", EnumSet.of(Path.Type.file)).getParent())));
    }

    @Test
    public void testAttributesWhenNotCached() throws Exception {
        final CachingFileIdProvider provider = new TestFileIdProvider();
        assertEquals("a", provider.getFileId(new Path("/f", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("a"))));
        assertNull(provider.getFileId(new Path("/f", EnumSet.of(Path.Type.file))));
    }

    @Test
    public void testDeleteInvalidatesCache() throws Exception {
        final CachingFileIdProvider provider = new TestFileIdProvider();
        provider.cache(new Path("/f", EnumSet.of(Path.Type.file)), "a");
        provider.cache(new Path("/f", EnumSet.of(Path.Type.file)), null);
        assertNull(provider.getFileId(new Path("/f", EnumSet.of(Path.Type.file))));
    }

    @Test
    public void testDuplicateFromAttributes() throws Exception {
        final CachingFileIdProvider provider = new TestFileIdProvider();
        provider.cache(new Path("/f", EnumSet.of(Path.Type.file)), "a");
        final Path duplicate = new Path("/f", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("b").setDuplicate(true));
        assertEquals("b", provider.getFileId(duplicate));
        // Not cached
        provider.cache(duplicate, "b");
        assertEquals("a", provider.getFileId(new Path("/f", EnumSet.of(Path.Type.file))));
    }

    @Test
    public void testTrashedFromAttributes() throws Exception {
        final CachingFileIdProvider provider = new TestFileIdProvider();
        provider.cache(new Path("/f", EnumSet.of(Path.Type.file)), "a");
        final Path trashed = new Path("/f", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("t").setTrashed(true));
        assertEquals("t", provider.getFileId(trashed));
        provider.cache(trashed, "t");
        assertEquals("a", provider.getFileId(new Path("/f", EnumSet.of(Path.Type.file))));
    }

    @Test
    public void testCacheListing() throws Exception {
        final CachingFileIdProvider provider = new TestFileIdProvider();
        provider.cache(new Path("/d/a", EnumSet.of(Path.Type.file)), "stale");
        provider.cache(new Path("/d/b", EnumSet.of(Path.Type.file)), "b");
        provider.cache(new AttributedList<>(Arrays.asList(
                new Path("/d/a", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("fresh")),
                new Path("/d/b", EnumSet.of(Path.Type.file)),
                new Path("/d/c", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("c1").setDuplicate(true)),
                new Path("/d/c", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("c2").setDuplicate(true))
        )));
        assertEquals("fresh", provider.getFileId(new Path("/d/a", EnumSet.of(Path.Type.file))));
        // Missing file id in listing does not invalidate cache
        assertEquals("b", provider.getFileId(new Path("/d/b", EnumSet.of(Path.Type.file))));
        // Duplicates not cached
        assertNull(provider.getFileId(new Path("/d/c", EnumSet.of(Path.Type.file))));
    }

    @Test
    public void testCacheListingDuplicateRemovesCachedFileId() throws Exception {
        final CachingFileIdProvider provider = new TestFileIdProvider();
        provider.cache(new Path("/f", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("a")));
        assertEquals("a", provider.getFileId(new Path("/f", EnumSet.of(Path.Type.file))));
        // Duplicate with same name found in later page
        final Path duplicate = new Path("/f", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("b").setDuplicate(true));
        assertSame(duplicate, provider.cache(duplicate));
        assertEquals("c", provider.getFileId(new Path("/f", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("c"))));
        assertEquals("b", duplicate.attributes().getFileId());
    }

    @Test
    public void testCacheListingIgnoresTrashed() throws Exception {
        final CachingFileIdProvider provider = new TestFileIdProvider();
        provider.cache(new Path("/f", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("a")));
        provider.cache(new Path("/f", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("t").setTrashed(true)));
        assertEquals("a", provider.getFileId(new Path("/f", EnumSet.of(Path.Type.file))));
    }
}
