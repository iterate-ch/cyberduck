package ch.cyberduck.ui.cocoa.controller;

/*
 * Copyright (c) 2002-2017 iterate GmbH. All rights reserved.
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

import ch.cyberduck.binding.AlertController;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.StringAppender;
import ch.cyberduck.core.local.BrowserLauncherFactory;
import ch.cyberduck.core.preferences.Preferences;
import ch.cyberduck.core.preferences.PreferencesFactory;

import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.appkit.NSAlert;
import org.rococoa.cocoa.appkit.NSApplication;
import org.rococoa.cocoa.foundation.NSBundle;
import org.rococoa.cocoa.foundation.NSString;
import org.rococoa.cocoa.foundation.NSUInteger;

public class DonateAlertController extends AlertController {

    private final Preferences preferences = PreferencesFactory.get();

    private final NSApplication app;

    public DonateAlertController(final NSApplication app) {
        this.app = app;
    }

    @Override
    public NSAlert loadAlert() {
        final NSAlert alert = NSAlert.CLASS.alloc().init();
        alert.setMessageText(LocaleFactory.localizedString("Thank you for using Cyberduck!", "Donate"));
        final StringAppender message = new StringAppender();
        message.append(LocaleFactory.localizedString("This is free software, but it still costs money to write, support, and distribute it. If you enjoy using it, please consider a donation to the authors of this software. It will help to make Cyberduck even better!", "Donate"));
        message.append(LocaleFactory.localizedString("As a contributor to Cyberduck, you receive a registration key that disables this prompt.", "Donate"));
        alert.setInformativeText(message.toString());
        alert.addButtonWithTitle(LocaleFactory.localizedString("Donate", "Donate"));
        alert.addButtonWithTitle(LocaleFactory.localizedString("Later", "Donate"));
        alert.addButtonWithTitle(LocaleFactory.localizedString("Buy in Mac App Store", "Donate"));
        alert.setAlertStyle(new NSUInteger(AppKitConstants.NSInformationalAlertStyle));
        alert.setShowsSuppressionButton(preferences.getBoolean("donate.reminder.suppress.enable"));
        alert.suppressionButton().setTitle(LocaleFactory.localizedString("Don't show again for this version", "Donate"));
        return alert;
    }

    @Override
    public void callback(final int returncode) {
        if(this.isSuppressed()) {
            preferences.setProperty("donate.reminder",
                    NSBundle.CLASS.mainBundle().infoDictionary().objectForKey(NSString.CLASS.stringWithString("CFBundleShortVersionString").id()).toString());
        }
        // Remember this reminder date
        preferences.setProperty("donate.reminder.date", System.currentTimeMillis());
        switch(returncode) {
            case ALTERNATE_OPTION:
                BrowserLauncherFactory.get().open(preferences.getProperty("website.store"));
                break;
            case DEFAULT_OPTION:
                BrowserLauncherFactory.get().open(preferences.getProperty("website.donate"));
                break;
        }
        this.terminate();
    }

    private void terminate() {
        if(this.isSuppressed()) {
            preferences.setProperty("donate.reminder",
                    NSBundle.CLASS.mainBundle().infoDictionary().objectForKey(NSString.CLASS.stringWithString("CFBundleShortVersionString").id()).toString());
        }
        // Remember this reminder date
        preferences.setProperty("donate.reminder.date", System.currentTimeMillis());
        // Quit again
        app.replyToApplicationShouldTerminate(true);
    }
}
