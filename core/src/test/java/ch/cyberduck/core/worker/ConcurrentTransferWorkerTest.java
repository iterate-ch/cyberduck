/*
 * Copyright (c) 2002-2016 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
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
 */

package ch.cyberduck.core.worker;

import ch.cyberduck.core.*;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.ConnectionRefusedException;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.notification.DisabledNotificationService;
import ch.cyberduck.core.pool.DefaultSessionPool;
import ch.cyberduck.core.pool.SessionPool;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.transfer.AutoTransferConnectionLimiter;
import ch.cyberduck.core.transfer.DisabledTransferErrorCallback;
import ch.cyberduck.core.transfer.DisabledTransferPrompt;
import ch.cyberduck.core.transfer.DownloadTransfer;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferAction;
import ch.cyberduck.core.transfer.TransferErrorCallback;
import ch.cyberduck.core.transfer.TransferItem;
import ch.cyberduck.core.transfer.TransferOptions;
import ch.cyberduck.core.transfer.TransferPathFilter;
import ch.cyberduck.core.transfer.TransferPrompt;
import ch.cyberduck.core.transfer.TransferSpeedometer;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.transfer.UploadTransfer;
import ch.cyberduck.core.transfer.download.AbstractDownloadFilter;
import ch.cyberduck.core.transfer.symlink.DisabledDownloadSymlinkResolver;
import ch.cyberduck.core.transfer.symlink.UploadSymlinkResolver;
import ch.cyberduck.core.transfer.upload.AbstractUploadFilter;
import ch.cyberduck.core.transfer.upload.OverwriteFilter;
import ch.cyberduck.core.vault.DefaultVaultRegistry;

import org.junit.Test;

