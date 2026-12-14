package ch.cyberduck.core.smb;

/*
 * Copyright (c) 2002-2023 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 */

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Upload;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.shared.DefaultHomeFinderService;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.TestcontainerTest;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.Assert.*;

@Category(TestcontainerTest.class)
public class SMBReadFeatureTest extends AbstractSMBTest {

    @Test
    public void testReleaseShareOnFailure() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final Path test = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        // Exceed read buffer size to require multiple read requests
        final byte[] content = RandomUtils.nextBytes(4 * 1024 * 1024);
        final TransferStatus status = new TransferStatus().setLength(content.length);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content),
                new SMBWriteFeature(session).write(test, status, ConnectionCallback.noop));
        final InputStream in = new SMBReadFeature(session).read(test, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        assertNotEquals(-1, in.read(new byte[1024]));
        // Disconnect share with open file handle to fail subsequent read requests
        final SMBSession.DiskShareWrapper share = session.openShare(test);
        share.get().close();
        session.releaseShare(share);
        final Exception failure = assertThrows(Exception.class, () -> IOUtils.toByteArray(in));
        assertShareAvailable(test);
        assertTrue(failure instanceof IOException);
        new SMBDeleteFeature(session).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test(expected = NotfoundException.class)
    public void testReadNotFound() throws Exception {
        final TransferStatus status = new TransferStatus();
        new SMBReadFeature(session).read(new Path(new DefaultHomeFinderService(session).find(),
                "nosuchname", EnumSet.of(Path.Type.file)), status, ConnectionCallback.noop);
    }

    @Test
    public void testReadRange() throws Exception {
        final TransferStatus status = new TransferStatus();
        final int length = 140000;
        final byte[] content = RandomUtils.nextBytes(length);
        status.setLength(content.length);
        final Path home = new DefaultHomeFinderService(session).find();
        final Path folder = new SMBDirectoryFeature(session).mkdir(
                new SMBWriteFeature(session), new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path test = new SMBTouchFeature(session).touch(
                new SMBWriteFeature(session), new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        final Write writer = new SMBWriteFeature(session);
        final OutputStream out = writer.write(test, status.setExists(true), ConnectionCallback.noop);
        assertNotNull(out);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        assertTrue(new SMBFindFeature(session).find(test));
        assertEquals(content.length, new SMBListService(session).list(test.getParent(), new DisabledListProgressListener()).get(test).attributes().getSize());
        {
            final ByteArrayOutputStream buffer = new ByteArrayOutputStream(40000);
            final TransferStatus read = new TransferStatus();
            read.setOffset(23); // offset within chunk
            read.setAppend(true);
            read.setLength(40000); // ensure to read at least two chunks
            final InputStream in = new SMBReadFeature(session).read(test, read, ConnectionCallback.noop);
            new StreamCopier(read, read).withLimit(40000L).transfer(in, buffer);
            final byte[] reference = new byte[40000];
            System.arraycopy(content, 23, reference, 0, reference.length);
            assertArrayEquals(reference, buffer.toByteArray());
        }
        {
            final ByteArrayOutputStream buffer = new ByteArrayOutputStream(40000);
            final TransferStatus read = new TransferStatus();
            read.setOffset(65536); // offset at the beginning of a new chunk
            read.setAppend(true);
            read.setLength(40000); // ensure to read at least two chunks
            final InputStream in = new SMBReadFeature(session).read(test, read, ConnectionCallback.noop);
            new StreamCopier(read, read).withLimit(40000L).transfer(in, buffer);
            final byte[] reference = new byte[40000];
            System.arraycopy(content, 65536, reference, 0, reference.length);
            assertArrayEquals(reference, buffer.toByteArray());
        }
        {
            final ByteArrayOutputStream buffer = new ByteArrayOutputStream(40000);
            final TransferStatus read = new TransferStatus();
            read.setOffset(65537); // offset at the beginning+1 of a new chunk
            read.setAppend(true);
            read.setLength(40000); // ensure to read at least two chunks
            final InputStream in = new SMBReadFeature(session).read(test, read, ConnectionCallback.noop);
            new StreamCopier(read, read).withLimit(40000L).transfer(in, buffer);
            final byte[] reference = new byte[40000];
            System.arraycopy(content, 65537, reference, 0, reference.length);
            assertArrayEquals(reference, buffer.toByteArray());
        }
        new SMBDeleteFeature(session).delete(Arrays.asList(test, folder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    /**
     * Read with offset beyond the length of the file, e.g. when the file was truncated on the server with the
     * previous size still cached
     */
    @Test
    public void testReadRangeBeyondLength() throws Exception {
        final byte[] content = RandomUtils.nextBytes(1024);
        final Path home = new DefaultHomeFinderService(session).find();
        final Path folder = new SMBDirectoryFeature(session).mkdir(
                new SMBWriteFeature(session), new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path test = new SMBTouchFeature(session).touch(
                new SMBWriteFeature(session), new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        {
            final TransferStatus status = new TransferStatus().setLength(content.length).setExists(true);
            final OutputStream out = new SMBWriteFeature(session).write(test, status, ConnectionCallback.noop);
            assertNotNull(out);
            new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        }
        {
            // Previous size of file still cached
            final TransferStatus status = new TransferStatus().setLength(1024L * 1024L - 2048L)
                    .setAppend(true).setOffset(2048L);
            final InputStream in = new SMBReadFeature(session).read(test, status, ConnectionCallback.noop);
            assertNotNull(in);
            // No failure but EOF for read with offset beyond length of file
            assertEquals(IOUtils.EOF, in.read(new byte[1024]));
            in.close();
        }
        new SMBDeleteFeature(session).delete(Arrays.asList(test, folder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testReadWriteConcurrency() throws Exception {
        final Path home = new DefaultHomeFinderService(session).find();
        final ExecutorService executor = Executors.newFixedThreadPool(50);
        final List<Future<Object>> results = new ArrayList<>();
        for(int i = 0; i < 100; i++) {
            final Future<Object> submitted = executor.submit(new Callable<Object>() {
                @Override
                public Object call() throws Exception {
                    final TransferStatus status = new TransferStatus();
                    final int length = 274;
                    final byte[] content = RandomUtils.nextBytes(length);
                    status.setLength(content.length);
                    final Path folder = new SMBDirectoryFeature(session).mkdir(
                            new SMBWriteFeature(session), new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
                    final Path test = new SMBTouchFeature(session).touch(
                            new SMBWriteFeature(session), new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
                    final Write writer = new SMBWriteFeature(session);
                    final OutputStream out = writer.write(test, status.setExists(true), ConnectionCallback.noop);
                    assertNotNull(out);
                    new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
                    final ByteArrayOutputStream buffer = new ByteArrayOutputStream(content.length);
                    final InputStream in = new SMBReadFeature(session).read(test, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
                    new StreamCopier(status, status).transfer(in, buffer);
                    assertArrayEquals(content, buffer.toByteArray());
                    return null;
                }
            });
            results.add(submitted);
        }
        for(Future<Object> result : results) {
            result.get();
        }
        executor.shutdown();
    }
}
