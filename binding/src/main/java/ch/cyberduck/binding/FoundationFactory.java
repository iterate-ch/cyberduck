package ch.cyberduck.binding;

/*
 * Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 */

import org.apache.commons.lang3.StringUtils;
import org.rococoa.cocoa.CFIndex;
import org.rococoa.cocoa.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSAttributedString;
import org.rococoa.cocoa.foundation.NSDictionary;
import org.rococoa.cocoa.foundation.NSMutableArray;
import org.rococoa.cocoa.foundation.NSMutableAttributedString;
import org.rococoa.cocoa.foundation.NSObject;
import org.rococoa.cocoa.foundation.NSRange;
import org.rococoa.cocoa.foundation.NSString;
import org.rococoa.cocoa.foundation.NSUInteger;

/**
 * Convenience factories not provided by the generated Foundation mappings. <code>NSMakeRange</code> is an inline
 * function, variadic methods like <code>arrayWithObjects:</code> are not generated and the attributed string
 * initializers do not accept <code>nil</code>.
 */
public final class FoundationFactory {

    private FoundationFactory() {
    }

    public static NSRange range(final NSUInteger location, final NSUInteger length) {
        final CFIndex cfLocation = new CFIndex();
        cfLocation.setValue(location.longValue());
        final CFIndex cfLength = new CFIndex();
        cfLength.setValue(length.longValue());
        return new NSRange(cfLocation, cfLength);
    }

    /**
     * @param objects Elements. A null element terminates the list like <code>nil</code> in <code>arrayWithObjects:</code>
     */
    public static NSArray array(final NSObject... objects) {
        final NSMutableArray array = NSMutableArray.CLASS.arrayWithCapacity(new NSUInteger(objects.length));
        for(NSObject object : objects) {
            if(null == object) {
                break;
            }
            array.addObject(object.id());
        }
        return array;
    }

    /**
     * @param strings Elements. A null element terminates the list like <code>nil</code> in <code>arrayWithObjects:</code>
     */
    public static NSArray array(final String... strings) {
        final NSMutableArray array = NSMutableArray.CLASS.arrayWithCapacity(new NSUInteger(strings.length));
        for(String string : strings) {
            if(null == string) {
                break;
            }
            array.addObject(NSString.CLASS.stringWithString(string).id());
        }
        return array;
    }

    /**
     * @param str Text or null for empty string
     */
    public static NSAttributedString attributedString(final String str) {
        return NSAttributedString.CLASS.alloc().initWithString(StringUtils.defaultString(str));
    }

    /**
     * @param str Text or null for empty string
     */
    public static NSAttributedString attributedString(final String str, final NSDictionary attributes) {
        return NSAttributedString.CLASS.alloc().initWithString_attributes(StringUtils.defaultString(str), attributes);
    }

    /**
     * @param str Text or null for empty string
     */
    public static NSMutableAttributedString mutableAttributedString(final String str) {
        return NSMutableAttributedString.CLASS.alloc().initWithString(StringUtils.defaultString(str));
    }

    /**
     * @param str Text or null for empty string
     */
    public static NSMutableAttributedString mutableAttributedString(final String str, final NSDictionary attributes) {
        return NSMutableAttributedString.CLASS.alloc().initWithString_attributes(StringUtils.defaultString(str), attributes);
    }
}
