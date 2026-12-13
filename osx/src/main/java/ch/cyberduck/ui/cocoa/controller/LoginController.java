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

import org.rococoa.cocoa.foundation.NSUInteger;
import org.rococoa.cocoa.foundation.NSString;
import org.rococoa.cocoa.foundation.NSInteger;
import ch.cyberduck.binding.Action;
import ch.cyberduck.binding.AlertController;
import ch.cyberduck.binding.Outlet;
import ch.cyberduck.binding.application.NSAlert;
import ch.cyberduck.binding.application.NSButton;
import ch.cyberduck.binding.application.NSCell;
import ch.cyberduck.binding.application.NSControl;
import ch.cyberduck.binding.application.NSImage;
import ch.cyberduck.binding.application.NSMenuItem;
import ch.cyberduck.binding.application.NSOpenPanel;
import ch.cyberduck.binding.application.NSPopUpButton;
import ch.cyberduck.binding.application.NSSecureTextField;
import ch.cyberduck.binding.application.NSTextField;
import ch.cyberduck.binding.application.NSView;
import ch.cyberduck.binding.application.SheetCallback;
import org.rococoa.cocoa.foundation.NSNotification;
import org.rococoa.cocoa.foundation.NSNotificationCenter;
import org.rococoa.cocoa.foundation.NSObject;
import org.rococoa.cocoa.foundation.NSURL;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.LocalFactory;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.ProviderHelpServiceFactory;
import ch.cyberduck.core.StringAppender;
import ch.cyberduck.core.local.FilesystemBookmarkResolverFactory;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.resources.IconCacheFactory;
import ch.cyberduck.core.sftp.openssh.OpenSSHPrivateKeyConfigurator;
import ch.cyberduck.ui.LoginInputValidator;

import org.apache.commons.lang3.StringUtils;
import org.rococoa.Foundation;
import org.rococoa.ID;
import org.rococoa.Rococoa;

public class LoginController extends AlertController {

    private final Host bookmark;
    private final String title;
    private final String reason;
    private final LoginOptions options;

    @Outlet
    private NSTextField usernameField;
    @Outlet
    private org.rococoa.cocoa.appkit.NSTextField passwordField;
    @Outlet
    private NSPopUpButton privateKeyPopup;
    @Outlet
    private NSOpenPanel privateKeyOpenPanel;

    public LoginController(final Host bookmark, final String title, final String reason, final LoginOptions options) {
        super(new LoginInputValidator(bookmark, options));
        this.bookmark = bookmark;
        this.title = title;
        this.reason = reason;
        this.options = options;
    }

    @Override
    public NSAlert loadAlert() {
        final NSAlert alert = NSAlert.alert();
        alert.setAlertStyle(new NSUInteger(NSAlert.NSWarningAlertStyle));
        alert.setIcon(IconCacheFactory.<NSImage>get().iconNamed(options.icon, 64));
        alert.setMessageText(LocaleFactory.localizedString(title, "Credentials"));
        alert.setInformativeText(new StringAppender().append(reason).toString());
        alert.addButtonWithTitle(LocaleFactory.localizedString("Login", "Login"));
        alert.addButtonWithTitle(LocaleFactory.localizedString("Cancel", "Login"));
        if(options.anonymous) {
            alert.addButtonWithTitle(LocaleFactory.localizedString("Skip", "Transfer"));
        }
        alert.setShowsSuppressionButton(options.keychain);
        if(options.keychain) {
            alert.suppressionButton().setTitle(LocaleFactory.localizedString("Save Password", "Keychain"));
            alert.suppressionButton().setState(new NSInteger(bookmark.getCredentials().isSaved() ? NSCell.NSOnState : NSCell.NSOffState));
        }
        return alert;
    }

    @Override
    public org.rococoa.cocoa.appkit.NSView getAccessoryView(final NSAlert alert) {
        final NSView accessoryView = NSView.create();
        if(options.publickey) {
            privateKeyPopup = NSPopUpButton.buttonPullsDown(false);
            privateKeyPopup.setTarget(this.id());
            privateKeyPopup.setAction(Foundation.selector("privateKeyPopupClicked:"));
            privateKeyPopup.removeAllItems();
            privateKeyPopup.addItemWithTitle(LocaleFactory.localizedString("None"));
            privateKeyPopup.lastItem().setRepresentedObject(NSString.CLASS.stringWithString(StringUtils.EMPTY).id());
            privateKeyPopup.menu().addItem(NSMenuItem.separatorItem());
            for(Local key : new OpenSSHPrivateKeyConfigurator().list()) {
                privateKeyPopup.addItemWithTitle(key.getAbbreviatedPath());
                privateKeyPopup.lastItem().setRepresentedObject(NSString.CLASS.stringWithString(BookmarkController.toRepresentedObject(key)).id());
            }
            // Choose another folder
            privateKeyPopup.menu().addItem(NSMenuItem.separatorItem());
            privateKeyPopup.addItemWithTitle(String.format("%s…", LocaleFactory.localizedString("Choose")));
            if(bookmark.getCredentials().isPublicKeyAuthentication()) {
                BookmarkController.selectPrivateKey(privateKeyPopup, bookmark.getCredentials().getIdentity());
            }
            else {
                privateKeyPopup.selectItemWithTitle(LocaleFactory.localizedString("None"));
            }
            this.addAccessorySubview(accessoryView, privateKeyPopup);
        }
        if(options.password) {
            passwordField = NSSecureTextField.textFieldWithString(StringUtils.EMPTY);
            this.updateField(passwordField, bookmark.getCredentials().getPassword());
            passwordField.setPlaceholderString(options.getPasswordPlaceholder());
            NSNotificationCenter.CLASS.defaultCenter().addObserver_selector_name_object(this.id(),
                    Foundation.selector("passwordFieldTextDidChange:"),
                    NSControl.NSControlTextDidChangeNotification,
                    passwordField.id());
            this.addAccessorySubview(accessoryView, passwordField);
        }
        if(options.user) {
            usernameField = NSTextField.textFieldWithString(StringUtils.EMPTY);
            this.updateField(usernameField, bookmark.getCredentials().getUsername());
            usernameField.cell().setPlaceholderString(options.getUsernamePlaceholder());
            NSNotificationCenter.CLASS.defaultCenter().addObserver_selector_name_object(this.id(),
                    Foundation.selector("usernameFieldTextDidChange:"),
                    NSControl.NSControlTextDidChangeNotification,
                    usernameField.id());
            this.addAccessorySubview(accessoryView, usernameField);
        }
        return accessoryView;
    }

