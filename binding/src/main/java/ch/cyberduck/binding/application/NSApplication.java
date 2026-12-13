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

import org.rococoa.cocoa.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSDate;
import org.rococoa.cocoa.foundation.NSDictionary;
import org.rococoa.cocoa.foundation.NSNotification;
import org.rococoa.cocoa.foundation.NSObject;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.Rococoa;
import org.rococoa.Selector;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSUInteger;

public abstract class NSApplication extends org.rococoa.cocoa.appkit.NSApplication {
    public static final _Class CLASS = Rococoa.createClass("NSApplication", _Class.class); //$NON-NLS-1$

    private static final Logger log = LogManager.getLogger(NSApplication.class);


    public static final NSUInteger NSTerminateCancel = new NSUInteger(0);
    public static final NSUInteger NSTerminateNow = new NSUInteger(1);
    public static final NSUInteger NSTerminateLater = new NSUInteger(2);

    public interface _Class extends org.rococoa.cocoa.appkit.NSApplication._Class {
        /**
         * Returns the application instance, creating it if it doesn’t exist yet.
         * <p>
         * This method also makes a connection to the window server and completes other initialization. Your program
         * should invoke this method as one of the first statements in main();
         *
         * @return The shared application object.
         */
        NSApplication sharedApplication();
    }

    public static NSApplication sharedApplication() {
        return CLASS.sharedApplication();
    }

    public abstract NSArray windows();







    /**
     * Original signature : <code>NSWindow* windowWithWindowNumber(NSInteger)</code><br>
     * <i>native declaration : :114</i>
     */
    public abstract NSWindow windowWithWindowNumber(org.rococoa.cocoa.foundation.NSInteger windowNum);

    /**
     * Original signature : <code>NSWindow* mainWindow()</code><br>
     * <i>native declaration : :115</i>
     */
    public abstract NSWindow mainWindow();

    /**
     * Original signature : <code>NSWindow* keyWindow()</code><br>
     * <i>native declaration : :116</i>
     */
    public abstract NSWindow keyWindow();















    /**
     * Original signature : <code>NSWindow* modalWindow()</code><br>
     * <i>native declaration : :133</i>
     */
    public abstract NSWindow modalWindow();





    /**
     * A key value coding compliant get-accessor for the orderedDocuments to-many-relationship declared in Cocoa's
     * definition of the Standard Suite.  Return an array of currently open scriptable documents, in a predictable order
     * that will be meaningful to script writers.  NSApplication's implementation of this method returns pointers to all
     * NSDocuments in the front-to-back order of each document's frontmost window.  NSDocuments that have no associated
     * windows are at the end of the array.<br> Original signature : <code>NSArray* orderedDocuments()</code><br>
     * <i>from NSScripting native declaration : :14</i>
     */
    public abstract NSArray orderedDocuments();

    /**
     * A key value coding compliant get-accessor for the orderedWindows to-many-relationship declared in Cocoa's
     * definition of the Standard Suite.  Return an array of currently open scriptable windows, including hidden
     * windows, but typically not includings things like panels.<br> Original signature : <code>NSArray*
     * orderedWindows()</code><br>
     * <i>from NSScripting native declaration : :17</i>
     */
    public abstract NSArray orderedWindows();


    public void beginSheet(NSWindow sheet, NSWindow docWindow, ID modalDelegate, Selector didEndSelector, ID contextInfo) {
        this.beginSheet_modalForWindow_modalDelegate_didEndSelector_contextInfo(sheet, docWindow, modalDelegate, didEndSelector, contextInfo == null ? null : new com.sun.jna.Pointer(contextInfo.longValue()));
    }



    public void endSheet(NSWindow sheet, int returnCode) {
        this.endSheet_returnCode(sheet, new NSInteger(returnCode));
    }






    /**
     * Original signature : <code>NSEvent* currentEvent()</code><br>
     * <i>native declaration : :167</i>
     */
    public abstract NSEvent currentEvent();





    /**
     * Original signature : <code>NSMenu* mainMenu()</code><br>
     * <i>native declaration : :177</i>
     */
    public abstract NSMenu mainMenu();


    /**
     * Original signature : <code>NSImage* applicationIconImage()</code><br>
     * <i>native declaration : :180</i>
     */
    public abstract NSImage applicationIconImage();

    /**
     * Original signature : <code>NSDockTile* dockTile()</code><br>
     * <i>native declaration : :183</i>
     */
    public abstract NSDockTile dockTile();





    /**
     * Original signature : <code>NSMenu* windowsMenu()</code><br>
     * <i>from NSWindowsMenu native declaration : :210</i>
     */
    public abstract NSMenu windowsMenu();








    /**
     * Original signature : <code>NSMenu* servicesMenu()</code><br>
     * <i>from NSServicesMenu native declaration : :276</i>
     */
    public abstract NSMenu servicesMenu();








    public enum NSApplicationActivationPolicy {
        /* The application is an ordinary app that appears in the Dock and may have a user interface.  This is the
         default for bundled apps, unless overridden in the Info.plist. */
        NSApplicationActivationPolicyRegular,
        /* The application does not appear in the Dock and does not have a menu bar, but it may be activated
        programmatically or by clicking on one of its windows.  This corresponds to LSUIElement=1 in the Info.plist. */
        NSApplicationActivationPolicyAccessory
    }
}
