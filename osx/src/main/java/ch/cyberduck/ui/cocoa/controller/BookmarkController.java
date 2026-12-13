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

import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.appkit.NSView;
import org.rococoa.cocoa.appkit.NSTokenField;
import org.rococoa.cocoa.appkit.NSTextView;
import org.rococoa.cocoa.appkit.NSTextFieldCell;
import org.rococoa.cocoa.appkit.NSTextField;
import org.rococoa.cocoa.appkit.NSText;
import org.rococoa.cocoa.appkit.NSTabViewItem;
import org.rococoa.cocoa.appkit.NSTabView;
import org.rococoa.cocoa.appkit.NSSecureTextField;
import org.rococoa.cocoa.appkit.NSPopUpButton;
import org.rococoa.cocoa.appkit.NSOpenPanel;
import org.rococoa.cocoa.appkit.NSMenuItem;
import org.rococoa.cocoa.appkit.NSImage;
import org.rococoa.cocoa.appkit.NSFont;
import org.rococoa.cocoa.appkit.NSControl;
import org.rococoa.cocoa.appkit.AppKitConstants;
import org.rococoa.cocoa.appkit.NSCell;
import org.rococoa.cocoa.appkit.NSButton;
import ch.cyberduck.binding.TabViewDelegate;
import org.rococoa.cocoa.appkit.NSBundleNibLoadingDeprecated;
import ch.cyberduck.binding.FoundationFactory;
import org.rococoa.cocoa.appkit.NSImageView;
import org.rococoa.cocoa.foundation.NSString;
import ch.cyberduck.binding.Action;
import ch.cyberduck.binding.Outlet;
import ch.cyberduck.binding.SheetController;
import ch.cyberduck.binding.SheetCallback;
import org.rococoa.cocoa.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSAttributedString;
import org.rococoa.cocoa.foundation.NSBundle;
import org.rococoa.cocoa.foundation.NSData;
import org.rococoa.cocoa.foundation.NSEnumerator;
import org.rococoa.cocoa.foundation.NSNotification;
import org.rococoa.cocoa.foundation.NSNotificationCenter;
import org.rococoa.cocoa.foundation.NSObject;
import org.rococoa.cocoa.foundation.NSURL;
import ch.cyberduck.core.*;
import ch.cyberduck.core.diagnostics.Reachability;
import ch.cyberduck.core.diagnostics.ReachabilityDiagnosticsFactory;
import ch.cyberduck.core.diagnostics.ReachabilityFactory;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.HostParserException;
import ch.cyberduck.core.ftp.FTPConnectMode;
import ch.cyberduck.core.local.BrowserLauncherFactory;
import ch.cyberduck.core.local.FilesystemBookmarkResolverFactory;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.resources.IconCacheFactory;
import ch.cyberduck.core.sftp.auth.SFTPGssApiAuthentication;
import ch.cyberduck.core.sftp.openssh.OpenSSHPrivateKeyConfigurator;
import ch.cyberduck.core.ssl.DelegatingCertificateStoreX509KeyManager;
import ch.cyberduck.core.threading.AbstractBackgroundAction;
import ch.cyberduck.ui.LoginInputValidator;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.rococoa.Foundation;
import org.rococoa.ID;
import org.rococoa.Rococoa;
import org.rococoa.Selector;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSSize;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TimeZone;

public abstract class BookmarkController extends SheetController implements TabViewDelegate {
    private static final Logger log = LogManager.getLogger(BookmarkController.class);

    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");

    private static final String TIMEZONE_CONTINENT_PREFIXES =
            "^(Africa|America|Asia|Atlantic|Australia|Europe|Indian|Pacific)/.*";

    private final ProtocolFactory protocols = ProtocolFactory.get();
    private final List<BookmarkObserver> observers = new ArrayList<>();
    private final Host bookmark;
    private final LoginInputValidator validator;
    private final LoginOptions options;

    private final NSNotificationCenter notificationCenter
            = NSNotificationCenter.CLASS.defaultCenter();

    private final HostPasswordStore keychain
            = PasswordStoreFactory.get();

    // List of certificates with private key
    private final Set<String> certificates = new LinkedHashSet<>();
    private boolean certificatesLoaded;

    @Outlet
    private NSTabView tabView;
    @Outlet
    private NSView contentView;
    @Outlet
    private NSView containerOptionsView;
    @Outlet
    private NSPopUpButton protocolPopup;
    @Outlet
    private NSTextField hostField;
    @Outlet
    private NSImageView alertIcon;
    @Outlet
    private NSTextField portField;
    @Outlet
    private NSTextField pathField;
    @Outlet
    private NSTextField usernameField;
    @Outlet
    private NSTextField usernameLabel;
    @Outlet
    private NSSecureTextField passwordField;
    @Outlet
    private NSTextField passwordLabel;
    @Outlet
    private NSButton anonymousCheckbox;
    @Outlet
    private NSPopUpButton privateKeyPopup;
    @Outlet
    private NSOpenPanel privateKeyOpenPanel;
    @Outlet
    private NSTextField nicknameField;
    @Outlet
    private NSTokenField labelsField;
    @Outlet
    private NSTextView commentField;
    @Outlet
    private NSPopUpButton certificatePopup;
    @Outlet
    private NSPopUpButton timezonePopup;
    @Outlet
    private NSPopUpButton encodingPopup;
    @Outlet
    private NSPopUpButton ftpModePopup;
    @Outlet
    private NSTextField webURLField;
    @Outlet
    private NSButton webUrlImage;
    @Outlet
    private NSTextField kerberosRealmField;

