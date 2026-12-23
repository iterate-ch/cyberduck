package ch.cyberduck.core.threading;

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

import ch.cyberduck.core.Controller;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.UnsupportedException;
import ch.cyberduck.core.worker.DefaultExceptionMappingService;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.concurrent.Callable;

public class BackgroundCallable<T> implements Callable<T> {
    private static final Logger log = LogManager.getLogger(BackgroundCallable.class);

    private final BackgroundAction<T> action;
    private final Controller controller;

    /**
     * Keep client stacktrace
     */
    private final Exception client = new Exception();

    public BackgroundCallable(final BackgroundAction<T> action, final Controller controller) {
        this.action = action;
        this.controller = controller;
    }

    public boolean init() {
        try {
            action.init();
            return true;
        }
        catch(BackgroundException e) {
            action.alert(e);
            log.debug("Invoke cleanup for background action {}", action);
            this.cleanup(null, e);
            return false;
        }
    }

    private void cleanup(final T result, final BackgroundException failure) {
        // Invoke the cleanup on the main thread to let the action synchronize the user interface
        controller.invoke(new ControllerMainAction(controller) {
            @Override
            public void run() {
                try {
                    action.cleanup(result, failure);
                }
                catch(Exception e) {
                    log.error(String.format("Exception %s running cleanup task", e), e);
                }
            }
        });
    }

    @Override
    public T call() {
        log.debug("Running background action {}", action);
        if(action.isCanceled()) {
            // Canceled action yields no result
            return null;
        }
        log.debug("Prepare background action {}", action);
        action.prepare();
        T result = null;
        BackgroundException failure = null;
        try {
            result = this.run();
            log.debug("Return result {} from background action {}", result, action);
            return result;
        }
        catch(BackgroundException e) {
            failure = e;
            // Failed action yields no result
            return null;
        }
        finally {
            try {
                action.finish();
            }
            finally {
                // Failure in listener must not skip cleanup
                log.debug("Invoke cleanup for background action {}", action);
                // Invoke the cleanup on the main thread to let the action synchronize the user interface
                this.cleanup(result, failure);
                log.debug("Releasing lock for background runnable {}", action);
            }
        }
    }

    protected T run() throws BackgroundException {
        try {
            // Execute the action of the runnable
            log.debug("Call background action {}", action);
            return action.call();
        }
        catch(Throwable e) {
            this.failure(client, e);
            // Runtime failure
            final BackgroundException failure = new DefaultExceptionMappingService().map(e);
            if(action.alert(failure)) {
                log.debug("Retry background action {}", action);
                // Retry
                return this.run();
            }
            throw failure;
        }
    }

    protected void failure(final Exception trace, final Throwable failure) {
        try {
            trace.initCause(failure);
        }
        catch(IllegalStateException e) {
            log.warn("Failure overwriting cause for failure {} with {}", trace, failure);
        }
        if(failure instanceof ConnectionCanceledException) {
            log.debug("Canceled running background task {}", action, trace);
        }
        else if(failure instanceof UnsupportedException) {
            log.debug("Unsupported running background task {}", action, trace);
        }
        else {
            log.warn("Failure running background task {}", action, trace);
        }
    }
}
