package ch.cyberduck.core.threading;

/*
 * Copyright (c) 2002-2013 David Kocher. All rights reserved.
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
 * feedback@cyberduck.ch
 */

import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.io.StreamCancelation;
import ch.cyberduck.core.preferences.PreferencesFactory;

import java.util.concurrent.TimeUnit;

public class BackgroundActionPauser {
    /**
     * The delay to wait before execution of the action in seconds
     */
    private final Integer delay;

    private final Callback callback;

    public BackgroundActionPauser(final Callback callback) {
        this(callback, PreferencesFactory.get().getInteger("connection.retry.delay"));
    }

    /**
     * @param delay In seconds
     */
    public BackgroundActionPauser(final Callback callback, final Integer delay) {
        this.callback = callback;
        this.delay = delay;
    }

    /**
     * Block the calling thread until the delay has elapsed. Notifies callback with remaining delay every second.
     *
     * @throws ConnectionCanceledException Canceled in callback or thread is interrupted. The interrupt status of the thread
     *                                     is preserved.
     */
    public void await() throws ConnectionCanceledException {
        for(int remaining = delay; remaining > 0; remaining--) {
            callback.validate();
            callback.progress(remaining);
            try {
                TimeUnit.SECONDS.sleep(1L);
            }
            catch(InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ConnectionCanceledException(e);
            }
        }
    }

    public interface Callback extends StreamCancelation {
        /**
         * @param delay Remaining delay
         */
        void progress(final Integer delay);
    }
}
