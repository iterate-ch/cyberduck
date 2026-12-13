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

import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.appkit.NSTextAlignment;
import org.rococoa.cocoa.appkit.NSLineBreakMode;
import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.appkit.NSColor;
import org.rococoa.cocoa.appkit.NSFont;
import org.rococoa.cocoa.appkit.NSMutableParagraphStyle;
import org.rococoa.cocoa.appkit.NSParagraphStyle;
import org.rococoa.cocoa.appkit.NSText;
import org.rococoa.cocoa.appkit.NSTextField;
import org.rococoa.cocoa.appkit.NSTextView;
import org.rococoa.cocoa.appkit.NSView;
import org.rococoa.cocoa.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSAttributedString;
import org.rococoa.cocoa.appkit.NSBundleNibLoadingDeprecated;
import org.rococoa.cocoa.foundation.NSBundle;
import org.rococoa.cocoa.foundation.NSDictionary;
import ch.cyberduck.core.Factory;
import ch.cyberduck.core.FactoryException;

import ch.cyberduck.core.LocaleFactory;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSUInteger;

public abstract class BundleController extends ProxyController {
    private static final Logger log = LogManager.getLogger(BundleController.class);

    protected static final String DEFAULT = LocaleFactory.localizedString("Default");

    public static final NSMutableParagraphStyle PARAGRAPH_STYLE_LEFT_ALIGNMENT_TRUNCATE_MIDDLE;
    public static final NSMutableParagraphStyle PARAGRAPH_STYLE_LEFT_ALIGNMENT_TRUNCATE_TAIL;
    public static final NSMutableParagraphStyle PARAGRAPH_STYLE_RIGHT_ALIGNMENT_TRUNCATE_TAIL;

    static {
        PARAGRAPH_STYLE_LEFT_ALIGNMENT_TRUNCATE_MIDDLE = NSMutableParagraphStyle.CLASS.alloc().init();
        PARAGRAPH_STYLE_LEFT_ALIGNMENT_TRUNCATE_MIDDLE.setAlignment(new NSInteger(NSTextAlignment.NSTextAlignmentLeft));
        PARAGRAPH_STYLE_LEFT_ALIGNMENT_TRUNCATE_MIDDLE.setLineBreakMode(new NSUInteger(NSLineBreakMode.NSLineBreakByTruncatingMiddle));
    }

    static {
        PARAGRAPH_STYLE_LEFT_ALIGNMENT_TRUNCATE_TAIL = NSMutableParagraphStyle.CLASS.alloc().init();
        PARAGRAPH_STYLE_LEFT_ALIGNMENT_TRUNCATE_TAIL.setAlignment(new NSInteger(NSTextAlignment.NSTextAlignmentLeft));
        PARAGRAPH_STYLE_LEFT_ALIGNMENT_TRUNCATE_TAIL.setLineBreakMode(new NSUInteger(NSLineBreakMode.NSLineBreakByTruncatingTail));
    }

    public static final int TEXT_ALIGNMENT_RIGHT;

    static {
        if(Factory.Platform.osversion.matches("(10|11)\\..*")) {
            // NSRightTextAlignment with value of x86_64 ABI
            TEXT_ALIGNMENT_RIGHT = 1;
        }
        else {
            // Fix #12703 for macOS 12+
            TEXT_ALIGNMENT_RIGHT = (int) NSTextAlignment.NSTextAlignmentRight;
        }
    }

    public static final int TEXT_ALIGNMENT_CENTER;

    static {
        if(Factory.Platform.osversion.matches("(10|11)\\..*")) {
            // NSCenterTextAlignment with value of x86_64 ABI
            TEXT_ALIGNMENT_CENTER = 2;
        }
        else {
            // Fix #12703 for macOS 12+
            TEXT_ALIGNMENT_CENTER = (int) NSTextAlignment.NSTextAlignmentCenter;
        }
    }

