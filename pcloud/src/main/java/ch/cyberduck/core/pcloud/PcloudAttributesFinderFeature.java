package ch.cyberduck.core.pcloud;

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

import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.AttributesAdapter;
import ch.cyberduck.core.features.AttributesFinder;
import ch.cyberduck.core.pcloud.model.PcloudMetadata;
import ch.cyberduck.core.pcloud.model.PcloudMetadataResponse;

import org.apache.commons.lang3.StringUtils;

import java.io.IOException;

public class PcloudAttributesFinderFeature implements AttributesFinder, AttributesAdapter<PcloudMetadata> {

    /**
     * Custom attribute key set to <code>false</code> when no thumbnail can be generated for file
     */
    public static final String THUMB = "pcloud.thumb";

    private final PcloudSession session;
    private final PcloudFileidProvider fileid;

    public PcloudAttributesFinderFeature(final PcloudSession session, final PcloudFileidProvider fileid) {
        this.session = session;
        this.fileid = fileid;
    }

    @Override
    public PathAttributes find(final Path file, final ListProgressListener listener) throws BackgroundException {
        try {
            final PcloudApiClient client = new PcloudApiClient(session);
            if(file.isDirectory()) {
                // Omit files in listing
                return this.toAttributes(client.get("listfolder", PcloudMetadataResponse.class,
                        "folderid", fileid.getNumericId(file), "nofiles", "1").metadata);
            }
            return this.toAttributes(client.get("stat", PcloudMetadataResponse.class,
                    "fileid", fileid.getNumericId(file)).metadata);
        }
        catch(IOException e) {
            throw new PcloudExceptionMappingService(fileid).map("Failure to read attributes of {0}", e, file);
        }
    }

    @Override
    public PathAttributes toAttributes(final PcloudMetadata metadata) {
        final PathAttributes attributes = new DefaultPathAttributes();
        attributes.setFileId(toFileId(metadata));
        if(null != metadata.modified) {
            attributes.setModificationDate(metadata.modified * 1000L);
        }
        if(null != metadata.created) {
            attributes.setCreationDate(metadata.created * 1000L);
        }
        if(!metadata.isfolder) {
            if(null != metadata.size) {
                attributes.setSize(metadata.size);
            }
            if(StringUtils.isNotBlank(metadata.hash)) {
                attributes.setETag(metadata.hash);
            }
            if(!metadata.thumb) {
                attributes.setCustom(THUMB, Boolean.FALSE.toString());
            }
        }
        return attributes;
    }

    /**
     * @return Metadata identifier with prefix <code>f</code> for files and <code>d</code> for folders
     */
    public static String toFileId(final PcloudMetadata metadata) {
        if(StringUtils.isNotBlank(metadata.id)) {
            return metadata.id;
        }
        if(metadata.isfolder) {
            return String.format("d%d", metadata.folderid);
        }
        return String.format("f%d", metadata.fileid);
    }
}
