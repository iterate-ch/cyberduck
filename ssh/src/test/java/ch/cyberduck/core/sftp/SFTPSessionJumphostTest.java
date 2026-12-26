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
import ch.cyberduck.core.proxy.DisabledProxyFinder;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;
import ch.cyberduck.test.TestcontainerTest;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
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
 * Connect to OpenSSH server only reachable through a jump host with password authentication disabled. The key is the
 * certificate signed by the CA trusted by both servers.
 */
@Category(TestcontainerTest.class)
public class SFTPSessionJumphostTest {

    private static final int SSH_PORT = 2222;

    /**
     * Hostname of target server in container network
     */
    private static final String SERVER = "server";

    private static final List<String> FILES = Arrays.asList("id_rsa", "id_rsa-cert.pub");

    private static Network network;
    /**
     * Jump host with password authentication disabled
     */
    private static GenericContainer<?> bastion;
    /**
     * Target server not exposed and only reachable from jump host
     */
    private static GenericContainer<?> server;

    @BeforeClass
    public static void start() {
        network = Network.newNetwork();
        server = SFTPTestServer.openssh()
                .withNetwork(network)
                .withNetworkAliases(SERVER);
        server.start();
        bastion = SFTPTestServer.openssh()
                .withEnv("PASSWORD_ACCESS", "false")
                .withCopyToContainer(Transferable.of("AllowTcpForwarding yes\n", 0644),
                        "/config/sshd/sshd_config.d/forwarding.conf")
                .withNetwork(network);
        bastion.start();
    }

    @AfterClass
    public static void stop() {
        if(null != bastion) {
            bastion.stop();
        }
        if(null != server) {
            server.stop();
        }
        if(null != network) {
            network.close();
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
     * Key configured for both jump host and server
     */
    @Test
    public void testLoginPublicKeyConfigured() throws Exception {
        final Host jumphost = new Host(new SFTPProtocol(), bastion.getHost(), bastion.getMappedPort(SSH_PORT),
                new Credentials(SFTPTestServer.USER).setIdentity(key));
        this.login(jumphost, new Credentials(SFTPTestServer.USER).setIdentity(key), new DisabledLoginCallback());
        assertTrue(session.getClient().isAuthenticated());
    }

    /**
     * No key configured for jump host. Key selected in login prompt for jump host with password authentication
     * disabled. The jump host only allows <code>publickey,keyboard-interactive</code> where keyboard-interactive fails
     * without sending a challenge, leaving no authentication method to prompt for a private key.
     */
    @Test
    public void testLoginPublicKeySelectedInPromptForJumphost() throws Exception {
        final Host jumphost = new Host(new SFTPProtocol(), bastion.getHost(), bastion.getMappedPort(SSH_PORT),
                new Credentials(SFTPTestServer.USER));
        final AtomicInteger prompts = new AtomicInteger();
        this.login(jumphost, new Credentials(SFTPTestServer.USER).setIdentity(key), new DisabledLoginCallback() {
            @Override
            public Credentials prompt(final Host bookmark, final String username, final String title, final String reason, final LoginOptions options) {
                prompts.incrementAndGet();
                return new Credentials(SFTPTestServer.USER).setIdentity(key);
            }
        });
        assertTrue(session.getClient().isAuthenticated());
        assertEquals(1, prompts.get());
    }

    private void login(final Host jumphost, final Credentials credentials, final DisabledLoginCallback prompt) throws Exception {
        final Host host = new Host(new SFTPProtocol(), SERVER, SSH_PORT, credentials);
        host.setJumphost(jumphost);
        session = new SFTPSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        session.open(new DisabledProxyFinder(), HostKeyCallback.noop, prompt, CancelCallback.noop);
        session.login(prompt, CancelCallback.noop);
    }
}
