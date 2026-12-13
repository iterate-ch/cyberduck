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
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSUInteger;

import com.sun.jna.Native;

/// <i>native declaration : :28</i>
public abstract class NSIndexSet extends org.rococoa.cocoa.foundation.NSIndexSet {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSIndexSet", _Class.class);

    public static NSIndexSet indexSet() {
        return CLASS.indexSet();
    }

    public static NSIndexSet indexSetWithIndex(NSUInteger value) {
        return CLASS.indexSetWithIndex(value);
    }

    public static NSIndexSet indexSetWithIndexesInRange(NSRange range) {
        return CLASS.indexSetWithIndexesInRange(range);
    }

    /**
     * NSNotFound is set to LONG_MAX in NSObjCRuntime.h, which has different values on 32-bit and 64-bit
     */
    public static final NSUInteger NSNotFound = new NSUInteger(Native.LONG_SIZE == 4 ? Integer.MAX_VALUE : Long.MAX_VALUE);

    public interface _Class extends org.rococoa.cocoa.foundation.NSIndexSet._Class {
        /**
         * Original signature : <code>indexSet()</code><br>
         * <i>native declaration : :30</i>
         */
        NSIndexSet indexSet();

        /**
         * Original signature : <code>indexSetWithIndex(NSUInteger)</code><br>
         * <i>native declaration : :31</i>
         */
        NSIndexSet indexSetWithIndex(org.rococoa.cocoa.foundation.NSUInteger value);

        /**
         * <i>native declaration : :32</i><br>
         * Conversion Error : /// Original signature : <code>indexSetWithIndexesInRange(null)</code><br>
         * + (null)indexSetWithIndexesInRange:(null)range; (Argument range cannot be converted)
         */
        NSIndexSet indexSetWithIndexesInRange(NSRange range);
    }

    /**
     * Original signature : <code>init()</code><br>
     * <i>native declaration : :34</i>
     */
    public abstract NSIndexSet init();

    /**
     * Original signature : <code>initWithIndex(NSUInteger)</code><br>
     * <i>native declaration : :35</i>
     */
    public abstract NSIndexSet initWithIndex(NSUInteger value);
    /**
     * <i>native declaration : :36</i><br>
     * Conversion Error : /// Original signature : <code>initWithIndexesInRange(null)</code><br>
     * - (null)initWithIndexesInRange:(null)range; // designated initializer<br>
     *  (Argument range cannot be converted)
     */
    /**
     * Original signature : <code>initWithIndexSet(NSIndexSet*)</code><br>
     * designated initializer<br>
     * <i>native declaration : :37</i>
     */
    public abstract NSIndexSet initWithIndexSet(org.rococoa.cocoa.foundation.NSIndexSet indexSet);








    /**
     * <i>native declaration : :64</i><br>
     * Conversion Error : /// Original signature : <code>BOOL intersectsIndexesInRange(null)</code><br>
     * - (BOOL)intersectsIndexesInRange:(null)range; (Argument range cannot be converted)
     */
}
