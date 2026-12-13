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

import ch.cyberduck.core.StringAppender;

import org.apache.commons.lang3.StringUtils;
import org.rococoa.cocoa.appkit.NSAlert;

/**
 * Convenience factories not provided by the generated AppKit mappings.
 */
public final class AppKitFactory {

    private AppKitFactory() {
    }

    /**
     * Create alert with buttons added in the order default, other and alternate. Blank button titles are skipped.
     *
     * @param title           Message text
     * @param message         Informative text
     * @param defaultButton   Title of first button
     * @param alternateButton Title of third button
     * @param otherButton     Title of second button
     */
    public static NSAlert alert(final String title, final String message, final String defaultButton, final String alternateButton, final String otherButton) {
        final NSAlert alert = NSAlert.CLASS.alloc().init();
        alert.setMessageText(title);
        alert.setInformativeText(new StringAppender().append(message).toString());
        if(StringUtils.isNotBlank(defaultButton)) {
            // OK
            alert.addButtonWithTitle(defaultButton);
        }
        if(StringUtils.isNotBlank(otherButton)) {
            // Cancel
            alert.addButtonWithTitle(otherButton);
        }
        if(StringUtils.isNotBlank(alternateButton)) {
            alert.addButtonWithTitle(alternateButton);
        }
        return alert;
    }
}
