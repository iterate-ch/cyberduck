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
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.transfer.TransferStatus;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ExpectContinueStrategyTest {

    @Test
    public void testDefaultThreshold() {
        final ExpectContinueStrategy strategy = new ExpectContinueStrategy(new Host(new TestProtocol()));
        assertFalse(strategy.isEnabled(0L));
        assertFalse(strategy.isEnabled(4096L));
        assertFalse(strategy.isEnabled(1048575L));
        assertTrue(strategy.isEnabled(1048576L));
        assertTrue(strategy.isEnabled(5242880L));
    }

    @Test
    public void testUnknownLength() {
        assertTrue(new ExpectContinueStrategy(new Host(new TestProtocol())).isEnabled(TransferStatus.UNKNOWN_LENGTH));
    }

    @Test
    public void testThresholdDisabledForHost() {
        final Host host = new Host(new TestProtocol());
        host.setProperty("http.expect-continue.threshold", String.valueOf(0));
        final ExpectContinueStrategy strategy = new ExpectContinueStrategy(host);
        assertTrue(strategy.isEnabled(1L));
        assertTrue(strategy.isEnabled(4096L));
        // Never for empty request body
        assertFalse(strategy.isEnabled(0L));
    }

    @Test
    public void testThresholdCappedAtBufferLimit() {
        final Host host = new Host(new TestProtocol());
        host.setProperty("http.request.entity.buffer.limit", String.valueOf(524288));
        final ExpectContinueStrategy strategy = new ExpectContinueStrategy(host);
        assertFalse(strategy.isEnabled(524287L));
        // Streamed request body
        assertTrue(strategy.isEnabled(524288L));
        assertTrue(strategy.isEnabled(786432L));
    }
}
