package ch.cyberduck.core.s3;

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
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.proxy.DisabledProxyFinder;
import ch.cyberduck.core.proxy.ProxyFinder;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;

import org.apache.http.Header;
import org.apache.http.HttpEntityEnclosingRequest;
import org.apache.http.HttpHost;
import org.apache.http.HttpRequest;
import org.apache.http.HttpResponse;
import org.apache.http.config.RegistryBuilder;
import org.apache.http.conn.socket.ConnectionSocketFactory;
import org.apache.http.conn.socket.PlainConnectionSocketFactory;
import org.apache.http.entity.ByteArrayEntity;
import org.apache.http.impl.bootstrap.HttpServer;
import org.apache.http.impl.bootstrap.ServerBootstrap;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.apache.http.protocol.HttpContext;
import org.apache.http.util.EntityUtils;

import java.io.Closeable;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Receives all requests of a session regardless of the hostname with no network access required
 */
public class S3RequestRecorder implements Closeable {

    public static final String ACCESS_KEY = "AKIAIOSFODNN7EXAMPLE";
    public static final String SECRET_KEY = "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY";

    private final HttpServer server;
    /**
     * Targets connected to
     */
    public final List<String> targets = Collections.synchronizedList(new ArrayList<>());
    public final List<Request> requests = Collections.synchronizedList(new ArrayList<>());
    private final Deque<Response> responses = new ArrayDeque<>();

    public S3RequestRecorder() throws IOException {
        server = ServerBootstrap.bootstrap().setLocalAddress(InetAddress.getLoopbackAddress())
                .registerHandler("*", (request, response, context) -> this.handle(request, response)).create();
        server.start();
    }

    private synchronized void handle(final HttpRequest message, final HttpResponse response) throws IOException {
        final Request request = new Request(message);
        requests.add(request);
        final Response next = responses.isEmpty() ? new Response(200, null) : responses.poll();
        response.setStatusCode(next.status);
        next.headers.forEach(response::setHeader);
        if(null != next.body) {
            response.setEntity(new ByteArrayEntity(next.body.getBytes(StandardCharsets.UTF_8)));
        }
    }

    /**
     * Enqueue response. Defaults to success with no content.
     */
    public synchronized Response respond(final int status, final String body) {
        final Response response = new Response(status, body);
        responses.add(response);
        return response;
    }

    public int getPort() {
        return server.getLocalPort();
    }

    public Request last() {
        return requests.get(requests.size() - 1);
    }

    @Override
    public void close() {
        server.shutdown(0L, TimeUnit.SECONDS);
    }

    public S3Session open(final S3Protocol protocol, final String hostname, final Map<String, String> properties) throws BackgroundException {
        return this.open(protocol, hostname, new Credentials(ACCESS_KEY, SECRET_KEY), properties);
    }

    public S3Session open(final S3Protocol protocol, final String hostname, final Credentials credentials, final Map<String, String> properties) throws BackgroundException {
        final Host host = new Host(protocol, hostname, credentials) {
            @Override
            public String getProperty(final String key) {
                return properties.containsKey(key) ? properties.get(key) : super.getProperty(key);
            }
        };
        final S3Session session = new S3Session(host, new DisabledX509TrustManager(), new DefaultX509KeyManager()) {
            @Override
            protected HttpClientBuilder configure(final ProxyFinder proxy, final LoginCallback prompt) {
                return super.configure(proxy, prompt).setConnectionManager(new PoolingHttpClientConnectionManager(
                        RegistryBuilder.<ConnectionSocketFactory>create()
                                .register("http", new RecordingSocketFactory("http"))
                                .register("https", new RecordingSocketFactory("https")).build(),
                        hostname -> new InetAddress[]{InetAddress.getLoopbackAddress()}));
            }
        };
        session.open(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop);
        return session;
    }

    /**
     * Connect to local server with no TLS
     */
    private final class RecordingSocketFactory implements ConnectionSocketFactory {
        private final String scheme;

        public RecordingSocketFactory(final String scheme) {
            this.scheme = scheme;
        }

        @Override
        public Socket createSocket(final HttpContext context) {
            return new Socket();
        }

        @Override
        public Socket connectSocket(final int timeout, final Socket socket, final HttpHost host, final InetSocketAddress remote,
                                    final InetSocketAddress local, final HttpContext context) throws IOException {
            targets.add(String.format("%s://%s:%d", scheme, host.getHostName(), remote.getPort()));
            return PlainConnectionSocketFactory.getSocketFactory().connectSocket(timeout, socket, host,
                    new InetSocketAddress(server.getInetAddress(), server.getLocalPort()), local, context);
        }
    }

    public static final class Response {
        private final int status;
        private final String body;
        private final Map<String, String> headers = new HashMap<>();

        private Response(final int status, final String body) {
            this.status = status;
            this.body = body;
        }

        public Response header(final String name, final String value) {
            headers.put(name, value);
            return this;
        }
    }

    public static final class Request {
        public final String method;
        public final String uri;
        public final Map<String, String> headers = new HashMap<>();
        public final byte[] body;

        private Request(final HttpRequest request) throws IOException {
            this.method = request.getRequestLine().getMethod();
            this.uri = request.getRequestLine().getUri();
            for(Header header : request.getAllHeaders()) {
                headers.put(header.getName().toLowerCase(), header.getValue());
            }
            this.body = request instanceof HttpEntityEnclosingRequest && null != ((HttpEntityEnclosingRequest) request).getEntity() ?
                    EntityUtils.toByteArray(((HttpEntityEnclosingRequest) request).getEntity()) : new byte[0];
        }

        public String header(final String name) {
            return headers.get(name);
        }

        @Override
        public String toString() {
            return String.format("%s %s %s", method, uri, headers);
        }
    }
}
