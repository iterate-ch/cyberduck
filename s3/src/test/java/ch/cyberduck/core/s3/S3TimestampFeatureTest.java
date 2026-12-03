package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2021 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DefaultPathPredicate;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.TestcontainerTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;

@Category(TestcontainerTest.class)
public class S3TimestampFeatureTest extends AbstractS3Test {

    @Test
    public void testFindTimestamp() throws Exception {
        this.assumeNot(S3TestServer.CEPH, "Version ID of copy is not returned");
        final Path bucket = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final TransferStatus status = new TransferStatus();
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path test = new S3TouchFeature(session).touch(new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(bucket,
                        new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)),
                status.setCreated(1695159781972L).setModified(1530305150672L));
        final String versionId = test.attributes().getVersionId();
        assertEquals(1530305150000L, status.getResponse().getModificationDate());
        assertEquals(1695159781000L, status.getResponse().getCreationDate());
        final PathAttributes attributes = new S3AttributesFinderFeature(session, acl).find(test);
        assertEquals(1530305150000L, attributes.getModificationDate());
        assertEquals(1695159781000L, attributes.getCreationDate());
        final Map<String, String> metadata = attributes.getMetadata();
        assertEquals(3, metadata.size());
        assertTrue(metadata.containsKey("mtime"));
        assertTrue(metadata.containsKey("btime"));
        assertTrue(metadata.containsKey("Content-Type"));
        final S3TimestampFeature feature = new S3TimestampFeature(session, acl);
        feature.setTimestamp(test, status.setModified(1630305150672L).setCreated(1530305160672L));
        assertNotEquals(versionId, status.getResponse().getVersionId());
        assertEquals("1630305150", status.getResponse().getMetadata().get("mtime"));
        assertEquals("1530305160", status.getResponse().getMetadata().get("btime"));
        // Dates in response parsed from written headers
        assertEquals(1630305150000L, status.getResponse().getModificationDate());
        assertEquals(1530305160000L, status.getResponse().getCreationDate());
        // Size unchanged by update of metadata
        assertEquals(test.attributes().getSize(), status.getResponse().getSize());
        final PathAttributes attributesAfterSettingNewTimestamps = new S3AttributesFinderFeature(session, acl).find(test.withAttributes(status.getResponse()));
        assertNotEquals(metadata, attributesAfterSettingNewTimestamps.getMetadata());
        assertEquals("1630305150", attributesAfterSettingNewTimestamps.getMetadata().get("mtime"));
        assertEquals("1530305160", attributesAfterSettingNewTimestamps.getMetadata().get("btime"));
        assertEquals(metadata.size(), attributesAfterSettingNewTimestamps.getMetadata().size());
        assertNotEquals(versionId, attributesAfterSettingNewTimestamps.getVersionId());
        assertEquals(status.getResponse().getVersionId(), attributesAfterSettingNewTimestamps.getVersionId());
        assertEquals(1630305150000L, attributesAfterSettingNewTimestamps.getModificationDate());
        assertEquals(1530305160000L, attributesAfterSettingNewTimestamps.getCreationDate());
        test.attributes().setModificationDate(1630305150000L);
        final Path found = new S3ObjectListService(session, acl, true).list(bucket, new DisabledListProgressListener()).find(new DefaultPathPredicate(test));
        assertEquals(1630305150000L, found.attributes().getModificationDate());
        final Path moved = new S3MoveFeature(session, acl).move(test, new Path(bucket,
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), status, new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertEquals(1630305150000L, moved.attributes().getModificationDate());
        assertEquals(1630305150000L, new S3AttributesFinderFeature(session, acl).find(moved).getModificationDate());
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(moved), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testSetTimestampPreservesMetadata() throws Exception {
        this.assumeNot(S3TestServer.CEPH, "Version ID of copy is not returned");
        final Path bucket = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Map<String, String> custom = new HashMap<>();
        custom.put("key", "value");
        custom.put("other", "something");
        final Path test = new S3TouchFeature(session).touch(new S3WriteFeature(session, acl),
                new Path(bucket, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)),
                new TransferStatus().setMetadata(custom));
        test.attributes().setMetadata(new S3MetadataFeature(session, acl).getMetadata(test));
        final TransferStatus status = new TransferStatus().setModified(1630305150672L).setCreated(1530305160672L);
        new S3TimestampFeature(session, acl).setTimestamp(test, status);
        final PathAttributes attributes = new S3AttributesFinderFeature(session, acl).find(test.withAttributes(status.getResponse()));
        // Existing metadata kept in addition to timestamps
        assertEquals("value", attributes.getMetadata().get("key"));
        assertEquals("something", attributes.getMetadata().get("other"));
        assertEquals("1630305150", attributes.getMetadata().get("mtime"));
        assertEquals("1530305160", attributes.getMetadata().get("btime"));
        assertEquals(1630305150000L, attributes.getModificationDate());
        assertEquals(1530305160000L, attributes.getCreationDate());
        // Existing metadata also kept when attributes of file from listing are not retrieved with metadata
        final Path found = new S3ObjectListService(session, acl, true).list(bucket, new DisabledListProgressListener()).find(new DefaultPathPredicate(test));
        assertNotNull(found);
        final TransferStatus second = new TransferStatus().setModified(1640305150672L);
        new S3TimestampFeature(session, acl).setTimestamp(found, second);
        // Read version written by second update
        final Map<String, String> after = new S3MetadataFeature(session, acl).getMetadata(new Path(test).withAttributes(second.getResponse()));
        assertEquals("value", after.get("key"));
        assertEquals("something", after.get("other"));
        assertEquals("1640305150", after.get("mtime"));
        assertEquals("1530305160", after.get("btime"));
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testFindMillisecondsTimestamp() throws Exception {
        final Map<String, String> headers = new HashMap<>();
        headers.put("Mtime", "1530305150672"); // milliseconds
        assertEquals(1530305150672L, S3TimestampFeature.fromHeaders(
                S3TimestampFeature.METADATA_MODIFICATION_DATE, headers).longValue());
        headers.put("Mtime", "1530305150"); // seconds
        assertEquals(1530305150000L, S3TimestampFeature.fromHeaders(
                S3TimestampFeature.METADATA_MODIFICATION_DATE, headers).longValue());
    }
}
