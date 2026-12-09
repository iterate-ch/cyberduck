package ch.cyberduck.ui.cocoa.controller;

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

import ch.cyberduck.binding.AbstractTableDelegate;
import ch.cyberduck.binding.Action;
import ch.cyberduck.binding.AlertController;
import ch.cyberduck.binding.BundleController;
import ch.cyberduck.binding.Delegate;
import ch.cyberduck.binding.Outlet;
import ch.cyberduck.binding.WindowController;
import ch.cyberduck.binding.application.*;
import ch.cyberduck.binding.foundation.NSArray;
import ch.cyberduck.binding.foundation.NSAttributedString;
import ch.cyberduck.binding.foundation.NSData;
import ch.cyberduck.binding.foundation.NSDictionary;
import ch.cyberduck.binding.foundation.NSEnumerator;
import ch.cyberduck.binding.foundation.NSIndexSet;
import ch.cyberduck.binding.foundation.NSMutableArray;
import ch.cyberduck.binding.foundation.NSNotification;
import ch.cyberduck.binding.foundation.NSNotificationCenter;
import ch.cyberduck.binding.foundation.NSObject;
import ch.cyberduck.binding.foundation.NSRange;
import ch.cyberduck.binding.foundation.NSString;
import ch.cyberduck.binding.foundation.NSURL;
import ch.cyberduck.binding.quicklook.QLPreviewPanel;
import ch.cyberduck.binding.quicklook.QLPreviewPanelController;
import ch.cyberduck.core.*;
import ch.cyberduck.core.aquaticprime.LicenseFactory;
import ch.cyberduck.core.bonjour.RendezvousCollection;
import ch.cyberduck.core.editor.DefaultEditorListener;
import ch.cyberduck.core.editor.Editor;
import ch.cyberduck.core.editor.EditorFactory;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.HostParserException;
import ch.cyberduck.core.exception.LocalAccessDeniedException;
import ch.cyberduck.core.features.Location;
import ch.cyberduck.core.features.Move;
import ch.cyberduck.core.features.Scheduler;
import ch.cyberduck.core.features.Tags;
import ch.cyberduck.core.features.Touch;
import ch.cyberduck.core.features.Vault;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.keychain.SFCertificatePanel;
import ch.cyberduck.core.keychain.SecurityFunctions;
import ch.cyberduck.core.local.Application;
import ch.cyberduck.core.local.ApplicationQuitCallback;
import ch.cyberduck.core.local.BrowserLauncherFactory;
import ch.cyberduck.core.local.TemporaryFileService;
import ch.cyberduck.core.local.TemporaryFileServiceFactory;
import ch.cyberduck.core.logging.UnifiedSystemLogTranscriptListener;
import ch.cyberduck.core.pasteboard.HostPasteboard;
import ch.cyberduck.core.pasteboard.PathPasteboard;
import ch.cyberduck.core.pasteboard.PathPasteboardFactory;
import ch.cyberduck.core.pool.SessionPool;
import ch.cyberduck.core.preferences.Preferences;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.core.resources.IconCacheFactory;
import ch.cyberduck.core.serializer.HostDictionary;
import ch.cyberduck.core.ssl.X509TrustManager;
import ch.cyberduck.core.tags.Tag;
import ch.cyberduck.core.tags.TagCatalog;
import ch.cyberduck.core.threading.AbstractBackgroundAction;
import ch.cyberduck.core.threading.BackgroundAction;
import ch.cyberduck.core.threading.BackgroundActionListener;
import ch.cyberduck.core.threading.BrowserTransferBackgroundAction;
import ch.cyberduck.core.threading.DefaultMainAction;
import ch.cyberduck.core.threading.DisconnectBackgroundAction;
import ch.cyberduck.core.threading.QuicklookTransferBackgroundAction;
import ch.cyberduck.core.threading.WindowMainAction;
import ch.cyberduck.core.threading.WorkerBackgroundAction;
import ch.cyberduck.core.transfer.CopyTransfer;
import ch.cyberduck.core.transfer.DownloadTransfer;
import ch.cyberduck.core.transfer.SyncTransfer;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferCallback;
import ch.cyberduck.core.transfer.TransferItem;
import ch.cyberduck.core.transfer.TransferOptions;
import ch.cyberduck.core.transfer.TransferQueue;
import ch.cyberduck.core.transfer.UploadTransfer;
import ch.cyberduck.core.vault.RegistryVaultLoader;
import ch.cyberduck.core.vault.VaultCredentials;
import ch.cyberduck.core.vault.VaultRegistry;
import ch.cyberduck.core.vault.VaultVersion;
import ch.cyberduck.core.worker.CopyWorker;
import ch.cyberduck.core.worker.CreateDirectoryWorker;
import ch.cyberduck.core.worker.CreateSymlinkWorker;
import ch.cyberduck.core.worker.CreateVaultWorker;
import ch.cyberduck.core.worker.ListWorker;
import ch.cyberduck.core.worker.LoadVaultWorker;
import ch.cyberduck.core.worker.LockVaultWorker;
import ch.cyberduck.core.worker.MountWorker;
import ch.cyberduck.core.worker.SearchWorker;
import ch.cyberduck.core.worker.TouchWorker;
import ch.cyberduck.ui.browser.BookmarkColumn;
import ch.cyberduck.ui.browser.BrowserColumn;
import ch.cyberduck.ui.browser.DownloadDirectoryFinder;
import ch.cyberduck.ui.browser.PathReloadFinder;
import ch.cyberduck.ui.browser.RecursiveSearchFilter;
import ch.cyberduck.ui.browser.SearchFilterFactory;
import ch.cyberduck.ui.browser.UploadDirectoryFinder;
import ch.cyberduck.ui.browser.UploadTargetFinder;
import ch.cyberduck.ui.cocoa.callback.PromptAlertCallback;
import ch.cyberduck.ui.cocoa.callback.PromptLimitedListProgressListener;
import ch.cyberduck.ui.cocoa.callback.PromptShareeCallback;
import ch.cyberduck.ui.cocoa.datasource.BookmarkTableDataSource;
import ch.cyberduck.ui.cocoa.datasource.BrowserListViewDataSource;
import ch.cyberduck.ui.cocoa.datasource.BrowserOutlineViewDataSource;
import ch.cyberduck.ui.cocoa.datasource.BrowserTableDataSource;
import ch.cyberduck.ui.cocoa.delegate.ArchiveMenuDelegate;
import ch.cyberduck.ui.cocoa.delegate.CopyURLMenuDelegate;
import ch.cyberduck.ui.cocoa.delegate.EditMenuDelegate;
import ch.cyberduck.ui.cocoa.delegate.OpenURLMenuDelegate;
import ch.cyberduck.ui.cocoa.delegate.TagsMenuDelegate;
import ch.cyberduck.ui.cocoa.delegate.URLMenuDelegate;
import ch.cyberduck.ui.cocoa.toolbar.BrowserToolbarFactory;
import ch.cyberduck.ui.cocoa.toolbar.BrowserToolbarValidator;
import ch.cyberduck.ui.cocoa.view.BookmarkCell;
import ch.cyberduck.ui.cocoa.view.OutlineCell;
import ch.cyberduck.ui.comparator.TagsComparator;
import ch.cyberduck.ui.quicklook.QuickLook;
import ch.cyberduck.ui.quicklook.QuickLookFactory;

import org.apache.commons.codec.binary.Base64;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.rococoa.Foundation;
import org.rococoa.ID;
import org.rococoa.Rococoa;
import org.rococoa.Selector;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSPoint;
import org.rococoa.cocoa.foundation.NSSize;
import org.rococoa.cocoa.foundation.NSUInteger;

import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static ch.cyberduck.ui.browser.SearchFilterFactory.HIDDEN_FILTER;

public class BrowserController extends WindowController implements NSToolbar.Delegate, NSMenu.Validation, QLPreviewPanelController {
    private static final Logger log = LogManager.getLogger(BrowserController.class);

    /**
     * Serialize read-modify-write of tags across all browser windows in this process
     */
    private static final Object TAGS_LOCK = new Object();

    private static NSPoint cascade = new NSPoint(0, 0);

    private final NSTextFieldCell outlineCellPrototype = OutlineCell.outlineCell();
    private final NSImageCell imageCellPrototype = NSImageCell.imageCell();
    private final NSTextFieldCell textCellPrototype = NSTextFieldCell.textFieldCell();
    private final NSTextFieldCell filenameCellPrototype = NSTextFieldCell.textFieldCell();

    private final TableColumnFactory browserListColumnsFactory = new TableColumnFactory();
    private final TableColumnFactory browserOutlineColumnsFactory = new TableColumnFactory();
    private final TableColumnFactory bookmarkTableColumnFactory = new TableColumnFactory();

    private final NSLayoutManager layoutManager = NSLayoutManager.layoutManager();

    public final BrowserToolbarValidator browserToolbarValidator
            = new BrowserToolbarValidator(this);

    private final AbstractHostCollection bookmarks
            = BookmarkCollection.defaultCollection();

    private final BrowserToolbarFactory browserToolbarFactory
            = new BrowserToolbarFactory(this, bookmarks);

    private final NSNotificationCenter notificationCenter
            = NSNotificationCenter.defaultCenter();

    private final QuickLook quicklook
            = QuickLookFactory.get();

    private final Preferences preferences
            = PreferencesFactory.get();

    private final Navigation navigation = new Navigation();
    private final TranscriptListener transcript = new UnifiedSystemLogTranscriptListener();
    private final TemporaryFileService temporary = TemporaryFileServiceFactory.instance();

    /**
     * Connection pool
     */
    private SessionPool pool = SessionPool.DISCONNECTED;

    private final Map<Path, Editor> editors = new HashMap<>();

    private Path workdir;
    /**
     * Hide files beginning with '.'
     */
    private boolean showHiddenFiles;
    private Filter<Path> filenameFilter;

    private PathPasteboard pasteboard = PathPasteboard.EMPTY;
    private PathPasteboard draggingPasteboard = PathPasteboard.EMPTY;

    /**
     * Selected files in browser view. Invalidated on selection change and when rendering browser
     */
    private volatile Selection selection;

    private final ListProgressListener listener
            = new PromptLimitedListProgressListener(this);
    /**
     * Caching files listings of previously listed directories
     */
    private final Cache<Path> cache
            = new ReverseLookupCache<>(new PathCache(preferences.getInteger("browser.cache.size")), preferences.getInteger("browser.cache.size"));

    private final TransferQueue queue = new TransferQueue(1);

    private Scheduler<?> scheduler;

    private final NavigationController listNavigationController = new NavigationController(navigation);
    private final NavigationController outlineNavigationController = new NavigationController(navigation);
    private final BundleController listStatusController = new StatusController();
    private final BundleController outlineStatusController = new StatusController();

    @Outlet
    private NSView listNavigationContainerView;
    @Outlet
    private NSView outlineNavigationContainerView;
    @Outlet
    private NSView listStatusContainerView;
    @Outlet
    private NSView outlineStatusContainerView;
    @Outlet
    private NSProgressIndicator bookmarkProgressIndicator;
    @Outlet
    private NSProgressIndicator browserListProgressIndicator;
    @Outlet
    private NSProgressIndicator browserOutlineProgressIndicator;
    @Delegate
    private BrowserOutlineViewDataSource browserOutlineModel;
    @Outlet
    private NSOutlineView browserOutlineView;
    @Delegate
    private AbstractBrowserTableDelegate browserOutlineViewDelegate;
    @Delegate
    private BrowserListViewDataSource browserListModel;
    @Outlet
    private NSTableView browserListView;
    @Delegate
    private AbstractBrowserTableDelegate browserListViewDelegate;
    @Outlet
    private NSToolbar toolbar;
    @Outlet
    private NSTitlebarAccessoryViewController accessoryView;
    @Outlet
    private NSTabView browserTabView;
    @Outlet
    private NSMenu editMenu;
    @Delegate
    private EditMenuDelegate editMenuDelegate;
    @Outlet
    private NSMenu urlMenu;
    @Delegate
    private URLMenuDelegate urlMenuDelegate;
    @Outlet
    private NSMenu openUrlMenu;
    @Delegate
    private URLMenuDelegate openUrlMenuDelegate;
    @Outlet
    private NSMenu archiveMenu;
    @Delegate
    private ArchiveMenuDelegate archiveMenuDelegate;
    private NSMenu tagsMenu;
    @Delegate
    private TagsMenuDelegate tagsMenuDelegate;
    @Outlet
    private NSSegmentedControl bookmarkSwitchView;
    @Delegate
    private BookmarkTableDataSource bookmarkModel;
    @Outlet
    private NSTableView bookmarkTable;
    @Delegate
    private AbstractTableDelegate<Host, BookmarkColumn> bookmarkTableDelegate;
    @Outlet
    private NSSearchField searchField;
    @Outlet
    private NSButton editBookmarkButton;
    @Outlet
    private NSButton addBookmarkButton;
    @Outlet
    private NSButton deleteBookmarkButton;
    @Outlet
    private NSOpenPanel downloadToPanel;
    @Outlet
    private NSSavePanel downloadAsPanel;
    @Outlet
    private NSOpenPanel syncPanel;
    @Outlet
    private NSOpenPanel uploadPanel;
    @Outlet
    private NSButton uploadPanelHiddenFilesCheckbox;

    {
        if(PreferencesFactory.get().getBoolean("browser.showHidden")) {
            this.filenameFilter = SearchFilterFactory.NULL_FILTER;
            this.showHiddenFiles = true;
        }
        else {
            this.filenameFilter = HIDDEN_FILTER;
            this.showHiddenFiles = false;
        }
    }

    public static void updateBookmarkTableRowHeight() {
        for(BrowserController controller : MainController.getBrowsers()) {
            controller._updateBookmarkTableRowHeight();
        }
    }

    public static void updateBrowserTableAttributes() {
        for(BrowserController controller : MainController.getBrowsers()) {
            controller._updateBrowserTableAttributes();
        }
    }

    public static void updateBrowserTableColumns() {
        for(BrowserController controller : MainController.getBrowsers()) {
            controller._updateBrowserTableColumns();
        }
    }

    /**
     * @param app Singleton
     * @return NSApplication.TerminateLater if the application should not yet be terminated
     */
    public static NSUInteger applicationShouldTerminate(final NSApplication app) {
        // Determine if there are any open connections
        for(final BrowserController controller : MainController.getBrowsers()) {
            if(!controller.unmount(new SheetCallback() {
                                       @Override
                                       public void callback(final int returncode) {
                                           if(returncode == DEFAULT_OPTION) { //Disconnect
                                               controller.window().close();
                                               if(NSApplication.NSTerminateNow.equals(BrowserController.applicationShouldTerminate(app))) {
                                                   app.replyToApplicationShouldTerminate(true);
                                               }
                                           }
                                           else {
                                               app.replyToApplicationShouldTerminate(false);
                                           }

                                       }
                                   }, new Runnable() {
                                       @Override
                                       public void run() {
                                           //
                                       }
                                   }
            )) {
                return NSApplication.NSTerminateCancel;
            }
        }
        return NSApplication.NSTerminateNow;
    }

    @Override
    protected String getBundleName() {
        return "Browser";
    }

    protected void validateToolbar() {
        toolbar.validateVisibleItems();
    }

    @Override
    public void loadBundle() {
        listNavigationController.loadBundle();
        outlineNavigationController.loadBundle();
        listStatusController.loadBundle();
        outlineStatusController.loadBundle();
        super.loadBundle();
    }

    @Override
    public void awakeFromNib() {
        super.awakeFromNib();
        this.addSubview(listNavigationContainerView, listNavigationController.view());
        this.addSubview(outlineNavigationContainerView, outlineNavigationController.view());
        this.addSubview(listStatusContainerView, listStatusController.view());
        this.addSubview(outlineStatusContainerView, outlineStatusController.view());
        // Configure Toolbar
        this.toolbar = NSToolbar.toolbarWithIdentifier("Cyberduck Toolbar");
        this.toolbar.setDelegate((this.id()));
        this.toolbar.setAllowsUserCustomization(true);
        this.toolbar.setAutosavesConfiguration(true);
        this.window.setToolbar(toolbar);
        this.configureBrowserColumns();
        this.configureTagsMenu();
        if(!LicenseFactory.find().verify()) {
            this.addDonateWindowTitle();
        }
        this.selectBookmarks(BookmarkSwitchSegement.bookmarks);
    }

    private final class StatusController extends BundleController implements BackgroundActionListener {
        @Outlet
        private NSView statusView;
        @Outlet
        private NSProgressIndicator statusSpinner;
        @Outlet
        private NSTextField statusLabel;
        @Outlet
        private NSButton securityLabel;

        @Override
        protected String getBundleName() {
            return "Status";
        }

        @Override
        public NSView view() {
            return statusView;
        }

        @Outlet
        public void setStatusView(final NSView statusView) {
            this.statusView = statusView;
        }

        @Outlet
        public void setStatusSpinner(NSProgressIndicator statusSpinner) {
            this.statusSpinner = statusSpinner;
            this.statusSpinner.setDisplayedWhenStopped(false);
            this.statusSpinner.setIndeterminate(true);
        }

        @Outlet
        public void setStatusLabel(NSTextField statusLabel) {
            this.statusLabel = statusLabel;
            this.statusLabel.setFont(NSFont.monospacedDigitSystemFontOfSize(NSFont.smallSystemFontSize()));
        }

        @Outlet
        public void setSecurityLabel(NSButton securityLabel) {
            this.securityLabel = securityLabel;
            this.securityLabel.setEnabled(false);
            this.securityLabel.setTarget(this.id());
            this.securityLabel.setAction(Foundation.selector("securityLabelButtonClicked:"));
        }

        @Action
        public void securityLabelButtonClicked(final ID sender) {
            final List<X509Certificate> certificates = Arrays.asList(pool.getFeature(X509TrustManager.class).getAcceptedIssuers());
            if(certificates.isEmpty()) {
                return;
            }
            try {
                final NSMutableArray certs = NSMutableArray.arrayWithCapacity(new NSUInteger(certificates.size()));
                for(X509Certificate certificate : certificates) {
                    certs.addObject(SecurityFunctions.library.SecCertificateCreateWithData(null,
                            NSData.dataWithBase64EncodedString(Base64.encodeBase64String(certificate.getEncoded()))));
                }
                final SFCertificatePanel panel = SFCertificatePanel.sharedCertificatePanel();
                panel.setShowsHelp(false);
                // Implementation of this delegate method is optional
                panel.beginSheetForWindow_modalDelegate_didEndSelector_contextInfo_certificates_showGroup(
                        window, this.id(), Foundation.selector("certificateSheetDidEnd:returnCode:contextInfo:"), null, certs, true);
            }
            catch(CertificateException e) {
                log.warn("Failure decoding certificate {}", e.getMessage());
            }
        }

        @Action
        public void certificateSheetDidEnd_returnCode_contextInfo(NSWindow sheet, NSInteger returnCode, NSObject contextInfo) {
            //
        }

        @Override
        public void start(final BackgroundAction<?> action) {
            statusSpinner.startAnimation(null);
        }

