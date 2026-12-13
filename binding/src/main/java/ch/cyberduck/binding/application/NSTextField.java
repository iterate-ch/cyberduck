package ch.cyberduck.binding.application;

/*
 * Copyright (c) 2002-2009 David Kocher. All rights reserved.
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

import ch.cyberduck.binding.foundation.NSAttributedString;
import ch.cyberduck.binding.foundation.NSNotification;

import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.cocoa.foundation.NSRect;
import org.rococoa.cocoa.foundation.NSUInteger;

/// <i>native declaration : :8</i>
public abstract class NSTextField extends org.rococoa.cocoa.appkit.NSTextField {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSTextField", _Class.class);

    public static NSTextField textfieldWithFrame(final NSRect frameRect) {
        return CLASS.alloc().initWithFrame(frameRect);
    }

    /**
     * Initializes a single-line editable text field for user input using the system default font and standard visual appearance.
     *
     * @param stringValue A string to use as the initial content of the editable text field.
     * @return A single-line editable text field that displays the specified string.
     */
    public static NSTextField textFieldWithString(final String stringValue) {
        return CLASS.textFieldWithString(stringValue);
    }

    /**
     * Initializes a text field for use as a static label that uses the system default font, doesn’t wrap, and doesn’t have selectable text.
     *
     * @param stringValue A string to use as the content of the label.
     * @return A text field that displays the specified string as a static label.
     */
    public static NSTextField labelWithString(final String stringValue) {
        return CLASS.labelWithString(stringValue);
    }

    /**
     * Initializes a text field for use as a multiline static label with selectable text that uses the system default font.
     *
     * @param stringValue A string to use as the initial content of the editable text field.
     * @return A multiline text field that displays the specified string.
     */
    public static NSTextField wrappingLabelWithString(final String stringValue) {
        return CLASS.wrappingLabelWithString(stringValue);
    }

    /**
     * Creates a text field for use as a static label that displays styled text, doesn’t wrap, and doesn’t have selectable text.
     *
     * @param attributedStringValue An attributed string to use as the content of the label.
     * @return A text field that displays the specified attributed string as a static label.
     */
    public static NSTextField labelWithAttributedString(NSAttributedString attributedStringValue) {
        return CLASS.labelWithAttributedString(attributedStringValue);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSTextField._Class {
        NSTextField alloc();

        /**
         * @since macOS 10.12+
         */
        NSTextField textFieldWithString(String stringValue);

        /**
         * @since macOS 10.12+
         */
        NSTextField labelWithString(String stringValue);

        /**
         * @since macOS 10.12+
         */
        NSTextField wrappingLabelWithString(String stringValue);

        /**
         * @since macOS 10.12+
         */
        NSTextField labelWithAttributedString(org.rococoa.cocoa.foundation.NSAttributedString attributedStringValue);
    }

    @Override
    public abstract NSTextField initWithFrame(NSRect frameRect);


    /**
     * Original signature : <code>NSColor* backgroundColor()</code><br>
     * <i>native declaration : :16</i>
     */
    public abstract NSColor backgroundColor();




    /**
     * Original signature : <code>NSColor* textColor()</code><br>
     * <i>native declaration : :20</i>
     */
    public abstract NSColor textColor();
























    public abstract NSTextFieldCell cell();
}
