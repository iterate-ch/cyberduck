package ch.cyberduck.core.s3;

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

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Region known for bucket name
 */
public class S3RegionCache {

    private final Map<String, String> regions = new ConcurrentHashMap<>();

    public String get(final String bucket) {
        if(null == bucket) {
            return null;
        }
        return regions.get(bucket);
    }

    public void put(final String bucket, final String region) {
        if(null == bucket || null == region) {
            return;
        }
        regions.put(bucket, region);
    }

    public boolean contains(final String bucket) {
        return null != this.get(bucket);
    }

    public void remove(final String bucket) {
        if(null == bucket) {
            return;
        }
        regions.remove(bucket);
    }

    public void clear() {
        regions.clear();
    }
}
