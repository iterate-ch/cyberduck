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
import ch.cyberduck.core.features.VersionIdProvider;
import ch.cyberduck.core.preferences.PreferencesFactory;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public abstract class CachingVersionIdProvider implements VersionIdProvider {
    private static final Logger log = LogManager.getLogger(CachingVersionIdProvider.class);

    private final LRUCache<SimplePathPredicate, String> cache
            = LRUCache.build(PreferencesFactory.get().getLong("fileid.cache.size"));

    private final Protocol.Case sensitivity;

    protected CachingVersionIdProvider(final Protocol.Case sensitivity) {
        this.sensitivity = sensitivity;
    }

    /**
     * Lookup version identifier from cache or file attributes. Prefer cached identifier over file attributes that may
     * reference a previously deleted item with the same path. Return version identifier from attributes for previous
     * or trashed versions not tracked in the cache.
     *
     * @param file Remote path
     * @return Null if not found in cache or attributes
     */
    @Override
    public String getVersionId(final Path file) throws BackgroundException {
        if(file.attributes().isDuplicate() || file.attributes().isTrashed()) {
            if(StringUtils.isNotBlank(file.attributes().getVersionId())) {
                log.debug("Return version {} from attributes for previous version {}", file.attributes().getVersionId(), file);
                return file.attributes().getVersionId();
            }
        }
        final String cached = cache.get(this.toPredicate(file));
        if(cached != null) {
            log.debug("Return cached versionid {} for file {}", cached, file);
            return cached;
        }
        if(StringUtils.isNotBlank(file.attributes().getVersionId())) {
            log.debug("Return version {} from attributes for file {}", file.attributes().getVersionId(), file);
            return file.attributes().getVersionId();
        }
        return null;
    }

    private SimplePathPredicate toPredicate(final Path file) {
        return sensitivity == Protocol.Case.sensitive ? new CaseSensitivePathPredicate(file) : new CaseInsensitivePathPredicate(file);
    }

    /**
     * Cache version identifier
     *
     * @param file Remote path
     * @param id   Null to remove from cache
     * @return Input parameter
     */
    public String cache(final Path file, final String id) {
        log.debug("Cache {} for file {}", id, file);
        if(null == id) {
            log.warn("Invalidate cached id for {}", file);
            cache.remove(this.toPredicate(file));
            file.attributes().setVersionId(null);
            if(file.isDirectory()) {
                for(SimplePathPredicate entry : cache.asMap().keySet()) {
                    if(entry.isChild(this.toPredicate(file))) {
                        log.warn("Invalidate cached id for {}", entry);
                        cache.remove(entry);
                    }
                }
            }
        }
        else {
            if(file.attributes().isDuplicate()) {
                log.warn("Skip caching for previous version {}", file);
                return id;
            }
            if(file.attributes().isTrashed()) {
                log.warn("Skip caching for trashed version {}", file);
                return id;
            }
            cache.put(this.toPredicate(file), id);
            file.attributes().setVersionId(id);
        }
        return id;
    }

    @Override
    public void clear() {
        cache.clear();
    }
}
