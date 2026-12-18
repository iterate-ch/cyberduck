package ch.cyberduck.core.pasteboard;

import ch.cyberduck.core.Host;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.TestProtocol;

import org.junit.Test;

import java.util.EnumSet;

import static org.junit.Assert.*;

public class PathPasteboardFactoryTest {

    @Test
    public void testGetPasteboard() {
        final Host s = new Host(new TestProtocol(Scheme.ftp), "l");
        final PathPasteboard pasteboard = PathPasteboardFactory.getPasteboard(s);
        assertNotNull(pasteboard);
        assertEquals(pasteboard, PathPasteboardFactory.getPasteboard(s));
        assertSame(pasteboard, PathPasteboardFactory.getPasteboard(s));
    }

    @Test
    public void testGetDraggingPasteboard() {
        final Host s = new Host(new TestProtocol(Scheme.ftp), "d");
        final PathPasteboard pasteboard = PathPasteboardFactory.getPasteboard(s);
        final PathPasteboard dragging = PathPasteboardFactory.getDraggingPasteboard(s);
        assertNotNull(dragging);
        assertNotSame(pasteboard, dragging);
        assertSame(dragging, PathPasteboardFactory.getDraggingPasteboard(s));
        pasteboard.add(new Path("/copied", EnumSet.of(Path.Type.directory)));
        dragging.add(new Path("/dragged", EnumSet.of(Path.Type.file)));
        assertEquals(1, pasteboard.size());
        assertEquals(1, dragging.size());
        assertTrue(PathPasteboardFactory.allDraggingPasteboards().contains(dragging));
        PathPasteboardFactory.delete(s);
        assertTrue(dragging.isEmpty());
        assertFalse(PathPasteboardFactory.allDraggingPasteboards().contains(dragging));
    }
}
