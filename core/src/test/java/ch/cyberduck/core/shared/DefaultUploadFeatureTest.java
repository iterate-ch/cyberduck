package ch.cyberduck.core.shared;

/*
 * Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DisabledConnectionCallback;
import ch.cyberduck.core.DisabledProgressListener;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.NullLocal;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.io.BandwidthThrottle;
import ch.cyberduck.core.io.DisabledStreamListener;
import ch.cyberduck.core.io.HashAlgorithm;
import ch.cyberduck.core.io.StatusOutputStream;
import ch.cyberduck.core.io.VoidStatusOutputStream;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.io.output.NullOutputStream;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumSet;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class DefaultUploadFeatureTest {

    private static final class CloseTrackingLocal extends NullLocal {
        private final AtomicBoolean closed = new AtomicBoolean();
        private final AtomicBoolean opened = new AtomicBoolean();

        public CloseTrackingLocal() {
            super("f");
        }

        @Override
        public InputStream getInputStream() {
            opened.set(true);
            return new FilterInputStream(new ByteArrayInputStream(new byte[100])) {
                @Override
                public void close() throws IOException {
                    closed.set(true);
                    super.close();
                }
            };
        }
    }

    private void upload(final Write<Void> write, final Local local, final TransferStatus status) throws BackgroundException {
        new DefaultUploadFeature<Void>().upload(write, new Path("/f", EnumSet.of(Path.Type.file)), local,
                new BandwidthThrottle(BandwidthThrottle.UNLIMITED), new DisabledProgressListener(), new DisabledStreamListener(),
                status, new DisabledConnectionCallback());
    }

    @Test
    public void testCloseInputStreamOnWriteFailure() throws Exception {
        final CloseTrackingLocal local = new CloseTrackingLocal();
        try {
            this.upload(new Write<Void>() {
                @Override
                public StatusOutputStream<Void> write(final Path file, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
                    throw new AccessDeniedException("Permission denied");
                }
            }, local, new TransferStatus().setLength(100L));
            fail();
        }
        catch(AccessDeniedException e) {
            // Expected
        }
        assertTrue(local.opened.get());
        assertTrue(local.closed.get());
    }

    @Test
    public void testCloseInputStreamWithDigestOnWriteFailure() throws Exception {
        final CloseTrackingLocal local = new CloseTrackingLocal();
        try {
            this.upload(new Write<Void>() {
                @Override
                public StatusOutputStream<Void> write(final Path file, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
                    throw new AccessDeniedException("Permission denied");
                }
            }, local, new TransferStatus().setVerify(HashAlgorithm.md5).setLength(100L));
            fail();
        }
        catch(AccessDeniedException e) {
            // Expected
        }
        assertTrue(local.opened.get());
        assertTrue(local.closed.get());
    }

    @Test
    public void testCloseInputStreamAfterTransfer() throws Exception {
        final CloseTrackingLocal local = new CloseTrackingLocal();
        assertFalse(local.closed.get());
        this.upload(new Write<Void>() {
            @Override
            public StatusOutputStream<Void> write(final Path file, final TransferStatus status, final ConnectionCallback callback) {
                return new VoidStatusOutputStream(NullOutputStream.INSTANCE);
            }
        }, local, new TransferStatus().setLength(100L));
        assertTrue(local.closed.get());
    }
}
