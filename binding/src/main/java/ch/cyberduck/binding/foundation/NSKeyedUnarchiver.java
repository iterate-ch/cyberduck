package ch.cyberduck.binding.foundation;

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
import org.rococoa.ObjCObject;

public abstract class NSKeyedUnarchiver extends org.rococoa.cocoa.foundation.NSKeyedUnarchiver {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSKeyedUnarchiver", _Class.class);

    /**
     * Original signature : <code>+(id)unarchiveObjectWithData:(NSData*)</code><br>
     * <i>native declaration : NSKeyedArchiver.h:94</i>
     */
    public static NSObject unarchiveObjectWithData(NSData data) {
        return CLASS.unarchiveObjectWithData(data);
    }

    /**
     * Original signature : <code>+(id)unarchiveObjectWithFile:(NSString*)</code><br>
     * <i>native declaration : NSKeyedArchiver.h:95</i>
     */
    public static NSObject unarchiveObjectWithFile(String path) {
        return CLASS.unarchiveObjectWithFile(path);
    }

    /**
     * Original signature : <code>-(id)initForReadingWithData:(NSData*)</code><br>
     * <i>native declaration : NSKeyedArchiver.h:97</i>
     */
    public abstract NSKeyedUnarchiver initForReadingWithData(org.rococoa.cocoa.foundation.NSData data);

    /**
     * Factory method<br>
     *
     * @see #initForReadingWithData(NSData)
     */
    public static NSKeyedUnarchiver createForReadingWithData(NSData data) {
        return CLASS.alloc().initForReadingWithData(data);
    }









    /// <i>native declaration : NSKeyedArchiver.h</i>

    public static NSKeyedUnarchiver alloc() {
        return CLASS.alloc();
    }
    /// <i>native declaration : NSKeyedArchiver.h</i>

    public static NSKeyedUnarchiver new_() {
        return CLASS.new_();
    }

    public interface _Class extends org.rococoa.cocoa.foundation.NSKeyedUnarchiver._Class {



        /// <i>native declaration : NSKeyedArchiver.h</i>

        public abstract NSKeyedUnarchiver alloc();
        /// <i>native declaration : NSKeyedArchiver.h</i>

        public abstract NSKeyedUnarchiver new_();
    }
}
