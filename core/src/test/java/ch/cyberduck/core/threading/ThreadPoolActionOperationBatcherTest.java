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

import ch.cyberduck.core.preferences.PreferencesFactory;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Field;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.*;

public class ThreadPoolActionOperationBatcherTest {

    /**
     * In order of occurrence. Recorded by the worker thread.
     */
    private static final BlockingQueue<Event> events = new LinkedBlockingQueue<>();

    @Before
    public void configure() throws Exception {
        PreferencesFactory.get().setProperty("factory.autorelease.class", RecordingActionOperationBatcher.class.getName());
        reset();
        events.clear();
    }

    @After
    public void restore() throws Exception {
        PreferencesFactory.get().deleteProperty("factory.autorelease.class");
        reset();
    }

    /**
     * Implementation class is only read once from preferences
     */
    private static void reset() throws Exception {
        final Field singleton = ActionOperationBatcherFactory.class.getDeclaredField("singleton");
        singleton.setAccessible(true);
        singleton.set(null, null);
    }

    @Test
    public void testDefaultThreadPool() throws Exception {
        final ThreadPool pool = new DefaultThreadPool("batcher", 1);
        try {
            pool.execute(new RecordingTask());
            // Created prior running the first task
            final Thread worker = assertEvent(Type.create, null);
            assertEvent(Type.run, worker);
            assertEvent(Type.operate, worker);
            pool.execute(new RecordingTask());
            // Same batcher for subsequent tasks run by the same thread
            assertEvent(Type.run, worker);
            assertEvent(Type.operate, worker);
            assertNull(events.poll(100L, TimeUnit.MILLISECONDS));
        }
        finally {
            pool.shutdown(false);
        }
    }

    @Test
    public void testDefaultThreadPoolTaskFailure() throws Exception {
        final AtomicBoolean handled = new AtomicBoolean();
        final ThreadPool pool = new DefaultThreadPool("batcher", 1, ThreadPool.Priority.norm, new LinkedBlockingQueue<>(),
                new Thread.UncaughtExceptionHandler() {
                    @Override
                    public void uncaughtException(final Thread t, final Throwable e) {
                        // Invoked again when the worker thread terminates
                        if(handled.compareAndSet(false, true)) {
                            throw new IllegalStateException(e);
                        }
                    }
                });
        try {
            final RecordingTask failure = new RecordingTask() {
                @Override
                public void run() {
                    super.run();
                    throw new IllegalArgumentException();
                }
            };
            // Not wrapped in future to have the failure thrown in the worker thread
            pool.executor().execute(failure);
            final Thread worker = assertEvent(Type.create, null);
            assertEvent(Type.run, worker);
            // Regardless of failure in task and in handler
            assertEvent(Type.operate, worker);
            pool.execute(new RecordingTask());
            // Worker thread is replaced after failure
            final Thread replacement = assertEvent(Type.create, null);
            assertNotSame(worker, replacement);
            assertEvent(Type.run, replacement);
            assertEvent(Type.operate, replacement);
            assertNull(events.poll(100L, TimeUnit.MILLISECONDS));
        }
        finally {
            pool.shutdown(false);
        }
    }

    @Test
    public void testScheduledThreadPool() throws Exception {
        final ScheduledThreadPool pool = new ScheduledThreadPool("batcher");
        try {
            pool.schedule(new RecordingTask(), 0L, TimeUnit.MILLISECONDS);
            // Created prior running the first task
            final Thread worker = assertEvent(Type.create, null);
            assertEvent(Type.run, worker);
            assertEvent(Type.operate, worker);
            pool.schedule(new RecordingTask(), 0L, TimeUnit.MILLISECONDS);
            // Same batcher for subsequent tasks run by the same thread
            assertEvent(Type.run, worker);
            assertEvent(Type.operate, worker);
            assertNull(events.poll(100L, TimeUnit.MILLISECONDS));
        }
        finally {
            pool.shutdown(false);
        }
    }

    /**
     * Wait for next event. The future of a task is done before the batcher is invoked.
     *
     * @param type   Expected type of event
     * @param thread Expected thread or null if not known
     * @return Thread the event was recorded by
     */
    private static Thread assertEvent(final Type type, final Thread thread) throws InterruptedException {
        final Event event = events.poll(5L, TimeUnit.SECONDS);
        assertNotNull(String.format("Missing %s", type), event);
        assertEquals(type, event.type);
        if(thread != null) {
            assertSame(thread, event.thread);
        }
        return event.thread;
    }

    private enum Type {
        /**
         * Batcher created
         */
        create,
        /**
         * Task run
         */
        run,
        /**
         * Batcher invoked
         */
        operate
    }

    private static final class Event {
        private final Type type;
        private final Thread thread = Thread.currentThread();

        private Event(final Type type) {
            this.type = type;
        }

        @Override
        public String toString() {
            final StringBuilder sb = new StringBuilder("Event{");
            sb.append("type=").append(type);
            sb.append(", thread=").append(thread);
            sb.append('}');
            return sb.toString();
        }
    }

    private static class RecordingTask implements Runnable, Callable<Void> {
        @Override
        public void run() {
            events.add(new Event(Type.run));
        }

        @Override
        public Void call() {
            this.run();
            return null;
        }
    }

    public static final class RecordingActionOperationBatcher implements ActionOperationBatcher {
        public RecordingActionOperationBatcher(final Integer batchsize) {
            events.add(new Event(Type.create));
        }

        @Override
        public void operate() {
            events.add(new Event(Type.operate));
        }
    }
}
