package ch.cyberduck.binding.application;

/*
 * Copyright (c) 2002-2010 David Kocher. All rights reserved.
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

import org.rococoa.ObjCClass;
import org.rococoa.cocoa.foundation.NSSize;

public abstract class NSDockTile extends org.rococoa.cocoa.appkit.NSDockTile {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSDockTile", _Class.class);

    /// <i>native declaration : NSDockTile.h</i>
    public static NSDockTile alloc() {
        return CLASS.alloc();
    }

    /// <i>native declaration : NSDockTile.h</i>
    public static NSDockTile create() {
        return CLASS.create();
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSDockTile._Class {
        /// <i>native declaration : NSDockTile.h</i>
        NSDockTile alloc();

        /// <i>native declaration : NSDockTile.h</i>
        NSDockTile create();
    }



    /**
     * Original signature : <code>-(NSView*)contentView</code><br>
     * <i>native declaration : NSDockTile.h:42</i>
     */
    public abstract NSView contentView();






}
