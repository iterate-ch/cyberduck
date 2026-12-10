package ch.cyberduck.core.ftp;

/*
 * Copyright (c) 2002-2013 David Kocher. All rights reserved.
 * http://cyberduck.ch/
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
 *
 * Bug fixes, suggestions and comments should be sent to feedback@cyberduck.ch
 */

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionRefusedException;
import ch.cyberduck.core.exception.ConnectionTimeoutException;
import ch.cyberduck.core.exception.InteroperabilityException;

import org.apache.commons.net.ftp.FTPReply;
import org.junit.Test;

import java.io.IOException;
import java.io.OutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class DataConnectionActionExecutorTest extends AbstractFTPTest {

    @Test
    public void testServerError() throws Exception {
        final DataConnectionAction<Void> action = new DataConnectionAction<Void>() {
            @Override
            public Void execute() throws BackgroundException {
                throw new FTPExceptionMappingService().map(new FTPException(500, "m"));
            }
        };
        final DataConnectionActionExecutor f = new DataConnectionActionExecutor(session);
        assertThrows(InteroperabilityException.class, () -> f.open(action));
    }

    @Test
    public void testFailureWithoutPendingReply() throws Exception {
        // Opening data connection in passive mode fails before command is sent
        final DataConnectionAction<Void> action = new DataConnectionAction<Void>() {
            @Override
            public Void execute() throws BackgroundException {
                throw new ConnectionRefusedException("m", new IOException());
            }
        };
        final DataConnectionActionExecutor f = new DataConnectionActionExecutor(session);
        assertThrows(ConnectionRefusedException.class, () -> f.open(action));
        // No reply must be consumed from control channel
        assertEquals(FTPReply.COMMAND_OK, session.getClient().sendCommand("NOOP"));
    }

    @Test
    public void testFailureWithPendingReply() throws Exception {
        final String name = new AlphanumericRandomStringService().random();
        final DataConnectionAction<Void> action = new DataConnectionAction<Void>() {
            @Override
            public Void execute() throws BackgroundException {
                try {
                    final OutputStream out = session.getClient().storeFileStream(name);
                    out.close();
                }
                catch(IOException e) {
                    throw new FTPExceptionMappingService().map(e);
                }
                // Final reply to STOR is pending
                throw new ConnectionTimeoutException("m", new IOException());
            }
        };
        final DataConnectionActionExecutor f = new DataConnectionActionExecutor(session);
        assertThrows(ConnectionTimeoutException.class, () -> f.open(action));
        // Pending reply to STOR is drained
        assertEquals(FTPReply.COMMAND_OK, session.getClient().sendCommand("NOOP"));
        assertTrue(session.getClient().deleteFile(name));
    }
}
