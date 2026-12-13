package ch.cyberduck.binding.application;

/*
 * Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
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
 */

import org.rococoa.ObjCClass;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.foundation.NSRect;
import org.rococoa.cocoa.foundation.NSSize;

public abstract class NSScrollView extends org.rococoa.cocoa.appkit.NSScrollView {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSScrollView", _Class.class);

    /**
     * NSBorderType
     */
    public static final int NSNoBorder = 0;
    public static final int NSLineBorder = 1;
    public static final int NSBezelBorder = 2;
    public static final int NSGrooveBorder = 3;

    /**
     * NSScrollerStyle
     */
    public static final int NSScrollerStyleLegacy = 0;
    public static final int NSScrollerStyleOverlay = 1;

    public static NSScrollView create() {
        return CLASS.alloc().init();
    }

    public static NSScrollView create(NSRect frameRect) {
        return CLASS.alloc().initWithFrame(frameRect);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSScrollView._Class {
        NSScrollView alloc();


    }

    @Override
    public abstract NSScrollView init();

    @Override
    public abstract NSScrollView initWithFrame(NSRect frameRect);

    /**
     * Original signature : <code>NSView* documentView()</code>
     */
    public abstract NSView documentView();






    /**
     * Original signature : <code>NSColor* backgroundColor()</code>
     */
    public abstract NSColor backgroundColor();

























}
