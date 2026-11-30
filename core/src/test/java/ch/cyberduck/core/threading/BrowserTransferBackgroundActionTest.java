package ch.cyberduck.core.threading;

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

import ch.cyberduck.core.AbstractController;
import ch.cyberduck.core.DisabledPasswordCallback;
import ch.cyberduck.core.DisabledTranscriptListener;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.TestLoginConnectionService;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.pool.StatelessSessionPool;
import ch.cyberduck.core.transfer.DisabledTransferPrompt;
import ch.cyberduck.core.transfer.DownloadTransfer;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferCallback;
import ch.cyberduck.core.transfer.TransferQueue;
import ch.cyberduck.core.vault.DefaultVaultRegistry;

import org.junit.Test;

import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class BrowserTransferBackgroundActionTest {

    private final AbstractController controller = new AbstractController() {
        @Override
        public void invoke(final MainAction runnable, final boolean wait) {
            runnable.run();
        }
    };

    private final AtomicInteger complete = new AtomicInteger();
    private final AtomicInteger incomplete = new AtomicInteger();

    private BrowserTransferBackgroundAction create() {
        final Host host = new Host(new TestProtocol(), "l");
        return new BrowserTransferBackgroundAction(controller, new StatelessSessionPool(
                new TestLoginConnectionService(), new NullSession(host),
                new DisabledTranscriptListener(), new DefaultVaultRegistry(new DisabledPasswordCallback())),
                new TransferQueue(), new DownloadTransfer(host, Collections.emptyList()), new TransferCallback() {
            @Override
            public void complete(final Transfer transfer) {
                complete.incrementAndGet();
            }

            @Override
            public void incomplete(final Transfer transfer) {
                incomplete.incrementAndGet();
            }
        }, new DisabledTransferPrompt());
    }

    @Test
    public void testCancelBeforeStart() {
        final BrowserTransferBackgroundAction action = this.create();
        action.cancel();
        assertEquals(1, incomplete.get());
        // Canceled action is skipped when scheduled
        assertNull(new BackgroundCallable<>(action, controller).call());
        action.cancel();
        assertEquals(0, complete.get());
        assertEquals(1, incomplete.get());
    }

    @Test
    public void testCancelRunning() {
        final BrowserTransferBackgroundAction action = this.create();
        action.prepare();
        action.cancel();
        // Notified when finished
        assertEquals(0, incomplete.get());
        action.finish();
        assertEquals(0, complete.get());
        assertEquals(1, incomplete.get());
    }
}
