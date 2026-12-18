package ch.cyberduck.binding.application;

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

import ch.cyberduck.binding.foundation.NSArray;
import ch.cyberduck.binding.foundation.NSObject;

/**
 * A single item on a pasteboard. Available in macOS 10.6+
 */
public abstract class NSPasteboardItem extends NSObject {

    /**
     * @return Uniform type identifiers of the data the item provides
     */
    public abstract NSArray types();

    /**
     * @param type Uniform type identifier
     * @return String value for type or null if the item has no data for type
     */
    public abstract String stringForType(String type);
}
