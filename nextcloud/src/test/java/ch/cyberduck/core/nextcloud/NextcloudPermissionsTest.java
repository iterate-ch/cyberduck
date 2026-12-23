package ch.cyberduck.core.nextcloud;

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
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;

import org.junit.Test;

import java.util.EnumSet;
import java.util.Optional;

import static org.junit.Assert.*;

public class NextcloudPermissionsTest {

    private final NextcloudSession session = new NextcloudSession(new Host(new NextcloudProtocol()),
            new DisabledX509TrustManager(), new DefaultX509KeyManager());

    private static Path folder(final String name, final String permissions) {
        return new Path(name, EnumSet.of(Path.Type.directory), new DefaultPathAttributes().setAcl(NextcloudPermissions.toAcl(permissions)));
    }

    private static Path file(final Path parent, final String permissions) {
        return new Path(parent, "f", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setAcl(NextcloudPermissions.toAcl(permissions)));
    }

    @Test
    public void testToAcl() {
        assertSame(Acl.EMPTY, NextcloudPermissions.toAcl(null));
        assertTrue(NextcloudPermissions.toAcl("").get(new Acl.CanonicalUser()).isEmpty());
        final Acl acl = NextcloudPermissions.toAcl("DNVCK");
        assertTrue(acl.get(new Acl.CanonicalUser()).contains(NextcloudPermissions.DELETE));
        assertTrue(acl.get(new Acl.CanonicalUser()).contains(NextcloudPermissions.RENAME));
        assertTrue(acl.get(new Acl.CanonicalUser()).contains(NextcloudPermissions.MOVE));
        assertTrue(acl.get(new Acl.CanonicalUser()).contains(NextcloudPermissions.CREATE_FILE));
        assertTrue(acl.get(new Acl.CanonicalUser()).contains(NextcloudPermissions.CREATE_FOLDER));
        assertFalse(acl.get(new Acl.CanonicalUser()).contains(NextcloudPermissions.WRITE));
    }

    @Test
    public void testContainsRole() {
        assertTrue(NextcloudPermissions.containsRole(new Path("/f", EnumSet.of(Path.Type.file)), NextcloudPermissions.WRITE));
        assertFalse(NextcloudPermissions.containsRole(file(folder("/d", "DNVCK"), ""), NextcloudPermissions.WRITE));
        assertTrue(NextcloudPermissions.containsRole(file(folder("/d", "DNVCK"), "DNVW"), NextcloudPermissions.WRITE));
    }

    @Test
    public void testPreflightReadOnly() throws Exception {
        final Path folder = folder("/d", "");
        final Path file = file(folder, "");
        assertThrows(AccessDeniedException.class, () -> new NextcloudTouchFeature(session).preflight(folder, Optional.of("n")));
        assertThrows(AccessDeniedException.class, () -> new NextcloudDirectoryFeature(session).preflight(folder, Optional.of("n")));
        assertThrows(AccessDeniedException.class, () -> new NextcloudWriteFeature(session).preflight(file));
        assertThrows(AccessDeniedException.class, () -> new NextcloudWriteFeature(session).preflight(new Path(folder, "n", EnumSet.of(Path.Type.file))));
        assertThrows(AccessDeniedException.class, () -> new NextcloudDeleteFeature(session).preflight(file));
        assertThrows(AccessDeniedException.class, () -> new NextcloudMoveFeature(session).preflight(file, Optional.of(new Path(folder, "n", EnumSet.of(Path.Type.file)))));
        assertThrows(AccessDeniedException.class, () -> new NextcloudMoveFeature(session).preflight(file, Optional.empty()));
        assertThrows(AccessDeniedException.class, () -> new NextcloudCopyFeature(session).preflight(file, Optional.of(new Path(folder, "n", EnumSet.of(Path.Type.file)))));
    }

    @Test
    public void testPreflightEditor() throws Exception {
        final Path folder = folder("/d", "DNVCK");
        final Path file = file(folder, "DNVW");
        new NextcloudTouchFeature(session).preflight(folder, Optional.of("n"));
        new NextcloudDirectoryFeature(session).preflight(folder, Optional.of("n"));
        new NextcloudWriteFeature(session).preflight(file);
        new NextcloudWriteFeature(session).preflight(folder);
        new NextcloudWriteFeature(session).preflight(new Path(folder, "n", EnumSet.of(Path.Type.file)));
        new NextcloudDeleteFeature(session).preflight(file);
        new NextcloudMoveFeature(session).preflight(file, Optional.of(new Path(folder, "n", EnumSet.of(Path.Type.file))));
        new NextcloudMoveFeature(session).preflight(file, Optional.of(new Path(folder("/t", "DNVCK"), "n", EnumSet.of(Path.Type.file))));
        new NextcloudCopyFeature(session).preflight(file, Optional.of(new Path(folder("/t", "DNVCK"), "n", EnumSet.of(Path.Type.file))));
    }

