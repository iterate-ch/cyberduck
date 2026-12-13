package ch.cyberduck.binding;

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

import ch.cyberduck.binding.application.NSWindow;
import org.rococoa.cocoa.foundation.NSNotification;

public interface WindowDelegate {
    /**
     * Tells the delegate that the user has attempted to close a window or the window has received a performClose:
     * message. This method is optional.
     * <p/>
     * This method may not always be called during window closing. Specifically, this method is not called when a
     * user quits an application. You can find additional information on application termination in Graceful
     * Application Termination.
     *
     * @param sender
     * @return
     */
    boolean windowShouldClose(NSWindow sender);

    /**
     * Tells the delegate that the user has attempted to close a window or the window has received a performClose:
     * message. This method is optional.
     * <p/>
     * You can retrieve the NSWindow object in question by sending object to notification.
     *
     * @param notification
     */
    void windowWillClose(NSNotification notification);

    /**
     * Notifies the delegate that the window is about to open a sheet.
     *
     * @param notification
     */
    void windowWillBeginSheet(NSNotification notification);

    /**
     * Informs the delegate that the window has become the key window. This method is optional.
     * <p/>
     * You can retrieve the window object in question by sending object to notification.
     *
     * @param notification
     */
    void windowDidBecomeKey(NSNotification notification);

    void windowDidBecomeMain(NSNotification notification);

    /**
     * Informs the delegate that the window has resigned key window status. This method is optional.
     * <p/>
     * You can retrieve the window object in question by sending object to notification.
     *
     * @param notification
     */
    void windowDidResignKey(NSNotification notification);

    void windowDidResignMain(NSNotification notification);
}
