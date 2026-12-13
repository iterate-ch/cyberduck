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
import org.rococoa.cocoa.foundation.NSUInteger;

/// <i>native declaration : :10</i>
public abstract class NSDictionary extends org.rococoa.cocoa.foundation.NSDictionary {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSDictionary", _Class.class);

    public static NSDictionary dictionaryWithObjectsForKeys(NSArray objects, NSArray keys) {
        return CLASS.dictionaryWithObjects_forKeys(objects, keys);
    }

    public static NSDictionary dictionaryWithContentsOfURL(NSURL url) {
        return CLASS.dictionaryWithContentsOfURL(url);
    }

    public static NSDictionary dictionaryWithContentsOfFile(String path) {
        return CLASS.dictionaryWithContentsOfFile(path);
    }

    public interface _Class extends org.rococoa.cocoa.foundation.NSDictionary._Class {
        /**
         * Original signature : <code>id dictionary()</code><br>
         * <i>from NSDictionaryCreation native declaration : :40</i>
         */
        NSDictionary dictionary();

        /**
         * Original signature : <code>id dictionaryWithObject(id, id)</code><br>
         * <i>from NSDictionaryCreation native declaration : :41</i>
         */
        NSDictionary dictionaryWithObject_forKey(org.rococoa.ID object, org.rococoa.ID key);

        /**
         * Original signature : <code>id dictionaryWithObjects(id*, id*, NSUInteger)</code><br>
         * <i>from NSDictionaryCreation native declaration : :42</i>
         */
        NSDictionary dictionaryWithObjects_forKeys_count(org.rococoa.ObjCObjectByReference objects, org.rococoa.ObjCObjectByReference keys, org.rococoa.cocoa.foundation.NSUInteger cnt);

        /**
         * Original signature : <code>id dictionaryWithObjectsAndKeys(id, null)</code><br>
         * <i>from NSDictionaryCreation native declaration : :43</i>
         */
        NSDictionary dictionaryWithObjectsAndKeys(NSObject firstObject, NSObject... varargs);

        /**
         * Original signature : <code>id dictionaryWithDictionary(NSDictionary*)</code><br>
         * <i>from NSDictionaryCreation native declaration : :44</i>
         */
        NSDictionary dictionaryWithDictionary(org.rococoa.cocoa.foundation.NSDictionary dict);

        /**
         * Original signature : <code>id dictionaryWithObjects(NSArray*, NSArray*)</code><br>
         * <i>from NSDictionaryCreation native declaration : :45</i>
         */
        NSDictionary dictionaryWithObjects_forKeys(org.rococoa.cocoa.foundation.NSArray objects, org.rococoa.cocoa.foundation.NSArray keys);

        /**
         * Original signature : <code>id dictionaryWithContentsOfFile(NSString*)</code><br>
         * <i>from NSDictionaryCreation native declaration : :53</i>
         */
        NSDictionary dictionaryWithContentsOfFile(String path);

        /**
         * Original signature : <code>id dictionaryWithContentsOfURL(NSURL*)</code><br>
         * <i>from NSDictionaryCreation native declaration : :54</i>
         */
        NSDictionary dictionaryWithContentsOfURL(org.rococoa.cocoa.foundation.NSURL url);
    }




    /**
     * Original signature : <code>NSEnumerator* keyEnumerator()</code><br>
     * <i>native declaration : :14</i>
     */
    public abstract NSEnumerator keyEnumerator();

    /**
     * Original signature : <code>NSArray* allKeys()</code><br>
     * <i>from NSExtendedDictionary native declaration : :20</i>
     */
    public abstract NSArray allKeys();
    /**
     * <i>from NSExtendedDictionary native declaration : :21</i><br>
     * Conversion Error : /// Original signature : <code>NSArray* allKeysForObject(null)</code><br>
     * - (NSArray*)allKeysForObject:(null)anObject; (Argument anObject cannot be converted)
     */
    /**
     * Original signature : <code>NSArray* allValues()</code><br>
     * <i>from NSExtendedDictionary native declaration : :22</i>
     */
    public abstract NSArray allValues();


    /**
     * Original signature : <code>NSEnumerator* objectEnumerator()</code><br>
     * <i>from NSExtendedDictionary native declaration : :28</i>
     */
    public abstract NSEnumerator objectEnumerator();

    public boolean writeToFile(String path) {
        return this.writeToFile_atomically(path, true);
    }


    public boolean writeToURL(NSURL url) {
        return this.writeToURL_atomically(url, true);
    }


    /**
     * Original signature : <code>id initWithObjects(id*, id*, NSUInteger)</code><br>
     * <i>from NSDictionaryCreation native declaration : :47</i>
     */
    public abstract NSDictionary initWithObjects_forKeys_count(org.rococoa.ObjCObjectByReference objects, org.rococoa.ObjCObjectByReference keys, org.rococoa.cocoa.foundation.NSUInteger cnt);

    /**
     * Original signature : <code>id initWithObjectsAndKeys(id, null)</code><br>
     * <i>from NSDictionaryCreation native declaration : :48</i>
     */
    public abstract NSDictionary initWithObjectsAndKeys(NSObject firstObject, NSObject... varargs);

    /**
     * Original signature : <code>id initWithDictionary(NSDictionary*)</code><br>
     * <i>from NSDictionaryCreation native declaration : :49</i>
     */
    public abstract NSDictionary initWithDictionary(org.rococoa.cocoa.foundation.NSDictionary otherDictionary);

    /**
     * Original signature : <code>id initWithDictionary(NSDictionary*, BOOL)</code><br>
     * <i>from NSDictionaryCreation native declaration : :50</i>
     */
    public abstract NSDictionary initWithDictionary_copyItems(org.rococoa.cocoa.foundation.NSDictionary otherDictionary, boolean flag);

    /**
     * Original signature : <code>id initWithObjects(NSArray*, NSArray*)</code><br>
     * <i>from NSDictionaryCreation native declaration : :51</i>
     */
    public abstract NSDictionary initWithObjects_forKeys(org.rococoa.cocoa.foundation.NSArray objects, org.rococoa.cocoa.foundation.NSArray keys);

    /**
     * Original signature : <code>id initWithContentsOfFile(NSString*)</code><br>
     * <i>from NSDictionaryCreation native declaration : :55</i>
     */
    public abstract NSDictionary initWithContentsOfFile(String path);

    /**
     * Original signature : <code>id initWithContentsOfURL(NSURL*)</code><br>
     * <i>from NSDictionaryCreation native declaration : :56</i>
     */
    public abstract NSDictionary initWithContentsOfURL(org.rococoa.cocoa.foundation.NSURL url);
}