    public BookmarkController(final Host bookmark, final LoginInputValidator validator, final LoginOptions options) {
        this.bookmark = bookmark;
        this.validator = validator;
        this.options = options;
    }

    @Override
    public void invalidate() {
        observers.clear();
        super.invalidate();
    }

    @Override
    public void loadBundle() {
        if(!awaked) {
            if(!NSBundleNibLoadingDeprecated.CLASS.loadNibNamed_owner("Bookmark", this.id())) {
                throw new FactoryException(String.format("Failure loading %s.xib", "Bookmark"));
            }
        }
        super.loadBundle();
    }

    @Override
    protected abstract String getBundleName();

    @Override
    public void awakeFromNib() {
        super.awakeFromNib();
        this.update();
    }

    public interface BookmarkObserver {
        void change(final Host bookmark);
    }

    /**
     * Notify all observers
     */
    protected void update() {
        for(BookmarkObserver observer : observers) {
            observer.change(bookmark);
        }
    }

    public void addObserver(final BookmarkObserver observer) {
        observers.add(observer);
    }

    @Override
    public void windowDidBecomeKey(final NSNotification notification) {
        super.windowDidBecomeKey(notification);
        this.loadCertificateAliases();
    }

    /**
     * Load once in background when on screen to allow sheet with PIN prompt to read certificates from hardware token
     */
    private void loadCertificateAliases() {
        if(certificatesLoaded || !options.certificate) {
            return;
        }
        final org.rococoa.cocoa.appkit.NSWindow parent = certificatePopup.window();
        if(null == parent || !parent.isVisible()) {
            // Not on screen yet
            return;
        }
        certificatesLoaded = true;
        log.debug("Loading certificate aliases for bookmark {}", bookmark);
        this.background(new AbstractBackgroundAction<List<String>>() {
            @Override
            public List<String> run() {
                return new DelegatingCertificateStoreX509KeyManager(CertificateIdentityCallback.noop, bookmark,
                        CertificateStoreFactory.get(), LoginCallbackFactory.get(BookmarkController.this)).list();
            }

            @Override
            public void cleanup(final List<String> result, final BackgroundException failure) {
                certificates.addAll(result);
                update();
                super.cleanup(result, failure);
            }
        });
    }

    public void focus() {
        if(bookmark.getProtocol().isHostnameConfigurable()) {
            window.makeFirstResponder(hostField);
        }
        else {
            if(options.user) {
                window.makeFirstResponder(usernameField);
            }
            if(options.password && !StringUtils.isBlank(bookmark.getCredentials().getUsername())) {
                window.makeFirstResponder(passwordField);
            }
        }
        super.focus();
        // Invoked after popover is shown
        this.loadCertificateAliases();
    }

    @Override
    public NSView view() {
        return contentView;
    }

    @Outlet
    public void setTabView(final NSTabView tabView) {
        this.tabView = tabView;
        this.tabView.setDelegate(this.id());
    }

    @Override
    public void tabView_didSelectTabViewItem(final NSTabView view, final NSTabViewItem item) {
        this.resize();
    }

    public NSView getContentView() {
        return contentView;
    }

    @Outlet
    public void setContentView(final NSView contentView) {
        this.contentView = contentView;
    }

    public NSView getContainerOptionsView() {
        return containerOptionsView;
    }

    @Outlet
    public void setContainerOptionsView(final NSView containerOptionsView) {
        this.containerOptionsView = containerOptionsView;
    }

    @Outlet
    public void setProtocolPopup(final NSPopUpButton button) {
        this.protocolPopup = button;
        this.protocolPopup.setEnabled(true);
        this.protocolPopup.setAutoenablesItems(false);
        this.protocolPopup.setTarget(this.id());
        this.protocolPopup.setAction(Foundation.selector("protocolSelectionChanged:"));
        this.protocolPopup.removeAllItems();
        for(Protocol protocol : protocols.find(new DefaultProtocolPredicate(EnumSet.of(Protocol.Type.ftp, Protocol.Type.sftp, Protocol.Type.dav, Protocol.Type.smb)))) {
            this.addProtocol(protocol);
        }
        this.protocolPopup.menu().addItem(NSMenuItem.CLASS.separatorItem());
        for(Protocol protocol : protocols.find(new DefaultProtocolPredicate(EnumSet.of(Protocol.Type.s3, Protocol.Type.swift, Protocol.Type.azure, Protocol.Type.b2, Protocol.Type.googlestorage)))) {
            this.addProtocol(protocol);
        }
        this.protocolPopup.menu().addItem(NSMenuItem.CLASS.separatorItem());
        for(Protocol protocol : protocols.find(new DefaultProtocolPredicate(EnumSet.of(Protocol.Type.dropbox, Protocol.Type.box, Protocol.Type.onedrive, Protocol.Type.googledrive, Protocol.Type.nextcloud, Protocol.Type.owncloud, Protocol.Type.dracoon, Protocol.Type.brick)))) {
            this.addProtocol(protocol);
        }
        this.protocolPopup.menu().addItem(NSMenuItem.CLASS.separatorItem());
        for(Protocol protocol : protocols.find(new DefaultProtocolPredicate(EnumSet.of(Protocol.Type.file)))) {
            this.addProtocol(protocol);
        }
        this.protocolPopup.menu().addItem(NSMenuItem.CLASS.separatorItem());
        for(Protocol protocol : protocols.find(new ProfileProtocolPredicate())) {
            this.addProtocol(protocol);
        }
        this.addObserver(bookmark -> protocolPopup.selectItemAtIndex(protocolPopup.indexOfItemWithRepresentedObject(NSString.CLASS.stringWithString(String.valueOf(bookmark.getProtocol().hashCode())).id())));
        if(HostPreferencesFactory.get(bookmark).getBoolean("preferences.profiles.enable")) {
            this.protocolPopup.menu().addItem(NSMenuItem.CLASS.separatorItem());
            this.protocolPopup.addItemWithTitle(String.format("%s%s", LocaleFactory.localizedString("More Options", "Bookmark"), "…"));
        }
    }

