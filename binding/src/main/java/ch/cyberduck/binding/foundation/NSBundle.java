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

/// <i>native declaration : :12</i>
public abstract class NSBundle extends org.rococoa.cocoa.foundation.NSBundle {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSBundle", _Class.class);

    private static NSBundle mainBundle = null;

    public static NSBundle mainBundle() {
        if(null == mainBundle) {
            mainBundle = CLASS.mainBundle();
        }
        return mainBundle;
    }

    public static NSArray allBundles() {
        return CLASS.allBundles();
    }

    public static boolean loadNibNamed(String nibName, org.rococoa.ID owner) {
        return CLASS.loadNibNamed_owner(nibName, owner);
    }

    public static NSBundle bundleWithPath(String path) {
        return CLASS.bundleWithPath(path);
    }


    public interface _Class extends org.rococoa.cocoa.foundation.NSBundle._Class {
        /**
         * Original signature : <code>NSBundle* mainBundle)</code><br>
         * <i>native declaration : :24</i>
         */
        NSBundle mainBundle();

        /**
         * Original signature : <code>NSBundle* bundleWithPath(String*)</code><br>
         * <i>native declaration : :25</i>
         */
        NSBundle bundleWithPath(String path1);

        /**
         * Original signature : <code>NSBundle* bundleWithIdentifier(String*)</code><br>
         * <i>native declaration : :29</i>
         */
        NSBundle bundleWithIdentifier(String identifier1);

        /**
         * Original signature : <code>NSArray* allBundles)</code><br>
         * <i>native declaration : :31</i>
         */
        NSArray allBundles();

        /**
         * Original signature : <code>NSArray* allFrameworks)</code><br>
         * <i>native declaration : :32</i>
         */
        NSArray allFrameworks();


        /**
         * Original signature : <code>NSArray* pathsForResourcesOfType(String*, String*)</code><br>
         * <i>native declaration : :67</i>
         */
        NSArray pathsForResourcesOfType_inDirectory(String ext1, String bundlePath2);

        /**
         * Original signature : <code>NSArray* preferredLocalizationsFromArray(NSArray*)</code><br>
         * <i>native declaration : :85</i>
         */
        NSArray preferredLocalizationsFromArray(org.rococoa.cocoa.foundation.NSArray localizationsArray);

        /**
         * Original signature : <code>NSArray* preferredLocalizationsFromArray(NSArray*, NSArray*)</code><br>
         * <i>native declaration : :87</i>
         */
        NSArray preferredLocalizationsFromArray_forPreferences(org.rococoa.cocoa.foundation.NSArray localizationsArray, org.rococoa.cocoa.foundation.NSArray preferencesArray);

        boolean loadNibNamed_owner(String nibName, org.rococoa.ID owner);
    }

    /**
     * Original signature : <code>id initWithPath(String*)</code><br>
     * <i>native declaration : :26</i>
     */
    public abstract NSBundle initWithPath(String path1);






    /**
     * Use this app bundle property to locate the app receipt if it's present; this property is nil if the receipt isn’t present.
     *
     * @return The file URL for the bundle’s App Store receipt.
     */
    public abstract NSURL appStoreReceiptURL();












    /**
     * Original signature : <code>NSArray* pathsForResourcesOfType(String*, String*, String*)</code><br>
     * <i>native declaration : :69</i>
     */
    public abstract NSArray pathsForResourcesOfType_inDirectory_forLocalization(String ext1, String subpath2, String localizationName3);

    public String localizedString(String key, String tableName) {
        return localizedStringForKey_value_table(key, key, tableName);
    }


    /**
     * Original signature : <code>NSDictionary* infoDictionary)</code><br>
     * <i>native declaration : :73</i>
     */
    public abstract NSDictionary infoDictionary();

    /**
     * Original signature : <code>NSDictionary* localizedInfoDictionary)</code><br>
     * <i>native declaration : :75</i>
     */
    public abstract NSDictionary localizedInfoDictionary();


    /**
     * Original signature : <code>NSArray* localizations)</code><br>
     * <i>native declaration : :79</i>
     */
    public abstract NSArray localizations();

    /**
     * Original signature : <code>NSArray* preferredLocalizations)</code><br>
     * <i>native declaration : :80</i>
     */
    public abstract NSArray preferredLocalizations();

}
