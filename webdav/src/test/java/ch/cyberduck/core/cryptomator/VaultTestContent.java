package ch.cyberduck.core.cryptomator;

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
import ch.cyberduck.core.Path;
import ch.cyberduck.core.cryptomator.features.CryptoBulkFeature;
import ch.cyberduck.core.cryptomator.features.CryptoReadFeature;
import ch.cyberduck.core.cryptomator.features.CryptoWriteFeature;
import ch.cyberduck.core.dav.DAVReadFeature;
import ch.cyberduck.core.dav.DAVSession;
import ch.cyberduck.core.dav.DAVWriteFeature;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.shared.DisabledBulkFeature;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferItem;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.io.IOUtils;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

/**
 * Write and verify file content in vault
 */
final class VaultTestContent {

    private VaultTestContent() {
    }

    /**
     * Write cleartext content to file in vault
     */
    static void write(final DAVSession session, final AbstractVault vault, final Path file, final byte[] content) throws Exception {
        final TransferStatus status = new TransferStatus();
        new CryptoBulkFeature<>(session, new DisabledBulkFeature(), vault).pre(Transfer.Type.upload,
                Collections.singletonMap(new TransferItem(file), status), ConnectionCallback.noop);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(new ByteArrayInputStream(content),
                new CryptoWriteFeature<>(session, new DAVWriteFeature(session), vault).write(file, status.setLength(content.length), ConnectionCallback.noop));
    }

    /**
     * Assert file in vault decrypts to expected content and is stored encrypted on server
     */
    static void verify(final DAVSession session, final AbstractVault vault, final Path file, final byte[] content) throws Exception {
        // Decrypted content
        final byte[] decrypted = IOUtils.toByteArray(new CryptoReadFeature(session, new DAVReadFeature(session), vault).read(file,
                new TransferStatus().setLength(content.length), ConnectionCallback.noop));
        assertArrayEquals(content, decrypted);
        // Raw content stored on server
        final Path encrypted = vault.encrypt(session, file);
        final byte[] raw = IOUtils.toByteArray(new DAVReadFeature(session).read(encrypted, new TransferStatus(), ConnectionCallback.noop));
        assertEquals(vault.toCiphertextSize(0L, content.length), raw.length);
        assertFalse("Cleartext found in encrypted file", contains(raw, Arrays.copyOf(content, Math.min(32, content.length))));
    }

    private static boolean contains(final byte[] haystack, final byte[] needle) {
        outer:
        for(int i = 0; i <= haystack.length - needle.length; i++) {
            for(int j = 0; j < needle.length; j++) {
                if(haystack[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }
}