    @Override
    public void focus() {
        super.focus();
        if(options.password && !StringUtils.isBlank(bookmark.getCredentials().getUsername())) {
            window.makeFirstResponder(passwordField);
            passwordField.selectText(null);
        }
        else {
            if(options.user) {
                window.makeFirstResponder(usernameField);
                usernameField.selectText(null);
            }
        }
    }

    @Override
    public void callback(final int returncode) {
        switch(returncode) {
            case ALTERNATE_OPTION:
                bookmark.getCredentials().setUsername(HostPreferencesFactory.get(bookmark).getProperty("connection.login.anon.name"));
                bookmark.getCredentials().setPassword(HostPreferencesFactory.get(bookmark).getProperty("connection.login.anon.pass"));
                break;
            case CANCEL_OPTION:
                bookmark.getCredentials().setPassword(null);
                break;
        }
    }

    @Override
    public boolean validate(final int option) {
        if(option == DEFAULT_OPTION) {
            return super.validate(option);
        }
        return true;
    }

    @Override
    public void suppressionButtonClicked(final NSButton sender) {
        super.suppressionButtonClicked(sender);
        bookmark.getCredentials().setSaved(sender.state().intValue() == NSCell.NSOnState);
    }

    @Action
    public void usernameFieldTextDidChange(final NSNotification notification) {
        bookmark.getCredentials().setUsername(StringUtils.trim(usernameField.stringValue()));
    }

    @Action
    public void passwordFieldTextDidChange(final NSNotification notification) {
        bookmark.getCredentials().setPassword(StringUtils.trim(passwordField.stringValue()));
    }

    @Action
    public void privateKeyPopupClicked(final NSPopUpButton sender) {
        final String selected = sender.selectedItem().representedObject().toString();
        if(null == selected) {
            privateKeyOpenPanel = NSOpenPanel.openPanel();
            privateKeyOpenPanel.setCanChooseDirectories(false);
            privateKeyOpenPanel.setCanChooseFiles(true);
            privateKeyOpenPanel.setAllowsMultipleSelection(false);
            privateKeyOpenPanel.setMessage(LocaleFactory.localizedString("Select the private key in PEM or PuTTY format", "Credentials"));
            privateKeyOpenPanel.setPrompt(LocaleFactory.localizedString("Choose"));
            privateKeyOpenPanel.beginSheetForDirectory(LocalFactory.get("~/.ssh").getAbsolute(), null, this.window(), this.id(),
                    Foundation.selector("privateKeyPanelDidEnd:returnCode:contextInfo:"), null);
        }
        else if(StringUtils.isBlank(selected)) {
            bookmark.getCredentials().setIdentity(null);
        }
        else {
            // Retain security scoped bookmark from represented object
            bookmark.getCredentials().setIdentity(BookmarkController.toPrivateKey(selected));
        }
    }

    @Action
    public void privateKeyPanelDidEnd_returnCode_contextInfo(NSOpenPanel sheet, final int returncode, ID contextInfo) {
        switch(returncode) {
            case SheetCallback.DEFAULT_OPTION:
                final NSObject url = privateKeyOpenPanel.URLs().lastObject();
                if(url != null) {
                    final Local selected = LocalFactory.get(Rococoa.cast(url, NSURL.class).path());
                    selected.setBookmark(FilesystemBookmarkResolverFactory.get().create(selected));
                    bookmark.getCredentials().setIdentity(selected);
                    BookmarkController.selectPrivateKey(privateKeyPopup, selected);
                }
                break;
            case SheetCallback.ALTERNATE_OPTION:
                // Panel canceled (NSCancelButton). Keep current identity and reselect it
                if(bookmark.getCredentials().isPublicKeyAuthentication()) {
                    BookmarkController.selectPrivateKey(privateKeyPopup, bookmark.getCredentials().getIdentity());
                }
                else {
                    privateKeyPopup.selectItemWithTitle(LocaleFactory.localizedString("None"));
                }
                break;
        }
    }

    @Override
    protected String help() {
        return ProviderHelpServiceFactory.get().help(bookmark.getProtocol());
    }
}