        @Override
        public void stop(final BackgroundAction<?> action) {
            statusSpinner.stopAnimation(null);
            securityLabel.setImage(pool.getHost().getProtocol().isSecure() ? IconCacheFactory.<NSImage>get().iconNamed("NSLockLockedTemplate")
                    : IconCacheFactory.<NSImage>get().iconNamed("NSLockUnlockedTemplate"));
            securityLabel.setEnabled(pool.getFeature(X509TrustManager.class) != null);
        }

        @Override
        public void message(final String label) {
            if(StringUtils.isNotBlank(label)) {
                // Update the status label at the bottom of the browser window
                statusLabel.setAttributedStringValue(NSAttributedString.attributedStringWithAttributes(label, TRUNCATE_MIDDLE_ATTRIBUTES));
            }
            else {
                if(isMounted()) {
                    statusLabel.setAttributedStringValue(
                            NSAttributedString.attributedStringWithAttributes(MessageFormat.format(LocaleFactory.localizedString("{0} Items"),
                                    String.valueOf(getSelectedBrowserView().numberOfRows())), TRUNCATE_MIDDLE_ATTRIBUTES));
                }
                else {
                    statusLabel.setStringValue(StringUtils.EMPTY);
                }
            }
        }
    }

    private final class NavigationController extends BundleController {
        private final Navigation navigation;

        public NavigationController(final Navigation navigation) {
            this.navigation = navigation;
        }

        @Outlet
        private NSView navigationView;
        @Outlet
        private NSPopUpButton pathPopupButton;
        @Outlet
        private NSSegmentedControl navigationButton;
        @Outlet
        private NSSegmentedControl upButton;

        @Override
        protected String getBundleName() {
            return "Navigation";
        }

        @Override
        public NSView view() {
            return navigationView;
        }

        private void setNavigation(final Path workdir) {
            pathPopupButton.removeAllItems();
            final boolean enabled = workdir != null;
            if(enabled) {
                // Update the current working directory
                navigation.add(workdir);
                Path p = workdir;
                do {
                    this.addNavigation(p);
                    p = p.getParent();
                }
                while(!p.isRoot());
                this.addNavigation(p);
            }
            pathPopupButton.setEnabled(enabled);
            navigationButton.setEnabled_forSegment(enabled && navigation.getBack().size() > 1, NavigationSegment.back.position());
            navigationButton.setEnabled_forSegment(enabled && !navigation.getForward().isEmpty(), NavigationSegment.forward.position());
            upButton.setEnabled_forSegment(enabled && !workdir.isRoot(), NavigationSegment.up.position());
        }

        private void addNavigation(final Path folder) {
            pathPopupButton.addItemWithTitle(folder.getAbsolute());
            pathPopupButton.lastItem().setRepresentedObject(folder.getAbsolute());
            if(folder.isVolume()) {
                pathPopupButton.lastItem().setImage(IconCacheFactory.<NSImage>get().volumeIcon(pool.getHost().getProtocol(), 16));
            }
            else {
                pathPopupButton.lastItem().setImage(IconCacheFactory.<NSImage>get().fileIcon(folder, 16));
            }
        }

        @Outlet
        public void setNavigationView(final NSView view) {
            this.navigationView = view;
        }

        @Outlet
        public void setNavigationButton(NSSegmentedControl button) {
            this.navigationButton = button;
            this.navigationButton.setTarget(BrowserController.this.id());
            this.navigationButton.setAction(Foundation.selector("navigationButtonClicked:"));
            final NSSegmentedCell cell = Rococoa.cast(this.navigationButton.cell(), NSSegmentedCell.class);
            this.navigationButton.setImage_forSegment(IconCacheFactory.<NSImage>get().iconNamed("nav-backward.tiff"), NavigationSegment.back.position());
            this.navigationButton.imageForSegment(NavigationSegment.back.position()).setTemplate(true);
            cell.setToolTip_forSegment(LocaleFactory.localizedString("Back", "Main"), NavigationSegment.back.position());
            this.navigationButton.setImage_forSegment(IconCacheFactory.<NSImage>get().iconNamed("nav-forward.tiff"), NavigationSegment.forward.position());
            this.navigationButton.imageForSegment(NavigationSegment.forward.position()).setTemplate(true);
            cell.setToolTip_forSegment(LocaleFactory.localizedString("Forward", "Main"), NavigationSegment.forward.position());
        }

        @Outlet
        public void setUpButton(NSSegmentedControl upButton) {
            this.upButton = upButton;
            this.upButton.setTarget(BrowserController.this.id());
            this.upButton.setAction(Foundation.selector("upButtonClicked:"));
            this.upButton.setImage_forSegment(IconCacheFactory.<NSImage>get().iconNamed("nav-up.tiff"), NavigationSegment.up.position());
            this.upButton.imageForSegment(NavigationSegment.up.position()).setTemplate(true);
        }

        @Outlet
        public void setPathPopup(NSPopUpButton button) {
            this.pathPopupButton = button;
            this.pathPopupButton.setTarget(BrowserController.this.id());
            this.pathPopupButton.setAction(Foundation.selector("pathPopupSelectionChanged:"));
        }
    }

    public Comparator<Path> getComparator() {
        return this.getSelectedBrowserDelegate().getSortingComparator();
    }

    public Filter<Path> getFilter() {
        return this.filenameFilter;
    }

    protected void setFilter(final Filter<Path> filter) {
        log.debug("Set path filter to {}", filter);
        if(null == filter) {
            this.searchField.setStringValue(StringUtils.EMPTY);
            this.filenameFilter = SearchFilterFactory.create(showHiddenFiles);
        }
        else {
            this.filenameFilter = filter;
        }
    }

    /**
     * @return Files copied or cut to the pasteboard
     */
    public PathPasteboard getPasteboard() {
        return pasteboard;
    }

    /**
     * @return Files of drag session in progress
     */
    public PathPasteboard getDraggingPasteboard() {
        return draggingPasteboard;
    }

    protected void setShowHiddenFiles(boolean showHidden) {
        if(showHidden) {
            this.showHiddenFiles = true;
        }
        else {
            this.showHiddenFiles = false;
        }
        this.setFilter(null);
    }

    /**
     * Make the browser reload its content. Will make use of the cache.
     */
    public void reload() {
        if(this.isMounted()) {
            this.reload(Collections.singleton(workdir), this.getSelectedPaths(), false);
        }
        else {
            this.reload(Collections.emptySet(), Collections.emptyList(), false);
        }
    }

    /**
     * Make the browser reload its content. Invalidates the cache.
     *
     * @param selected The items to be selected
     */
    public void reload(final List<Path> changed, final List<Path> selected) {
        this.reload(new PathReloadFinder().find(changed), selected, true);
    }

    /**
     * Make the browser reload its content. Invalidates the cache.
     *
     * @param folders    Folders to render
     * @param selected   The items to be selected
     * @param invalidate Invalidate the cache before rendering
     */
    public void reload(final Set<Path> folders, final List<Path> selected, final boolean invalidate) {
        log.debug("Reload data with selected files {}", selected);
        final BrowserTableDataSource model = this.getSelectedBrowserModel();
        final NSTableView browser = this.getSelectedBrowserView();
        if(null == workdir) {
            // Render empty browser on disconnect
            this.reload(browser, model, selected, Collections.emptyList());
        }
        else {
            if(folders.isEmpty()) {
                // Render empty browser
                this.reload(browser, model, selected, Collections.emptyList());
            }
            else {
                final List<Path> valid = new ArrayList<>();
                for(final Path folder : folders) {
                    if(invalidate) {
                        // Invalidate cache
                        cache.invalidate(folder);
                    }
                    else {
                        if(cache.isValid(folder)) {
                            valid.add(folder);
                            continue;
                        }
                    }
                    // Delay render until path is cached in the background
                    this.background(new WorkerBackgroundAction<>(this, pool,
                                    new ListWorker(cache, folder, listener) {
                                        @Override
                                        public void cleanup(final AttributedList<Path> list) {
                                            // Put into cache
                                            super.cleanup(list);
                                            // Update the working directory if listing is successful
                                            if(!(AttributedList.<Path>emptyList() == list)) {
                                                // Reload browser
                                                reload(browser, model, selected, Collections.singletonList(folder));
                                            }
                                        }
                                    }
                            )
                    );
                }
                if(!valid.isEmpty()) {
                    reload(browser, model, selected, valid);
                }
            }
        }
    }

    /**
     * @param browser  Browser view
     * @param model    Browser Model
     * @param selected Selected files in the browser
     * @param folders  Folders to render
     */
    private void reload(final NSTableView browser, final BrowserTableDataSource model, final List<Path> selected, final List<Path> folders) {
        this.setNavigation();
        model.render(browser, folders);
        // Update scroller range to match the new content size
        browser.enclosingScrollView().reflectScrolledClipView(browser.superview());
        // Rows may have changed without selection change notification
        this.invalidateSelection();
        this.setStatus();
        this.select(selected);
    }

    private void select(final List<Path> selected) {
        if(CollectionUtils.isEqualCollection(this.getSelectedPaths(), selected)) {
            return;
        }
        final NSTableView browser = this.getSelectedBrowserView();
        browser.deselectAll(null);
        this.invalidateSelection();
        for(Path path : selected) {
            this.select(path);
        }
    }

    /**
     * @param file Path to select
     */
    private void select(final Path file) {
        final NSTableView browser = this.getSelectedBrowserView();
        final BrowserTableDataSource model = this.getSelectedBrowserModel();
        log.debug("Select row for reference {}", file);
        int row = model.indexOf(browser, file);
        if(-1 == row) {
            log.warn("Failed to find row for {}", file);
            return;
        }
        final NSInteger index = new NSInteger(row);
        browser.selectRowIndexes(NSIndexSet.indexSetWithIndex(index), true);
        this.invalidateSelection();
        browser.scrollRowToVisible(index);
    }

    private void updateQuickLookSelection(final List<Path> selected) {
        final List<TransferItem> downloads = new ArrayList<>();
        for(Path file : selected) {
            if(!file.isFile()) {
                continue;
            }
            downloads.add(new TransferItem(file, temporary.create(String.format("quicklook-%s", pool.getHost().getUuid()), file)));
        }
        if(!downloads.isEmpty()) {
            this.background(new QuicklookTransferBackgroundAction(this, quicklook, pool, queue, downloads));
        }
    }

    private Path getWorkdirFromSelection() {
        if(this.getSelectionCount() == 1) {
            final Path selected = this.getSelectedPath();
            if(null != selected) {
                return selected.getParent();
            }
        }
        return workdir;
    }

    /**
     * @return The first selected path found or null if there is no selection
     */
    public Path getSelectedPath() {
        final NSTableView view = this.getSelectedBrowserView();
        final Selection cached = selection;
        if(null != cached && cached.view == view) {
            return cached.files.isEmpty() ? null : cached.files.get(0);
        }
        // Only lookup first selected row
        final NSUInteger index = view.selectedRowIndexes().firstIndex();
        if(index.equals(NSIndexSet.NSNotFound)) {
            return null;
        }
        return this.getSelectedBrowserDelegate().pathAtRow(index.intValue());
    }

    /**
     * @return All selected paths or an empty list if there is no selection
     */
    public List<Path> getSelectedPaths() {
        final NSTableView view = this.getSelectedBrowserView();
        final Selection cached = selection;
        if(null != cached && cached.view == view) {
            return new ArrayList<>(cached.files);
        }
        final AbstractBrowserTableDelegate delegate = this.getSelectedBrowserDelegate();
        final NSIndexSet iterator = view.selectedRowIndexes();
        final List<Path> selected = new ArrayList<>();
        for(NSUInteger index = iterator.firstIndex(); !index.equals(NSIndexSet.NSNotFound); index = iterator.indexGreaterThanIndex(index)) {
            final Path file = delegate.pathAtRow(index.intValue());
            if(null == file) {
                break;
            }
            selected.add(file);
        }
        selection = new Selection(view, selected);
        return new ArrayList<>(selected);
    }

    /**
     * Discard cached selected files
     */
    private void invalidateSelection() {
        selection = null;
    }

    private static final class Selection {
        private final NSTableView view;
        private final List<Path> files;

        private Selection(final NSTableView view, final List<Path> files) {
            this.view = view;
            this.files = files;
        }
    }

    public int getSelectionCount() {
        return this.getSelectedBrowserView().numberOfSelectedRows().intValue();
    }

    @Override
    public void setWindow(final NSWindow window) {
        window.setMiniwindowImage(IconCacheFactory.<NSImage>get().iconNamed("cyberduck-document.icns"));
        window.setCollectionBehavior(window.collectionBehavior() | NSWindow.NSWindowCollectionBehavior.NSWindowCollectionBehaviorFullScreenPrimary);
        window.setContentMinSize(new NSSize(600d, 200d));
        window.setMovableByWindowBackground(true);
        if(window.respondsToSelector(Foundation.selector("setTabbingIdentifier:"))) {
            window.setTabbingIdentifier(preferences.getProperty("browser.window.tabbing.identifier"));
        }
        if(window.respondsToSelector(Foundation.selector("setToolbarStyle:"))) {
            window.setToolbarStyle(NSWindow.NSWindowToolbarStyle.NSWindowToolbarStyleUnified);
        }
        if(window.respondsToSelector(Foundation.selector("setTitlebarSeparatorStyle:"))) {
            window.setTitlebarSeparatorStyle(NSWindow.NSTitlebarSeparatorStyle.NSTitlebarSeparatorStyleNone);
        }
        // Accept file promises from history tab
        window.registerForDraggedTypes(NSArray.arrayWithObject(NSPasteboard.kPasteboardTypeFilePromiseContent));
        super.setWindow(window);
    }

    @Override
    public String windowFrameName() {
        if(pool != SessionPool.DISCONNECTED) {
            return pool.getHost().getUuid();
        }
        return "Browser";
    }

    @Override
    public void display(final boolean key, final String frameName) {
        super.display(key, frameName);
        cascade = this.cascade(cascade);
    }

    @Override
    public void windowWillClose(final NSNotification notification) {
        // Convert from lower left to top left coordinates
        cascade = new NSPoint(window.frame().origin.x.doubleValue(),
                window.frame().origin.y.doubleValue() + window.frame().size.height.doubleValue());
        super.windowWillClose(notification);
    }

    /**
     * NSDraggingDestination protocol implementation
     *
     * @return NSDragOperation
     */
    @Action
    public NSUInteger draggingEntered(final NSDraggingInfo sender) {
        return this.draggingUpdated(sender);
    }

    /**
     * NSDraggingDestination protocol implementation
     */
    @Action
    public NSUInteger draggingUpdated(final NSDraggingInfo sender) {
        if(HostPasteboard.getPasteboard().isEmpty()) {
            // No bookmarks dragged from bookmark table
            return NSDraggingInfo.NSDragOperationNone;
        }
        final NSPasteboard pasteboard = sender.draggingPasteboard();
        if(pasteboard.availableTypeFromArray(NSArray.arrayWithObject(NSPasteboard.kPasteboardTypeFilePromiseContent)) != null) {
            // Hit test in frame view including toolbar where tab switch view is placed and not in content view
            final NSView hit = sender.draggingDestinationWindow().contentView().superview().hitTest(sender.draggingLocation());
            if(hit != null) {
                if(hit.isDescendantOf(bookmarkSwitchView)) {
                    return NSDraggingInfo.NSDragOperationCopy;
                }
            }
        }
        return NSDraggingInfo.NSDragOperationNone;
    }

    /**
     * NSDraggingDestination protocol implementation
     */
    @Action
    public boolean prepareForDragOperation(final NSDraggingInfo sender) {
        // Continue to performDragOperation
        return true;
    }

    /**
     * NSDraggingDestination protocol implementation
     */
    @Action
    public boolean performDragOperation(final NSDraggingInfo sender) {
        for(Host bookmark : HostPasteboard.getPasteboard()) {
            final Host duplicate = new HostDictionary<>().deserialize(bookmark.serialize(SerializerFactory.get()));
            // Make sure a new UUID is assigned for duplicate
            duplicate.setUuid(null);
            bookmarks.add(0, duplicate);
        }
        return true;
    }

    @Outlet
    public void setOutlineNavigationContainerView(final NSView view) {
        this.outlineNavigationContainerView = view;
    }

    @Outlet
    public void setListNavigationContainerView(final NSView view) {
        this.listNavigationContainerView = view;
    }

    @Outlet
    public void setOutlineStatusContainerView(final NSView outlineStatusContainerView) {
        this.outlineStatusContainerView = outlineStatusContainerView;
    }

    @Outlet
    public void setListStatusContainerView(final NSView listStatusContainerView) {
        this.listStatusContainerView = listStatusContainerView;
    }

    @Action
    public void setDonateButton(NSButton button) {
        button.setTitle(LocaleFactory.localizedString("Get a registration key!", "License"));
        button.setAction(Foundation.selector("donateMenuClicked:"));
        button.sizeToFit();
        NSView view = NSView.create();
        view.setFrameSize(new NSSize(button.frame().size.width.doubleValue() + 10d, button.frame().size.height.doubleValue()));
        view.addSubview(button);
        accessoryView = NSTitlebarAccessoryViewController.create();
        accessoryView.setView(view);
        if(accessoryView.respondsToSelector(Foundation.selector("setAutomaticallyAdjustsSize:"))) {
            accessoryView.setAutomaticallyAdjustsSize(true);
        }
        accessoryView.setLayoutAttribute(NSTitlebarAccessoryViewController.NSLayoutAttributeRight);
    }

    private void addDonateWindowTitle() {
        window.addTitlebarAccessoryViewController(accessoryView);
    }

    public void removeDonateWindowTitle() {
        accessoryView.removeFromParentViewController();
    }

    public BrowserTab getSelectedTabView() {
        return BrowserTab.byPosition(browserTabView.indexOfTabViewItem(browserTabView.selectedTabViewItem()));
    }

    @Action
    public void setBrowserTabView(NSTabView browserTabView) {
        this.browserTabView = browserTabView;
    }

    /**
     * @return The currently selected browser view (which is either an outlineview or a plain tableview)
     */
    public NSTableView getSelectedBrowserView() {
        switch(BrowserSwitchSegement.byPosition(preferences.getInteger("browser.view"))) {
            case list:
                return browserListView;
            case outline:
            default:
                return browserOutlineView;
        }
    }

    /**
     * @return The datasource of the currently selected browser view
     */
    public BrowserTableDataSource getSelectedBrowserModel() {
        switch(BrowserSwitchSegement.byPosition(preferences.getInteger("browser.view"))) {
            case list:
                return browserListModel;
            case outline:
            default:
                return browserOutlineModel;
        }
    }

    public AbstractBrowserTableDelegate getSelectedBrowserDelegate() {
        switch(BrowserSwitchSegement.byPosition(preferences.getInteger("browser.view"))) {
            case list:
                return browserListViewDelegate;
            case outline:
            default:
                return browserOutlineViewDelegate;
        }
    }

    @Action
    public void setEditMenu(NSMenu editMenu) {
        this.editMenu = editMenu;
        this.editMenuDelegate = new EditMenuDelegate() {
            @Override
            protected Path getEditable() {
                final Path selected = BrowserController.this.getSelectedPath();
                if(null == selected) {
                    return null;
                }
                if(isEditable(selected)) {
                    return selected;
                }
                return null;
            }

            @Override
            protected ID getTarget() {
                return BrowserController.this.id();
            }
        };
        this.editMenu.setDelegate(editMenuDelegate.id());
    }

