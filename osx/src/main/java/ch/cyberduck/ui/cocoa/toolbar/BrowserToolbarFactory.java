package ch.cyberduck.ui.cocoa.toolbar;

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

import org.rococoa.cocoa.appkit.NSFocusRingType;
import org.rococoa.cocoa.appkit.AppKitConstants;
import ch.cyberduck.binding.ComboBoxDataSource;
import ch.cyberduck.binding.FoundationFactory;
import org.rococoa.cocoa.foundation.NSUInteger;
import ch.cyberduck.binding.ProxyController;
import org.rococoa.cocoa.appkit.NSComboBox;
import org.rococoa.cocoa.appkit.NSImage;
import org.rococoa.cocoa.appkit.NSMenu;
import org.rococoa.cocoa.appkit.NSMenuItem;
import org.rococoa.cocoa.appkit.NSMenuToolbarItem;
import org.rococoa.cocoa.appkit.NSSearchToolbarItem;
import org.rococoa.cocoa.appkit.NSSegmentedControl;
import org.rococoa.cocoa.appkit.NSToolbarItem;
import org.rococoa.cocoa.appkit.NSView;
import org.rococoa.cocoa.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSObject;
import org.rococoa.cocoa.foundation.NSString;
import ch.cyberduck.core.AbstractHostCollection;
import ch.cyberduck.core.BookmarkNameProvider;
import ch.cyberduck.core.DefaultCharsetProvider;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.local.Application;
import ch.cyberduck.core.local.ApplicationFinder;
import ch.cyberduck.core.local.ApplicationFinderFactory;
import ch.cyberduck.core.preferences.Preferences;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.core.resources.IconCacheFactory;
import ch.cyberduck.ui.cocoa.controller.BrowserController;

import org.apache.commons.lang3.StringUtils;
import org.rococoa.Foundation;
import org.rococoa.Rococoa;
import org.rococoa.Selector;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSRect;
import org.rococoa.cocoa.foundation.NSSize;

import java.util.HashMap;
import java.util.Map;

import static ch.cyberduck.ui.cocoa.toolbar.BrowserToolbarFactory.BrowserToolbarItem.*;

public class BrowserToolbarFactory implements ToolbarFactory {

    private final ApplicationFinder applicationFinder = ApplicationFinderFactory.get();
    private final ProxyController quickConnectPopupModel = new QuickConnectModel();
    private final AbstractHostCollection bookmarks;

    private final class QuickConnectModel extends ProxyController implements ComboBoxDataSource {
        @Override
        public NSInteger numberOfItemsInComboBox(final NSComboBox sender) {
            return new NSInteger(bookmarks.size());
        }

        @Override
        public NSObject comboBox_objectValueForItemAtIndex(final NSComboBox sender, final NSInteger row) {
            return NSString.CLASS.stringWithString(
                BookmarkNameProvider.toString(bookmarks.get(row.intValue()))
            );
        }
    }

    public enum BrowserToolbarItem {
        browserview {
            @Override
            public String label() {
                return LocaleFactory.localizedString("View");
            }

            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Switch Browser View");
            }

            @Override
            public Selector action() {
                return Foundation.selector("browserSwitchButtonClicked:");
            }
        },
        transfers {
            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Show Transfers window");
            }

            @Override
            public Selector action() {
                return Foundation.selector("showTransferQueueClicked:");
            }

