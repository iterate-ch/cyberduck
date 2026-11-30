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
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.RetriableAccessDeniedException;
import ch.cyberduck.core.features.Encryption;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;

import org.apache.http.HttpResponse;
import org.jets3t.service.ServiceException;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

import static org.junit.Assert.*;

public class S3BucketEncryptionServiceTest {

    private final S3BucketEncryptionService service = new S3BucketEncryptionService(
            new S3Session(new Host(new S3Protocol()), new DisabledX509TrustManager(), new DefaultX509KeyManager()));

    private Optional<Encryption.Algorithm> parse(final String xml) throws Exception {
        return service.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    public void testParseKmsCustomerManagedKey() throws Exception {
        final Optional<Encryption.Algorithm> algorithm = this.parse(
                "<ServerSideEncryptionConfiguration xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\">" +
                        "<Rule><ApplyServerSideEncryptionByDefault>" +
                        "<SSEAlgorithm>aws:kms</SSEAlgorithm>" +
                        "<KMSMasterKeyID>arn:aws:kms:eu-west-1:930717317329:key/015fa0af-f95e-483e-8fb6-abffb46fb783</KMSMasterKeyID>" +
                        "</ApplyServerSideEncryptionByDefault>" +
                        "<BucketKeyEnabled>true</BucketKeyEnabled></Rule>" +
                        "</ServerSideEncryptionConfiguration>");
        assertTrue(algorithm.isPresent());
        assertEquals("aws:kms", algorithm.get().algorithm);
        assertEquals("arn:aws:kms:eu-west-1:930717317329:key/015fa0af-f95e-483e-8fb6-abffb46fb783", algorithm.get().key);
        assertTrue(S3BucketEncryptionService.isKms(algorithm.get()));
    }

    @Test
    public void testParseKmsManagedKey() throws Exception {
        final Optional<Encryption.Algorithm> algorithm = this.parse(
                "<ServerSideEncryptionConfiguration>" +
                        "<Rule><ApplyServerSideEncryptionByDefault>" +
                        "<SSEAlgorithm>aws:kms</SSEAlgorithm>" +
                        "</ApplyServerSideEncryptionByDefault>" +
                        "<BucketKeyEnabled>false</BucketKeyEnabled></Rule>" +
                        "</ServerSideEncryptionConfiguration>");
        assertTrue(algorithm.isPresent());
        assertEquals("aws:kms", algorithm.get().algorithm);
        assertNull(algorithm.get().key);
        assertTrue(S3BucketEncryptionService.isKms(algorithm.get()));
    }

    @Test
    public void testParseDsseKms() throws Exception {
        final Optional<Encryption.Algorithm> algorithm = this.parse(
                "<ServerSideEncryptionConfiguration>" +
                        "<Rule><ApplyServerSideEncryptionByDefault>" +
                        "<SSEAlgorithm>aws:kms:dsse</SSEAlgorithm>" +
                        "<KMSMasterKeyID>alias/key</KMSMasterKeyID>" +
                        "</ApplyServerSideEncryptionByDefault></Rule>" +
                        "</ServerSideEncryptionConfiguration>");
        assertTrue(algorithm.isPresent());
        assertEquals("aws:kms:dsse", algorithm.get().algorithm);
        assertEquals("alias/key", algorithm.get().key);
        assertTrue(S3BucketEncryptionService.isKms(algorithm.get()));
    }

    @Test
    public void testParseSseS3() throws Exception {
        final Optional<Encryption.Algorithm> algorithm = this.parse(
                "<ServerSideEncryptionConfiguration>" +
                        "<Rule><ApplyServerSideEncryptionByDefault>" +
                        "<SSEAlgorithm>AES256</SSEAlgorithm>" +
                        "</ApplyServerSideEncryptionByDefault>" +
                        "<BucketKeyEnabled>false</BucketKeyEnabled></Rule>" +
                        "</ServerSideEncryptionConfiguration>");
        assertTrue(algorithm.isPresent());
        assertEquals("AES256", algorithm.get().algorithm);
        assertFalse(S3BucketEncryptionService.isKms(algorithm.get()));
    }

    @Test
    public void testParseNoRule() throws Exception {
        assertFalse(this.parse("<ServerSideEncryptionConfiguration/>").isPresent());
    }

    @Test
    public void testRoot() throws Exception {
        assertFalse(service.getDefault(new Path("/", EnumSet.of(Path.Type.directory, Path.Type.volume))).isPresent());
    }

    @Test
    public void testBucketInHostname() throws Exception {
        final List<Path> lookups = new ArrayList<>();
        final S3BucketEncryptionService service = new S3BucketEncryptionService(new S3Session(
                new Host(new S3Protocol(), "bucket.s3.amazonaws.com"), new DisabledX509TrustManager(), new DefaultX509KeyManager())) {
            @Override
            protected Optional<Encryption.Algorithm> lookup(final Path bucket) {
                lookups.add(bucket);
                return Optional.of(new Encryption.Algorithm("aws:kms", null));
            }
        };
        assertTrue(service.getDefault(new Path("/f", EnumSet.of(Path.Type.file))).isPresent());
        assertEquals(1, lookups.size());
        assertTrue(lookups.get(0).isRoot());
    }

    @Test
    public void testCache() throws Exception {
        final List<Path> lookups = new ArrayList<>();
        final S3BucketEncryptionService service = new S3BucketEncryptionService(new S3Session(
                new Host(new S3Protocol()), new DisabledX509TrustManager(), new DefaultX509KeyManager())) {
            @Override
            protected Optional<Encryption.Algorithm> lookup(final Path bucket) {
                lookups.add(bucket);
                return Optional.empty();
            }
        };
        final Path bucket = new Path("bucket", EnumSet.of(Path.Type.directory, Path.Type.volume));
        assertFalse(service.getDefault(new Path(bucket, "a", EnumSet.of(Path.Type.file))).isPresent());
        assertFalse(service.getDefault(new Path(bucket, "b", EnumSet.of(Path.Type.file))).isPresent());
        // Missing configuration is cached
        assertEquals(1, lookups.size());
        assertEquals(bucket, lookups.get(0));
    }

    private static ServiceException failure(final int code, final String error) {
        final ServiceException f = new ServiceException("m", "<null/>");
        f.setResponseCode(code);
        f.setErrorMessage("m");
        f.setErrorCode(error);
        return f;
    }

    /**
     * @param failures Failure returned for each request in order
     */
    private static S3BucketEncryptionService failing(final List<Path> requests, final ServiceException... failures) {
        final Iterator<ServiceException> iterator = Arrays.asList(failures).iterator();
        return new S3BucketEncryptionService(new S3Session(
                new Host(new S3Protocol()), new DisabledX509TrustManager(), new DefaultX509KeyManager())) {
            @Override
            protected HttpResponse request(final Path bucket) throws ServiceException {
                requests.add(bucket);
                throw iterator.next();
            }
        };
    }

    @Test
    public void testServerErrorNotCached() throws Exception {
        final List<Path> requests = new ArrayList<>();
        final S3BucketEncryptionService service = failing(requests,
                failure(503, "SlowDown"), failure(404, "ServerSideEncryptionConfigurationNotFoundError"));
        final Path bucket = new Path("bucket", EnumSet.of(Path.Type.directory, Path.Type.volume));
        try {
            service.getDefault(bucket);
            fail();
        }
        catch(RetriableAccessDeniedException e) {
            // Expected
        }
        // Lookup is repeated after server error
        assertFalse(service.getDefault(bucket).isPresent());
        assertEquals(2, requests.size());
    }

    @Test
    public void testNotFoundCached() throws Exception {
        final List<Path> requests = new ArrayList<>();
        final S3BucketEncryptionService service = failing(requests, failure(404, "ServerSideEncryptionConfigurationNotFoundError"));
        final Path bucket = new Path("bucket", EnumSet.of(Path.Type.directory, Path.Type.volume));
        assertFalse(service.getDefault(bucket).isPresent());
        assertFalse(service.getDefault(bucket).isPresent());
        assertEquals(1, requests.size());
    }

    @Test
    public void testAccessDeniedCached() throws Exception {
        final List<Path> requests = new ArrayList<>();
        final S3BucketEncryptionService service = failing(requests, failure(403, "AccessDenied"));
        final Path bucket = new Path("bucket", EnumSet.of(Path.Type.directory, Path.Type.volume));
        assertFalse(service.getDefault(bucket).isPresent());
        assertFalse(service.getDefault(bucket).isPresent());
        assertEquals(1, requests.size());
    }
}
