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

import org.junit.Test;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.stream.Collectors;

import software.amazon.awssdk.services.s3.model.DeleteMarkerEntry;
import software.amazon.awssdk.services.s3.model.ObjectVersion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class S3ObjectVersionTest {

    private static ObjectVersion version(final String key, final String id, final long timestamp, final boolean latest) {
        return ObjectVersion.builder().key(key).versionId(id).lastModified(Instant.ofEpochSecond(timestamp)).isLatest(latest).build();
    }

    private static DeleteMarkerEntry marker(final String key, final String id, final long timestamp, final boolean latest) {
        return DeleteMarkerEntry.builder().key(key).versionId(id).lastModified(Instant.ofEpochSecond(timestamp)).isLatest(latest).build();
    }

    @Test
    public void testMerge() {
        assertTrue(S3ObjectVersion.merge(Collections.emptyList(), Collections.emptyList()).isEmpty());
        assertEquals(Arrays.asList("a3", "a2", "a1", "b1", "c2", "c1"), S3ObjectVersion.merge(
                Arrays.asList(version("a", "a3", 3L, true), version("a", "a1", 1L, false), version("b", "b1", 1L, true), version("c", "c1", 1L, false)),
                Arrays.asList(marker("a", "a2", 2L, false), marker("c", "c2", 2L, true))
        ).stream().map(S3ObjectVersion::getVersionId).collect(Collectors.toList()));
    }

    @Test
    public void testMergeSameTimestamp() {
        // Latest first
        assertEquals(Arrays.asList("2", "1"), S3ObjectVersion.merge(
                Collections.singletonList(version("a", "1", 1L, false)), Collections.singletonList(marker("a", "2", 1L, true))
        ).stream().map(S3ObjectVersion::getVersionId).collect(Collectors.toList()));
        assertEquals(Arrays.asList("2", "1"), S3ObjectVersion.merge(
                Collections.singletonList(version("a", "2", 1L, true)), Collections.singletonList(marker("a", "1", 1L, false))
        ).stream().map(S3ObjectVersion::getVersionId).collect(Collectors.toList()));
    }

    @Test
    public void testMergeKeyOrder() {
        // UTF-8 binary order
        assertEquals(Arrays.asList("a", "\uffee", "\ud83d\ude00"), S3ObjectVersion.merge(
                Arrays.asList(version("\uffee", "1", 1L, true), version("\ud83d\ude00", "1", 1L, true)), Collections.singletonList(marker("a", "1", 1L, true))
        ).stream().map(S3ObjectVersion::getKey).collect(Collectors.toList()));
    }
}
