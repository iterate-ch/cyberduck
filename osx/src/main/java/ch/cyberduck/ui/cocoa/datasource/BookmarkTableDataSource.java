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

import ch.cyberduck.binding.PasteboardSupport;
import org.rococoa.cocoa.appkit.NSTableViewDropOperation;
import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.appkit.NSDragOperation;
import org.rococoa.cocoa.foundation.NSString;
import org.rococoa.cocoa.foundation.FoundationConstants;
import ch.cyberduck.binding.ListDataSource;
import ch.cyberduck.binding.Proxy;
import org.rococoa.cocoa.appkit.NSDraggingInfo;
import org.rococoa.cocoa.appkit.NSFilePromiseProvider;
import org.rococoa.cocoa.appkit.NSPasteboard;
import org.rococoa.cocoa.appkit.NSTableColumn;
import org.rococoa.cocoa.appkit.NSTableView;
import ch.cyberduck.binding.foundation.ErrorCompletionHandler;
import org.rococoa.cocoa.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSIndexSet;
import org.rococoa.cocoa.foundation.NSObject;
import ch.cyberduck.binding.foundation.NSOperationQueue;
import org.rococoa.cocoa.foundation.NSURL;
import ch.cyberduck.binding.foundation.UTType;
import ch.cyberduck.core.*;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.HostParserException;
import ch.cyberduck.core.pasteboard.HostPasteboard;
import ch.cyberduck.core.serializer.HostDictionary;
import ch.cyberduck.core.threading.ScheduledThreadPool;
import ch.cyberduck.core.threading.WindowMainAction;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferItem;
import ch.cyberduck.core.transfer.TransferOptions;
import ch.cyberduck.core.transfer.UploadTransfer;
import ch.cyberduck.ui.cocoa.controller.BrowserController;
import ch.cyberduck.ui.cocoa.controller.HostController;
import ch.cyberduck.ui.cocoa.controller.TransferControllerFactory;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.rococoa.ID;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSPoint;
import org.rococoa.cocoa.foundation.NSUInteger;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BookmarkTableDataSource extends ListDataSource {
    private static final Logger log = LogManager.getLogger(BookmarkTableDataSource.class);

    private static final String BOOKMARK_FILE_EXTENSION = "duck";

    /**
     * Move or copy within the bookmark table
     */
    public static final NSUInteger DRAG_OPERATION_MASK_LOCAL = new NSUInteger(
            new NSUInteger(NSDragOperation.NSDragOperationMove).intValue() | new NSUInteger(NSDragOperation.NSDragOperationCopy).intValue());
    /**
     * Copy bookmark file to a thirdparty application or drag to trash to delete
     */
    public static final NSUInteger DRAG_OPERATION_MASK_EXTERNAL = new NSUInteger(
            new NSUInteger(NSDragOperation.NSDragOperationCopy).intValue() | new NSUInteger(NSDragOperation.NSDragOperationDelete).intValue());

    private final Map<Host, HostController> controllers
            = new HashMap<>();

    protected final BrowserController controller;

    private HostFilter filter;

    private AbstractHostCollection source = AbstractHostCollection.empty();

    /**
     * Subset of the original source
     */
    private AbstractHostCollection filtered;

    private CollectionListener<Host> listener;

    private final ScheduledThreadPool timerPool = new ScheduledThreadPool();

    private final HostPasteboard pasteboard
        = HostPasteboard.getPasteboard();

    public BookmarkTableDataSource(final BrowserController controller) {
        this.controller = controller;
    }

    public void setSource(final AbstractHostCollection source) {
        this.source.removeListener(listener); //Remove previous listener
        this.source = source;
        this.source.addListener(listener = new BookmarkReloadListener());
        this.setFilter(null);
    }

    @Override
    public void invalidate() {
        timerPool.shutdown(true);
        source.removeListener(listener);
        super.invalidate();
    }

    /**
     * Display only a subset of all bookmarks
     *
     * @param filter Filter for bookmarks
     */
    public void setFilter(HostFilter filter) {
        this.filter = filter;
        this.filtered = null;
    }

    /**
     * @return The filtered collection currently to be displayed within the constraints given by the comparison with the
     * bookmark filter
     * @see HostFilter
     */
    public AbstractHostCollection getSource() {
        if(null == filter) {
            return source;
        }
        if(null == filtered) {
            filtered = new FilterHostCollection(source, filter);
        }
        return filtered;
    }

    public HostController getController(final int row) {
        return this.getController(this.getSource().get(row));
    }

    public HostController getController(final Host host) {
        if(!controllers.containsKey(host)) {
            final HostController c = new HostController(controller, host);
            controllers.put(host, c);
        }
        return controllers.get(host);
    }

    @Override
    public NSInteger numberOfRowsInTableView(NSTableView view) {
        return new NSInteger(this.getSource().size());
    }

    @Override
    public NSObject tableView_objectValueForTableColumn_row(final NSTableView view, final NSTableColumn tableColumn, final NSInteger row) {
        return null;
    }

    @Override
    public NSUInteger tableView_validateDrop_proposedRow_proposedDropOperation(final NSTableView view, final NSDraggingInfo info,
                                                                               final NSInteger row, final NSUInteger operation) {
        NSPasteboard draggingPasteboard = info.draggingPasteboard();
        if(!this.getSource().allowsEdit()) {
            // Do not allow drags for non writable collections
            return new NSUInteger(NSDragOperation.NSDragOperationNone);
        }
        else if(draggingPasteboard.availableTypeFromArray(NSArray.CLASS.arrayWithObject(AppKitConstants.NSPasteboardTypeString().id())) != null) {
            String o = draggingPasteboard.stringForType(AppKitConstants.NSPasteboardTypeString().toString());
            if(o != null) {
                if(Scheme.isURL(o)) {
                    view.setDropRow_dropOperation(row, new NSUInteger(NSTableViewDropOperation.NSTableViewDropAbove));
                    return new NSUInteger(NSDragOperation.NSDragOperationCopy);
                }
            }
            return new NSUInteger(NSDragOperation.NSDragOperationNone);
        }
        else if(draggingPasteboard.availableTypeFromArray(NSArray.CLASS.arrayWithObject(AppKitConstants.NSPasteboardTypeFileURL().id())) != null) {
            final List<String> filenames = PasteboardSupport.filenames(draggingPasteboard);
            if(filenames.isEmpty()) {
                return new NSUInteger(NSDragOperation.NSDragOperationNone);
            }
            for(String file : filenames) {
                if(file.endsWith(".duck")) {
                    // Allow drag if at least one file is a serialized bookmark
                    view.setDropRow_dropOperation(row, new NSUInteger(NSTableViewDropOperation.NSTableViewDropAbove));
                    return new NSUInteger(NSDragOperation.NSDragOperationCopy);
                }
            }
            // Other files are uploaded to the bookmark dropped onto
            if(row.intValue() < 0 || row.intValue() >= this.getSource().size()) {
                return new NSUInteger(NSDragOperation.NSDragOperationNone);
            }
            view.setDropRow_dropOperation(row, new NSUInteger(NSTableViewDropOperation.NSTableViewDropOn));
            return new NSUInteger(NSDragOperation.NSDragOperationCopy);
        }
        else if(draggingPasteboard.availableTypeFromArray(NSArray.CLASS.arrayWithObject(AppKitConstants.NSPasteboardTypeURL().id())) != null) {
            for(String url : PasteboardSupport.stringsForType(draggingPasteboard, AppKitConstants.NSPasteboardTypeURL().toString())) {
                if(Scheme.isURL(url)) {
                    view.setDropRow_dropOperation(row, new NSUInteger(NSTableViewDropOperation.NSTableViewDropAbove));
                    return new NSUInteger(NSDragOperation.NSDragOperationCopy);
                }
            }
            return new NSUInteger(NSDragOperation.NSDragOperationNone);
        }
        else if(!pasteboard.isEmpty()) {
            view.setDropRow_dropOperation(row, new NSUInteger(NSTableViewDropOperation.NSTableViewDropAbove));
            log.debug("Drag operation mask is {}", info.draggingSourceOperationMask().intValue());
            // We accept any file promise within the bounds
            if(info.draggingSourceOperationMask().intValue() == new NSUInteger(NSDragOperation.NSDragOperationCopy).intValue()) {
                return new NSUInteger(NSDragOperation.NSDragOperationCopy);
            }
            return new NSUInteger(NSDragOperation.NSDragOperationMove);
        }
        return new NSUInteger(NSDragOperation.NSDragOperationNone);
    }

    /**
     * @param info contains details on this dragging operation.
     * @param row  The proposed location is row and action is operation. The data source should incorporate the data
     *             from the dragging pasteboard at this time.
     * @see TableViewDataSource Invoked by view when the mouse button is released over a table view that previously
     * decided to allow a drop.
     */
    @Override
    public boolean tableView_acceptDrop_row_dropOperation(final NSTableView view, final NSDraggingInfo info,
                                                          final NSInteger row, final NSUInteger operation) {
        NSPasteboard draggingPasteboard = info.draggingPasteboard();
        log.debug("Accept drop at row {}", row);
        view.deselectAll(null);
        final AbstractHostCollection source = this.getSource();
        if(draggingPasteboard.availableTypeFromArray(NSArray.CLASS.arrayWithObject(AppKitConstants.NSPasteboardTypeString().id())) != null) {
            String o = draggingPasteboard.stringForType(AppKitConstants.NSPasteboardTypeString().toString());
            if(null == o) {
                return false;
            }
            final Host h;
            try {
                h = HostParser.parse(o);
            }
            catch(HostParserException e) {
                return false;
            }
            source.add(row.intValue(), h);
            view.selectRowIndexes_byExtendingSelection(NSIndexSet.CLASS.indexSetWithIndex(new NSUInteger(row)), false);
            view.scrollRowToVisible(row);
            return true;
        }
        else if(draggingPasteboard.availableTypeFromArray(NSArray.CLASS.arrayWithObject(AppKitConstants.NSPasteboardTypeFileURL().id())) != null) {
            // We get a drag from another application e.g. Finder.app proposing some files
            final List<String> filenames = PasteboardSupport.filenames(draggingPasteboard);
            if(filenames.isEmpty()) {
                return false;
            }
            // If regular files are dropped, these will be uploaded to the dropped bookmark location
            final List<TransferItem> uploads = new ArrayList<TransferItem>();
            Host host = null;
            for(String filename : filenames) {
                final Local f = LocalFactory.get(filename);
                if(filename.endsWith(".duck")) {
                    // Adding a previously exported bookmark file from the Finder
                    try {
                        source.add(row.intValue(), HostReaderFactory.get().read(f));
                        view.selectRowIndexes_byExtendingSelection(NSIndexSet.CLASS.indexSetWithIndex(new NSUInteger(row)), true);
                        view.scrollRowToVisible(row);
                    }
                    catch(AccessDeniedException e) {
                        log.error("Failure reading bookmark from {}. {}", f, e.getMessage());
                        continue;
                    }
                }
                else {
                    if(row.intValue() < 0 || row.intValue() >= source.size()) {
                        log.warn("No bookmark at row {} to upload {}", row, f);
                        continue;
                    }
                    // The bookmark this file has been dropped onto
                    final Host h = source.get(row.intValue());
                    if(null == host) {
                        host = h;
                    }
                    // Upload to the remote host this bookmark points to
                    uploads.add(new TransferItem(
                        new Path(new Path(PathNormalizer.normalize(h.getDefaultPath()), EnumSet.of(Path.Type.directory)),
                            f.getName(), EnumSet.of(Path.Type.file)), f)
                    );
                }
            }
            if(!uploads.isEmpty()) {
                // If anything has been added to the queue, then process the queue
                final Transfer t = new UploadTransfer(host, uploads);
                TransferControllerFactory.get().start(t, new TransferOptions());
            }
            return true;
        }
        else if(draggingPasteboard.availableTypeFromArray(NSArray.CLASS.arrayWithObject(AppKitConstants.NSPasteboardTypeURL().id())) != null) {
            final List<String> urls = PasteboardSupport.stringsForType(draggingPasteboard, AppKitConstants.NSPasteboardTypeURL().toString());
            if(urls.isEmpty()) {
                return false;
            }
            for(String url : urls) {
                final Host h;
                try {
                    h = HostParser.parse(url);
                }
                catch(HostParserException e) {
                    log.warn(e);
                    continue;
                }
                source.add(row.intValue(), h);
                view.selectRowIndexes_byExtendingSelection(NSIndexSet.CLASS.indexSetWithIndex(new NSUInteger(row)), true);
                view.scrollRowToVisible(row);
            }
            return true;
        }
        else if(!pasteboard.isEmpty()) {
            if(info.draggingSourceOperationMask().intValue() == new NSUInteger(NSDragOperation.NSDragOperationCopy).intValue()) {
                List<Host> duplicates = new ArrayList<Host>();
                for(Host bookmark : pasteboard) {
                    final Host duplicate = new HostDictionary<>().deserialize(bookmark.serialize(SerializerFactory.get()));
                    // Make sure a new UUID is assigned for duplicate
                    duplicate.setUuid(null);
                    source.add(row.intValue(), duplicate);
                    duplicates.add(duplicate);
                }
                for(Host bookmark : duplicates) {
                    int index = source.indexOf(bookmark);
                    view.selectRowIndexes_byExtendingSelection(NSIndexSet.CLASS.indexSetWithIndex(new NSUInteger(index)), true);
                    view.scrollRowToVisible(new NSInteger(index));
                }
            }
            else {
                int insert = row.intValue();
                for(Host bookmark : pasteboard) {
                    int sourceIndex = source.indexOf(bookmark);
                    if(sourceIndex == insert) {
                        // No need to move
                        continue;
                    }
                    int destIndex = sourceIndex < insert ? insert - 1 : insert;
                    source.move(sourceIndex, destIndex);
                }
                for(Host bookmark : pasteboard) {
                    int index = source.indexOf(bookmark);
                    view.selectRowIndexes_byExtendingSelection(NSIndexSet.CLASS.indexSetWithIndex(new NSUInteger(index)), true);
                    view.scrollRowToVisible(new NSInteger(index));
                }
            }
            return true;
        }
        return false;
    }

    /**
     * Bookmark files of the drag session in progress
     */
    private List<FilePromiseProviderDelegate> promised = new ArrayList<>();
    /**
     * File promises of the previous drag session. Kept until the next drag session ends as a drop target may request
     * the promised files after the drag session has ended. Never read but only holds a strong reference to prevent
     * delegates from being garbage collected while still referenced by the file promise provider.
     */
    private List<FilePromiseProviderDelegate> ended = new ArrayList<>();

    /**
     * Implemented to support dragging multiple bookmarks with a file promise for each row.
     *
     * @param row Dragged row
     * @return File promise to write bookmark file or null to exclude row from drag
     */
    public NSObject tableView_pasteboardWriterForRow(final NSTableView view, final NSInteger row) {
        if(row.intValue() < this.getSource().size()) {
            final FilePromiseProviderDelegate delegate = new FilePromiseProviderDelegate(this.getSource().get(row.intValue()));
            promised.add(delegate);
            return delegate.provider;
        }
        return null;
    }

    public void tableView_draggingSession_willBeginAtPoint_forRowIndexes(final NSTableView view, final NSObject session,
                                                                         final NSPoint screenPoint, final NSIndexSet rowIndexes) {
        log.debug("Dragging session will begin for rows {}", rowIndexes);
        final AbstractHostCollection source = this.getSource();
        // Reorder only in editable collection. Copy to add to bookmarks when dropped on the bookmark tab
        view.setDraggingSourceOperationMask_forLocal(source.allowsEdit() ? DRAG_OPERATION_MASK_LOCAL : new NSUInteger(NSDragOperation.NSDragOperationCopy), true);
        // Drag to trash only to delete from collection allowing removal of items
        view.setDraggingSourceOperationMask_forLocal(source.allowsDelete() ? DRAG_OPERATION_MASK_EXTERNAL : new NSUInteger(NSDragOperation.NSDragOperationCopy), false);
        // Writing data for private use when the bookmark is dragged within the bookmark table or to the browser window
        for(NSUInteger index = rowIndexes.firstIndex(); !index.equals(new NSUInteger(FoundationConstants.NSNotFound)); index = rowIndexes.indexGreaterThanIndex(index)) {
            pasteboard.add(this.getSource().get(index.intValue()));
        }
    }

    public void tableView_draggingSession_endedAtPoint_operation(final NSTableView view, final NSObject session,
                                                                 final NSPoint screenPoint, final NSUInteger operation) {
        log.debug("Dragging session ended with operation {}", operation);
        ended = promised;
        promised = new ArrayList<>();
        if(new NSUInteger(NSDragOperation.NSDragOperationDelete).intValue() == operation.intValue()) {
            if(!this.getSource().allowsDelete()) {
                log.warn("Ignore delete operation for collection {}", this.getSource());
                pasteboard.clear();
                return;
            }
            controller.deleteBookmarkButtonClicked(null);
        }
        pasteboard.clear();
    }

    /**
     * @return Uniform type identifier of bookmark file
     */
    private static String toFileType() {
        final UTType type = UTType.typeWithFilenameExtension(BOOKMARK_FILE_EXTENSION);
        if(type != null) {
            return type.identifier();
        }
        return UTType.UTTypeData;
    }

    /**
     * Delegate for a single file promise writing the bookmark file when requested by the drop target
     */
    private static final class FilePromiseProviderDelegate extends Proxy implements ch.cyberduck.binding.FilePromiseProviderDelegate {
        /**
         * Queue for write requests to keep coordinated writes of the file promise provider off the main thread
         */
        private static final NSOperationQueue queue = NSOperationQueue.serial("bookmark-filepromise");
        private final Host bookmark;
        private final NSFilePromiseProvider provider;

        public FilePromiseProviderDelegate(final Host bookmark) {
            this.bookmark = bookmark;
            this.provider = NSFilePromiseProvider.CLASS.alloc().initWithFileType_delegate(toFileType(), this.id());
        }

        @Override
        public String filePromiseProvider_fileNameForType(final NSFilePromiseProvider provider, final String fileType) {
            return String.format("%s.%s", StringUtils.replace(BookmarkNameProvider.toString(bookmark), "/", ":"), BOOKMARK_FILE_EXTENSION);
        }

        @Override
        public NSOperationQueue operationQueueForFilePromiseProvider(final NSFilePromiseProvider provider) {
            return queue;
        }

        @Override
        public void filePromiseProvider_writePromiseToURL_completionHandler(final NSFilePromiseProvider provider, final NSURL url, final ID completionHandler) {
            final ErrorCompletionHandler handler = new ErrorCompletionHandler(completionHandler);
            final Local file = LocalFactory.get(url.path());
            log.debug("Write bookmark {} to {}", bookmark, file);
            try {
                HostWriterFactory.get().write(bookmark, file);
                handler.success();
            }
            catch(AccessDeniedException e) {
                log.warn("Failure writing bookmark {} to {}. {}", bookmark, file, e.getMessage());
                handler.failure(e.getDetail());
            }
        }
    }

    private final class BookmarkReloadListener implements CollectionListener<Host> {
        @Override
        public void collectionLoaded() {
            controller.invoke(new WindowMainAction(controller) {
                @Override
                public void run() {
                    controller.reloadBookmarks();
                }
            });
        }

        @Override
        public void collectionItemAdded(final Host item) {
            controller.invoke(new WindowMainAction(controller) {
                @Override
                public void run() {
                    controller.reloadBookmarks();
                }
            });
        }

        @Override
        public void collectionItemRemoved(final Host item) {
            controller.invoke(new WindowMainAction(controller) {
                @Override
                public void run() {
                    controller.reloadBookmarks();
                }
            });
        }

        @Override
        public void collectionItemChanged(final Host item) {
            final HostController controller = controllers.get(item);
            if(null != controller) {
                controller.update();
            }
        }
    }
}
