package ch.cyberduck.core.nextcloud;

/*
 * Copyright (c) 2002-2022 iterate GmbH. All rights reserved.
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
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.dav.DAVDeleteFeature;
import ch.cyberduck.core.dav.DAVDirectoryFeature;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.shared.DefaultHomeFinderService;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.EnumSet;

import static org.junit.Assert.*;

public class NextcloudVersioningFeatureTest extends AbstractNextcloudTest {

    @Test
    public void testRevert() throws Exception {
        this.assumeOnly(NextcloudTestServer.NEXTCLOUD, "Versions of ownCloud are listed with OwncloudVersioningFeature");
        final Path directory = new DAVDirectoryFeature(session).mkdir(new NextcloudWriteFeature(session), new Path(new DefaultHomeFinderService(session).find(),
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final Path test = new Path(directory, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final TransferStatus status = new TransferStatus();
        final NextcloudWriteFeature writer = new NextcloudWriteFeature(session);
        final byte[] initialContent = RandomUtils.nextBytes(32769);
        {
            new StreamCopier(status, status).transfer(new ByteArrayInputStream(initialContent), writer.write(test, status.setLength(initialContent.length), ConnectionCallback.noop));
        }
        final NextcloudVersioningFeature feature = new NextcloudVersioningFeature(session);
        // Current version is not listed
        assertEquals(0, feature.list(test.withAttributes(new NextcloudAttributesFinderFeature(session).find(test)), new DisabledListProgressListener()).size());
        final PathAttributes initialAttributes = new NextcloudAttributesFinderFeature(session).find(test);
        final byte[] contentUpdate = RandomUtils.nextBytes(16258);
        // Versions are named by modification date with a resolution of seconds. Writes within the same second would overwrite a version
        Thread.sleep(1100L);
        {
            new StreamCopier(status, status).transfer(new ByteArrayInputStream(contentUpdate), writer.write(test, status.setLength(contentUpdate.length).setExists(true), ConnectionCallback.noop));
            final AttributedList<Path> versions = feature.list(test.withAttributes(new NextcloudAttributesFinderFeature(session).find(test)), new DisabledListProgressListener());
            assertEquals(1, versions.size());
        }
        Thread.sleep(1100L);
        {
            final byte[] contentLatest = RandomUtils.nextBytes(13247);
            new StreamCopier(status, status).transfer(new ByteArrayInputStream(contentLatest), writer.write(test, status.setLength(contentLatest.length).setExists(true), ConnectionCallback.noop));
        }
        final PathAttributes latestAttributes = new NextcloudAttributesFinderFeature(session).find(test);
        final AttributedList<Path> versions = feature.list(test.withAttributes(latestAttributes), new DisabledListProgressListener());
        assertEquals(2, versions.size());
        // Current version is not listed
        assertTrue(versions.toList().stream().noneMatch(v -> v.attributes().getSize() == latestAttributes.getSize()));
        assertTrue(versions.toList().stream().noneMatch(v -> v.attributes().getVersionId().equals(String.valueOf(latestAttributes.getModificationDate() / 1000))));
        // Nextcloud records the initial content as a version when creating the file. Modification dates of versions have
        // a resolution of seconds, so the order is not guaranteed. Lookup by size
        final Path initialVersion = versions.toList().stream().filter(v -> v.attributes().getSize() == initialContent.length).findFirst().orElseThrow(AssertionError::new);
        {
            assertEquals(initialAttributes.getSize(), initialVersion.attributes().getSize());
            assertEquals(initialAttributes.getModificationDate(), initialVersion.attributes().getModificationDate());
            assertNotNull(initialVersion.attributes().getVersionId());
            assertNotEquals(initialAttributes, new NextcloudAttributesFinderFeature(session).find(test));
            assertEquals(initialVersion.attributes(), new NextcloudAttributesFinderFeature(session).find(initialVersion));
            {
                final InputStream reader = new NextcloudReadFeature(session).read(initialVersion, new TransferStatus(), LoginCallback.noop);
                assertArrayEquals(initialContent, IOUtils.readFully(reader, initialContent.length));
                reader.close();
            }
            final Path updatedVersion = versions.toList().stream().filter(v -> v.attributes().getSize() == contentUpdate.length).findFirst().orElseThrow(AssertionError::new);
            assertEquals(contentUpdate.length, new NextcloudAttributesFinderFeature(session).find(updatedVersion).getSize());
            {
                final InputStream reader = new NextcloudReadFeature(session).read(updatedVersion, new TransferStatus(), LoginCallback.noop);
                assertArrayEquals(contentUpdate, IOUtils.readFully(reader, contentUpdate.length));
                reader.close();
            }
        }
        feature.revert(initialVersion);
        assertEquals(initialVersion.attributes().getModificationDate(), new NextcloudAttributesFinderFeature(session).find(test).getModificationDate());
        new DAVDeleteFeature(session).delete(Arrays.asList(test, directory), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListCustomTimestamp() throws Exception {
        this.assumeOnly(NextcloudTestServer.NEXTCLOUD, "Versions of ownCloud are listed with OwncloudVersioningFeature");
        final Path directory = new DAVDirectoryFeature(session).mkdir(new NextcloudWriteFeature(session), new Path(new DefaultHomeFinderService(session).find(),
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory, Path.Type.volume)), new TransferStatus());
        final Path test = new Path(directory, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final TransferStatus status = new TransferStatus();
        final NextcloudWriteFeature writer = new NextcloudWriteFeature(session);
        final byte[] initialContent = RandomUtils.nextBytes(1024);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(initialContent), writer.write(test, status.setLength(initialContent.length), ConnectionCallback.noop));
        // Versions are named by modification date with a resolution of seconds
        Thread.sleep(1100L);
        final byte[] contentLatest = RandomUtils.nextBytes(2048);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(contentLatest), writer.write(test, status.setLength(contentLatest.length).setExists(true), ConnectionCallback.noop));
        // Custom timestamp is saved in property and does not change server-side modification date used to name versions
        final long timestamp = 1704067200000L;
        new NextcloudTimestampFeature(session).setTimestamp(test, new TransferStatus().setModified(timestamp));
        final PathAttributes latestAttributes = new NextcloudAttributesFinderFeature(session).find(test);
        assertEquals(timestamp, latestAttributes.getModificationDate());
        final NextcloudVersioningFeature feature = new NextcloudVersioningFeature(session);
        final AttributedList<Path> versions = feature.list(test.withAttributes(latestAttributes), new DisabledListProgressListener());
        // Current version is not listed
        assertEquals(1, versions.size());
        final Path initialVersion = versions.get(0);
        assertEquals(initialContent.length, initialVersion.attributes().getSize());
        {
            final InputStream reader = new NextcloudReadFeature(session).read(initialVersion, new TransferStatus(), LoginCallback.noop);
            assertArrayEquals(initialContent, IOUtils.readFully(reader, initialContent.length));
            reader.close();
        }
        new DAVDeleteFeature(session).delete(Arrays.asList(test, directory), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
