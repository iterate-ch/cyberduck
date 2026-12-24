package ch.cyberduck.core.cryptomator;

/*
 * Copyright (c) 2002-2017 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.cryptomator.random.ChunkIndexNonceGenerator;
import ch.cyberduck.core.cryptomator.random.RandomNonceGenerator;
import ch.cyberduck.core.random.NonceGenerator;

import org.apache.commons.io.IOUtils;
import org.apache.commons.io.output.ProxyOutputStream;
import org.apache.commons.lang3.RandomUtils;
import org.cryptomator.cryptolib.api.VaultFile;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.*;

@RunWith(value = Parameterized.class)
public class CryptoOutputStreamTest extends AbstractCryptoTests {

    @Test
    public void testSmallChunksToWrite() throws Exception {
        final AbstractVault vault = this.unlockedVault();
        final ByteArrayOutputStream cipherText = new ByteArrayOutputStream();
        final ByteBuffer header = vault.createHeader();
        final CryptoOutputStream stream = new CryptoOutputStream(
                new ProxyOutputStream(cipherText), vault, vault.openFile(header), new RandomNonceGenerator(vault.getNonceSize()), 0);

        final byte[] part1 = RandomUtils.nextBytes(1024);
        final byte[] part2 = RandomUtils.nextBytes(1024);
        stream.write(part1, 0, part1.length);
        stream.write(part2, 0, part2.length);
        stream.close();

        final byte[] read = new byte[part1.length + part2.length];
        final byte[] expected = ByteBuffer.allocate(part1.length + part2.length).put(part1).put(part2).array();
        final CryptoInputStream cryptoInputStream = new CryptoInputStream(new ByteArrayInputStream(cipherText.toByteArray()), vault, vault.openFile(header), 0);
        assertEquals(expected.length, cryptoInputStream.read(read));
        cryptoInputStream.close();

        assertArrayEquals(expected, read);
    }

    @Test
    public void testRepeatEncryptionAfterFailure() throws Exception {
        final AbstractVault vault = this.unlockedVault();
        final ByteBuffer header = vault.createHeader();
        final NonceGenerator nonces = new ChunkIndexNonceGenerator(vault.getNonceSize());
        final byte[] content = RandomUtils.nextBytes(3 * vault.getCleartextChunkSize() + 100);
        // Encrypt for checksum prior upload
        final ByteArrayOutputStream checksum = new ByteArrayOutputStream();
        try(CryptoOutputStream stream = new CryptoOutputStream(checksum, vault, vault.openFile(header), nonces, 0)) {
            stream.write(content);
        }
        // Upload failing after first chunks
        final CryptoOutputStream failed = new CryptoOutputStream(new ByteArrayOutputStream(), vault, vault.openFile(header), nonces, 0);
        failed.write(content, 0, vault.getCleartextChunkSize() + 100);
        // Repeat upload with same transfer status
        final ByteArrayOutputStream upload = new ByteArrayOutputStream();
        try(CryptoOutputStream stream = new CryptoOutputStream(upload, vault, vault.openFile(header), nonces, 0)) {
            stream.write(content);
        }
        // Same nonce for chunk with same index results in same ciphertext
        assertArrayEquals(checksum.toByteArray(), upload.toByteArray());
        final byte[] read = new byte[content.length];
        try(CryptoInputStream in = new CryptoInputStream(new ByteArrayInputStream(upload.toByteArray()), vault, vault.openFile(header), 0)) {
            assertEquals(content.length, IOUtils.read(in, read));
        }
        assertArrayEquals(content, read);
    }

    @Test
    public void testRepeatEncryptionWithChangedContent() throws Exception {
        final AbstractVault vault = this.unlockedVault();
        final ByteBuffer header = vault.createHeader();
        final NonceGenerator nonces = new ChunkIndexNonceGenerator(vault.getNonceSize());
        final byte[] content = RandomUtils.nextBytes(2 * vault.getCleartextChunkSize());
        final ByteArrayOutputStream failed = new ByteArrayOutputStream();
        try(CryptoOutputStream stream = new CryptoOutputStream(failed, vault, vault.openFile(header), nonces, 0)) {
            stream.write(content);
        }
        // File modified in first chunk prior repeating upload with same transfer status
        content[0]++;
        final ByteArrayOutputStream upload = new ByteArrayOutputStream();
        try(CryptoOutputStream stream = new CryptoOutputStream(upload, vault, vault.openFile(header), nonces, 0)) {
            stream.write(content);
        }
        // Nonce is stored at the beginning of each chunk and must not be reused for different content
        final int chunk = vault.getCiphertextChunkSize();
        assertFalse(Arrays.equals(Arrays.copyOf(failed.toByteArray(), vault.getNonceSize()), Arrays.copyOf(upload.toByteArray(), vault.getNonceSize())));
        // Unchanged content of second chunk
        assertArrayEquals(Arrays.copyOfRange(failed.toByteArray(), chunk, 2 * chunk), Arrays.copyOfRange(upload.toByteArray(), chunk, 2 * chunk));
    }

    @Test
    public void testCloseOnFailureWritingFinalChunk() throws Exception {
        final AbstractVault vault = this.unlockedVault();
        final AtomicBoolean closed = new AtomicBoolean();
        final OutputStream failing = new OutputStream() {
            @Override
            public void write(final int b) throws IOException {
                throw new IOException("Connection reset");
            }

            @Override
            public void write(final byte[] b, final int off, final int len) throws IOException {
                throw new IOException("Connection reset");
            }

            @Override
            public void close() {
                closed.set(true);
            }
        };
        final VaultFile file = vault.openFile(vault.createHeader());
        final CryptoOutputStream stream = new CryptoOutputStream(failing, vault, file, new RandomNonceGenerator(vault.getNonceSize()), 0);
        // Buffered until closed
        stream.write(RandomUtils.nextBytes(10));
        try {
            stream.close();
            fail();
        }
        catch(IOException e) {
            assertEquals("Connection reset", e.getMessage());
        }
        assertTrue(closed.get());
        assertTrue(file.isDestroyed());
    }

    @Test
    public void testWriteWithChunkSize() throws Exception {
        final AbstractVault vault = this.unlockedVault();
        final ByteArrayOutputStream cipherText = new ByteArrayOutputStream();
        final ByteBuffer header = vault.createHeader();
        final CryptoOutputStream stream = new CryptoOutputStream(
                new ProxyOutputStream(cipherText), vault, vault.openFile(header), new RandomNonceGenerator(vault.getNonceSize()), 0);

        final byte[] cleartext = RandomUtils.nextBytes(vault.getCleartextChunkSize());
        stream.write(cleartext, 0, cleartext.length);
        stream.close();

        final byte[] read = new byte[cleartext.length];
        final CryptoInputStream cryptoInputStream = new CryptoInputStream(new ByteArrayInputStream(cipherText.toByteArray()), vault, vault.openFile(header), 0);
        assertEquals(cleartext.length, cryptoInputStream.read(read));
        cryptoInputStream.close();

        assertArrayEquals(cleartext, read);
    }

    @Test
    public void testWriteLargeChunk() throws Exception {
        final AbstractVault vault = this.unlockedVault();
        final ByteArrayOutputStream cipherText = new ByteArrayOutputStream();
        final ByteBuffer header = vault.createHeader();
        final CryptoOutputStream stream = new CryptoOutputStream(
                new ProxyOutputStream(cipherText), vault, vault.openFile(header), new RandomNonceGenerator(vault.getNonceSize()), 0);

        final byte[] cleartext = RandomUtils.nextBytes(vault.getCleartextChunkSize() + 1);
        stream.write(cleartext, 0, cleartext.length);
        stream.close();

        final byte[] read = new byte[cleartext.length];
        final CryptoInputStream cryptoInputStream = new CryptoInputStream(new ByteArrayInputStream(cipherText.toByteArray()), vault, vault.openFile(header), 0);
        IOUtils.readFully(cryptoInputStream, read);
        cryptoInputStream.close();

        assertArrayEquals(cleartext, read);
    }
}
