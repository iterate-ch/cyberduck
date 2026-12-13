package ch.cyberduck.binding.application;

/*
 * Copyright (c) 2002-2009 David Kocher. All rights reserved.
 *
 * http://cyberduck.ch/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * Bug fixes, suggestions and comments should be sent to:
 * dkocher@cyberduck.ch
 */

import org.rococoa.cocoa.foundation.NSObject;

import org.rococoa.ObjCClass;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.foundation.NSInteger;

/// <i>native declaration : :17</i>
public abstract class NSTableColumn extends org.rococoa.cocoa.appkit.NSTableColumn {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSTableColumn", _Class.class);

    public static final int NSTableColumnNoResizing = 0; // Disallow any kind of resizing.
    public static final int NSTableColumnAutoresizingMask = (1 << 0);     // This column can be resized as the table is resized.
    public static final int NSTableColumnUserResizingMask = (1 << 1);     // The user can resize this column manually.

    public static NSTableColumn tableColumnWithIdentifier(String identifier) {
        return CLASS.alloc().initWithIdentifier(identifier);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSTableColumn._Class {
        NSTableColumn alloc();
    }

    /**
     * Original signature : <code>id initWithIdentifier(id)</code><br>
     * <i>native declaration : :40</i>
     */
    public abstract NSTableColumn initWithIdentifier(String identifier);




    /**
     * Original signature : <code>NSTableView* tableView()</code><br>
     * <i>native declaration : :45</i>
     */
    public abstract NSTableView tableView();


    public void setWidth(double width) {
        this.setWidth(new CGFloat(width));
    }



    public void setMinWidth(double width) {
        this.setMinWidth(new CGFloat(width));
    }



    public void setMaxWidth(double width) {
        this.setMaxWidth(new CGFloat(width));
    }





    /**
     * Original signature : <code>id dataCell()</code><br>
     * <i>native declaration : :59</i>
     */
    public abstract NSCell dataCell();

    /**
     * Original signature : <code>id dataCellForRow(NSInteger)</code><br>
     * <i>native declaration : :60</i>
     */
    public abstract NSCell dataCellForRow(NSInteger row);









}
