package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2013 David Kocher. All rights reserved.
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
 * Bug fixes, suggestions and comments should be sent to feedback@cyberduck.ch
 */

import ch.cyberduck.core.Acl;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Header;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.http.AbstractHttpWriteFeature;
import ch.cyberduck.core.http.DelayedHttpEntityCallable;
import ch.cyberduck.core.http.HttpResponseOutputStream;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpEntity;
import org.apache.http.HttpHeaders;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;

import software.amazon.awssdk.awscore.AwsRequestOverrideConfiguration;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.UploadPartResponse;

public class S3WriteFeature extends AbstractHttpWriteFeature<HeadObjectResponse> implements Write<HeadObjectResponse> {
    private static final Logger log = LogManager.getLogger(S3WriteFeature.class);

    private final PathContainerService containerService;
    private final S3Session session;

    public S3WriteFeature(final S3Session session, final S3AccessControlListFeature acl) {
        super(session.getHost(), new S3AttributesAdapter(session.getHost()));
        this.session = session;
        this.containerService = new S3PathContainerService(session.getHost());
    }

    @Override
    public HttpResponseOutputStream<HeadObjectResponse> write(final Path file, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
        final PutObjectRequest object = this.getDetails(file, status);
        final DelayedHttpEntityCallable<HeadObjectResponse> command = new DelayedHttpEntityCallable<HeadObjectResponse>(file) {
            @Override
            public HeadObjectResponse call(final HttpEntity entity) throws BackgroundException {
                try {
                    final HeadObjectResponse response = S3WriteFeature.this.write(object, entity, status);
                    log.debug("Saved object {} with checksum {}", file, response.eTag());
                    return response;
                }
                catch(SdkException e) {
                    throw new S3ExceptionMappingService().map("Upload {0} failed", e, file);
                }
            }

            @Override
            public long getContentLength() {
                return status.getLength();
            }
        };
        return this.write(file, status, command);
    }

    /**
     * Write object or part of multipart upload when set in parameters
     *
     * @param object Description of object
     * @param entity Content
     * @param status Transfer status with request parameters
     */
    protected HeadObjectResponse write(final PutObjectRequest object, final HttpEntity entity, final TransferStatus status) {
        final Map<String, ?> parameters = status.getParameters();
        final HeadObjectResponse.Builder reply = S3RequestMapper.toReply(object)
                .contentLength(TransferStatus.UNKNOWN_LENGTH == status.getLength() ? null : (Long) status.getLength());
        if(parameters.containsKey("uploadId") && parameters.containsKey("partNumber")) {
            final UploadPartResponse response = session.getClient().uploadPart(S3RequestMapper.toUploadPart(object,
                            parameters.get("uploadId").toString(), Integer.valueOf(parameters.get("partNumber").toString())),
                    HttpEntityContentStreamProvider.toRequestBody(entity));
            return reply.eTag(response.eTag()).build();
        }
        final PutObjectRequest.Builder request = object.toBuilder();
        if(!parameters.isEmpty()) {
            final AwsRequestOverrideConfiguration.Builder configuration = object.overrideConfiguration()
                    .map(AwsRequestOverrideConfiguration::toBuilder).orElseGet(AwsRequestOverrideConfiguration::builder);
            parameters.forEach((name, value) -> configuration.putRawQueryParameter(name, value.toString()));
            request.overrideConfiguration(configuration.build());
        }
        final PutObjectResponse response = session.getClient().putObject(request.build(), HttpEntityContentStreamProvider.toRequestBody(entity));
        if(StringUtils.isNotBlank(response.serverSideEncryptionAsString())) {
            // Default encryption of bucket
            reply.serverSideEncryption(response.serverSideEncryptionAsString()).ssekmsKeyId(response.ssekmsKeyId());
        }
        return reply.eTag(response.eTag()).versionId(response.versionId()).build();
    }

    /**
     * Add default metadata
     */
    protected PutObjectRequest getDetails(final Path file, final TransferStatus status) {
        final Map<String, String> headers = new HashMap<>();
        final Checksum checksum = status.getChecksum();
        switch(checksum.algorithm) {
            case sha256:
                if(!status.isSegment()) {
                    // Additional optional checksum verified by the server and stored with the object for integrity
                    headers.put("x-amz-checksum-sha256", checksum.base64);
                }
                // Payload hash for the request signature
                headers.put(S3RequestSigner.X_AMZ_CONTENT_SHA256, checksum.hash);
                break;
            case md5:
                // Verified by the server and required for upload to a bucket with Object Lock
                headers.put(HttpHeaders.CONTENT_MD5, checksum.base64);
                headers.put(S3RequestSigner.X_AMZ_CONTENT_SHA256, S3RequestSigner.UNSIGNED_PAYLOAD);
                break;
            default:
                // No checksum calculated prior to the transfer or algorithm not supported. Exclude payload from the
                // request signature and do not send an additional checksum for the server to verify.
                headers.put(S3RequestSigner.X_AMZ_CONTENT_SHA256, S3RequestSigner.UNSIGNED_PAYLOAD);
        }
        final PutObjectRequest.Builder object = PutObjectRequest.builder()
                .bucket(S3EndpointResolver.toBucketName(session.getHost(), containerService.getContainer(file)))
                .key(containerService.getKey(file))
                .contentType(StringUtils.trimToNull(status.getMime()));
        if(StringUtils.isNotBlank(status.getStorageClass())) {
            object.storageClass(status.getStorageClass());
        }
        S3RequestMapper.withEncryption(object, status.getEncryption());
        final Map<String, String> metadata = new HashMap<>(status.getMetadata());
        if(status.getAcl().isCanned()) {
            log.debug("Set canned ACL {} for {}", status.getAcl(), file);
            object.acl(S3AccessControlListFeature.toObjectCannedAcl(status.getAcl()));
            // Reset in status to skip setting ACL in upload filter already applied as canned ACL
            status.setAcl(Acl.EMPTY);
        }
        if(status.getModified() != null) {
            // Interoperable with rsync
            final Header header = S3TimestampFeature.toHeader(S3TimestampFeature.METADATA_MODIFICATION_DATE, status.getModified());
            metadata.put(String.format("%s%s", S3MetadataFeature.METADATA_PREFIX, header.getName()), header.getValue());
        }
        if(status.getCreated() != null) {
            // Interoperable with rsync
            final Header header = S3TimestampFeature.toHeader(S3TimestampFeature.METADATA_CREATION_DATE, status.getCreated());
            metadata.put(String.format("%s%s", S3MetadataFeature.METADATA_PREFIX, header.getName()), header.getValue());
        }
        headers.putAll(S3MetadataFeature.filter(session.getHost(), file, metadata));
        return S3RequestMapper.withMetadata(object, headers).build();
    }

    @Override
    public EnumSet<Flags> features(final Path file) {
        return EnumSet.of(Flags.timestamp, Flags.acl, Flags.mime, Flags.metadata);
    }
}
