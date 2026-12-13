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

import org.rococoa.ObjCClass;
import org.rococoa.Rococoa;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.foundation.NSInteger;

/// <i>native declaration : :26</i>
public abstract class NSSegmentedControl extends org.rococoa.cocoa.appkit.NSSegmentedControl {
    private static final NSSegmentedControl._Class CLASS = Rococoa.createClass("NSSegmentedControl", NSSegmentedControl._Class.class);

    public static final NSInteger NSSegmentStyleAutomatic = new NSInteger(0);
    public static final NSInteger NSSegmentStyleRounded = new NSInteger(1);
    public static final NSInteger NSSegmentStyleTexturedRounded = new NSInteger(2);
    public static final NSInteger NSSegmentStyleRoundRect = new NSInteger(3);
    public static final NSInteger NSSegmentStyleTexturedSquare = new NSInteger(4);
    public static final NSInteger NSSegmentStyleCapsule = new NSInteger(5);
    public static final NSInteger NSSegmentStyleSmallSquare = new NSInteger(6);
    public static final NSInteger NSSegmentStyleSeparated = new NSInteger(8);

    public interface _Class extends org.rococoa.cocoa.appkit.NSSegmentedControl._Class {
        NSSegmentedControl alloc();
    }

    public static NSSegmentedControl segmentedControl() {
        return CLASS.alloc().init();
    }

    @Override
    public abstract NSSegmentedControl init();









    /**
     * Original signature : <code>NSImage* imageForSegment(NSInteger)</code><br>
     * <i>native declaration : :48</i>
     */
    public abstract NSImage imageForSegment(org.rococoa.cocoa.foundation.NSInteger segment);




    /**
     * Original signature : <code>NSMenu* menuForSegment(NSInteger)</code><br>
     * <i>native declaration : :61</i>
     */
    public abstract NSMenu menuForSegment(org.rococoa.cocoa.foundation.NSInteger segment);






}
