package ch.cyberduck.core.worker;

/*
 * Copyright (c) 2002-2013 David Kocher. All rights reserved.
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
 * Bug fixes, suggestions and comments should be sent to:
 * feedback@cyberduck.ch
 */

import ch.cyberduck.core.*;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.TransferCanceledException;
import ch.cyberduck.core.exception.TransferStatusCanceledException;
import ch.cyberduck.core.features.Bulk;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.local.IconService;
import ch.cyberduck.core.local.IconServiceFactory;
import ch.cyberduck.core.notification.NotificationService;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.core.threading.TransferBackgroundActionState;
import ch.cyberduck.core.transfer.SynchronizingTransferErrorCallback;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferAction;
import ch.cyberduck.core.transfer.TransferErrorCallback;
import ch.cyberduck.core.transfer.TransferItem;
import ch.cyberduck.core.transfer.TransferOptions;
import ch.cyberduck.core.transfer.TransferPathFilter;
import ch.cyberduck.core.transfer.TransferPrompt;
import ch.cyberduck.core.transfer.TransferSpeedometer;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.transfer.TransferStreamListener;
import ch.cyberduck.core.transfer.download.IconServiceStreamListener;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.concurrent.ConcurrentUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.text.MessageFormat;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.stream.Collectors;

public abstract class AbstractTransferWorker extends TransferWorker<Boolean> {
    private static final Logger log = LogManager.getLogger(AbstractTransferWorker.class);

    private final SleepPreventer sleep = SleepPreventerFactory.get();
    private final NotificationService notification;
    private final Transfer transfer;
    /**
     * Overwrite prompt
     */
    private final TransferPrompt prompt;
    /**
     * Error prompt
     */
    private final TransferErrorCallback error;
    private final ConnectionCallback connect;
    private final TransferOptions options;
    private final TransferSpeedometer meter;
    /**
     * Transfer status determined by filters
     */
    private final Map<TransferItem, TransferStatus> table;
    /**
     * Workload
     */
    private final Cache<TransferItem> cache;
    private final ProgressListener progress;
    private final StreamListener stream;
    /**
     * Transfer files while still listing directories
     */
    private volatile boolean incremental;
    /**
     * Identifier of run for logging
     */
    private final AtomicInteger generation = new AtomicInteger();
    /**
     * Replaced when a run starts and when it finishes to discard tasks submitted by a previous run that failed while
     * tasks were still listing directories, preparing or transferring files
     */
    private volatile Run current = new Run();
    /**
     * Shared lock held by tasks while checking their run is current and updating the transfer table or size. Exclusive
     * lock held to invalidate the run before clearing the table.
     */
    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    public AbstractTransferWorker(final Transfer transfer, final TransferOptions options,
                                  final TransferPrompt prompt, final TransferSpeedometer meter,
                                  final TransferErrorCallback error,
                                  final ProgressListener progress,
                                  final StreamListener stream,
                                  final ConnectionCallback connect,
                                  final NotificationService notification) {
        this(transfer, options, prompt, meter, error, progress, stream, connect, notification, new TransferItemCache(Integer.MAX_VALUE));
    }

    public AbstractTransferWorker(final Transfer transfer, final TransferOptions options,
                                  final TransferPrompt prompt, final TransferSpeedometer meter,
                                  final TransferErrorCallback error,
                                  final ProgressListener progress,
                                  final StreamListener stream,
                                  final ConnectionCallback connect,
                                  final NotificationService notification,
                                  final Cache<TransferItem> cache) {
        this(transfer, options, prompt, meter, error, progress, stream, connect, notification, cache, new ConcurrentHashMap<>());
    }

    public AbstractTransferWorker(final Transfer transfer, final TransferOptions options,
                                  final TransferPrompt prompt, final TransferSpeedometer meter,
                                  final TransferErrorCallback error,
                                  final ProgressListener progress,
                                  final StreamListener stream,
                                  final ConnectionCallback connect,
                                  final NotificationService notification,
                                  final Cache<TransferItem> cache,
                                  final Map<TransferItem, TransferStatus> table) {
        this.transfer = transfer;
        this.options = options;
        this.prompt = prompt;
        this.meter = meter;
        this.error = new SynchronizingTransferErrorCallback(error);
        this.progress = progress;
        this.stream = stream;
        this.connect = connect;
        this.notification = notification;
        this.cache = cache;
        this.table = table;
    }

