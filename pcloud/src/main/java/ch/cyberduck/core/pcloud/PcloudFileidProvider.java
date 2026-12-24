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

import ch.cyberduck.core.CachingFileIdProvider;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.SimplePathPredicate;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.FileIdProvider;

import org.apache.commons.lang3.StringUtils;

/**
 * File identifiers are the metadata <code>id</code> with prefix <code>f</code> for files and <code>d</code> for folders
 */
public class PcloudFileidProvider extends CachingFileIdProvider implements FileIdProvider {

    /**
     * Folder id of root folder
     */
    public static final String ROOT = "d0";

    private final PcloudSession session;

    public PcloudFileidProvider(final PcloudSession session) {
        super(session.getCaseSensitivity());
        this.session = session;
    }

    @Override
    public String getFileId(final Path file) throws BackgroundException {
        final String cached = super.getFileId(file);
        if(cached != null) {
            return cached;
        }
        if(file.isRoot()) {
            return ROOT;
        }
        final Path found = new PcloudListService(session, this).list(file.getParent(),
                new DisabledListProgressListener()).find(new SimplePathPredicate(file));
        if(null == found) {
            throw new NotfoundException(file.getAbsolute());
        }
        return found.attributes().getFileId();
    }

    /**
     * @return Numeric <code>fileid</code> or <code>folderid</code> to use as parameter in API calls
     */
    public String getNumericId(final Path file) throws BackgroundException {
        return toNumeric(this.getFileId(file));
    }

    /**
     * @param id Metadata identifier
     * @return Numeric part of identifier
     */
    public static String toNumeric(final String id) {
        if(StringUtils.startsWithAny(id, "f", "d")) {
            return StringUtils.substring(id, 1);
        }
        return id;
    }
}
