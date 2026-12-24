package ch.cyberduck.core.sds;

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
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.http.HttpResponseOutputStream;
import ch.cyberduck.core.jersey.HttpComponentsProvider;
import ch.cyberduck.core.sds.io.swagger.client.JSON;
import ch.cyberduck.core.sds.io.swagger.client.model.Node;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.RandomUtils;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.glassfish.jersey.client.ClientConfig;
import org.glassfish.jersey.jackson.JacksonFeature;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.ws.rs.client.ClientBuilder;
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
public class SDSMultipartWriteFeatureRetryTest {

    private static final int PART_SIZE = 1024;

    /**
     * Range of requests to upload content received by the server including failed attempts
     */
    private final List<String> parts = Collections.synchronizedList(new ArrayList<>());
    /**
     * Methods of requests to complete or cancel the upload
     */
    private final List<String> uploads = Collections.synchronizedList(new ArrayList<>());
    /**
     * Number of requests to fail for the range
     */
    private final AtomicInteger failures = new AtomicInteger();
    private volatile String failureRange;
    /**
     * Reply with error status instead of closing the connection when set
     */
    private volatile int failureStatus;

    private HttpServer server;
    private CloseableHttpClient http;
    private SDSSession session;
    private Path file;

    @Before
    public void setup() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        final String hostname = server.getAddress().getAddress().getHostAddress();
        final int port = server.getAddress().getPort();
        final String url = String.format("http://%s:%d", hostname, port);
        server.createContext("/v4/nodes/files/uploads", exchange -> {
            IOUtils.toByteArray(exchange.getRequestBody());
            this.respond(exchange, 201, String.format("{\"uploadId\":\"u\",\"uploadUrl\":\"%s/content\",\"token\":\"t\"}", url));
        });
        server.createContext("/v4/uploads/t", exchange -> {
            IOUtils.toByteArray(exchange.getRequestBody());
            uploads.add(exchange.getRequestMethod());
            if("DELETE".equals(exchange.getRequestMethod())) {
                this.respond(exchange, 204, "");
                return;
            }
            this.respond(exchange, 201, "{\"id\":2,\"type\":\"file\",\"name\":\"f\"}");
        });
        server.createContext("/content", exchange -> {
            IOUtils.toByteArray(exchange.getRequestBody());
            final String range = exchange.getRequestHeaders().getFirst("Content-Range");
            parts.add(range);
            if(range.equals(failureRange) && failures.getAndDecrement() > 0) {
                this.fail(exchange);
                return;
            }
            this.respond(exchange, 201, "{}");
        });
        server.start();
        // No retry in client to handle failure in feature
        http = HttpClients.custom().disableAutomaticRetries().build();
        // Local server must be reachable for failed part to be uploaded again
        final Host host = new Host(new SDSProtocol() {
            @Override
            public Scheme getScheme() {
                return Scheme.http;
            }
        }, hostname, port);
        host.setProperty("connection.retry", "1");
        host.setProperty("connection.retry.delay", "0");
        host.setProperty("sds.upload.multipart.chunksize", String.valueOf(PART_SIZE));
        final SDSApiClient api = new SDSApiClient(http);
        api.setBasePath(url);
        api.setHttpClient(ClientBuilder.newClient(new ClientConfig()
                .register(new JSON())
                .register(JacksonFeature.class)
                .connectorProvider(new HttpComponentsProvider(http))));
        session = new SDSSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager()) {
            @Override
            public SDSApiClient getClient() {
                return api;
            }
        };
        file = new Path(new Path("/room", EnumSet.of(Path.Type.directory, Path.Type.volume),
                new DefaultPathAttributes().setVersionId("1")), "f", EnumSet.of(Path.Type.file));
    }

    @After
    public void shutdown() throws Exception {
        http.close();
        server.stop(0);
    }

    private void fail(final HttpExchange exchange) throws IOException {
        if(failureStatus > 0) {
            this.respond(exchange, failureStatus, "{}");
        }
        else {
            // Close connection with no response
            exchange.close();
        }
    }

    private void respond(final HttpExchange exchange, final int status, final String body) throws IOException {
        final byte[] content = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, content.length == 0 ? -1 : content.length);
        exchange.getResponseBody().write(content);
        exchange.close();
    }

    private HttpResponseOutputStream<Node> open(final TransferStatus status) throws Exception {
        return new SDSMultipartWriteFeature(session, new SDSNodeIdProvider(session)).write(file, status, ConnectionCallback.noop);
    }

    private void write() throws Exception {
        final HttpResponseOutputStream<Node> out = this.open(new TransferStatus().setLength(TransferStatus.UNKNOWN_LENGTH));
        out.write(RandomUtils.nextBytes(3 * PART_SIZE));
        out.close();
        assertEquals(Collections.singletonList("PUT"), uploads);
        assertEquals(2L, out.getStatus().getId(), 0L);
    }

    private void writeFailure() throws Exception {
        final TransferStatus status = new TransferStatus().setLength(TransferStatus.UNKNOWN_LENGTH);
        final HttpResponseOutputStream<Node> out = this.open(status);
        assertThrows(IOException.class, () -> out.write(RandomUtils.nextBytes(2 * PART_SIZE)));
        out.close();
        assertEquals(Collections.singletonList("DELETE"), uploads);
        assertNull(out.getStatus());
        assertFalse(status.isComplete());
    }

    @Test
    public void testWrite() throws Exception {
        this.write();
        assertEquals(Arrays.asList("bytes 0-1023/*", "bytes 1024-2047/*", "bytes 2048-3071/*"), parts);
    }

    @Test
    public void testRetryPart() throws Exception {
        failureRange = "bytes 1024-2047/*";
        failures.set(1);
        this.write();
        assertEquals(Arrays.asList("bytes 0-1023/*", "bytes 1024-2047/*", "bytes 1024-2047/*", "bytes 2048-3071/*"), parts);
    }

    /**
     * Must continue with next part when uploaded again after temporary error reply
     */
    @Test
    public void testRetryErrorStatusPart() throws Exception {
        failureRange = "bytes 1024-2047/*";
        failureStatus = 503;
        failures.set(1);
        this.write();
        assertEquals(Arrays.asList("bytes 0-1023/*", "bytes 1024-2047/*", "bytes 1024-2047/*", "bytes 2048-3071/*"), parts);
    }

    /**
     * Must not complete the upload with missing content
     */
    @Test
    public void testCloseAfterFailurePart() throws Exception {
        failureRange = "bytes 1024-2047/*";
        failures.set(Integer.MAX_VALUE);
        this.writeFailure();
        assertEquals(Arrays.asList("bytes 0-1023/*", "bytes 1024-2047/*", "bytes 1024-2047/*"), parts);
    }

    @Test
    public void testCloseAfterFailureFirstPart() throws Exception {
        failureRange = "bytes 0-1023/*";
        failures.set(Integer.MAX_VALUE);
        this.writeFailure();
        assertEquals(Arrays.asList("bytes 0-1023/*", "bytes 0-1023/*"), parts);
    }

    /**
     * Must cancel upload only once when closing stream with content remaining in buffer
     */
    @Test
    public void testCloseAfterFailureRemainingContent() throws Exception {
        failureRange = "bytes 0-1023/*";
        failures.set(Integer.MAX_VALUE);
        final TransferStatus status = new TransferStatus().setLength(TransferStatus.UNKNOWN_LENGTH);
        final HttpResponseOutputStream<Node> out = this.open(status);
        assertThrows(IOException.class, () -> out.write(RandomUtils.nextBytes(PART_SIZE)));
        out.write(RandomUtils.nextBytes(100));
        assertThrows(IOException.class, out::close);
        assertEquals(Arrays.asList("bytes 0-1023/*", "bytes 0-1023/*"), parts);
        assertEquals(Collections.singletonList("DELETE"), uploads);
        assertFalse(status.isComplete());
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
        assertEquals(Arrays.asList("bytes 0-1023/*", "bytes 1024-2047/*"), parts);
    }
}
