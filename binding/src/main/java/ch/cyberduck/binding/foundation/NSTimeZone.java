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
import org.rococoa.cocoa.foundation.NSInteger;

public abstract class NSTimeZone extends org.rococoa.cocoa.foundation.NSTimeZone {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSTimeZone", _Class.class);

    public static NSTimeZone defaultTimeZone() {
        return CLASS.defaultTimeZone();
    }

    public static NSTimeZone systemTimeZone() {
        return CLASS.systemTimeZone();
    }

    public static NSTimeZone timeZoneWithName(final String tzName) {
        return CLASS.timeZoneWithName(tzName);
    }

    public interface _Class extends org.rococoa.cocoa.foundation.NSTimeZone._Class {
        /**
         * Original signature : <code>NSTimeZone* systemTimeZone()</code><br>
         * <i>from NSExtendedTimeZone native declaration : :22</i>
         */
        NSTimeZone systemTimeZone();


        /**
         * Original signature : <code>NSTimeZone* defaultTimeZone()</code><br>
         * <i>from NSExtendedTimeZone native declaration : :25</i>
         */
        NSTimeZone defaultTimeZone();

        NSTimeZone timeZoneWithName(String tzName);


        /**
         * Original signature : <code>NSTimeZone* localTimeZone()</code><br>
         * <i>from NSExtendedTimeZone native declaration : :28</i>
         */
        NSTimeZone localTimeZone();

        /**
         * Original signature : <code>NSArray* knownTimeZoneNames()</code><br>
         * <i>from NSExtendedTimeZone native declaration : :30</i>
         */
        NSArray knownTimeZoneNames();

        /**
         * Original signature : <code>NSDictionary* abbreviationDictionary()</code><br>
         * <i>from NSExtendedTimeZone native declaration : :32</i>
         */
        NSDictionary abbreviationDictionary();
    }


    /**
     * Original signature : <code>NSData* data()</code><br>
     * <i>native declaration : :10</i>
     */
    public abstract NSData data();





    /**
     * Original signature : <code>NSDate* nextDaylightSavingTimeTransitionAfterDate(NSDate*)</code><br>
     * <i>native declaration : :16</i>
     */
    public abstract NSDate nextDaylightSavingTimeTransitionAfterDate(org.rococoa.cocoa.foundation.NSDate aDate);





    /**
     * Original signature : <code>NSDate* nextDaylightSavingTimeTransition()</code><br>
     * after current instant<br>
     * <i>from NSExtendedTimeZone native declaration : :38</i>
     */
    public abstract NSDate nextDaylightSavingTimeTransition();

}
