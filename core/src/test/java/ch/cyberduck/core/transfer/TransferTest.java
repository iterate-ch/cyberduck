package ch.cyberduck.core.transfer;

import ch.cyberduck.core.DisabledConnectionCallback;
import ch.cyberduck.core.DisabledProgressListener;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.NullLocal;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.ui.browser.DownloadDirectoryFinder;

import org.junit.Test;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class TransferTest {

    @Test
    public void testSizeUnknown() {
        final Transfer t = new DownloadTransfer(new Host(new TestProtocol()), new Path("/t", EnumSet.of(Path.Type.file)), new NullLocal("l"));
        assertFalse(t.isComplete());
        assertEquals(0L, t.getSize().longValue());
        assertEquals(0L, t.getTransferred().longValue());
        t.addSize(0L);
        t.addTransferred(0L);
        assertTrue(t.isComplete());
        t.reset();
        assertFalse(t.isComplete());
        assertEquals(0L, t.getSize().longValue());
        assertEquals(0L, t.getTransferred().longValue());
    }

    /**
     * Files are prepared concurrently on a thread pool. Counters must not lose updates when
     * multiple threads add bytes right after the transfer has been reset.
     */
    @Test
    public void testConcurrentAddAfterReset() throws Exception {
        final Transfer t = new DownloadTransfer(new Host(new TestProtocol()), new Path("/t", EnumSet.of(Path.Type.file)), new NullLocal("l"));
        final int threads = Math.max(2, Runtime.getRuntime().availableProcessors());
        final int rounds = 100;
        final ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            for(int round = 0; round < rounds; round++) {
                t.reset();
                // Spin instead of parking to release all threads within the initialization window
                final AtomicInteger ready = new AtomicInteger();
                final AtomicBoolean go = new AtomicBoolean();
                final List<Future<Void>> futures = new ArrayList<>();
                for(int i = 0; i < threads; i++) {
                    futures.add(pool.submit(new Callable<Void>() {
                        @Override
                        public Void call() {
                            ready.incrementAndGet();
                            while(!go.get()) {
                                // Busy wait
                            }
                            t.addSize(1L);
                            t.addTransferred(1L);
                            return null;
                        }
                    }));
                }
                while(ready.get() < threads) {
                    // Wait for all threads to spin
                }
                go.set(true);
                for(Future<Void> f : futures) {
                    f.get();
                }
                assertEquals(String.format("Lost update in round %d", round), threads, t.getSize().longValue());
                assertEquals(String.format("Lost update in round %d", round), threads, t.getTransferred().longValue());
                assertTrue(t.isComplete());
            }
        }
        finally {
            pool.shutdownNow();
        }
    }

    @Test
    public void testNotCompleteWhileListing() {
        final Transfer t = new DownloadTransfer(new Host(new TestProtocol()), new Path("/t", EnumSet.of(Path.Type.directory)), new NullLocal("l"));
        t.reset();
        t.addSize(10L);
        t.addTransferred(10L);
        assertTrue(t.isComplete());
        t.setListing(true);
        assertFalse(t.isComplete());
        t.setListing(false);
        assertTrue(t.isComplete());
        t.setListing(true);
        t.reset();
        assertFalse(t.isListing());
    }

    @Test
    public void testParentWithBookmarkOfHostDownloadFolder() throws Exception {
        final String directory = Files.createTempDirectory(null).toString();
        final Host host = new Host(new TestProtocol());
        host.setDownloadFolder(new Local(directory).setBookmark("b"));
        final Local folder = new DownloadDirectoryFinder().find(host);
        assertEquals("b", Transfer.withBookmark(new Local(directory), folder).getBookmark());
        assertNull(Transfer.withBookmark(new Local("/e"), folder).getBookmark());
    }

    @Test
    public void testParentWithBookmarkOfMissingHostDownloadFolder() {
        final Host host = new Host(new TestProtocol());
        host.setDownloadFolder(new Local("/d").setBookmark("b"));
        // Download folder of bookmark not found falls back to default download folder
        assertNull(Transfer.withBookmark(new Local("/d"), new DownloadDirectoryFinder().find(host)).getBookmark());
    }

    @Test
    public void testParentWithBookmarkOfDefaultDownloadFolder() {
        PreferencesFactory.get().setProperty("queue.download.folder", "/d");
        PreferencesFactory.get().setProperty("queue.download.folder.bookmark", "b");
        try {
            final Local folder = new DownloadDirectoryFinder().find(new Host(new TestProtocol()));
            assertEquals("b", Transfer.withBookmark(new Local("/d"), folder).getBookmark());
            assertNull(Transfer.withBookmark(new Local("/e"), folder).getBookmark());
            // Keep bookmark already set
            assertEquals("c", Transfer.withBookmark(new Local("/d").setBookmark("c"), folder).getBookmark());
        }
        finally {
            PreferencesFactory.get().deleteProperty("queue.download.folder");
            PreferencesFactory.get().deleteProperty("queue.download.folder.bookmark");
        }
    }

    @Test
    public void testParentInDownloadFolder() {
        final Local folder = new Local("/d").setBookmark("b");
        // Access is granted to descendants. Lock must be obtained for folder the bookmark was created for
        assertSame(folder, Transfer.withBookmark(new Local("/d/s"), folder));
        assertSame(folder, Transfer.withBookmark(new Local("/d/s/t"), folder));
        final Local sibling = new Local("/dd/s");
        assertSame(sibling, Transfer.withBookmark(sibling, folder));
        final Local parent = new Local("/");
        assertSame(parent, Transfer.withBookmark(parent, folder));
        // No bookmark saved
        final Local child = new Local("/d/s");
        assertSame(child, Transfer.withBookmark(child, new Local("/d")));
    }

    @Test
    public void testLockSharedParentOnce() throws Exception {
        final AtomicInteger locked = new AtomicInteger();
        final AtomicInteger released = new AtomicInteger();
        final List<TransferItem> roots = new ArrayList<>();
        for(String name : Arrays.asList("a", "b", "c")) {
            roots.add(new TransferItem(new Path("/" + name, EnumSet.of(Path.Type.file)), new NullLocal("/d", name) {
                @Override
                public Local getParent() {
                    return new NullLocal("/d") {
                        @Override
                        public Object lock(final boolean interactive) {
                            return locked.incrementAndGet();
                        }

                        @Override
                        public void release(final Object lock) {
                            released.incrementAndGet();
                        }
                    };
                }
            }));
        }
        final Host host = new Host(new TestProtocol());
        final Transfer t = new DownloadTransfer(host, roots);
        final NullSession session = new NullSession(host);
        t.pre(session, null, Collections.emptyMap(), null, new DisabledTransferErrorCallback(), new DisabledProgressListener(), new DisabledConnectionCallback());
        assertEquals(1, locked.get());
        t.post(session, null, Collections.emptyMap(), new DisabledTransferErrorCallback(), new DisabledProgressListener(), new DisabledConnectionCallback());
        assertEquals(1, released.get());
    }
}
