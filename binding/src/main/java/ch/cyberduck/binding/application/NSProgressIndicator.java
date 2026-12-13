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

import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.cocoa.foundation.NSRect;

/// <i>native declaration : :42</i>
public abstract class NSProgressIndicator extends org.rococoa.cocoa.appkit.NSProgressIndicator {
    private static final NSProgressIndicator._Class CLASS = org.rococoa.Rococoa.createClass("NSProgressIndicator", NSProgressIndicator._Class.class);

    public static NSProgressIndicator progressIndicatorWithFrame(NSRect frameRect) {
        return CLASS.alloc().initWithFrame(frameRect);
    }

    /// <i>native declaration : :22</i>
    public static final int NSProgressIndicatorPreferredThickness = 14;
    /// <i>native declaration : :23</i>
    public static final int NSProgressIndicatorPreferredSmallThickness = 10;
    /// <i>native declaration : :24</i>
    public static final int NSProgressIndicatorPreferredLargeThickness = 18;
    /// <i>native declaration : :25</i>
    public static final int NSProgressIndicatorPreferredAquaThickness = 12;
    /// <i>native declaration : :32</i>
    public static final int NSProgressIndicatorBarStyle = 0;
    /// <i>native declaration : :33</i>
    public static final int NSProgressIndicatorSpinningStyle = 1;

    public interface _Class extends org.rococoa.cocoa.appkit.NSProgressIndicator._Class {
        NSProgressIndicator alloc();
    }

    @Override
    public abstract NSProgressIndicator initWithFrame(NSRect frameRect);






















}
