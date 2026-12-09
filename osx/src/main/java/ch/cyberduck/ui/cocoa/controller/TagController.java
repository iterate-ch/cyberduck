package ch.cyberduck.ui.cocoa.controller;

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

import ch.cyberduck.binding.AlertController;
import ch.cyberduck.binding.Outlet;
import ch.cyberduck.binding.application.NSAlert;
import ch.cyberduck.binding.application.NSControl;
import ch.cyberduck.binding.application.NSMenuItem;
import ch.cyberduck.binding.application.NSPopUpButton;
import ch.cyberduck.binding.application.NSTextField;
import ch.cyberduck.binding.application.NSView;
import ch.cyberduck.binding.foundation.NSAttributedString;
import ch.cyberduck.binding.foundation.NSMutableAttributedString;
import ch.cyberduck.binding.foundation.NSNotification;
import ch.cyberduck.binding.foundation.NSNotificationCenter;
import ch.cyberduck.binding.foundation.NSRange;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.tags.Tag;
import ch.cyberduck.core.tags.TagCatalog;
import ch.cyberduck.ui.cocoa.TagColorFactory;

import org.apache.commons.lang3.StringUtils;
import org.rococoa.Foundation;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSUInteger;

public class TagController extends AlertController {

    public enum Mode {
        create,
        edit
    }

    @Outlet
    private NSTextField inputField;
    @Outlet
    private NSPopUpButton colorPopup;

    private final TagCatalog catalog;
    private final Mode mode;
    private final Tag tag;
    private final Callback callback;
    private NSAlert alert;
    private String message;

    public TagController(final TagCatalog catalog, final Mode mode, final Tag tag, final Callback callback) {
        this.catalog = catalog;
        this.mode = mode;
        this.tag = tag;
        this.callback = callback;
    }

    @Override
    public NSAlert loadAlert() {
        alert = NSAlert.alert();
        alert.setAlertStyle(NSAlert.NSInformationalAlertStyle);
        alert.setMessageText(LocaleFactory.localizedString(Mode.create.equals(mode) ? "New Tag" : "Edit Tag"));
        message = LocaleFactory.localizedString(Mode.create.equals(mode) ?
                "Enter the name for the new tag." : "Edit the name and color of the tag.", "File");
        alert.setInformativeText(message);
        alert.addButtonWithTitle(LocaleFactory.localizedString(Mode.create.equals(mode) ? "Create" : "Save", "File"));
        alert.addButtonWithTitle(LocaleFactory.localizedString("Cancel", "File"));
        if(Mode.edit.equals(mode)) {
            alert.addButtonWithTitle(LocaleFactory.localizedString("Delete Tag", "File"));
        }
        return alert;
    }

    @Override
    public NSView getAccessoryView(final NSAlert alert) {
        final NSView accessoryView = NSView.create();
        inputField = NSTextField.textFieldWithString(null == tag ? StringUtils.EMPTY : tag.getName());
        inputField.cell().setPlaceholderString(LocaleFactory.localizedString("Tags"));
        NSNotificationCenter.defaultCenter().addObserver(this.id(), Foundation.selector("inputFieldTextDidChange:"),
                NSControl.NSControlTextDidChangeNotification, inputField.id());
        this.addAccessorySubview(accessoryView, inputField);

        colorPopup = NSPopUpButton.buttonPullsDown(false);
        colorPopup.addItemWithTitle(LocaleFactory.localizedString("None"));
        colorPopup.itemAtIndex(new NSInteger(0)).setRepresentedObject(Tag.Color.none.name());
        for(Tag.Color color : Tag.Color.values()) {
            if(Tag.Color.none.equals(color)) {
                continue;
            }
            final String title = LocaleFactory.localizedString(StringUtils.capitalize(color.name()));
            colorPopup.addItemWithTitle(title);
            final NSMenuItem item = colorPopup.itemAtIndex(new NSInteger(colorPopup.numberOfItems().intValue() - 1));
            item.setRepresentedObject(color.name());
            final NSMutableAttributedString attributed = NSMutableAttributedString.create(
                    String.format("%s %s", TagColorFactory.getSymbol(color), title));
            attributed.addAttributeInRange(NSAttributedString.ForegroundColorAttributeName,
                    TagColorFactory.get(color),
                    NSRange.NSMakeRange(new NSUInteger(0), new NSUInteger(1)));
            item.setAttributedTitle(attributed);
        }
        if(null != tag) {
            for(int i = 0; i < colorPopup.numberOfItems().intValue(); i++) {
                if(tag.getColor().name().equals(colorPopup.itemAtIndex(new NSInteger(i)).representedObject())) {
                    colorPopup.selectItemAtIndex(new NSInteger(i));
                    break;
                }
            }
        }
        this.addAccessorySubview(accessoryView, colorPopup);
        return accessoryView;
    }

    public void inputFieldTextDidChange(final NSNotification notification) {
        alert.setInformativeText(message);
    }

    @Override
    public void focus() {
        super.focus();
        window.makeFirstResponder(inputField);
        inputField.selectText(null);
    }

    @Override
    public boolean validate(final int option) {
        if(option == DEFAULT_OPTION) {
            final String name = StringUtils.trim(inputField.stringValue());
            if(StringUtils.isBlank(name)) {
                return false;
            }
            if(Mode.edit.equals(mode)) {
                final Tag conflict = catalog.find(name);
                if(null != conflict && !conflict.getName().equalsIgnoreCase(tag.getName())) {
                    alert.setInformativeText(LocaleFactory.localizedString("A tag with this name already exists.", "File"));
                    return false;
                }
            }
            return true;
        }
        return true;
    }

    @Override
    public void callback(final int returncode) {
        switch(returncode) {
            case DEFAULT_OPTION:
                callback.save(StringUtils.trim(inputField.stringValue()), this.getSelectedColor());
                break;
            case ALTERNATE_OPTION:
                if(Mode.edit.equals(mode)) {
                    callback.delete();
                }
                break;
        }
    }

    private Tag.Color getSelectedColor() {
        final NSMenuItem selected = colorPopup.selectedItem();
        if(null == selected || null == selected.representedObject()) {
            return Tag.Color.none;
        }
        return Tag.Color.parse(selected.representedObject());
    }

    public interface Callback {
        void save(String name, Tag.Color color);

        default void delete() {
            //
        }
    }
}
