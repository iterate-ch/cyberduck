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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.InvalidFilenameException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Move;
import ch.cyberduck.core.pcloud.model.PcloudMetadataResponse;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.text.MessageFormat;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Optional;

/**
 * @see <a href="https://docs.pcloud.com/methods/file/renamefile.html">renamefile</a>
 * @see <a href="https://docs.pcloud.com/methods/folder/renamefolder.html">renamefolder</a>
 */
public class PcloudMoveFeature implements Move {
    private static final Logger log = LogManager.getLogger(PcloudMoveFeature.class);

    private final PcloudSession session;
    private final PcloudFileidProvider fileid;

    public PcloudMoveFeature(final PcloudSession session, final PcloudFileidProvider fileid) {
        this.session = session;
        this.fileid = fileid;
    }

    @Override
    public Path move(final Path file, final Path renamed, final TransferStatus status, final Delete.Callback delete, final ConnectionCallback callback) throws BackgroundException {
        try {
            if(status.isExists()) {
                if(!fileid.getFileId(file).equals(fileid.getFileId(renamed))) {
                    log.warn("Delete file {} to be replaced with {}", renamed, file);
                    new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(renamed), callback, delete);
                }
            }
            final PcloudMetadataResponse response = new PcloudApiClient(session).post(
                    file.isDirectory() ? "renamefolder" : "renamefile", PcloudMetadataResponse.class,
                    file.isDirectory() ? "folderid" : "fileid", fileid.getNumericId(file),
                    "tofolderid", fileid.getNumericId(renamed.getParent()),
                    "toname", renamed.getName());
            final PathAttributes attributes = new PcloudAttributesFinderFeature(session, fileid).toAttributes(response.metadata);
            fileid.cache(file, null);
            fileid.cache(renamed, attributes.getFileId());
            return new Path(renamed).withAttributes(attributes);
        }
        catch(IOException e) {
            throw new PcloudExceptionMappingService(fileid).map("Cannot rename {0}", e, file);
        }
    }

    @Override
    public EnumSet<Flags> features(final Path source, final Path target) {
        return EnumSet.of(Flags.recursive);
    }

    @Override
    public void preflight(final Path source, final Optional<Path> optional) throws BackgroundException {
        if(optional.isPresent()) {
            final Path target = optional.get();
            if(!PcloudTouchFeature.validate(target.getName())) {
                throw new InvalidFilenameException(MessageFormat.format(LocaleFactory.localizedString("Cannot rename {0}", "Error"), source.getName())).withFile(source);
            }
        }
        Move.super.preflight(source, optional);
    }
}
