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
import ch.cyberduck.core.UrlProvider;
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
import java.util.Collections;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;

public abstract class URLMenuDelegate extends AbstractMenuDelegate {
    private static final Logger log = LogManager.getLogger(URLMenuDelegate.class);

    /**
     * URLs of first selected file resolved in numberOfItemsInMenu and reused for every menu item updated
     */
    private List<DescriptiveUrl> reference = Collections.emptyList();

    protected abstract SessionPool getSession();

    /**
     * @return Path selected in the browser or current working directory.
     */
    protected abstract List<Path> getSelected();

    /**
     * @return URL types listed in menu
     */
    protected abstract EnumSet<DescriptiveUrl.Type> getTypes();

    /**
     * @return URL types eligible for keyboard shortcut
     */
    private EnumSet<DescriptiveUrl.Type> getDefaultTypes() {
        final EnumSet<DescriptiveUrl.Type> types = EnumSet.of(DescriptiveUrl.Type.provider);
        types.retainAll(this.getTypes());
        return types;
    }

    @Override
    public NSInteger numberOfItemsInMenu(NSMenu menu) {
        final List<Path> selected = this.getSelected();
        if(selected.isEmpty()) {
            reference = Collections.emptyList();
            return new NSInteger(1);
        }
        // Menu items are populated from URLs of first selected file
        reference = this.getURLs(selected.iterator().next());
        if(reference.isEmpty()) {
            return new NSInteger(1);
        }
        return new NSInteger(reference.size() * 2);
    }

    /**
     * @return URLs of types listed in menu
     */
    protected List<DescriptiveUrl> getURLs(final Path selected) {
        return this.getURLs(selected, this.getTypes());
    }

    protected List<DescriptiveUrl> getURLs(final Path selected, final EnumSet<DescriptiveUrl.Type> types) {
        if(types.isEmpty()) {
            return Collections.emptyList();
        }
        final SessionPool pool = this.getSession();
        if(null == pool) {
            return Collections.emptyList();
        }
        final UrlProvider provider = pool.getFeature(UrlProvider.class);
        if(null == provider) {
            return Collections.emptyList();
        }
        return new ArrayList<>(provider.toUrl(selected, types));
    }

    @Override
    public boolean menuUpdateItemAtIndex(NSMenu menu, NSMenuItem item, NSInteger index, boolean cancel) {
        final List<Path> selected = this.getSelected();
        if(selected.isEmpty() || index.intValue() / 2 >= reference.size()) {
            item.setTitle(LocaleFactory.localizedString("None"));
            item.setEnabled(false);
            item.setAction(null);
            item.setTarget(null);
            item.setImage(null);
        }
        else {
            final DescriptiveUrl url = reference.get(index.intValue() / 2);
            boolean label = index.intValue() % 2 == 0;
            if(label) {
                item.setEnabled(true);
                item.setTarget(this.id());
                item.setAction(Foundation.selector("menuItemClicked:"));
                item.setImage(IconCacheFactory.<NSImage>get().iconNamed("site.tiff", 16));
                item.setTitle(url.getHelp());
                if(url.equals(this.getDefaultURL(reference))) {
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
                final List<String> target = this.getURLs(reference, url, selected.subList(0, Math.min(limit, selected.size())), this.getTypes())
                        .stream().map(DescriptiveUrl::getPreview).distinct().collect(Collectors.toList());
                if(selected.size() > limit) {
                    target.add("…");
                }
                item.setAttributedTitle(NSAttributedString.attributedStringWithAttributes(
                        StringUtils.join(target, '\n'), BundleController.MENU_HELP_FONT_ATTRIBUTES));
            }
        }
        // Skip super implementation querying numberOfItemsInMenu again as menu is never marked populated
        return !cancel;
    }

    /**
     * @param reference URLs of first selected file
     * @param url       URL selected from reference
     * @param selected  Selected files
     * @param types     URL types of reference
     * @return Matching URL for each selected file
     */
    private List<DescriptiveUrl> getURLs(final List<DescriptiveUrl> reference, final DescriptiveUrl url, final List<Path> selected,
                                         final EnumSet<DescriptiveUrl.Type> types) {
        final List<DescriptiveUrl> list = new ArrayList<DescriptiveUrl>();
        final Iterator<Path> iter = selected.iterator();
        // Skip first selected file
        iter.next();
        list.add(url);
        while(iter.hasNext()) {
            // Available URLs may differ for other selected files
            final DescriptiveUrl match = new DescriptiveUrlBag(this.getURLs(iter.next(), types)).find(reference, url);
            if(!DescriptiveUrl.EMPTY.equals(match)) {
                list.add(match);
            }
        }
        return list;
    }

    @Action
    public void menuItemClicked(final NSMenuItem item) {
        final List<Path> selected = this.getSelected();
        if(selected.isEmpty()) {
            return;
        }
        final int index = item.menu().indexOfItem(item).intValue();
        final List<DescriptiveUrl> reference = this.getURLs(selected.iterator().next());
        if(index < 0 || index / 2 >= reference.size()) {
            return;
        }
        this.handle(this.getURLs(reference, reference.get(index / 2), selected, this.getTypes()));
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
        // Only resolve URLs eligible for keyboard shortcut
        if(DescriptiveUrl.EMPTY.equals(this.getDefaultURL(this.getURLs(selected.iterator().next(), this.getDefaultTypes())))) {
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
        final EnumSet<DescriptiveUrl.Type> types = this.getDefaultTypes();
        final List<DescriptiveUrl> reference = this.getURLs(selected.iterator().next(), types);
        final DescriptiveUrl url = this.getDefaultURL(reference);
        if(DescriptiveUrl.EMPTY.equals(url)) {
            return;
        }
        this.handle(this.getURLs(reference, url, selected, types));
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
