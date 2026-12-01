package ch.cyberduck.core.nio;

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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.SerializerFactory;
import ch.cyberduck.core.StaticPermission;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.proxy.DisabledProxyFinder;
import ch.cyberduck.core.serializer.PathAttributesDictionary;
import ch.cyberduck.core.threading.CancelCallback;
import ch.cyberduck.core.transfer.TransferStatus;

import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Collections;
import java.util.EnumSet;
import java.util.UUID;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeFalse;
import static org.junit.Assume.assumeTrue;

public class LocalAttributesFinderFeatureTest {

    @Test
    public void testFindRoot() throws Exception {
        final LocalSession session = new LocalSession(new Host(new LocalProtocol(), new LocalProtocol().getDefaultHostname()));
        session.open(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop);
        session.login(LoginCallback.noop, CancelCallback.noop);
        final LocalAttributesFinderFeature f = new LocalAttributesFinderFeature(session);
        assertNotNull(f.find(new Path("/", EnumSet.of(Path.Type.directory))));
        assertNotEquals(PathAttributes.EMPTY, f.find(new Path("/", EnumSet.of(Path.Type.directory))));
    }

    @Test(expected = NotfoundException.class)
    public void testFindNotFound() throws Exception {
        final LocalSession session = new LocalSession(new Host(new LocalProtocol(), new LocalProtocol().getDefaultHostname()));
        session.open(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop);
        session.login(LoginCallback.noop, CancelCallback.noop);
        new LocalAttributesFinderFeature(session).find(new Path(new LocalHomeFinderFeature().find(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.file)));
    }

