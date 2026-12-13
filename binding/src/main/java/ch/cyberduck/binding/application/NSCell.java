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
import org.rococoa.cocoa.foundation.NSObject;
import ch.cyberduck.binding.foundation.NSString;

import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.Selector;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSSize;
import org.rococoa.cocoa.foundation.NSUInteger;

public abstract class NSCell extends org.rococoa.cocoa.appkit.NSCell {

    /// <i>native declaration : :11</i>
    public static final int NSAnyType = 0;
    /// <i>native declaration : :12</i>
    public static final int NSIntType = 1;
    /// <i>native declaration : :13</i>
    public static final int NSPositiveIntType = 2;
    /// <i>native declaration : :14</i>
    public static final int NSFloatType = 3;
    /// <i>native declaration : :15</i>
    public static final int NSPositiveFloatType = 4;
    /// <i>native declaration : :16</i>
    public static final int NSDoubleType = 6;
    /// <i>native declaration : :17</i>
    public static final int NSPositiveDoubleType = 7;
    /// <i>native declaration : :21</i>
    public static final int NSNullCellType = 0;
    /// <i>native declaration : :22</i>
    public static final int NSTextCellType = 1;
    /// <i>native declaration : :23</i>
    public static final int NSImageCellType = 2;
    /// <i>native declaration : :28</i>
    public static final int NSCellDisabled = 0;
    /// <i>native declaration : :29</i>
    public static final int NSCellState = 1;
    /// <i>native declaration : :30</i>
    public static final int NSPushInCell = 2;
    /// <i>native declaration : :31</i>
    public static final int NSCellEditable = 3;
    /// <i>native declaration : :32</i>
    public static final int NSChangeGrayCell = 4;
    /// <i>native declaration : :33</i>
    public static final int NSCellHighlighted = 5;
    /// <i>native declaration : :34</i>
    public static final int NSCellLightsByContents = 6;
    /// <i>native declaration : :35</i>
    public static final int NSCellLightsByGray = 7;
    /// <i>native declaration : :36</i>
    public static final int NSChangeBackgroundCell = 8;
    /// <i>native declaration : :37</i>
    public static final int NSCellLightsByBackground = 9;
    /// <i>native declaration : :38</i>
    public static final int NSCellIsBordered = 10;
    /// <i>native declaration : :39</i>
    public static final int NSCellHasOverlappingImage = 11;
    /// <i>native declaration : :40</i>
    public static final int NSCellHasImageHorizontal = 12;
    /// <i>native declaration : :41</i>
    public static final int NSCellHasImageOnLeftOrBottom = 13;
    /// <i>native declaration : :42</i>
    public static final int NSCellChangesContents = 14;
    /// <i>native declaration : :43</i>
    public static final int NSCellIsInsetButton = 15;
    /// <i>native declaration : :44</i>
    public static final int NSCellAllowsMixedState = 16;
    /// <i>native declaration : :49</i>
    public static final int NSNoImage = 0;
    /// <i>native declaration : :50</i>
    public static final int NSImageOnly = 1;
    /// <i>native declaration : :51</i>
    public static final int NSImageLeft = 2;
    /// <i>native declaration : :52</i>
    public static final int NSImageRight = 3;
    /// <i>native declaration : :53</i>
    public static final int NSImageBelow = 4;
    /// <i>native declaration : :54</i>
    public static final int NSImageAbove = 5;
    /// <i>native declaration : :55</i>
    public static final int NSImageOverlaps = 6;
    /**
     * Deprecated. Use NSScaleProportionallyDown<br>
     * <i>native declaration : :60</i>
     */
    public static final int NSScaleProportionally = 0;
    /**
     * Deprecated. Use NSScaleAxesIndependently<br>
     * <i>native declaration : :61</i>
     */
    public static final int NSScaleToFit = 1;
    /**
     * Deprecated. Use NSImageScaleNone<br>
     * <i>native declaration : :62</i>
     */
    public static final int NSScaleNone = 2;
    /**
     * Scale image down if it is too large for destination. Preserve aspect ratio.<br>
     * <i>native declaration : :67</i>
     */
    public static final int NSImageScaleProportionallyDown = 0;
    /**
     * Scale each dimension to exactly fit destination. Do not preserve aspect ratio.<br>
     * <i>native declaration : :68</i>
     */
    public static final int NSImageScaleAxesIndependently = 1;
    /**
     * Do not scale.<br>
     * <i>native declaration : :69</i>
     */
    public static final int NSImageScaleNone = 2;
    /**
     * Scale image to maximum possible dimensions while (1) staying within destination area (2) preserving aspect ratio<br>
     * <i>native declaration : :70</i>
     */
    public static final int NSImageScaleProportionallyUpOrDown = 3;
    /// <i>native declaration : :76</i>
    public static final int NSMixedState = -1;
    /// <i>native declaration : :77</i>
    public static final int NSOffState = 0;
    /// <i>native declaration : :78</i>
    public static final int NSOnState = 1;
    /// <i>native declaration : :85</i>
    public static final int NSNoCellMask = 0;
    /// <i>native declaration : :86</i>
    public static final int NSContentsCellMask = 1;
    /// <i>native declaration : :87</i>
    public static final int NSPushInCellMask = 2;
    /// <i>native declaration : :88</i>
    public static final int NSChangeGrayCellMask = 4;
    /// <i>native declaration : :89</i>
    public static final int NSChangeBackgroundCellMask = 8;
    /**
     * system 'default'<br>
     * <i>native declaration : :93</i>
     */
    public static final int NSDefaultControlTint = 0;
    /// <i>native declaration : :95</i>
    public static final int NSBlueControlTint = 1;
    /// <i>native declaration : :96</i>
    public static final int NSGraphiteControlTint = 6;
    /// <i>native declaration : :98</i>
    public static final int NSClearControlTint = 7;
    /// <i>native declaration : :103</i>
    public static final int NSRegularControlSize = 0;
    /// <i>native declaration : :104</i>
    public static final int NSSmallControlSize = 1;
    /// <i>native declaration : :106</i>
    public static final int NSMiniControlSize = 2;
    /**
     * An empty area, or did not hit in the cell<br>
     * <i>native declaration : :355</i>
     */
    public static final int NSCellHitNone = 0;
    /**
     * A content area in the cell<br>
     * <i>native declaration : :357</i>
     */
    public static final int NSCellHitContentArea = 1 << 0;
    /**
     * An editable text area of the cell<br>
     * <i>native declaration : :359</i>
     */
    public static final int NSCellHitEditableTextArea = 1 << 1;
    /**
     * A trackable area in the cell<br>
     * <i>native declaration : :361</i>
     */
    public static final int NSCellHitTrackableArea = 1 << 2;
    /**
     * The background is a light color. Dark content contrasts well with this background.<br>
     * <i>native declaration : :396</i>
     */
    public static final int NSBackgroundStyleLight = 0;
    /**
     * The background is a dark color. Light content contrasts well with this background.<br>
     * <i>native declaration : :397</i>
     */
    public static final int NSBackgroundStyleDark = 1;
    /**
     * The background is intended to appear higher than the content drawn on it. Content might need to be inset.<br>
     * <i>native declaration : :398</i>
     */
    public static final int NSBackgroundStyleRaised = 2;
    /**
     * The background is intended to appear lower than the content drawn on it. Content might need to be embossed.<br>
     * <i>native declaration : :399</i>
     */
    public static final int NSBackgroundStyleLowered = 3;