    private void addProtocol(final Protocol protocol) {
        final String title = protocol.getDescription();
        this.protocolPopup.addItemWithTitle(title);
        this.protocolPopup.lastItem().setRepresentedObject(NSString.CLASS.stringWithString(String.valueOf(protocol.hashCode())).id());
        this.protocolPopup.lastItem().setImage(IconCacheFactory.<NSImage>get().iconNamed(protocol.icon(), 16));
        if(protocol.isDeprecated()) {
            this.protocolPopup.lastItem().setEnabled(false);
        }
    }

    @Action
    public void protocolSelectionChanged(final NSPopUpButton sender) {
        if(null == sender.selectedItem().representedObject()) {
            final PreferencesController controller = PreferencesControllerFactory.instance();
            controller.display();
            controller.setSelectedPanel(PreferencesController.PreferencesToolbarItem.profiles.name());
        }
        else {
            final Protocol selected = protocols.forName(sender.selectedItem().representedObject().toString());
            final String hostname = HostnameConfiguratorFactory.get(selected).getHostname(selected.getDefaultHostname());
            if(StringUtils.isNotBlank(hostname)) {
                // Prefill with default hostname
                bookmark.setHostname(hostname);
            }
            if(Objects.equals(bookmark.getDefaultPath(), bookmark.getProtocol().getDefaultPath()) || !selected.isPathConfigurable()) {
                bookmark.setDefaultPath(selected.getDefaultPath());
            }
            log.debug("Protocol selection changed to {}", selected);
            bookmark.setProtocol(selected);
            bookmark.setPort(HostnameConfiguratorFactory.get(selected).getPort(bookmark.getHostname()));
            if(!selected.isAnonymousConfigurable() && bookmark.getCredentials().isAnonymousLogin()) {
                // Anonymous login not supported by selected protocol
                this.resetAnonymousLogin();
            }
            bookmark.setCredentials(CredentialsConfiguratorFactory.get(selected).configure(bookmark));
            options.configure(selected);
            if(options.certificate) {
                this.loadCertificateAliases();
            }
            validator.configure(selected);
        }
        this.update();
    }

    @Outlet
    public void setNicknameField(final NSTextField f) {
        this.nicknameField = f;
        notificationCenter.addObserver_selector_name_object(this.id(),
                Foundation.selector("nicknameFieldDidChange:"),
                AppKitConstants.NSControlTextDidChangeNotification().toString(),
                f.id());
        this.addObserver(bookmark -> updateField(nicknameField, BookmarkNameProvider.toString(bookmark)));
    }

    @Action
    public void nicknameFieldDidChange(final NSNotification sender) {
        bookmark.setNickname(nicknameField.stringValue());
        this.update();
    }

    @Outlet
    public void setLabelsField(final NSTokenField f) {
        this.labelsField = f;
        notificationCenter.addObserver_selector_name_object(this.id(),
                Foundation.selector("tokenFieldDidChange:"),
                AppKitConstants.NSControlTextDidEndEditingNotification().toString(),
                f.id());
        this.addObserver(bookmark -> {
            if(bookmark.getLabels().isEmpty()) {
                f.setObjectValue(NSArray.CLASS.array().id());
            }
            else {
                f.setObjectValue(FoundationFactory.array(bookmark.getLabels().toArray(new String[bookmark.getLabels().size()])).id());
            }
        });
    }

    @Action
    public void tokenFieldDidChange(final NSNotification sender) {
        final Set<String> labels = new HashSet<>();
        final NSArray dict = Rococoa.cast(labelsField.objectValue(), NSArray.class);
        final NSEnumerator i = dict.objectEnumerator();
        NSObject next;
        while(null != (next = i.nextObject())) {
            labels.add(next.toString());
        }
        bookmark.setLabels(labels);
        this.update();
    }

    @Outlet
    public void setCommentField(final NSTextView field) {
        this.commentField = field;
        this.commentField.setFont(NSFont.CLASS.userFixedPitchFontOfSize(new CGFloat(11f)));
        this.notificationCenter.addObserver_selector_name_object(this.id(),
                Foundation.selector("commentInputDidChange:"),
                AppKitConstants.NSTextDidChangeNotification().toString(),
                field.id());
        this.addObserver(bookmark -> {
            // Do not replace unchanged text to preserve the selection while typing
            if(!StringUtils.defaultString(bookmark.getComment()).equals(commentField.string())) {
                updateField(commentField, bookmark.getComment());
            }
        });
    }