    @Test
    public void testConvert() throws Exception {
        final LocalSession session = new LocalSession(new Host(new LocalProtocol(), new LocalProtocol().getDefaultHostname()));
        assumeTrue(session.isPosixFilesystem());
        session.open(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop);
        session.login(LoginCallback.noop, CancelCallback.noop);
        final Path file = new Path(new LocalHomeFinderFeature().find(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        new LocalTouchFeature(session).touch(new LocalWriteFeature(session), file, new TransferStatus());
        final java.nio.file.Path local = session.toPath(file);
        final PosixFileAttributes posixAttributes = Files.readAttributes(local, PosixFileAttributes.class);
        final LocalAttributesFinderFeature finder = new LocalAttributesFinderFeature(session);
        assertEquals(PosixFilePermissions.toString(posixAttributes.permissions()), finder.find(file).getPermission().getSymbol());
        Files.setPosixFilePermissions(local, PosixFilePermissions.fromString("rw-------"));
        assertEquals("rw-------", finder.find(file).getPermission().getSymbol());
        Files.setPosixFilePermissions(local, PosixFilePermissions.fromString("rwxrwxrwx"));
        assertEquals("rwxrwxrwx", finder.find(file).getPermission().getSymbol());
        Files.setPosixFilePermissions(local, PosixFilePermissions.fromString("rw-rw----"));
        assertEquals("rw-rw----", finder.find(file).getPermission().getSymbol());
        assertEquals(posixAttributes.size(), finder.find(file).getSize());
        assertEquals(posixAttributes.lastModifiedTime().toMillis(), finder.find(file).getModificationDate());
        assertEquals(posixAttributes.creationTime().toMillis(), finder.find(file).getCreationDate());
        assertEquals(posixAttributes.lastAccessTime().toMillis(), finder.find(file).getAccessedDate());
        new LocalDeleteFeature(session).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testSerialize() throws Exception {
        final LocalSession session = new LocalSession(new Host(new LocalProtocol(), new LocalProtocol().getDefaultHostname()));
        session.open(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop);
        session.login(LoginCallback.noop, CancelCallback.noop);
        final Path file = new Path(new LocalHomeFinderFeature().find(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        new LocalTouchFeature(session).touch(new LocalWriteFeature(session), file, new TransferStatus());
        final PathAttributes attr = new LocalAttributesFinderFeature(session).find(file);
        final PathAttributes deserialized = new PathAttributesDictionary<>().deserialize(attr.serialize(SerializerFactory.get()));
        assertEquals(attr.getSize(), deserialized.getSize());
        assertEquals(attr.getModificationDate(), deserialized.getModificationDate());
        assertEquals(attr.getCreationDate(), deserialized.getCreationDate());
        assertEquals(attr.getPermission().getSymbol(), deserialized.getPermission().getSymbol());
        new LocalDeleteFeature(session).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testFindSnapshotAfterMove() throws Exception {
        final LocalSession session = new LocalSession(new Host(new LocalProtocol(), new LocalProtocol().getDefaultHostname()));
        session.open(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop);
        session.login(LoginCallback.noop, CancelCallback.noop);
        final Path file = new Path(new LocalHomeFinderFeature().find(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        new LocalTouchFeature(session).touch(new LocalWriteFeature(session), file, new TransferStatus());
        Files.write(session.toPath(file), new byte[]{1, 2, 3});
        final PathAttributes attr = new LocalAttributesFinderFeature(session).find(file);
        final long modified = attr.getModificationDate();
        final Path renamed = new Path(file.getParent(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        new LocalMoveFeature(session).move(file, renamed, new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        // Attributes found before the move are retained
        assertEquals(3L, attr.getSize());
        assertEquals(modified, attr.getModificationDate());
        assertEquals(attr, new PathAttributesDictionary<>().deserialize(attr.serialize(SerializerFactory.get())));
        new LocalDeleteFeature(session).delete(Collections.singletonList(renamed), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testToAttributesSnapshot() throws Exception {
        final LocalSession session = new LocalSession(new Host(new LocalProtocol(), new LocalProtocol().getDefaultHostname()));
        session.open(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop);
        session.login(LoginCallback.noop, CancelCallback.noop);
        final Path file = new Path(new LocalHomeFinderFeature().find(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        new LocalTouchFeature(session).touch(new LocalWriteFeature(session), file, new TransferStatus());
        Files.write(session.toPath(file), new byte[]{1, 2, 3});
        final PathAttributes attr = new LocalAttributesFinderFeature(session).toAttributes(session.toPath(file));
        // Change and move file before accessing attributes
        Files.write(session.toPath(file), new byte[]{1, 2, 3, 4});
        final Path renamed = new Path(file.getParent(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        new LocalMoveFeature(session).move(file, renamed, new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        // Attributes read from filesystem when converted
        assertEquals(3L, attr.getSize());
        assertNotEquals(-1L, attr.getModificationDate());
        assertNotEquals(-1L, attr.getCreationDate());
        assertNotEquals(-1L, attr.getAccessedDate());
        assertTrue(attr.getPermission().isReadable());
        assertTrue(attr.getPermission().isWritable());
        new LocalDeleteFeature(session).delete(Collections.singletonList(renamed), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testToAttributesEffectiveAccess() throws Exception {
        final LocalSession session = new LocalSession(new Host(new LocalProtocol(), new LocalProtocol().getDefaultHostname()));
        assumeTrue(session.isPosixFilesystem());
        assumeFalse("root".equals(System.getProperty("user.name")));
        session.open(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop);
        session.login(LoginCallback.noop, CancelCallback.noop);
        final Path file = new Path(new LocalHomeFinderFeature().find(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        new LocalTouchFeature(session).touch(new LocalWriteFeature(session), file, new TransferStatus());
        final java.nio.file.Path local = session.toPath(file);
        Files.setPosixFilePermissions(local, PosixFilePermissions.fromString("------r--"));
        final PathAttributes attr = new LocalAttributesFinderFeature(session).toAttributes(local);
        // Readable by others according to mode but not by owner
        assertTrue(new StaticPermission(attr.getPermission()).isReadable());
        assertFalse(attr.getPermission().isReadable());
        Files.setPosixFilePermissions(local, PosixFilePermissions.fromString("rw-------"));
        new LocalDeleteFeature(session).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
