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

import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.TemporaryAccessTokens;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.LoginFailureException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Home;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.io.HashAlgorithm;
import ch.cyberduck.core.io.StatusOutputStream;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.logging.LoggingConfiguration;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.RandomUtils;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.CompleteMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import static org.junit.Assert.*;

public class S3RequestTest {

    private static final Path CONTAINER = new Path("bucket", EnumSet.of(Path.Type.directory, Path.Type.volume));
    private static final Path FILE = new Path(CONTAINER, "key", EnumSet.of(Path.Type.file));

    private S3RequestRecorder server;

    @Before
    public void start() throws Exception {
        server = new S3RequestRecorder();
    }

    @After
    public void stop() {
        server.close();
    }

    private static void head(final S3Session session, final Path file) throws BackgroundException {
        new S3AttributesFinderFeature(session, new S3AccessControlListFeature(session)).find(file);
    }

    private static HeadObjectResponse put(final S3Session session, final Path file, final byte[] content, final TransferStatus status) throws Exception {
        final StatusOutputStream<HeadObjectResponse> out = new S3WriteFeature(session, new S3AccessControlListFeature(session)).write(
                file, status.setLength(content.length), ConnectionCallback.noop);
        out.write(content);
        out.close();
        return out.getStatus();
    }

    private static final class HttpProtocol extends S3Protocol {
        private final String context;
        private final int port;

        private HttpProtocol(final String context, final int port) {
            this.context = context;
            this.port = port;
        }

        @Override
        public ch.cyberduck.core.Scheme getScheme() {
            return ch.cyberduck.core.Scheme.http;
        }

        @Override
        public int getDefaultPort() {
            return port;
        }

        @Override
        public String getContext() {
            return context;
        }
    }

