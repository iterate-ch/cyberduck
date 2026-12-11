package ch.cyberduck.core.shared;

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

import ch.cyberduck.core.Path;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Tags;
import ch.cyberduck.core.tags.TagsCollection;

import java.util.Set;

/**
 * Store tags locally per bookmark and remote path.
 */
public class DefaultTagsFeature implements Tags {

    private final Session<?> session;
    private final TagsCollection collection;

    public DefaultTagsFeature(final Session<?> session) {
        this(session, TagsCollection.defaultCollection());
    }

    public DefaultTagsFeature(final Session<?> session, final TagsCollection collection) {
        this.session = session;
        this.collection = collection;
    }

    @Override
    public Set<String> get(final Path file) throws BackgroundException {
        return collection.get(session.getHost().getUuid(), file.getAbsolute());
    }

    @Override
    public void set(final Path file, final Set<String> tags) throws BackgroundException {
        collection.set(session.getHost().getUuid(), file.getAbsolute(), tags);
    }

    @Override
    public void move(final Path source, final Path target) throws BackgroundException {
        collection.move(session.getHost().getUuid(), source.getAbsolute(), target.getAbsolute(), source.isDirectory());
    }

    @Override
    public void delete(final Path file) throws BackgroundException {
        collection.delete(session.getHost().getUuid(), file.getAbsolute(), file.isDirectory());
    }
}
