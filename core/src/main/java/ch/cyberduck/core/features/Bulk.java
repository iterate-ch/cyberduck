package ch.cyberduck.core.features;

/*
 * Copyright (c) 2002-2016 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferItem;
import ch.cyberduck.core.transfer.TransferStatus;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * Alllow to invoke any action required before or after a file transfer
 */
@Optional
public interface Bulk<R> {
    /**
     * Prior transfer is started
     *
     * @param type     Transfer Type
     * @param files    Map of files with status
     * @param callback Callback to user
     * @return Upload Id from server
     */
    R pre(Transfer.Type type, Map<TransferItem, TransferStatus> files, ConnectionCallback callback) throws BackgroundException;

    /**
     * Invoked for every file found while listing directories when transferring incrementally. Not invoked for root
     * items of transfer passed to {@link #pre(Transfer.Type, Map, ConnectionCallback)}.
     *
     * @param type     Transfer Type
     * @param file     File found while listing directory
     * @param status   Transfer status determined by filter
     * @param parent   Transfer status of parent directory previously passed to this method or to
     *                 {@link #pre(Transfer.Type, Map, ConnectionCallback)} for root items
     * @param callback Callback to user
     * @see Flags#incremental
     */
    default void prepare(final Transfer.Type type, final TransferItem file, final TransferStatus status, final TransferStatus parent,
            final ConnectionCallback callback) throws BackgroundException {
        // No-op by default
    }

    /**
     * After transfer is complete
     *
     * @param type     Transfer Type
     * @param files    Map of files with status
     * @param callback Callback to user
     */
    void post(Transfer.Type type, Map<TransferItem, TransferStatus> files, ConnectionCallback callback) throws BackgroundException;

    /**
     * @param type  Transfer Type
     * @param roots Root items of transfer
     * @return True if files can be transferred while still listing directories
     * @see Flags#incremental
     */
    default boolean isIncremental(final Transfer.Type type, final List<TransferItem> roots) throws BackgroundException {
        return this.features(type, roots).contains(Flags.incremental);
    }

    /**
     * @param type  Transfer Type
     * @param roots Root items of transfer
     * @return Supported features
     */
    default EnumSet<Flags> features(final Transfer.Type type, final List<TransferItem> roots) throws BackgroundException {
        return EnumSet.noneOf(Flags.class);
    }

    /**
     * Feature flags
     */
    enum Flags {
        /**
         * Sufficient to invoke {@link #pre(Transfer.Type, Map, ConnectionCallback)} with the root items of a transfer
         * and {@link #prepare(Transfer.Type, TransferItem, TransferStatus, ConnectionCallback)} for every file found
         * while listing directories, allowing to transfer files while still listing directories. Otherwise
         * {@link #pre(Transfer.Type, Map, ConnectionCallback)} must be invoked with the complete set of files
         * including all descendants of directories prior to transferring any file.
         */
        incremental
    }
}
