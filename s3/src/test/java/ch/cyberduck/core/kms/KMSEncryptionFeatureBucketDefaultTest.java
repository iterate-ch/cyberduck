package ch.cyberduck.core.kms;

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
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Encryption;
import ch.cyberduck.core.s3.AbstractS3Test;
import ch.cyberduck.core.s3.RunOn;
import ch.cyberduck.core.s3.S3AccessControlListFeature;
import ch.cyberduck.core.s3.S3AttributesFinderFeature;
import ch.cyberduck.core.s3.S3BucketEncryptionService;
import ch.cyberduck.core.s3.S3DefaultDeleteFeature;
import ch.cyberduck.core.s3.S3LocationFeature;
import ch.cyberduck.core.s3.S3TestServer;
import ch.cyberduck.core.s3.S3TouchFeature;
import ch.cyberduck.core.s3.S3WriteFeature;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.TestcontainerTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Optional;

import static org.junit.Assert.*;

/**
 * Default encryption from buckets with SSE-KMS default encryption configuration created in localstack/init.sh
 */
@Category(TestcontainerTest.class)
@RunOn(S3TestServer.LOCALSTACK)
public class KMSEncryptionFeatureBucketDefaultTest extends AbstractS3Test {

    private KMSEncryptionFeature feature() {
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        return new KMSEncryptionFeature(session, new S3LocationFeature(session), acl, new DisabledX509TrustManager(), new DefaultX509KeyManager());
    }

    /**
     * Upload with default encryption and return encryption of uploaded object
     */
    private Encryption.Algorithm upload(final Path container, final Encryption.Algorithm encryption) throws Exception {
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path test = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        new S3TouchFeature(session).touch(new S3WriteFeature(session, acl), test, new TransferStatus().setEncryption(encryption));
        try {
            return new S3AttributesFinderFeature(session, acl).find(test).getEncryption();
        }
        finally {
            new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
        }
    }

    @Test
    public void testCustomerManagedKey() throws Exception {
        final Path container = new Path("test-eu-central-1-sse-kms-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Optional<Encryption.Algorithm> configuration = new S3BucketEncryptionService(session).getDefault(container);
        assertTrue(configuration.isPresent());
        assertEquals("aws:kms", configuration.get().algorithm);
        assertNotNull(configuration.get().key);
        final Encryption.Algorithm encryption = this.feature().getDefault(new Path(container, "f", EnumSet.of(Path.Type.file)));
        assertEquals(configuration.get(), encryption);
        assertEquals(configuration.get(), this.feature().getEncryption(container));
        final Encryption.Algorithm stored = this.upload(container, encryption);
        assertEquals("aws:kms", stored.algorithm);
        // Encrypted with customer managed key and not AWS managed key
        assertEquals(configuration.get().key, stored.key);
    }

    @Test
    public void testAwsManagedKey() throws Exception {
        final Path container = new Path("test-eu-central-1-sse-kms-managed-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Encryption.Algorithm encryption = this.feature().getDefault(new Path(container, "f", EnumSet.of(Path.Type.file)));
        assertEquals("aws:kms", encryption.algorithm);
        assertNull(encryption.key);
        assertEquals("aws:kms", this.upload(container, encryption).algorithm);
    }

    @Test
    public void testNoKmsDefault() throws Exception {
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        // No configuration or SSE-S3 does not override preference
        assertSame(Encryption.Algorithm.NONE, this.feature().getDefault(new Path(container, "f", EnumSet.of(Path.Type.file))));
    }
}
