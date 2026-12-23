package ch.cyberduck.core.nextcloud;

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

import ch.cyberduck.core.Acl;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.dav.DAVSession;
import ch.cyberduck.core.dav.DAVWriteFeature;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.UnsupportedException;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.http.Header;
import org.apache.http.HttpHeaders;
import org.apache.http.message.BasicHeader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.text.MessageFormat;
import java.util.EnumSet;
import java.util.List;

public class NextcloudWriteFeature extends DAVWriteFeature {
    private static final Logger log = LogManager.getLogger(NextcloudWriteFeature.class);

    /**
     * Header and transfer status parameter with the length of the complete file of a chunking v2 upload
     */
    public static final String HEADER_TOTAL_LENGTH = "OC-Total-Length";

    public NextcloudWriteFeature(final DAVSession session) {
        super(session);
    }

    @Override
    protected List<Header> toHeaders(final Path file, final TransferStatus status, final boolean expectdirective) throws UnsupportedException {
        final List<Header> headers = super.toHeaders(file, status, expectdirective);
        if(null != status.getModified()) {
            headers.add(new BasicHeader("X-OC-Mtime", String.valueOf(status.getModified() / 1000)));
        }
        if(null != status.getCreated()) {
            headers.add(new BasicHeader("X-OC-CTime", String.valueOf(status.getCreated() / 1000)));
        }
        // Headers for chunk of chunking v2 upload
        for(String name : new String[]{HttpHeaders.DESTINATION, HEADER_TOTAL_LENGTH}) {
            if(status.getParameters().containsKey(name)) {
                headers.add(new BasicHeader(name, status.getParameters().get(name).toString()));
            }
        }
        final Checksum checksum = status.getChecksum();
        switch(checksum.algorithm) {
            // Algorithms supported by the server
            case sha1:
            case md5:
                headers.add(new BasicHeader("OC-Checksum", String.format("%s:%s", checksum.algorithm, checksum.hash)));
                break;
        }
        return headers;
    }

    /**
     * Deny updating files without write permission and creating new files in folders without permission to create files
     */
    @Override
    public void preflight(final Path file) throws BackgroundException {
        if(Acl.EMPTY == file.attributes().getAcl()) {
            if(null != file.attributes().getFileId() || null != file.attributes().getETag()) {
                // Existing file with unknown permissions
                log.debug("Unknown permissions for existing file {}", file);
            }
            // New file
            else if(!NextcloudPermissions.containsRole(file.getParent(), NextcloudPermissions.CREATE_FILE)) {
                throw new AccessDeniedException(MessageFormat.format(LocaleFactory.localizedString("Upload {0} failed", "Error"),
                        file.getName())).withFile(file.getParent());
            }
        }
        else {
            if(!NextcloudPermissions.containsRole(file, file.isDirectory() ? NextcloudPermissions.CREATE_FILE : NextcloudPermissions.WRITE)) {
                throw new AccessDeniedException(MessageFormat.format(LocaleFactory.localizedString("Upload {0} failed", "Error"),
                        file.getName())).withFile(file);
            }
        }
        super.preflight(file);
    }

    @Override
    public EnumSet<Flags> features(final Path file) {
        return EnumSet.of(Flags.timestamp);
    }
}
