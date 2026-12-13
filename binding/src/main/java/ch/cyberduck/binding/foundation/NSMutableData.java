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

import org.rococoa.ObjCClass;
import org.rococoa.cocoa.foundation.NSUInteger;

/// <i>native declaration : :81</i>
public abstract class NSMutableData extends org.rococoa.cocoa.foundation.NSMutableData {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSMutableData", _Class.class);

    public static NSMutableData dataWithCapacity(NSUInteger aNumItems) {
        return CLASS.dataWithCapacity(aNumItems);
    }

    public static NSMutableData dataWithLength(NSUInteger length) {
        return CLASS.dataWithLength(length);
    }

    public interface _Class extends org.rococoa.cocoa.foundation.NSMutableData._Class {
        /**
         * Original signature : <code>dataWithCapacity(NSUInteger)</code><br>
         * <i>from NSMutableDataCreation native declaration : :104</i>
         */
        NSMutableData dataWithCapacity(NSUInteger aNumItems);

        /**
         * Original signature : <code>dataWithLength(NSUInteger)</code><br>
         * <i>from NSMutableDataCreation native declaration : :105</i>
         */
        NSMutableData dataWithLength(NSUInteger length);
    }





    /**
     * <i>from NSExtendedMutableData native declaration : :97</i><br>
     * Conversion Error : /// Original signature : <code>void replaceBytesInRange(null, const void*, NSUInteger)</code><br>
     * - (void)replaceBytesInRange:(null)range withBytes:(const void*)replacementBytes length:(NSUInteger)replacementLength; (Argument range cannot be converted)
     */
    /**
     * Original signature : <code>initWithCapacity(NSUInteger)</code><br>
     * <i>from NSMutableDataCreation native declaration : :106</i>
     */
    public abstract NSMutableData initWithCapacity(NSUInteger capacity);

    /**
     * Original signature : <code>initWithLength(NSUInteger)</code><br>
     * <i>from NSMutableDataCreation native declaration : :107</i>
     */
    public abstract NSMutableData initWithLength(NSUInteger length);
}
