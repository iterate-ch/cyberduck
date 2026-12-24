package ch.cyberduck.core.s3;

import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DescriptiveUrl;
import ch.cyberduck.core.DescriptiveUrlBag;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Home;
import ch.cyberduck.core.proxy.DisabledProxyFinder;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;
import ch.cyberduck.test.TestcontainerTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Iterator;

import static org.junit.Assert.*;

@Category(TestcontainerTest.class)
public class S3UrlProviderTest extends AbstractS3Test {

    @Test
    public void testToHttpURL() throws Exception {
        final S3Session session = new S3Session(new Host(new S3Protocol() {
            @Override
            public String getAuthorization() {
                return S3Protocol.AuthenticationHeaderSignatureVersion.AWS2.name();
            }
        }, new S3Protocol().getDefaultHostname()), new DisabledX509TrustManager(), new DefaultX509KeyManager()) {
            @Override
            public RequestEntityRestStorageService getClient() {
                try {
                    return this.connect(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop);
                }
                catch(BackgroundException e) {
                    fail();
                    throw new RuntimeException(e);
                }
            }
        };
        Path p = new Path("/bucket/f/key f", EnumSet.of(Path.Type.file));
        assertEquals(5, new S3UrlProvider(session, Collections.emptyMap()).toUrl(p, EnumSet.of(DescriptiveUrl.Type.signed)).size());
    }

    @Test
    @RunOn(S3TestServer.AWS)
    public void testWebURL() throws Exception {
        // Region is read from cache only
        new S3LocationFeature(session, session.getClient().getRegionEndpointCache()).getLocation("test-eu-west-1-cyberduck");
        {
            final DescriptiveUrlBag list = new S3UrlProvider(session, Collections.emptyMap()).toUrl(new Path("/test-eu-west-1-cyberduck/key",
                    EnumSet.of(Path.Type.file)), EnumSet.of(DescriptiveUrl.Type.http));
            assertEquals(2, list.size());
            final Iterator<DescriptiveUrl> provider = list.iterator();
            assertEquals("https://test-eu-west-1-cyberduck.s3.dualstack.eu-west-1.amazonaws.com/key", provider.next().getUrl());
            assertEquals("http://test-eu-west-1-cyberduck.s3.dualstack.eu-west-1.amazonaws.com/key", provider.next().getUrl());
        }
        session.getHost().setWebURL("https://cdn.cyberduck.io/");
        {
            final DescriptiveUrlBag list = new S3UrlProvider(session, Collections.emptyMap()).toUrl(new Path("/test-eu-west-1-cyberduck/key",
                    EnumSet.of(Path.Type.file)), EnumSet.of(DescriptiveUrl.Type.http));
            assertEquals(3, list.size());
            final Iterator<DescriptiveUrl> provider = list.iterator();
            assertEquals("https://test-eu-west-1-cyberduck.s3.dualstack.eu-west-1.amazonaws.com/key", provider.next().getUrl());
            assertEquals("http://test-eu-west-1-cyberduck.s3.dualstack.eu-west-1.amazonaws.com/key", provider.next().getUrl());
            assertEquals("https://cdn.cyberduck.io/test-eu-west-1-cyberduck/key", provider.next().getUrl());
        }
    }

    @Test
    @RunOn(S3TestServer.AWS)
    public void testProviderUriWithKey() {
        final Iterator<DescriptiveUrl> provider = new S3UrlProvider(session, Collections.emptyMap()).toUrl(new Path("/test-eu-west-1-cyberduck/key",
                EnumSet.of(Path.Type.file)), EnumSet.of(DescriptiveUrl.Type.provider)).iterator();
        assertEquals("s3://test-eu-west-1-cyberduck/key", provider.next().getUrl());
    }

    @Test
    @RunOn(S3TestServer.AWS)
    public void testProviderUriRoot() {
        final Iterator<DescriptiveUrl> provider = new S3UrlProvider(session, Collections.emptyMap()).toUrl(new Path("/test-eu-west-1-cyberduck",
                EnumSet.of(Path.Type.directory)), EnumSet.of(DescriptiveUrl.Type.provider)).iterator();
        assertEquals("s3://test-eu-west-1-cyberduck/", provider.next().getUrl());
    }

    @Test
    @RunOn(S3TestServer.AWS)
    public void testHttpURL() throws Exception {
        // Region is read from cache only
        new S3LocationFeature(session, session.getClient().getRegionEndpointCache()).getLocation("test-eu-west-1-cyberduck");
        final Iterator<DescriptiveUrl> http = new S3UrlProvider(session, Collections.emptyMap()).toUrl(new Path("/test-eu-west-1-cyberduck/key",
                EnumSet.of(Path.Type.file)), EnumSet.of(DescriptiveUrl.Type.http)).iterator();
        assertEquals("https://test-eu-west-1-cyberduck.s3.dualstack.eu-west-1.amazonaws.com/key", http.next().getUrl());
        assertEquals("http://test-eu-west-1-cyberduck.s3.dualstack.eu-west-1.amazonaws.com/key", http.next().getUrl());
    }

