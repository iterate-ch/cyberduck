package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2015 David Kocher. All rights reserved.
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

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.TestcontainerTest;

import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.UUID;

import static org.junit.Assert.*;

@Category(TestcontainerTest.class)
public class S3MultipartCopyFeatureTest extends AbstractS3Test {

    @Test
    public void testCopy() throws Exception {
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path test = new Path(container, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(1023);
        final TransferStatus status = new TransferStatus().setLength(content.length);
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final OutputStream out = new S3WriteFeature(session, acl).write(test, status, ConnectionCallback.noop);
        assertNotNull(out);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(new ByteArrayInputStream(content), out);
        out.close();
        // Set remote attributes
        test.withAttributes(status.getResponse());
        final Path copy = new Path(container, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        final S3MultipartCopyFeature feature = new S3MultipartCopyFeature(session, acl);
        final Path copied = feature.copy(test, copy, status, ConnectionCallback.noop, StreamListener.noop);
        assertTrue(new S3FindFeature(session, acl).find(test));
        assertNotEquals(test.attributes().getETag(), copied.attributes().getETag());
        assertNotEquals(test.attributes().getChecksum(), copied.attributes().getETag());
        assertEquals(content.length, new S3AttributesFinderFeature(session, acl).find(test).getSize());
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
        assertTrue(new S3FindFeature(session, acl).find(copy));
        assertEquals(content.length, new S3AttributesFinderFeature(session, acl).find(copy).getSize());
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(copy), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    @RunOn(S3TestServer.AWS_VIRTUALHOST)
    public void testCopyBucketNameInHostname() throws Exception {
        final Path test = new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(1023);
        final TransferStatus status = new TransferStatus().setLength(content.length);
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final OutputStream out = new S3WriteFeature(session, acl).write(test, status, ConnectionCallback.noop);
        assertNotNull(out);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(new ByteArrayInputStream(content), out);
        out.close();
        test.attributes().setSize(content.length);
        final Path copy = new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final S3MultipartCopyFeature feature = new S3MultipartCopyFeature(session, acl);
        feature.copy(test, copy, status, ConnectionCallback.noop, StreamListener.noop);
        assertTrue(new S3FindFeature(session, acl).find(test));
        assertEquals(content.length, new S3AttributesFinderFeature(session, acl).find(test).getSize());
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
        assertTrue(new S3FindFeature(session, acl).find(copy));
        assertEquals(content.length, new S3AttributesFinderFeature(session, acl).find(copy).getSize());
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(copy), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testCopyAWS4Signature() throws Exception {
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path test = new Path(container, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(1023);
        final TransferStatus status = new TransferStatus().setLength(content.length);
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final OutputStream out = new S3WriteFeature(session, acl).write(test, status, ConnectionCallback.noop);
        assertNotNull(out);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(new ByteArrayInputStream(content), out);
        out.close();
        test.attributes().setSize(content.length);
        final Path copy = new Path(container, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));

        final S3MultipartCopyFeature feature = new S3MultipartCopyFeature(session, acl);
        feature.copy(test, copy, status, ConnectionCallback.noop, StreamListener.noop);
        assertTrue(new S3FindFeature(session, acl).find(test));
        assertEquals(content.length, new S3AttributesFinderFeature(session, acl).find(test).getSize());
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
        assertTrue(new S3FindFeature(session, acl).find(copy));
        assertEquals(content.length, new S3AttributesFinderFeature(session, acl).find(copy).getSize());
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(copy), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testCopyLengthOfSource() throws Exception {
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path test = new Path(container, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(1023);
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final OutputStream out = new S3WriteFeature(session, acl).write(test, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        assertNotNull(out);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(new ByteArrayInputStream(content), out);
        out.close();
        final Path copy = new Path(container, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        // Length in status less than size of source
        new S3MultipartCopyFeature(session, acl).copy(test, copy, new TransferStatus().setLength(content.length - 96), ConnectionCallback.noop, StreamListener.noop);
        assertEquals(content.length, new S3AttributesFinderFeature(session, acl).find(copy).getSize());
        new S3DefaultDeleteFeature(session, acl).delete(Arrays.asList(test, copy), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
