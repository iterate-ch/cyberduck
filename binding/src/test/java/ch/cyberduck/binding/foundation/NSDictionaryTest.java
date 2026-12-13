package ch.cyberduck.binding.foundation;

/*
 * Copyright (c) 2002-2025 iterate GmbH. All rights reserved.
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

import ch.cyberduck.binding.FoundationFactory;
import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.foundation.NSAttributedString;
import org.rococoa.cocoa.foundation.NSDictionary;
import org.rococoa.cocoa.foundation.NSArray;
import ch.cyberduck.binding.application.NSColor;
import ch.cyberduck.binding.application.NSFont;

import org.junit.Assert;
import org.junit.Test;

import static ch.cyberduck.binding.BundleController.PARAGRAPH_STYLE_LEFT_ALIGNMENT_TRUNCATE_MIDDLE;

public class NSDictionaryTest {

    @Test
    public void dictionaryWithObjectsForKeys() {
        final NSDictionary dict = NSDictionary.CLASS.dictionaryWithObjects_forKeys(
                FoundationFactory.array(NSFont.menuFontOfSize(NSFont.smallSystemFontSize()),
                        PARAGRAPH_STYLE_LEFT_ALIGNMENT_TRUNCATE_MIDDLE,
                        NSColor.secondaryLabelColor()),
                FoundationFactory.array(AppKitConstants.NSFontAttributeName().toString(),
                        AppKitConstants.NSParagraphStyleAttributeName().toString(),
                        AppKitConstants.NSForegroundColorAttributeName().toString())
        );
        Assert.assertEquals(3, dict.allKeys().count().intValue());
        Assert.assertEquals(3, dict.allValues().count().intValue());
    }
}