    protected enum Connection {
        source,
        destination
    }

    /**
     * Submit transfer to pool
     *
     * @param callable Repeatable
     * @return Future transfer status
     * @throws BackgroundException On transfer failure when executed instantly
     */
    protected abstract Future<TransferStatus> submit(TransferCallable callable) throws BackgroundException;

    /**
     * Borrow session from pool for transfer
     */
    protected abstract Session<?> borrow(Connection type) throws BackgroundException;

    /**
     * Release session from pool for transfer
     */
    protected abstract void release(Session<?> session, Connection type, BackgroundException failure);

    @Override
    public Boolean initialize() {
        return false;
    }

    @Override
    public void cancel() {
        for(Map.Entry<TransferItem, TransferStatus> entry : table.entrySet()) {
            final TransferItem item = entry.getKey();
            final TransferStatus status = entry.getValue();
            for(TransferStatus segment : status.getSegments()) {
                log.warn("Cancel segment {} of item {}", segment, item);
                segment.setCanceled();
            }
        }
        super.cancel();
    }

    public void await() throws BackgroundException {
        // No need to implement for single threaded transfer
    }

    @Override
    public Boolean run(final Session<?> source) throws BackgroundException {
        final String lock = sleep.lock();
        final Session<?> destination = this.borrow(Connection.destination);
        try {
            log.debug("Start transfer with prompt {} and options {}", prompt, options);
            // Determine the filter to match files against
            final TransferAction action = transfer.action(source, destination, options.resumeRequested, options.reloadRequested, prompt,
                    new DisabledListProgressListener() {
                        @Override
                        public void message(final String message) {
                            progress.message(message);
                        }
                    });
            log.debug("Selected transfer action {}", action);
            if(action.equals(TransferAction.cancel)) {
                log.info("Transfer {} canceled by user", this);
                throw new TransferCanceledException();
            }
            // Reset the cached size of the transfer and progress value
            transfer.reset();

            // Normalize Paths before preparing
            transfer.normalize();

            final Run run = this.invalidate();
            incremental = this.isIncremental(source);
            log.debug("Transfer files while listing directories {}", incremental);
            transfer.setListing(incremental);
            // Calculate information about the files in advance to give progress information. When transferring
            // incrementally, only root items are prepared before starting to transfer
            for(TransferItem next : transfer.getRoots()) {
                // Check if parent directory is found in set to determine status
                this.prepare(next.remote, next.local, new TransferStatus()
                        .setExists(transfer.getRoots().stream().noneMatch(f -> next.remote.isChild(f.remote))), action, true, run);
            }
            this.await();
            meter.reset();
            transfer.pre(source, destination, table, transfer.filter(source, destination, action, progress), error, progress, connect);
            // Root directories to list when transferring incrementally
            final List<TransferItem> directories = incremental ? transfer.getRoots().stream()
                    .filter(next -> next.remote.isDirectory() && table.containsKey(next)).collect(Collectors.toList()) : Collections.emptyList();
            if(directories.isEmpty()) {
                // Size of transfer determined before transferring any file
                run.discovered();
            }
            // Transfer all files sequentially
            for(TransferItem next : transfer.getRoots()) {
                this.transfer(next, action, run);
            }
            if(!directories.isEmpty()) {
                for(TransferItem next : directories) {
                    // Prepare and transfer children while listing
                    this.list(next.remote, next.local, table.get(next), action, run);
                }
                // Clear listing flag once all directories are listed and files prepared while files are still transferred
                run.discovered();
            }
            this.await();
            transfer.setListing(false);
            transfer.post(source, destination, table, error, progress, connect);
            // Close transfer thread pool
            this.shutdown(true);
        }
        finally {
            // Discard tasks of failed run still listing or preparing before clearing its state
            this.invalidate();
            this.release(source, Connection.source, null);
            this.release(destination, Connection.destination, null);
            if(transfer.isReset()) {
                notification.notify(transfer.getName(), transfer.getUuid(), transfer.isComplete() ?
                        String.format("%s complete", StringUtils.capitalize(transfer.getType().name())) :
                        "Transfer incomplete", transfer.getName());
            }
            sleep.release(lock);
            transfer.setListing(false);
            table.clear();
            cache.clear();
        }
        return true;
    }

