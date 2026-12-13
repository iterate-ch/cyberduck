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
import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.Selector;

/// <i>native declaration : :29</i>
public abstract class NSNotificationCenter extends org.rococoa.cocoa.foundation.NSNotificationCenter {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSNotificationCenter", _Class.class);

    public interface _Class extends org.rococoa.cocoa.foundation.NSNotificationCenter._Class {
        /**
         * Original signature : <code>defaultCenter()</code><br>
         * <i>native declaration : :36</i>
         */
        NSNotificationCenter defaultCenter();
    }

    public static NSNotificationCenter defaultCenter() {
        return CLASS.defaultCenter();
    }

    public void addObserver(ID notificationObserver, Selector notificationSelector, String notificationName, ID notificationSender) {
        this.addObserver_selector_name_object(notificationObserver, notificationSelector, notificationName, notificationSender);
    }


    /**
     * <i>native declaration : :45</i><br>
     * Conversion Error : /// Original signature : <code>void removeObserver(null, NSString*, null)</code><br>
     * - (void)removeObserver:(null)observer name:(NSString*)aName object:(null)anObject; (Argument observer cannot be converted)
     */
}
