package ch.cyberduck.core.transfer.copy;

/*
 * Copyright (c) 2002-2013 David Kocher. All rights reserved.
 * http://cyberduck.ch/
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
 *
 * Bug fixes, suggestions and comments should be sent to feedback@cyberduck.ch
 */

import ch.cyberduck.core.Acl;
import ch.cyberduck.core.Filter;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.MappingMimeTypeService;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.Permission;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.UserDateFormatterFactory;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.AclPermission;
import ch.cyberduck.core.features.AttributesFinder;
import ch.cyberduck.core.features.Encryption;
import ch.cyberduck.core.features.Find;
import ch.cyberduck.core.features.Metadata;
import ch.cyberduck.core.features.Redundancy;
import ch.cyberduck.core.features.Timestamp;
import ch.cyberduck.core.features.Upload;
import ch.cyberduck.core.features.UnixPermission;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.io.ChecksumCompute;
import ch.cyberduck.core.transfer.TransferPathFilter;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.transfer.upload.UploadFilterOptions;
import ch.cyberduck.ui.browser.SearchFilterFactory;

import org.apache.commons.io.input.NullInputStream;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.text.MessageFormat;
import java.util.Map;

public abstract class AbstractCopyFilter implements TransferPathFilter {
    private static final Logger log = LogManager.getLogger(AbstractCopyFilter.class);

    protected final Session<?> source;
    protected final Session<?> destination;
    protected final Map<Path, Path> files;

    private final Filter<Path> hidden = SearchFilterFactory.HIDDEN_FILTER;

    protected final Find targetFinder;
    protected final AttributesFinder targetAttributesFinder;
    /**
     * Lookup of attributes of source
     */
    protected final AttributesFinder sourceAttributesFinder;
    protected final UploadFilterOptions options;

    public AbstractCopyFilter(final Session<?> source, final Session<?> destination, final Map<Path, Path> files) {
        this(source, destination, files, new UploadFilterOptions(destination.getHost()));
    }

    public AbstractCopyFilter(final Session<?> source, final Session<?> destination, final Map<Path, Path> files, final UploadFilterOptions options) {
        this(source, destination, files, destination.getFeature(Find.class), destination.getFeature(AttributesFinder.class), options);
    }

    public AbstractCopyFilter(final Session<?> source, final Session<?> destination, final Map<Path, Path> files, final Find targetFinder, final AttributesFinder targetAttributesFinder, final UploadFilterOptions options) {
        this(source, destination, files, targetFinder, targetAttributesFinder, source.getFeature(AttributesFinder.class), options);
    }

    public AbstractCopyFilter(final Session<?> source, final Session<?> destination, final Map<Path, Path> files, final Find targetFinder, final AttributesFinder targetAttributesFinder, final AttributesFinder sourceAttributesFinder, final UploadFilterOptions options) {
        this.source = source;
        this.destination = destination;
        this.files = files;
        this.targetFinder = targetFinder;
        this.targetAttributesFinder = targetAttributesFinder;
        this.sourceAttributesFinder = sourceAttributesFinder;
        this.options = options;
    }