    @Test
    public void testHttpURLUnknownRegion() {
        // Not connected and region cannot be determined
        final S3Session unconnected = new S3Session(new Host(new S3Protocol(), new S3Protocol().getDefaultHostname()), new DisabledX509TrustManager(), new DefaultX509KeyManager());
        final Iterator<DescriptiveUrl> http = new S3UrlProvider(unconnected, Collections.emptyMap()).toUrl(new Path("/test-eu-west-1-cyberduck/key",
                EnumSet.of(Path.Type.file)), EnumSet.of(DescriptiveUrl.Type.http)).iterator();
        assertEquals("https://test-eu-west-1-cyberduck.s3.amazonaws.com/key", http.next().getUrl());
        assertEquals("http://test-eu-west-1-cyberduck.s3.amazonaws.com/key", http.next().getUrl());
    }

    @Test
    public void testHttpURLConfiguredRegion() {
        final Host host = new Host(new S3Protocol(), new S3Protocol().getDefaultHostname());
        host.setRegion("eu-west-1");
        final Iterator<DescriptiveUrl> http = new S3UrlProvider(new S3Session(host, new DisabledX509TrustManager(), new DefaultX509KeyManager()), Collections.emptyMap()).toUrl(new Path("/test-eu-west-1-cyberduck/key",
                EnumSet.of(Path.Type.file)), EnumSet.of(DescriptiveUrl.Type.http)).iterator();
        assertEquals("https://test-eu-west-1-cyberduck.s3.dualstack.eu-west-1.amazonaws.com/key", http.next().getUrl());
    }

    @Test
    public void testHttpURLThirdpartyVirtualHost() {
        final Host host = new Host(new S3Protocol(), "s3.example.com");
        final Iterator<DescriptiveUrl> http = new S3UrlProvider(new S3Session(host, new DisabledX509TrustManager(), new DefaultX509KeyManager()), Collections.emptyMap()).toUrl(new Path("/bucket/dir/key",
                EnumSet.of(Path.Type.file)), EnumSet.of(DescriptiveUrl.Type.http)).iterator();
        assertEquals("https://bucket.s3.example.com/dir/key", http.next().getUrl());
        assertEquals("http://bucket.s3.example.com/dir/key", http.next().getUrl());
    }

    @Test
    public void testHttpURLThirdpartyVirtualHostDisabled() {
        final Host host = new Host(new S3Protocol(), "s3.example.com");
        host.setProperty("s3.bucket.virtualhost.disable", String.valueOf(true));
        final Iterator<DescriptiveUrl> http = new S3UrlProvider(new S3Session(host, new DisabledX509TrustManager(), new DefaultX509KeyManager()), Collections.emptyMap()).toUrl(new Path("/bucket/dir/key",
                EnumSet.of(Path.Type.file)), EnumSet.of(DescriptiveUrl.Type.http)).iterator();
        assertEquals("https://s3.example.com/bucket/dir/key", http.next().getUrl());
    }

    @Test
    public void testHttpURLThirdpartyInvalidDNSBucketName() {
        final Host host = new Host(new S3Protocol(), "s3.example.com");
        final Iterator<DescriptiveUrl> http = new S3UrlProvider(new S3Session(host, new DisabledX509TrustManager(), new DefaultX509KeyManager()), Collections.emptyMap()).toUrl(new Path("/Bucket_Name/key",
                EnumSet.of(Path.Type.file)), EnumSet.of(DescriptiveUrl.Type.http)).iterator();
        assertEquals("https://s3.example.com/Bucket_Name/key", http.next().getUrl());
    }

    @Test
    public void testHttpURLIPAddress() {
        final Host host = new Host(new S3Protocol(), "192.168.1.1");
        final Iterator<DescriptiveUrl> http = new S3UrlProvider(new S3Session(host, new DisabledX509TrustManager(), new DefaultX509KeyManager()), Collections.emptyMap()).toUrl(new Path("/bucket/key",
                EnumSet.of(Path.Type.file)), EnumSet.of(DescriptiveUrl.Type.http)).iterator();
        assertEquals("https://192.168.1.1/bucket/key", http.next().getUrl());
    }

