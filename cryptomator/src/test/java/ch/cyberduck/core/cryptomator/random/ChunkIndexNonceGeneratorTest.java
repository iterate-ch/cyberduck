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

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;

public class ChunkIndexNonceGeneratorTest {

    @Test
    public void testNonce() {
        final ChunkIndexNonceGenerator generator = new ChunkIndexNonceGenerator(12);
        final byte[] n0 = generator.nonce(0L);
        final byte[] n1 = generator.nonce(1L);
        assertFalse(Arrays.equals(n0, n1));
        // Same nonce for same index regardless of order
        assertArrayEquals(n1, generator.nonce(1L));
        assertArrayEquals(n0, generator.nonce(0L));
        // Index of chunk in segment
        assertArrayEquals(generator.nonce(320L), generator.nonce(320L));
        assertFalse(Arrays.equals(n0, generator.nonce(320L)));
    }
}
