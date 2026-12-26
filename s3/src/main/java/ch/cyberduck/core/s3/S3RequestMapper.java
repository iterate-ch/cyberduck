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

import ch.cyberduck.core.features.Encryption;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpHeaders;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import software.amazon.awssdk.awscore.AwsRequestOverrideConfiguration;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.CreateMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.MetadataDirective;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.UploadPartRequest;

/**
 * Convert description of object from {@link S3WriteFeature#getDetails} to requests that write an object
 */
public final class S3RequestMapper {

    private S3RequestMapper() {
        //
    }

    /**
     * Set headers and user-defined metadata
     *
     * @param request  Request
     * @param metadata Standard HTTP headers, headers with prefix <code>x-amz-</code> or user-defined metadata with optional
     *                 prefix <code>x-amz-meta-</code>
     */
    public static PutObjectRequest.Builder withMetadata(final PutObjectRequest.Builder request, final Map<String, String> metadata) {
        final AwsRequestOverrideConfiguration.Builder headers = AwsRequestOverrideConfiguration.builder();
        final Map<String, String> user = new HashMap<>();
        for(Map.Entry<String, String> entry : metadata.entrySet()) {
            final String value = entry.getValue();
            if(null == value) {
                continue;
            }
            final String name = StringUtils.lowerCase(entry.getKey(), Locale.ROOT);
            switch(name) {
                case "content-length":
                    break;
                case "content-type":
                    request.contentType(StringUtils.trimToNull(value));
                    break;
                case "content-md5":
                    request.contentMD5(StringUtils.trimToNull(value));
                    break;
                case "content-language":
                    request.contentLanguage(StringUtils.trimToNull(value));
                    break;
                case "content-disposition":
                    request.contentDisposition(StringUtils.trimToNull(value));
                    break;
                case "content-encoding":
                    request.contentEncoding(StringUtils.trimToNull(value));
                    break;
                case "cache-control":
                    request.cacheControl(StringUtils.trimToNull(value));
                    break;
                case "x-amz-checksum-sha256":
                    request.checksumSHA256(value);
                    break;
                case "expires":
                    // Do not attempt to parse date
                    if(StringUtils.isNotBlank(value)) {
                        headers.putHeader(HttpHeaders.EXPIRES, value);
                    }
                    break;
                default:
                    if(StringUtils.startsWith(name, S3MetadataFeature.METADATA_PREFIX)) {
                        user.put(entry.getKey().substring(S3MetadataFeature.METADATA_PREFIX.length()), value);
                    }
                    else if(StringUtils.startsWith(name, S3RequestSigner.AMZ_HEADER_PREFIX)) {
                        headers.putHeader(name, value);
                    }
                    else {
                        user.put(entry.getKey(), value);
                    }
            }
        }
        return request.metadata(user).overrideConfiguration(headers.build());
    }

    public static PutObjectRequest.Builder withEncryption(final PutObjectRequest.Builder request, final Encryption.Algorithm encryption) {
        // If the x-amz-server-side-encryption is present and has the value of aws:kms, this header specifies the ID of the
        // AWS Key Management Service (KMS) master encryption key that was used for the object.
        return request.serverSideEncryption(encryption.algorithm).ssekmsKeyId(encryption.key);
    }

    /**
     * @return Header set in request with no model or null
     */
    public static String getHeader(final PutObjectRequest object, final String name) {
        return object.overrideConfiguration().map(AwsRequestOverrideConfiguration::headers)
                .map(headers -> headers.get(name)).filter(values -> !values.isEmpty()).map(values -> values.get(0)).orElse(null);
    }

    /**
     * @return Headers describing the object without properties of the content sent with a request
     */
    private static AwsRequestOverrideConfiguration withoutPayload(final PutObjectRequest object) {
        final AwsRequestOverrideConfiguration.Builder configuration = AwsRequestOverrideConfiguration.builder();
        if(object.overrideConfiguration().isPresent()) {
            for(Map.Entry<String, List<String>> header : object.overrideConfiguration().get().headers().entrySet()) {
                if(!StringUtils.equalsIgnoreCase(S3RequestSigner.X_AMZ_CONTENT_SHA256, header.getKey())) {
                    configuration.putHeader(header.getKey(), header.getValue());
                }
            }
        }
        return configuration.build();
    }

    public static CreateMultipartUploadRequest toMultipartUpload(final PutObjectRequest object) {
        return CreateMultipartUploadRequest.builder()
                .bucket(object.bucket())
                .key(object.key())
                .acl(object.acl())
                .storageClass(object.storageClassAsString())
                .serverSideEncryption(object.serverSideEncryptionAsString())
                .ssekmsKeyId(object.ssekmsKeyId())
                .contentType(object.contentType())
                .contentLanguage(object.contentLanguage())
                .contentDisposition(object.contentDisposition())
                .contentEncoding(object.contentEncoding())
                .cacheControl(object.cacheControl())
                .metadata(object.metadata())
                .overrideConfiguration(withoutPayload(object))
                .build();
    }

    public static UploadPartRequest toUploadPart(final PutObjectRequest object, final String uploadId, final Integer partNumber) {
        return UploadPartRequest.builder()
                .bucket(object.bucket())
                .key(object.key())
                .uploadId(uploadId)
                .partNumber(partNumber)
                .contentMD5(object.contentMD5())
                .overrideConfiguration(object.overrideConfiguration().orElse(null))
                .build();
    }

    /**
     * @param directive Retain metadata from source or replace with metadata in object
     */
    public static CopyObjectRequest.Builder toCopy(final PutObjectRequest object, final MetadataDirective directive) {
        final CopyObjectRequest.Builder request = CopyObjectRequest.builder()
                .destinationBucket(object.bucket())
                .destinationKey(object.key())
                .acl(object.acl())
                .storageClass(object.storageClassAsString())
                .serverSideEncryption(object.serverSideEncryptionAsString())
                .ssekmsKeyId(object.ssekmsKeyId())
                .metadataDirective(directive);
        if(MetadataDirective.REPLACE == directive) {
            request.contentType(StringUtils.defaultString(object.contentType(), "application/octet-stream"))
                    .contentLanguage(object.contentLanguage())
                    .contentDisposition(object.contentDisposition())
                    .contentEncoding(object.contentEncoding())
                    .cacheControl(object.cacheControl())
                    .metadata(object.metadata())
                    .overrideConfiguration(withoutPayload(object));
        }
        return request;
    }

    /**
     * @return Description of object after it has been written with properties set in request
     */
    public static HeadObjectResponse.Builder toReply(final PutObjectRequest object) {
        return HeadObjectResponse.builder()
                .storageClass(object.storageClassAsString())
                .serverSideEncryption(object.serverSideEncryptionAsString())
                .ssekmsKeyId(object.ssekmsKeyId())
                .contentType(object.contentType())
                .contentLanguage(object.contentLanguage())
                .contentDisposition(object.contentDisposition())
                .contentEncoding(object.contentEncoding())
                .cacheControl(object.cacheControl())
                .expiresString(getHeader(object, HttpHeaders.EXPIRES))
                .metadata(object.metadata());
    }
}
