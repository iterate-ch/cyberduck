package ch.cyberduck.core.sftp;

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

import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DisabledLoginCallback;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.exception.LoginCanceledException;
import ch.cyberduck.core.proxy.DisabledProxyFinder;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;
import ch.cyberduck.test.TestcontainerTest;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.images.builder.Transferable;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Login to OpenSSH requiring both public key and password authentication with <code>AuthenticationMethods</code>. The
 * key is the certificate signed by the CA trusted by the test server.
 */
@Category(TestcontainerTest.class)
public class SFTPSessionMultipleAuthenticationMethodsTest {

    private static final int SSH_PORT = 2222;

    private static final List<String> FILES = Arrays.asList("id_rsa", "id_rsa-cert.pub");

    /**
     * Requires public key followed by password authentication
     */
    private static GenericContainer<?> publickeyPassword;
    /**
     * Requires password followed by public key authentication
     */
    private static GenericContainer<?> passwordPublickey;

    private static synchronized GenericContainer<?> publickeyPassword() {
        if(null == publickeyPassword) {
            publickeyPassword = start("publickey,password");
        }
        return publickeyPassword;
    }

    private static synchronized GenericContainer<?> passwordPublickey() {
        if(null == passwordPublickey) {
            passwordPublickey = start("password,publickey");
        }
        return passwordPublickey;
    }

    private static GenericContainer<?> start(final String methods) {
        final GenericContainer<?> container = SFTPTestServer.openssh()
                .withCopyToContainer(Transferable.of(String.format("AuthenticationMethods %s\n", methods), 0644),
                        "/config/sshd/sshd_config.d/authentication.conf");
        container.start();
        return container;
    }

    @AfterClass
    public static synchronized void stop() {
        if(null != publickeyPassword) {
            publickeyPassword.stop();
            publickeyPassword = null;
        }
        if(null != passwordPublickey) {
            passwordPublickey.stop();
            passwordPublickey = null;
        }
    }

    private Path directory;
    private Local key;
    private SFTPSession session;

    @Before
    public void copyKey() throws Exception {
        directory = Files.createTempDirectory("key");
        for(String name : FILES) {
            try(InputStream in = this.getClass().getResourceAsStream(String.format("/certificate/%s", name))) {
                Files.copy(in, directory.resolve(name));
            }
        }
        key = new Local(directory.toString(), "id_rsa");
    }

    @After
    public void close() throws Exception {
        try {
            if(null != session) {
                session.close();
            }
        }
        finally {
            for(String name : FILES) {
                Files.deleteIfExists(directory.resolve(name));
            }
            Files.deleteIfExists(directory);
        }
    }

    /**
     * Password and key in bookmark. Password authentication is skipped as not allowed before public key
     * authentication succeeded and must be attempted after partial success.
     */
    @Test
    public void testLoginPublicKeyAndPasswordInBookmark() throws Exception {
        final Credentials credentials = new Credentials(SFTPTestServer.USER, SFTPTestServer.PASSWORD);
        credentials.setIdentity(key);
        this.login(publickeyPassword(), credentials, new DisabledLoginCallback() {
            @Override
            public Credentials prompt(final Host bookmark, final String username, final String title, final String reason, final LoginOptions options) throws LoginCanceledException {
                throw new LoginCanceledException();
            }
        });
        assertTrue(session.getClient().isAuthenticated());
    }

    /**
     * Key in bookmark and password entered in prompt after public key authentication succeeded
     */
    @Test
    public void testLoginPublicKeyInBookmarkPasswordPrompt() throws Exception {
        final Credentials credentials = new Credentials(SFTPTestServer.USER);
        credentials.setIdentity(key);
        final AtomicInteger prompts = new AtomicInteger();
        this.login(publickeyPassword(), credentials, new DisabledLoginCallback() {
            @Override
            public Credentials prompt(final Host bookmark, final String username, final String title, final String reason, final LoginOptions options) {
                prompts.incrementAndGet();
                return new Credentials(SFTPTestServer.USER, SFTPTestServer.PASSWORD);
            }
        });
        assertTrue(session.getClient().isAuthenticated());
        assertEquals(1, prompts.get());
    }

    /**
     * No key in bookmark. Password and key entered in prompt for password authentication with the key used for
     * public key authentication after partial success.
     */
    @Test
    public void testLoginPasswordAndPublicKeyInPrompt() throws Exception {
        final AtomicInteger prompts = new AtomicInteger();
        this.login(passwordPublickey(), new Credentials(SFTPTestServer.USER), new DisabledLoginCallback() {
            @Override
            public Credentials prompt(final Host bookmark, final String username, final String title, final String reason, final LoginOptions options) {
                prompts.incrementAndGet();
                return new Credentials(SFTPTestServer.USER, SFTPTestServer.PASSWORD).setIdentity(key);
            }
        });
        assertTrue(session.getClient().isAuthenticated());
        assertEquals(1, prompts.get());
    }

    /**
     * Server allowing public key or password authentication. No password and no key in bookmark. Only key selected
     * in password prompt is attempted with public key authentication without prompting again.
     */
    @Test
    public void testLoginPublicKeySelectedInPasswordPrompt() throws Exception {
        final AtomicInteger prompts = new AtomicInteger();
        this.login(SFTPTestServer.OPENSSH.container(), new Credentials(SFTPTestServer.USER), new DisabledLoginCallback() {
            @Override
            public Credentials prompt(final Host bookmark, final String username, final String title, final String reason, final LoginOptions options) {
                prompts.incrementAndGet();
                return new Credentials(SFTPTestServer.USER).setIdentity(key);
            }
        });
        assertTrue(session.getClient().isAuthenticated());
        assertEquals(1, prompts.get());
    }

    private void login(final GenericContainer<?> container, final Credentials credentials, final DisabledLoginCallback prompt) throws Exception {
        final Host host = new Host(new SFTPProtocol(), container.getHost(), container.getMappedPort(SSH_PORT), credentials);
        session = new SFTPSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        session.open(new DisabledProxyFinder(), HostKeyCallback.noop, prompt, CancelCallback.noop);
        session.login(prompt, CancelCallback.noop);
    }
}
