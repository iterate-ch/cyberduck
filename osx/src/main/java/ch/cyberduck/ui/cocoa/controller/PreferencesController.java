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

import ch.cyberduck.binding.Action;
import ch.cyberduck.binding.FoundationFactory;
import ch.cyberduck.binding.Outlet;
import ch.cyberduck.binding.ProxyController;
import ch.cyberduck.binding.SheetCallback;
import ch.cyberduck.binding.ToolbarWindowController;
import ch.cyberduck.core.*;
import ch.cyberduck.core.editor.EditorFactory;
import ch.cyberduck.core.features.Location;
import ch.cyberduck.core.formatter.SizeFormatterFactory;
import ch.cyberduck.core.googlestorage.GoogleStorageAccessControlListFeature;
import ch.cyberduck.core.googlestorage.GoogleStorageProtocol;
import ch.cyberduck.core.kms.KMSEncryptionFeature;
import ch.cyberduck.core.local.Application;
import ch.cyberduck.core.local.ApplicationFinder;
import ch.cyberduck.core.local.ApplicationFinderFactory;
import ch.cyberduck.core.local.FilesystemBookmarkResolverFactory;
import ch.cyberduck.core.local.RevealServiceFactory;
import ch.cyberduck.core.preferences.LogDirectoryFinderFactory;
import ch.cyberduck.core.preferences.Preferences;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.core.preferences.PreferencesReader;
import ch.cyberduck.core.proxy.ProxyConfigurationFactory;
import ch.cyberduck.core.resources.IconCacheFactory;
import ch.cyberduck.core.s3.S3AccessControlListFeature;
import ch.cyberduck.core.s3.S3EncryptionFeature;
import ch.cyberduck.core.threading.DefaultMainAction;
import ch.cyberduck.core.threading.WindowMainAction;
import ch.cyberduck.core.transfer.TransferAction;
import ch.cyberduck.core.updater.PeriodicUpdateChecker;
import ch.cyberduck.core.updater.PeriodicUpdateCheckerFactory;
import ch.cyberduck.core.urlhandler.SchemeHandlerFactory;
import ch.cyberduck.ui.cocoa.view.BookmarkCell;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.core.LoggerContext;
import org.rococoa.Foundation;
import org.rococoa.ID;
import org.rococoa.Rococoa;
import org.rococoa.Selector;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.appkit.*;
import org.rococoa.cocoa.foundation.NSDictionary;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSNotification;
import org.rococoa.cocoa.foundation.NSNotificationCenter;
import org.rococoa.cocoa.foundation.NSObject;
import org.rococoa.cocoa.foundation.NSRange;
import org.rococoa.cocoa.foundation.NSSize;
import org.rococoa.cocoa.foundation.NSString;
import org.rococoa.cocoa.foundation.NSUInteger;
import org.rococoa.cocoa.foundation.NSURL;

