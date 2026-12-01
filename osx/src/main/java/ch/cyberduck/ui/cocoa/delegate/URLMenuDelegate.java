package ch.cyberduck.ui.cocoa.delegate;

/*
 * Copyright (c) 2002-2010 David Kocher. All rights reserved.
 *
 * http://cyberduck.ch/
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
 *
 * Bug fixes, suggestions and comments should be sent to:
 * dkocher@cyberduck.ch
 */

import ch.cyberduck.binding.Action;
import ch.cyberduck.binding.BundleController;
import ch.cyberduck.binding.application.NSImage;
import ch.cyberduck.binding.application.NSMenu;
import ch.cyberduck.binding.application.NSMenuItem;
import ch.cyberduck.binding.foundation.NSAttributedString;
import ch.cyberduck.core.DescriptiveUrl;
import ch.cyberduck.core.DescriptiveUrlBag;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.pool.SessionPool;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.core.resources.IconCacheFactory;

import org.apache.commons.lang3.StringUtils;
import org.rococoa.Foundation;
import org.rococoa.ID;
import org.rococoa.Selector;
import org.rococoa.cocoa.foundation.NSInteger;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;

public abstract class URLMenuDelegate extends AbstractMenuDelegate {

    protected abstract SessionPool getSession();

    /**
     * @return Path selected in the browser or current working directory.
     */
    protected abstract List<Path> getSelected();

    @Override
    public NSInteger numberOfItemsInMenu(NSMenu menu) {
        final List<Path> selected = this.getSelected();
        if(selected.isEmpty()) {
            return new NSInteger(1);
        }
        // Number of URLs for a single path
        int urls = this.getURLs(selected.iterator().next()).size();
        if(0 == urls) {
            return new NSInteger(1);
        }
        return new NSInteger(urls * 2);
    }

    protected abstract List<DescriptiveUrl> getURLs(Path selected);

    @Override
    public boolean menuUpdateItemAtIndex(NSMenu menu, NSMenuItem item, NSInteger index, boolean cancel) {
        final List<Path> selected = this.getSelected();
        if(selected.isEmpty() || this.getURLs(selected.iterator().next()).isEmpty()) {
            item.setTitle(LocaleFactory.localizedString("None"));
            item.setEnabled(false);
            item.setAction(null);
            item.setTarget(null);
            item.setImage(null);
        }
        else {
            boolean label = index.intValue() % 2 == 0;
            if(label) {
                item.setEnabled(true);
                item.setTarget(this.id());
                item.setAction(Foundation.selector("menuItemClicked:"));
                item.setImage(IconCacheFactory.<NSImage>get().iconNamed("site.tiff", 16));
                Iterator<Path> iter = selected.iterator();
                final DescriptiveUrl url = this.getURLs(iter.next()).get(index.intValue() / 2);
                item.setTitle(url.getHelp());
                if(url.getType().equals(DescriptiveUrl.Type.provider)) {
                    this.setShortcut(item, this.getKeyEquivalent(), this.getModifierMask());
                }
                else {
                    this.clearShortcut(item);
                }
            }
            else {
                // Dummy menu item to preview URL only
                final int limit = PreferencesFactory.get().getInteger("browser.menu.url.preview.limit");
                // Only resolve URLs for files previewed plus one to determine if list is truncated
                final List<DescriptiveUrl> urls = this.getURLs(index, selected, limit + 1);
                final List<String> target = urls.stream().limit(limit).map(DescriptiveUrl::getPreview).distinct().collect(Collectors.toList());
                if(urls.size() > limit) {
                    target.add("\u2026");
                }
                item.setAttributedTitle(NSAttributedString.attributedStringWithAttributes(
                        StringUtils.join(target, '\n'), BundleController.MENU_HELP_FONT_ATTRIBUTES));
            }
        }
        return super.menuUpdateItemAtIndex(menu, item, index, cancel);
    }

    private List<DescriptiveUrl> getURLs(final NSInteger index, final List<Path> selected) {
        return this.getURLs(index, selected, Integer.MAX_VALUE);
    }

    /**
     * @param limit Maximum number of URLs to return
     */
    private List<DescriptiveUrl> getURLs(final NSInteger index, final List<Path> selected, final int limit) {
        final List<DescriptiveUrl> list = new ArrayList<DescriptiveUrl>();
        if(selected.isEmpty()) {
            return list;
        }
        final Iterator<Path> iter = selected.iterator();
        // Menu items are populated from URLs of first selected file
        final List<DescriptiveUrl> reference = this.getURLs(iter.next());
        if(index.intValue() < 0 || index.intValue() / 2 >= reference.size()) {
            return list;
        }
        final DescriptiveUrl url = reference.get(index.intValue() / 2);
        list.add(url);
        while(iter.hasNext() && list.size() < limit) {
            // Available URLs may differ for other selected files
            final DescriptiveUrl match = new DescriptiveUrlBag(this.getURLs(iter.next())).find(reference, url);
            if(!DescriptiveUrl.EMPTY.equals(match)) {
                list.add(match);
            }
        }
        return list;
    }

    @Action
    public void menuItemClicked(final NSMenuItem item) {
        this.handle(this.getURLs(item.menu().indexOfItem(item), this.getSelected()));
    }

    /**
     * @param selected URLs of selected files.
     */
    public abstract void handle(final List<DescriptiveUrl> selected);

    @Override
    public boolean validateMenuItem(final NSMenuItem item) {
        final List<Path> selected = this.getSelected();
        if(selected.isEmpty()) {
            return false;
        }
        final Selector action = item.action();
        if(action.equals(this.getDefaultAction())) {
            return StringUtils.isNotBlank(item.representedObject());
        }
        return true;
    }

    @Override
    protected ID getTarget() {
        return this.id();
    }

    @Override
    public Selector getDefaultAction() {
        return null;
    }
}
