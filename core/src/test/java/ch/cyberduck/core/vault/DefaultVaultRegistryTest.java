package ch.cyberduck.core.vault;

/*
 * Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DisabledPasswordCallback;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PasswordCallback;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.LoginCanceledException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Find;
import ch.cyberduck.core.features.Vault;

import org.junit.Test;

import java.util.EnumSet;

import static org.junit.Assert.*;

public class DefaultVaultRegistryTest {

    @Test
    public void testSkipLoadingWithMissingVaultMetadata() throws Exception {
        // Vault type and version from previously saved attributes but no vault metadata on server
        final DefaultVaultRegistry registry = new DefaultVaultRegistry(new DisabledPasswordCallback() {
            @Override
            public Credentials prompt(final Host bookmark, final String title, final String reason, final LoginOptions options) {
                return new Credentials().setPassword("p");
            }
        });
        assertSame(Vault.DISABLED, registry.find(this.session(), this.file(), true));
    }

    @Test
    public void testCancelLoadingVault() {
        final PasswordCallback prompt = new DisabledPasswordCallback() {
            @Override
            public Credentials prompt(final Host bookmark, final String title, final String reason, final LoginOptions options) throws LoginCanceledException {
                throw new LoginCanceledException();
            }
        };
        final VaultUnlockCancelException failure = assertThrows(VaultUnlockCancelException.class,
                () -> new DefaultVaultRegistry(prompt).find(this.session(), this.file(), true));
        assertTrue(failure.getCause() instanceof LoginCanceledException);
    }

    /**
     * @return File in directory with vault type and version
     */
    private Path file() {
        final Path vault = new Path("/vault", EnumSet.of(Path.Type.directory, Path.Type.vault));
        vault.attributes().setVaultVersion(new VaultVersion(VaultVersion.Type.V8));
        return new Path(vault, "f", EnumSet.of(Path.Type.file));
    }

    /**
     * @return Session with no vault metadata found when loading vault
     */
    private NullSession session() {
        final VaultProvider provider = new VaultProvider() {
            @Override
            public VaultVersion matches(final Path file) {
                return null;
            }

            @Override
            public VaultVersion find(final Path directory, final Find find, final ListProgressListener listener) {
                return null;
            }

            @Override
            public Vault load(final Session<?> session, final Path directory, final VaultVersion version, final VaultCredentials credentials) throws BackgroundException {
                // Missing vault metadata
                throw new NotfoundException(directory.getAbsolute());
            }

            @Override
            public Vault create(final Session<?> session, final String region, final Path directory, final VaultVersion version, final VaultCredentials credentials) {
                return Vault.DISABLED;
            }
        };
        return new NullSession(new Host(new TestProtocol())) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == VaultProvider.class) {
                    return (T) provider;
                }
                return super._getFeature(type);
            }
        };
    }
}
