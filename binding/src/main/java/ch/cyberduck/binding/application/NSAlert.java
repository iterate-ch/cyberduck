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

import ch.cyberduck.binding.foundation.NSArray;
import ch.cyberduck.binding.foundation.NSError;
import org.rococoa.cocoa.foundation.NSObject;
import ch.cyberduck.core.StringAppender;

import org.apache.commons.lang3.StringUtils;
import org.rococoa.ID;
import org.rococoa.ObjCClass;

/// <i>native declaration : :20</i>
public abstract class NSAlert extends org.rococoa.cocoa.appkit.NSAlert {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSAlert", _Class.class);

    public static final int NSAlertFirstButtonReturn = 1000;
    public static final int NSAlertSecondButtonReturn = 1001;
    public static final int NSAlertThirdButtonReturn = 1002;

    /// <i>native declaration : :54</i>
    public static final int NSAlertDefaultReturn = 1;
    /// <i>native declaration : :55</i>
    public static final int NSAlertAlternateReturn = 0;
    /// <i>native declaration : :56</i>
    public static final int NSAlertOtherReturn = -1;
    /// <i>native declaration : :57</i>
    public static final int NSAlertErrorReturn = -2;

    /// <i>native declaration : line 12</i>
    public static final int NSWarningAlertStyle = 0;
    /// <i>native declaration : line 13</i>
    public static final int NSInformationalAlertStyle = 1;
    /// <i>native declaration : line 14</i>
    public static final int NSCriticalAlertStyle = 2;

    public static NSAlert alert() {
        return CLASS.alloc().init();
    }

    public static NSAlert alertWithError(NSError error) {
        return CLASS.alertWithError(error);
    }

    public static NSAlert alert(String title, String message, String defaultButton, String alternateButton, String otherButton) {
        NSAlert alert = NSAlert.alert();
        alert.setMessageText(title);
        alert.setInformativeText(new StringAppender().append(message).toString());
        if(StringUtils.isNotBlank(defaultButton)) {
            // OK
            alert.addButtonWithTitle(defaultButton);
        }
        if(StringUtils.isNotBlank(otherButton)) {
            // Cancel
            alert.addButtonWithTitle(otherButton);
        }
        if(StringUtils.isNotBlank(alternateButton)) {
            alert.addButtonWithTitle(alternateButton);
        }
        return alert;
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSAlert._Class {
        NSAlert alloc();

        /**
         * Given an NSError, create an NSAlert that can be used to present the error to the user. The error's localized description, recovery suggestion, and recovery options will be used to set the alert's message text, informative text, and button titles, respectively.<br>
         * Original signature : <code>NSAlert* alertWithError(NSError*)</code><br>
         * <i>native declaration : :60</i>
         */
        NSAlert alertWithError(org.rococoa.cocoa.foundation.NSError error);

        /**
         * the following class method is for use by apps migrating from the C-based API.  Note that this returns an NSAlert that is equivalent to the one created in NSRunAlertPanel, so the layout, button return values, and key equivalents are the same as for the C-based API.<br>
         * Original signature : <code>NSAlert* alertWithMessageText(NSString*, NSString*, NSString*, NSString*, NSString*, null)</code><br>
         * <i>native declaration : :65</i>
         */
        NSAlert alertWithMessageText_defaultButton_alternateButton_otherButton_informativeTextWithFormat(
                String message, String defaultButton, String alternateButton, String otherButton, String format);
    }

    public abstract NSAlert init();






    /**
     * Original signature : <code>NSImage* icon()</code><br>
     * <i>native declaration : :75</i>
     */
    public abstract NSImage icon();

    /**
     * buttons are added from right to left (for left to right languages)<br>
     * Original signature : <code>NSButton* addButtonWithTitle(NSString*)</code><br>
     * <i>native declaration : :79</i>
     */
    public abstract NSButton addButtonWithTitle(String title);

    /**
     * get the buttons, where the rightmost button is at index 0<br>
     * Original signature : <code>NSArray* buttons()</code><br>
     * <i>native declaration : :81</i>
     */
    public abstract NSArray buttons();











    /**
     * -suppressionButton returns a suppression button which may be customized, including the title and the initial state.  You can also use this method to get the state of the button after the alert is dismissed, which may be stored in user defaults and checked before showing the alert again.  In order to show the suppression button in the alert panel, you must call -setShowsSuppressionButton:YES.<br>
     * Original signature : <code>NSButton* suppressionButton()</code><br>
     * <i>native declaration : :119</i>
     */
    public abstract NSButton suppressionButton();


    /**
     * Original signature : <code>NSView* accessoryView()</code><br>
     * <i>native declaration : :125</i>
     */
    public abstract NSView accessoryView();




    public void beginSheet(NSWindow window, org.rococoa.ID delegate, org.rococoa.Selector didEndSelector, ID contextInfo) {
        this.beginSheetModalForWindow_modalDelegate_didEndSelector_contextInfo(window, delegate, didEndSelector, contextInfo == null ? null : new com.sun.jna.Pointer(contextInfo.longValue()));
    }

    /**
     * return the application-modal panel or the document-modal sheet corresponding to this alert<br>
     * Original signature : <code>id window()</code><br>
     * <i>native declaration : :142</i>
     */
    public abstract NSWindow window();
}
