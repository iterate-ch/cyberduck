package ch.cyberduck.binding.foundation;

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

import org.rococoa.cocoa.foundation.NSObject;
import org.rococoa.Foundation;
import org.rococoa.ObjCClass;
import org.rococoa.ObjCObjectByReference;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSUInteger;

/// <i>native declaration : :85</i>
public abstract class NSString extends org.rococoa.cocoa.foundation.NSString {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSString", _Class.class);

    public static NSString stringWithString(String string) {
        return CLASS.stringWithString(string);
    }

    public static String stringByAbbreviatingWithTildeInPath(String string) {
        return CLASS.alloc().initWithString(string).stringByAbbreviatingWithTildeInPath().toString();
    }

    public static String stringByExpandingTildeInPath(String string) {
        return CLASS.alloc().initWithString(string).stringByExpandingTildeInPath().toString();
    }

    @Override
    public int hashCode() {
        return this.toString().hashCode();
    }

    @Override
    public boolean equals(Object other) {
        if(null == other) {
            return false;
        }
        if(other instanceof NSString) {
            return this.toString().equals(other.toString());
        }
        return false;
    }

    @Override
    public String toString() {
        return Foundation.toString(this.id());
    }

    public interface _Class extends org.rococoa.cocoa.foundation.NSString._Class {
        NSString alloc();





        /**
         * Original signature : <code>stringWithString(NSString*)</code><br>
         * <i>from NSStringExtensionMethods native declaration : :267</i>
         */
        NSString stringWithString(String string);

        /**
         * Original signature : <code>stringWithCharacters(const unichar*, NSUInteger)</code><br>
         * <i>from NSStringExtensionMethods native declaration : :268</i>
         */
        NSString stringWithCharacters_length(com.sun.jna.ptr.ShortByReference characters, org.rococoa.cocoa.foundation.NSUInteger length);

        /**
         * Original signature : <code>stringWithUTF8String(const char*)</code><br>
         * <i>from NSStringExtensionMethods native declaration : :269</i>
         */
        NSString stringWithUTF8String(com.sun.jna.Pointer nullTerminatedCString);

        /**
         * Original signature : <code>stringWithFormat(NSString*, null)</code><br>
         * <i>from NSStringExtensionMethods native declaration : :270</i>
         */
        NSString stringWithFormat(NSString format, NSObject... varargs);

        /**
         * Original signature : <code>localizedStringWithFormat(NSString*, null)</code><br>
         * <i>from NSStringExtensionMethods native declaration : :271</i>
         */
        NSString localizedStringWithFormat(NSString format, NSObject... varargs);

        /**
         * Original signature : <code>stringWithCString(const char*, NSStringEncoding)</code><br>
         * <i>from NSStringExtensionMethods native declaration : :275</i>
         */
        NSString stringWithCString_encoding(com.sun.jna.Pointer cString, org.rococoa.cocoa.foundation.NSUInteger enc);

        /**
         * Original signature : <code>stringWithContentsOfURL(NSURL*, NSStringEncoding, NSError**)</code><br>
         * <i>from NSStringExtensionMethods native declaration : :281</i>
         */
        NSString stringWithContentsOfURL_encoding_error(org.rococoa.cocoa.foundation.NSURL url, org.rococoa.cocoa.foundation.NSUInteger enc, org.rococoa.ObjCObjectByReference error);

        /**
         * Original signature : <code>stringWithContentsOfFile(NSString*, NSStringEncoding, NSError**)</code><br>
         * <i>from NSStringExtensionMethods native declaration : :282</i>
         */
        NSString stringWithContentsOfFile_encoding_error(String path, org.rococoa.cocoa.foundation.NSUInteger enc, org.rococoa.ObjCObjectByReference error);

