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
import org.rococoa.Selector;
import org.rococoa.cocoa.foundation.NSSize;

/// <i>native declaration : :10</i>
public abstract class NSToolbarItem extends org.rococoa.cocoa.appkit.NSToolbarItem {

    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSToolbarItem", _Class.class);

    public static final String NSToolbarFlexibleItemIdentifier = "NSToolbarFlexibleSpaceItem";

    /**
     * In macOS 10.7 and later the separator icon has been removed from the toolbar and customization palettes. This
     * constant is ignored.
     */
    public static final String NSToolbarSeparatorItemIdentifier = "NSToolbarSeparatorItem";
    /**
     * Creates a new NSTrackingSeparatorToolbarItem and automatically configures it to track the divider of the sidebar
     * if one is discovered.
     */
    public static final String NSToolbarSidebarTrackingSeparatorItemIdentifier = "NSToolbarSidebarTrackingSeparatorItem";
    public static final String NSToolbarSpaceItemIdentifier = "NSToolbarSpaceItem";
    public static final String NSToolbarFlexibleSpaceItemIdentifier = "NSToolbarFlexibleSpaceItem";
    public static final String NSToolbarShowColorsItemIdentifier = "NSToolbarShowColorsItem";
    public static final String NSToolbarShowFontsItemIdentifier = "NSToolbarShowFontsItem";
    public static final String NSToolbarCustomizeToolbarItemIdentifier = "NSToolbarCustomizeToolbarItem";
    public static final String NSToolbarPrintItemIdentifier = "NSToolbarPrintItem";
    public static final String NSToolbarToggleSidebarItemIdentifier = "NSToolbarToggleSidebarItem";
    public static final String NSToolbarCloudSharingItemIdentifier = "NSToolbarCloudSharingItem";

    public static final int VisibilityPriorityStandard = 0;
    public static final int VisibilityPriorityLow = -1000;
    public static final int VisibilityPriorityHigh = 1000;
    public static final int VisibilityPriorityUser = 2000;

    public static NSToolbarItem itemWithIdentifier(String itemIdentifier) {
        return CLASS.alloc().initWithItemIdentifier(itemIdentifier);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSToolbarItem._Class {
        NSToolbarItem alloc();
    }

    /**
     * Original signature : <code>id initWithItemIdentifier(NSString*)</code><br>
     * <i>native declaration : :62</i>
     */
    public abstract NSToolbarItem initWithItemIdentifier(String itemIdentifier);


    /**
     * Original signature : <code>NSToolbar* toolbar()</code><br>
     * <i>native declaration : :66</i>
     */
    public abstract NSToolbar toolbar();








    /**
     * Original signature : <code>NSMenuItem* menuFormRepresentation()</code><br>
     * <i>native declaration : :84</i>
     */
    public abstract NSMenuItem menuFormRepresentation();








    /**
     * Original signature : <code>NSImage* image()</code><br>
     * <i>native declaration : :104</i>
     */
    public abstract NSImage image();






    /**
     * Original signature : <code>NSView* view()</code><br>
     * <i>native declaration : :108</i>
     */
    public abstract NSView view();












}
