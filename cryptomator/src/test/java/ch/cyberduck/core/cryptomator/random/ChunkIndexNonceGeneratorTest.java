package ch.cyberduck.core.cryptomator.random;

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

import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;

import java.nio.ByteBuffer;
import java.util.Arrays;

import static org.junit.Assert.*;

public class ChunkIndexNonceGeneratorTest {

    @Test
    public void testNonce() {
        final ChunkIndexNonceGenerator generator = new ChunkIndexNonceGenerator(12);
        final ByteBuffer cleartext = ByteBuffer.wrap(RandomUtils.nextBytes(100));
        final byte[] n0 = generator.nonce(0L, cleartext);
        assertEquals(12, n0.length);
        // Content must still be available for encryption
        assertEquals(100, cleartext.remaining());
        final byte[] n1 = generator.nonce(1L, cleartext);
        assertFalse(Arrays.equals(n0, n1));
        // Same nonce for same index and content regardless of order
        assertArrayEquals(n1, generator.nonce(1L, cleartext));
        assertArrayEquals(n0, generator.nonce(0L, cleartext));
        // Trailing empty chunk
        assertArrayEquals(generator.nonce(2L, ByteBuffer.allocate(0)), generator.nonce(2L, ByteBuffer.allocate(0)));
    }

    @Test
    public void testNonceContentChanged() {
        final ChunkIndexNonceGenerator generator = new ChunkIndexNonceGenerator(12);
        final byte[] content = RandomUtils.nextBytes(100);
        final byte[] nonce = generator.nonce(0L, ByteBuffer.wrap(content));
        content[99]++;
        assertFalse(Arrays.equals(nonce, generator.nonce(0L, ByteBuffer.wrap(content))));
    }

    @Test
    public void testNonceOtherFile() {
        final ByteBuffer cleartext = ByteBuffer.wrap(RandomUtils.nextBytes(100));
        assertFalse(Arrays.equals(new ChunkIndexNonceGenerator(12).nonce(0L, cleartext), new ChunkIndexNonceGenerator(12).nonce(0L, cleartext)));
    }
}
