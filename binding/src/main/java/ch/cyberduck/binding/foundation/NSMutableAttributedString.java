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
import org.rococoa.Rococoa;
import org.rococoa.cocoa.foundation.NSUInteger;

public abstract class NSMutableAttributedString extends org.rococoa.cocoa.foundation.NSMutableAttributedString {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSMutableAttributedString", _Class.class);

    public static NSMutableAttributedString create(String str) {
        if(null == str) {
            str = "";
        }
        return Rococoa.cast(CLASS.alloc().initWithString(str), NSMutableAttributedString.class);
    }

    public static NSMutableAttributedString create(String str, NSDictionary attrs) {
        if(null == str) {
            str = "";
        }
        return Rococoa.cast(CLASS.alloc().initWithString_attributes(str, attrs), NSMutableAttributedString.class);
    }

    public interface _Class extends org.rococoa.cocoa.foundation.NSMutableAttributedString._Class {
        NSMutableAttributedString alloc();
    }


    public void replaceCharactersInRange(NSRange range, String attrString) {
        this.replaceCharactersInRange_withString(range, attrString);
    }



    public void addAttributeInRange(String name, NSObject value, NSRange range) {
        this.addAttribute_value_range(name, value.id(), range);
    }

    public void addAttributeInRange(String name, String value, NSRange range) {
        this.addAttribute_value_range(name, NSString.stringWithString(value).id(), range);
    }


    public void addAttributesInRange(NSDictionary attrs, NSRange range) {
        this.addAttributes_range(attrs, range);
    }


    public void removeAttributeInRange(String name, NSRange range) {
        this.removeAttribute_range(name, range);
    }


    public void replaceCharactersInRange(NSRange range, NSAttributedString attrString) {
        this.replaceCharactersInRange_withAttributedString(range, attrString);
    }




}
