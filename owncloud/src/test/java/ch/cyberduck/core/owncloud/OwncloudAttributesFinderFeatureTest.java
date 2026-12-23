package ch.cyberduck.core.owncloud;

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

import ch.cyberduck.core.Acl;
import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.dav.DAVDeleteFeature;
import ch.cyberduck.core.dav.DAVDirectoryFeature;
import ch.cyberduck.core.dav.DAVTouchFeature;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.nextcloud.NextcloudListService;
import ch.cyberduck.core.nextcloud.NextcloudPermissions;
import ch.cyberduck.core.nextcloud.NextcloudWriteFeature;
import ch.cyberduck.core.transfer.TransferStatus;

import org.junit.Test;

import java.util.Collections;
import java.util.EnumSet;

import static org.junit.Assert.*;

public class OwncloudAttributesFinderFeatureTest extends AbstractOwncloudTest {

    @Test
    public void testFindPermissions() throws Exception {
        final NextcloudWriteFeature writer = new NextcloudWriteFeature(session);
        final Path directory = new DAVDirectoryFeature(session).mkdir(writer, new Path(
                new OwncloudHomeFeature(session.getHost()).find(),
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path test = new DAVTouchFeature(session).touch(writer, new Path(directory,
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        try {
            final OwncloudAttributesFinderFeature f = new OwncloudAttributesFinderFeature(session);
            final PathAttributes folder = f.find(directory);
            assertNotSame(Acl.EMPTY, folder.getAcl());
            assertTrue(NextcloudPermissions.containsRole(new Path(directory).withAttributes(folder), NextcloudPermissions.CREATE_FILE));
            assertTrue(NextcloudPermissions.containsRole(new Path(directory).withAttributes(folder), NextcloudPermissions.CREATE_FOLDER));
            assertTrue(NextcloudPermissions.containsRole(new Path(directory).withAttributes(folder), NextcloudPermissions.DELETE));
            final PathAttributes file = f.find(test);
            assertNotSame(Acl.EMPTY, file.getAcl());
            assertTrue(NextcloudPermissions.containsRole(new Path(test).withAttributes(file), NextcloudPermissions.WRITE));
            assertTrue(NextcloudPermissions.containsRole(new Path(test).withAttributes(file), NextcloudPermissions.DELETE));
            final AttributedList<Path> list = new NextcloudListService(session, f).list(directory, new DisabledListProgressListener());
            assertEquals(1, list.size());
            assertEquals(file.getAcl(), list.get(0).attributes().getAcl());
        }
        finally {
            new DAVDeleteFeature(session).delete(Collections.singletonList(directory), LoginCallback.noop, new Delete.DisabledCallback());
        }
    }
}