    /**
     * To be called before any file is actually transferred
     *
     * @param file   File to transfer
     * @param action Transfer action for existing files
     */
    public Future<TransferStatus> prepare(final Path file, final Local local, final TransferStatus parent, final TransferAction action) throws BackgroundException {
        return this.prepare(file, local, parent, action, true, current);
    }

    /**
     * @param file   File to transfer
     * @param local  Local file
     * @param parent Transfer status of parent directory
     * @param action Transfer action for existing files
     * @param root   Root item of transfer. When transferring incrementally, directories for root items are created and
     *               root items are transferred after all root items are prepared.
     * @param run    Run submitting task
     */
    private Future<TransferStatus> prepare(final Path file, final Local local, final TransferStatus parent, final TransferAction action,
                                           final boolean root, final Run run) throws BackgroundException {
        log.debug("Find transfer status of {} for transfer {}", file, this);
        if(this.isCanceled()) {
            throw new TransferStatusCanceledException();
        }
        if(prompt.isSelected(new TransferItem(file, local))) {
            return this.discover(run, new RetryTransferCallable(transfer.getSource()) {
                @Override
                public int getDepth() {
                    return depth(file);
                }

                @Override
                public TransferStatus call() throws BackgroundException {
                    if(isStale(run)) {
                        return null;
                    }
                    final TransferStatus status = this.prepare();
                    if(null == status) {
                        return null;
                    }
                    if(incremental && !root) {
                        // Start transfer without awaiting the status of other files
                        transfer(new TransferItem(file, local), action, run);
                        if(file.isDirectory()) {
                            // Prepare and transfer children
                            list(file, local, status, action, run);
                        }
                    }
                    return status;
                }

                @Override
                public Priority getPriority() {
                    // Directory must be prepared before listing children
                    return file.isDirectory() ? Priority.directory : Priority.prepare;
                }

                /**
                 * Retry with new connections released before with failure
                 *
                 * @return Transfer status determined by filter or null when skipped
                 */
                private TransferStatus prepare() throws BackgroundException {
                    parent.validate();
                    progress.message(MessageFormat.format(LocaleFactory.localizedString("Prepare {0} ({1})", "Status"),
                            file.getName(), action.getTitle()));
                    try {
                        while(true) {
                            final Session<?> source = borrow(Connection.source);
                            final Session<?> destination = borrow(Connection.destination);
                            BackgroundException failure = null;
                            try {
                                return this.prepare(source, destination);
                            }
                            catch(BackgroundException e) {
                                failure = e;
                            }
                            finally {
                                release(source, Connection.source, failure);
                                release(destination, Connection.destination, failure);
                            }
                            if(this.retry(failure, progress, new TransferBackgroundActionState(parent))) {
                                // Retry immediately
                                continue;
                            }
                            // Prompt to continue or abort for application errors with status of file instead of parent
                            if(ignore(new TransferItem(file, local), failed(file, local, failure), failure)) {
                                // Continue
                                log.warn("Ignore transfer failure {}", failure.getMessage());
                                return null;
                            }
                            throw new TransferCanceledException(failure);
                        }
                    }
                    finally {
                        // Once status is determined, file is skipped or failure is ignored
                        transfer.prepared(new TransferItem(file, local));
                    }
                }

                /**
                 * @return Transfer status determined by filter or null when skipped
                 */
                private TransferStatus prepare(final Session<?> source, final Session<?> destination) throws BackgroundException {
                    // Determine transfer filter implementation from selected overwrite action
                    final TransferPathFilter filter = transfer.filter(source, destination, action, progress);
                    // Only prepare the path it will be actually transferred
                    if(!filter.accept(file, local, parent, progress)) {
                        log.info("Skip file {} by filter {} for transfer {}", file, filter, this);
                        transfer.addSize(0L);
                        transfer.addTransferred(0L);
                        return null;
                    }
                    log.info("Accepted file {} in transfer {}", file, this);
                    // Determine transfer status
                    final TransferStatus status = filter.prepare(file, local, parent, progress);
                    if(!put(run, new TransferItem(file, local), status)) {
                        // Do not add to transfer status of subsequent run
                        return null;
                    }
                    final TransferItem item = new TransferItem(
                            status.getRename().remote != null ? status.getRename().remote : file,
                            status.getRename().local != null ? status.getRename().local : local
                    );
                    // Apply filter
                    filter.apply(item.remote, item.local, status, progress);
                    if(incremental) {
                        if(!root) {
                            // Bulk features for file and create directory prior listing and transferring children
                            transfer.pre(source, destination, new TransferItem(file, local), status, parent, filter, progress, connect);
                        }
                    }
                    else if(file.isDirectory()) {
                        // Call recursively for all children
                        final List<TransferItem> children = transfer.list(source, file, local, new WorkerListProgressListener(AbstractTransferWorker.this, progress));
                        // Put into cache for later reference when transferring
                        cache.put(item, new AttributedList<>(children));
                        // Call recursively
                        for(TransferItem f : children) {
                            // Change download path relative to parent local folder
                            AbstractTransferWorker.this.prepare(f.remote, f.local, status, action, false, run);
                        }
                    }
                    // Add transfer length to total bytes. Only after creating directory and listing children to
                    // not count twice when retrying after failure
                    if(!count(run, status)) {
                        return null;
                    }
                    log.info("Determined transfer status {} of {} for transfer {}", status, file, this);
                    return status;
                }

                @Override
                public String toString() {
                    final StringBuilder sb = new StringBuilder("TransferCallable{");
                    sb.append("file=").append(file);
                    sb.append(", local=").append(local);
                    sb.append('}');
                    return sb.toString();
                }
            });
        }
        else {
            log.info("Skip unchecked file {} for transfer {}", file, this);
            transfer.prepared(new TransferItem(file, local));
        }
        return null;
    }

