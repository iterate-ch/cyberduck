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
import ch.cyberduck.binding.foundation.NSDictionary;
import org.rococoa.cocoa.foundation.NSObject;

import org.rococoa.ObjCClass;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.foundation.NSRect;

/// <i>native declaration : :72</i>

public abstract class NSTextView extends org.rococoa.cocoa.appkit.NSTextView {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSTextView", _Class.class);

    public static NSTextView create(NSRect frameRect) {
        return CLASS.alloc().initWithFrame(frameRect);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSTextView._Class {
        NSTextView alloc();
    }

    /**
     * <i>native declaration : :80</i><br>
     * Conversion Error : /// Original signature : <code>initWithFrame(null, NSTextContainer*)</code><br>
     * - (null)initWithFrame:(null)frameRect textContainer:(NSTextContainer*)container; (Argument frameRect cannot be converted)
     */
    /**
     * Original signature : <code>initWithFrame(NSRect)</code><br>
     * <i>native declaration : :83</i>
     */
    public abstract NSTextView initWithFrame(NSRect frameRect);






    /**
     * Original signature : <code>NSLayoutManager* layoutManager()</code><br>
     * <i>native declaration : :103</i>
     */
    public abstract NSLayoutManager layoutManager();

    /**
     * Original signature : <code>NSTextStorage* textStorage()</code><br>
     * <i>native declaration : :104</i>
     */
    public abstract NSTextStorage textStorage();













    /**
     * Original signature : <code>NSArray* readablePasteboardTypes()</code><br>
     * <i>from NSPasteboard native declaration : :258</i>
     */
    public abstract NSArray readablePasteboardTypes();




    /**
     * Original signature : <code>validRequestorForSendType(NSString*, NSString*)</code><br>
     * <i>from NSPasteboard native declaration : :273</i>
     */
    /**
     * <i>from NSPasteboard native declaration : :276</i><br>
     * Conversion Error : /// Original signature : <code>void pasteAsPlainText(null)</code><br>
     * - (void)pasteAsPlainText:(null)sender; (Argument sender cannot be converted)
     */
    /**
     * <i>from NSPasteboard native declaration : :277</i><br>
     * Conversion Error : /// Original signature : <code>void pasteAsRichText(null)</code><br>
     * - (void)pasteAsRichText:(null)sender; (Argument sender cannot be converted)
     */
    /**
     * <i>from NSDragging native declaration : :284</i><br>
     * Conversion Error : /// Original signature : <code>BOOL dragSelectionWithEvent(NSEvent*, null, BOOL)</code><br>
     * - (BOOL)dragSelectionWithEvent:(NSEvent*)event offset:(null)mouseOffset slideBack:(BOOL)slideBack; (Argument mouseOffset cannot be converted)
     */
    /**
     * <i>from NSDragging native declaration : :287</i><br>
     * Conversion Error : /// Original signature : <code>NSImage* dragImageForSelectionWithEvent(NSEvent*, null)</code><br>
     * - (NSImage*)dragImageForSelectionWithEvent:(NSEvent*)event origin:(null)origin; (Argument origin cannot be converted)
     */
    /**
     * Original signature : <code>NSArray* acceptableDragTypes()</code><br>
     * <i>from NSDragging native declaration : :290</i>
     */
    public abstract NSArray acceptableDragTypes();

    /**
     * Original signature : <code>NSArray* selectedRanges()</code><br>
     * <i>from NSSharing native declaration : :308</i>
     */
    public abstract NSArray selectedRanges();














































    /**
     * <i>from NSSharing native declaration : :463</i><br>
     * Conversion Error : /// Original signature : <code>void toggleAutomaticLinkDetection(null)</code><br>
     * - (void)toggleAutomaticLinkDetection:(null)sender; (Argument sender cannot be converted)
     */
    /**
     * Returns an array of locale identifiers representing input sources allowed to be enabled when the receiver has the keyboard focus.<br>
     * Original signature : <code>NSArray* allowedInputSourceLocales()</code><br>
     * <i>from NSSharing native declaration : :470</i>
     */
    public abstract NSArray allowedInputSourceLocales();

}
