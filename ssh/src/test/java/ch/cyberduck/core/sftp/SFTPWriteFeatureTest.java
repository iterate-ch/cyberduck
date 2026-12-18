package ch.cyberduck.core.sftp;

import ch.cyberduck.core.AbstractPath;
import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.io.BandwidthThrottle;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.io.ThrottledOutputStream;
import ch.cyberduck.core.shared.DefaultAttributesFinderFeature;
import ch.cyberduck.core.shared.DefaultFindFeature;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.UUID;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class SFTPWriteFeatureTest extends AbstractSFTPTest {

    @Test
    public void testWriteThrottled() throws Exception {
        final TransferStatus status = new TransferStatus();
        final int length = 1048576;
        final byte[] content = RandomUtils.nextBytes(length);
        status.setLength(content.length);
        final Path test = new Path(new SFTPHomeDirectoryService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final OutputStream out = new ThrottledOutputStream(new SFTPWriteFeature(session).write(test, status, ConnectionCallback.noop),
                new BandwidthThrottle(102400f));
        assertNotNull(out);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        out.close();
        assertTrue(new SFTPFindFeature(session).find(test));
        assertEquals(content.length, new SFTPListService(session).list(test.getParent(), new DisabledListProgressListener()).get(test).attributes().getSize());
        {
            final ByteArrayOutputStream buffer = new ByteArrayOutputStream(content.length);
            try(final InputStream in = new SFTPReadFeature(session).read(test, new TransferStatus().setLength(content.length), ConnectionCallback.noop)) {
                new StreamCopier(status, status).transfer(in, buffer);
            }
            assertArrayEquals(content, buffer.toByteArray());
        }
        {
            final ByteArrayOutputStream buffer = new ByteArrayOutputStream(content.length - 1);
            try(final InputStream in = new SFTPReadFeature(session).read(test, new TransferStatus().setAppend(true).setOffset(1L), ConnectionCallback.noop)) {
                new StreamCopier(status, status).transfer(in, buffer);
            }
            final byte[] reference = new byte[content.length - 1];
            System.arraycopy(content, 1, reference, 0, content.length - 1);
            assertArrayEquals(reference, buffer.toByteArray());
        }
        new SFTPDeleteFeature(session).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());

    }

    @Test
    public void testWrite() throws Exception {
        final Path folder = new SFTPDirectoryFeature(session).mkdir(new SFTPWriteFeature(session), new Path(new SFTPHomeDirectoryService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final long folderModification = new SFTPAttributesFinderFeature(session).find(folder).getModificationDate();
        final Path test = new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        // Only seconds in modification date
        Thread.sleep(1000L);
        final TransferStatus status = new TransferStatus();
        final int length = 1048576;
        final byte[] content = RandomUtils.nextBytes(length);
        status.setLength(content.length);
        status.setExists(false);
        final OutputStream out = new SFTPWriteFeature(session).write(test, status, ConnectionCallback.noop);
        assertNotNull(out);
        out.write(content);
        out.close();
        assertNotEquals(folderModification, new SFTPAttributesFinderFeature(session).find(folder).getModificationDate());
        assertTrue(new SFTPFindFeature(session).find(test));
        assertEquals(content.length, new SFTPListService(session).list(test.getParent(), new DisabledListProgressListener()).get(test).attributes().getSize());
        {
            final ByteArrayOutputStream buffer = new ByteArrayOutputStream(content.length);
            try(final InputStream in = new SFTPReadFeature(session).read(test, new TransferStatus().setLength(content.length), ConnectionCallback.noop)) {
                new StreamCopier(status, status).transfer(in, buffer);
            }
            assertArrayEquals(content, buffer.toByteArray());
        }
        {
            final ByteArrayOutputStream buffer = new ByteArrayOutputStream(content.length - 1);
            try(final InputStream in = new SFTPReadFeature(session).read(test, new TransferStatus().setAppend(true).setOffset(1L), ConnectionCallback.noop)) {
                new StreamCopier(status, status).transfer(in, buffer);
            }
            final byte[] reference = new byte[content.length - 1];
            System.arraycopy(content, 1, reference, 0, content.length - 1);
            assertArrayEquals(reference, buffer.toByteArray());
        }
        new SFTPDeleteFeature(session).delete(Arrays.asList(test, folder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testWriteOverwriteExistingTruncates() throws Exception {
        // Overwrite (not append) of an existing file must truncate it, also with shorter content
        final SFTPWriteFeature feature = new SFTPWriteFeature(session);
        final Path test = new Path(new SFTPHomeDirectoryService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] initial = RandomUtils.nextBytes(65536);
        {
            final TransferStatus status = new TransferStatus().setExists(false).setLength(initial.length);
            final OutputStream out = feature.write(test, status, ConnectionCallback.noop);
            new StreamCopier(status, status).transfer(new ByteArrayInputStream(initial), out);
            out.close();
        }
        assertEquals(initial.length, new SFTPAttributesFinderFeature(session).find(test).getSize());
        final byte[] shorter = RandomUtils.nextBytes(1024);
        {
            final TransferStatus status = new TransferStatus().setExists(true).setLength(shorter.length);
            final OutputStream out = feature.write(test, status, ConnectionCallback.noop);
            new StreamCopier(status, status).transfer(new ByteArrayInputStream(shorter), out);
            out.close();
        }
        assertEquals(shorter.length, new SFTPAttributesFinderFeature(session).find(test).getSize());
        final ByteArrayOutputStream buffer = new ByteArrayOutputStream(shorter.length);
        try(InputStream in = new SFTPReadFeature(session).read(test, new TransferStatus().setLength(shorter.length), ConnectionCallback.noop)) {
            IOUtils.copy(in, buffer);
        }
        assertArrayEquals(shorter, buffer.toByteArray());
        new SFTPDeleteFeature(session).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testWriteSymlink() throws Exception {
        this.assumeSymlink();
        final Path workdir = new SFTPHomeDirectoryService(session).find();
        final Path target = new Path(workdir, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        new SFTPTouchFeature(session).touch(new SFTPWriteFeature(session), target, new TransferStatus());
        assertTrue(new SFTPFindFeature(session).find(target));
        final String name = new AlphanumericRandomStringService().random();
        final Path symlink = new Path(workdir, name, EnumSet.of(Path.Type.file, AbstractPath.Type.symboliclink));
        new SFTPSymlinkFeature(session).symlink(symlink, target.getName());
        assertTrue(new SFTPFindFeature(session).find(symlink));
        final TransferStatus status = new TransferStatus();
        final int length = 1048576;
        final byte[] content = RandomUtils.nextBytes(length);
        status.setLength(content.length);
        status.setExists(true);
        final OutputStream out = new SFTPWriteFeature(session).write(symlink, status, ConnectionCallback.noop);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        out.close();
        {
            final ByteArrayOutputStream buffer = new ByteArrayOutputStream(content.length);
            try(final InputStream in = new SFTPReadFeature(session).read(symlink, new TransferStatus().setLength(content.length), ConnectionCallback.noop)) {
                new StreamCopier(status, status).transfer(in, buffer);
            }
            assertArrayEquals(content, buffer.toByteArray());
        }
        {
            final byte[] buffer = new byte[0];
            try(final InputStream in = new SFTPReadFeature(session).read(target, new TransferStatus(), ConnectionCallback.noop)) {
                IOUtils.readFully(in, buffer);
            }
            assertArrayEquals(new byte[0], buffer);
        }
        final AttributedList<Path> list = new SFTPListService(session).list(workdir, new DisabledListProgressListener());
        assertTrue(list.contains(new Path(workdir, name, EnumSet.of(Path.Type.file))));
        assertFalse(list.contains(symlink));
        new SFTPDeleteFeature(session).delete(Arrays.asList(target, symlink), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test(expected = NotfoundException.class)
    public void testWriteNotFound() throws Exception {
        final Path test = new Path(new SFTPHomeDirectoryService(session).find().getAbsolute() + "/nosuchdirectory/" + UUID.randomUUID(), EnumSet.of(Path.Type.file));
        new SFTPWriteFeature(session).write(test, new TransferStatus(), ConnectionCallback.noop);
    }

    @Test
    public void testWriteContentRange() throws Exception {
        final SFTPWriteFeature feature = new SFTPWriteFeature(session);
        final Path test = new Path(new SFTPHomeDirectoryService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(64000);
        {
            final TransferStatus status = new TransferStatus();
            status.setLength(1024L);
            status.setOffset(0L);
            final OutputStream out = feature.write(test, status, ConnectionCallback.noop);
            // Write first 1024
            new StreamCopier(status, status).withOffset(status.getOffset()).withLimit(status.getLength()).transfer(new ByteArrayInputStream(content), out);
            out.flush();
            out.close();
        }
        assertTrue(new DefaultFindFeature(session).find(test));
        assertEquals(1024L, new DefaultAttributesFinderFeature(session).find(test).getSize());
        {
            // Remaining chunked transfer with offset
            final TransferStatus status = new TransferStatus().setExists(true);
            status.setLength(content.length - 1024L);
            status.setOffset(1024L);
            status.setAppend(true);
            final OutputStream out = feature.write(test, status, ConnectionCallback.noop);
            new StreamCopier(status, status).withOffset(status.getOffset()).withLimit(status.getLength()).transfer(new ByteArrayInputStream(content), out);
            out.flush();
            out.close();
        }
        final ByteArrayOutputStream out = new ByteArrayOutputStream(content.length);
        try(final InputStream in = new SFTPReadFeature(session).read(test, new TransferStatus().setLength(content.length), ConnectionCallback.noop)) {
            IOUtils.copy(in, out);
        }
        assertArrayEquals(content, out.toByteArray());
        new SFTPDeleteFeature(session).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testWriteRangeEndFirst() throws Exception {
        // SFTPGo since 2.8.0 rejects closing an upload with holes not covered by written data and deletes the file
        assumeTrue("No support for sparse uploads", server != SFTPTestServer.SFTPGO);
        final SFTPWriteFeature feature = new SFTPWriteFeature(session);
        final Path test = new Path(new SFTPHomeDirectoryService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(2048);
        {
            // Write end of file first
            final TransferStatus status = new TransferStatus();
            status.setLength(1024L);
            status.setOffset(1024L);
            status.setAppend(true);
            final OutputStream out = feature.write(test, status, ConnectionCallback.noop);
            new StreamCopier(status, status).withOffset(status.getOffset()).withLimit(status.getLength()).transfer(new ByteArrayInputStream(content), out);
            out.flush();
            out.close();
        }
        assertEquals(2048, new DefaultAttributesFinderFeature(session).find(test).getSize());
        {
            // Write beginning of file up to the last chunk
            final TransferStatus status = new TransferStatus().setExists(true);
            status.setExists(true);
            status.setOffset(0L);
            status.setLength(1024L);
            status.setAppend(true);
            final OutputStream out = feature.write(test, status, ConnectionCallback.noop);
            new StreamCopier(status, status).withOffset(status.getOffset()).withLimit(status.getLength()).transfer(new ByteArrayInputStream(content), out);
            out.flush();
            out.close();
        }
        assertEquals(2048, new DefaultAttributesFinderFeature(session).find(test).getSize());
        final ByteArrayOutputStream out = new ByteArrayOutputStream(content.length);
        try(final InputStream in = new SFTPReadFeature(session).read(test, new TransferStatus().setLength(content.length), ConnectionCallback.noop)) {
            IOUtils.copy(in, out);
        }
        assertArrayEquals(content, out.toByteArray());
        assertTrue(new DefaultFindFeature(session).find(test));
        assertEquals(content.length, new DefaultAttributesFinderFeature(session).find(test).getSize());
        new SFTPDeleteFeature(session).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }


    @Test
    public void testUnconfirmedReadsNumber() {
        final SFTPWriteFeature feature = new SFTPWriteFeature(session);
        assertEquals(33, feature.getMaxUnconfirmedWrites(new TransferStatus().setLength(TransferStatus.MEGA * 1L)));
        assertEquals(64, feature.getMaxUnconfirmedWrites(new TransferStatus().setLength((long) (TransferStatus.GIGA * 1.3))));
    }
}
