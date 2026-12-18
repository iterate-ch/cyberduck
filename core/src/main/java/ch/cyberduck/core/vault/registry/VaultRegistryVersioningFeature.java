package ch.cyberduck.core.vault.registry;

/*
 * Copyright (c) 2002-2017 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.PasswordCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.VersioningConfiguration;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.UnsupportedException;
import ch.cyberduck.core.features.Versioning;
import ch.cyberduck.core.vault.VaultRegistry;
import ch.cyberduck.core.vault.VaultUnlockCancelException;

import java.util.EnumSet;

public class VaultRegistryVersioningFeature implements Versioning {

    private final Session<?> session;
    private final Versioning proxy;
    private final VaultRegistry registry;

    public VaultRegistryVersioningFeature(final Session<?> session, final Versioning proxy, final VaultRegistry registry) {
        this.session = session;
        this.proxy = proxy;
        this.registry = registry;
    }

    @Override
    public VersioningConfiguration getConfiguration(final Path container) throws BackgroundException {
        return registry.find(session, container).getFeature(session, Versioning.class, proxy).getConfiguration(container);
    }

    @Override
    public void setConfiguration(final Path container, final PasswordCallback prompt, final VersioningConfiguration configuration) throws BackgroundException {
        registry.find(session, container).getFeature(session, Versioning.class, proxy).setConfiguration(container, prompt, configuration);
    }

    @Override
    public EnumSet<Flags> features(final Path file) {
        try {
            return registry.find(session, file, false).getFeature(session, Versioning.class, proxy).features(file);
        }
        catch(VaultUnlockCancelException e) {
            return proxy.features(file);
        }
        catch(UnsupportedException e) {
            return EnumSet.noneOf(Flags.class);
        }
    }

    @Override
    public boolean save(final Path file) throws BackgroundException {
        return registry.find(session, file).getFeature(session, Versioning.class, proxy).save(file);
    }

    @Override
    public void revert(final Path file) throws BackgroundException {
        registry.find(session, file).getFeature(session, Versioning.class, proxy).revert(file);
    }

    @Override
    public AttributedList<Path> list(final Path file, final ListProgressListener listener) throws BackgroundException {
        return registry.find(session, file).getFeature(session, Versioning.class, proxy).list(file, listener);
    }

    @Override
    public void cleanup(final Path file, final ConnectionCallback callback) throws BackgroundException {
        registry.find(session, file).getFeature(session, Versioning.class, proxy).cleanup(file, callback);
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("VaultRegistryVersioningFeature{");
        sb.append("proxy=").append(proxy);
        sb.append('}');
        return sb.toString();
    }
}
