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

import org.rococoa.cocoa.foundation.FoundationConstants;
import org.rococoa.cocoa.foundation.NSError;
import org.rococoa.cocoa.foundation.NSInteger;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.rococoa.ID;
import org.rococoa.ObjCBlock;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Wraps an Objective-C completion handler block of type <code>void (^)(NSError *)</code> passed to a delegate
 * callback.
 * <p>
 * The block is copied on creation to allow invoking it after the delegate callback has returned and is released
 * after it has been invoked once.
 */
public final class ErrorCompletionHandler {
    private static final Logger log = LogManager.getLogger(ErrorCompletionHandler.class);

    private final ObjCBlock block;
    private final AtomicBoolean invoked = new AtomicBoolean();

    /**
     * @param block Completion handler block passed to delegate callback
     */
    public ErrorCompletionHandler(final ID block) {
        this.block = ObjCBlock.wrap(block);
    }

    /**
     * Invoke completion handler with no error
     */
    public void success() {
        this.invoke(null);
    }

    /**
     * Invoke completion handler with error
     *
     * @param description Localized description of failure
     */
    public void failure(final String description) {
        this.invoke(NSError.CLASS.errorWithDomain_code_userInfo(FoundationConstants.NSCocoaErrorDomain().toString(),
                new NSInteger(FoundationConstants.NSFileWriteUnknownError),
                org.rococoa.cocoa.foundation.NSDictionary.CLASS.dictionaryWithObject_forKey(
                        org.rococoa.cocoa.foundation.NSString.CLASS.stringWithString(description).id(),
                        FoundationConstants.NSLocalizedDescriptionKey().id())));
    }

    private void invoke(final NSError error) {
        if(!invoked.compareAndSet(false, true)) {
            log.warn("Skip invoking completion handler {} more than once", block);
            return;
        }
        log.debug("Invoke completion handler {} with error {}", block, error);
        try {
            block.invokeVoid(error);
        }
        finally {
            block.close();
        }
    }
}
