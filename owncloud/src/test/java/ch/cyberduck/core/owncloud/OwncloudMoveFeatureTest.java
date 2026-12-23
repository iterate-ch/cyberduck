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

import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.UnsupportedException;
import ch.cyberduck.core.nextcloud.NextcloudPermissions;

import org.junit.Before;
import org.junit.Test;

import java.util.EnumSet;
import java.util.Optional;

import static org.junit.Assert.assertThrows;

public class OwncloudMoveFeatureTest extends AbstractOwncloudTest {

    private OwncloudMoveFeature feature;

    @Before
    public void feature() {
        feature = new OwncloudMoveFeature(session);
        session.ocs.withSpaces(true);
    }

    private final Path space = new Path(OwncloudPathContainerService.SPACES_FOLDER, "iterate", EnumSet.of(Path.Type.directory));

    @Test
    public void testPreflightWithinSpace() throws Exception {
        feature.preflight(new Path(space, "a", EnumSet.of(Path.Type.file)), Optional.of(new Path(space, "d/b", EnumSet.of(Path.Type.file))));
        feature.preflight(new Path(OwncloudPathContainerService.PERSONAL_FOLDER, "a", EnumSet.of(Path.Type.file)),
                Optional.of(new Path(OwncloudPathContainerService.PERSONAL_FOLDER, "b", EnumSet.of(Path.Type.file))));
    }

    @Test(expected = UnsupportedException.class)
    public void testPreflightBetweenSpaces() throws Exception {
        feature.preflight(new Path(space, "a", EnumSet.of(Path.Type.file)),
                Optional.of(new Path(OwncloudPathContainerService.PERSONAL_FOLDER, "a", EnumSet.of(Path.Type.file))));
    }

    @Test(expected = AccessDeniedException.class)
    public void testPreflightRenameSpace() throws Exception {
        feature.preflight(space, Optional.of(new Path(OwncloudPathContainerService.SPACES_FOLDER, "renamed", EnumSet.of(Path.Type.directory))));
    }

    @Test(expected = AccessDeniedException.class)
    public void testPreflightTargetVirtual() throws Exception {
        feature.preflight(new Path(OwncloudPathContainerService.PERSONAL_FOLDER, "a", EnumSet.of(Path.Type.directory)),
                Optional.of(new Path(OwncloudPathContainerService.SHARES_FOLDER, "a", EnumSet.of(Path.Type.directory))));
    }

    @Test
    public void testPreflightMovePermission() throws Exception {
        final Optional<Path> target = Optional.of(new Path(new Path(space, "d", EnumSet.of(Path.Type.directory)),
                "b", EnumSet.of(Path.Type.file)));
        final Path moveable = new Path(space, "a", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setAcl(NextcloudPermissions.toAcl("NVW")));
        final Path deletable = new Path(space, "a", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setAcl(NextcloudPermissions.toAcl("D")));
        // Infinite Scale and OpenCloud
        feature.preflight(moveable, target);
        assertThrows(AccessDeniedException.class, () -> feature.preflight(deletable, target));
        // ownCloud 10
        session.ocs.withSpaces(false);
        feature.preflight(deletable, target);
        assertThrows(AccessDeniedException.class, () -> feature.preflight(moveable, target));
    }

    @Test
    public void testPreflightNoSpaces() throws Exception {
        session.ocs.withSpaces(false);
        feature.preflight(space, Optional.of(new Path(OwncloudPathContainerService.SPACES_FOLDER, "renamed", EnumSet.of(Path.Type.directory))));
    }
}
