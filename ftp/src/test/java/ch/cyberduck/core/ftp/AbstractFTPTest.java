package ch.cyberduck.core.ftp;

/*
 * Copyright (c) 2002-2018 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.DisabledLoginCallback;
import ch.cyberduck.core.DisabledPasswordStore;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.ListService;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.LoginConnectionService;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.ProtocolFactory;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.vault.VaultVersion;
import ch.cyberduck.test.TestcontainerTest;

import org.junit.After;
import org.junit.Before;
import org.junit.experimental.categories.Category;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.util.Arrays;
import java.util.EnumSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

@Category(TestcontainerTest.class)
@RunWith(Parameterized.class)
public abstract class AbstractFTPTest {

    static {
        // Servers advertising AUTH TLS prompt to switch to secure connection
        ProtocolFactory.get().register(new FTPTLSProtocol() {
            @Override
            public boolean isEnabled() {
                return true;
            }
        });
    }

    protected FTPSession session;

    /**
     * Run against every server implementation
     */
    @Parameterized.Parameters(name = "server = {0}")
    public static Object[][] configurations() {
        final Object[][] data = new Object[FTPTestServer.values().length][];
        for(int i = 0; i < data.length; i++) {
            data[i] = new Object[]{FTPTestServer.values()[i], null};
        }
        return data;
    }

    /**
     * Run against every server implementation with all vault versions
     */
    protected static Object[][] parameterMatrix() {
        final Object[][] data = new Object[FTPTestServer.values().length * 2][];
        int i = 0;
        for(FTPTestServer server : FTPTestServer.values()) {
            for(VaultVersion.Type type : new VaultVersion.Type[]{VaultVersion.Type.V8, VaultVersion.Type.UVF}) {
                data[i++] = new Object[]{server, type};
            }
        }
        return data;
    }

    @Parameterized.Parameter(0)
    public FTPTestServer server;

    @Parameterized.Parameter(1)
    public VaultVersion.Type vaultVersion;

    @After
    public void disconnect() {
        try {
            if(session != null) {
                session.close();
            }
        }
        catch(BackgroundException e) {
            // Ignore
        }
    }

    @Before
    public void setup() throws Exception {
        final Host host = new Host(new FTPProtocol(), server.host(), server.port(), new Credentials(FTPTestServer.USER, FTPTestServer.PASSWORD)) {
            @Override
            public String getProperty(final String key) {
                if(key.equals("ftp.datachannel.epsv")) {
                    return String.valueOf(true);
                }
                return super.getProperty(key);
            }
        };
        session = new FTPSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        final LoginConnectionService login = new LoginConnectionService(new DisabledLoginCallback() {
            @Override
            public Credentials prompt(final Host bookmark, final String title, final String reason, final LoginOptions options) {
                fail(reason);
                return null;
            }

            @Override
            public void warn(final Host bookmark, final String title, final String message, final String continueButton, final String disconnectButton, final String preference) {
                //
            }
        }, HostKeyCallback.noop, new TestPasswordStore(), ProgressListener.noop);
        login.check(session, CancelCallback.noop);
    }

    public static class TestPasswordStore extends DisabledPasswordStore {
        @Override
        public String getPassword(Scheme scheme, int port, String hostname, String user) {
            return "n";
        }
    }

    /**
     * Skip test if feature is not advertised by server in reply to FEAT
     */
    protected void assumeFeature(final String feature) {
        assumeTrue(String.format("No support for %s", feature), session.getClient().hasFeature(feature));
    }

    /**
     * Create directory and file with trailing whitespace in name and assert names are preserved in listings
     */
    protected void assertListTrailingWhitespace(final ListService service) throws BackgroundException {
        // Pure-FTPd strips trailing whitespace from command arguments
        assumeTrue("Trailing whitespace in arguments not supported", server != FTPTestServer.PUREFTPD);
        final Path home = new FTPWorkdirService(session).find();
        final Path directory = new FTPDirectoryFeature(session).mkdir(new FTPWriteFeature(session), new Path(home,
                String.format("%s ", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path file = new FTPTouchFeature(session).touch(new FTPWriteFeature(session), new Path(directory,
                String.format("%s  ", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file)), new TransferStatus());
        try {
            final AttributedList<Path> parent = service.list(home, new DisabledListProgressListener());
            assertTrue(parent.contains(directory));
            assertFalse(parent.contains(new Path(home, directory.getName().trim(), EnumSet.of(Path.Type.directory))));
            final AttributedList<Path> list = service.list(directory, new DisabledListProgressListener());
            assertEquals(1, list.size());
            assertTrue(list.contains(file));
            assertEquals(file.getName(), list.get(0).getName());
        }
        finally {
            new FTPDeleteFeature(session).delete(Arrays.asList(file, directory), LoginCallback.noop, new Delete.DisabledCallback());
        }
    }
}
