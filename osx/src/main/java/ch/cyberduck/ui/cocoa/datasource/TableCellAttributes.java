package ch.cyberduck.ui.cocoa.datasource;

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
import ch.cyberduck.binding.FoundationFactory;
import org.rococoa.cocoa.appkit.AppKitConstants;
import ch.cyberduck.binding.BundleController;
import org.rococoa.cocoa.appkit.NSFont;
import org.rococoa.cocoa.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSAttributedString;
import org.rococoa.cocoa.foundation.NSDictionary;
import ch.cyberduck.core.preferences.PreferencesFactory;

public final class TableCellAttributes {

    private TableCellAttributes() {
        //
    }

    public static final NSDictionary BROWSER_FONT_ATTRIBUTES_LEFT_ALIGNMENT = NSDictionary.CLASS.dictionaryWithObjects_forKeys(
            FoundationFactory.array(NSFont.CLASS.systemFontOfSize(new CGFloat(PreferencesFactory.get().getFloat("browser.font.size"))), BundleController.PARAGRAPH_STYLE_LEFT_ALIGNMENT_TRUNCATE_MIDDLE),
            FoundationFactory.array(AppKitConstants.NSFontAttributeName().toString(), AppKitConstants.NSParagraphStyleAttributeName().toString())
    );

    public static NSDictionary browserFontLeftAlignment() {
        return BROWSER_FONT_ATTRIBUTES_LEFT_ALIGNMENT;
    }

    public static final NSDictionary BROWSER_FONT_ATTRIBUTES_RIGHT_ALIGNMENT = NSDictionary.CLASS.dictionaryWithObjects_forKeys(
            FoundationFactory.array(NSFont.CLASS.systemFontOfSize(new CGFloat(PreferencesFactory.get().getFloat("browser.font.size"))), BundleController.PARAGRAPH_STYLE_RIGHT_ALIGNMENT_TRUNCATE_TAIL),
            FoundationFactory.array(AppKitConstants.NSFontAttributeName().toString(), AppKitConstants.NSParagraphStyleAttributeName().toString())
    );

    public static NSDictionary browserFontRightAlignment() {
        return BROWSER_FONT_ATTRIBUTES_RIGHT_ALIGNMENT;
    }
}
