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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import static org.junit.Assert.*;

/**
 * Failures uploading parts with a local server
 */
public class SDSDirectS3MultipartWriteFeatureRetryTest {

    private static final int PART_SIZE = 1024;

    /**
     * Part numbers of requests for presigned URL received by the server including failed attempts
     */
    private final List<Integer> urls = Collections.synchronizedList(new ArrayList<>());
    /**
     * Part numbers of requests to upload content received by the server including failed attempts
     */
    private final List<Integer> parts = Collections.synchronizedList(new ArrayList<>());
    /**
     * Content of requests to complete the upload
     */
    private final List<JsonNode> completed = Collections.synchronizedList(new ArrayList<>());
    /**
     * Number of requests to fail for the part by closing the connection with no response
     */
    private final AtomicInteger urlFailures = new AtomicInteger();
    private final AtomicInteger partFailures = new AtomicInteger();
    private volatile int failurePart;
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
            final byte[] content = IOUtils.toByteArray(exchange.getRequestBody());
            switch(exchange.getRequestURI().getPath()) {
                case "/v4/nodes/files/uploads":
                    this.respond(exchange, 201, "{\"uploadId\":\"u\",\"uploadUrl\":\"\",\"token\":\"\"}");
                    break;
                case "/v4/nodes/files/uploads/u/s3_urls":
                    final int part = new ObjectMapper().readTree(content).get("firstPartNumber").asInt();
                    urls.add(part);
                    if(part == failurePart && urlFailures.getAndDecrement() > 0) {
                        this.fail(exchange);
                        return;
                    }
                    this.respond(exchange, 201, String.format("{\"urls\":[{\"url\":\"%s/part/%d\",\"partNumber\":%d}]}", url, part, part));
                    break;
                case "/v4/nodes/files/uploads/u/s3":
                    completed.add(new ObjectMapper().readTree(content));
                    this.respond(exchange, 202, "");
                    break;
                case "/v4/nodes/files/uploads/u":
                    this.respond(exchange, 200, "{\"status\":\"done\",\"node\":{\"id\":2,\"type\":\"file\",\"name\":\"f\"}}");
                    break;
                default:
                    this.respond(exchange, 404, "{}");
                    break;
            }
        });
        server.createContext("/part/", exchange -> {
            IOUtils.toByteArray(exchange.getRequestBody());
            final int part = Integer.parseInt(exchange.getRequestURI().getPath().substring("/part/".length()));
            parts.add(part);
            if(part == failurePart && partFailures.getAndDecrement() > 0) {
                this.fail(exchange);
                return;
            }
            exchange.getResponseHeaders().add("ETag", String.format("\"%032d\"", part));
            this.respond(exchange, 200, "");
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
        return new SDSDirectS3MultipartWriteFeature(session, new SDSNodeIdProvider(session), PART_SIZE)
                .write(file, status, ConnectionCallback.noop);
    }

    /**
     * Write three parts and verify all are included in request to complete the upload
     */
    private void write() throws Exception {
        final TransferStatus status = new TransferStatus().setLength(TransferStatus.UNKNOWN_LENGTH);
        final HttpResponseOutputStream<Node> out = this.open(status);
        out.write(RandomUtils.nextBytes(2 * PART_SIZE + 100));
        out.close();
        assertEquals(1, completed.size());
        final JsonNode request = completed.get(0).get("parts");
        assertEquals(3, request.size());
        for(int i = 0; i < request.size(); i++) {
            assertEquals(i + 1, request.get(i).get("partNumber").asInt());
            assertEquals(String.format("%032d", i + 1), request.get(i).get("partEtag").asText());
        }
        assertEquals(2L, out.getStatus().getId(), 0L);
        assertTrue(status.isComplete());
    }

    /**
     * Fail writing the second of two parts or the first part and close stream
     */
    private void writeFailure() throws Exception {
        final TransferStatus status = new TransferStatus().setLength(TransferStatus.UNKNOWN_LENGTH);
        final HttpResponseOutputStream<Node> out = this.open(status);
        assertThrows(IOException.class, () -> out.write(RandomUtils.nextBytes(2 * PART_SIZE)));
        out.close();
        assertTrue(completed.isEmpty());
        assertNull(out.getStatus());
        assertFalse(status.isComplete());
    }

    @Test
    public void testWrite() throws Exception {
        this.write();
        assertEquals(Arrays.asList(1, 2, 3), urls);
        assertEquals(Arrays.asList(1, 2, 3), parts);
    }

    @Test
    public void testRetryPresignedUrl() throws Exception {
        failurePart = 2;
        urlFailures.set(1);
        this.write();
        assertEquals(Arrays.asList(1, 2, 2, 3), urls);
        assertEquals(Arrays.asList(1, 2, 3), parts);
    }

    @Test
    public void testRetryPart() throws Exception {
        failurePart = 2;
        partFailures.set(1);
        this.write();
        assertEquals(Arrays.asList(1, 2, 2, 3), urls);
        assertEquals(Arrays.asList(1, 2, 2, 3), parts);
    }

    /**
     * Must not complete the upload with missing content
     */
    @Test
    public void testCloseAfterFailurePresignedUrl() throws Exception {
        failurePart = 2;
        urlFailures.set(Integer.MAX_VALUE);
        this.writeFailure();
        assertEquals(Arrays.asList(1, 2, 2), urls);
        assertEquals(Collections.singletonList(1), parts);
    }

    @Test
    public void testCloseAfterFailurePart() throws Exception {
        failurePart = 2;
        partFailures.set(Integer.MAX_VALUE);
        this.writeFailure();
        assertEquals(Arrays.asList(1, 2, 2), parts);
    }

    /**
     * No retry for error reply from server
     */
    @Test
    public void testCloseAfterErrorStatusPart() throws Exception {
        failurePart = 2;
        failureStatus = 403;
        partFailures.set(Integer.MAX_VALUE);
        this.writeFailure();
        assertEquals(Arrays.asList(1, 2), parts);
    }

    /**
     * Must not replace file with empty content
     */
    @Test
    public void testCloseAfterFailureFirstPart() throws Exception {
        failurePart = 1;
        partFailures.set(Integer.MAX_VALUE);
        this.writeFailure();
        assertEquals(Arrays.asList(1, 1), parts);
    }
}