            @Override
            public NSImage image() {
                return IconCacheFactory.<NSImage>get().iconNamed("filetransfer.pdf");
            }
        },
        connect {
            @Override
            public String label() {
                return LocaleFactory.localizedString("New Connection");
            }

            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Connect to server");
            }

            @Override
            public Selector action() {
                return Foundation.selector("connectButtonClicked:");
            }
        },
        quickconnect {
            @Override
            public String label() {
                return LocaleFactory.localizedString("Quick Connect");
            }

            @Override
            public Selector action() {
                return Foundation.selector("quickConnectSelectionChanged:");
            }

            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Connect to server");
            }
        },
        search {
            @Override
            public Selector action() {
                return Foundation.selector("searchFieldTextDidChange:");
            }
        },
        tabswitch {
            @Override
            public String label() {
                return StringUtils.EMPTY;
            }

            @Override
            public Selector action() {
                return Foundation.selector("bookmarkSwitchButtonClicked:");
            }
        },
        tools {
            @Override
            public String label() {
                return LocaleFactory.localizedString("Action");
            }

            @Override
            public NSImage image() {
                return IconCacheFactory.<NSImage>get().iconNamed("actions.pdf");
            }

            @Override
            public Selector action() {
                return null;
            }
        },
        reload {
            @Override
            public String label() {
                return LocaleFactory.localizedString("Refresh");
            }

            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Refresh directory listing");
            }

            @Override
            public Selector action() {
                return Foundation.selector("reloadButtonClicked:");
            }
        },
        encoding {
            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Character Encoding");
            }

            @Override
            public Selector action() {
                return Foundation.selector("encodingMenuClicked:");
            }
        },
        synchronize {
            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Synchronize files");
            }

            @Override
            public Selector action() {
                return Foundation.selector("syncButtonClicked:");
            }

            @Override
            public NSImage image() {
                return IconCacheFactory.<NSImage>get().iconNamed("sync.pdf");
            }
        },
        download {
            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Download file");
            }

            @Override
            public Selector action() {
                return Foundation.selector("downloadButtonClicked:");
            }

        },
        upload {
            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Upload local file to the remote host");
            }

            @Override
            public Selector action() {
                return Foundation.selector("uploadButtonClicked:");
            }
        },
        edit {
            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Edit file in external editor");
            }

            @Override
            public Selector action() {
                return Foundation.selector("editButtonClicked:");
            }

            @Override
            public NSImage image() {
                return IconCacheFactory.<NSImage>get().iconNamed("editor.pdf");
            }
        },
        delete {
            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Delete file");
            }

            @Override
            public Selector action() {
                return Foundation.selector("deleteFileButtonClicked:");
            }
        },
        share {
            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Share…", "Main");
            }

            @Override
            public Selector action() {
                return Foundation.selector("shareFileButtonClicked:");
            }
        },
        requestfiles {
            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Request files…", "Main");
            }

            @Override
            public Selector action() {
                return Foundation.selector("requestFilesButtonClicked:");
            }
        },
        newfolder {
            @Override
            public String label() {
                return LocaleFactory.localizedString("New Folder", "Folder");
            }

            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Create new folder", "Folder");
            }

            @Override
            public Selector action() {
                return Foundation.selector("createFolderButtonClicked:");
            }
        },
        addbookmark {
            @Override
            public String label() {
                return LocaleFactory.localizedString("New Bookmark", "Browser");
            }

            @Override
            public Selector action() {
                return Foundation.selector("addBookmarkButtonClicked:");
            }
        },
        info {
            @Override
            public String label() {
                return LocaleFactory.localizedString("Get Info");
            }

            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Show file attributes");
            }

            @Override
            public NSImage image() {
                return IconCacheFactory.<NSImage>get().iconNamed(String.format("%s.pdf", "fileinfo"));
            }

            @Override
            public Selector action() {
                return Foundation.selector("infoButtonClicked:");
            }
        },
        webbrowser {
            @Override
            public String label() {
                return LocaleFactory.localizedString("Open");
            }

            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Open in Web Browser");
            }

            @Override
            public Selector action() {
                return Foundation.selector("openBrowserButtonClicked:");
            }
        },
        stop {
            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Cancel current operation in progress");
            }

            @Override
            public Selector action() {
                return Foundation.selector("disconnectButtonClicked:");
            }

            @Override
            public NSImage image() {
                return IconCacheFactory.<NSImage>get().iconNamed("transferstop.pdf");
            }
        },
        disconnect {
            @Override
            public String tooltip() {
                return LocaleFactory.localizedString("Disconnect from server");
            }

            @Override
            public Selector action() {
                return Foundation.selector("disconnectButtonClicked:");
            }

            @Override
            public NSImage image() {
                return IconCacheFactory.<NSImage>get().iconNamed("eject.pdf");
            }
        },
        terminal {
            @Override
            public Selector action() {
                return Foundation.selector("openTerminalButtonClicked:");
            }
        },
        unarchive {
            @Override
            public String label() {
                return LocaleFactory.localizedString("Unarchive", "Archive");
            }

            @Override
            public Selector action() {
                return Foundation.selector("unarchiveButtonClicked:");
            }
        },
        archive {
            @Override
            public String label() {
                return LocaleFactory.localizedString("Archive", "Archive");
            }

            @Override
            public Selector action() {
                return Foundation.selector("archiveButtonClicked:");
            }
        },
        quicklook {
            @Override
            public String label() {
                return LocaleFactory.localizedString("Quick Look");
            }

            @Override
            public Selector action() {
                return Foundation.selector("quicklookButtonClicked:");
            }
        },
        cryptomator {
            @Override
            public Selector action() {
                return Foundation.selector("lockUnlockEncryptedVaultButtonClicked:");
            }
        };

        public String label() {
            return LocaleFactory.localizedString(StringUtils.capitalize(this.name()));
        }

        public String tooltip() {
            // No tooltip by default
            return null;
        }

        public abstract Selector action();

        public NSImage image() {
            return IconCacheFactory.<NSImage>get().iconNamed(String.format("%s.pdf", this.name()));
        }
    }

    private final Preferences preferences
        = PreferencesFactory.get();

    private final BrowserController controller;

    /**
     * Keep reference to weak toolbar items. A toolbar may ask again for a kind of toolbar item already supplied to it,
     * in which case this method may return the same toolbar item it returned before
     */
    private final Map<String, org.rococoa.cocoa.appkit.NSToolbarItem> toolbarItems = new HashMap<>();

    /**
     * Keep reference to items returned for the customization palette until the next request for the same identifier.
     * The toolbar does not retain the item before it is returned from the delegate.
     */
    private final Map<String, org.rococoa.cocoa.appkit.NSToolbarItem> paletteItems = new HashMap<>();


    public BrowserToolbarFactory(final BrowserController controller, final AbstractHostCollection bookmarks) {
        this.controller = controller;
        this.bookmarks = bookmarks;
    }

    @Override
    public org.rococoa.cocoa.appkit.NSToolbarItem create(final String identifier, final boolean inserted) {
        final org.rococoa.cocoa.appkit.NSToolbarItem item;
        try {
            if(inserted) {
                if(!toolbarItems.containsKey(identifier)) {
                    toolbarItems.put(identifier, this.alloc(identifier));
                }
                item = toolbarItems.get(identifier);
            }
            else {
                // Return new item for customization palette. Must not share item or views with the window toolbar
                item = this.alloc(identifier);
                paletteItems.put(identifier, item);
            }
            final BrowserToolbarItem type = BrowserToolbarItem.valueOf(identifier);
            switch(type) {
                case browserview: {
                    item.setLabel(browserview.label());
                    item.setPaletteLabel(browserview.label());
                    item.setToolTip(browserview.tooltip());
                    item.setTarget(controller.id());
                    item.setAction(browserview.action());
                    final NSSegmentedControl button = NSSegmentedControl.CLASS.alloc().init();
                    button.setSegmentCount(new NSInteger(2)); // list, outline
                    button.setImage_forSegment(BrowserController.BrowserSwitchSegement.list.image(), new NSInteger(BrowserController.BrowserSwitchSegement.list.ordinal()));
                    button.setImage_forSegment(BrowserController.BrowserSwitchSegement.outline.image(), new NSInteger(BrowserController.BrowserSwitchSegement.outline.ordinal()));
                    button.sizeToFit();
                    button.setTarget(controller.id());
                    button.setAction(browserview.action());
                    button.setSelectedSegment(new NSInteger(preferences.getInteger("browser.view")));
                    NSMenu menu = NSMenu.CLASS.alloc().init();
                    // Add a menu representation for text mode of toolbar
                    NSMenuItem toolbarMenu = NSMenuItem.CLASS.alloc().initWithTitle_action_keyEquivalent(browserview.label(), null, StringUtils.EMPTY);
                    menu.addItemWithTitle_action_keyEquivalent(LocaleFactory.localizedString("List"),
                        Foundation.selector("browserSwitchMenuClicked:"), StringUtils.EMPTY);
                    menu.itemWithTitle(LocaleFactory.localizedString("List")).setTag(new NSInteger(BrowserController.BrowserSwitchSegement.list.ordinal()));
                    menu.addItemWithTitle_action_keyEquivalent(LocaleFactory.localizedString("Outline"),
                        Foundation.selector("browserSwitchMenuClicked:"), StringUtils.EMPTY);
                    menu.itemWithTitle(LocaleFactory.localizedString("Outline")).setTag(new NSInteger(BrowserController.BrowserSwitchSegement.outline.ordinal()));
                    toolbarMenu.setSubmenu(menu);
                    item.setView(button);
                    item.setMenuFormRepresentation(toolbarMenu);
                    return item;
                }
                case tools: {
                    item.setLabel(tools.label());
                    item.setPaletteLabel(tools.label());
                    item.setToolTip(tools.tooltip());
                    item.setImage(tools.image());
                    if(inserted) {
                        // Context menu of browser cannot be shared with item in customization palette
                        final org.rococoa.cocoa.appkit.NSMenu menu = controller.getSelectedBrowserView().menu();
                        Rococoa.cast(item, NSMenuToolbarItem.class).setMenu(menu);
                        // Add a menu representation for text mode of toolbar
                        final NSMenuItem toolbarMenu = NSMenuItem.CLASS.alloc().initWithTitle_action_keyEquivalent(tools.label(), null, StringUtils.EMPTY);
                        toolbarMenu.setSubmenu(menu);
                        item.setMenuFormRepresentation(toolbarMenu);
                    }
                    return item;
                }
                case quickconnect: {
                    item.setLabel(quickconnect.label());
                    item.setPaletteLabel(quickconnect.label());
                    item.setToolTip(quickconnect.tooltip());
                    final NSComboBox button = NSComboBox.CLASS.alloc().initWithFrame(new NSRect(170, 26));
                    button.setTarget(controller.id());
                    button.setAction(quickconnect.action());
                    button.setCompletes(true);
                    // Make sure action is not sent twice.
                    button.cell().setSendsActionOnEndEditing(false);
                    button.setUsesDataSource(true);
                    button.setDataSource(quickConnectPopupModel.id());
                    button.setFocusRingType(new NSUInteger(NSFocusRingType.NSFocusRingTypeNone));
                    button.setNumberOfVisibleItems(bookmarks.size() > 10 ? new NSInteger(10) : new NSInteger(bookmarks.size()));
                    item.setView(button);
                    item.setMaxSize(new NSSize(button.frame().size.width.doubleValue(), button.frame().size.height.doubleValue()));
                    return item;
                }
                case encoding: {
                    item.setLabel(encoding.label());
                    item.setPaletteLabel(encoding.label());
                    item.setToolTip(encoding.tooltip());
                    // Add a menu representation for text mode of toolbar
                    NSMenuItem toolbarMenu = NSMenuItem.CLASS.alloc().initWithTitle_action_keyEquivalent(LocaleFactory.localizedString(encoding.label()),
                        encoding.action(), StringUtils.EMPTY);
                    final String[] charsets = new DefaultCharsetProvider().availableCharsets();
                    NSMenu charsetMenu = NSMenu.CLASS.alloc().init();
                    for(String charset : charsets) {
                        final NSMenuItem m = charsetMenu.addItemWithTitle_action_keyEquivalent(charset, encoding.action(), StringUtils.EMPTY);
                        m.setRepresentedObject(NSString.CLASS.stringWithString(charset).id());
                    }
                    toolbarMenu.setSubmenu(charsetMenu);
                    item.setMenuFormRepresentation(toolbarMenu);
                    // Display current encoding as button title. Menu items are enabled and selected encoding is marked by menu item validation
                    item.setTitle(this.getEncoding());
                    Rococoa.cast(item, NSMenuToolbarItem.class).setMenu(charsetMenu);
                    return item;
                }
                case edit: {
                    item.setLabel(edit.label());
                    item.setPaletteLabel(edit.label());
                    item.setToolTip(edit.tooltip());
                    item.setTarget(controller.id());
                    item.setAction(edit.action());
                    // Add a menu representation for text mode of toolbar
                    NSMenuItem toolbarMenu = NSMenuItem.CLASS.alloc().initWithTitle_action_keyEquivalent(edit.label(), edit.action(), StringUtils.EMPTY);
                    NSMenu editMenu = NSMenu.CLASS.alloc().init();
                    editMenu.setAutoenablesItems(true);
                    editMenu.setDelegate(controller.getEditMenuDelegate().id());
                    toolbarMenu.setSubmenu(editMenu);
                    item.setImage(edit.image());
                    item.setBordered(true);
                    item.setMenuFormRepresentation(toolbarMenu);
                    return item;
                }
                case terminal: {
                    final Application application = applicationFinder.getDescription(preferences.getProperty("terminal.bundle.identifier"));
                    item.setLabel(application.getName());
                    item.setPaletteLabel(application.getName());
                    item.setTarget(controller.id());
                    item.setAction(terminal.action());
                    item.setImage(terminal.image());
                    item.setBordered(true);
                    return item;
                }
                case quicklook: {
                    item.setLabel(quicklook.label());
                    item.setPaletteLabel(quicklook.label());
                    item.setTarget(controller.id());
                    item.setAction(quicklook.action());
                    item.setImage(quicklook.image());
                    item.setBordered(true);
                    return item;
                }
                case cryptomator: {
                    item.setLabel(cryptomator.label());
                    item.setPaletteLabel(LocaleFactory.localizedString("Unlock Vault", "Cryptomator"));
                    item.setTarget(controller.id());
                    item.setAction(cryptomator.action());
                    item.setImage(IconCacheFactory.<NSImage>get().iconNamed("NSLockLockedTemplate"));
                    item.setBordered(true);
                    return item;
                }
                case search: {
                    item.setLabel(search.label());
                    item.setPaletteLabel(search.label());
                    if(inserted) {
                        Rococoa.cast(item, NSSearchToolbarItem.class).setSearchField(controller.getSearchField());
                    }
                    // Else keep default search field for customization palette
                    return item;
                }
                case tabswitch: {
                    item.setLabel(tabswitch.label());
                    item.setPaletteLabel(tabswitch.label());
                    if(inserted) {
                        item.setView(controller.getBookmarkSwitchView());
                    }
                    else {
                        // Copy of segmented control for customization palette
                        final NSSegmentedControl view = controller.getBookmarkSwitchView();
                        final NSSegmentedControl button = NSSegmentedControl.CLASS.alloc().init();
                        button.setSegmentCount(view.segmentCount());
                        for(int i = 0; i < view.segmentCount().intValue(); i++) {
                            button.setImage_forSegment(view.imageForSegment(new NSInteger(i)), new NSInteger(i));
                        }
                        button.sizeToFit();
                        item.setView(button);
                    }
                    if(item.respondsToSelector(Foundation.selector("setNavigational:"))) {
                        item.setNavigational(true);
                    }
                    return item;
                }
                case transfers: {
                    item.setLabel(transfers.label());
                    item.setPaletteLabel(LocaleFactory.localizedString(transfers.label()));
                    item.setToolTip(transfers.tooltip());
                    // No target to send action to first responder with action implemented in application delegate
                    item.setAction(transfers.action());
                    item.setImage(transfers.image());
                    item.setBordered(true);
                    return item;
                }
                default: {
                    item.setLabel(type.label());
                    item.setPaletteLabel(LocaleFactory.localizedString(type.label()));
                    item.setToolTip(type.tooltip());
                    item.setTarget(controller.id());
                    item.setAction(type.action());
                    item.setImage(type.image());
                    item.setBordered(true);
                    return item;
                }
            }
        }
        catch(IllegalArgumentException e) {
            // Returning null will inform the toolbar this kind of item is not supported.
            return null;
        }
    }

    /**
     * Update title of encoding toolbar item in window toolbar with current encoding
     */
    public void updateEncoding() {
        final org.rococoa.cocoa.appkit.NSToolbarItem item = toolbarItems.get(encoding.name());
        if(null != item) {
            item.setTitle(this.getEncoding());
        }
    }

    private String getEncoding() {
        return controller.isMounted() ? controller.getSession().getHost().getEncoding() : preferences.getProperty("browser.charset.encoding");
    }

    private org.rococoa.cocoa.appkit.NSToolbarItem alloc(final String identifier) {
        switch(BrowserToolbarItem.valueOf(identifier)) {
            case search:
                return NSSearchToolbarItem.CLASS.alloc().initWithItemIdentifier(identifier);
            case tools:
            case encoding:
                return NSMenuToolbarItem.CLASS.alloc().initWithItemIdentifier(identifier);
            default:
                return NSToolbarItem.CLASS.alloc().initWithItemIdentifier(identifier);
        }
    }

    @Override
    public NSArray getDefault() {
        return FoundationFactory.array(
            connect.name(),
            tabswitch.name(),
            tools.name(),
            reload.name(),
            edit.name(),
            AppKitConstants.NSToolbarFlexibleSpaceItemIdentifier().toString(),
            search.name(),
            disconnect.name()
        );
    }

    @Override
    public NSArray getAllowed() {
        return FoundationFactory.array(
            tabswitch.name(),
            connect.name(),
            browserview.name(),
            transfers.name(),
            quickconnect.name(),
            tools.name(),
            reload.name(),
            encoding.name(),
            synchronize.name(),
            download.name(),
            upload.name(),
            edit.name(),
            delete.name(),
            newfolder.name(),
            addbookmark.name(),
            info.name(),
            webbrowser.name(),
            terminal.name(),
            archive.name(),
            quicklook.name(),
            cryptomator.name(),
            search.name(),
            disconnect.name(),
            AppKitConstants.NSToolbarCustomizeToolbarItemIdentifier().toString(),
            AppKitConstants.NSToolbarSpaceItemIdentifier().toString(),
            AppKitConstants.NSToolbarSeparatorItemIdentifier().toString(),
            AppKitConstants.NSToolbarFlexibleSpaceItemIdentifier().toString()
        );
    }
}
