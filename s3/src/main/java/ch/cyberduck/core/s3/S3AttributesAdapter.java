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

import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.features.AttributesAdapter;
import ch.cyberduck.core.features.Encryption;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.preferences.HostPreferencesFactory;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpHeaders;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Object;

public class S3AttributesAdapter implements AttributesAdapter<HeadObjectResponse> {

    private final Host host;

    public S3AttributesAdapter(final Host host) {
        this.host = host;
    }

    @Override
    public PathAttributes toAttributes(final HeadObjectResponse object) {
        final PathAttributes attributes = this.toAttributes(object.contentLength(), object.lastModified(),
                object.eTag(), object.storageClassAsString(), object.serverSideEncryptionAsString());
        if(HostPreferencesFactory.get(host).getBoolean("s3.listing.versioning.enable")) {
            attributes.setVersionId(object.versionId());
        }
        if(StringUtils.isNotBlank(object.ssekmsKeyId())) {
            attributes.setEncryption(new Encryption.Algorithm(object.serverSideEncryptionAsString(), object.ssekmsKeyId()) {
                @Override
                public String getDescription() {
                    return String.format("SSE-KMS (%s)", key);
                }
            });
        }
        else {
            if(null != object.serverSideEncryptionAsString()) {
                // AES256
                attributes.setEncryption(new Encryption.Algorithm(object.serverSideEncryptionAsString(), null) {
                    @Override
                    public String getDescription() {
                        return "SSE-S3 (AES-256)";
                    }
                });
            }
        }
        final Map<String, String> metadata = metadata(object);
        if(null != object.sdkHttpResponse()) {
            // All headers from HEAD request. Empty if no user metadata is set
            attributes.setMetadata(metadata);
        }
        else if(!metadata.isEmpty()) {
            attributes.setMetadata(metadata);
        }
        final Long mtime = S3TimestampFeature.fromHeaders(S3TimestampFeature.METADATA_MODIFICATION_DATE, object.metadata());
        if(-1L != mtime) {
            attributes.setModificationDate(mtime);
        }
        final Long ctime = S3TimestampFeature.fromHeaders(S3TimestampFeature.METADATA_CREATION_DATE, object.metadata());
        if(-1L != ctime) {
            attributes.setCreationDate(ctime);
        }
        return attributes;
    }

    /**
     * @param object Object in listing with no metadata
     */
    public PathAttributes toAttributes(final S3Object object) {
        return this.toAttributes(object.size(), object.lastModified(), object.eTag(), object.storageClassAsString(), null);
    }

    private PathAttributes toAttributes(final Long size, final Instant modified, final String etag, final String storageClass, final String encryption) {
        final PathAttributes attributes = new DefaultPathAttributes();
        attributes.setSize(null == size ? 0L : size);
        if(null != modified) {
            attributes.setModificationDate(modified.toEpochMilli());
        }
        if(StringUtils.isNotBlank(storageClass)) {
            attributes.setStorageClass(storageClass);
        }
        if(StringUtils.isNotBlank(etag)) {
            attributes.setETag(StringUtils.remove(etag, '"'));
        }
        // The ETag will only be the MD5 of the object data when the object is stored as plaintext or encrypted
        // using SSE-S3. If the object is encrypted using another method (such as SSE-C or SSE-KMS) the ETag is
        // not the MD5 of the object data.
        if(null == encryption || "AES256".equals(encryption)) {
            // Objects uploaded in multiple parts have the MD5 of the concatenated MD5 digests of the parts
            // and not of the whole object as ETag.
            attributes.setChecksum(Checksum.parse(StringUtils.remove(etag, '"')));
        }
        return attributes;
    }

    /**
     * @return Metadata with user editable headers only
     */
    public static Map<String, String> metadata(final HeadObjectResponse object) {
        final Map<String, String> metadata = new HashMap<>(object.metadata());
        put(metadata, HttpHeaders.CONTENT_TYPE, object.contentType());
        put(metadata, HttpHeaders.CONTENT_LANGUAGE, object.contentLanguage());
        put(metadata, HttpHeaders.CONTENT_ENCODING, object.contentEncoding());
        put(metadata, "Content-Disposition", object.contentDisposition());
        put(metadata, HttpHeaders.CACHE_CONTROL, object.cacheControl());
        put(metadata, HttpHeaders.EXPIRES, object.expiresString());
        return metadata;
    }

    private static void put(final Map<String, String> metadata, final String header, final String value) {
        if(null != value) {
            metadata.put(header, value);
        }
    }
}
