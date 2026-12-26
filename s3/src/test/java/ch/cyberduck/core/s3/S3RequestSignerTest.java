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

import ch.cyberduck.core.Host;
import ch.cyberduck.core.TestProtocol;

import org.apache.commons.io.IOUtils;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentials;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.http.SdkHttpMethod;
import software.amazon.awssdk.http.SdkHttpRequest;
import software.amazon.awssdk.http.auth.aws.signer.AwsV4FamilyHttpSigner;
import software.amazon.awssdk.http.auth.aws.signer.AwsV4HttpSigner;
import software.amazon.awssdk.http.auth.spi.signer.SignedRequest;

import static org.junit.Assert.*;

public class S3RequestSignerTest {

    private static final AwsCredentials CREDENTIALS = AwsBasicCredentials.create("AKIAIOSFODNN7EXAMPLE", "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY");
    private static final Instant DATE = Instant.parse("2013-05-24T00:00:00Z");

    private static SignedRequest sign(final AwsV4HttpSigner signer, final AwsCredentials credentials, final SdkHttpRequest request, final byte[] payload) {
        return signer.sign(r -> r.identity(credentials).request(request)
                .payload(null == payload ? null : () -> new ByteArrayInputStream(payload))
                .putProperty(AwsV4HttpSigner.SERVICE_SIGNING_NAME, "s3")
                .putProperty(AwsV4HttpSigner.REGION_NAME, "us-east-1")
                .putProperty(AwsV4HttpSigner.SIGNING_CLOCK, Clock.fixed(DATE, ZoneOffset.UTC))
                .putProperty(AwsV4HttpSigner.DOUBLE_URL_ENCODE, false)
                .putProperty(AwsV4HttpSigner.NORMALIZE_PATH, false));
    }

    private static S3RequestSigner signer() {
        return new S3RequestSigner(new Host(new S3Protocol()), S3Protocol.AuthenticationHeaderSignatureVersion.AWS4HMACSHA256);
    }

    /**
     * Example in documentation "Signature Calculations for the Authorization Header"
     */
    @Test
    public void testDocumentationGetObject() {
        final SignedRequest signed = sign(signer(), CREDENTIALS, SdkHttpRequest.builder().method(SdkHttpMethod.GET)
                .uri(URI.create("https://examplebucket.s3.amazonaws.com/test.txt")).putHeader("Range", "bytes=0-9").build(), null);
        assertEquals("AWS4-HMAC-SHA256 Credential=AKIAIOSFODNN7EXAMPLE/20130524/us-east-1/s3/aws4_request, SignedHeaders=host;range;x-amz-content-sha256;x-amz-date, " +
                "Signature=f0e8bdb87c964420e857bd35b5d6ed310bd44f0170aba48dd91039c6036bdb41", signed.request().firstMatchingHeader("Authorization").get());
    }

    /**
     * Same signature as implementation in SDK
     */
    @Test
    public void testInteroperability() {
        for(AwsCredentials credentials : Arrays.asList(CREDENTIALS, AwsSessionCredentials.create("ASIA", "secret", "token/+="))) {
            for(String uri : Arrays.asList(
                    "https://bucket.s3.eu-west-1.amazonaws.com/",
                    "https://bucket.s3.eu-west-1.amazonaws.com/a%2Bb%20c/%C3%BC/",
                    "http://localhost:9000/bucket//a/../b",
                    "https://s3.amazonaws.com/bucket?prefix=a%20b%2Fc&delimiter=%2F&encoding-type=url&max-keys=1000",
                    "https://s3.amazonaws.com/bucket?uploads&key-marker=%C3%BC&a=2&a=1&a-b=1")) {
                for(byte[] payload : new byte[][]{null, "content".getBytes(StandardCharsets.UTF_8)}) {
                    final SdkHttpRequest request = SdkHttpRequest.builder().method(null == payload ? SdkHttpMethod.GET : SdkHttpMethod.PUT).uri(URI.create(uri))
                            .putHeader("x-amz-meta-Key", " a  b ").putHeader("Content-Type", "text/plain").build();
                    final SdkHttpRequest expected = sign(AwsV4HttpSigner.create(), credentials, request, payload).request();
                    final SdkHttpRequest actual = sign(signer(), credentials, request, payload).request();
                    assertEquals(uri, expected.firstMatchingHeader("Authorization"), actual.firstMatchingHeader("Authorization"));
                }
            }
        }
    }

    @Test
    public void testPresign() {
        for(AwsCredentials credentials : Arrays.asList(CREDENTIALS, AwsSessionCredentials.create("ASIA", "secret", "token/+="))) {
            final SdkHttpRequest request = SdkHttpRequest.builder().method(SdkHttpMethod.GET).uri(URI.create("https://examplebucket.s3.amazonaws.com/a%20b")).build();
            final SdkHttpRequest expected = AwsV4HttpSigner.create().sign(r -> r.identity(credentials).request(request)
                    .putProperty(AwsV4HttpSigner.SERVICE_SIGNING_NAME, "s3")
                    .putProperty(AwsV4HttpSigner.REGION_NAME, "us-east-1")
                    .putProperty(AwsV4HttpSigner.SIGNING_CLOCK, Clock.fixed(DATE, ZoneOffset.UTC))
                    .putProperty(AwsV4HttpSigner.AUTH_LOCATION, AwsV4FamilyHttpSigner.AuthLocation.QUERY_STRING)
                    .putProperty(AwsV4HttpSigner.EXPIRATION_DURATION, Duration.ofDays(1))
                    .putProperty(AwsV4HttpSigner.PAYLOAD_SIGNING_ENABLED, false)
                    .putProperty(AwsV4HttpSigner.DOUBLE_URL_ENCODE, false)
                    .putProperty(AwsV4HttpSigner.NORMALIZE_PATH, false)).request();
            assertEquals(expected.firstMatchingRawQueryParameter("X-Amz-Signature"),
                    S3RequestSigner.presign(request, credentials, "us-east-1", DATE, Duration.ofDays(1)).firstMatchingRawQueryParameter("X-Amz-Signature"));
        }
    }

