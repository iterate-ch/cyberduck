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

import ch.cyberduck.binding.application.NSCell;
import ch.cyberduck.binding.application.NSOutlineView;
import ch.cyberduck.binding.application.NSTableColumn;
import org.rococoa.cocoa.foundation.NSNotification;
import org.rococoa.cocoa.foundation.NSObject;

public interface OutlineViewDelegate {
    void outlineView_willDisplayCell_forTableColumn_item(NSOutlineView view, NSCell cell, NSTableColumn tableColumn, NSObject item);

    boolean outlineView_shouldExpandItem(NSOutlineView view, NSObject item);

    void outlineViewItemWillExpand(NSNotification notification);

    void outlineViewItemDidExpand(NSNotification notification);

    void outlineViewItemWillCollapse(NSNotification notification);

    void outlineViewItemDidCollapse(NSNotification notification);

    boolean outlineView_isGroupItem(NSOutlineView view, NSObject item);
}
