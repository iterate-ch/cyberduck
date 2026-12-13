package ch.cyberduck.binding.application;

/*
 * Copyright (c) 2002-2024 iterate GmbH. All rights reserved.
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

import ch.cyberduck.binding.foundation.NSNotification;

import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.cocoa.foundation.NSRect;
import org.rococoa.cocoa.foundation.NSSize;

/**
 * A means to display additional content related to existing content on the screen.
 */
public abstract class NSPopover extends org.rococoa.cocoa.appkit.NSPopover {
    private static final NSPopover._Class CLASS = org.rococoa.Rococoa.createClass("NSPopover", NSPopover._Class.class);

    public interface _Class extends org.rococoa.cocoa.appkit.NSPopover._Class {
        NSPopover alloc();
    }

    @Override
    public abstract NSPopover init();

    public static NSPopover create() {
        return CLASS.alloc().init();
    }

    /**
     * Your application assumes responsibility for closing the popover. AppKit will still close the popover in a
     * limited number of circumstances. For instance, AppKit will attempt to close the popover when the window of
     * its positioningView is closed.  The exact interactions in which AppKit will close the popover are not guaranteed.
     * You may consider implementing -cancel: to close the popover when the escape key is pressed.
     */
    public static final int NSPopoverBehaviorApplicationDefined = 0;

    /**
     * AppKit will close the popover when the user interacts with a user interface element outside the popover.
     * Note that interacting with menus or panels that become key only when needed will not cause a transient
     * popover to close.  The exact interactions that will cause transient popovers to close are not specified.
     */
    public static final int NSPopoverBehaviorTransient = 1;

    /**
     * AppKit will close the popover when the user interacts with user interface elements in the window containing
     * the popover's positioning view.  Semi-transient popovers cannot be shown relative to views in other popovers,
     * nor can they be shown relative to views in child windows.  The exact interactions that cause semi-transient
     * popovers to close are not specified.
     */
    public static final int NSPopoverBehaviorSemitransient = 2;






    /**
     * You must set the content view controller of the popover before the popover is shown. Changes to the popover’s content
     * view controller while the popover is shown will cause the popover to animate if the animates property is true.
     *
     * @return The view controller that manages the content of the popover.
     */
    public abstract NSViewController contentViewController();








    /**
     * A set of optional methods that a popover delegate can implement to provide additional or custom functionality.
     */
    public interface NSPopoverDelegate {
        /**
         * Detaches the popover creating a window containing the content.
         * <p>
         * You should not remove the popover’s content view as part of your implementation of this method.
         * <p>
         * The popover and the detachable window may be shown at the same time and therefore cannot share a content view or content view controller.
         * <p>
         * If the popover and the detachable window should have the same content, you should define the content in a separate nib file and use a view controller to instantiate separate copies of the content for the popover and the detachable window.
         * <p>
         * The popover will animate to appear as though it morphs into the detachable window (unless the popover’s animates property is set to false). The exact animation used is not guaranteed.
         * <p>
         * If there is no delegate, the delegate does not implement this method, or the delegate returns nil, the popup will not be displayed detached.
         *
         * @param popover The popover.
         * @return Returns a window instance to which the popover should be detached.
         */
        NSWindow detachableWindowForPopover(NSPopover popover);

        boolean popoverShouldClose(NSPopover popover);

        /**
         * @since macOS 10.10+
         */
        boolean popoverShouldDetach(NSPopover popover);

        void popoverDidDetach(NSPopover popover);

        void popoverWillShow(NSNotification notification);

        void popoverDidShow(NSNotification notification);

        void popoverWillClose(NSNotification notification);

        void popoverDidClose(NSNotification notification);
    }

    /**
     * The userInfo key containing the reason for the NSPopoverWillCloseNotification.
     */
    public static final String NSPopoverCloseReasonKey = "NSPopoverCloseReasonKey";

    /**
     * Values that specify the reason for the NSPopoverWillCloseNotification notification.
     */
    public static class NSPopoverCloseReasonValue {
        /**
         * Specifies that the popover has been closed because it is being detached to a window.
         */
        public static final String NSPopoverCloseReasonDetachToWindow = "NSPopoverCloseReasonDetachToWindow";
        /**
         * Specifies that the popover has been closed in a standard way.
         */
        public static final String NSPopoverCloseReasonStandard = "NSPopoverCloseReasonStandard";
    }
}
