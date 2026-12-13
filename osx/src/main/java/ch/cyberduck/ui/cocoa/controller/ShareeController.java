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

import ch.cyberduck.binding.AlertController;
import ch.cyberduck.binding.Outlet;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.features.Share;
import ch.cyberduck.core.resources.IconCacheFactory;

import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.appkit.NSAlert;
import org.rococoa.cocoa.appkit.NSImage;
import org.rococoa.cocoa.appkit.NSMenuItem;
import org.rococoa.cocoa.appkit.NSPopUpButton;
import org.rococoa.cocoa.appkit.NSView;
import org.rococoa.cocoa.foundation.NSRect;
import org.rococoa.cocoa.foundation.NSString;
import org.rococoa.cocoa.foundation.NSUInteger;

import java.util.Comparator;
import java.util.Objects;
import java.util.Set;

public class ShareeController extends AlertController {

    @Outlet
    private final NSPopUpButton shareePopup = NSPopUpButton.CLASS.alloc().initWithFrame_pullsDown(new NSRect(0, 26), false);

    private final Host host;
    private final Share.Type type;
    private final Set<Share.Sharee> sharees;
    private final ShareeController.Callback callback;

    public ShareeController(final Host host, final Share.Type type, final Set<Share.Sharee> sharees, final Callback callback) {
        this.host = host;
        this.type = type;
        this.sharees = sharees;
        this.callback = callback;
    }

    @Override
    public NSAlert loadAlert() {
        final NSAlert alert = NSAlert.CLASS.alloc().init();
        alert.setAlertStyle(new NSUInteger(AppKitConstants.NSInformationalAlertStyle));
        alert.setIcon(IconCacheFactory.<NSImage>get().iconNamed(host.getProtocol().disk(), 64));
        switch(type) {
            case download:
                alert.setMessageText(LocaleFactory.localizedString("Create Download Share", "Share"));
                break;
        }
        alert.setInformativeText(LocaleFactory.localizedString("Send share to:", "Share"));
        alert.addButtonWithTitle(LocaleFactory.localizedString("Create", "Share"));
        alert.addButtonWithTitle(LocaleFactory.localizedString("Cancel", "Share"));
        return alert;
    }

    public org.rococoa.cocoa.appkit.NSView getAccessoryView(final NSAlert alert) {
        shareePopup.addItemWithTitle(Share.Sharee.world.getDescription());
        shareePopup.menu().addItem(NSMenuItem.CLASS.separatorItem());
        sharees.stream().sorted(Comparator.comparing(Share.Sharee::getDescription)).forEach(sharee -> {
            if(!sharee.equals(Share.Sharee.world)) {
                shareePopup.addItemWithTitle(sharee.getDescription());
                final NSMenuItem item = shareePopup.itemWithTitle(sharee.getDescription());
                item.setRepresentedObject(NSString.CLASS.stringWithString(sharee.getIdentifier()).id());
            }
        });
        shareePopup.selectItemAtIndex(shareePopup.indexOfItemWithRepresentedObject(NSString.CLASS.stringWithString(Share.Sharee.world.getIdentifier()).id()));
        return shareePopup;
    }

    @Override
    public void callback(final int returncode) {
        switch(returncode) {
            case DEFAULT_OPTION:
                callback.callback(new Share.Sharee(Objects.toString(shareePopup.selectedItem().representedObject(), null), null));
                break;
        }
    }

    public interface Callback {
        void callback(final Share.Sharee region);
    }
}
