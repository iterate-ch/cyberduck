package ch.cyberduck.binding;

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

import org.rococoa.cocoa.appkit.NSAutoresizingMaskOptions;
import org.rococoa.cocoa.appkit.NSToolbarDisplayMode;
import org.rococoa.cocoa.appkit.NSToolbarSizeMode;
import org.rococoa.cocoa.appkit.NSImage;
import org.rococoa.cocoa.appkit.NSTabView;
import org.rococoa.cocoa.appkit.NSTabViewItem;
import org.rococoa.cocoa.appkit.NSToolbar;
import org.rococoa.cocoa.appkit.NSToolbarItem;
import org.rococoa.cocoa.appkit.NSView;
import org.rococoa.cocoa.appkit.NSWindow;
import ch.cyberduck.binding.foundation.FoundationKitFunctions;
import org.rococoa.cocoa.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSEnumerator;
import org.rococoa.cocoa.foundation.NSMutableArray;
import org.rococoa.cocoa.foundation.NSString;
import org.rococoa.cocoa.foundation.NSObject;
import ch.cyberduck.core.preferences.Preferences;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.core.resources.IconCacheFactory;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.rococoa.Foundation;
import org.rococoa.Rococoa;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSRect;
import org.rococoa.cocoa.foundation.NSSize;
import org.rococoa.cocoa.foundation.NSUInteger;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * A window controller with a toolbar populated from a tabbed view.
 */
public abstract class ToolbarWindowController extends WindowController implements ToolbarDelegate, TabViewDelegate {
    private static final Logger log = LogManager.getLogger(ToolbarWindowController.class);

    private final Preferences preferences = PreferencesFactory.get();

    /**
     * Static window title
     */
    private String windowName;

    protected NSTabView tabView;
    private final NSToolbar toolbar = NSToolbar.CLASS.alloc().initWithIdentifier(this.getToolbarName());

    /**
     * @return Content for the tabs.
     */
    protected abstract Map<Label, NSView> getPanels();

    protected static class Label {
        public String identifier;
        public String label;
        public String image;

        public Label(final String identifier, final String label, final String image) {
            this.identifier = identifier;
            this.label = label;
            this.image = image;
        }

        @Override
        public boolean equals(final Object o) {
            if(this == o) {
                return true;
            }
            if(!(o instanceof Label)) {
                return false;
            }
            final Label label = (Label) o;
            return Objects.equals(identifier, label.identifier);
        }

        @Override
        public int hashCode() {
            return Objects.hash(identifier);
        }
    }

    public void setTabView(NSTabView view) {
        this.tabView = view;
        this.tabView.setAutoresizingMask(new NSUInteger(NSAutoresizingMaskOptions.NSViewWidthSizable | NSAutoresizingMaskOptions.NSViewHeightSizable));
        this.tabView.setDelegate(this.id());
    }

    @Override
    public void awakeFromNib() {
        // Reset
        NSEnumerator items = tabView.tabViewItems().objectEnumerator();
        NSObject object;
        while((object = items.nextObject()) != null) {
            this.tabView.removeTabViewItem(Rococoa.cast(object, NSTabViewItem.class));
        }
        // Insert all panels into tab view
        final Map<Label, NSView> panels = this.getPanels();
        for(Map.Entry<Label, NSView> tab : panels.entrySet()) {
            final Label label = tab.getKey();
            final NSTabViewItem item = NSTabViewItem.CLASS.alloc().initWithIdentifier(NSString.CLASS.stringWithString(label.identifier).id());
            item.setView(tab.getValue());
            item.setLabel(label.label);
            tabView.addTabViewItem(item);
        }
        // Set up toolbar properties: Allow customization, give a default display mode, and remember state in user defaults
        toolbar.setAllowsUserCustomization(false);
        toolbar.setSizeMode(this.getToolbarSize());
        toolbar.setDisplayMode(this.getToolbarMode());
        toolbar.setDelegate(this.id());
        window.setToolbar(toolbar);
        // Change selection to last selected item in preferences
        final int index = preferences.getInteger(String.format("%s.selected", this.getToolbarName()));
        this.setSelectedPanel(index < panels.size() ? index : 0);
        this.setWindowTitle(this.getWindowTitleForSelectedTab(tabView.selectedTabViewItem()));
        // Delegate callback for initial selection is ignored as not yet awaked
        this.resize();
        super.awakeFromNib();
    }

    public void setSelectedPanel(final String identifier) {
        this.setSelectedPanel(tabView.indexOfTabViewItemWithIdentifier(NSString.CLASS.stringWithString(identifier).id()).intValue());
    }

    /**
     * Change the toolbar selection and display the tab index.
     *
     * @param selected The index of the tab to be selected
     */
    protected void setSelectedPanel(final int selected) {
        int tab = selected;
        if(-1 == tab) {
            tab = 0;
        }
        String identifier = tabView.tabViewItemAtIndex(new NSInteger(tab)).identifier().toString();
        if(!this.validateTabWithIdentifier(identifier)) {
            tab = 0;
            identifier = tabView.tabViewItemAtIndex(new NSInteger(tab)).identifier().toString();
        }
        tabView.selectTabViewItemAtIndex(new NSInteger(tab));
        NSTabViewItem page = tabView.selectedTabViewItem();
        if(page == null) {
            page = tabView.tabViewItemAtIndex(new NSInteger(0));
        }
        toolbar.setSelectedItemIdentifier(page.identifier().toString());
        this.initializePanel(identifier);
    }

    protected abstract void initializePanel(final String identifier);

