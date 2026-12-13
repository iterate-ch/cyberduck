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

public abstract class NSDateFormatter extends org.rococoa.cocoa.foundation.NSDateFormatter {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSDateFormatter", _Class.class);

    /// <i>native declaration : :24</i>
    public static final NSUInteger kCFDateFormatterNoStyle = new NSUInteger(0);
    /// <i>native declaration : :25</i>
    public static final NSUInteger kCFDateFormatterShortStyle = new NSUInteger(1);
    /// <i>native declaration : :26</i>
    public static final NSUInteger kCFDateFormatterMediumStyle = new NSUInteger(2);
    /// <i>native declaration : :27</i>
    public static final NSUInteger kCFDateFormatterLongStyle = new NSUInteger(3);
    /// <i>native declaration : :28</i>
    public static final NSUInteger kCFDateFormatterFullStyle = new NSUInteger(4);

    public static NSDateFormatter dateFormatter() {
        return CLASS.alloc().init();
    }

    public interface _Class extends org.rococoa.cocoa.foundation.NSDateFormatter._Class {
        NSDateFormatter alloc();
    }

    /**
     * Original signature : <code>init()</code><br>
     * <i>native declaration : :18</i>
     */
    public abstract NSDateFormatter init();














    /**
     * Original signature : <code>-(NSTimeZone*)timeZone</code><br>
     * <i>native declaration : /System/Library/Frameworks/CoreFoundation.framework/Headers/CFDateFormatter.h:55</i>
     */
    public abstract NSTimeZone timeZone();



}
