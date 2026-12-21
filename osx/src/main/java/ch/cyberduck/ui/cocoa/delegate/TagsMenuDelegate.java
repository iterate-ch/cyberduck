package ch.cyberduck.ui.cocoa.delegate;

/*
 * Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 */

import ch.cyberduck.binding.Action;
import ch.cyberduck.binding.application.NSCell;
import ch.cyberduck.binding.application.NSMenu;
import ch.cyberduck.binding.application.NSMenuItem;
import ch.cyberduck.binding.foundation.NSAttributedString;
import ch.cyberduck.binding.foundation.NSMutableAttributedString;
import ch.cyberduck.binding.foundation.NSRange;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.features.Tags;
import ch.cyberduck.core.tags.Tag;
import ch.cyberduck.core.tags.TagCatalog;
import ch.cyberduck.ui.cocoa.TagColorFactory;

import org.apache.commons.lang3.StringUtils;
import org.rococoa.Foundation;
import org.rococoa.Selector;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSUInteger;

import java.util.List;
import java.util.stream.Collectors;

public abstract class TagsMenuDelegate extends AbstractMenuDelegate {

    /**
     * @return Files selected in browser
     */
    protected abstract List<Path> getSelected();

    /**
     * @return Tag feature for current session
     */
    protected abstract Tags getTags();

    /**
     * Add or remove tag from files.
     *
     * @param files Selected files
     * @param tag   Tag name
     * @param add   True to add tag, false to remove
     */
    protected abstract void setTag(List<Path> files, String tag, boolean add);

    /**
     * Prompt for new tag to add to catalog.
     */
    protected abstract void createTag();

    /**
     * Prompt to edit tag in catalog.
     *
     * @param name Tag name
     */
    protected abstract void editTag(String name);

    protected TagCatalog getCatalog() {
        return TagCatalog.defaultCatalog();
    }

    /**
     * @return Selected files that are not hidden versions or pending uploads
     */
    private List<Path> getSupportedSelected() {
        return this.getSelected().stream().filter(Tags::isSupported).collect(Collectors.toList());
    }

    @Override
    public NSInteger numberOfItemsInMenu(final NSMenu menu) {
        return new NSInteger(this.getCatalog().list().size() + 2);
    }

    @Override
    public boolean menuUpdateItemAtIndex(final NSMenu menu, final NSMenuItem item, final NSInteger index, final boolean cancel) {
        // Reset state from reused menu items
        item.setSubmenu(null);
        item.setState(NSCell.NSOffState);
        final List<Tag> catalog = this.getCatalog().list();
        if(index.intValue() < catalog.size()) {
            final Tag tag = catalog.get(index.intValue());
            item.setAttributedTitle(this.attributedTitle(tag));
            final List<Path> selected = this.getSupportedSelected();
            final Tags feature = this.getTags();
            int assigned = 0;
            if(null != feature) {
                for(Path file : selected) {
                    try {
                        if(feature.get(file).stream().anyMatch(t -> t.equalsIgnoreCase(tag.getName()))) {
                            assigned++;
                        }
                    }
                    catch(Exception e) {
                        // Ignore failure reading tags for single file in menu validation
                    }
                }
            }
            item.setState(selected.isEmpty() || 0 == assigned ? NSCell.NSOffState
                    : assigned == selected.size() ? NSCell.NSOnState : NSCell.NSMixedState);
            item.setEnabled(null != feature && !selected.isEmpty());
            item.setTarget(this.id());
            item.setAction(Foundation.selector("tagMenuClicked:"));
            item.setRepresentedObject(tag.getName());
        }
        else if(index.intValue() == catalog.size()) {
            item.setAttributedTitle(NSAttributedString.attributedString(LocaleFactory.localizedString("New Tag\u2026")));
            item.setEnabled(true);
            item.setTarget(this.id());
            item.setAction(Foundation.selector("newTagMenuClicked:"));
            item.setRepresentedObject(null);
        }
        else {
            item.setAttributedTitle(NSAttributedString.attributedString(LocaleFactory.localizedString("Edit Tag")));
            item.setEnabled(!catalog.isEmpty());
            item.setTarget(null);
            item.setAction(null);
            item.setRepresentedObject(null);
            final NSMenu submenu = NSMenu.menu();
            for(Tag tag : catalog) {
                final NSMenuItem edit = NSMenuItem.itemWithTitle(tag.getName(),
                        Foundation.selector("editTagMenuClicked:"), StringUtils.EMPTY);
                edit.setTarget(this.id());
                edit.setRepresentedObject(tag.getName());
                edit.setAttributedTitle(this.attributedTitle(tag));
                submenu.addItem(edit);
            }
            item.setSubmenu(submenu);
        }
        return !cancel;
    }

    private NSMutableAttributedString attributedTitle(final Tag tag) {
        final NSMutableAttributedString title = NSMutableAttributedString.create(
                String.format("%s %s", TagColorFactory.getSymbol(tag.getColor()), tag.getName()));
        title.addAttributeInRange(NSAttributedString.ForegroundColorAttributeName,
                TagColorFactory.get(tag.getColor()),
                NSRange.NSMakeRange(new NSUInteger(0), new NSUInteger(1)));
        return title;
    }

    @Override
    public Selector getDefaultAction() {
        return Foundation.selector("tagMenuClicked:");
    }

    @Action
    public void tagMenuClicked(final NSMenuItem sender) {
        final String tag = sender.representedObject();
        if(null == tag) {
            return;
        }
        final List<Path> selected = this.getSupportedSelected();
        final Tags feature = this.getTags();
        if(null == feature || selected.isEmpty()) {
            return;
        }
        boolean add = false;
        for(Path file : selected) {
            try {
                if(feature.get(file).stream().noneMatch(t -> t.equalsIgnoreCase(tag))) {
                    add = true;
                    break;
                }
            }
            catch(Exception e) {
                add = true;
                break;
            }
        }
        this.setTag(selected, tag, add);
    }

    @Action
    public void newTagMenuClicked(final NSMenuItem sender) {
        this.createTag();
    }

    @Action
    public void editTagMenuClicked(final NSMenuItem sender) {
        final String tag = sender.representedObject();
        if(null != tag) {
            this.editTag(tag);
        }
    }
}
