package ch.cyberduck.core.dav;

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

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DisabledLoginCallback;
import ch.cyberduck.core.DisabledPasswordStore;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.LoginConnectionService;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.exception.LoginFailureException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.http.HttpResponseOutputStream;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.shared.DefaultAttributesFinderFeature;
import ch.cyberduck.core.shared.DefaultHomeFinderService;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.TestcontainerTest;

import org.apache.commons.lang3.RandomUtils;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.NTCredentials;
import org.apache.http.client.config.AuthSchemes;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;

import java.io.ByteArrayInputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.fail;

/**
 * Upload to Apache httpd with connection based NTLM authentication. Not part of the server matrix in
 * {@link AbstractDAVTest} as the other tests do not depend on the authentication scheme.
 */
@Category(TestcontainerTest.class)
public class DAVNTLMWriteFeatureTest {

    private static final GenericContainer<?> container = new GenericContainer<>(new ImageFromDockerfile("cyberduck-httpd-ntlm-dav", false)
            .withFileFromClasspath("Dockerfile", "httpd-ntlm/Dockerfile")
            .withFileFromClasspath("ntlm.conf", "httpd-ntlm/ntlm.conf")
            .withFileFromClasspath("ntlm_users", "httpd-ntlm/ntlm_users"))
            .withExposedPorts(80)
            // Unauthenticated request is rejected with NTLM challenge
            .waitingFor(Wait.forHttp("/").forPort(80).forStatusCode(401).withStartupTimeout(Duration.ofMinutes(5)));

    private DAVSession session;

    @BeforeClass
    public static void start() {
        container.start();
    }

    @AfterClass
    public static void stop() {
        container.stop();
    }

    @Before
    public void setup() throws Exception {
        final Host host = new Host(new DAVProtocol(), container.getHost(), container.getMappedPort(80),
                new Credentials("TEST\\cyberduck", "cyberduck"));
        // Preemptive Basic authentication header resets the NTLM context of the authenticated connection
        host.setProperty("webdav.basic.preemptive", String.valueOf(false));
        session = new DAVSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        final LoginConnectionService login = new LoginConnectionService(new DisabledLoginCallback() {
            @Override
            public Credentials prompt(final Host bookmark, final String title, final String reason, final LoginOptions options) {
                fail(reason);
                return null;
            }
        }, HostKeyCallback.noop, new DisabledPasswordStore(), ProgressListener.noop);
        login.check(session, CancelCallback.noop);
    }

    @After
    public void disconnect() throws Exception {
        session.close();
    }

    /**
     * Request body with Expect: 100-continue on connection authenticated with login
     */
    @Test
    public void testWriteExpectContinueAuthenticatedConnection() throws Exception {
        this.write(2 * 1024 * 1024);
    }

    /**
     * Buffered request body sent without Expect: 100-continue is repeated in the authentication handshake
     */
    @Test
    public void testWriteNewConnection() throws Exception {
        this.closeConnections();
        this.write(512 * 1024);
    }

    /**
     * Server closes the connection after the challenge as the request body was not sent while awaiting 100 Continue.
     * Authenticate the connection with a request without body prior to repeating the buffered request body.
     */
    @Test
    public void testWriteExpectContinueNewConnection() throws Exception {
        this.closeConnections();
        this.write(2 * 1024 * 1024);
    }

    /**
     * Request body larger than buffer limit cannot be repeated once sent
     */
    @Test
    public void testWriteExpectContinueNewConnectionStreamed() throws Exception {
        this.closeConnections();
        this.write(6 * 1024 * 1024);
    }

    /**
     * Concurrent uploads share the connection pool and may lease the connection authenticated for another upload
     */
    @Test
    public void testWriteExpectContinueNewConnectionConcurrent() throws Exception {
        this.closeConnections();
        final ExecutorService executor = Executors.newFixedThreadPool(10);
        try {
            final List<Future<Void>> uploads = new ArrayList<>();
            for(int i = 0; i < 10; i++) {
                uploads.add(executor.submit(() -> {
                    this.write(2 * 1024 * 1024);
                    return null;
                }));
            }
            for(Future<Void> upload : uploads) {
                upload.get();
            }
        }
        finally {
            executor.shutdownNow();
        }
    }

    /**
     * Request without body to authenticate the connection is rejected with 401 for the authenticated user not allowed
     * to read the folder. Upload on the authenticated connection is allowed.
     */
    @Test
    public void testWriteExpectContinueNewConnectionWriteOnlyFolder() throws Exception {
        this.closeConnections();
        this.write(new Path(new DefaultHomeFinderService(session).find(), "dropbox", EnumSet.of(Path.Type.directory)), 2 * 1024 * 1024);
    }

    /**
     * Repeated upload rejected after request to authenticate connection is rejected
     */
    @Test
    public void testWriteExpectContinueNewConnectionInvalidCredentials() throws Exception {
        session.getClient().setCredentials(new AuthScope(AuthScope.ANY_HOST, AuthScope.ANY_PORT, AuthScope.ANY_REALM, AuthSchemes.NTLM),
                new NTCredentials("cyberduck", "invalid", null, "TEST"));
        this.closeConnections();
        assertThrows(LoginFailureException.class, () -> this.write(2 * 1024 * 1024));
    }

    /**
     * Discard authenticated connections from login to force the upload on a new connection
     */
    @SuppressWarnings("deprecation")
    private void closeConnections() {
        session.getClient().getClient().getConnectionManager().closeIdleConnections(0L, TimeUnit.MILLISECONDS);
    }

    private void write(final int length) throws Exception {
        this.write(new DefaultHomeFinderService(session).find(), length);
    }

    private void write(final Path directory, final int length) throws Exception {
        final Path test = new Path(directory, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(length);
        final TransferStatus status = new TransferStatus().setLength(content.length);
        final HttpResponseOutputStream<Void> out = new DAVWriteFeature(session).write(test, status, ConnectionCallback.noop);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        out.close();
        assertEquals(content.length, new DefaultAttributesFinderFeature(session).find(test).getSize());
        new DAVDeleteFeature(session).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
