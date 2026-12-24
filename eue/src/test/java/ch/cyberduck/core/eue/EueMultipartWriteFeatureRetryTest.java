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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.http.HttpResponseOutputStream;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.io.HashAlgorithm;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.codec.binary.Base64;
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
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import static org.junit.Assert.*;

/**
 * Failures uploading parts with a local server
 */
public class EueMultipartWriteFeatureRetryTest {

    private static final int PART_SIZE = 1024;

    /**
     * Queries of requests uploading a part received by the server including failed attempts
     */
    private final List<String> parts = Collections.synchronizedList(new ArrayList<>());
    /**
     * Content of requests to complete the chunked upload
     */
    private final List<JsonObject> completed = Collections.synchronizedList(new ArrayList<>());
    /**
     * Content length of simple uploads
     */
    private final List<Integer> simple = Collections.synchronizedList(new ArrayList<>());
    /**
     * Number of requests to upload the part at the offset to fail by closing the connection with no response
     */
    private final AtomicInteger failures = new AtomicInteger();
    private volatile long failureOffset;
    private volatile boolean failSimple;

    private HttpServer server;
    private CloseableHttpClient http;
    private EueSession session;
    private EueResourceIdProvider fileid;
    private Path file;

    @Before
    public void setup() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        final String hostname = server.getAddress().getAddress().getHostAddress();
        final String url = String.format("http://%s:%d", hostname, server.getAddress().getPort());
        server.createContext("/resource/", exchange -> {
            final String type = JsonParser.parseString(IOUtils.toString(exchange.getRequestBody(), StandardCharsets.UTF_8))
                    .getAsJsonObject().get("uploadType").getAsString();
            this.respond(exchange, String.format("{\"uploadURI\":\"%s/%s?id=1\"}", url, type.toLowerCase()));
        });
        server.createContext("/chunked", exchange -> {
            final byte[] content = IOUtils.toByteArray(exchange.getRequestBody());
            switch(exchange.getRequestMethod()) {
                case "PUT":
                    final String query = exchange.getRequestURI().getQuery();
                    parts.add(query);
                    if(query.contains(String.format("&x_offset=%d&", failureOffset)) && failures.getAndDecrement() > 0) {
                        // Close connection with no response
                        exchange.close();
                        return;
                    }
                    this.respond(exchange, "");
                    break;
                case "POST":
                    final JsonObject request = JsonParser.parseString(new String(content, StandardCharsets.UTF_8)).getAsJsonObject();
                    completed.add(request);
                    this.respond(exchange, String.format("{\"ui:fs\":{\"cdash64\":\"%s\",\"size\":%d}}",
                            request.get("cdash64").getAsString(), request.get("totalSize").getAsLong()));
                    break;
                default:
                    this.respond(exchange, "");
                    break;
            }
        });
        server.createContext("/simple", exchange -> {
            simple.add(IOUtils.toByteArray(exchange.getRequestBody()).length);
            if(failSimple) {
                failSimple = false;
                exchange.close();
                return;
            }
            this.respond(exchange, "{\"ui:fs\":{}}");
        });
        server.start();
        // No retry in client to handle failure in feature
        http = HttpClients.custom().disableAutomaticRetries().build();
        // Local server must be reachable for failed part to be uploaded again
        final Host host = new Host(new EueProtocol() {
            @Override
            public Scheme getScheme() {
                return Scheme.http;
            }
        }, hostname, server.getAddress().getPort());
        host.setProperty("connection.retry", "1");
        host.setProperty("connection.retry.delay", "0");
        host.setProperty("eue.upload.multipart.size", String.valueOf(PART_SIZE));
        host.setProperty("eue.upload.multipart.threshold", String.valueOf(PART_SIZE));
        session = new EueSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager()) {
            @Override
            public CloseableHttpClient getClient() {
                return http;
            }
        };
        session.setBasePath(url);
        fileid = new EueResourceIdProvider(session);
        file = new Path("/f", EnumSet.of(Path.Type.file));
        fileid.cache(file, "1");
    }

    @After
    public void shutdown() throws Exception {
        http.close();
        server.stop(0);
    }

    private void respond(final HttpExchange exchange, final String body) throws IOException {
        final byte[] content = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, content.length == 0 ? -1 : content.length);
        exchange.getResponseBody().write(content);
        exchange.close();
    }

    /**
     * @return Expected checksum calculated from hash and length of every part
     */
    private static String cdash64(final byte[] content) throws Exception {
        final MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for(int offset = 0; offset < content.length; offset += PART_SIZE) {
            final byte[] part = Arrays.copyOfRange(content, offset, Math.min(offset + PART_SIZE, content.length));
            digest.update(MessageDigest.getInstance("SHA-256").digest(part));
            digest.update(ChunkListSHA256ChecksumCompute.intToBytes(part.length));
        }
        return Base64.encodeBase64URLSafeString(digest.digest());
    }

    private void write(final byte[] content) throws Exception {
        final TransferStatus status = new TransferStatus().setLength(TransferStatus.UNKNOWN_LENGTH).setExists(true);
        final HttpResponseOutputStream<EueWriteFeature.Chunk> out = new EueMultipartWriteFeature(session, fileid).write(file, status, ConnectionCallback.noop);
        out.write(content);
        out.close();
        assertEquals(1, completed.size());
        assertEquals(content.length, completed.get(0).get("totalSize").getAsLong());
        assertEquals(cdash64(content), completed.get(0).get("cdash64").getAsString());
        assertEquals(new Checksum(HashAlgorithm.cdash64, cdash64(content)), status.getDigest());
        assertEquals(content.length, out.getStatus().getLength(), 0L);
    }

    @Test
    public void testWrite() throws Exception {
        this.write(RandomUtils.nextBytes(2 * PART_SIZE + 100));
        assertEquals(3, parts.size());
    }

    @Test
    public void testRetryFirstPart() throws Exception {
        failureOffset = 0L;
        failures.set(1);
        this.write(RandomUtils.nextBytes(2 * PART_SIZE + 100));
        assertEquals(4, parts.size());
        assertEquals(parts.get(0), parts.get(1));
    }

    @Test
    public void testRetryLastPart() throws Exception {
        failureOffset = 2 * PART_SIZE;
        failures.set(1);
        this.write(RandomUtils.nextBytes(2 * PART_SIZE + 100));
        assertEquals(4, parts.size());
        assertEquals(parts.get(2), parts.get(3));
    }

    /**
     * Must not complete the upload with missing content
     */
    @Test
    public void testCloseAfterFailure() throws Exception {
        failureOffset = PART_SIZE;
        failures.set(Integer.MAX_VALUE);
        final TransferStatus status = new TransferStatus().setLength(TransferStatus.UNKNOWN_LENGTH).setExists(true);
        final HttpResponseOutputStream<EueWriteFeature.Chunk> out = new EueMultipartWriteFeature(session, fileid).write(file, status, ConnectionCallback.noop);
        assertThrows(IOException.class, () -> out.write(RandomUtils.nextBytes(2 * PART_SIZE)));
        out.close();
        // Single part and second part with one retry
        assertEquals(3, parts.size());
        assertTrue(completed.isEmpty());
        assertFalse(status.isComplete());
    }

    /**
     * Must not replace file with empty content
     */
    @Test
    public void testCloseAfterFailureFirstPart() throws Exception {
        failureOffset = 0L;
        failures.set(Integer.MAX_VALUE);
        final TransferStatus status = new TransferStatus().setLength(TransferStatus.UNKNOWN_LENGTH).setExists(true);
        final HttpResponseOutputStream<EueWriteFeature.Chunk> out = new EueMultipartWriteFeature(session, fileid).write(file, status, ConnectionCallback.noop);
        assertThrows(IOException.class, () -> out.write(RandomUtils.nextBytes(PART_SIZE)));
        out.close();
        assertEquals(2, parts.size());
        assertTrue(simple.isEmpty());
        assertTrue(completed.isEmpty());
        assertFalse(status.isComplete());
    }

    /**
     * Must not replace file with empty content when upload below threshold fails
     */
    @Test
    public void testCloseAfterFailureSimpleUpload() throws Exception {
        failSimple = true;
        final TransferStatus status = new TransferStatus().setLength(TransferStatus.UNKNOWN_LENGTH).setExists(true);
        final HttpResponseOutputStream<EueWriteFeature.Chunk> out = new EueMultipartWriteFeature(session, fileid).write(file, status, ConnectionCallback.noop);
        out.write(RandomUtils.nextBytes(100));
        assertThrows(IOException.class, out::flush);
        out.close();
        assertEquals(Collections.singletonList(100), simple);
        assertFalse(status.isComplete());
    }
}
