package ch.cyberduck.core.eue;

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

import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.OAuthTokens;
import ch.cyberduck.core.proxy.DisabledProxyFinder;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;

import org.apache.http.HttpStatus;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.util.EntityUtils;
import org.junit.Test;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpServer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EueTrafficHintTest {

    @Test(timeout = 60000L)
    public void testKeepResponseWhenInterrupted() throws Exception {
        final AtomicInteger requests = new AtomicInteger();
        final HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        final byte[] content = "completed".getBytes(StandardCharsets.UTF_8);
        final Thread client = Thread.currentThread();
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            exchange.getResponseHeaders().add("X-UI-TRAFFIC-HINT", "throttle");
            // Interrupt status is noticed when pausing because of traffic hint in response
            client.interrupt();
            exchange.sendResponseHeaders(HttpStatus.SC_CREATED, content.length);
            exchange.getResponseBody().write(content);
            exchange.close();
        });
        server.start();
        try {
            final Host host = new Host(new EueProtocol() {
                @Override
                public String getOAuthAuthorizationUrl() {
                    return "https://localhost/authorize";
                }

                @Override
                public String getOAuthTokenUrl() {
                    return "https://localhost/token";
                }

                @Override
                public String getOAuthClientId() {
                    return "client";
                }

                @Override
                public String getOAuthClientSecret() {
                    return "secret";
                }
            }, "localhost");
            host.getCredentials().setOauth(new OAuthTokens("token", null, Long.MAX_VALUE));
            final EueSession session = new EueSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
            try(final CloseableHttpClient http = session.connect(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop)) {
                try(final CloseableHttpResponse response = http.execute(new HttpPost(
                        String.format("http://%s:%d/", server.getAddress().getAddress().getHostAddress(), server.getAddress().getPort())))) {
                    assertEquals(HttpStatus.SC_CREATED, response.getStatusLine().getStatusCode());
                    assertEquals("completed", EntityUtils.toString(response.getEntity()));
                }
            }
            // Preserved to cancel subsequent pause. Clear to not affect other tests
            assertTrue(Thread.interrupted());
            assertEquals(1, requests.get());
        }
        finally {
            Thread.interrupted();
            server.stop(0);
        }
    }
}
