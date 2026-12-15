package ch.cyberduck.core.transfer;

import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DisabledConnectionCallback;
import ch.cyberduck.core.DisabledProgressListener;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.NullLocal;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.NullTransferSession;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathCache;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.filter.DownloadRegexFilter;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.local.LocalTouchFactory;
import ch.cyberduck.core.notification.DisabledNotificationService;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.core.shared.DefaultDownloadFeature;
import ch.cyberduck.core.transfer.download.AbstractDownloadFilter;
import ch.cyberduck.core.transfer.download.DownloadFilterOptions;
import ch.cyberduck.core.transfer.download.DownloadRegexPriorityComparator;
import ch.cyberduck.core.transfer.download.ResumeFilter;
import ch.cyberduck.core.transfer.symlink.DownloadSymlinkResolver;
import ch.cyberduck.core.worker.SingleTransferWorker;

import org.apache.commons.io.IOUtils;
import org.junit.Test;

import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class DownloadTransferTest {

    @Test
    public void testList() throws Exception {
        final Path root = new Path("/t", EnumSet.of(Path.Type.directory));
        Transfer t = new DownloadTransfer(new Host(new TestProtocol()), root, new NullLocal("l"));
        final NullSession session = new NullSession(new Host(new TestProtocol())) {
            @Override
            public AttributedList<Path> list(final Path file, final ListProgressListener listener) {
                final AttributedList<Path> children = new AttributedList<>();
                children.add(new Path("/t/c", EnumSet.of(Path.Type.file)));
                return children;
            }
        };
        assertEquals(Collections.singletonList(new TransferItem(new Path("/t/c", EnumSet.of(Path.Type.file)), new NullLocal("t", "c"))),
            t.list(session, root, new NullLocal("t") {
                @Override
                public boolean exists() {
                    return true;
                }
            }, new DisabledListProgressListener())
        );
    }

    @Test
    public void testPrepareWithAttributesFromListingEvictedFromCache() throws Exception {
        final Path root = new Path("/t", EnumSet.of(Path.Type.directory));
        final Path a = new Path(root, "a", EnumSet.of(Path.Type.directory));
        final Path b = new Path(root, "b", EnumSet.of(Path.Type.directory));
        final AtomicInteger lists = new AtomicInteger();
        final NullSession session = new NullSession(new Host(new TestProtocol())) {
            @Override
            public AttributedList<Path> list(final Path file, final ListProgressListener listener) {
                lists.incrementAndGet();
                final AttributedList<Path> children = new AttributedList<>();
                if(file.equals(root)) {
                    children.add(a);
                    children.add(b);
                }
                else {
                    final Path f = new Path(file, "f", EnumSet.of(Path.Type.file));
                    f.attributes().setSize(file.equals(a) ? 5L : 7L);
                    children.add(f);
                }
                return children;
            }
        };
        final Local local = new NullLocal(UUID.randomUUID().toString());
        // Cache only holding single directory listing
        final DownloadTransfer t = new DownloadTransfer(new Host(new TestProtocol()), root, local).withCache(new PathCache(1));
        t.list(session, a, new NullLocal(local, "a"), new DisabledListProgressListener());
        // Evicts listing of first directory from cache
        t.list(session, b, new NullLocal(local, "b"), new DisabledListProgressListener());
        assertEquals(2, lists.get());
        final Path file = new Path(a, "f", EnumSet.of(Path.Type.file));
        assertEquals(5L, t.filter(session, null, TransferAction.overwrite, ProgressListener.noop)
                .prepare(file, new NullLocal(new NullLocal(local, "a"), "f"), new TransferStatus().setExists(true), ProgressListener.noop).getLength());
        // No lookup of attributes listing parent directory again
        assertEquals(2, lists.get());
        // Keep attributes from listing when resetting cache to retry
        t.withCache(new PathCache(1));
        assertEquals(5L, t.filter(session, null, TransferAction.overwrite, ProgressListener.noop)
                .prepare(file, new NullLocal(new NullLocal(local, "a"), "f"), new TransferStatus().setExists(true), ProgressListener.noop).getLength());
        assertEquals(2, lists.get());
        // Discard attributes from listing once prepared
        t.prepared(new TransferItem(file, new NullLocal(new NullLocal(local, "a"), "f")));
        assertEquals(5L, t.filter(session, null, TransferAction.overwrite, ProgressListener.noop)
                .prepare(file, new NullLocal(new NullLocal(local, "a"), "f"), new TransferStatus().setExists(true), ProgressListener.noop).getLength());
        assertEquals(3, lists.get());
        // Discard all attributes from listing when transfer is stopped
        final Path other = new Path(b, "f", EnumSet.of(Path.Type.file));
        t.stop();
        assertEquals(7L, t.filter(session, null, TransferAction.overwrite, ProgressListener.noop)
                .prepare(other, new NullLocal(new NullLocal(local, "b"), "f"), new TransferStatus().setExists(true), ProgressListener.noop).getLength());
        assertEquals(4, lists.get());
    }

    @Test
    public void testListSorted() throws Exception {
        final Path root = new Path("/t", EnumSet.of(Path.Type.directory));
        final NullSession session = new NullSession(new Host(new TestProtocol())) {
            @Override
            public AttributedList<Path> list(final Path file, final ListProgressListener listener) {
                final AttributedList<Path> children = new AttributedList<>();
                children.add(new Path("/t/c", EnumSet.of(Path.Type.file)));
                children.add(new Path("/t/c.html", EnumSet.of(Path.Type.file)));
                return children;
            }
        };
        {
            Transfer t = new DownloadTransfer(new Host(new TestProtocol()), Collections.singletonList(new TransferItem(root, new NullLocal("l"))), new DownloadRegexFilter(),
                new DownloadRegexPriorityComparator(".*\\.html"));
            final List<TransferItem> list = t.list(session, root, new NullLocal("t") {
                @Override
                public boolean exists() {
                    return true;
                }
            }, new DisabledListProgressListener());
            assertEquals(new Path("/t/c.html", EnumSet.of(Path.Type.file)), list.get(0).remote);
            assertEquals(new Path("/t/c", EnumSet.of(Path.Type.file)), list.get(1).remote);
        }
        {
            Transfer t = new DownloadTransfer(new Host(new TestProtocol()), Collections.singletonList(new TransferItem(root, new NullLocal("l"))), new DownloadRegexFilter(),
                new DownloadRegexPriorityComparator());
            final List<TransferItem> list = t.list(session, root, new NullLocal("t") {
                @Override
                public boolean exists() {
                    return true;
                }
            }, new DisabledListProgressListener());
            assertEquals(new Path("/t/c.html", EnumSet.of(Path.Type.file)), list.get(1).remote);
            assertEquals(new Path("/t/c", EnumSet.of(Path.Type.file)), list.get(0).remote);
        }
    }

    @Test
    public void testChildrenEmpty() throws Exception {
        final Path root = new Path("/t", EnumSet.of(Path.Type.directory));
        final Transfer t = new DownloadTransfer(new Host(new TestProtocol()), root, null);
        final NullSession session = new NullSession(new Host(new TestProtocol())) {
            @Override
            public AttributedList<Path> list(final Path file, final ListProgressListener listener) {
                return AttributedList.emptyList();
            }
        };
        assertTrue(t.list(session, root, new NullLocal("t") {
            @Override
            public boolean exists() {
                return true;
            }
        }, new DisabledListProgressListener()).isEmpty());
    }

    @Test
    public void testPrepareDownloadHttp() throws Exception {
        final Host host = new Host(new TestProtocol(), "update.cyberduck.io", new Credentials(
            PreferencesFactory.get().getProperty("connection.login.anon.name"), null
        ));
        final Session<?> session = new NullTransferSession(host);
        final Path test = new Path("/Cyberduck-4.6.zip", EnumSet.of(Path.Type.file));
        final Transfer transfer = new DownloadTransfer(new Host(new TestProtocol()), test, new NullLocal(UUID.randomUUID().toString(), "transfer"));
        final SingleTransferWorker worker = new SingleTransferWorker(session, null, transfer, new TransferOptions(),
            new TransferSpeedometer(transfer), new DisabledTransferPrompt(), new DisabledTransferErrorCallback(),
                ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService());
        worker.prepare(test, new NullLocal(System.getProperty("java.io.tmpdir"), "c"), new TransferStatus().setExists(true),
                TransferAction.overwrite
        );
    }

    @Test
    public void testPrepareDownloadOverrideFilter() throws Exception {
        final Host host = new Host(new TestProtocol());
        final Session<?> session = new NullSession(host) {
            @Override
            public AttributedList<Path> list(final Path file, final ListProgressListener listener) {
                if(file.equals(new Path("/", EnumSet.of(Path.Type.volume, Path.Type.directory)))) {
                    return new AttributedList<>(Collections.singletonList(new Path("/transfer", EnumSet.of(Path.Type.directory))));
                }
                final Path f = new Path("/transfer/test", EnumSet.of(Path.Type.file));
                f.attributes().setSize(5L);
                return new AttributedList<>(Collections.singletonList(f));
            }
        };
        final Path test = new Path("/transfer", EnumSet.of(Path.Type.directory));
        final Local testLocal = new NullLocal(UUID.randomUUID().toString(), UUID.randomUUID().toString());
        final Transfer transfer = new DownloadTransfer(new Host(new TestProtocol()), test, testLocal);
        final SingleTransferWorker worker = new SingleTransferWorker(session, null, transfer, new TransferOptions(),
            new TransferSpeedometer(transfer), new DisabledTransferPrompt() {
            @Override
            public TransferAction prompt(final TransferItem file) {
                fail();
                return null;
            }
        }, new DisabledTransferErrorCallback(),
                ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService());
        worker.prepare(test, testLocal, new TransferStatus().setExists(true),
                TransferAction.overwrite
        );
        final TransferStatus status = new TransferStatus();
        status.setExists(false);
        assertEquals(status, worker.getStatus().get(new TransferItem(test, testLocal)));
        final TransferStatus expected = new TransferStatus();
        expected.setAppend(false);
        expected.setLength(5L);
        expected.setOffset(0L);
        expected.setExists(false);
        assertEquals(expected, worker.getStatus().get(new TransferItem(new Path("/transfer/test", EnumSet.of(Path.Type.file)), new NullLocal(testLocal, "test"))));
    }

    @Test
    public void testPrepareDownloadResumeFilter() throws Exception {
        final Host host = new Host(new TestProtocol());
        final Session<?> session = new NullTransferSession(host);
        final Path test = new Path("/transfer/test", EnumSet.of(Path.Type.file));
        test.attributes().setSize(5L);
        final Local local = new Local(System.getProperty("java.io.tmpdir") + "/transfer/" + UUID.randomUUID().toString());
        LocalTouchFactory.get().touch(local);
        final OutputStream out = local.getOutputStream(false);
        IOUtils.write("test", out, Charset.defaultCharset());
        out.close();
        final Transfer transfer = new DownloadTransfer(host, test, local) {
            @Override
            public AbstractDownloadFilter filter(final Session<?> source, final Session<?> d, final TransferAction action, final ProgressListener listener) {
                return new ResumeFilter(new DownloadSymlinkResolver(Collections.singletonList(new TransferItem(test))),
                        new NullTransferSession(new Host(new TestProtocol())), new DefaultDownloadFeature(session) {
                    @Override
                    public boolean offset(final Path file) {
                        return true;
                    }
                }, new DownloadFilterOptions(host));
            }
        };
        final SingleTransferWorker worker = new SingleTransferWorker(session, null, transfer, new TransferOptions(),
                new TransferSpeedometer(transfer), new DisabledTransferPrompt() {
            @Override
            public TransferAction prompt(final TransferItem file) {
                fail();
                return null;
            }
        }, new DisabledTransferErrorCallback(),
                ProgressListener.noop, StreamListener.noop, LoginCallback.noop, new DisabledNotificationService());
        worker.prepare(test, local, new TransferStatus().setExists(true),
                TransferAction.resume);
        final TransferStatus status = new TransferStatus();
        status.setExists(true);
        final TransferStatus expected = new TransferStatus();
        expected.setAppend(true);
        expected.setExists(true);
        expected.setOffset("test".getBytes().length);
        // Transfer length
        expected.setLength(5L - "test".getBytes().length);
        assertEquals(expected, worker.getStatus().get(new TransferItem(test, local)));
        local.delete();
    }

    @Test
    public void testActionFileExistsTrue() throws Exception {
        final Path root = new Path("t", EnumSet.of(Path.Type.file));
        Transfer t = new DownloadTransfer(new Host(new TestProtocol()), root, new NullLocal("p", "t") {
            @Override
            public boolean exists() {
                return true;
            }

            @Override
            public AttributedList<Local> list() {
                return new AttributedList<>(Collections.singletonList(new NullLocal("p", "a")));
            }
        });
        final AtomicBoolean prompt = new AtomicBoolean();
        assertEquals(TransferAction.callback, t.action(null, new NullSession(new Host(new TestProtocol())), false, false, new DisabledTransferPrompt() {
            @Override
            public TransferAction prompt(final TransferItem file) {
                prompt.set(true);
                return TransferAction.callback;
            }
        }, new DisabledListProgressListener()));
        assertTrue(prompt.get());
    }

    @Test
    public void testActionFileExistsFalse() throws Exception {
        final Path root = new Path("t", EnumSet.of(Path.Type.file));
        final Transfer t = new DownloadTransfer(new Host(new TestProtocol()), root, new NullLocal("p", "t") {
            @Override
            public boolean exists() {
                return false;
            }

            @Override
            public AttributedList<Local> list() {
                return new AttributedList<>(Collections.singletonList(new NullLocal("p", "a")));
            }
        });
        final AtomicBoolean prompt = new AtomicBoolean();
        final NullSession session = new NullSession(new Host(new TestProtocol()));
        assertEquals(TransferAction.overwrite, t.action(session, null, false, false, new DisabledTransferPrompt() {
            @Override
            public TransferAction prompt(final TransferItem file) {
                fail();
                return TransferAction.callback;
            }
        }, new DisabledListProgressListener()));
        assertFalse(prompt.get());
    }

    @Test
    public void testActionDirectoryExistsTrue() throws Exception {
        final Path root = new Path("t", EnumSet.of(Path.Type.directory));
        final Transfer t = new DownloadTransfer(new Host(new TestProtocol()), root, new NullLocal("p", "t") {
            @Override
            public boolean exists() {
                return true;
            }

            @Override
            public AttributedList<Local> list() {
                return new AttributedList<>(Collections.singletonList(new NullLocal("p", "a")));
            }
        });
        final AtomicBoolean prompt = new AtomicBoolean();
        final NullSession session = new NullSession(new Host(new TestProtocol()));
        assertEquals(TransferAction.callback, t.action(session, null, false, false, new DisabledTransferPrompt() {
            @Override
            public TransferAction prompt(final TransferItem file) {
                prompt.set(true);
                return TransferAction.callback;
            }
        }, new DisabledListProgressListener()));
        assertTrue(prompt.get());
    }

    @Test
    public void testActionDirectoryExistsFalse() throws Exception {
        final Path root = new Path("t", EnumSet.of(Path.Type.directory));
        final Transfer t = new DownloadTransfer(new Host(new TestProtocol()), root, new NullLocal("p", "t") {
            @Override
            public boolean exists() {
                return false;
            }

            @Override
            public AttributedList<Local> list() {
                return new AttributedList<>(Collections.singletonList(new NullLocal("p", "a")));
            }
        });
        final AtomicBoolean prompt = new AtomicBoolean();
        assertEquals(TransferAction.overwrite, t.action(null, new NullSession(new Host(new TestProtocol())), false, false, new DisabledTransferPrompt() {
            @Override
            public TransferAction prompt(final TransferItem file) {
                fail();
                return TransferAction.callback;
            }
        }, new DisabledListProgressListener()));
        assertFalse(prompt.get());
    }

    @Test
    public void testActionResume() throws Exception {
        final Path root = new Path("t", EnumSet.of(Path.Type.file));
        final Transfer t = new DownloadTransfer(new Host(new TestProtocol()), root, new NullLocal(System.getProperty("java.io.tmpdir")));
        assertEquals(TransferAction.resume, t.action(null, new NullSession(new Host(new TestProtocol())), true, false, new DisabledTransferPrompt() {
            @Override
            public TransferAction prompt(final TransferItem file) {
                fail();
                return null;
            }
        }, new DisabledListProgressListener()));
    }

    @Test
    public void testStatus() {
        final Path parent = new Path("t", EnumSet.of(Path.Type.file));
        final Transfer t = new DownloadTransfer(new Host(new TestProtocol()), parent, new NullLocal(System.getProperty("java.io.tmpdir")));
        assertFalse(t.isRunning());
        assertFalse(t.isReset());
        assertNull(t.getTimestamp());
    }

    @Test
    public void testRegexFilter() throws Exception {
        final Path parent = new Path("t", EnumSet.of(Path.Type.directory));
        final Transfer t = new DownloadTransfer(new Host(new TestProtocol()), parent, new NullLocal(System.getProperty("java.io.tmpdir")));
        final NullSession session = new NullSession(new Host(new TestProtocol())) {
            @Override
            public AttributedList<Path> list(final Path file, final ListProgressListener listener) {
                final AttributedList<Path> l = new AttributedList<>();
                l.add(new Path("/t/.DS_Store", EnumSet.of(Path.Type.file)));
                l.add(new Path("/t/t", EnumSet.of(Path.Type.file)));
                return l;
            }
        };
        final List<TransferItem> list = t.list(session, parent,
            new NullLocal(System.getProperty("java.io.tmpdir")), new DisabledListProgressListener());
        assertEquals(1, list.size());
        assertFalse(list.contains(new TransferItem(new Path("/t/.DS_Store", EnumSet.of(Path.Type.file)))));
        assertTrue(list.contains(new TransferItem(new Path("/t/t", EnumSet.of(Path.Type.file)), new Local(System.getProperty("java.io.tmpdir"), "t"))));
    }

    @Test
    public void testDownloadDuplicateNameFolderAndFile() throws Exception {
        final Path parent = new Path("t", EnumSet.of(Path.Type.directory));
        final Transfer t = new DownloadTransfer(new Host(new TestProtocol()), parent, new NullLocal(System.getProperty("java.io.tmpdir")));
        final NullSession session = new NullSession(new Host(new TestProtocol())) {
            @Override
            public AttributedList<Path> list(final Path file, final ListProgressListener listener) {
                final AttributedList<Path> l = new AttributedList<>();
                // File first in list
                l.add(new Path("/f", EnumSet.of(Path.Type.file)));
                l.add(new Path("/f", EnumSet.of(Path.Type.directory)));
                return l;
            }
        };
        final List<TransferItem> list = t.list(session, parent,
            new NullLocal(System.getProperty("java.io.tmpdir")), new DisabledListProgressListener());
        assertEquals(2, list.size());
        // Make sure folder is first in list
        assertEquals(new TransferItem(new Path("/f", EnumSet.of(Path.Type.directory)), new Local(System.getProperty("java.io.tmpdir"), "f")), list.get(0));
        assertTrue(list.contains(new TransferItem(new Path("/f", EnumSet.of(Path.Type.file)), new Local(System.getProperty("java.io.tmpdir"), "f"))));
    }

    @Test
    public void testPostPreservesDirectoryModificationDate() throws Exception {
        final java.nio.file.Path tmp = java.nio.file.Files.createTempDirectory("cyberduck-download");
        try {
            final Host host = new Host(new TestProtocol());
            final Path parent = new Path("/t", EnumSet.of(Path.Type.directory));
            final Path child = new Path("/t/a", EnumSet.of(Path.Type.directory));
            final Local parentLocal = new Local(tmp.toString(), "t");
            final Local childLocal = new Local(parentLocal.getAbsolute(), "a");
            final long parentModified = 1_000_000_000_000L;
            final long childModified = 1_100_000_000_000L;
            final Transfer transfer = new DownloadTransfer(host, parent, parentLocal);
            final NullSession session = new NullSession(host);
            final Map<TransferItem, TransferStatus> files = new LinkedHashMap<>();
            files.put(new TransferItem(parent, parentLocal), new TransferStatus().setModified(parentModified));
            files.put(new TransferItem(child, childLocal), new TransferStatus().setModified(childModified));
            final ProgressListener listener = new DisabledProgressListener();
            transfer.pre(session, null, files, transfer.filter(session, null, TransferAction.overwrite, listener),
                    new DisabledTransferErrorCallback(), listener, new DisabledConnectionCallback());
            // Adding files to a directory updates its modification date
            java.nio.file.Files.write(java.nio.file.Paths.get(childLocal.getAbsolute(), "f"), new byte[]{1});
            java.nio.file.Files.write(java.nio.file.Paths.get(parentLocal.getAbsolute(), "g"), new byte[]{1});
            assertNotEquals(childModified, childLocal.attributes().getModificationDate());
            assertNotEquals(parentModified, parentLocal.attributes().getModificationDate());
            transfer.post(session, null, files, new DisabledTransferErrorCallback(), listener, new DisabledConnectionCallback());
            assertEquals(childModified, childLocal.attributes().getModificationDate());
            assertEquals(parentModified, parentLocal.attributes().getModificationDate());
        }
        finally {
            org.apache.commons.io.FileUtils.deleteDirectory(tmp.toFile());
        }
    }
}