    /**
     * List children of directory and submit to prepare and transfer each child when transferring incrementally
     *
     * @param directory Directory to list
     * @param local     Local directory
     * @param status    Transfer status of directory
     * @param action    Transfer action for existing files
     * @param run       Run submitting task
     */
    private Future<TransferStatus> list(final Path directory, final Local local, final TransferStatus status, final TransferAction action,
                                        final Run run) throws BackgroundException {
        if(this.isCanceled()) {
            throw new TransferStatusCanceledException();
        }
        return this.discover(run, new RetryTransferCallable(transfer.getSource()) {
            @Override
            public int getDepth() {
                return depth(directory);
            }

            @Override
            public TransferStatus call() throws BackgroundException {
                if(isStale(run)) {
                    return null;
                }
                status.validate();
                final List<TransferItem> children = this.list();
                if(null == children) {
                    return null;
                }
                for(TransferItem f : children) {
                    if(isStale(run)) {
                        return null;
                    }
                    // Change download path relative to parent local folder
                    prepare(f.remote, f.local, status, action, false, run);
                }
                return status;
            }

            @Override
            public Priority getPriority() {
                return Priority.list;
            }

            /**
             * Retry with new connection released before with failure
             *
             * @return Children or null when failure is ignored
             */
            private List<TransferItem> list() throws BackgroundException {
                while(true) {
                    final Session<?> source = borrow(Connection.source);
                    BackgroundException failure = null;
                    try {
                        return transfer.list(source, directory, local, new WorkerListProgressListener(AbstractTransferWorker.this, progress));
                    }
                    catch(BackgroundException e) {
                        failure = e;
                    }
                    finally {
                        release(source, Connection.source, failure);
                    }
                    if(this.retry(failure, progress, new TransferBackgroundActionState(status))) {
                        // Retry immediately
                        continue;
                    }
                    // Prompt to continue or abort for application errors with status of directory
                    if(ignore(new TransferItem(directory, local), failed(directory, local, failure), failure)) {
                        // Continue
                        log.warn("Ignore failure listing {}. {}", directory, failure.getMessage());
                        return null;
                    }
                    throw new TransferCanceledException(failure);
                }
            }

            @Override
            public String toString() {
                final StringBuilder sb = new StringBuilder("ListTransferCallable{");
                sb.append("directory=").append(directory);
                sb.append(", local=").append(local);
                sb.append('}');
                return sb.toString();
            }
        });
    }

