package ch.cyberduck.binding.application;

/*
 * Copyright (c) 2002-2016 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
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
 */

import org.rococoa.ObjCClass;
import org.rococoa.cocoa.foundation.NSRect;

public abstract class NSSearchField extends org.rococoa.cocoa.appkit.NSSearchField {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSSearchField", _Class.class);

    public static NSSearchField searchField() {
        return CLASS.alloc().init();
    }

    public static NSSearchField searchFieldWithFrame(NSRect frameRect) {
        return CLASS.alloc().initWithFrame(frameRect);
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSSearchField._Class {
        NSSearchField alloc();
    }

    @Override
    public abstract NSSearchField init();

    @Override
    public abstract NSSearchField initWithFrame(NSRect frameRect);




}
