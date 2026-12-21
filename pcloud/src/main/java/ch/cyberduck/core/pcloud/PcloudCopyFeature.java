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
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Copy;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.pcloud.model.PcloudMetadataResponse;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.EnumSet;

/**
 * @see <a href="https://docs.pcloud.com/methods/file/copyfile.html">copyfile</a>
 * @see <a href="https://docs.pcloud.com/methods/folder/copyfolder.html">copyfolder</a>
 */
public class PcloudCopyFeature implements Copy {
    private static final Logger log = LogManager.getLogger(PcloudCopyFeature.class);

    private final PcloudSession session;
    private final PcloudFileidProvider fileid;

    public PcloudCopyFeature(final PcloudSession session, final PcloudFileidProvider fileid) {
        this.session = session;
        this.fileid = fileid;
    }

    @Override
    public Path copy(final Path source, final Path target, final TransferStatus status, final ConnectionCallback callback, final StreamListener listener) throws BackgroundException {
        try {
            final PcloudApiClient client = new PcloudApiClient(session);
            if(source.isDirectory()) {
                final Path folder;
                if(status.isExists()) {
                    if(fileid.getFileId(source).equals(fileid.getFileId(target))) {
                        log.warn("Skip copying folder {} onto itself", source);
                        return source;
                    }
                    // Merge contents into existing folder. Files with the same name are overwritten and kept as
                    // revision, contents of existing subfolders are merged
                    log.warn("Merge contents of folder {} into existing folder {}", source, target);
                    folder = new Path(target).withAttributes(new PcloudAttributesFinderFeature(session, fileid).find(target));
                }
                else {
                    // Copy contents only to new folder to allow a different target name
                    folder = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid), target, new TransferStatus());
                }
                client.post("copyfolder", PcloudMetadataResponse.class,
                        "folderid", fileid.getNumericId(source),
                        "tofolderid", fileid.getNumericId(folder),
                        "copycontentonly", "1");
                return folder;
            }
            // Existing file is overwritten and kept as revision
            final PcloudMetadataResponse response = client.post("copyfile", PcloudMetadataResponse.class,
                    "fileid", fileid.getNumericId(source),
                    "tofolderid", fileid.getNumericId(target.getParent()),
                    "toname", target.getName());
            final PathAttributes attributes = new PcloudAttributesFinderFeature(session, fileid).toAttributes(response.metadata);
            fileid.cache(target, attributes.getFileId());
            listener.sent(attributes.getSize());
            return new Path(target).withAttributes(attributes);
        }
        catch(IOException e) {
            throw new PcloudExceptionMappingService(fileid).map("Cannot copy {0}", e, source);
        }
    }

    @Override
    public EnumSet<Flags> features(final Path source, final Path target) {
        return EnumSet.of(Flags.recursive);
    }
}
