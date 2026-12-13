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
import org.rococoa.Rococoa;
import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.appkit.NSPasteboard;
import org.rococoa.cocoa.appkit.NSPasteboardItem;
import org.rococoa.cocoa.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSUInteger;
import org.rococoa.cocoa.foundation.NSURL;

import java.util.ArrayList;
import java.util.List;

/**
 * Pasteboard type and readers for values of all items on a pasteboard not part of the generated AppKit mappings.
 */
public final class PasteboardSupport {

    /**
     * Uniform type identifier of promised file written by NSFilePromiseProvider
     */
    public static final String kPasteboardTypeFilePromiseContent = "com.apple.pasteboard.promised-file-content-type";

    private PasteboardSupport() {
    }

    /**
     * @param pboard Pasteboard
     * @param type   Pasteboard type
     * @return Non-blank string values of all pasteboard items for the given type
     */
    public static List<String> stringsForType(final NSPasteboard pboard, final String type) {
        final List<String> values = new ArrayList<>();
        final NSArray items = pboard.pasteboardItems();
        if(null == items) {
            return values;
        }
        for(int i = 0; i < items.count().intValue(); i++) {
            final String value = Rococoa.cast(items.objectAtIndex(new NSUInteger(i)), NSPasteboardItem.class).stringForType(type);
            if(StringUtils.isNotBlank(value)) {
                values.add(value);
            }
        }
        return values;
    }

    /**
     * @param pboard Pasteboard
     * @return Paths of file URLs on pasteboard
     */
    public static List<String> filenames(final NSPasteboard pboard) {
        final List<String> filenames = new ArrayList<>();
        for(String value : stringsForType(pboard, AppKitConstants.NSPasteboardTypeFileURL().toString())) {
            final NSURL url = NSURL.CLASS.URLWithString(value);
            if(null == url) {
                continue;
            }
            // Resolves file reference URLs
            final String path = url.path();
            if(StringUtils.isNotBlank(path)) {
                filenames.add(path);
            }
        }
        return filenames;
    }
}