    @Action
    public void commentInputDidChange(final NSNotification sender) {
        bookmark.setComment(commentField.textStorage().string());
        this.update();
    }

    @Outlet
    public void setHostField(final NSTextField field) {
        this.hostField = field;
        this.notificationCenter.addObserver_selector_name_object(this.id(),
                Foundation.selector("hostFieldDidChange:"),
                AppKitConstants.NSControlTextDidChangeNotification().toString(),
                field.id());
        this.addObserver(bookmark -> {
            updateField(hostField, bookmark.getHostname());
            hostField.setEnabled(bookmark.getProtocol().isHostnameConfigurable());
            hostField.setPlaceholderString(bookmark.getProtocol().getHostnamePlaceholder());
        });
    }

    @Action
    public void hostFieldDidChange(final NSNotification sender) {
        final String input = hostField.stringValue();
        if(Scheme.isURL(input)) {
            try {
                final Host parsed = HostParser.parse(input);
                if(!bookmark.getProtocol().getScheme().equals(parsed.getProtocol().getScheme())) {
                    bookmark.setProtocol(parsed.getProtocol());
                }
                bookmark.setHostname(parsed.getHostname());
                bookmark.setPort(parsed.getPort());
                bookmark.setDefaultPath(parsed.getDefaultPath());
            }
            catch(HostParserException e) {
                e.getProtocol().ifPresent(p -> {
                    bookmark.setHostname("");
                    bookmark.setProtocol(p);
                });
                log.warn(e);
            }
        }
        else {
            bookmark.setHostname(input);
            bookmark.setCredentials(CredentialsConfiguratorFactory.get(bookmark.getProtocol()).configure(bookmark));
        }
        this.update();
    }

    @Outlet
    public void setAlertIcon(final NSImageView button) {
        this.alertIcon = button;
        this.alertIcon.setImage(null);
        this.addObserver(new BookmarkObserver() {
            private final Reachability reachability = ReachabilityFactory.get();

            @Override
            public void change(final Host bookmark) {
                if(StringUtils.isNotBlank(bookmark.getHostname())) {
                    background(new AbstractBackgroundAction<Boolean>() {
                        @Override
                        public Boolean run() {
                            return reachability.isReachable(bookmark);
                        }

                        @Override
                        public void cleanup(final Boolean result, final BackgroundException failure) {
                            alertIcon.setImage(result ? null : IconCacheFactory.<NSImage>get().iconNamed("NSCaution", 16));
                            super.cleanup(result, failure);
                        }
                    });
                }
                else {
                    alertIcon.setImage(IconCacheFactory.<NSImage>get().iconNamed("NSCaution", 16));
                }
            }
        });
    }

    @Action
    public void launchNetworkAssistant(final NSButton sender) {
        ReachabilityDiagnosticsFactory.get().diagnose(bookmark);
    }

    public void setPortField(final NSTextField field) {
        this.portField = field;
        this.notificationCenter.addObserver_selector_name_object(this.id(),
                Foundation.selector("portInputDidChange:"),
                AppKitConstants.NSControlTextDidChangeNotification().toString(),
                portField.id());
        this.addObserver(bookmark -> {
            updateField(portField, String.valueOf(bookmark.getPort()));
            portField.setEnabled(bookmark.getProtocol().isPortConfigurable());
        });
    }

    @Action
    public void portInputDidChange(final NSNotification sender) {
        try {
            bookmark.setPort(Integer.parseInt(portField.stringValue()));
        }
        catch(NumberFormatException e) {
            bookmark.setPort(-1);
        }
        this.update();
    }

    @Outlet
    public void setPathField(final NSTextField field) {
        this.pathField = field;
        this.notificationCenter.addObserver_selector_name_object(this.id(),
                Foundation.selector("pathInputDidChange:"),
                AppKitConstants.NSControlTextDidChangeNotification().toString(),
                pathField.id());
        this.addObserver(bookmark -> {
            updateField(pathField, bookmark.getDefaultPath());
            pathField.setEnabled(bookmark.getProtocol().isPathConfigurable());
            pathField.setPlaceholderString(bookmark.getProtocol().getPathPlaceholder());
        });
    }

    @Action
    public void pathInputDidChange(final NSNotification sender) {
        bookmark.setDefaultPath(pathField.stringValue());
        this.update();
    }

    @Outlet
    public void setUsernameField(final NSTextField field) {
        this.usernameField = field;
        this.notificationCenter.addObserver_selector_name_object(this.id(),
                Foundation.selector("usernameFieldTextDidEndEditing:"),
                AppKitConstants.NSControlTextDidEndEditingNotification().toString(),
                usernameField.id());
        this.addObserver(bookmark -> {
            updateField(usernameField, bookmark.getCredentials().getUsername());
            usernameField.setPlaceholderString(bookmark.getProtocol().getUsernamePlaceholder());
            usernameField.setEnabled(options.user && !bookmark.getCredentials().isAnonymousLogin());
        });
    }

    @Action
    public void usernameFieldTextDidEndEditing(final NSNotification sender) {
        bookmark.getCredentials().setUsername(StringUtils.trim(usernameField.stringValue()));
        bookmark.setCredentials(CredentialsConfiguratorFactory.get(bookmark.getProtocol()).configure(bookmark));
        this.update();
    }

