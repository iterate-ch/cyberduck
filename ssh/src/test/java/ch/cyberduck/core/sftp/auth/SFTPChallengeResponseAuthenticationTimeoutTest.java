package ch.cyberduck.core.sftp.auth;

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

import ch.cyberduck.core.ConnectionTimeout;
import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DisabledLoginCallback;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.exception.LoginFailureException;
import ch.cyberduck.core.proxy.DisabledProxyFinder;
import ch.cyberduck.core.sftp.SFTPProtocol;
import ch.cyberduck.core.sftp.SFTPSession;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;
import ch.cyberduck.test.IntegrationTest;

import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.auth.keyboard.InteractiveChallenge;
import org.apache.sshd.server.auth.keyboard.KeyboardInteractiveAuthenticator;
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider;
import org.apache.sshd.server.session.ServerSession;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@Category(IntegrationTest.class)
public class SFTPChallengeResponseAuthenticationTimeoutTest {

    private static final int TIMEOUT_SECONDS = 5;
    private static final String CODE = "123456";

    private SshServer sshServer;
    private SFTPSession session;

    /**
     * Embedded SSH server asking for a verification code with keyboard-interactive authentication
     */
    @Before
    public void start() throws Exception {
        sshServer = SshServer.setUpDefaultServer();
        sshServer.setPort(0);
        sshServer.setKeyPairProvider(new SimpleGeneratorHostKeyProvider());
        sshServer.setPasswordAuthenticator(null);
        sshServer.setKeyboardInteractiveAuthenticator(new KeyboardInteractiveAuthenticator() {
            @Override
            public InteractiveChallenge generateChallenge(final ServerSession session, final String username, final String lang, final String subMethods) {
                final InteractiveChallenge challenge = new InteractiveChallenge();
                challenge.addPrompt("Verification code: ", false);
                return challenge;
            }

            @Override
            public boolean authenticate(final ServerSession session, final String username, final List<String> responses) {
                return responses.size() == 1 && CODE.equals(responses.get(0));
            }
        });
        sshServer.start();
        final Host host = new Host(new SFTPProtocol(), "localhost", sshServer.getPort(), new Credentials("test"));
        host.setProperty(ConnectionTimeout.PREFERENCE_KEY, String.valueOf(TIMEOUT_SECONDS));
        session = new SFTPSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        session.open(new DisabledProxyFinder(), HostKeyCallback.noop, new DisabledLoginCallback(), CancelCallback.noop);
    }

    @After
    public void stop() throws Exception {
        try {
            session.close();
        }
        finally {
            sshServer.stop();
        }
    }

    /**
     * Time taken by user to answer prompt must not be limited by connection timeout
     */
    @Test
    public void testResponseAfterTimeout() throws Exception {
        assertTrue(new SFTPChallengeResponseAuthentication(session.getClient()).authenticate(session.getHost(), new DelayedLoginCallback(CODE), CancelCallback.noop));
        assertTrue(session.getClient().isAuthenticated());
    }

    @Test(expected = LoginFailureException.class)
    public void testInvalidResponseAfterTimeout() throws Exception {
        try {
            new SFTPChallengeResponseAuthentication(session.getClient()).authenticate(session.getHost(), new DelayedLoginCallback("0"), CancelCallback.noop);
        }
        finally {
            assertFalse(session.getClient().isAuthenticated());
        }
    }

    /**
     * Answer prompt only after connection timeout has elapsed
     */
    private static final class DelayedLoginCallback extends DisabledLoginCallback {
        private final String response;

        public DelayedLoginCallback(final String response) {
            this.response = response;
        }

        @Override
        public Credentials prompt(final Host bookmark, final String title, final String reason, final LoginOptions options) {
            try {
                Thread.sleep(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS + 2));
            }
            catch(InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return new Credentials().setPassword(response);
        }
    }
}
