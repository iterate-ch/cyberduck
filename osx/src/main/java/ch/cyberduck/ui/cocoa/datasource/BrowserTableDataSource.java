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
import ch.cyberduck.binding.FoundationFactory;
import ch.cyberduck.binding.Proxy;
import ch.cyberduck.binding.ProxyController;
import org.rococoa.cocoa.appkit.NSDraggingInfo;
import org.rococoa.cocoa.appkit.NSFilePromiseProvider;
import org.rococoa.cocoa.appkit.NSImage;
import org.rococoa.cocoa.appkit.NSPasteboard;
import org.rococoa.cocoa.appkit.NSTableView;
import ch.cyberduck.binding.foundation.ErrorCompletionHandler;
import org.rococoa.cocoa.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSAttributedString;
import org.rococoa.cocoa.foundation.NSObject;
import ch.cyberduck.binding.foundation.NSOperationQueue;
import org.rococoa.cocoa.foundation.NSURL;
import ch.cyberduck.binding.foundation.UTType;
import ch.cyberduck.core.AbstractHostCollection;
import ch.cyberduck.core.Acl;
import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.Cache;
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostParser;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.LocalFactory;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.Permission;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.UserDateFormatterFactory;
import ch.cyberduck.core.cache.LRUCache;
import ch.cyberduck.core.date.AbstractUserDateFormatter;
import ch.cyberduck.core.exception.HostParserException;
import ch.cyberduck.core.features.Copy;
import ch.cyberduck.core.features.Move;
import ch.cyberduck.core.features.Touch;
import ch.cyberduck.core.formatter.SizeFormatter;
import ch.cyberduck.core.formatter.SizeFormatterFactory;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.local.FileDescriptor;
import ch.cyberduck.core.local.FileDescriptorFactory;
import ch.cyberduck.core.pasteboard.PathPasteboard;
import ch.cyberduck.core.pasteboard.PathPasteboardFactory;
import ch.cyberduck.core.pool.SessionPool;
import ch.cyberduck.core.preferences.Preferences;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.core.preferences.TemporarySupportDirectoryFinder;
import ch.cyberduck.core.resources.IconCache;
import ch.cyberduck.core.resources.IconCacheFactory;
import ch.cyberduck.core.threading.ControllerMainAction;
import ch.cyberduck.core.threading.ScheduledThreadPool;
import ch.cyberduck.core.transfer.CopyTransfer;
import ch.cyberduck.core.transfer.DownloadTransfer;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferCallback;
import ch.cyberduck.core.transfer.TransferItem;
import ch.cyberduck.core.transfer.UploadTransfer;
import ch.cyberduck.core.transfer.download.DownloadFilterOptions;
import ch.cyberduck.ui.browser.BrowserColumn;
import ch.cyberduck.ui.cocoa.controller.BrowserController;
import ch.cyberduck.ui.cocoa.controller.CopyController;
import ch.cyberduck.ui.cocoa.controller.DeleteController;
import ch.cyberduck.ui.cocoa.controller.MoveController;
import ch.cyberduck.ui.cocoa.controller.ReloadCallback;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.rococoa.ID;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSUInteger;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public abstract class BrowserTableDataSource extends ProxyController {
    private static final Logger log = LogManager.getLogger(BrowserTableDataSource.class);

    private final SizeFormatter sizeFormatter = SizeFormatterFactory.get();
    private final AbstractUserDateFormatter dateFormatter = UserDateFormatterFactory.get();
    private final IconCache<NSImage> icons = IconCacheFactory.get();
    private final FileDescriptor descriptor = FileDescriptorFactory.get();
    private final Preferences preferences = PreferencesFactory.get();
    private final LRUCache<Item, NSAttributedString> attributed = LRUCache.build(
            preferences.getInteger("browser.model.cache.size")
    );
    private final LRUCache<Path, AttributedList<Path>> filtered = LRUCache.build(
            preferences.getInteger("browser.model.cache.size")
    );
    protected final BrowserController controller;
    protected final Cache<Path> cache;

    private static final class Item {
        private final Path file;
        private final String column;

        public Item(final Path file, final String column) {
            this.file = file;
            this.column = column;
        }

        @Override
        public boolean equals(final Object o) {
            if(this == o) {
                return true;
            }
            if(o == null || getClass() != o.getClass()) {
                return false;
            }
            final Item item = (Item) o;
            if(!Objects.equals(column, item.column)) {
                return false;
            }
            if(!Objects.equals(file, item.file)) {
                return false;
            }
            return true;
        }

        @Override
        public int hashCode() {
            int result = file != null ? file.hashCode() : 0;
            result = 31 * result + (column != null ? column.hashCode() : 0);
            return result;
        }

        @Override
        public String toString() {
            final StringBuilder sb = new StringBuilder("Item{");
            sb.append("file=").append(file);
            sb.append(", column='").append(column).append('\'');
            sb.append('}');
            return sb.toString();
        }
    }

    protected BrowserTableDataSource(final BrowserController controller, final Cache<Path> cache) {
        this.controller = controller;
        this.cache = cache;
    }

    @Override
    public void invalidate() {
        attributed.clear();
        filtered.clear();
        super.invalidate();
    }

    /**
     * Tell the browser view to reload the data
     *
     * @param folders Changed files
     */
    public void render(final NSTableView view, final List<Path> folders) {
        attributed.clear();
        for(Path folder : folders) {
            filtered.remove(folder);
        }
    }

    public AttributedList<Path> get(final Path directory) {
        if(!filtered.contains(directory)) {
            filtered.put(directory, cache.get(directory).filter(controller.getComparator(), controller.getFilter()));
        }
        return filtered.get(directory);
    }

    public int indexOf(NSTableView view, Path file) {
        return this.get(controller.workdir()).indexOf(file);
    }

    protected void setObjectValueForItem(final Path item, final NSObject value, final String identifier) {
        log.debug("Set new value {} for item {}", value, item);
        if(identifier.equals(BrowserColumn.filename.name())) {
            if(StringUtils.isNotBlank(value.toString()) && !item.getName().equals(value.toString())) {
                final Path renamed = new Path(item.getParent(), value.toString(), item.getType(), new DefaultPathAttributes(item.attributes()).setVersionId(null));
                new MoveController(controller).rename(item, renamed);
            }
        }
    }

    public NSImage iconForPath(final Path item) {
        if(item.isVolume()) {
            return icons.volumeIcon(controller.getSession().getHost().getProtocol(), 16);
        }
        return icons.fileIcon(item, 16);
    }

    protected NSObject objectValueForItem(final Path item, final String identifier) {
        if(null == item) {
            return null;
        }
        log.trace("objectValueForItem:{}", item.getAbsolute());
        if(identifier.equals(BrowserColumn.icon.name())) {
            return this.iconForPath(item);
        }
        final Item key = new Item(item, identifier);
        // Query second level cache with view items
        NSAttributedString value = attributed.get(key);
        if(null != value) {
            return value;
        }
        log.trace("Lookup failed for {} in cache", key);
        if(identifier.equals(BrowserColumn.filename.name())) {
            value = FoundationFactory.attributedString(
                    item.getName(),
                    TableCellAttributes.browserFontLeftAlignment());
        }
        else if(identifier.equals(BrowserColumn.size.name())) {
            value = FoundationFactory.attributedString(
                    sizeFormatter.format(item.attributes().getSize()),
                    TableCellAttributes.browserFontRightAlignment());
        }
        else if(identifier.equals(BrowserColumn.modified.name())) {
            value = FoundationFactory.attributedString(
                    dateFormatter.getShortFormat(item.attributes().getModificationDate(),
                            preferences.getBoolean("browser.date.natural")),
                    TableCellAttributes.browserFontLeftAlignment()
            );
        }
        else if(identifier.equals(BrowserColumn.owner.name())) {
            value = FoundationFactory.attributedString(
                    StringUtils.isBlank(item.attributes().getOwner()) ?
                            LocaleFactory.localizedString("Unknown") : item.attributes().getOwner(),
                    TableCellAttributes.browserFontLeftAlignment());
        }
        else if(identifier.equals(BrowserColumn.group.name())) {
            value = FoundationFactory.attributedString(
                    StringUtils.isBlank(item.attributes().getGroup()) ?
                            LocaleFactory.localizedString("Unknown") : item.attributes().getGroup(),
                    TableCellAttributes.browserFontLeftAlignment());
        }
        else if(identifier.equals(BrowserColumn.permission.name())) {
            final Acl acl = item.attributes().getAcl();
            if(!Acl.EMPTY.equals(acl)) {
                final StringBuilder s = new StringBuilder();
                for(Map.Entry<Acl.User, Set<Acl.Role>> entry : acl.entrySet()) {
                    s.append(String.format("%s%s:%s", s.length() == 0 ? StringUtils.EMPTY : ", ",
                            entry.getKey().getDisplayName(), entry.getValue()));
                }
                value = FoundationFactory.attributedString(s.toString(),
                        TableCellAttributes.browserFontLeftAlignment());
            }
            else {
                final Permission permission = item.attributes().getPermission();
                value = FoundationFactory.attributedString(
                        permission.getDescription(),
                        TableCellAttributes.browserFontLeftAlignment());
            }
        }
        else if(identifier.equals(BrowserColumn.kind.name())) {
            value = FoundationFactory.attributedString(
                    descriptor.getKind(item),
                    TableCellAttributes.browserFontLeftAlignment());
        }
        else if(identifier.equals(BrowserColumn.extension.name())) {
            value = FoundationFactory.attributedString(
                    item.isFile() ? StringUtils.isNotBlank(item.getExtension()) ? item.getExtension() :
                            LocaleFactory.localizedString("None") : LocaleFactory.localizedString("None"),
                    TableCellAttributes.browserFontLeftAlignment());
        }
        else if(identifier.equals(BrowserColumn.region.name())) {
            value = FoundationFactory.attributedString(
                    StringUtils.isNotBlank(item.attributes().getRegion()) ? item.attributes().getRegion() :
                            LocaleFactory.localizedString("Unknown"),
                    TableCellAttributes.browserFontLeftAlignment());
        }
        else if(identifier.equals(BrowserColumn.version.name())) {
            value = FoundationFactory.attributedString(
                    StringUtils.isNotBlank(item.attributes().getVersionId()) ? item.attributes().getVersionId() :
                            LocaleFactory.localizedString("None"),
                    TableCellAttributes.browserFontLeftAlignment());
        }
        else if(identifier.equals(BrowserColumn.checksum.name())) {
            value = FoundationFactory.attributedString(
                    !Checksum.NONE.equals(item.attributes().getChecksum()) ? item.attributes().getChecksum().hash :
                            StringUtils.isNotBlank(item.attributes().getETag()) ? item.attributes().getETag() : LocaleFactory.localizedString("None"),
                    TableCellAttributes.browserFontLeftAlignment());
        }
        else if(identifier.equals(BrowserColumn.storageclass.name())) {
            value = FoundationFactory.attributedString(
                    StringUtils.isNotBlank(item.attributes().getStorageClass()) ?
                            LocaleFactory.localizedString(item.attributes().getStorageClass(), "S3") :
                            LocaleFactory.localizedString("None"),
                    TableCellAttributes.browserFontLeftAlignment());
        }
        else {
            throw new IllegalArgumentException(String.format("Unknown identifier %s", identifier));
        }
        attributed.put(key, value);
        return value;
    }

    /**
     * @param view        Table
     * @param destination A directory or null to mount an URL
     * @param info        Dragging pasteboard
     * @return True if accepted
     */
    public boolean acceptDrop(final NSTableView view, final Path destination, final NSDraggingInfo info) {
        log.debug("Accept drop for destination {}", destination);
        // Mount .webloc URLs dragged to browser window
        if(info.draggingPasteboard().availableTypeFromArray(NSArray.CLASS.arrayWithObject(AppKitConstants.NSPasteboardTypeURL().id())) != null) {
            for(String url : PasteboardSupport.stringsForType(info.draggingPasteboard(), AppKitConstants.NSPasteboardTypeURL().toString())) {
                if(Scheme.isURL(url)) {
                    try {
                        controller.mount(HostParser.parse(url));
                    }
                    catch(HostParserException e) {
                        log.warn(e);
                        continue;
                    }
                    return true;
                }
            }
        }
        if(controller.isMounted()) {
            if(info.draggingPasteboard().availableTypeFromArray(NSArray.CLASS.arrayWithObject(AppKitConstants.NSPasteboardTypeFileURL().id())) != null) {
                // A file drag has been received by another application; upload to the dragged directory
                final List<String> filenames = PasteboardSupport.filenames(info.draggingPasteboard());
                if(filenames.isEmpty()) {
                    return false;
                }
                final List<TransferItem> roots = new ArrayList<TransferItem>();
                for(String filename : filenames) {
                    final Local local = LocalFactory.get(filename);
                    roots.add(new TransferItem(new Path(destination, local.getName(),
                            local.isDirectory() ? EnumSet.of(Path.Type.directory) : EnumSet.of(Path.Type.file)), local));
                }
                controller.transfer(new UploadTransfer(controller.getSession().getHost(), roots));
                return true;
            }
            final List<PathPasteboard> pasteboards = PathPasteboardFactory.allDraggingPasteboards();
            for(PathPasteboard pasteboard : pasteboards) {
                // A file dragged within the browser has been received
                if(pasteboard.isEmpty()) {
                    continue;
                }
                final Map<Path, Path> files = new HashMap<Path, Path>();
                for(Path next : pasteboard) {
                    final Path renamed = new Path(destination, next.getName(), EnumSet.of(next.isDirectory() ? Path.Type.directory : Path.Type.file));
                    files.put(next, renamed);
                }
                if(new AbstractHostCollection.ProfilePredicate(pasteboard.getBookmark()).test(controller.getSession().getHost())) {
                    if(info.draggingSourceOperationMask().intValue() == new NSUInteger(NSDragOperation.NSDragOperationCopy).intValue()) {
                        // The file should be copied
                        new CopyController(controller).copy(files);
                    }
                    else {
                        // The file should be renamed
                        new MoveController(controller).rename(files);
                    }
                }
                else {
                    // Drag to browser windows with different session
                    final Host target = controller.getSession().getHost();
                    controller.transfer(new CopyTransfer(pasteboard.getBookmark(), target, files),
                            new ArrayList<Path>(files.values()), false);
                }
                pasteboard.clear();
            }
            return true;
        }
        return false;
    }

    /**
     * @param view        Table
     * @param destination A directory or null to mount an URL
     * @param row         Index
     * @param info        Dragging pasteboard
     * @return Drag operation
     */
    public NSUInteger validateDrop(final NSTableView view, final Path destination, final NSInteger row, final NSDraggingInfo info) {
        log.debug("Validate drop for destination {}", destination);
        // Dragging URLs to mount new session
        if(info.draggingPasteboard().availableTypeFromArray(NSArray.CLASS.arrayWithObject(AppKitConstants.NSPasteboardTypeURL().id())) != null) {
            for(String url : PasteboardSupport.stringsForType(info.draggingPasteboard(), AppKitConstants.NSPasteboardTypeURL().toString())) {
                // Validate if .webloc URLs dragged to browser window have a known protocol
                if(Scheme.isURL(url)) {
                    // Passing a value of –1 for row, and NSTableViewDropOn as the operation causes the
                    // entire table view to be highlighted rather than a specific row.
                    view.setDropRow_dropOperation(new NSInteger(-1), new NSUInteger(NSTableViewDropOperation.NSTableViewDropOn));
                    return new NSUInteger(NSDragOperation.NSDragOperationCopy);
                }
                else {
                    log.debug("Protocol not supported for URL {}", url);
                }
            }
        }
        if(controller.isMounted()) {
            if(null == destination) {
                log.warn("Dragging destination is null.");
                return new NSUInteger(NSDragOperation.NSDragOperationNone);
            }
            final Touch feature = controller.getSession().getFeature(Touch.class);
            if(!feature.isSupported(destination, Optional.empty())) {
                // Target file system does not support creating files. Creating files is not supported
                // for example in root of cloud storage accounts.
                return new NSUInteger(NSDragOperation.NSDragOperationNone);
            }
            // Files dragged form other application
            if(info.draggingPasteboard().availableTypeFromArray(NSArray.CLASS.arrayWithObject(AppKitConstants.NSPasteboardTypeFileURL().id())) != null) {
                this.setDropRowAndDropOperation(view, destination, row);
                return new NSUInteger(NSDragOperation.NSDragOperationCopy);
            }
            // Files dragged from browser
            for(Path next : controller.getDraggingPasteboard()) {
                if(destination.equals(next)) {
                    // Do not allow dragging onto myself
                    return new NSUInteger(NSDragOperation.NSDragOperationNone);
                }
                if(next.isDirectory() && destination.isChild(next)) {
                    // Do not allow dragging a directory into its own containing items
                    return new NSUInteger(NSDragOperation.NSDragOperationNone);
                }
                if(next.isFile() && next.getParent().equals(destination)) {
                    // Moving a file to the same destination makes no sense
                    return new NSUInteger(NSDragOperation.NSDragOperationNone);
                }
            }
            log.debug("Drag operation mask is {}", info.draggingSourceOperationMask().intValue());
            this.setDropRowAndDropOperation(view, destination, row);
            final List<PathPasteboard> pasteboards = PathPasteboardFactory.allDraggingPasteboards();
            for(PathPasteboard pasteboard : pasteboards) {
                if(pasteboard.isEmpty()) {
                    continue;
                }
                if(new AbstractHostCollection.ProfilePredicate(pasteboard.getBookmark()).test(controller.getSession().getHost())) {
                    if(info.draggingSourceOperationMask().intValue() == new NSUInteger(NSDragOperation.NSDragOperationCopy).intValue()) {
                        // Explicit copy requested if drag operation is already NSDragOperationCopy. User is pressing the option key.
                        for(Path file : pasteboard) {
                            if(!controller.getSession().getFeature(Copy.class).isSupported(file, Optional.of(new Path(destination, file.getName(), file.getType())))) {
                                return new NSUInteger(NSDragOperation.NSDragOperationNone);
                            }
                        }
                        return new NSUInteger(NSDragOperation.NSDragOperationCopy);
                    }
                    else {
                        for(Path file : pasteboard) {
                            if(!controller.getSession().getFeature(Move.class).isSupported(file, Optional.of(new Path(destination, file.getName(), file.getType())))) {
                                return new NSUInteger(NSDragOperation.NSDragOperationNone);
                            }
                        }
                        // Defaulting to move for same session
                        return new NSUInteger(NSDragOperation.NSDragOperationMove);
                    }
                }
                else {
                    // Copying between sessions is always supported
                    return new NSUInteger(NSDragOperation.NSDragOperationCopy);
                }
            }
        }
        return new NSUInteger(NSDragOperation.NSDragOperationNone);
    }

    private void setDropRowAndDropOperation(final NSTableView view, final Path destination, final NSInteger row) {
        if(destination.equals(controller.workdir())) {
            log.debug("setDropRowAndDropOperation:-1");
            // Passing a value of –1 for row, and NSTableViewDropOn as the operation causes the
            // entire table view to be highlighted rather than a specific row.
            view.setDropRow_dropOperation(new NSInteger(-1), new NSUInteger(NSTableViewDropOperation.NSTableViewDropOn));
        }
        else if(destination.isDirectory()) {
            log.debug("setDropRowAndDropOperation:{}", row.intValue());
            view.setDropRow_dropOperation(row, new NSUInteger(NSTableViewDropOperation.NSTableViewDropOn));
        }
    }

    /**
     * Move or copy within the browser
     */
    public static final NSUInteger DRAG_OPERATION_MASK_LOCAL = new NSUInteger(
            new NSUInteger(NSDragOperation.NSDragOperationMove).intValue() | new NSUInteger(NSDragOperation.NSDragOperationCopy).intValue());
    /**
     * Copy to a thirdparty application or drag to trash to delete
     */
    public static final NSUInteger DRAG_OPERATION_MASK_EXTERNAL = new NSUInteger(
            new NSUInteger(NSDragOperation.NSDragOperationCopy).intValue() | new NSUInteger(NSDragOperation.NSDragOperationDelete).intValue());

    /**
     * Delay to wait for further write requests of the same drag session before starting the download
     */
    private static final long FILE_PROMISE_WRITE_DELAY_MILLISECONDS = 500L;

    /**
     * Schedules download of promised files not all requested by drop target
     */
    private static final ScheduledThreadPool timer = new ScheduledThreadPool("filepromise");

    /**
     * Queue for write requests of file promises. Must not be the main queue as the file promise provider blocks the
     * queue on a coordinated write until the completion handler of a previous request is invoked, which requires the
     * main thread to start the transfer.
     */
    private static final NSOperationQueue queue = NSOperationQueue.serial("filepromise");

    /**
     * File promises of the drag session in progress
     */
    private FilePromiseSession promised;
    /**
     * File promises of the previous drag session. Kept until the next drag session ends as a drop target may request
     * the promised files after the drag session has ended. Never read but only holds a strong reference to prevent
     * delegates from being garbage collected while still referenced by the file promise provider.
     */
    private FilePromiseSession ended;

    /**
     * @param file Dragged file
     * @return File promise to write to dragging pasteboard or null to exclude file from drag
     */
    protected NSObject pasteboardWriter(final Path file) {
        if(null == file) {
            return null;
        }
        if(!controller.isMounted()) {
            return null;
        }
        if(null == promised) {
            promised = new FilePromiseSession(controller.getSession());
        }
        return promised.add(file).provider;
    }

    /**
     * Invoked after pasteboard writers have been created for all dragged items
     *
     * @param selected Dragged files
     */
    protected void draggingSessionWillBegin(final List<Path> selected) {
        log.debug("Dragging session will begin for {}", selected);
        final PathPasteboard pasteboard = controller.getDraggingPasteboard();
        pasteboard.clear();
        // Writing data for private use when the item gets dragged to the transfer queue or another browser window
        for(Path file : selected) {
            if(null == file) {
                continue;
            }
            pasteboard.add(file);
        }
    }

    /**
     * @param operation Drag operation performed by drop target
     */
    protected void draggingSessionEnded(final NSUInteger operation) {
        log.debug("Dragging session ended with operation {}", operation);
        ended = promised;
        promised = null;
        final PathPasteboard pasteboard = controller.getDraggingPasteboard();
        if(new NSUInteger(NSDragOperation.NSDragOperationDelete).intValue() == operation.intValue()) {
            new DeleteController(controller, controller.getSession(), controller.getCache()).delete(pasteboard, new ReloadCallback() {
                @Override
                public void done(final List<Path> files) {
                    controller.reload(pasteboard, Collections.emptyList());
                }
            });
        }
        pasteboard.clear();
    }

    /**
     * @param file Remote file
     * @return Uniform type identifier of promised file
     */
    private static String toFileType(final Path file) {
        if(file.isDirectory()) {
            return UTType.UTTypeFolder;
        }
        if(StringUtils.isNotBlank(file.getExtension())) {
            final UTType type = UTType.typeWithFilenameExtension(file.getExtension());
            if(type != null) {
                return type.identifier();
            }
        }
        return UTType.UTTypeData;
    }

    /**
     * File promises of a single drag session. Write requests by the drop target are collected into a single download
     * transfer started when all promised files have been requested or no further request was received within
     * {@link #FILE_PROMISE_WRITE_DELAY_MILLISECONDS}. The receiving application waits for the completion handlers
     * which are only invoked after the transfer has finished. State is only accessed on the main thread.
     */
    private final class FilePromiseSession {
        /**
         * Session of browser when drag started
         */
        private final SessionPool pool;
        /**
         * Delegates for file promises. The file promise provider only keeps a weak reference to its delegate.
         */
        private final List<FilePromiseProviderDelegate> delegates = new ArrayList<>();
        /**
         * Write requests not yet included in a transfer with completion handler to invoke when written
         */
        private final Map<TransferItem, ErrorCompletionHandler> requests = new LinkedHashMap<>();
        /**
         * Local targets already assigned to a promised file in this drag session
         */
        private final Set<Local> targets = new HashSet<>();
        /**
         * Number of promised files not yet requested by drop target
         */
        private int pending;
        private ScheduledFuture<?> scheduled;

        public FilePromiseSession(final SessionPool pool) {
            this.pool = pool;
        }

        public FilePromiseProviderDelegate add(final Path file) {
            final FilePromiseProviderDelegate delegate = new FilePromiseProviderDelegate(this, file);
            delegates.add(delegate);
            pending++;
            return delegate;
        }

        /**
         * Invoked on file promise queue for every file promise requested by the drop target. Hands over the request
         * to the main thread without waiting.
         */
        public void write(final Path file, final Local local, final ErrorCompletionHandler handler) {
            controller.invoke(new ControllerMainAction(controller) {
                @Override
                public void run() {
                    FilePromiseSession.this.request(file, local, handler);
                }
            });
        }

        /**
         * Invoked on main thread for every file promise requested by the drop target
         */
        private void request(final Path file, final Local local, final ErrorCompletionHandler handler) {
            log.debug("Write promised file {} to {}", file, local);
            final Local target = this.resolve(file, local);
            targets.add(target);
            requests.put(new TransferItem(file, target), handler);
            pending--;
            if(scheduled != null) {
                scheduled.cancel(false);
                scheduled = null;
            }
            if(pending > 0) {
                log.debug("Await {} further write requests", pending);
                scheduled = timer.schedule(() -> controller.invoke(new ControllerMainAction(controller) {
                    @Override
                    public void run() {
                        FilePromiseSession.this.transfer();
                    }
                }), FILE_PROMISE_WRITE_DELAY_MILLISECONDS, TimeUnit.MILLISECONDS);
            }
            else {
                this.transfer();
            }
        }

        /**
         * The drop target picks a unique name when a file with the same name already exists at the destination.
         * Download to the existing file instead to apply the transfer action for existing files.
         *
         * @param file  Remote file
         * @param local Destination chosen by drop target
         * @return Existing file with name and type of remote file in the same folder not yet assigned to another promised
         * file or destination chosen by drop target
         */
        private Local resolve(final Path file, final Local local) {
            if(StringUtils.equals(file.getName(), local.getName())) {
                return local;
            }
            final Local parent = local.getParent();
            if(null == parent) {
                return local;
            }
            final Local existing = LocalFactory.get(parent, file.getName());
            if(!existing.exists()) {
                return local;
            }
            if(existing.isDirectory() != file.isDirectory()) {
                log.debug("Keep destination {} for {} with type mismatch of existing {}", local, file, existing);
                return local;
            }
            if(targets.contains(existing)) {
                log.debug("Keep destination {} for {} with existing {} already assigned", local, file, existing);
                return local;
            }
            log.debug("Redirect promised file {} from {} to existing {}", file, local, existing);
            return existing;
        }

        /**
         * Download all requested files in a single transfer. Invoked on main thread.
         */
        private void transfer() {
            if(requests.isEmpty()) {
                return;
            }
            final Map<TransferItem, ErrorCompletionHandler> handlers = new LinkedHashMap<>(requests);
            requests.clear();
            if(!controller.isMounted() || controller.getSession() != pool) {
                log.warn("Fail to write promised files {} with session {} closed", handlers.keySet(), pool);
                this.failure(handlers);
                return;
            }
            final Host host = pool.getHost();
            final DownloadFilterOptions options = new DownloadFilterOptions(host);
            final Local temporary = new TemporarySupportDirectoryFinder().find();
            if(handlers.keySet().stream().anyMatch(item -> item.local.isChild(temporary))) {
                options.segments = false;
            }
            controller.transfer(new DownloadTransfer(host, new ArrayList<>(handlers.keySet()))
                    .withOptions(options), new TransferCallback() {
                @Override
                public void complete(final Transfer transfer) {
                    log.debug("Promised files {} written", handlers.keySet());
                    handlers.values().forEach(ErrorCompletionHandler::success);
                }

                @Override
                public void incomplete(final Transfer transfer) {
                    log.warn("Failure writing promised files {}", handlers.keySet());
                    failure(handlers);
                }
            });
        }

        private void failure(final Map<TransferItem, ErrorCompletionHandler> handlers) {
            handlers.forEach((item, handler) -> handler.failure(MessageFormat.format(
                    LocaleFactory.localizedString("Download {0} failed", "Error"), item.remote.getName())));
        }
    }

    /**
     * Delegate for a single file promise forwarding write requests to the drag session
     */
    private final class FilePromiseProviderDelegate extends Proxy implements ch.cyberduck.binding.FilePromiseProviderDelegate {
        private final FilePromiseSession session;
        private final Path file;
        private final NSFilePromiseProvider provider;

        public FilePromiseProviderDelegate(final FilePromiseSession session, final Path file) {
            this.session = session;
            this.file = file;
            this.provider = NSFilePromiseProvider.CLASS.alloc().initWithFileType_delegate(toFileType(file), this.id());
        }

        @Override
        public String filePromiseProvider_fileNameForType(final NSFilePromiseProvider provider, final String fileType) {
            return file.getName();
        }

        @Override
        public NSOperationQueue operationQueueForFilePromiseProvider(final NSFilePromiseProvider provider) {
            return queue;
        }

        @Override
        public void filePromiseProvider_writePromiseToURL_completionHandler(final NSFilePromiseProvider provider, final NSURL url, final ID completionHandler) {
            session.write(file, LocalFactory.get(url.path()), new ErrorCompletionHandler(completionHandler));
        }
    }
}
