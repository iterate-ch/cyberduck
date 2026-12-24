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

import ch.cyberduck.core.PasswordCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.pcloud.model.PcloudResponse;
import ch.cyberduck.core.transfer.TransferStatus;

import java.io.IOException;
import java.util.EnumSet;
import java.util.Map;

/**
 * Deleted files and folders are moved to the trash in pCloud.
 *
 * @see <a href="https://docs.pcloud.com/methods/file/deletefile.html">deletefile</a>
 * @see <a href="https://docs.pcloud.com/methods/folder/deletefolderrecursive.html">deletefolderrecursive</a>
 */
public class PcloudDeleteFeature implements Delete {

    private final PcloudSession session;
    private final PcloudFileidProvider fileid;

    public PcloudDeleteFeature(final PcloudSession session, final PcloudFileidProvider fileid) {
        this.session = session;
        this.fileid = fileid;
    }

    @Override
    public void delete(final Map<Path, TransferStatus> files, final PasswordCallback prompt, final Callback callback) throws BackgroundException {
        for(Path file : files.keySet()) {
            try {
                callback.delete(file);
                if(file.isDirectory()) {
                    new PcloudApiClient(session).post("deletefolderrecursive", PcloudResponse.class,
                            "folderid", fileid.getNumericId(file));
                }
                else {
                    new PcloudApiClient(session).post("deletefile", PcloudResponse.class,
                            "fileid", fileid.getNumericId(file));
                }
                fileid.cache(file, null);
            }
            catch(IOException e) {
                throw new PcloudExceptionMappingService(fileid).map("Cannot delete {0}", e, file);
            }
        }
    }

    @Override
    public EnumSet<Flags> features(final Path file) {
        return EnumSet.of(Flags.recursive);
    }
}
