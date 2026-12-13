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

import org.rococoa.cocoa.foundation.NSUInteger;
import ch.cyberduck.binding.foundation.NSArray;
import ch.cyberduck.binding.foundation.NSData;
import ch.cyberduck.binding.foundation.NSDictionary;
import org.rococoa.cocoa.foundation.NSObject;
import ch.cyberduck.binding.foundation.NSURL;

import org.rococoa.ObjCClass;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.foundation.NSRect;
import org.rococoa.cocoa.foundation.NSSize;


/// <i>native declaration : :41</i>
public abstract class NSImage extends org.rococoa.cocoa.appkit.NSImage {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSImage", _Class.class);

    /// <i>native declaration : :13</i>
    public static final int NSImageLoadStatusCompleted = 0;
    /// <i>native declaration : :14</i>
    public static final int NSImageLoadStatusCancelled = 1;
    /// <i>native declaration : :15</i>
    public static final int NSImageLoadStatusInvalidData = 2;
    /// <i>native declaration : :16</i>
    public static final int NSImageLoadStatusUnexpectedEOF = 3;
    /// <i>native declaration : :17</i>
    public static final int NSImageLoadStatusReadError = 4;
    /**
     * unspecified. use image rep's default<br>
     * <i>native declaration : :22</i>
     */
    public static final int NSImageCacheDefault = 0;
    /**
     * always generate a cache when drawing<br>
     * <i>native declaration : :23</i>
     */
    public static final int NSImageCacheAlways = 1;
    /**
     * cache if cache size is smaller than original data<br>
     * <i>native declaration : :24</i>
     */
    public static final int NSImageCacheBySize = 2;
    /**
     * never cache, always draw direct<br>
     * <i>native declaration : :25</i>
     */
    public static final int NSImageCacheNever = 3;

    public static NSImage imageNamed(String name) {
        return CLASS.imageNamed(name);
    }

    /**
     * Creates a symbol image with the system symbol name and accessibility description you specify.
     * <p>
     * macOS 11.0+
     *
     * @param symbolName The name of the system symbol image.
     * @return A symbol image based on the name you specify; otherwise nil if the method couldn’t find a suitable image.
     */
    public static NSImage imageWithSymbol(final String symbolName) {
        return CLASS.imageWithSystemSymbolName_accessibilityDescription(symbolName, null);
    }

    public static NSImage imageWithData(NSData data) {
        return CLASS.alloc().initWithData(data);
    }

    public static NSImage imageWithSize(NSSize size) {
        return CLASS.alloc().initWithSize(size);
    }

    public static NSImage imageWithContentsOfFile(String filename) {
        return CLASS.alloc().initWithContentsOfFile(filename);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSImage._Class {
        /**
         * Original signature : <code>id imageNamed(NSString*)</code><br> If this finds & creates the image, only name
         * is saved when archived<br>
         * <i>native declaration : :73</i>
         */
        NSImage imageNamed(String name);

        NSImage imageWithSystemSymbolName_accessibilityDescription(String symbolName, String description);

        /**
         * These return union of all the types registered with NSImageRep.<br> Original signature : <code>NSArray*
         * imageUnfilteredFileTypes()</code><br>
         * <i>native declaration : :138</i>
         */
        NSArray imageUnfilteredFileTypes();

        /**
         * Original signature : <code>NSArray* imageUnfilteredPasteboardTypes()</code><br>
         * <i>native declaration : :139</i>
         */
        NSArray imageUnfilteredPasteboardTypes();

        /**
         * Original signature : <code>NSArray* imageFileTypes()</code><br>
         * <i>native declaration : :140</i>
         */
        NSArray imageFileTypes();

        /**
         * Original signature : <code>NSArray* imagePasteboardTypes()</code><br>
         * <i>native declaration : :141</i>
         */
        NSArray imagePasteboardTypes();

        /**
         * Original signature : <code>NSArray* imageTypes()</code><br>
         * <i>native declaration : :144</i>
         */
        NSArray imageTypes();

        /**
         * Original signature : <code>NSArray* imageUnfilteredTypes()</code><br>
         * <i>native declaration : :145</i>
         */
        NSArray imageUnfilteredTypes();


        NSImage alloc();
    }

    /**
     * <i>native declaration : :75</i><br>
     */
    public abstract NSImage initWithSize(NSSize aSize);

    /**
     * Original signature : <code>id initWithData(NSData*)</code><br> When archived, saves contents<br>
     * <i>native declaration : :76</i>
     */
    public abstract NSImage initWithData(org.rococoa.cocoa.foundation.NSData data);

    /**
     * Original signature : <code>id initWithContentsOfFile(NSString*)</code><br> When archived, saves contents<br>
     * <i>native declaration : :77</i>
     */
    public abstract NSImage initWithContentsOfFile(String fileName);

    /**
     * Original signature : <code>id initWithContentsOfURL(NSURL*)</code><br> When archived, saves contents<br>
     * <i>native declaration : :78</i>
     */
    public abstract NSImage initWithContentsOfURL(org.rococoa.cocoa.foundation.NSURL url);

    /**
     * Original signature : <code>id initByReferencingFile(NSString*)</code><br> When archived, saves fileName<br>
     * <i>native declaration : :79</i>
     */
    public abstract NSImage initByReferencingFile(String fileName);

    /**
     * Original signature : <code>id initByReferencingURL(NSURL*)</code><br> When archived, saves url, supports
     * progressive loading<br>
     * <i>native declaration : :81</i>
     */
    public abstract NSImage initByReferencingURL(org.rococoa.cocoa.foundation.NSURL url);

    /**
     * Original signature : <code>id initWithPasteboard(NSPasteboard*)</code><br>
     * <i>native declaration : :86</i>
     */
    public abstract NSImage initWithPasteboard(org.rococoa.cocoa.appkit.NSPasteboard pasteboard);

    /**
     * @return Copy of original image
     */
    public abstract NSImage copy();














    /**
     * Original signature : <code>NSColor* backgroundColor()</code><br>
     * <i>native declaration : :101</i>
     */
    public abstract NSColor backgroundColor();








    public void drawInRect(NSRect rect, NSRect fromRect, int operation, double delta) {
        this.drawInRect_fromRect_operation_fraction(rect, fromRect, new NSUInteger(operation), new CGFloat(delta));
    }


    /**
     * Original signature : <code>NSData* TIFFRepresentation()</code><br>
     * <i>native declaration : :118</i>
     */
    public abstract NSData TIFFRepresentation();

    /**
     * Original signature : <code>NSArray* representations()</code><br>
     * <i>native declaration : :121</i>
     */
    public abstract NSArray representations();


















}