import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public class PreferencesController extends ToolbarWindowController {
    private static final Logger log = LogManager.getLogger(PreferencesController.class);

    private final NSNotificationCenter notificationCenter
            = NSNotificationCenter.defaultCenter();

    private final Preferences preferences
            = PreferencesFactory.get();

    private final PeriodicUpdateChecker updater
            = PeriodicUpdateCheckerFactory.get(this);

    private final ConnectionTimeout connectionTimeoutPreferences
            = ConnectionTimeoutFactory.get();

    private final ProfilesPreferencesController profilesPanelController;

    public PreferencesController() {
        profilesPanelController = new ProfilesPreferencesController();
    }

    @Override
    protected String getBundleName() {
        return "Preferences";
    }

    @Outlet
    protected NSView panelGeneral;
    @Outlet
    protected NSView panelEditor;
    @Outlet
    protected NSView panelBrowser;
    @Outlet
    protected NSView panelTransfer;
    @Outlet
    protected NSView panelFTP;
    @Outlet
    protected NSView panelSFTP;
    @Outlet
    protected NSView panelS3;
    @Outlet
    protected NSView panelGoogleStorage;
    @Outlet
    protected NSView panelBandwidth;
    @Outlet
    protected NSView panelAdvanced;
    @Outlet
    protected NSView panelUpdate;
    @Outlet
    protected NSView panelLanguage;
    @Outlet
    protected NSView panelCryptomator;

    public void setPanelUpdate(NSView v) {
        this.panelUpdate = v;
    }

    public void setPanelAdvanced(NSView v) {
        this.panelAdvanced = v;
    }

    public void setPanelBandwidth(NSView v) {
        this.panelBandwidth = v;
    }

    public void setPanelSFTP(NSView v) {
        this.panelSFTP = v;
    }

    public void setPanelFTP(NSView v) {
        this.panelFTP = v;
    }

    public void setPanelS3(NSView v) {
        this.panelS3 = v;
    }

    public void setPanelGoogleStorage(NSView v) {
        this.panelGoogleStorage = v;
    }

    public void setPanelTransfer(NSView v) {
        this.panelTransfer = v;
    }

    public void setPanelBrowser(NSView v) {
        this.panelBrowser = v;
    }

    public void setPanelGeneral(NSView v) {
        this.panelGeneral = v;
    }

    public void setPanelEditor(NSView v) {
        this.panelEditor = v;
    }

    public void setPanelLanguage(NSView v) {
        this.panelLanguage = v;
    }

    public void setPanelCryptomator(final NSView v) {
        this.panelCryptomator = v;
    }

    @Override
    protected Map<Label, NSView> getPanels() {
        final Map<Label, NSView> views = new LinkedHashMap<>();
        this.addPanel(views, new PreferencesLabel(PreferencesToolbarItem.general), panelGeneral);
        this.addPanel(views, new PreferencesLabel(PreferencesToolbarItem.browser), panelBrowser);
        this.addPanel(views, new PreferencesLabel(PreferencesToolbarItem.queue), panelTransfer);
        this.addPanel(views, new PreferencesLabel(PreferencesToolbarItem.editor), panelEditor);
        if(preferences.getBoolean(String.format("preferences.%s.enable", PreferencesToolbarItem.profiles.name()))) {
            profilesPanelController.loadBundle();
            this.addPanel(views, new PreferencesLabel(PreferencesToolbarItem.profiles), profilesPanelController.getPanel());
        }
        if(null != ProtocolFactory.get().forName(Protocol.Type.ftp.name())) {
            this.addPanel(views, new PreferencesLabel(PreferencesToolbarItem.ftp), panelFTP);
        }
        if(null != ProtocolFactory.get().forName(Protocol.Type.sftp.name())) {
            this.addPanel(views, new PreferencesLabel(PreferencesToolbarItem.sftp), panelSFTP);
        }
        if(null != ProtocolFactory.get().forName(Protocol.Type.s3.name())) {
            this.addPanel(views, new PreferencesLabel(PreferencesToolbarItem.s3), panelS3);
        }
        if(null != ProtocolFactory.get().forName(Protocol.Type.googlestorage.name())) {
            this.addPanel(views, new PreferencesLabel(PreferencesToolbarItem.googlestorage), panelGoogleStorage);
        }
        this.addPanel(views, new PreferencesLabel(PreferencesToolbarItem.bandwidth), panelBandwidth);
        this.addPanel(views, new PreferencesLabel(PreferencesToolbarItem.connection), panelAdvanced);
        if(preferences.getBoolean("cryptomator.enable")) {
            this.addPanel(views, new PreferencesLabel(PreferencesToolbarItem.cryptomator), panelCryptomator);
        }
        if(updater.hasUpdatePrivileges()) {
            this.addPanel(views, new PreferencesLabel(PreferencesToolbarItem.update), panelUpdate);
        }
        this.addPanel(views, new PreferencesLabel(PreferencesToolbarItem.language), panelLanguage);
        return views;
    }

    protected void addPanel(final Map<Label, NSView> views, final Label label, final NSView panel) {
        if(preferences.getBoolean(String.format("preferences.%s.enable", label.identifier))) {
            views.put(label, panel);
        }
    }

    protected static class PreferencesLabel extends Label {
        public PreferencesLabel(final PreferencesToolbarItem item) {
            super(item.name(), item.label(), item.image());
        }
    }

    protected enum PreferencesToolbarItem {
        general,
        browser,
        queue {
            @Override
            public String label() {
                return LocaleFactory.localizedString("Transfers", "Preferences");
            }
        },
        editor {
            @Override
            public String label() {
                return LocaleFactory.localizedString("Editor", "Preferences");
            }
        },
        ftp {
            @Override
            public String label() {
                return LocaleFactory.localizedString(StringUtils.upperCase(this.name()), "Preferences");
            }
        },
        sftp {
            @Override
            public String label() {
                return LocaleFactory.localizedString(StringUtils.upperCase(this.name()), "Preferences");
            }
        },
        s3 {
            @Override
            public String label() {
                return LocaleFactory.localizedString(StringUtils.upperCase(this.name()), "Preferences");
            }
        },
        googlestorage {
            @Override
            public String label() {
                return LocaleFactory.localizedString(new GoogleStorageProtocol().getName(), "Preferences");
            }
        },
        bandwidth,
        connection,
        cryptomator,
        update,
        language,
        profiles {
            @Override
            public String label() {
                return LocaleFactory.localizedString(StringUtils.capitalize(this.name()), "Profiles");
            }
        };

        public String label() {
            return LocaleFactory.localizedString(StringUtils.capitalize(this.name()), "Preferences");
        }

        public String image() {
            return String.format("preferences-%s.pdf", this.name());
        }
    }

    @Override
    protected void initializePanel(final String identifier) {
        PreferencesToolbarItem item;
        try {
            item = PreferencesToolbarItem.valueOf(identifier);
        }
        catch(IllegalArgumentException e) {
            item = PreferencesToolbarItem.general;
        }
        switch(item) {
            case general:
                break;
            case queue:
                this.chmodDownloadTypePopupChanged(this.chmodDownloadTypePopup);
                this.chmodUploadTypePopupChanged(this.chmodUploadTypePopup);
                break;
            case editor:
                this.updateEditorCombobox();
                break;
            case ftp:
                this.configureDefaultProtocolHandlerCombobox(this.defaultFTPHandlerCombobox, Scheme.ftp);
                break;
            case sftp:
                this.configureDefaultProtocolHandlerCombobox(this.defaultSFTPHandlerCombobox, Scheme.sftp);
                break;
            case profiles:
                profilesPanelController.load(this);
                break;
        }
    }

    @Override
    public void invalidate() {
        BookmarkCollection.defaultCollection().removeListener(bookmarkCollectionListener);
        super.invalidate();
    }

    @Override
    public void setWindow(final NSWindow window) {
        window.setExcludedFromWindowsMenu(true);
        if(window.respondsToSelector(Foundation.selector("setToolbarStyle:"))) {
            window.setToolbarStyle(new NSInteger(NSWindowToolbarStyle.NSWindowToolbarStylePreference));
        }
        window.setContentMinSize(new NSSize(600d, 200d));
        super.setWindow(window);
    }

    @Override
    public String windowFrameName() {
        return "Preferences";
    }

    @Override
    public void awakeFromNib() {
        this.window.center();

        super.awakeFromNib();
    }

    // ----------------------------------------------------------
    // Outlets
    // ----------------------------------------------------------

    @Outlet
    private NSPopUpButton editorCombobox;

    public void setEditorCombobox(NSPopUpButton b) {
        this.editorCombobox = b;
        this.editorCombobox.setAutoenablesItems(false);
    }

    private void updateEditorCombobox() {
        editorCombobox.removeAllItems();
        for(Application editor : EditorFactory.instance().getEditors()) {
            editorCombobox.addItemWithTitle(editor.getName());
            editorCombobox.lastItem().setRepresentedObject(NSString.stringWithString(editor.getIdentifier()).id());
            final boolean enabled = ApplicationFinderFactory.get().isInstalled(editor);
            editorCombobox.lastItem().setEnabled(enabled);
            if(enabled) {
                editorCombobox.lastItem().setImage(
                        IconCacheFactory.<NSImage>get().applicationIcon(editor, 16));
            }
            if(editor.equals(EditorFactory.getDefaultEditor())) {
                editorCombobox.selectItem(editorCombobox.lastItem());
            }
        }
        editorCombobox.setTarget(this.id());
        editorCombobox.setAction(Foundation.selector("editorComboboxClicked:"));
        editorCombobox.menu().addItem(NSMenuItem.separatorItem());
        editorCombobox.addItemWithTitle(String.format("%s…", LocaleFactory.localizedString("Choose")));
    }

    @Outlet
    private NSOpenPanel editorPathPanel;
    private final ProxyController editorPathPanelDelegate = new EditorOpenPanelDelegate();

    @Action
    public void editorComboboxClicked(NSPopUpButton sender) {
        if(null == sender.selectedItem().representedObject()) {
            editorPathPanel = NSOpenPanel.openPanel();
            editorPathPanel.setDelegate(editorPathPanelDelegate.id());
            editorPathPanel.setAllowsMultipleSelection(false);
            editorPathPanel.setCanCreateDirectories(false);
            editorPathPanel.beginSheetForDirectory_file_modalForWindow_modalDelegate_didEndSelector_contextInfo("/Applications", null, this.window, this.id(), Foundation.selector("editorPathPanelDidEnd:returnCode:contextInfo:"), null);
        }
        else {
            preferences.setProperty("editor.bundleIdentifier", Objects.toString(sender.selectedItem().representedObject(), null));
            for(BrowserController controller : MainController.getBrowsers()) {
                controller.validateToolbar();
            }
        }
    }

    private static class EditorOpenPanelDelegate extends ProxyController {
        public boolean panel_shouldShowFilename(ID panel, String path) {
            final Local f = LocalFactory.get(path);
            if(f.isDirectory()) {
                return true;
            }
            final String extension = f.getExtension();
            if(StringUtils.isEmpty(extension)) {
                return false;
            }
            return extension.equals("app");
        }
    }

    public void editorPathPanelDidEnd_returnCode_contextInfo(NSOpenPanel sheet, int returncode, ID contextInfo) {
        if(returncode == SheetCallback.DEFAULT_OPTION) {
            NSObject selected = sheet.URLs().lastObject();
            if(selected != null) {
                final String path = LocalFactory.get(Rococoa.cast(selected, NSURL.class).path()).getAbsolute();
                final ApplicationFinder finder = ApplicationFinderFactory.get();
                final Application application = finder.getDescription(path);
                if(finder.isInstalled(application)) {
                    preferences.setProperty("editor.bundleIdentifier", application.getIdentifier());
                    for(BrowserController controller : MainController.getBrowsers()) {
                        controller.validateToolbar();
                    }
                }
                else {
                    log.error("Loading bundle {} failed", path);
                }
            }
        }
        this.updateEditorCombobox();
    }

    @Outlet
    private NSButton defaultEditorCheckbox;

    public void setDefaultEditorCheckbox(NSButton b) {
        this.defaultEditorCheckbox = b;
        this.defaultEditorCheckbox.setTarget(this.id());
        this.defaultEditorCheckbox.setAction(Foundation.selector("defaultEditorCheckboxClicked:"));
        this.defaultEditorCheckbox.setState(new NSInteger(preferences.getBoolean("editor.alwaysUseDefault") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    public void defaultEditorCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("editor.alwaysUseDefault", enabled);
    }

    @Outlet
    private NSButton editorVersioningCheckbox;

    public void setEditorVersioningCheckbox(final NSButton b) {
        this.editorVersioningCheckbox = b;
        this.editorVersioningCheckbox.setTarget(this.id());
        this.editorVersioningCheckbox.setAction(Foundation.selector("editorVersioningCheckboxClicked:"));
        this.editorVersioningCheckbox.setState(new NSInteger(preferences.getBoolean("editor.upload.file.versioning") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    public void editorVersioningCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("editor.upload.file.versioning", enabled);
    }

    @Outlet
    private NSPopUpButton bookmarkSizePopup;

    public void setBookmarkSizePopup(NSPopUpButton b) {
        this.bookmarkSizePopup = b;
        this.bookmarkSizePopup.setTarget(this.id());
        this.bookmarkSizePopup.setAction(Foundation.selector("bookmarkSizePopupClicked:"));
        final int size = preferences.getInteger("bookmark.icon.size");
        for(int i = 0; i < this.bookmarkSizePopup.numberOfItems().intValue(); i++) {
            this.bookmarkSizePopup.itemAtIndex(new NSInteger(i)).setState(new NSInteger(AppKitConstants.NSControlStateValueOff));
        }
        if(BookmarkCell.SMALL_BOOKMARK_SIZE == size) {
            this.bookmarkSizePopup.selectItemAtIndex(new NSInteger(0));
        }
        if(BookmarkCell.MEDIUM_BOOKMARK_SIZE == size) {
            this.bookmarkSizePopup.selectItemAtIndex(new NSInteger(1));
        }
        if(BookmarkCell.LARGE_BOOKMARK_SIZE == size) {
            this.bookmarkSizePopup.selectItemAtIndex(new NSInteger(2));
        }
    }

    @Action
    public void bookmarkSizePopupClicked(NSPopUpButton sender) {
        if(sender.indexOfSelectedItem().intValue() == 0) {
            preferences.setProperty("bookmark.icon.size", BookmarkCell.SMALL_BOOKMARK_SIZE);
            preferences.setProperty("bookmark.menu.icon.size", BookmarkCell.SMALL_BOOKMARK_SIZE);
        }
        if(sender.indexOfSelectedItem().intValue() == 1) {
            preferences.setProperty("bookmark.icon.size", BookmarkCell.MEDIUM_BOOKMARK_SIZE);
            preferences.setProperty("bookmark.menu.icon.size", BookmarkCell.MEDIUM_BOOKMARK_SIZE);
        }
        if(sender.indexOfSelectedItem().intValue() == 2) {
            preferences.setProperty("bookmark.icon.size", BookmarkCell.LARGE_BOOKMARK_SIZE);
            preferences.setProperty("bookmark.menu.icon.size", BookmarkCell.LARGE_BOOKMARK_SIZE);
        }
        BrowserController.updateBookmarkTableRowHeight();
    }

    @Outlet
    private NSButton openUntitledBrowserCheckbox;

    public void setOpenUntitledBrowserCheckbox(NSButton b) {
        this.openUntitledBrowserCheckbox = b;
        this.openUntitledBrowserCheckbox.setTarget(this.id());
        this.openUntitledBrowserCheckbox.setAction(Foundation.selector("openUntitledBrowserCheckboxClicked:"));
        this.openUntitledBrowserCheckbox.setState(new NSInteger(preferences.getBoolean("browser.open.untitled") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void openUntitledBrowserCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("browser.open.untitled", enabled);
    }

    @Outlet
    private NSButton browserSerializeCheckbox;

    public void setBrowserSerializeCheckbox(NSButton b) {
        this.browserSerializeCheckbox = b;
        this.browserSerializeCheckbox.setTarget(this.id());
        this.browserSerializeCheckbox.setAction(Foundation.selector("browserSerializeCheckboxClicked:"));
        this.browserSerializeCheckbox.setState(new NSInteger(preferences.getBoolean("browser.serialize") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void browserSerializeCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("browser.serialize", enabled);
    }

    @Outlet
    private NSPopUpButton defaultBookmarkCombobox;

    private final CollectionListener<Host> bookmarkCollectionListener = new AbstractCollectionListener<Host>() {
        @Override
        public void collectionItemAdded(final Host bookmark) {
            invoke(new WindowMainAction(PreferencesController.this) {
                @Override
                public void run() {
                    defaultBookmarkCombobox.addItemWithTitle(BookmarkNameProvider.toString(bookmark));
                    defaultBookmarkCombobox.lastItem().setImage(IconCacheFactory.<NSImage>get().iconNamed("cyberduck-document.icns", 16));
                    defaultBookmarkCombobox.lastItem().setRepresentedObject(NSString.stringWithString(bookmark.getUuid()).id());
                }
            });
        }

        @Override
        public void collectionItemRemoved(final Host bookmark) {
            invoke(new WindowMainAction(PreferencesController.this) {
                @Override
                public void run() {
                    String selected = Objects.toString(defaultBookmarkCombobox.selectedItem().representedObject(), null);
                    if(StringUtils.isNotEmpty(selected)) {
                        if(selected.equals(bookmark.getUuid())) {
                            preferences.deleteProperty("browser.open.bookmark.default");
                        }
                    }
                    NSInteger i = defaultBookmarkCombobox.menu().indexOfItemWithRepresentedObject(NSString.stringWithString(bookmark.getUuid()).id());
                    if(i.intValue() == -1) {
                        return;
                    }
                    defaultBookmarkCombobox.removeItemAtIndex(i);
                }
            });
        }
    };

    public void setDefaultBookmarkCombobox(NSPopUpButton b) {
        this.defaultBookmarkCombobox = b;
        this.defaultBookmarkCombobox.setToolTip(LocaleFactory.localizedString("Bookmarks", "Preferences"));
        this.defaultBookmarkCombobox.removeAllItems();
        this.defaultBookmarkCombobox.addItemWithTitle(LocaleFactory.localizedString("None"));
        this.defaultBookmarkCombobox.selectItem(this.defaultBookmarkCombobox.lastItem());
        this.defaultBookmarkCombobox.menu().addItem(NSMenuItem.separatorItem());
        for(Host bookmark : BookmarkCollection.defaultCollection()) {
            this.defaultBookmarkCombobox.addItemWithTitle(BookmarkNameProvider.toString(bookmark));
            this.defaultBookmarkCombobox.lastItem().setImage(
                    IconCacheFactory.<NSImage>get().iconNamed(bookmark.getProtocol().icon(), 16));
            this.defaultBookmarkCombobox.lastItem().setRepresentedObject(NSString.stringWithString(bookmark.getUuid()).id());
            if(bookmark.getUuid().equals(preferences.getProperty("browser.open.bookmark.default"))) {
                this.defaultBookmarkCombobox.selectItem(this.defaultBookmarkCombobox.lastItem());
            }
        }
        BookmarkCollection.defaultCollection().addListener(bookmarkCollectionListener);
        this.defaultBookmarkCombobox.setTarget(this.id());
        final Selector action = Foundation.selector("defaultBookmarkComboboxClicked:");
        this.defaultBookmarkCombobox.setAction(action);
    }

    @Action
    public void defaultBookmarkComboboxClicked(NSPopUpButton sender) {
        final String selected = Objects.toString(sender.selectedItem().representedObject(), null);
        if(null == selected) {
            preferences.deleteProperty("browser.open.bookmark.default");
        }
        preferences.setProperty("browser.open.bookmark.default", selected);
    }

    @Outlet
    private NSPopUpButton encodingCombobox;

    public void setEncodingCombobox(NSPopUpButton b) {
        this.encodingCombobox = b;
        this.encodingCombobox.setTarget(this.id());
        this.encodingCombobox.setAction(Foundation.selector("encodingComboboxClicked:"));
        this.encodingCombobox.removeAllItems();
        this.encodingCombobox.addItemsWithTitles(FoundationFactory.array(new DefaultCharsetProvider().availableCharsets()));
        this.encodingCombobox.selectItemWithTitle(preferences.getProperty("browser.charset.encoding"));
    }

    @Action
    public void encodingComboboxClicked(NSPopUpButton sender) {
        preferences.setProperty("browser.charset.encoding", sender.titleOfSelectedItem());
    }

    @Outlet
    private NSButton connectionRetryCheckbox;

    public void setConnectionRetryCheckbox(NSButton b) {
        this.connectionRetryCheckbox = b;
        this.connectionRetryCheckbox.setTarget(this.id());
        this.connectionRetryCheckbox.setAction(Foundation.selector("connectionRetryCheckboxClicked:"));
        this.connectionRetryCheckbox.setState(new NSInteger(preferences.getInteger("connection.retry") > 0 ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void connectionRetryCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("connection.retry", enabled ? 1 : 0);
        connectionRetryNumberStepper.setEnabled(enabled);
        connectionRetryNumberField.setIntValue(enabled ? 1 : 0);
        connectionRetryDelayStepper.setEnabled(enabled);
    }

    @Outlet
    private NSTextField connectionTimeoutField;

    public void setConnectionTimeoutField(NSTextField b) {
        this.connectionTimeoutField = b;
        this.connectionTimeoutField.setIntValue(connectionTimeoutPreferences.getTimeout());
    }

    @Outlet
    private NSStepper connectionTimeoutStepper;

    public void setConnectionTimeoutStepper(NSStepper b) {
        this.connectionTimeoutStepper = b;
        this.connectionTimeoutStepper.setTarget(this.id());
        this.connectionTimeoutStepper.setAction(Foundation.selector("connectionTimeoutStepperClicked:"));
        this.connectionTimeoutStepper.setMinValue(preferences.getInteger("connection.timeout.min.seconds"));
        this.connectionTimeoutStepper.setMaxValue(preferences.getInteger("connection.timeout.max.seconds"));
        this.connectionTimeoutStepper.setIntValue(connectionTimeoutPreferences.getTimeout());
    }

    @Action
    public void connectionTimeoutStepperClicked(final NSStepper sender) {
        connectionTimeoutPreferences.setTimeout(sender.intValue());
        connectionTimeoutField.setIntValue(connectionTimeoutPreferences.getTimeout());
    }

    @Outlet
    private NSTextField connectionRetryNumberField;

    public void setConnectionRetryNumberField(NSTextField b) {
        this.connectionRetryNumberField = b;
        this.connectionRetryNumberField.setIntValue(preferences.getInteger("connection.retry"));
    }

    @Outlet
    private NSStepper connectionRetryNumberStepper;

    public void setConnectionRetryNumberStepper(NSStepper b) {
        this.connectionRetryNumberStepper = b;
        this.connectionRetryNumberStepper.setTarget(this.id());
        this.connectionRetryNumberStepper.setAction(Foundation.selector("connectionRetryNumberStepperClicked:"));
        this.connectionRetryNumberStepper.setIntValue(preferences.getInteger("connection.retry"));
        this.connectionRetryNumberStepper.setMinValue(1);
        this.connectionRetryNumberStepper.setMaxValue(preferences.getInteger("connection.retry.max"));
    }

    @Action
    public void connectionRetryNumberStepperClicked(final NSStepper sender) {
        preferences.setProperty("connection.retry", sender.intValue());
        connectionRetryNumberField.setIntValue(sender.intValue());
    }

    @Outlet
    private NSTextField connectionRetryDelayField;

    public void setConnectionRetryDelayField(NSTextField b) {
        this.connectionRetryDelayField = b;
        this.connectionRetryDelayField.setIntValue(preferences.getInteger("connection.retry.delay"));
    }

    @Outlet
    private NSStepper connectionRetryDelayStepper;

    public void setConnectionRetryDelayStepper(NSStepper b) {
        this.connectionRetryDelayStepper = b;
        this.connectionRetryDelayStepper.setTarget(this.id());
        this.connectionRetryDelayStepper.setAction(Foundation.selector("connectionRetryDelayStepperClicked:"));
        this.connectionRetryDelayStepper.setIntValue(preferences.getInteger("connection.retry.delay"));
    }

    @Action
    public void connectionRetryDelayStepperClicked(final NSStepper sender) {
        preferences.setProperty("connection.retry.delay", sender.intValue());
        connectionRetryDelayField.setIntValue(sender.intValue());
    }

    @Outlet
    private NSPopUpButton chmodUploadTypePopup;

    public void setChmodUploadTypePopup(NSPopUpButton b) {
        this.chmodUploadTypePopup = b;
        this.chmodUploadTypePopup.selectItemAtIndex(new NSInteger(0));
        this.chmodUploadTypePopup.setTarget(this.id());
        this.chmodUploadTypePopup.setAction(Foundation.selector("chmodUploadTypePopupChanged:"));
    }

    @Action
    public void chmodUploadTypePopupChanged(NSPopUpButton sender) {
        Permission p = null;
        if(sender.selectedItem().tag().intValue() == 0) {
            p = new StaticPermission(preferences.getInteger("queue.upload.permissions.file.default"));
        }
        if(sender.selectedItem().tag().intValue() == 1) {
            p = new StaticPermission(preferences.getInteger("queue.upload.permissions.folder.default"));
        }
        if(null == p) {
            log.error("No selected item for:{}", sender);
            return;
        }
        Permission.Action ownerPerm = p.getUser();
        Permission.Action groupPerm = p.getGroup();
        Permission.Action otherPerm = p.getOther();

        uownerr.setState(new NSInteger(ownerPerm.implies(Permission.Action.read) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        uownerw.setState(new NSInteger(ownerPerm.implies(Permission.Action.write) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        uownerx.setState(new NSInteger(ownerPerm.implies(Permission.Action.execute) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));

        ugroupr.setState(new NSInteger(groupPerm.implies(Permission.Action.read) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        ugroupw.setState(new NSInteger(groupPerm.implies(Permission.Action.write) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        ugroupx.setState(new NSInteger(groupPerm.implies(Permission.Action.execute) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));

        uotherr.setState(new NSInteger(otherPerm.implies(Permission.Action.read) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        uotherw.setState(new NSInteger(otherPerm.implies(Permission.Action.write) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        uotherx.setState(new NSInteger(otherPerm.implies(Permission.Action.execute) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Outlet
    private NSPopUpButton chmodDownloadTypePopup;

    public void setChmodDownloadTypePopup(NSPopUpButton b) {
        this.chmodDownloadTypePopup = b;
        this.chmodDownloadTypePopup.selectItemAtIndex(new NSInteger(0));
        this.chmodDownloadTypePopup.setTarget(this.id());
        this.chmodDownloadTypePopup.setAction(Foundation.selector("chmodDownloadTypePopupChanged:"));
    }

    @Action
    public void chmodDownloadTypePopupChanged(NSPopUpButton sender) {
        Permission p = null;
        if(sender.selectedItem().tag().intValue() == 0) {
            p = new StaticPermission(preferences.getInteger("queue.download.permissions.file.default"));
        }
        if(sender.selectedItem().tag().intValue() == 1) {
            p = new StaticPermission(preferences.getInteger("queue.download.permissions.folder.default"));
        }
        if(null == p) {
            log.error("No selected item for:{}", sender);
            return;
        }
        Permission.Action ownerPerm = p.getUser();
        Permission.Action groupPerm = p.getGroup();
        Permission.Action otherPerm = p.getOther();

        downerr.setState(new NSInteger(ownerPerm.implies(Permission.Action.read) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        downerw.setState(new NSInteger(ownerPerm.implies(Permission.Action.write) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        downerx.setState(new NSInteger(ownerPerm.implies(Permission.Action.execute) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));

        dgroupr.setState(new NSInteger(groupPerm.implies(Permission.Action.read) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        dgroupw.setState(new NSInteger(groupPerm.implies(Permission.Action.write) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        dgroupx.setState(new NSInteger(groupPerm.implies(Permission.Action.execute) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));

        dotherr.setState(new NSInteger(otherPerm.implies(Permission.Action.read) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        dotherw.setState(new NSInteger(otherPerm.implies(Permission.Action.write) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        dotherx.setState(new NSInteger(otherPerm.implies(Permission.Action.execute) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Outlet
    private NSButton chmodUploadCheckbox;

    public void setChmodUploadCheckbox(NSButton b) {
        this.chmodUploadCheckbox = b;
        this.chmodUploadCheckbox.setTarget(this.id());
        this.chmodUploadCheckbox.setAction(Foundation.selector("chmodUploadCheckboxClicked:"));
        this.chmodUploadCheckbox.setState(new NSInteger(preferences.getBoolean("queue.upload.permissions.change") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void chmodUploadCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.upload.permissions.change", enabled);
        this.chmodUploadDefaultCheckbox.setEnabled(enabled);
        this.chmodUploadCustomCheckbox.setEnabled(enabled);
        boolean chmodUploadDefaultChecked = this.chmodUploadDefaultCheckbox.state().intValue() == AppKitConstants.NSControlStateValueOn;
        this.uownerr.setEnabled(enabled && chmodUploadDefaultChecked);
        this.uownerw.setEnabled(enabled && chmodUploadDefaultChecked);
        this.uownerx.setEnabled(enabled && chmodUploadDefaultChecked);
        this.ugroupr.setEnabled(enabled && chmodUploadDefaultChecked);
        this.ugroupw.setEnabled(enabled && chmodUploadDefaultChecked);
        this.ugroupx.setEnabled(enabled && chmodUploadDefaultChecked);
        this.uotherr.setEnabled(enabled && chmodUploadDefaultChecked);
        this.uotherw.setEnabled(enabled && chmodUploadDefaultChecked);
        this.uotherx.setEnabled(enabled && chmodUploadDefaultChecked);
    }

    @Outlet
    private NSButton chmodUploadDefaultCheckbox;

    public void setChmodUploadDefaultCheckbox(NSButton b) {
        this.chmodUploadDefaultCheckbox = b;
        this.chmodUploadDefaultCheckbox.setTarget(this.id());
        this.chmodUploadDefaultCheckbox.setAction(Foundation.selector("chmodUploadDefaultCheckboxClicked:"));
        this.chmodUploadDefaultCheckbox.setState(new NSInteger(preferences.getBoolean("queue.upload.permissions.default") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        this.chmodUploadDefaultCheckbox.setEnabled(preferences.getBoolean("queue.upload.permissions.change"));
    }

    @Action
    public void chmodUploadDefaultCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.upload.permissions.default", enabled);
        this.uownerr.setEnabled(enabled);
        this.uownerw.setEnabled(enabled);
        this.uownerx.setEnabled(enabled);
        this.ugroupr.setEnabled(enabled);
        this.ugroupw.setEnabled(enabled);
        this.ugroupx.setEnabled(enabled);
        this.uotherr.setEnabled(enabled);
        this.uotherw.setEnabled(enabled);
        this.uotherx.setEnabled(enabled);
        this.chmodUploadCustomCheckbox.setState(new NSInteger(!enabled ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Outlet
    private NSButton chmodUploadCustomCheckbox;

    public void setChmodUploadCustomCheckbox(NSButton b) {
        this.chmodUploadCustomCheckbox = b;
        this.chmodUploadCustomCheckbox.setTarget(this.id());
        this.chmodUploadCustomCheckbox.setAction(Foundation.selector("chmodUploadCustomCheckboxClicked:"));
        this.chmodUploadCustomCheckbox.setState(new NSInteger(!preferences.getBoolean("queue.upload.permissions.default") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        this.chmodUploadCustomCheckbox.setEnabled(preferences.getBoolean("queue.upload.permissions.change"));
    }

    @Action
    public void chmodUploadCustomCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.upload.permissions.default", !enabled);
        this.uownerr.setEnabled(!enabled);
        this.uownerw.setEnabled(!enabled);
        this.uownerx.setEnabled(!enabled);
        this.ugroupr.setEnabled(!enabled);
        this.ugroupw.setEnabled(!enabled);
        this.ugroupx.setEnabled(!enabled);
        this.uotherr.setEnabled(!enabled);
        this.uotherw.setEnabled(!enabled);
        this.uotherx.setEnabled(!enabled);
        this.chmodUploadDefaultCheckbox.setState(new NSInteger(!enabled ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Outlet
    private NSButton chmodDownloadCheckbox;

    public void setChmodDownloadCheckbox(NSButton b) {
        this.chmodDownloadCheckbox = b;
        this.chmodDownloadCheckbox.setTarget(this.id());
        this.chmodDownloadCheckbox.setAction(Foundation.selector("chmodDownloadCheckboxClicked:"));
        this.chmodDownloadCheckbox.setState(new NSInteger(preferences.getBoolean("queue.download.permissions.change") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void chmodDownloadCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.download.permissions.change", enabled);
        this.chmodDownloadDefaultCheckbox.setEnabled(enabled);
        this.chmodDownloadCustomCheckbox.setEnabled(enabled);
        boolean chmodDownloadDefaultChecked = this.chmodDownloadDefaultCheckbox.state().intValue() == AppKitConstants.NSControlStateValueOn;
        this.downerr.setEnabled(enabled && chmodDownloadDefaultChecked);
        this.downerw.setEnabled(enabled && chmodDownloadDefaultChecked);
        this.downerx.setEnabled(enabled && chmodDownloadDefaultChecked);
        this.dgroupr.setEnabled(enabled && chmodDownloadDefaultChecked);
        this.dgroupw.setEnabled(enabled && chmodDownloadDefaultChecked);
        this.dgroupx.setEnabled(enabled && chmodDownloadDefaultChecked);
        this.dotherr.setEnabled(enabled && chmodDownloadDefaultChecked);
        this.dotherw.setEnabled(enabled && chmodDownloadDefaultChecked);
        this.dotherx.setEnabled(enabled && chmodDownloadDefaultChecked);
    }

    @Outlet
    private NSButton chmodDownloadDefaultCheckbox;

    public void setChmodDownloadDefaultCheckbox(NSButton b) {
        this.chmodDownloadDefaultCheckbox = b;
        this.chmodDownloadDefaultCheckbox.setTarget(this.id());
        this.chmodDownloadDefaultCheckbox.setAction(Foundation.selector("chmodDownloadDefaultCheckboxClicked:"));
        this.chmodDownloadDefaultCheckbox.setState(new NSInteger(preferences.getBoolean("queue.download.permissions.default") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        this.chmodDownloadDefaultCheckbox.setEnabled(preferences.getBoolean("queue.download.permissions.change"));
    }

    @Action
    public void chmodDownloadDefaultCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.download.permissions.default", enabled);
        this.downerr.setEnabled(enabled);
        this.downerw.setEnabled(enabled);
        this.downerx.setEnabled(enabled);
        this.dgroupr.setEnabled(enabled);
        this.dgroupw.setEnabled(enabled);
        this.dgroupx.setEnabled(enabled);
        this.dotherr.setEnabled(enabled);
        this.dotherw.setEnabled(enabled);
        this.dotherx.setEnabled(enabled);
        this.chmodDownloadCustomCheckbox.setState(new NSInteger(!enabled ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Outlet
    private NSButton chmodDownloadCustomCheckbox;

    public void setChmodDownloadCustomCheckbox(NSButton b) {
        this.chmodDownloadCustomCheckbox = b;
        this.chmodDownloadCustomCheckbox.setTarget(this.id());
        this.chmodDownloadCustomCheckbox.setAction(Foundation.selector("chmodDownloadCustomCheckboxClicked:"));
        this.chmodDownloadCustomCheckbox.setState(new NSInteger(!preferences.getBoolean("queue.download.permissions.default") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
        this.chmodDownloadCustomCheckbox.setEnabled(preferences.getBoolean("queue.download.permissions.change"));
    }

    @Action
    public void chmodDownloadCustomCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.download.permissions.default", !enabled);
        this.downerr.setEnabled(!enabled);
        this.downerw.setEnabled(!enabled);
        this.downerx.setEnabled(!enabled);
        this.dgroupr.setEnabled(!enabled);
        this.dgroupw.setEnabled(!enabled);
        this.dgroupx.setEnabled(!enabled);
        this.dotherr.setEnabled(!enabled);
        this.dotherw.setEnabled(!enabled);
        this.dotherx.setEnabled(!enabled);
        this.chmodDownloadDefaultCheckbox.setState(new NSInteger(!enabled ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Outlet
    private NSButton downerr;
    @Outlet
    private NSButton downerw;
    @Outlet
    private NSButton downerx;
    @Outlet
    private NSButton dgroupr;
    @Outlet
    private NSButton dgroupw;
    @Outlet
    private NSButton dgroupx;
    @Outlet
    private NSButton dotherr;
    @Outlet
    private NSButton dotherw;
    @Outlet
    private NSButton dotherx;

    public void setDownerr(NSButton downerr) {
        this.downerr = downerr;
        this.downerr.setEnabled(preferences.getBoolean("queue.download.permissions.change")
                && preferences.getBoolean("queue.download.permissions.default"));
        this.downerr.setTarget(this.id());
        this.downerr.setAction(Foundation.selector("defaultPermissionsDownloadChanged:"));
    }

    public void setDownerw(NSButton downerw) {
        this.downerw = downerw;
        this.downerw.setEnabled(preferences.getBoolean("queue.download.permissions.change")
                && preferences.getBoolean("queue.download.permissions.default"));
        this.downerw.setTarget(this.id());
        this.downerw.setAction(Foundation.selector("defaultPermissionsDownloadChanged:"));
    }

    public void setDownerx(NSButton downerx) {
        this.downerx = downerx;
        this.downerx.setEnabled(preferences.getBoolean("queue.download.permissions.change")
                && preferences.getBoolean("queue.download.permissions.default"));
        this.downerx.setTarget(this.id());
        this.downerx.setAction(Foundation.selector("defaultPermissionsDownloadChanged:"));
    }

    public void setDgroupr(NSButton dgroupr) {
        this.dgroupr = dgroupr;
        this.dgroupr.setEnabled(preferences.getBoolean("queue.download.permissions.change")
                && preferences.getBoolean("queue.download.permissions.default"));
        this.dgroupr.setTarget(this.id());
        this.dgroupr.setAction(Foundation.selector("defaultPermissionsDownloadChanged:"));
    }

    public void setDgroupw(NSButton dgroupw) {
        this.dgroupw = dgroupw;
        this.dgroupw.setEnabled(preferences.getBoolean("queue.download.permissions.change")
                && preferences.getBoolean("queue.download.permissions.default"));
        this.dgroupw.setTarget(this.id());
        this.dgroupw.setAction(Foundation.selector("defaultPermissionsDownloadChanged:"));
    }

    public void setDgroupx(NSButton dgroupx) {
        this.dgroupx = dgroupx;
        this.dgroupx.setEnabled(preferences.getBoolean("queue.download.permissions.change")
                && preferences.getBoolean("queue.download.permissions.default"));
        this.dgroupx.setTarget(this.id());
        this.dgroupx.setAction(Foundation.selector("defaultPermissionsDownloadChanged:"));
    }

    public void setDotherr(NSButton dotherr) {
        this.dotherr = dotherr;
        this.dotherr.setEnabled(preferences.getBoolean("queue.download.permissions.change")
                && preferences.getBoolean("queue.download.permissions.default"));
        this.dotherr.setTarget(this.id());
        this.dotherr.setAction(Foundation.selector("defaultPermissionsDownloadChanged:"));
    }

    public void setDotherw(NSButton dotherw) {
        this.dotherw = dotherw;
        this.dotherw.setEnabled(preferences.getBoolean("queue.download.permissions.change")
                && preferences.getBoolean("queue.download.permissions.default"));
        this.dotherw.setTarget(this.id());
        this.dotherw.setAction(Foundation.selector("defaultPermissionsDownloadChanged:"));
    }

    public void setDotherx(NSButton dotherx) {
        this.dotherx = dotherx;
        this.dotherx.setEnabled(preferences.getBoolean("queue.download.permissions.change")
                && preferences.getBoolean("queue.download.permissions.default"));
        this.dotherx.setTarget(this.id());
        this.dotherx.setAction(Foundation.selector("defaultPermissionsDownloadChanged:"));
    }

    public void defaultPermissionsDownloadChanged(final ID sender) {
        Permission.Action u = Permission.Action.none;
        if(downerr.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            u = u.or(Permission.Action.read);
        }
        if(downerw.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            u = u.or(Permission.Action.write);
        }
        if(downerx.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            u = u.or(Permission.Action.execute);
        }
        Permission.Action g = Permission.Action.none;
        if(dgroupr.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            g = g.or(Permission.Action.read);
        }
        if(dgroupw.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            g = g.or(Permission.Action.write);
        }
        if(dgroupx.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            g = g.or(Permission.Action.execute);
        }
        Permission.Action o = Permission.Action.none;
        if(dotherr.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            o = o.or(Permission.Action.read);
        }
        if(dotherw.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            o = o.or(Permission.Action.write);
        }
        if(dotherx.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            o = o.or(Permission.Action.execute);
        }
        final Permission permission = new StaticPermission(u, g, o);
        if(chmodDownloadTypePopup.selectedItem().tag().intValue() == 0) {
            preferences.setProperty("queue.download.permissions.file.default", permission.getMode());
        }
        if(chmodDownloadTypePopup.selectedItem().tag().intValue() == 1) {
            preferences.setProperty("queue.download.permissions.folder.default", permission.getMode());
        }
    }

    @Outlet
    private NSButton uownerr;
    @Outlet
    private NSButton uownerw;
    @Outlet
    private NSButton uownerx;
    @Outlet
    private NSButton ugroupr;
    @Outlet
    private NSButton ugroupw;
    @Outlet
    private NSButton ugroupx;
    @Outlet
    private NSButton uotherr;
    @Outlet
    private NSButton uotherw;
    @Outlet
    private NSButton uotherx;

    public void setUownerr(NSButton uownerr) {
        this.uownerr = uownerr;
        this.uownerr.setEnabled(preferences.getBoolean("queue.upload.permissions.change")
                && preferences.getBoolean("queue.upload.permissions.default"));
        this.uownerr.setTarget(this.id());
        this.uownerr.setAction(Foundation.selector("defaultPermissionsUploadChanged:"));
    }

    public void setUownerw(NSButton uownerw) {
        this.uownerw = uownerw;
        this.uownerw.setEnabled(preferences.getBoolean("queue.upload.permissions.change")
                && preferences.getBoolean("queue.upload.permissions.default"));
        this.uownerw.setTarget(this.id());
        this.uownerw.setAction(Foundation.selector("defaultPermissionsUploadChanged:"));
    }

    public void setUownerx(NSButton uownerx) {
        this.uownerx = uownerx;
        this.uownerx.setEnabled(preferences.getBoolean("queue.upload.permissions.change")
                && preferences.getBoolean("queue.upload.permissions.default"));
        this.uownerx.setTarget(this.id());
        this.uownerx.setAction(Foundation.selector("defaultPermissionsUploadChanged:"));

    }

    public void setUgroupr(NSButton ugroupr) {
        this.ugroupr = ugroupr;
        this.ugroupr.setEnabled(preferences.getBoolean("queue.upload.permissions.change")
                && preferences.getBoolean("queue.upload.permissions.default"));
        this.ugroupr.setTarget(this.id());
        this.ugroupr.setAction(Foundation.selector("defaultPermissionsUploadChanged:"));
    }

    public void setUgroupw(NSButton ugroupw) {
        this.ugroupw = ugroupw;
        this.ugroupw.setEnabled(preferences.getBoolean("queue.upload.permissions.change")
                && preferences.getBoolean("queue.upload.permissions.default"));
        this.ugroupw.setTarget(this.id());
        this.ugroupw.setAction(Foundation.selector("defaultPermissionsUploadChanged:"));
    }

    public void setUgroupx(NSButton ugroupx) {
        this.ugroupx = ugroupx;
        this.ugroupx.setEnabled(preferences.getBoolean("queue.upload.permissions.change")
                && preferences.getBoolean("queue.upload.permissions.default"));
        this.ugroupx.setTarget(this.id());
        this.ugroupx.setAction(Foundation.selector("defaultPermissionsUploadChanged:"));
    }

    public void setUotherr(NSButton uotherr) {
        this.uotherr = uotherr;
        this.uotherr.setEnabled(preferences.getBoolean("queue.upload.permissions.change")
                && preferences.getBoolean("queue.upload.permissions.default"));
        this.uotherr.setTarget(this.id());
        this.uotherr.setAction(Foundation.selector("defaultPermissionsUploadChanged:"));
    }

    public void setUotherw(NSButton uotherw) {
        this.uotherw = uotherw;
        this.uotherw.setEnabled(preferences.getBoolean("queue.upload.permissions.change")
                && preferences.getBoolean("queue.upload.permissions.default"));
        this.uotherw.setTarget(this.id());
        this.uotherw.setAction(Foundation.selector("defaultPermissionsUploadChanged:"));
    }

    public void setUotherx(NSButton uotherx) {
        this.uotherx = uotherx;
        this.uotherx.setEnabled(preferences.getBoolean("queue.upload.permissions.change")
                && preferences.getBoolean("queue.upload.permissions.default"));
        this.uotherx.setTarget(this.id());
        this.uotherx.setAction(Foundation.selector("defaultPermissionsUploadChanged:"));

    }

    @Action
    public void defaultPermissionsUploadChanged(final NSButton sender) {
        Permission.Action u = Permission.Action.none;
        if(uownerr.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            u = u.or(Permission.Action.read);
        }
        if(uownerw.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            u = u.or(Permission.Action.write);
        }
        if(uownerx.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            u = u.or(Permission.Action.execute);
        }
        Permission.Action g = Permission.Action.none;
        if(ugroupr.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            g = g.or(Permission.Action.read);
        }
        if(ugroupw.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            g = g.or(Permission.Action.write);
        }
        if(ugroupx.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            g = g.or(Permission.Action.execute);
        }
        Permission.Action o = Permission.Action.none;
        if(uotherr.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            o = o.or(Permission.Action.read);
        }
        if(uotherw.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            o = o.or(Permission.Action.write);
        }
        if(uotherx.state().intValue() == AppKitConstants.NSControlStateValueOn) {
            o = o.or(Permission.Action.execute);
        }
        final Permission permission = new StaticPermission(u, g, o);
        if(chmodUploadTypePopup.selectedItem().tag().intValue() == 0) {
            preferences.setProperty("queue.upload.permissions.file.default", permission.getMode());
        }
        if(chmodUploadTypePopup.selectedItem().tag().intValue() == 1) {
            preferences.setProperty("queue.upload.permissions.folder.default", permission.getMode());
        }
    }

    @Outlet
    private NSButton preserveModificationDownloadCheckbox;

    public void setPreserveModificationDownloadCheckbox(NSButton b) {
        this.preserveModificationDownloadCheckbox = b;
        this.preserveModificationDownloadCheckbox.setTarget(this.id());
        this.preserveModificationDownloadCheckbox.setAction(Foundation.selector("preserveModificationDownloadCheckboxClicked:"));
        this.preserveModificationDownloadCheckbox.setState(new NSInteger(preferences.getBoolean("queue.download.timestamp.change") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void preserveModificationDownloadCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.download.timestamp.change", enabled);
    }

    @Outlet
    private NSButton preserveModificationUploadCheckbox;

    public void setPreserveModificationUploadCheckbox(NSButton b) {
        this.preserveModificationUploadCheckbox = b;
        this.preserveModificationUploadCheckbox.setTarget(this.id());
        this.preserveModificationUploadCheckbox.setAction(Foundation.selector("preserveModificationUploadCheckboxClicked:"));
        this.preserveModificationUploadCheckbox.setState(new NSInteger(preferences.getBoolean("queue.upload.timestamp.change") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void preserveModificationUploadCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.upload.timestamp.change", enabled);
    }

    @Outlet
    private NSButton checksumDownloadCheckbox;

    public void setChecksumDownloadCheckbox(NSButton b) {
        this.checksumDownloadCheckbox = b;
        this.checksumDownloadCheckbox.setTarget(this.id());
        this.checksumDownloadCheckbox.setAction(Foundation.selector("checksumDownloadCheckboxClicked:"));
        this.checksumDownloadCheckbox.setState(new NSInteger(preferences.getBoolean("queue.download.checksum.calculate") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void checksumDownloadCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.download.checksum.calculate", enabled);
    }

    @Outlet
    private NSButton checksumUploadCheckbox;

    public void setChecksumUploadCheckbox(NSButton b) {
        this.checksumUploadCheckbox = b;
        this.checksumUploadCheckbox.setTarget(this.id());
        this.checksumUploadCheckbox.setAction(Foundation.selector("checksumUploadCheckboxClicked:"));
        this.checksumUploadCheckbox.setState(new NSInteger(preferences.getBoolean("queue.upload.checksum.calculate") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void checksumUploadCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.upload.checksum.calculate", enabled);
    }

    @Outlet
    private NSButton incrementalDownloadCheckbox;

    public void setIncrementalDownloadCheckbox(NSButton b) {
        this.incrementalDownloadCheckbox = b;
        this.incrementalDownloadCheckbox.setTarget(this.id());
        this.incrementalDownloadCheckbox.setAction(Foundation.selector("incrementalDownloadCheckboxClicked:"));
        this.incrementalDownloadCheckbox.setState(new NSInteger(preferences.getBoolean("queue.download.incremental") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void incrementalDownloadCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().longValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.download.incremental", enabled);
    }

    @Outlet
    private NSButton incrementalUploadCheckbox;

    public void setIncrementalUploadCheckbox(NSButton b) {
        this.incrementalUploadCheckbox = b;
        this.incrementalUploadCheckbox.setTarget(this.id());
        this.incrementalUploadCheckbox.setAction(Foundation.selector("incrementalUploadCheckboxClicked:"));
        this.incrementalUploadCheckbox.setState(new NSInteger(preferences.getBoolean("queue.upload.incremental") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void incrementalUploadCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().longValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.upload.incremental", enabled);
    }

    @Outlet
    private NSButton horizontalLinesCheckbox;

    public void setHorizontalLinesCheckbox(NSButton b) {
        this.horizontalLinesCheckbox = b;
        this.horizontalLinesCheckbox.setTarget(this.id());
        this.horizontalLinesCheckbox.setAction(Foundation.selector("horizontalLinesCheckboxClicked:"));
        this.horizontalLinesCheckbox.setState(new NSInteger(preferences.getBoolean("browser.horizontalLines") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void horizontalLinesCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("browser.horizontalLines", enabled);
        BrowserController.updateBrowserTableAttributes();
    }

    @Outlet
    private NSButton verticalLinesCheckbox;

    public void setVerticalLinesCheckbox(NSButton b) {
        this.verticalLinesCheckbox = b;
        this.verticalLinesCheckbox.setTarget(this.id());
        this.verticalLinesCheckbox.setAction(Foundation.selector("verticalLinesCheckboxClicked:"));
        this.verticalLinesCheckbox.setState(new NSInteger(preferences.getBoolean("browser.verticalLines") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void verticalLinesCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("browser.verticalLines", enabled);
        BrowserController.updateBrowserTableAttributes();
    }

    @Outlet
    private NSButton alternatingRowBackgroundCheckbox;

    public void setAlternatingRowBackgroundCheckbox(NSButton b) {
        this.alternatingRowBackgroundCheckbox = b;
        this.alternatingRowBackgroundCheckbox.setTarget(this.id());
        this.alternatingRowBackgroundCheckbox.setAction(Foundation.selector("alternatingRowBackgroundCheckboxClicked:"));
        this.alternatingRowBackgroundCheckbox.setState(new NSInteger(preferences.getBoolean("browser.alternatingRows") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void alternatingRowBackgroundCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("browser.alternatingRows", enabled);
        BrowserController.updateBrowserTableAttributes();
    }

    @Outlet
    private NSButton infoWindowAsInspectorCheckbox;

    public void setInfoWindowAsInspectorCheckbox(NSButton b) {
        this.infoWindowAsInspectorCheckbox = b;
        this.infoWindowAsInspectorCheckbox.setTarget(this.id());
        this.infoWindowAsInspectorCheckbox.setAction(Foundation.selector("infoWindowAsInspectorCheckboxClicked:"));
        this.infoWindowAsInspectorCheckbox.setState(new NSInteger(preferences.getBoolean("browser.info.inspector") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void infoWindowAsInspectorCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("browser.info.inspector", enabled);
    }

    @Outlet
    private NSPopUpButton downloadPathPopup;

    // The currently set download folder
    private final Local DEFAULT_DOWNLOAD_FOLDER = LocalFactory.get(preferences.getProperty("queue.download.folder"))
            .setBookmark(preferences.getProperty("queue.download.folder.bookmark"));

    public void setDownloadPathPopup(NSPopUpButton b) {
        this.downloadPathPopup = b;
        this.downloadPathPopup.setTarget(this.id());
        this.downloadPathPopup.setAction(Foundation.selector("downloadPathPopupClicked:"));
        this.downloadPathPopup.removeAllItems();
        if(preferences.getBoolean(String.format("preferences.%s.enable", PreferencesToolbarItem.queue.name()))) {
            // Default download folder
            this.addDownloadPath(DEFAULT_DOWNLOAD_FOLDER);
            this.downloadPathPopup.menu().addItem(NSMenuItem.separatorItem());
            // Shortcut to the Desktop
            this.addDownloadPath(LocalFactory.get("~/Desktop"));
            // Shortcut to user home
            this.addDownloadPath(LocalFactory.get("~"));
            // Shortcut to user downloads for 10.5
            this.addDownloadPath(LocalFactory.get("~/Downloads"));
        }
        // Choose another folder
        this.downloadPathPopup.menu().addItem(NSMenuItem.separatorItem());
        this.downloadPathPopup.addItemWithTitle(String.format("%s…", LocaleFactory.localizedString("Choose")));
    }

    private void addDownloadPath(final Local f) {
        if(null != downloadPathPopup.itemWithTitle(f.getDisplayName())) {
            downloadPathPopup.addItemWithTitle(f.getAbbreviatedPath());
        }
        else {
            downloadPathPopup.addItemWithTitle(f.getDisplayName());
        }
        downloadPathPopup.lastItem().setImage(IconCacheFactory.<NSImage>get().fileIcon(f, 16));
        downloadPathPopup.lastItem().setRepresentedObject(NSString.stringWithString(f.getAbsolute()).id());
        if(DEFAULT_DOWNLOAD_FOLDER.equals(f)) {
            downloadPathPopup.selectItem(downloadPathPopup.lastItem());
        }
    }

    private NSOpenPanel downloadPathPanel;

    @Action
    public void downloadPathPopupClicked(final NSPopUpButton sender) {
        if(sender.title().equals(String.format("%s…", LocaleFactory.localizedString("Choose")))) {
            downloadPathPanel = NSOpenPanel.openPanel();
            downloadPathPanel.setCanChooseFiles(false);
            downloadPathPanel.setCanChooseDirectories(true);
            downloadPathPanel.setAllowsMultipleSelection(false);
            downloadPathPanel.setCanCreateDirectories(true);
            downloadPathPanel.beginSheetForDirectory_file_modalForWindow_modalDelegate_didEndSelector_contextInfo(null, null, window, this.id(), Foundation.selector("downloadPathPanelDidEnd:returnCode:contextInfo:"), null);
        }
        else {
            final Local folder = LocalFactory.get(Objects.toString(sender.selectedItem().representedObject(), null));
            if(null != preferences.getProperty("queue.download.folder.bookmark")
                    && folder.equals(LocalFactory.get(preferences.getProperty("queue.download.folder")))) {
                // Keep bookmark previously saved for folder as creating it again requires access to the folder
                return;
            }
            preferences.setProperty("queue.download.folder", folder.getAbbreviatedPath());
            preferences.setProperty("queue.download.folder.bookmark", FilesystemBookmarkResolverFactory.get().create(folder));
        }
    }

    public void downloadPathPanelDidEnd_returnCode_contextInfo(NSOpenPanel sheet, int returncode, ID contextInfo) {
        if(returncode == SheetCallback.DEFAULT_OPTION) {
            NSObject selected = sheet.URLs().lastObject();
            if(selected != null) {
                final Local folder = LocalFactory.get(Rococoa.cast(selected, NSURL.class).path());
                preferences.setProperty("queue.download.folder", folder.getAbbreviatedPath());
                preferences.setProperty("queue.download.folder.bookmark", FilesystemBookmarkResolverFactory.get().create(folder));
            }
        }
        final Local custom = LocalFactory.get(preferences.getProperty("queue.download.folder"))
                .setBookmark(preferences.getProperty("queue.download.folder.bookmark"));
        final NSMenuItem item = downloadPathPopup.itemAtIndex(new NSInteger(0));
        item.setTitle(custom.getDisplayName());
        item.setRepresentedObject(NSString.stringWithString(custom.getAbsolute()).id());
        item.setImage(IconCacheFactory.<NSImage>get().fileIcon(custom, 16));
        downloadPathPopup.selectItem(item);
        downloadPathPanel = null;
    }

    @Outlet
    private NSPopUpButton transferPopup;

    public void setTransferPopup(NSPopUpButton b) {
        this.transferPopup = b;
        this.transferPopup.setTarget(this.id());
        this.transferPopup.setAction(Foundation.selector("transferPopupClicked:"));
        this.transferPopup.removeAllItems();
        for(String name : preferences.getList("queue.transfer.type.enabled")) {
            final Host.TransferType t = Host.TransferType.valueOf(name);
            this.transferPopup.addItemWithTitle(t.toString());
            this.transferPopup.lastItem().setRepresentedObject(NSString.stringWithString(t.name()).id());
        }
        this.transferPopup.selectItemAtIndex(this.transferPopup.indexOfItemWithRepresentedObject(
                NSString.stringWithString(preferences.getProperty("queue.transfer.type")).id()
        ));
    }

    @Action
    public void transferPopupClicked(final NSPopUpButton sender) {
        preferences.setProperty("queue.transfer.type", Objects.toString(sender.selectedItem().representedObject(), null));
    }

    @Outlet
    private NSButton downloadSkipButton;

    public void setDownloadSkipButton(NSButton b) {
        this.downloadSkipButton = b;
        this.downloadSkipButton.setTarget(this.id());
        this.downloadSkipButton.setAction(Foundation.selector("downloadSkipButtonClicked:"));
        this.downloadSkipButton.setState(new NSInteger(preferences.getBoolean("queue.download.skip.enable") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void downloadSkipButtonClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        downloadSkipRegexField.setSelectable(enabled);
        downloadSkipRegexField.setEditable(enabled);
        downloadSkipRegexField.setTextColor(enabled ? NSColor.textColor() : NSColor.disabledControlTextColor());
        preferences.setProperty("queue.download.skip.enable", enabled);
    }

    @Outlet
    private NSButton downloadSkipRegexDefaultButton;

    public void setDownloadSkipRegexDefaultButton(NSButton b) {
        this.downloadSkipRegexDefaultButton = b;
        this.downloadSkipRegexDefaultButton.setTarget(this.id());
        this.downloadSkipRegexDefaultButton.setAction(Foundation.selector("downloadSkipRegexDefaultButtonClicked:"));
    }

    @Action
    public void downloadSkipRegexDefaultButtonClicked(final NSButton sender) {
        final String regex = preferences.getProperty("queue.download.skip.regex.default");
        this.downloadSkipRegexField.setString(regex);
        preferences.setProperty("queue.download.skip.regex", regex);
    }

    private NSTextView downloadSkipRegexField;

    public void setDownloadSkipRegexField(NSTextView t) {
        this.downloadSkipRegexField = t;
        this.downloadSkipRegexField.setFont(NSFont.userFixedPitchFontOfSize(new CGFloat(9.0f)));
        this.downloadSkipRegexField.setString(preferences.getProperty("queue.download.skip.regex"));
        notificationCenter.addObserver_selector_name_object(this.id(),
                Foundation.selector("downloadSkipRegexFieldDidChange:"),
                AppKitConstants.NSTextDidChangeNotification().toString(),
                this.downloadSkipRegexField.id());
    }

    public void downloadSkipRegexFieldDidChange(final NSNotification sender) {
        String value = this.downloadSkipRegexField.string().trim();
        if(StringUtils.EMPTY.equals(value)) {
            preferences.setProperty("queue.download.skip.enable", false);
            preferences.setProperty("queue.download.skip.regex", value);
            this.downloadSkipButton.setState(new NSInteger(AppKitConstants.NSControlStateValueOff));
        }
        try {
            Pattern compiled = Pattern.compile(value);
            preferences.setProperty("queue.download.skip.regex", compiled.pattern());
            this.mark(this.downloadSkipRegexField, null);
        }
        catch(PatternSyntaxException e) {
            this.mark(this.downloadSkipRegexField, e);
        }
    }

    @Outlet
    private NSButton uploadSkipButton;

    public void setUploadSkipButton(NSButton b) {
        this.uploadSkipButton = b;
        this.uploadSkipButton.setTarget(this.id());
        this.uploadSkipButton.setAction(Foundation.selector("uploadSkipButtonClicked:"));
        this.uploadSkipButton.setState(new NSInteger(preferences.getBoolean("queue.upload.skip.enable") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void uploadSkipButtonClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        uploadSkipRegexField.setSelectable(enabled);
        uploadSkipRegexField.setEditable(enabled);
        uploadSkipRegexField.setTextColor(enabled ? NSColor.textColor() : NSColor.disabledControlTextColor());
        preferences.setProperty("queue.upload.skip.enable", enabled);
    }

    @Outlet
    private NSButton uploadSkipRegexDefaultButton;

    public void setUploadSkipRegexDefaultButton(NSButton b) {
        this.uploadSkipRegexDefaultButton = b;
        this.uploadSkipRegexDefaultButton.setTarget(this.id());
        this.uploadSkipRegexDefaultButton.setAction(Foundation.selector("uploadSkipRegexDefaultButtonClicked:"));
    }

    @Action
    public void uploadSkipRegexDefaultButtonClicked(final NSButton sender) {
        final String regex = preferences.getProperty("queue.upload.skip.regex.default");
        this.uploadSkipRegexField.setString(regex);
        preferences.setProperty("queue.upload.skip.regex", regex);
    }

    private NSTextView uploadSkipRegexField;

    public void setUploadSkipRegexField(NSTextView b) {
        this.uploadSkipRegexField = b;
        this.uploadSkipRegexField.setFont(NSFont.userFixedPitchFontOfSize(new CGFloat(9.0f)));
        this.uploadSkipRegexField.setString(preferences.getProperty("queue.upload.skip.regex"));
        notificationCenter.addObserver_selector_name_object(this.id(),
                Foundation.selector("uploadSkipRegexFieldDidChange:"),
                AppKitConstants.NSTextDidChangeNotification().toString(),
                this.uploadSkipRegexField.id());
    }

    public void uploadSkipRegexFieldDidChange(final NSNotification sender) {
        String value = this.uploadSkipRegexField.string().trim();
        if(StringUtils.EMPTY.equals(value)) {
            preferences.setProperty("queue.upload.skip.enable", false);
            preferences.setProperty("queue.upload.skip.regex", value);
            this.uploadSkipButton.setState(new NSInteger(AppKitConstants.NSControlStateValueOff));
        }
        try {
            Pattern compiled = Pattern.compile(value);
            preferences.setProperty("queue.upload.skip.regex", compiled.pattern());
            this.mark(this.uploadSkipRegexField, null);
        }
        catch(PatternSyntaxException e) {
            this.mark(this.uploadSkipRegexField, e);
        }
    }

    protected static final NSDictionary RED_FONT = NSDictionary.dictionaryWithObjects_forKeys(
            FoundationFactory.array(NSColor.redColor()),
            FoundationFactory.array(AppKitConstants.NSForegroundColorAttributeName().toString())
    );

    private void mark(NSTextView field, PatternSyntaxException e) {
        if(null == e) {
            field.setTextColor(NSColor.textColor());
            return;
        }
        int index = e.getIndex(); //The approximate index in the pattern of the error
        NSRange range = null;
        final NSTextStorage text = field.textStorage();
        if(-1 == index) {
            range = FoundationFactory.range(new NSUInteger(0), text.length());
        }
        if(index < text.length().intValue()) {
            //Initializes the NSRange with the range elements of location and length;
            range = FoundationFactory.range(new NSUInteger(index), new NSUInteger(1));
        }
        text.addAttributes_range(RED_FONT, range);
    }

    @Outlet
    private NSButton keychainCheckbox;

    public void setKeychainCheckbox(NSButton b) {
        this.keychainCheckbox = b;
        this.keychainCheckbox.setTarget(this.id());
        this.keychainCheckbox.setAction(Foundation.selector("keychainCheckboxClicked:"));
        this.keychainCheckbox.setState(new NSInteger(preferences.getBoolean("connection.login.keychain") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void keychainCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("connection.login.keychain", enabled);
    }

    @Outlet
    private NSButton doubleClickCheckbox;

    public void setDoubleClickCheckbox(NSButton b) {
        this.doubleClickCheckbox = b;
        this.doubleClickCheckbox.setTarget(this.id());
        this.doubleClickCheckbox.setAction(Foundation.selector("doubleClickCheckboxClicked:"));
        this.doubleClickCheckbox.setState(new NSInteger(preferences.getBoolean("browser.doubleclick.edit") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void doubleClickCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("browser.doubleclick.edit", enabled);
    }

    @Outlet
    private NSButton returnKeyCheckbox;

    public void setReturnKeyCheckbox(NSButton b) {
        this.returnKeyCheckbox = b;
        this.returnKeyCheckbox.setTarget(this.id());
        this.returnKeyCheckbox.setAction(Foundation.selector("returnKeyCheckboxClicked:"));
        this.returnKeyCheckbox.setState(new NSInteger(preferences.getBoolean("browser.enterkey.rename") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void returnKeyCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("browser.enterkey.rename", enabled);
    }

    @Outlet
    private NSButton autoExpandCheckbox;

    public void setAutoExpandCheckbox(NSButton b) {
        this.autoExpandCheckbox = b;
        this.autoExpandCheckbox.setTarget(this.id());
        this.autoExpandCheckbox.setAction(Foundation.selector("autoExpandCheckboxClicked:"));
        this.autoExpandCheckbox.setState(new NSInteger(preferences.getBoolean("browser.view.autoexpand") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void autoExpandCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("browser.view.autoexpand", enabled);
        autoExpandDelayCheckbox.setEnabled(enabled);
        autoExpandDelaySlider.setEnabled(enabled);
    }

    @Outlet
    private NSButton autoExpandDelayCheckbox;

    public void setAutoExpandDelayCheckbox(NSButton b) {
        this.autoExpandDelayCheckbox = b;
        this.autoExpandDelayCheckbox.setTarget(this.id());
        this.autoExpandDelayCheckbox.setAction(Foundation.selector("autoExpandDelayCheckboxClicked:"));
        this.autoExpandDelayCheckbox.setState(new NSInteger(preferences.getBoolean("browser.view.autoexpand.delay.enable") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void autoExpandDelayCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("browser.view.autoexpand.delay.enable", enabled);
        autoExpandDelaySlider.setEnabled(enabled);
    }

    @Outlet
    private NSSlider autoExpandDelaySlider;

    public void setAutoExpandDelaySlider(NSSlider b) {
        this.autoExpandDelaySlider = b;
        this.autoExpandDelaySlider.setTarget(this.id());
        this.autoExpandDelaySlider.setAction(Foundation.selector("autoExpandDelaySliderClicked:"));
        this.autoExpandDelaySlider.setDoubleValue(preferences.getDouble("browser.view.autoexpand.delay"));
    }

    @Action
    public void autoExpandDelaySliderClicked(final NSSlider sender) {
        preferences.setProperty("browser.view.autoexpand.delay", sender.doubleValue());
    }

    @Outlet
    private NSButton showHiddenCheckbox;

    public void setShowHiddenCheckbox(NSButton b) {
        this.showHiddenCheckbox = b;
        this.showHiddenCheckbox.setTarget(this.id());
        this.showHiddenCheckbox.setAction(Foundation.selector("showHiddenCheckboxClicked:"));
        this.showHiddenCheckbox.setState(new NSInteger(preferences.getBoolean("browser.showHidden") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void showHiddenCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("browser.showHidden", enabled);
    }

    @Outlet
    private NSButton bringQueueToFrontCheckbox;

    public void setBringQueueToFrontCheckbox(NSButton b) {
        this.bringQueueToFrontCheckbox = b;
        this.bringQueueToFrontCheckbox.setTarget(this.id());
        this.bringQueueToFrontCheckbox.setAction(Foundation.selector("bringQueueToFrontCheckboxClicked:"));
        this.bringQueueToFrontCheckbox.setState(new NSInteger(preferences.getBoolean("queue.window.open.transfer.start") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void bringQueueToFrontCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.window.open.transfer.start", enabled);
    }

    @Outlet
    private NSButton bringQueueToBackCheckbox;

    public void setBringQueueToBackCheckbox(NSButton b) {
        this.bringQueueToBackCheckbox = b;
        this.bringQueueToBackCheckbox.setTarget(this.id());
        this.bringQueueToBackCheckbox.setAction(Foundation.selector("bringQueueToBackCheckboxClicked:"));
        this.bringQueueToBackCheckbox.setState(new NSInteger(preferences.getBoolean("queue.window.open.transfer.stop") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void bringQueueToBackCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.window.open.transfer.stop", enabled);
    }

    @Outlet
    private NSButton removeFromQueueCheckbox;

    public void setRemoveFromQueueCheckbox(NSButton b) {
        this.removeFromQueueCheckbox = b;
        this.removeFromQueueCheckbox.setTarget(this.id());
        this.removeFromQueueCheckbox.setAction(Foundation.selector("removeFromQueueCheckboxClicked:"));
        this.removeFromQueueCheckbox.setState(new NSInteger(preferences.getBoolean("queue.removeItemWhenComplete") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void removeFromQueueCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.removeItemWhenComplete", enabled);
    }

    @Outlet
    NSButton segmentedDownloadCheckbox;

    public void setSegmentedDownloadCheckbox(final NSButton b) {
        this.segmentedDownloadCheckbox = b;
        this.segmentedDownloadCheckbox.setTarget(this.id());
        this.segmentedDownloadCheckbox.setAction(Foundation.selector("segmentedDownloadCheckboxClicked:"));
        this.segmentedDownloadCheckbox.setState(new NSInteger(preferences.getBoolean("queue.download.segments") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void segmentedDownloadCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.download.segments", enabled);
    }

    @Outlet
    private NSButton openAfterDownloadCheckbox;

    public void setOpenAfterDownloadCheckbox(NSButton b) {
        this.openAfterDownloadCheckbox = b;
        this.openAfterDownloadCheckbox.setTarget(this.id());
        this.openAfterDownloadCheckbox.setAction(Foundation.selector("openAfterDownloadCheckboxClicked:"));
        this.openAfterDownloadCheckbox.setState(new NSInteger(preferences.getBoolean("queue.download.complete.open") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void openAfterDownloadCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.download.complete.open", enabled);
    }

    @Outlet
    private NSPopUpButton duplicateDownloadCombobox;

    public void setDuplicateDownloadCombobox(NSPopUpButton b) {
        this.duplicateDownloadCombobox = b;
        this.duplicateDownloadCombobox.setAutoenablesItems(false);
        this.duplicateDownloadCombobox.setTarget(this.id());
        this.duplicateDownloadCombobox.setAction(Foundation.selector("duplicateDownloadComboboxClicked:"));
        this.duplicateDownloadCombobox.removeAllItems();
        for(TransferAction action : new TransferAction[]{
                TransferAction.callback,
                TransferAction.overwrite,
                TransferAction.resume,
                TransferAction.rename,
                TransferAction.renameexisting,
                TransferAction.comparison,
                TransferAction.skip}) {
            this.duplicateDownloadCombobox.addItemWithTitle(action.getTitle());
            this.duplicateDownloadCombobox.lastItem().setRepresentedObject(NSString.stringWithString(action.name()).id());
            this.duplicateDownloadCombobox.addItemWithTitle(action.getDescription());
            this.duplicateDownloadCombobox.lastItem().setAttributedTitle(FoundationFactory.attributedString(action.getDescription(),
                    MENU_HELP_FONT_ATTRIBUTES));
            this.duplicateDownloadCombobox.lastItem().setEnabled(false);
        }
        this.duplicateDownloadCombobox.selectItemWithTitle(
                TransferAction.forName(preferences.getProperty("queue.download.action")).getTitle());
    }

    @Action
    public void duplicateDownloadComboboxClicked(NSPopUpButton sender) {
        preferences.setProperty("queue.download.action",
                TransferAction.forName(Objects.toString(sender.selectedItem().representedObject(), null)).name());
        this.duplicateDownloadOverwriteButtonClicked(duplicateDownloadOverwriteButton);
    }

    @Outlet
    private NSButton duplicateDownloadOverwriteButton;

    public void setDuplicateDownloadOverwriteButton(NSButton b) {
        this.duplicateDownloadOverwriteButton = b;
        this.duplicateDownloadOverwriteButton.setTarget(this.id());
        this.duplicateDownloadOverwriteButton.setAction(Foundation.selector("duplicateDownloadOverwriteButtonClicked:"));
        this.duplicateDownloadOverwriteButton.setState(new NSInteger(
                preferences.getProperty("queue.download.reload.action").equals(
                        TransferAction.overwrite.name()) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void duplicateDownloadOverwriteButtonClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        if(enabled) {
            preferences.setProperty("queue.download.reload.action", TransferAction.overwrite.name());
        }
        else {
            preferences.setProperty("queue.download.reload.action",
                    preferences.getProperty("queue.download.action"));
        }
    }

    @Outlet
    private NSPopUpButton duplicateUploadCombobox;

    public void setDuplicateUploadCombobox(NSPopUpButton b) {
        this.duplicateUploadCombobox = b;
        this.duplicateUploadCombobox.setAutoenablesItems(false);
        this.duplicateUploadCombobox.setTarget(this.id());
        this.duplicateUploadCombobox.setAction(Foundation.selector("duplicateUploadComboboxClicked:"));
        this.duplicateUploadCombobox.removeAllItems();
        for(TransferAction action : new TransferAction[]{
                TransferAction.callback,
                TransferAction.overwrite,
                TransferAction.resume,
                TransferAction.rename,
                TransferAction.renameexisting,
                TransferAction.comparison,
                TransferAction.skip}) {
            this.duplicateUploadCombobox.addItemWithTitle(action.getTitle());
            this.duplicateUploadCombobox.lastItem().setRepresentedObject(NSString.stringWithString(action.name()).id());
            this.duplicateUploadCombobox.addItemWithTitle(action.getDescription());
            this.duplicateUploadCombobox.lastItem().setAttributedTitle(FoundationFactory.attributedString(action.getDescription(),
                    MENU_HELP_FONT_ATTRIBUTES));
            this.duplicateUploadCombobox.lastItem().setEnabled(false);
        }
        this.duplicateUploadCombobox.selectItemWithTitle(
                TransferAction.forName(preferences.getProperty("queue.upload.action")).getTitle());
    }

    @Action
    public void duplicateUploadComboboxClicked(NSPopUpButton sender) {
        preferences.setProperty("queue.upload.action",
                TransferAction.forName(Objects.toString(sender.selectedItem().representedObject(), null)).name());
        this.duplicateUploadOverwriteButtonClicked(duplicateUploadOverwriteButton);
    }

    @Outlet
    private NSButton duplicateUploadOverwriteButton;

    public void setDuplicateUploadOverwriteButton(NSButton b) {
        this.duplicateUploadOverwriteButton = b;
        this.duplicateUploadOverwriteButton.setTarget(this.id());
        this.duplicateUploadOverwriteButton.setAction(Foundation.selector("duplicateUploadOverwriteButtonClicked:"));
        this.duplicateUploadOverwriteButton.setState(new NSInteger(
                preferences.getProperty("queue.upload.reload.action").equals(
                        TransferAction.overwrite.name()) ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void duplicateUploadOverwriteButtonClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        if(enabled) {
            preferences.setProperty("queue.upload.reload.action", TransferAction.overwrite.name());
        }
        else {
            preferences.setProperty("queue.upload.reload.action",
                    preferences.getProperty("queue.upload.action"));
        }
    }

    @Outlet
    private NSButton uploadTemporaryFilenameButton;

    public void setUploadTemporaryFilenameButton(NSButton b) {
        this.uploadTemporaryFilenameButton = b;
        this.uploadTemporaryFilenameButton.setTarget(this.id());
        this.uploadTemporaryFilenameButton.setAction(Foundation.selector("uploadTemporaryFilenameButtonClicked:"));
        this.uploadTemporaryFilenameButton.setState(new NSInteger(
                preferences.getBoolean("queue.upload.file.temporary") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void uploadTemporaryFilenameButtonClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("queue.upload.file.temporary", enabled);
    }

    @Outlet
    private NSPopUpButton protocolCombobox;

    public void setProtocolCombobox(NSPopUpButton b) {
        this.protocolCombobox = b;
        this.protocolCombobox.setTarget(this.id());
        this.protocolCombobox.setAction(Foundation.selector("protocolComboboxClicked:"));
        this.protocolCombobox.removeAllItems();
        final ProtocolFactory protocols = ProtocolFactory.get();
        for(Protocol protocol : protocols.find(new DefaultProtocolPredicate(EnumSet.of(Protocol.Type.ftp, Protocol.Type.sftp, Protocol.Type.dav, Protocol.Type.smb)))) {
            this.addProtocol(protocol);
        }
        this.protocolCombobox.menu().addItem(NSMenuItem.separatorItem());
        for(Protocol protocol : protocols.find(new DefaultProtocolPredicate(EnumSet.of(Protocol.Type.s3, Protocol.Type.swift, Protocol.Type.azure, Protocol.Type.b2, Protocol.Type.googlestorage)))) {
            this.addProtocol(protocol);
        }
        this.protocolCombobox.menu().addItem(NSMenuItem.separatorItem());
        for(Protocol protocol : protocols.find(new DefaultProtocolPredicate(EnumSet.of(Protocol.Type.dropbox, Protocol.Type.box, Protocol.Type.onedrive, Protocol.Type.googledrive, Protocol.Type.nextcloud, Protocol.Type.owncloud, Protocol.Type.dracoon, Protocol.Type.brick, Protocol.Type.pcloud)))) {
            this.addProtocol(protocol);
        }
        this.protocolCombobox.menu().addItem(NSMenuItem.separatorItem());
        for(Protocol protocol : protocols.find(new DefaultProtocolPredicate(EnumSet.of(Protocol.Type.file)))) {
            this.addProtocol(protocol);
        }
        this.protocolCombobox.menu().addItem(NSMenuItem.separatorItem());
        for(Protocol protocol : protocols.find(new ProfileProtocolPredicate())) {
            this.addProtocol(protocol);
        }
        final Protocol defaultProtocol = protocols.forNameOrDefault(preferences.getProperty("connection.protocol.default"));
        this.protocolCombobox.selectItemAtIndex(this.protocolCombobox.indexOfItemWithRepresentedObject(NSString.stringWithString(String.valueOf(defaultProtocol.hashCode())).id()));
    }

    private void addProtocol(final Protocol protocol) {
        final String title = protocol.getDescription();
        protocolCombobox.addItemWithTitle(title);
        protocolCombobox.lastItem().setRepresentedObject(NSString.stringWithString(String.valueOf(protocol.hashCode())).id());
        protocolCombobox.lastItem().setImage(IconCacheFactory.<NSImage>get().iconNamed(protocol.icon(), 16));
        if(protocol.isDeprecated()) {
            protocolCombobox.lastItem().setEnabled(false);
        }
    }

    @Action
    public void protocolComboboxClicked(NSPopUpButton sender) {
        final Protocol selected = ProtocolFactory.get().forName(Objects.toString(sender.selectedItem().representedObject(), null));
        preferences.setProperty("connection.protocol.default", String.format("%s:%s", selected.getIdentifier(), selected.getProvider()));
        preferences.setProperty("connection.port.default", selected.getDefaultPort());
    }

    @Outlet
    private NSButton confirmDisconnectCheckbox;

    public void setConfirmDisconnectCheckbox(NSButton b) {
        this.confirmDisconnectCheckbox = b;
        this.confirmDisconnectCheckbox.setTarget(this.id());
        this.confirmDisconnectCheckbox.setAction(Foundation.selector("confirmDisconnectCheckboxClicked:"));
        this.confirmDisconnectCheckbox.setState(new NSInteger(preferences.getBoolean("browser.disconnect.confirm") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void confirmDisconnectCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("browser.disconnect.confirm", enabled);
    }

    private void configureDefaultProtocolHandlerCombobox(final NSPopUpButton defaultProtocolHandlerCombobox, final Scheme protocol) {
        final Application defaultHandler = SchemeHandlerFactory.get().getDefaultHandler(protocol.name());
        if(Application.notfound.equals(defaultHandler)) {
            defaultProtocolHandlerCombobox.addItemWithTitle(LocaleFactory.localizedString("Unknown"));
            defaultProtocolHandlerCombobox.setEnabled(false);
        }
        else {
            log.debug("Default Protocol Handler for {}:{}", protocol, defaultHandler);
            for(Application handler : SchemeHandlerFactory.get().getAllHandlers(protocol.name())) {
                defaultProtocolHandlerCombobox.addItemWithTitle(handler.getName());
                final NSMenuItem item = defaultProtocolHandlerCombobox.lastItem();
                item.setImage(IconCacheFactory.<NSImage>get().applicationIcon(handler, 16));
                item.setRepresentedObject(NSString.stringWithString(handler.getIdentifier()).id());
                if(handler.getIdentifier().equals(defaultHandler.getIdentifier())) {
                    defaultProtocolHandlerCombobox.selectItem(item);
                }
            }
        }
    }

    @Outlet
    private NSPopUpButton defaultFTPHandlerCombobox;

    public void setDefaultFTPHandlerCombobox(NSPopUpButton b) {
        this.defaultFTPHandlerCombobox = b;
        this.defaultFTPHandlerCombobox.setTarget(this.id());
        this.defaultFTPHandlerCombobox.setAction(Foundation.selector("defaultFTPHandlerComboboxClicked:"));
        this.defaultFTPHandlerCombobox.removeAllItems();
    }

    @Action
    public void defaultFTPHandlerComboboxClicked(NSPopUpButton sender) {
        String bundle = Objects.toString(sender.selectedItem().representedObject(), null);
        SchemeHandlerFactory.get().setDefaultHandler(
                new Application(bundle), Arrays.asList(Scheme.ftp.name(), Scheme.ftps.name())
        );
    }

    @Outlet
    private NSPopUpButton defaultSFTPHandlerCombobox;

    public void setDefaultSFTPHandlerCombobox(NSPopUpButton b) {
        this.defaultSFTPHandlerCombobox = b;
        this.defaultSFTPHandlerCombobox.setTarget(this.id());
        this.defaultSFTPHandlerCombobox.setAction(Foundation.selector("defaultSFTPHandlerComboboxClicked:"));
        this.defaultSFTPHandlerCombobox.removeAllItems();
    }

    @Action
    public void defaultSFTPHandlerComboboxClicked(NSPopUpButton sender) {
        String bundle = Objects.toString(sender.selectedItem().representedObject(), null);
        SchemeHandlerFactory.get().setDefaultHandler(
                new Application(bundle), Collections.singletonList(Scheme.sftp.name())
        );
    }

    @Outlet
    private NSPopUpButton defaultDownloadThrottleCombobox;

    public void setDefaultDownloadThrottleCombobox(NSPopUpButton b) {
        this.defaultDownloadThrottleCombobox = b;
        this.defaultDownloadThrottleCombobox.setTarget(this.id());
        this.defaultDownloadThrottleCombobox.setAction(Foundation.selector("defaultDownloadThrottleComboboxClicked:"));
        int bandwidth = (int) preferences.getDouble("queue.download.bandwidth.bytes");
        final StringTokenizer options = new StringTokenizer(preferences.getProperty("queue.bandwidth.options"), ",");
        while(options.hasMoreTokens()) {
            final String bytes = options.nextToken();
            this.defaultDownloadThrottleCombobox.addItemWithTitle(SizeFormatterFactory.get().format(Integer.parseInt(bytes)) + "/s");
            this.defaultDownloadThrottleCombobox.lastItem().setRepresentedObject(NSString.stringWithString(bytes).id());
        }
        if(-1 == bandwidth) {
            this.defaultDownloadThrottleCombobox.selectItemWithTag(new NSInteger(-1));
        }
        else {
            this.defaultDownloadThrottleCombobox.selectItemAtIndex(
                    this.defaultDownloadThrottleCombobox.menu().indexOfItemWithRepresentedObject(NSString.stringWithString(String.valueOf(bandwidth)).id()));
        }
    }

    @Action
    public void defaultDownloadThrottleComboboxClicked(NSPopUpButton sender) {
        String bytes = Objects.toString(sender.selectedItem().representedObject(), null);
        if(null == bytes) {
            preferences.setProperty("queue.download.bandwidth.bytes", -1);
        }
        else {
            preferences.setProperty("queue.download.bandwidth.bytes", Integer.parseInt(bytes));
        }
    }

    @Outlet
    private NSPopUpButton defaultUploadThrottleCombobox;

    public void setDefaultUploadThrottleCombobox(NSPopUpButton b) {
        this.defaultUploadThrottleCombobox = b;
        this.defaultUploadThrottleCombobox.setTarget(this.id());
        this.defaultUploadThrottleCombobox.setAction(Foundation.selector("defaultUploadThrottleComboboxClicked:"));
        int bandwidth = (int) preferences.getDouble("queue.upload.bandwidth.bytes");
        final StringTokenizer options = new StringTokenizer(preferences.getProperty("queue.bandwidth.options"), ",");
        while(options.hasMoreTokens()) {
            final String bytes = options.nextToken();
            this.defaultUploadThrottleCombobox.addItemWithTitle(SizeFormatterFactory.get().format(Integer.parseInt(bytes)) + "/s");
            this.defaultUploadThrottleCombobox.lastItem().setRepresentedObject(NSString.stringWithString(bytes).id());
        }
        if(-1 == bandwidth) {
            this.defaultUploadThrottleCombobox.selectItemWithTag(new NSInteger(-1));
        }
        else {
            this.defaultUploadThrottleCombobox.selectItemAtIndex(
                    this.defaultUploadThrottleCombobox.menu().indexOfItemWithRepresentedObject(NSString.stringWithString(String.valueOf(bandwidth)).id()));
        }
    }

    public void defaultUploadThrottleComboboxClicked(NSPopUpButton sender) {
        String bytes = Objects.toString(sender.selectedItem().representedObject(), null);
        if(null == bytes) {
            preferences.setProperty("queue.upload.bandwidth.bytes", -1);
        }
        else {
            preferences.setProperty("queue.upload.bandwidth.bytes", Integer.parseInt(bytes));
        }
    }

    @Outlet
    private NSButton updateCheckbox;

    public void setUpdateCheckbox(NSButton b) {
        this.updateCheckbox = b;
        this.updateCheckbox.setTarget(this.id());
        this.updateCheckbox.setAction(Foundation.selector("updateCheckboxClicked:"));
        this.updateCheckbox.setState(new NSInteger(preferences.getBoolean("update.check") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void updateCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("update.check", enabled);
    }

    @Outlet
    private NSButton updateAutoCheckbox;

    public void setUpdateAutoCheckbox(NSButton b) {
        this.updateCheckbox = b;
        this.updateCheckbox.setTarget(this.id());
        this.updateCheckbox.setAction(Foundation.selector("updateAutoCheckboxClicked:"));
        this.updateCheckbox.setState(new NSInteger(preferences.getBoolean("update.check.auto") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void updateAutoCheckboxClicked(final NSButton sender) {
        boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("update.check.auto", enabled);
    }

    @Outlet
    private NSButton updateCheckButton;

    public void setUpdateCheckButton(NSButton b) {
        this.updateCheckButton = b;
        this.updateCheckButton.setTarget(NSApplication.sharedApplication().delegate().id());
        this.updateCheckButton.setAction(Foundation.selector("updateMenuClicked:"));
    }

    @Outlet
    private NSPopUpButton updateFeedPopup;

    public void setUpdateFeedPopup(NSPopUpButton b) {
        this.updateFeedPopup = b;
        this.updateFeedPopup.removeAllItems();
        this.updateFeedPopup.setAction(Foundation.selector("updateFeedPopupClicked:"));
        this.updateFeedPopup.addItemWithTitle(LocaleFactory.localizedString("Release"));
        this.updateFeedPopup.lastItem().setRepresentedObject(NSString.stringWithString("release").id());
        if(preferences.getBoolean("update.feed.beta.enable")) {
            this.updateFeedPopup.addItemWithTitle(LocaleFactory.localizedString("Beta"));
            this.updateFeedPopup.lastItem().setRepresentedObject(NSString.stringWithString("beta").id());
        }
        if(preferences.getBoolean("update.feed.nightly.enable")) {
            this.updateFeedPopup.addItemWithTitle(LocaleFactory.localizedString("Snapshot Builds"));
            this.updateFeedPopup.lastItem().setRepresentedObject(NSString.stringWithString("nightly").id());
        }
        final String feed = preferences.getProperty("update.feed");
        NSInteger selected = this.updateFeedPopup.menu().indexOfItemWithRepresentedObject(NSString.stringWithString(feed).id());
        if(-1 == selected.intValue()) {
            log.warn("Invalid feed setting {}", feed);
            this.updateFeedPopup.selectItemAtIndex(this.updateFeedPopup.menu().indexOfItemWithRepresentedObject(NSString.stringWithString("release").id()));
        }
        else {
            this.updateFeedPopup.selectItemAtIndex(selected);
        }
    }

    @Action
    public void updateFeedPopupClicked(NSPopUpButton sender) {
        preferences.setProperty("update.feed", Objects.toString(sender.selectedItem().representedObject(), null));
    }

    @Outlet
    private NSPopUpButton defaultBucketLocation;

    public void setDefaultBucketLocation(NSPopUpButton b) {
        this.defaultBucketLocation = b;
        this.defaultBucketLocation.setAutoenablesItems(false);
        this.defaultBucketLocation.removeAllItems();
        final ProtocolFactory factory = ProtocolFactory.get();
        final Protocol protocol = factory.forType(factory.find(ProtocolFactory.BUNDLED_PROFILE_PREDICATE), Protocol.Type.s3);
        final Set<Location.Name> regions = null == protocol ? Collections.emptySet() : protocol.getRegions();
        regions.stream().sorted(Comparator.comparing(Location.Name::toString)).forEach(location -> {
            this.defaultBucketLocation.addItemWithTitle(location.toString());
            this.defaultBucketLocation.lastItem().setRepresentedObject(NSString.stringWithString(location.getIdentifier()).id());
        });
        this.defaultBucketLocation.setTarget(this.id());
        this.defaultBucketLocation.setAction(Foundation.selector("defaultBucketLocationClicked:"));
        this.defaultBucketLocation.selectItemAtIndex(
                this.defaultBucketLocation.indexOfItemWithRepresentedObject(NSString.stringWithString(preferences.getProperty("s3.location")).id()));
    }

    @Action
    public void defaultBucketLocationClicked(NSPopUpButton sender) {
        preferences.setProperty("s3.location", Objects.toString(sender.selectedItem().representedObject(), null));
    }

    @Outlet
    private NSPopUpButton defaultStorageClassPopup;

    public void setDefaultStorageClassPopup(NSPopUpButton b) {
        this.defaultStorageClassPopup = b;
        this.defaultStorageClassPopup.setAutoenablesItems(false);
        this.defaultStorageClassPopup.removeAllItems();
        final ProtocolFactory factory = ProtocolFactory.get();
        final Protocol protocol = factory.forType(factory.find(ProtocolFactory.BUNDLED_PROFILE_PREDICATE), Protocol.Type.s3);
        final Map<String, String> properties = null == protocol ? Collections.emptyMap() : protocol.getProperties();
        for(String s : PreferencesReader.toList(properties.get("s3.storage.class.options"))) {
            this.defaultStorageClassPopup.addItemWithTitle(LocaleFactory.localizedString(s, "S3"));
            this.defaultStorageClassPopup.lastItem().setRepresentedObject(NSString.stringWithString(s).id());
        }
        this.defaultStorageClassPopup.setTarget(this.id());
        this.defaultStorageClassPopup.setAction(Foundation.selector("defaultStorageClassPopupClicked:"));
        this.defaultStorageClassPopup.selectItemAtIndex(
                this.defaultStorageClassPopup.indexOfItemWithRepresentedObject(NSString.stringWithString(preferences.getProperty("s3.storage.class")).id()));
    }

    @Action
    public void defaultStorageClassPopupClicked(NSPopUpButton sender) {
        preferences.setProperty("s3.storage.class", Objects.toString(sender.selectedItem().representedObject(), null));
    }

    @Outlet
    private NSPopUpButton defaultEncryptionPopup;

    public void setDefaultEncryptionPopup(NSPopUpButton b) {
        this.defaultEncryptionPopup = b;
        this.defaultEncryptionPopup.setAutoenablesItems(false);
        this.defaultEncryptionPopup.removeAllItems();
        this.defaultEncryptionPopup.addItemWithTitle(LocaleFactory.localizedString("None"));
        this.defaultEncryptionPopup.lastItem().setRepresentedObject(NSString.stringWithString(S3EncryptionFeature.Algorithm.NONE.toString()).id());
        this.defaultEncryptionPopup.addItemWithTitle(LocaleFactory.localizedString(S3EncryptionFeature.SSE_AES256.getDescription(), "S3"));
        this.defaultEncryptionPopup.lastItem().setRepresentedObject(NSString.stringWithString(S3EncryptionFeature.SSE_AES256.toString()).id());
        this.defaultEncryptionPopup.addItemWithTitle(LocaleFactory.localizedString(KMSEncryptionFeature.SSE_KMS_DEFAULT.getDescription(), "S3"));
        this.defaultEncryptionPopup.lastItem().setRepresentedObject(NSString.stringWithString(KMSEncryptionFeature.SSE_KMS_DEFAULT.toString()).id());
        this.defaultEncryptionPopup.setTarget(this.id());
        this.defaultEncryptionPopup.setAction(Foundation.selector("defaultEncryptionPopupClicked:"));
        if(StringUtils.isEmpty(preferences.getProperty("s3.encryption.algorithm"))) {
            this.defaultEncryptionPopup.selectItemWithTitle(LocaleFactory.localizedString("None"));
        }
        else {
            this.defaultEncryptionPopup.selectItemAtIndex(
                    this.defaultEncryptionPopup.indexOfItemWithRepresentedObject(NSString.stringWithString(preferences.getProperty("s3.encryption.algorithm")).id()));
        }
    }

    @Action
    public void defaultEncryptionPopupClicked(NSPopUpButton sender) {
        preferences.setProperty("s3.encryption.algorithm", Objects.toString(sender.selectedItem().representedObject(), null));
    }

    @Outlet
    private NSPopUpButton cannedAclPopup;

    public void setCannedAclPopup(NSPopUpButton b) {
        this.cannedAclPopup = b;
        this.cannedAclPopup.setAutoenablesItems(false);
        this.cannedAclPopup.removeAllItems();
        this.cannedAclPopup.addItemWithTitle(LocaleFactory.localizedString("None"));
        this.cannedAclPopup.lastItem().setRepresentedObject(NSString.stringWithString("none").id());
        for(Acl acl : S3AccessControlListFeature.CANNED_LIST) {
            this.cannedAclPopup.addItemWithTitle(LocaleFactory.localizedString(acl.getCannedString(), "S3"));
            this.cannedAclPopup.lastItem().setRepresentedObject(NSString.stringWithString(acl.getCannedString()).id());
        }
        this.cannedAclPopup.setTarget(this.id());
        this.cannedAclPopup.setAction(Foundation.selector("cannedAclPopupClicked:"));

        this.cannedAclPopup.selectItemAtIndex(
                this.cannedAclPopup.indexOfItemWithRepresentedObject(NSString.stringWithString(preferences.getProperty("s3.acl.default")).id()));
    }

    @Action
    public void cannedAclPopupClicked(NSPopUpButton sender) {
        preferences.setProperty("s3.acl.default", Objects.toString(sender.selectedItem().representedObject(), null));
    }

    @Outlet
    private NSButton s3VersioningCheckbox;

    public void setS3VersioningCheckbox(NSButton b) {
        this.s3VersioningCheckbox = b;
        this.s3VersioningCheckbox.setTarget(this.id());
        this.s3VersioningCheckbox.setAction(Foundation.selector("s3VersioningCheckboxClicked:"));
        this.s3VersioningCheckbox.setState(new NSInteger(preferences.getBoolean("s3.listing.versioning.enable") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void s3VersioningCheckboxClicked(NSButton sender) {
        preferences.setProperty("s3.listing.versioning.enable", sender.state().intValue() == AppKitConstants.NSControlStateValueOn);
    }

    @Outlet
    private NSPopUpButton defaultBucketLocationGoogleStorage;

    public void setDefaultBucketLocationGoogleStorage(NSPopUpButton b) {
        this.defaultBucketLocationGoogleStorage = b;
        this.defaultBucketLocationGoogleStorage.setAutoenablesItems(false);
        this.defaultBucketLocationGoogleStorage.removeAllItems();
        final ProtocolFactory factory = ProtocolFactory.get();
        final Protocol protocol = factory.forType(factory.find(ProtocolFactory.BUNDLED_PROFILE_PREDICATE), Protocol.Type.googlestorage);
        final Set<Location.Name> regions = null == protocol ? Collections.emptySet() : protocol.getRegions();
        regions.stream().sorted(Comparator.comparing(Location.Name::toString)).forEach(location -> {
            this.defaultBucketLocationGoogleStorage.addItemWithTitle(location.toString());
            this.defaultBucketLocationGoogleStorage.lastItem().setRepresentedObject(NSString.stringWithString(location.getIdentifier()).id());
        });
        this.defaultBucketLocationGoogleStorage.setTarget(this.id());
        this.defaultBucketLocationGoogleStorage.setAction(Foundation.selector("defaultBucketLocationGoogleStorageClicked:"));
        this.defaultBucketLocationGoogleStorage.selectItemAtIndex(
                this.defaultBucketLocationGoogleStorage.indexOfItemWithRepresentedObject(NSString.stringWithString(preferences.getProperty("googlestorage.location")).id()));
    }

    @Action
    public void defaultBucketLocationGoogleStorageClicked(NSPopUpButton sender) {
        preferences.setProperty("googlestorage.location", Objects.toString(sender.selectedItem().representedObject(), null));
    }

    @Outlet
    private NSPopUpButton defaultStorageClassPopupGoogleStorage;

    public void setDefaultStorageClassPopupGoogleStorage(NSPopUpButton b) {
        this.defaultStorageClassPopupGoogleStorage = b;
        this.defaultStorageClassPopupGoogleStorage.setAutoenablesItems(false);
        this.defaultStorageClassPopupGoogleStorage.removeAllItems();
        for(String s : preferences.getList("googlestorage.storage.class.options")) {
            this.defaultStorageClassPopupGoogleStorage.addItemWithTitle(LocaleFactory.localizedString(s, "S3"));
            this.defaultStorageClassPopupGoogleStorage.lastItem().setRepresentedObject(NSString.stringWithString(s).id());
        }
        this.defaultStorageClassPopupGoogleStorage.setTarget(this.id());
        this.defaultStorageClassPopupGoogleStorage.setAction(Foundation.selector("defaultStorageClassPopupGoogleStorageClicked:"));
        this.defaultStorageClassPopupGoogleStorage.selectItemAtIndex(
                this.defaultStorageClassPopupGoogleStorage.indexOfItemWithRepresentedObject(NSString.stringWithString(preferences.getProperty("googlestorage.storage.class")).id()));
    }

    @Action
    public void defaultStorageClassPopupGoogleStorageClicked(NSPopUpButton sender) {
        preferences.setProperty("googlestorage.storage.class", Objects.toString(sender.selectedItem().representedObject(), null));
    }

    @Outlet
    private NSPopUpButton cannedAclPopupGoogleStorage;

    public void setCannedAclPopupGoogleStorage(NSPopUpButton b) {
        this.cannedAclPopupGoogleStorage = b;
        this.cannedAclPopupGoogleStorage.setAutoenablesItems(false);
        this.cannedAclPopupGoogleStorage.removeAllItems();
        this.cannedAclPopupGoogleStorage.addItemWithTitle(LocaleFactory.localizedString("None"));
        this.cannedAclPopupGoogleStorage.lastItem().setRepresentedObject(NSString.stringWithString("none").id());
        for(Acl acl : GoogleStorageAccessControlListFeature.CANNED_LIST) {
            this.cannedAclPopupGoogleStorage.addItemWithTitle(LocaleFactory.localizedString(acl.getCannedString(), "S3"));
            this.cannedAclPopupGoogleStorage.lastItem().setRepresentedObject(NSString.stringWithString(acl.getCannedString()).id());
        }
        this.cannedAclPopupGoogleStorage.setTarget(this.id());
        this.cannedAclPopupGoogleStorage.setAction(Foundation.selector("cannedAclPopupGoogleStorageClicked:"));

        this.cannedAclPopupGoogleStorage.selectItemAtIndex(this.cannedAclPopupGoogleStorage.indexOfItemWithRepresentedObject(NSString.stringWithString(preferences.getProperty("googlestorage.acl.default")).id()));
    }

    @Action
    public void cannedAclPopupGoogleStorageClicked(NSPopUpButton sender) {
        preferences.setProperty("googlestorage.acl.default", Objects.toString(sender.selectedItem().representedObject(), null));
    }

    @Outlet
    private NSPopUpButton languagePopup;

    public void setLanguagePopup(NSPopUpButton b) {
        this.languagePopup = b;
        this.languagePopup.removeAllItems();
        this.languagePopup.setTarget(this.id());
        this.languagePopup.setAction(Foundation.selector("languagePopupClicked:"));
        this.languagePopup.addItemWithTitle(LocaleFactory.localizedString("Default"));
        this.languagePopup.menu().addItem(NSMenuItem.separatorItem());
        String custom = null;
        if(preferences.systemLocales().size() > 1) {
            // No user default application scope single value of AppleLanguages property is set but a list
            // of preferred languages from system preferences is returned.
            this.languagePopup.selectItemWithTitle(LocaleFactory.localizedString("Default"));
        }
        else {
            // Custom language set for this application identifier
            custom = preferences.locale();
        }
        for(String identifier : preferences.applicationLocales()) {
            this.languagePopup.addItemWithTitle(preferences.getDisplayName(identifier));
            this.languagePopup.lastItem().setRepresentedObject(NSString.stringWithString(identifier).id());
            if(identifier.equals(custom)) {
                this.languagePopup.selectItem(this.languagePopup.lastItem());
            }
        }
    }

    @Action
    public void languagePopupClicked(NSPopUpButton sender) {
        LocaleFactory.get().setDefault(Objects.toString(sender.selectedItem().representedObject(), null));
    }

    @Outlet
    private NSButton useProxiesButton;

    public void setUseProxiesButton(NSButton b) {
        this.useProxiesButton = b;
        this.useProxiesButton.setTarget(this.id());
        this.useProxiesButton.setAction(Foundation.selector("useProxiesButtonClicked:"));
        this.useProxiesButton.setState(new NSInteger(preferences.getBoolean("connection.proxy.enable") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void useProxiesButtonClicked(NSButton sender) {
        final boolean enabled = sender.state().intValue() == AppKitConstants.NSControlStateValueOn;
        preferences.setProperty("connection.proxy.enable", enabled);
        this.configureProxiesButton.setEnabled(enabled);
    }

    @Outlet
    private NSButton configureProxiesButton;

    public void setConfigureProxiesButton(NSButton b) {
        this.configureProxiesButton = b;
        this.configureProxiesButton.setTarget(this.id());
        this.configureProxiesButton.setAction(Foundation.selector("configureProxiesButtonClicked:"));
        this.configureProxiesButton.setEnabled(preferences.getBoolean("connection.proxy.enable"));
    }

    @Action
    public void configureProxiesButtonClicked(NSButton sender) {
        ProxyConfigurationFactory.get().configure();
    }

    @Outlet
    private NSButton logCheckbox;
    @Outlet
    private NSButton logShowButton;

    public void setLogCheckbox(final NSButton b) {
        this.logCheckbox = b;
        this.logCheckbox.setTarget(this.id());
        this.logCheckbox.setAction(Foundation.selector("logCheckboxClicked:"));
        this.logCheckbox.setState(new NSInteger(Level.DEBUG.equals(LoggerContext.getContext(false).getConfiguration().getRootLogger().getLevel()) ?
                AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void logCheckboxClicked(final NSButton sender) {
        switch(sender.state().intValue()) {
            case (int) AppKitConstants.NSControlStateValueOn:
                preferences.setLogging(Level.DEBUG.toString());
                break;
            default:
                preferences.resetLogging();
                break;
        }
    }

    public void setLogShowButton(final NSButton b) {
        this.logShowButton = b;
        this.logShowButton.setTitle(LocaleFactory.localizedString("Show in Finder", "Localizable"));
        this.logShowButton.setTarget(this.id());
        this.logShowButton.setAction(Foundation.selector("logShowButtonClicked:"));
    }

    @Action
    public void logShowButtonClicked(final NSButton sender) {
        sender.setEnabled(false);
        Executors.newSingleThreadExecutor().submit(new Callable<Void>() {
            @Override
            public Void call() {
                try {
                    final Local file = LocalFactory.get(LogDirectoryFinderFactory.get().find().getAbsolute(), String.format("%s.log", StringUtils.replaceChars(StringUtils.lowerCase(
                            preferences.getProperty("application.name")), StringUtils.SPACE, StringUtils.EMPTY)));
                    if(!RevealServiceFactory.get().reveal(file)) {
                        log.warn("Failure reveal log file {}", file);
                    }
                }
                finally {
                    invoke(new DefaultMainAction() {
                        @Override
                        public void run() {
                            sender.setEnabled(true);
                        }
                    });
                }
                return null;
            }
        });
    }

    @Outlet
    private NSButton cryptomatorAutodetectCheckbox;

    public void setCryptomatorAutodetectCheckbox(final NSButton cryptomatorAutodetectCheckbox) {
        this.cryptomatorAutodetectCheckbox = cryptomatorAutodetectCheckbox;
        this.cryptomatorAutodetectCheckbox.setTarget(this.id());
        this.cryptomatorAutodetectCheckbox.setAction(Foundation.selector("cryptomatorAutodetectCheckboxClicked:"));
        this.cryptomatorAutodetectCheckbox.setState(new NSInteger(preferences.getBoolean("cryptomator.vault.autodetect") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void cryptomatorAutodetectCheckboxClicked(NSButton sender) {
        preferences.setProperty("cryptomator.vault.autodetect", sender.state().intValue() == AppKitConstants.NSControlStateValueOn);
    }

    @Outlet
    private NSButton cryptomatorKeychainCheckbox;

    public void setCryptomatorKeychainCheckbox(final NSButton cryptomatorKeychainCheckbox) {
        this.cryptomatorKeychainCheckbox = cryptomatorKeychainCheckbox;
        this.cryptomatorKeychainCheckbox.setTarget(this.id());
        this.cryptomatorKeychainCheckbox.setAction(Foundation.selector("cryptomatorKeychainCheckboxClicked:"));
        this.cryptomatorKeychainCheckbox.setState(new NSInteger(preferences.getBoolean("cryptomator.vault.keychain") ? AppKitConstants.NSControlStateValueOn : AppKitConstants.NSControlStateValueOff));
    }

    @Action
    public void cryptomatorKeychainCheckboxClicked(NSButton sender) {
        preferences.setProperty("cryptomator.vault.keychain", sender.state().intValue() == AppKitConstants.NSControlStateValueOn);
    }
}
