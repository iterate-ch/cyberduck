package ch.cyberduck.core.b2;

/*
 * Copyright (c) 2002-2016 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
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
 */

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.BytecountStreamListener;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionTimeoutException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.io.BandwidthThrottle;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.io.SHA1ChecksumCompute;
import ch.cyberduck.core.io.StreamCancelation;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.io.StreamProgress;
import ch.cyberduck.core.shared.DefaultFindFeature;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;
import ch.cyberduck.core.features.Upload;
import ch.cyberduck.core.io.HashAlgorithm;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Collections;
import java.util.EnumSet;
import java.util.concurrent.atomic.AtomicBoolean;

import synapticloop.b2.response.BaseB2Response;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class B2LargeUploadServiceTest extends AbstractB2Test {

    @Test
    public void testUpload() throws Exception {
        final Path bucket = new Path("test-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));

        final Path test = new Path(bucket, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final Local local = new Local(System.getProperty("java.io.tmpdir"), new AlphanumericRandomStringService().random());

        // Each segment, except the last, must be larger than 100MB.
        final int length = 5 * 1000 * 1000 + 1;
        final byte[] content = RandomUtils.nextBytes(length);

        final OutputStream out = local.getOutputStream(false);
        IOUtils.write(content, out);
        out.close();
        final TransferStatus status = new TransferStatus();
        status.setLength(content.length);
        final Checksum checksum = new SHA1ChecksumCompute().compute(new ByteArrayInputStream(content), new TransferStatus());
        status.setChecksum(checksum);

        final B2VersionIdProvider fileid = new B2VersionIdProvider(session);
        final B2LargeUploadService upload = new B2LargeUploadService(session, fileid, 5 * 1000L * 1000L, 5);

        upload.upload(new B2WriteFeature(session, fileid), test, local, new BandwidthThrottle(BandwidthThrottle.UNLIMITED), ProgressListener.noop, StreamListener.noop,
                status, ConnectionCallback.noop);
        final PathAttributes attr = new B2AttributesFinderFeature(session, fileid).find(test);
        assertNotEquals(Checksum.NONE, attr.getChecksum());
        assertEquals(checksum, attr.getChecksum());
        status.validate();
        assertTrue(status.isComplete());
        assertEquals(content.length, status.getResponse().getSize());

        assertTrue(new DefaultFindFeature(session).find(test));
        final InputStream in = new B2ReadFeature(session, fileid).read(test, new TransferStatus(), ConnectionCallback.noop);
        final ByteArrayOutputStream buffer = new ByteArrayOutputStream(content.length);
        new StreamCopier(status, status).transfer(in, buffer);
        in.close();
        buffer.close();
        assertArrayEquals(content, buffer.toByteArray());
        new B2DeleteFeature(session, fileid).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
        local.delete();
    }

    @Test
    public void testAppendNoPartCompleted() throws Exception {
        final Path bucket = new Path("test-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path test = new Path(bucket, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final String name = new AlphanumericRandomStringService().random();
        final Local local = new Local(System.getProperty("java.io.tmpdir"), name);
        final int length = 6 * 1000 * 1000;
        final byte[] content = RandomUtils.nextBytes(length);
        IOUtils.write(content, local.getOutputStream(false));
        final TransferStatus status = new TransferStatus();
        status.setLength(content.length);
        final AtomicBoolean interrupt = new AtomicBoolean();
        final BytecountStreamListener count = new BytecountStreamListener();
        final B2VersionIdProvider fileid = new B2VersionIdProvider(session);
        final B2LargeUploadService service = new B2LargeUploadService(session, fileid, 5 * 1000L * 1000L, 1) {
            @Override
            public BaseB2Response upload(final Write<BaseB2Response> write, final Path file, final Local local, final BandwidthThrottle throttle, final ProgressListener message, final StreamListener listener, final TransferStatus status, final StreamCancelation cancel, final StreamProgress progress, final ConnectionCallback callback) throws BackgroundException {
                if(!interrupt.get()) {
                    throw new ConnectionTimeoutException("Test");
                }
                return super.upload(write, file, local, throttle, message, listener, status, cancel, progress, callback);
            }
        };
        try {
            service.upload(new B2WriteFeature(session, fileid), test, new Local(System.getProperty("java.io.tmpdir"), name), new BandwidthThrottle(BandwidthThrottle.UNLIMITED), ProgressListener.noop, count, status, LoginCallback.noop);
        }
        catch(BackgroundException e) {
            // Expected
            interrupt.set(true);
        }
        assertTrue(interrupt.get());
        assertEquals(0L, count.getSent(), 0L);
        assertFalse(status.isComplete());
        assertEquals(TransferStatus.UNKNOWN_LENGTH, status.getResponse().getSize());
        final Write.Append resume = service.append(test, status);
        assertTrue(resume.append);
        assertEquals(0L, resume.offset, 0L);
        final TransferStatus append = new TransferStatus().setAppend(true).setLength(content.length);
        service.upload(new B2WriteFeature(session, fileid), test, local,
                new BandwidthThrottle(BandwidthThrottle.UNLIMITED), ProgressListener.noop, StreamListener.noop, append,
                LoginCallback.noop);
        assertEquals(content.length, append.getResponse().getSize());
        assertTrue(new B2FindFeature(session, fileid).find(test));
        assertEquals(content.length, new B2AttributesFinderFeature(session, fileid).find(test).getSize());
        assertTrue(append.isComplete());
        final byte[] buffer = new byte[content.length];
        final InputStream in = new B2ReadFeature(session, fileid).read(test, new TransferStatus(), ConnectionCallback.noop);
        IOUtils.readFully(in, buffer);
        in.close();
        assertArrayEquals(content, buffer);
        new B2DeleteFeature(session, fileid).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
        local.delete();
    }

    @Test
    public void testAppendSecondPart() throws Exception {
        final Path bucket = new Path("test-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path test = new Path(bucket, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final String name = new AlphanumericRandomStringService().random();
        final Local local = new Local(System.getProperty("java.io.tmpdir"), name);
        final int length = 6 * 1000 * 1000;
        final byte[] content = RandomUtils.nextBytes(length);
        IOUtils.write(content, local.getOutputStream(false));
        final TransferStatus status = new TransferStatus();
        status.setLength(content.length);
        final AtomicBoolean interrupt = new AtomicBoolean();
        final B2VersionIdProvider fileid = new B2VersionIdProvider(session);
        final B2LargeUploadService feature = new B2LargeUploadService(session, fileid, 5 * 1000L * 1000L, 1) {
            @Override
            public BaseB2Response upload(final Write<BaseB2Response> write, final Path file, final Local local, final BandwidthThrottle throttle, final ProgressListener message, final StreamListener listener, final TransferStatus status, final StreamCancelation cancel, final StreamProgress progress, final ConnectionCallback callback) throws BackgroundException {
                if(!interrupt.get()) {
                    if(status.getOffset() >= 5L * 1000L * 1000L) {
                        throw new ConnectionTimeoutException("Test");
                    }
                }
                return super.upload(write, file, local, throttle, message, listener, status, cancel, progress, callback);
            }
        };
        final BytecountStreamListener count = new BytecountStreamListener();
        try {
            feature.upload(new B2WriteFeature(session, fileid), test, new Local(System.getProperty("java.io.tmpdir"), name), new BandwidthThrottle(BandwidthThrottle.UNLIMITED), ProgressListener.noop, count, status, LoginCallback.noop);
        }
        catch(BackgroundException e) {
            // Expected
            interrupt.set(true);
        }
        assertTrue(interrupt.get());
        assertEquals(5 * 1000L * 1000L, count.getSent(), 0L);
        assertFalse(status.isComplete());
        assertEquals(TransferStatus.UNKNOWN_LENGTH, status.getResponse().getSize());
        final Write.Append appendStatus = feature.append(test, status);
        assertTrue(appendStatus.append);
        assertEquals(5 * 1000L * 1000L, appendStatus.offset, 0L);
        final Path upload = new Path(test).withType(EnumSet.of(Path.Type.file, Path.Type.upload));
        assertTrue(new B2FindFeature(session, fileid).find(upload));
        assertEquals(5 * 1000L * 1000L, new B2AttributesFinderFeature(session, fileid).find(upload).getSize(), 0L);
        final TransferStatus append = new TransferStatus().setAppend(true).setLength(content.length - 5 * 1000L * 1000L).setOffset(5 * 1000L * 1000L);
        feature.upload(new B2WriteFeature(session, fileid), test, local,
                new BandwidthThrottle(BandwidthThrottle.UNLIMITED), ProgressListener.noop, count, append,
                LoginCallback.noop);
        assertEquals(6 * 1000L * 1000L, count.getSent());
        assertTrue(append.isComplete());
        assertEquals(content.length, append.getResponse().getSize());
        assertTrue(new B2FindFeature(session, fileid).find(test));
        assertEquals(6 * 1000L * 1000L, new B2AttributesFinderFeature(session, fileid).find(test).getSize(), 0L);
        final byte[] buffer = new byte[content.length];
        final InputStream in = new B2ReadFeature(session, fileid).read(test, new TransferStatus(), ConnectionCallback.noop);
        IOUtils.readFully(in, buffer);
        in.close();
        assertArrayEquals(content, buffer);
        new B2DeleteFeature(session, fileid).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
        local.delete();
    }

    @Test
    public void testUploadChecksumResponse() throws Exception {
        final Path bucket = new Path("test-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path test = new Path(bucket, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final Local local = new Local(System.getProperty("java.io.tmpdir"), new AlphanumericRandomStringService().random());
        final byte[] content = RandomUtils.nextBytes(5 * 1000 * 1000 + 1);
        final OutputStream out = local.getOutputStream(false);
        IOUtils.write(content, out);
        out.close();
        final B2VersionIdProvider fileid = new B2VersionIdProvider(session);
        final B2LargeUploadService upload = new B2LargeUploadService(session, fileid, 5 * 1000L * 1000L, 5);
        final TransferStatus status = new TransferStatus().setLength(content.length);
        assertTrue(upload.features(test, status).contains(Upload.Flags.checksumOptional));
        assertTrue(upload.features(test, status).contains(Upload.Flags.checksumResponse));
        assertEquals(HashAlgorithm.sha1, upload.checksum(test, status).getAlgorithm());
        // Calculated prior to the transfer and stored with the file info when starting the large file
        final Checksum checksum = upload.checksum(test, status).compute(local.getInputStream(), new TransferStatus());
        status.setChecksum(checksum);
        upload.upload(new B2WriteFeature(session, fileid), test, local, new BandwidthThrottle(BandwidthThrottle.UNLIMITED), ProgressListener.noop, StreamListener.noop,
                status, ConnectionCallback.noop);
        // Checksum returned by the server
        assertEquals(checksum, status.getResponse().getChecksum());
        assertEquals(checksum, new B2AttributesFinderFeature(session, fileid).find(test).getChecksum());
        new B2DeleteFeature(session, fileid).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
        local.delete();
    }
}
