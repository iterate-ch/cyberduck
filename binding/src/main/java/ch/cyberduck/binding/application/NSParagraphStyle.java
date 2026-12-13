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

import org.rococoa.cocoa.foundation.NSObject;

import org.rococoa.ObjCClass;
import org.rococoa.cocoa.CGFloat;


/// <i>native declaration : :74</i>
public abstract class NSParagraphStyle extends org.rococoa.cocoa.appkit.NSParagraphStyle {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSParagraphStyle", _Class.class);

    /// <i>native declaration : :12</i>
    public static final int NSLeftTabStopType = 0;
    /// <i>native declaration : :13</i>
    public static final int NSRightTabStopType = 1;
    /// <i>native declaration : :14</i>
    public static final int NSCenterTabStopType = 2;
    /// <i>native declaration : :15</i>
    public static final int NSDecimalTabStopType = 3;
    /**
     * Wrap at word boundaries, default<br>
     * <i>native declaration : :20</i>
     */
    public static final int NSLineBreakByWordWrapping = 0;
    /**
     * Wrap at character boundaries<br>
     * <i>native declaration : :21</i>
     */
    public static final int NSLineBreakByCharWrapping = 1;
    /**
     * Simply clip<br>
     * <i>native declaration : :22</i>
     */
    public static final int NSLineBreakByClipping = 2;
    /**
     * Truncate at head of line: "...wxyz"<br>
     * <i>native declaration : :23</i>
     */
    public static final int NSLineBreakByTruncatingHead = 3;
    /**
     * Truncate at tail of line: "abcd..."<br>
     * <i>native declaration : :24</i>
     */
    public static final int NSLineBreakByTruncatingTail = 4;
    /**
     * Truncate middle of line:  "ab...yz"<br>
     * <i>native declaration : :25</i>
     */
    public static final int NSLineBreakByTruncatingMiddle = 5;

    public static NSParagraphStyle defaultParagraphStyle() {
        return CLASS.defaultParagraphStyle();
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSParagraphStyle._Class {
        /**
         * Original signature : <code>NSParagraphStyle* defaultParagraphStyle()</code><br>
         * <i>native declaration : :100</i>
         */
        NSParagraphStyle defaultParagraphStyle();

    }



















}
