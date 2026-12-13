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

import ch.cyberduck.binding.foundation.NSArray;
import ch.cyberduck.binding.foundation.NSAttributedString;
import ch.cyberduck.binding.foundation.NSDictionary;
import org.rococoa.cocoa.foundation.NSObject;

import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.foundation.NSPoint;
import org.rococoa.cocoa.foundation.NSRect;
import org.rococoa.cocoa.foundation.NSSize;
import org.rococoa.cocoa.foundation.NSUInteger;

public abstract class NSView extends org.rococoa.cocoa.appkit.NSView {
    private static final NSView._Class CLASS = org.rococoa.Rococoa.createClass("NSView", NSView._Class.class);

    public static final int NSViewNotSizable = 0;
    public static final int NSViewMinXMargin = 1;
    public static final int NSViewWidthSizable = 2;
    public static final int NSViewMaxXMargin = 4;
    public static final int NSViewMinYMargin = 8;
    public static final int NSViewHeightSizable = 16;
    public static final int NSViewMaxYMargin = 32;

    public static final int NSViewLayerContentsRedrawNever = 0;
    public static final int NSViewLayerContentsRedrawOnSetNeedsDisplay = 1;
    public static final int NSViewLayerContentsRedrawDuringViewResize = 2;
    public static final int NSViewLayerContentsRedrawBeforeViewResize = 3;
    public static final int NSViewLayerContentsRedrawCrossfade = 4;

    public enum NSFocusRingType {
        NSFocusRingTypeDefault,
        NSFocusRingTypeNone,
        NSFocusRingTypeExterior
    }

    public static NSView create() {
        return CLASS.alloc().init();
    }

    public static NSView create(NSRect frameRect) {
        return CLASS.alloc().initWithFrame(frameRect);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSView._Class {
        NSView alloc();

        /**
         * Original signature : <code>NSView* focusView()</code><br>
         * <i>native declaration : :213</i>
         */
        NSView focusView();

        /**
         * Original signature : <code>NSMenu* defaultMenu()</code><br>
         * <i>native declaration : :311</i>
         */
        NSMenu defaultMenu();

    }

    @Override
    public abstract NSView init();

    public abstract NSView initWithFrame(NSRect frameRect);

    /**
     * <i>native declaration : :115</i><br>
     * Conversion Error : NSRect
     */
    /**
     * Original signature : <code>NSWindow* window()</code><br>
     * <i>native declaration : :117</i>
     */
    public abstract NSWindow window();

    /**
     * Original signature : <code>NSView* superview()</code><br>
     * <i>native declaration : :118</i>
     */
    public abstract NSView superview();

    /**
     * Original signature : <code>NSArray* subviews()</code><br>
     * <i>native declaration : :119</i>
     */
    public abstract NSArray subviews();


    /**
     * Original signature : <code>NSView* ancestorSharedWithView(NSView*)</code><br>
     * <i>native declaration : :121</i>
     */
    public abstract NSView ancestorSharedWithView(org.rococoa.cocoa.appkit.NSView view);

    /**
     * Original signature : <code>NSView* opaqueAncestor()</code><br>
     * <i>native declaration : :122</i>
     */
    public abstract NSView opaqueAncestor();




























































    /**
     * <i>native declaration : :243</i><br>
     * Conversion Error : NSRect
     */
    /**
     * <i>native declaration : :244</i><br>
     * Conversion Error : NSRect
     */
    /**
     * <i>native declaration : :246</i><br>
     * Conversion Error : NSRect
     */
    /**
     * <i>native declaration : :249</i><br>
     */
    public abstract NSView hitTest(NSPoint point);

    /**
     * <i>native declaration : :250</i><br>
     * Conversion Error : /// Original signature : <code>BOOL mouse(null, NSRect)</code><br>
     * - (BOOL)mouse:(null)aPoint inRect:(NSRect)aRect; (Argument aPoint cannot be converted)
     */
    /**
     * Original signature : <code>id viewWithTag(NSInteger)</code><br>
     * <i>native declaration : :251</i>
     */
    public abstract NSView viewWithTag(org.rococoa.cocoa.foundation.NSInteger tag);
















    /**
     * Original signature : <code>NSArray* backgroundFilters()</code><br>
     * <i>native declaration : :280</i>
     */
    public abstract NSArray backgroundFilters();









    /**
     * Original signature : <code>NSArray* trackingAreas()</code><br>
     * <i>native declaration : :295</i>
     */
    public abstract NSArray trackingAreas();





    /**
     * Original signature : <code>NSScrollView* enclosingScrollView()</code><br>
     * <i>native declaration : :308</i>
     */
    public abstract NSScrollView enclosingScrollView();

    /**
     * Original signature : <code>NSMenu* menuForEvent(NSEvent*)</code><br>
     * <i>native declaration : :310</i>
     */
    public abstract NSMenu menuForEvent(org.rococoa.cocoa.appkit.NSEvent event);










    /**
     * Original signature : <code>NSView* nextKeyView()</code><br>
     * <i>from NSKeyboardUI native declaration : :343</i>
     */
    public abstract NSView nextKeyView();

    /**
     * Original signature : <code>NSView* previousKeyView()</code><br>
     * <i>from NSKeyboardUI native declaration : :344</i>
     */
    public abstract NSView previousKeyView();

    /**
     * Original signature : <code>NSView* nextValidKeyView()</code><br>
     * <i>from NSKeyboardUI native declaration : :345</i>
     */
    public abstract NSView nextValidKeyView();

    /**
     * Original signature : <code>NSView* previousValidKeyView()</code><br>
     * <i>from NSKeyboardUI native declaration : :346</i>
     */
    public abstract NSView previousValidKeyView();





    /**
     * <i>from NSPrinting native declaration : :378</i><br>
     * Conversion Error : NSRect
     */
    /**
     * <i>from NSPrinting native declaration : :379</i><br>
     * Conversion Error : NSRect
     */
    /**
     * <i>from NSPrinting native declaration : :380</i><br>
     * Conversion Error : /// Original signature : <code>void drawPageBorderWithSize(null)</code><br>
     * - (void)drawPageBorderWithSize:(null)borderSize; (Argument borderSize cannot be converted)
     */
    /**
     * Original signature : <code>NSAttributedString* pageHeader()</code><br>
     * <i>from NSPrinting native declaration : :382</i>
     */
    public abstract NSAttributedString pageHeader();

    /**
     * Original signature : <code>NSAttributedString* pageFooter()</code><br>
     * <i>from NSPrinting native declaration : :383</i>
     */
    public abstract NSAttributedString pageFooter();


    /**
     * <i>from NSDrag native declaration : :401</i><br>
     * Conversion Error : /// Original signature : <code>void dragImage(NSImage*, null, null, NSEvent*, NSPasteboard*, id, BOOL)</code><br>
     * - (void)dragImage:(NSImage*)anImage at:(null)viewLocation offset:(null)initialOffset event:(NSEvent*)event pasteboard:(NSPasteboard*)pboard source:(id)sourceObj slideBack:(BOOL)slideFlag; (Argument viewLocation cannot be converted)
     */
    /**
     * Original signature : <code>NSArray* registeredDraggedTypes()</code><br>
     * <i>from NSDrag native declaration : :404</i>
     */
    public abstract NSArray registeredDraggedTypes();






}
