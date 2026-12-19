package ch.cyberduck.core.transfer;

import ch.cyberduck.core.Host;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.NullLocal;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.preferences.PreferencesFactory;

import org.junit.Test;

import java.nio.file.Files;
import java.util.ArrayList;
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
        final Transfer t = new DownloadTransfer(host, new Path("/t", EnumSet.of(Path.Type.file)), new Local(directory, "t"));
        assertEquals("b", t.withBookmark(new Local(directory)).getBookmark());
        assertNull(t.withBookmark(new Local("/e")).getBookmark());
    }

    @Test
    public void testParentWithBookmarkOfMissingHostDownloadFolder() {
        final Host host = new Host(new TestProtocol());
        host.setDownloadFolder(new Local("/d").setBookmark("b"));
        final Transfer t = new DownloadTransfer(host, new Path("/t", EnumSet.of(Path.Type.file)), new Local("/d", "t"));
        // Download folder of bookmark not found falls back to default download folder
        assertNull(t.withBookmark(new Local("/d")).getBookmark());
    }

    @Test
    public void testParentWithBookmarkOfDefaultDownloadFolder() {
        PreferencesFactory.get().setProperty("queue.download.folder", "/d");
        PreferencesFactory.get().setProperty("queue.download.folder.bookmark", "b");
        try {
            final Transfer t = new DownloadTransfer(new Host(new TestProtocol()), new Path("/t", EnumSet.of(Path.Type.file)), new Local("/d", "t"));
            assertEquals("b", t.withBookmark(new Local("/d")).getBookmark());
            assertNull(t.withBookmark(new Local("/e")).getBookmark());
            // Keep bookmark already set
            assertEquals("c", t.withBookmark(new Local("/d").setBookmark("c")).getBookmark());
        }
        finally {
            PreferencesFactory.get().deleteProperty("queue.download.folder");
            PreferencesFactory.get().deleteProperty("queue.download.folder.bookmark");
        }
    }
}