    /**
     * @return The item identifier of the tab selected.
     */
    protected String getSelectedTab() {
        return toolbar.selectedItemIdentifier();
    }

    @Override
    public void invalidate() {
        toolbar.setDelegate(null);
        tabView.setDelegate(null);
        super.invalidate();
    }

    @Override
    public void setWindow(final NSWindow window) {
        this.windowName = window.title();
        window.setShowsToolbarButton(false);
        super.setWindow(window);
    }

    protected NSUInteger getToolbarSize() {
        return new NSUInteger(NSToolbarSizeMode.NSToolbarSizeModeRegular);
    }

    protected NSUInteger getToolbarMode() {
        return new NSUInteger(NSToolbarDisplayMode.NSToolbarDisplayModeIconAndLabel);
    }

    private String getToolbarName() {
        return String.format("%s.toolbar", this.getBundleName().toLowerCase(Locale.ROOT));
    }

    /**
     * Keep reference to weak toolbar items. A toolbar may ask again for a kind of toolbar item already supplied to it,
     * in which case this method may return the same toolbar item it returned before
     */
    private final Map<String, NSToolbarItem> cache = new HashMap<>();

    @Override
    public org.rococoa.cocoa.appkit.NSToolbarItem toolbar_itemForItemIdentifier_willBeInsertedIntoToolbar(final NSToolbar toolbar,
                                                                                 final String itemIdentifier,
                                                                                 final boolean flag) {
        if(!cache.containsKey(itemIdentifier)) {
            cache.put(itemIdentifier, NSToolbarItem.CLASS.alloc().initWithItemIdentifier(itemIdentifier));
        }
        final NSToolbarItem toolbarItem = cache.get(itemIdentifier);
        final NSTabViewItem tab = tabView.tabViewItemAtIndex(tabView.indexOfTabViewItemWithIdentifier(NSString.CLASS.stringWithString(itemIdentifier).id()));
        if(null == tab) {
            log.warn("No tab for toolbar item {}", itemIdentifier);
            return null;
        }
        final Map<Label, NSView> panels = this.getPanels();
        final Label label = panels.keySet().stream().filter(item -> item.identifier.equals(itemIdentifier)).findAny().get();
        toolbarItem.setImage(IconCacheFactory.<NSImage>get().iconNamed(label.image));
        toolbarItem.setLabel(tab.label());
        toolbarItem.setPaletteLabel(tab.label());
        toolbarItem.setToolTip(tab.label());
        toolbarItem.setTarget(this.id());
        toolbarItem.setAction(Foundation.selector("toolbarItemSelected:"));
        return toolbarItem;
    }

    @Override
    public org.rococoa.cocoa.foundation.NSArray toolbarAllowedItemIdentifiers(final NSToolbar toolbar) {
        final NSMutableArray identifiers = NSMutableArray.CLASS.array();
        final Map<Label, NSView> panels = this.getPanels();
        for(Label label : panels.keySet()) {
            identifiers.addObject(NSString.CLASS.stringWithString(label.identifier).id());
        }
        return identifiers;
    }

    @Override
    public org.rococoa.cocoa.foundation.NSArray toolbarDefaultItemIdentifiers(final NSToolbar toolbar) {
        return this.toolbarAllowedItemIdentifiers(toolbar);
    }

    @Override
    public org.rococoa.cocoa.foundation.NSArray toolbarSelectableItemIdentifiers(final NSToolbar toolbar) {
        return this.toolbarAllowedItemIdentifiers(toolbar);
    }

    @Override
    public boolean validateToolbarItem(final NSToolbarItem item) {
        return this.validateTabWithIdentifier(item.itemIdentifier());
    }

    protected boolean validateTabWithIdentifier(final String itemIdentifier) {
        return true;
    }

    protected String getWindowTitleForSelectedTab(final NSTabViewItem item) {
        return item.label();
    }

    public void toolbarItemSelected(final NSToolbarItem sender) {
        this.setSelectedPanel(tabView.indexOfTabViewItemWithIdentifier(NSString.CLASS.stringWithString(sender.itemIdentifier()).id()).intValue());
    }

    @Delegate
    public NSSize windowWillResize_toSize(final NSWindow window, final NSSize newSize) {
        // Only allow horizontal sizing
        return new NSSize(newSize.width.doubleValue(), window.frame().size.height.doubleValue());
    }

    @Override
    public void tabView_didSelectTabViewItem(final NSTabView view, final NSTabViewItem item) {
        if(awaked) {
            this.setWindowTitle(this.getWindowTitleForSelectedTab(item));
            this.resize();
            preferences.setProperty(String.format("%s.selected", this.getToolbarName()), view.indexOfTabViewItem(item).intValue());
        }
    }

    protected void setWindowTitle(final String title) {
        if(window.respondsToSelector(Foundation.selector("setSubtitle:"))) {
            window.setTitle(windowName);
            window.setSubtitle(title);
        }
        else {
            window.setTitle(String.format("%s – %s", windowName, title));
        }
    }

    @Override
    protected NSRect getContentRect() {
        NSRect contentRect = new NSRect(0, 0);
        final NSView view = tabView.selectedTabViewItem().view();
        final NSEnumerator enumerator = view.subviews().objectEnumerator();
        NSObject next;
        while(null != (next = enumerator.nextObject())) {
            final NSView subview = Rococoa.cast(next, NSView.class);
            contentRect = FoundationKitFunctions.library.NSUnionRect(contentRect, subview.frame());
        }
        return contentRect;
    }
}
