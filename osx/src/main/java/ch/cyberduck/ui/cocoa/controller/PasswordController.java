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

import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSUInteger;
import ch.cyberduck.binding.Action;
import ch.cyberduck.binding.AlertController;
import ch.cyberduck.binding.Outlet;
import org.rococoa.cocoa.appkit.NSAlert;
import org.rococoa.cocoa.appkit.NSButton;
import org.rococoa.cocoa.appkit.NSCell;
import org.rococoa.cocoa.appkit.NSControl;
import org.rococoa.cocoa.appkit.NSImage;
import org.rococoa.cocoa.appkit.NSSecureTextField;
import org.rococoa.cocoa.appkit.NSTextField;
import org.rococoa.cocoa.appkit.NSView;
import org.rococoa.cocoa.appkit.NSWindow;
import ch.cyberduck.binding.application.SheetCallback;
import org.rococoa.cocoa.foundation.NSNotification;
import org.rococoa.cocoa.foundation.NSNotificationCenter;
import ch.cyberduck.core.BookmarkNameProvider;
import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.ProviderHelpServiceFactory;
import ch.cyberduck.core.StringAppender;
import ch.cyberduck.core.resources.IconCacheFactory;

import org.apache.commons.lang3.StringUtils;
import org.rococoa.Foundation;

public class PasswordController extends AlertController {

    @Outlet
    private org.rococoa.cocoa.appkit.NSTextField inputField;

    private final Host bookmark;
    private final Credentials credentials;
    private final String title;
    private final String reason;
    private final LoginOptions options;

    public PasswordController(final Host bookmark, final Credentials credentials, final String title, final String reason, final LoginOptions options) {
        this.bookmark = bookmark;
        this.credentials = credentials;
        this.title = title;
        this.reason = reason;
        this.options = options;
    }

    @Override
    public NSAlert loadAlert() {
        final NSAlert alert = NSAlert.CLASS.alloc().init();
        alert.setAlertStyle(new NSUInteger(AppKitConstants.NSInformationalAlertStyle));
        alert.setIcon(IconCacheFactory.<NSImage>get().iconNamed(options.icon, 64));
        alert.setMessageText(title);
        alert.setInformativeText(new StringAppender().append(reason).toString());
        alert.addButtonWithTitle(LocaleFactory.localizedString("Continue", "Credentials"));
        alert.addButtonWithTitle(LocaleFactory.localizedString("Cancel", "Alert"));
        if(options.anonymous) {
            alert.addButtonWithTitle(LocaleFactory.localizedString("Skip", "Transfer"));
        }
        alert.setShowsSuppressionButton(options.keychain);
        if(options.keychain) {
            alert.suppressionButton().setTitle(LocaleFactory.localizedString("Save Password", "Keychain"));
            alert.suppressionButton().setState(new NSInteger(credentials.isSaved() ? AppKitConstants.NSOnState : AppKitConstants.NSOffState));
        }
        return alert;
    }

    @Override
    public void setWindow(final NSWindow window) {
        window.setTitle(BookmarkNameProvider.toString(bookmark));
        super.setWindow(window);
    }

    @Action
    public void suppressionButtonClicked(final NSButton sender) {
        super.suppressionButtonClicked(sender);
        credentials.setSaved(sender.state().intValue() == AppKitConstants.NSOnState);
    }

    @Action
    public void passwordFieldTextDidChange(final NSNotification notification) {
        credentials.setPassword(StringUtils.trim(inputField.stringValue()));
    }

    @Override
    public org.rococoa.cocoa.appkit.NSView getAccessoryView(final NSAlert alert) {
        if(options.password) {
            inputField = NSSecureTextField.CLASS.textFieldWithString(StringUtils.EMPTY);
        }
        else {
            inputField = NSTextField.CLASS.textFieldWithString(StringUtils.EMPTY);
        }
        final NSView accessoryView = NSView.CLASS.alloc().init();
        inputField.setPlaceholderString(options.getPasswordPlaceholder());
        NSNotificationCenter.CLASS.defaultCenter().addObserver_selector_name_object(this.id(),
                Foundation.selector("passwordFieldTextDidChange:"),
                AppKitConstants.NSControlTextDidChangeNotification().toString(),
                inputField.id());
        this.addAccessorySubview(accessoryView, inputField);
        return accessoryView;
    }

    public void setPasswordFieldText(final String input) {
        credentials.setPassword(input);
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
    protected String help() {
        return ProviderHelpServiceFactory.get().help(bookmark.getProtocol());
    }
}
