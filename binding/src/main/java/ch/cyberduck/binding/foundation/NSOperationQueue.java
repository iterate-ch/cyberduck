package ch.cyberduck.binding.foundation;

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

import org.rococoa.ObjCClass;
import org.rococoa.Rococoa;
import org.rococoa.cocoa.foundation.NSInteger;

/**
 * A queue that regulates the execution of operations.
 */
public abstract class NSOperationQueue extends NSObject {
    private static final _Class CLASS = Rococoa.createClass("NSOperationQueue", _Class.class);

    /**
     * @param name Name of the queue for debugging
     * @return Serial queue executing operations on a background thread
     */
    public static NSOperationQueue serial(final String name) {
        final NSOperationQueue queue = CLASS.alloc().init();
        queue.setName(name);
        queue.setMaxConcurrentOperationCount(new NSInteger(1));
        return queue;
    }

    public interface _Class extends ObjCClass {
        NSOperationQueue alloc();
    }

    public abstract NSOperationQueue init();

    public abstract void setName(String name);

    /**
     * @param count Maximum number of queued operations that can run at the same time
     */
    public abstract void setMaxConcurrentOperationCount(NSInteger count);
}
