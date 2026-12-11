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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.UUID;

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
        final TagCatalog catalog = new TagCatalog(folder, new TagsCollection(folder));
        for(Tag tag : new ArrayList<>(catalog.list())) {
            catalog.remove(tag.getName());
        }
        assertTrue(catalog.list().isEmpty());
        assertTrue(new TagCatalog(folder, new TagsCollection(folder)).list().isEmpty());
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

    @Test(expected = IllegalArgumentException.class)
    public void testRenameConflict() throws Exception {
        final Local folder = new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
        final TagCatalog catalog = new TagCatalog(folder, new TagsCollection(folder));
        catalog.rename("Red", "Blue");
    }

    @Test
    public void testRenameCaseOnly() throws Exception {
        final Local folder = new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
        final TagsCollection collection = new TagsCollection(folder);
        final TagCatalog catalog = new TagCatalog(folder, collection);
        collection.set("bookmark", "/file", Collections.singleton("Red"));
        catalog.rename("red", "RED");
        assertEquals("RED", catalog.find("red").getName());
        assertEquals(Collections.singleton("RED"), collection.get("bookmark", "/file"));
    }

    @Test
    public void testRenameKeepsOrder() throws Exception {
        final Local folder = new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
        final TagCatalog catalog = new TagCatalog(folder, new TagsCollection(folder));
        final int index = catalog.list().indexOf(catalog.find("Yellow"));
        catalog.rename("yellow", "Amber");
        assertEquals(index, catalog.list().indexOf(catalog.find("Amber")));
        assertNull(catalog.find("Yellow"));
    }

    @Test
    public void testSetColorAndRemove() throws Exception {
        final Local folder = new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
        final TagsCollection collection = new TagsCollection(folder);
        final TagCatalog catalog = new TagCatalog(folder, collection);
        catalog.setColor("red", Tag.Color.blue);
        assertEquals(Tag.Color.blue, catalog.find("Red").getColor());
        collection.set("bookmark", "/file", new LinkedHashSet<>(Arrays.asList("Red", "Green")));
        collection.set("other", "/file", Collections.singleton("Red"));
        catalog.remove("red");
        assertNull(catalog.find("Red"));
        assertEquals(Collections.singleton("Green"), collection.get("bookmark", "/file"));
        assertTrue(collection.get("other", "/file").isEmpty());
    }
}