    @Test
    public void testPreflightMoveToReadOnlyFolder() {
        final Path file = file(folder("/d", "DNVCK"), "DNVW");
        final Path target = folder("/t", "");
        assertThrows(AccessDeniedException.class, () -> new NextcloudMoveFeature(session).preflight(file, Optional.of(new Path(target, "n", EnumSet.of(Path.Type.file)))));
        assertThrows(AccessDeniedException.class, () -> new NextcloudCopyFeature(session).preflight(file, Optional.of(new Path(target, "n", EnumSet.of(Path.Type.file)))));
    }

    @Test
    public void testPreflightMoveRequiresDelete() throws Exception {
        final Path folder = folder("/d", "");
        final Optional<Path> target = Optional.of(new Path(folder("/t", "CK"), "n", EnumSet.of(Path.Type.file)));
        // Share with permission to delete but not to edit
        new NextcloudMoveFeature(session).preflight(file(folder, "GD"), target);
        new NextcloudMoveFeature(session).preflight(file(folder, "GD"), Optional.empty());
        // Share with permission to edit but not to delete
        assertThrows(AccessDeniedException.class, () -> new NextcloudMoveFeature(session).preflight(file(folder, "GNVW"), target));
        // Rename in same folder
        new NextcloudMoveFeature(session).preflight(file(folder, "GNVW"), Optional.of(new Path(folder, "n", EnumSet.of(Path.Type.file))));
    }

    @Test
    public void testPreflightOverwrite() throws Exception {
        final Path source = file(folder("/d", "DNVCK"), "DNVW");
        final Path target = folder("/t", "DNVCK");
        final Path readonly = file(target, "G");
        assertThrows(AccessDeniedException.class, () -> new NextcloudMoveFeature(session).preflight(source, Optional.of(readonly)));
        assertThrows(AccessDeniedException.class, () -> new NextcloudCopyFeature(session).preflight(source, Optional.of(readonly)));
        final Path writable = file(target, "DNVW");
        new NextcloudMoveFeature(session).preflight(source, Optional.of(writable));
        new NextcloudCopyFeature(session).preflight(source, Optional.of(writable));
        // No write role for folders
        final Path folder = folder("/t/f", "DNVCK");
        new NextcloudMoveFeature(session).preflight(folder("/d/f", "DNVCK"), Optional.of(folder));
        new NextcloudCopyFeature(session).preflight(folder("/d/f", "DNVCK"), Optional.of(folder));
    }

    @Test
    public void testPreflightRenameTargetWithAttributesFromSource() throws Exception {
        final Path folder = folder("/d", "CK");
        final Path source = file(folder, "GDN");
        source.attributes().setFileId("1");
        new NextcloudMoveFeature(session).preflight(source, Optional.of(new Path(folder, "n", source.getType(),
                new DefaultPathAttributes(source.attributes()))));
    }

    @Test
    public void testPreflightWriteExistingWithUnknownPermissions() throws Exception {
        final Path folder = folder("/d", "");
        new NextcloudWriteFeature(session).preflight(new Path(folder, "f", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setFileId("1")));
        new NextcloudWriteFeature(session).preflight(new Path(folder, "f", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setETag("e")));
        assertThrows(AccessDeniedException.class, () -> new NextcloudWriteFeature(session).preflight(new Path(folder, "f", EnumSet.of(Path.Type.file))));
    }

    @Test
    public void testPreflightCreateFileOnly() throws Exception {
        final Path folder = folder("/d", "C");
        new NextcloudTouchFeature(session).preflight(folder, Optional.of("n"));
        assertThrows(AccessDeniedException.class, () -> new NextcloudDirectoryFeature(session).preflight(folder, Optional.of("n")));
    }

    @Test
    public void testPreflightUnknownPermissions() throws Exception {
        final Path folder = new Path("/d", EnumSet.of(Path.Type.directory));
        final Path file = new Path(folder, "f", EnumSet.of(Path.Type.file));
        new NextcloudTouchFeature(session).preflight(folder, Optional.of("n"));
        new NextcloudDirectoryFeature(session).preflight(folder, Optional.of("n"));
        new NextcloudWriteFeature(session).preflight(file);
        new NextcloudDeleteFeature(session).preflight(file);
        new NextcloudMoveFeature(session).preflight(file, Optional.of(new Path("/t/n", EnumSet.of(Path.Type.file))));
    }
}
