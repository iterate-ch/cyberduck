package ch.cyberduck.core.brick;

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
import ch.cyberduck.core.brick.io.swagger.client.model.FileEntity;
import ch.cyberduck.core.http.HttpResponseOutputStream;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.RandomUtils;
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

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import static org.junit.Assert.*;

/**
 * Failures uploading parts with a local server
 */
public class BrickMultipartWriteFeatureRetryTest {

    private static final int PART_SIZE = 1024;

    /**
     * Part numbers of requests to begin upload received by the server including failed attempts
     */
    private final List<Integer> begin = Collections.synchronizedList(new ArrayList<>());
    /**
     * Part numbers of requests to upload content received by the server including failed attempts
     */
    private final List<Integer> parts = Collections.synchronizedList(new ArrayList<>());
    /**
     * Content of requests to complete the upload
     */
    private final List<JsonObject> completed = Collections.synchronizedList(new ArrayList<>());
    /**
     * Number of requests to fail for the part by closing the connection with no response
     */
    private final AtomicInteger beginFailures = new AtomicInteger();
    private final AtomicInteger partFailures = new AtomicInteger();
    private volatile int failurePart;
    /**
     * Reply with error status instead of closing the connection when set
     */
    private volatile int failureStatus;

    private HttpServer server;
    private CloseableHttpClient http;
    private BrickSession session;
    private Path file;

    @Before
    public void setup() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        final String hostname = server.getAddress().getAddress().getHostAddress();
        final int port = server.getAddress().getPort();
        server.createContext("/api/rest/v1/file_actions/begin_upload/", exchange -> {
            final int part = this.json(exchange).get("part").getAsInt();
            begin.add(part);
            if(part == failurePart && beginFailures.getAndDecrement() > 0) {
                this.fail(exchange);
                return;
            }
            this.respond(exchange, 200, String.format("[{\"ref\":\"r\",\"upload_uri\":\"http://%s:%d/part/%d\"}]", hostname, port, part));
        });
        server.createContext("/part/", exchange -> {
            IOUtils.toByteArray(exchange.getRequestBody());
            final int part = Integer.parseInt(exchange.getRequestURI().getPath().substring("/part/".length()));
            parts.add(part);
            if(part == failurePart && partFailures.getAndDecrement() > 0) {
                this.fail(exchange);
                return;
            }
            this.respond(exchange, 200, "");
        });
        server.createContext("/api/rest/v1/files/", exchange -> {
            completed.add(this.json(exchange));
            this.respond(exchange, 201, "{\"path\":\"f\",\"type\":\"file\"}");
        });
        server.start();
        // No retry in client to handle failure in feature
        http = HttpClients.custom().disableAutomaticRetries().build();
        // Local server must be reachable for failed part to be uploaded again
        final Host host = new Host(new BrickProtocol() {
            @Override
            public Scheme getScheme() {
                return Scheme.http;
            }
        }, hostname, port);
        host.setProperty("connection.retry", "1");
        host.setProperty("connection.retry.delay", "0");
        final BrickApiClient api = new BrickApiClient(host, http);
        session = new BrickSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager()) {
            @Override
            public BrickApiClient getClient() {
                return api;
            }
        };
        file = new Path("/f", EnumSet.of(Path.Type.file));
    }

    @After
    public void shutdown() throws Exception {
        http.close();
        server.stop(0);
    }

    private JsonObject json(final HttpExchange exchange) throws IOException {
        return JsonParser.parseString(IOUtils.toString(exchange.getRequestBody(), StandardCharsets.UTF_8)).getAsJsonObject();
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

    private HttpResponseOutputStream<FileEntity> open(final TransferStatus status) throws Exception {
        return new BrickMultipartWriteFeature(session, PART_SIZE).write(file, status, ConnectionCallback.noop);
    }

    /**
     * Write three parts and verify all are included in request to complete the upload
     */
    private void write() throws Exception {
        final byte[] content = RandomUtils.nextBytes(2 * PART_SIZE + 100);
        final TransferStatus status = new TransferStatus().setLength(TransferStatus.UNKNOWN_LENGTH);
        final HttpResponseOutputStream<FileEntity> out = this.open(status);
        out.write(content);
        out.close();
        assertEquals(1, completed.size());
        final JsonObject request = completed.get(0);
        assertEquals("end", request.get("action").getAsString());
        assertEquals("r", request.get("ref").getAsString());
        final JsonArray etags = new JsonArray();
        etags.add(DigestUtils.md5Hex(Arrays.copyOfRange(content, 0, PART_SIZE)));
        etags.add(DigestUtils.md5Hex(Arrays.copyOfRange(content, PART_SIZE, 2 * PART_SIZE)));
        etags.add(DigestUtils.md5Hex(Arrays.copyOfRange(content, 2 * PART_SIZE, content.length)));
        assertEquals(etags, request.get("etags[etag]"));
        assertNotNull(out.getStatus());
        assertTrue(status.isComplete());
    }

    /**
     * Fail writing the second of two parts or the first part and close stream
     */
    private void writeFailure() throws Exception {
        final TransferStatus status = new TransferStatus().setLength(TransferStatus.UNKNOWN_LENGTH);
        final HttpResponseOutputStream<FileEntity> out = this.open(status);
        assertThrows(IOException.class, () -> out.write(RandomUtils.nextBytes(2 * PART_SIZE)));
        out.close();
        assertTrue(completed.isEmpty());
        assertNull(out.getStatus());
        assertFalse(status.isComplete());
    }

    @Test
    public void testWrite() throws Exception {
        this.write();
        assertEquals(Arrays.asList(1, 2, 3), begin);
        assertEquals(Arrays.asList(1, 2, 3), parts);
    }

    /**
     * Part numbers are required in request to complete upload
     */
    @Test
    public void testPartNumbers() throws Exception {
        this.write();
        assertEquals(JsonParser.parseString("[1,2,3]"), completed.get(0).get("etags[part]"));
    }

    @Test
    public void testRetryBeginUpload() throws Exception {
        failurePart = 2;
        beginFailures.set(1);
        this.write();
        assertEquals(Arrays.asList(1, 2, 2, 3), begin);
        assertEquals(Arrays.asList(1, 2, 3), parts);
    }

    @Test
    public void testRetryPart() throws Exception {
        failurePart = 2;
        partFailures.set(1);
        this.write();
        assertEquals(Arrays.asList(1, 2, 2, 3), begin);
        assertEquals(Arrays.asList(1, 2, 2, 3), parts);
    }

    /**
     * Must not complete the upload with missing content
     */
    @Test
    public void testCloseAfterFailureBeginUpload() throws Exception {
        failurePart = 2;
        beginFailures.set(Integer.MAX_VALUE);
        this.writeFailure();
        assertEquals(Arrays.asList(1, 2, 2), begin);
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
        // Subsequent request to touch file would succeed
        partFailures.set(2);
        this.writeFailure();
        assertEquals(Arrays.asList(1, 1), parts);
    }
}
