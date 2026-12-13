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

import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.foundation.NSString;
import org.rococoa.cocoa.appkit.NSEvent;
import org.rococoa.cocoa.appkit.NSImage;
import org.rococoa.cocoa.appkit.NSMenu;
import org.rococoa.cocoa.appkit.NSMenuItem;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.editor.EditorFactory;
import ch.cyberduck.core.local.Application;
import ch.cyberduck.core.resources.IconCacheFactory;

import org.apache.commons.lang3.StringUtils;
import org.rococoa.Foundation;
import org.rococoa.Selector;
import org.rococoa.cocoa.foundation.NSInteger;

import java.util.List;
import java.util.Objects;

public abstract class EditMenuDelegate extends AbstractMenuDelegate {

    private final EditorFactory editors = EditorFactory.instance();

    /**
     * Last selected extension
     */
    private String extension = null;

    @Override
    public NSInteger numberOfItemsInMenu(NSMenu menu) {
        if(this.isPopulated()) {
            // If you return a negative value, the number of items is left unchanged
            // and menu:updateItem:atIndex:shouldCancel: is not called.
            return new NSInteger(-1);
        }
        final Path file = this.getEditable();
        final int count;
        if(null == file) {
            count = editors.getEditors().size();
        }
        else {
            count = EditorFactory.getEditors(file.getName()).size();
        }
        if(0 == count) {
            return new NSInteger(1);
        }
        return new NSInteger(count);
    }

    protected abstract Path getEditable();

    /**
     * Caching last selected extension to build menu.
     *
     * @return True if menu is built.
     */
    @Override
    protected boolean isPopulated() {
        final Path selected = this.getEditable();
        if(selected != null && Objects.equals(extension, selected.getExtension())) {
            return true;
        }
        if(selected != null) {
            extension = selected.getExtension();
        }
        else {
            extension = null;
        }
        return false;
    }

    @Override
    public boolean menuUpdateItemAtIndex(NSMenu menu, NSMenuItem item, NSInteger index, boolean cancel) {
        final Path selected = this.getEditable();
        final List<Application> applications;
        if(null == selected) {
            applications = editors.getEditors();
        }
        else {
            applications = EditorFactory.getEditors(selected.getName());
        }
        if(applications.size() == 0) {
            item.setTitle(LocaleFactory.localizedString("No external editor available"));
            return false;
        }
        final Application application = applications.get(index.intValue());
        item.setRepresentedObject(NSString.CLASS.stringWithString(application.getIdentifier()).id());
        final String editor = applications.get(index.intValue()).getName();
        if(StringUtils.isBlank(editor)) {
            item.setTitle(LocaleFactory.localizedString("Unknown"));
        }
        else {
            item.setTitle(editor);
        }
        if(null != selected && application.getIdentifier().equalsIgnoreCase(EditorFactory.getEditor(selected.getName()).getIdentifier())) {
            this.setShortcut(item, this.getKeyEquivalent(), this.getModifierMask());
        }
        else {
            this.clearShortcut(item);
        }
        item.setImage(IconCacheFactory.<NSImage>get().applicationIcon(application, 16));
        item.setAction(Foundation.selector("editMenuClicked:"));
        return super.menuUpdateItemAtIndex(menu, item, index, cancel);
    }

    @Override
    protected String getKeyEquivalent() {
        return "k";
    }

    @Override
    protected int getModifierMask() {
        return (int) AppKitConstants.NSCommandKeyMask;
    }

    @Override
    public Selector getDefaultAction() {
        return Foundation.selector("editButtonClicked:");
    }
}