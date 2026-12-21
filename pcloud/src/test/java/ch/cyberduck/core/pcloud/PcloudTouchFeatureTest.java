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
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.InvalidFilenameException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Home;
import ch.cyberduck.core.features.Touch;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.shared.DefaultFindFeature;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Optional;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class PcloudTouchFeatureTest extends AbstractPcloudTest {

    @Test
    public void testTouch() throws Exception {
        final Touch<?> feature = session.getFeature(Touch.class);
        assertTrue(feature instanceof PcloudTouchFeature);
        final Path file = new PcloudTouchFeature(session).touch(session.getFeature(Write.class),
                new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus());
        assertNotNull(file.attributes().getFileId());
        assertEquals(0L, new PcloudAttributesFinderFeature(session, fileid).find(file).getSize());
        await(() -> new DefaultFindFeature(session).find(file));
        new PcloudDeleteFeature(session, fileid).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testPreflight() throws Exception {
        final PcloudTouchFeature feature = new PcloudTouchFeature(session);
        feature.preflight(Home.root(), Optional.of(new AlphanumericRandomStringService().random()));
        assertThrows(InvalidFilenameException.class, () -> feature.preflight(Home.root(), Optional.of("a/b")));
        assertThrows(InvalidFilenameException.class, () -> feature.preflight(Home.root(), Optional.of("a\\b")));
        assertThrows(InvalidFilenameException.class, () -> feature.preflight(Home.root(), Optional.of("..")));
    }
}