    @Test
    public void testVirtualHostStyleRegion() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.amazonaws.com", Collections.emptyMap());
        session.getRegionCache().put("bucket", "eu-west-1");
        head(session, FILE);
        assertEquals("https://bucket.s3.dualstack.eu-west-1.amazonaws.com:443", server.targets.get(0));
        final S3RequestRecorder.Request request = server.requests.get(0);
        assertEquals("HEAD", request.method);
        assertEquals("/key", request.uri);
        assertEquals("bucket.s3.dualstack.eu-west-1.amazonaws.com", request.header("host"));
        assertTrue(request.header("authorization"), request.header("authorization").contains("/eu-west-1/s3/aws4_request"));
    }

    @Test
    public void testLocationLookup() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.amazonaws.com", Collections.emptyMap());
        server.respond(200, "<LocationConstraint xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\">eu-central-1</LocationConstraint>");
        head(session, FILE);
        assertEquals("bucket.s3.amazonaws.com", server.requests.get(0).header("host"));
        assertTrue(server.requests.get(0).uri, server.requests.get(0).uri.startsWith("/?location"));
        assertEquals("bucket.s3.dualstack.eu-central-1.amazonaws.com", server.requests.get(1).header("host"));
        assertEquals("eu-central-1", session.getRegionCache().get("bucket"));
    }

    @Test
    public void testPathStyle() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.amazonaws.com", Collections.singletonMap("s3.bucket.virtualhost.disable", "true"));
        head(session, FILE);
        assertEquals("s3.amazonaws.com", server.last().header("host"));
        assertEquals("/bucket/key", server.last().uri);
    }

    @Test
    public void testPathStyleIPv4() throws Exception {
        final S3Session session = server.open(new HttpProtocol(null, 9000), "127.0.0.1", Collections.emptyMap());
        head(session, FILE);
        assertEquals("http://127.0.0.1:9000", server.targets.get(0));
        assertEquals("127.0.0.1:9000", server.last().header("host"));
        assertEquals("/bucket/key", server.last().uri);
    }

    @Test
    public void testPathStyleBucketNameNotDnsCompatible() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        head(session, new Path(new Path("My_Bucket", EnumSet.of(Path.Type.directory, Path.Type.volume)), "key", EnumSet.of(Path.Type.file)));
        assertEquals("s3.example.net", server.last().header("host"));
        assertEquals("/My_Bucket/key", server.last().uri);
    }

    @Test
    public void testCustomEndpointVirtualHostStyle() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        head(session, FILE);
        assertEquals("bucket.s3.example.net", server.last().header("host"));
        assertEquals("/key", server.last().uri);
        assertTrue(server.last().header("authorization").contains("/us-east-1/s3/aws4_request"));
    }

    @Test
    public void testContextPath() throws Exception {
        final S3Session session = server.open(new HttpProtocol("/services/s3", 8080), "storage.example.net",
                Collections.singletonMap("s3.bucket.virtualhost.disable", "true"));
        head(session, FILE);
        assertEquals("http://storage.example.net:8080", server.targets.get(0));
        assertEquals("/services/s3/bucket/key", server.last().uri);
        server.respond(200, "<ListAllMyBucketsResult xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\"><Buckets><Bucket><Name>a</Name></Bucket></Buckets></ListAllMyBucketsResult>");
        final AttributedList<Path> buckets = new S3BucketListService(session).list(new Path("/", EnumSet.of(Path.Type.directory, Path.Type.volume)), new DisabledListProgressListener());
        assertEquals(1, buckets.size());
        assertEquals("/services/s3/", server.last().uri.replaceAll("\\?.*", ""));
    }

    @Test
    public void testBucketInHostname() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "bucket.s3.amazonaws.com", Collections.emptyMap());
        head(session, new Path("/d/key", EnumSet.of(Path.Type.file)));
        assertEquals("bucket.s3.amazonaws.com", server.last().header("host"));
        assertEquals("/d/key", server.last().uri);
    }

    @Test
    public void testCustomDomain() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "cdn.example.net", Collections.emptyMap());
        head(session, new Path("/key", EnumSet.of(Path.Type.file)));
        assertEquals("cdn.example.net", server.last().header("host"));
        assertEquals("/key", server.last().uri);
    }

    @Test
    public void testTransferAcceleration() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.amazonaws.com", Collections.singletonMap("s3.transferacceleration.bucket.enable", "true"));
        session.getRegionCache().put("bucket", "eu-west-1");
        head(session, FILE);
        assertEquals("bucket.s3-accelerate.dualstack.amazonaws.com", server.last().header("host"));
        assertTrue(server.last().header("authorization").contains("/eu-west-1/s3/aws4_request"));
    }

    @Test
    public void testKeyEncoding() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        final Map<String, String> keys = new HashMap<>();
        keys.put("a+b", "/a%2Bb");
        keys.put("a b", "/a%20b");
        keys.put("\u00fc", "/%C3%BC");
        keys.put("d/a", "/d/a");
        keys.put("%2F?#", "/%252F%3F%23");
        keys.put("(a)*!'~", "/%28a%29%2A%21%27~");
        for(Map.Entry<String, String> key : keys.entrySet()) {
            head(session, new Path(CONTAINER, key.getKey(), EnumSet.of(Path.Type.file)));
            assertEquals(key.getValue(), server.last().uri);
        }
    }

    @Test
    public void testPlaceholder() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.singletonMap("s3.bucket.virtualhost.disable", "true"));
        new S3DirectoryFeature(session).mkdir(new S3WriteFeature(session, new S3AccessControlListFeature(session)),
                new Path(CONTAINER, "d", EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertEquals("PUT", server.last().method);
        assertEquals("/bucket/d/", server.last().uri);
        assertEquals("0", server.last().header("content-length"));
    }

    @Test
    public void testPut() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        server.respond(200, null).header("ETag", "\"e\"").header("x-amz-version-id", "v");
        final byte[] content = RandomUtils.nextBytes(100000);
        final HeadObjectResponse reply = put(session, FILE, content, new TransferStatus().setMime("text/plain")
                .setMetadata(Collections.singletonMap("Key", "value")));
        assertEquals("v", reply.versionId());
        assertEquals("\"e\"", reply.eTag());
        assertEquals(1, server.requests.size());
        final S3RequestRecorder.Request request = server.last();
        assertArrayEquals(content, request.body);
        assertEquals("100000", request.header("content-length"));
        assertEquals("text/plain", request.header("content-type"));
        assertEquals("value", request.header("x-amz-meta-key"));
        assertEquals("UNSIGNED-PAYLOAD", request.header("x-amz-content-sha256"));
        assertNull(request.header("transfer-encoding"));
        assertNull(request.header("content-encoding"));
        assertNoSdkHeaders(request);
    }

    private static void assertNoSdkHeaders(final S3RequestRecorder.Request request) {
        for(String header : request.headers.keySet()) {
            assertFalse(request.toString(), header.startsWith("amz-sdk"));
            assertFalse(request.toString(), header.startsWith("x-amz-checksum"));
            assertFalse(request.toString(), header.startsWith("x-amz-sdk"));
            assertFalse(request.toString(), header.startsWith("x-amz-trailer"));
            assertFalse(request.toString(), header.startsWith("x-amz-decoded"));
            assertFalse(request.toString(), header.startsWith("x-cyberduck"));
        }
        assertTrue(request.header("user-agent"), request.header("user-agent").startsWith("Cyberduck"));
    }

    @Test
    public void testPutChecksum() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        final byte[] content = "content".getBytes(StandardCharsets.UTF_8);
        put(session, FILE, content, new TransferStatus().setChecksum(new Checksum(HashAlgorithm.sha256, DigestUtils.sha256Hex(content), "b64=")));
        assertEquals(DigestUtils.sha256Hex(content), server.last().header("x-amz-content-sha256"));
        assertEquals("b64=", server.last().header("x-amz-checksum-sha256"));
        assertNull(server.last().header("x-amz-sdk-checksum-algorithm"));
    }

    @Test
    public void testDeleteMultiple() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        server.respond(200, "<VersioningConfiguration/>");
        server.respond(200, "<DeleteResult xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\"/>");
        new S3MultipleDeleteFeature(session, new S3AccessControlListFeature(session)).delete(Arrays.asList(FILE,
                new Path(CONTAINER, "k&2", EnumSet.of(Path.Type.file))), LoginCallback.noop, new Delete.DisabledCallback());
        final S3RequestRecorder.Request request = server.last();
        assertEquals("POST", request.method);
        assertTrue(request.uri, request.uri.startsWith("/?delete"));
        assertNotNull(request.header("content-md5"));
        assertEquals(DigestUtils.sha256Hex(request.body), request.header("x-amz-content-sha256"));
        final String body = new String(request.body, StandardCharsets.UTF_8);
        assertTrue(body, body.contains("<Key>k&amp;2</Key>"));
        assertTrue(body, body.contains("<Quiet>true</Quiet>"));
        assertNoSdkHeaders(request);
    }

    @Test
    public void testDeleteMultipleFailure() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        server.respond(200, "<VersioningConfiguration/>");
        server.respond(200, "<DeleteResult xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\"><Error><Key>key</Key><Code>AccessDenied</Code><Message>Access Denied</Message></Error></DeleteResult>");
        try {
            new S3MultipleDeleteFeature(session, new S3AccessControlListFeature(session)).delete(Arrays.asList(FILE, new Path(CONTAINER, "k", EnumSet.of(Path.Type.file))),
                    LoginCallback.noop, new Delete.DisabledCallback());
            fail();
        }
        catch(BackgroundException e) {
            assertTrue(e.getDetail(), e.getDetail().contains("Access Denied"));
        }
    }

    @Test
    public void testSignatureAWS2() throws Exception {
        final S3Session session = server.open(new S3Protocol() {
            @Override
            public String getAuthorization() {
                return AuthenticationHeaderSignatureVersion.AWS2.name();
            }
        }, "s3.example.net", Collections.emptyMap());
        put(session, FILE, new byte[]{1}, new TransferStatus());
        final S3RequestRecorder.Request request = server.last();
        assertTrue(request.header("authorization"), request.header("authorization").startsWith(String.format("AWS %s:", S3RequestRecorder.ACCESS_KEY)));
        assertNull(request.header("x-amz-content-sha256"));
        final Map<String, String> headers = new HashMap<>(request.headers);
        headers.remove("authorization");
        // Bucket name in hostname is part of signature
        assertEquals(request.header("authorization"), S3AWS2SignatureRequestInterceptor.authorize("AWS", S3RequestRecorder.ACCESS_KEY, S3RequestRecorder.SECRET_KEY,
                S3AWS2SignatureRequestInterceptor.toCanonicalString("PUT", "/bucket/key", null, headers, null, "x-amz-")));
    }

    @Test
    public void testRepeatBufferedContent() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.amazonaws.com", Collections.emptyMap());
        session.getRegionCache().put("bucket", "us-east-1");
        server.respond(301, null).header("x-amz-bucket-region", "eu-west-1");
        put(session, FILE, new byte[]{1, 2, 3}, new TransferStatus());
        assertEquals(2, server.requests.size());
        assertArrayEquals(new byte[]{1, 2, 3}, server.last().body);
    }

    @Test
    public void testSessionToken() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", new Credentials().setTokens(
                new TemporaryAccessTokens("ASIA", "secret", "token", Long.MAX_VALUE)), Collections.emptyMap());
        head(session, FILE);
        assertEquals("token", server.last().header("x-amz-security-token"));
        assertTrue(server.last().header("authorization").contains("x-amz-security-token"));
    }

    @Test
    public void testAnonymous() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", new Credentials("anonymous", ""), Collections.emptyMap());
        head(session, FILE);
        assertNull(server.last().header("authorization"));
    }

    @Test
    public void testRedirectRegion() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.amazonaws.com", Collections.emptyMap());
        session.getRegionCache().put("bucket", "us-east-1");
        server.respond(301, null).header("x-amz-bucket-region", "eu-west-1");
        head(session, FILE);
        assertEquals(2, server.requests.size());
        assertEquals("bucket.s3.dualstack.eu-west-1.amazonaws.com", server.last().header("host"));
        assertTrue(server.last().header("authorization").contains("/eu-west-1/s3/aws4_request"));
        assertEquals("eu-west-1", session.getRegionCache().get("bucket"));
    }

    @Test
    public void testAuthorizationHeaderMalformed() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        server.respond(400, "<Error><Code>AuthorizationHeaderMalformed</Code><Message>The authorization header is malformed</Message><Region>eu-west-1</Region></Error>");
        put(session, FILE, new byte[0], new TransferStatus());
        assertTrue(server.last().header("authorization").contains("/eu-west-1/s3/aws4_request"));
    }

    @Test
    public void testNoRecoveryWithContentConsumed() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.amazonaws.com", Collections.singletonMap("http.request.entity.buffer.limit", "1024"));
        session.getRegionCache().put("bucket", "us-east-1");
        server.respond(301, "<Error><Code>PermanentRedirect</Code><Message>m</Message></Error>").header("x-amz-bucket-region", "eu-west-1");
        try {
            // Not buffered
            put(session, FILE, new byte[1024], new TransferStatus());
        }
        catch(IOException | BackgroundException e) {
            // Expected
        }
        assertEquals(1, server.requests.size());
        // Used for next request
        assertEquals("eu-west-1", session.getRegionCache().get("bucket"));
    }

    @Test
    public void testLoginFailure() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        server.respond(403, "<Error><Code>InvalidAccessKeyId</Code><Message>m</Message></Error>");
        assertThrows(LoginFailureException.class, () -> new S3BucketListService(session).list(
                new Path("/", EnumSet.of(Path.Type.directory, Path.Type.volume)), new DisabledListProgressListener()));
        assertEquals(1, server.requests.size());
    }

    @Test
    public void testListKeysEncoded() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.singletonMap("s3.upload.multipart.lookup", "false"));
        server.respond(200, "<ListBucketResult xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\"><Name>bucket</Name><Prefix/><Marker/><MaxKeys>1000</MaxKeys>" +
                "<Delimiter>%2F</Delimiter><EncodingType>url</EncodingType><IsTruncated>false</IsTruncated>" +
                "<Contents><Key>a%2Bb+c%C3%BC</Key><LastModified>2022-05-12T13:40:17.541Z</LastModified><ETag>\"3fcf1189802cc75006100190372048ad\"</ETag><Size>187976</Size><StorageClass>STANDARD</StorageClass></Contents>" +
                "<CommonPrefixes><Prefix>d+e/</Prefix></CommonPrefixes></ListBucketResult>");
        final AttributedList<Path> list = new S3ObjectListService(session, new S3AccessControlListFeature(session)).list(CONTAINER, new DisabledListProgressListener());
        assertEquals(2, list.size());
        final Path file = list.find(f -> f.isFile());
        assertEquals("a+b c\u00fc", file.getName());
        assertEquals(187976L, file.attributes().getSize());
        assertEquals("3fcf1189802cc75006100190372048ad", file.attributes().getChecksum().hash);
        assertEquals("d e", list.find(f -> f.isDirectory()).getName());
    }

    @Test
    public void testListInvalidResponse() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        server.respond(200, "<?xml version='1.0' encoding='UTF-8'?>\n<ListBucketResult xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\">\n   </></ListBucketResult>");
        assertThrows(InteroperabilityException.class, () -> new S3ObjectListService(session, new S3AccessControlListFeature(session)).list(CONTAINER, new DisabledListProgressListener()));
    }

    /**
     * External entities must not be resolved
     */
    @Test
    public void testListExternalEntity() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        try(S3RequestRecorder external = new S3RequestRecorder()) {
            server.respond(200, "<?xml version='1.0' encoding='UTF-8'?>\n" +
                    String.format("<!DOCTYPE ListBucketResult [<!ENTITY %% dtd SYSTEM \"http://127.0.0.1:%d/exfil.dtd\"> %%dtd;]>\n", external.getPort()) +
                    "<ListBucketResult xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\"></ListBucketResult>");
            try {
                new S3ObjectListService(session, new S3AccessControlListFeature(session)).list(CONTAINER, new DisabledListProgressListener());
            }
            catch(BackgroundException e) {
                // Expected
            }
            assertTrue(external.requests.isEmpty());
        }
    }

    @Test
    public void testExpectContinue() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", new HashMap<String, String>() {{
            put("s3.upload.expect-continue", "true");
            put("http.request.entity.buffer.limit", "1024");
        }});
        final byte[] content = RandomUtils.nextBytes(3 * 1024 * 1024);
        put(session, FILE, content, new TransferStatus());
        assertEquals("100-continue", String.valueOf(server.last().header("expect")).toLowerCase());
        assertArrayEquals(content, server.last().body);
    }

    /**
     * Copy and complete multipart upload can fail after the initial 200 OK response has been sent
     */
    @Test
    public void testErrorInSuccessfulResponse() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        server.respond(200, "<Error><Code>AccessDenied</Code><Message>Access Denied</Message></Error>");
        final BackgroundException copy = assertThrows(BackgroundException.class, () -> new S3CopyFeature(session, new S3AccessControlListFeature(session)).copy(FILE,
                PutObjectRequest.builder().bucket("bucket").key("t").build(), new TransferStatus(), StreamListener.noop));
        assertTrue(copy.toString(), copy.getDetail().contains("Access Denied"));
        server.respond(200, "<Error><Code>InternalError</Code><Message>We encountered an internal error</Message></Error>");
        final SdkException complete = assertThrows(SdkException.class, () -> session.getClient().completeMultipartUpload(
                CompleteMultipartUploadRequest.builder().bucket("bucket").key("t").uploadId("u").build()));
        assertTrue(new S3ExceptionMappingService().map(complete).getDetail().contains("We encountered an internal error"));
    }

    /**
     * Server not available is handled in HTTP client
     */
    @Test
    public void testRepeatServiceUnavailable() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        server.respond(503, "<Error><Code>SlowDown</Code><Message>m</Message></Error>").header("Retry-After", "1");
        put(session, FILE, new byte[]{1, 2, 3}, new TransferStatus());
        assertEquals(2, server.requests.size());
        assertArrayEquals(new byte[]{1, 2, 3}, server.last().body);
    }

    @Test
    public void testCopySource() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        server.respond(200, "<CopyObjectResult><ETag>\"e\"</ETag></CopyObjectResult>");
        final Path source = new Path(CONTAINER, "d/a+b \u00fc", EnumSet.of(Path.Type.file));
        source.attributes().setVersionId("v");
        assertEquals("\"e\"", new S3CopyFeature(session, new S3AccessControlListFeature(session)).copy(source,
                PutObjectRequest.builder().bucket("bucket").key("t").build(), new TransferStatus(), StreamListener.noop).etag);
        assertEquals("bucket/d/a%2Bb%20%C3%BC?versionId=v", server.last().header("x-amz-copy-source").replaceFirst("^/", ""));
        assertEquals("COPY", server.last().header("x-amz-metadata-directive"));
    }

    @Test
    public void testLoggingTargetAclDisabled() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "s3.example.net", Collections.emptyMap());
        server.respond(200, "<AccessControlPolicy><Owner><ID>o</ID></Owner><AccessControlList/></AccessControlPolicy>");
        server.respond(400, "<Error><Code>AccessControlListNotSupported</Code><Message>The bucket does not allow ACLs</Message></Error>");
        new S3LoggingFeature(session).setConfiguration(CONTAINER, new LoggingConfiguration(true, "logs"));
        assertEquals(3, server.requests.size());
        assertTrue(new String(server.requests.get(1).body, StandardCharsets.UTF_8).contains("http://acs.amazonaws.com/groups/s3/LogDelivery"));
        assertEquals("/?logging", server.last().uri.replaceAll("=$", ""));
        assertTrue(new String(server.last().body, StandardCharsets.UTF_8).contains("<TargetBucket>logs</TargetBucket>"));
    }

    @Test
    public void testRegionCacheBucketInHostname() throws Exception {
        final S3Session session = server.open(new S3Protocol(), "bucket.s3.amazonaws.com", Collections.emptyMap());
        server.respond(200, "<LocationConstraint xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\">eu-central-1</LocationConstraint>");
        final S3LocationFeature feature = new S3LocationFeature(session, session.getRegionCache());
        assertEquals("eu-central-1", feature.getLocation(Home.root()).getIdentifier());
        assertEquals("eu-central-1", session.getRegionCache().get(""));
        assertEquals("eu-central-1", session.getRegionCache().get("bucket"));
        // No additional request
        assertEquals("eu-central-1", feature.getLocation(Home.root()).getIdentifier());
        assertEquals(1, server.requests.size());
    }
}
