package ch.cyberduck.core.onedrive;

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.DisabledPasswordCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.onedrive.features.GraphDeleteFeature;
import ch.cyberduck.core.onedrive.features.GraphDirectoryFeature;
import ch.cyberduck.core.onedrive.features.GraphFileIdProvider;
import ch.cyberduck.core.onedrive.features.GraphTouchFeature;
import ch.cyberduck.core.onedrive.features.GraphWriteFeature;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.apache.commons.lang3.StringUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class GraphFileIdProviderTest extends AbstractOneDriveTest {

    @Test
    public void testFileIdCollision() throws Exception {
        final Path home = new OneDriveHomeFinderService().find();
        final Path path2R = new Path(home, "/2R", EnumSet.of(Path.Type.directory));
        final Path path33 = new Path(home, "/33", EnumSet.of(Path.Type.directory));
        try {
            new GraphDeleteFeature(session, fileid).delete(Collections.singletonList(path2R), new DisabledPasswordCallback(), new Delete.DisabledCallback());
        }
        catch(NotfoundException e) {
            //
        }
        try {
            new GraphDeleteFeature(session, fileid).delete(Collections.singletonList(path33), new DisabledPasswordCallback(), new Delete.DisabledCallback());
        }
        catch(NotfoundException e) {
            //
        }
        final Directory directoryFeature = new GraphDirectoryFeature(session, fileid);
        final Path path2RWithId = directoryFeature.mkdir(new GraphWriteFeature(session, fileid), path2R, new TransferStatus());
        assertNotNull(path2RWithId.attributes().getFileId());
        final Path path33WithId = directoryFeature.mkdir(new GraphWriteFeature(session, fileid), path33, new TransferStatus());
        assertNotNull(path33WithId.attributes().getFileId());
        assertNotEquals(path2RWithId.attributes().getFileId(), path33WithId.attributes().getFileId());

        final GraphFileIdProvider idProvider = fileid;
        final String fileId = idProvider.getFileId(path33);

        assertEquals(fileId, path33WithId.attributes().getFileId());
        assertNotEquals(fileId, path2RWithId.attributes().getFileId());

        new GraphDeleteFeature(session, fileid).delete(Arrays.asList(path2RWithId, path33WithId), new DisabledPasswordCallback(), new Delete.DisabledCallback());
    }

    @Test
    public void getFileIdFile() throws Exception {
        final GraphFileIdProvider nodeid = new GraphFileIdProvider(session);
        final Path home = new OneDriveHomeFinderService().find();
        final String name = String.format("%s", new AlphanumericRandomStringService().random());
        final Path file = new GraphTouchFeature(session, nodeid).touch(new GraphWriteFeature(session, fileid), new Path(home, name, EnumSet.of(Path.Type.file)), new TransferStatus());
        nodeid.clear();
        final String nodeId = nodeid.getFileId(new Path(home, name, EnumSet.of(Path.Type.file)));
        assertNotNull(nodeId);
        assertEquals(nodeId, nodeid.getFileId(new Path(home.withAttributes(PathAttributes.EMPTY), name, EnumSet.of(Path.Type.file))));
        nodeid.clear();
        assertEquals(nodeId, nodeid.getFileId(new Path(home, StringUtils.upperCase(name), EnumSet.of(Path.Type.file))));
        nodeid.clear();
        assertEquals(nodeId, nodeid.getFileId(new Path(home, StringUtils.lowerCase(name), EnumSet.of(Path.Type.file))));
        try {
            assertNull(nodeid.getFileId(new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file))));
            fail();
        }
        catch(NotfoundException e) {
            // Expected
        }
        new GraphDeleteFeature(session, nodeid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Folder deleted and created again by another client. Listing must replace previously cached file id.
     */
    @Test
    public void testListUpdatesCachedFileId() throws Exception {
        final Path home = new OneDriveHomeFinderService().find();
        final String name = new AlphanumericRandomStringService().random();
        final Path folder = new GraphDirectoryFeature(session, fileid).mkdir(new GraphWriteFeature(session, fileid),
                new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String deletedFileId = folder.attributes().getFileId();
        assertEquals(deletedFileId, fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        // Other client with separate cache
        final GraphFileIdProvider other = new GraphFileIdProvider(session);
        new GraphDeleteFeature(session, other).delete(Collections.singletonList(new Path(folder)), LoginCallback.noop, new Delete.DisabledCallback());
        final Path replaced = new GraphDirectoryFeature(session, other).mkdir(new GraphWriteFeature(session, other),
                new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertNotEquals(deletedFileId, replaced.attributes().getFileId());
        // Stale cache until listing
        assertEquals(deletedFileId, fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        new GraphItemListService(session, fileid).list(home, new DisabledListProgressListener());
        assertEquals(replaced.attributes().getFileId(), fileid.getFileId(new Path(home, name, EnumSet.of(Path.Type.directory))));
        new GraphDeleteFeature(session, fileid).delete(Collections.singletonList(replaced), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
