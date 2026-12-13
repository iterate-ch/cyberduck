package ch.cyberduck.binding.application;

/*
 * Copyright (c) 2002-2015 David Kocher. All rights reserved.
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
 * Bug fixes, suggestions and comments should be sent to feedback@cyberduck.ch
 */

import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.appkit.NSStatusBar;
import org.junit.Ignore;
import org.junit.Test;

import static org.junit.Assert.assertNotNull;

@Ignore
public class NSStatusBarTest {

    @Test
    public void testSystemStatusBar() {
        assertNotNull(NSStatusBar.CLASS.systemStatusBar());
        assertNotNull(NSStatusBar.CLASS.systemStatusBar().statusItemWithLength(new CGFloat(AppKitConstants.NSSquareStatusItemLength)));
    }
}