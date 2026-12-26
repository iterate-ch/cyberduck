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

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.CreateMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.MetadataDirective;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.UploadPartRequest;

import static org.junit.Assert.*;

public class S3RequestMapperTest {

    private static PutObjectRequest object() {
        final Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "text/plain");
        headers.put("cache-control", "no-cache");
        headers.put("Expires", "invalid date");
        headers.put("Content-MD5", "md5");
        headers.put("x-amz-content-sha256", "UNSIGNED-PAYLOAD");
        headers.put("x-amz-tagging", "a=b");
        headers.put("x-amz-meta-Prefixed", "1");
        headers.put("Custom", "2");
        headers.put("Missing", null);
        return S3RequestMapper.withMetadata(PutObjectRequest.builder(), headers).bucket("bucket").key("key").storageClass("GLACIER_X").build();
    }

    @Test
    public void testMetadata() {
        final PutObjectRequest object = object();
        assertEquals("text/plain", object.contentType());
        assertEquals("no-cache", object.cacheControl());
        assertEquals("md5", object.contentMD5());
        // Not parsed
        assertEquals("invalid date", S3RequestMapper.getHeader(object, "Expires"));
        assertEquals("a=b", S3RequestMapper.getHeader(object, "x-amz-tagging"));
        assertEquals(2, object.metadata().size());
        assertEquals("1", object.metadata().get("Prefixed"));
        assertEquals("2", object.metadata().get("Custom"));
        assertEquals("invalid date", S3RequestMapper.toReply(object).build().expiresString());
    }

    @Test
    public void testMultipart() {
        final CreateMultipartUploadRequest multipart = S3RequestMapper.toMultipartUpload(object());
        assertEquals("GLACIER_X", multipart.storageClassAsString());
        assertEquals(2, multipart.metadata().size());
        assertTrue(multipart.overrideConfiguration().get().headers().containsKey("x-amz-tagging"));
        assertFalse(multipart.overrideConfiguration().get().headers().containsKey("x-amz-content-sha256"));
        final UploadPartRequest part = S3RequestMapper.toUploadPart(object(), "id", 2);
        assertEquals("id", part.uploadId());
        assertEquals(2, part.partNumber().intValue());
        assertEquals("md5", part.contentMD5());
    }

    @Test
    public void testCopy() {
        // Metadata not allowed when copied from source
        final CopyObjectRequest copy = S3RequestMapper.toCopy(object(), MetadataDirective.COPY).build();
        assertTrue(copy.metadata().isEmpty());
        assertNull(copy.contentType());
        assertEquals("GLACIER_X", copy.storageClassAsString());
        final CopyObjectRequest replace = S3RequestMapper.toCopy(object(), MetadataDirective.REPLACE).build();
        assertEquals(2, replace.metadata().size());
        assertEquals("text/plain", replace.contentType());
    }
}