    public interface _Class extends org.rococoa.cocoa.appkit.NSCell._Class {

        /**
         * Original signature : <code>NSMenu* defaultMenu()</code><br>
         * <i>native declaration : :280</i>
         */
        NSMenu defaultMenu();


        NSCell alloc();
    }

    /**
     * Original signature : <code>id initTextCell(NSString*)</code><br>
     * <i>native declaration : :178</i>
     */
    public abstract NSCell initTextCell(String string);

    /**
     * Original signature : <code>id initImageCell(NSImage*)</code><br>
     * <i>native declaration : :179</i>
     */
    public abstract NSCell initImageCell(org.rococoa.cocoa.appkit.NSImage image);

    /**
     * Original signature : <code>NSView* controlView()</code><br>
     * <i>native declaration : :181</i>
     */
    public abstract NSView controlView();


































    /**
     * Original signature : <code>NSFont* font()</code><br>
     * <i>native declaration : :219</i>
     */
    public abstract NSFont font();


























    /**
     * Original signature : <code>NSImage* image()</code><br>
     * <i>native declaration : :245</i>
     */
    public abstract NSImage image();









    /**
     * <i>native declaration : :259</i><br>
     * Conversion Error : /// Original signature : <code>cellSizeForBounds(null)</code><br>
     * - (null)cellSizeForBounds:(null)aRect; (Argument aRect cannot be converted)
     */
    /**
     * <i>native declaration : :260</i><br>
     * Conversion Error : /// Original signature : <code>NSColor* highlightColorWithFrame(null, NSView*)</code><br>
     * - (NSColor*)highlightColorWithFrame:(null)cellFrame inView:(NSView*)controlView; (Argument cellFrame cannot be converted)
     */
    /**
     * <i>native declaration : :261</i><br>
     * Conversion Error : /// Original signature : <code>void calcDrawInfo(null)</code><br>
     * - (void)calcDrawInfo:(null)aRect; (Argument aRect cannot be converted)
     */
    /**
     * Original signature : <code>NSText* setUpFieldEditorAttributes(NSText*)</code><br>
     * <i>native declaration : :262</i>
     */
    public abstract NSText setUpFieldEditorAttributes(org.rococoa.cocoa.appkit.NSText textObj);


    /**
     * Original signature : <code>NSMenu* menu()</code><br>
     * <i>native declaration : :278</i>
     */
    public abstract NSMenu menu();





















    /**
     * Original signature : <code>NSAttributedString* attributedStringValue()</code><br>
     * <i>from NSCellAttributedStringMethods native declaration : :331</i>
     */
    public abstract NSAttributedString attributedStringValue();











}
