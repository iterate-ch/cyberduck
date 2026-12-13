package ch.cyberduck.ui.cocoa.datasource;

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

import org.rococoa.cocoa.appkit.NSTableViewDropOperation;
import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.appkit.NSDragOperation;
import org.rococoa.cocoa.foundation.NSString;
import ch.cyberduck.binding.ListDataSource;
import org.rococoa.cocoa.appkit.NSDraggingInfo;
import org.rococoa.cocoa.appkit.NSPasteboard;
import org.rococoa.cocoa.appkit.NSTableColumn;
import org.rococoa.cocoa.appkit.NSTableView;
import org.rococoa.cocoa.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSIndexSet;
import org.rococoa.cocoa.foundation.NSObject;
import ch.cyberduck.core.AbstractCollectionListener;
import ch.cyberduck.core.Collection;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.LocalFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.TransferCollection;
import ch.cyberduck.core.pasteboard.PathPasteboard;
import ch.cyberduck.core.pasteboard.PathPasteboardFactory;
import ch.cyberduck.core.transfer.DownloadTransfer;
import ch.cyberduck.core.transfer.NullTransferFilter;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferFilter;
import ch.cyberduck.core.transfer.TransferItem;
import ch.cyberduck.ui.browser.DownloadDirectoryFinder;
import ch.cyberduck.ui.cocoa.controller.DownloadController;
import ch.cyberduck.ui.cocoa.controller.ProgressController;
import ch.cyberduck.ui.cocoa.controller.TransferControllerFactory;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSUInteger;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class TransferTableDataSource extends ListDataSource {
    private static final Logger log = LogManager.getLogger(TransferTableDataSource.class);

    private final Map<Transfer, ProgressController> controllers
            = new ConcurrentHashMap<>();

    private final AbstractCollectionListener<Transfer> listener = new AbstractCollectionListener<Transfer>() {
        @Override
        public void collectionItemRemoved(final Transfer item) {
            final ProgressController controller = controllers.remove(item);
            if(controller != null) {
                controller.invalidate();
            }
        }
    };

    private TransferFilter filter
            = new NullTransferFilter();

    private final Collection<Transfer> collection
        = TransferCollection.defaultCollection();

    public TransferTableDataSource() {
        collection.addListener(listener);
    }

    @Override
    public void invalidate() {
        collection.removeListener(listener);
        super.invalidate();
    }

    /**
     * @param searchString Filter hostname or file
     */
    public void setFilter(final String searchString) {
        if(StringUtils.isBlank(searchString)) {
            // Revert to the default filter
            this.filter = new NullTransferFilter();
        }
        else {
            // Setting up a custom filter
            this.filter = new TransferFilter() {
                @Override
                public boolean accept(final Transfer transfer) {
                    // Match for path names and hostname
                    for(TransferItem root : transfer.getRoots()) {
                        if(root.remote.getName().toLowerCase(Locale.ROOT).contains(searchString.toLowerCase(Locale.ROOT))) {
                            return true;
                        }
                    }
                    if(transfer.getSource().getHostname().toLowerCase(Locale.ROOT).contains(searchString.toLowerCase(Locale.ROOT))) {
                        return true;
                    }
                    return false;
                }
            };
        }
    }

    /**
     * @return The filtered collection currently to be displayed within the constraints
     */
    public Collection<Transfer> getSource() {
        if(filter instanceof NullTransferFilter) {
            return collection;
        }
        final Collection<Transfer> filtered = new Collection<>(collection);
        // Temporarily remove the transfer from the collection copy
        filtered.removeIf(transfer -> !filter.accept(transfer));
        return filtered;
    }

    @Override
    public NSObject tableView_objectValueForTableColumn_row(final NSTableView view, final NSTableColumn tableColumn, final NSInteger row) {
        return null;
    }

    @Override
    public NSInteger numberOfRowsInTableView(NSTableView view) {
        return new NSInteger(this.getSource().size());
    }

    // ----------------------------------------------------------
    // Drop methods
    // ----------------------------------------------------------

    @Override
    public NSUInteger tableView_validateDrop_proposedRow_proposedDropOperation(final NSTableView view, final NSDraggingInfo draggingInfo,
                                                                               final NSInteger row, final NSUInteger operation) {
        log.debug("tableViewValidateDrop:row:{},operation:{}", row, operation);
        if(draggingInfo.draggingPasteboard().availableTypeFromArray(NSArray.CLASS.arrayWithObject(AppKitConstants.NSPasteboardTypeString().id())) != null) {
            view.setDropRow_dropOperation(row, new NSUInteger(NSTableViewDropOperation.NSTableViewDropAbove));
            return new NSUInteger(NSDragOperation.NSDragOperationCopy);
        }
        for(PathPasteboard pasteboard : PathPasteboardFactory.allDraggingPasteboards()) {
            if(!pasteboard.isEmpty()) {
                view.setDropRow_dropOperation(row, new NSUInteger(NSTableViewDropOperation.NSTableViewDropAbove));
                return new NSUInteger(NSDragOperation.NSDragOperationCopy);
            }
        }
        log.debug("tableViewValidateDrop:DragOperationNone");
        return new NSUInteger(NSDragOperation.NSDragOperationNone);
    }

    /**
     * Invoked by tableView when the mouse button is released over a table view that previously decided to allow a drop.
     *
     * @param draggingInfo contains details on this dragging operation.
     * @param row          The proposed location is row and action is operation.
     */
    @Override
    public boolean tableView_acceptDrop_row_dropOperation(final NSTableView view, final NSDraggingInfo draggingInfo,
                                                          final NSInteger row, final NSUInteger operation) {
        if(draggingInfo.draggingPasteboard().availableTypeFromArray(NSArray.CLASS.arrayWithObject(AppKitConstants.NSPasteboardTypeString().id())) != null) {
            String droppedText = draggingInfo.draggingPasteboard().stringForType(AppKitConstants.NSPasteboardTypeString().toString());// get the data from paste board
            if(StringUtils.isNotBlank(droppedText)) {
                log.info("Dropped text {}", droppedText);
                final DownloadController c = new DownloadController(droppedText);
                TransferControllerFactory.get().alert(c);
                return true;
            }
            return false;
        }
        final List<PathPasteboard> pasteboards = PathPasteboardFactory.allDraggingPasteboards();
        if(pasteboards.isEmpty()) {
            return false;
        }
        for(PathPasteboard pasteboard : pasteboards) {
            if(pasteboard.isEmpty()) {
                continue;
            }
            final Host host = pasteboard.getBookmark();
            final List<TransferItem> downloads = new ArrayList<>();
            for(Path download : pasteboard) {
                downloads.add(new TransferItem(
                        download, LocalFactory.get(new DownloadDirectoryFinder().find(host), download.getName())));
            }
            collection.add(row.intValue(), new DownloadTransfer(host, downloads));
            view.reloadData();
            view.selectRowIndexes_byExtendingSelection(NSIndexSet.CLASS.indexSetWithIndex(new NSUInteger(row)), false);
            view.scrollRowToVisible(row);
            pasteboard.clear();
        }
        return true;
    }

    public ProgressController getController(final int row) {
        return this.getController(this.getSource().get(row));
    }

    public ProgressController getController(final Transfer t) {
        if(!controllers.containsKey(t)) {
            final ProgressController controller = new ProgressController(t);
            controllers.put(t, controller);
        }
        return controllers.get(t);
    }
}
