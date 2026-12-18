package ch.cyberduck.core.http;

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

import ch.cyberduck.core.Host;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.transfer.TransferStatus;

/**
 * Decide if <code>Expect: 100-continue</code> should be sent with a request body. Waiting for the interim response
 * adds a round trip to every request. Only worth it for large request bodies where the server can reject the request
 * before the body is sent. Smaller request bodies are buffered and can be repeated after an authentication challenge
 * or redirect.
 */
public final class ExpectContinueStrategy {

    /**
     * Minimum length of request body to send header
     */
    private final long threshold;

    public ExpectContinueStrategy(final Host host) {
        // Request bodies not smaller than the buffer limit are streamed and cannot be repeated without the header
        this(Math.min(HostPreferencesFactory.get(host).getLong("http.expect-continue.threshold"),
                HostPreferencesFactory.get(host).getLong("http.request.entity.buffer.limit")));
    }

    public ExpectContinueStrategy(final long threshold) {
        this.threshold = threshold;
    }

    /**
     * @param length Content length of request body or -1 if unknown
     * @return True if header should be sent for request body with unknown length or at least the length of the threshold
     */
    public boolean isEnabled(final long length) {
        if(TransferStatus.UNKNOWN_LENGTH == length) {
            // Chunked transfer encoding
            return true;
        }
        if(0L == length) {
            return false;
        }
        return length >= threshold;
    }
}