    /**
     * Submit task listing directory or preparing file counted as pending discovery of run until completed
     *
     * @param run      Run submitting task
     * @param callable Task listing directory or preparing file
     */
    private Future<TransferStatus> discover(final Run run, final TransferCallable callable) throws BackgroundException {
        // Count only once when run inline and rejected or failing
        final AtomicBoolean pending = new AtomicBoolean(true);
        run.discover();
        try {
            return this.submit(new TransferCallable() {
                @Override
                public TransferStatus call() throws BackgroundException {
                    try {
                        return callable.call();
                    }
                    finally {
                        if(pending.compareAndSet(true, false)) {
                            run.discovered();
                        }
                    }
                }

                @Override
                public Priority getPriority() {
                    return callable.getPriority();
                }

                @Override
                public int getDepth() {
                    return callable.getDepth();
                }

                @Override
                public String toString() {
                    return callable.toString();
                }
            });
        }
        catch(BackgroundException e) {
            if(pending.compareAndSet(true, false)) {
                run.discovered();
            }
            throw e;
        }
    }

    /**
     * Add transfer status of file to table
     *
     * @return False if task was submitted by a previous run and status is discarded
     */
    private boolean put(final Run run, final TransferItem item, final TransferStatus status) {
        final Lock shared = lock.readLock();
        shared.lock();
        try {
            if(isStale(run)) {
                return false;
            }
            table.put(item, status);
            return true;
        }
        finally {
            shared.unlock();
        }
    }

    /**
     * Add length of file to size of transfer and skipped bytes to transferred
     *
     * @return False if task was submitted by a previous run and the size of the current run is unchanged
     */
    private boolean count(final Run run, final TransferStatus status) {
        final Lock shared = lock.readLock();
        shared.lock();
        try {
            if(isStale(run)) {
                return false;
            }
            transfer.addSize(status.getLength() + status.getOffset());
            // Add skipped bytes
            transfer.addTransferred(status.getOffset());
            return true;
        }
        finally {
            shared.unlock();
        }
    }

    /**
     * Discard tasks submitted by the current run awaiting any task updating the transfer table or size
     *
     * @return New current run
     */
    private Run invalidate() {
        final Lock exclusive = lock.writeLock();
        exclusive.lock();
        try {
            return current = new Run();
        }
        finally {
            exclusive.unlock();
        }
    }

    /**
     * @param run Run that submitted task
     * @return True if task was submitted by a previous run and must not add work to the current run
     */
    private boolean isStale(final Run run) {
        if(run != current) {
            log.warn("Discard task submitted by previous run {}", run);
            return true;
        }
        return false;
    }

    /**
     * Tasks submitted by a single run of the transfer
     */
    private final class Run {
        private final int id = generation.incrementAndGet();
        /**
         * Number of tasks listing directories or preparing files not yet completed. Initially held by run until all
         * root items are scheduled.
         */
        private final AtomicInteger discovering = new AtomicInteger(1);

        private void discover() {
            discovering.incrementAndGet();
        }

        /**
         * Clear listing flag of transfer when the last pending task listing directories or preparing files completed
         */
        private void discovered() {
            if(discovering.decrementAndGet() == 0) {
                if(!isStale(this)) {
                    log.debug("Finished listing directories and preparing files in run {}", this);
                    transfer.setListing(false);
                }
            }
        }

        @Override
        public String toString() {
            return String.format("Run{id=%d}", id);
        }
    }

    /**
     * @param source Connection to source server of transfer
     * @return True to transfer files while still listing directories
     */
    protected boolean isIncremental(final Session<?> source) throws BackgroundException {
        switch(transfer.getType()) {
            case download:
            case upload:
                break;
            default:
                // Requires comparing both sides or bulk features of destination
                return false;
        }
        // Separate setting for downloads and uploads
        if(!HostPreferencesFactory.get(transfer.getSource()).getBoolean(String.format("queue.%s.incremental", transfer.getType().name()))) {
            return false;
        }
        final Bulk<?> bulk = source.getFeature(Bulk.class);
        if(null == bulk) {
            return true;
        }
        return bulk.isIncremental(transfer.getType(), transfer.getRoots());
    }

