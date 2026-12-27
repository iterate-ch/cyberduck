package ch.cyberduck.core.cryptomator.features;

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
import ch.cyberduck.core.Host;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.cryptomator.AbstractCryptoTests;
import ch.cyberduck.core.cryptomator.AbstractVault;
import ch.cyberduck.core.cryptomator.CryptoAuthenticationException;
import ch.cyberduck.core.features.Read;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Ciphertext streams must be closed to release the connection when the file header cannot be decrypted.
 */
@RunWith(Parameterized.class)
public class CryptoReadFeatureHeaderTest extends AbstractCryptoTests {

    /**
     * Internal vault path to skip filename encryption
     */
    private static final Path FILE = new Path("/vault/f", EnumSet.of(Path.Type.file, Path.Type.vault));

    @Test
    public void testCloseOnInvalidHeader() throws Exception {
        this.assertClosedOnInvalidHeader(new TransferStatus().setLength(10L));
    }

    @Test
    public void testCloseOnInvalidHeaderAppend() throws Exception {
        this.assertClosedOnInvalidHeader(new TransferStatus().setAppend(true).setOffset(5L).setLength(5L));
    }

    private void assertClosedOnInvalidHeader(final TransferStatus status) throws Exception {
        final AbstractVault vault = this.unlockedVault();
        final byte[] ciphertext = RandomUtils.nextBytes((int) vault.toCiphertextSize(0L, 10L));
        final List<CloseTrackingInputStream> streams = new ArrayList<>();
        final Read proxy = new Read() {
            @Override
            public InputStream read(final Path file, final TransferStatus status, final ConnectionCallback callback) {
                final CloseTrackingInputStream in = new CloseTrackingInputStream(ciphertext);
                streams.add(in);
                return in;
            }

            @Override
            public boolean offset(final Path file) {
                return true;
            }
        };
        try {
            new CryptoReadFeature(new NullSession(new Host(new TestProtocol())), proxy, vault).read(FILE, status, null);
            fail();
        }
        catch(CryptoAuthenticationException e) {
            // Expected
        }
        assertEquals(1, streams.size());
        assertTrue(streams.get(0).closed);
        vault.close();
    }

    private static final class CloseTrackingInputStream extends ByteArrayInputStream {
        private boolean closed;

        CloseTrackingInputStream(final byte[] buf) {
            super(buf);
        }

        @Override
        public void close() {
            closed = true;
        }
    }
}
