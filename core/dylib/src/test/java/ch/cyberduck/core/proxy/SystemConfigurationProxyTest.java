package ch.cyberduck.core.proxy;

import org.junit.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;

import com.sun.net.httpserver.HttpServer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;

public class SystemConfigurationProxyTest {

    private static final String PAC = "function FindProxyForURL(url, host) {\n" +
            "  if (isInNet(dnsResolve(host), \"127.0.0.0\", \"255.0.0.0\")) return \"DIRECT\";\n" +
            "  if (myIpAddress() == \"\") return \"DIRECT\";\n" +
            "  return \"PROXY proxy.example.net:8080\";\n" +
            "}";

    @Test
    public void testFind() {
        final SystemConfigurationProxy proxy = new SystemConfigurationProxy();
        assertEquals(Proxy.Type.DIRECT, proxy.find("http://cyberduck.io").getType());
        assertEquals(Proxy.Type.DIRECT, proxy.find("sftp://cyberduck.io").getType());
        assertEquals(Proxy.Type.DIRECT, proxy.find("ftp://cyberduck.io").getType());
        assertEquals(Proxy.Type.DIRECT, proxy.find("ftps://cyberduck.io").getType());
    }

    @Test
    public void testExcludedLocalHost() {
        final SystemConfigurationProxy proxy = new SystemConfigurationProxy();
        assertEquals(Proxy.Type.DIRECT, proxy.find("http://cyberduck.local").getType());
    }

    @Test
    public void testSimpleExcluded() {
        final SystemConfigurationProxy proxy = new SystemConfigurationProxy();
        assertEquals(Proxy.Type.DIRECT, proxy.find("http://simple").getType());
    }

    @Test
    public void testAutoConfigurationScriptProxy() {
        final SystemConfigurationProxy proxy = new SystemConfigurationProxy();
        final String script = "function FindProxyForURL(url, host) { return \"PROXY proxy.example.net:8080\"; }";
        final Proxy https = proxy.findAutoConfigurationScript(script, "https://cyberduck.io");
        assertEquals(Proxy.Type.HTTPS, https.getType());
        assertEquals("proxy.example.net", https.getHostname());
        assertEquals(8080, https.getPort());
        final Proxy http = proxy.findAutoConfigurationScript(script, "http://cyberduck.io");
        assertEquals(Proxy.Type.HTTP, http.getType());
        assertEquals("proxy.example.net", http.getHostname());
        assertEquals(8080, http.getPort());
    }

    @Test
    public void testAutoConfigurationScriptDirectFirst() {
        final SystemConfigurationProxy proxy = new SystemConfigurationProxy();
        assertEquals(Proxy.Type.DIRECT, proxy.findAutoConfigurationScript(
                "function FindProxyForURL(url, host) { return \"DIRECT; PROXY proxy.example.net:8080\"; }",
                "https://cyberduck.io").getType());
    }

    @Test
    public void testAutoConfigurationScriptFallbackOrder() {
        final SystemConfigurationProxy proxy = new SystemConfigurationProxy();
        final Proxy found = proxy.findAutoConfigurationScript(
                "function FindProxyForURL(url, host) { return \"PROXY first.example.net:8080; PROXY second.example.net:3128; DIRECT\"; }",
                "https://cyberduck.io");
        assertEquals(Proxy.Type.HTTPS, found.getType());
        assertEquals("first.example.net", found.getHostname());
        assertEquals(8080, found.getPort());
    }

    @Test
    public void testAutoConfigurationScriptFunctions() {
        final SystemConfigurationProxy proxy = new SystemConfigurationProxy();
        // Loopback matched by isInNet(dnsResolve(host))
        assertEquals(Proxy.Type.DIRECT, proxy.findAutoConfigurationScript(PAC, "https://127.0.0.1").getType());
        final Proxy found = proxy.findAutoConfigurationScript(PAC, "https://10.1.2.3");
        assertEquals(Proxy.Type.HTTPS, found.getType());
        assertEquals("proxy.example.net", found.getHostname());
        assertEquals(8080, found.getPort());
    }

    @Test
    public void testAutoConfigurationScriptInvalid() {
        final SystemConfigurationProxy proxy = new SystemConfigurationProxy();
        assertEquals(Proxy.Type.DIRECT, proxy.findAutoConfigurationScript("<html></html>", "https://cyberduck.io").getType());
    }

    /**
     * Plain HTTP location for script on fully qualified hostname must not be rejected by App Transport Security. ATS
     * makes an exception for loopback addresses and unqualified hostnames, so a hostname resolving to loopback is used.
     */
    @Test
    public void testAutoConfigurationURLPlainHttp() throws Exception {
        assumeTrue("Requires DNS resolution of localtest.me to loopback", resolvesToLoopback("localtest.me"));
        final HttpServer server = serve(PAC);
        try {
            final SystemConfigurationProxy proxy = new SystemConfigurationProxy();
            final Proxy found = proxy.findAutoConfigurationURL(
                    String.format("http://localtest.me:%d/proxy.pac", server.getAddress().getPort()), "https://10.1.2.3");
            assertEquals(Proxy.Type.HTTPS, found.getType());
            assertEquals("proxy.example.net", found.getHostname());
            assertEquals(8080, found.getPort());
        }
        finally {
            server.stop(0);
        }
    }

    @Test
    public void testAutoConfigurationURLLoopback() throws Exception {
        final HttpServer server = serve(PAC);
        try {
            final SystemConfigurationProxy proxy = new SystemConfigurationProxy();
            final String location = String.format("http://127.0.0.1:%d/proxy.pac", server.getAddress().getPort());
            assertEquals(Proxy.Type.HTTPS, proxy.findAutoConfigurationURL(location, "https://10.1.2.3").getType());
            assertEquals(Proxy.Type.DIRECT, proxy.findAutoConfigurationURL(location, "https://127.0.0.1").getType());
        }
        finally {
            server.stop(0);
        }
    }

    @Test
    public void testAutoConfigurationURLInvalidScript() throws Exception {
        final HttpServer server = serve("<html><body>Not found</body></html>");
        try {
            final SystemConfigurationProxy proxy = new SystemConfigurationProxy();
            assertEquals(Proxy.Type.DIRECT, proxy.findAutoConfigurationURL(
                    String.format("http://127.0.0.1:%d/proxy.pac", server.getAddress().getPort()), "https://10.1.2.3").getType());
        }
        finally {
            server.stop(0);
        }
    }

    @Test
    public void testAutoConfigurationURLUnreachable() throws Exception {
        final int port;
        try(ServerSocket socket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            port = socket.getLocalPort();
        }
        final SystemConfigurationProxy proxy = new SystemConfigurationProxy();
        assertEquals(Proxy.Type.DIRECT, proxy.findAutoConfigurationURL(
                String.format("http://127.0.0.1:%d/proxy.pac", port), "https://10.1.2.3").getType());
    }

    private static HttpServer serve(final String script) throws IOException {
        final HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/proxy.pac", exchange -> {
            final byte[] body = script.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/x-ns-proxy-autoconfig");
            exchange.sendResponseHeaders(200, body.length);
            try(OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
        return server;
    }

    private static boolean resolvesToLoopback(final String hostname) {
        try {
            return InetAddress.getByName(hostname).isLoopbackAddress();
        }
        catch(UnknownHostException e) {
            return false;
        }
    }
}
