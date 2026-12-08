package ch.cyberduck.core.features;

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
import ch.cyberduck.core.exception.BackgroundException;

import java.util.Set;

/**
 * User-defined tags for files and folders. Implementations may store tags locally or with the
 * protocol using object metadata or properties.
 */
@Optional
public interface Tags {

    /**
     * @param file File or folder
     * @return True when tags can be assigned to this path. Hidden versions and pending uploads share the
     * absolute path with the online file and must not be tagged.
     */
    static boolean isSupported(final Path file) {
        return !file.attributes().isDuplicate() && !file.getType().contains(Path.Type.upload);
    }

    /**
     * @param file File or folder
     * @return Tags assigned to file
     */
    Set<String> get(Path file) throws BackgroundException;

    /**
     * @param file File or folder
     * @param tags Tags to assign. An empty set removes all tags.
     */
    void set(Path file, Set<String> tags) throws BackgroundException;

    /**
     * Move tags for file and all its children after a rename or move.
     *
     * @param source Original file
     * @param target New file
     */
    default void move(Path source, Path target) throws BackgroundException {
        //
    }

    /**
     * Remove tags for file and all its children after deletion.
     *
     * @param file Deleted file
     */
    default void delete(Path file) throws BackgroundException {
        //
    }
}
