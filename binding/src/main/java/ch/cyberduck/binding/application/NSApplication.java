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
import ch.cyberduck.binding.foundation.NSDate;
import ch.cyberduck.binding.foundation.NSDictionary;
import ch.cyberduck.binding.foundation.NSNotification;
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

    public interface Delegate {
        /**
         * Tells the delegate to open a single file.
         * <p>
         * Sent directly by theApplication to the delegate. The method should open the file filename, returning YES if
         * the file is successfully opened, and NO otherwise. If the user started up the application by double-clicking
         * a file, the delegate receives the application:openFile: message before receiving
         * applicationDidFinishLaunching:. (applicationWillFinishLaunching: is sent before application:openFile:.)
         *
         * @param app      The application object associated with the delegate.
         * @param filename The name of the file to open.
         * @return YES if the file was successfully opened or NO if it was not.
         */
        boolean application_openFile(NSApplication app, String filename);

        /**
         * Tells the delegate to open a temporary file.
         * <p>
         * <p>
         * Sent directly by theApplication to the delegate. The method should attempt to open the file filename,
         * returning YES if the file is successfully opened, and NO otherwise.
         * <p>
         * By design, a file opened through this method is assumed to be temporary—it’s the application’s responsibility
         * to remove the file at the appropriate time.
         *
         * @param app      The application object associated with the delegate.
         * @param filename The name of the temporary file to open.
         * @return YES if the file was successfully opened or NO if it was not.
         */
        boolean application_openTempFile(NSApplication app, String filename);

        /**
         * Invoked immediately before opening an untitled file.
         * <p>
         * Use this method to decide whether the application should open a new, untitled file. Note that
         * applicationOpenUntitledFile: is invoked if this method returns YES.
         *
         * @param sender The application object associated with the delegate.
         * @return YES if the application should open a new untitled file or NO if it should not.
         */
        boolean applicationShouldOpenUntitledFile(NSApplication sender);

        /**
         * Tells the delegate to open an untitled file.
         * <p>
         * Sent directly by theApplication to the delegate to request that a new, untitled file be opened.
         *
         * @param sender The application object associated with the delegate.
         * @return YES if the file was successfully opened or NO if it was not.
         */
        boolean applicationOpenUntitledFile(NSApplication sender);

        /**
         * Sent by the application to the delegate prior to default behavior to reopen (rapp) AppleEvents.
         * <p>
         * These events are sent whenever the Finder reactivates an already running application because someone
         * double-clicked it again or used the dock to activate it.
         * <p>
         * By default the Application Kit will handle this event by checking whether there are any visible NSWindow (not
         * NSPanel) objects, and, if there are none, it goes through the standard untitled document creation (the same
         * as it does if theApplication is launched without any document to open). For most document-based applications,
         * an untitled document will be created.
         * <p>
         * The application delegate will also get a chance to respond to the normal untitled document delegate methods.
         * If you implement this method in your application delegate, it will be called before any of the default
         * behavior happens. If you return YES, then NSApplication will proceed as normal. If you return NO, then
         * NSApplication will do nothing. So, you can either implement this method with a version that does nothing, and
         * return NO if you do not want anything to happen at all (not recommended), or you can implement this method,
         * handle the event yourself in some custom way, and return NO.
         * <p>
         * Miniaturized windows, windows in the Dock, are considered visible by this method, and cause flag to return
         * YES, despite the fact that miniaturized windows return NO when sent an visible message.
         *
         * @param app                 The application object.
         * @param visibleWindowsFound Indicates whether the NSApplication object found any visible windows in your
         *                            application. You can use this value as an indication of whether the application
         *                            would do anything if you return YES.
         * @return YES if you want the application to perform its normal tasks or NO if you want the application to do
         * nothing.
         */
        boolean applicationShouldHandleReopen_hasVisibleWindows(NSApplication app, boolean visibleWindowsFound);

        /**
         * Sent by the default notification center immediately before the application object is initialized.
         *
         * @param notification A notification named NSApplicationWillFinishLaunchingNotification. Calling the object
         *                     method of this notification returns the NSApplication object itself.
         */
        default void applicationWillFinishLaunching(final NSNotification notification) {
            log.debug(notification);
        }

        /**
         * Sent by the default notification center after the application has been launched and initialized but before it
         * has received its first event.
         * <p>
         * Delegates can implement this method to perform further initialization. This method is called after the
         * application’s main run loop has been started but before it has processed any events. If the application was
         * launched by the user opening a file, the delegate’s application:openFile: method is called before this
         * method. If you want to perform initialization before any files are opened, implement the
         * applicationWillFinishLaunching: method in your delegate, which is called before application:openFile:.)
         *
         * @param notification A notification named NSApplicationDidFinishLaunchingNotification. Calling the object
         *                     method of this notification returns the NSApplication object itself.
         */
        default void applicationDidFinishLaunching(final NSNotification notification) {
            log.debug(notification);
        }

        /**
         * Sent to notify the delegate that the application is about to terminate.
         * <p>
         * This method is called after the application’s Quit menu item has been selected, or after the terminate:
         * method has been called. Generally, you should return NSTerminateNow to allow the termination to complete, but
         * you can cancel the termination process or delay it somewhat as needed. For example, you might delay
         * termination to finish processing some critical data but then terminate the application as soon as you are
         * done by calling the replyToApplicationShouldTerminate: method.
         *
         * @param app The application object that is about to be terminated.
         * @return One of the values defined in NSApplicationTerminateReply constants indicating whether the application
         * should terminate. For compatibility reasons, a return value of NO is equivalent to NSTerminateCancel, and a
         * return value of YES is equivalent to NSTerminateNow.
         */
        NSUInteger applicationShouldTerminate(NSApplication app);

        default void applicationWillTerminate(final NSNotification notification) {
            log.debug(notification);
        }

        /**
         * Invoked when the user closes the last window the application has open.
         * <p>
         * The application sends this message to your delegate when the application’s last window is closed. It sends
         * this message regardless of whether there are still panels open. (A panel in this case is defined as being an
         * instance of NSPanel or one of its subclasses.)
         * <p>
         * If your implementation returns NO, control returns to the main event loop and the application is not
         * terminated. If you return YES, your delegate’s applicationShouldTerminate: method is subsequently invoked to
         * confirm that the application should be terminated.
         *
         * @param app The application object whose last window was closed.
         * @return NO if the application should not be terminated when its last window is closed; otherwise, YES to
         * terminate the application.
         */
        boolean applicationShouldTerminateAfterLastWindowClosed(NSApplication app);

        /**
         * Sent by the default notification center immediately before the application becomes active.
         *
         * @param notification A notification named NSApplicationWillBecomeActiveNotification. Calling the object method
         *                     of this notification returns the NSApplication object itself.
         */
        default void applicationWillBecomeActive(final NSNotification notification) {
            log.debug(notification);
        }

        /**
         * Sent by the default notification center immediately after the application becomes active.
         *
         * @param notification A notification named NSApplicationDidBecomeActiveNotification. Calling the object method
         *                     of this notification returns the NSApplication object itself.
         */
        default void applicationDidBecomeActive(final NSNotification notification) {
            log.debug(notification);
        }

        /**
         * Sent by the default notification center immediately before the application is deactivated.
         *
         * @param notification A notification named NSApplicationWillResignActiveNotification. Calling the object method
         *                     of this notification returns the NSApplication object itself.
         */
        default void applicationWillResignActive(final NSNotification notification) {
            log.debug(notification);
        }

        /**
         * Sent by the default notification center immediately after the application is deactivated.
         *
         * @param notification A notification named NSApplicationDidResignActiveNotification. Calling the object method
         *                     of this notification returns the NSApplication object itself.
         */
        default void applicationDidResignActive(final NSNotification notification) {
            log.debug(notification);
        }
    }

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
