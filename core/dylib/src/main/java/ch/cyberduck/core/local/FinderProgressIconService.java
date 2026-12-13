package ch.cyberduck.core.local;

/*
 * Copyright (c) 2002-2022 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.Local;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferProgress;
import ch.cyberduck.core.transfer.TransferStatus;

import org.rococoa.cocoa.foundation.FoundationConstants;
import org.rococoa.cocoa.foundation.NSProgress;
import org.rococoa.cocoa.foundation.NSURL;

public class FinderProgressIconService implements IconService {

    @Override
    public Icon get(final Transfer.Type type, final Local file) {
        return new FinderProgressIcon(type, file);
    }

    private static final class FinderProgressIcon implements Icon {
        private final NSProgress progress;

        public FinderProgressIcon(final Transfer.Type type, final Local file) {
            progress = NSProgress.CLASS.discreteProgressWithTotalUnitCount(0L);
            progress.setKind(FoundationConstants.NSProgressKindFile().toString());
            progress.setCancellable(false);
            progress.setPausable(false);
            switch(type) {
                case download:
                    progress.setFileOperationKind(FoundationConstants.NSProgressFileOperationKindDownloading().toString());
                    break;
                case upload:
                    progress.setFileOperationKind(FoundationConstants.NSProgressFileOperationKindUploading().toString());
                    break;
            }
            progress.setFileURL(NSURL.CLASS.fileURLWithPath(file.getAbsolute()));
            progress.publish();
        }

        @Override
        public boolean update(final TransferProgress status) {
            if(TransferStatus.UNKNOWN_LENGTH == status.getSize()) {
                return false;
            }
            if(TransferStatus.UNKNOWN_LENGTH == status.getTransferred()) {
                return false;
            }
            progress.setTotalUnitCount(status.getSize());
            progress.setCompletedUnitCount(status.getTransferred());
            return true;
        }

        @Override
        public boolean remove() {
            progress.unpublish();
            return true;
        }
    }
}
