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

import ch.cyberduck.binding.foundation.NSRange;

import org.rococoa.ID;
import org.rococoa.cocoa.foundation.NSSize;

// BridgeSupport v 0.017
public abstract class NSText extends org.rococoa.cocoa.appkit.NSText {

    /// <i>native declaration : /Users/dkocher/null:15</i>
    public static final int NSEnterCharacter = 3;
    /// <i>native declaration : /Users/dkocher/null:16</i>
    public static final int NSBackspaceCharacter = 8;
    /// <i>native declaration : /Users/dkocher/null:17</i>
    public static final int NSTabCharacter = 9;
    /// <i>native declaration : /Users/dkocher/null:18</i>
    public static final int NSNewlineCharacter = 10;
    /// <i>native declaration : /Users/dkocher/null:19</i>
    public static final int NSFormFeedCharacter = 12;
    /// <i>native declaration : /Users/dkocher/null:20</i>
    public static final int NSCarriageReturnCharacter = 13;
    /// <i>native declaration : /Users/dkocher/null:21</i>
    public static final int NSBackTabCharacter = 25;
    /// <i>native declaration : /Users/dkocher/null:22</i>
    public static final int NSDeleteCharacter = 127;
    /// <i>native declaration : /Users/dkocher/null:23</i>
    public static final int NSLineSeparatorCharacter = 8232;
    /// <i>native declaration : /Users/dkocher/null:24</i>
    public static final int NSParagraphSeparatorCharacter = 8233;
    /**
     * Visually left aligned<br>
     * <i>native declaration : /Users/dkocher/null:29</i>
     */
    public static final int NSTextAlignmentLeft = 0;
    /**
     * Visually right aligned<br>
     * <i>native declaration : /Users/dkocher/null:30</i>
     */
    public static final int NSRightTextAlignment = 1;
    public static final int NSTextAlignmentRight = 2;
    /**
     * Visually centered<br>
     * <i>native declaration : /Users/dkocher/null:31</i>
     */
    public static final int NSCenterTextAlignment = 2;
    public static final int NSTextAlignmentCenter = 1;
    /**
     * Fully-justified. The last line in a paragraph is natural-aligned.<br>
     * <i>native declaration : /Users/dkocher/null:32</i>
     */
    public static final int NSTextAlignmentJustified = 3;
    /**
     * Indicates the default alignment for script<br>
     * <i>native declaration : /Users/dkocher/null:33</i>
     */
    public static final int NSTextAlignmentNatural = 4;
    /**
     * Determines direction using the Unicode Bidi Algorithm rules P2 and P3<br>
     * <i>native declaration : /Users/dkocher/null:40</i>
     */
    public static final int NSWritingDirectionNatural = -1;
    /**
     * Left to right writing direction<br>
     * <i>native declaration : /Users/dkocher/null:42</i>
     */
    public static final int NSWritingDirectionLeftToRight = 0;
    /**
     * Right to left writing direction<br>
     * <i>native declaration : /Users/dkocher/null:43</i>
     */
    public static final int NSWritingDirectionRightToLeft = 1;
    /// <i>native declaration : /Users/dkocher/null:50</i>
    public static final int NSIllegalTextMovement = 0;
    /// <i>native declaration : /Users/dkocher/null:51</i>
    public static final int NSReturnTextMovement = 16;
    /// <i>native declaration : /Users/dkocher/null:52</i>
    public static final int NSTabTextMovement = 17;
    /// <i>native declaration : /Users/dkocher/null:53</i>
    public static final int NSBacktabTextMovement = 18;
    /// <i>native declaration : /Users/dkocher/null:54</i>
    public static final int NSLeftTextMovement = 19;
    /// <i>native declaration : /Users/dkocher/null:55</i>
    public static final int NSRightTextMovement = 20;
    /// <i>native declaration : /Users/dkocher/null:56</i>
    public static final int NSUpTextMovement = 21;
    /// <i>native declaration : /Users/dkocher/null:57</i>
    public static final int NSDownTextMovement = 22;
    /// <i>native declaration : /Users/dkocher/null:60</i>
    public static final int NSCancelTextMovement = 23;
    /// <i>native declaration : /Users/dkocher/null:61</i>
    public static final int NSOtherTextMovement = 0;

    public static final String TextDidBeginEditingNotification = "NSTextDidBeginEditingNotification";
    public static final String TextDidEndEditingNotification = "NSTextDidEndEditingNotification";
    public static final String TextDidChangeNotification = "NSTextDidChangeNotification";




















    /**
     * Original signature : <code>NSColor* backgroundColor()</code><br>
     * <i>native declaration : /Users/dkocher/null:100</i>
     */
    public abstract NSColor backgroundColor();






    /**
     * Original signature : <code>NSFont* font()</code><br>
     * <i>native declaration : /Users/dkocher/null:111</i>
     */
    public abstract NSFont font();


    /**
     * Original signature : <code>NSColor* textColor()</code><br>
     * <i>native declaration : /Users/dkocher/null:113</i>
     */
    public abstract NSColor textColor();





























}