        /**
         * Original signature : <code>stringWithContentsOfURL(NSURL*, NSStringEncoding*, NSError**)</code><br>
         * <i>from NSStringExtensionMethods native declaration : :288</i>
         */
        NSString stringWithContentsOfURL_usedEncoding_error(org.rococoa.cocoa.foundation.NSURL url, com.sun.jna.ptr.LongByReference enc, org.rococoa.ObjCObjectByReference error);

        /**
         * Original signature : <code>stringWithContentsOfFile(NSString*, NSStringEncoding*, NSError**)</code><br>
         * <i>from NSStringExtensionMethods native declaration : :289</i>
         */
        NSString stringWithContentsOfFile_usedEncoding_error(String path, com.sun.jna.ptr.LongByReference enc, org.rococoa.ObjCObjectByReference error);

        /**
         * Original signature : <code>stringWithContentsOfFile(NSString*)</code><br>
         * <i>from NSStringDeprecated native declaration : :358</i>
         */
        NSString stringWithContentsOfFile(String path);

        /**
         * Original signature : <code>stringWithContentsOfURL(NSURL*)</code><br>
         * <i>from NSStringDeprecated native declaration : :359</i>
         */
        NSString stringWithContentsOfURL(org.rococoa.cocoa.foundation.NSURL url);

        /**
         * Original signature : <code>stringWithCString(const char*, NSUInteger)</code><br>
         * <i>from NSStringDeprecated native declaration : :364</i>
         */
        NSString stringWithCString_length(com.sun.jna.Pointer bytes, org.rococoa.cocoa.foundation.NSUInteger length);

        /**
         * Original signature : <code>stringWithCString(const char*)</code><br>
         * <i>from NSStringDeprecated native declaration : :365</i>
         */
        NSString stringWithCString(com.sun.jna.Pointer bytes);
    }














    /**
     * Original signature : <code>NSString* stringByAppendingFormat(NSString*, null)</code><br>
     * <i>from NSStringExtensionMethods native declaration : :137</i>
     */
    public abstract NSString stringByAppendingFormat(NSString format, NSObject... varargs);







    /**
     * Original signature : <code>NSArray* componentsSeparatedByString(NSString*)</code><br>
     * <i>from NSStringExtensionMethods native declaration : :150</i>
     */
    public abstract NSArray componentsSeparatedByString(String separator);

    /**
     * Original signature : <code>NSArray* componentsSeparatedByCharactersInSet(NSCharacterSet*)</code><br>
     * <i>from NSStringExtensionMethods native declaration : :152</i>
     */
    public abstract NSArray componentsSeparatedByCharactersInSet(org.rococoa.cocoa.foundation.NSCharacterSet separator);










    /**
     * Original signature : <code>NSData* dataUsingEncoding(NSStringEncoding, BOOL)</code><br>
     * External representation<br>
     * <i>from NSStringExtensionMethods native declaration : :183</i>
     */
    public abstract NSData dataUsingEncoding_allowLossyConversion(NSUInteger encoding, boolean lossy);

    /**
     * Original signature : <code>NSData* dataUsingEncoding(NSStringEncoding)</code><br>
     * External representation<br>
     * <i>from NSStringExtensionMethods native declaration : :184</i>
     */
    public abstract NSData dataUsingEncoding(NSUInteger encoding);










    /**
     * In general creation methods in NSString do not apply to subclassers, as subclassers are assumed to provide their own init methods which create the string in the way the subclass wishes.  Designated initializers of NSString are thus init and initWithCoder:.<br>
     * Original signature : <code>init()</code><br>
     * <i>from NSStringExtensionMethods native declaration : :251</i>
     */
    public abstract NSString init();

    /**
     * Original signature : <code>initWithCharactersNoCopy(unichar*, NSUInteger, BOOL)</code><br>
     * "NoCopy" is a hint<br>
     * <i>from NSStringExtensionMethods native declaration : :252</i>
     */
    public abstract NSString initWithCharactersNoCopy_length_freeWhenDone(com.sun.jna.ptr.ShortByReference characters, org.rococoa.cocoa.foundation.NSUInteger length, boolean freeBuffer);

