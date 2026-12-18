package ch.cyberduck.core.worker;

/*
 * Copyright (c) 2002-2014 David Kocher. All rights reserved.
 * http://cyberduck.ch/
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
 *
 * Bug fixes, suggestions and comments should be sent to feedback@cyberduck.ch
 */

import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.transfer.TransferStatus;

import java.util.concurrent.Callable;

public abstract class TransferWorker<T> extends Worker<T> {

    public interface TransferCallable extends Callable<TransferStatus> {
        TransferStatus call() throws BackgroundException;

        /**
         * @return Order to run queued tasks with transfers preferred over preparing files and listing directories but
         * preparing directories preferred over transfers
         */
        default Priority getPriority() {
            return Priority.transfer;
        }

        /**
         * @return Depth in file hierarchy to prefer files closer to the root of the transfer with same priority
         */
        default int getDepth() {
            return 0;
        }
    }

    /**
     * Order of queued tasks
     */
    public enum Priority {
        /**
         * Determine transfer status of directory. Preferred over transfers to submit listing children without delay
         * when transferring incrementally
         */
        directory,
        /**
         * Transfer file
         */
        transfer,
        /**
         * Determine transfer status of file
         */
        prepare,
        /**
         * List directory
         */
        list
    }
}
