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

import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.ListService;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.pcloud.model.PcloudMetadata;
import ch.cyberduck.core.pcloud.model.PcloudMetadataResponse;

import java.io.IOException;
import java.util.EnumSet;

/**
 * @see <a href="https://docs.pcloud.com/methods/folder/listfolder.html">listfolder</a>
 */
public class PcloudListService implements ListService {

    private final PcloudSession session;
    private final PcloudFileidProvider fileid;
    private final PcloudAttributesFinderFeature attributes;

    public PcloudListService(final PcloudSession session, final PcloudFileidProvider fileid) {
        this.session = session;
        this.fileid = fileid;
        this.attributes = new PcloudAttributesFinderFeature(session, fileid);
    }

    @Override
    public AttributedList<Path> list(final Path directory, final ListProgressListener listener) throws BackgroundException {
        try {
            final PcloudMetadataResponse response = new PcloudApiClient(session).get("listfolder", PcloudMetadataResponse.class,
                    "folderid", fileid.getNumericId(directory));
            final AttributedList<Path> list = new AttributedList<>();
            if(null != response.metadata && null != response.metadata.contents) {
                for(PcloudMetadata metadata : response.metadata.contents) {
                    if(metadata.isdeleted) {
                        continue;
                    }
                    list.add(fileid.cache(new Path(directory, metadata.name,
                            metadata.isfolder ? EnumSet.of(Path.Type.directory) : EnumSet.of(Path.Type.file),
                            attributes.toAttributes(metadata))));
                }
            }
            listener.chunk(directory, list);
            return list;
        }
        catch(IOException e) {
            throw new PcloudExceptionMappingService(fileid).map("Listing directory {0} failed", e, directory);
        }
    }
}
