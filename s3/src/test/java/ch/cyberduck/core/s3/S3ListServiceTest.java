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

import ch.cyberduck.core.AsciiRandomStringService;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.DisabledPasswordCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Home;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.TestcontainerTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Collections;
import java.util.EnumSet;

import software.amazon.awssdk.services.s3.model.CreateMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.MultipartUpload;

import static org.junit.Assert.assertNotNull;

@Category(TestcontainerTest.class)
public class S3ListServiceTest extends AbstractS3Test {

    @Test
    @RunOn(S3TestServer.AWS_VIRTUALHOST)
    public void testListBucketNameInHostname() throws Exception {
        new S3ListService(session, new S3AccessControlListFeature(session)).list(Home.root(), new DisabledListProgressListener());
    }

    @Test
    public void testList() throws Exception {
        final Path bucket = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        new S3ListService(session, new S3AccessControlListFeature(session)).list(bucket, new DisabledListProgressListener());
    }

    @Test
    public void testListMultipartUploadDot() throws Exception {
        this.assumeNot(S3TestServer.MINIO, "Dot object keys not supported");
        this.assumeNot(S3TestServer.RUSTFS, "Dot object keys not supported");
        this.assumeNot(S3TestServer.SEAWEEDFS, "Dot object keys not supported");
        final Path bucket = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path placeholder = new S3DirectoryFeature(session).mkdir(
                new S3WriteFeature(session, new S3AccessControlListFeature(session)), new Path(bucket, new AsciiRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.placeholder)), new TransferStatus());
        final MultipartUpload multipart = MultipartUpload.builder().key(String.format("%s.", new S3PathContainerService(session.getHost()).getKey(placeholder)))
                .uploadId(session.getClient().createMultipartUpload(CreateMultipartUploadRequest.builder().bucket(bucket.getName()).key(String.format("%s.", new S3PathContainerService(session.getHost()).getKey(placeholder))).build()).uploadId()).build();
        assertNotNull(new S3ListService(session, acl).list(placeholder, new DisabledListProgressListener()).find(path -> path.getName().equals(".")));
        new S3DefaultMultipartService(session).delete(bucket, multipart);
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(placeholder), new DisabledPasswordCallback(), new Delete.DisabledCallback());
    }
}