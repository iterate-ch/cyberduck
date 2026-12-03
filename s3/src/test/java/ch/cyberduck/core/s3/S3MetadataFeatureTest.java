package ch.cyberduck.core.s3;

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
import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.TestcontainerTest;

import org.apache.commons.lang3.StringUtils;
import org.jets3t.service.Constants;
import org.jets3t.service.model.S3Object;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.Assert.*;

@Category(TestcontainerTest.class)
public class S3MetadataFeatureTest extends AbstractS3Test {

    @Test
    public void testGetMetadataBucket() throws Exception {
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Map<String, String> metadata = new S3MetadataFeature(session, new S3AccessControlListFeature(session)).getMetadata(container);
        assertTrue(metadata.isEmpty());
    }

    @Test
    public void testGetMetadataFile() throws Exception {
        final Path container = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Path test = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        new S3TouchFeature(session).touch(new S3WriteFeature(session, new S3AccessControlListFeature(session)), test, new TransferStatus()
                .setMetadata(Collections.singletonMap("app", "cyberduck"))
                .setMime("text/plain"));
        final S3MetadataFeature feature = new S3MetadataFeature(session, acl);
        final Map<String, String> metadata = feature.getMetadata(test);
        assertFalse(metadata.isEmpty());
        assertTrue(metadata.containsKey("app"));
        assertEquals("cyberduck", metadata.get("app"));
        assertTrue(metadata.containsKey("Content-Type"));
        assertEquals("text/plain", metadata.get("Content-Type"));
        assertFalse(metadata.containsKey(Constants.KEY_FOR_USER_METADATA));
        assertFalse(metadata.containsKey(Constants.KEY_FOR_SERVICE_METADATA));
        assertFalse(metadata.containsKey(Constants.KEY_FOR_COMPLETE_METADATA));
        feature.setMetadata(test, Collections.emptyMap());
        assertFalse(feature.getMetadata(test).containsKey("app"));
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testSetMetadataHttpHeaders() throws Exception {
        final Path container = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path test = new S3TouchFeature(session).touch(
                new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(container, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file)), new TransferStatus());
        final S3MetadataFeature feature = new S3MetadataFeature(session, acl);
        final Map<String, String> metadata = feature.getMetadata(test);

        metadata.put("Content-Disposition", "attachment");
        final TransferStatus status = new TransferStatus();
        feature.setMetadata(test, status.setMetadata(metadata));
        assertEquals(status.getMetadata(), status.getResponse().getMetadata());
        test.withAttributes(status.getResponse());
        assertTrue(feature.getMetadata(test).containsKey("Content-Disposition"));

        metadata.put("Cache-Control", "public,max-age=1");
        feature.setMetadata(test, status.setMetadata(metadata));
        assertEquals(status.getMetadata(), status.getResponse().getMetadata());
        test.withAttributes(status.getResponse());
        assertTrue(feature.getMetadata(test).containsKey("Cache-Control"));

        metadata.put("Content-Type", "text/html");
        feature.setMetadata(test, status.setMetadata(metadata));
        assertEquals(status.getMetadata(), status.getResponse().getMetadata());
        test.withAttributes(status.getResponse());
        assertTrue(feature.getMetadata(test).containsKey("Content-Type"));

        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    @RunOn(S3TestServer.AWS)
    public void testSetMetadataFileLeaveOtherFeatures() throws Exception {
        final Path container = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Path test = new Path(container, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        final S3AccessControlListFeature acls = new S3AccessControlListFeature(session);
        new S3TouchFeature(session).touch(new S3WriteFeature(session, new S3AccessControlListFeature(session)), test, new TransferStatus());
        final S3MetadataFeature feature = new S3MetadataFeature(session, acls);
        final Map<String, String> reference = feature.getMetadata(test);

        final String v = UUID.randomUUID().toString();

        final Acl acl = acls.getPermission(test);
        acl.addAll(new Acl.GroupUser(Acl.GroupUser.EVERYONE), new Acl.Role(Acl.Role.READ));
        acl.addAll(new Acl.GroupUser(Acl.GroupUser.AUTHENTICATED), new Acl.Role(Acl.Role.READ));
        acls.setPermission(test, acl);
        assertEquals(reference, feature.getMetadata(test));

        final S3StorageClassFeature storage = new S3StorageClassFeature(session, acls);
        storage.setClass(test, S3Object.STORAGE_CLASS_REDUCED_REDUNDANCY);
        assertEquals(S3Object.STORAGE_CLASS_REDUCED_REDUNDANCY, storage.getClass(test));
        assertEquals(reference, feature.getMetadata(test));

        final S3EncryptionFeature encryption = new S3EncryptionFeature(session, acls);
        encryption.setEncryption(test, S3EncryptionFeature.SSE_AES256);
        assertEquals("AES256", encryption.getEncryption(test).algorithm);
        assertEquals(reference, feature.getMetadata(test));

        final TransferStatus status = new TransferStatus();
        feature.setMetadata(test, status.setMetadata(Collections.singletonMap("Test", v)));
        test.withAttributes(status.getResponse());

        final Map<String, String> metadata = feature.getMetadata(test);
        assertFalse(metadata.isEmpty());
        assertTrue(metadata.containsKey("test"));
        assertEquals(v, metadata.get("test"));
        assertEquals(reference.size() + 1, metadata.size());

        assertEquals(S3Object.STORAGE_CLASS_REDUCED_REDUNDANCY, storage.getClass(test));
        assertEquals("AES256", encryption.getEncryption(test).algorithm);
        assertEquals(acl, acls.getPermission(test));

        new S3DefaultDeleteFeature(session, acls).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testSetDuplicateHeaderDifferentCapitalization() throws Exception {
        final Path container = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Path test = new Path(container, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        new S3TouchFeature(session).touch(new S3WriteFeature(session, new S3AccessControlListFeature(session)), test, new TransferStatus());
        final S3MetadataFeature feature = new S3MetadataFeature(session, acl);
        assertTrue(feature.getMetadata(test).containsKey("Content-Type"));
        feature.setMetadata(test, Collections.singletonMap("Content-type", "text/plain"));
        final Map<String, String> metadata = feature.getMetadata(test);
        assertTrue(metadata.containsKey("Content-Type"));
        assertEquals("text/plain", metadata.get("Content-Type"));
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    @RunOn({S3TestServer.AWS, S3TestServer.CLOUDSERVER})
    public void testSetMetadataTooLarge() throws Exception {
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Path test = new S3TouchFeature(session).touch(new S3WriteFeature(session, acl),
                new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        final S3MetadataFeature feature = new S3MetadataFeature(session, acl);
        final Map<String, String> metadata = new HashMap<>();
        metadata.put("k", StringUtils.repeat('a', 4096));
        metadata.put("small", "v");
        // Entry exceeding limit of user-defined metadata is skipped
        final TransferStatus status = new TransferStatus().setMetadata(metadata);
        feature.setMetadata(test, status);
        // Metadata written reported in status
        assertFalse(status.getMetadata().containsKey("k"));
        assertEquals("v", status.getMetadata().get("small"));
        // Response keeps attributes of file not included in request
        assertEquals(test.attributes().getSize(), status.getResponse().getSize());
        assertEquals(test.attributes().getETag(), status.getResponse().getETag());
        assertFalse(status.getResponse().getMetadata().containsKey("k"));
        // No headers of copy result in metadata
        assertFalse(status.getResponse().getMetadata().keySet().stream().anyMatch(key -> StringUtils.equalsAnyIgnoreCase(key, "ETag", "Last-Modified", "Content-Length")));
        final Map<String, String> result = feature.getMetadata(test);
        assertFalse(result.containsKey("k"));
        assertEquals("v", result.get("small"));
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
