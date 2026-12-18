package ch.cyberduck.core.http;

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

import ch.cyberduck.core.DisabledTranscriptListener;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.TestProtocol;

import org.apache.commons.lang3.RandomUtils;
import org.apache.http.HttpResponse;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.methods.HttpPut;
import org.apache.http.entity.ByteArrayEntity;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.protocol.HttpRequestExecutor;
import org.apache.http.util.EntityUtils;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class CustomHttpRequestExecutorTest {

    private ServerSocket server;
    private final AtomicInteger connections = new AtomicInteger();
    /**
     * Status and header of reply to request without credentials
     */
    private volatile String[] challenge = {"401 Unauthorized", "WWW-Authenticate: Basic realm=\"test\""};

    /**
     * Server modelled on HTTP.sys rejecting requests without credentials. After a final response, the connection is
     * kept open and the announced length of the request body is read and discarded whether or not the client sends it.
     * Input that cannot be parsed as a request is rejected with 400 Bad Request.
     */
    @Before
    public void start() throws Exception {
        server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        final Thread acceptor = new Thread(() -> {
            while(!server.isClosed()) {
                try {
                    final Socket socket = server.accept();
                    connections.incrementAndGet();
                    final Thread handler = new Thread(() -> serve(socket));
                    handler.setDaemon(true);
                    handler.start();
                }
                catch(IOException e) {
                    return;
                }
            }
        });
        acceptor.setDaemon(true);
        acceptor.start();
    }

    @After
    public void stop() throws Exception {
        server.close();
    }

    @Test
    public void testReuseConnectionAfterChallenge() throws Exception {
        // Repeated request on same connection is read as request body of the first request
        assertEquals(400, this.put(new HttpRequestExecutor(500)));
        assertEquals(1, connections.get());
    }

    @Test
    public void testNewConnectionAfterChallenge() throws Exception {
        assertEquals(201, this.put(new CustomHttpRequestExecutor(this.host(false), new DisabledTranscriptListener())));
        assertEquals(2, connections.get());
    }

    @Test
    public void testNTLMChallengePreflightDisabled() throws Exception {
        challenge = new String[]{"401 Unauthorized", "WWW-Authenticate: NTLM"};
        // Challenge is returned to client
        assertEquals(401, this.put(new CustomHttpRequestExecutor(this.host(false), new DisabledTranscriptListener())));
    }

    @Test
    public void testNTLMChallengeCaseInsensitive() throws Exception {
        challenge = new String[]{"401 Unauthorized", "WWW-Authenticate: ntlm"};
        assertThrows(UnauthenticatedConnectionException.class, () -> this.put(new CustomHttpRequestExecutor(this.host(true), new DisabledTranscriptListener())));
    }

    @Test
    public void testNTLMProxyChallenge() throws Exception {
        challenge = new String[]{"407 Proxy Authentication Required", "Proxy-Authenticate: NTLM"};
        assertThrows(UnauthenticatedConnectionException.class, () -> this.put(new CustomHttpRequestExecutor(this.host(true), new DisabledTranscriptListener())));
    }

    @Test
    public void testNegotiateChallenge() throws Exception {
        challenge = new String[]{"401 Unauthorized", "WWW-Authenticate: Negotiate"};
        assertThrows(UnauthenticatedConnectionException.class, () -> this.put(new CustomHttpRequestExecutor(this.host(true), new DisabledTranscriptListener())));
    }

    @Test
    public void testSecondChallengeInHeader() throws Exception {
        // Only first scheme in header is selected by HttpClient
        challenge = new String[]{"401 Unauthorized", "WWW-Authenticate: Basic realm=\"test\", NTLM"};
        assertEquals(201, this.put(new CustomHttpRequestExecutor(this.host(true), new DisabledTranscriptListener())));
    }

    @Test
    public void testSchemeInQuotedParameter() throws Exception {
        challenge = new String[]{"401 Unauthorized", "WWW-Authenticate: Basic realm=\"Intranet, Negotiate first\""};
        assertEquals(201, this.put(new CustomHttpRequestExecutor(this.host(true), new DisabledTranscriptListener())));
    }

    @Test
    public void testDigestChallengeParameters() throws Exception {
        // Not connection based
        challenge = new String[]{"401 Unauthorized", "WWW-Authenticate: Digest realm=\"test\", nonce=\"dcd98b7102dd2f0e\", qop=\"auth\""};
        assertEquals(201, this.put(new CustomHttpRequestExecutor(this.host(true), new DisabledTranscriptListener())));
    }

    private Host host(final boolean preflight) {
        final Host host = new Host(new TestProtocol());
        host.setProperty("request.unauthorized.ntlm.preflight", String.valueOf(preflight));
        return host;
    }

    private int put(final HttpRequestExecutor executor) throws IOException {
        final BasicCredentialsProvider credentials = new BasicCredentialsProvider();
        credentials.setCredentials(AuthScope.ANY, new UsernamePasswordCredentials("u", "p"));
        try(CloseableHttpClient client = HttpClients.custom()
                .setDefaultCredentialsProvider(credentials)
                .setRequestExecutor(executor)
                .setConnectionReuseStrategy(new ExpectContinueConnectionReuseStrategy())
                .build()) {
            final HttpPut request = new HttpPut(String.format("http://%s:%d/f", server.getInetAddress().getHostAddress(), server.getLocalPort()));
            request.addHeader("Expect", "100-continue");
            request.setEntity(new ByteArrayEntity(RandomUtils.nextBytes(42863)));
            final HttpResponse response = client.execute(request);
            EntityUtils.consume(response.getEntity());
            return response.getStatusLine().getStatusCode();
        }
    }

    private void serve(final Socket s) {
        try(Socket socket = s) {
            final InputStream in = socket.getInputStream();
            final OutputStream out = socket.getOutputStream();
            while(true) {
                final String line = readLine(in);
                if(null == line) {
                    return;
                }
                if(!line.matches("[A-Z]+ \\S+ HTTP/1\\.1")) {
                    respond(out, "400 Bad Request", "Connection: close\r\n");
                    return;
                }
                final Map<String, String> headers = new HashMap<>();
                String header;
                while(!(header = readLine(in)).isEmpty()) {
                    headers.put(header.substring(0, header.indexOf(':')).trim().toLowerCase(), header.substring(header.indexOf(':') + 1).trim());
                }
                final long length = Long.parseLong(headers.getOrDefault("content-length", "0"));
                if(headers.containsKey("authorization")) {
                    if(headers.containsKey("expect")) {
                        out.write("HTTP/1.1 100 Continue\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                        out.flush();
                    }
                    discard(in, length);
                    respond(out, "201 Created", "");
                }
                else {
                    respond(out, challenge[0], challenge[1] + "\r\n");
                    discard(in, length);
                }
            }
        }
        catch(IOException e) {
            // Connection closed
        }
    }

    private static void respond(final OutputStream out, final String status, final String headers) throws IOException {
        out.write(String.format("HTTP/1.1 %s\r\n%sContent-Length: 0\r\n\r\n", status, headers).getBytes(StandardCharsets.US_ASCII));
        out.flush();
    }

    private static void discard(final InputStream in, final long length) throws IOException {
        for(long i = 0; i < length; i++) {
            if(in.read() == -1) {
                throw new IOException("Unexpected end of stream");
            }
        }
    }

    /**
     * @return Line without line terminator, null on end of stream or a placeholder for binary input
     */
    private static String readLine(final InputStream in) throws IOException {
        final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int c;
        while((c = in.read()) != -1) {
            if(c == '\n') {
                final String line = buffer.toString(StandardCharsets.US_ASCII.name());
                return line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;
            }
            if(c != '\r' && (c < 0x20 || c > 0x7e)) {
                return "<binary>";
            }
            buffer.write(c);
        }
        return buffer.size() == 0 ? null : buffer.toString(StandardCharsets.US_ASCII.name());
    }
}