    @Outlet
    public void setUsernameLabel(final NSTextField label) {
        this.usernameLabel = label;
        this.addObserver(bookmark -> usernameLabel.setAttributedStringValue(FoundationFactory.attributedString(
                String.format("%s:", bookmark.getProtocol().getUsernamePlaceholder()),
                TRUNCATE_TAIL_ATTRIBUTES
        )));
    }

    @Outlet
    public void setAnonymousCheckbox(final NSButton button) {
        this.anonymousCheckbox = button;
        this.anonymousCheckbox.setTarget(this.id());
        this.anonymousCheckbox.setAction(Foundation.selector("anonymousCheckboxClicked:"));
        this.addObserver(bookmark -> {
            anonymousCheckbox.setEnabled(options.anonymous);
            anonymousCheckbox.setState(new NSInteger(bookmark.getCredentials().isAnonymousLogin() ? AppKitConstants.NSOnState : AppKitConstants.NSOffState));
        });
    }

    @Action
    public void anonymousCheckboxClicked(final NSButton sender) {
        if(sender.state().intValue() == AppKitConstants.NSOnState) {
            bookmark.getCredentials().setUsername(HostPreferencesFactory.get(bookmark).getProperty("connection.login.anon.name"));
            bookmark.getCredentials().setPassword(HostPreferencesFactory.get(bookmark).getProperty("connection.login.anon.pass"));
        }
        if(sender.state().intValue() == AppKitConstants.NSOffState) {
            this.resetAnonymousLogin();
        }
        this.update();
    }

    /**
     * Replace anonymous credentials with default username and no password
     */
    private void resetAnonymousLogin() {
        if(HostPreferencesFactory.get(bookmark).getProperty("connection.login.name").equals(
                HostPreferencesFactory.get(bookmark).getProperty("connection.login.anon.name"))) {
            bookmark.getCredentials().setUsername(StringUtils.EMPTY);
        }
        else {
            bookmark.getCredentials().setUsername(HostPreferencesFactory.get(bookmark).getProperty("connection.login.name"));
        }
        bookmark.getCredentials().setPassword(null);
    }

    @Outlet
    public void setPasswordField(final NSSecureTextField field) {
        this.passwordField = field;
        this.notificationCenter.addObserver_selector_name_object(this.id(),
                Foundation.selector("passwordFieldTextDidEndEditing:"),
                AppKitConstants.NSControlTextDidEndEditingNotification().toString(),
                field.id());
        this.addObserver(bookmark -> {
            passwordField.setPlaceholderString(options.getPasswordPlaceholder());
            passwordField.setEnabled(this.isPasswordEditable() && !bookmark.getCredentials().isAnonymousLogin());
            if(options.password && options.keychain) {
                if(StringUtils.isBlank(bookmark.getHostname())) {
                    return;
                }
                if(StringUtils.isBlank(bookmark.getCredentials().getUsername())) {
                    return;
                }
                // Password is read from keychain and never kept in the model; empty if none saved
                this.setPasswordFromKeychain(keychain.findLoginPassword(bookmark));
            }
        });
    }

    /**
     * @param password Password found in keychain or null
     */
    protected void setPasswordFromKeychain(final String password) {
        updateField(passwordField, StringUtils.defaultString(password));
    }

    /**
     * @return True if password field can be edited
     */
    protected boolean isPasswordEditable() {
        return options.password && options.keychain;
    }

    @Action
    public void passwordFieldTextDidEndEditing(NSNotification notification) {
        if(options.keychain) {
            if(StringUtils.isBlank(bookmark.getHostname())) {
                return;
            }
            if(StringUtils.isBlank(bookmark.getCredentials().getUsername())) {
                return;
            }
            if(StringUtils.isBlank(passwordField.stringValue())) {
                keychain.deleteLoginPassword(bookmark);
                return;
            }
            keychain.addLoginPassword(bookmark,
                    // Remove control characters (char &lt;= 32) from both ends
                    StringUtils.strip(passwordField.stringValue()));
        }
    }

    @Outlet
    public void setPasswordLabel(final NSTextField passwordLabel) {
        this.passwordLabel = passwordLabel;
        this.addObserver(bookmark -> passwordLabel.setAttributedStringValue(FoundationFactory.attributedString(
                String.format("%s:", options.getPasswordPlaceholder()), TRUNCATE_TAIL_ATTRIBUTES
        )));
    }

    @Outlet
    public void setCertificatePopup(final NSPopUpButton button) {
        this.certificatePopup = button;
        this.certificatePopup.setTarget(this.id());
        final Selector action = Foundation.selector("certificateSelectionChanged:");
        this.certificatePopup.setAction(action);
        this.addObserver(bookmark -> {
            certificatePopup.setEnabled(options.certificate);
            certificatePopup.removeAllItems();
            certificatePopup.addItemWithTitle(LocaleFactory.localizedString("None"));
            certificatePopup.lastItem().setRepresentedObject(NSString.CLASS.stringWithString(StringUtils.EMPTY).id());
            if(options.certificate) {
                certificatePopup.menu().addItem(NSMenuItem.CLASS.separatorItem());
                for(String certificate : certificates) {
                    certificatePopup.addItemWithTitle(certificate);
                    certificatePopup.lastItem().setRepresentedObject(NSString.CLASS.stringWithString(certificate).id());
                }
                final String saved = bookmark.getCredentials().getCertificate();
                if(StringUtils.isNotBlank(saved) && !certificates.contains(saved)) {
                    // Saved selection not loaded yet or certificate not available
                    certificatePopup.addItemWithTitle(saved);
                    certificatePopup.lastItem().setRepresentedObject(NSString.CLASS.stringWithString(saved).id());
                }
            }
            if(bookmark.getCredentials().isCertificateAuthentication()) {
                certificatePopup.selectItemAtIndex(certificatePopup.indexOfItemWithRepresentedObject(NSString.CLASS.stringWithString(bookmark.getCredentials().getCertificate()).id()));
            }
            else {
                certificatePopup.selectItemWithTitle(LocaleFactory.localizedString("None"));
            }
        });
    }

