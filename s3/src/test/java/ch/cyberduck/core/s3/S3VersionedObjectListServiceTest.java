package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2017 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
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
 */

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.AsciiRandomStringService;
import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.DefaultPathPredicate;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.DisabledPasswordCallback;
import ch.cyberduck.core.Filter;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.SimplePathPredicate;
import ch.cyberduck.core.VersioningConfiguration;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Home;
import ch.cyberduck.core.features.Versioning;
import ch.cyberduck.core.http.HttpResponseOutputStream;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.shared.DefaultAttributesFinderFeature;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.TestcontainerTest;

import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.io.ByteArrayInputStream;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.regex.Pattern;

import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

import static org.junit.Assert.*;

@Category(TestcontainerTest.class)
public class S3VersionedObjectListServiceTest extends AbstractS3Test {

    @Test
    public void testList() throws Exception {
        this.assumeNot(S3TestServer.SEAWEEDFS, "Empty ETag listed for objects in a bucket without versioning");
        final Path bucket = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path file = new S3TouchFeature(session).touch(new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(bucket, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        file.attributes().setVersionId("null");
        final AttributedList<Path> list = new S3VersionedObjectListService(session, new S3AccessControlListFeature(session)).list(bucket, new DisabledListProgressListener());
        assertNotSame(AttributedList.EMPTY, list);
        final Path lookup = list.find(new DefaultPathPredicate(file));
        assertNotNull(lookup);
        assertEquals(file, lookup);
        assertSame(bucket, lookup.getParent());
        assertEquals("d41d8cd98f00b204e9800998ecf8427e", lookup.attributes().getChecksum().hash);
        assertEquals("d41d8cd98f00b204e9800998ecf8427e", Checksum.parse(lookup.attributes().getETag()).hash);
    }

    @Test
    @RunOn(S3TestServer.AWS_VIRTUALHOST)
    public void testListVirtualHostStyle() throws Exception {
        final Path bucket = Home.root();
        assertNotSame(AttributedList.EMPTY, new S3VersionedObjectListService(session, new S3AccessControlListFeature(session)).list(
                bucket, new DisabledListProgressListener()));
    }

    @Test
    public void testDirectory() throws Exception {
        final Path bucket = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path directory = new S3DirectoryFeature(session).mkdir(new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(bucket, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final S3VersionedObjectListService feature = new S3VersionedObjectListService(session, acl);
        assertTrue(feature.list(bucket, new DisabledListProgressListener()).contains(directory));
        assertTrue(feature.list(directory, new DisabledListProgressListener()).isEmpty());
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(directory), LoginCallback.noop, new Delete.DisabledCallback());
        assertFalse(feature.list(bucket, new DisabledListProgressListener()).contains(directory));
        try {
            feature.list(directory, new DisabledListProgressListener());
            fail();
        }
        catch(NotfoundException e) {

        }
    }

    @Test
    public void testListNotFoundFolder() throws Exception {
        final Path container = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final String name = new AlphanumericRandomStringService().random();
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        try {
            new S3VersionedObjectListService(session, acl).list(new Path(container, name, EnumSet.of(Path.Type.directory)), new DisabledListProgressListener());
        }
        catch(NotfoundException e) {
            // Expected
        }
        final Path file = new S3TouchFeature(session).touch(new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(container, String.format("%s-", name), EnumSet.of(Path.Type.file)), new TransferStatus());
        try {
            new S3VersionedObjectListService(session, acl).list(new Path(container, name, EnumSet.of(Path.Type.directory)), new DisabledListProgressListener());
            fail();
        }
        catch(NotfoundException e) {
            // Expected
        }
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListFile() throws Exception {
        final Path container = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final String name = new AlphanumericRandomStringService().random();
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path file = new S3TouchFeature(session).touch(new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(container, name, EnumSet.of(Path.Type.file)), new TransferStatus());
        try {
            new S3VersionedObjectListService(session, acl).list(new Path(container, name, EnumSet.of(Path.Type.directory)), new DisabledListProgressListener());
            fail();
        }
        catch(NotfoundException e) {
            // Expected
        }
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testEnableVersioningExistingFiles() throws Exception {
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path bucket = new S3DirectoryFeature(session)
                .mkdir(new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(new AsciiRandomStringService().random().toLowerCase(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        assertTrue(new S3FindFeature(session, acl).find(bucket));
        final Path file = new S3TouchFeature(session).touch(new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(bucket, new AsciiRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        final S3WriteFeature feature = new S3WriteFeature(session, acl);
        {
            final byte[] content = RandomUtils.nextBytes(1024);
            final TransferStatus status = new TransferStatus();
            status.setLength(content.length);
            final HttpResponseOutputStream<HeadObjectResponse> out = feature.write(file, status, ConnectionCallback.noop);
            new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
            file.withAttributes(new S3AttributesAdapter(session.getHost()).toAttributes(out.getStatus()));
            assertEquals(content.length, new S3AttributesFinderFeature(session, acl).find(file).getSize());
            final PathAttributes attr = new S3AttributesFinderFeature(session, acl).find(file);
            assertEquals(content.length, attr.getSize());
            assertNull(new S3AttributesFinderFeature(session, acl).find(file).getVersionId());
        }
        assertNull(new S3AttributesFinderFeature(session, acl).find(file).getVersionId());
        session.getFeature(Versioning.class).setConfiguration(bucket, new DisabledPasswordCallback(),
                new VersioningConfiguration(true));
        {
            final byte[] content = RandomUtils.nextBytes(256);
            final TransferStatus status = new TransferStatus();
            status.setLength(content.length);
            final HttpResponseOutputStream<HeadObjectResponse> out = feature.write(file, status, ConnectionCallback.noop);
            new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
            file.withAttributes(new S3AttributesAdapter(session.getHost()).toAttributes(out.getStatus()));
            assertEquals(content.length, new S3AttributesFinderFeature(session, acl).find(file).getSize());
            final PathAttributes attr = new S3AttributesFinderFeature(session, acl).find(file);
            assertEquals(content.length, attr.getSize());
            assertNotNull(attr.getVersionId());
        }
        final AttributedList<Path> list = new S3VersionedObjectListService(session, acl).list(bucket, new DisabledListProgressListener()).filter(
                new Filter<Path>() {
                    @Override
                    public boolean accept(final Path f) {
                        return new SimplePathPredicate(file).test(f);
                    }

                    @Override
                    public Pattern toPattern() {
                        return null;
                    }
                }
        );
        assertEquals(2, list.size());
        final AttributedList<Path> versions = new S3VersioningFeature(session, acl).list(file, new DisabledListProgressListener());
        assertEquals(1, versions.size());
        assertEquals(versions.get(0), list.get(1));
        new S3DefaultDeleteFeature(session, acl).delete(Arrays.asList(
                new Path(file).withAttributes(new DefaultPathAttributes().setVersionId("null")),
                new Path(file).withAttributes(new DefaultAttributesFinderFeature(session).find(file)), bucket), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListEncodedCharacter() throws Exception {
        this.assumeNot(S3TestServer.SEAWEEDFS, "Listing of versions ignores URL encoding of keys");
        final Path container = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        container.attributes().setRegion("us-east-1");
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path placeholder = new S3TouchFeature(session).touch(
                new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(container, String.format("^<%%%s", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file)), new TransferStatus());
        assertTrue(new S3VersionedObjectListService(session, acl).list(container, new DisabledListProgressListener()).contains(placeholder));
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(placeholder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListInvisibleCharacter() throws Exception {
        this.assumeNot(S3TestServer.CLOUDSERVER, "Object keys with control characters are rejected");
        this.assumeNot(S3TestServer.RUSTFS, "Object keys with control characters are rejected");
        this.assumeNot(S3TestServer.SEAWEEDFS, "Listing of versions ignores URL encoding of keys");
        final Path container = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        container.attributes().setRegion("us-east-1");
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path placeholder = new S3TouchFeature(session).touch(
                new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(container, String.format("test-\u001F-%s", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file)), new TransferStatus());
        assertTrue(new S3VersionedObjectListService(session, acl).list(container, new DisabledListProgressListener()).contains(placeholder));
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(placeholder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListFilePlusCharacter() throws Exception {
        this.assumeNot(S3TestServer.SEAWEEDFS, "Listing of versions ignores URL encoding of keys");
        final Path container = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        container.attributes().setRegion("us-east-1");
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path placeholder = new S3TouchFeature(session).touch(
                new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(container, String.format("test+%s", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file)), new TransferStatus());
        assertTrue(new S3VersionedObjectListService(session, acl).list(container, new DisabledListProgressListener()).contains(placeholder));
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(placeholder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListPlaceholderPlusCharacter() throws Exception {
        this.assumeNot(S3TestServer.SEAWEEDFS, "Listing of versions ignores URL encoding of keys");
        final Path bucket = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        bucket.attributes().setRegion("us-east-1");
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path directory = new S3DirectoryFeature(session).mkdir(new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(bucket, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus().setLength(0L));
        final Path placeholder = new S3DirectoryFeature(session).mkdir(
                new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(directory, String.format("test+%s", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertTrue(new S3VersionedObjectListService(session, acl).list(directory, new DisabledListProgressListener()).contains(placeholder));
        assertTrue(new S3VersionedObjectListService(session, acl).list(placeholder, new DisabledListProgressListener()).isEmpty());
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(placeholder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    //                                         | directory placeholder without delete marker | directory placeholder with delete marker  | no directory placeholder
    // no child objects                        |               !hidden (1)                   |                    hidden (2)             |          xxx
    // all child objects have a delete marker  |               !hidden (3)                   |                    hidden (4)             |         hidden (5)
    // some child objects have a delete marker |               !hidden (6)                   |                    !hidden (7)            |         !hidden (8)
    //

    /**
     * Testcases (1) and (2)
     */
    @Test
    public void testDirectoyPlaceholderNoChildren() throws Exception {
        this.assumeNot(S3TestServer.MINIO, "Directory placeholder objects are not versioned");
        this.assumeNot(S3TestServer.RUSTFS, "Directory placeholder objects are not versioned");
        this.assumeNot(S3TestServer.SEAWEEDFS, "Directory placeholder objects are not versioned");
        final Path bucket = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path directory = new S3DirectoryFeature(session).mkdir(new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(bucket, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertFalse(isDuplicate(directory, new S3VersionedObjectListService(session, acl).list(bucket, new DisabledListProgressListener())));
        // Nullify version to add delete marker
        directory.attributes().setVersionId(null);
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(directory), LoginCallback.noop, new Delete.DisabledCallback());
        assertTrue(isTrashed(directory, new S3VersionedObjectListService(session, acl).list(bucket, new DisabledListProgressListener())));
    }

    /**
     * Testcases (3), (4), (6) and (7)
     */
    @Test
    public void testDirectoyPlaceholderWithChildren() throws Exception {
        this.assumeNot(S3TestServer.MINIO, "Directory placeholder objects are not versioned");
        this.assumeNot(S3TestServer.RUSTFS, "Directory placeholder objects are not versioned");
        this.assumeNot(S3TestServer.SEAWEEDFS, "Directory placeholder objects are not versioned");
        final Path bucket = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path directory = new S3DirectoryFeature(session).mkdir(new S3WriteFeature(session, acl), new Path(bucket, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertTrue(new S3VersionedObjectListService(session, acl).list(bucket, new DisabledListProgressListener()).contains(directory));
        final Path child1 = new S3TouchFeature(session).touch(new S3WriteFeature(session, acl), new Path(directory, new AsciiRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        assertTrue(new S3VersionedObjectListService(session, acl).list(directory, new DisabledListProgressListener()).contains(child1));
        // Nullify version to add delete marker
        child1.attributes().setVersionId(null);
        final Path child2 = new S3TouchFeature(session).touch(new S3WriteFeature(session, acl), new Path(directory, new AsciiRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        assertTrue(new S3VersionedObjectListService(session, acl).list(directory, new DisabledListProgressListener()).contains(child2));
        // Nullify version to add delete marker
        child2.attributes().setVersionId(null);
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(child1), LoginCallback.noop, new Delete.DisabledCallback());
        assertTrue(isTrashed(child1, new S3VersionedObjectListService(session, acl).list(directory, new DisabledListProgressListener())));
        assertFalse(isTrashed(directory, new S3VersionedObjectListService(session, acl).list(bucket, new DisabledListProgressListener())));
        assertFalse(isDuplicate(directory, new S3VersionedObjectListService(session, acl).list(bucket, new DisabledListProgressListener())));
        // Nullify version to add delete marker
        directory.attributes().setVersionId(null);
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(directory), LoginCallback.noop, new Delete.DisabledCallback());
        // No placeholder object but child object under this prefix should still be found
        assertTrue(isTrashed(directory, new S3VersionedObjectListService(session, acl).list(bucket, new DisabledListProgressListener())));
        assertFalse(isDuplicate(directory, new S3VersionedObjectListService(session, acl).list(bucket, new DisabledListProgressListener())));
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(child2), LoginCallback.noop, new Delete.DisabledCallback());
        assertTrue(isTrashed(child2, new S3VersionedObjectListService(session, acl).list(directory, new DisabledListProgressListener())));
        assertTrue(isTrashed(directory, new S3VersionedObjectListService(session, acl).list(bucket, new DisabledListProgressListener())));
    }

    /**
     * Testcases (5) and (8)
     */
    @Test
    public void testNoDirectoyPlaceholderWithChildren() throws Exception {
        final Path bucket = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path directory = new Path(bucket, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path child1 = new S3TouchFeature(session).touch(new S3WriteFeature(session, acl), new Path(directory, new AsciiRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        assertTrue(new S3VersionedObjectListService(session, acl).list(bucket, new DisabledListProgressListener()).contains(directory));
        assertTrue(new S3VersionedObjectListService(session, acl).list(directory, new DisabledListProgressListener()).contains(child1));
        // Nullify version to add delete marker
        child1.attributes().setVersionId(null);
        final Path child2 = new S3TouchFeature(session).touch(new S3WriteFeature(session, acl), new Path(directory, new AsciiRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        assertTrue(new S3VersionedObjectListService(session, acl).list(directory, new DisabledListProgressListener()).contains(child2));
        // Nullify version to add delete marker
        child2.attributes().setVersionId(null);
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(child1), LoginCallback.noop, new Delete.DisabledCallback());
        assertTrue(isTrashed(child1, new S3VersionedObjectListService(session, acl).list(directory, new DisabledListProgressListener())));
        assertFalse(isTrashed(directory, new S3VersionedObjectListService(session, acl).list(bucket, new DisabledListProgressListener())));
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(child2), LoginCallback.noop, new Delete.DisabledCallback());
        assertTrue(isTrashed(child2, new S3VersionedObjectListService(session, acl).list(directory, new DisabledListProgressListener())));
        // Prefix with only deleted files must be marked as hidden
        assertTrue(isDuplicate(directory, new S3VersionedObjectListService(session, acl).list(bucket, new DisabledListProgressListener())));
    }

    private boolean isDuplicate(final Path file, final AttributedList<Path> list) {
        final Path found = list.find(new SimplePathPredicate(file));
        if(null == found) {
            fail(MessageFormat.format("Path {0} not found", file));
        }
        return found.attributes().isDuplicate();
    }

    private boolean isTrashed(final Path file, final AttributedList<Path> list) {
        final Path found = list.find(new SimplePathPredicate(file));
        if(null == found) {
            fail(MessageFormat.format("Path {0} not found", file));
        }
        return found.attributes().isTrashed();
    }

    @Test
    public void testListFileDot() throws Exception {
        this.assumeNot(S3TestServer.MINIO, "Dot object keys not supported");
        this.assumeNot(S3TestServer.CEPH, "Dot object keys not supported");
        this.assumeNot(S3TestServer.RUSTFS, "Dot object keys not supported");
        this.assumeNot(S3TestServer.SEAWEEDFS, "Dot object keys not supported");
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path file = new S3TouchFeature(session).touch(
                new S3WriteFeature(session, acl), new Path(container, ".", EnumSet.of(Path.Type.file)), new TransferStatus());
        assertEquals(".", file.getName());
        assertEquals(container, file.getParent());
        file.withAttributes(new S3AttributesFinderFeature(session, acl).find(file));
        assertNotNull(new S3VersionedObjectListService(session, acl).list(container, new DisabledListProgressListener())
                .find(new SimplePathPredicate(file)));
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListPlaceholderDot() throws Exception {
        this.assumeNot(S3TestServer.MINIO, "Dot object keys not supported");
        this.assumeNot(S3TestServer.CEPH, "Dot object keys not supported");
        this.assumeNot(S3TestServer.RUSTFS, "Dot object keys not supported");
        this.assumeNot(S3TestServer.SEAWEEDFS, "Dot object keys not supported");
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path placeholder = new S3DirectoryFeature(session).mkdir(
                new S3WriteFeature(session, acl), new Path(container, ".", EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertTrue(new S3VersionedObjectListService(session, acl).list(container, new DisabledListProgressListener()).contains(placeholder));
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(placeholder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListCommonPrefixSlashOnly() throws Exception {
        final Path container = new Path("test-eu-central-1-cyberduck-unsupportedprefix", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        assertTrue(new S3ObjectListService(session, acl).list(container, new DisabledListProgressListener()).isEmpty());
    }
}
