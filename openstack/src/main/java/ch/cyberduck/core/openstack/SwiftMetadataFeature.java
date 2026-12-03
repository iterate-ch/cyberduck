package ch.cyberduck.core.openstack;

/*
 * Copyright (c) 2013 David Kocher. All rights reserved.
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
 * Bug fixes, suggestions and comments should be sent to:
 * feedback@cyberduck.ch
 */

import ch.cyberduck.core.DefaultIOExceptionMappingService;
import ch.cyberduck.core.DefaultPathContainerService;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Metadata;
import ch.cyberduck.core.preferences.HostPreferences;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.shared.MetadataSizeFilter;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.codec.EncoderException;
import org.apache.commons.codec.net.URLCodec;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import ch.iterate.openstack.swift.Constants;
import ch.iterate.openstack.swift.exception.GenericException;
import ch.iterate.openstack.swift.model.ContainerMetadata;

public class SwiftMetadataFeature implements Metadata {
    private static final Logger log = LogManager.getLogger(SwiftMetadataFeature.class);

    private final SwiftSession session;
    private final PathContainerService containerService = new DefaultPathContainerService();
    private final SwiftRegionService regionService;

    public SwiftMetadataFeature(final SwiftSession session) {
        this(session, new SwiftRegionService(session));
    }

    public SwiftMetadataFeature(final SwiftSession session, final SwiftRegionService regionService) {
        this.session = session;
        this.regionService = regionService;
    }

    @Override
    public Map<String, String> getDefault(final Path file) {
        final Map<String, String> metadata = HostPreferencesFactory.get(session.getHost()).getMap("openstack.metadata.default");
        if(metadata.isEmpty()) {
            return Metadata.EMPTY;
        }
        return metadata;
    }

    @Override
    public Map<String, String> getMetadata(final Path file) throws BackgroundException {
        try {
            if(containerService.isContainer(file)) {
                final ContainerMetadata meta
                    = session.getClient().getContainerMetaData(regionService.lookup(file),
                    containerService.getContainer(file).getName());
                return meta.getMetaData();
            }
            else {
                return new SwiftAttributesFinderFeature(session).find(file).getMetadata();
            }
        }
        catch(GenericException e) {
            throw new SwiftExceptionMappingService().map("Failure to read attributes of {0}", e, file);
        }
        catch(IOException e) {
            throw new DefaultIOExceptionMappingService().map("Failure to read attributes of {0}", e, file);
        }
    }

    @Override
    public void setMetadata(final Path file, final TransferStatus status) throws BackgroundException {
        try {
            if(containerService.isContainer(file)) {
                final Map<String, String> removal = new HashMap<>();
                for(Map.Entry<String, String> entry : file.attributes().getMetadata().entrySet()) {
                    // Choose metadata values to remove
                    if(!status.getMetadata().containsKey(entry.getKey())) {
                        log.debug("Remove metadata with key {}", entry.getKey());
                        removal.put(entry.getKey(), StringUtils.EMPTY);
                    }
                }
                if(!removal.isEmpty()) {
                    // Separate request to not count removals for limits of new metadata
                    log.debug("Remove metadata {} for file {}", removal.keySet(), file);
                    session.getClient().updateContainerMetadata(regionService.lookup(file),
                        containerService.getContainer(file).getName(), removal);
                }
                // Metadata written with entries exceeding limits removed
                status.setMetadata(filter(session.getHost(), file, status.getMetadata()));
                log.debug("Write metadata {} for file {}", status, file);
                session.getClient().updateContainerMetadata(regionService.lookup(file),
                    containerService.getContainer(file).getName(), status.getMetadata());
            }
            else {
                // Metadata written with entries exceeding limits removed
                status.setMetadata(filter(session.getHost(), file, status.getMetadata()));
                log.debug("Write metadata {} for file {}", status, file);
                session.getClient().updateObjectMetadata(regionService.lookup(file),
                    containerService.getContainer(file).getName(), containerService.getKey(file), status.getMetadata());
            }
        }
        catch(GenericException e) {
            throw new SwiftExceptionMappingService().map("Failure to write attributes of {0}", e, file);
        }
        catch(IOException e) {
            throw new DefaultIOExceptionMappingService().map("Failure to write attributes of {0}", e, file);
        }
    }

    /**
     * @param host     Bookmark with limits in preferences
     * @param file     File
     * @param metadata Metadata to write
     * @return Metadata with entries exceeding limits removed. Editable HTTP headers are not subject to limits
     */
    public static Map<String, String> filter(final Host host, final Path file, final Map<String, String> metadata) {
        final HostPreferences preferences = HostPreferencesFactory.get(host);
        return new MetadataSizeFilter()
                .withMaximumKeySize(preferences.getInteger("openstack.metadata.limit.key"))
                .withMaximumValueSize(preferences.getInteger("openstack.metadata.limit.value"))
                .withMaximumCount(preferences.getInteger("openstack.metadata.limit.count"))
                .withMaximumTotalSize(preferences.getInteger("openstack.metadata.limit.total"))
                .withExcluded(key -> Constants.HTTP_HEADER_EDITABLE_NAMES.contains(StringUtils.lowerCase(key)))
                // Limits apply to name without prefix of header read back from server
                .withName(key -> StringUtils.removeStartIgnoreCase(StringUtils.removeStartIgnoreCase(key, Constants.X_OBJECT_META), Constants.X_CONTAINER_META))
                // Values are percent encoded in headers
                .withEncoder(value -> {
                    try {
                        return new URLCodec().encode(value).replaceAll("\\+", "%20");
                    }
                    catch(EncoderException e) {
                        return value;
                    }
                })
                .filter(file, metadata);
    }
}
