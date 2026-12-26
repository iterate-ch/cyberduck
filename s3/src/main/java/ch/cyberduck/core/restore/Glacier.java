package ch.cyberduck.core.restore;

/*
 * Copyright (c) 2002-2020 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConflictException;
import ch.cyberduck.core.features.Restore;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.s3.S3EndpointResolver;
import ch.cyberduck.core.s3.S3ExceptionMappingService;
import ch.cyberduck.core.s3.S3PathContainerService;
import ch.cyberduck.core.s3.S3Session;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.GlacierJobParameters;
import software.amazon.awssdk.services.s3.model.RestoreObjectRequest;
import software.amazon.awssdk.services.s3.model.RestoreRequest;

public class Glacier implements Restore {
    private static final Logger log = LogManager.getLogger(Glacier.class);

    private final S3Session session;

    public Glacier(final S3Session session) {
        this.session = session;
    }

    /**
     * Objects in the GLACIER and DEEP_ARCHIVE storage classes are archived. To access an archived object, you must
     * first initiate a restore request. This restores a temporary copy of the archived object. In a restore request,
     * you specify the number of days that you want the restored copy to exist. After the specified period, Amazon S3
     * deletes the temporary copy but the object remains archived in the GLACIER or DEEP_ARCHIVE storage class that
     * object was restored from.
     *
     * @param file   Archived file
     * @param prompt Callback
     */
    @Override
    public void restore(final Path file, final LoginCallback prompt) throws BackgroundException {
        final Path container = new S3PathContainerService(session.getHost()).getContainer(file);
        try {
            try {
                // Standard - S3 Standard retrievals allow you to access any of your archived objects within several hours.
                // This is the default option for the GLACIER and DEEP_ARCHIVE retrieval requests that do not specify
                // the retrieval option. S3 Standard retrievals typically complete within 3-5 hours from the GLACIER
                // storage class and typically complete within 12 hours from the DEEP_ARCHIVE storage class.
                session.getClient().restoreObject(RestoreObjectRequest.builder()
                        .bucket(S3EndpointResolver.toBucketName(session.getHost(), container))
                        .key(new S3PathContainerService(session.getHost()).getKey(file))
                        // To restore a specific object version, you can provide a version ID. If you don't provide a version ID, Amazon S3 restores the current version.
                        .versionId(file.attributes().getVersionId())
                        .restoreRequest(RestoreRequest.builder()
                                .days(HostPreferencesFactory.get(session.getHost()).getInteger("s3.glacier.restore.expiration.days"))
                                .glacierJobParameters(GlacierJobParameters.builder()
                                        .tier(HostPreferencesFactory.get(session.getHost()).getProperty("s3.glacier.restore.tier")).build()).build()).build());
                // 200 Reply if already restored
            }
            catch(SdkException e) {
                throw new S3ExceptionMappingService().map("Failure to write attributes of {0}", e, file);
            }
        }
        catch(ConflictException e) {
            // 409 when restore is in progress
            log.warn("Restore for {} already in progress {}", file, e);
        }
    }

    @Override
    public boolean isRestorable(final Path file) {
        return StringUtils.equals("GLACIER", file.attributes().getStorageClass()) ||
                StringUtils.equals("DEEP_ARCHIVE", file.attributes().getStorageClass());
    }
}
