package ch.cyberduck.core.storegate;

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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.http.HttpResponseOutputStream;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.storegate.io.swagger.client.model.File;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.RandomUtils;
import org.apache.http.HttpStatus;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import static org.junit.Assert.*;

/**
 * Failures uploading parts with a local server
 */
public class StoregateMultipartWriteFeatureRetryTest {

    private static final int PART_SIZE = 1024;

    /**
     * Method and range of requests for upload received by the server including failed attempts
     */
    private final List<String> requests = Collections.synchronizedList(new ArrayList<>());
    /**
     * Number of requests with range to fail
     */
    private final AtomicInteger failures = new AtomicInteger();
    private volatile String failureRange;
    /**
     * Error status to reply or zero to close the connection with no response
     */
    private volatile int failureStatus;

    private HttpServer server;
    private CloseableHttpClient http;
    private StoregateSession session;
    private StoregateIdProvider fileid;
    private Path file;

    @Before
    public void setup() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        final String hostname = server.getAddress().getAddress().getHostAddress();
        final String url = String.format("http://%s:%d", hostname, server.getAddress().getPort());
        server.createContext("/v4.2/upload/resumable", exchange -> {
            IOUtils.toByteArray(exchange.getRequestBody());
            exchange.getResponseHeaders().add("Location", String.format("%s/location", url));
            this.respond(exchange, HttpStatus.SC_OK, "{}");
        });
        server.createContext("/location", exchange -> {
            IOUtils.toByteArray(exchange.getRequestBody());
            final String range = exchange.getRequestHeaders().getFirst("Content-Range");
            requests.add(null == range ? exchange.getRequestMethod() : range);
            if(null != range && range.equals(failureRange) && failures.getAndDecrement() > 0) {
                if(0 == failureStatus) {
                    // Close connection with no response
                    exchange.close();
                    return;
                }
                this.respond(exchange, failureStatus, "{}");
                return;
            }
            if("bytes */0".equals(range)) {
                // Upload complete
                this.respond(exchange, HttpStatus.SC_OK, "{\"id\":\"2\",\"name\":\"f\",\"size\":2048,\"flags\":0,\"permission\":0,"
                        + "\"created\":\"2026-12-24T00:00:00Z\",\"modified\":\"2026-12-24T00:00:00Z\"}");
                return;
            }
            exchange.sendResponseHeaders(HttpStatus.SC_NO_CONTENT, -1);
            exchange.close();
        });
        server.start();
        // No retry in client to handle failure in feature
        http = HttpClients.custom().disableAutomaticRetries().build();
        final StoregateApiClient api = new StoregateApiClient(http);
        api.setBasePath(url);
        // Local server must be reachable for failed part to be uploaded again
        final Host host = new Host(new StoregateProtocol() {
            @Override
            public Scheme getScheme() {
                return Scheme.http;
            }
        }, hostname, server.getAddress().getPort());
        host.setProperty("connection.retry", "1");
        host.setProperty("connection.retry.delay", "0");
        host.setProperty("storegate.upload.multipart.chunksize", String.valueOf(PART_SIZE));
        session = new StoregateSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager()) {
            @Override
            public StoregateApiClient getClient() {
                return api;
            }
        };
        fileid = new StoregateIdProvider(session);
        file = new Path("/d/f", EnumSet.of(Path.Type.file));
        fileid.cache(file.getParent(), "1");
    }

    @After
    public void shutdown() throws Exception {
        http.close();
        server.stop(0);
    }

    private void respond(final HttpExchange exchange, final int status, final String body) throws IOException {
        final byte[] content = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, content.length);
        exchange.getResponseBody().write(content);
        exchange.close();
    }

    private HttpResponseOutputStream<File> open() throws Exception {
        return new StoregateMultipartWriteFeature(session, fileid).write(file,
                new TransferStatus().setLength(TransferStatus.UNKNOWN_LENGTH), ConnectionCallback.noop);
    }

    private void write() throws Exception {
        final HttpResponseOutputStream<File> out = this.open();
        out.write(RandomUtils.nextBytes(2 * PART_SIZE));
        out.close();
        assertEquals("2", out.getStatus().getId());
    }

    private void writeFailure() throws Exception {
        final HttpResponseOutputStream<File> out = this.open();
        assertThrows(IOException.class, () -> {
            out.write(RandomUtils.nextBytes(2 * PART_SIZE));
            out.flush();
        });
        out.close();
    }

    @Test
    public void testWrite() throws Exception {
        this.write();
        assertEquals(Arrays.asList("bytes 0-1023/*", "bytes 1024-2047/*", "bytes */0"), requests);
    }

    @Test
    public void testRetryPart() throws Exception {
        failureRange = "bytes 1024-2047/*";
        failures.set(1);
        this.write();
        assertEquals(Arrays.asList("bytes 0-1023/*", "bytes 1024-2047/*", "bytes 1024-2047/*", "bytes */0"), requests);
    }

    /**
     * Must not cancel upload prior uploading part again
     */
    @Test
    public void testRetryErrorStatusPart() throws Exception {
        failureRange = "bytes 1024-2047/*";
        failureStatus = 429;
        failures.set(1);
        this.write();
        assertEquals(Arrays.asList("bytes 0-1023/*", "bytes 1024-2047/*", "bytes 1024-2047/*", "bytes */0"), requests);
    }

    /**
     * Must not complete the upload with missing content
     */
    @Test
    public void testCloseAfterFailurePart() throws Exception {
        failureRange = "bytes 1024-2047/*";
        failures.set(Integer.MAX_VALUE);
        this.writeFailure();
        assertEquals(Arrays.asList("bytes 0-1023/*", "bytes 1024-2047/*", "bytes 1024-2047/*", "DELETE"), requests);
    }

    @Test
    public void testCloseAfterFailureFirstPart() throws Exception {
        failureRange = "bytes 0-1023/*";
        failures.set(Integer.MAX_VALUE);
        this.writeFailure();
        assertEquals(Arrays.asList("bytes 0-1023/*", "bytes 0-1023/*", "DELETE"), requests);
    }

    /**
     * No retry for error reply from server
     */
    @Test
    public void testCloseAfterErrorStatusPart() throws Exception {
        failureRange = "bytes 1024-2047/*";
        failureStatus = 403;
        failures.set(Integer.MAX_VALUE);
        this.writeFailure();
        assertEquals(Arrays.asList("bytes 0-1023/*", "bytes 1024-2047/*", "DELETE"), requests);
    }
}
