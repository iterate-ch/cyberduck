package ch.cyberduck.core.pasteboard;

import ch.cyberduck.core.Host;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PathPasteboardFactory {

    /**
     * Files copied or cut in browser
     */
    private static final Map<Host, PathPasteboard> pasteboards
            = new HashMap<>();
    /**
     * Files of drag session in progress in browser
     */
    private static final Map<Host, PathPasteboard> dragging
            = new HashMap<>();

    private PathPasteboardFactory() {
        //
    }

    /**
     * Factory to create a pasteboard for a session
     *
     * @param bookmark Session instance
     * @return Pasteboard for a given session
     */
    public static PathPasteboard getPasteboard(final Host bookmark) {
        if(null == bookmark) {
            return null;
        }
        if(!pasteboards.containsKey(bookmark)) {
            pasteboards.put(bookmark, new PathPasteboard(bookmark));
        }
        return pasteboards.get(bookmark);
    }

    /**
     * @return All available pasteboards
     */
    public static List<PathPasteboard> allPasteboards() {
        return new ArrayList<>(pasteboards.values());
    }

    /**
     * Factory to create a pasteboard for files dragged in browser separate from files copied or cut to the pasteboard
     *
     * @param bookmark Session instance
     * @return Dragging pasteboard for a given session
     */
    public static PathPasteboard getDraggingPasteboard(final Host bookmark) {
        if(null == bookmark) {
            return null;
        }
        if(!dragging.containsKey(bookmark)) {
            dragging.put(bookmark, new PathPasteboard(bookmark));
        }
        return dragging.get(bookmark);
    }

    /**
     * @return All available dragging pasteboards
     */
    public static List<PathPasteboard> allDraggingPasteboards() {
        return new ArrayList<>(dragging.values());
    }

    /**
     * Delete this pasteboard
     */
    public static void delete(final Host bookmark) {
        if(pasteboards.containsKey(bookmark)) {
            pasteboards.get(bookmark).clear();
        }
        pasteboards.remove(bookmark);
        if(dragging.containsKey(bookmark)) {
            dragging.get(bookmark).clear();
        }
        dragging.remove(bookmark);
    }
}