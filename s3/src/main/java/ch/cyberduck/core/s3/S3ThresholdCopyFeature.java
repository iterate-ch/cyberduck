package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2015 David Kocher. All rights reserved.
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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.UnsupportedException;
import ch.cyberduck.core.features.Copy;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.transfer.TransferStatus;

import java.text.MessageFormat;
import java.util.EnumSet;
import java.util.Optional;

public class S3ThresholdCopyFeature implements Copy {

    private final S3Session session;
    private final S3AccessControlListFeature accessControlListFeature;
    private final Long multipartThreshold;
    private final Long partsize;
    private final PathContainerService containerService;

    public S3ThresholdCopyFeature(final S3Session session) {
        this(session, new S3AccessControlListFeature(session));
    }

    public S3ThresholdCopyFeature(final S3Session session, final S3AccessControlListFeature accessControlListFeature) {
        this(session, accessControlListFeature, HostPreferencesFactory.get(session.getHost()).getLong("s3.upload.multipart.required.threshold"),
                HostPreferencesFactory.get(session.getHost()).getLong("s3.copy.multipart.size"));
    }

    public S3ThresholdCopyFeature(final S3Session session, final S3AccessControlListFeature accessControlListFeature, final Long multipartThreshold, final Long partsize) {
        this.session = session;
        this.accessControlListFeature = accessControlListFeature;
        this.multipartThreshold = multipartThreshold;
        this.partsize = partsize;
        this.containerService = new S3PathContainerService(session.getHost());
    }

    public Path copy(final Path source, final Path copy, final TransferStatus status, final ConnectionCallback callback, final StreamListener listener) throws BackgroundException {
        if(this.size(source, status) > multipartThreshold) {
            return new S3MultipartCopyFeature(session, accessControlListFeature).copy(source, copy, status, callback, listener);
        }
        else {
            return new S3CopyFeature(session, accessControlListFeature).copy(source, copy, status, callback, listener);
        }
    }

    /**
     * Length in status is the cleartext size for files in vault. The size of the encrypted file may exceed the limit
     *
     * @return Size of source. Only read from server when unknown and larger than a single part
     */
    private long size(final Path source, final TransferStatus status) throws BackgroundException {
        long size = source.attributes().getSize();
        if(TransferStatus.UNKNOWN_LENGTH == size && status.getLength() > partsize) {
            size = new S3AttributesFinderFeature(session, accessControlListFeature).find(source).getSize();
        }
        return Math.max(status.getLength(), size);
    }

    @Override
    public void preflight(final Path source, final Optional<Path> target) throws BackgroundException {
        if(containerService.isContainer(source)) {
            throw new UnsupportedException(MessageFormat.format(LocaleFactory.localizedString("Cannot copy {0}", "Error"), source.getName())).withFile(source);
        }
        if(target.isPresent()) {
            if(containerService.isContainer(target.get())) {
                throw new UnsupportedException(MessageFormat.format(LocaleFactory.localizedString("Cannot copy {0}", "Error"), source.getName())).withFile(source);
            }
        }
    }

    @Override
    public EnumSet<Flags> features(final Path source, final Path target) {
        return new S3CopyFeature(session, accessControlListFeature).features(source, target);
    }
}
