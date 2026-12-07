package ch.cyberduck.core;

/*
 * Copyright (c) 2002-2022 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.cache.LRUCache;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.FileIdProvider;
import ch.cyberduck.core.preferences.PreferencesFactory;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public abstract class CachingFileIdProvider implements FileIdProvider {
    private static final Logger log = LogManager.getLogger(CachingFileIdProvider.class);

    private final LRUCache<SimplePathPredicate, String> cache
            = LRUCache.build(PreferencesFactory.get().getLong("fileid.cache.size"));

    private final Protocol.Case sensitivity;

    public CachingFileIdProvider(final Protocol.Case sensitivity) {
        this.sensitivity = sensitivity;
    }

    /**
     * Lookup file identifier from cache or file attributes. Prefer cached identifier over file attributes that may
     * reference a previously deleted item with the same path. Return file identifier from attributes for duplicate or
     * trashed items referencing a specific item not tracked in the cache.
     *
     * @param file Remote path
     * @return Null if not found in cache or attributes
     */
    @Override
    public String getFileId(final Path file) throws BackgroundException {
        if(file.attributes().isDuplicate() || file.attributes().isTrashed()) {
            if(StringUtils.isNotBlank(file.attributes().getFileId())) {
                log.debug("Return fileid {} from attributes for duplicate {}", file.attributes().getFileId(), file);
                return file.attributes().getFileId();
            }
        }
        final String cached = cache.get(this.toPredicate(file));
        if(cached != null) {
            log.debug("Return cached fileid {} for file {}", cached, file);
            return cached;
        }
        if(StringUtils.isNotBlank(file.attributes().getFileId())) {
            log.debug("Return fileid {} from attributes for file {}", file.attributes().getFileId(), file);
            return file.attributes().getFileId();
        }
        return null;
    }

    private SimplePathPredicate toPredicate(final Path file) {
        return sensitivity == Protocol.Case.sensitive ? new CaseSensitivePathPredicate(file) : new CaseInsensitivePathPredicate(file);
    }

    /**
     * Cache file identifier
     *
     * @param file Remote path
     * @param id   Null to remove from cache
     * @return Input parameter
     */
    public String cache(final Path file, final String id) {
        log.debug("Cache {} for file {}", id, file);
        if(null == id) {
            cache.remove(this.toPredicate(file));
            file.attributes().setFileId(null);
            if(file.isDirectory()) {
                for(SimplePathPredicate entry : cache.asMap().keySet()) {
                    if(entry.isChild(this.toPredicate(file))) {
                        cache.remove(entry);
                    }
                }
            }
        }
        else {
            if(file.attributes().isDuplicate()) {
                log.warn("Skip caching for duplicate {}", file);
                return id;
            }
            if(file.attributes().isTrashed()) {
                log.warn("Skip caching for trashed {}", file);
                return id;
            }
            cache.put(this.toPredicate(file), id);
            file.attributes().setFileId(id);
        }
        return id;
    }

    /**
     * Cache file identifier of item in directory listing to replace previously cached identifier of item changed by
     * other clients. Remove cached identifier for duplicates with the same path. Ignore trashed items.
     *
     * @param file Item from directory listing
     * @return Input parameter
     */
    public Path cache(final Path file) {
        if(file.attributes().isTrashed()) {
            return file;
        }
        if(file.attributes().isDuplicate()) {
            log.debug("Remove cached fileid for duplicate {}", file);
            cache.remove(this.toPredicate(file));
            return file;
        }
        if(StringUtils.isNotBlank(file.attributes().getFileId())) {
            this.cache(file, file.attributes().getFileId());
        }
        return file;
    }

    /**
     * Cache file identifiers of items in directory listing to replace previously cached identifiers of items changed
     * by other clients
     *
     * @param list Directory listing
     * @return Input parameter
     */
    public AttributedList<Path> cache(final AttributedList<Path> list) {
        for(Path file : list) {
            this.cache(file);
        }
        return list;
    }

    @Override
    public void clear() {
        cache.clear();
    }
}
