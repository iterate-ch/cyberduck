package ch.cyberduck.core.local;

import ch.cyberduck.core.Local;

import org.junit.Test;

import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

public class WorkspaceRevealServiceTest {

    @Test
    public void testReveal() {
        // Revealing in Finder is dispatched asynchronously to the main thread and crashes the forked VM without a running
        // NSApplication event loop on macOS 27
        assumeTrue(null == System.getenv("CI"));
        assertTrue(new WorkspaceRevealService().reveal(new Local(System.getProperty("java.io.tmpdir"))));
    }
}