import java.net.SocketException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class ConcurrentTransferWorkerTest {

    @Test
    public void testDoubleRelease() throws Exception {
        final Host host = new Host(new TestProtocol(), "test.cyberduck.ch");
        final Transfer t = new UploadTransfer(host,
                new Path("/t", EnumSet.of(Path.Type.directory)),
                new NullLocal("l"));
        final LoginConnectionService connection = new TestLoginConnectionService();
        final DefaultSessionPool pool = new DefaultSessionPool(connection, new DisabledX509TrustManager(), new DefaultX509KeyManager(),
                new DefaultVaultRegistry(new DisabledPasswordCallback()),
                new DisabledTranscriptListener(), host);
        final ConcurrentTransferWorker worker = new ConcurrentTransferWorker(
                pool, SessionPool.DISCONNECTED, t, new TransferOptions(),
                new TransferSpeedometer(t), new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                ConnectionCallback.noop, ProgressListener.noop, StreamListener.noop, new DisabledNotificationService()
        );
        final Session<?> session = worker.borrow(ConcurrentTransferWorker.Connection.source);
        worker.release(session, ConcurrentTransferWorker.Connection.source, null);
        worker.release(session, ConcurrentTransferWorker.Connection.source, null);
    }

    @Test
    public void testBorrow() throws Exception {
        final Host host = new Host(new TestProtocol(), "test.cyberduck.ch");
        final Transfer t = new UploadTransfer(host,
                new Path("/t", EnumSet.of(Path.Type.directory)),
                new NullLocal("l"));
        final LoginConnectionService connection = new TestLoginConnectionService();
        final DefaultSessionPool pool = new DefaultSessionPool(connection, new DisabledX509TrustManager(), new DefaultX509KeyManager(),
                new DefaultVaultRegistry(new DisabledPasswordCallback()),
                new DisabledTranscriptListener(), host);
        final ConcurrentTransferWorker worker = new ConcurrentTransferWorker(
                pool, SessionPool.DISCONNECTED, t, new TransferOptions(), new TransferSpeedometer(t),
                new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                LoginCallback.noop, ProgressListener.noop, StreamListener.noop, new DisabledNotificationService()
        );
        assertNotSame(worker.borrow(ConcurrentTransferWorker.Connection.source), worker.borrow(ConcurrentTransferWorker.Connection.source));
        worker.cleanup(true);
    }

    @Test
    public void testSessionReuse() throws Exception {
        final Host host = new Host(new TestProtocol(), "test.cyberduck.ch");
        final Transfer t = new UploadTransfer(host,
                new Path("/t", EnumSet.of(Path.Type.directory)),
                new NullLocal("l"));
        final LoginConnectionService connection = new TestLoginConnectionService();
        final DefaultSessionPool pool = new DefaultSessionPool(connection, new DisabledX509TrustManager(), new DefaultX509KeyManager(),
                new DefaultVaultRegistry(new DisabledPasswordCallback()),
                new DisabledTranscriptListener(), host);
        final ConcurrentTransferWorker worker = new ConcurrentTransferWorker(
                pool.withMaxTotal(1), SessionPool.DISCONNECTED, t, new TransferOptions(), new TransferSpeedometer(t), new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                LoginCallback.noop, ProgressListener.noop, StreamListener.noop, new DisabledNotificationService()
        );
        // Override default transfer queue size
        pool.withMaxTotal(1);
        final Session<?> session = worker.borrow(ConcurrentTransferWorker.Connection.source);
        worker.release(session, ConcurrentTransferWorker.Connection.source, null);
        assertEquals(Session.State.closed, session.getState());
        final Session<?> reuse = worker.borrow(ConcurrentTransferWorker.Connection.source);
        assertSame(session, reuse);
        final CyclicBarrier lock = new CyclicBarrier(2);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    assertSame(session, worker.borrow(ConcurrentTransferWorker.Connection.source));
                    try {
                        lock.await(1, TimeUnit.MINUTES);
                    }
                    catch(InterruptedException | BrokenBarrierException | TimeoutException e) {
                        fail();
                    }
                }
                catch(BackgroundException e) {
                    fail();
                }
            }
        }).start();
        worker.release(reuse, ConcurrentTransferWorker.Connection.source, null);
        lock.await(1, TimeUnit.MINUTES);
        worker.cleanup(true);
    }

    @Test
    public void testConcurrentSessions() throws Exception {
        final int files = 20;
        final int connections = 3;
        final Set<Path> transferred = ConcurrentHashMap.newKeySet();
        final List<TransferItem> list = new ArrayList<>();
        for(int i = 1; i <= files; i++) {
            list.add(new TransferItem(new Path("/t" + i, EnumSet.of(Path.Type.file)), new NullLocal("/t" + i)));
        }
        final Host host = new Host(new TestProtocol(), "test.cyberduck.ch");
        final Transfer t = new DownloadTransfer(host, list) {

            @Override
            public void transfer(final Session<?> source, final Session<?> destination, final Path file, final Local local,
                                 final TransferOptions options, final TransferStatus segment,
                                 final ConnectionCallback prompt,
                                 final ProgressListener progress, final StreamListener listener) {
                assertNotNull(source);
                transferred.add(file);
            }

            @Override
            public AbstractDownloadFilter filter(final Session<?> source, final Session<?> destination, final TransferAction action, final ProgressListener listener) {
                return new AbstractDownloadFilter(new DisabledDownloadSymlinkResolver(), source, null) {
                    @Override
                    public boolean accept(final Path file, final Local local, final TransferStatus parent, final ProgressListener progress) {
                        assertFalse(transferred.contains(file));
                        return true;
                    }

                    @Override
                    public TransferStatus prepare(final Path file, final Local local, final TransferStatus parent, final ProgressListener progress) {
                        assertFalse(transferred.contains(file));
                        return new TransferStatus();
                    }

                    @Override
                    public void apply(final Path file, final Local local, final TransferStatus status, final ProgressListener listener) {
                        assertFalse(transferred.contains(file));
                    }

                    @Override
                    public void complete(final Path file, final Local local, final TransferStatus status, final ProgressListener listener) {
                        assertTrue(transferred.contains(file));
                    }
                };
            }
        };
        final LoginConnectionService connection = new TestLoginConnectionService();
        final DefaultSessionPool pool = new DefaultSessionPool(connection, new DisabledX509TrustManager(), new DefaultX509KeyManager(),
                new DefaultVaultRegistry(new DisabledPasswordCallback()),
                new DisabledTranscriptListener(), host);
        final ConcurrentTransferWorker worker = new ConcurrentTransferWorker(
                pool, SessionPool.DISCONNECTED, t, new TransferOptions(), new TransferSpeedometer(t), new DisabledTransferPrompt() {
            @Override
            public TransferAction prompt(final TransferItem file) {
                return TransferAction.overwrite;
            }
        }, new DisabledTransferErrorCallback(),
                LoginCallback.noop, ProgressListener.noop, StreamListener.noop, new DisabledNotificationService()
        );
        pool.withMaxTotal(connections);
        final Session<?> session = worker.borrow(ConcurrentTransferWorker.Connection.source);
        assertTrue(worker.run(session));
        worker.release(session, ConcurrentTransferWorker.Connection.source, null);
        for(int i = 1; i <= files; i++) {
            assertTrue(transferred.contains(new Path("/t" + i, EnumSet.of(Path.Type.file))));
        }
        worker.cleanup(true);
    }

    @Test
    public void testBorrowTimeoutNoSessionAvailable() throws Exception {
        final Host host = new Host(new TestProtocol(), "localhost", new Credentials("u", "p"));
        final Transfer t = new UploadTransfer(host,
                new Path("/t", EnumSet.of(Path.Type.directory)),
                new NullLocal("l"));
        final LoginConnectionService connection = new TestLoginConnectionService();
        final ConcurrentTransferWorker worker = new ConcurrentTransferWorker(
                new DefaultSessionPool(connection, new DisabledX509TrustManager(), new DefaultX509KeyManager(),
                        new DefaultVaultRegistry(new DisabledPasswordCallback()),
                        new DisabledTranscriptListener(), host), SessionPool.DISCONNECTED, t, new TransferOptions(), new TransferSpeedometer(t), new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                LoginCallback.noop, ProgressListener.noop, StreamListener.noop, new DisabledNotificationService()
        );
        final Session<?> session = worker.borrow(ConcurrentTransferWorker.Connection.source);
        assertNotNull(session);
        final CyclicBarrier lock = new CyclicBarrier(2);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    lock.await(1, TimeUnit.MINUTES);
                }
                catch(InterruptedException | BrokenBarrierException | TimeoutException e) {
                    fail();
                }
            }
        }).start();
        Thread.sleep(2000L);
        worker.release(session, ConcurrentTransferWorker.Connection.source, null);
    }

    @Test
    public void testAwait() throws Exception {
        final Host host = new Host(new TestProtocol(), "localhost", new Credentials("u", "p"));
        final Transfer transfer = new UploadTransfer(host,
                new Path("/t", EnumSet.of(Path.Type.directory)),
                new NullLocal("l"));
        final LoginConnectionService connection = new TestLoginConnectionService();
        final ConcurrentTransferWorker worker = new ConcurrentTransferWorker(
                new DefaultSessionPool(connection, new DisabledX509TrustManager(), new DefaultX509KeyManager(),
                        new DefaultVaultRegistry(new DisabledPasswordCallback()),
                        new DisabledTranscriptListener(), host), SessionPool.DISCONNECTED, transfer, new TransferOptions(), new TransferSpeedometer(transfer), new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                LoginCallback.noop, ProgressListener.noop, StreamListener.noop, new DisabledNotificationService()
        );
        int workers = 1000;
        final CountDownLatch entry = new CountDownLatch(workers);
        for(int i = 0; i < workers; i++) {
            worker.submit(new TransferWorker.TransferCallable() {
                @Override
                public TransferStatus call() {
                    entry.countDown();
                    return new TransferStatus();
                }
            });
        }
        worker.await();
        assertEquals(0, entry.getCount());
        worker.cleanup(true);
    }

    @Test
    public void testShutdownPoolOnFailure() throws Exception {
        final Host host = new Host(new TestProtocol(), "localhost", new Credentials("u", "p"));
        final Transfer transfer = new UploadTransfer(host,
                new Path("/t", EnumSet.of(Path.Type.file)),
                new NullLocal("l")) {
            @Override
            public TransferAction action(final Session<?> source, final Session<?> destination, final boolean resumeRequested, final boolean reloadRequested,
                                         final TransferPrompt prompt, final ListProgressListener listener) {
                return TransferAction.overwrite;
            }

            @Override
            public AbstractUploadFilter filter(final Session<?> source, final Session<?> destination, final TransferAction action, final ProgressListener listener) {
                return new OverwriteFilter(new UploadSymlinkResolver(null, Collections.emptyList()), source) {
                    @Override
                    public boolean accept(final Path file, final Local local, final TransferStatus parent, final ProgressListener progress) throws BackgroundException {
                        throw new AccessDeniedException(file.getAbsolute());
                    }
                };
            }
        };
        final LoginConnectionService connection = new TestLoginConnectionService();
        final ConcurrentTransferWorker worker = new ConcurrentTransferWorker(
                new DefaultSessionPool(connection, new DisabledX509TrustManager(), new DefaultX509KeyManager(),
                        new DefaultVaultRegistry(new DisabledPasswordCallback()),
                        new DisabledTranscriptListener(), host), SessionPool.DISCONNECTED, transfer, new TransferOptions(), new TransferSpeedometer(transfer), new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                LoginCallback.noop, ProgressListener.noop, StreamListener.noop, new DisabledNotificationService()
        );
        final Set<Thread> baseline = transferThreads();
        BackgroundException failure = null;
        try {
            worker.run(worker.borrow(ConcurrentTransferWorker.Connection.source));
            fail();
        }
        catch(AccessDeniedException e) {
            // Failure in thread of transfer pool
            failure = e;
        }
        worker.cleanup(false, failure);
        assertTrue(baseline.containsAll(awaitTransferThreads(baseline)));
    }

    @Test
    public void testShutdownPoolOnTransferFailure() throws Exception {
        final Host host = new Host(new TestProtocol(), "localhost", new Credentials("u", "p"));
        final Set<String> transfers = ConcurrentHashMap.newKeySet();
        final Transfer transfer = new UploadTransfer(host,
                new Path("/t", EnumSet.of(Path.Type.file)),
                new NullLocal("l")) {
            @Override
            public TransferAction action(final Session<?> source, final Session<?> destination, final boolean resumeRequested, final boolean reloadRequested,
                                         final TransferPrompt prompt, final ListProgressListener listener) {
                return TransferAction.overwrite;
            }

            @Override
            public AbstractUploadFilter filter(final Session<?> source, final Session<?> destination, final TransferAction action, final ProgressListener listener) {
                return new OverwriteFilter(new UploadSymlinkResolver(null, Collections.emptyList()), source) {
                    @Override
                    public boolean accept(final Path file, final Local local, final TransferStatus parent, final ProgressListener progress) {
                        return true;
                    }

                    @Override
                    public TransferStatus prepare(final Path file, final Local local, final TransferStatus parent, final ProgressListener progress) {
                        return new TransferStatus();
                    }

                    @Override
                    public void apply(final Path file, final Local local, final TransferStatus status, final ProgressListener listener) {
                        //
                    }
                };
            }

            @Override
            public void transfer(final Session<?> source, final Session<?> destination, final Path file, final Local local, final TransferOptions options,
                                 final TransferStatus segment, final ConnectionCallback prompt,
                                 final ProgressListener progress, final StreamListener listener) throws BackgroundException {
                transfers.add(Thread.currentThread().getName());
                throw new AccessDeniedException(file.getAbsolute());
            }
        };
        final LoginConnectionService connection = new TestLoginConnectionService();
        final ConcurrentTransferWorker worker = new ConcurrentTransferWorker(
                new DefaultSessionPool(connection, new DisabledX509TrustManager(), new DefaultX509KeyManager(),
                        new DefaultVaultRegistry(new DisabledPasswordCallback()),
                        new DisabledTranscriptListener(), host), SessionPool.DISCONNECTED, transfer, new TransferOptions(), new TransferSpeedometer(transfer), new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                LoginCallback.noop, ProgressListener.noop, StreamListener.noop, new DisabledNotificationService()
        );
        final Set<Thread> baseline = transferThreads();
        BackgroundException failure = null;
        try {
            worker.run(worker.borrow(ConcurrentTransferWorker.Connection.source));
            fail();
        }
        catch(AccessDeniedException e) {
            // Failure in thread of transfer pool after prepare
            failure = e;
        }
        assertEquals(1, transfers.size());
        assertTrue(transfers.iterator().next().matches("[A-Za-z0-9]+-transfer-\\d+"));
        worker.cleanup(false, failure);
        assertTrue(baseline.containsAll(awaitTransferThreads(baseline)));
    }

    @Test
    public void testRetryAfterTransferFailure() throws Exception {
        final Host host = new Host(new TestProtocol(), "localhost", new Credentials("u", "p"));
        final AtomicInteger attempts = new AtomicInteger();
        final Transfer transfer = new UploadTransfer(host,
                new Path("/t", EnumSet.of(Path.Type.file)),
                new NullLocal("l")) {
            @Override
            public TransferAction action(final Session<?> source, final Session<?> destination, final boolean resumeRequested, final boolean reloadRequested,
                                         final TransferPrompt prompt, final ListProgressListener listener) {
                return TransferAction.overwrite;
            }

            @Override
            public AbstractUploadFilter filter(final Session<?> source, final Session<?> destination, final TransferAction action, final ProgressListener listener) {
                return new OverwriteFilter(new UploadSymlinkResolver(null, Collections.emptyList()), source) {
                    @Override
                    public boolean accept(final Path file, final Local local, final TransferStatus parent, final ProgressListener progress) {
                        return true;
                    }

                    @Override
                    public TransferStatus prepare(final Path file, final Local local, final TransferStatus parent, final ProgressListener progress) {
                        return new TransferStatus();
                    }

                    @Override
                    public void apply(final Path file, final Local local, final TransferStatus status, final ProgressListener listener) {
                        //
                    }

                    @Override
                    public void complete(final Path file, final Local local, final TransferStatus status, final ProgressListener listener) {
                        //
                    }
                };
            }

            @Override
            public void transfer(final Session<?> source, final Session<?> destination, final Path file, final Local local, final TransferOptions options,
                                 final TransferStatus segment, final ConnectionCallback prompt,
                                 final ProgressListener progress, final StreamListener listener) throws BackgroundException {
                if(attempts.incrementAndGet() == 1) {
                    throw new AccessDeniedException(file.getAbsolute());
                }
                segment.setComplete();
            }
        };
        final LoginConnectionService connection = new TestLoginConnectionService();
        final ConcurrentTransferWorker worker = new ConcurrentTransferWorker(
                new DefaultSessionPool(connection, new DisabledX509TrustManager(), new DefaultX509KeyManager(),
                        new DefaultVaultRegistry(new DisabledPasswordCallback()),
                        new DisabledTranscriptListener(), host), SessionPool.DISCONNECTED, transfer, new TransferOptions(), new TransferSpeedometer(transfer), new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                LoginCallback.noop, ProgressListener.noop, StreamListener.noop, new DisabledNotificationService()
        );
        final Set<Thread> baseline = transferThreads();
        try {
            worker.run(worker.borrow(ConcurrentTransferWorker.Connection.source));
            fail();
        }
        catch(AccessDeniedException e) {
            // Retry with same worker as in background action
        }
        assertTrue(worker.run(worker.borrow(ConcurrentTransferWorker.Connection.source)));
        assertEquals(2, attempts.get());
        worker.cleanup(true, null);
        assertTrue(baseline.containsAll(awaitTransferThreads(baseline)));
    }

    /**
     * Download of directory tree with listing of nested directory blocked until file in parent directory is transferred
     */
    @Test
    public void testTransferWhileListing() throws Exception {
        final Path directory = new Path("/d", EnumSet.of(Path.Type.directory));
        final Path file = new Path(directory, "f1", EnumSet.of(Path.Type.file));
        final Path nested = new Path(directory, "sub", EnumSet.of(Path.Type.directory));
        final Path child = new Path(nested, "f2", EnumSet.of(Path.Type.file));
        final CountDownLatch transferred = new CountDownLatch(1);
        final List<String> events = Collections.synchronizedList(new ArrayList<>());
        final Transfer t = new TreeDownloadTransfer(new Host(new TestProtocol(), "test.cyberduck.ch"), directory, file, nested, child, events) {
            @Override
            public List<TransferItem> list(final Session<?> session, final Path folder, final Local local, final ListProgressListener listener) throws BackgroundException {
                if(folder.equals(nested)) {
                    try {
                        // Only continues when file in parent directory is transferred before listing completes
                        assertTrue(transferred.await(1, TimeUnit.MINUTES));
                    }
                    catch(InterruptedException e) {
                        fail();
                    }
                }
                return super.list(session, folder, local, listener);
            }

            @Override
            public void transfer(final Session<?> source, final Session<?> destination, final Path f, final Local local, final TransferOptions options,
                                 final TransferStatus segment, final ConnectionCallback prompt, final ProgressListener progress, final StreamListener listener) throws BackgroundException {
                super.transfer(source, destination, f, local, options, segment, prompt, progress, listener);
                if(f.equals(file)) {
                    transferred.countDown();
                }
            }
        };
        final ConcurrentTransferWorker worker = this.worker(t);
        final String property = "queue.download.incremental";
        final String previous = PreferencesFactory.get().getProperty(property);
        PreferencesFactory.get().setProperty(property, true);
        try {
            final Session<?> session = worker.borrow(ConcurrentTransferWorker.Connection.source);
            assertTrue(worker.run(session));
            worker.release(session, ConcurrentTransferWorker.Connection.source, null);
        }
        finally {
            PreferencesFactory.get().setProperty(property, previous);
        }
        assertTrue(events.contains("transfer " + file.getAbsolute()));
        assertTrue(events.contains("transfer " + child.getAbsolute()));
        // Directory created prior transferring children
        assertTrue(events.indexOf("mkdir " + nested.getAbsolute()) < events.indexOf("transfer " + child.getAbsolute()));
        assertTrue(events.indexOf("mkdir " + directory.getAbsolute()) < events.indexOf("transfer " + file.getAbsolute()));
        assertFalse(t.isListing());
        worker.cleanup(true);
    }

    @Test
    public void testNotifyPreparedOrSkipped() throws Exception {
        final Path directory = new Path("/d", EnumSet.of(Path.Type.directory));
        final Path file = new Path(directory, "f1", EnumSet.of(Path.Type.file));
        final Path nested = new Path(directory, "sub", EnumSet.of(Path.Type.directory));
        final Path child = new Path(nested, "f2", EnumSet.of(Path.Type.file));
        final List<String> events = Collections.synchronizedList(new ArrayList<>());
        final List<Path> prepared = Collections.synchronizedList(new ArrayList<>());
        final Transfer t = new TreeDownloadTransfer(new Host(new TestProtocol(), "test.cyberduck.ch"), directory, file, nested, child, events) {
            @Override
            public AbstractDownloadFilter filter(final Session<?> source, final Session<?> destination, final TransferAction action, final ProgressListener listener) {
                final AbstractDownloadFilter filter = super.filter(source, destination, action, listener);
                return new AbstractDownloadFilter(new DisabledDownloadSymlinkResolver(), source, null) {
                    @Override
                    public boolean accept(final Path f, final Local local, final TransferStatus parent, final ProgressListener progress) throws BackgroundException {
                        // Skip file in nested directory
                        return !f.equals(child) && filter.accept(f, local, parent, progress);
                    }

                    @Override
                    public TransferStatus prepare(final Path f, final Local local, final TransferStatus parent, final ProgressListener progress) throws BackgroundException {
                        // Not notified before status is determined
                        assertFalse(prepared.contains(f));
                        return filter.prepare(f, local, parent, progress);
                    }

                    @Override
                    public void apply(final Path f, final Local local, final TransferStatus status, final ProgressListener listener) throws BackgroundException {
                        filter.apply(f, local, status, listener);
                    }

                    @Override
                    public void complete(final Path f, final Local local, final TransferStatus status, final ProgressListener listener) throws BackgroundException {
                        filter.complete(f, local, status, listener);
                    }
                };
            }

            @Override
            public void prepared(final TransferItem item) {
                prepared.add(item.remote);
            }
        };
        final ConcurrentTransferWorker worker = this.worker(t);
        this.run(worker, true);
        // Notified once for each prepared and skipped file
        assertEquals(4, prepared.size());
        assertTrue(prepared.containsAll(Arrays.asList(directory, file, nested, child)));
        assertFalse(events.contains("transfer " + child.getAbsolute()));
        assertTrue(events.contains("transfer " + file.getAbsolute()));
        worker.cleanup(true);
    }

    @Test
    public void testPrepareAllBeforeTransferWhenDisabled() throws Exception {
        final Path directory = new Path("/d", EnumSet.of(Path.Type.directory));
        final Path file = new Path(directory, "f1", EnumSet.of(Path.Type.file));
        final Path nested = new Path(directory, "sub", EnumSet.of(Path.Type.directory));
        final Path child = new Path(nested, "f2", EnumSet.of(Path.Type.file));
        final List<String> events = Collections.synchronizedList(new ArrayList<>());
        final Host host = new Host(new TestProtocol(), "test.cyberduck.ch");
        final Transfer t = new TreeDownloadTransfer(host, directory, file, nested, child, events);
        final ConcurrentTransferWorker worker = this.worker(t);
        final String property = "queue.download.incremental";
        final String previous = PreferencesFactory.get().getProperty(property);
        PreferencesFactory.get().setProperty(property, false);
        try {
            final Session<?> session = worker.borrow(ConcurrentTransferWorker.Connection.source);
            assertTrue(worker.run(session));
            worker.release(session, ConcurrentTransferWorker.Connection.source, null);
        }
        finally {
            PreferencesFactory.get().setProperty(property, previous);
        }
        // All directories listed before any file is transferred
        final int transfer = events.indexOf("transfer " + file.getAbsolute());
        assertTrue(transfer > events.indexOf("list " + nested.getAbsolute()));
        assertTrue(events.indexOf("transfer " + child.getAbsolute()) > events.indexOf("list " + nested.getAbsolute()));
        worker.cleanup(true);
    }

    @Test
    public void testPriority() throws Exception {
        final Host host = new Host(new TestProtocol(), "localhost", new Credentials("u", "p"));
        final Transfer transfer = new UploadTransfer(host, new Path("/t", EnumSet.of(Path.Type.directory)), new NullLocal("l"));
        final ConcurrentTransferWorker worker = this.worker(transfer);
        final CountDownLatch running = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final List<TransferWorker.Priority> order = Collections.synchronizedList(new ArrayList<>());
        final int connections = new AutoTransferConnectionLimiter().getLimit(host);
        // Occupy all threads in pool
        for(int i = 0; i < connections; i++) {
            worker.submit(new TransferWorker.TransferCallable() {
                @Override
                public TransferStatus call() {
                    running.countDown();
                    try {
                        release.await(1, TimeUnit.MINUTES);
                    }
                    catch(InterruptedException e) {
                        fail();
                    }
                    return null;
                }
            });
        }
        assertTrue(running.await(1, TimeUnit.MINUTES));
        for(TransferWorker.Priority priority : new TransferWorker.Priority[]{
                TransferWorker.Priority.list, TransferWorker.Priority.prepare, TransferWorker.Priority.transfer}) {
            worker.submit(new TransferWorker.TransferCallable() {
                @Override
                public TransferStatus call() {
                    order.add(priority);
                    return null;
                }

                @Override
                public TransferWorker.Priority getPriority() {
                    return priority;
                }
            });
        }
        release.countDown();
        worker.await();
        if(connections == 1) {
            assertEquals(Arrays.asList(TransferWorker.Priority.transfer, TransferWorker.Priority.prepare, TransferWorker.Priority.list), order);
        }
        else {
            assertEquals(3, order.size());
        }
        worker.cleanup(true);
    }

    @Test
    public void testListers() {
        // Not enough connections to dedicate thread to list directories
        assertEquals(0, ConcurrentTransferWorker.listers(1, 0.2));
        assertEquals(0, ConcurrentTransferWorker.listers(2, 0.2));
        // At least one thread to list directories
        assertEquals(1, ConcurrentTransferWorker.listers(3, 0.2));
        assertEquals(1, ConcurrentTransferWorker.listers(5, 0.2));
        assertEquals(1, ConcurrentTransferWorker.listers(9, 0.2));
        // Scale with connection limit
        assertEquals(2, ConcurrentTransferWorker.listers(10, 0.2));
        assertEquals(3, ConcurrentTransferWorker.listers(15, 0.2));
        assertEquals(4, ConcurrentTransferWorker.listers(20, 0.2));
        // Disabled
        assertEquals(0, ConcurrentTransferWorker.listers(5, 0));
        assertEquals(0, ConcurrentTransferWorker.listers(5, -1));
        // Leave at least two threads to transfer files
        assertEquals(1, ConcurrentTransferWorker.listers(3, 0.9));
        assertEquals(8, ConcurrentTransferWorker.listers(10, 0.9));
    }

    @Test
    public void testListWhileTransferThreadsBusy() throws Exception {
        final Host host = new Host(new TestProtocol(), "localhost", new Credentials("u", "p"));
        final int connections = new AutoTransferConnectionLimiter().getLimit(host);
        final int listers = ConcurrentTransferWorker.listers(connections, PreferencesFactory.get().getDouble("queue.connections.list.ratio"));
        assumeTrue(listers > 0);
        final Transfer transfer = new UploadTransfer(host, new Path("/t", EnumSet.of(Path.Type.directory)), new NullLocal("l"));
        final ConcurrentTransferWorker worker = this.worker(transfer);
        final CountDownLatch running = new CountDownLatch(connections - listers);
        final CountDownLatch release = new CountDownLatch(1);
        final CountDownLatch listed = new CountDownLatch(1);
        // Occupy all threads transferring files with additional transfers queued
        for(int i = 0; i < connections; i++) {
            worker.submit(new TransferWorker.TransferCallable() {
                @Override
                public TransferStatus call() {
                    running.countDown();
                    try {
                        // Block longer than awaiting listing to not free a thread for listing in transfer pool
                        release.await(5, TimeUnit.MINUTES);
                    }
                    catch(InterruptedException e) {
                        fail();
                    }
                    return null;
                }
            });
        }
        assertTrue(running.await(1, TimeUnit.MINUTES));
        worker.submit(new TransferWorker.TransferCallable() {
            @Override
            public TransferStatus call() {
                listed.countDown();
                return null;
            }

            @Override
            public TransferWorker.Priority getPriority() {
                return TransferWorker.Priority.list;
            }
        });
        try {
            // Listing does not wait for transfers to complete
            assertTrue(listed.await(10, TimeUnit.SECONDS));
        }
        finally {
            release.countDown();
        }
        worker.await();
        worker.cleanup(true);
    }

    @Test
    public void testListThreadsScaleWithLimit() throws Exception {
        final String property = "queue.connections.limit";
        final String previous = PreferencesFactory.get().getProperty(property);
        PreferencesFactory.get().setProperty(property, 10);
        try {
            final Host host = new Host(new TestProtocol(), "localhost", new Credentials("u", "p"));
            final int connections = new AutoTransferConnectionLimiter().getLimit(host);
            assertEquals(10, connections);
            final int listers = ConcurrentTransferWorker.listers(connections, PreferencesFactory.get().getDouble("queue.connections.list.ratio"));
            assumeTrue(listers > 1);
            final Transfer transfer = new UploadTransfer(host, new Path("/t", EnumSet.of(Path.Type.directory)), new NullLocal("l"));
            final ConcurrentTransferWorker worker = this.worker(transfer);
            final CountDownLatch running = new CountDownLatch(connections - listers);
            final CountDownLatch release = new CountDownLatch(1);
            // Occupy all threads transferring files
            for(int i = 0; i < connections - listers; i++) {
                worker.submit(new TransferWorker.TransferCallable() {
                    @Override
                    public TransferStatus call() {
                        running.countDown();
                        try {
                            release.await(5, TimeUnit.MINUTES);
                        }
                        catch(InterruptedException e) {
                            fail();
                        }
                        return null;
                    }
                });
            }
            assertTrue(running.await(1, TimeUnit.MINUTES));
            // Only passes when all directories are listed concurrently
            final CyclicBarrier barrier = new CyclicBarrier(listers);
            final CountDownLatch listed = new CountDownLatch(listers);
            for(int i = 0; i < listers; i++) {
                worker.submit(new TransferWorker.TransferCallable() {
                    @Override
                    public TransferStatus call() throws BackgroundException {
                        try {
                            barrier.await(10, TimeUnit.SECONDS);
                        }
                        catch(InterruptedException | BrokenBarrierException | TimeoutException e) {
                            throw new BackgroundException(e);
                        }
                        listed.countDown();
                        return null;
                    }

                    @Override
                    public TransferWorker.Priority getPriority() {
                        return TransferWorker.Priority.list;
                    }
                });
            }
            try {
                assertTrue(listed.await(10, TimeUnit.SECONDS));
            }
            finally {
                release.countDown();
            }
            worker.await();
            worker.cleanup(true);
        }
        finally {
            PreferencesFactory.get().setProperty(property, previous);
        }
    }

    @Test
    public void testPrepareDirectoryBeforeTransfer() throws Exception {
        final Host host = new Host(new TestProtocol(), "localhost", new Credentials("u", "p"));
        final int connections = new AutoTransferConnectionLimiter().getLimit(host);
        final int threads = connections - ConcurrentTransferWorker.listers(connections, PreferencesFactory.get().getDouble("queue.connections.list.ratio"));
        final Transfer transfer = new UploadTransfer(host, new Path("/t", EnumSet.of(Path.Type.directory)), new NullLocal("l"));
        final ConcurrentTransferWorker worker = this.worker(transfer);
        final CountDownLatch running = new CountDownLatch(threads);
        final List<CountDownLatch> releases = new ArrayList<>();
        // Occupy all threads transferring files
        for(int i = 0; i < threads; i++) {
            final CountDownLatch release = new CountDownLatch(1);
            releases.add(release);
            worker.submit(new TransferWorker.TransferCallable() {
                @Override
                public TransferStatus call() {
                    running.countDown();
                    try {
                        release.await(5, TimeUnit.MINUTES);
                    }
                    catch(InterruptedException e) {
                        fail();
                    }
                    return null;
                }
            });
        }
        assertTrue(running.await(1, TimeUnit.MINUTES));
        final List<TransferWorker.Priority> order = Collections.synchronizedList(new ArrayList<>());
        final CountDownLatch done = new CountDownLatch(3);
        for(TransferWorker.Priority priority : new TransferWorker.Priority[]{
                TransferWorker.Priority.prepare, TransferWorker.Priority.transfer, TransferWorker.Priority.directory}) {
            worker.submit(new TransferWorker.TransferCallable() {
                @Override
                public TransferStatus call() {
                    order.add(priority);
                    done.countDown();
                    return null;
                }

                @Override
                public TransferWorker.Priority getPriority() {
                    return priority;
                }
            });
        }
        try {
            // Single thread available to run queued tasks in order of priority
            releases.get(0).countDown();
            assertTrue(done.await(1, TimeUnit.MINUTES));
            assertEquals(Arrays.asList(TransferWorker.Priority.directory, TransferWorker.Priority.transfer, TransferWorker.Priority.prepare), order);
        }
        finally {
            releases.forEach(CountDownLatch::countDown);
        }
        worker.await();
        worker.cleanup(true);
    }

    @Test
    public void testSubmitAfterShutdown() throws Exception {
        final Host host = new Host(new TestProtocol(), "localhost", new Credentials("u", "p"));
        final Transfer transfer = new UploadTransfer(host, new Path("/t", EnumSet.of(Path.Type.directory)), new NullLocal("l"));
        final ConcurrentTransferWorker worker = this.worker(transfer);
        // Shutdown pool
        worker.cleanup(true);
        try {
            worker.submit(new TransferWorker.TransferCallable() {
                @Override
                public TransferStatus call() {
                    fail();
                    return null;
                }
            });
            fail();
        }
        catch(ConnectionCanceledException e) {
            //
        }
        // Must not block for rejected task
        worker.await();
    }

    @Test
    public void testUploadCreateDirectoryBeforeChildren() throws Exception {
        final Path directory = new Path("/d", EnumSet.of(Path.Type.directory));
        final Path nested = new Path(directory, "sub", EnumSet.of(Path.Type.directory));
        final Path child = new Path(nested, "f", EnumSet.of(Path.Type.file));
        final List<String> events = Collections.synchronizedList(new ArrayList<>());
        final Transfer t = new UploadTransfer(new Host(new TestProtocol(), "test.cyberduck.ch"), directory, new NullLocal("/d")) {
            @Override
            public TransferAction action(final Session<?> source, final Session<?> destination, final boolean resumeRequested, final boolean reloadRequested,
                                         final TransferPrompt prompt, final ListProgressListener listener) {
                return TransferAction.overwrite;
            }

            @Override
            public List<TransferItem> list(final Session<?> session, final Path folder, final Local local, final ListProgressListener listener) {
                events.add("list " + folder.getAbsolute());
                if(folder.equals(directory)) {
                    return Collections.singletonList(new TransferItem(nested, new NullLocal("/d/sub")));
                }
                return Collections.singletonList(new TransferItem(child, new NullLocal("/d/sub/f")));
            }

            @Override
            public void mkdir(final Session<?> source, final Session<?> destination, final TransferItem item, final TransferStatus status,
                              final TransferPathFilter filter, final ProgressListener listener) {
                if(item.remote.isDirectory()) {
                    events.add("mkdir " + item.remote.getAbsolute());
                }
            }

            @Override
            public void transfer(final Session<?> source, final Session<?> destination, final Path f, final Local local, final TransferOptions options,
                                 final TransferStatus segment, final ConnectionCallback prompt, final ProgressListener progress, final StreamListener listener) {
                if(f.isFile()) {
                    events.add("transfer " + f.getAbsolute());
                }
            }

            @Override
            public AbstractUploadFilter filter(final Session<?> source, final Session<?> destination, final TransferAction action, final ProgressListener listener) {
                return new OverwriteFilter(new UploadSymlinkResolver(null, Collections.emptyList()), source) {
                    @Override
                    public boolean accept(final Path file, final Local local, final TransferStatus parent, final ProgressListener progress) {
                        return true;
                    }

                    @Override
                    public TransferStatus prepare(final Path file, final Local local, final TransferStatus parent, final ProgressListener progress) {
                        return new TransferStatus();
                    }

                    @Override
                    public void apply(final Path file, final Local local, final TransferStatus status, final ProgressListener listener) {
                        //
                    }

                    @Override
                    public void complete(final Path file, final Local local, final TransferStatus status, final ProgressListener listener) {
                        //
                    }
                };
            }
        };
        final ConcurrentTransferWorker worker = this.worker(t);
        this.run(worker, true);
        assertEquals(Arrays.asList("mkdir /d", "list /d", "mkdir /d/sub", "list /d/sub", "transfer /d/sub/f"), events);
        worker.cleanup(true);
    }

    @Test
    public void testCancelWhileListing() throws Exception {
        final Path directory = new Path("/d", EnumSet.of(Path.Type.directory));
        final Path file = new Path(directory, "f1", EnumSet.of(Path.Type.file));
        final Path nested = new Path(directory, "sub", EnumSet.of(Path.Type.directory));
        final Path child = new Path(nested, "f2", EnumSet.of(Path.Type.file));
        final CountDownLatch listing = new CountDownLatch(1);
        final CountDownLatch canceled = new CountDownLatch(1);
        // Failures in pool and helper thread to assert on main thread
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final List<String> events = Collections.synchronizedList(new ArrayList<>());
        final Transfer t = new TreeDownloadTransfer(new Host(new TestProtocol(), "test.cyberduck.ch"), directory, file, nested, child, events) {
            @Override
            public List<TransferItem> list(final Session<?> session, final Path folder, final Local local, final ListProgressListener listener) throws BackgroundException {
                if(folder.equals(nested)) {
                    listing.countDown();
                    try {
                        if(!canceled.await(1, TimeUnit.MINUTES)) {
                            failure.compareAndSet(null, new AssertionError("Timeout awaiting cancel"));
                        }
                    }
                    catch(InterruptedException e) {
                        failure.compareAndSet(null, e);
                    }
                }
                return super.list(session, folder, local, listener);
            }
        };
        final ConcurrentTransferWorker worker = this.worker(t);
        final Thread cancel = new Thread(() -> {
            try {
                if(!listing.await(1, TimeUnit.MINUTES)) {
                    failure.compareAndSet(null, new AssertionError("Listing of nested directory not reached"));
                }
            }
            catch(InterruptedException e) {
                failure.compareAndSet(null, e);
            }
            finally {
                worker.cancel();
                // Always release listing to not block pool thread
                canceled.countDown();
            }
        });
        cancel.start();
        try {
            this.run(worker, true);
            fail();
        }
        catch(BackgroundException e) {
            // Canceled
        }
        cancel.join(TimeUnit.MINUTES.toMillis(1));
        assertFalse(cancel.isAlive());
        assertNull(failure.get());
        assertFalse(events.contains("transfer " + child.getAbsolute()));
        assertFalse(t.isListing());
        worker.cleanup(false);
    }

    /**
     * Listing of nested directory from failed run must not schedule files in subsequent run
     */
    @Test
    public void testDiscardTasksFromFailedRun() throws Exception {
        final Path directory = new Path("/d", EnumSet.of(Path.Type.directory));
        final Path file = new Path(directory, "f1", EnumSet.of(Path.Type.file));
        final Path nested = new Path(directory, "sub", EnumSet.of(Path.Type.directory));
        final Path child = new Path(nested, "f2", EnumSet.of(Path.Type.file));
        final CountDownLatch failed = new CountDownLatch(1);
        final AtomicInteger listings = new AtomicInteger();
        final AtomicInteger attempts = new AtomicInteger();
        final List<String> events = Collections.synchronizedList(new ArrayList<>());
        final Transfer t = new TreeDownloadTransfer(new Host(new TestProtocol(), "test.cyberduck.ch"), directory, file, nested, child, events) {
            @Override
            public List<TransferItem> list(final Session<?> session, final Path folder, final Local local, final ListProgressListener listener) throws BackgroundException {
                if(folder.equals(nested) && listings.incrementAndGet() == 1) {
                    // Block listing of first run until run has failed
                    try {
                        failed.await(1, TimeUnit.MINUTES);
                    }
                    catch(InterruptedException e) {
                        throw new ConnectionCanceledException(e);
                    }
                }
                return super.list(session, folder, local, listener);
            }

            @Override
            public void transfer(final Session<?> source, final Session<?> destination, final Path f, final Local local, final TransferOptions options,
                                 final TransferStatus segment, final ConnectionCallback prompt, final ProgressListener progress, final StreamListener listener) throws BackgroundException {
                if(f.equals(file) && attempts.incrementAndGet() == 1) {
                    throw new AccessDeniedException(f.getAbsolute());
                }
                super.transfer(source, destination, f, local, options, segment, prompt, progress, listener);
            }
        };
        final ConcurrentTransferWorker worker = this.worker(t);
        try {
            this.run(worker, true);
            fail();
        }
        catch(BackgroundException e) {
            // Failure transferring file while nested directory is still listed
        }
        // Release listing of failed run
        failed.countDown();
        // Retry with same worker as in background action
        this.run(worker, true);
        assertEquals(1, events.stream().filter(e -> e.equals("transfer " + child.getAbsolute())).count());
        assertEquals(1, events.stream().filter(e -> e.equals("transfer " + file.getAbsolute())).count());
        worker.cleanup(true);
    }

    /**
     * Listing flag cleared when all directories are listed while files are still transferred
     */
    @Test
    public void testClearListingBeforeTransferComplete() throws Exception {
        final Path directory = new Path("/d", EnumSet.of(Path.Type.directory));
        final Path file = new Path(directory, "f1", EnumSet.of(Path.Type.file));
        final Path nested = new Path(directory, "sub", EnumSet.of(Path.Type.directory));
        final Path child = new Path(nested, "f2", EnumSet.of(Path.Type.file));
        final CountDownLatch listed = new CountDownLatch(1);
        final List<String> events = Collections.synchronizedList(new ArrayList<>());
        final Transfer t = new TreeDownloadTransfer(new Host(new TestProtocol(), "test.cyberduck.ch"), directory, file, nested, child, events) {
            @Override
            public void setListing(final boolean listing) {
                super.setListing(listing);
                if(!listing) {
                    listed.countDown();
                }
            }

            @Override
            public void transfer(final Session<?> source, final Session<?> destination, final Path f, final Local local, final TransferOptions options,
                                 final TransferStatus segment, final ConnectionCallback prompt, final ProgressListener progress, final StreamListener listener) throws BackgroundException {
                if(f.equals(child)) {
                    try {
                        // Block transfer of last file until listing is finished
                        if(listed.await(1, TimeUnit.MINUTES)) {
                            events.add("listed");
                        }
                    }
                    catch(InterruptedException e) {
                        throw new ConnectionCanceledException(e);
                    }
                }
                super.transfer(source, destination, f, local, options, segment, prompt, progress, listener);
            }
        };
        final ConcurrentTransferWorker worker = this.worker(t);
        this.run(worker, true);
        assertTrue(events.contains("listed"));
        assertFalse(t.isListing());
        assertTrue(t.isComplete());
        worker.cleanup(true);
    }

    /**
     * Connection of failed listing released before retrying with a connection limit of one for tasks
     */
    @Test(timeout = 60000L)
    public void testRetryListingReleaseConnection() throws Exception {
        final Path directory = new Path("/d", EnumSet.of(Path.Type.directory));
        final Path file = new Path(directory, "f1", EnumSet.of(Path.Type.file));
        final Path nested = new Path(directory, "sub", EnumSet.of(Path.Type.directory));
        final Path child = new Path(nested, "f2", EnumSet.of(Path.Type.file));
        final AtomicInteger listings = new AtomicInteger();
        final List<String> events = Collections.synchronizedList(new ArrayList<>());
        final Host host = new Host(new TestProtocol(), "test.cyberduck.ch");
        final Transfer t = new TreeDownloadTransfer(host, directory, file, nested, child, events) {
            @Override
            public List<TransferItem> list(final Session<?> session, final Path folder, final Local local, final ListProgressListener listener) throws BackgroundException {
                if(folder.equals(nested) && listings.incrementAndGet() == 1) {
                    throw new ConnectionRefusedException(folder.getAbsolute(), null);
                }
                return super.list(session, folder, local, listener);
            }
        };
        // One connection for run and one for tasks
        final DefaultSessionPool pool = new DefaultSessionPool(new TestLoginConnectionService(), new DisabledX509TrustManager(), new DefaultX509KeyManager(),
                new DefaultVaultRegistry(new DisabledPasswordCallback()),
                new DisabledTranscriptListener(), host).withMaxTotal(2);
        final ConcurrentTransferWorker worker = new ConcurrentTransferWorker(
                pool, SessionPool.DISCONNECTED, t, new TransferOptions(), new TransferSpeedometer(t), new DisabledTransferPrompt() {
            @Override
            public TransferAction prompt(final TransferItem file) {
                return TransferAction.overwrite;
            }
        }, new DisabledTransferErrorCallback(),
                LoginCallback.noop, ProgressListener.noop, StreamListener.noop, new DisabledNotificationService()
        );
        final String retry = PreferencesFactory.get().getProperty("connection.retry");
        final String delay = PreferencesFactory.get().getProperty("connection.retry.delay");
        final String backoff = PreferencesFactory.get().getProperty("connection.retry.backoff.enable");
        PreferencesFactory.get().setProperty("connection.retry", 1);
        PreferencesFactory.get().setProperty("connection.retry.delay", 0);
        PreferencesFactory.get().setProperty("connection.retry.backoff.enable", false);
        try {
            this.run(worker, true);
        }
        finally {
            PreferencesFactory.get().setProperty("connection.retry", retry);
            PreferencesFactory.get().setProperty("connection.retry.delay", delay);
            PreferencesFactory.get().setProperty("connection.retry.backoff.enable", backoff);
        }
        assertEquals(2, listings.get());
        assertTrue(events.contains("transfer " + child.getAbsolute()));
        worker.cleanup(true);
    }

    @Test(timeout = 60000L)
    public void testNoPromptWhenCanceledInRetryPause() throws Exception {
        final CountDownLatch paused = new CountDownLatch(1);
        final List<String> prompts = Collections.synchronizedList(new ArrayList<>());
        final ConcurrentTransferWorker worker = this.worker(new RetryPauseDownloadTransfer(null), paused, (item, status, failure, pending) -> {
            prompts.add(item.remote.getName());
            return false;
        });
        final Set<Thread> baseline = transferThreads();
        final Thread cancel = new Thread(() -> {
            try {
                paused.await();
                worker.cancel();
            }
            catch(InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        cancel.start();
        assertThrows(ConnectionCanceledException.class, () -> worker.run(worker.borrow(ConcurrentTransferWorker.Connection.source)));
        cancel.join();
        worker.cleanup(false);
        assertTrue(baseline.containsAll(awaitTransferThreads(baseline)));
        assertEquals(Collections.emptyList(), prompts);
    }

    @Test(timeout = 60000L)
    public void testNoPromptWhenInterruptedInRetryPause() throws Exception {
        final CountDownLatch paused = new CountDownLatch(1);
        final List<String> prompts = Collections.synchronizedList(new ArrayList<>());
        final ConcurrentTransferWorker worker = this.worker(new RetryPauseDownloadTransfer(paused), paused, (item, status, failure, pending) -> {
            prompts.add(item.remote.getName());
            return false;
        });
        final Set<Thread> baseline = transferThreads();
        assertThrows(ConnectionCanceledException.class, () -> worker.run(worker.borrow(ConcurrentTransferWorker.Connection.source)));
        // Interrupts pause of other file
        worker.cleanup(false);
        assertTrue(baseline.containsAll(awaitTransferThreads(baseline)));
        assertEquals(Collections.singletonList("denied"), prompts);
    }

    private ConcurrentTransferWorker worker(final Transfer t, final CountDownLatch paused, final TransferErrorCallback error) {
        final DefaultSessionPool pool = new DefaultSessionPool(new TestLoginConnectionService(), new DisabledX509TrustManager(), new DefaultX509KeyManager(),
                new DefaultVaultRegistry(new DisabledPasswordCallback()),
                new DisabledTranscriptListener(), t.getSource());
        return new ConcurrentTransferWorker(
                pool, SessionPool.DISCONNECTED, t, new TransferOptions(), new TransferSpeedometer(t), new DisabledTransferPrompt(), error,
                LoginCallback.noop, new ProgressListener() {
            @Override
            public void message(final String message) {
                if(message.startsWith("Retry again")) {
                    paused.countDown();
                }
            }
        }, StreamListener.noop, new DisabledNotificationService());
    }

    /**
     * Run transfer with given setting to transfer while listing
     */
    private void run(final ConcurrentTransferWorker worker, final boolean incremental) throws BackgroundException {
        final String download = PreferencesFactory.get().getProperty("queue.download.incremental");
        final String upload = PreferencesFactory.get().getProperty("queue.upload.incremental");
        PreferencesFactory.get().setProperty("queue.download.incremental", incremental);
        PreferencesFactory.get().setProperty("queue.upload.incremental", incremental);
        final Session<?> session = worker.borrow(ConcurrentTransferWorker.Connection.source);
        try {
            assertTrue(worker.run(session));
        }
        finally {
            worker.release(session, ConcurrentTransferWorker.Connection.source, null);
            PreferencesFactory.get().setProperty("queue.download.incremental", download);
            PreferencesFactory.get().setProperty("queue.upload.incremental", upload);
        }
    }

    private ConcurrentTransferWorker worker(final Transfer t) {
        final DefaultSessionPool pool = new DefaultSessionPool(new TestLoginConnectionService(), new DisabledX509TrustManager(), new DefaultX509KeyManager(),
                new DefaultVaultRegistry(new DisabledPasswordCallback()),
                new DisabledTranscriptListener(), t.getSource());
        return new ConcurrentTransferWorker(
                pool, SessionPool.DISCONNECTED, t, new TransferOptions(), new TransferSpeedometer(t), new DisabledTransferPrompt() {
            @Override
            public TransferAction prompt(final TransferItem file) {
                return TransferAction.overwrite;
            }
        }, new DisabledTransferErrorCallback(),
                LoginCallback.noop, ProgressListener.noop, StreamListener.noop, new DisabledNotificationService()
        );
    }

    /**
     * Download with a file failing with network error to pause before retry and another denied while first is paused
     */
    private static class RetryPauseDownloadTransfer extends DownloadTransfer {
        private final CountDownLatch paused;

        /**
         * @param paused Await before failing other file or null to complete it
         */
        public RetryPauseDownloadTransfer(final CountDownLatch paused) {
            super(new Host(new TestProtocol(), "test.cyberduck.ch")
                            .setProperty("connection.retry", "1").setProperty("connection.retry.delay", "300"),
                    Arrays.asList(new TransferItem(new Path("/refused", EnumSet.of(Path.Type.file)), new NullLocal("/refused")),
                            new TransferItem(new Path("/denied", EnumSet.of(Path.Type.file)), new NullLocal("/denied"))));
            this.paused = paused;
        }

        @Override
        public TransferAction action(final Session<?> source, final Session<?> destination, final boolean resumeRequested, final boolean reloadRequested,
                                     final TransferPrompt prompt, final ListProgressListener listener) {
            return TransferAction.overwrite;
        }

        @Override
        public void transfer(final Session<?> source, final Session<?> destination, final Path file, final Local local, final TransferOptions options,
                             final TransferStatus segment, final ConnectionCallback prompt,
                             final ProgressListener progress, final StreamListener listener) throws BackgroundException {
            if("refused".equals(file.getName())) {
                throw new ConnectionRefusedException(file.getAbsolute(), new SocketException());
            }
            if(paused != null) {
                try {
                    paused.await();
                }
                catch(InterruptedException e) {
                    throw new ConnectionCanceledException(e);
                }
                throw new AccessDeniedException(file.getAbsolute());
            }
        }

        @Override
        public AbstractDownloadFilter filter(final Session<?> source, final Session<?> destination, final TransferAction action, final ProgressListener listener) {
            return new AbstractDownloadFilter(new DisabledDownloadSymlinkResolver(), source, null) {
                @Override
                public boolean accept(final Path file, final Local local, final TransferStatus parent, final ProgressListener progress) {
                    return true;
                }

                @Override
                public TransferStatus prepare(final Path file, final Local local, final TransferStatus parent, final ProgressListener progress) {
                    return new TransferStatus();
                }

                @Override
                public void apply(final Path file, final Local local, final TransferStatus status, final ProgressListener listener) {
                    //
                }

                @Override
                public void complete(final Path file, final Local local, final TransferStatus status, final ProgressListener listener) {
                    //
                }
            };
        }
    }

    /**
     * Download of directory with one file and nested directory with one file recording events
     */
    private static class TreeDownloadTransfer extends DownloadTransfer {
        private final Path directory;
        private final Path file;
        private final Path nested;
        private final Path child;
        private final List<String> events;

        public TreeDownloadTransfer(final Host host, final Path directory, final Path file, final Path nested, final Path child, final List<String> events) {
            super(host, directory, new NullLocal(directory.getAbsolute()));
            this.directory = directory;
            this.file = file;
            this.nested = nested;
            this.child = child;
            this.events = events;
        }

        @Override
        public TransferAction action(final Session<?> source, final Session<?> destination, final boolean resumeRequested, final boolean reloadRequested,
                                     final TransferPrompt prompt, final ListProgressListener listener) {
            return TransferAction.overwrite;
        }

        @Override
        public List<TransferItem> list(final Session<?> session, final Path folder, final Local local, final ListProgressListener listener) throws BackgroundException {
            events.add("list " + folder.getAbsolute());
            if(folder.equals(directory)) {
                return Arrays.asList(new TransferItem(file, new NullLocal(file.getAbsolute())), new TransferItem(nested, new NullLocal(nested.getAbsolute())));
            }
            if(folder.equals(nested)) {
                return Collections.singletonList(new TransferItem(child, new NullLocal(child.getAbsolute())));
            }
            return Collections.emptyList();
        }

        @Override
        public void mkdir(final Session<?> source, final Session<?> destination, final TransferItem item, final TransferStatus status,
                          final TransferPathFilter filter, final ProgressListener listener) {
            if(item.remote.isDirectory()) {
                events.add("mkdir " + item.remote.getAbsolute());
            }
        }

        @Override
        public void transfer(final Session<?> source, final Session<?> destination, final Path f, final Local local, final TransferOptions options,
                             final TransferStatus segment, final ConnectionCallback prompt, final ProgressListener progress, final StreamListener listener) throws BackgroundException {
            if(f.isFile()) {
                events.add("transfer " + f.getAbsolute());
            }
        }

        @Override
        public AbstractDownloadFilter filter(final Session<?> source, final Session<?> destination, final TransferAction action, final ProgressListener listener) {
            return new AbstractDownloadFilter(new DisabledDownloadSymlinkResolver(), source, null) {
                @Override
                public boolean accept(final Path file, final Local local, final TransferStatus parent, final ProgressListener progress) {
                    return true;
                }

                @Override
                public TransferStatus prepare(final Path file, final Local local, final TransferStatus parent, final ProgressListener progress) {
                    return new TransferStatus();
                }

                @Override
                public void apply(final Path file, final Local local, final TransferStatus status, final ProgressListener listener) {
                    //
                }

                @Override
                public void complete(final Path file, final Local local, final TransferStatus status, final ProgressListener listener) {
                    //
                }
            };
        }
    }

    /**
     * @return Threads of transfer pools
     */
    private static Set<Thread> transferThreads() {
        return Thread.getAllStackTraces().keySet().stream()
                .filter(thread -> thread.getName().matches("[A-Za-z0-9]+-transfer-\\d+")).collect(Collectors.toSet());
    }

    /**
     * @param expected Threads existing before test. Threads of pools from previous tests may still be exiting.
     * @return Threads of transfer pools once no threads other than expected are left
     */
    private static Set<Thread> awaitTransferThreads(final Set<Thread> expected) throws InterruptedException {
        Set<Thread> threads = transferThreads();
        for(int i = 0; i < 50 && !expected.containsAll(threads); i++) {
            Thread.sleep(100L);
            threads = transferThreads();
        }
        return threads;
    }
}
