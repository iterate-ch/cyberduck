package ch.cyberduck.binding.foundation;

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

import org.rococoa.cocoa.foundation.NSObject;
import org.rococoa.ObjCClass;
import org.rococoa.cocoa.foundation.NSUInteger;

import com.sun.jna.PointerType;

/// <i>native declaration : :80</i>
public abstract class NSMutableArray extends org.rococoa.cocoa.foundation.NSMutableArray {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSMutableArray", _Class.class);

    public static NSMutableArray array() {
        return CLASS.array();
    }

    public static NSMutableArray arrayWithCapacity(NSUInteger numItems) {
        return CLASS.arrayWithCapacity(numItems);
    }

    public interface _Class extends org.rococoa.cocoa.foundation.NSMutableArray._Class {
        /**
         * Original signature : <code>id arrayWithCapacity(NSUInteger)</code><br>
         * <i>from NSMutableArrayCreation native declaration : :118</i>
         */
        NSMutableArray arrayWithCapacity(NSUInteger numItems);

        NSMutableArray array();
    }

















    /**
     * Original signature : <code>id initWithCapacity(NSUInteger)</code><br>
     * <i>from NSMutableArrayCreation native declaration : :119</i>
     */
    public abstract NSMutableArray initWithCapacity(NSUInteger numItems);
}
