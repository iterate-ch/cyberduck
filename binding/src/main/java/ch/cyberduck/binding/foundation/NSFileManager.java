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
import org.rococoa.ObjCClass;
import org.rococoa.ObjCObjectByReference;
import org.rococoa.cocoa.foundation.NSUInteger;

/// <i>native declaration : :12</i>
public abstract class NSFileManager extends org.rococoa.cocoa.foundation.NSFileManager {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSFileManager", _Class.class);

    public static NSFileManager defaultManager() {
        return CLASS.defaultManager();
    }

    public static final String NSFileType = "NSFileType";
    public static final String NSFileTypeDirectory = "NSFileTypeDirectory";
    public static final String NSFileTypeRegular = "NSFileTypeRegular";
    public static final String NSFileTypeSymbolicLink = "NSFileTypeSymbolicLink";
    public static final String NSFileTypeSocket = "NSFileTypeSocket";
    public static final String NSFileTypeCharacterSpecial = "NSFileTypeCharacterSpecial";
    public static final String NSFileTypeBlockSpecial = "NSFileTypeBlockSpecial";
    public static final String NSFileTypeUnknown = "NSFileTypeUnknown";
    public static final String NSFileSize = "NSFileSize";
    public static final String NSFileModificationDate = "NSFileModificationDate";
    public static final String NSFileReferenceCount = "NSFileReferenceCount";
    public static final String NSFileDeviceIdentifier = "NSFileDeviceIdentifier";
    public static final String NSFileOwnerAccountName = "NSFileOwnerAccountName";
    public static final String NSFileGroupOwnerAccountName = "NSFileGroupOwnerAccountName";
    public static final String NSFilePosixPermissions = "NSFilePosixPermissions";
    public static final String NSFileSystemNumber = "NSFileSystemNumber";
    public static final String NSFileSystemFileNumber = "NSFileSystemFileNumber";
    public static final String NSFileExtensionHidden = "NSFileExtensionHidden";
    public static final String NSFileHFSCreatorCode = "NSFileHFSCreatorCode";
    public static final String NSFileHFSTypeCode = "NSFileHFSTypeCode";
    public static final String NSFileImmutable = "NSFileImmutable";
    public static final String NSFileAppendOnly = "NSFileAppendOnly";
    public static final String NSFileCreationDate = "NSFileCreationDate";
    public static final String NSFileOwnerAccountID = "NSFileOwnerAccountID";
    public static final String NSFileGroupOwnerAccountID = "NSFileGroupOwnerAccountID";
    public static final String NSFileSystemSize = "NSFileSystemSize";
    public static final String NSFileSystemFreeSize = "NSFileSystemFreeSize";
    public static final String NSFileSystemNodes = "NSFileSystemNodes";
    public static final String NSFileSystemFreeNodes = "NSFileSystemFreeNodes";

    public interface _Class extends org.rococoa.cocoa.foundation.NSFileManager._Class {
        /**
         * Returns the default singleton CLASS.<br> Original signature : <code>NSFileManager*
         * defaultManager()</code><br>
         * <i>native declaration : :16</i>
         */
        NSFileManager defaultManager();
    }



    /**
     * -mountedVolumeURLsIncludingResourceValuesForKeys:options: returns an NSArray of NSURLs locating the mounted
     * volumes available on the computer. The property keys that can be requested are available in
     * <Foundation/NSURL.h>.<br> Original signature : <code>-(NSArray*)mountedVolumeURLsIncludingResourceValuesForKeys:(NSArray*)
     * options:(NSVolumeEnumerationOptions)</code><br>
     * <i>native declaration : NSFileManager.h:69</i>
     */
    public abstract NSArray mountedVolumeURLsIncludingResourceValuesForKeys_options(org.rococoa.cocoa.foundation.NSArray propertyKeys, org.rococoa.cocoa.foundation.NSUInteger options);

    /**
     * -contentsOfDirectoryAtURL:includingPropertiesForKeys:options:error: returns an NSArray of NSURLs identifying the
     * the directory entries. If this method returns nil, an NSError will be returned by reference in the 'error'
     * parameter. If the directory contains no entries, this method will return the empty array. When an array is
     * specified for the 'keys' parameter, the specified property values will be pre-fetched and cached with each
     * enumerated URL.<br> This method always does a shallow enumeration of the specified directory (i.e. it always acts
     * as if NSDirectoryEnumerationSkipsSubdirectoryDescendants has been specified). If you need to perform a deep
     * enumeration, use +[NSFileManager enumeratorAtURL:includingPropertiesForKeys:options:errorHandler:].<br> If you
     * wish to only receive the URLs and no other attributes, then pass '0' for 'options' and an empty NSArray
     * ('[NSArray array]') for 'keys'. If you wish to have the property caches of the vended URLs pre-populated with a
     * default set of attributes, then pass '0' for 'options' and 'nil' for 'keys'.<br> Original signature :
     * <code>-(NSArray*)contentsOfDirectoryAtURL:(NSURL*) includingPropertiesForKeys:(NSArray*)
     * options:(NSDirectoryEnumerationOptions) error:(NSError**)</code><br>
     * <i>native declaration : NSFileManager.h:77</i>
     */
    public abstract NSArray contentsOfDirectoryAtURL_includingPropertiesForKeys_options_error(org.rococoa.cocoa.foundation.NSURL url, org.rococoa.cocoa.foundation.NSArray keys, org.rococoa.cocoa.foundation.NSUInteger mask, org.rococoa.ObjCObjectByReference error);



