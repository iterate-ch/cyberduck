package ch.cyberduck.core.nio;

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

import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.LocalAttributes;
import ch.cyberduck.core.LocalFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.Permission;
import ch.cyberduck.core.StaticPermission;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.AttributesAdapter;
import ch.cyberduck.core.features.AttributesFinder;

import java.nio.file.Files;
import java.nio.file.LinkOption;

public class LocalAttributesFinderFeature implements AttributesFinder, AttributesAdapter<java.nio.file.Path> {

    private final LocalSession session;

    public LocalAttributesFinderFeature(final LocalSession session) {
        this.session = session;
    }

    @Override
    public PathAttributes find(final Path file, final ListProgressListener listener) throws BackgroundException {
        final java.nio.file.Path path = session.toPath(file);
        if(!file.isRoot()) {
            if(!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
                throw new NotfoundException(file.getAbsolute());
            }
        }
        return this.toAttributes(path);
    }

    /**
     * @return Snapshot of attributes read from filesystem
     */
    @Override
    public PathAttributes toAttributes(final java.nio.file.Path file) {
        final LocalAttributes local = LocalFactory.get(file.toString()).attributes();
        return new DefaultPathAttributes()
                .setSize(local.getSize())
                .setModificationDate(local.getModificationDate())
                .setCreationDate(local.getCreationDate())
                .setAccessedDate(local.getAccessedDate())
                .setOwner(local.getOwner())
                .setGroup(local.getGroup())
                .setPermission(new SnapshotPermission(local.getPermission()));
    }

    /**
     * Permission read once retaining effective access checks not derived from mode
     */
    private static final class SnapshotPermission extends StaticPermission {
        private final boolean readable;
        private final boolean writable;
        private final boolean executable;

        public SnapshotPermission(final Permission other) {
            super(other);
            this.readable = other.isReadable();
            this.writable = other.isWritable();
            this.executable = other.isExecutable();
        }

        @Override
        public boolean isReadable() {
            return readable;
        }

        @Override
        public boolean isWritable() {
            return writable;
        }

        @Override
        public boolean isExecutable() {
            return executable;
        }
    }
}
