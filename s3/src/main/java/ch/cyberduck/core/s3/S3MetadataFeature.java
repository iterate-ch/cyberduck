package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2014 David Kocher. All rights reserved.
 * http://cyberduck.io/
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
 * feedback@cyberduck.io
 */

import ch.cyberduck.core.Acl;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Encryption;
import ch.cyberduck.core.features.Metadata;
import ch.cyberduck.core.preferences.HostPreferences;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.shared.MetadataSizeFilter;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.CopyObjectResponse;
import software.amazon.awssdk.services.s3.model.MetadataDirective;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

public class S3MetadataFeature implements Metadata {
    private static final Logger log = LogManager.getLogger(S3MetadataFeature.class);

    static final String METADATA_PREFIX = "x-amz-meta-";

    /**
     * Standard HTTP headers stored with object
     */
    private static final Set<String> HEADERS = new HashSet<>(Arrays.asList(
            "content-type", "content-md5", "content-length", "content-language", "expires", "cache-control",
            "content-disposition", "content-encoding"));

    private final S3Session session;
    private final PathContainerService containerService;
    private final S3AccessControlListFeature acl;

    public S3MetadataFeature(final S3Session session, final S3AccessControlListFeature acl) {
        this.session = session;
        this.acl = acl;
        this.containerService = new S3PathContainerService(session.getHost());
    }

    @Override
    public Map<String, String> getDefault(final Path file) {
        final Map<String, String> metadata = HostPreferencesFactory.get(session.getHost()).getMap("s3.metadata.default");
        if(metadata.isEmpty()) {
            return Metadata.EMPTY;
        }
        return metadata;
    }

    @Override
    public Map<String, String> getMetadata(final Path file) throws BackgroundException {
        if(containerService.isContainer(file)) {
            return Collections.emptyMap();
        }
        return new S3AttributesFinderFeature(session, acl).find(file).getMetadata();
    }

    @Override
    public void setMetadata(final Path file, final TransferStatus status) throws BackgroundException {
        if(containerService.isContainer(file)) {
            return;
        }
        log.debug("Write metadata {} for file {}", status, file);
        try {
            // Metadata written with entries exceeding limits removed
            status.setMetadata(filter(session.getHost(), file, status.getMetadata()));
            if(Acl.EMPTY == status.getAcl()) {
                status.setAcl(acl.getPermission(file));
            }
            if(null == status.getStorageClass()) {
                status.setStorageClass(new S3StorageClassFeature(session, acl).getClass(file));
            }
            if(Encryption.Algorithm.NONE == status.getEncryption()) {
                status.setEncryption(new S3EncryptionFeature(session, acl).getEncryption(file));
            }
            final Path bucket = containerService.getContainer(file);
            final PutObjectRequest target = S3RequestMapper.withEncryption(S3RequestMapper.withMetadata(PutObjectRequest.builder(), status.getMetadata()), status.getEncryption())
                    .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                    .key(containerService.getKey(file))
                    .acl(S3AccessControlListFeature.toObjectCannedAcl(status.getAcl()))
                    .storageClass(status.getStorageClass()).build();
            // Copy in place
            final CopyObjectResponse response = session.getClient().copyObject(S3RequestMapper.toCopy(target, MetadataDirective.REPLACE)
                    .sourceBucket(S3CopyFeature.toSourceBucketName(session.getHost(), bucket))
                    .sourceKey(containerService.getKey(file)).build());
            if(null == S3AccessControlListFeature.toObjectCannedAcl(status.getAcl())) {
                // Apply non-standard ACL
                acl.putObjectAcl(bucket, containerService.getKey(file), status.getAcl());
            }
            status.setResponse(new S3AttributesAdapter(session.getHost()).toAttributes(S3RequestMapper.toReply(target)
                    // Size is unchanged by copy in place
                    .contentLength(file.attributes().getSize())
                    // New ETag and modification date from copy result
                    .eTag(null == response.copyObjectResult() ? null : response.copyObjectResult().eTag())
                    .lastModified(null == response.copyObjectResult() ? null : response.copyObjectResult().lastModified())
                    .build())
                    .setVersionId(response.versionId()));
        }
        catch(SdkException e) {
            final BackgroundException failure = new S3ExceptionMappingService().map("Failure to write attributes of {0}", e, file);
            if(file.isDirectory()) {
                if(failure instanceof NotfoundException) {
                    // No placeholder file may exist but we just have a common prefix
                    return;
                }
            }
            throw failure;
        }
    }

    /**
     * @param host     Bookmark with limits in preferences
     * @param file     File
     * @param metadata Metadata to write
     * @return Metadata with user-defined entries exceeding limits removed. Timestamps are always kept
     */
    public static Map<String, String> filter(final Host host, final Path file, final Map<String, String> metadata) {
        final HostPreferences preferences = HostPreferencesFactory.get(host);
        return new MetadataSizeFilter()
                .withMaximumTotalSize(preferences.getInteger("s3.metadata.limit.total"))
                // Prefix added for transport is not part of user-defined key
                .withName(key -> StringUtils.removeStartIgnoreCase(key, METADATA_PREFIX))
                .withExcluded(S3MetadataFeature::isHeader)
                .withRequired(key -> StringUtils.equalsAnyIgnoreCase(StringUtils.removeStartIgnoreCase(key, METADATA_PREFIX),
                        S3TimestampFeature.METADATA_MODIFICATION_DATE, S3TimestampFeature.METADATA_CREATION_DATE))
                .filter(file, metadata);
    }

    /**
     * @param key Metadata key
     * @return True for standard HTTP header or header with prefix x-amz- not counted as user-defined metadata
     */
    private static boolean isHeader(final String key) {
        final String name = StringUtils.lowerCase(key);
        if(HEADERS.contains(name)) {
            return true;
        }
        return StringUtils.startsWith(name, "x-amz-") && !StringUtils.startsWith(name, METADATA_PREFIX);
    }
}
