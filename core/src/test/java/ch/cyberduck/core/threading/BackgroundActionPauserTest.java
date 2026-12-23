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
 * Bug fixes, suggestions and comments should be sent to feedback@cyberduck.ch
 */

import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public class BackgroundActionPauserTest {

    @Test
    public void testAwait() throws Exception {
        final AbstractBackgroundAction action = new AbstractBackgroundAction() {
            @Override
            public Object run() throws BackgroundException {
                throw new BackgroundException(new RuntimeException("f"));
            }
        };
        try {
            action.call();
            fail();
        }
        catch(BackgroundException e) {
            //
        }
        new BackgroundActionPauser(new BackgroundActionPauser.Callback() {
            @Override
            public void validate() throws ConnectionCanceledException {
                if(action.isCanceled()) {
                    throw new ConnectionCanceledException();
                }
            }

            @Override
            public void progress(final Integer delay) {
                //
            }
        }).await();
    }

    @Test
    public void testAwaitProgress() throws Exception {
        final Set<Thread> before = new HashSet<>(Thread.getAllStackTraces().keySet());
        final List<Integer> progress = new ArrayList<>();
        final Set<Thread> threads = new HashSet<>();
        final long start = System.nanoTime();
        new BackgroundActionPauser(new BackgroundActionPauser.Callback() {
            @Override
            public void validate() {
                //
            }

            @Override
            public void progress(final Integer delay) {
                progress.add(delay);
                threads.add(Thread.currentThread());
            }
        }, 2).await();
        assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) >= 1900L);
        assertEquals(Arrays.asList(2, 1), progress);
        assertEquals(Collections.singleton(Thread.currentThread()), threads);
        // No timer thread left behind
        for(Thread t : Thread.getAllStackTraces().keySet()) {
            if(!before.contains(t)) {
                assertFalse(t.getName(), t.getName().startsWith("Timer-"));
            }
        }
    }

    @Test(timeout = 10000L)
    public void testAwaitCanceled() {
        final List<Integer> progress = new ArrayList<>();
        final BackgroundActionPauser pauser = new BackgroundActionPauser(new BackgroundActionPauser.Callback() {
            @Override
            public void validate() throws ConnectionCanceledException {
                if(!progress.isEmpty()) {
                    throw new ConnectionCanceledException();
                }
            }

            @Override
            public void progress(final Integer delay) {
                progress.add(delay);
            }
        }, 60);
        assertThrows(ConnectionCanceledException.class, pauser::await);
        assertEquals(Collections.singletonList(60), progress);
    }

    @Test
    public void testAwaitInterrupted() throws Exception {
        final CountDownLatch paused = new CountDownLatch(1);
        final AtomicReference<Exception> failure = new AtomicReference<>();
        final AtomicBoolean interrupted = new AtomicBoolean();
        final Thread t = new Thread(() -> {
            try {
                new BackgroundActionPauser(new BackgroundActionPauser.Callback() {
                    @Override
                    public void validate() {
                        //
                    }

                    @Override
                    public void progress(final Integer delay) {
                        paused.countDown();
                    }
                }, 60).await();
            }
            catch(ConnectionCanceledException e) {
                failure.set(e);
            }
            interrupted.set(Thread.currentThread().isInterrupted());
        });
        t.setDaemon(true);
        t.start();
        assertTrue(paused.await(10L, TimeUnit.SECONDS));
        t.interrupt();
        t.join(TimeUnit.SECONDS.toMillis(10L));
        assertFalse(t.isAlive());
        assertTrue(failure.get() instanceof ConnectionCanceledException);
        assertTrue(interrupted.get());
    }
}
