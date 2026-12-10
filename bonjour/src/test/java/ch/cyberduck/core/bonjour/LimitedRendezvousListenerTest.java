package ch.cyberduck.core.bonjour;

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
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.TestProtocol;

import org.apache.commons.lang3.concurrent.TimedSemaphore;
import org.junit.Test;

import java.util.Collections;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;

public class LimitedRendezvousListenerTest {

    @Test
    public void testNoLimit() {
        final AtomicInteger count = new AtomicInteger();
        final LimitedRendezvousListener listener = new LimitedRendezvousListener(
                new TimedSemaphore(1L, TimeUnit.MINUTES, TimedSemaphore.NO_LIMIT), Collections.singleton(new CountingListener(count)));
        for(int i = 0; i < 10; i++) {
            listener.serviceResolved("h._sftp-ssh._tcp.local.", new Host(new TestProtocol(Scheme.sftp), "192.0.2.1"));
            listener.serviceLost(new Host(new TestProtocol(Scheme.sftp), "192.0.2.1"));
        }
        assertEquals(20, count.get());
        listener.quit();
    }

    @Test
    public void testLimit() {
        final AtomicInteger count = new AtomicInteger();
        final LimitedRendezvousListener listener = new LimitedRendezvousListener(
                new TimedSemaphore(1L, TimeUnit.MINUTES, 2), Collections.singleton(new CountingListener(count)));
        for(int i = 0; i < 10; i++) {
            listener.serviceResolved("h._sftp-ssh._tcp.local.", new Host(new TestProtocol(Scheme.sftp), "192.0.2.1"));
        }
        // Notifications exceeding limit are dropped
        assertEquals(2, count.get());
        listener.quit();
    }

    private static final class CountingListener implements RendezvousListener {
        private final AtomicInteger count;

        public CountingListener(final AtomicInteger count) {
            this.count = count;
        }

        @Override
        public void serviceResolved(final String identifier, final Host host) {
            count.incrementAndGet();
        }

        @Override
        public void serviceLost(final Host host) {
            count.incrementAndGet();
        }
    }
}
