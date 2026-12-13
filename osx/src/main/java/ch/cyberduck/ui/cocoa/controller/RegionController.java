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
import ch.cyberduck.binding.FoundationFactory;
import ch.cyberduck.binding.Outlet;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.StringAppender;
import ch.cyberduck.core.features.Location;
import ch.cyberduck.core.resources.IconCacheFactory;

import org.apache.commons.lang3.StringUtils;
import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.appkit.NSAlert;
import org.rococoa.cocoa.appkit.NSImage;
import org.rococoa.cocoa.appkit.NSMenuItem;
import org.rococoa.cocoa.appkit.NSPopUpButton;
import org.rococoa.cocoa.appkit.NSView;
import org.rococoa.cocoa.foundation.NSMutableAttributedString;
import org.rococoa.cocoa.foundation.NSRect;
import org.rococoa.cocoa.foundation.NSString;
import org.rococoa.cocoa.foundation.NSUInteger;

import java.util.Comparator;
import java.util.Objects;
import java.util.Set;

public class RegionController extends AlertController {

    @Outlet
    private final NSPopUpButton regionPopup = NSPopUpButton.CLASS.alloc().initWithFrame_pullsDown(new NSRect(0, 26), false);

    private final Host bookmark;
    private final String title;
    private final String message;
    private final Set<Location.Name> regions;
    private final Location.Name defaultRegion;
    private final RegionController.Callback callback;

    public RegionController(final Host bookmark, final String title, final String message,
                            final Set<Location.Name> regions, final Location.Name defaultRegion, final Callback callback) {
        this.bookmark = bookmark;
        this.title = title;
        this.message = message;
        this.regions = regions;
        this.defaultRegion = defaultRegion;
        this.callback = callback;
    }

    @Override
    public NSAlert loadAlert() {
        final NSAlert alert = NSAlert.CLASS.alloc().init();
        alert.setAlertStyle(new NSUInteger(AppKitConstants.NSInformationalAlertStyle));
        alert.setIcon(IconCacheFactory.<NSImage>get().iconNamed(bookmark.getProtocol().disk(), 64));
        alert.setMessageText(title);
        alert.setInformativeText(new StringAppender().append(message).toString());
        alert.addButtonWithTitle(LocaleFactory.localizedString("Choose"));
        alert.addButtonWithTitle(LocaleFactory.localizedString("Cancel", "Alert"));
        return alert;
    }

    public org.rococoa.cocoa.appkit.NSView getAccessoryView(final NSAlert alert) {
        regions.stream().sorted(Comparator.comparing(Location.Name::toString)).forEach(region -> {
            regionPopup.addItemWithTitle(region.toString());
            final NSMenuItem item = regionPopup.itemWithTitle(region.toString());
            item.setRepresentedObject(NSString.CLASS.stringWithString(region.getIdentifier()).id());
            if(!StringUtils.equals(region.getIdentifier(), region.toString())) {
                final NSMutableAttributedString description = FoundationFactory.mutableAttributedString(item.title());
                description.appendAttributedString(FoundationFactory.mutableAttributedString(String.format("\n%s", region.getIdentifier()), MENU_HELP_FONT_ATTRIBUTES));
                item.setAttributedTitle(description);
            }
            if(region.equals(defaultRegion)) {
                regionPopup.selectItem(regionPopup.lastItem());
            }
        });
        if(null == regionPopup.selectedItem()) {
            regionPopup.selectItem(regionPopup.lastItem());
        }
        return regionPopup;
    }

    @Override
    public void callback(final int returncode) {
        switch(returncode) {
            case DEFAULT_OPTION:
                callback.callback(new Location.Name(Objects.toString(regionPopup.selectedItem().representedObject(), null)));
                break;
        }
    }

    public interface Callback {
        void callback(final Location.Name region);
    }
}