    @Action
    public void certificateSelectionChanged(final NSPopUpButton sender) {
        bookmark.getCredentials().setCertificate(sender.selectedItem().representedObject().toString());
        this.update();
    }

    @Outlet
    public void setTimezonePopup(final NSPopUpButton button) {
        this.timezonePopup = button;
        this.timezonePopup.setTarget(this.id());
        this.timezonePopup.setAction(Foundation.selector("timezonePopupClicked:"));
        this.timezonePopup.removeAllItems();
        final List<String> timezones = Arrays.asList(TimeZone.getAvailableIDs());
        this.timezonePopup.addItemWithTitle(UTC.getID());
        this.timezonePopup.lastItem().setRepresentedObject(NSString.CLASS.stringWithString(UTC.getID()).id());
        this.timezonePopup.menu().addItem(NSMenuItem.CLASS.separatorItem());
        timezones.sort(Comparator.comparing(o -> TimeZone.getTimeZone(o).getID()));
        for(String tz : timezones) {
            if(tz.matches(TIMEZONE_CONTINENT_PREFIXES)) {
                this.timezonePopup.addItemWithTitle(String.format("%s", tz));
                this.timezonePopup.lastItem().setRepresentedObject(NSString.CLASS.stringWithString(tz).id());
            }
        }
        this.addObserver(bookmark -> {
            timezonePopup.setEnabled(!bookmark.getProtocol().isUTCTimezone());
            if(null == bookmark.getTimezone()) {
                if(bookmark.getProtocol().isUTCTimezone()) {
                    timezonePopup.setTitle(UTC.getID());
                }
                else {
                    timezonePopup.setTitle(TimeZone.getTimeZone(HostPreferencesFactory.get(bookmark).getProperty("ftp.timezone.default")).getID());
                }
            }
            else {
                timezonePopup.setTitle(bookmark.getTimezone().getID());
            }
            timezonePopup.superview().setHidden(bookmark.getProtocol().isUTCTimezone());
        });
    }

    @Action
    public void timezonePopupClicked(final NSPopUpButton sender) {
        String selected = sender.selectedItem().representedObject().toString();
        String[] ids = TimeZone.getAvailableIDs();
        for(String id : ids) {
            TimeZone tz;
            if((tz = TimeZone.getTimeZone(id)).getID().equals(selected)) {
                bookmark.setTimezone(tz);
                break;
            }
        }
        this.update();
    }

    @Outlet
    public void setEncodingPopup(final NSPopUpButton button) {
        this.encodingPopup = button;
        this.encodingPopup.setTarget(this.id());
        final Selector action = Foundation.selector("encodingSelectionChanged:");
        this.encodingPopup.setAction(action);
        this.encodingPopup.removeAllItems();
        this.encodingPopup.addItemWithTitle(DEFAULT);
        this.encodingPopup.menu().addItem(NSMenuItem.CLASS.separatorItem());
        for(String encoding : new DefaultCharsetProvider().availableCharsets()) {
            this.encodingPopup.addItemWithTitle(encoding);
            this.encodingPopup.lastItem().setRepresentedObject(NSString.CLASS.stringWithString(encoding).id());
        }
        this.addObserver(bookmark -> {
            encodingPopup.setEnabled(bookmark.getProtocol().isEncodingConfigurable());
            if(!bookmark.getProtocol().isEncodingConfigurable()) {
                encodingPopup.selectItemWithTitle(DEFAULT);
            }
            else {
                if(null == bookmark.getEncoding()) {
                    encodingPopup.selectItemWithTitle(DEFAULT);
                }
                else {
                    encodingPopup.selectItemAtIndex(encodingPopup.indexOfItemWithRepresentedObject(NSString.CLASS.stringWithString(bookmark.getEncoding()).id()));
                }
            }
        });
    }

    @Action
    public void encodingSelectionChanged(final NSPopUpButton sender) {
        if(sender.selectedItem().title().equals(DEFAULT)) {
            bookmark.setEncoding(null);
        }
        else {
            bookmark.setEncoding(sender.selectedItem().title());
        }
        this.update();
    }

