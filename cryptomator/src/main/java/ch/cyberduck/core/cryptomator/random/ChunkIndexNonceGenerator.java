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

import ch.cyberduck.core.random.NonceGenerator;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

/**
 * Same random nonce for every encryption of the chunk with the same index. Encrypting a chunk again with the same file
 * key and cleartext results in the same ciphertext such as when computing a checksum prior upload or when repeating an
 * upload after a failure.
 */
public final class ChunkIndexNonceGenerator implements NonceGenerator {

    private final int len;
    private final Map<Long, byte[]> nonces = new HashMap<>();
    private final SecureRandom random = FastSecureRandomProvider.get().provide();

    public ChunkIndexNonceGenerator(final int len) {
        this.len = len;
    }

    @Override
    public byte[] nonce(final long chunkIndex) {
        return nonces.computeIfAbsent(chunkIndex, index -> {
            final byte[] nonce = new byte[len];
            random.nextBytes(nonce);
            return nonce;
        });
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("ChunkIndexNonceGenerator{");
        sb.append("nonces=").append(nonces.size());
        sb.append('}');
        return sb.toString();
    }
}
