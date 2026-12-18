package ch.cyberduck.core.cryptomator.features;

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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.cryptomator.AbstractVault;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.InvalidFilenameException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Move;
import ch.cyberduck.core.transfer.TransferStatus;

import java.text.MessageFormat;
import java.util.EnumSet;
import java.util.Optional;

public class CryptoMoveFeature implements Move {

    private final Session<?> session;
    private final Move proxy;
    private final AbstractVault vault;

    public CryptoMoveFeature(final Session<?> session, final Move delegate, final AbstractVault vault) {
        this.session = session;
        this.proxy = delegate;
        this.vault = vault;
    }

    @Override
    public Path move(final Path file, final Path renamed, final TransferStatus status, final Delete.Callback callback, final ConnectionCallback connectionCallback) throws BackgroundException {
        // Move inside vault moves actual files and only metadata files for directories but not the actual directories
        final Path sourceEncrypted = vault.encrypt(session, file, file.isDirectory());
        final Path targetEncrypted = vault.encrypt(session, renamed, file.isDirectory());
        final Path target;
        try {
            target = proxy.move(sourceEncrypted, targetEncrypted, status, callback, connectionCallback);
            if(file.isDirectory()) {
                if(!proxy.isRecursive(file, renamed)) {
                    proxy.move(new Path(sourceEncrypted, vault.getDirectoryMetadataFilename(), EnumSet.of(Path.Type.file)),
                            new Path(targetEncrypted, vault.getDirectoryMetadataFilename(), EnumSet.of(Path.Type.file)),
                            new TransferStatus(status), callback, connectionCallback);
                }
            }
        }
        finally {
            if(file.isDirectory()) {
                // Remove cached directory IDs for source including subfolders now referenced with different path
                vault.getDirectoryProvider().delete(file);
                // Remove previously cached directory ID or missing directory for target
                vault.getDirectoryProvider().delete(renamed);
            }
        }
        if(vault.contains(target)) {
            return vault.decrypt(session, target);
        }
        return target;
    }

    @Override
    public EnumSet<Flags> features(final Path source, final Path target) {
        // No need to handle recursion with encrypted filenames
        return EnumSet.of(Flags.recursive);
    }

    @Override
    public void preflight(final Path source, final Optional<Path> target) throws BackgroundException {
        if(target.isPresent()) {
            if(!vault.getFilenameProvider().isValid(target.get().getName())) {
                throw new InvalidFilenameException(MessageFormat.format(LocaleFactory.localizedString("Cannot create {0}", "Error"), target.get().getName())).withFile(source);
            }
            proxy.preflight(vault.encrypt(session, source, source.isDirectory()), Optional.of(vault.encrypt(session, target.get(), source.isDirectory())));
        }
        else {
            proxy.preflight(vault.encrypt(session, source, source.isDirectory()), target);
        }
    }

    @Override
    public Move withTarget(final Session<?> session) {
        proxy.withTarget(session);
        return this;
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("CryptoMoveFeature{");
        sb.append("proxy=").append(proxy);
        sb.append('}');
        return sb.toString();
    }
}