    @Override
    public TransferStatus prepare(final Path file, final Local n, final TransferStatus parent, final ProgressListener progress) throws BackgroundException {
        final TransferStatus status = new TransferStatus()
                .setHidden(!hidden.accept(file))
                .setLockId(parent.getLockId());
        if(parent.isExists()) {
            final Path target = files.get(file);
            if(targetFinder.find(target)) {
                // Do not attempt to create a directory that already exists
                status.setExists(true);
                // Read remote attributes
                status.setRemote(targetAttributesFinder.find(target));
            }
        }
        // Read remote attributes from source
        final PathAttributes attributes = sourceAttributesFinder.find(file);
        if(file.isFile()) {
            // Content length
            status.setLength(attributes.getSize());
            status.setMime(new MappingMimeTypeService().getMime(file.getName()));
        }
        if(file.isDirectory()) {
            status.setLength(0L);
        }
        if(options.permissions) {
            status.setPermission(attributes.getPermission());
        }
        if(options.acl) {
            final AclPermission sourceFeature = source.getFeature(AclPermission.class);
            if(sourceFeature != null) {
                progress.message(MessageFormat.format(LocaleFactory.localizedString("Getting permission of {0}", "Status"),
                        file.getName()));
                try {
                    status.setAcl(sourceFeature.getPermission(file));
                }
                catch(NotfoundException | AccessDeniedException | InteroperabilityException e) {
                    final AclPermission targetFeature = destination.getFeature(AclPermission.class);
                    if(targetFeature != null) {
                        status.setAcl(targetFeature.getDefault(file));
                    }
                }
            }
            else {
                final AclPermission targetFeature = destination.getFeature(AclPermission.class);
                if(targetFeature != null) {
                    status.setAcl(targetFeature.getDefault(file));
                }
            }
        }
        if(options.timestamp) {
            if(-1L != attributes.getModificationDate()) {
                status.setModified(attributes.getModificationDate());
            }
            if(-1L != attributes.getCreationDate()) {
                status.setCreated(attributes.getCreationDate());
            }
        }
        if(options.metadata) {
            final Metadata sourceFeature = source.getFeature(Metadata.class);
            if(sourceFeature != null) {
                if(Metadata.EMPTY == attributes.getMetadata()) {
                    progress.message(MessageFormat.format(LocaleFactory.localizedString("Reading metadata of {0}", "Status"),
                            file.getName()));
                    try {
                        status.setMetadata(sourceFeature.getMetadata(file));
                    }
                    catch(NotfoundException | AccessDeniedException | InteroperabilityException e) {
                        // Ignore
                    }
                }
                else {
                    // Retrieved with attributes of source
                    status.setMetadata(attributes.getMetadata());
                }
            }
        }
        if(options.encryption) {
            final Encryption sourceFeature = source.getFeature(Encryption.class);
            if(sourceFeature != null) {
                progress.message(MessageFormat.format(LocaleFactory.localizedString("Reading metadata of {0}", "Status"),
                        file.getName()));
                try {
                    status.setEncryption(sourceFeature.getEncryption(file));
                }
                catch(NotfoundException | AccessDeniedException | InteroperabilityException e) {
                    final Encryption targetFeature = destination.getFeature(Encryption.class);
                    if(targetFeature != null) {
                        status.setEncryption(targetFeature.getDefault(file));
                    }
                }
            }
            else {
                final Encryption targetFeature = destination.getFeature(Encryption.class);
                if(targetFeature != null) {
                    status.setEncryption(targetFeature.getDefault(file));
                }
            }
        }
        if(options.redundancy) {
            if(file.isFile()) {
                final Redundancy sourceFeature = source.getFeature(Redundancy.class);
                if(sourceFeature != null) {
                    progress.message(MessageFormat.format(LocaleFactory.localizedString("Reading metadata of {0}", "Status"),
                            file.getName()));
                    try {
                        status.setStorageClass(sourceFeature.getClass(file));
                    }
                    catch(NotfoundException | AccessDeniedException | InteroperabilityException e) {
                        final Redundancy targetFeature = destination.getFeature(Redundancy.class);
                        if(targetFeature != null) {
                            status.setStorageClass(targetFeature.getDefault(file));
                        }
                    }
                }
                else {
                    final Redundancy targetFeature = destination.getFeature(Redundancy.class);
                    if(targetFeature != null) {
                        status.setStorageClass(targetFeature.getDefault(file));
                    }
                }
            }
        }
        final Upload<?> upload = destination.getFeature(Upload.class);
        final Path target = files.get(file);
        final ChecksumCompute compute = upload.checksum(target, status);
        if(file.isDirectory()) {
            // Checksum of empty content required for placeholder upload to a bucket with Object Lock
            status.setChecksum(compute.compute(new NullInputStream(0L), status));
        }
        else if(options.checksum) {
            // Pass checksum of source only when the algorithm is supported by the destination
            final Checksum checksum = file.attributes().getChecksum();
            if(checksum.algorithm == compute.getAlgorithm()) {
                status.setChecksum(checksum);
            }
        }
        return status;
    }

    @Override
    public void apply(final Path source, final Local n, final TransferStatus status, final ProgressListener listener) {
        //
    }

    @Override
    public void complete(final Path source, final Local n, final TransferStatus status, final ProgressListener listener) {
        log.debug("Complete {} with status {}", source.getAbsolute(), status);
        if(status.isComplete()) {
            final Path target = files.get(source);
            if(!Permission.EMPTY.equals(status.getPermission())) {
                final UnixPermission feature = destination.getFeature(UnixPermission.class);
                if(feature != null) {
                    if(!Permission.EMPTY.equals(status.getPermission())) {
                        try {
                            listener.message(MessageFormat.format(LocaleFactory.localizedString("Changing permission of {0} to {1}", "Status"),
                                    target.getName(), status.getPermission()));
                            feature.setUnixPermission(target, status);
                        }
                        catch(BackgroundException e) {
                            // Ignore
                            log.warn(e.getMessage());
                        }
                    }
                }
            }
            if(!Acl.EMPTY.equals(status.getAcl())) {
                final AclPermission feature = destination.getFeature(AclPermission.class);
                if(feature != null) {
                    try {
                        listener.message(MessageFormat.format(LocaleFactory.localizedString("Changing permission of {0} to {1}", "Status"),
                                target.getName(), status.getAcl()));
                        feature.setPermission(target, status.getAcl());
                    }
                    catch(BackgroundException e) {
                        // Ignore
                        log.warn(e.getMessage());
                    }
                }
            }
            if(status.getModified() != null) {
                final Timestamp timestamp = destination.getFeature(Timestamp.class);
                if(timestamp != null) {
                    listener.message(MessageFormat.format(LocaleFactory.localizedString("Changing timestamp of {0} to {1}", "Status"),
                            target.getName(), UserDateFormatterFactory.get().getShortFormat(status.getModified())));
                    try {
                        timestamp.setTimestamp(target, status);
                    }
                    catch(BackgroundException e) {
                        // Ignore
                        log.warn(e.getMessage());
                    }
                }
            }
        }
    }
}
