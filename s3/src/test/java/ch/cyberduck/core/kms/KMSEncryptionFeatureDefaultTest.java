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

import ch.cyberduck.core.Host;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.features.Encryption;
import ch.cyberduck.core.s3.S3AccessControlListFeature;
import ch.cyberduck.core.s3.S3BucketEncryptionService;
import ch.cyberduck.core.s3.S3EncryptionFeature;
import ch.cyberduck.core.s3.S3LocationFeature;
import ch.cyberduck.core.s3.S3Protocol;
import ch.cyberduck.core.s3.S3Session;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;

import org.junit.Test;

import java.util.EnumSet;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

/**
 * Precedence of default encryption with bucket default encryption configuration stubbed
 */
public class KMSEncryptionFeatureDefaultTest {

    private static final String KEY = "arn:aws:kms:eu-central-1:930717317329:key/015fa0af-f95e-483e-8fb6-abffb46fb783";

    private static final Encryption.Algorithm SSE_KMS = new Encryption.Algorithm("aws:kms", KEY);
    private static final Encryption.Algorithm SSE_KMS_MANAGED = new Encryption.Algorithm("aws:kms", null);
    private static final Encryption.Algorithm DSSE_KMS = new Encryption.Algorithm("aws:kms:dsse", KEY);
    private static final Encryption.Algorithm SSE_S3 = new Encryption.Algorithm("AES256", null);

    private final Path bucket = new Path("bucket", EnumSet.of(Path.Type.directory, Path.Type.volume));
    private final Path file = new Path(bucket, "f", EnumSet.of(Path.Type.file));

    /**
     * @param preference Value for s3.encryption.algorithm or null
     * @param configured Bucket default encryption or null if not configured or lookup failed
     */
    private static KMSEncryptionFeature kms(final String preference, final Encryption.Algorithm configured) {
        final S3Session session = session(preference);
        return new KMSEncryptionFeature(session, new S3LocationFeature(session), new S3AccessControlListFeature(session),
                new DisabledX509TrustManager(), new DefaultX509KeyManager(), stub(session, configured));
    }

    private static S3EncryptionFeature s3(final String preference, final Encryption.Algorithm configured) {
        final S3Session session = session(preference);
        return new S3EncryptionFeature(session, new S3AccessControlListFeature(session), stub(session, configured));
    }

    private static S3Session session(final String preference) {
        final Host host = new Host(new S3Protocol(), new S3Protocol().getDefaultHostname());
        host.setProperty("s3.encryption.algorithm", null == preference ? "" : preference);
        return new S3Session(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
    }

    private static S3BucketEncryptionService stub(final S3Session session, final Encryption.Algorithm configured) {
        return new S3BucketEncryptionService(session) {
            @Override
            protected Optional<Encryption.Algorithm> lookup(final Path bucket) {
                return Optional.ofNullable(configured);
            }
        };
    }

    @Test
    public void testBucketKmsPreferenceNone() throws Exception {
        assertEquals(SSE_KMS, kms(null, SSE_KMS).getDefault(file));
        assertEquals(SSE_KMS, s3(null, SSE_KMS).getDefault(file));
    }

    @Test
    public void testBucketKmsPreferenceKms() throws Exception {
        // Must not fall back to AWS managed key without key ID
        assertEquals(SSE_KMS, kms(KMSEncryptionFeature.SSE_KMS_DEFAULT.algorithm, SSE_KMS).getDefault(file));
    }

    @Test
    public void testBucketKmsPreferenceAes256() throws Exception {
        assertEquals(SSE_KMS, kms(S3EncryptionFeature.SSE_AES256.algorithm, SSE_KMS).getDefault(file));
        assertEquals(SSE_KMS, s3(S3EncryptionFeature.SSE_AES256.algorithm, SSE_KMS).getDefault(file));
    }

    @Test
    public void testBucketKmsManagedKey() throws Exception {
        assertEquals(SSE_KMS_MANAGED, kms(null, SSE_KMS_MANAGED).getDefault(file));
        assertEquals(SSE_KMS_MANAGED, kms(KMSEncryptionFeature.SSE_KMS_DEFAULT.algorithm, SSE_KMS_MANAGED).getDefault(file));
    }

    @Test
    public void testBucketDsseKms() throws Exception {
        assertEquals(DSSE_KMS, kms(null, DSSE_KMS).getDefault(file));
        assertEquals(DSSE_KMS, kms(KMSEncryptionFeature.SSE_KMS_DEFAULT.algorithm, DSSE_KMS).getDefault(file));
    }

    @Test
    public void testBucketSseS3UsesPreference() throws Exception {
        assertSame(Encryption.Algorithm.NONE, kms(null, SSE_S3).getDefault(file));
        assertSame(KMSEncryptionFeature.SSE_KMS_DEFAULT, kms(KMSEncryptionFeature.SSE_KMS_DEFAULT.algorithm, SSE_S3).getDefault(file));
        assertSame(S3EncryptionFeature.SSE_AES256, kms(S3EncryptionFeature.SSE_AES256.algorithm, SSE_S3).getDefault(file));
    }

    @Test
    public void testNoConfigurationUsesPreference() throws Exception {
        // Configuration missing or lookup denied
        assertSame(Encryption.Algorithm.NONE, kms(null, null).getDefault(file));
        assertSame(KMSEncryptionFeature.SSE_KMS_DEFAULT, kms(KMSEncryptionFeature.SSE_KMS_DEFAULT.algorithm, null).getDefault(file));
        assertSame(S3EncryptionFeature.SSE_AES256, kms(S3EncryptionFeature.SSE_AES256.algorithm, null).getDefault(file));
        assertSame(Encryption.Algorithm.NONE, s3(KMSEncryptionFeature.SSE_KMS_DEFAULT.algorithm, null).getDefault(file));
    }

    @Test
    public void testBucketKeyPreferenceTakesPrecedence() throws Exception {
        final Encryption.Algorithm explicit = new Encryption.Algorithm("aws:kms", "arn:aws:kms:eu-central-1:930717317329:key/explicit");
        final S3Session session = session(KMSEncryptionFeature.SSE_KMS_DEFAULT.algorithm);
        session.getHost().setProperty("s3.encryption.key.bucket", explicit.toString());
        final KMSEncryptionFeature feature = new KMSEncryptionFeature(session, new S3LocationFeature(session), new S3AccessControlListFeature(session),
                new DisabledX509TrustManager(), new DefaultX509KeyManager(), stub(session, SSE_KMS));
        assertEquals(explicit, feature.getDefault(file));
        assertEquals(explicit, feature.getEncryption(bucket));
    }

    @Test
    public void testEncryptionForBucket() throws Exception {
        assertEquals(SSE_KMS, kms(null, SSE_KMS).getEncryption(bucket));
        assertSame(Encryption.Algorithm.NONE, kms(null, SSE_S3).getEncryption(bucket));
    }
}
