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

import org.rococoa.ObjCClass;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSRect;

/// <i>native declaration : :10</i>

public abstract class NSPopUpButton extends org.rococoa.cocoa.appkit.NSPopUpButton {

    public static final String PopUpButtonWillPopUpNotification = "NSPopUpButtonWillPopUpNotification";

    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSPopUpButton", _Class.class);

    /**
     * Returns an NSPopUpButton object initialized to the specified dimensions.
     *
     * @param flag true if you want the receiver to display a pull-down menu; otherwise, false if you want it to display a pop-up menu.
     * @return An initialized NSPopUpButton object, or nil if the object could not be initialized.
     */
    public static NSPopUpButton buttonPullsDown(boolean flag) {
        return CLASS.alloc().initWithFrame_pullsDown(new NSRect(0, 26), false);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSPopUpButton._Class {
        NSPopUpButton alloc();
    }

    public abstract NSPopUpButton initWithFrame_pullsDown(NSRect frameRect, boolean flag);











    /**
     * Accessing the items<br>
     * Original signature : <code>NSArray* itemArray()</code><br>
     * <i>native declaration : :50</i>
     */
    public abstract NSArray itemArray();





    /**
     * <i>native declaration : :57</i><br>
     * Conversion Error : /// Original signature : <code>NSInteger indexOfItemWithTarget(null, null)</code><br>
     * - (NSInteger)indexOfItemWithTarget:(null)target andAction:(null)actionSelector; (Argument target cannot be converted)
     */
    /**
     * Original signature : <code>NSMenuItem* itemAtIndex(NSInteger)</code><br>
     * <i>native declaration : :59</i>
     */
    public abstract NSMenuItem itemAtIndex(NSInteger index);

    /**
     * Original signature : <code>NSMenuItem* itemWithTitle(NSString*)</code><br>
     * <i>native declaration : :60</i>
     */
    public abstract NSMenuItem itemWithTitle(String title);

    /**
     * Original signature : <code>NSMenuItem* lastItem()</code><br>
     * <i>native declaration : :61</i>
     */
    public abstract NSMenuItem lastItem();





    /**
     * Original signature : <code>NSMenuItem* selectedItem()</code><br>
     * <i>native declaration : :73</i>
     */
    public abstract NSMenuItem selectedItem();




    /**
     * Original signature : <code>NSArray* itemTitles()</code><br>
     * <i>native declaration : :79</i>
     */
    public abstract NSArray itemTitles();

}
