package ch.cyberduck.core.vault.registry;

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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.UnsupportedException;
import ch.cyberduck.core.features.Copy;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Move;
import ch.cyberduck.core.features.Vault;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.vault.VaultRegistry;
import ch.cyberduck.core.vault.VaultUnlockCancelException;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.text.MessageFormat;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Optional;

public class VaultRegistryMoveFeature implements Move {
    private static final Logger log = LogManager.getLogger(VaultRegistryMoveFeature.class);

    private final Session<?> session;
    private Session<?> destination;
    private final Move proxy;
    private final VaultRegistry registry;

    public VaultRegistryMoveFeature(final Session<?> session, final Move proxy, final VaultRegistry registry) {
        this.session = session;
        this.destination = session;
        this.proxy = proxy;
        this.registry = registry;
    }

    @Override
    public Path move(final Path source, final Path target, final TransferStatus status, final Delete.Callback delete, final ConnectionCallback callback) throws BackgroundException {
        if(this.isVault(source) && Vault.DISABLED.equals(registry.find(session, target, false))) {
            log.debug("Rename vault {} to {}", source, target);
            // Rename vault directory on server keeping contents encrypted
            final Path renamed = proxy.move(source, target, status, delete, callback);
            // Vault home is no longer valid
            if(registry.close(source)) {
                // Do not autoload vault from previous location
                final EnumSet<Path.Type> type = source.getType();
                type.remove(Path.Type.vault);
                source.setType(type);
                source.attributes().setVaultVersion(null);
            }
            return renamed;
        }
        final Vault vault = registry.find(session, source);
        if(vault.equals(registry.find(session, target, false))) {
            log.debug("Move {} to {} inside vault {}", source, target, vault);
            // Move files inside vault
            return vault.getFeature(session, Move.class, proxy).move(source, target, status, delete, callback);
        }
        else {
            // Moving files from or into vault requires to pass through encryption features using copy operation
            final Path copy = session.getFeature(Copy.class).withTarget(destination).copy(source, target, status, callback, StreamListener.noop);
            // Delete source file after copy is complete
            session.getFeature(Delete.class).delete(Collections.singletonMap(source, status), callback, delete);
            return copy;
        }
    }

    @Override
    public EnumSet<Flags> features(final Path source, final Path target) {
        try {
            if(this.isVault(source) && Vault.DISABLED.equals(registry.find(session, target, false))) {
                return proxy.features(source, target);
            }
            if(registry.find(session, source, false).equals(registry.find(session, target, false))) {
                return registry.find(session, source, false).getFeature(session, Move.class, proxy).features(source, target);
            }
            if(session.getFeature(Copy.class).features(source, target).contains(Copy.Flags.recursive)) {
                return EnumSet.of(Flags.recursive);
            }
            return EnumSet.noneOf(Flags.class);
        }
        catch(VaultUnlockCancelException e) {
            return proxy.features(source, target);
        }
        catch(UnsupportedException e) {
            return EnumSet.noneOf(Flags.class);
        }
    }

    @Override
    public void preflight(final Path source, final Optional<Path> optional) throws BackgroundException {
        if(optional.isPresent()) {
            try {
                final Path target = optional.get();
                if(this.isVault(source) && Vault.DISABLED.equals(registry.find(session, target, false))) {
                    // Moving contents one by one would decrypt files from the vault to the target
                    if(!proxy.isRecursive(source, target)) {
                        throw new UnsupportedException(MessageFormat.format(LocaleFactory.localizedString("Cannot rename {0}", "Error"),
                                source.getName())).withFile(source);
                    }
                    proxy.preflight(source, optional);
                    return;
                }
                if(registry.find(session, source, false).equals(registry.find(session, target, false))) {
                    registry.find(session, source, false).getFeature(session, Move.class, proxy).preflight(source, optional);
                }
                else {
                    if(source.isDirectory()) {
                        if(session.getFeature(Copy.class).isRecursive(source, target)) {
                            session.getFeature(Copy.class).preflight(source, optional);
                        }
                    }
                    else {
                        session.getFeature(Copy.class).preflight(source, optional);
                    }
                }
            }
            catch(VaultUnlockCancelException e) {
                proxy.preflight(source, optional);
            }
        }
        else {
            try {
                if(this.isVault(source)) {
                    // Moving contents one by one would decrypt files from the vault to the target
                    if(!proxy.isRecursive(source, source)) {
                        throw new UnsupportedException(MessageFormat.format(LocaleFactory.localizedString("Cannot rename {0}", "Error"),
                                source.getName())).withFile(source);
                    }
                    proxy.preflight(source, optional);
                    return;
                }
                registry.find(session, source, false).getFeature(session, Move.class, proxy).preflight(source, optional);
            }
            catch(VaultUnlockCancelException e) {
                proxy.preflight(source, optional);
            }
        }
    }

    /**
     * @param directory Folder
     * @return True if directory is the home of a vault
     */
    private boolean isVault(final Path directory) {
        if(!directory.isDirectory()) {
            return false;
        }
        return registry.contains(directory, false) || directory.getType().contains(Path.Type.vault);
    }

    @Override
    public Move withTarget(final Session<?> session) {
        this.destination = session.withRegistry(registry);
        return this;
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("VaultRegistryMoveFeature{");
        sb.append("proxy=").append(proxy);
        sb.append('}');
        return sb.toString();
    }
}
