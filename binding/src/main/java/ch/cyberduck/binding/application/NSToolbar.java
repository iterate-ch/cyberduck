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

import ch.cyberduck.binding.foundation.NSArray;
import ch.cyberduck.binding.foundation.NSDictionary;
import org.rococoa.cocoa.foundation.NSObject;

import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSUInteger;

/// <i>native declaration : :17</i>
public abstract class NSToolbar extends org.rococoa.cocoa.appkit.NSToolbar {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSToolbar", _Class.class);

    /// <i>native declaration : :12</i>
    public static final NSUInteger NSToolbarDisplayModeDefault = new NSUInteger(0);
    /// <i>native declaration : :12</i>
    public static final NSUInteger NSToolbarDisplayModeIconAndLabel = new NSUInteger(1);
    /// <i>native declaration : :12</i>
    public static final NSUInteger NSToolbarDisplayModeIconOnly = new NSUInteger(2);
    /// <i>native declaration : :12</i>
    public static final NSUInteger NSToolbarDisplayModeLabelOnly = new NSUInteger(3);
    /// <i>native declaration : :15</i>
    public static final NSUInteger NSToolbarSizeModeDefault = new NSUInteger(0);
    /// <i>native declaration : :15</i>
    public static final NSUInteger NSToolbarSizeModeRegular = new NSUInteger(1);
    /// <i>native declaration : :15</i>
    public static final NSUInteger NSToolbarSizeModeSmall = new NSUInteger(2);

    public static NSToolbar toolbarWithIdentifier(String identifier) {
        return CLASS.alloc().initWithIdentifier(identifier);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSToolbar._Class {
        NSToolbar alloc();
    }

    public interface Delegate {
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

    /**
     * Original signature : <code>id initWithIdentifier(NSString*)</code><br>
     * <i>native declaration : :68</i>
     */
    public abstract NSToolbar initWithIdentifier(String identifier);




















    /**
     * Original signature : <code>NSArray* items()</code><br>
     * <i>native declaration : :121</i>
     */
    public abstract NSArray items();

    /**
     * Original signature : <code>NSArray* visibleItems()</code><br>
     * <i>native declaration : :124</i>
     */
    public abstract NSArray visibleItems();




    /**
     * Original signature : <code>NSDictionary* configurationDictionary()</code><br>
     * <i>native declaration : :135</i>
     */
    public abstract NSDictionary configurationDictionary();

}
