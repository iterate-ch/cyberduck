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

import ch.cyberduck.binding.application.NSDraggingInfo;
import ch.cyberduck.binding.application.NSOutlineView;
import ch.cyberduck.binding.application.NSTableColumn;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSObject;
import org.rococoa.cocoa.foundation.NSUInteger;

public interface OutlineViewDataSource {
    NSInteger outlineView_numberOfChildrenOfItem(NSOutlineView view, NSObject item);

    NSObject outlineView_child_ofItem(NSOutlineView outlineView, NSInteger index, NSObject item);

    void outlineView_setObjectValue_forTableColumn_byItem(NSOutlineView outlineView, NSObject value,
                                                          NSTableColumn tableColumn, NSObject item);

    NSObject outlineView_objectValueForTableColumn_byItem(NSOutlineView outlineView, NSTableColumn tableColumn, NSObject item);

    boolean outlineView_isItemExpandable(NSOutlineView view, NSObject item);

    NSUInteger outlineView_validateDrop_proposedItem_proposedChildIndex(NSOutlineView outlineView, NSDraggingInfo info, NSObject item, NSInteger row);

    boolean outlineView_acceptDrop_item_childIndex(NSOutlineView outlineView, NSDraggingInfo info, NSObject item, NSInteger row);
}
