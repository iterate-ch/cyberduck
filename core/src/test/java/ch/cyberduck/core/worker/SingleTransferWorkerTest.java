package ch.cyberduck.core.worker;

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.NullLocal;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathCache;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Bulk;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.notification.DisabledNotificationService;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.core.transfer.CopyTransfer;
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

import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public class SingleTransferWorkerTest {

    @Test
    public void testUploadPrepareOverrideRootDoesNotExist() throws Exception {
        final Path child = new Path("/t/c", EnumSet.of(Path.Type.file));
        final Path root = new Path("/t", EnumSet.of(Path.Type.directory)) {
            @Override
            public Path getParent() {
                return new Path("/", EnumSet.of(Path.Type.directory));
            }
        };
        final NullLocal local = new NullLocal("l") {
            @Override
            public AttributedList<Local> list() {
                AttributedList<Local> l = new AttributedList<>();
                l.add(new NullLocal(this.getAbsolute(), "c") {
                    @Override
                    public boolean exists() {
                        return true;
                    }
                });
                return l;
            }

            @Override
            public boolean exists() {
                return true;
            }
        };
        final Transfer t = new UploadTransfer(new Host(new TestProtocol()), root, local) {
            @Override
            public void transfer(final Session<?> source, final Session<?> destination, final Path file, Local local,
                                 final TransferOptions options, final TransferStatus segment,
                                 final ConnectionCallback prompt,
                                 final ProgressListener progress, final StreamListener listener) {
                //
            }
        };
        final NullSession session = new NullSession(new Host(new TestProtocol()));
        final SingleTransferWorker worker = new SingleTransferWorker(session, session, t, new TransferOptions(), new TransferSpeedometer(t), new DisabledTransferPrompt() {
            @Override
            public TransferAction prompt(final TransferItem file) {
                return TransferAction.overwrite;
            }
        }, new DisabledTransferErrorCallback(),
                ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService()) {
            @Override
            public Future<TransferStatus> transfer(final TransferItem item, final TransferAction action) throws BackgroundException {
                if(item.remote.equals(root)) {
                    assertTrue(this.getCache().isCached(new TransferItem(root, local)));
                }
                super.transfer(new TransferItem(item.remote, new NullLocal("l") {
                    @Override
                    public AttributedList<Local> list() {
                        AttributedList<Local> l = new AttributedList<>();
                        l.add(new NullLocal(this.getAbsolute(), "c"));
                        return l;
                    }
                }), action);
                assertFalse(this.getCache().isCached(new TransferItem(child, local)));
                return null;
            }
        };
        runTwoPhase(worker, session);
        assertFalse(worker.getCache().isCached(new TransferItem(child, local)));
    }

    @Test
    public void testUploadPrepareOverrideRootExists() throws Exception {
        final Path child = new Path("/t/c", EnumSet.of(Path.Type.file));
        final Path root = new Path("/t", EnumSet.of(Path.Type.directory));
        final NullLocal local = new NullLocal("l") {
            @Override
            public AttributedList<Local> list() {
                AttributedList<Local> l = new AttributedList<>();
                l.add(new NullLocal(this.getAbsolute(), "c") {
                    @Override
                    public boolean exists() {
                        return true;
                    }
                });
                return l;
            }

            @Override
            public boolean exists() {
                return true;
            }
        };
        final Transfer t = new UploadTransfer(new Host(new TestProtocol()), root, local) {
            @Override
            public void transfer(final Session<?> source, final Session<?> destination, final Path file, Local local,
                                 final TransferOptions options, final TransferStatus segment,
                                 final ConnectionCallback prompt,
                                 final ProgressListener progress, final StreamListener listener) {
                if(file.equals(root)) {
                    assertTrue(segment.isExists());
                }
                else {
                    assertFalse(segment.isExists());
                }
            }
        };
        final NullSession session = new NullSession(new Host(new TestProtocol())) {
            @Override
            public AttributedList<Path> list(final Path file, final ListProgressListener listener) {
                return new AttributedList<>(Collections.singletonList(new Path("/t", EnumSet.of(Path.Type.directory))));
            }
        };
        final SingleTransferWorker worker = new SingleTransferWorker(session, session, t, new TransferOptions(), new TransferSpeedometer(t), new DisabledTransferPrompt() {
            @Override
            public TransferAction prompt(final TransferItem file) {
                return TransferAction.overwrite;
            }
        }, new DisabledTransferErrorCallback(),
                ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService()) {
            @Override
            public Future<TransferStatus> transfer(final TransferItem item, final TransferAction action) throws BackgroundException {
                if(item.remote.equals(root)) {
                    assertTrue(this.getCache().isCached(new TransferItem(root, local)));
                }
                super.transfer(item, action);
                assertFalse(this.getCache().isCached(new TransferItem(child, local)));
                return null;
            }
        };
        runTwoPhase(worker, session);
        assertFalse(worker.getCache().isCached(new TransferItem(child, local)));
        assertTrue(worker.getCache().isEmpty());
    }

    @Test
    public void testDownloadPrepareOverride() throws Exception {
        final Path child = new Path("/t/c", EnumSet.of(Path.Type.file));
        final Path root = new Path("/t", EnumSet.of(Path.Type.directory));
        final NullLocal local = new NullLocal("l") {
            @Override
            public boolean exists() {
                return true;
            }

            @Override
            public boolean isDirectory() {
                return true;
            }

            @Override
            public boolean isFile() {
                return false;
            }

            @Override
            public AttributedList<Local> list() {
                return AttributedList.emptyList();
            }
        };
        final PathCache cache = new PathCache(2);
        cache.put(root.getParent(), new AttributedList<>(Collections.singletonList(root)));
        cache.put(root, new AttributedList<>(Collections.singletonList(child)));
        final Transfer t = new DownloadTransfer(new Host(new TestProtocol()), root, local) {
            @Override
            public void transfer(final Session<?> source, final Session<?> destination, final Path file, Local local,
                                 final TransferOptions options, final TransferStatus segment,
                                 final ConnectionCallback prompt,
                                 final ProgressListener progress, final StreamListener listener) {
                if(file.equals(root)) {
                    assertTrue(segment.isExists());
                }
                else {
                    assertFalse(segment.isExists());
                }
            }
        }.withCache(cache);
        final NullSession session = new NullSession(new Host(new TestProtocol()));
        final SingleTransferWorker worker = new SingleTransferWorker(session, session, t, new TransferOptions(), new TransferSpeedometer(t), new DisabledTransferPrompt() {
            @Override
            public TransferAction prompt(final TransferItem file) {
                return TransferAction.overwrite;
            }
        }, new DisabledTransferErrorCallback(),
                ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService()) {
            @Override
            public Future<TransferStatus> transfer(final TransferItem item, final TransferAction action) throws BackgroundException {
                if(item.remote.equals(root)) {
                    assertTrue(this.getCache().isCached(new TransferItem(root, local)));
                }
                super.transfer(new TransferItem(item.remote, new NullLocal("l")), action);
                if(item.remote.equals(root)) {
                    assertFalse(this.getCache().isCached(new TransferItem(root, local)));
                }
                return null;
            }
        };
        runTwoPhase(worker, session);
        assertFalse(worker.getCache().isCached(new TransferItem(child, local)));
        assertTrue(worker.getCache().isEmpty());
    }

    @Test
    public void testFailedStatusUploadWithLengthOfLocalFile() throws Exception {
        final Path file = new Path("/t", EnumSet.of(Path.Type.file));
        final Local local = new Local(System.getProperty("java.io.tmpdir"), new AlphanumericRandomStringService().random());
        Files.write(Paths.get(local.getAbsolute()), new byte[]{1, 2, 3});
        try {
            final Host bookmark = new Host(new TestProtocol());
            final Transfer t = new UploadTransfer(bookmark, file, local);
            final NullSession session = new NullSession(bookmark);
            final SingleTransferWorker worker = new SingleTransferWorker(session, session, t, new TransferOptions(), new TransferSpeedometer(t),
                    new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                    ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService());
            final TransferStatus status = worker.failed(file, local, new AccessDeniedException());
            assertEquals(3L, status.getLength());
            assertFalse(status.isComplete());
        }
        finally {
            local.delete();
        }
    }

    @Test
    public void testFailedStatusDownloadWithLengthOfRemoteFile() throws Exception {
        final Path file = new Path("/t", EnumSet.of(Path.Type.file));
        file.attributes().setSize(5L);
        final NullLocal local = new NullLocal("l");
        final Host bookmark = new Host(new TestProtocol());
        final Transfer t = new DownloadTransfer(bookmark, file, local);
        final NullSession session = new NullSession(bookmark);
        final SingleTransferWorker worker = new SingleTransferWorker(session, session, t, new TransferOptions(), new TransferSpeedometer(t),
                new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService());
        assertEquals(5L, worker.failed(file, local, new AccessDeniedException()).getLength());
    }

    @Test
    public void testFailedStatusPrepared() throws Exception {
        final Path file = new Path("/t", EnumSet.of(Path.Type.file));
        file.attributes().setSize(5L);
        final NullLocal local = new NullLocal("l");
        final Host bookmark = new Host(new TestProtocol());
        final Transfer t = new DownloadTransfer(bookmark, file, local);
        final NullSession session = new NullSession(bookmark);
        final SingleTransferWorker worker = new SingleTransferWorker(session, session, t, new TransferOptions(), new TransferSpeedometer(t),
                new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService());
        final TransferStatus prepared = new TransferStatus().setLength(7L).setComplete();
        worker.getStatus().put(new TransferItem(file, local), prepared);
        final TransferStatus status = worker.failed(file, local, new AccessDeniedException());
        // Status determined by filter is preferred over length of file
        assertEquals(7L, status.getLength());
        assertNotSame(prepared, status);
        assertFalse(status.isComplete());
        // Status in table is not modified
        assertTrue(prepared.isComplete());
    }

    @Test
    public void testErrorCallbackStatusWhenFilterPrepareFails() throws Exception {
        final Path file = new Path("/t", EnumSet.of(Path.Type.file));
        file.attributes().setSize(5L);
        final AtomicReference<TransferStatus> failed = new AtomicReference<>();
        this.runWithFailingFilter(file, new TransferPathFilterStub() {
            @Override
            public TransferStatus prepare(final Path file, final Local local, final TransferStatus parent, final ProgressListener listener) throws BackgroundException {
                throw new AccessDeniedException();
            }
        }, failed);
        assertNotNull(failed.get());
        // Length of remote file instead of unknown length of root parent status
        assertEquals(5L, failed.get().getLength());
        assertFalse(failed.get().isComplete());
    }

    @Test
    public void testErrorCallbackStatusWhenFilterApplyFails() throws Exception {
        final Path file = new Path("/t", EnumSet.of(Path.Type.file));
        file.attributes().setSize(5L);
        final AtomicReference<TransferStatus> prepared = new AtomicReference<>();
        final AtomicReference<TransferStatus> failed = new AtomicReference<>();
        this.runWithFailingFilter(file, new TransferPathFilterStub() {
            @Override
            public TransferStatus prepare(final Path file, final Local local, final TransferStatus parent, final ProgressListener listener) {
                final TransferStatus status = new TransferStatus().setLength(7L);
                prepared.set(status);
                return status;
            }

            @Override
            public void apply(final Path file, final Local local, final TransferStatus status, final ProgressListener listener) throws BackgroundException {
                throw new AccessDeniedException();
            }
        }, failed);
        assertNotNull(failed.get());
        // Status determined by filter is passed to callback
        assertEquals(7L, failed.get().getLength());
        assertNotSame(prepared.get(), failed.get());
    }

    /**
     * Run copy transfer of single file with filter and error callback continuing on failure capturing status
     */
    private void runWithFailingFilter(final Path file, final TransferPathFilter filter, final AtomicReference<TransferStatus> failed) throws BackgroundException {
        final Host bookmark = new Host(new TestProtocol());
        final Transfer t = new CopyTransfer(bookmark, bookmark,
                Collections.singletonMap(file, new Path("/c", EnumSet.of(Path.Type.file)))) {
            @Override
            public TransferPathFilter filter(final Session<?> source, final Session<?> destination, final TransferAction action, final ProgressListener listener) {
                return filter;
            }
        };
        final NullSession session = new NullSession(bookmark);
        final SingleTransferWorker worker = new SingleTransferWorker(session, session, t, new TransferOptions(), new TransferSpeedometer(t), new DisabledTransferPrompt() {
            @Override
            public TransferAction prompt(final TransferItem file) {
                return TransferAction.overwrite;
            }
        }, new TransferErrorCallback() {
            @Override
            public boolean prompt(final TransferItem item, final TransferStatus status, final BackgroundException failure, final int pending) {
                assertEquals(file, item.remote);
                assertTrue(failed.compareAndSet(null, status));
                // Continue
                return true;
            }
        }, ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService()) {
            @Override
            public Future<TransferStatus> transfer(final TransferItem item, final TransferAction action) {
                // Skip transfer
                return null;
            }
        };
        worker.run(session);
    }

    private static class TransferPathFilterStub implements TransferPathFilter {
        @Override
        public boolean accept(final Path file, final Local local, final TransferStatus parent, final ProgressListener listener) {
            return true;
        }

        @Override
        public TransferStatus prepare(final Path file, final Local local, final TransferStatus parent, final ProgressListener listener) throws BackgroundException {
            return new TransferStatus();
        }

        @Override
        public void apply(final Path file, final Local local, final TransferStatus status, final ProgressListener listener) throws BackgroundException {
            //
        }

        @Override
        public void complete(final Path file, final Local local, final TransferStatus status, final ProgressListener listener) {
            //
        }
    }

    @Test(expected = NotfoundException.class)
    public void testUploadFileNotFound() throws Exception {
        // #7791
        final Path root = new Path("/t", EnumSet.of(Path.Type.file));
        final Host bookmark = new Host(new TestProtocol());
        final Transfer t = new UploadTransfer(bookmark, root,
                new NullLocal("l") {
                    @Override
                    public boolean exists() {
                        // Will give a not found failure
                        return false;
                    }
                });
        final NullSession session = new NullSession(bookmark) {
            @Override
            public AttributedList<Path> list(final Path file, final ListProgressListener listener) {
                return new AttributedList<>(Collections.singletonList(new Path("/t", EnumSet.of(Path.Type.directory))));
            }
        };
        try {
            new SingleTransferWorker(session, session, t, new TransferOptions(), new TransferSpeedometer(t), new DisabledTransferPrompt() {
                @Override
                public TransferAction prompt(final TransferItem file) {
                    return TransferAction.overwrite;
                }
            }, new DisabledTransferErrorCallback(),
                    ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService()) {
                @Override
                public Future<TransferStatus> transfer(final TransferItem file, final TransferAction action) {
                    // Expected not found
                    fail();
                    return null;
                }
            }.run(session);
        }
        catch(NotfoundException e) {
            // Expected
            assertFalse(t.isComplete());
            throw e;
        }
    }

    @Test
    public void testDownloadIncrementalDepthFirst() throws Exception {
        final List<String> events = new ArrayList<>();
        final Transfer t = tree(events);
        final NullSession session = new NullSession(new Host(new TestProtocol()));
        final SingleTransferWorker worker = new SingleTransferWorker(session, session, t, new TransferOptions(), new TransferSpeedometer(t),
                new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService());
        final String property = "queue.download.incremental";
        final String previous = PreferencesFactory.get().getProperty(property);
        PreferencesFactory.get().setProperty(property, true);
        try {
            assertTrue(worker.run(session));
        }
        finally {
            PreferencesFactory.get().setProperty(property, previous);
        }
        assertEquals(Arrays.asList("mkdir /t", "list /t", "transfer /t/a", "mkdir /t/s", "list /t/s", "transfer /t/s/b"), events);
        assertTrue(worker.getCache().isEmpty());
    }

    /**
     * Download of /t with file /t/a and directory /t/s with file /t/s/b recording events
     */
    private static Transfer tree(final List<String> events) {
        final Path root = new Path("/t", EnumSet.of(Path.Type.directory));
        final Path file = new Path(root, "a", EnumSet.of(Path.Type.file));
        final Path nested = new Path(root, "s", EnumSet.of(Path.Type.directory));
        final Path child = new Path(nested, "b", EnumSet.of(Path.Type.file));
        return new DownloadTransfer(new Host(new TestProtocol()), root, new NullLocal("/t")) {
            @Override
            public TransferAction action(final Session<?> source, final Session<?> destination, final boolean resumeRequested, final boolean reloadRequested,
                                         final TransferPrompt prompt, final ListProgressListener listener) {
                return TransferAction.overwrite;
            }

            @Override
            public List<TransferItem> list(final Session<?> session, final Path directory, final Local local, final ListProgressListener listener) {
                events.add("list " + directory.getAbsolute());
                if(directory.equals(root)) {
                    return Arrays.asList(new TransferItem(file, new NullLocal("/t/a")), new TransferItem(nested, new NullLocal("/t/s")));
                }
                return Collections.singletonList(new TransferItem(child, new NullLocal("/t/s/b")));
            }

            @Override
            public void mkdir(final Session<?> source, final Session<?> destination, final TransferItem item, final TransferStatus status,
                              final TransferPathFilter filter, final ProgressListener listener) {
                if(item.remote.isDirectory()) {
                    if(item.remote.isDirectory()) {
                events.add("mkdir " + item.remote.getAbsolute());
            }
                }
            }

            @Override
            public void transfer(final Session<?> source, final Session<?> destination, final Path f, final Local local,
                                 final TransferOptions options, final TransferStatus segment, final ConnectionCallback prompt,
                                 final ProgressListener progress, final StreamListener listener) {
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
        };
    }

    @Test
    public void testPrepareAllWithoutIncrementalBulkFeature() throws Exception {
        final List<String> events = new ArrayList<>();
        final Transfer t = tree(events);
        final NullSession session = new NullSession(new Host(new TestProtocol())) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Bulk.class) {
                    // Requires complete set of files
                    return (T) new Bulk<Void>() {
                        @Override
                        public Void pre(final Transfer.Type type, final Map<TransferItem, TransferStatus> files, final ConnectionCallback callback) {
                            events.add("pre " + files.size());
                            return null;
                        }

                        @Override
                        public void post(final Transfer.Type type, final Map<TransferItem, TransferStatus> files, final ConnectionCallback callback) {
                            //
                        }
                    };
                }
                return super._getFeature(type);
            }
        };
        final SingleTransferWorker worker = new SingleTransferWorker(session, session, t, new TransferOptions(), new TransferSpeedometer(t),
                new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService());
        final String property = "queue.download.incremental";
        final String previous = PreferencesFactory.get().getProperty(property);
        PreferencesFactory.get().setProperty(property, true);
        try {
            assertTrue(worker.run(session));
        }
        finally {
            PreferencesFactory.get().setProperty(property, previous);
        }
        // Bulk feature invoked with all files after listing all directories
        assertEquals(Arrays.asList("list /t", "list /t/s", "pre 4"), events.subList(0, 3));
        assertTrue(events.indexOf("pre 4") < events.indexOf("transfer /t/a"));
        assertTrue(events.indexOf("transfer /t/a") < events.indexOf("transfer /t/s/b"));
    }

    @Test
    public void testIncrementalBulkFeaturePrepare() throws Exception {
        final List<String> events = new ArrayList<>();
        final Transfer t = tree(events);
        final NullSession session = new NullSession(new Host(new TestProtocol())) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Bulk.class) {
                    return (T) new Bulk<Void>() {
                        @Override
                        public Void pre(final Transfer.Type type, final Map<TransferItem, TransferStatus> files, final ConnectionCallback callback) {
                            events.add("pre " + files.size());
                            return null;
                        }

                        @Override
                        public void prepare(final Transfer.Type type, final TransferItem file, final TransferStatus status, final TransferStatus parent,
                                final ConnectionCallback callback) {
                            events.add("prepare " + file.remote.getAbsolute());
                        }

                        @Override
                        public void post(final Transfer.Type type, final Map<TransferItem, TransferStatus> files, final ConnectionCallback callback) {
                            //
                        }

                        @Override
                        public EnumSet<Flags> features(final Transfer.Type type, final List<TransferItem> roots) {
                            return EnumSet.of(Flags.incremental);
                        }
                    };
                }
                return super._getFeature(type);
            }
        };
        final SingleTransferWorker worker = new SingleTransferWorker(session, session, t, new TransferOptions(), new TransferSpeedometer(t),
                new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService());
        final String property = "queue.download.incremental";
        final String previous = PreferencesFactory.get().getProperty(property);
        PreferencesFactory.get().setProperty(property, true);
        try {
            assertTrue(worker.run(session));
        }
        finally {
            PreferencesFactory.get().setProperty(property, previous);
        }
        // Pre with root only and prepare for every file found while listing prior creating directory or transferring file
        assertEquals(Arrays.asList("pre 1", "mkdir /t", "list /t",
                "prepare /t/a", "transfer /t/a",
                "prepare /t/s", "mkdir /t/s", "list /t/s",
                "prepare /t/s/b", "transfer /t/s/b"), events);
    }

    @Test
    public void testIncrementalSettingPerTransferType() throws Exception {
        final NullSession session = new NullSession(new Host(new TestProtocol()));
        final Transfer download = new DownloadTransfer(new Host(new TestProtocol()), new Path("/t", EnumSet.of(Path.Type.directory)), new NullLocal("/t"));
        final Transfer upload = new UploadTransfer(new Host(new TestProtocol()), new Path("/t", EnumSet.of(Path.Type.directory)), new NullLocal("/t"));
        final String previousDownload = PreferencesFactory.get().getProperty("queue.download.incremental");
        final String previousUpload = PreferencesFactory.get().getProperty("queue.upload.incremental");
        try {
            PreferencesFactory.get().setProperty("queue.download.incremental", true);
            PreferencesFactory.get().setProperty("queue.upload.incremental", false);
            assertTrue(worker(session, download).isIncremental(session));
            assertFalse(worker(session, upload).isIncremental(session));
            PreferencesFactory.get().setProperty("queue.download.incremental", false);
            PreferencesFactory.get().setProperty("queue.upload.incremental", true);
            assertFalse(worker(session, download).isIncremental(session));
            assertTrue(worker(session, upload).isIncremental(session));
        }
        finally {
            PreferencesFactory.get().setProperty("queue.download.incremental", previousDownload);
            PreferencesFactory.get().setProperty("queue.upload.incremental", previousUpload);
        }
    }

    private static SingleTransferWorker worker(final Session<?> session, final Transfer transfer) {
        return new SingleTransferWorker(session, session, transfer, new TransferOptions(), new TransferSpeedometer(transfer),
                new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService());
    }

    /**
     * Run with all files prepared prior transferring any file
     */
    private static void runTwoPhase(final SingleTransferWorker worker, final Session<?> session) throws BackgroundException {
        final String download = PreferencesFactory.get().getProperty("queue.download.incremental");
        final String upload = PreferencesFactory.get().getProperty("queue.upload.incremental");
        PreferencesFactory.get().setProperty("queue.download.incremental", false);
        PreferencesFactory.get().setProperty("queue.upload.incremental", false);
        try {
            worker.run(session);
        }
        finally {
            PreferencesFactory.get().setProperty("queue.download.incremental", download);
            PreferencesFactory.get().setProperty("queue.upload.incremental", upload);
        }
    }
}
