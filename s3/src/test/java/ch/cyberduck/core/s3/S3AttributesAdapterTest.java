package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2022 iterate GmbH. All rights reserved.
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
import ch.cyberduck.core.features.Metadata;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.io.HashAlgorithm;

import org.junit.Test;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import software.amazon.awssdk.http.SdkHttpResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class S3AttributesAdapterTest {

    @Test
    public void testMtime() {
        final HeadObjectResponse object = HeadObjectResponse.builder().eTag("a43c1b0aa53a0c908810c06ab1ff3967").metadata(Collections.singletonMap("Mtime", "1647683127.160620746")).build();
        assertEquals(1647683127000L, new S3AttributesAdapter(new Host(new S3Protocol())).toAttributes(object).getModificationDate());
    }

    @Test
    public void testLastModified() {
        final HeadObjectResponse object = HeadObjectResponse.builder().lastModified(Instant.ofEpochMilli(1647683127000L)).build();
        assertEquals(1647683127000L, new S3AttributesAdapter(new Host(new S3Protocol())).toAttributes(object).getModificationDate());
    }

    @Test
    public void testMtimeInvalid() {
        final HeadObjectResponse object = HeadObjectResponse.builder().metadata(Collections.singletonMap("Mtime", "Invalid")).build();
        assertEquals(-1, new S3AttributesAdapter(new Host(new S3Protocol())).toAttributes(object).getModificationDate());
    }

    @Test
    public void testChecksumPlaintext() {
        final HeadObjectResponse object = HeadObjectResponse.builder().eTag("\"a43c1b0aa53a0c908810c06ab1ff3967\"").build();
        assertEquals(new Checksum(HashAlgorithm.md5, "a43c1b0aa53a0c908810c06ab1ff3967"),
                new S3AttributesAdapter(new Host(new S3Protocol())).toAttributes(object).getChecksum());
    }

    @Test
    public void testChecksumSSES3() {
        // ETag is the MD5 of the object data with SSE-S3
        final HeadObjectResponse object = HeadObjectResponse.builder().eTag("\"a43c1b0aa53a0c908810c06ab1ff3967\"").serverSideEncryption("AES256").build();
        assertEquals(new Checksum(HashAlgorithm.md5, "a43c1b0aa53a0c908810c06ab1ff3967"),
                new S3AttributesAdapter(new Host(new S3Protocol())).toAttributes(object).getChecksum());
    }

    @Test
    public void testChecksumSSEKMS() {
        // ETag is not the MD5 of the object data with SSE-KMS
        final HeadObjectResponse object = HeadObjectResponse.builder().eTag("\"a43c1b0aa53a0c908810c06ab1ff3967\"").serverSideEncryption("aws:kms").build();
        assertEquals(Checksum.NONE, new S3AttributesAdapter(new Host(new S3Protocol())).toAttributes(object).getChecksum());
    }

    @Test
    public void testMetadataEmpty() {
        assertTrue(S3AttributesAdapter.metadata(HeadObjectResponse.builder().build()).isEmpty());
    }

    @Test
    public void testMetadataUserDefined() {
        final Map<String, String> user = new HashMap<>();
        user.put("my-key", "value");
        user.put("Another", "other");
        final HeadObjectResponse object = HeadObjectResponse.builder().metadata(user).build();
        final Map<String, String> metadata = S3AttributesAdapter.metadata(object);
        assertEquals(2, metadata.size());
        assertEquals("value", metadata.get("my-key"));
        assertEquals("other", metadata.get("Another"));
    }

    @Test
    public void testMetadataHttpHeaderNamesNormalized() {
        final HeadObjectResponse object = HeadObjectResponse.builder().contentType("text/plain").cacheControl("no-cache").build();
        final Map<String, String> metadata = S3AttributesAdapter.metadata(object);
        assertEquals("text/plain", metadata.get("Content-Type"));
        assertEquals("no-cache", metadata.get("Cache-Control"));
        assertFalse(metadata.containsKey("content-type"));
        assertFalse(metadata.containsKey("CACHE-CONTROL"));
    }

    @Test
    public void testMetadataCustomKeyCaseUnchanged() {
        final HeadObjectResponse object = HeadObjectResponse.builder().metadata(Collections.singletonMap("My-Custom-Key", "value")).build();
        assertEquals("value", S3AttributesAdapter.metadata(object).get("My-Custom-Key"));
    }

    @Test
    public void testMetadataFilterManagedHeaders() {
        final HeadObjectResponse object = HeadObjectResponse.builder().storageClass("STANDARD").serverSideEncryption("AES256").expiration("never").checksumSHA256("abc").versionId("1").metadata(Collections.singletonMap("keep", "me")).build();
        final Map<String, String> metadata = S3AttributesAdapter.metadata(object);
        assertEquals(1, metadata.size());
        assertEquals("me", metadata.get("keep"));
    }

    @Test
    public void testMetadataNotRetrieved() {
        // Object from listing without metadata
        final HeadObjectResponse object = HeadObjectResponse.builder().build();
        assertSame(Metadata.EMPTY, new S3AttributesAdapter(new Host(new S3Protocol())).toAttributes(object).getMetadata());
    }

    @Test
    public void testMetadataCompleteWithoutUserMetadata() {
        // Object from HEAD request without metadata
        final HeadObjectResponse.Builder response = HeadObjectResponse.builder().storageClass("STANDARD");
        response.sdkHttpResponse(SdkHttpResponse.builder().statusCode(200).build());
        final HeadObjectResponse object = response.build();
        final Map<String, String> metadata = new S3AttributesAdapter(new Host(new S3Protocol())).toAttributes(object).getMetadata();
        assertTrue(metadata.isEmpty());
        assertNotSame(Metadata.EMPTY, metadata);
    }

    @Test
    public void testMetadataAdvertisedInAttributes() {
        final HeadObjectResponse object = HeadObjectResponse.builder().metadata(Collections.singletonMap("my-key", "value")).build();
        assertEquals("value", new S3AttributesAdapter(new Host(new S3Protocol())).toAttributes(object).getMetadata().get("my-key"));
    }
}