    /**
     * Original signature : <code>initWithCharacters(const unichar*, NSUInteger)</code><br>
     * <i>from NSStringExtensionMethods native declaration : :253</i>
     */
    public abstract NSString initWithCharacters_length(com.sun.jna.ptr.ShortByReference characters, org.rococoa.cocoa.foundation.NSUInteger length);

    /**
     * Original signature : <code>initWithUTF8String(const char*)</code><br>
     * <i>from NSStringExtensionMethods native declaration : :254</i>
     */
    public abstract NSString initWithUTF8String(com.sun.jna.Pointer nullTerminatedCString);

    /**
     * Original signature : <code>initWithString(NSString*)</code><br>
     * <i>from NSStringExtensionMethods native declaration : :255</i>
     */
    public abstract NSString initWithString(String aString);

    /**
     * Original signature : <code>initWithFormat(NSString*, null)</code><br>
     * <i>from NSStringExtensionMethods native declaration : :256</i>
     */
    public abstract NSString initWithFormat(String format, NSObject... varargs);
    /**
     * <i>from NSStringExtensionMethods native declaration : :257</i><br>
     * Conversion Error : /// Original signature : <code>initWithFormat(NSString*, null)</code><br>
     * - (null)initWithFormat:(NSString*)format arguments:(null)argList; (Argument argList cannot be converted)
     */
    /**
     * <i>from NSStringExtensionMethods native declaration : :258</i><br>
     * Conversion Error : /// Original signature : <code>initWithFormat(NSString*, null, null)</code><br>
     * - (null)initWithFormat:(NSString*)format locale:(null)locale, ...; (Argument locale cannot be converted)
     */
    /**
     * <i>from NSStringExtensionMethods native declaration : :259</i><br>
     * Conversion Error : /// Original signature : <code>initWithFormat(NSString*, null, null)</code><br>
     * - (null)initWithFormat:(NSString*)format locale:(null)locale arguments:(null)argList; (Argument locale cannot be converted)
     */
    /**
     * Original signature : <code>initWithData(NSData*, NSStringEncoding)</code><br>
     * <i>from NSStringExtensionMethods native declaration : :260</i>
     */
    public abstract NSString initWithData_encoding(org.rococoa.cocoa.foundation.NSData data, org.rococoa.cocoa.foundation.NSUInteger encoding);

    /**
     * Original signature : <code>initWithBytes(const void*, NSUInteger, NSStringEncoding)</code><br>
     * <i>from NSStringExtensionMethods native declaration : :261</i>
     */
    public abstract NSString initWithBytes_length_encoding(com.sun.jna.Pointer bytes, NSUInteger len, NSUInteger encoding);

    /**
     * Original signature : <code>initWithBytesNoCopy(void*, NSUInteger, NSStringEncoding, BOOL)</code><br>
     * "NoCopy" is a hint<br>
     * <i>from NSStringExtensionMethods native declaration : :263</i>
     */
    public abstract NSString initWithBytesNoCopy_length_encoding_freeWhenDone(com.sun.jna.Pointer bytes, NSUInteger len, NSUInteger encoding, boolean freeBuffer);

    /**
     * Original signature : <code>initWithCString(const char*, NSStringEncoding)</code><br>
     * <i>from NSStringExtensionMethods native declaration : :274</i>
     */
    public abstract NSString initWithCString_encoding(com.sun.jna.Pointer nullTerminatedCString, org.rococoa.cocoa.foundation.NSUInteger encoding);

    /**
     * These use the specified encoding.  If nil is returned, the optional error return indicates problem that was encountered (for instance, file system or encoding errors).<br>
     * Original signature : <code>initWithContentsOfURL(NSURL*, NSStringEncoding, NSError**)</code><br>
     * <i>from NSStringExtensionMethods native declaration : :279</i>
     */
    public abstract NSString initWithContentsOfURL_encoding_error(org.rococoa.cocoa.foundation.NSURL url, org.rococoa.cocoa.foundation.NSUInteger enc, org.rococoa.ObjCObjectByReference error);

