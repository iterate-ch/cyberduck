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

/// <i>native declaration : :83</i>
public abstract class NSPanel extends org.rococoa.cocoa.appkit.NSPanel {






    /// <i>native declaration : :61</i>
    public static final int NSOKButton = 1;
    /// <i>native declaration : :62</i>
    public static final int NSCancelButton = 0;
    /// <i>native declaration : :67</i>
    public static final int NSUtilityWindowMask = 1 << 4;
    /// <i>native declaration : :68</i>
    public static final int NSDocModalWindowMask = 1 << 6;
    /**
     * specify a panel that does not activate owning application<br>
     * <i>native declaration : :73</i>
     */
    public static final int NSNonactivatingPanelMask = 1 << 7;
    /**
     * specify a heads up display panel<br>
     * <i>native declaration : :79</i>
     */
    public static final int NSHUDWindowMask = 1 << 13;
}
