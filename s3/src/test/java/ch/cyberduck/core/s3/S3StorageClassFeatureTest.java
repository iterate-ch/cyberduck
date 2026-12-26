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

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Home;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.TestcontainerTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.UUID;

import software.amazon.awssdk.services.s3.model.StorageClass;

import static org.junit.Assert.*;

@Category(TestcontainerTest.class)
public class S3StorageClassFeatureTest extends AbstractS3Test {

    @Test
    @RunOn(S3TestServer.AWS)
    public void testGetClasses() {
        assertArrayEquals(Collections.singletonList(StorageClass.STANDARD.toString()).toArray(),
                new S3StorageClassFeature(new S3Session(new Host(new S3Protocol()), new DisabledX509TrustManager(), new DefaultX509KeyManager()), new S3AccessControlListFeature(session)).getClasses(Home.root()).toArray());
        assertArrayEquals(Arrays.asList(StorageClass.STANDARD.toString(), "INTELLIGENT_TIERING",
                        StorageClass.STANDARD_IA.toString(), "ONEZONE_IA", StorageClass.REDUCED_REDUNDANCY.toString(), StorageClass.GLACIER.toString(), "GLACIER_IR", "DEEP_ARCHIVE").toArray(),
                new S3StorageClassFeature(session, new S3AccessControlListFeature(session)).getClasses(Home.root()).toArray());
    }

    @Test(expected = NotfoundException.class)
    public void testNotFound() throws Exception {
        final Path container = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Path test = new Path(container, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        final S3StorageClassFeature feature = new S3StorageClassFeature(session, new S3AccessControlListFeature(session));
        feature.getClass(test);
    }

    @Test
    @RunOn(S3TestServer.AWS)
    public void testSetClassFile() throws Exception {
        final S3StorageClassFeature feature = new S3StorageClassFeature(session, new S3AccessControlListFeature(session));
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        assertEquals(StorageClass.STANDARD.toString(), feature.getClass(container));
        final Path test = new S3TouchFeature(session).touch(new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        assertEquals(StorageClass.STANDARD.toString(), feature.getClass(test));
        feature.setClass(test, StorageClass.STANDARD_IA.toString());
        assertEquals(StorageClass.STANDARD_IA.toString(), feature.getClass(test));
        feature.setClass(test, StorageClass.REDUCED_REDUNDANCY.toString());
        assertEquals(StorageClass.REDUCED_REDUNDANCY.toString(), feature.getClass(test));
        assertEquals(StorageClass.REDUCED_REDUNDANCY.toString(), new S3AttributesFinderFeature(session, new S3AccessControlListFeature(session)).find(test).getStorageClass());
        new S3DefaultDeleteFeature(session, new S3AccessControlListFeature(session)).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test(expected = AccessDeniedException.class)
    @RunOn(S3TestServer.AWS)
    public void testSetClassFileInGlacier() throws Exception {
        final Path container = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final TransferStatus status = new TransferStatus();
        status.setStorageClass("GLACIER");
        final Path test = new S3TouchFeature(session).touch(new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), status);
        final S3StorageClassFeature feature = new S3StorageClassFeature(session, new S3AccessControlListFeature(session));
        assertEquals(StorageClass.GLACIER.toString(), feature.getClass(test));
        try {
            feature.setClass(test, StorageClass.STANDARD.toString());
        }
        finally {
            new S3DefaultDeleteFeature(session, new S3AccessControlListFeature(session)).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
        }
    }

    @Test
    @RunOn(S3TestServer.AWS)
    public void testSetClassPlaceholder() throws Exception {
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path test = new S3DirectoryFeature(session).mkdir(
                new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final S3StorageClassFeature feature = new S3StorageClassFeature(session, acl);
        assertEquals(StorageClass.STANDARD.toString(), feature.getClass(test));
        feature.setClass(test, StorageClass.STANDARD_IA.toString());
        assertEquals(StorageClass.STANDARD_IA.toString(), feature.getClass(test));
        feature.setClass(test, StorageClass.REDUCED_REDUNDANCY.toString());
        assertEquals(StorageClass.REDUCED_REDUNDANCY.toString(), feature.getClass(test));
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
