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

/// <i>native declaration : :14</i>

public abstract class NSOpenPanel extends org.rococoa.cocoa.appkit.NSOpenPanel {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSOpenPanel", _Class.class);

    public static NSOpenPanel openPanel() {
        return CLASS.openPanel();
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSOpenPanel._Class {
        /**
         * Original signature : <code>NSOpenPanel* openPanel()</code><br>
         * <i>native declaration : :19</i>
         */
        NSOpenPanel openPanel();
    }

    /**
     * Original signature : <code>NSArray* URLs()</code><br>
     * <i>native declaration : :21</i>
     */
    public abstract NSArray URLs();

    /**
     * Original signature : <code>NSArray* filenames()</code><br>
     * <i>native declaration : :22</i>
     */
    @Deprecated
    public abstract NSArray filenames();

    public org.rococoa.cocoa.foundation.NSInteger runModal(String directory, String file) {
        return this.runModalForDirectory_file(directory, file);
    }

    public void beginSheetForDirectory(String path, String name, org.rococoa.cocoa.appkit.NSWindow docWindow, org.rococoa.ID delegate, org.rococoa.Selector didEndSelector, org.rococoa.ID contextInfo) {
        this.beginSheetForDirectory_file_modalForWindow_modalDelegate_didEndSelector_contextInfo(path, name, docWindow, delegate, didEndSelector, contextInfo == null ? null : new com.sun.jna.Pointer(contextInfo.longValue()));
    }











}
