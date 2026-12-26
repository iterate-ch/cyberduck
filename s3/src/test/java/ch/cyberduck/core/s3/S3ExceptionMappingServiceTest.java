package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2013 David Kocher. All rights reserved.
 * http://cyberduck.ch/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * Bug fixes, suggestions and comments should be sent to:
 * dkocher@cyberduck.ch
 */

import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.LoginFailureException;
import ch.cyberduck.core.exception.RetriableAccessDeniedException;

import org.junit.Test;

import javax.net.ssl.SSLException;
import javax.net.ssl.SSLHandshakeException;
import java.net.UnknownHostException;
import java.security.NoSuchAlgorithmException;
import java.security.cert.CertificateException;
import java.util.EnumSet;

import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.http.SdkHttpResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class S3ExceptionMappingServiceTest {

    private static SdkException failure(final int status, final String code) {
        return failure(status, code, "m");
    }

    private static SdkException failure(final int status, final String code, final String message) {
        return (SdkException) S3Exception.builder().statusCode(status).awsErrorDetails(
                AwsErrorDetails.builder().errorCode(code).errorMessage(message).build()).build();
    }

    @Test
    public void testLoginFailure() {
        assertTrue(new S3ExceptionMappingService().map(failure(401, null)) instanceof LoginFailureException);
    }

    @Test
    public void testLoginFailure403() {
        assertTrue(new S3ExceptionMappingService().map(failure(403, "AccessDenied")) instanceof AccessDeniedException);
        assertTrue(new S3ExceptionMappingService().map(failure(403, "InvalidAccessKeyId")) instanceof LoginFailureException);
        assertTrue(new S3ExceptionMappingService().map(failure(403, "SignatureDoesNotMatch")) instanceof LoginFailureException);
    }

    @Test
    public void testBadRequest() {
        assertTrue(new S3ExceptionMappingService().map(failure(400, null)) instanceof InteroperabilityException);
    }

    @Test
    public void testTooManyRequestsRetryAfter() {
        final BackgroundException failure = new S3ExceptionMappingService().map((SdkException) S3Exception.builder().statusCode(429)
                .awsErrorDetails(AwsErrorDetails.builder().errorMessage("m").sdkHttpResponse(
                        SdkHttpResponse.builder().statusCode(429).putHeader("Retry-After", "9").build()).build()).build());
        assertTrue(failure instanceof RetriableAccessDeniedException);
        assertEquals(9L, ((RetriableAccessDeniedException) failure).getDelay().getSeconds());
    }

    @Test
    public void testMapping() {
        assertEquals("Message. Please contact your web hosting service provider for assistance.", new S3ExceptionMappingService().map(SdkClientException.create("message")).getDetail());
        assertEquals("Exceeded 403 retry limit (1). Please contact your web hosting service provider for assistance.", new S3ExceptionMappingService().map(
            SdkClientException.create("Exceeded 403 retry limit (1).")).getDetail());
        assertEquals("Interoperability failure", new S3ExceptionMappingService().map(
            SdkClientException.create("Exceeded 403 retry limit (1).")).getMessage());
    }

    @Test
    public void testDNSFailure() {
        assertEquals("Custom.",
            new S3ExceptionMappingService().map("custom", SdkClientException.create("message", new UnknownHostException("h"))).getMessage());
        assertEquals("H. DNS is the network service that translates a server name to its Internet address. This error is most often caused by having no connection to the Internet or a misconfigured network. It can also be caused by an unresponsive DNS server or a firewall preventing access to the network.",
            new S3ExceptionMappingService().map("custom", SdkClientException.create("message", new UnknownHostException("h"))).getDetail());
    }

    @Test
    public void testCustomMessage() {
        assertEquals("Custom.",
            new S3ExceptionMappingService().map("custom", SdkClientException.create("message")).getMessage());
        assertEquals("Message. Please contact your web hosting service provider for assistance.",
            new S3ExceptionMappingService().map("custom", SdkClientException.create("message")).getDetail());
    }

    @Test
    public void testIAMFailure() {
        assertEquals("The IAM policy must allow the action s3:GetBucketLocation on the resource arn:aws:s3:::endpoint-9a527d70-d432-4601-b24b-735e721b82c9.",
            new S3ExceptionMappingService().map("The IAM policy must allow the action s3:GetBucketLocation on the resource arn:aws:s3:::endpoint-9a527d70-d432-4601-b24b-735e721b82c9", SdkClientException.create("message")).getMessage());
        assertEquals("Message. Please contact your web hosting service provider for assistance.",
            new S3ExceptionMappingService().map("The IAM policy must allow the action s3:GetBucketLocation on the resource arn:aws:s3:::endpoint-9a527d70-d432-4601-b24b-735e721b82c9", SdkClientException.create("message")).getDetail());
    }

    @Test
    public void testHandshakeFailure() {
        final SSLHandshakeException f = new SSLHandshakeException("f");
        f.initCause(new CertificateException("c"));
        assertEquals(ConnectionCanceledException.class, new S3ExceptionMappingService().map(
            SdkClientException.create(f.getMessage(), f)).getClass());
    }

    @Test
    public void test403NoXml() {
        assertTrue(new S3ExceptionMappingService().map((SdkException) S3Exception.builder().statusCode(403).build()) instanceof AccessDeniedException);
    }

    @Test
    public void testWrapped() {
        assertEquals("Access Denied. Please contact your web hosting service provider for assistance.", new S3ExceptionMappingService().map(SdkClientException.create("m", failure(403, "AccessDenied", "Access Denied"))).getDetail()
        );
    }

    @Test
    public void testAlgorithmFailure() {
        assertEquals("EC AlgorithmParameters not available. The connection attempt was rejected. The server may be down, or your network may not be properly configured.",
            new S3ExceptionMappingService().map(SdkClientException.create(null,
                new SSLException(
                    new RuntimeException(
                        new NoSuchAlgorithmException("EC AlgorithmParameters not available")
                    )
                ))).getDetail());
    }

    @Test
    public void testEmpty() {
        assertEquals("Listing directory / failed.",
            new S3ExceptionMappingService().map("Listing directory {0} failed", S3Exception.builder().build(), new Path("/", EnumSet.of(Path.Type.directory))).getMessage());
    }
}
