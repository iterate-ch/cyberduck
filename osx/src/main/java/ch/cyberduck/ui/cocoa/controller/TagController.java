package ch.cyberduck.ui.cocoa.controller;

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

import ch.cyberduck.binding.AlertController;
import ch.cyberduck.binding.Outlet;
import ch.cyberduck.binding.application.NSAlert;
import ch.cyberduck.binding.application.NSTextField;
import ch.cyberduck.binding.application.NSView;
import ch.cyberduck.core.LocaleFactory;

import org.apache.commons.lang3.StringUtils;

public class TagController extends AlertController {

    @Outlet
    private NSTextField inputField;

    private final Callback callback;

    public TagController(final Callback callback) {
        this.callback = callback;
    }

    @Override
    public NSAlert loadAlert() {
        final NSAlert alert = NSAlert.alert();
        alert.setAlertStyle(NSAlert.NSInformationalAlertStyle);
        alert.setMessageText(LocaleFactory.localizedString("Tags"));
        alert.setInformativeText(LocaleFactory.localizedString("Enter the name for the new tag.", "File"));
        alert.addButtonWithTitle(LocaleFactory.localizedString("Create", "File"));
        alert.addButtonWithTitle(LocaleFactory.localizedString("Cancel", "File"));
        return alert;
    }

    @Override
    public NSView getAccessoryView(final NSAlert alert) {
        inputField = NSTextField.textFieldWithString(StringUtils.EMPTY);
        inputField.cell().setPlaceholderString(LocaleFactory.localizedString("Tags"));
        return inputField;
    }

    @Override
    public void focus() {
        super.focus();
        window.makeFirstResponder(inputField);
        inputField.selectText(null);
    }

    @Override
    public boolean validate(final int option) {
        if(option == DEFAULT_OPTION) {
            return StringUtils.isNotBlank(inputField.stringValue());
        }
        return true;
    }

    @Override
    public void callback(final int returncode) {
        if(returncode == DEFAULT_OPTION) {
            callback.callback(StringUtils.trim(inputField.stringValue()));
        }
    }

    public interface Callback {
        void callback(String name);
    }
}
