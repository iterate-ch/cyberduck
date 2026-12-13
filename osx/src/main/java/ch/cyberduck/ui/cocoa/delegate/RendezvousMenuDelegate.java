package ch.cyberduck.ui.cocoa.delegate;

/*
 *  Copyright (c) 2006 David Kocher. All rights reserved.
 *  http://cyberduck.ch/
 *
 *  This program is free software; you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation; either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  Bug fixes, suggestions and comments should be sent to:
 *  dkocher@cyberduck.ch
 */

import ch.cyberduck.binding.Action;
import ch.cyberduck.core.AbstractHostCollection;
import ch.cyberduck.core.BookmarkNameProvider;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.bonjour.RendezvousCollection;
import ch.cyberduck.core.resources.IconCacheFactory;
import ch.cyberduck.ui.cocoa.controller.MainController;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.rococoa.Foundation;
import org.rococoa.Selector;
import org.rococoa.cocoa.appkit.NSImage;
import org.rococoa.cocoa.appkit.NSMenu;
import org.rococoa.cocoa.appkit.NSMenuItem;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSString;

import java.util.Objects;

public class RendezvousMenuDelegate extends CollectionMenuDelegate<Host> {
    private static final Logger log = LogManager.getLogger(RendezvousMenuDelegate.class);

    private final AbstractHostCollection collection;

    private final MenuCallback callback;

    public RendezvousMenuDelegate() {
        this(new MenuCallback() {
            @Override
            public void selected(final NSMenuItem sender) {
                MainController.newDocument().mount(RendezvousCollection.defaultCollection().lookup(Objects.toString(sender.representedObject(), null)));
            }
        });
    }

    public RendezvousMenuDelegate(final MenuCallback callback) {
        this(RendezvousCollection.defaultCollection(), callback);
    }

    public RendezvousMenuDelegate(final AbstractHostCollection collection, final MenuCallback callback) {
        super(collection);
        this.collection = collection;
        this.callback = callback;
    }

    @Override
    public boolean menuUpdateItemAtIndex(NSMenu menu, NSMenuItem item, NSInteger index, boolean cancel) {
        if(collection.size() == 0) {
            item.setTitle(LocaleFactory.localizedString("None"));
            item.setTarget(null);
            item.setAction(null);
            item.setImage(null);
            item.setEnabled(false);
        }
        else {
            final Host h = this.itemForIndex(index);
            item.setTitle(BookmarkNameProvider.toString(h));
            item.setTarget(this.id());
            item.setEnabled(true);
            item.setImage(IconCacheFactory.<NSImage>get().iconNamed(h.getProtocol().icon(), 16));
            item.setTarget(this.id());
            item.setAction(this.getDefaultAction());
            item.setRepresentedObject(NSString.CLASS.stringWithString(h.getUuid()).id());
        }
        return super.menuUpdateItemAtIndex(menu, item, index, cancel);
    }

    @Action
    public void menuItemClicked(NSMenuItem sender) {
        log.debug("Menu item clicked {}", sender);
        callback.selected(sender);
    }

    @Override
    public Selector getDefaultAction() {
        return Foundation.selector("menuItemClicked:");
    }
}
