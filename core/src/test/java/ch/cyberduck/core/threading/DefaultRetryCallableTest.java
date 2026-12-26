package ch.cyberduck.core.threading;

/*
 * Copyright (c) 2002-2021 iterate GmbH. All rights reserved.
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
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionRefusedException;
import ch.cyberduck.core.exception.RetriableAccessDeniedException;
import ch.cyberduck.core.transfer.TransferStatus;

import org.junit.Test;

import java.net.SocketException;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class DefaultRetryCallableTest {

    @Test
    public void testCall() throws Exception {
        final AtomicInteger count = new AtomicInteger();
        final DefaultRetryCallable<Void> c = new DefaultRetryCallable<>(new Host(new TestProtocol(Scheme.file)), 1, 0, new BackgroundExceptionCallable<Void>() {
            @Override
            public Void call() throws BackgroundException {
                count.incrementAndGet();
                throw new ConnectionRefusedException("d", new SocketException());
            }
        }, ProgressListener.noop, new TransferBackgroundActionState(new TransferStatus()));
        try {
            c.call();
            fail();
        }
        catch(ConnectionRefusedException e) {
            // Expected
        }
        assertEquals(2, count.get());
    }

    @Test
    public void testRetriableAccessDeniedRetriedUntilSuccess() throws Exception {
        final AtomicInteger count = new AtomicInteger();
        final DefaultRetryCallable<Integer> c = new DefaultRetryCallable<>(new Host(new TestProtocol(Scheme.file)), 3, 0, new BackgroundExceptionCallable<Integer>() {
            @Override
            public Integer call() throws BackgroundException {
                if(count.incrementAndGet() <= 3) {
                    throw new RetriableAccessDeniedException("d", Duration.ofMillis(1));
                }
                return count.get();
            }
        }, ProgressListener.noop, new TransferBackgroundActionState(new TransferStatus()));
        assertEquals(4, c.call().intValue());
    }

    @Test
    public void testRetriableAccessDeniedFailsAfterLimit() {
        final AtomicInteger count = new AtomicInteger();
        final DefaultRetryCallable<Void> c = new DefaultRetryCallable<>(new Host(new TestProtocol(Scheme.file)), 3, 0, new BackgroundExceptionCallable<Void>() {
            @Override
            public Void call() throws BackgroundException {
                count.incrementAndGet();
                throw new RetriableAccessDeniedException("d", Duration.ofMillis(1));
            }
        }, ProgressListener.noop, new TransferBackgroundActionState(new TransferStatus()));
        try {
            c.call();
            fail();
        }
        catch(RetriableAccessDeniedException e) {
            // Expected
        }
        catch(BackgroundException e) {
            fail(e.toString());
        }
        // Initial attempt plus 3 retries
        assertEquals(4, count.get());
    }

    @Test
    public void testNoRetryWhenInterruptedInPause() throws Exception {
        final AtomicInteger count = new AtomicInteger();
        final AtomicBoolean interrupted = new AtomicBoolean();
        final AtomicReference<BackgroundException> failure = new AtomicReference<>();
        final CountDownLatch paused = new CountDownLatch(1);
        final DefaultRetryCallable<Void> c = new DefaultRetryCallable<>(new Host(new TestProtocol(Scheme.file)), 3, 60, new BackgroundExceptionCallable<Void>() {
            @Override
            public Void call() throws BackgroundException {
                count.incrementAndGet();
                throw new RetriableAccessDeniedException("d", Duration.ofMillis(1));
            }
        }, new ProgressListener() {
            @Override
            public void message(final String message) {
                paused.countDown();
            }
        }, new TransferBackgroundActionState(new TransferStatus()));
        final ExecutorService pool = Executors.newSingleThreadExecutor();
        pool.execute(() -> {
            try {
                c.call();
            }
            catch(BackgroundException e) {
                failure.set(e);
            }
            interrupted.set(Thread.currentThread().isInterrupted());
        });
        assertTrue(paused.await(10L, TimeUnit.SECONDS));
        pool.shutdownNow();
        assertTrue(pool.awaitTermination(10L, TimeUnit.SECONDS));
        assertTrue(failure.get() instanceof RetriableAccessDeniedException);
        assertTrue(interrupted.get());
        assertEquals(1, count.get());
    }
}