    public void setFtpModePopup(final NSPopUpButton button) {
        this.ftpModePopup = button;
        this.ftpModePopup.setTarget(this.id());
        this.ftpModePopup.setAction(Foundation.selector("ftpModePopupClicked:"));
        this.ftpModePopup.removeAllItems();
        for(FTPConnectMode m : FTPConnectMode.values()) {
            this.ftpModePopup.addItemWithTitle(m.toString());
            this.ftpModePopup.lastItem().setRepresentedObject(NSString.CLASS.stringWithString(m.name()).id());
            if(m.equals(FTPConnectMode.unknown)) {
                this.ftpModePopup.menu().addItem(NSMenuItem.CLASS.separatorItem());
            }
        }
        this.addObserver(new BookmarkObserver() {
            @Override
            public void change(Host bookmark) {
                ftpModePopup.setEnabled(bookmark.getProtocol().getType() == Protocol.Type.ftp);
                ftpModePopup.selectItemAtIndex(ftpModePopup.indexOfItemWithRepresentedObject(NSString.CLASS.stringWithString(bookmark.getFTPConnectMode().name()).id()));
            }
        });
    }

    @Action
    public void ftpModePopupClicked(final NSPopUpButton sender) {
        bookmark.setFTPConnectMode(FTPConnectMode.valueOf(sender.selectedItem().representedObject().toString()));
        this.update();
    }

    @Outlet
    public void setWebURLField(final NSTextField field) {
        this.webURLField = field;
        final NSTextFieldCell cell = Rococoa.cast(this.webURLField.cell(), NSTextFieldCell.class);
        notificationCenter.addObserver_selector_name_object(this.id(),
                Foundation.selector("webURLInputDidChange:"),
                AppKitConstants.NSControlTextDidChangeNotification().toString(),
                field.id());
        this.addObserver(new BookmarkObserver() {
            @Override
            public void change(Host bookmark) {
                updateField(webURLField, bookmark.getWebURL());
                cell.setPlaceholderString(new DefaultWebUrlProvider().toUrl(bookmark).getUrl());
            }
        });
    }

    @Action
    public void webURLInputDidChange(final NSNotification sender) {
        bookmark.setWebURL(webURLField.stringValue());
        this.update();
    }

    @Outlet
    public void setKerberosRealmField(final NSTextField field) {
        this.kerberosRealmField = field;
        notificationCenter.addObserver_selector_name_object(this.id(),
                Foundation.selector("kerberosRealmInputDidChange:"),
                AppKitConstants.NSControlTextDidChangeNotification().toString(),
                field.id());
        this.addObserver(bookmark -> {
            kerberosRealmField.setEnabled(bookmark.getProtocol().getType() == Protocol.Type.sftp);
            updateField(kerberosRealmField, StringUtils.defaultString(bookmark.getCustom().get(SFTPGssApiAuthentication.KERBEROS_REALM_PROPERTY)));
        });
    }

    @Action
    public void kerberosRealmInputDidChange(final NSNotification sender) {
        final Map<String, String> custom = new HashMap<>(bookmark.getCustom());
        final String realm = StringUtils.trim(kerberosRealmField.stringValue());
        if(StringUtils.isBlank(realm)) {
            custom.remove(SFTPGssApiAuthentication.KERBEROS_REALM_PROPERTY);
        }
        else {
            custom.put(SFTPGssApiAuthentication.KERBEROS_REALM_PROPERTY, realm);
        }
        bookmark.setCustom(custom);
        this.update();
    }

    @Outlet
    public void setWebUrlImage(final NSButton button) {
        this.webUrlImage = button;
        this.webUrlImage.setTarget(this.id());
        this.webUrlImage.setAction(Foundation.selector("webUrlButtonClicked:"));
        this.webUrlImage.setImage(IconCacheFactory.<NSImage>get().iconNamed("site.tiff", 16));
        this.addObserver(new BookmarkObserver() {
            @Override
            public void change(Host bookmark) {
                if(HostPreferencesFactory.get(bookmark).getBoolean("bookmark.favicon.download")) {
                    background(new AbstractBackgroundAction<NSImage>() {
                        @Override
                        public NSImage run() {
                            final NSImage favicon;
                            final String f = bookmark.getProtocol().favicon();
                            if(StringUtils.isNotBlank(f)) {
                                favicon = IconCacheFactory.<NSImage>get().iconNamed(f, 16);
                            }
                            else {
                                String url = String.format("%sfavicon.ico", new DefaultWebUrlProvider().toUrl(bookmark).getUrl());
                                // Default favicon location
                                final NSData data = NSData.CLASS.dataWithContentsOfURL(NSURL.CLASS.URLWithString(url));
                                if(null == data) {
                                    return null;
                                }
                                favicon = NSImage.CLASS.alloc().initWithData(data);
                            }
                            if(null != favicon) {
                                favicon.setSize(new NSSize(16, 16));
                            }
                            return favicon;
                        }

                        @Override
                        public void cleanup(final NSImage favicon, final BackgroundException failure) {
                            if(null != favicon) {
                                webUrlImage.setImage(favicon);
                            }
                        }
                    });
                }
                webUrlImage.setToolTip(new DefaultWebUrlProvider().toUrl(bookmark).getUrl());
            }
        });
    }

    @Action
    public void webUrlButtonClicked(final NSButton sender) {
        BrowserLauncherFactory.get().open(new DefaultWebUrlProvider().toUrl(bookmark).getUrl());
    }

