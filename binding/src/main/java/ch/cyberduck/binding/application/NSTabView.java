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
import org.rococoa.cocoa.foundation.NSObject;

import org.rococoa.ID;
import org.rococoa.cocoa.foundation.NSUInteger;

/// <i>native declaration : :23</i>
public abstract class NSTabView extends org.rococoa.cocoa.appkit.NSTabView {

    public interface Delegate {
        void tabView_didSelectTabViewItem(NSTabView tabView, NSTabViewItem tabViewItem);
    }









    /**
     * Original signature : <code>NSTabViewItem* selectedTabViewItem()</code><br>
     * return nil if none are selected<br>
     * <i>native declaration : :88</i>
     */
    public abstract NSTabViewItem selectedTabViewItem();

    /**
     * Original signature : <code>NSFont* font()</code><br>
     * returns font used for all tab labels.<br>
     * <i>native declaration : :89</i>
     */
    public abstract NSFont font();


    /**
     * Original signature : <code>NSArray* tabViewItems()</code><br>
     * <i>native declaration : :91</i>
     */
    public abstract NSArray tabViewItems();
















    /**
     * Original signature : <code>NSTabViewItem* tabViewItemAtIndex(NSInteger)</code><br>
     * May raise an NSRangeException<br>
     * <i>native declaration : :130</i>
     */
    public abstract NSTabViewItem tabViewItemAtIndex(org.rococoa.cocoa.foundation.NSInteger index);

}
