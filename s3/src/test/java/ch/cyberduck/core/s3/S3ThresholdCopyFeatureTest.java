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
import java.util.EnumSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@Category(TestcontainerTest.class)
public class S3ThresholdCopyFeatureTest extends AbstractS3Test {

    @Test
    public void testCopySizeOfSourceExceedsThreshold() throws Exception {
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path test = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(1023);
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final OutputStream out = new S3WriteFeature(session, acl).write(test, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(new ByteArrayInputStream(content), out);
        out.close();
        // Size of source is not known and length in status is below threshold
        assertEquals(TransferStatus.UNKNOWN_LENGTH, test.attributes().getSize());
        final Path copy = new S3ThresholdCopyFeature(session, acl, 1000L, 500L).copy(test, new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)),
                new TransferStatus().setLength(990L), ConnectionCallback.noop, StreamListener.noop);
        // Number of parts in ETag
        assertTrue(copy.attributes().getETag(), copy.attributes().getETag().endsWith("-1"));
        assertEquals(content.length, new S3AttributesFinderFeature(session, acl).find(copy).getSize());
        new S3DefaultDeleteFeature(session, acl).delete(Arrays.asList(test, copy), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
