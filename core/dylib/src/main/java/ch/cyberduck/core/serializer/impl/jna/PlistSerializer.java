package ch.cyberduck.core.serializer.impl.jna;

/*
 * Copyright (c) 2009 David Kocher. All rights reserved.
 *  http://cyberduck.ch/
 *
 *  This program is free software; you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation; either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  Bug fixes, suggestions and comments should be sent to:
 *  dkocher@cyberduck.ch
 */

import ch.cyberduck.core.Serializable;
import ch.cyberduck.core.serializer.Serializer;

import org.rococoa.cocoa.foundation.NSDictionary;
import org.rococoa.cocoa.foundation.NSMutableArray;
import org.rococoa.cocoa.foundation.NSMutableDictionary;
import org.rococoa.cocoa.foundation.NSNumber;
import org.rococoa.cocoa.foundation.NSString;

import java.util.Collection;
import java.util.Map;

public class PlistSerializer implements Serializer<NSDictionary> {

    final NSMutableDictionary dict;

    public PlistSerializer() {
        this(NSMutableDictionary.CLASS.dictionary());
    }

    public PlistSerializer(NSMutableDictionary dict) {
        this.dict = dict;
    }

    @Override
    public void setStringForKey(final String value, final String key) {
        dict.setObject_forKey(NSString.CLASS.stringWithString(value).id(), NSString.CLASS.stringWithString(key).id());
    }

    @Override
    public void setObjectForKey(final Serializable value, final String key) {
        dict.setObject_forKey(value.<NSDictionary>serialize(new PlistSerializer()).id(), NSString.CLASS.stringWithString(key).id());
    }

    @Override
    public <O extends Serializable> void setListForKey(final Collection<O> value, final String key) {
        final NSMutableArray list = NSMutableArray.CLASS.array();
        for(Serializable serializable : value) {
            list.addObject(serializable.<NSDictionary>serialize(new PlistSerializer()).id());
        }
        dict.setObject_forKey(list.id(), NSString.CLASS.stringWithString(key).id());
    }

    @Override
    public void setStringListForKey(final Collection<String> value, final String key) {
        final NSMutableArray list = NSMutableArray.CLASS.array();
        for(String serializable : value) {
            list.addObject(NSString.CLASS.stringWithString(serializable).id());
        }
        dict.setObject_forKey(list.id(), NSString.CLASS.stringWithString(key).id());
    }

    @Override
    public void setMapForKey(final Map<String, String> value, final String key) {
        final NSMutableDictionary map = NSMutableDictionary.CLASS.dictionary();
        for(Map.Entry<String, String> entry : value.entrySet()) {
            map.setObject_forKey(NSString.CLASS.stringWithString(entry.getValue()).id(), NSString.CLASS.stringWithString(entry.getKey()).id());
        }
        dict.setObject_forKey(map.id(), NSString.CLASS.stringWithString(key).id());
    }

    @Override
    public void setBooleanForKey(final boolean value, final String key) {
        dict.setObject_forKey(NSNumber.CLASS.numberWithBool(value).id(), NSString.CLASS.stringWithString(key).id());
    }

    @Override
    public NSDictionary getSerialized() {
        return dict;
    }
}
