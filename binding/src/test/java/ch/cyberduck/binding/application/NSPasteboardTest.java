package ch.cyberduck.binding.application;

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

import ch.cyberduck.binding.foundation.NSArray;
import ch.cyberduck.binding.foundation.NSURL;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;

import static org.junit.Assert.*;

public class NSPasteboardTest {

    private NSPasteboard pboard;

    @Before
    public void create() {
        pboard = NSPasteboard.pasteboardWithName(UUID.randomUUID().toString());
        pboard.clearContents();
    }

    @After
    public void release() {
        pboard.releaseGlobally();
    }

    @Test
    public void testFilenames() {
        assertTrue(pboard.writeObjects(NSArray.arrayWithObjects(
                NSURL.fileURLWithPath("/tmp/a.duck"), NSURL.fileURLWithPath("/tmp/b c"))));
        assertNotNull(pboard.availableTypeFromArray(NSArray.arrayWithObject(NSPasteboard.NSPasteboardTypeFileURL)));
        assertEquals(Arrays.asList("/tmp/a.duck", "/tmp/b c"), pboard.filenames());
    }

    @Test
    public void testURLs() {
        assertTrue(pboard.writeObjects(NSArray.arrayWithObjects(
                NSURL.URLWithString("sftp://user@example.net/path"), NSURL.URLWithString("ftp://example.net"))));
        assertEquals(Arrays.asList("sftp://user@example.net/path", "ftp://example.net"),
                pboard.stringsForType(NSPasteboard.NSPasteboardTypeURL));
        assertEquals(Collections.emptyList(), pboard.filenames());
    }

    @Test
    public void testString() {
        assertTrue(pboard.setStringForType("sftp://example.net", NSPasteboard.NSPasteboardTypeString));
        assertEquals("sftp://example.net", pboard.stringForType(NSPasteboard.NSPasteboardTypeString));
        // Legacy type names are translated
        assertEquals("sftp://example.net", pboard.stringForType(NSPasteboard.StringPboardType));
    }

    @Test
    public void testEmpty() {
        assertEquals(Collections.emptyList(), pboard.filenames());
        assertEquals(Collections.emptyList(), pboard.stringsForType(NSPasteboard.NSPasteboardTypeURL));
    }
}