    @Test
    public void testHttpURLBucketInHostname() {
        final Host host = new Host(new S3Protocol(), "bucket.s3.amazonaws.com");
        final Iterator<DescriptiveUrl> http = new S3UrlProvider(new S3Session(host, new DisabledX509TrustManager(), new DefaultX509KeyManager()), Collections.emptyMap()).toUrl(new Path("/dir/key",
                EnumSet.of(Path.Type.file)), EnumSet.of(DescriptiveUrl.Type.http)).iterator();
        assertEquals("https://bucket.s3.amazonaws.com/dir/key", http.next().getUrl());
        assertEquals("https://bucket.s3.amazonaws.com/bu/key", new S3UrlProvider(new S3Session(host, new DisabledX509TrustManager(), new DefaultX509KeyManager()), Collections.emptyMap()).toUrl(new Path("/bu/key",
                EnumSet.of(Path.Type.file)), EnumSet.of(DescriptiveUrl.Type.http)).iterator().next().getUrl());
    }

    @Test
    @RunOn(S3TestServer.AWS)
    public void testHttpUriCustomPort() {
        session.getHost().setPort(8443);
        // Bucket location lookup is not possible with custom port
        session.getHost().setRegion("eu-west-1");
        final Iterator<DescriptiveUrl> http = new S3UrlProvider(session, Collections.emptyMap()).toUrl(new Path("/test-eu-west-1-cyberduck/key",
                EnumSet.of(Path.Type.file)), EnumSet.of(DescriptiveUrl.Type.http)).iterator();
        assertEquals("https://test-eu-west-1-cyberduck.s3.dualstack.eu-west-1.amazonaws.com:8443/key", http.next().getUrl());
        assertEquals("http://test-eu-west-1-cyberduck.s3.dualstack.eu-west-1.amazonaws.com/key", http.next().getUrl());
    }

    @Test
    public void testToSignedUrlAnonymous() throws Exception {
        final S3Session session = new S3Session(new Host(new S3Protocol(), new S3Protocol().getDefaultHostname(),
                new Credentials("anonymous", null)), new DisabledX509TrustManager(), new DefaultX509KeyManager()) {
            @Override
            public RequestEntityRestStorageService getClient() {
                try {
                    return this.connect(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop);
                }
                catch(BackgroundException e) {
                    fail();
                    throw new RuntimeException(e);
                }
            }
        };
        assertEquals(DescriptiveUrl.EMPTY,
                new S3UrlProvider(session, Collections.emptyMap()).toUrl(new Path("/test-eu-west-1-cyberduck/test f", EnumSet.of(Path.Type.file))).find(DescriptiveUrl.Type.signed)
        );
    }

    @Test
    public void testToSignedUrlThirdparty() throws Exception {
        final S3Session session = new S3Session(new Host(new S3Protocol(), "s.greenqloud.com",
                new Credentials("k", "s")), new DisabledX509TrustManager(), new DefaultX509KeyManager()) {
            @Override
            public RequestEntityRestStorageService getClient() {
                try {
                    return this.connect(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop);
                }
                catch(BackgroundException e) {
                    fail();
                    throw new RuntimeException(e);
                }
            }
        };
        final S3UrlProvider provider = new S3UrlProvider(session, Collections.emptyMap());
        assertNotNull(
                provider.toUrl(new Path("/test-eu-west-1-cyberduck/test", EnumSet.of(Path.Type.file))).find(DescriptiveUrl.Type.signed)
        );
    }

    @Test
    @RunOn(S3TestServer.AWS)
    public void testToSignedUrl() throws Exception {
        final S3UrlProvider provider = new S3UrlProvider(session, Collections.emptyMap());
        final Path bucket = new Path("/test-eu-west-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        new S3ObjectListService(session, new S3AccessControlListFeature(session)).list(bucket);
        assertTrue(provider.toSignedUrl(new Path(bucket, "test", EnumSet.of(Path.Type.file)), 30).getUrl().startsWith(
                "https://test-eu-west-1-cyberduck.s3.dualstack.eu-west-1.amazonaws.com/test?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Date="));
    }

    @Test
    @RunOn(S3TestServer.AWS_VIRTUALHOST)
    public void testToSignedUrlVirtualHost() throws Exception {
        final S3UrlProvider provider = new S3UrlProvider(session, Collections.emptyMap());
        final Path bucket = Home.root();
        new S3ObjectListService(session, new S3AccessControlListFeature(session)).list(bucket);
        final String url = provider.toSignedUrl(new Path(bucket, "t", EnumSet.of(Path.Type.file)), 30).getUrl();
        assertTrue(url, url.startsWith(
                "https://test-eu-central-1-cyberduck.s3.dualstack.eu-central-1.amazonaws.com/t?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Date="));
    }

    @Test
    public void testPlaceholder() {
        assertTrue(
                new S3UrlProvider(session, Collections.emptyMap()).toUrl(new Path("/test-eu-west-1-cyberduck/test", EnumSet.of(Path.Type.directory)),
                        EnumSet.of(DescriptiveUrl.Type.signed)).isEmpty());
    }
}
