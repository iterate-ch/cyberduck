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

import ch.cyberduck.binding.application.NSPopover;
import ch.cyberduck.binding.application.NSWindow;
import org.rococoa.cocoa.foundation.NSNotification;

/**
 * A set of optional methods that a popover delegate can implement to provide additional or custom functionality.
 */
public interface PopoverDelegate {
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
