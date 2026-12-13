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

import ch.cyberduck.binding.application.NSToolbar;
import ch.cyberduck.binding.application.NSToolbarItem;
import org.rococoa.cocoa.foundation.NSArray;

public interface ToolbarDelegate {
    boolean validateToolbarItem(final NSToolbarItem item);

    /**
     * Original signature : <code>NSToolbarItem* toolbar(NSToolbar*, NSString*, BOOL)</code><br>
     * <i>native declaration : :149</i>
     */
    org.rococoa.cocoa.appkit.NSToolbarItem toolbar_itemForItemIdentifier_willBeInsertedIntoToolbar(NSToolbar toolbar, String itemIdentifier, boolean flag);

    /**
     * Original signature : <code>NSArray* toolbarDefaultItemIdentifiers(NSToolbar*)</code><br>
     * <i>native declaration : :152</i>
     */
    org.rococoa.cocoa.foundation.NSArray toolbarDefaultItemIdentifiers(NSToolbar toolbar);

    /**
     * Original signature : <code>NSArray* toolbarAllowedItemIdentifiers(NSToolbar*)</code><br>
     * <i>native declaration : :155</i>
     */
    org.rococoa.cocoa.foundation.NSArray toolbarAllowedItemIdentifiers(NSToolbar toolbar);

    /**
     * Original signature : <code>NSArray* toolbarSelectableItemIdentifiers(NSToolbar*)</code><br>
     * <i>native declaration : :159</i>
     */
    org.rococoa.cocoa.foundation.NSArray toolbarSelectableItemIdentifiers(NSToolbar toolbar);
}
