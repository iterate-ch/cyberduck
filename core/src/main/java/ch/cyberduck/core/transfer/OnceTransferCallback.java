package ch.cyberduck.core.transfer;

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

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Forward only the first notification to the delegate callback
 */
public final class OnceTransferCallback implements TransferCallback {
    private static final Logger log = LogManager.getLogger(OnceTransferCallback.class);

    private final TransferCallback proxy;
    private final AtomicBoolean notified = new AtomicBoolean();

    public OnceTransferCallback(final TransferCallback proxy) {
        this.proxy = proxy;
    }

    @Override
    public void complete(final Transfer transfer) {
        if(notified.compareAndSet(false, true)) {
            proxy.complete(transfer);
        }
        else {
            log.warn("Skip duplicate notification for {}", transfer);
        }
    }

    @Override
    public void incomplete(final Transfer transfer) {
        if(notified.compareAndSet(false, true)) {
            proxy.incomplete(transfer);
        }
        else {
            log.warn("Skip duplicate notification for {}", transfer);
        }
    }
}
