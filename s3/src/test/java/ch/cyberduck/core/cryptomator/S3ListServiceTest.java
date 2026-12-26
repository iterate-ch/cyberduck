package ch.cyberduck.core.cryptomator;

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
import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.DisabledPasswordCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.cryptomator.features.CryptoListService;
import ch.cyberduck.core.s3.AbstractS3Test;
import ch.cyberduck.core.s3.S3AccessControlListFeature;
import ch.cyberduck.core.s3.S3DefaultMultipartService;
import ch.cyberduck.core.s3.S3ListService;
import ch.cyberduck.core.s3.S3PathContainerService;
import ch.cyberduck.core.s3.S3TestServer;
import ch.cyberduck.core.vault.DefaultVaultRegistry;
import ch.cyberduck.core.vault.VaultCredentials;
import ch.cyberduck.core.vault.VaultVersion;
import ch.cyberduck.core.worker.DeleteWorker;
import ch.cyberduck.test.TestcontainerTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.util.Collections;
import java.util.EnumSet;

import software.amazon.awssdk.services.s3.model.CreateMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.MultipartUpload;

import static org.junit.Assert.*;

@Category(TestcontainerTest.class)
@RunWith(value = Parameterized.class)
public class S3ListServiceTest extends AbstractS3Test {

    @Parameterized.Parameters(name = "server = {0}, vaultVersion = {1}")
    public static Object[][] configurations() {
        return parameterMatrix();
    }

    @Test
    public void testListIncompleteMultipartUploadCryptomator() throws Exception {
        this.assumeNot(S3TestServer.MINIO, "Listing incomplete multipart uploads by prefix not supported");
        final Path home = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path vault = new Path(home, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        final Path test = new Path(vault, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final DefaultVaultProvider provider = new DefaultVaultProvider(session);
        provider.create(session, null, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        final AbstractVault cryptomator = provider.load(session, vault, new VaultVersion(vaultVersion), new VaultCredentials("test"));
        session.withRegistry(new DefaultVaultRegistry(new DisabledPasswordCallback(), cryptomator));
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Path encrypted = cryptomator.encrypt(session, test);
        final MultipartUpload multipart = MultipartUpload.builder().key(new S3PathContainerService(session.getHost()).getKey(encrypted))
                .uploadId(session.getClient().createMultipartUpload(CreateMultipartUploadRequest.builder().bucket(home.getName())
                        .key(new S3PathContainerService(session.getHost()).getKey(encrypted)).build()).uploadId()).build();
        final AttributedList<Path> list = new CryptoListService(session, new S3ListService(session, acl), cryptomator).list(vault, new DisabledListProgressListener());
        assertEquals(1, list.size());
        final Path upload = list.get(0);
        assertEquals(test.getName(), upload.getName());
        assertTrue(upload.getType().contains(Path.Type.upload));
        new S3DefaultMultipartService(session).delete(home, multipart);
        session.getRegistry().clear();
        new DeleteWorker(LoginCallback.noop, Collections.singletonList(vault), ProgressListener.noop).run(session);
    }
}
