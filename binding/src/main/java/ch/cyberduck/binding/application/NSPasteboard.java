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

import org.rococoa.cocoa.appkit.NSPasteboardItem;
import ch.cyberduck.binding.foundation.NSArray;
import ch.cyberduck.binding.foundation.NSData;
import org.rococoa.cocoa.foundation.NSObject;
import ch.cyberduck.binding.foundation.NSURL;

import org.apache.commons.lang3.StringUtils;
import org.rococoa.ObjCClass;
import org.rococoa.Rococoa;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSUInteger;

import java.util.ArrayList;
import java.util.List;

/// <i>native declaration : :52</i>
public abstract class NSPasteboard extends org.rococoa.cocoa.appkit.NSPasteboard {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSPasteboard", _Class.class);

    public static NSPasteboard generalPasteboard() {
        return CLASS.generalPasteboard();
    }

    public static NSPasteboard pasteboardWithName(String name) {
        return CLASS.pasteboardWithName(name);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSPasteboard._Class {
        /**
         * Original signature : <code>NSPasteboard* generalPasteboard()</code><br>
         * <i>native declaration : :65</i>
         */
        NSPasteboard generalPasteboard();

        /**
         * Original signature : <code>NSPasteboard* pasteboardWithName(NSString*)</code><br>
         * <i>native declaration : :66</i>
         */
        NSPasteboard pasteboardWithName(String name);

        /**
         * Original signature : <code>NSPasteboard* pasteboardWithUniqueName()</code><br>
         * <i>native declaration : :67</i>
         */
        NSPasteboard pasteboardWithUniqueName();

        /**
         * Original signature : <code>NSArray* typesFilterableTo(NSString*)</code><br>
         * <i>native declaration : :69</i>
         */
        NSArray typesFilterableTo(String type);

        /**
         * Original signature : <code>NSPasteboard* pasteboardByFilteringFile(NSString*)</code><br>
         * <i>native declaration : :71</i>
         */
        NSPasteboard pasteboardByFilteringFile(String filename);

        /**
         * Original signature : <code>NSPasteboard* pasteboardByFilteringData(NSData*, NSString*)</code><br>
         * <i>native declaration : :72</i>
         */
        NSPasteboard pasteboardByFilteringData_ofType(org.rococoa.cocoa.foundation.NSData data, String type);

        /**
         * Original signature : <code>NSPasteboard* pasteboardByFilteringTypesInPasteboard(NSPasteboard*)</code><br>
         * <i>native declaration : :73</i>
         */
        NSPasteboard pasteboardByFilteringTypesInPasteboard(org.rococoa.cocoa.appkit.NSPasteboard pboard);
    }



    public int declareTypes(NSArray newTypes, org.rococoa.ID newOwner) {
        return this.declareTypes_owner(newTypes, newOwner).intValue();
    }


    public NSInteger addTypes(NSArray newTypes, org.rococoa.ID newOwner) {
        return this.addTypes_owner(newTypes, newOwner);
    }



    /**
     * Original signature : <code>NSArray* types()</code><br>
     * <i>native declaration : :83</i>
     */
    public abstract NSArray types();



    /**
     * Original signature : <code>NSData* dataForType(NSString*)</code><br>
     * <i>native declaration : :87</i>
     */
    public abstract NSData dataForType(String dataType);


    public boolean setPropertyListForType(NSObject plist, String dataType) {
        return this.setPropertyList_forType(plist.id(), dataType);
    }


    public boolean setStringForType(String string, String dataType) {
        return this.setString_forType(string, dataType);
    }





    /**
     * @return Items on the pasteboard. One item for each dragged file or URL.
     */
    public abstract NSArray pasteboardItems();

    /**
     * @param type Uniform type identifier
     * @return String value of type for every pasteboard item providing it
     */
    public List<String> stringsForType(final String type) {
        final List<String> values = new ArrayList<>();
        final NSArray items = this.pasteboardItems();
        if(null == items) {
            return values;
        }
        for(int i = 0; i < items.count().intValue(); i++) {
            final String value = Rococoa.cast(items.objectAtIndex(new NSUInteger(i)), NSPasteboardItem.class).stringForType(type);
            if(StringUtils.isNotBlank(value)) {
                values.add(value);
            }
        }
        return values;
    }

    /**
     * @return Absolute paths of all file URLs on the pasteboard. Replaces reading the property list for the
     * deprecated {@link #FilenamesPboardType}.
     */
    public List<String> filenames() {
        final List<String> filenames = new ArrayList<>();
        for(String value : this.stringsForType(NSPasteboardTypeFileURL)) {
            final NSURL url = NSURL.URLWithString(value);
            if(null == url) {
                continue;
            }
            // Resolves file reference URLs
            final String path = url.path();
            if(StringUtils.isNotBlank(path)) {
                filenames.add(path);
            }
        }
        return filenames;
    }





    /**
     * Plain text
     */
    public static final String NSPasteboardTypeString = "public.utf8-plain-text";
    /**
     * URL. One item per URL
     */
    public static final String NSPasteboardTypeURL = "public.url";
    /**
     * File URL. One item per file. Read with {@link #filenames()}
     */
    public static final String NSPasteboardTypeFileURL = "public.file-url";
    /**
     * Uniform type identifier of promised file written by NSFilePromiseProvider
     */
    public static final String kPasteboardTypeFilePromiseContent = "com.apple.pasteboard.promised-file-content-type";

    public static final String ColorPboardType = "NSColor pasteboard type";
    public static final String FileContentsPboardType = "NXFileContentsPboardType";
    /**
     * @deprecated Use {@link #NSPasteboardTypeFileURL}
     */
    @Deprecated
    public static final String FilenamesPboardType = "NSFilenamesPboardType";
    public static final String FontPboardType = "NeXT font pasteboard type";
    public static final String PostScriptPboardType = "NeXT Encapsulated PostScript v1.2 pasteboard type";
    public static final String RulerPboardType = "NeXT ruler pasteboard type";
    public static final String RTFPboardType = "NeXT Rich Text Format v1.0 pasteboard type";
    public static final String RTFDPboardType = "NeXT RTFD pasteboard type";
    public static final String PICTPboardType = "Apple PICT pasteboard type";
    /**
     * @deprecated Use {@link #NSPasteboardTypeString}
     */
    @Deprecated
    public static final String StringPboardType = "NSStringPboardType";
    public static final String TabularTextPboardType = "NeXT tabular text pasteboard type";
    public static final String TIFFPboardType = "NeXT TIFF v4.0 pasteboard type";
    /**
     * @deprecated Use {@link #NSPasteboardTypeURL}
     */
    @Deprecated
    public static final String URLPboardType = "Apple URL pasteboard type";
    public static final String PDFPboardType = "Apple PDF pasteboard type";
    public static final String HTMLPboardType = "Apple HTML pasteboard type";
    public static final String VCardPboardType = "Apple VCard pasteboard type";
    /**
     * @deprecated Use {@link #kPasteboardTypeFilePromiseContent}
     */
    @Deprecated
    public static final String FilesPromisePboardType = "Apple files promise pasteboard type";
    public static final String GeneralPboard = "Apple CFPasteboard general";
    public static final String FontPboard = "Apple CFPasteboard font";
    public static final String RulerPboard = "Apple CFPasteboard ruler";
    public static final String FindPboard = "Apple CFPasteboard find";
    public static final String DragPboard = "Apple CFPasteboard drag";
}
