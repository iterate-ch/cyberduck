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

import ch.cyberduck.binding.PasteboardSupport;
import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.appkit.NSPasteboard;
import org.rococoa.cocoa.foundation.NSString;
import ch.cyberduck.binding.FoundationFactory;
import org.rococoa.cocoa.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSURL;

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
        pboard = NSPasteboard.CLASS.pasteboardWithName(UUID.randomUUID().toString());
        pboard.clearContents();
    }

    @After
    public void release() {
        pboard.releaseGlobally();
    }

    @Test
    public void testFilenames() {
        assertTrue(pboard.writeObjects(FoundationFactory.array(
                NSURL.CLASS.fileURLWithPath("/tmp/a.duck"), NSURL.CLASS.fileURLWithPath("/tmp/b c"))));
        assertNotNull(pboard.availableTypeFromArray(NSArray.CLASS.arrayWithObject(AppKitConstants.NSPasteboardTypeFileURL().id())));
        assertEquals(Arrays.asList("/tmp/a.duck", "/tmp/b c"), PasteboardSupport.filenames(pboard));
    }

    @Test
    public void testURLs() {
        assertTrue(pboard.writeObjects(FoundationFactory.array(
                NSURL.CLASS.URLWithString("sftp://user@example.net/path"), NSURL.CLASS.URLWithString("ftp://example.net"))));
        assertEquals(Arrays.asList("sftp://user@example.net/path", "ftp://example.net"),
                PasteboardSupport.stringsForType(pboard, AppKitConstants.NSPasteboardTypeURL().toString()));
        assertEquals(Collections.emptyList(), PasteboardSupport.filenames(pboard));
    }

    @Test
    public void testString() {
        assertTrue(pboard.setString_forType("sftp://example.net", AppKitConstants.NSPasteboardTypeString().toString()));
        assertEquals("sftp://example.net", pboard.stringForType(AppKitConstants.NSPasteboardTypeString().toString()));
        // Legacy type names are translated
        assertEquals("sftp://example.net", pboard.stringForType(AppKitConstants.NSStringPboardType().toString()));
    }

    @Test
    public void testEmpty() {
        assertEquals(Collections.emptyList(), PasteboardSupport.filenames(pboard));
        assertEquals(Collections.emptyList(), PasteboardSupport.stringsForType(pboard, AppKitConstants.NSPasteboardTypeURL().toString()));
    }
}
