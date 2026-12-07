//
// Copyright (c) 2010-2017 Yves Langisch. All rights reserved.
// http://cyberduck.io/
//
// This program is free software; you can redistribute it and/or modify
// it under the terms of the GNU General Public License as published by
// the Free Software Foundation; either version 2 of the License, or
// (at your option) any later version.
//
// This program is distributed in the hope that it will be useful,
// but WITHOUT ANY WARRANTY; without even the implied warranty of
// MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
// GNU General Public License for more details.
//
// Bug fixes, suggestions and comments should be sent to:
// feedback@cyberduck.io
//

using System;
using ch.cyberduck.cli;
using ch.cyberduck.core.cryptomator;
using ch.cyberduck.core.serviceloader;
using Ch.Cyberduck.Core;
using Ch.Cyberduck.Core.Diagnostics;
using Ch.Cyberduck.Core.Editor;
using Ch.Cyberduck.Core.I18n;
using Ch.Cyberduck.Core.Local;
using Ch.Cyberduck.Core.Preferences;
using Ch.Cyberduck.Core.Proxy;
using java.security;
using sun.security.mscapi;
using CoreLocal = ch.cyberduck.core.Local;
using CoreLocalFactory = ch.cyberduck.core.LocalFactory;
using JavaSystem = java.lang.System;

namespace Ch.Cyberduck.Cli
{
    internal class WindowsTerminalPreferences() : TerminalPreferences(
        new ApplicationPreferences<WindowsTerminalPreferences>(
            new WindowsTerminalLocales(),
            new TerminalPropertyStoreFactory()))
    {
        public override void setProperty(string property, string v)
        {
            base.setProperty(property, v);
            save();
        }

        public override string locale() => "en";

        protected override void setDefaults()
        {
            base.setDefaults();

            JavaSystem.setProperty("library.jansi.path", AppContext.BaseDirectory);

            this.setDefault("application.language", "en");

            Security.addProvider(new SunMSCAPI());
            this.setDefault("connection.ssl.keystore.type", "Windows-MY");
            this.setDefault("connection.ssl.keystore.provider", "SunMSCAPI");
            // No PKCS#11 module bundled. Use the module of OpenSC when installed in the default location and enabled with
            // connection.keystore.pkcs11.library.find. Set to the path of the module for the smartcard to use a key or
            // certificate on a token
            this.setDefault("connection.keystore.pkcs11.library", OpenSCLibraryFinder.Find(this));
            // Executables of MIT Kerberos for Windows to export the ticket for GSS-API authentication when installed
            this.setDefault("ssh.authentication.gssapi.mit.directory", MitKerberosFinder.Find(this));

            // Override secure random strong algorithm. Outputs bytes from the Windows CryptGenRandom() API
            this.setDefault("connection.ssl.securerandom.algorithm", "Windows-PRNG");
            this.setDefault("connection.ssl.securerandom.provider", "SunMSCAPI");
            // Set secure random algorithms for BC
            Security.setProperty("securerandom.strongAlgorithms", "Windows-PRNG:SunMSCAPI,SHA1PRNG:SUN");

            this.setDefault("keychain.secure", true.ToString());

            this.setDefault("local.normalize.unicode", false.ToString());
        }

        /// <summary>
        /// Invoked with the defaults of the user after all other defaults. Apply machine-wide defaults first
        /// to allow overrides by the user.
        /// </summary>
        protected override void setDefaults(CoreLocal defaults)
        {
            base.setDefaults(CoreLocalFactory.get(CommonSupportDirectoryFinder.Local, "default.properties"));
            base.setDefaults(defaults);
        }

        protected override void setFactories()
        {
            base.setFactories();

            this.setDefault("factory.autoserviceloader.class",
                typeof(AppContextServiceLoader).AssemblyQualifiedName);
            this.setDefault("factory.locale.class", typeof(DictionaryLocale).AssemblyQualifiedName);
            this.setDefault("factory.supportdirectoryfinder.class",
                typeof(RoamingSupportDirectoryFinder).AssemblyQualifiedName);
            this.setDefault("factory.localsupportdirectoryfinder.class",
                typeof(LocalSupportDirectoryFinder).AssemblyQualifiedName);
            this.setDefault("factory.applicationresourcesfinder.class",
                typeof(AssemblyApplicationResourcesFinder).AssemblyQualifiedName);
            this.setDefault("factory.editorfactory.class", typeof(SystemWatchEditorFactory).AssemblyQualifiedName);
            this.setDefault("factory.applicationlauncher.class", typeof(WindowsApplicationLauncher).AssemblyQualifiedName);
            this.setDefault("factory.applicationfinder.class", typeof(ShellApplicationFinder).AssemblyQualifiedName);
            this.setDefault("factory.local.class", typeof(SystemLocal).AssemblyQualifiedName);
            this.setDefault("factory.passwordstore.class", typeof(PasswordStoreFacade).AssemblyQualifiedName);
            this.setDefault("factory.proxycredentialsstore.class",
                typeof(CredentialManagerProxyCredentialsStore).AssemblyQualifiedName);
            this.setDefault("factory.proxy.class", typeof(SystemProxy).AssemblyQualifiedName);
            this.setDefault("factory.reachability.class", typeof(TcpReachability).AssemblyQualifiedName);
            this.setDefault("factory.filedescriptor.class", typeof(Win32FileDescriptor).AssemblyQualifiedName);
            this.setDefault("factory.browserlauncher.class", typeof(DefaultBrowserLauncher).AssemblyQualifiedName);
            this.setDefault("factory.vaultprovider.class", typeof(DefaultVaultProvider).AssemblyQualifiedName);
        }

        private class TerminalPropertyStoreFactory : IPropertyStoreFactory
        {
            public IPropertyStore New()
            {
                EnvironmentInfo.DataFolderName = "Cyberduck";
                return new ApplicationSettingsPropertyStore();
            }
        }
    }
}
