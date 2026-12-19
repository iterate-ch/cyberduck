package ch.cyberduck.ui.cocoa;

/*
 * Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 */

import ch.cyberduck.binding.application.NSColor;
import ch.cyberduck.core.tags.Tag;

import org.rococoa.Rococoa;
import org.rococoa.cocoa.CGFloat;

public final class TagColorFactory {

    private static final NSColor._Class CLASS = Rococoa.createClass("NSColor", NSColor._Class.class);

    private TagColorFactory() {
        //
    }

    public static NSColor get(final Tag.Color color) {
        switch(color) {
            case red:
                return TagColorFactory.create(1.0, 0.23, 0.19);
            case orange:
                return TagColorFactory.create(1.0, 0.58, 0.0);
            case yellow:
                return TagColorFactory.create(1.0, 0.8, 0.0);
            case green:
                return TagColorFactory.create(0.2, 0.78, 0.35);
            case blue:
                return TagColorFactory.create(0.0, 0.48, 1.0);
            case purple:
                return TagColorFactory.create(0.69, 0.32, 0.87);
            case gray:
                return TagColorFactory.create(0.56, 0.56, 0.58);
            case none:
            default:
                return NSColor.secondaryLabelColor();
        }
    }

    /**
     * @param color Tag color
     * @return Filled circle for colored tags and hollow circle for tags without color
     */
    public static String getSymbol(final Tag.Color color) {
        return Tag.Color.none.equals(color) ? "\u25CB" : "\u25CF";
    }

    private static NSColor create(final double red, final double green, final double blue) {
        return CLASS.colorWithCalibratedRed_green_blue_alpha(
                new CGFloat(red), new CGFloat(green), new CGFloat(blue), new CGFloat(1.0));
    }
}