    /**
     * @return Number of path segments
     */
    private static int depth(final Path file) {
        return StringUtils.countMatches(file.getAbsolute(), Path.DELIMITER);
    }

    /**
     * Prompt to ignore failure unless transfer is already canceled or thread is interrupted
     *
     * @param item    File failed to transfer
     * @param status  Transfer status of file
     * @param failure Failure transferring file
     * @return True to ignore failure and continue. False to abort transfer
     */
    private boolean ignore(final TransferItem item, final TransferStatus status, final BackgroundException failure) throws BackgroundException {
        if(this.isCanceled() || Thread.currentThread().isInterrupted()) {
            log.warn("Skip prompt for failure {} of {} in canceled transfer", failure, item);
            return false;
        }
        return error.prompt(item, status, failure, table.size());
    }

    /**
     * Status of file failed to prepare to pass to error callback
     *
     * @param file    File to transfer
     * @param local   Local file
     * @param failure Failure preparing file
     * @return Status determined by filter when failure occurred after prepare or new status with length of source file
     */
    protected TransferStatus failed(final Path file, final Local local, final BackgroundException failure) {
        final TransferStatus prepared = table.get(new TransferItem(file, local));
        if(prepared != null) {
            // Failure after status was determined by filter. Copy to leave status in table unchanged
            return new TransferStatus(prepared).setFailure(failure);
        }
        final TransferStatus status = new TransferStatus().setFailure(failure);
        if(file.isFile()) {
            switch(transfer.getType()) {
                case upload:
                    if(local != null) {
                        status.setLength(local.attributes().getSize());
                    }
                    break;
                case download:
                case copy:
                case move:
                    status.setLength(file.attributes().getSize());
                    break;
            }
        }
        return status;
    }

    /**
     * @param item   File to transfer
     * @param action Transfer action for existing files
     */
    public Future<TransferStatus> transfer(final TransferItem item, final TransferAction action) throws BackgroundException {
        return this.transfer(item, action, current);
    }

