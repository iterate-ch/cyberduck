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

import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.InvalidFilenameException;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.pcloud.model.PcloudMetadata;
import ch.cyberduck.core.pcloud.model.PcloudMetadataResponse;
import ch.cyberduck.core.transfer.TransferStatus;

import java.io.IOException;
import java.text.MessageFormat;
import java.util.Optional;

/**
 * @see <a href="https://docs.pcloud.com/methods/folder/createfolder.html">createfolder</a>
 */
public class PcloudDirectoryFeature implements Directory<PcloudMetadata> {

    private final PcloudSession session;
    private final PcloudFileidProvider fileid;

    public PcloudDirectoryFeature(final PcloudSession session, final PcloudFileidProvider fileid) {
        this.session = session;
        this.fileid = fileid;
    }

    @Override
    public Path mkdir(final Write<PcloudMetadata> writer, final Path folder, final TransferStatus status) throws BackgroundException {
        try {
            final PcloudMetadataResponse response = new PcloudApiClient(session).post("createfolder", PcloudMetadataResponse.class,
                    "folderid", fileid.getNumericId(folder.getParent()), "name", folder.getName());
            final PathAttributes attributes = new PcloudAttributesFinderFeature(session, fileid).toAttributes(response.metadata);
            fileid.cache(folder, attributes.getFileId());
            return new Path(folder).withAttributes(attributes);
        }
        catch(IOException e) {
            throw new PcloudExceptionMappingService(fileid).map("Cannot create folder {0}", e, folder);
        }
    }

    @Override
    public void preflight(final Path workdir, final Optional<String> filename) throws BackgroundException {
        if(filename.isPresent()) {
            if(!PcloudTouchFeature.validate(filename.get())) {
                throw new InvalidFilenameException(MessageFormat.format(LocaleFactory.localizedString("Cannot create folder {0}", "Error"), filename.get()));
            }
        }
        Directory.super.preflight(workdir, filename);
    }
}
