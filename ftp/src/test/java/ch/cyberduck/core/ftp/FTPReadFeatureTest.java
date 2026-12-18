package ch.cyberduck.core.ftp;

/*
 * Copyright (c) 2013 David Kocher. All rights reserved.
 * http://cyberduck.ch/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * Bug fixes, suggestions and comments should be sent to:
 * feedback@cyberduck.ch
 */

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.shared.DefaultTouchFeature;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Collections;
import java.util.EnumSet;
import java.util.UUID;

import static org.junit.Assert.*;

public class FTPReadFeatureTest extends AbstractFTPTest {

    @Test(expected = NotfoundException.class)
    public void testReadNotFound() throws Exception {
        final TransferStatus status = new TransferStatus();
        new FTPReadFeature(session).read(new Path(new FTPWorkdirService(session).find(), "nosuchname", EnumSet.of(Path.Type.file)), status, ConnectionCallback.noop);
    }

    @Test
    public void testRead() throws Exception {
        final Path home = new FTPWorkdirService(session).find();
        final Path test = new Path(home, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        assertThrows(NotfoundException.class, () -> new FTPReadFeature(session).read(test, new TransferStatus(), ConnectionCallback.noop));
        new FTPTouchFeature(session).touch(new FTPWriteFeature(session), test, new TransferStatus());
        final int length = 39865;
        final byte[] content = RandomUtils.nextBytes(length);
        {
            final TransferStatus status = new TransferStatus().setLength(content.length);
            final OutputStream out = new FTPWriteFeature(session).write(test, status, ConnectionCallback.noop);
            assertNotNull(out);
            new StreamCopier(status, status).withLimit(new Long(content.length)).transfer(new ByteArrayInputStream(content), out);
            out.close();
        }
        {
            final TransferStatus status = new TransferStatus();
            status.setLength(content.length);
            final InputStream in = new FTPReadFeature(session).read(test, status, ConnectionCallback.noop);
            assertNotNull(in);
            final ByteArrayOutputStream buffer = new ByteArrayOutputStream(content.length);
            new StreamCopier(status, status).withLimit(new Long(content.length)).transfer(in, buffer);
            in.close();
            assertArrayEquals(content, buffer.toByteArray());
        }
        new FTPDeleteFeature(session).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testReadRange() throws Exception {
        final Path test = new Path(new FTPWorkdirService(session).find(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        new FTPTouchFeature(session).touch(new FTPWriteFeature(session), test, new TransferStatus());
        final byte[] content = RandomUtils.nextBytes(2048);
        final OutputStream out = new FTPWriteFeature(session).write(test, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        assertNotNull(out);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(new ByteArrayInputStream(content), out);
        out.close();
        final TransferStatus status = new TransferStatus();
        // Partial read with offset and not full content length
        final long limit = content.length - 100;
        status.setLength(limit);
        status.setAppend(true);
        final long offset = 2L;
        status.setOffset(offset);
        final InputStream in = new FTPReadFeature(session).read(test, status, ConnectionCallback.noop);
        assertNotNull(in);
        final ByteArrayOutputStream download = new ByteArrayOutputStream();
        new StreamCopier(status, status).withLimit(limit).transfer(in, download);
        final byte[] reference = new byte[(int) limit];
        System.arraycopy(content, (int) offset, reference, 0, (int) limit);
        assertArrayEquals(reference, download.toByteArray());
        new FTPDeleteFeature(session).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testAbortNoRead() throws Exception {
        final TransferStatus status = new TransferStatus();
        status.setLength(5L);
        final Path workdir = new FTPWorkdirService(session).find();
        final Path file = new Path(workdir, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        new DefaultTouchFeature<Void>(session).touch(new FTPWriteFeature(session), file, new TransferStatus());
        final InputStream in = new FTPReadFeature(session).read(file, status, ConnectionCallback.noop);
        assertNotNull(in);
        // Send ABOR because stream was not read completly
        in.close();
        // Make sure subsequent PWD command works
        assertEquals(workdir, new FTPWorkdirService(session).find());
        new FTPDeleteFeature(session).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testAbortPartialRead() throws Exception {
        final Path test = new Path(new FTPWorkdirService(session).find(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        new FTPTouchFeature(session).touch(new FTPWriteFeature(session), test, new TransferStatus());
        final OutputStream out = new FTPWriteFeature(session).write(test, new TransferStatus().setLength(20L), ConnectionCallback.noop);
        assertNotNull(out);
        final byte[] content = RandomUtils.nextBytes(2048);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(new ByteArrayInputStream(content), out);
        out.close();
        final TransferStatus status = new TransferStatus();
        status.setLength(20L);
        final Path workdir = new FTPWorkdirService(session).find();
        final InputStream in = new FTPReadFeature(session).read(test, status, ConnectionCallback.noop);
        assertNotNull(in);
        assertNotEquals(-1, in.read());
        // Send ABOR because stream was not read completly
        in.close();
        // Make sure subsequent PWD command works
        assertEquals(workdir, new FTPWorkdirService(session).find());
        new FTPDeleteFeature(session).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testDoubleCloseStream() throws Exception {
        final Path file = new Path(new FTPWorkdirService(session).find(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        new DefaultTouchFeature<Void>(session).touch(new FTPWriteFeature(session), file, new TransferStatus());
        final TransferStatus status = new TransferStatus();
        status.setLength(5L);
        final Path workdir = new FTPWorkdirService(session).find();
        final InputStream in = new FTPReadFeature(session).read(file, status, ConnectionCallback.noop);
        assertNotNull(in);
        // Read 226 reply
        in.close();
        // Read timeout
        in.close();
        new FTPDeleteFeature(session).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testReadRangeBeyondLength() throws Exception {
        final Path home = new FTPWorkdirService(session).find();
        final Path test = new Path(home, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        new FTPTouchFeature(session).touch(new FTPWriteFeature(session), test, new TransferStatus());
        final int length = 1024;
        final byte[] content = RandomUtils.nextBytes(length);
        {
            final TransferStatus status = new TransferStatus().setLength(content.length);
            final OutputStream out = new FTPWriteFeature(session).write(test, status, ConnectionCallback.noop);
            assertNotNull(out);
            new StreamCopier(status, status).withLimit((long) content.length).transfer(new ByteArrayInputStream(content), out);
            out.close();
        }
        {
            // Previous size of file still cached
            final TransferStatus status = new TransferStatus().setLength(1024L * 1024L - 2048L)
                    .setAppend(true).setOffset(2048L);
            final InputStream in = new FTPReadFeature(session).read(test, status, ConnectionCallback.noop);
            assertNotNull(in);
            // No failure but EOF for read with offset beyond length of file
            assertEquals(IOUtils.EOF, in.read(new byte[1024]));
            in.close();
        }
        new FTPDeleteFeature(session).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