    /**
     * @param item   File to transfer
     * @param action Transfer action for existing files
     * @param run    Run submitting task
     */
    private Future<TransferStatus> transfer(final TransferItem item, final TransferAction action, final Run run) throws BackgroundException {
        if(this.isCanceled()) {
            throw new TransferStatusCanceledException();
        }
        // Overall transfer status
        final TransferStatus status;
        final Lock shared = lock.readLock();
        shared.lock();
        try {
            if(isStale(run)) {
                // Do not transfer with status determined by subsequent run
                return ConcurrentUtils.constantFuture(null);
            }
            status = table.get(item);
        }
        finally {
            shared.unlock();
        }
        // Only transfer if accepted by filter and stored in table with transfer status
        if(null != status) {
            // Handle submit of one or more segments
            final List<TransferStatus> segments = status.getSegments();
            for(final TransferStatus segment : segments) {
                this.submit(new RetryTransferCallable(transfer.getSource()) {
                    @Override
                    public int getDepth() {
                        return depth(item.remote);
                    }

                    @Override
                    public TransferStatus call() throws BackgroundException {
                        if(isStale(run)) {
                            // Notify task awaiting all segments
                            segment.setFailure(new ConnectionCanceledException());
                            return segment;
                        }
                        status.validate();
                        if(segment.isComplete()) {
                            log.warn("Skip transferring already completed item {}", item);
                        }
                        else {
                            // Do transfer with retry
                            this.transferSegment(segment);
                            final Session<?> source = borrow(Connection.source);
                            final Session<?> destination = borrow(Connection.destination);
                            try {
                                // Determine transfer filter implementation from selected overwrite action
                                final TransferPathFilter filter = transfer.filter(source, destination, action, progress);
                                // Post process of file.
                                filter.complete(
                                        segment.getRename().remote != null ? segment.getRename().remote : item.remote,
                                        segment.getRename().local != null ? segment.getRename().local : item.local,
                                        segment, progress);
                            }
                            finally {
                                release(source, Connection.source, null);
                                release(destination, Connection.destination, null);
                            }
                        }
                        // Recursive. Children are submitted after listing when transferring incrementally
                        if(item.remote.isDirectory() && !incremental) {
                            if(!cache.isCached(item)) {
                                log.warn("Missing entry for {} in cache", item);
                            }
                            for(TransferItem f : cache.get(item)) {
                                // Recursive
                                transfer(f, action, run);
                            }
                            cache.remove(item);
                        }
                        return segment;
                    }

                    /**
                     * Retry with new connections released before with failure
                     */
                    private void transferSegment(final TransferStatus segment) throws BackgroundException {
                        log.debug("Transfer item {} with status {}", item, segment);
                        final IconService.Icon icon;
                        if(HostPreferencesFactory.get(transfer.getSource()).getBoolean(String.format("queue.%s.icon.update", transfer.getType().name()))) {
                            icon = IconServiceFactory.iconFor(transfer.getType(),
                                    segment.getRename().local != null ? segment.isSegment() ? segment.getRename().local.getParent() : segment.getRename().local : item.local);
                        }
                        else {
                            icon = IconService.disabled;
                        }
                        final BytecountStreamListener counter = new TransferStreamListener(transfer,
                                new IconServiceStreamListener(segment, icon, stream));
                        final Session<?> s = borrow(Connection.source);
                        final Session<?> d = borrow(Connection.destination);
                        BackgroundException failure = null;
                        try {
                            transfer.transfer(s, d,
                                    segment.getRename().remote != null ? segment.getRename().remote : item.remote,
                                    segment.getRename().local != null ? segment.getRename().local : item.local,
                                    options, segment, connect, progress, counter);
                        }
                        catch(BackgroundException e) {
                            failure = e;
                        }
                        finally {
                            release(s, Connection.source, failure);
                            release(d, Connection.destination, failure);
                        }
                        if(null == failure) {
                            if(!segment.isSegment() || segments.stream().allMatch(TransferStatus::isComplete)) {
                                // Remove custom icon once file is transferred regardless of other files in transfer
                                icon.remove();
                            }
                            return;
                        }
                        log.warn("Failure {} transferring segment {} of {}", failure, segment, item);
                        // Determine if we should retry depending on failure type
                        if(this.retry(failure, progress, new TransferBackgroundActionState(status))) {
                            final TransferStatus retry = this.resume(segment, counter);
                            if(null != retry) {
                                // Retry immediately
                                log.info("Retry segment {} of {} with status {}", segment, item, retry);
                                this.transferSegment(segment
                                        // File may have been created by failed attempt
                                        .setExists(retry.isExists())
                                        .setChecksum(retry.getChecksum())
                                        .setLength(retry.getLength())
                                        .setOffset(retry.getOffset())
                                        .setAppend(retry.isAppend()));
                                return;
                            }
                        }
                        log.debug("Cancel retry for segment {} of {}", segment, item);
                        segment.setFailure(failure);
                        // Prompt to continue or abort for application errors
                        if(ignore(item, segment, failure)) {
                            // Continue
                            log.warn("Ignore transfer failure {}", failure.getMessage());
                        }
                        else {
                            throw new TransferCanceledException(failure);
                        }
                    }

                    /**
                     * @param segment Segment failed to transfer
                     * @param counter Bytes counted for failed attempt
                     * @return Status to retry segment or null if not accepted by resume filter
                     */
                    private TransferStatus resume(final TransferStatus segment, final BytecountStreamListener counter) throws BackgroundException {
                        final Session<?> source = borrow(Connection.source);
                        final Session<?> destination = borrow(Connection.destination);
                        try {
                            // Reset cache
                            final TransferPathFilter resume = transfer
                                    .withCache(new PathCache(PreferencesFactory.get().getInteger("transfer.cache.size")))
                                    .filter(source, destination, TransferAction.resume, progress);
                            log.debug("Ask filter {} to accept retry for segment {} of {}", resume, segment, item);
                            if(!resume.accept(
                                    segment.getRename().remote != null ? segment.getRename().remote : item.remote,
                                    segment.getRename().local != null ? segment.getRename().local : item.local, new TransferStatus().setExists(true), progress)) {
                                return null;
                            }
                            log.debug("Determine status for retry of {}", segment);
                            final TransferStatus retry;
                            if(segment.isSegment()) {
                                log.debug("Repeat full length with previous transfer status {} ", segment);
                                // Repeat full length of single segment
                                retry = segment;
                                // Subtract already counted bytes
                                counter.recv(-counter.getRecv());
                                counter.sent(-counter.getSent());
                            }
                            else {
                                // Append to existing file when possible
                                retry = resume.prepare(
                                        segment.getRename().remote != null ? segment.getRename().remote : item.remote,
                                        segment.getRename().local != null ? segment.getRename().local : item.local, new TransferStatus().setExists(true), progress);
                                log.debug("Determined new transfer status {}", retry);
                                // Subtract already counted bytes
                                counter.recv(retry.getOffset() - counter.getRecv());
                                counter.sent(retry.getOffset() - counter.getSent());
                            }
                            return retry;
                        }
                        finally {
                            release(source, Connection.source, null);
                            release(destination, Connection.destination, null);
                        }
                    }

                    @Override
                    public String toString() {
                        final StringBuilder sb = new StringBuilder("RetryTransferCallable{");
                        sb.append("item=").append(item);
                        sb.append(", status=").append(segment);
                        sb.append('}');
                        return sb.toString();
                    }
                });
            }
            return this.submit(new TransferCallable() {
                @Override
                public int getDepth() {
                    return depth(item.remote);
                }

                @Override
                public TransferStatus call() throws BackgroundException {
                    status.validate();
                    if(status.isSegmented()) {
                        // Await completion of all segments
                        boolean complete = true;
                        for(TransferStatus segment : segments) {
                            if(!segment.await()) {
                                log.warn("Failure to complete segment {}.", segment);
                                complete = false;
                            }
                        }
                        if(complete) {
                            status.setComplete();
                            final Session<?> source = borrow(Connection.source);
                            final Session<?> destination = borrow(Connection.destination);
                            try {
                                // Determine transfer filter implementation from selected overwrite action
                                final TransferPathFilter filter = transfer.filter(source, destination, action, progress);
                                // Concatenate segments with completed status set
                                filter.complete(
                                        status.getRename().remote != null ? status.getRename().remote : item.remote,
                                        status.getRename().local != null ? status.getRename().local : item.local,
                                        status, progress);
                            }
                            finally {
                                release(source, Connection.source, null);
                                release(destination, Connection.destination, null);
                            }
                        }
                        else {
                            log.warn("Skip concatenating segments for failed transfer {}", status);
                            status.setFailure(new ConnectionCanceledException());
                        }
                    }
                    return status;
                }

                @Override
                public String toString() {
                    final StringBuilder sb = new StringBuilder("TransferCallable{");
                    sb.append("item=").append(item);
                    sb.append(", status=").append(status);
                    sb.append('}');
                    return sb.toString();
                }
            });
        }
        else {
            log.warn("Skip file {} with unknown transfer status", item);
        }
        return ConcurrentUtils.constantFuture(null);
    }

    /**
     * @param gracefully Await completion of submitted tasks. Otherwise discard queued and interrupt running tasks
     *                   without waiting for termination
     */
    protected void shutdown(final boolean gracefully) {
        // No-op
    }

    @Override
    public String getActivity() {
        switch(transfer.getType()) {
            case download:
                return LocaleFactory.localizedString("Download", "Transfer");
            case upload:
                return LocaleFactory.localizedString("Upload", "Transfer");
            case sync:
                return LocaleFactory.localizedString("Download and Upload", "Transfer");
            case move:
                return LocaleFactory.localizedString("Rename", "Transfer");
            case copy:
                return LocaleFactory.localizedString("Copy", "Transfer");
        }
        return BookmarkNameProvider.toString(transfer.getSource());
    }

    public Map<TransferItem, TransferStatus> getStatus() {
        return table;
    }

    public Cache<TransferItem> getCache() {
        return cache;
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("AbstractTransferWorker{");
        sb.append("transfer=").append(transfer);
        sb.append('}');
        return sb.toString();
    }
}
