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
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.DisabledLoginCallback;
import ch.cyberduck.core.DisabledPasswordStore;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.LoginConnectionService;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.http.HttpResponseOutputStream;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.shared.DefaultAttributesFinderFeature;
import ch.cyberduck.core.shared.DefaultHomeFinderService;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.TestcontainerTest;

import org.apache.commons.lang3.RandomUtils;
import org.junit.After;
import org.junit.AfterClass;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

/**
 * Upload to Apache httpd only accepting Digest authentication and checking the nonce count. Request body larger than the buffer limit sent
 * without Expect: 100-continue cannot be repeated after a challenge as when the interim response is sent by a proxy.
 */
@Category(TestcontainerTest.class)
public class DAVDigestWriteFeatureTest {

    private static final GenericContainer<?> container = new GenericContainer<>(new ImageFromDockerfile("cyberduck-httpd-digest-dav", false)
            .withFileFromClasspath("Dockerfile", "httpd-digest/Dockerfile")
            .withFileFromClasspath("digest.conf", "httpd-digest/digest.conf")
            .withFileFromClasspath("digest_users", "httpd-digest/digest_users"))
            .withExposedPorts(80)
            // Unauthenticated request is rejected with Digest challenge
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

    @After
    public void disconnect() throws Exception {
        if(session != null) {
            session.close();
        }
    }

    /**
     * Preemptive Basic authentication rejected with Digest challenge on login
     */
    @Test
    public void testWriteStreamedPreemptiveBasic() throws Exception {
        this.connect(true);
        this.write(6 * 1024 * 1024);
        // Subsequent upload
        this.write(6 * 1024 * 1024);
    }

    @Test
    public void testWriteStreamedNoPreemptiveBasic() throws Exception {
        this.connect(false);
        this.write(6 * 1024 * 1024);
    }

    /**
     * Requests without body repeated after repeated nonce count is rejected with stale=true
     */
    @Test
    public void testListRepeated() throws Exception {
        this.connect(true);
        final Path home = new DefaultHomeFinderService(session).find();
        for(int i = 0; i < 5; i++) {
            new DAVListService(session).list(home, new DisabledListProgressListener());
        }
    }

    /**
     * Buffered request body repeated after repeated nonce count is rejected with stale=true
     */
    @Test
    public void testWriteBufferedRepeated() throws Exception {
        this.connect(true);
        for(int i = 0; i < 3; i++) {
            this.write(512 * 1024);
        }
    }

    @Test
    public void testWriteStreamedConcurrent() throws Exception {
        this.connect(true);
        final ExecutorService executor = Executors.newFixedThreadPool(5);
        try {
            final List<Future<Void>> uploads = new ArrayList<>();
            for(int i = 0; i < 5; i++) {
                uploads.add(executor.submit(() -> {
                    this.write(6 * 1024 * 1024);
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

    private void connect(final boolean preemptive) throws Exception {
        final Host host = new Host(new DAVProtocol(), container.getHost(), container.getMappedPort(80),
                new Credentials("cyberduck", "cyberduck"));
        host.setProperty("webdav.basic.preemptive", String.valueOf(preemptive));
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

    private void write(final int length) throws Exception {
        final Path test = new Path(new DefaultHomeFinderService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(length);
        final TransferStatus status = new TransferStatus().setLength(content.length);
        // Body is sent before the final response
        final HttpResponseOutputStream<Void> out = new DAVWriteFeature(session,
                new DAVSession.HttpCapabilities(HostPreferencesFactory.get(session.getHost())).withExpectcontinue(false))
                .write(test, status, ConnectionCallback.noop);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        out.close();
        assertEquals(content.length, new DefaultAttributesFinderFeature(session).find(test).getSize());
        new DAVDeleteFeature(session).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
