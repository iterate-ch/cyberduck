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
import org.rococoa.cocoa.foundation.NSUInteger;

/// <i>native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:13</i>
public abstract class NSSet extends org.rococoa.cocoa.foundation.NSSet {

    public interface _Class extends org.rococoa.cocoa.foundation.NSSet._Class {
        /**
         * Original signature : <code>set()</code><br>
         * <i>from NSSetCreation native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:43</i>
         */
        NSSet set();
        /**
         * <i>from NSSetCreation native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:44</i><br>
         * Conversion Error : /// Original signature : <code>setWithObject(null)</code><br>
         * + (null)setWithObject:(null)object; (Argument object cannot be converted)
         */
        /**
         * Original signature : <code>setWithObjects(id*, NSUInteger)</code><br>
         * <i>from NSSetCreation native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:45</i>
         */
        NSSet setWithObjects_count(org.rococoa.ObjCObjectByReference objects, org.rococoa.cocoa.foundation.NSUInteger cnt);

        /**
         * Original signature : <code>id setWithObjects(id, null)</code><br>
         * <i>from NSSetCreation native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:46</i>
         */
        NSSet setWithObjects(NSObject firstObj, NSObject... varargs);

        /**
         * Original signature : <code>id setWithSet(NSSet*)</code><br>
         * <i>from NSSetCreation native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:47</i>
         */
        NSSet setWithSet(org.rococoa.cocoa.foundation.NSSet set);

        /**
         * Original signature : <code>id setWithArray(NSArray*)</code><br>
         * <i>from NSSetCreation native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:48</i>
         */
        NSSet setWithArray(org.rococoa.cocoa.foundation.NSArray array);
    }

    /**
     * <i>native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:16</i><br>
     * Conversion Error : /// Original signature : <code>member(null)</code><br>
     * - (null)member:(null)object; (Argument object cannot be converted)
     */
    /**
     * Original signature : <code>NSEnumerator* objectEnumerator()</code><br>
     * <i>native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:17</i>
     */
    public abstract NSEnumerator objectEnumerator();

    /**
     * Original signature : <code>NSArray* allObjects()</code><br>
     * <i>from NSExtendedSet native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:23</i>
     */
    public abstract NSArray allObjects();



    /**
     * <i>from NSExtendedSet native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:32</i><br>
     * Conversion Error : /// Original signature : <code>void makeObjectsPerformSelector(null)</code><br>
     * - (void)makeObjectsPerformSelector:(null)aSelector; (Argument aSelector cannot be converted)
     */
    /**
     * <i>from NSExtendedSet native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:33</i><br>
     * Conversion Error : /// Original signature : <code>void makeObjectsPerformSelector(null, null)</code><br>
     * - (void)makeObjectsPerformSelector:(null)aSelector withObject:(null)argument; (Argument aSelector cannot be converted)
     */
    /**
     * <i>from NSExtendedSet native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:35</i><br>
     * Conversion Error : /// Original signature : <code>NSSet* setByAddingObject(null)</code><br>
     * - (NSSet*)setByAddingObject:(null)anObject; (Argument anObject cannot be converted)
     */
    /**
     * Original signature : <code>NSSet* setByAddingObjectsFromSet(NSSet*)</code><br>
     * <i>from NSExtendedSet native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:36</i>
     */
    public abstract NSSet setByAddingObjectsFromSet(org.rococoa.cocoa.foundation.NSSet other);

    /**
     * Original signature : <code>NSSet* setByAddingObjectsFromArray(NSArray*)</code><br>
     * <i>from NSExtendedSet native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:37</i>
     */
    public abstract NSSet setByAddingObjectsFromArray(org.rococoa.cocoa.foundation.NSArray other);

    /**
     * Original signature : <code>id initWithObjects(id*, NSUInteger)</code><br>
     * <i>from NSSetCreation native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:50</i>
     */
    public abstract NSSet initWithObjects_count(org.rococoa.ObjCObjectByReference objects, org.rococoa.cocoa.foundation.NSUInteger cnt);

    /**
     * Original signature : <code>id initWithObjects(id, null)</code><br>
     * <i>from NSSetCreation native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:51</i>
     */
    public abstract NSSet initWithObjects(NSObject firstObj, NSObject... varargs);

    /**
     * Original signature : <code>id initWithSet(NSSet*)</code><br>
     * <i>from NSSetCreation native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:52</i>
     */
    public abstract NSSet initWithSet(org.rococoa.cocoa.foundation.NSSet set);

    /**
     * Original signature : <code>id initWithSet(NSSet*, BOOL)</code><br>
     * <i>from NSSetCreation native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:53</i>
     */
    public abstract NSSet initWithSet_copyItems(org.rococoa.cocoa.foundation.NSSet set, boolean flag);

    /**
     * Original signature : <code>id initWithArray(NSArray*)</code><br>
     * <i>from NSSetCreation native declaration : /System/Library/Frameworks/Foundation.framework/Headers/NSSet.h:54</i>
     */
    public abstract NSSet initWithArray(org.rococoa.cocoa.foundation.NSArray array);


}
