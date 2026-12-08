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

import ch.cyberduck.core.Local;

import org.junit.Test;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.UUID;

import com.dd.plist.NSArray;

import static org.junit.Assert.*;

public class TagCatalogTest {

    @Test
    public void testDefaults() {
        final Local folder = new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
        final TagCatalog catalog = new TagCatalog(folder);
        assertEquals(TagCatalog.DEFAULT, catalog.list());
        assertEquals(Tag.Color.red, catalog.find("Red").getColor());
        assertNull(catalog.find("Unknown"));
        assertEquals(Tag.Color.none, Tag.Color.parse("Unknown"));
        assertEquals(Tag.Color.none, new Tag("Unknown").getColor());
    }

    @Test
    public void testAddReload() throws Exception {
        final Local folder = new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
        final TagCatalog catalog = new TagCatalog(folder);
        catalog.add(new Tag("Project", Tag.Color.purple));
        final TagCatalog reloaded = new TagCatalog(folder);
        assertEquals(Tag.Color.purple, reloaded.find("Project").getColor());
        assertEquals(TagCatalog.DEFAULT.size() + 1, reloaded.list().size());
    }

    @Test
    public void testCorruptCatalog() throws Exception {
        final Local folder = new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
        Files.createDirectories(Paths.get(folder.getAbsolute()));
        final Local file = new Local(folder, "catalog.plist");
        try (OutputStream out = file.getOutputStream(false)) {
            out.write("invalid".getBytes(StandardCharsets.UTF_8));
        }
        assertEquals(TagCatalog.DEFAULT, new TagCatalog(folder).list());
    }

    @Test
    public void testEmptyCatalogReload() throws Exception {
        final Local folder = new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
        TagsPlist.write(new Local(folder, "catalog.plist"), new NSArray(0));
        assertTrue(new TagCatalog(folder).list().isEmpty());
    }

    @Test
    public void testFindIgnoringCase() throws Exception {
        final Local folder = new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
        final TagCatalog catalog = new TagCatalog(folder);
        assertEquals("Red", catalog.find("red").getName());
        assertEquals("Red", catalog.find("RED").getName());
    }

    @Test
    public void testAddExistingKeepsColor() throws Exception {
        final Local folder = new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
        final TagCatalog catalog = new TagCatalog(folder);
        final Tag added = catalog.add(new Tag("red", Tag.Color.none));
        assertEquals("Red", added.getName());
        assertEquals(Tag.Color.red, added.getColor());
        assertEquals(Tag.Color.red, catalog.find("RED").getColor());
        assertEquals(TagCatalog.DEFAULT.size(), catalog.list().size());
    }

}
