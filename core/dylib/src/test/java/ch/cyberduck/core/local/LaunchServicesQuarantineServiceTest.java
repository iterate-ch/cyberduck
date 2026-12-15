package ch.cyberduck.core.local;

import ch.cyberduck.core.Local;
import ch.cyberduck.core.NullLocal;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.junit.Ignore;
import org.junit.Test;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

@Ignore
public class LaunchServicesQuarantineServiceTest {

    @Test
    public void testSetQuarantineEmptyUrl() throws Exception {
        final QuarantineService q = new LaunchServicesQuarantineService();
        q.setQuarantine(new NullLocal("/", "n"), null, null);
        q.setQuarantine(new NullLocal("/", "n"), StringUtils.EMPTY, StringUtils.EMPTY);
    }

    @Test
    public void testSetWhereEmptyUrl() throws Exception {
        final QuarantineService q = new LaunchServicesQuarantineService();
        q.setWhereFrom(new NullLocal("/", "n"), null);
        q.setWhereFrom(new NullLocal("/", "n"), StringUtils.EMPTY);
    }

    @Test
    public void testSetQuarantine() throws Exception {
        final QuarantineService q = new LaunchServicesQuarantineService();
        Callable<Local> c = new Callable<Local>() {
            @Override
            public Local call() throws Exception {
                final NullLocal l = new NullLocal(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
                LocalTouchFactory.get().touch(l);
                q.setQuarantine(l,
                        "http://cyberduck.ch", "http://cyberduck.ch");
                l.delete();
                return l;
            }
        };
        c.call();
    }

    @Test
    public void testSetWhereFrom() throws Exception {
        final QuarantineService q = new LaunchServicesQuarantineService();
        Callable<Local> c = new Callable<Local>() {
            @Override
            public Local call() throws Exception {
                final NullLocal l = new NullLocal(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
                LocalTouchFactory.get().touch(l);
                q.setWhereFrom(l,
                        "http://cyberduck.ch");
                l.delete();
                return l;
            }
        };
        c.call();
    }

    @Test
    public void testConcurrent() throws Exception {
        final QuarantineService q = new LaunchServicesQuarantineService();
        final Path directory = Files.createTempDirectory(UUID.randomUUID().toString());
        final List<Path> files = new ArrayList<>();
        for(int i = 0; i < 500; i++) {
            files.add(Files.createFile(directory.resolve(UUID.randomUUID().toString())));
        }
        final ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            final long start = System.nanoTime();
            final List<Future<?>> futures = new ArrayList<>();
            for(Path f : files) {
                futures.add(executor.submit(() -> {
                    final Local local = new Local(f.toString());
                    q.setQuarantine(local, "https://cyberduck.io", "https://cyberduck.io/" + f.getFileName());
                    q.setWhereFrom(local, "https://cyberduck.io/" + f.getFileName());
                    return null;
                }));
            }
            for(Future<?> future : futures) {
                future.get();
            }
            System.out.printf("Set quarantine and where from attributes for %d files in %dms%n", files.size(),
                    (System.nanoTime() - start) / 1_000_000);
            // Extended attributes are not listed by UserDefinedFileAttributeView on macOS
            final Process ls = new ProcessBuilder("/bin/ls", "-l@", directory.toString()).redirectErrorStream(true).start();
            final String output = IOUtils.toString(ls.getInputStream(), StandardCharsets.UTF_8);
            assertEquals(0, ls.waitFor());
            assertEquals(files.size(), StringUtils.countMatches(output, "com.apple.quarantine"));
            assertEquals(files.size(), StringUtils.countMatches(output, "com.apple.metadata:kMDItemWhereFroms"));
        }
        finally {
            executor.shutdownNow();
            for(Path f : files) {
                Files.deleteIfExists(f);
            }
            Files.deleteIfExists(directory);
        }
    }
}
