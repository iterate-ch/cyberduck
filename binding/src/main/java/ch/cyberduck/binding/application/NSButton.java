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

import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.Selector;
import org.rococoa.cocoa.foundation.NSRect;
import org.rococoa.cocoa.foundation.NSUInteger;

/// <i>native declaration : :15</i>
public abstract class NSButton extends org.rococoa.cocoa.appkit.NSButton {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSButton", _Class.class);

    /**
     * Creates a standard push button with the title you specify.
     *
     * @param title  The localized title string to display on the button.
     * @param target The target object that receives action messages from the control.
     * @param action The action message the button sends to the target.
     */
    public static NSButton buttonWithTitleTargetAction(final String title, final ID target, final Selector action) {
        return CLASS.buttonWithTitle_target_action(title, target, action);
    }

    /**
     * Creates a standard push button with the image you specify.
     *
     * @param image  The image to display in the body of the button.
     * @param target The target object that receives action messages from the button.
     * @param action The action message the button sends to the target.
     */
    public static NSButton buttonWithImageTargetAction(final NSImage image, final ID target, final Selector action) {
        return CLASS.buttonWithImage_target_action(image, target, action);
    }

    public static final int NSMomentaryLightButton = 0;    // was NSMomentaryPushButton
    public static final int NSMomentaryPushButtonButton = 1;
    public static final int NSToggleButton = 2;
    public static final int NSSwitchButton = 3;
    public static final int NSRadioButton = 4;
    public static final int NSMomentaryChangeButton = 5;
    public static final int NSOnOffButton = 6;
    public static final int NSMomentaryPushInButton = 7;    // was NSMomentaryLight

    public static final int NSRoundedBezelStyle = 1;
    public static final int NSRegularSquareBezelStyle = 2;
    public static final int NSThickSquareBezelStyle = 3;
    public static final int NSThickerSquareBezelStyle = 4;
    public static final int NSDisclosureBezelStyle = 5;
    public static final int NSShadowlessSquareBezelStyle = 6;
    public static final int NSCircularBezelStyle = 7;
    public static final int NSTexturedSquareBezelStyle = 8;
    public static final int NSHelpButtonBezelStyle = 9;
    public static final int NSSmallSquareBezelStyle = 10;
    public static final int NSTexturedRoundedBezelStyle = 11;
    public static final int NSRoundRectBezelStyle = 12;
    public static final int NSRecessedBezelStyle = 13;
    public static final int NSRoundedDisclosureBezelStyle = 14;

    public interface _Class extends org.rococoa.cocoa.appkit.NSButton._Class {
        NSButton alloc();

        /**
         * @since macOS 10.12+
         */
        NSButton buttonWithTitle_target_action(String title, ID target, Selector action);

        /**
         * @since macOS 10.12+
         */
        NSButton buttonWithImage_target_action(org.rococoa.cocoa.appkit.NSImage image, org.rococoa.ID target, org.rococoa.Selector action);
    }

    @Override
    public abstract NSButton initWithFrame(NSRect frameRect);





    /**
     * Original signature : <code>NSImage* image()</code><br>
     * <i>native declaration : :21</i>
     */
    public abstract NSImage image();


    /**
     * Original signature : <code>NSImage* alternateImage()</code><br>
     * <i>native declaration : :23</i>
     */
    public abstract NSImage alternateImage();



















    /**
     * Original signature : <code>NSAttributedString* attributedTitle()</code><br>
     * <i>from NSButtonAttributedStringMethods native declaration : :50</i>
     */
    public abstract NSAttributedString attributedTitle();


    /**
     * Original signature : <code>NSAttributedString* attributedAlternateTitle()</code><br>
     * <i>from NSButtonAttributedStringMethods native declaration : :52</i>
     */
    public abstract NSAttributedString attributedAlternateTitle();










}
