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

import org.rococoa.ObjCClass;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSRect;

/// <i>native declaration : :16</i>
public abstract class NSComboBox extends org.rococoa.cocoa.appkit.NSComboBox {

    public interface DataSource {
        NSInteger numberOfItemsInComboBox(NSComboBox combo);

        NSObject comboBox_objectValueForItemAtIndex(final NSComboBox sender, final NSInteger row);
    }

    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSComboBox", _Class.class);

    public static NSComboBox textfieldWithFrame(NSRect frameRect) {
        return CLASS.alloc().initWithFrame(frameRect);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSComboBox._Class {
        NSComboBox alloc();
    }

    @Override
    public abstract NSComboBox initWithFrame(NSRect frameRect);

































    /**
     * Original signature : <code>NSArray* objectValues()</code><br>
     * <i>native declaration : :67</i>
     */
    public abstract NSArray objectValues();

    public static final String ComboBoxWillPopUpNotification = "NSComboBoxWillPopUpNotification";
    public static final String ComboBoxWillDismissNotification = "NSComboBoxWillDismissNotification";
    public static final String ComboBoxSelectionDidChangeNotification = "NSComboBoxSelectionDidChangeNotification";
    public static final String ComboBoxSelectionIsChangingNotification = "NSComboBoxSelectionIsChangingNotification";

}