    public EditMenuDelegate getEditMenuDelegate() {
        return editMenuDelegate;
    }

    @Action
    public void setUrlMenu(NSMenu urlMenu) {
        this.urlMenu = urlMenu;
        this.urlMenuDelegate = new CopyURLMenuDelegate() {
            @Override
            protected SessionPool getSession() {
                return pool;
            }

            @Override
            protected List<Path> getSelected() {
                final List<Path> s = BrowserController.this.getSelectedPaths();
                if(s.isEmpty()) {
                    if(BrowserController.this.isMounted()) {
                        return Collections.singletonList(workdir);
                    }
                }
                return s;
            }
        };
        this.urlMenu.setDelegate(urlMenuDelegate.id());
    }

    @Action
    public void setOpenUrlMenu(NSMenu openUrlMenu) {
        this.openUrlMenu = openUrlMenu;
        this.openUrlMenuDelegate = new OpenURLMenuDelegate() {
            @Override
            protected SessionPool getSession() {
                return pool;
            }

            @Override
            protected List<Path> getSelected() {
                final List<Path> s = BrowserController.this.getSelectedPaths();
                if(s.isEmpty()) {
                    if(BrowserController.this.isMounted()) {
                        return Collections.singletonList(workdir);
                    }
                }
                return s;
            }
        };
        this.openUrlMenu.setDelegate(openUrlMenuDelegate.id());
    }

    @Action
    public void setArchiveMenu(NSMenu archiveMenu) {
        this.archiveMenu = archiveMenu;
        this.archiveMenuDelegate = new ArchiveMenuDelegate();
        this.archiveMenu.setDelegate(archiveMenuDelegate.id());
    }

    @Action
    public void sortBookmarksByNickame(final ID sender) {
        bookmarks.sort(BookmarkCollection.SORT_BY_NICKNAME);
        this.reloadBookmarks();
    }

    @Action
    public void sortBookmarksByHostname(final ID sender) {
        bookmarks.sort(BookmarkCollection.SORT_BY_HOSTNAME);
        this.reloadBookmarks();
    }

    @Action
    public void sortBookmarksByProtocol(final ID sender) {
        bookmarks.sort(BookmarkCollection.SORT_BY_PROTOCOL);
        this.reloadBookmarks();
    }

    @Action
    public void setBookmarkSwitchView(NSSegmentedControl bookmarkSwitchView) {
        this.bookmarkSwitchView = bookmarkSwitchView;
        this.bookmarkSwitchView.setSegmentCount(4);
        final NSSegmentedCell cell = Rococoa.cast(this.bookmarkSwitchView.cell(), NSSegmentedCell.class);
        cell.setToolTip_forSegment(LocaleFactory.localizedString("Browser", "Preferences"), BookmarkSwitchSegement.browser.ordinal());
        this.bookmarkSwitchView.setImage_forSegment(BookmarkSwitchSegement.browser.image(), BookmarkSwitchSegement.browser.ordinal());
        cell.setToolTip_forSegment(LocaleFactory.localizedString("Bookmarks", "Browser"), BookmarkSwitchSegement.bookmarks.ordinal());
        this.bookmarkSwitchView.setImage_forSegment(BookmarkSwitchSegement.bookmarks.image(), BookmarkSwitchSegement.bookmarks.ordinal());
        cell.setToolTip_forSegment(LocaleFactory.localizedString("History"), BookmarkSwitchSegement.history.ordinal());
        this.bookmarkSwitchView.setImage_forSegment(BookmarkSwitchSegement.history.image(), BookmarkSwitchSegement.history.ordinal());
        cell.setToolTip_forSegment(LocaleFactory.localizedString("Bonjour"), BookmarkSwitchSegement.rendezvous.ordinal());
        this.bookmarkSwitchView.setImage_forSegment(BookmarkSwitchSegement.rendezvous.image(), BookmarkSwitchSegement.rendezvous.ordinal());
        this.bookmarkSwitchView.setTarget(this.id());
        this.bookmarkSwitchView.setAction(Foundation.selector("bookmarkSwitchButtonClicked:"));
    }

    public NSSegmentedControl getBookmarkSwitchView() {
        return bookmarkSwitchView;
    }

    @Action
    public void bookmarkSwitchMenuClicked(final NSMenuItem sender) {
        switch(this.getSelectedTabView()) {
            case bookmarks:
                this.selectBrowser(BrowserSwitchSegement.byPosition(preferences.getInteger("browser.view")));
                break;
            case list:
            case outline:
                this.selectBookmarks(BookmarkSwitchSegement.bookmarks);
                break;
        }
    }

    @Action
    public void bookmarkSwitchButtonClicked(final ID sender) {
        // Toggle
        final BookmarkSwitchSegement selected = BookmarkSwitchSegement.byPosition(bookmarkSwitchView.selectedSegment());
        switch(selected) {
            case browser:
                this.selectBrowser(BrowserSwitchSegement.outline);
                break;
            case bookmarks:
            case history:
            case rendezvous:
                this.selectBookmarks(selected);
                break;
        }
    }

    @Action
    public void browserSwitchButtonClicked(final NSSegmentedControl sender) {
        // Highlight selected browser view
        this.selectBrowser(BrowserSwitchSegement.byPosition(sender.selectedSegment()));
    }

    @Action
    public void browserSwitchMenuClicked(final NSMenuItem sender) {
        // Highlight selected browser view
        this.selectBrowser(BrowserSwitchSegement.byPosition(sender.tag()));
    }

    private void selectBrowser(final BrowserSwitchSegement selected) {
        if(this.isConnected()) {
            window.setRepresentedFilename(HistoryCollection.defaultCollection().getFile(pool.getHost()).getAbsolute());
            if(window.respondsToSelector(Foundation.selector("setSubtitle:"))) {
                window.setTitle(BookmarkNameProvider.toString(pool.getHost(), false));
                window.setSubtitle(BookmarkNameProvider.toHostname(pool.getHost(), true));
            }
            else {
                window.setTitle(BookmarkNameProvider.toString(pool.getHost(), true));
            }
        }
        else {
            window.setRepresentedFilename(StringUtils.EMPTY);
            window.setTitle(LocaleFactory.localizedString("Browser", "Preferences"));
            if(window.respondsToSelector(Foundation.selector("setSubtitle:"))) {
                window.setSubtitle(StringUtils.EMPTY);
            }
        }
        this._updateBrowserTableAttributes();
        bookmarkSwitchView.setSelectedSegment(BookmarkSwitchSegement.browser.ordinal());
        this.setNavigation();
        switch(selected) {
            case list:
                browserTabView.selectTabViewItemAtIndex(BrowserTab.list.ordinal());
                // Fit columns to table width now that the view has its final frame
                browserListView.sizeToFit();
                break;
            case outline:
                browserTabView.selectTabViewItemAtIndex(BrowserTab.outline.ordinal());
                browserOutlineView.sizeToFit();
                break;
        }
        // Save selected browser view
        preferences.setProperty("browser.view", selected.ordinal());
        // Remove any custom file filter
        this.setFilter(null);
        this.reload();
    }

    private void selectBookmarks(final BookmarkSwitchSegement selected) {
        bookmarkSwitchView.setSelectedSegment(selected.ordinal());
        // Display bookmarks
        browserTabView.selectTabViewItemAtIndex(BrowserTab.bookmarks.ordinal());
        final AbstractHostCollection source;
        switch(selected) {
            case history:
                window.setTitle(LocaleFactory.localizedString("History"));
                if(window.respondsToSelector(Foundation.selector("setSubtitle:"))) {
                    window.setSubtitle(MessageFormat.format(LocaleFactory.localizedString("{0} Bookmarks"),
                            String.valueOf(bookmarkTable.numberOfRows())));
                }
                source = HistoryCollection.defaultCollection();
                break;
            case rendezvous:
                window.setTitle(LocaleFactory.localizedString("Bonjour"));
                source = RendezvousCollection.defaultCollection();
                break;
            case bookmarks:
            default:
                window.setTitle(LocaleFactory.localizedString("Bookmarks", "Browser"));
                source = bookmarks;
                break;
        }
        window.setRepresentedFilename(StringUtils.EMPTY);
        if(window.respondsToSelector(Foundation.selector("setSubtitle:"))) {
            window.setSubtitle(MessageFormat.format(LocaleFactory.localizedString("{0} Bookmarks"),
                    String.valueOf(source.size())));
        }
        if(!source.isLoaded()) {
            bookmarkProgressIndicator.startAnimation(null);
            source.addListener(new AbstractCollectionListener<Host>() {
                @Override
                public void collectionLoaded() {
                    invoke(new WindowMainAction(BrowserController.this) {
                        @Override
                        public void run() {
                            bookmarkProgressIndicator.stopAnimation(null);
                            bookmarkTable.setGridStyleMask(NSTableView.NSTableViewSolidHorizontalGridLineMask);
                        }
                    });
                    source.removeListener(this);
                }
            });
        }
        else {
            bookmarkTable.setGridStyleMask(NSTableView.NSTableViewSolidHorizontalGridLineMask);
        }
        bookmarkModel.setSource(source);
        this.setBookmarkFilter(null);
        this.reloadBookmarks();
        if(this.isMounted()) {
            int row = bookmarkModel.getSource().indexOf(pool.getHost());
            if(row != -1) {
                bookmarkTable.selectRowIndexes(NSIndexSet.indexSetWithIndex(new NSInteger(row)), false);
                bookmarkTable.scrollRowToVisible(new NSInteger(row));
            }
            else {
                bookmarkTable.selectRowIndexes(NSIndexSet.indexSetWithIndex(new NSInteger(0)), false);
                bookmarkTable.scrollRowToVisible(new NSInteger(0));
            }
        }
        else {
            bookmarkTable.selectRowIndexes(NSIndexSet.indexSetWithIndex(new NSInteger(0)), false);
            bookmarkTable.scrollRowToVisible(new NSInteger(0));
        }
    }

    /**
     * Reload bookmark table from currently selected model
     */
    public void reloadBookmarks() {
        bookmarkTable.reloadData();
    }

    /**
     * QuickLook support for 10.6+
     *
     * @param panel The Preview Panel looking for a controller.
     * @return
     * @ Sent to each object in the responder chain to find a controller.
     */
    @Override
    public boolean acceptsPreviewPanelControl(QLPreviewPanel panel) {
        return true;
    }

    /**
     * QuickLook support for 10.6+ The receiver should setup the preview panel (data source, delegate, binding, etc.)
     * here.
     *
     * @param panel The Preview Panel the receiver will control.
     * @ Sent to the object taking control of the Preview Panel.
     */
    @Override
    public void beginPreviewPanelControl(QLPreviewPanel panel) {
    }

    /**
     * QuickLook support for 10.6+ The receiver should unsetup the preview panel (data source, delegate, binding, etc.)
     * here.
     *
     * @param panel The Preview Panel that the receiver will stop controlling.
     * @ Sent to the object in control of the Preview Panel just before stopping its control.
     */
    @Override
    public void endPreviewPanelControl(QLPreviewPanel panel) {
    }

