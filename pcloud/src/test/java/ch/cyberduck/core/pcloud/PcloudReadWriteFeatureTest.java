package ch.cyberduck.core.pcloud;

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
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.shared.DefaultFindFeature;
import ch.cyberduck.core.shared.DefaultHomeFinderService;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class PcloudReadWriteFeatureTest extends AbstractPcloudTest {

    @Test
    public void testWriteRead() throws Exception {
        final Path test = new Path(new DefaultHomeFinderService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(1432);
        final Path file = this.write(test, content);
        assertTrue(file.attributes().getFileId().startsWith("f"));
        assertEquals(content.length, file.attributes().getSize());
        await(() -> new DefaultFindFeature(session).find(test));
        final PathAttributes attributes = new PcloudAttributesFinderFeature(session, fileid).find(test);
        assertEquals(file.attributes().getFileId(), attributes.getFileId());
        assertEquals(content.length, attributes.getSize());
        await(() -> null != new PcloudListService(session, fileid).list(test.getParent(), new DisabledListProgressListener()).find(
                new ch.cyberduck.core.SimplePathPredicate(test)));
        final InputStream in = new PcloudReadFeature(session, fileid).read(test, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        final ByteArrayOutputStream buffer = new ByteArrayOutputStream(content.length);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(in, buffer);
        assertArrayEquals(content, buffer.toByteArray());
        // Overwrite
        final byte[] change = RandomUtils.nextBytes(100);
        final Path overwritten = this.write(test, change);
        assertEquals(file.attributes().getFileId(), overwritten.attributes().getFileId());
        assertEquals(change.length, new PcloudAttributesFinderFeature(session, fileid).find(test).getSize());
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
        await(() -> !new DefaultFindFeature(session).find(test));
    }

    @Test
    public void testWriteTimestamp() throws Exception {
        final Path test = new Path(new DefaultHomeFinderService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(10);
        final TransferStatus status = new TransferStatus().setLength(content.length).setModified(1500000000000L).setCreated(1400000000000L);
        final ch.cyberduck.core.http.HttpResponseOutputStream<ch.cyberduck.core.pcloud.model.PcloudMetadata> out
                = new PcloudWriteFeature(session, fileid).write(test, status, ConnectionCallback.noop);
        new StreamCopier(status, status).transfer(new java.io.ByteArrayInputStream(content), out);
        assertNotNull(out.getStatus());
        final PathAttributes attributes = new PcloudAttributesFinderFeature(session, fileid).find(test);
        assertEquals(1500000000000L, attributes.getModificationDate());
        assertEquals(1400000000000L, attributes.getCreationDate());
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testTouchZeroLength() throws Exception {
        final Path test = new PcloudTouchFeature(session).touch(new PcloudWriteFeature(session, fileid),
                new Path(new DefaultHomeFinderService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)),
                new TransferStatus());
        await(() -> new DefaultFindFeature(session).find(test));
        assertEquals(0L, new PcloudAttributesFinderFeature(session, fileid).find(test).getSize());
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testReadRange() throws Exception {
        final Path test = new Path(new DefaultHomeFinderService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(1432);
        this.write(test, content);
        final TransferStatus status = new TransferStatus().setLength(content.length - 100).setAppend(true).setOffset(100L);
        final InputStream in = new PcloudReadFeature(session, fileid).read(test, status, ConnectionCallback.noop);
        final ByteArrayOutputStream buffer = new ByteArrayOutputStream(content.length - 100);
        new StreamCopier(status, status).transfer(in, buffer);
        final byte[] reference = new byte[content.length - 100];
        System.arraycopy(content, 100, reference, 0, content.length - 100);
        assertArrayEquals(reference, buffer.toByteArray());
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testReadRangeBeyondLength() throws Exception {
        final Path test = new Path(new DefaultHomeFinderService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        this.write(test, RandomUtils.nextBytes(1432));
        final TransferStatus status = new TransferStatus().setLength(1024L * 1024L - 2048L).setAppend(true).setOffset(2048L);
        final InputStream in = new PcloudReadFeature(session, fileid).read(test, status, ConnectionCallback.noop);
        assertEquals(IOUtils.EOF, in.read(new byte[1024]));
        in.close();
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test(expected = NotfoundException.class)
    public void testReadNotFound() throws Exception {
        new PcloudReadFeature(session, fileid).read(new Path(new DefaultHomeFinderService(session).find(),
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus(), ConnectionCallback.noop);
    }

    @Test
    public void testFilesDifferingInCase() throws Exception {
        final Path container = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final String name = String.format("case-%s", new AlphanumericRandomStringService().random()).toLowerCase(Locale.ROOT);
        final Path lower = this.write(new Path(container, name, EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(10));
        final Path upper = this.write(new Path(container, name.toUpperCase(Locale.ROOT), EnumSet.of(Path.Type.file)), RandomUtils.nextBytes(20));
        assertNotEquals(lower.attributes().getFileId(), upper.attributes().getFileId());
        fileid.clear();
        await(() -> 2 == new PcloudListService(session, fileid).list(container, new DisabledListProgressListener()).size());
        final AttributedList<Path> list = new PcloudListService(session, fileid).list(container, new DisabledListProgressListener());
        assertEquals(2, list.size());
        assertEquals(10L, list.find(f -> f.getName().equals(lower.getName())).attributes().getSize());
        assertEquals(20L, list.find(f -> f.getName().equals(upper.getName())).attributes().getSize());
        assertEquals(10L, new PcloudAttributesFinderFeature(session, fileid).find(lower).getSize());
        assertEquals(20L, new PcloudAttributesFinderFeature(session, fileid).find(upper).getSize());
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(container), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testReadZeroLength() throws Exception {
        final Path test = new PcloudTouchFeature(session).touch(new PcloudWriteFeature(session, fileid),
                new Path(new DefaultHomeFinderService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)),
                new TransferStatus());
        final InputStream in = new PcloudReadFeature(session, fileid).read(test, new TransferStatus().setLength(0L), ConnectionCallback.noop);
        assertEquals(0, IOUtils.toByteArray(in).length);
        in.close();
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testWriteNotFoundParent() throws Exception {
        final Path parent = new Path(new DefaultHomeFinderService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory));
        assertThrows(NotfoundException.class, () -> new PcloudWriteFeature(session, fileid).write(
                new Path(parent, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus().setLength(1L), ConnectionCallback.noop));
    }

    @Test
    public void testWriteReadSpecialCharacters() throws Exception {
        final Path folder = new PcloudDirectoryFeature(session, fileid).mkdir(new PcloudWriteFeature(session, fileid),
                new Path(new DefaultHomeFinderService(session).find(), String.format("ä %s#%%", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path test = new Path(folder, String.format("ä b#%%?&+=%s.txt", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(1432);
        final Path file = this.write(test, content);
        assertEquals(file.attributes().getFileId(), new PcloudAttributesFinderFeature(session, fileid).find(test).getFileId());
        await(() -> new DefaultFindFeature(session).find(test));
        final InputStream in = new PcloudReadFeature(session, fileid).read(test, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        final ByteArrayOutputStream buffer = new ByteArrayOutputStream(content.length);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(in, buffer);
        assertArrayEquals(content, buffer.toByteArray());
        // Range request
        final TransferStatus status = new TransferStatus().setLength(content.length - 100).setAppend(true).setOffset(100L);
        final InputStream range = new PcloudReadFeature(session, fileid).read(test, status, ConnectionCallback.noop);
        final ByteArrayOutputStream partial = new ByteArrayOutputStream(content.length - 100);
        new StreamCopier(status, status).transfer(range, partial);
        assertArrayEquals(java.util.Arrays.copyOfRange(content, 100, content.length), partial.toByteArray());
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(folder), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
