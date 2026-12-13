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

import org.rococoa.cocoa.appkit.NSTextStorage;
import ch.cyberduck.binding.foundation.NSArray;
import ch.cyberduck.binding.foundation.NSAttributedString;
import org.rococoa.cocoa.foundation.NSObject;

import org.rococoa.ObjCClass;
import org.rococoa.cocoa.CGFloat;

/// <i>native declaration : :71</i>
public abstract class NSLayoutManager extends org.rococoa.cocoa.appkit.NSLayoutManager {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSLayoutManager", _Class.class);

    public static NSLayoutManager layoutManager() {
        return CLASS.alloc().init();
    }

    /// <i>native declaration : :36</i>
    public static final int NSGlyphAttributeSoft = 0;
    /// <i>native declaration : :37</i>
    public static final int NSGlyphAttributeElastic = 1;
    /// <i>native declaration : :39</i>
    public static final int NSGlyphAttributeBidiLevel = 2;
    /// <i>native declaration : :41</i>
    public static final int NSGlyphAttributeInscribe = 5;
    /// <i>native declaration : :46</i>
    public static final int NSGlyphInscribeBase = 0;
    /// <i>native declaration : :47</i>
    public static final int NSGlyphInscribeBelow = 1;
    /// <i>native declaration : :48</i>
    public static final int NSGlyphInscribeAbove = 2;
    /// <i>native declaration : :49</i>
    public static final int NSGlyphInscribeOverstrike = 3;
    /// <i>native declaration : :50</i>
    public static final int NSGlyphInscribeOverBelow = 4;
    /// <i>native declaration : :57</i>
    public static final int NSTypesetterLatestBehavior = -1;
    /**
     * Mac OS X versions 10.0 and 10.1 (uses NSSimpleHorizontalTypesetter)<br>
     * <i>native declaration : :58</i>
     */
    public static final int NSTypesetterOriginalBehavior = 0;
    /**
     * 10.2 with backward compatibility layout (uses new ATS-based typestter)<br>
     * <i>native declaration : :59</i>
     */
    public static final int NSTypesetterBehavior_10_2_WithCompatibility = 1;
    /// <i>native declaration : :60</i>
    public static final int NSTypesetterBehavior_10_2 = 2;
    /// <i>native declaration : :61</i>
    public static final int NSTypesetterBehavior_10_3 = 3;
    /// <i>native declaration : :64</i>
    public static final int NSTypesetterBehavior_10_4 = 4;

    public interface Delegate {
        void layoutManager_didCompleteLayoutForTextContainer_atEnd(NSLayoutManager layoutManager,
                                                                   NSObject textContainer,
                                                                   boolean finished);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSLayoutManager._Class {
        NSLayoutManager alloc();
    }

    /**
     * Original signature : <code>id init()</code><br>
     * <i>native declaration : :179</i>
     */
    public abstract NSLayoutManager init();

    /**
     * Original signature : <code>NSTextStorage* textStorage()</code><br>
     * <i>native declaration : :184</i>
     */
    public abstract NSTextStorage textStorage();


    /**
     * Original signature : <code>NSAttributedString* attributedString()</code><br>
     * <i>native declaration : :188</i>
     */
    public abstract NSAttributedString attributedString();








    /**
     * Original signature : <code>NSArray* textContainers()</code><br>
     * <i>native declaration : :210</i>
     */
    public abstract NSArray textContainers();



































    /**
     * Original signature : <code>NSArray* rulerMarkersForTextView(NSTextView*, NSParagraphStyle*, NSRulerView*)</code><br>
     * <i>from NSTextViewSupport native declaration : :529</i>
     */
    public abstract NSArray rulerMarkersForTextView_paragraphStyle_ruler(org.rococoa.cocoa.appkit.NSTextView view, org.rococoa.cocoa.appkit.NSParagraphStyle style, org.rococoa.cocoa.appkit.NSRulerView ruler);

    /**
     * Original signature : <code>NSView* rulerAccessoryViewForTextView(NSTextView*, NSParagraphStyle*, NSRulerView*, BOOL)</code><br>
     * <i>from NSTextViewSupport native declaration : :530</i>
     */
    public abstract NSView rulerAccessoryViewForTextView_paragraphStyle_ruler_enabled(org.rococoa.cocoa.appkit.NSTextView view, org.rococoa.cocoa.appkit.NSParagraphStyle style, org.rococoa.cocoa.appkit.NSRulerView ruler, boolean isEnabled);


    /**
     * Original signature : <code>NSTextView* firstTextView()</code><br>
     * <i>from NSTextViewSupport native declaration : :538</i>
     */
    public abstract NSTextView firstTextView();

    /**
     * Original signature : <code>NSTextView* textViewForBeginningOfSelection()</code><br>
     * <i>from NSTextViewSupport native declaration : :540</i>
     */
    public abstract NSTextView textViewForBeginningOfSelection();
    /**
     * <i>from NSTextViewSupport native declaration : :545</i><br>
     * Conversion Error : NSRange
     */
    /**
     * <i>from NSTextViewSupport native declaration : :546</i><br>
     * Conversion Error : NSRange
     */
    /**
     * <i>from NSTextViewSupport native declaration : :549</i><br>
     * Conversion Error : NSRange
     */
    /**
     * <i>from NSTextViewSupport native declaration : :552</i><br>
     * Conversion Error : NSRect
     */
    /**
     * <i>from NSTextViewSupport native declaration : :555</i><br>
     * Conversion Error : NSRange
     */
    /**
     * <i>from NSTextViewSupport native declaration : :556</i><br>
     * Conversion Error : NSRange
     */
    /**
     * <i>from NSTextViewSupport native declaration : :560</i><br>
     * Conversion Error : NSRange
     */
    /**
     * <i>from NSTextViewSupport native declaration : :561</i><br>
     * Conversion Error : NSRange
     */
}
