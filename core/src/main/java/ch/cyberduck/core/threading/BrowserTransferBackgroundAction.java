package ch.cyberduck.core.threading;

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

import ch.cyberduck.core.Controller;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.SessionPoolFactory;
import ch.cyberduck.core.TransferPromptControllerFactory;
import ch.cyberduck.core.pool.SessionPool;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferAdapter;
import ch.cyberduck.core.transfer.TransferCallback;
import ch.cyberduck.core.transfer.OnceTransferCallback;
import ch.cyberduck.core.transfer.TransferOptions;
import ch.cyberduck.core.transfer.TransferProgress;
import ch.cyberduck.core.transfer.TransferPrompt;
import ch.cyberduck.core.transfer.TransferQueue;

public class BrowserTransferBackgroundAction extends TransferBackgroundAction {
    private final Transfer transfer;
    private final TransferCallback callback;

    public BrowserTransferBackgroundAction(final Controller controller, final SessionPool pool, final TransferQueue queue,
                                           final Transfer transfer, final TransferCallback callback) {
        this(controller, pool, queue, transfer, callback, TransferPromptControllerFactory.get(controller, transfer, pool, SessionPool.DISCONNECTED));
    }

    public BrowserTransferBackgroundAction(final Controller controller, final SessionPool pool, final TransferQueue queue,
                                           final Transfer transfer, final TransferCallback callback, final TransferPrompt prompt) {
        super(controller, pool,
            transfer.getType() == Transfer.Type.copy ? SessionPoolFactory.create(controller, transfer.getDestination()) : SessionPool.DISCONNECTED,
                queue, new BrowserTransferAdapter(controller), controller, transfer, new TransferOptions(), prompt);
        this.transfer = transfer;
        this.callback = new OnceTransferCallback(callback);
    }

    @Override
    public void cancel() {
        final boolean running = this.isRunning();
        super.cancel();
        if(!running) {
            // Canceled before start will not run finish
            callback.incomplete(transfer);
        }
    }

    @Override
    public void finish() {
        if(transfer.isComplete()) {
            callback.complete(transfer);
        }
        else {
            callback.incomplete(transfer);
        }
        super.finish();
    }

    private static class BrowserTransferAdapter extends TransferAdapter {
        private final ProgressListener listener;

        public BrowserTransferAdapter(final ProgressListener listener) {
            this.listener = listener;
        }

        @Override
        public void transferDidProgress(final Transfer transfer, final TransferProgress status) {
            listener.message(status.getProgress());
            super.transferDidProgress(transfer, status);
        }
    }
}
