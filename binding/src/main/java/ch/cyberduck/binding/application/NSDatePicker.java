package ch.cyberduck.binding.application;

/*
 * Copyright (c) 2002-2017 iterate GmbH. All rights reserved.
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


import ch.cyberduck.binding.foundation.NSDate;

import org.rococoa.ObjCClass;

public abstract class NSDatePicker extends org.rococoa.cocoa.appkit.NSDatePicker {
    private static final NSButton._Class CLASS = org.rococoa.Rococoa.createClass("NSDatePicker", NSButton._Class.class);

    public interface _Class extends org.rococoa.cocoa.appkit.NSDatePicker._Class {
        NSDatePicker alloc();
    }

    public abstract NSDate dateValue();

}
