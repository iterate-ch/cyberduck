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

import org.rococoa.cocoa.CGFloat;

/// <i>native declaration : :20</i>
public abstract class NSSegmentedCell extends org.rococoa.cocoa.appkit.NSSegmentedCell {

    /**
     * only one button can be selected<br>
     * <i>native declaration : :12</i>
     */
    public static final int NSSegmentSwitchTrackingSelectOne = 0;
    /**
     * any button can be selected<br>
     * <i>native declaration : :13</i>
     */
    public static final int NSSegmentSwitchTrackingSelectAny = 1;
    /**
     * only selected while tracking<br>
     * <i>native declaration : :14</i>
     */
    public static final int NSSegmentSwitchTrackingMomentary = 2;













    /**
     * Original signature : <code>NSImage* imageForSegment(NSInteger)</code><br>
     * <i>native declaration : :75</i>
     */
    public abstract NSImage imageForSegment(org.rococoa.cocoa.foundation.NSInteger segment);








    /**
     * Original signature : <code>NSMenu* menuForSegment(NSInteger)</code><br>
     * <i>native declaration : :94</i>
     */
    public abstract NSMenu menuForSegment(org.rococoa.cocoa.foundation.NSInteger segment);




}
