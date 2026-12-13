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

import ch.cyberduck.binding.foundation.NSAttributedString;

import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.foundation.NSUInteger;

public abstract class NSButtonCell extends org.rococoa.cocoa.appkit.NSButtonCell {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSButtonCell", _Class.class);

    public static NSButtonCell buttonCell() {
        return CLASS.alloc().init();
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSButtonCell._Class {
        NSButtonCell alloc();
    }

    public abstract NSButtonCell init();

    /**
     * was NSMomentaryPushButton<br>
     * <i>native declaration : :12</i>
     */
    public static final int NSMomentaryLightButton = 0;
    /// <i>native declaration : :13</i>
    public static final int NSPushOnPushOffButton = 1;
    /// <i>native declaration : :14</i>
    public static final int NSToggleButton = 2;
    /// <i>native declaration : :15</i>
    public static final int NSSwitchButton = 3;
    /// <i>native declaration : :16</i>
    public static final int NSRadioButton = 4;
    /// <i>native declaration : :17</i>
    public static final int NSMomentaryChangeButton = 5;
    /// <i>native declaration : :18</i>
    public static final int NSOnOffButton = 6;
    /**
     * was NSMomentaryLight<br>
     * <i>native declaration : :19</i>
     */
    public static final int NSMomentaryPushInButton = 7;
    /// <i>native declaration : :24</i>
    public static final int NSMomentaryPushButton = 0;
    /// <i>native declaration : :25</i>
    public static final int NSMomentaryLight = 7;
    /// <i>native declaration : :32</i>
    public static final int NSRoundedBezelStyle = 1;
    /// <i>native declaration : :33</i>
    public static final int NSRegularSquareBezelStyle = 2;
    /// <i>native declaration : :34</i>
    public static final int NSThickSquareBezelStyle = 3;
    /// <i>native declaration : :35</i>
    public static final int NSThickerSquareBezelStyle = 4;
    /// <i>native declaration : :37</i>
    public static final int NSDisclosureBezelStyle = 5;
    /// <i>native declaration : :39</i>
    public static final int NSShadowlessSquareBezelStyle = 6;
    /// <i>native declaration : :40</i>
    public static final int NSCircularBezelStyle = 7;
    /// <i>native declaration : :42</i>
    public static final int NSTexturedSquareBezelStyle = 8;
    /// <i>native declaration : :43</i>
    public static final int NSHelpButtonBezelStyle = 9;
    /// <i>native declaration : :46</i>
    public static final int NSSmallSquareBezelStyle = 10;
    /// <i>native declaration : :47</i>
    public static final int NSTexturedRoundedBezelStyle = 11;
    /// <i>native declaration : :48</i>
    public static final int NSRoundRectBezelStyle = 12;
    /// <i>native declaration : :49</i>
    public static final int NSRecessedBezelStyle = 13;
    /// <i>native declaration : :50</i>
    public static final int NSRoundedDisclosureBezelStyle = 14;
    /// <i>native declaration : :55</i>
    public static final int NSSmallIconButtonBezelStyle = 2;
    /// <i>native declaration : :200</i>
    public static final int NSGradientNone = 0;
    /// <i>native declaration : :201</i>
    public static final int NSGradientConcaveWeak = 1;
    /// <i>native declaration : :202</i>
    public static final int NSGradientConcaveStrong = 2;
    /// <i>native declaration : :203</i>
    public static final int NSGradientConvexWeak = 3;
    /// <i>native declaration : :204</i>
    public static final int NSGradientConvexStrong = 4;





    /**
     * Original signature : <code>NSImage* alternateImage()</code><br>
     * <i>native declaration : :148</i>
     */
    public abstract NSImage alternateImage();













    /**
     * Original signature : <code>NSFont* keyEquivalentFont()</code><br>
     * <i>native declaration : :172</i>
     */
    public abstract NSFont keyEquivalentFont();
















    /**
     * Original signature : <code>NSColor* backgroundColor()</code><br>
     * <i>from NSButtonCellExtensions native declaration : :224</i>
     */
    public abstract NSColor backgroundColor();


    /**
     * Original signature : <code>NSAttributedString* attributedTitle()</code><br>
     * <i>from NSButtonCellAttributedStringMethods native declaration : :231</i>
     */
    public abstract NSAttributedString attributedTitle();


    /**
     * Original signature : <code>NSAttributedString* attributedAlternateTitle()</code><br>
     * <i>from NSButtonCellAttributedStringMethods native declaration : :233</i>
     */
    public abstract NSAttributedString attributedAlternateTitle();





}