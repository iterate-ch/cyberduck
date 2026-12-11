package ch.cyberduck.core.cryptomator.features;

/*
 * Copyright (c) 2002-2020 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.Path;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.cryptomator.AbstractVault;
import ch.cyberduck.core.cryptomator.ContentWriter;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConflictException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.features.Find;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.cryptomator.cryptolib.api.DirectoryMetadata;

import java.util.EnumSet;
import java.util.Optional;

public class CryptoDirectoryFeature<Reply> implements Directory<Reply> {
    private static final Logger log = LogManager.getLogger(CryptoDirectoryFeature.class);

    private final Session<?> session;
    private final Directory<Reply> delegate;
    private final AbstractVault vault;

    public CryptoDirectoryFeature(final Session<?> session, final Directory<Reply> delegate, final AbstractVault vault) {
        this.session = session;
        this.delegate = delegate;
        this.vault = vault;
    }

    @Override
    public Path mkdir(final Write<Reply> writer, final Path folder, final TransferStatus status) throws BackgroundException {
        DirectoryMetadata dirMetadata;
        try {
            dirMetadata = vault.getDirectoryProvider().getDirectoryId(session, folder);
        }
        catch(NotfoundException e) {
            log.warn("Missing directory ID for folder {}", folder);
            dirMetadata = vault.getDirectoryProvider().createDirectoryId(folder);
        }
        final Write write = session._getFeature(Write.class);
        final byte[] encryptedMetadata = vault.getCryptor().directoryContentCryptor().encryptDirectoryMetadata(dirMetadata);
        // Create data directory first. The folder is only found in the vault once its metadata file is written last
        final Path encrypt = vault.encrypt(session, folder, false);
        final Path intermediate = encrypt.getParent();
        if(!session._getFeature(Find.class).find(intermediate)) {
            this.mkdir(session, session._getFeature(Directory.class), write, intermediate, new TransferStatus().setRegion(status.getRegion()));
        }
        final Path target = this.mkdir(session, delegate, writer, encrypt, status);
        final Path recoveryDirectoryMetadataFile = new Path(target,
                vault.getBackupDirectoryMetadataFilename(),
                EnumSet.of(Path.Type.file));
        log.debug("Write recovery metadata {} for folder {}", recoveryDirectoryMetadataFile, folder);
        new ContentWriter(session).write(recoveryDirectoryMetadataFile, encryptedMetadata);
        // Create metadata file for directory
        final Path metadataFolder = vault.encrypt(session, folder, true);
        Path directoryMetadataFolder;
        try {
            directoryMetadataFolder = session._getFeature(Directory.class).mkdir(write, metadataFolder, new TransferStatus().setRegion(status.getRegion()));
        }
        catch(ConflictException e) {
            // Use existing metadata folder and write metadata file
            log.warn("Use existing metadata folder {} after failure {}", metadataFolder, e);
            directoryMetadataFolder = metadataFolder;
        }
        final Path directoryMetadataFile = new Path(directoryMetadataFolder, vault.getDirectoryMetadataFilename(), EnumSet.of(Path.Type.file));
        log.debug("Write metadata {} for folder {}", directoryMetadataFile, folder);
        directoryMetadataFile.setAttributes(new ContentWriter(session).write(directoryMetadataFile, encryptedMetadata, new TransferStatus()));
        // Implementation may return new copy of attributes without encryption attributes
        target.attributes().setDirectoryId(encryptedMetadata);
        target.attributes().setDecrypted(folder);
        // Make reference of encrypted path in attributes of decrypted file point to metadata file
        final Path decrypt = vault.decrypt(session, vault.encrypt(session, target, true));
        decrypt.attributes().setFileId(directoryMetadataFolder.attributes().getFileId());
        decrypt.attributes().setVersionId(directoryMetadataFolder.attributes().getVersionId());
        decrypt.attributes().setVaultVersion(vault.getVersion());
        return decrypt;
    }

    /**
     * Create directory or use existing directory left from a previously interrupted attempt
     *
     * @return Created or existing directory
     * @throws ConflictException When directory cannot be created and is not found
     */
    @SuppressWarnings({"rawtypes"})
    protected Path mkdir(final Session<?> session, final Directory feature, final Write writer, final Path directory,
               final TransferStatus status) throws BackgroundException {
        try {
            return feature.mkdir(writer, directory, status);
        }
        catch(ConflictException e) {
            if(session._getFeature(Find.class).find(directory)) {
                log.warn("Use existing directory {} after failure {}", directory, e);
                return directory;
            }
            throw e;
        }
    }

    @Override
    public boolean isSupported(final Path workdir, final Optional<String> name) {
        return delegate.isSupported(workdir, name);
    }

    @Override
    public void preflight(final Path workdir, final Optional<String> filename) throws BackgroundException {
        filename.ifPresent(s -> vault.getDirectoryProvider().createDirectoryId(new Path(workdir, s, EnumSet.of(Path.Type.directory))));
        delegate.preflight(vault.encrypt(session, workdir), filename);
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("CryptoDirectoryV7Feature{");
        sb.append("proxy=").append(delegate);
        sb.append('}');
        return sb.toString();
    }
}
