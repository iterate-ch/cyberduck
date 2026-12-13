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
import ch.cyberduck.binding.foundation.NSFormatter;
import org.rococoa.cocoa.foundation.NSObject;

import org.rococoa.ID;
import org.rococoa.Selector;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSRect;

/// <i>native declaration : :10</i>
public abstract class NSControl extends org.rococoa.cocoa.appkit.NSControl {

    /**
     * <i>native declaration : :29</i><br>
     * Conversion Error : /// Original signature : <code>id initWithFrame(null)</code><br>
     * - (id)initWithFrame:(null)frameRect; (Argument frameRect cannot be converted)
     */
    public abstract NSControl initWithFrame(NSRect frameRect);



    /**
     * Original signature : <code>id cell()</code><br>
     * <i>native declaration : :32</i>
     */
    public abstract NSCell cell();


    /**
     * Original signature : <code>id selectedCell()</code><br>
     * <i>native declaration : :34</i>
     */
    public abstract NSCell selectedCell();















    /**
     * <i>native declaration : :51</i><br>
     * Conversion Error : /// Original signature : <code>void setAlignment(null)</code><br>
     * - (void)setAlignment:(null)mode; (Argument mode cannot be converted)
     */
    /**
     * Original signature : <code>NSFont* font()</code><br>
     * <i>native declaration : :52</i>
     */
    public abstract NSFont font();






















    /**
     * Original signature : <code>NSText* currentEditor()</code><br>
     * <i>native declaration : :79</i>
     */
    public abstract NSText currentEditor();










    /**
     * Original signature : <code>NSAttributedString* attributedStringValue()</code><br>
     * <i>from NSControlAttributedStringMethods native declaration : :135</i>
     */
    public abstract NSAttributedString attributedStringValue();


    public static final String NSControlTextDidBeginEditingNotification = "NSControlTextDidBeginEditingNotification";
    public static final String NSControlTextDidEndEditingNotification = "NSControlTextDidEndEditingNotification";
    public static final String NSControlTextDidChangeNotification = "NSControlTextDidChangeNotification";

}
