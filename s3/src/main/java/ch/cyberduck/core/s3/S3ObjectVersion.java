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

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import software.amazon.awssdk.services.s3.model.DeleteMarkerEntry;
import software.amazon.awssdk.services.s3.model.ObjectVersion;

/**
 * Version or delete marker in versioned listing
 */
public final class S3ObjectVersion {

    /**
     * Keys are returned in UTF-8 binary order
     */
    private static final Comparator<String> KEY_ORDER = (left, right) -> {
        final byte[] l = left.getBytes(StandardCharsets.UTF_8);
        final byte[] r = right.getBytes(StandardCharsets.UTF_8);
        for(int i = 0; i < Math.min(l.length, r.length); i++) {
            final int result = Integer.compare(l[i] & 0xff, r[i] & 0xff);
            if(0 != result) {
                return result;
            }
        }
        return Integer.compare(l.length, r.length);
    };

    private final ObjectVersion version;
    private final DeleteMarkerEntry marker;

    private S3ObjectVersion(final ObjectVersion version, final DeleteMarkerEntry marker) {
        this.version = version;
        this.marker = marker;
    }

    public String getKey() {
        return this.isDeleteMarker() ? marker.key() : version.key();
    }

    public String getVersionId() {
        return this.isDeleteMarker() ? marker.versionId() : version.versionId();
    }

    public boolean isLatest() {
        return Boolean.TRUE.equals(this.isDeleteMarker() ? marker.isLatest() : version.isLatest());
    }

    public Instant getLastModified() {
        return this.isDeleteMarker() ? marker.lastModified() : version.lastModified();
    }

    public boolean isDeleteMarker() {
        return null != marker;
    }

    /**
     * @return Null for delete marker
     */
    public ObjectVersion getVersion() {
        return version;
    }

    /**
     * Restore order of versions in listing. Versions and delete markers are interleaved in the response from the server
     * with the most recent first but only available as separate lists.
     *
     * @param versions Versions ordered by key and most recent first
     * @param markers  Delete markers ordered by key and most recent first
     * @return Versions and delete markers ordered by key and most recent first
     */
    public static List<S3ObjectVersion> merge(final List<ObjectVersion> versions, final List<DeleteMarkerEntry> markers) {
        final Map<String, Deque<S3ObjectVersion>> v = new TreeMap<>(KEY_ORDER);
        final Map<String, Deque<S3ObjectVersion>> m = new TreeMap<>(KEY_ORDER);
        for(ObjectVersion version : versions) {
            v.computeIfAbsent(version.key(), key -> new ArrayDeque<>()).add(new S3ObjectVersion(version, null));
            m.computeIfAbsent(version.key(), key -> new ArrayDeque<>());
        }
        for(DeleteMarkerEntry marker : markers) {
            m.computeIfAbsent(marker.key(), key -> new ArrayDeque<>()).add(new S3ObjectVersion(null, marker));
            v.computeIfAbsent(marker.key(), key -> new ArrayDeque<>());
        }
        final List<S3ObjectVersion> merged = new ArrayList<>(versions.size() + markers.size());
        for(Map.Entry<String, Deque<S3ObjectVersion>> entry : v.entrySet()) {
            final Deque<S3ObjectVersion> left = entry.getValue();
            final Deque<S3ObjectVersion> right = m.get(entry.getKey());
            S3ObjectVersion last = null;
            while(!left.isEmpty() && !right.isEmpty()) {
                last = isBefore(left.peek(), right.peek(), last) ? left.poll() : right.poll();
                merged.add(last);
            }
            merged.addAll(left);
            merged.addAll(right);
        }
        return merged;
    }

    private static boolean isBefore(final S3ObjectVersion version, final S3ObjectVersion marker, final S3ObjectVersion last) {
        if(version.isLatest() != marker.isLatest()) {
            return version.isLatest();
        }
        if(null != version.getLastModified() && null != marker.getLastModified()) {
            final int order = version.getLastModified().compareTo(marker.getLastModified());
            if(0 != order) {
                return order > 0;
            }
        }
        // Same timestamp. Most likely a delete marker has been added after a version
        return null != last && last.isDeleteMarker();
    }

    @Override
    public String toString() {
        return String.valueOf(this.isDeleteMarker() ? marker : version);
    }
}
