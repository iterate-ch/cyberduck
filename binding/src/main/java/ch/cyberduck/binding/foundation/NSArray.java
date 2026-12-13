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

import org.rococoa.cocoa.foundation.NSEnumerator;
import org.rococoa.cocoa.foundation.NSObject;
import org.rococoa.ObjCClass;
import org.rococoa.ObjCObjectByReference;
import org.rococoa.Rococoa;
import org.rococoa.cocoa.foundation.NSUInteger;

/// <i>native declaration : :14</i>
public abstract class NSArray extends org.rococoa.cocoa.foundation.NSArray {
    public static final _Class CLASS = Rococoa.createClass("NSArray", _Class.class);

    public static NSArray array() {
        return CLASS.array();
    }

    public static NSArray arrayWithContentsOfFile(String path) {
        return CLASS.arrayWithContentsOfFile(path);
    }

    public static NSArray arrayWithContentsOfURL(NSURL url) {
        return CLASS.arrayWithContentsOfURL(url);
    }

    public static NSArray arrayWithObject(NSObject anObject) {
        return CLASS.arrayWithObject(anObject.id());
    }

    public static NSArray arrayWithObject(String anObject) {
        return CLASS.arrayWithObject(NSString.stringWithString(anObject).id());
    }

    public static NSArray arrayWithObjects(NSObject... arrayWithObjects) {
        return CLASS.arrayWithObjects(arrayWithObjects);
    }

    public static NSArray arrayWithObjects(String... arrayWithObjects) {
        return CLASS.arrayWithObjects(arrayWithObjects);
    }

    public interface _Class extends org.rococoa.cocoa.foundation.NSArray._Class {
        /**
         * Original signature : <code>id array()</code><br>
         * <i>from NSArrayCreation native declaration : :60</i>
         */
        NSArray array();

        /**
         * Original signature : <code>id arrayWithObject(id)</code><br>
         * <i>from NSArrayCreation native declaration : :61</i>
         */
        NSArray arrayWithObject(org.rococoa.ID anObject);


        /**
         * Original signature : <code>id arrayWithObjects(const id*, NSUInteger)</code><br>
         * <i>from NSArrayCreation native declaration : :62</i>
         */
        NSArray arrayWithObjects_count(org.rococoa.ObjCObjectByReference objects, org.rococoa.cocoa.foundation.NSUInteger cnt);

        /**
         * Original signature : <code>id arrayWithObjects(id, null)</code><br>
         * <i>from NSArrayCreation native declaration : :63</i>
         */
        NSArray arrayWithObjects(NSObject... varargs);

        NSArray arrayWithObjects(String... varargs);

        /**
         * Original signature : <code>id arrayWithArray(NSArray*)</code><br>
         * <i>from NSArrayCreation native declaration : :64</i>
         */
        NSArray arrayWithArray(org.rococoa.cocoa.foundation.NSArray array);

        /**
         * Original signature : <code>id arrayWithContentsOfFile(NSString*)</code><br>
         * <i>from NSArrayCreation native declaration : :71</i>
         */
        NSArray arrayWithContentsOfFile(String path);

        /**
         * Original signature : <code>id arrayWithContentsOfURL(NSURL*)</code><br>
         * <i>from NSArrayCreation native declaration : :72</i>
         */
        NSArray arrayWithContentsOfURL(org.rococoa.cocoa.foundation.NSURL url);
    }

    public abstract NSArray init();



    /**
     * <i>from NSExtendedArray native declaration : :23</i><br>
     * Conversion Error : /// Original signature : <code>NSArray* arrayByAddingObject(null)</code><br>
     * - (NSArray*)arrayByAddingObject:(null)anObject; (Argument anObject cannot be converted)
     */
    /**
     * Original signature : <code>NSArray* arrayByAddingObjectsFromArray(NSArray*)</code><br>
     * <i>from NSExtendedArray native declaration : :24</i>
     */
    public abstract NSArray arrayByAddingObjectsFromArray(org.rococoa.cocoa.foundation.NSArray otherArray);




    /**
     * Original signature : <code>NSEnumerator* objectEnumerator()</code><br>
     * <i>from NSExtendedArray native declaration : :39</i>
     */
    public abstract NSEnumerator objectEnumerator();

    /**
     * Original signature : <code>NSEnumerator* reverseObjectEnumerator()</code><br>
     * <i>from NSExtendedArray native declaration : :40</i>
     */
    public abstract NSEnumerator reverseObjectEnumerator();

    /**
     * Original signature : <code>NSData* sortedArrayHint()</code><br>
     * <i>from NSExtendedArray native declaration : :41</i>
     */
    public abstract NSData sortedArrayHint();


    public boolean writeToFile(String path) {
        return this.writeToFile_atomically(path, true);
    }


    public boolean writeToURL(NSURL url) {
        return this.writeToURL_atomically(url, true);
    }

    /**
     * <i>from NSExtendedArray native declaration : :49</i><br>
     * Conversion Error : /// Original signature : <code>void makeObjectsPerformSelector(null)</code><br>
     * - (void)makeObjectsPerformSelector:(null)aSelector; (Argument aSelector cannot be converted)
     */
    /**
     * <i>from NSExtendedArray native declaration : :50</i><br>
     * Conversion Error : /// Original signature : <code>void makeObjectsPerformSelector(null, id)</code><br>
     * - (void)makeObjectsPerformSelector:(null)aSelector withObject:(id)argument; (Argument aSelector cannot be converted)
     */
    /**
     * Original signature : <code>NSArray* objectsAtIndexes(NSIndexSet*)</code><br>
     * <i>from NSExtendedArray native declaration : :53</i>
     */
    public abstract NSArray objectsAtIndexes(org.rococoa.cocoa.foundation.NSIndexSet indexes);

    /**
     * Original signature : <code>id initWithObjects(const id*, NSUInteger)</code><br>
     * <i>from NSArrayCreation native declaration : :66</i>
     */
    public abstract NSArray initWithObjects_count(ObjCObjectByReference objects, NSUInteger cnt);

    /**
     * Original signature : <code>id initWithObjects(id, null)</code><br>
     * <i>from NSArrayCreation native declaration : :67</i>
     */
    public abstract NSArray initWithObjects(NSObject... varargs);

    public abstract NSArray initWithObjects(String... varargs);

    /**
     * Original signature : <code>id initWithArray(NSArray*)</code><br>
     * <i>from NSArrayCreation native declaration : :68</i>
     */
    public abstract NSArray initWithArray(org.rococoa.cocoa.foundation.NSArray array);

    /**
     * Original signature : <code>id initWithArray(NSArray*, BOOL)</code><br>
     * <i>from NSArrayCreation native declaration : :69</i>
     */
    public abstract NSArray initWithArray_copyItems(org.rococoa.cocoa.foundation.NSArray array, boolean flag);

    /**
     * Original signature : <code>id initWithContentsOfFile(NSString*)</code><br>
     * <i>from NSArrayCreation native declaration : :73</i>
     */
    public abstract NSArray initWithContentsOfFile(String path);

    /**
     * Original signature : <code>id initWithContentsOfURL(NSURL*)</code><br>
     * <i>from NSArrayCreation native declaration : :74</i>
     */
    public abstract NSArray initWithContentsOfURL(org.rococoa.cocoa.foundation.NSURL url);
}
