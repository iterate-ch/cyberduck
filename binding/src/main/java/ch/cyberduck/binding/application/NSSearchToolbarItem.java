package ch.cyberduck.binding.application;

/*
 * Copyright (c) 2002-2020 iterate GmbH. All rights reserved.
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

public abstract class NSSearchToolbarItem extends org.rococoa.cocoa.appkit.NSSearchToolbarItem {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSSearchToolbarItem", _Class.class);

    public static NSSearchToolbarItem itemWithIdentifier(String itemIdentifier) {
        return CLASS.alloc().initWithItemIdentifier(itemIdentifier);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSSearchToolbarItem._Class {
        NSSearchToolbarItem alloc();
    }

    @Override
    public abstract NSSearchToolbarItem initWithItemIdentifier(String itemIdentifier);

    /**
     * @return The search field displayed in the toolbar item
     */
    public abstract NSSearchField searchField();

}