    /**
     * Example in documentation "Authenticating Requests: Using Query Parameters"
     */
    @Test
    public void testDocumentationPresign() {
        assertEquals("aeeed9bbccd4d02ee5c0109b86d86835f995330da4c265957d157751f604d404", S3RequestSigner.presign(
                SdkHttpRequest.builder().method(SdkHttpMethod.GET).uri(URI.create("https://examplebucket.s3.amazonaws.com/test.txt")).build(),
                CREDENTIALS, "us-east-1", DATE, Duration.ofSeconds(86400L)).firstMatchingRawQueryParameter("X-Amz-Signature").get());
    }

    @Test
    public void testChecksumRequired() throws Exception {
        final byte[] payload = "content".getBytes(StandardCharsets.UTF_8);
        final SignedRequest signed = signer().sign(r -> r.identity(CREDENTIALS).payload(() -> new ByteArrayInputStream(payload))
                .request(SdkHttpRequest.builder().method(SdkHttpMethod.POST).uri(URI.create("https://bucket.s3.example.net/?delete")).build())
                .putProperty(AwsV4HttpSigner.SERVICE_SIGNING_NAME, "s3")
                .putProperty(AwsV4HttpSigner.REGION_NAME, "us-east-1")
                .putProperty(AwsV4FamilyHttpSigner.CHECKSUM_ALGORITHM, software.amazon.awssdk.checksums.DefaultChecksumAlgorithm.CRC32));
        assertEquals("mgNkuembtIDdJeHwKEyFVQ==", signed.request().firstMatchingHeader("Content-MD5").get());
        assertFalse(signed.request().firstMatchingHeader("x-amz-checksum-crc32").isPresent());
        assertArrayEquals(payload, IOUtils.toByteArray(signed.payload().get().newStream()));
    }

    @Test
    public void testHeaderPrefix() {
        final SdkHttpRequest signed = sign(new S3RequestSigner(new Host(new S3Protocol()), S3Protocol.AuthenticationHeaderSignatureVersion.AWS4HMACSHA256, "x-goog-"),
                CREDENTIALS, SdkHttpRequest.builder().method(SdkHttpMethod.GET).uri(URI.create("https://storage.example.net/"))
                        .putHeader("x-amz-meta-key", "v").build(), null).request();
        assertEquals("v", signed.firstMatchingHeader("x-goog-meta-key").get());
        assertTrue(signed.firstMatchingHeader("x-goog-date").isPresent());
        assertTrue(signed.headers().keySet().stream().noneMatch(name -> name.toLowerCase().startsWith("x-amz-")));
        assertTrue(signed.firstMatchingHeader("Authorization").get().contains("SignedHeaders=host;x-goog-content-sha256;x-goog-date;x-goog-meta-key"));
    }

    /**
     * Examples in documentation "Signing and authenticating REST requests"
     */
    @Test
    public void testDocumentationAWS2() {
        assertEquals("AWS AKIAIOSFODNN7EXAMPLE:qgk2+6Sv9/oM7G3qLEjTH1a1l1g=", S3AWS2SignatureRequestInterceptor.authorize("AWS", CREDENTIALS.accessKeyId(), CREDENTIALS.secretAccessKey(),
                S3AWS2SignatureRequestInterceptor.toCanonicalString("GET", "/awsexamplebucket1/photos/puppy.jpg", null,
                        Collections.singletonMap("date", "Tue, 27 Mar 2007 19:36:42 +0000"), null, "x-amz-")));
        assertEquals("AWS AKIAIOSFODNN7EXAMPLE:c2WLPFtWHVgbEmeEG93a4cG37dM=", S3AWS2SignatureRequestInterceptor.authorize("AWS", CREDENTIALS.accessKeyId(), CREDENTIALS.secretAccessKey(),
                S3AWS2SignatureRequestInterceptor.toCanonicalString("GET", "/johnsmith/", "acl",
                        Collections.singletonMap("date", "Tue, 27 Mar 2007 19:44:46 +0000"), null, "x-amz-")));
    }

    @Test
    public void testFindBucketInHostname() {
        assertEquals("bucketname", S3EndpointResolver.findBucketInHostname(new Host(new S3Protocol(), "bucketname.s3.amazonaws.com")));
        assertNull(S3EndpointResolver.findBucketInHostname(new Host(new TestProtocol(), "bucketname.s3.amazonaws.com")));
        assertEquals("bucketname", S3EndpointResolver.findBucketInHostname(new Host(new S3Protocol(), "BucketName.S3.amazonaws.com")));
        assertNull(S3EndpointResolver.findBucketInHostname(new Host(new S3Protocol(), "S3.amazonaws.com")));
        assertEquals("bucketname", S3EndpointResolver.findBucketInHostname(new Host(new S3Protocol(), "bucketname.s3-us-west-2.amazonaws.com")));
        assertEquals("bucketname", S3EndpointResolver.findBucketInHostname(new Host(new S3Protocol(), "bucketname.s3.us-east-1.amazonaws.com")));
        assertNull(S3EndpointResolver.findBucketInHostname(new Host(new S3Protocol(), "s3.us-east-1.amazonaws.com")));
        assertNull(S3EndpointResolver.findBucketInHostname(new Host(new S3Protocol(), "s3-fips.us-east-1.amazonaws.com")));
    }
}
