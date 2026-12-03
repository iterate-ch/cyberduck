package ch.cyberduck.core.sftp.openssh;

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

import ch.cyberduck.core.Factory;

import org.junit.Test;

import java.io.IOException;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assume.assumeFalse;

public class OpenSSHProxyCommandConnectorTest {

    @Test
    public void testConnectReadsProcessOutput() throws IOException {
        assumeFalse(Factory.Platform.getDefault().equals(Factory.Platform.Name.windows));
        final OpenSSHProxyCommandConnector connector = new OpenSSHProxyCommandConnector();
        try {
            connector.connect("printf 'SSH-2.0-test'");
            final byte[] buffer = new byte[12];
            int offset = 0;
            int read;
            while(offset < buffer.length && (read = connector.getInputStream().read(buffer, offset, buffer.length - offset)) != -1) {
                offset += read;
            }
            assertArrayEquals("SSH-2.0-test".getBytes(), buffer);
        }
        finally {
            connector.close();
        }
    }
}
