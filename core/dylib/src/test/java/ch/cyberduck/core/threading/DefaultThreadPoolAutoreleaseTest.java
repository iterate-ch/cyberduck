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

import org.rococoa.cocoa.foundation.NSFileManager;
import ch.cyberduck.core.preferences.PreferencesFactory;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.rococoa.ObjCObjectByReference;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;

import static org.junit.Assert.assertTrue;

public class DefaultThreadPoolAutoreleaseTest {

    private static final int ITERATIONS = 20000;

    @Before
    public void configure() throws Exception {
        PreferencesFactory.get().setProperty("factory.autorelease.class", AutoreleaseActionOperationBatcher.class.getName());
        reset();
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
        final ThreadPool pool = new DefaultThreadPool("autorelease", 1);
        try {
            final Callable<Boolean> task = new AttributesCallable();
            // Warm up
            for(int i = 0; i < 1000; i++) {
                assertTrue(pool.execute(task).get());
            }
            final long before = blocks();
            for(int i = 0; i < ITERATIONS; i++) {
                assertTrue(pool.execute(task).get());
            }
            assertReleased(before);
        }
        finally {
            pool.shutdown(false);
        }
    }

    @Test
    public void testScheduledThreadPool() throws Exception {
        final ScheduledThreadPool pool = new ScheduledThreadPool("autorelease");
        try {
            final AttributesCallable task = new AttributesCallable();
            final Runnable runnable = new Runnable() {
                @Override
                public void run() {
                    task.call();
                }
            };
            // Warm up
            for(int i = 0; i < 1000; i++) {
                pool.schedule(runnable, 0L, TimeUnit.MILLISECONDS).get();
            }
            final long before = blocks();
            ScheduledFuture<?> last = null;
            for(int i = 0; i < ITERATIONS; i++) {
                last = pool.schedule(runnable, 0L, TimeUnit.MILLISECONDS);
            }
            last.get();
            assertReleased(before);
        }
        finally {
            pool.shutdown(false);
        }
    }

    /**
     * Objects referenced from the wrappers are only released when finalized
     */
    private static void assertReleased(final long before) throws InterruptedException {
        long leaked = Long.MAX_VALUE;
        for(int i = 0; i < 40; i++) {
            System.gc();
            Thread.sleep(250L);
            leaked = blocks() - before;
            if(leaked < ITERATIONS) {
                break;
            }
        }
        assertTrue(String.format("%d blocks not released after %d tasks", leaked, ITERATIONS), leaked < ITERATIONS);
    }

    /**
     * Multiple objects are autoreleased for every failed lookup including the path converted to string and the error
     */
    private static final class AttributesCallable implements Callable<Boolean> {
        private final String missing = String.format("%s/%s", System.getProperty("java.io.tmpdir"), UUID.randomUUID());

        @Override
        public Boolean call() {
            return null == NSFileManager.CLASS.defaultManager().attributesOfItemAtPath_error(missing, new ObjCObjectByReference());
        }
    }

    /**
     * @return Number of blocks in use in all malloc zones
     */
    private static long blocks() {
        final MallocStatistics stats = new MallocStatistics();
        Malloc.library.malloc_zone_statistics(null, stats);
        return Integer.toUnsignedLong(stats.blocks_in_use);
    }

    public interface Malloc extends Library {
        Malloc library = Native.load("System", Malloc.class);

        /**
         * @param zone  All zones if null
         * @param stats Statistics
         */
        void malloc_zone_statistics(Pointer zone, MallocStatistics stats);
    }

    public static final class MallocStatistics extends Structure {
        public int blocks_in_use;
        public long size_in_use;
        public long max_size_in_use;
        public long size_allocated;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("blocks_in_use", "size_in_use", "max_size_in_use", "size_allocated");
        }
    }
}