    static {
        PARAGRAPH_STYLE_RIGHT_ALIGNMENT_TRUNCATE_TAIL = NSMutableParagraphStyle.CLASS.alloc().init();
        PARAGRAPH_STYLE_RIGHT_ALIGNMENT_TRUNCATE_TAIL.setAlignment(new NSInteger(TEXT_ALIGNMENT_RIGHT));
        PARAGRAPH_STYLE_RIGHT_ALIGNMENT_TRUNCATE_TAIL.setLineBreakMode(new NSUInteger(NSLineBreakMode.NSLineBreakByTruncatingTail));
    }

    public static final NSDictionary TRUNCATE_MIDDLE_ATTRIBUTES = NSDictionary.CLASS.dictionaryWithObjects_forKeys(
        NSArray.CLASS.arrayWithObject(PARAGRAPH_STYLE_LEFT_ALIGNMENT_TRUNCATE_MIDDLE.id()),
        NSArray.CLASS.arrayWithObject(AppKitConstants.NSParagraphStyleAttributeName().id())
    );

    public static final NSDictionary TRUNCATE_TAIL_ATTRIBUTES = NSDictionary.CLASS.dictionaryWithObjects_forKeys(
        NSArray.CLASS.arrayWithObject(PARAGRAPH_STYLE_RIGHT_ALIGNMENT_TRUNCATE_TAIL.id()),
        NSArray.CLASS.arrayWithObject(AppKitConstants.NSParagraphStyleAttributeName().id())
    );

    public static final NSDictionary MENU_HELP_FONT_ATTRIBUTES = NSDictionary.CLASS.dictionaryWithObjects_forKeys(
        FoundationFactory.array(NSFont.CLASS.menuFontOfSize(new CGFloat(NSFont.CLASS.smallSystemFontSize().doubleValue())),
            PARAGRAPH_STYLE_LEFT_ALIGNMENT_TRUNCATE_MIDDLE,
            NSColor.CLASS.secondaryLabelColor()),
        FoundationFactory.array(AppKitConstants.NSFontAttributeName().toString(),
            AppKitConstants.NSParagraphStyleAttributeName().toString(),
            AppKitConstants.NSForegroundColorAttributeName().toString())
    );

    public void loadBundle() {
        final String bundleName = this.getBundleName();
        if(null == bundleName) {
            log.debug("No bundle to load for controller {}", this.toString());
            return;
        }
        this.loadBundle(bundleName);
    }

    public void loadBundle(final String bundleName) {
        if(awaked) {
            log.warn("Bundle {} already loaded", bundleName);
            return;
        }
        log.info("Loading bundle {}", bundleName);
        // Unarchives the contents of the nib file and links them to a specific owner object
        if(!NSBundleNibLoadingDeprecated.CLASS.loadNibNamed_owner(bundleName, this.id())) {
            throw new FactoryException(String.format("Failure loading %s.xib", bundleName));
        }
        if(!awaked) {
            this.awakeFromNib();
        }
    }

    /**
     * After loading the NIB, awakeFromNib from NSNibLoading protocol was called.
     * Not the case on 10.6 because the method is implemented by NSObject.
     */
    protected boolean awaked;

    /**
     * Called by the runtime after the NIB file has been loaded sucessfully
     */
    public void awakeFromNib() {
        log.debug("awakeFromNib");
        awaked = true;
    }

    /**
     * @return The top level view object or null if unknown
     */
    public org.rococoa.cocoa.appkit.NSView view() {
        return null;
    }

    protected abstract String getBundleName();

    protected void updateField(final NSTextView f, final String value) {
        if(null == f) {
            return;
        }
        f.setString(StringUtils.isNotBlank(value) ? value : StringUtils.EMPTY);
    }

    protected void updateField(final org.rococoa.cocoa.appkit.NSTextField f, final String value) {
        if(null == f) {
            return;
        }
        f.setStringValue(StringUtils.isNotBlank(value) ? value : StringUtils.EMPTY);
    }

    protected void updateField(final NSTextField f, final String value, final NSDictionary attributes) {
        if(null == f) {
            return;
        }
        f.setAttributedStringValue(FoundationFactory.attributedString(StringUtils.isNotBlank(value) ? value : StringUtils.EMPTY, attributes));
    }
}
