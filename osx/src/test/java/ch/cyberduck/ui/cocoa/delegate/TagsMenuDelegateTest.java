package ch.cyberduck.ui.cocoa.delegate;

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

import ch.cyberduck.binding.application.NSCell;
import ch.cyberduck.binding.application.NSMenu;
import ch.cyberduck.binding.application.NSMenuItem;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.features.Tags;
import ch.cyberduck.core.tags.TagCatalog;

import org.junit.Test;
import org.rococoa.Foundation;
import org.rococoa.cocoa.foundation.NSInteger;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.*;

public class TagsMenuDelegateTest {

    private final TagCatalog catalog = new TagCatalog(
            new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString()));

    private TagsMenuDelegate delegate() {
        return new TagsMenuDelegate() {
            @Override
            protected List<Path> getSelected() {
                return Collections.emptyList();
            }

            @Override
            protected Tags getTags() {
                return null;
            }

            @Override
            protected void setTag(final List<Path> files, final String tag, final boolean add) {
                //
            }

            @Override
            protected void createTag() {
                //
            }

            @Override
            protected void editTag(final String name) {
                //
            }

            @Override
            protected TagCatalog getCatalog() {
                return catalog;
            }
        };
    }

    @Test
    public void testReusedItemForNewTag() {
        final NSMenuItem item = NSMenuItem.itemWithTitle("Reused", null, "");
        item.setSubmenu(NSMenu.menu());
        item.setState(NSCell.NSOnState);
        delegate().menuUpdateItemAtIndex(NSMenu.menu(), item, new NSInteger(catalog.list().size()), false);
        assertFalse(item.hasSubmenu());
        assertEquals(NSCell.NSOffState, item.state());
        assertEquals(Foundation.selector("newTagMenuClicked:"), item.action());
    }

    @Test
    public void testReusedItemForTag() {
        final NSMenuItem item = NSMenuItem.itemWithTitle("Reused", null, "");
        item.setSubmenu(NSMenu.menu());
        item.setState(NSCell.NSOnState);
        delegate().menuUpdateItemAtIndex(NSMenu.menu(), item, new NSInteger(0), false);
        assertFalse(item.hasSubmenu());
        assertEquals(NSCell.NSOffState, item.state());
        assertEquals(Foundation.selector("tagMenuClicked:"), item.action());
    }

    @Test
    public void testReusedItemForEditTag() {
        final NSMenuItem item = NSMenuItem.itemWithTitle("Reused", null, "");
        item.setState(NSCell.NSOnState);
        delegate().menuUpdateItemAtIndex(NSMenu.menu(), item, new NSInteger(catalog.list().size() + 1), false);
        assertTrue(item.hasSubmenu());
        assertEquals(NSCell.NSOffState, item.state());
    }
}
