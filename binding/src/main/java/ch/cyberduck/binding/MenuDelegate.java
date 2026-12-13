package ch.cyberduck.binding;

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

import ch.cyberduck.binding.application.NSMenu;
import ch.cyberduck.binding.application.NSMenuItem;
import org.rococoa.cocoa.foundation.NSInteger;

public interface MenuDelegate {
    /**
     * @param menu
     * @return If you return a positive value, the menu is resized by either removing or adding items.
     * Newly created items are blank. After the menu is resized, your menu:updateItem:atIndex:shouldCancel: method
     * is called for each item. If you return a negative value, the number of items is left unchanged
     * and menu:updateItem:atIndex:shouldCancel: is not called. If you can populate the menu quickly,
     * you can implement menuNeedsUpdate: instead of numberOfItemsInMenu: and menu:updateItem:atIndex:shouldCancel:.
     */
    NSInteger numberOfItemsInMenu(NSMenu menu);

    boolean menu_updateItem_atIndex_shouldCancel(NSMenu menu, NSMenuItem item, NSInteger index, boolean shouldCancel);
}
