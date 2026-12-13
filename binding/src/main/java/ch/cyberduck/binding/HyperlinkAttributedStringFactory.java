package ch.cyberduck.binding;

/*
 * Copyright (c) 2002-2016 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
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
 */

import ch.cyberduck.core.DescriptiveUrl;
import ch.cyberduck.core.Local;

import org.apache.commons.lang3.StringUtils;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.appkit.NSColor;
import org.rococoa.cocoa.appkit.NSFont;
import org.rococoa.cocoa.appkit.NSUnderlineStyle;
import org.rococoa.cocoa.foundation.NSAttributedString;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSMutableAttributedString;
import org.rococoa.cocoa.foundation.NSNumber;
import org.rococoa.cocoa.foundation.NSRange;
import org.rococoa.cocoa.foundation.NSString;
import org.rococoa.cocoa.foundation.NSUInteger;

/**
 * From http://developer.apple.com/qa/qa2006/qa1487.html
 */
public final class HyperlinkAttributedStringFactory {

    private HyperlinkAttributedStringFactory() {
        super();
    }

    public static org.rococoa.cocoa.foundation.NSAttributedString create(final DescriptiveUrl url) {
        if(url.equals(DescriptiveUrl.EMPTY)) {
            return FoundationFactory.attributedString(StringUtils.EMPTY);
        }
        return create(url.getUrl());
    }

    /**
     * @param url URL
     * @return Clickable and underlined string to put into textfield.
     */
    public static org.rococoa.cocoa.foundation.NSAttributedString create(final String url) {
        if(null == url) {
            return FoundationFactory.attributedString(StringUtils.EMPTY);
        }
        return create(url, url);
    }

    public static org.rococoa.cocoa.foundation.NSAttributedString create(final String title, final Local file) {
        if(null == file) {
            return FoundationFactory.attributedString(title);
        }
        return create(FoundationFactory.mutableAttributedString(title,
                BundleController.TRUNCATE_MIDDLE_ATTRIBUTES), String.format("file://%s", file.getAbsolute()));
    }

    public static org.rococoa.cocoa.foundation.NSAttributedString create(final String title, final String url) {
        if(null == url) {
            return FoundationFactory.attributedString(title);
        }
        return create(FoundationFactory.mutableAttributedString(title,
                BundleController.TRUNCATE_MIDDLE_ATTRIBUTES), url);
    }

    /**
     * @param value     Existing attributes
     * @param hyperlink URL
     * @return Clickable and underlined string to put into text field.
     */
    private static org.rococoa.cocoa.foundation.NSAttributedString create(final NSMutableAttributedString value, final String hyperlink) {
        final NSRange range = FoundationFactory.range(new NSUInteger(0), value.length());
        value.beginEditing();
        value.addAttribute_value_range(AppKitConstants.NSLinkAttributeName().toString(),
                NSString.CLASS.stringWithString(hyperlink).id(), range);
        // make the text appear in blue
        value.addAttribute_value_range(AppKitConstants.NSForegroundColorAttributeName().toString(),
                NSColor.CLASS.blueColor().id(), range);
        // system font
        value.addAttribute_value_range(AppKitConstants.NSFontAttributeName().toString(),
                NSFont.CLASS.systemFontOfSize(new CGFloat(NSFont.CLASS.smallSystemFontSize().doubleValue())).id(), range);
        // next make the text appear with an underline
        value.addAttribute_value_range(AppKitConstants.NSUnderlineStyleAttributeName().toString(),
                NSNumber.CLASS.numberWithInteger(new NSInteger(NSUnderlineStyle.NSUnderlineStyleSingle)).id(), range);
        value.endEditing();
        return value;
    }
}