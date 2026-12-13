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
import ch.cyberduck.binding.foundation.NSAttributedString;

import org.rococoa.ObjCClass;

/// <i>native declaration : :21</i>
public abstract class NSTextFieldCell extends org.rococoa.cocoa.appkit.NSTextFieldCell {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSTextFieldCell", _Class.class);

    public static NSTextFieldCell textFieldCell() {
        return CLASS.alloc().init();
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSTextFieldCell._Class {
        NSTextFieldCell alloc();
    }

    public abstract NSTextFieldCell init();


    /**
     * Original signature : <code>NSColor* backgroundColor()</code><br>
     * <i>native declaration : :41</i>
     */
    public abstract NSColor backgroundColor();




    /**
     * Original signature : <code>NSColor* textColor()</code><br>
     * <i>native declaration : :45</i>
     */
    public abstract NSColor textColor();

    /**
     * Original signature : <code>NSText* setUpFieldEditorAttributes(NSText*)</code><br>
     * <i>native declaration : :46</i>
     */
    public abstract NSText setUpFieldEditorAttributes(org.rococoa.cocoa.appkit.NSText textObj);






    /**
     * Original signature : <code>NSAttributedString* placeholderAttributedString()</code><br>
     * <i>native declaration : :57</i>
     */
    public abstract NSAttributedString placeholderAttributedString();


    /**
     * Returns an array of locale identifiers representing input sources allowed to be enabled when the receiver has the keyboard focus.<br>
     * Original signature : <code>NSArray* allowedInputSourceLocales()</code><br>
     * <i>native declaration : :65</i>
     */
    public abstract NSArray allowedInputSourceLocales();

}
