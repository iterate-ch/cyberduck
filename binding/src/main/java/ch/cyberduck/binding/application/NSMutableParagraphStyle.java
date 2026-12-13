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

import org.rococoa.ObjCClass;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.foundation.NSInteger;

/// <i>native declaration : :150</i>
public abstract class NSMutableParagraphStyle extends org.rococoa.cocoa.appkit.NSMutableParagraphStyle {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSMutableParagraphStyle", _Class.class);

    public interface _Class extends org.rococoa.cocoa.appkit.NSMutableParagraphStyle._Class {
        NSMutableParagraphStyle alloc();
    }

    public static NSMutableParagraphStyle paragraphStyle() {
        return CLASS.alloc().init();
    }

    public abstract NSMutableParagraphStyle init();









    /**
     * Original signature : <code>public abstract void addTabStop(NSTextTab*)</code><br>
     * <i>native declaration : :161</i>
     */
//	public abstract void addTabStop(NSTextTab anObject);
    /**
     * Original signature : <code>public abstract void removeTabStop(NSTextTab*)</code><br>
     * <i>native declaration : :162</i>
     */
    //	public abstract void removeTabStop(NSTextTab anObject);








}
