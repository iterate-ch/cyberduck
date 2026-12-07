package ch.cyberduck.core.sds;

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
import ch.cyberduck.core.NullLocal;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.features.Bulk;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferItem;
import ch.cyberduck.core.transfer.TransferStatus;

import org.junit.Test;

import java.util.Collections;
import java.util.EnumSet;

import static org.junit.Assert.*;

public class SDSEncryptionBulkFeaturePrepareTest {

    private final SDSSession session = new SDSSession(new Host(new SDSProtocol()), new DisabledX509TrustManager(), new DefaultX509KeyManager());
    private final SDSEncryptionBulkFeature feature = new SDSEncryptionBulkFeature(session, new SDSNodeIdProvider(session));
    private final TransferItem file = new TransferItem(new Path("/room/d/f", EnumSet.of(Path.Type.file)), new NullLocal("/f"));

    @Test
    public void testIncremental() {
        assertTrue(feature.features(Transfer.Type.upload, Collections.emptyList()).contains(Bulk.Flags.incremental));
        assertTrue(feature.features(Transfer.Type.download, Collections.emptyList()).contains(Bulk.Flags.incremental));
    }

    @Test
    public void testPrepareInheritFileKeyFromParent() throws Exception {
        final TransferStatus parent = new TransferStatus().setFilekey(SDSTripleCryptEncryptorFeature.generateFileKey());
        final TransferStatus status = new TransferStatus();
        // No lookup of room encryption status
        feature.prepare(Transfer.Type.upload, file, status, parent, ConnectionCallback.noop);
        assertNotNull(status.getFilekey());
        assertNotSame(parent.getFilekey(), status.getFilekey());
    }

    @Test
    public void testPrepareUnencryptedParent() throws Exception {
        final TransferStatus status = new TransferStatus();
        feature.prepare(Transfer.Type.upload, file, status, new TransferStatus(), ConnectionCallback.noop);
        assertNull(status.getFilekey());
    }

    @Test
    public void testPrepareDownload() throws Exception {
        final TransferStatus parent = new TransferStatus().setFilekey(SDSTripleCryptEncryptorFeature.generateFileKey());
        final TransferStatus status = new TransferStatus();
        feature.prepare(Transfer.Type.download, file, status, parent, ConnectionCallback.noop);
        assertNull(status.getFilekey());
    }
}
