package ch.cyberduck.core.b2;

/*
 * Copyright (c) 2002-2019 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 */

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.transfer.TransferStatus;

import org.junit.Test;

import java.util.Collections;
import java.util.EnumSet;

import synapticloop.b2.B2ApiClient;
import synapticloop.b2.response.B2FileInfoResponse;
import synapticloop.b2.response.B2ListFilesResponse;

import static org.junit.Assert.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class B2VirtualDirectoryMoveTest {

    @Test
    public void testMoveCommonPrefixWithoutPlaceholder() throws Exception {
        final Path bucket = new Path("/bucket", EnumSet.of(Path.Type.directory, Path.Type.volume),
                new DefaultPathAttributes().setVersionId("bucket-id"));
        final Path source = new Path(bucket, "src", EnumSet.of(Path.Type.directory, Path.Type.placeholder));
        final Path target = new Path(bucket, "dst", EnumSet.of(Path.Type.directory));
        final Path placeholder = new Path(target).withType(EnumSet.of(Path.Type.directory, Path.Type.placeholder));
        final B2Session session = mock(B2Session.class);
        when(session.getHost()).thenReturn(new Host(new B2Protocol()));
        final B2ApiClient client = mock(B2ApiClient.class);
        when(session.getClient()).thenReturn(client);
        // The bucket contains src/f1 but no src/.bzEmpty. The delimiter listing returns only the src/ prefix.
        final B2FileInfoResponse prefix = mock(B2FileInfoResponse.class);
        when(prefix.getFileName()).thenReturn("src/");
        final B2ListFilesResponse listing = mock(B2ListFilesResponse.class);
        when(listing.getFiles()).thenReturn(Collections.singletonList(prefix));
        when(client.listFileNames("bucket-id", "src/.bzEmpty", 1, null, null)).thenReturn(listing);
        final B2DirectoryFeature directory = mock(B2DirectoryFeature.class);
        final B2WriteFeature writer = mock(B2WriteFeature.class);
        when(session._getFeature(Directory.class)).thenReturn(directory);
        when(session._getFeature(Write.class)).thenReturn(writer);
        when(directory.mkdir(eq(writer), eq(target), any(TransferStatus.class))).thenReturn(placeholder);

        assertSame(placeholder, new B2MoveFeature(session, new B2VersionIdProvider(session)).move(source, target, new TransferStatus(),
                new Delete.DisabledCallback(), ConnectionCallback.noop));
        verify(client).listFileNames("bucket-id", "src/.bzEmpty", 1, null, null);
        verifyNoMoreInteractions(client);
    }
}