    /**
     * contentsOfDirectoryAtPath:error: returns an NSArray of Strings representing the filenames of the items in the
     * directory. If this method returns 'nil', an NSError will be returned by reference in the 'error' parameter. If
     * the directory contains no items, this method will return the empty array.<br> This method replaces
     * directoryContentsAtPath:<br> Original signature : <code>-(NSArray*)contentsOfDirectoryAtPath:(String*)
     * error:(NSError**)</code><br>
     * <i>native declaration : NSFileManager.h:113</i>
     */
    public abstract NSArray contentsOfDirectoryAtPath_error(String path, ObjCObjectByReference error);

    /**
     * subpathsOfDirectoryAtPath:error: returns an NSArray of Strings represeting the filenames of the items in the
     * specified directory and all its subdirectories recursively. If this method returns 'nil', an NSError will be
     * returned by reference in the 'error' parameter. If the directory contains no items, this method will return the
     * empty array.<br> This method replaces subpathsAtPath:<br> Original signature :
     * <code>-(NSArray*)subpathsOfDirectoryAtPath:(String*) error:(NSError**)</code><br>
     * <i>native declaration : NSFileManager.h:119</i>
     */
    public abstract NSArray subpathsOfDirectoryAtPath_error(String path, ObjCObjectByReference error);

    /**
     * attributesOfItemAtPath:error: returns an NSDictionary of key/value pairs containing the attributes of the item
     * (file, directory, symlink, etc.) at the path in question. If this method returns 'nil', an NSError will be
     * returned by reference in the 'error' parameter. This method does not traverse a terminal symlink.<br> This method
     * replaces fileAttributesAtPath:traverseLink:.<br> Original signature : <code>-(NSDictionary*)attributesOfItemAtPath:(String*)
     * error:(NSError**)</code><br>
     * <i>native declaration : NSFileManager.h:125</i>
     */
    public abstract NSDictionary attributesOfItemAtPath_error(String path, ObjCObjectByReference error);

    /**
     * attributesOfFileSystemForPath:error: returns an NSDictionary of key/value pairs containing the attributes of the
     * filesystem containing the provided path. If this method returns 'nil', an NSError will be returned by reference
     * in the 'error' parameter. This method does not traverse a terminal symlink.<br> This method replaces
     * fileSystemAttributesAtPath:.<br> Original signature : <code>-(NSDictionary*)attributesOfFileSystemForPath:(String*)
     * error:(NSError**)</code><br>
     * <i>native declaration : NSFileManager.h:131</i>
     */
    public abstract NSDictionary attributesOfFileSystemForPath_error(String path, ObjCObjectByReference error);











    /**
     * The following methods are deprecated on Mac OS X 10.5. Their URL-based and/or error-returning replacements are
     * listed above.<br> Original signature : <code>-(NSDictionary*)fileAttributesAtPath:(String*)
     * traverseLink:(BOOL)</code><br>
     * <i>native declaration : NSFileManager.h:163</i>
     */
    public abstract NSDictionary fileAttributesAtPath_traverseLink(String path, boolean yorn);


    /**
     * Original signature : <code>-(NSArray*)directoryContentsAtPath:(String*)</code><br>
     * <i>native declaration : NSFileManager.h:165</i>
     */
    public abstract NSArray directoryContentsAtPath(String path);

    /**
     * Original signature : <code>-(NSDictionary*)fileSystemAttributesAtPath:(String*)</code><br>
     * <i>native declaration : NSFileManager.h:166</i>
     */
    public abstract NSDictionary fileSystemAttributesAtPath(String path);


















    /**
     * componentsToDisplayForPath: returns an NSArray of display names for the path provided. Localization will occur as
     * in displayNameAtPath: above. This array cannot and should not be reassembled into an usable filesystem path for
     * any kind of access.<br> Original signature : <code>-(NSArray*)componentsToDisplayForPath:(String*)</code><br>
     * <i>native declaration : NSFileManager.h:203</i>
     */
    public abstract NSArray componentsToDisplayForPath(String path);

    /**
     * subpathsAtPath: returns an NSArray of all contents and subpaths recursively from the provided path. This may be
     * very expensive to compute for deep filesystem hierarchies, and should probably be avoided.<br> Original signature
     * : <code>-(NSArray*)subpathsAtPath:(String*)</code><br>
     * <i>native declaration : NSFileManager.h:220</i>
     */
    public abstract NSArray subpathsAtPath(String path);

    /**
     * These methods are provided here for compatibility. The corresponding methods on NSData which return NSErrors
     * should be regarded as the primary method of creating a file from an NSData or retrieving the contents of a file
     * as an NSData.<br> Original signature : <code>-(NSData*)contentsAtPath:(String*)</code><br>
     * <i>native declaration : NSFileManager.h:224</i>
     */
    public abstract NSData contentsAtPath(String path);




    /// <i>native declaration : NSFileManager.h</i>

    /**
     * As explained in App Sandbox Design Guide, groups of sandboxed apps that need to share files and other information
     * can request a container directory as part of their entitlements. These directories are stored in ~/Library/Group
     * Containers/.
     * <p>
     *
     * @return When called with a valid group identifier, this method returns the location of that directory as a n
     * NSURL object. This method also creates the directory if it does not yet exist.
     */
    public abstract NSURL containerURLForSecurityApplicationGroupIdentifier(String groupIdentifier);

}
