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
import ch.cyberduck.binding.foundation.NSURL;

import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.cocoa.foundation.NSInteger;

/// <i>native declaration : /System/Library/Frameworks/AppKit.framework/Headers/NSSavePanel.h:30</i>
public abstract class NSSavePanel extends org.rococoa.cocoa.appkit.NSSavePanel {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSSavePanel", _Class.class);

    public static NSSavePanel savePanel() {
        return CLASS.savePanel();
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSSavePanel._Class {
        /**
         * Original signature : <code>NSSavePanel* savePanel()</code><br>
         * <i>native declaration : /System/Library/Frameworks/AppKit.framework/Headers/NSSavePanel.h:67</i>
         */
        NSSavePanel savePanel();
    }

    /**
     * Original signature : <code>NSURL* URL()</code><br>
     * <i>native declaration : /System/Library/Frameworks/AppKit.framework/Headers/NSSavePanel.h:69</i>
     */
    public abstract NSURL URL();


    public abstract NSURL directoryURL();




    /**
     * An array NSStrings specifying the file types the user can save the file as. The fil type can be a common file extension, or a UTI. A nil value indicates that any file type can be used. If the array is not nil and the array contains no items, an exception will be raised. If the user specifies a type not in the array, and 'allowsOtherFileTypes' is YES, they will be presented with another dialog when prompted to save. The default value is 'nil'.<br>
     * Original signature : <code>NSArray* allowedFileTypes()</code><br>
     * <i>native declaration : /System/Library/Frameworks/AppKit.framework/Headers/NSSavePanel.h:84</i>
     */
    public abstract NSArray allowedFileTypes();




    /**
     * Original signature : <code>NSView* accessoryView()</code><br>
     * <i>native declaration : /System/Library/Frameworks/AppKit.framework/Headers/NSSavePanel.h:93</i>
     */
    public abstract NSView accessoryView();






















    public void beginSheetForDirectory(String path, String name, NSWindow docWindow, ID delegate, org.rococoa.Selector didEndSelector, ID contextInfo) {
        this.beginSheetForDirectory_file_modalForWindow_modalDelegate_didEndSelector_contextInfo(path, name, docWindow, delegate, didEndSelector, contextInfo == null ? null : new com.sun.jna.Pointer(contextInfo.longValue()));
    }


    public NSInteger runModal(String directory, String file) {
        return this.runModalForDirectory_file(directory, file);
    }

}
