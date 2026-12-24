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

import org.apache.commons.codec.digest.HmacAlgorithms;
import org.apache.commons.codec.digest.HmacUtils;

import javax.crypto.Mac;
import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * Nonce derived from index and content of the chunk with a random key. Encrypting a chunk again with the same file key
 * and cleartext results in the same ciphertext such as when computing a checksum prior upload or when repeating an
 * upload after a failure. When the content has changed in the meantime a different nonce is used, as a nonce must never
 * be reused for different content with AES-GCM.
 */
public final class ChunkIndexNonceGenerator implements NonceGenerator {

    private static final int KEY_LENGTH = 32;

    private final int len;
    private final Mac mac;

    public ChunkIndexNonceGenerator(final int len) {
        this.len = len;
        final byte[] key = new byte[KEY_LENGTH];
        FastSecureRandomProvider.get().provide().nextBytes(key);
        this.mac = HmacUtils.getInitializedMac(HmacAlgorithms.HMAC_SHA_256, key);
    }

    @Override
    public byte[] nonce(final long chunkIndex, final ByteBuffer cleartext) {
        mac.update(ByteBuffer.allocate(Long.BYTES).putLong(0, chunkIndex));
        mac.update(cleartext.duplicate());
        return Arrays.copyOf(mac.doFinal(), len);
    }
}
