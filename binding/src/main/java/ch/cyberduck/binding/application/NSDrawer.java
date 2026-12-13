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

import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.foundation.NSSize;


/// <i>native declaration : :31</i>
public abstract class NSDrawer extends org.rococoa.cocoa.appkit.NSDrawer {

    public interface _Class extends org.rococoa.cocoa.appkit.NSDrawer._Class {
        NSDrawer alloc();
    }

    /**
     * Original signature : <code>NSWindow* parentWindow()</code><br>
     * <i>native declaration : :60</i>
     */
    public abstract NSWindow parentWindow();


    /**
     * Original signature : <code>NSView* contentView()</code><br>
     * <i>native declaration : :62</i>
     */
    public abstract NSView contentView();












    public static final int NSDrawerClosedState = 0;
    public static final int NSDrawerOpeningState = 1;
    public static final int NSDrawerOpenState = 2;
    public static final int NSDrawerClosingState = 3;
    public static final int ClosedState = 0;
    public static final int OpeningState = 1;
    public static final int OpenState = 2;
    public static final int ClosingState = 3;
    public static final String DrawerWillOpenNotification = "NSDrawerWillOpenNotification";
    public static final String DrawerDidOpenNotification = "NSDrawerDidOpenNotification";
    public static final String DrawerWillCloseNotification = "NSDrawerWillCloseNotification";
    public static final String DrawerDidCloseNotification = "NSDrawerDidCloseNotification";

}
