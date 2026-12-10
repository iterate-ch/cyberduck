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
import ch.cyberduck.core.ProtocolFactory;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.preferences.PreferencesFactory;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class AbstractRendezvousTest {

    private final List<Host> resolved = new ArrayList<>();
    private final List<Host> lost = new ArrayList<>();

    private AbstractRendezvous bonjour;

    @Before
    public void setup() {
        PreferencesFactory.get().setProperty("rendezvous.notification.limit", 100);
        bonjour = new AbstractRendezvous(new ProtocolFactory(Collections.singleton(new TestProtocol(Scheme.sftp)))) {
        };
        bonjour.addListener(new RendezvousListener() {
            @Override
            public void serviceResolved(final String identifier, final Host host) {
                resolved.add(host);
            }

            @Override
            public void serviceLost(final Host host) {
                lost.add(host);
            }
        });
    }

    @Test
    public void testAddUnchanged() {
        final Host h = new Host(new TestProtocol(Scheme.sftp), "192.0.2.1", 22);
        bonjour.add("h._sftp-ssh._tcp.local.", h);
        // Resolved again on another interface
        bonjour.add("h._sftp-ssh._tcp.local.", new Host(new TestProtocol(Scheme.sftp), "192.0.2.1", 22));
        assertEquals(1, bonjour.numberOfServices());
        assertSame(h, bonjour.getService(0));
        assertEquals(Collections.singletonList(h), resolved);
        assertTrue(lost.isEmpty());
        bonjour.remove("h._sftp-ssh._tcp.local.");
        assertEquals(0, bonjour.numberOfServices());
        assertEquals(Collections.singletonList(h), lost);
    }

    @Test
    public void testAddChanged() {
        final Host h = new Host(new TestProtocol(Scheme.sftp), "192.0.2.1", 22);
        bonjour.add("h._sftp-ssh._tcp.local.", h);
        final Host changed = new Host(new TestProtocol(Scheme.sftp), "192.0.2.1", 2222);
        bonjour.add("h._sftp-ssh._tcp.local.", changed);
        assertEquals(1, bonjour.numberOfServices());
        assertSame(changed, bonjour.getService(0));
        assertEquals(Arrays.asList(h, changed), resolved);
        assertEquals(Collections.singletonList(h), lost);
        bonjour.remove("h._sftp-ssh._tcp.local.");
        assertEquals(0, bonjour.numberOfServices());
        assertEquals(Arrays.asList(h, changed), lost);
    }
}
