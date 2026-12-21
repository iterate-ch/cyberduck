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

import ch.cyberduck.core.DescriptiveUrl;
import ch.cyberduck.core.PasswordCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.UnsupportedException;
import ch.cyberduck.core.features.Share;
import ch.cyberduck.core.pcloud.model.PcloudPublinkResponse;

import java.io.IOException;

/**
 * Create public download link
 *
 * @see <a href="https://docs.pcloud.com/methods/public_links/getfilepublink.html">getfilepublink</a>
 * @see <a href="https://docs.pcloud.com/methods/public_links/getfolderpublink.html">getfolderpublink</a>
 */
public class PcloudShareFeature implements Share<Void, Void> {

    private final PcloudSession session;
    private final PcloudFileidProvider fileid;

    public PcloudShareFeature(final PcloudSession session, final PcloudFileidProvider fileid) {
        this.session = session;
        this.fileid = fileid;
    }

    @Override
    public boolean isSupported(final Path file, final Type type) {
        switch(type) {
            case download:
                return !file.isRoot();
        }
        return false;
    }

    @Override
    public DescriptiveUrl toDownloadUrl(final Path file, final Sharee sharee, final Void options, final PasswordCallback callback) throws BackgroundException {
        try {
            final PcloudPublinkResponse response;
            if(file.isDirectory()) {
                response = new PcloudApiClient(session).post("getfolderpublink", PcloudPublinkResponse.class,
                        "folderid", fileid.getNumericId(file));
            }
            else {
                response = new PcloudApiClient(session).post("getfilepublink", PcloudPublinkResponse.class,
                        "fileid", fileid.getNumericId(file));
            }
            return new DescriptiveUrl(response.link, DescriptiveUrl.Type.signed);
        }
        catch(IOException e) {
            throw new PcloudExceptionMappingService(fileid).map("Failure to read attributes of {0}", e, file);
        }
    }

    @Override
    public DescriptiveUrl toUploadUrl(final Path file, final Sharee sharee, final Void options, final PasswordCallback callback) throws BackgroundException {
        throw new UnsupportedException();
    }
}
