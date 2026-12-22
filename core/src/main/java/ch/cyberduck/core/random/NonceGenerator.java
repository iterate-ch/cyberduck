package ch.cyberduck.core.random;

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

import java.nio.ByteBuffer;

public interface NonceGenerator {

    /**
     * @param chunkIndex Index of chunk in file
     * @param cleartext  Content of chunk. Position is left unchanged.
     * @return Nonce to encrypt chunk with given index and content
     */
    byte[] nonce(long chunkIndex, ByteBuffer cleartext);
}
