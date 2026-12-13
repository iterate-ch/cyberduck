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
import org.rococoa.cocoa.foundation.NSData;
import org.rococoa.cocoa.foundation.NSInteger;

/// <i>native declaration : :14</i>
public abstract class NSUserDefaults extends org.rococoa.cocoa.foundation.NSUserDefaults {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSUserDefaults", _Class.class);

    public static NSUserDefaults standardUserDefaults() {
        return CLASS.standardUserDefaults();
    }

    public static NSUserDefaults sharedUserDefaults(String group) {
        return CLASS.alloc().initWithSuiteName(group);
    }

    public static void resetStandardUserDefaults() {
        CLASS.resetStandardUserDefaults();
    }

    public interface _Class extends org.rococoa.cocoa.foundation.NSUserDefaults._Class {
        /**
         * Original signature : <code>NSUserDefaults* standardUserDefaults()</code><br>
         * <i>native declaration : :20</i>
         */
        NSUserDefaults standardUserDefaults();


        NSUserDefaults alloc();
    }

    /**
     * Original signature : <code>id init()</code><br>
     * <i>native declaration : :23</i>
     */
    public abstract NSUserDefaults init();

    /**
     * Original signature : <code>id initWithUser(NSString*)</code><br>
     * <i>native declaration : :24</i>
     */
    public abstract NSUserDefaults initWithUser(String username);

    /**
     * Returns an NSUserDefaults object initialized with the defaults for the specified app group.
     */
    public abstract NSUserDefaults initWithSuiteName(String group);


    public void setObjectForKey(NSObject value, String defaultName) {
        this.setObject_forKey(value.id(), defaultName);
    }




    /**
     * Original signature : <code>NSArray* arrayForKey(NSString*)</code><br>
     * <i>native declaration : :31</i>
     */
    public abstract NSArray arrayForKey(String defaultName);

    /**
     * Original signature : <code>NSDictionary* dictionaryForKey(NSString*)</code><br>
     * <i>native declaration : :32</i>
     */
    public abstract NSDictionary dictionaryForKey(String defaultName);

    /**
     * Original signature : <code>NSData* dataForKey(NSString*)</code><br>
     * <i>native declaration : :33</i>
     */
    public abstract NSData dataForKey(String defaultName);

    /**
     * Original signature : <code>NSArray* stringArrayForKey(NSString*)</code><br>
     * <i>native declaration : :34</i>
     */
    public abstract NSArray stringArrayForKey(String defaultName);












    /**
     * Original signature : <code>NSDictionary* dictionaryRepresentation()</code><br>
     * <i>native declaration : :50</i>
     */
    public abstract NSDictionary dictionaryRepresentation();

    /**
     * Original signature : <code>NSArray* volatileDomainNames()</code><br>
     * <i>native declaration : :52</i>
     */
    public abstract NSArray volatileDomainNames();

    /**
     * Original signature : <code>NSDictionary* volatileDomainForName(NSString*)</code><br>
     * <i>native declaration : :53</i>
     */
    public abstract NSDictionary volatileDomainForName(String domainName);



    /**
     * Original signature : <code>NSArray* persistentDomainNames()</code><br>
     * <i>native declaration : :57</i>
     */
    public abstract NSArray persistentDomainNames();

    /**
     * Original signature : <code>NSDictionary* persistentDomainForName(NSString*)</code><br>
     * <i>native declaration : :58</i>
     */
    public abstract NSDictionary persistentDomainForName(String domainName);





}
