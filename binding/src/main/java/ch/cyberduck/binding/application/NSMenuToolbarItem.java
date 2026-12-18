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

/**
 * A toolbar item that displays a menu when clicked. Available in macOS 10.15 and later.
 */
public abstract class NSMenuToolbarItem extends NSToolbarItem {
    private static final _Class CLASS = org.rococoa.Rococoa.createClass("NSMenuToolbarItem", _Class.class);

    public static NSMenuToolbarItem itemWithIdentifier(String itemIdentifier) {
        return CLASS.alloc().initWithItemIdentifier(itemIdentifier);
    }

    public interface _Class extends org.rococoa.ObjCClass {
        NSMenuToolbarItem alloc();
    }

    @Override
    public abstract NSMenuToolbarItem initWithItemIdentifier(String itemIdentifier);

    /**
     * The menu presented to the user from the item. If the item has an action, an arrow will be shown to the user
     * next to the button to access the menu. This will also be shown as the menuFormRepresentation unless otherwise
     * set.
     */
    public abstract NSMenu menu();

    public abstract void setMenu(NSMenu menu);

    /**
     * @return Whether an indicator is shown that the item has a menu. Defaults to true.
     */
    public abstract boolean showsIndicator();

    public abstract void setShowsIndicator(boolean showsIndicator);
}
