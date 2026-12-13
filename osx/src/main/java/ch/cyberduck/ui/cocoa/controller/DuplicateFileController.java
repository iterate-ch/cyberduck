package ch.cyberduck.ui.cocoa.controller;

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

import ch.cyberduck.core.Cache;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.StringAppender;
import ch.cyberduck.core.UserDateFormatterFactory;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.core.resources.IconCacheFactory;

import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;
import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.appkit.NSAlert;
import org.rococoa.cocoa.appkit.NSImage;
import org.rococoa.cocoa.appkit.NSView;
import org.rococoa.cocoa.foundation.NSUInteger;

import java.text.MessageFormat;
import java.util.Collections;
import java.util.Map;

public class DuplicateFileController extends FileController {

    private final Path selected;
    private final Callback callback;

    public DuplicateFileController(final Path workdir, final Path selected, final Cache<Path> cache, final Callback callback) {
        super(workdir, selected, cache);
        this.selected = selected;
        this.callback = callback;
    }

    @Override
    public NSAlert loadAlert() {
        final NSAlert alert = NSAlert.CLASS.alloc().init();
        alert.setAlertStyle(new NSUInteger(AppKitConstants.NSInformationalAlertStyle));
        alert.setMessageText(LocaleFactory.localizedString("Duplicate File", "Duplicate"));
        final String message = LocaleFactory.localizedString("Enter the name for the new file", "Duplicate");
        alert.setInformativeText(new StringAppender().append(message).toString());
        alert.addButtonWithTitle(LocaleFactory.localizedString("Duplicate", "Duplicate"));
        alert.addButtonWithTitle(LocaleFactory.localizedString("Cancel", "Duplicate"));
        alert.setIcon(IconCacheFactory.<NSImage>get().fileIcon(selected, 64));
        return alert;
    }

    @Override
    public org.rococoa.cocoa.appkit.NSView getAccessoryView(final NSAlert alert) {
        final org.rococoa.cocoa.appkit.NSView accessoryView = super.getAccessoryView(alert);
        final String proposal = MessageFormat.format(PreferencesFactory.get().getProperty("browser.duplicate.format"),
                FilenameUtils.getBaseName(selected.getName()),
                UserDateFormatterFactory.get().getShortFormat(System.currentTimeMillis(), false)
                        .replace('/', '.')
                        .replace(':', '.'),
                StringUtils.isNotBlank(selected.getExtension()) ? String.format(".%s", selected.getExtension()) : StringUtils.EMPTY);
        this.updateField(inputField, proposal);
        return accessoryView;
    }

    @Override
    public void callback(final int returncode, final Path file) {
        file.setType(selected.getType());
        callback.callback(Collections.singletonMap(selected, file));
    }

    public interface Callback {
        void callback(final Map<Path, Path> selected);
    }
}