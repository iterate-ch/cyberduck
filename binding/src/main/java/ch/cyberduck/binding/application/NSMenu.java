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
import org.rococoa.cocoa.foundation.NSObject;

import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.Selector;
import org.rococoa.cocoa.foundation.NSInteger;

public abstract class NSMenu extends org.rococoa.cocoa.appkit.NSMenu {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSMenu", _Class.class);

    public static NSMenu menu() {
        return CLASS.alloc().init();
    }

    public static NSMenu menuWithTitle(String title) {
        return CLASS.alloc().initWithTitle(title);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSMenu._Class {




        NSMenu alloc();
    }

    public interface Validation {
        boolean validateMenuItem(NSMenuItem item);
    }

    public interface Delegate {
        /**
         * @param menu
         * @return If you return a positive value, the menu is resized by either removing or adding items.
         * Newly created items are blank. After the menu is resized, your menu:updateItem:atIndex:shouldCancel: method
         * is called for each item. If you return a negative value, the number of items is left unchanged
         * and menu:updateItem:atIndex:shouldCancel: is not called. If you can populate the menu quickly,
         * you can implement menuNeedsUpdate: instead of numberOfItemsInMenu: and menu:updateItem:atIndex:shouldCancel:.
         */
        NSInteger numberOfItemsInMenu(NSMenu menu);

        boolean menu_updateItem_atIndex_shouldCancel(NSMenu menu, NSMenuItem item, NSInteger index, boolean shouldCancel);
    }

    public abstract NSMenu init();

    /**
     * Original signature : <code>id initWithTitle(NSString*)</code><br>
     * <i>native declaration : :54</i>
     */
    public abstract NSMenu initWithTitle(String aTitle);




    /**
     * Original signature : <code>NSMenu* supermenu()</code><br>
     * <i>native declaration : :60</i>
     */
    public abstract NSMenu supermenu();



    /**
     * <i>native declaration : :65</i><br>
     * Conversion Error : /// Original signature : <code>NSMenuItem* insertItemWithTitle(NSString*, null, NSString*, NSInteger)</code><br>
     * - (NSMenuItem*)insertItemWithTitle:(NSString*)aString action:(null)aSelector keyEquivalent:(NSString*)charCode atIndex:(NSInteger)index; (Argument aSelector cannot be converted)
     */
    public abstract NSMenuItem insertItemWithTitle_action_keyEquivalent_atIndex(String title, Selector action, String charCode, NSInteger index);

    /**
     * <i>native declaration : :66</i><br>
     * Conversion Error : /// Original signature : <code>NSMenuItem* addItemWithTitle(NSString*, null, NSString*)</code><br>
     * - (NSMenuItem*)addItemWithTitle:(NSString*)aString action:(null)aSelector keyEquivalent:(NSString*)charCode; (Argument aSelector cannot be converted)
     */
    public abstract NSMenuItem addItemWithTitle_action_keyEquivalent(String title, Selector action, String charCode);





    /**
     * Original signature : <code>NSArray* itemArray()</code><br>
     * <i>native declaration : :71</i>
     */
    public abstract NSArray itemArray();






    /**
     * <i>native declaration : :79</i><br>
     * Conversion Error : /// Original signature : <code>NSInteger indexOfItemWithTarget(id, null)</code><br>
     * - (NSInteger)indexOfItemWithTarget:(id)target andAction:(null)actionSelector; (Argument actionSelector cannot be converted)
     */
    /**
     * Original signature : <code>NSMenuItem* itemAtIndex(NSInteger)</code><br>
     * <i>native declaration : :81</i>
     */
    public abstract NSMenuItem itemAtIndex(NSInteger index);

    /**
     * Original signature : <code>NSMenuItem* itemWithTitle(NSString*)</code><br>
     * <i>native declaration : :82</i>
     */
    public abstract NSMenuItem itemWithTitle(String aTitle);

    /**
     * Original signature : <code>NSMenuItem* itemWithTag(NSInteger)</code><br>
     * <i>native declaration : :83</i>
     */
    public abstract NSMenuItem itemWithTag(NSInteger tag);
















    /**
     * These methods are platform specific.  They really make little sense on Windows.  Their use is discouraged.<br>
     * Original signature : <code>NSMenu* attachedMenu()</code><br>
     * <i>native declaration : :110</i>
     */
    public abstract NSMenu attachedMenu();









    /**
     * Returns the highlighted item in the menu, or nil if no item in the menu is highlighted<br>
     * Original signature : <code>NSMenuItem* highlightedItem()</code><br>
     * <i>native declaration : :131</i>
     */
    public abstract NSMenuItem highlightedItem();



}
