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

import ch.cyberduck.binding.foundation.NSAttributedString;
import org.rococoa.cocoa.foundation.NSObject;

import org.rococoa.ObjCClass;
import org.rococoa.Selector;


/// <i>native declaration : :14</i>
public abstract class NSMenuItem extends org.rococoa.cocoa.appkit.NSMenuItem {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSMenuItem", _Class.class);

    public static NSMenuItem separatorItem() {
        return CLASS.separatorItem();
    }

    public static NSMenuItem itemWithTitle(String title, Selector selector, String charCode) {
        return CLASS.alloc().initWithTitle_action_keyEquivalent(title, selector, charCode);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSMenuItem._Class {


        /**
         * Original signature : <code>NSMenuItem* separatorItem()</code><br>
         * <i>native declaration : :47</i>
         */
        NSMenuItem separatorItem();

        NSMenuItem alloc();
    }

    /**
     * Original signature : <code>id initWithTitle(NSString*, SEL, NSString*)</code><br>
     * <i>native declaration : :49</i>
     */
    public abstract NSMenuItem initWithTitle_action_keyEquivalent(String aString, org.rococoa.Selector aSelector, String charCode);


    /**
     * Original signature : <code>NSMenu* menu()</code><br>
     * <i>native declaration : :52</i>
     */
    public abstract NSMenu menu();



    /**
     * Original signature : <code>NSMenu* submenu()</code><br>
     * <i>native declaration : :58</i>
     */
    public abstract NSMenu submenu();




    /**
     * Original signature : <code>NSAttributedString* attributedTitle()</code><br>
     * <i>native declaration : :64</i>
     */
    public abstract NSAttributedString attributedTitle();












    /**
     * Original signature : <code>NSImage* image()</code><br>
     * <i>native declaration : :82</i>
     */
    public abstract NSImage image();




    /**
     * Original signature : <code>NSImage* onStateImage()</code><br>
     * <i>native declaration : :87</i>
     */
    public abstract NSImage onStateImage();


    /**
     * Original signature : <code>NSImage* offStateImage()</code><br>
     * <i>native declaration : :89</i>
     */
    public abstract NSImage offStateImage();


    /**
     * Original signature : <code>NSImage* mixedStateImage()</code><br>
     * <i>native declaration : :91</i>
     */
    public abstract NSImage mixedStateImage();














    /**
     * Original signature : <code>NSView* view()</code><br>
     * <i>native declaration : :125</i>
     */
    public abstract NSView view();






}
