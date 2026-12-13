package ch.cyberduck.binding.application;

/*
 * Copyright (c) 2002-2015 David Kocher. All rights reserved.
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
 * Bug fixes, suggestions and comments should be sent to feedback@cyberduck.ch
 */

import org.rococoa.cocoa.foundation.NSObject;

import org.rococoa.cocoa.CGFloat;

public abstract class NSStatusItem extends org.rococoa.cocoa.appkit.NSStatusItem {

    /**
     * @return The status bar in which the status item is displayed.
     */
    public abstract NSStatusBar statusBar();



    /**
     * The pull-down menu that is displayed when the status item is clicked.
     */
    public abstract NSMenu menu();


    /**
     * This button is created automatically on the creation of the status item. Behavior customization for the
     * button, such as image, target, action, tooltip, and so on can be set with this property.
     */
    public abstract NSStatusBarButton button();



    @Deprecated
    public abstract NSImage image();

}