    /**
     * Original signature : <code>initWithContentsOfFile(NSString*, NSStringEncoding, NSError**)</code><br>
     * <i>from NSStringExtensionMethods native declaration : :280</i>
     */
    public abstract NSString initWithContentsOfFile_encoding_error(String path, org.rococoa.cocoa.foundation.NSUInteger enc, org.rococoa.ObjCObjectByReference error);

    /**
     * These try to determine the encoding, and return the encoding which was used.  Note that these methods might get "smarter" in subsequent releases of the system, and use additional techniques for recognizing encodings. If nil is returned, the optional error return indicates problem that was encountered (for instance, file system or encoding errors).<br>
     * Original signature : <code>initWithContentsOfURL(NSURL*, NSStringEncoding*, NSError**)</code><br>
     * <i>from NSStringExtensionMethods native declaration : :286</i>
     */
    public abstract NSString initWithContentsOfURL_usedEncoding_error(org.rococoa.cocoa.foundation.NSURL url, com.sun.jna.ptr.LongByReference enc, org.rococoa.ObjCObjectByReference error);

    /**
     * Original signature : <code>initWithContentsOfFile(NSString*, NSStringEncoding*, NSError**)</code><br>
     * <i>from NSStringExtensionMethods native declaration : :287</i>
     */
    public abstract NSString initWithContentsOfFile_usedEncoding_error(String path, com.sun.jna.ptr.LongByReference enc, org.rococoa.ObjCObjectByReference error);




    /**
     * Original signature : <code>NSDictionary* propertyListFromStringsFileFormat()</code><br>
     * <i>from NSExtendedStringPropertyListParsing native declaration : :336</i>
     */
    public abstract NSDictionary propertyListFromStringsFileFormat();







    /**
     * Original signature : <code>initWithContentsOfFile(NSString*)</code><br>
     * <i>from NSStringDeprecated native declaration : :356</i>
     */
    public abstract NSString initWithContentsOfFile(String path);

    /**
     * Original signature : <code>initWithContentsOfURL(NSURL*)</code><br>
     * <i>from NSStringDeprecated native declaration : :357</i>
     */
    public abstract NSString initWithContentsOfURL(org.rococoa.cocoa.foundation.NSURL url);

    /**
     * Original signature : <code>initWithCStringNoCopy(char*, NSUInteger, BOOL)</code><br>
     * <i>from NSStringDeprecated native declaration : :361</i>
     */
    public abstract NSString initWithCStringNoCopy_length_freeWhenDone(com.sun.jna.Pointer bytes, org.rococoa.cocoa.foundation.NSUInteger length, boolean freeBuffer);

    /**
     * Original signature : <code>initWithCString(const char*, NSUInteger)</code><br>
     * <i>from NSStringDeprecated native declaration : :362</i>
     */
    public abstract NSString initWithCString_length(com.sun.jna.Pointer bytes, org.rococoa.cocoa.foundation.NSUInteger length);

    /**
     * Original signature : <code>initWithCString(const char*)</code><br>
     * <i>from NSStringDeprecated native declaration : :363</i>
     */
    public abstract NSString initWithCString(com.sun.jna.Pointer bytes);

    /**
     * Original signature : <code>NSArray* pathComponents()</code><br>
     * <i>native declaration : :20</i>
     */
    public abstract NSArray pathComponents();












    /**
     * Original signature : <code>NSArray* stringsByAppendingPaths(NSArray*)</code><br>
     * <i>native declaration : :39</i>
     */
    public abstract NSArray stringsByAppendingPaths(org.rococoa.cocoa.foundation.NSArray paths);
    /**
     * Original signature : <code>NSUInteger completePathIntoString(NSString**, BOOL, NSArray**, NSArray*)</code><br>
     * <i>native declaration : :41</i>
     */
}

