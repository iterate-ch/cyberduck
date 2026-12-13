package ch.cyberduck.ui.cocoa.callback;

/*
 * Copyright (c) 2002-2019 iterate GmbH. All rights reserved.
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

import ch.cyberduck.binding.AlertRunner;
import ch.cyberduck.binding.Outlet;
import ch.cyberduck.binding.ProxyController;
import ch.cyberduck.binding.SheetController;
import ch.cyberduck.binding.WindowController;
import ch.cyberduck.binding.application.NSWindow;
import ch.cyberduck.binding.application.SheetCallback;
import ch.cyberduck.binding.foundation.FoundationKitFunctions;
import ch.cyberduck.core.CertificateTrustCallback;
import ch.cyberduck.core.KeychainCertificateStore;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.keychain.SFCertificateTrustPanel;
import ch.cyberduck.core.keychain.SecPolicyRef;
import ch.cyberduck.core.keychain.SecTrustRef;
import ch.cyberduck.core.keychain.SecurityFunctions;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.rococoa.Rococoa;

import java.security.cert.X509Certificate;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.jna.ptr.PointerByReference;

public class PromptCertificateTrustCallback implements CertificateTrustCallback {
    private static final Logger log = LogManager.getLogger(PromptCertificateTrustCallback.class);

    private final ProxyController controller;
    /**
     * Parent window or null
     */
    private final NSWindow window;

    public PromptCertificateTrustCallback(final ProxyController controller) {
        this.controller = controller;
        if(controller instanceof WindowController) {
            this.window = ((WindowController) controller).window();
        }
        else {
            this.window = null;

        }
    }

    @Override
    public void prompt(final String hostname, final String message, final List<X509Certificate> certificates) throws ConnectionCanceledException {
        final SecPolicyRef policyRef = SecurityFunctions.library.SecPolicyCreateSSL(true, hostname);
        final PointerByReference reference = new PointerByReference();
        SecurityFunctions.library.SecTrustCreateWithCertificates(KeychainCertificateStore.toDEREncodedCertificates(certificates), policyRef, reference);
        final SecTrustRef trustRef = new SecTrustRef(reference.getValue());
        log.debug("Display trust panel for controller {}", controller);
        final AtomicReference<WindowController.SheetDidCloseReturnCodeDelegate> closeDelegate = new AtomicReference<>();
        final int option = controller.alert(new SheetController.NoBundleSheetController() {
            @Outlet
            private SFCertificateTrustPanel panel;

            @Override
            public void loadBundle() {
                panel = SFCertificateTrustPanel.sharedCertificateTrustPanel();
                panel.setInformativeText(null);
                panel.setAlternateButtonTitle(LocaleFactory.localizedString("Disconnect"));
                panel.setPolicies(policyRef);
                panel.setShowsHelp(true);
            }

            @Override
            public NSWindow window() {
                return Rococoa.cast(panel, NSWindow.class);
            }
        }, new AlertRunner() {
            @Override
            public void alert(final NSWindow sheet, final SheetCallback callback) {
                closeDelegate.set(new WindowController.SheetDidCloseReturnCodeDelegate(callback));
                final SFCertificateTrustPanel panel = Rococoa.cast(sheet, SFCertificateTrustPanel.class);
                if(null == window) {
                    callback.callback(panel.runModalForTrust_message(trustRef, null).intValue());
                }
                else {
                    panel.beginSheetForWindow_modalDelegate_didEndSelector_contextInfo_trust_message(
                            window, closeDelegate.get().id(),
                            WindowController.SheetDidCloseReturnCodeDelegate.selector, null, trustRef, null);
                }
            }
        });
        closeDelegate.set(null);
        FoundationKitFunctions.library.CFRelease(trustRef);
        FoundationKitFunctions.library.CFRelease(policyRef);
        switch(option) {
            case SheetCallback.DEFAULT_OPTION:
                return;
            default:
                throw new ConnectionCanceledException();
        }
    }
}
