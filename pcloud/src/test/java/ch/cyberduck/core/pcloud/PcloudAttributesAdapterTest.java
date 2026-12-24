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

import ch.cyberduck.core.Host;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.pcloud.model.PcloudMetadata;
import ch.cyberduck.core.pcloud.model.PcloudMetadataResponse;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

public class PcloudAttributesAdapterTest {

    private final PcloudSession session = new PcloudSession(new Host(new PcloudProtocol(), "api.pcloud.com"),
            new DisabledX509TrustManager(), new DefaultX509KeyManager());

    @Test
    public void testFile() throws Exception {
        final PcloudMetadataResponse response = PcloudApiClient.read(new ByteArrayInputStream((
                "{\"result\": 0, \"metadata\": {\"name\": \"test.txt\", \"created\": 1700000000, \"thumb\": false, " +
                        "\"modified\": 1700000100, \"isfolder\": false, \"fileid\": 1729212, \"hash\": 10681802461733128004, " +
                        "\"comments\": 0, \"category\": 0, \"id\": \"f1729212\", \"isshared\": false, \"ismine\": true, " +
                        "\"size\": 123, \"parentfolderid\": 0, \"contenttype\": \"text\\/plain\", \"icon\": \"document\"}}")
                .getBytes(StandardCharsets.UTF_8)), PcloudMetadataResponse.class);
        final PathAttributes attributes = new PcloudAttributesFinderFeature(session, new PcloudFileidProvider(session)).toAttributes(response.metadata);
        assertEquals("f1729212", attributes.getFileId());
        assertEquals("1729212", PcloudFileidProvider.toNumeric(attributes.getFileId()));
        assertEquals(123L, attributes.getSize());
        assertEquals(1700000100000L, attributes.getModificationDate());
        assertEquals(1700000000000L, attributes.getCreationDate());
        assertEquals("10681802461733128004", attributes.getETag());
        assertFalse(new PcloudThumbnailFeature(session, new PcloudFileidProvider(session)).isSupported(
                new ch.cyberduck.core.Path("/test.txt", java.util.EnumSet.of(ch.cyberduck.core.Path.Type.file), attributes)));
    }

    @Test
    public void testFolder() throws Exception {
        final PcloudMetadataResponse response = PcloudApiClient.read(new ByteArrayInputStream((
                "{\"result\": 0, \"metadata\": {\"path\": \"\\/\", \"name\": \"\\/\", \"created\": 1700000000, \"ismine\": true, " +
                        "\"thumb\": false, \"modified\": 1700000100, \"id\": \"d0\", \"isshared\": false, \"icon\": \"folder\", " +
                        "\"isfolder\": true, \"folderid\": 0, \"contents\": [" +
                        "{\"name\": \"Photos\", \"isfolder\": true, \"folderid\": 42, \"parentfolderid\": 0, \"modified\": 1700000200}," +
                        "{\"name\": \"a.jpg\", \"isfolder\": false, \"fileid\": 7, \"parentfolderid\": 0, \"size\": 1, \"thumb\": true}]}}")
                .getBytes(StandardCharsets.UTF_8)), PcloudMetadataResponse.class);
        final PcloudAttributesFinderFeature feature = new PcloudAttributesFinderFeature(session, new PcloudFileidProvider(session));
        assertEquals(PcloudFileidProvider.ROOT, feature.toAttributes(response.metadata).getFileId());
        assertEquals(2, response.metadata.contents.size());
        final PcloudMetadata folder = response.metadata.contents.get(0);
        assertEquals("d42", feature.toAttributes(folder).getFileId());
        final PathAttributes file = feature.toAttributes(response.metadata.contents.get(1));
        assertEquals("f7", file.getFileId());
        assertTrue(new PcloudThumbnailFeature(session, new PcloudFileidProvider(session)).isSupported(
                new ch.cyberduck.core.Path("/a.jpg", java.util.EnumSet.of(ch.cyberduck.core.Path.Type.file), file)));
    }

    @Test
    public void testError() {
        final PcloudApiException failure = assertThrows(PcloudApiException.class, () -> PcloudApiClient.read(new ByteArrayInputStream(
                "{\"result\": 2009, \"error\": \"File not found.\"}".getBytes(StandardCharsets.UTF_8)), PcloudMetadataResponse.class));
        assertEquals(2009, failure.getCode());
        assertEquals("File not found.", failure.getError());
    }
}
