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
import ch.cyberduck.binding.application.NSEvent;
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
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.rococoa.Foundation;
import org.rococoa.ID;
import org.rococoa.IDByReference;
import org.rococoa.Selector;
import org.rococoa.SelectorByReference;
import org.rococoa.cocoa.foundation.NSInteger;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;

public abstract class URLMenuDelegate extends AbstractMenuDelegate {
    private static final Logger log = LogManager.getLogger(URLMenuDelegate.class);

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
                if(url.equals(this.getDefaultURL(this.getURLs(selected.iterator().next())))) {
                    this.setShortcut(item, this.getKeyEquivalent(), this.getModifierMask());
                }
                else {
                    this.clearShortcut(item);
                }
            }
            else {
                // Dummy menu item to preview URL only
                final int limit = PreferencesFactory.get().getInteger("browser.menu.url.preview.limit");
                // Only resolve URLs for previewed files
                final List<String> target = this.getURLs(index, selected.subList(0, Math.min(limit, selected.size()))).stream()
                        .map(DescriptiveUrl::getPreview).distinct().collect(Collectors.toList());
                if(selected.size() > limit) {
                    target.add("\u2026");
                }
                item.setAttributedTitle(NSAttributedString.attributedStringWithAttributes(
                        StringUtils.join(target, '\n'), BundleController.MENU_HELP_FONT_ATTRIBUTES));
            }
        }
        return super.menuUpdateItemAtIndex(menu, item, index, cancel);
    }

    private List<DescriptiveUrl> getURLs(final NSInteger index, final List<Path> selected) {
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
        return this.getURLs(reference, reference.get(index.intValue() / 2), selected);
    }

    /**
     * @param reference URLs of first selected file
     * @param url       URL selected from reference
     * @param selected  Selected files
     * @return Matching URL for each selected file
     */
    private List<DescriptiveUrl> getURLs(final List<DescriptiveUrl> reference, final DescriptiveUrl url, final List<Path> selected) {
        final List<DescriptiveUrl> list = new ArrayList<DescriptiveUrl>();
        final Iterator<Path> iter = selected.iterator();
        // Skip first selected file
        iter.next();
        list.add(url);
        while(iter.hasNext()) {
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

    /**
     * @param urls URLs of selected file
     * @return URL with keyboard shortcut or empty if none
     */
    protected DescriptiveUrl getDefaultURL(final List<DescriptiveUrl> urls) {
        return new DescriptiveUrlBag(urls).find(DescriptiveUrl.Type.provider);
    }

    /**
     * Handle keyboard shortcut without populating the menu
     *
     * @param target Set to target of action for keyboard shortcut. Null if not requested.
     * @param action Set to action for keyboard shortcut. Null if not requested.
     * @return True if keyboard shortcut matches and there is a URL for the selected files
     */
    public boolean menuHasKeyEquivalent_forEvent_target_action(final NSMenu menu, final NSEvent event,
                                                               final IDByReference target, final SelectorByReference action) {
        log.trace("menuHasKeyEquivalent_forEvent_target_action:{}", menu);
        if(!this.isKeyEquivalent(event)) {
            return false;
        }
        final List<Path> selected = this.getSelected();
        if(selected.isEmpty()) {
            return false;
        }
        if(DescriptiveUrl.EMPTY.equals(this.getDefaultURL(this.getURLs(selected.iterator().next())))) {
            return false;
        }
        if(target != null) {
            target.setValue(this.getTarget());
        }
        if(action != null) {
            action.setValue(this.getDefaultAction());
        }
        return true;
    }

    /**
     * Action for keyboard shortcut
     */
    @Action
    public void defaultURLClicked(final ID sender) {
        final List<Path> selected = this.getSelected();
        if(selected.isEmpty()) {
            return;
        }
        final List<DescriptiveUrl> reference = this.getURLs(selected.iterator().next());
        final DescriptiveUrl url = this.getDefaultURL(reference);
        if(DescriptiveUrl.EMPTY.equals(url)) {
            return;
        }
        this.handle(this.getURLs(reference, url, selected));
    }

    @Override
    public boolean validateMenuItem(final NSMenuItem item) {
        return !this.getSelected().isEmpty();
    }

    @Override
    protected ID getTarget() {
        return this.id();
    }

    @Override
    public Selector getDefaultAction() {
        return Foundation.selector("defaultURLClicked:");
    }
}