    @Action
    public void setBrowserOutlineView(NSOutlineView view) {
        browserOutlineView = view;
        // receive drag events from types
        browserOutlineView.registerForDraggedTypes(NSArray.arrayWithObjects(
                NSPasteboard.NSPasteboardTypeURL,
                // Accept files dragged from the Finder for uploading
                NSPasteboard.NSPasteboardTypeFileURL,
                // Accept file promises made myself
                NSPasteboard.kPasteboardTypeFilePromiseContent
        ));
        // Move or copy within the browser
        browserOutlineView.setDraggingSourceOperationMask_forLocal(BrowserTableDataSource.DRAG_OPERATION_MASK_LOCAL, true);
        // Copy to a thirdparty application or drag to trash to delete
        browserOutlineView.setDraggingSourceOperationMask_forLocal(BrowserTableDataSource.DRAG_OPERATION_MASK_EXTERNAL, false);
        // selection properties
        browserOutlineView.setAllowsMultipleSelection(true);
        browserOutlineView.setAllowsEmptySelection(true);
        browserOutlineView.setAllowsColumnResizing(true);
        browserOutlineView.setAllowsColumnSelection(false);
        browserOutlineView.setAllowsColumnReordering(true);
        // Do not widen filename column for indentation when expanding items beyond the table width
        browserOutlineView.setAutoresizesOutlineColumn(false);

        browserOutlineView.setRowHeight(new CGFloat(layoutManager.defaultLineHeightForFont(
                NSFont.systemFontOfSize(preferences.getFloat("browser.font.size"))).intValue() + 2));

        {
            NSTableColumn c = browserOutlineColumnsFactory.create(BrowserColumn.filename.name());
            c.headerCell().setStringValue(LocaleFactory.localizedString("Filename"));
            c.setMinWidth(new CGFloat(100));
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.filename.name())));
            c.setMaxWidth(new CGFloat(1000));
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask | NSTableColumn.NSTableColumnUserResizingMask);
            outlineCellPrototype.setEditable(true);
            c.setDataCell(outlineCellPrototype);
            browserOutlineView.addTableColumn(c);
            browserOutlineView.setOutlineTableColumn(c);
        }
        browserOutlineView.setDataSource((browserOutlineModel = new BrowserOutlineViewDataSource(this, cache)).id());
        browserOutlineView.setDelegate((browserOutlineViewDelegate = new AbstractBrowserOutlineViewDelegate(
                browserOutlineView.tableColumnWithIdentifier(BrowserColumn.filename.name())
        ) {
            @Override
            public void enterKeyPressed(final ID sender) {
                if(preferences.getBoolean("browser.enterkey.rename")) {
                    if(browserOutlineView.numberOfSelectedRows().intValue() == 1) {
                        if(browserOutlineViewDelegate.isColumnRowEditable(NSTableColumn.tableColumnWithIdentifier(BrowserColumn.filename.name()), browserOutlineView.selectedRow())) {
                            renameFileButtonClicked(sender);
                        }
                    }
                }
                else {
                    this.tableRowDoubleClicked(sender);
                }
            }

            /**
             * @see NSOutlineView.Delegate
             */
            @Override
            public void outlineView_willDisplayCell_forTableColumn_item(final NSOutlineView view, final NSCell cell, final NSTableColumn tableColumn, final NSObject item) {
                if(null == item) {
                    return;
                }
                final Path file = cache.lookup(new NSObjectPathReference(item));
                if(null == file) {
                    return;
                }
                if(tableColumn.identifier().equals(BrowserColumn.filename.name())) {
                    (Rococoa.cast(cell, OutlineCell.class)).setIcon(browserOutlineModel.iconForPath(file));
                }
                if(!BrowserController.this.isConnected() || !HIDDEN_FILTER.accept(file)) {
                    Rococoa.cast(cell, NSTextFieldCell.class).setTextColor(NSColor.disabledControlTextColor());
                }
                else {
                    Rococoa.cast(cell, NSTextFieldCell.class).setTextColor(NSColor.controlTextColor());
                }
            }

            /**
             * @see NSOutlineView.Delegate
             */
            @Override
            public boolean outlineView_shouldExpandItem(final NSOutlineView view, final NSObject item) {
                NSEvent event = NSApplication.sharedApplication().currentEvent();
                if(event != null) {
                    if(NSEvent.NSLeftMouseDragged == event.type()) {
                        if(!preferences.getBoolean("browser.view.autoexpand")) {
                            log.debug("Returning false to #outlineViewShouldExpandItem while dragging because browser.view.autoexpand == false");
                            // See tickets #98 and #633
                            return false;
                        }
                        final NSInteger draggingColumn = view.columnAtPoint(view.convertPoint_fromView(event.locationInWindow(), null));
                        if(draggingColumn.intValue() != 0) {
                            log.debug("Returning false to #outlineViewShouldExpandItem for column {}", draggingColumn);
                            // See ticket #60
                            return false;
                        }
                    }
                }
                return true;
            }

            @Override
            public boolean outlineView_isGroupItem(final NSOutlineView view, final NSObject item) {
                return false;
            }

            @Override
            public void outlineViewItemWillExpand(final NSNotification notification) {
                final NSObject object = Rococoa.cast(notification.userInfo(), NSDictionary.class).objectForKey("NSObject");
                final NSObjectPathReference reference = new NSObjectPathReference(object);
                final Path directory = cache.lookup(reference);
                if(null == directory) {
                    return;
                }
                reload(Collections.singleton(directory), getSelectedPaths(), false);
            }

            /**
             * @see NSOutlineView.Delegate
             */
            @Override
            public void outlineViewItemDidExpand(final NSNotification notification) {
                invalidateSelection();
                setStatus();
            }

            @Override
            public void outlineViewItemWillCollapse(final NSNotification notification) {
                //
            }

            /**
             * @see NSOutlineView.Delegate
             */
            @Override
            public void outlineViewItemDidCollapse(final NSNotification notification) {
                invalidateSelection();
                setStatus();
            }

            @Override
            protected boolean isTypeSelectSupported() {
                return true;
            }
        }).id());

        browserOutlineView.setTarget(browserOutlineViewDelegate.id());
        browserOutlineView.setDoubleAction(Foundation.selector("tableRowDoubleClicked:"));
    }

    @Action
    public void setBrowserListView(NSTableView view) {
        browserListView = view;
        // receive drag events from types
        browserListView.registerForDraggedTypes(NSArray.arrayWithObjects(
                NSPasteboard.NSPasteboardTypeURL,
                // Accept files dragged from the Finder for uploading
                NSPasteboard.NSPasteboardTypeFileURL,
                // Accept file promises made myself
                NSPasteboard.kPasteboardTypeFilePromiseContent
        ));
        // Move or copy within the browser
        browserListView.setDraggingSourceOperationMask_forLocal(BrowserTableDataSource.DRAG_OPERATION_MASK_LOCAL, true);
        // Copy to a thirdparty application or drag to trash to delete
        browserListView.setDraggingSourceOperationMask_forLocal(BrowserTableDataSource.DRAG_OPERATION_MASK_EXTERNAL, false);
        // selection properties
        browserListView.setAllowsMultipleSelection(true);
        browserListView.setAllowsEmptySelection(true);
        browserListView.setAllowsColumnResizing(true);
        browserListView.setAllowsColumnSelection(false);
        browserListView.setAllowsColumnReordering(true);

        browserListView.setRowHeight(new CGFloat(layoutManager.defaultLineHeightForFont(
                NSFont.systemFontOfSize(preferences.getFloat("browser.font.size"))).intValue() + 2));

        {
            NSTableColumn c = browserListColumnsFactory.create(BrowserColumn.icon.name());
            c.headerCell().setStringValue(StringUtils.EMPTY);
            c.setMinWidth((20));
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.icon.name())));
            c.setMaxWidth((20));
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask);
            c.setDataCell(imageCellPrototype);
            c.dataCell().setAlignment(TEXT_ALIGNMENT_CENTER);
            browserListView.addTableColumn(c);
        }
        {
            NSTableColumn c = browserListColumnsFactory.create(BrowserColumn.filename.name());
            c.headerCell().setStringValue(BrowserColumn.filename.toString());
            c.setMinWidth((100));
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.filename.name())));
            c.setMaxWidth((1000));
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask | NSTableColumn.NSTableColumnUserResizingMask);
            filenameCellPrototype.setEditable(true);
            c.setDataCell(filenameCellPrototype);
            this.browserListView.addTableColumn(c);
        }

        browserListView.setDataSource((browserListModel = new BrowserListViewDataSource(this, cache)).id());
        browserListView.setDelegate((browserListViewDelegate = new AbstractBrowserListViewDelegate<Path>(
                browserListView.tableColumnWithIdentifier(BrowserColumn.filename.name())
        ) {
            @Override
            public void enterKeyPressed(final ID sender) {
                if(preferences.getBoolean("browser.enterkey.rename")) {
                    if(browserListView.numberOfSelectedRows().intValue() == 1) {
                        if(browserListViewDelegate.isColumnRowEditable(NSTableColumn.tableColumnWithIdentifier(BrowserColumn.filename.name()), browserListView.selectedRow())) {
                            renameFileButtonClicked(sender);
                        }
                    }
                }
                else {
                    this.tableRowDoubleClicked(sender);
                }
            }

            @Override
            public void tableView_willDisplayCell_forTableColumn_row(final NSTableView view, final NSCell cell, final NSTableColumn tableColumn, final NSInteger row) {
                final Path file = browserListModel.get(workdir).get(row.intValue());
                if(cell.isKindOfClass(Foundation.getClass(NSTextFieldCell.class.getSimpleName()))) {
                    if(!BrowserController.this.isConnected() || !HIDDEN_FILTER.accept(file)) {
                        Rococoa.cast(cell, NSTextFieldCell.class).setTextColor(NSColor.disabledControlTextColor());
                    }
                    else {
                        Rococoa.cast(cell, NSTextFieldCell.class).setTextColor(NSColor.controlTextColor());
                    }
                }
            }

            @Override
            protected boolean isTypeSelectSupported() {
                return true;
            }
        }).id());

        browserListView.setTarget(browserListViewDelegate.id());
        browserListView.setDoubleAction(Foundation.selector("tableRowDoubleClicked:"));
    }

    @Action
    public void tableHeaderMenuItemClicked(final NSMenuItem sender) {
        final boolean enabled = !preferences.getBoolean(String.format("browser.column.%s", sender.representedObject()));
        preferences.setProperty(String.format("browser.column.%s", sender.representedObject()), enabled);
        updateBrowserTableColumns();
    }

    protected void _updateBrowserTableAttributes() {
        this.updateBrowserAttributes(browserListView, this.isConnected());
        this.updateBrowserAttributes(browserOutlineView, this.isConnected());
    }

    protected void updateBrowserAttributes(final NSTableView view, final boolean enabled) {
        if(enabled) {
            view.setUsesAlternatingRowBackgroundColors(preferences.getBoolean("browser.alternatingRows"));
            if(preferences.getBoolean("browser.horizontalLines") && preferences.getBoolean("browser.verticalLines")) {
                view.setGridStyleMask(new NSUInteger(NSTableView.NSTableViewSolidHorizontalGridLineMask.intValue() | NSTableView.NSTableViewSolidVerticalGridLineMask.intValue()));
            }
            else if(preferences.getBoolean("browser.verticalLines")) {
                view.setGridStyleMask(NSTableView.NSTableViewSolidVerticalGridLineMask);
            }
            else if(preferences.getBoolean("browser.horizontalLines")) {
                view.setGridStyleMask(NSTableView.NSTableViewSolidHorizontalGridLineMask);
            }
            else {
                view.setGridStyleMask(NSTableView.NSTableViewGridNone);
            }
        }
        else {
            view.setUsesAlternatingRowBackgroundColors(false);
            view.setGridStyleMask(NSTableView.NSTableViewGridNone);
        }
    }

    protected void _updateBookmarkTableRowHeight() {
        for(int row = 0; row < bookmarkTable.numberOfRows().intValue(); row++) {
            final HostController controller = bookmarkModel.getController(row);
            if(controller != null) {
                controller.update();
            }
        }
        bookmarkTable.noteHeightOfRowsWithIndexesChanged(
                NSIndexSet.indexSetWithIndexesInRange(NSRange.NSMakeRange(new NSUInteger(0), new NSUInteger(bookmarkTable.numberOfRows()))));
    }

    /**
     * Set current visible state for all columns in browser
     */
    private void _updateBrowserTableColumns() {
        this._updateBrowserColumns(browserListView, browserListViewDelegate);
        this._updateBrowserColumns(browserOutlineView, browserOutlineViewDelegate);
        // Only the visible table in this window has its final frame. Hidden tables are fit when selected
        switch(this.getSelectedTabView()) {
            case list:
                browserListView.sizeToFit();
                break;
            case outline:
                browserOutlineView.sizeToFit();
                break;
        }
    }

    private void _updateBrowserColumns(final NSTableView view, final AbstractBrowserTableDelegate delegate) {
        final NSEnumerator tableColumns = view.tableColumns().objectEnumerator();
        NSObject next;
        while((next = tableColumns.nextObject()) != null) {
            final NSTableColumn c = Rococoa.cast(next, NSTableColumn.class);
            c.setHidden(!preferences.getBoolean(String.format("browser.column.%s", c.identifier())));
        }
    }

    private void configureBrowserColumns() {
        this.configureBrowserColumns(browserListView, browserListViewDelegate, browserListColumnsFactory, "ListBrowserView");
        this.configureBrowserColumns(browserOutlineView, browserOutlineViewDelegate, browserOutlineColumnsFactory, "OutlineBrowserView");
    }

    /**
     * Add table columns to browser
     *
     * @param factory      Column cache of the table. Columns must not be shared between tables
     * @param autosaveName Key to persist column order and widths in user defaults
     */
    private void configureBrowserColumns(final NSTableView table, final AbstractBrowserTableDelegate delegate,
                                         final TableColumnFactory factory, final String autosaveName) {
        {
            NSTableColumn c = factory.create(BrowserColumn.size.name());
            c.headerCell().setStringValue(BrowserColumn.size.toString());
            c.setMinWidth(50f);
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.size.name())));
            c.setMaxWidth(150f);
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask | NSTableColumn.NSTableColumnUserResizingMask);
            c.setDataCell(textCellPrototype);
            c.setHidden(!preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.size.name())));
            table.addTableColumn(c);
        }
        {
            NSTableColumn c = factory.create(BrowserColumn.modified.name());
            c.headerCell().setStringValue(BrowserColumn.modified.toString());
            c.setMinWidth(100f);
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.modified.name())));
            c.setMaxWidth(500);
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask | NSTableColumn.NSTableColumnUserResizingMask);
            c.setDataCell(textCellPrototype);
            c.setHidden(!preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.modified.name())));
            table.addTableColumn(c);
        }
        {
            NSTableColumn c = factory.create(BrowserColumn.owner.name());
            c.headerCell().setStringValue(BrowserColumn.owner.toString());
            c.setMinWidth(50);
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.owner.name())));
            c.setMaxWidth(500);
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask | NSTableColumn.NSTableColumnUserResizingMask);
            c.setDataCell(textCellPrototype);
            c.setHidden(!preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.owner.name())));
            table.addTableColumn(c);
        }
        {
            NSTableColumn c = factory.create(BrowserColumn.group.name());
            c.headerCell().setStringValue(BrowserColumn.group.toString());
            c.setMinWidth(50);
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.group.name())));
            c.setMaxWidth(500);
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask | NSTableColumn.NSTableColumnUserResizingMask);
            c.setDataCell(textCellPrototype);
            c.setHidden(!preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.group.name())));
            table.addTableColumn(c);
        }
        {
            NSTableColumn c = factory.create(BrowserColumn.permission.name());
            c.headerCell().setStringValue(BrowserColumn.permission.toString());
            c.setMinWidth(100);
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.permission.name())));
            c.setMaxWidth(800);
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask | NSTableColumn.NSTableColumnUserResizingMask);
            c.setDataCell(textCellPrototype);
            c.setHidden(!preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.permission.name())));
            table.addTableColumn(c);
        }
        {
            NSTableColumn c = factory.create(BrowserColumn.kind.name());
            c.headerCell().setStringValue(BrowserColumn.kind.toString());
            c.setMinWidth(50);
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.kind.name())));
            c.setMaxWidth(500);
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask | NSTableColumn.NSTableColumnUserResizingMask);
            c.setDataCell(textCellPrototype);
            c.setHidden(!preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.kind.name())));
            table.addTableColumn(c);
        }
        {
            NSTableColumn c = factory.create(BrowserColumn.extension.name());
            c.headerCell().setStringValue(BrowserColumn.extension.toString());
            c.setMinWidth(50);
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.extension.name())));
            c.setMaxWidth(500);
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask | NSTableColumn.NSTableColumnUserResizingMask);
            c.setDataCell(textCellPrototype);
            c.setHidden(!preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.extension.name())));
            table.addTableColumn(c);
        }
        {
            NSTableColumn c = factory.create(BrowserColumn.region.name());
            c.headerCell().setStringValue(BrowserColumn.region.toString());
            c.setMinWidth(50);
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.region.name())));
            c.setMaxWidth(500);
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask | NSTableColumn.NSTableColumnUserResizingMask);
            c.setDataCell(textCellPrototype);
            c.setHidden(!preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.region.name())));
            table.addTableColumn(c);
        }
        {
            NSTableColumn c = factory.create(BrowserColumn.version.name());
            c.headerCell().setStringValue(BrowserColumn.version.toString());
            c.setMinWidth(50);
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.version.name())));
            c.setMaxWidth(500);
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask | NSTableColumn.NSTableColumnUserResizingMask);
            c.setDataCell(textCellPrototype);
            c.setHidden(!preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.version.name())));
            table.addTableColumn(c);
        }
        {
            NSTableColumn c = factory.create(BrowserColumn.checksum.name());
            c.headerCell().setStringValue(BrowserColumn.checksum.toString());
            c.setMinWidth(50);
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.checksum.name())));
            c.setMaxWidth(500);
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask | NSTableColumn.NSTableColumnUserResizingMask);
            c.setDataCell(textCellPrototype);
            c.setHidden(!preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.checksum.name())));
            table.addTableColumn(c);
        }
        {
            NSTableColumn c = factory.create(BrowserColumn.storageclass.name());
            c.headerCell().setStringValue(BrowserColumn.storageclass.toString());
            c.setMinWidth(50);
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.storageclass.name())));
            c.setMaxWidth(500);
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask | NSTableColumn.NSTableColumnUserResizingMask);
            c.setDataCell(textCellPrototype);
            c.setHidden(!preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.storageclass.name())));
            table.addTableColumn(c);
        }
        {
            NSTableColumn c = factory.create(BrowserColumn.tags.name());
            c.headerCell().setStringValue(BrowserColumn.tags.toString());
            c.setMinWidth(50);
            c.setWidth(preferences.getFloat(String.format("browser.column.%s.width",
                    BrowserColumn.tags.name())));
            c.setMaxWidth(500);
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask | NSTableColumn.NSTableColumnUserResizingMask);
            c.setDataCell(textCellPrototype);
            c.setHidden(!preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.tags.name())));
            table.addTableColumn(c);
        }
        // Restore column order and widths saved by AppKit now that all columns are added
        table.setAutosaveTableColumns(true);
        table.setAutosaveName(autosaveName);
        // Column visibility is determined by preferences shared across all browser windows
        this._updateBrowserColumns(table, delegate);
        NSTableColumn selected = table.tableColumnWithIdentifier(preferences.getProperty("browser.sort.column"));
        if(null == selected) {
            selected = table.tableColumnWithIdentifier(BrowserColumn.filename.name());
        }
        delegate.setSelectedColumn(selected);
        table.setIndicatorImage_inTableColumn(this.getSelectedBrowserDelegate().isSortedAscending() ?
                        IconCacheFactory.<NSImage>get().iconNamed("NSAscendingSortIndicator") :
                        IconCacheFactory.<NSImage>get().iconNamed("NSDescendingSortIndicator"),
                selected
        );
        final NSMenu headerMenu = NSMenu.menu();
        for(BrowserColumn column : BrowserColumn.values()) {
            if(BrowserColumn.icon.equals(column)) {
                continue;
            }
            final NSMenuItem item = NSMenuItem.itemWithTitle(column.toString(), Foundation.selector("tableHeaderMenuItemClicked:"), StringUtils.EMPTY);
            item.setRepresentedObject(column.name());
            item.setTarget(this.id());
            headerMenu.addItem(item);
        }
        table.headerView().setMenu(headerMenu);
        this.reload();
    }

    private void configureTagsMenu() {
        final NSMenu menu = browserListView.menu();
        if(null == menu || null != tagsMenu) {
            return;
        }
        tagsMenu = NSMenu.menu();
        tagsMenu.setTitle(LocaleFactory.localizedString("Tags"));
        tagsMenu.setAutoenablesItems(false);
        tagsMenuDelegate = new TagsMenuDelegate() {
            @Override
            protected List<Path> getSelected() {
                return BrowserController.this.getSelectedPaths();
            }

            @Override
            protected Tags getTags() {
                return pool.getFeature(Tags.class);
            }

            @Override
            protected void setTag(final List<Path> files, final String tag, final boolean add) {
                BrowserController.this.setTag(files, tag, add);
            }

            @Override
            protected void createTag() {
                BrowserController.this.createTag();
            }

            @Override
            protected void editTag(final String name) {
                BrowserController.this.editTag(name);
            }
        };
        tagsMenu.setDelegate(tagsMenuDelegate.id());
        final NSMenuItem item = NSMenuItem.itemWithTitle(LocaleFactory.localizedString("Tags"), null, StringUtils.EMPTY);
        item.setSubmenu(tagsMenu);
        final NSInteger index = menu.indexOfItemWithSubmenu(urlMenu);
        if(index.intValue() >= 0) {
            menu.insertItem_atIndex(item, index);
        }
        else {
            menu.addItem(item);
        }
    }

    private void setTag(final List<Path> files, final String tag, final boolean add) {
        this.background(new AbstractBackgroundAction<Void>() {
            @Override
            public Void run() {
                final Tags feature = pool.getFeature(Tags.class);
                if(null == feature) {
                    return null;
                }
                for(Path file : files) {
                    if(!Tags.isSupported(file)) {
                        continue;
                    }
                    try {
                        synchronized(TAGS_LOCK) {
                            final Set<String> tags = new HashSet<>(feature.get(file));
                            tags.removeIf(t -> t.equalsIgnoreCase(tag));
                            if(add) {
                                tags.add(tag);
                            }
                            feature.set(file, tags);
                        }
                    }
                    catch(BackgroundException e) {
                        log.warn("Failure to update tags for {}", file, e);
                    }
                }
                return null;
            }

            @Override
            public void cleanup() {
                final Set<Path> folders = new HashSet<>();
                for(Path file : files) {
                    final Path parent = file.getParent();
                    if(null != parent) {
                        folders.add(parent);
                    }
                }
                BrowserController.this.reload(folders, files, false);
            }
        });
    }

    private void createTag() {
        final List<Path> selected = this.getSelectedPaths();
        this.alert(new TagController(TagCatalog.defaultCatalog(), TagController.Mode.create, null, new TagController.Callback() {
            @Override
            public void save(final String name, final Tag.Color color) {
                if(StringUtils.isBlank(name)) {
                    return;
                }
                final Tag tag;
                try {
                    tag = TagCatalog.defaultCatalog().add(new Tag(name, color));
                }
                catch(LocalAccessDeniedException e) {
                    log.warn("Failure to add tag {} to catalog", name, e);
                    return;
                }
                if(!selected.isEmpty()) {
                    BrowserController.this.setTag(selected, tag.getName(), true);
                }
            }
        }));
    }

    private void editTag(final String name) {
        final Tag tag = TagCatalog.defaultCatalog().find(name);
        if(null == tag) {
            return;
        }
        this.alert(new TagController(TagCatalog.defaultCatalog(), TagController.Mode.edit, tag, new TagController.Callback() {
            @Override
            public void save(final String newName, final Tag.Color color) {
                if(StringUtils.isBlank(newName)) {
                    return;
                }
                final TagCatalog catalog = TagCatalog.defaultCatalog();
                try {
                    if(!tag.getName().equals(newName)) {
                        catalog.rename(tag.getName(), newName);
                    }
                    catalog.setColor(newName, color);
                }
                catch(LocalAccessDeniedException e) {
                    log.warn("Failure to edit tag {}", name, e);
                    return;
                }
                catch(IllegalArgumentException e) {
                    log.warn("Failure to rename tag {} to {}", name, newName, e);
                    return;
                }
                BrowserController.this.refreshTags();
            }

            @Override
            public void delete() {
                BrowserController.this.confirmDeleteTag(tag);
            }
        }));
    }

    private void confirmDeleteTag(final Tag tag) {
        final NSAlert alert = NSAlert.alert();
        alert.setAlertStyle(NSAlert.NSWarningAlertStyle);
        alert.setMessageText(LocaleFactory.localizedString("Delete Tag"));
        alert.setInformativeText(MessageFormat.format(LocaleFactory.localizedString(
                "Do you want to delete the tag {0} from all bookmarks and files?", "File"), tag.getName()));
        alert.addButtonWithTitle(LocaleFactory.localizedString("Delete", "Transfer"));
        alert.addButtonWithTitle(LocaleFactory.localizedString("Cancel", "File"));
        this.alert(alert, returncode -> {
            if(returncode == SheetCallback.DEFAULT_OPTION) {
                try {
                    TagCatalog.defaultCatalog().remove(tag.getName());
                }
                catch(LocalAccessDeniedException e) {
                    log.warn("Failure to delete tag {}", tag, e);
                    return;
                }
                BrowserController.this.refreshTags();
            }
        });
    }

    private void refreshTags() {
        for(BrowserController browser : MainController.getBrowsers()) {
            browser.reloadTags();
        }
    }

    /**
     * Reload tag values in browser after catalog changes.
     */
    public void reloadTags() {
        if(!this.isMounted()) {
            return;
        }
        final Set<Path> folders = new HashSet<>();
        folders.add(workdir);
        if(null != browserOutlineView) {
            final int rows = browserOutlineView.numberOfRows().intValue();
            for(int i = 0; i < rows; i++) {
                final Path file = cache.lookup(new NSObjectPathReference(browserOutlineView.itemAtRow(new NSInteger(i))));
                if(null == file) {
                    continue;
                }
                if(file.isDirectory()) {
                    folders.add(file);
                }
                final Path parent = file.getParent();
                if(null != parent) {
                    folders.add(parent);
                }
            }
        }
        this.reload(folders, this.getSelectedPaths(), false);
    }

    public NSTableView getBookmarkTable() {
        return bookmarkTable;
    }

    // ----------------------------------------------------------
    // Manage Bookmarks
    // ----------------------------------------------------------

    @Action
    public void setBookmarkTable(final NSTableView view) {
        bookmarkTable = view;
        bookmarkTable.setSelectionHighlightStyle(NSTableView.NSTableViewSelectionHighlightStyleSourceList);
        bookmarkTable.setUsesAutomaticRowHeights(false);
        bookmarkTable.setDataSource((this.bookmarkModel = new BookmarkTableDataSource(this)).id());
        {
            NSTableColumn c = bookmarkTableColumnFactory.create(BookmarkColumn.bookmark.name());
            c.headerCell().setStringValue(LocaleFactory.localizedString("Bookmarks", "Browser"));
            c.setMinWidth(150);
            c.setResizingMask(NSTableColumn.NSTableColumnAutoresizingMask);
            bookmarkTable.addTableColumn(c);
        }
        bookmarkTable.setDelegate((bookmarkTableDelegate = new AbstractTableDelegate<Host, BookmarkColumn>(
                bookmarkTable.tableColumnWithIdentifier(BookmarkColumn.bookmark.name())
        ) {
            private static final double kSwipeGestureLeft = 1.000000;
            private static final double kSwipeGestureRight = -1.000000;
            private static final double kSwipeGestureUp = 1.000000;
            private static final double kSwipeGestureDown = -1.000000;

            @Override
            public String tooltip(Host bookmark, final BookmarkColumn column) {
                return new HostUrlProvider().get(bookmark);
            }

            @Override
            public void tableRowDoubleClicked(final ID sender) {
                BrowserController.this.connectBookmarkButtonClicked(sender);
            }

            @Override
            public void enterKeyPressed(final ID sender) {
                this.tableRowDoubleClicked(sender);
            }

            @Override
            public void deleteKeyPressed(final ID sender) {
                if(bookmarkModel.getSource().allowsDelete()) {
                    BrowserController.this.deleteBookmarkButtonClicked(sender);
                }
            }

            @Override
            public void tableColumnClicked(final NSTableView view, final NSTableColumn tableColumn) {

            }

            @Override
            public void selectionDidChange(final NSNotification notification) {
                addBookmarkButton.setEnabled(bookmarkModel.getSource().allowsAdd());
                final int selected = bookmarkTable.numberOfSelectedRows().intValue();
                editBookmarkButton.setEnabled(bookmarkModel.getSource().allowsEdit() && selected == 1);
                deleteBookmarkButton.setEnabled(bookmarkModel.getSource().allowsDelete() && selected > 0);
            }

            @Delegate
            public CGFloat tableView_heightOfRow(final NSTableView view, final NSInteger row) {
                final int size = preferences.getInteger("bookmark.icon.size");
                if(BookmarkCell.SMALL_BOOKMARK_SIZE == size) {
                    return new CGFloat(26);
                }
                else if(BookmarkCell.MEDIUM_BOOKMARK_SIZE == size) {
                    return new CGFloat(50);
                }
                return new CGFloat(80);
            }

            @Override
            public boolean isTypeSelectSupported() {
                return true;
            }

            @Delegate
            public String tableView_typeSelectStringForTableColumn_row(final NSTableView view, final NSTableColumn tableColumn, final NSInteger row) {
                return BookmarkNameProvider.toString(bookmarkModel.getSource().get(row.intValue()));
            }

            @Override
            public boolean tableView_shouldSelectRow(final NSTableView view, final NSInteger row) {
                return !this.tableView_isGroupRow(view, row);
            }

            @Delegate
            public boolean tableView_isGroupRow(final NSTableView view, final NSInteger row) {
                return false;
            }

            /**
             * Available in Mac OS X v10.6 and later.
             *
             * @param event Swipe event
             */
            @Action
            public void swipeWithEvent(final NSEvent event) {
                if(event.deltaY().doubleValue() == kSwipeGestureUp) {
                    NSInteger row = bookmarkTable.selectedRow();
                    NSInteger next;
                    if(-1 == row.intValue()) {
                        // No current selection
                        next = new NSInteger(0);
                    }
                    else {
                        next = new NSInteger(row.longValue() - 1);
                    }
                    bookmarkTable.selectRowIndexes(
                            NSIndexSet.indexSetWithIndex(next), false);
                }
                else if(event.deltaY().doubleValue() == kSwipeGestureDown) {
                    NSInteger row = bookmarkTable.selectedRow();
                    NSInteger next;
                    if(-1 == row.intValue()) {
                        // No current selection
                        next = new NSInteger(0);
                    }
                    else {
                        next = new NSInteger(row.longValue() + 1);
                    }
                    bookmarkTable.selectRowIndexes(
                            NSIndexSet.indexSetWithIndex(next), false);
                }
            }

            @Delegate
            public NSView tableView_viewForTableColumn_row(final NSTableView view, final NSTableColumn column, final NSInteger row) {
                final HostController controller = bookmarkModel.getController(row.intValue());
                return controller.view();
            }

            @Override
            public void tableView_willDisplayCell_forTableColumn_row(final NSTableView view, final NSCell cell, final NSTableColumn c, final NSInteger row) {
                cell.setAccessibilityLabel(LocaleFactory.localizedString("Connect to server"));
                if(c.identifier().equals(BookmarkColumn.bookmark.name())) {
                    cell.setAccessibilityTitle(BookmarkNameProvider.toString(bookmarkModel.getSource().get(row.intValue())));
                }
            }
        }).id());
        // receive drag events from types
        bookmarkTable.registerForDraggedTypes(NSArray.arrayWithObjects(
                NSPasteboard.NSPasteboardTypeURL,
                NSPasteboard.NSPasteboardTypeString,
                // Accept bookmark files dragged from the Finder
                NSPasteboard.NSPasteboardTypeFileURL,
                // Accept file promises made myself
                NSPasteboard.kPasteboardTypeFilePromiseContent
        ));
        // Move or copy within the bookmark table. Updated for collection when drag begins
        bookmarkTable.setDraggingSourceOperationMask_forLocal(BookmarkTableDataSource.DRAG_OPERATION_MASK_LOCAL, true);
        // Copy bookmark file to a thirdparty application or drag to trash to delete. Updated for collection when drag begins
        bookmarkTable.setDraggingSourceOperationMask_forLocal(BookmarkTableDataSource.DRAG_OPERATION_MASK_EXTERNAL, false);

        bookmarkTable.setTarget(bookmarkTableDelegate.id());
        bookmarkTable.setDoubleAction(Foundation.selector("tableRowDoubleClicked:"));

        // setting appearance attributes()
        bookmarkTable.setUsesAlternatingRowBackgroundColors(preferences.getBoolean("browser.alternatingRows"));
        bookmarkTable.setGridStyleMask(NSTableView.NSTableViewGridNone);

        // selection properties
        bookmarkTable.setAllowsMultipleSelection(true);
        bookmarkTable.setAllowsEmptySelection(true);
        bookmarkTable.setAllowsColumnResizing(false);
        bookmarkTable.setAllowsColumnSelection(false);
        bookmarkTable.setAllowsColumnReordering(false);
        bookmarkTable.sizeToFit();
    }

    public BookmarkTableDataSource getBookmarkModel() {
        return bookmarkModel;
    }

    @Action
    public void quickConnectSelectionChanged(final NSComboBox sender) {
        final String input = StringUtils.trim(sender.stringValue());
        if(StringUtils.isBlank(input)) {
            return;
        }
        // First look for equivalent bookmarks
        for(Host h : bookmarks) {
            if(BookmarkNameProvider.toString(h).equals(input)) {
                this.mount(h);
                return;
            }
        }
        // Try to parse the input as a URL and extract protocol, hostname, username and password if any.
        try {
            this.mount(HostParser.parse(input));
        }
        catch(HostParserException e) {
            log.warn(e);
        }
    }

    public NSSearchField getSearchField() {
        return searchField;
    }

    @Action
    public void setSearchField(NSSearchField searchField) {
        this.searchField = searchField;
        if(this.searchField.respondsToSelector(Foundation.selector("setSendsWholeSearchString:"))) {
            // calls its search action method when the user clicks the search button (or presses Return)
            this.searchField.setSendsWholeSearchString(false);
        }
        if(this.searchField.respondsToSelector(Foundation.selector("setSendsSearchStringImmediately:"))) {
            this.searchField.setSendsSearchStringImmediately(false);
        }
        this.searchField.setTarget(this.id());
        this.searchField.setAction(Foundation.selector("searchFieldTextDidChange:"));
        // Make sure action is not sent twice.
        this.searchField.cell().setSendsActionOnEndEditing(false);
        this.notificationCenter.addObserver(this.id(),
                Foundation.selector("searchFieldTextDidEndEditing:"),
                NSControl.NSControlTextDidEndEditingNotification,
                this.searchField.id());
    }

    @Action
    public void searchButtonClicked(final ID sender) {
        window.makeFirstResponder(searchField);
    }

    @Action
    public void searchFieldTextDidChange(final NSNotification notification) {
        final String input = searchField.stringValue();
        switch(this.getSelectedTabView()) {
            case bookmarks:
                this.setBookmarkFilter(input);
                break;
            case list:
            case outline:
                // Setup search filter
                this.setFilter(SearchFilterFactory.create(input, showHiddenFiles));
                // Reload with current cache
                this.reload();
                break;
        }
    }

    @Action
    public void searchFieldTextDidEndEditing(NSNotification notification) {
        switch(this.getSelectedTabView()) {
            case list:
            case outline:
                // Setup search filter
                final String input = searchField.stringValue();
                if(StringUtils.isBlank(input)) {
                    this.setFilter(null);
                    // Reload with current cache
                    this.reload();
                }
                else {
                    // Setup search filter
                    final NSObject action = notification.userInfo().objectForKey("NSTextMovement");
                    if(null == action) {
                        return;
                    }
                    switch(Integer.parseInt(action.toString())) {
                        case NSText.NSReturnTextMovement:
                            // Prompt for recursive search when pressing return key
                            final NSAlert alert = NSAlert.alert(
                                    MessageFormat.format(LocaleFactory.localizedString("Search for {0}"), input),
                                    MessageFormat.format(LocaleFactory.localizedString("Do you want to search in {0} recursively?"), workdir.getName()),
                                    LocaleFactory.localizedString("Search"),
                                    LocaleFactory.localizedString("Cancel"),
                                    null
                            );
                            this.alert(alert, new SheetCallback() {
                                @Override
                                public void callback(int returncode) {
                                    if(returncode == DEFAULT_OPTION) {
                                        // Delay render until path is cached in the background
                                        background(new WorkerBackgroundAction<>(BrowserController.this, pool,
                                                new SearchWorker(workdir, filenameFilter, cache, listener) {
                                                    @Override
                                                    public void cleanup(final AttributedList<Path> list) {
                                                        super.cleanup(list);
                                                        // Set filter with search result
                                                        setFilter(new RecursiveSearchFilter(list));
                                                        reload();
                                                    }
                                                })
                                        );
                                    }
                                }
                            });
                            break;
                    }
                }
        }
    }

    private void setBookmarkFilter(final String searchString) {
        if(StringUtils.isBlank(searchString)) {
            searchField.setStringValue(StringUtils.EMPTY);
            bookmarkModel.setFilter(null);
        }
        else {
            bookmarkModel.setFilter(new BookmarkSearchFilter(searchString));
        }
        this.reloadBookmarks();
    }

    @Action
    public void connectBookmarkButtonClicked(final ID sender) {
        if(bookmarkTable.numberOfSelectedRows().intValue() == 1) {
            final Host selected = bookmarkModel.getSource().get(bookmarkTable.selectedRow().intValue());
            this.mount(selected);
        }
    }

    // ----------------------------------------------------------
    // Browser navigation
    // ----------------------------------------------------------

    @Action
    public void setEditBookmarkButton(NSButton editBookmarkButton) {
        this.editBookmarkButton = editBookmarkButton;
        this.editBookmarkButton.setEnabled(false);
        this.editBookmarkButton.setTarget(this.id());
        this.editBookmarkButton.setAction(Foundation.selector("editBookmarkButtonClicked:"));
        this.editBookmarkButton.image().setTemplate(true);
    }

    @Action
    public void editBookmarkButtonClicked(final ID sender) {
        bookmarkTable.scrollRowToVisible(bookmarkTable.selectedRow());
        final BookmarkContainerController c = BookmarkControllerFactory.create(bookmarks,
                bookmarkModel.getSource().get(bookmarkTable.selectedRow().intValue())
        );
        this.alert(c, returncode -> {
            final Host bookmark = c.getBookmark();
            if(returncode == SheetCallback.DEFAULT_OPTION) {
                mount(bookmark);
            }
        }, preferences.getBoolean("bookmark.window.popover") ? new PopoverAlertRunner(bookmarkTable, bookmarkTable.rectOfRow(bookmarkTable.selectedRow()), c) : new FloatingWindowAlertRunner(c));
    }

    @Action
    public void duplicateBookmarkButtonClicked(final ID sender) {
        final Host selected = bookmarkModel.getSource().get(bookmarkTable.selectedRow().intValue());
        this.selectBookmarks(BookmarkSwitchSegement.bookmarks);
        final Host duplicate = new HostDictionary<>().deserialize(selected.serialize(SerializerFactory.get()));
        // Make sure a new UUID is asssigned for duplicate
        duplicate.setUuid(null);
        this.addBookmark(duplicate);
    }

    @Action
    public void setAddBookmarkButton(NSButton addBookmarkButton) {
        this.addBookmarkButton = addBookmarkButton;
        this.addBookmarkButton.setTarget(this.id());
        this.addBookmarkButton.setAction(Foundation.selector("addBookmarkButtonClicked:"));
        this.addBookmarkButton.image().setTemplate(true);
    }

    @Action
    public void addBookmarkButtonClicked(final ID sender) {
        final Host bookmark;
        if(this.isMounted()) {
            Path selected = this.getSelectedPath();
            if(null == selected || !selected.isDirectory()) {
                selected = workdir;
            }
            bookmark = new HostDictionary<>().deserialize(pool.getHost().serialize(SerializerFactory.get()));
            // Make sure a new UUID is asssigned for duplicate
            bookmark.setUuid(null);
            bookmark.setDefaultPath(selected.getAbsolute());
        }
        else {
            bookmark = new Host(ProtocolFactory.get().forNameOrDefault(preferences.getProperty("connection.protocol.default")));
        }
        this.selectBookmarks(BookmarkSwitchSegement.bookmarks);
        this.addBookmark(bookmark);
        final BookmarkContainerController c = BookmarkControllerFactory.create(bookmarks, bookmark);
        this.alert(c, returncode -> {
            if(returncode == SheetCallback.DEFAULT_OPTION) {
                mount(bookmark);
            }
        }, preferences.getBoolean("bookmark.window.popover") ? new PopoverAlertRunner(bookmarkTable, bookmarkTable.rectOfRow(bookmarkTable.selectedRow()), c) : new FloatingWindowAlertRunner(c));
    }

    public void addBookmark(final Host bookmark) {
        bookmarkModel.setFilter(null);
        bookmarkModel.getSource().add(bookmark);
        final int row = bookmarkModel.getSource().lastIndexOf(bookmark);
        final NSInteger index = new NSInteger(row);
        bookmarkTable.selectRowIndexes(NSIndexSet.indexSetWithIndex(index), false);
        bookmarkTable.scrollRowToVisible(index);
    }

    @Action
    public void setDeleteBookmarkButton(NSButton deleteBookmarkButton) {
        this.deleteBookmarkButton = deleteBookmarkButton;
        this.deleteBookmarkButton.setEnabled(false);
        this.deleteBookmarkButton.setTarget(this.id());
        this.deleteBookmarkButton.setAction(Foundation.selector("deleteBookmarkButtonClicked:"));
        this.deleteBookmarkButton.image().setTemplate(true);
    }

    @Action
    public void deleteBookmarkButtonClicked(final ID sender) {
        NSIndexSet iterator = bookmarkTable.selectedRowIndexes();
        final List<Host> selected = new ArrayList<>();
        for(NSUInteger index = iterator.firstIndex(); !index.equals(NSIndexSet.NSNotFound); index = iterator.indexGreaterThanIndex(index)) {
            selected.add(bookmarkModel.getSource().get(index.intValue()));
        }
        StringBuilder alertText = new StringBuilder(
                LocaleFactory.localizedString("Do you want to delete the selected bookmark?"));
        int i = 0;
        Iterator<Host> iter = selected.iterator();
        while(i < 10 && iter.hasNext()) {
            alertText.append('\n').append('\u2022').append(' ').append(
                    BookmarkNameProvider.toString(iter.next())
            );
            i++;
        }
        if(iter.hasNext()) {
            alertText.append('\n').append('\u2022').append(' ').append('…');
        }
        final NSAlert alert = NSAlert.alert(LocaleFactory.localizedString("Delete Bookmark"),
                alertText.toString(),
                LocaleFactory.localizedString("Delete"),
                LocaleFactory.localizedString("Cancel"),
                null);
        this.alert(alert, new SheetCallback() {
            @Override
            public void callback(int returncode) {
                if(returncode == DEFAULT_OPTION) {
                    bookmarkTable.deselectAll(null);
                    bookmarkModel.getSource().removeAll(selected);
                }
            }
        });
    }

    public Navigation getNavigation() {
        return navigation;
    }

    private void setNavigation() {
        listNavigationController.setNavigation(workdir);
        outlineNavigationController.setNavigation(workdir);
    }

    @Action
    public void navigationButtonClicked(NSSegmentedControl sender) {
        switch(NavigationSegment.byPosition(sender.selectedSegment())) {
            case back:
                this.backButtonClicked(sender.id());
                break;
            case forward:
                this.forwardButtonClicked(sender.id());
                break;
        }
    }

    @Action
    public void backButtonClicked(final ID sender) {
        final Path selected = navigation.back();
        if(selected != null) {
            final Path previous = workdir;
            if(previous.getParent().equals(selected)) {
                this.setWorkdir(selected, previous);
            }
            else {
                this.setWorkdir(selected);
            }
        }
    }

    @Action
    public void forwardButtonClicked(final ID sender) {
        final Path selected = navigation.forward();
        if(selected != null) {
            this.setWorkdir(selected);
        }
    }

    @Action
    public void upButtonClicked(final ID sender) {
        final Path previous = workdir;
        this.setWorkdir(previous.getParent(), previous);
    }


    @Action
    public void pathPopupSelectionChanged(final NSPopUpButton sender) {
        final String selected = sender.selectedItem().representedObject();
        if(selected != null) {
            final Path workdir = this.workdir();
            Path p = workdir;
            while(!p.getAbsolute().equals(selected)) {
                p = p.getParent();
            }
            this.setWorkdir(p);
            if(workdir.getParent().equals(p)) {
                this.setWorkdir(p, workdir);
            }
            else {
                this.setWorkdir(p);
            }
        }
    }

    @Action
    public void encodingMenuClicked(final NSMenuItem sender) {
        final String encoding = sender.representedObject();
        if(null == encoding) {
            return;
        }
        if(this.isMounted()) {
            if(pool.getHost().getEncoding().equals(encoding)) {
                return;
            }
            pool.getHost().setEncoding(encoding);
            this.mount(pool.getHost());
        }
    }

    @Outlet
    public void setBookmarkProgressIndicator(final NSProgressIndicator indicator) {
        this.bookmarkProgressIndicator = indicator;
    }

    @Outlet
    public void setBrowserListProgressIndicator(final NSProgressIndicator indicator) {
        this.browserListProgressIndicator = indicator;
    }

    @Outlet
    public void setBrowserOutlineProgressIndicator(final NSProgressIndicator indicator) {
        this.browserOutlineProgressIndicator = indicator;
    }

    public void setStatus() {
        final BackgroundAction<?> current = registry.getCurrent();
        this.message(null != current ? current.getActivity() : null);
    }

    @Override
    public void stop(final BackgroundAction<?> action) {
        this.invoke(new DefaultMainAction() {
            @Override
            public void run() {
                listStatusController.stop(action);
                outlineStatusController.stop(action);
                browserListProgressIndicator.stopAnimation(null);
                browserOutlineProgressIndicator.stopAnimation(null);
                final HostController host = bookmarkModel.getController(pool.getHost());
                if(host != null) {
                    host.stop(action);
                }
            }
        });
        super.stop(action);
    }

    @Override
    public void start(final BackgroundAction<?> action) {
        this.invoke(new DefaultMainAction() {
            @Override
            public void run() {
                listStatusController.start(action);
                outlineStatusController.start(action);
                if(!isMounted()) {
                    browserListProgressIndicator.startAnimation(null);
                    browserOutlineProgressIndicator.startAnimation(null);
                }
                final HostController host = bookmarkModel.getController(pool.getHost());
                if(host != null) {
                    host.start(action);
                }
            }
        });
        super.start(action);
    }

    /**
     * @param label Status message
     */
    @Override
    public void message(final String label) {
        this.invoke(new DefaultMainAction() {
            @Override
            public void run() {
                listStatusController.message(label);
                outlineStatusController.message(label);
            }
        });
    }

    @Override
    public void log(final Type type, final String message) {
        transcript.log(type, message);
    }

    @Action
    public void quicklookButtonClicked(final ID sender) {
        if(quicklook.isOpen()) {
            quicklook.close();
        }
        else {
            this.updateQuickLookSelection(this.getSelectedPaths());
        }
    }

    /**
     * Marks all expanded directories as invalid and tells the browser table to reload its data
     *
     * @param sender Toolbar button
     */
    @Action
    public void reloadButtonClicked(final ID sender) {
        if(this.isMounted()) {
            // Find folders to reload
            final Set<Path> folders = new HashSet<>();
            switch(BrowserSwitchSegement.byPosition(preferences.getInteger("browser.view"))) {
                case outline: {
                    for(int i = 0; i < browserOutlineView.numberOfRows().intValue(); i++) {
                        final NSObject item = browserOutlineView.itemAtRow(new NSInteger(i));
                        final Path file = cache.lookup(new NSObjectPathReference(item));
                        if(null == file) {
                            continue;
                        }
                        if(file.isDirectory()) {
                            // Invalidate cache regardless if rendered. Fix CD-2340
                            cache.invalidate(file);
                            if(browserOutlineView.isItemExpanded(item)) {
                                folders.add(file);
                            }
                        }
                    }
                    break;
                }
            }
            folders.add(workdir);
            this.reload(folders, this.getSelectedPaths(), true);
        }
    }

    /**
     * Open a new browser with the current selected folder as the working directory
     *
     * @param sender Toolbar button
     */
    @Action
    public void newBrowserButtonClicked(final ID sender) {
        Path selected = this.getSelectedPath();
        if(null == selected || !selected.isDirectory()) {
            selected = workdir;
        }
        final BrowserController c = MainController.newDocument(true);
        final Host duplicate = new HostDictionary<>().deserialize(pool.getHost().serialize(SerializerFactory.get()));
        // Make sure a new UUID is assigned for duplicate
        duplicate.setUuid(null);
        duplicate.setDefaultPath(selected.getAbsolute());
        c.mount(duplicate);
    }

    /**
     * @param selected File
     * @return True if the selected path is editable (not a directory and no known binary file)
     */
    public boolean isEditable(final Path selected) {
        if(this.isMounted()) {
            if(pool.getHost().getCredentials().isAnonymousLogin()) {
                return false;
            }
            return selected.isFile();
        }
        return false;
    }

    @Action
    public void gotoButtonClicked(final ID sender) {
        final AlertController sheet = new GotoController(this, cache);
        this.alert(sheet);
    }

    @Action
    public void createFileButtonClicked(final ID sender) {
        final AlertController sheet = new CreateFileController(this.getWorkdirFromSelection(), this.getSelectedPath(), cache, new CreateFileController.Callback() {
            @Override
            public void callback(final boolean edit, final Path file) {
                background(new WorkerBackgroundAction<>(BrowserController.this, pool,
                        new TouchWorker(file) {
                            @Override
                            public void cleanup(final Path folder) {
                                if(!HIDDEN_FILTER.accept(folder)) {
                                    setShowHiddenFiles(true);
                                }
                                reload(Collections.singletonList(file), Collections.singletonList(file));
                                if(edit) {
                                    file.attributes().setSize(0L);
                                    edit(file);
                                }
                            }
                        }));
            }

        });
        this.alert(sheet);
    }

    @Action
    public void createSymlinkButtonClicked(final ID sender) {
        final AlertController sheet = new CreateSymlinkController(this.getWorkdirFromSelection(), this.getSelectedPath(), cache, new CreateSymlinkController.Callback() {
            public void callback(final Path selected, final Path link) {
                background(new WorkerBackgroundAction<>(BrowserController.this, pool, new CreateSymlinkWorker(link, selected.getName()) {
                    @Override
                    public void cleanup(final Path symlink) {
                        if(!HIDDEN_FILTER.accept(symlink)) {
                            setShowHiddenFiles(true);
                        }
                        reload(Collections.singletonList(symlink), Collections.singletonList(symlink));
                    }
                }));
            }
        });
        this.alert(sheet);
    }

    @Action
    public void duplicateFileButtonClicked(final ID sender) {
        final AlertController sheet = new DuplicateFileController(this.getWorkdirFromSelection(), this.getSelectedPath(), cache, new DuplicateFileController.Callback() {
            @Override
            public void callback(final Map<Path, Path> selected) {
                new OverwriteController(BrowserController.this).overwrite(new ArrayList<>(selected.values()), new DefaultMainAction() {
                    @Override
                    public void run() {
                        background(new WorkerBackgroundAction<>(BrowserController.this, pool,
                                new CopyWorker(selected, pool.getHost().getProtocol().getStatefulness() == Protocol.Statefulness.stateful ? SessionPoolFactory.create(BrowserController.this, pool.getHost()) : pool, cache,
                                        BrowserController.this, LoginCallbackFactory.get(BrowserController.this)) {
                                            @Override
                                            public void cleanup(final Map<Path, Path> result) {
                                                final List<Path> changed = new ArrayList<>();
                                                changed.addAll(result.keySet());
                                                changed.addAll(result.values());
                                                reload(changed, new ArrayList<>(selected.values()));
                                            }
                                        }
                                )
                        );
                    }
                });
            }
        });
        this.alert(sheet);
    }

    @Action
    public void createFolderButtonClicked(final ID sender) {
        final Location feature = pool.getFeature(Location.class);
        final Path selected = this.getSelectedPath();
        final Path workdir = this.getWorkdirFromSelection();
        final AlertController sheet = new FolderController(workdir, selected, cache,
                feature != null ? feature.getLocations(workdir) : Collections.emptySet(), feature != null ? feature.getDefault(workdir) : Location.unknown, new FolderController.Callback() {

            @Override
            public void callback(final Path folder, final String region) {
                background(new WorkerBackgroundAction<>(BrowserController.this, pool,
                        new CreateDirectoryWorker(folder, region) {
                            @Override
                            public void cleanup(final Path folder) {
                                if(!HIDDEN_FILTER.accept(folder)) {
                                    setShowHiddenFiles(true);
                                }
                                reload(Collections.singletonList(folder), Collections.singletonList(folder));
                            }
                        }));
            }
        });
        this.alert(sheet);
    }

    @Action
    public void createEncryptedVaultButtonClicked(final ID sender) {
        final Location feature = pool.getFeature(Location.class);
        final Path selected = this.getSelectedPath();
        final Path workdir = this.getWorkdirFromSelection();
        final VaultVersion metadata = new VaultVersion(VaultVersion.Type.valueOf(preferences.getProperty("cryptomator.vault.default")));
        final AlertController sheet = new VaultController(workdir, selected, cache,
                feature != null ? feature.getLocations(workdir) : Collections.emptySet(), feature != null ? feature.getDefault(workdir) : Location.unknown,
                metadata, new VaultController.Callback() {
            @Override
            public void callback(final Path folder, final String region, final VaultCredentials passphrase) {
                background(new WorkerBackgroundAction<>(BrowserController.this, pool,
                        new CreateVaultWorker(region, folder, passphrase,
                                metadata) {
                            @Override
                            public void cleanup(final Vault vault) {
                                if(!HIDDEN_FILTER.accept(folder)) {
                                    setShowHiddenFiles(true);
                                }
                                reload(Collections.singletonList(folder), Collections.singletonList(folder));
                            }
                        })
                );
            }
        });
        this.alert(sheet);
    }

    @Action
    public void lockUnlockEncryptedVaultButtonClicked(final ID sender) {
        final Path directory = new UploadTargetFinder(workdir).find(this.getSelectedPath());
        if(pool.getVaultRegistry().contains(directory)) {
            // Lock and remove all open vaults
            this.background(new WorkerBackgroundAction<>(this, pool, new LockVaultWorker(pool.getVaultRegistry(), directory) {
                @Override
                public void cleanup(final Path vault) {
                    if(vault != null) {
                        reload(Collections.singleton(directory), Collections.emptyList(), true);
                    }
                }
            }));
        }
        else {
            // Unlock vault
            this.background(new WorkerBackgroundAction<>(this, pool, new LoadVaultWorker(new RegistryVaultLoader(pool.getVaultRegistry(),
                    PasswordCallbackFactory.get(this)), directory) {
                @Override
                public void cleanup(final Vault vault) {
                    if(vault != null) {
                        reload(Collections.singleton(directory), Collections.emptyList(), true);
                    }
                }
            }));
        }
    }

    @Action
    public void renameFileButtonClicked(final ID sender) {
        final NSTableView browser = this.getSelectedBrowserView();
        browser.editRow(browser.columnWithIdentifier(BrowserColumn.filename.name()),
                browser.selectedRow(), true);
        final Path selected = this.getSelectedPath();
        if(StringUtils.isNotBlank(selected.getExtension())) {
            NSText view = browser.currentEditor();
            if(null == view) {
                return;
            }
            int index = selected.getName().indexOf(selected.getExtension()) - 1;
            if(index > 0) {
                view.setSelectedRange(NSRange.NSMakeRange(new NSUInteger(0), new NSUInteger(index)));
            }
        }
    }

    @Action
    public void sendCustomCommandClicked(final ID sender) {
        final CommandController controller = new CommandController(pool);
        this.alert(controller);
    }

    @Action
    public void editMenuClicked(final NSMenuItem sender) {
        for(Path selected : this.getSelectedPaths()) {
            this.edit(new Application(sender.representedObject()), selected);
        }
    }

    @Action
    public void editButtonClicked(final ID sender) {
        for(Path selected : this.getSelectedPaths()) {
            this.edit(selected);
        }
    }

    public void edit(final Path file) {
        this.edit(EditorFactory.getEditor(file.getName()), file);
    }

    protected void edit(final Application application, final Path file) {
        final Editor editor;
        if(!editors.containsKey(file)) {
            editors.put(file, editor = EditorFactory.instance().create(pool.getHost(), file, this));
        }
        else {
            editor = editors.get(file);
        }
        this.background(new WorkerBackgroundAction<>(this, pool, editor.open(
                application, new ApplicationQuitCallback() {
                    @Override
                    public void callback() {
                        editors.remove(file);
                    }
                }, new DefaultEditorListener(this, pool, editor, new DefaultEditorListener.Listener() {
                    @Override
                    public void saved() {
                        reload(new PathReloadFinder().find(Collections.singletonList(file)), Collections.singletonList(file), true);
                    }
                }))));
    }

    @Action
    public void openBrowserButtonClicked(final ID sender) {
        final DescriptiveUrlBag list;
        if(this.getSelectionCount() == 1) {
            list = pool.getFeature(UrlProvider.class).toUrl(this.getSelectedPath(), EnumSet.of(DescriptiveUrl.Type.http));
        }
        else {
            list = pool.getFeature(UrlProvider.class).toUrl(workdir, EnumSet.of(DescriptiveUrl.Type.http));
        }
        if(!list.isEmpty()) {
            BrowserLauncherFactory.get().open(list.find(DescriptiveUrl.Type.http).getUrl());
        }
    }

    @Action
    public void infoButtonClicked(final ID sender) {
        if(this.getSelectionCount() > 0) {
            final InfoController c = InfoControllerFactory.create(this, this.getSelectedPaths());
            c.display();
        }
    }

    @Action
    public void revertFileButtonClicked(final ID sender) {
        final List<Path> selected = this.getSelectedPaths();
        new RevertController(this, pool).revert(selected, new ReloadCallback() {
            @Override
            public void done(final List<Path> files) {
                reload(selected, Collections.emptyList());
            }
        });
    }

    @Action
    public void restoreFileButtonClicked(final ID sender) {
        final List<Path> selected = this.getSelectedPaths();
        new RestoreController(this, pool).restore(selected, new ReloadCallback() {
            @Override
            public void done(final List<Path> files) {
                reload(selected, selected);
            }
        });
    }

    @Action
    public void deleteFileButtonClicked(final ID sender) {
        final List<Path> selected = this.getSelectedPaths();
        new DeleteController(this, pool, cache).delete(selected, new ReloadCallback() {
            @Override
            public void done(final List<Path> files) {
                reload(selected, Collections.emptyList());
            }
        });
    }

    @Action
    public void shareFileButtonClicked(final ID sender) {
        final Path file = null != this.getSelectedPath() ? this.getSelectedPath() : this.workdir();
        this.background(new WorkerBackgroundAction<>(this, pool,
                new AlertDownloadShareWorker<Void>(this, file, null, PasswordCallbackFactory.get(this), new PromptShareeCallback(pool.getHost(), this))));
    }

    @Action
    public void requestFilesButtonClicked(final ID sender) {
        final Path file = null != this.getSelectedPath() ? this.getSelectedPath() : this.workdir();
        this.background(new WorkerBackgroundAction<>(this, pool,
                new AlertUploadShareWorker<Void>(this, file, null, PasswordCallbackFactory.get(this), new PromptShareeCallback(pool.getHost(), this))));
    }

    @Action
    public void downloadToButtonClicked(final ID sender) {
        downloadToPanel = NSOpenPanel.openPanel();
        downloadToPanel.setCanChooseDirectories(true);
        downloadToPanel.setCanCreateDirectories(true);
        downloadToPanel.setCanChooseFiles(false);
        downloadToPanel.setAllowsMultipleSelection(false);
        downloadToPanel.setPrompt(LocaleFactory.localizedString("Choose"));
        downloadToPanel.beginSheetForDirectory(new DownloadDirectoryFinder().find(pool.getHost()).getAbsolute(),
                null, this.window, this.id(),
                Foundation.selector("downloadToPanelDidEnd:returnCode:contextInfo:"), null);
    }

    @Action
    public void downloadToPanelDidEnd_returnCode_contextInfo(final NSOpenPanel sheet, final int returncode, final ID contextInfo) {
        sheet.orderOut(contextInfo);
        if(returncode == SheetCallback.DEFAULT_OPTION) {
            if(sheet.URL() != null) {
                final Local target = LocalFactory.get(sheet.URL().path());
                new DownloadDirectoryFinder().save(pool.getHost(), target);
                final List<TransferItem> downloads = new ArrayList<>();
                for(Path file : this.getSelectedPaths()) {
                    downloads.add(new TransferItem(file, LocalFactory.get(target, file.getName())));
                }
                this.transfer(new DownloadTransfer(pool.getHost(), downloads), Collections.emptyList());
            }
        }
        downloadToPanel = null;
    }

    @Action
    public void downloadAsButtonClicked(final ID sender) {
        downloadAsPanel = NSSavePanel.savePanel();
        downloadAsPanel.setMessage(LocaleFactory.localizedString("Download the selected file to…"));
        downloadAsPanel.setNameFieldLabel(LocaleFactory.localizedString("Download As:"));
        downloadAsPanel.setPrompt(LocaleFactory.localizedString("Download", "Transfer"));
        downloadAsPanel.setCanCreateDirectories(true);
        downloadAsPanel.beginSheetForDirectory(new DownloadDirectoryFinder().find(pool.getHost()).getAbsolute(),
                this.getSelectedPath().getName(), this.window, this.id(),
                Foundation.selector("downloadAsPanelDidEnd:returnCode:contextInfo:"), null);
    }

    @Action
    public void downloadAsPanelDidEnd_returnCode_contextInfo(final NSSavePanel sheet, final int returncode, final ID contextInfo) {
        sheet.orderOut(contextInfo);
        if(returncode == SheetCallback.DEFAULT_OPTION) {
            if(sheet.URL() != null) {
                final Local target = LocalFactory.get(sheet.URL().path());
                new DownloadDirectoryFinder().save(pool.getHost(), target.getParent());
                final List<TransferItem> downloads
                        = Collections.singletonList(new TransferItem(this.getSelectedPath(), target));
                this.transfer(new DownloadTransfer(pool.getHost(), downloads), Collections.emptyList());
            }
        }
    }

    @Action
    public void syncButtonClicked(final ID sender) {
        final Path selection;
        if(this.getSelectionCount() == 1 &&
                this.getSelectedPath().isDirectory()) {
            selection = this.getSelectedPath();
        }
        else {
            selection = workdir;
        }
        syncPanel = NSOpenPanel.openPanel();
        syncPanel.setCanChooseDirectories(selection.isDirectory());
        syncPanel.setTreatsFilePackagesAsDirectories(true);
        syncPanel.setCanChooseFiles(selection.isFile());
        syncPanel.setCanCreateDirectories(true);
        syncPanel.setAllowsMultipleSelection(false);
        syncPanel.setMessage(MessageFormat.format(LocaleFactory.localizedString("Synchronize {0} with"),
                selection.getName()));
        syncPanel.setPrompt(LocaleFactory.localizedString("Choose"));
        syncPanel.beginSheetForDirectory(new UploadDirectoryFinder().find(pool.getHost()).getAbsolute(),
                null, this.window, this.id(),
                Foundation.selector("syncPanelDidEnd:returnCode:contextInfo:"), null //context info
        );
    }

    @Action
    public void syncPanelDidEnd_returnCode_contextInfo(final NSOpenPanel sheet, final int returncode, final ID contextInfo) {
        sheet.orderOut(contextInfo);
        if(returncode == SheetCallback.DEFAULT_OPTION) {
            if(sheet.URL() != null) {
                final Local target = LocalFactory.get(sheet.URL().path());
                new UploadDirectoryFinder().save(pool.getHost(), target.getParent());
                final Path selected;
                if(this.getSelectionCount() == 1 && this.getSelectedPath().isDirectory()) {
                    selected = this.getSelectedPath();
                }
                else {
                    selected = workdir;
                }
                this.transfer(new SyncTransfer(pool.getHost(), new TransferItem(selected, target)));
            }
        }
    }

    @Action
    public void downloadButtonClicked(final ID sender) {
        final List<TransferItem> downloads = new ArrayList<>();
        final Local folder = new DownloadDirectoryFinder().find(pool.getHost());
        for(Path file : this.getSelectedPaths()) {
            downloads.add(new TransferItem(
                    file, LocalFactory.get(folder, file.getName())));
        }
        this.transfer(new DownloadTransfer(pool.getHost(), downloads), Collections.emptyList());
    }

    @Action
    public void uploadButtonClicked(final ID sender) {
        uploadPanel = NSOpenPanel.openPanel();
        uploadPanel.setCanChooseDirectories(true);
        uploadPanel.setCanChooseFiles(pool.getFeature(Touch.class).isSupported(
                new UploadTargetFinder(workdir).find(this.getSelectedPath()), Optional.empty()));
        uploadPanel.setCanCreateDirectories(false);
        uploadPanel.setTreatsFilePackagesAsDirectories(true);
        uploadPanel.setAllowsMultipleSelection(true);
        uploadPanel.setPrompt(LocaleFactory.localizedString("Upload", "Transfer"));
        if(uploadPanel.respondsToSelector(Foundation.selector("setShowsHiddenFiles:"))) {
            uploadPanelHiddenFilesCheckbox = NSButton.buttonWithTitleTargetAction(LocaleFactory.localizedString("Show Hidden Files"),
                    this.id(), Foundation.selector("uploadPanelSetShowHiddenFiles:"));
            uploadPanelHiddenFilesCheckbox.setButtonType(NSButton.NSSwitchButton);
            uploadPanelHiddenFilesCheckbox.setState(NSCell.NSOffState);
            uploadPanelHiddenFilesCheckbox.sizeToFit();
            uploadPanel.setAccessoryView(uploadPanelHiddenFilesCheckbox);
        }
        uploadPanel.beginSheetForDirectory(new UploadDirectoryFinder().find(pool.getHost()).getAbsolute(),
                null, this.window,
                this.id(),
                Foundation.selector("uploadPanelDidEnd:returnCode:contextInfo:"),
                null);
    }

    @Action
    public void uploadPanelSetShowHiddenFiles(ID sender) {
        uploadPanel.setShowsHiddenFiles(uploadPanelHiddenFilesCheckbox.state() == NSCell.NSOnState);
    }

    @Action
    public void uploadPanelDidEnd_returnCode_contextInfo(final NSOpenPanel sheet, final int returncode, final ID contextInfo) {
        sheet.orderOut(contextInfo);
        if(returncode == SheetCallback.DEFAULT_OPTION) {
            final Path destination = new UploadTargetFinder(workdir).find(this.getSelectedPath());
            // Selected files on the local filesystem
            final NSArray selected = sheet.URLs();
            final NSEnumerator iterator = selected.objectEnumerator();
            final List<TransferItem> uploads = new ArrayList<>();
            boolean parentFound = false;
            Local parent = null;
            NSObject next;
            while((next = iterator.nextObject()) != null) {
                final Local local = LocalFactory.get(Rococoa.cast(next, NSURL.class).path());
                final Local localParent = local.getParent();

                if(!parentFound && localParent != parent) {
                    parentFound = true;
                    parent = localParent;
                }
                else if(parentFound && localParent != parent) {
                    parent = null;
                }
                uploads.add(new TransferItem(
                        new Path(destination, local.getName(),
                                local.isDirectory() ? EnumSet.of(Path.Type.directory) : EnumSet.of(Path.Type.file)), local
                ));
            }
            if(parent != null) {
                new UploadDirectoryFinder().save(pool.getHost(), parent);
            }
            this.transfer(new UploadTransfer(pool.getHost(), uploads));
        }
        uploadPanel = null;
        uploadPanelHiddenFilesCheckbox = null;
    }

    public void transfer(final Transfer transfer) {
        final List<Path> selected = new ArrayList<>();
        for(TransferItem i : transfer.getRoots()) {
            selected.add(i.remote);
        }
        this.transfer(transfer, selected);
    }

    /**
     * Transfers the files either using the queue or using the browser session if #connection.pool.max is 1
     *
     * @param transfer Transfer Operation
     */
    public void transfer(final Transfer transfer, final List<Path> selected) {
        // Determine from current browser session if new connection should be opened for transfers
        this.transfer(transfer, selected, Host.TransferType.getType(transfer.getSource()).equals(Host.TransferType.browser));
    }

    /**
     * @param transfer Transfer Operation
     * @param browser  Transfer in browser window
     */
    public void transfer(final Transfer transfer, final List<Path> selected, boolean browser) {
        this.transfer(transfer, browser, transfer.getType() == Transfer.Type.download ? TransferCallback.disabled : new TransferCallback() {
            @Override
            public void complete(final Transfer transfer) {
                invoke(new WindowMainAction(BrowserController.this) {
                    @Override
                    public void run() {
                        reload(selected, selected);
                    }
                });
            }
        });
    }

    /**
     * Transfers the files either using the queue or using the browser session if #connection.pool.max is 1
     *
     * @param transfer Transfer Operation
     * @param callback Notified when transfer has finished
     */
    public void transfer(final Transfer transfer, final TransferCallback callback) {
        this.transfer(transfer, Host.TransferType.getType(transfer.getSource()).equals(Host.TransferType.browser), callback);
    }

    private void transfer(final Transfer transfer, final boolean browser, final TransferCallback callback) {
        if(browser) {
            this.background(new BrowserTransferBackgroundAction(this, pool, queue, transfer, callback));
        }
        else {
            TransferControllerFactory.get().start(transfer, new TransferOptions(), callback);
        }
    }

    @Action
    public void insideButtonClicked(final ID sender) {
        final Path selected = this.getSelectedPath(); //first row selected
        if(null == selected) {
            return;
        }
        if(selected.isDirectory()) {
            this.setWorkdir(selected);
        }
        else if(selected.isFile() || this.getSelectionCount() > 1) {
            if(preferences.getBoolean("browser.doubleclick.edit")) {
                this.editButtonClicked(null);
            }
            else {
                this.downloadButtonClicked(null);
            }
        }
    }

    @Action
    public void connectButtonClicked(final ID sender) {
        final ConnectionController c = ConnectionControllerFactory.create(this);
        this.alert(c, returncode -> {
            final Host bookmark = c.getBookmark();
            if(returncode == SheetCallback.DEFAULT_OPTION) {
                mount(bookmark);
            }
            if(returncode == SheetCallback.ALTERNATE_OPTION) {
                addBookmark(bookmark);
            }
        });
    }

    @Action
    public void disconnectButtonClicked(final ID sender) {
        // Remove all pending actions
        for(BackgroundAction<?> action : registry.toArray(
                new BackgroundAction[registry.size()])) {
            action.cancel();
        }
        this.disconnect(new Runnable() {
            @Override
            public void run() {
                if(preferences.getBoolean("browser.disconnect.bookmarks.show")) {
                    selectBookmarks(BookmarkSwitchSegement.bookmarks);
                }
                else {
                    selectBrowser(BrowserSwitchSegement.byPosition(preferences.getInteger("browser.view")));
                }
            }
        });
    }

    @Action
    public void showHiddenFilesClicked(final NSMenuItem sender) {
        if(sender.state() == NSCell.NSOnState) {
            this.setShowHiddenFiles(false);
            sender.setState(NSCell.NSOffState);
        }
        else if(sender.state() == NSCell.NSOffState) {
            this.setShowHiddenFiles(true);
            sender.setState(NSCell.NSOnState);
        }
        this.reload();
    }

    /**
     * @return This browser's session or null if not mounted
     */
    public SessionPool getSession() {
        return pool;
    }

    public Cache<Path> getCache() {
        return cache;
    }

    /**
     * @return true if the remote file system has been mounted
     */
    public boolean isMounted() {
        if(pool == SessionPool.DISCONNECTED) {
            return false;
        }
        return workdir != null;
    }

    /**
     * @return true if mounted and the connection to the server is alive
     */
    public boolean isConnected() {
        switch(pool.getState()) {
            case open:
                return !cache.isEmpty();
        }
        return false;
    }

    public boolean isIdle() {
        return registry.isEmpty();
    }

    /**
     * NSService
     * <p>
     * Indicates whether the receiver can send and receive the specified pasteboard types.
     * <p>
     * Either sendType or returnType—but not both—may be empty. If sendType is empty, the service doesn’t require input
     * from the application requesting the service. If returnType is empty, the service doesn’t return data.
     *
     * @param sendType   The pasteboard type the application needs to send.
     * @param returnType The pasteboard type the application needs to receive.
     * @return The object that can send and receive the specified types or nil if the receiver knows of no object that
     * can send and receive data of that type.
     */
    @Delegate
    public ID validRequestorForSendType_returnType(String sendType, String returnType) {
        log.debug("validRequestorForSendType_returnType:{},{}", sendType, returnType);
        if(StringUtils.isNotEmpty(sendType)) {
            // Cannot send any data type
            return null;
        }
        if(StringUtils.isNotEmpty(returnType)) {
            // Can receive filenames
            if(NSPasteboard.NSPasteboardTypeFileURL.equals(returnType)) {
                return this.id();
            }
        }
        return null;
    }

    /**
     * NSService
     * <p>
     * Reads data from the pasteboard and uses it to replace the current selection.
     *
     * @param pboard Pasteboard
     * @return YES if your implementation was able to read the pasteboard data successfully; otherwise, NO.
     */
    @Delegate
    public boolean readSelectionFromPasteboard(NSPasteboard pboard) {
        return this.upload(pboard);
    }

    /**
     * NSService
     * <p>
     * Writes the current selection to the pasteboard.
     *
     * @param pboard Pasteboard
     * @param types  Types in pasteboard
     * @return YES if your implementation was able to write one or more types to the pasteboard; otherwise, NO.
     */
    @Delegate
    public boolean writeSelectionToPasteboard_types(NSPasteboard pboard, NSArray types) {
        return false;
    }

    @Action
    public void copy(final ID sender) {
        pasteboard.clear();
        pasteboard.setCopy(true);
        final List<Path> s = this.getSelectedPaths();
        // Writing data for private use when the item gets dragged to the transfer queue.
        pasteboard.addAll(s);
        final NSPasteboard clipboard = NSPasteboard.generalPasteboard();
        if(s.isEmpty()) {
            s.add(workdir);
        }
        clipboard.declareTypes(NSArray.arrayWithObject(
                NSString.stringWithString(NSPasteboard.NSPasteboardTypeString)), null);
        StringBuilder copy = new StringBuilder();
        Iterator<Path> i = s.iterator();
        while(i.hasNext()) {
            final Path next = i.next();
            copy.append(next.getAbsolute());
            if(preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.size.name()))) {
                copy.append(",");
                if(-1 != next.attributes().getSize()) {
                    copy.append(next.attributes().getSize());
                }
            }
            if(preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.modified.name()))) {
                copy.append(",");
                if(-1 != next.attributes().getModificationDate()) {
                    copy.append(next.attributes().getModificationDate());
                }
            }
            if(preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.owner.name()))) {
                copy.append(",");
                if(StringUtils.isNotBlank(next.attributes().getOwner())) {
                    copy.append(next.attributes().getOwner());
                }
            }
            if(preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.group.name()))) {
                copy.append(",");
                if(StringUtils.isNotBlank(next.attributes().getGroup())) {
                    copy.append(next.attributes().getGroup());
                }
            }
            if(preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.permission.name()))) {
                copy.append(",");
                if(Permission.EMPTY != next.attributes().getPermission()) {
                    copy.append(next.attributes().getPermission().getMode());
                }
            }
            if(preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.region.name()))) {
                copy.append(",").append(next.attributes().getRegion());
            }
            if(preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.version.name()))) {
                copy.append(",").append(next.attributes().getVersionId());
            }
            if(preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.checksum.name()))) {
                copy.append(",");
                if(Checksum.NONE != next.attributes().getChecksum()) {
                    copy.append(",").append(next.attributes().getChecksum().hash);
                }
            }
            if(preferences.getBoolean(String.format("browser.column.%s", BrowserColumn.storageclass.name()))) {
                copy.append(",").append(next.attributes().getStorageClass());
            }
            if(i.hasNext()) {
                copy.append("\n");
            }
        }
        if(!clipboard.setStringForType(copy.toString(), NSPasteboard.NSPasteboardTypeString)) {
            log.error("Error writing URLs to clipboard");
        }
    }

    @Action
    public void cut(final ID sender) {
        pasteboard.clear();
        pasteboard.setCut(true);
        // Writing data for private use when the item gets dragged to the transfer queue.
        pasteboard.addAll(this.getSelectedPaths());
        final NSPasteboard clipboard = NSPasteboard.generalPasteboard();
        clipboard.declareTypes(NSArray.arrayWithObject(NSString.stringWithString(NSPasteboard.NSPasteboardTypeString)), null);
        if(!clipboard.setStringForType(this.getSelectedPath().getAbsolute(), NSPasteboard.NSPasteboardTypeString)) {
            log.error("Error writing path to clipboard");
        }
    }

    @Action
    public void paste(final ID sender) {
        if(pasteboard.isEmpty()) {
            NSPasteboard pboard = NSPasteboard.generalPasteboard();
            this.upload(pboard);
        }
        else {
            final Map<Path, Path> files = new HashMap<>();
            final Path parent = workdir;
            for(final Path next : pasteboard) {
                Path renamed = new Path(parent, next.getName(), EnumSet.of(next.isDirectory() ? Path.Type.directory : Path.Type.file));
                files.put(next, renamed);
            }
            pasteboard.clear();
            if(pasteboard.isCut()) {
                new MoveController(this).rename(files);
            }
            if(pasteboard.isCopy()) {
                new OverwriteController(BrowserController.this).overwrite(new ArrayList<>(files.values()), new DefaultMainAction() {
                    @Override
                    public void run() {
                        transfer(new CopyTransfer(pool.getHost(), pool.getHost(), files), new ArrayList<>(files.values()), true);
                    }
                });
            }
        }
    }

    /**
     * @param pboard Pasteboard with filenames
     * @return True if filenames are found in pasteboard and upload has started
     */
    private boolean upload(NSPasteboard pboard) {
        if(!this.isMounted()) {
            return false;
        }
        final List<String> filenames = pboard.filenames();
        if(filenames.isEmpty()) {
            return false;
        }
        final List<TransferItem> uploads = new ArrayList<>();
        for(String filename : filenames) {
            final Local local = LocalFactory.get(filename);
            uploads.add(new TransferItem(new Path(workdir, local.getName(),
                    local.isDirectory() ? EnumSet.of(Path.Type.directory) : EnumSet.of(Path.Type.file)), local));
        }
        this.transfer(new UploadTransfer(pool.getHost(), uploads));
        return true;
    }

    @Action
    public void openTerminalButtonClicked(final ID sender) {
        Path workdir = null;
        if(this.getSelectionCount() == 1) {
            Path selected = this.getSelectedPath();
            if(selected.isDirectory()) {
                workdir = selected;
            }
        }
        if(null == workdir) {
            workdir = this.workdir;
        }
        try {
            final TerminalService terminal = TerminalServiceFactory.get();
            terminal.open(pool.getHost(), workdir);
        }
        catch(AccessDeniedException e) {
            new PromptAlertCallback(this).alert(pool.getHost(), e);
        }
    }

    @Action
    public void archiveMenuClicked(final NSMenuItem sender) {
        final Archive archive = Archive.forName(sender.representedObject());
        this.archiveClicked(archive);
    }

    @Action
    public void archiveButtonClicked(final NSToolbarItem sender) {
        this.archiveClicked(Archive.TARGZ);
    }

    /**
     * @param format Archive format
     */
    private void archiveClicked(final Archive format) {
        new ArchiveController(this).archive(format, this.getSelectedPaths());
    }

    @Action
    public void unarchiveButtonClicked(final ID sender) {
        new ArchiveController(this).unarchive(this.getSelectedPaths());
    }

    /**
     * Accessor to the working directory
     *
     * @return The current working directory or null if no file system is mounted
     */
    public Path workdir() {
        return workdir;
    }

    public void setWorkdir(final Path directory) {
        this.setWorkdir(directory, Collections.emptyList());
    }

    public void setWorkdir(final Path directory, Path selected) {
        this.setWorkdir(directory, Collections.singletonList(selected));
    }

    /**
     * Sets the current working directory. This will update the path selection menu and also add this path to the
     * browsing history.
     *
     * @param directory The new working directory to display or null to detach any working directory from the browser
     * @param selected  Selected files in browser
     */
    public void setWorkdir(final Path directory, final List<Path> selected) {
        log.debug("Set working directory to {}", directory);
        // Remove any custom file filter
        this.setFilter(null);
        final NSTableView browser = this.getSelectedBrowserView();
        window.endEditingFor(browser);
        workdir = directory;
        if(null == directory) {
            this.reload(Collections.emptySet(), selected, false);
        }
        else {
            this.reload(Collections.singleton(directory), selected, false);
        }
    }

    /**
     * Open connection in browser
     *
     * @param bookmark Bookmark
     */
    public void mount(final Host bookmark) {
        log.debug("Mount session for {}", bookmark);
        this.unmount(new Runnable() {
            @Override
            public void run() {
                // The browser has no session, we are allowed to proceed
                pool = SessionPoolFactory.create(BrowserController.this, bookmark, SessionPoolFactory.Usage.browser);
                background(new WorkerBackgroundAction<Path>(BrowserController.this, pool,
                        new MountWorker(bookmark, cache, listener) {
                            @Override
                            public void cleanup(final Path workdir) {
                                super.cleanup(workdir);
                                if(null == workdir) {
                                    doUnmount(() -> {
                                    });
                                }
                                else {
                                    pasteboard = PathPasteboardFactory.getPasteboard(bookmark);
                                    draggingPasteboard = PathPasteboardFactory.getDraggingPasteboard(bookmark);
                                    // Set the working directory
                                    setWorkdir(workdir);
                                    browserToolbarFactory.updateEncoding();
                                    selectBrowser(BrowserSwitchSegement.byPosition(preferences.getInteger("browser.view")));
                                    if(preferences.getBoolean("browser.disconnect.confirm")) {
                                        window.setDocumentEdited(true);
                                    }
                                    scheduler = pool.getFeature(Scheduler.class);
                                    if(scheduler != null) {
                                        scheduler.repeat(PasswordCallbackFactory.get(BrowserController.this));
                                    }
                                }
                            }
                        }
                ));
            }
        });
    }

    /**
     * @param disconnected Callback after the session has been disconnected
     * @return True if the unmount process has finished, false if the user has to agree first to close the connection
     */
    public boolean unmount(final Runnable disconnected) {
        return this.unmount(new SheetCallback() {
            @Override
            public void callback(int returncode) {
                if(returncode == DEFAULT_OPTION) {
                    doUnmount(disconnected);
                }
            }
        }, disconnected);
    }

    /**
     * @param callback     Confirmation callback
     * @param disconnected Action to run after disconnected
     * @return True if succeeded
     */
    public boolean unmount(final SheetCallback callback, final Runnable disconnected) {
        log.debug("Unmount session {}", pool);
        if(this.isConnected()) {
            if(preferences.getBoolean("browser.disconnect.confirm")) {
                // Defer the unmount to the callback function
                final NSAlert alert = NSAlert.alert(
                        MessageFormat.format(LocaleFactory.localizedString("Disconnect from {0}"), pool.getHost().getHostname()), //title
                        LocaleFactory.localizedString("The connection will be closed."), // message
                        LocaleFactory.localizedString("Disconnect"), // defaultbutton
                        LocaleFactory.localizedString("Cancel"), // alternate button
                        null //other button
                );
                alert.setShowsSuppressionButton(true);
                alert.suppressionButton().setTitle(LocaleFactory.localizedString("Don't ask again", "Configuration"));
                this.alert(alert, new SheetCallback.DelegatingSheetCallback(new SheetCallback() {
                    @Override
                    public void callback(final int returncode) {
                        if(alert.suppressionButton().state() == NSCell.NSOnState) {
                            // Never show again.
                            preferences.setProperty("browser.disconnect.confirm", false);
                        }
                    }
                }, callback));
                // No unmount yet
                return false;
            }
        }
        this.doUnmount(disconnected);
        // Unmount succeeded
        return true;
    }

    /**
     * @param disconnected Action to run after disconnected
     */
    private void doUnmount(final Runnable disconnected) {
        this.disconnect(new Runnable() {
            @Override
            public void run() {
                if(scheduler != null) {
                    scheduler.shutdown(false);
                }
                pool.shutdown();
                window.setTitle(StringUtils.EMPTY);
                if(window.respondsToSelector(Foundation.selector("setSubtitle:"))) {
                    window.setSubtitle(StringUtils.EMPTY);
                }
                window.setRepresentedFilename(StringUtils.EMPTY);
                window.saveFrameUsingName(pool.getHost().getUuid());
                pool = SessionPool.DISCONNECTED;
                setWorkdir(null);
                browserToolbarFactory.updateEncoding();
                cache.clear();
                for(Editor editor : editors.values()) {
                    editor.close();
                }
                editors.clear();
                navigation.clear();
                disconnected.run();
            }
        });
    }

    /**
     * Unmount this session
     */
    private void disconnect(final Runnable disconnected) {
        final InfoController c = InfoControllerFactory.get(this);
        if(null != c) {
            c.window().close();
        }
        this.background(new DisconnectBackgroundAction(this, pool) {
            @Override
            public void cleanup() {
                super.cleanup();
                pasteboard.clear();
                draggingPasteboard.clear();
                window.setDocumentEdited(false);
                disconnected.run();
            }
        });
    }

    @Action
    public void printDocument(final ID sender) {
        this.print(this.getSelectedBrowserView());
    }

    @Override
    public boolean windowShouldClose(final NSWindow sender) {
        return this.unmount(sender::close);
    }

    /**
     * @param item Menu item
     * @return True if the menu should be enabled
     */
    @Override
    public boolean validateMenuItem(final NSMenuItem item) {
        final Selector action = item.action();
        if(action.equals(Foundation.selector("paste:"))) {
            final String title = "Paste {0}";
            item.setTitle(MessageFormat.format(LocaleFactory.localizedString(title), StringUtils.EMPTY).trim());
            if(this.isMounted()) {
                if(pasteboard.isEmpty()) {
                    final List<String> filenames = NSPasteboard.generalPasteboard().filenames();
                    if(filenames.size() == 1) {
                        item.setTitle(MessageFormat.format(LocaleFactory.localizedString(title),
                                String.format("\"%s\"", filenames.get(0))).trim());
                    }
                    else if(filenames.size() > 1) {
                        item.setTitle(MessageFormat.format(LocaleFactory.localizedString(title),
                                MessageFormat.format(LocaleFactory.localizedString("{0} Items"),
                                        String.valueOf(filenames.size()))
                        ).trim());
                    }
                }
                else {
                    if(pasteboard.size() == 1) {
                        item.setTitle(MessageFormat.format(LocaleFactory.localizedString(title),
                                String.format("\"%s\"", pasteboard.get(0).getName())).trim());
                    }
                    else {
                        item.setTitle(MessageFormat.format(LocaleFactory.localizedString(title),
                                MessageFormat.format(LocaleFactory.localizedString("{0} Items"), String.valueOf(pasteboard.size()))).trim());
                    }
                }
            }
        }
        else if(action.equals(Foundation.selector("cut:")) || action.equals(Foundation.selector("copy:"))) {
            final String title = action.equals(Foundation.selector("cut:")) ? "Cut {0}" : "Copy {0}";
            if(this.isMounted()) {
                int count = this.getSelectionCount();
                if(0 == count) {
                    item.setTitle(MessageFormat.format(LocaleFactory.localizedString(title), StringUtils.EMPTY).trim());
                }
                else if(1 == count) {
                    item.setTitle(MessageFormat.format(LocaleFactory.localizedString(title),
                            "\"" + this.getSelectedPath().getName() + "\"").trim());
                }
                else {
                    item.setTitle(MessageFormat.format(LocaleFactory.localizedString(title),
                            MessageFormat.format(LocaleFactory.localizedString("{0} Items"), String.valueOf(this.getSelectionCount()))).trim());
                }
            }
            else {
                item.setTitle(MessageFormat.format(LocaleFactory.localizedString(title), StringUtils.EMPTY).trim());
            }
        }
        else if(action.equals(Foundation.selector("showHiddenFilesClicked:"))) {
            item.setState(this.getFilter() instanceof NullFilter ? NSCell.NSOnState : NSCell.NSOffState);
        }
        else if(action.equals(Foundation.selector("tableHeaderMenuItemClicked:"))) {
            item.setState(preferences.getBoolean(String.format("browser.column.%s", item.representedObject())) ? NSCell.NSOnState : NSCell.NSOffState);
            return !BrowserColumn.filename.name().equals(item.representedObject());
        }
        else if(action.equals(BrowserToolbarFactory.BrowserToolbarItem.encoding.action())) {
            if(this.isMounted()) {
                item.setState(pool.getHost().getEncoding().equalsIgnoreCase(
                        item.title()) ? NSCell.NSOnState : NSCell.NSOffState);
            }
            else {
                item.setState(preferences.getProperty("browser.charset.encoding").equalsIgnoreCase(
                        item.title()) ? NSCell.NSOnState : NSCell.NSOffState);
            }
        }
        else if(action.equals(Foundation.selector("browserSwitchMenuClicked:"))) {
            if(item.tag() == preferences.getInteger("browser.view")) {
                item.setState(NSCell.NSOnState);
            }
            else {
                item.setState(NSCell.NSOffState);
            }
        }
        else if(action.equals(Foundation.selector("archiveMenuClicked:"))) {
            final Archive archive = Archive.forName(item.representedObject());
            item.setTitle(archive.getTitle(this.getSelectedPaths()));
        }
        else if(action.equals(BrowserToolbarFactory.BrowserToolbarItem.quicklook.action())) {
            item.setKeyEquivalent(" ");
            item.setKeyEquivalentModifierMask(0);
        }
        else if(action.equals(BrowserToolbarFactory.BrowserToolbarItem.cryptomator.action())) {
            if(this.isMounted()) {
                final Path selected = new UploadTargetFinder(this.workdir()).find(this.getSelectedPath());
                final VaultRegistry registry = pool.getVaultRegistry();
                if(registry.contains(selected)) {
                    item.setTitle(LocaleFactory.localizedString("Lock Vault", "Cryptomator"));
                    item.setImage(IconCacheFactory.<NSImage>get().iconNamed("NSLockUnlockedTemplate"));
                }
                else {
                    item.setTitle(LocaleFactory.localizedString("Unlock Vault", "Cryptomator"));
                    item.setImage(IconCacheFactory.<NSImage>get().iconNamed("NSLockLockedTemplate"));
                }
            }
        }
        return this.validate(action);
    }

    private boolean validate(final Selector action) {
        return browserToolbarValidator.validate(action);
    }

    @Override
    public boolean validateToolbarItem(final NSToolbarItem item) {
        return browserToolbarValidator.validate(item);
    }

    @Override
    public NSToolbarItem toolbar_itemForItemIdentifier_willBeInsertedIntoToolbar(final NSToolbar toolbar, final String itemIdentifier, boolean inserted) {
        log.debug("toolbar_itemForItemIdentifier_willBeInsertedIntoToolbar:{}", itemIdentifier);
        return browserToolbarFactory.create(itemIdentifier, inserted);
    }

    /**
     * @param toolbar Window toolbar
     * @return The default configuration of toolbar items
     */
    @Override
    public NSArray toolbarDefaultItemIdentifiers(final NSToolbar toolbar) {
        return browserToolbarFactory.getDefault();
    }

    /**
     * @param toolbar Window toolbar
     * @return All available toolbar items
     */
    @Override
    public NSArray toolbarAllowedItemIdentifiers(final NSToolbar toolbar) {
        return browserToolbarFactory.getAllowed();
    }

    @Override
    public NSArray toolbarSelectableItemIdentifiers(NSToolbar toolbar) {
        return NSArray.array();
    }

    /**
     * Overrriden to remove any listeners from the session
     */
    @Override
    public void invalidate() {
        for(Editor editor : editors.values()) {
            editor.close();
        }
        editors.clear();
        temporary.shutdown();
        quicklook.close();

        bookmarkTable.setDelegate(null);
        bookmarkTable.setDataSource(null);
        bookmarkModel.invalidate();

        browserListView.setDelegate(null);
        browserListView.setDataSource(null);
        browserListModel.invalidate();

        browserOutlineView.setDelegate(null);
        browserOutlineView.setDataSource(null);
        browserOutlineModel.invalidate();

        toolbar.setDelegate(null);

        browserListColumnsFactory.clear();
        browserOutlineColumnsFactory.clear();
        bookmarkTableColumnFactory.clear();

        archiveMenu.setDelegate(null);
        editMenu.setDelegate(null);

        InfoControllerFactory.remove(this);
        ConnectionControllerFactory.remove(this);

        super.invalidate();
    }

    public enum BrowserTab {
        bookmarks,
        list,
        outline;

        public static BrowserTab byPosition(final int position) {
            return BrowserTab.values()[position];
        }
    }

    private enum BookmarkSwitchSegement {
        browser {
            @Override
            public NSImage image() {
                final NSImage image = IconCacheFactory.<NSImage>get().iconNamed(String.format("%s.tiff", "outline"), 16);
                image.setTemplate(true);
                return image;
            }
        },
        bookmarks,
        history {
            @Override
            public NSImage image() {
                return IconCacheFactory.<NSImage>get().iconNamed("history", 16);
            }
        },
        rendezvous {
            @Override
            public NSImage image() {
                return IconCacheFactory.<NSImage>get().iconNamed("bonjour", 16);
            }
        };

        public static BookmarkSwitchSegement byPosition(final int position) {
            return BookmarkSwitchSegement.values()[position];
        }

        public NSImage image() {
            return IconCacheFactory.<NSImage>get().iconNamed(String.format("%s.tiff", name()), 16);
        }
    }

    public enum BrowserSwitchSegement {
        list,
        outline;

        public static BrowserSwitchSegement byPosition(final int position) {
            return BrowserSwitchSegement.values()[position];
        }

        public NSImage image() {
            final NSImage image = IconCacheFactory.<NSImage>get().iconNamed(String.format("%s.tiff", name()), 16);
            image.setTemplate(true);
            return image;
        }
    }

    private enum NavigationSegment {
        back(0),
        forward(1),
        up(0);

        private final int position;

        NavigationSegment(final int position) {
            this.position = position;
        }

        public static NavigationSegment byPosition(final int position) {
            return NavigationSegment.values()[position];
        }

        public int position() {
            return position;
        }
    }

    private abstract class AbstractBrowserOutlineViewDelegate extends AbstractBrowserTableDelegate
            implements NSOutlineView.Delegate {

        protected AbstractBrowserOutlineViewDelegate(final NSTableColumn selectedColumn) {
            super(selectedColumn);
        }

        @Action
        public String outlineView_toolTipForCell_rect_tableColumn_item_mouseLocation(NSOutlineView t, NSCell cell,
                                                                                     ID rect, NSTableColumn c,
                                                                                     NSObject item, NSPoint mouseLocation) {
            return this.tooltip(cache.lookup(new NSObjectPathReference(item)), BrowserColumn.valueOf(c.identifier()));
        }

        @Action
        public String outlineView_typeSelectStringForTableColumn_item(final NSOutlineView view,
                                                                      final NSTableColumn tableColumn,
                                                                      final NSObject item) {
            if(tableColumn.identifier().equals(BrowserColumn.filename.name())) {
                return browserOutlineModel.outlineView_objectValueForTableColumn_byItem(view, tableColumn, item).toString();
            }
            return null;
        }

        @Override
        protected void setBrowserColumnSortingIndicator(NSImage image, String columnIdentifier) {
            browserOutlineView.setIndicatorImage_inTableColumn(image,
                    browserOutlineView.tableColumnWithIdentifier(columnIdentifier));
        }

        @Override
        protected Path pathAtRow(final int row) {
            if(row < browserOutlineView.numberOfRows().intValue()) {
                return cache.lookup(new NSObjectPathReference(browserOutlineView.itemAtRow(new NSInteger(row))));
            }
            log.warn("No item at row {}", row);
            return null;
        }
    }

    private abstract class AbstractBrowserListViewDelegate<E> extends AbstractBrowserTableDelegate
            implements NSTableView.Delegate {

        protected AbstractBrowserListViewDelegate(final NSTableColumn selectedColumn) {
            super(selectedColumn);
        }

        public String tableView_toolTipForCell_rect_tableColumn_row_mouseLocation(NSTableView t, NSCell cell,
                                                                                  ID rect, NSTableColumn c,
                                                                                  NSInteger row, NSPoint mouseLocation) {
            return this.tooltip(browserListModel.get(workdir).get(row.intValue()), BrowserColumn.valueOf(c.identifier()));
        }

        @Override
        protected void setBrowserColumnSortingIndicator(NSImage image, String columnIdentifier) {
            browserListView.setIndicatorImage_inTableColumn(image,
                    browserListView.tableColumnWithIdentifier(columnIdentifier));
        }

        public String tableView_typeSelectStringForTableColumn_row(final NSTableView view,
                                                                   final NSTableColumn tableColumn,
                                                                   final NSInteger row) {
            if(tableColumn.identifier().equals(BrowserColumn.filename.name())) {
                return browserListModel.tableView_objectValueForTableColumn_row(view, tableColumn, row).toString();
            }
            return null;
        }

        @Override
        protected Path pathAtRow(int row) {
            final AttributedList<Path> children = browserListModel.get(workdir());
            if(row < children.size()) {
                return children.get(row);
            }
            log.warn("No item at row {}", row);
            return null;
        }
    }

    public abstract class AbstractBrowserTableDelegate extends AbstractPathTableDelegate {

        private static final double kSwipeGestureLeft = 1.000000;
        private static final double kSwipeGestureRight = -1.000000;
        private static final double kSwipeGestureUp = 1.000000;
        private static final double kSwipeGestureDown = -1.000000;

        protected AbstractBrowserTableDelegate(final NSTableColumn selectedColumn) {
            super(selectedColumn);
        }

        @Override
        public Comparator<Path> getSortingComparator() {
            if(BrowserColumn.tags.name().equals(this.selectedColumnIdentifier())) {
                return new TagsComparator(pool.getFeature(Tags.class), this.isSortedAscending());
            }
            return super.getSortingComparator();
        }

        @Override
        public boolean isColumnRowEditable(final NSTableColumn column, final NSInteger row) {
            if(preferences.getBoolean("browser.editable")) {
                if(column.identifier().equals(BrowserColumn.filename.name())) {
                    final Path file = this.pathAtRow(row.intValue());
                    if(null == file) {
                        return false;
                    }
                    return pool.getFeature(Move.class).isSupported(file, Optional.empty());
                }
            }
            return false;
        }

        @Override
        public void tableRowDoubleClicked(final ID sender) {
            BrowserController.this.insideButtonClicked(sender);
        }

        @Action
        public void spaceKeyPressed(final ID sender) {
            quicklookButtonClicked(sender);
        }

        @Override
        public void deleteKeyPressed(final ID sender) {
            BrowserController.this.deleteFileButtonClicked(sender);
        }

        @Override
        public void tableColumnClicked(final NSTableView view, final NSTableColumn tableColumn) {
            if(this.selectedColumnIdentifier().equals(tableColumn.identifier())) {
                this.setSortedAscending(!this.isSortedAscending());
            }
            else {
                // Remove sorting indicator on previously selected column
                this.setBrowserColumnSortingIndicator(null, this.selectedColumnIdentifier());
                // Set the newly selected column
                this.setSelectedColumn(tableColumn);
                // Update the default value
                preferences.setProperty("browser.sort.column", this.selectedColumnIdentifier());
            }
            this.setBrowserColumnSortingIndicator(
                    this.isSortedAscending() ?
                            IconCacheFactory.<NSImage>get().iconNamed("NSAscendingSortIndicator") :
                            IconCacheFactory.<NSImage>get().iconNamed("NSDescendingSortIndicator"),
                    tableColumn.identifier()
            );
            reload();
        }

        @Override
        public void selectionDidChange(final NSNotification notification) {
            invalidateSelection();
            if(quicklook.isOpen()) {
                updateQuickLookSelection(getSelectedPaths());
            }
            if(preferences.getBoolean("browser.info.inspector")) {
                InfoController c = InfoControllerFactory.get(BrowserController.this);
                if(null != c) {
                    // Currently open info panel
                    c.setFiles(getSelectedPaths());
                }
            }
        }

        protected abstract Path pathAtRow(int row);

        protected abstract void setBrowserColumnSortingIndicator(NSImage image, String columnIdentifier);

        /**
         * Available in Mac OS X v10.6 and later.
         *
         * @param event Swipe event
         */
        @Action
        public void swipeWithEvent(NSEvent event) {
            if(event.deltaX().doubleValue() == kSwipeGestureLeft) {
                BrowserController.this.backButtonClicked(event.id());
            }
            else if(event.deltaX().doubleValue() == kSwipeGestureRight) {
                BrowserController.this.forwardButtonClicked(event.id());
            }
            else if(event.deltaY().doubleValue() == kSwipeGestureUp) {
                NSInteger row = getSelectedBrowserView().selectedRow();
                NSInteger next;
                if(-1 == row.intValue()) {
                    // No current selection
                    next = new NSInteger(0);
                }
                else {
                    next = new NSInteger(row.longValue() - 1);
                }
                BrowserController.this.getSelectedBrowserView().selectRowIndexes(
                        NSIndexSet.indexSetWithIndex(next), false);
                invalidateSelection();
            }
            else if(event.deltaY().doubleValue() == kSwipeGestureDown) {
                NSInteger row = getSelectedBrowserView().selectedRow();
                NSInteger next;
                if(-1 == row.intValue()) {
                    // No current selection
                    next = new NSInteger(0);
                }
                else {
                    next = new NSInteger(row.longValue() + 1);
                }
                BrowserController.this.getSelectedBrowserView().selectRowIndexes(
                        NSIndexSet.indexSetWithIndex(next), false);
                invalidateSelection();
            }
        }
    }
}