    @Outlet
    public void setPrivateKeyPopup(final NSPopUpButton button) {
        this.privateKeyPopup = button;
        this.privateKeyPopup.setTarget(this.id());
        final Selector action = Foundation.selector("privateKeyPopupClicked:");
        this.privateKeyPopup.setAction(action);
        this.privateKeyPopup.removeAllItems();
        this.privateKeyPopup.addItemWithTitle(LocaleFactory.localizedString("None"));
        this.privateKeyPopup.lastItem().setRepresentedObject(NSString.CLASS.stringWithString(StringUtils.EMPTY).id());
        this.privateKeyPopup.menu().addItem(NSMenuItem.CLASS.separatorItem());
        for(Local key : new OpenSSHPrivateKeyConfigurator().list()) {
            this.privateKeyPopup.addItemWithTitle(key.getAbbreviatedPath());
            this.privateKeyPopup.lastItem().setRepresentedObject(NSString.CLASS.stringWithString(toRepresentedObject(key)).id());
        }
        // Choose another folder
        this.privateKeyPopup.menu().addItem(NSMenuItem.CLASS.separatorItem());
        this.privateKeyPopup.addItemWithTitle(String.format("%s…", LocaleFactory.localizedString("Choose")));
        this.addObserver(bookmark -> {
            privateKeyPopup.setEnabled(options.publickey);
            if(bookmark.getCredentials().isPublicKeyAuthentication()) {
                selectPrivateKey(privateKeyPopup, bookmark.getCredentials().getIdentity());
            }
            else {
                privateKeyPopup.selectItemWithTitle(LocaleFactory.localizedString("None"));
            }
        });
    }

    /**
     * Select menu item for private key. Represented object is path#bookmark to retain security scoped bookmark.
     * Inserts a new item if no item references the file and updates an existing item with the current bookmark.
     *
     * @param popup Private key popup
     * @param key   Private key file
     */
    static void selectPrivateKey(final NSPopUpButton popup, final Local key) {
        final String represented = toRepresentedObject(key);
        NSInteger index = new NSInteger(-1);
        for(int i = 0; i < popup.numberOfItems().intValue(); i++) {
            final NSMenuItem item = popup.itemAtIndex(new NSInteger(i));
            if(StringUtils.equals(key.getAbsolute(), StringUtils.substringBeforeLast(item.representedObject().toString(), "#"))) {
                index = new NSInteger(i);
                break;
            }
        }
        if(-1 == index.intValue()) {
            index = new NSInteger(0);
            popup.insertItemWithTitle_atIndex(key.getAbbreviatedPath(), index);
            popup.itemAtIndex(index).setRepresentedObject(NSString.CLASS.stringWithString(represented).id());
        }
        else if(StringUtils.isNotBlank(key.getBookmark())) {
            // Update existing item with current bookmark
            popup.itemAtIndex(index).setRepresentedObject(NSString.CLASS.stringWithString(represented).id());
        }
        popup.selectItemAtIndex(index);
    }

    /**
     * @param key Private key file
     * @return Represented object path#bookmark for private key menu item. Bookmark is empty if not set
     */
    static String toRepresentedObject(final Local key) {
        return String.format("%s#%s", key.getAbsolute(), StringUtils.defaultString(key.getBookmark()));
    }

    /**
     * @param represented Represented object path#bookmark of private key menu item
     * @return Private key file with security scoped bookmark if any
     */
    static Local toPrivateKey(final String represented) {
        final Local key = LocalFactory.get(StringUtils.substringBeforeLast(represented, "#"));
        final String data = StringUtils.substringAfterLast(represented, "#");
        if(StringUtils.isNotBlank(data)) {
            key.setBookmark(data);
        }
        return key;
    }

    @Action
    public void privateKeyPopupClicked(final NSPopUpButton sender) {
        final String selected = sender.selectedItem().representedObject().toString();
        if(null == selected) {
            privateKeyOpenPanel = NSOpenPanel.CLASS.openPanel();
            privateKeyOpenPanel.setCanChooseDirectories(false);
            privateKeyOpenPanel.setCanChooseFiles(true);
            privateKeyOpenPanel.setAllowsMultipleSelection(false);
            privateKeyOpenPanel.setMessage(LocaleFactory.localizedString("Select the private key in PEM or PuTTY format", "Credentials"));
            privateKeyOpenPanel.setPrompt(LocaleFactory.localizedString("Choose"));
            privateKeyOpenPanel.beginSheetForDirectory_file_modalForWindow_modalDelegate_didEndSelector_contextInfo(LocalFactory.get("~/.ssh").getAbsolute(), null, window, this.id(), Foundation.selector("privateKeyPanelDidEnd:returnCode:contextInfo:"), null);
        }
        else if(StringUtils.isBlank(selected)) {
            bookmark.getCredentials().setIdentity(null);
        }
        else {
            // Retain security scoped bookmark from represented object
            bookmark.getCredentials().setIdentity(toPrivateKey(selected));
        }
        this.update();
    }

    @Action
    public void privateKeyPanelDidEnd_returnCode_contextInfo(NSOpenPanel sheet, final int returncode, ID contextInfo) {
        switch(returncode) {
            case SheetCallback.DEFAULT_OPTION:
                final NSObject url = privateKeyOpenPanel.URLs().lastObject();
                if(url != null) {
                    final Local selected = LocalFactory.get(Rococoa.cast(url, NSURL.class).path());
                    selected.setBookmark(FilesystemBookmarkResolverFactory.get().create(selected));
                    bookmark.getCredentials().setIdentity(selected);
                }
                break;
            case SheetCallback.ALTERNATE_OPTION:
                // Panel canceled (NSCancelButton). Keep current identity to be reselected in update
                break;
        }
        this.update();
    }
}
