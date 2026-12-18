package ch.cyberduck.core.googledrive;

/*
 * Copyright (c) 2002-2017 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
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
 */

import ch.cyberduck.core.Host;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Metadata;
import ch.cyberduck.core.preferences.HostPreferences;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.shared.MetadataSizeFilter;
import ch.cyberduck.core.transfer.TransferStatus;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import com.google.api.services.drive.model.File;

import static com.google.api.client.util.Data.NULL_STRING;

public class DriveMetadataFeature implements Metadata {

    private final DriveSession session;
    private final DriveFileIdProvider fileid;

    public DriveMetadataFeature(final DriveSession session, final DriveFileIdProvider fileid) {
        this.session = session;
        this.fileid = fileid;
    }

    @Override
    public Map<String, String> getDefault(final Path file) {
        return Metadata.EMPTY;
    }

    @Override
    public Map<String, String> getMetadata(final Path file) throws BackgroundException {
        try {
            final String fileid = this.fileid.getFileId(file);
            final Map<String, String> properties = session.getClient().files().get(fileid).setFields("properties")
                    .setSupportsAllDrives(HostPreferencesFactory.get(session.getHost()).getBoolean("googledrive.teamdrive.enable")).execute().getProperties();
            if(null == properties) {
                return Collections.emptyMap();
            }
            return properties;
        }
        catch(IOException e) {
            throw new DriveExceptionMappingService(fileid).map("Failure to read attributes of {0}", e, file);
        }
    }

    @Override
    public void setMetadata(final Path file, final TransferStatus status) throws BackgroundException {
        try {
            final String fileid = this.fileid.getFileId(file);
            final File body = new File();
            final Map<String, String> properties = filter(session.getHost(), file, status.getMetadata());
            // Metadata written with entries exceeding limits removed
            status.setMetadata(new HashMap<>(properties));
            for(String key : file.attributes().getMetadata().keySet()) {
                if(!properties.containsKey(key)) {
                    // Entries with null values are cleared in update and copy requests
                    properties.put(key, NULL_STRING);
                }
            }
            body.setProperties(properties);
            status.setResponse(new DriveAttributesFinderFeature(session, this.fileid).toAttributes(
                    session.getClient().files().update(fileid, body).setFields("properties").
                            setSupportsAllDrives(HostPreferencesFactory.get(session.getHost()).getBoolean("googledrive.teamdrive.enable")).execute()
            ));
        }
        catch(IOException e) {
            throw new DriveExceptionMappingService(fileid).map("Failure to write attributes of {0}", e, file);
        }
    }

    /**
     * @param host     Bookmark with limits in preferences
     * @param file     File
     * @param metadata Properties to write
     * @return Properties with entries exceeding limits removed
     */
    public static Map<String, String> filter(final Host host, final Path file, final Map<String, String> metadata) {
        final HostPreferences preferences = HostPreferencesFactory.get(host);
        return new MetadataSizeFilter()
                .withMaximumEntrySize(preferences.getInteger("googledrive.metadata.limit.entry"))
                .withMaximumCount(preferences.getInteger("googledrive.metadata.limit.count"))
                .filter(file, metadata);
    }
}
