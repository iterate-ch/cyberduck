package ch.cyberduck.core.features;

/*
 * Copyright (c) 2002-2017 iterate GmbH. All rights reserved.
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
import ch.cyberduck.core.transfer.TransferStatus;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Optional
public interface Metadata {
    /**
     * Marker for metadata not retrieved. Compare by identity to distinguish from file without metadata on server
     */
    Map<String, String> EMPTY = Collections.unmodifiableMap(new HashMap<>());

    Map<String, String> getDefault(Path file);

    Map<String, String> getMetadata(Path file) throws BackgroundException;

    default void setMetadata(Path file, Map<String, String> metadata) throws BackgroundException {
        this.setMetadata(file, new TransferStatus().setMetadata(metadata));
    }

    /**
     * @param file   File
     * @param status Metadata to write. Implementations skipping entries exceeding limits of the protocol replace the
     *               metadata in the status with the metadata written. Response with attributes of file after the update
     *               if available
     */
    void setMetadata(Path file, TransferStatus status) throws BackgroundException;
}
