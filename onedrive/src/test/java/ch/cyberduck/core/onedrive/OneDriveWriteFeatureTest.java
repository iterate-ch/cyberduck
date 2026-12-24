package ch.cyberduck.core.onedrive;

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
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DefaultIOExceptionMappingService;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.Protocol;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.io.StatusOutputStream;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.onedrive.features.GraphAttributesFinderFeature;
import ch.cyberduck.core.onedrive.features.GraphDeleteFeature;
import ch.cyberduck.core.onedrive.features.GraphDirectoryFeature;
import ch.cyberduck.core.onedrive.features.GraphFindFeature;
import ch.cyberduck.core.onedrive.features.GraphReadFeature;
import ch.cyberduck.core.onedrive.features.GraphTouchFeature;
import ch.cyberduck.core.onedrive.features.GraphVersioningFeature;
import ch.cyberduck.core.onedrive.features.GraphWriteFeature;
import ch.cyberduck.core.shared.DefaultFindFeature;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.nuxeo.onedrive.client.types.DriveItem;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.EnumSet;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class OneDriveWriteFeatureTest extends AbstractOneDriveTest {

    @Test
    public void testWrite() throws Exception {
        final Path container = new OneDriveHomeFinderService().find();
        final Path folder = new GraphDirectoryFeature(session, fileid).mkdir(new GraphWriteFeature(session, fileid), new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final PathAttributes folderAttributes = new GraphAttributesFinderFeature(session, fileid).find(folder);
        final String folderEtag = folderAttributes.getETag();
        final long folderTimestamp = folderAttributes.getModificationDate();
        final byte[] content = RandomUtils.nextBytes(5 * 1024 * 1024);
        final TransferStatus status = new TransferStatus()
                .setExists(true)
                .setLength(content.length);
        final Path file = new Path(folder, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final String id = new GraphTouchFeature(session, fileid).touch(new GraphWriteFeature(session, fileid), file, new TransferStatus()).attributes().getFileId();
        final GraphWriteFeature feature = new GraphWriteFeature(session, fileid);
        final StatusOutputStream<DriveItem.Metadata> out = feature.write(file, status, ConnectionCallback.noop);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        assertNotNull(out.getStatus());
        assertTrue(status.isComplete());
        assertNotSame(PathAttributes.EMPTY, status.getResponse());
        assertEquals(Protocol.DirectoryTimestamp.explicit, session.getHost().getProtocol().getDirectoryTimestamp());
        assertEquals(folderEtag, new GraphAttributesFinderFeature(session, fileid).find(folder).getETag());
        assertEquals(folderTimestamp, new GraphAttributesFinderFeature(session, fileid).find(folder).getModificationDate());
        assertTrue(new GraphFindFeature(session, fileid).find(file));
        final byte[] compare = new byte[content.length];
        final InputStream stream = new GraphReadFeature(session, fileid).read(file, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        IOUtils.readFully(stream, compare);
        stream.close();
        assertArrayEquals(content, compare);
        final Path copy = new Path(file);
        copy.attributes().setCustom(Collections.emptyMap());
        assertEquals(id, fileid.getFileId(copy));
        // Overwrite
        final StatusOutputStream<DriveItem.Metadata> overwrite = feature.write(file, status.setExists(true), ConnectionCallback.noop);
        assertNotNull(overwrite);
        assertEquals(content.length, IOUtils.copyLarge(new ByteArrayInputStream(content), overwrite));
        overwrite.close();
        assertEquals(new GraphAttributesFinderFeature(session, fileid).toAttributes(overwrite.getStatus()), new GraphAttributesFinderFeature(session, fileid).find(file));
        new GraphDeleteFeature(session, fileid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testWriteUmlaut() throws Exception {
        final GraphWriteFeature feature = new GraphWriteFeature(session, fileid);
        final Path container = new OneDriveHomeFinderService().find();
        final byte[] content = RandomUtils.nextBytes(2048);
        final TransferStatus status = new TransferStatus();
        status.setLength(content.length);
        final Path file = new Path(container, String.format("%sä", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file));
        final StatusOutputStream<DriveItem.Metadata> out = feature.write(file, status, ConnectionCallback.noop);
        final ByteArrayInputStream in = new ByteArrayInputStream(content);
        assertEquals(content.length, IOUtils.copyLarge(in, out));
        in.close();
        out.close();
        assertNotNull(out.getStatus());
        assertTrue(new GraphFindFeature(session, fileid).find(file));
        final byte[] compare = new byte[content.length];
        final InputStream stream = new GraphReadFeature(session, fileid).read(file, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        IOUtils.readFully(stream, compare);
        stream.close();
        assertArrayEquals(content, compare);
        new GraphDeleteFeature(session, fileid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testWriteUmlautZeroLength() throws Exception {
        final GraphWriteFeature feature = new GraphWriteFeature(session, fileid);
        final Path container = new OneDriveHomeFinderService().find();
        final byte[] content = RandomUtils.nextBytes(0);
        final TransferStatus status = new TransferStatus();
        status.setLength(content.length);
        final Path file = new Path(container, String.format("%sä", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file));
        final StatusOutputStream<DriveItem.Metadata> out = feature.write(file, status, ConnectionCallback.noop);
        final ByteArrayInputStream in = new ByteArrayInputStream(content);
        assertEquals(content.length, IOUtils.copyLarge(in, out));
        in.close();
        out.close();
        assertNull(out.getStatus());
        assertTrue(new DefaultFindFeature(session).find(file));
        final byte[] compare = new byte[content.length];
        final InputStream stream = new GraphReadFeature(session, fileid).read(file, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        IOUtils.readFully(stream, compare);
        stream.close();
        assertArrayEquals(content, compare);
        new GraphDeleteFeature(session, fileid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testWriteSingleByte() throws Exception {
        final GraphWriteFeature feature = new GraphWriteFeature(session, fileid);
        final Path container = new OneDriveHomeFinderService().find();
        final byte[] content = RandomUtils.nextBytes(1);
        final TransferStatus status = new TransferStatus();
        status.setLength(content.length);
        final Path file = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final StatusOutputStream<DriveItem.Metadata> out = feature.write(file, status, ConnectionCallback.noop);
        final ByteArrayInputStream in = new ByteArrayInputStream(content);
        assertEquals(content.length, IOUtils.copyLarge(in, out));
        in.close();
        out.close();
        assertNotNull(out.getStatus());
        assertTrue(new GraphFindFeature(session, fileid).find(file));
        final byte[] compare = new byte[content.length];
        final InputStream stream = new GraphReadFeature(session, fileid).read(file, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        IOUtils.readFully(stream, compare);
        stream.close();
        assertArrayEquals(content, compare);
        new GraphDeleteFeature(session, fileid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testWriteZeroLength() throws Exception {
        final GraphWriteFeature feature = new GraphWriteFeature(session, fileid);
        final Path container = new OneDriveHomeFinderService().find();
        final byte[] content = RandomUtils.nextBytes(0);
        final TransferStatus status = new TransferStatus();
        status.setLength(content.length);
        final Path file = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final StatusOutputStream<DriveItem.Metadata> out = feature.write(file, status, ConnectionCallback.noop);
        final ByteArrayInputStream in = new ByteArrayInputStream(content);
        assertEquals(content.length, IOUtils.copyLarge(in, out));
        in.close();
        out.close();
        assertNull(out.getStatus());
        assertTrue(new DefaultFindFeature(session).find(file));
        final byte[] compare = new byte[content.length];
        final InputStream stream = new GraphReadFeature(session, fileid).read(file, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        IOUtils.readFully(stream, compare);
        stream.close();
        assertArrayEquals(content, compare);
        new GraphDeleteFeature(session, fileid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testWriteTimestamp() throws Exception {
        final GraphWriteFeature feature = new GraphWriteFeature(session, fileid);
        assertTrue(feature.timestamp(new Path("/f", EnumSet.of(Path.Type.file))));
        final Path container = new OneDriveHomeFinderService().find();
        final byte[] content = RandomUtils.nextBytes(2048);
        final TransferStatus status = new TransferStatus()
                .setLength(content.length)
                .setCreated(1695159781000L)
                .setModified(1695161463000L);
        final Path file = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final StatusOutputStream<DriveItem.Metadata> out = feature.write(file, status, ConnectionCallback.noop);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        assertNotNull(out.getStatus());
        final PathAttributes response = new GraphAttributesFinderFeature(session, fileid).toAttributes(out.getStatus());
        assertEquals(1695159781000L, response.getCreationDate());
        assertEquals(1695161463000L, response.getModificationDate());
        final PathAttributes attributes = new GraphAttributesFinderFeature(session, fileid).find(file);
        assertEquals(1695159781000L, attributes.getCreationDate());
        assertEquals(1695161463000L, attributes.getModificationDate());
        new GraphDeleteFeature(session, fileid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test(expected = InteroperabilityException.class)
    public void testWriteUnknownLength() throws Exception {
        final GraphWriteFeature feature = new GraphWriteFeature(session, fileid);
        final Path container = new OneDriveHomeFinderService().find();
        final byte[] content = RandomUtils.nextBytes(5 * 1024 * 1024);
        final TransferStatus status = new TransferStatus();
        status.setLength(-1L);
        final Path file = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final StatusOutputStream<DriveItem.Metadata> out = feature.write(file, status, ConnectionCallback.noop);
        final ByteArrayInputStream in = new ByteArrayInputStream(content);
        final byte[] buffer = new byte[1 * 1024];
        try {
            assertEquals(content.length, IOUtils.copyLarge(in, out, buffer));
            out.close();
        }
        catch(IOException e) {
            final BackgroundException failure = new DefaultIOExceptionMappingService().map(e);
            assertTrue(failure.getDetail().contains("Invalid Content-Range header value.")
                    || failure.getDetail().contains("Bad Request. The Content-Range header is missing or malformed."));
            throw failure;
        }
    }

    @Test
    public void testOverwriteDocumentTimestamp() throws Exception {
        final GraphWriteFeature feature = new GraphWriteFeature(session, fileid);
        final Path container = new OneDriveHomeFinderService().find();
        final Path file = new Path(container, String.format("%s.docx", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file));
        // Valid document required as only these are rewritten by the server in a SharePoint library
        final byte[] content = IOUtils.toByteArray(this.getClass().getResourceAsStream("/document.docx"));
        final StatusOutputStream<DriveItem.Metadata> out = feature.write(file, new TransferStatus()
                .setLength(content.length)
                .setModified(1695161463000L), ConnectionCallback.noop);
        out.write(content);
        out.close();
        assertEquals(1695161463000L, new GraphAttributesFinderFeature(session, fileid).find(file).getModificationDate());
        final TransferStatus status = new TransferStatus()
                .setExists(true)
                .setLength(content.length)
                .setModified(1695165063000L);
        final StatusOutputStream<DriveItem.Metadata> overwrite = feature.write(file, status, ConnectionCallback.noop);
        overwrite.write(content);
        overwrite.close();
        assertTrue(status.isComplete());
        assertEquals(1695165063000L, status.getResponse().getModificationDate());
        final PathAttributes attributes = new GraphAttributesFinderFeature(session, fileid).find(file);
        assertEquals(status.getResponse(), attributes);
        assertEquals(status.getResponse().getETag(), attributes.getETag());
        assertEquals(1695165063000L, attributes.getModificationDate());
        // No additional version from setting timestamp
        assertEquals(1, new GraphVersioningFeature(session, fileid).list(file, new DisabledListProgressListener()).size());
        new GraphDeleteFeature(session, fileid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testWriteTimestampEmptyFile() throws Exception {
        final GraphWriteFeature feature = new GraphWriteFeature(session, fileid);
        final Path container = new OneDriveHomeFinderService().find();
        final TransferStatus status = new TransferStatus()
                .setLength(0L)
                .setCreated(1695159781000L)
                .setModified(1695161463000L);
        final Path file = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        feature.write(file, status, ConnectionCallback.noop).close();
        final PathAttributes attributes = new GraphAttributesFinderFeature(session, fileid).find(file);
        assertEquals(0L, attributes.getSize());
        assertEquals(1695159781000L, attributes.getCreationDate());
        assertEquals(1695161463000L, attributes.getModificationDate());
        new GraphDeleteFeature(session, fileid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testFeatures() {
        final GraphWriteFeature feature = new GraphWriteFeature(session, fileid);
        assertTrue(feature.timestamp(new Path("/f", EnumSet.of(Path.Type.file))));
        assertFalse(feature.timestamp(new Path("/d", EnumSet.of(Path.Type.directory))));
    }
}
