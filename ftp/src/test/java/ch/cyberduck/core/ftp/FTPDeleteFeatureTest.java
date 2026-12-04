package ch.cyberduck.core.ftp;

/*
 * Copyright (c) 2002-2013 David Kocher. All rights reserved.
 * http://cyberduck.ch/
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
 *
 * Bug fixes, suggestions and comments should be sent to feedback@cyberduck.ch
 */

import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.ftp.list.FTPListService;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.worker.DeleteWorker;

import org.junit.Test;

import java.util.Collections;
import java.util.EnumSet;
import java.util.UUID;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class FTPDeleteFeatureTest extends AbstractFTPTest {

    @Test
    public void testDeleteNotFound() throws Exception {
        final Path test = new Path(new FTPWorkdirService(session).find(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        try {
            new FTPDeleteFeature(session).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
            fail();
        }
        catch(NotfoundException | AccessDeniedException e) {
            //
        }
    }

    @Test
    public void testDeleteDirectory() throws Exception {
        final Path test = new Path(new FTPWorkdirService(session).find(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.directory));
        new FTPDirectoryFeature(session).mkdir(new FTPWriteFeature(session), test, new TransferStatus());
        new FTPDeleteFeature(session).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testFeatures() throws Exception {
        final Path test = new Path(new FTPWorkdirService(session).find(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.directory));
        // Only ProFTPD with mod_site_misc advertises SITE RMDIR
        assertEquals(server == FTPTestServer.PROFTPD, session.getClient().hasFeature("SITE", "RMDIR"));
        assertEquals(server == FTPTestServer.PROFTPD, new FTPDeleteFeature(session).features(test).contains(Delete.Flags.recursive));
    }

    @Test
    public void testFeaturesPathNotVerbatim() throws Exception {
        final Path home = new FTPWorkdirService(session).find();
        final FTPDeleteFeature feature = new FTPDeleteFeature(session);
        // Paths not passed verbatim to SITE RMDIR are deleted with RMD after listing contents
        assertFalse(feature.features(new Path(home, "a b", EnumSet.of(Path.Type.directory))).contains(Delete.Flags.recursive));
        assertFalse(feature.features(new Path(home, "a ", EnumSet.of(Path.Type.directory))).contains(Delete.Flags.recursive));
        assertFalse(feature.features(new Path(home, "a\tb", EnumSet.of(Path.Type.directory))).contains(Delete.Flags.recursive));
        assertFalse(feature.features(new Path(home, "\"a\"", EnumSet.of(Path.Type.directory))).contains(Delete.Flags.recursive));
        assertFalse(feature.features(new Path(new Path(home, "a b", EnumSet.of(Path.Type.directory)), "c", EnumSet.of(Path.Type.directory))).contains(Delete.Flags.recursive));
    }

    @Test
    public void testDeleteDirectoryTrailingWhitespace() throws Exception {
        final Path home = new FTPWorkdirService(session).find();
        final String name = UUID.randomUUID().toString();
        final Path sibling = new FTPDirectoryFeature(session).mkdir(new FTPWriteFeature(session), new Path(home, name, EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path siblingFile = new FTPTouchFeature(session).touch(new FTPWriteFeature(session), new Path(sibling, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file)), new TransferStatus());
        final Path folder = new FTPDirectoryFeature(session).mkdir(new FTPWriteFeature(session), new Path(home, String.format("%s ", name), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assumeTrue(new FTPFindFeature(session).find(folder));
        final Path file = new FTPTouchFeature(session).touch(new FTPWriteFeature(session), new Path(folder, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file)), new TransferStatus());
        new DeleteWorker(LoginCallback.noop, Collections.singletonList(folder), ProgressListener.noop).run(session);
        assertFalse(new FTPFindFeature(session).find(file));
        assertFalse(new FTPFindFeature(session).find(folder));
        // Sibling without trailing whitespace must not be deleted
        assertTrue(new FTPFindFeature(session).find(sibling));
        assertTrue(new FTPFindFeature(session).find(siblingFile));
        new DeleteWorker(LoginCallback.noop, Collections.singletonList(sibling), ProgressListener.noop).run(session);
    }

    @Test
    public void testDeleteDirectoryRecursive() throws Exception {
        final Path folder = new Path(new FTPWorkdirService(session).find(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.directory));
        final FTPDeleteFeature feature = new FTPDeleteFeature(session);
        assumeTrue(feature.features(folder).contains(Delete.Flags.recursive));
        new FTPDirectoryFeature(session).mkdir(new FTPWriteFeature(session), folder, new TransferStatus());
        final Path file = new FTPTouchFeature(session).touch(new FTPWriteFeature(session), new Path(folder, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file)), new TransferStatus());
        // Delete non-empty folder without deleting contents first
        feature.delete(Collections.singletonList(folder), LoginCallback.noop, new Delete.DisabledCallback());
        assertFalse(new FTPFindFeature(session).find(file));
        assertFalse(new FTPFindFeature(session).find(folder));
    }

    @Test
    public void testDeleteListedDirectoryRecursive() throws Exception {
        final Path home = new FTPWorkdirService(session).find();
        final Path folder = new Path(home, UUID.randomUUID().toString(), EnumSet.of(Path.Type.directory));
        final FTPDeleteFeature feature = new FTPDeleteFeature(session);
        assumeTrue(feature.features(folder).contains(Delete.Flags.recursive));
        new FTPDirectoryFeature(session).mkdir(new FTPWriteFeature(session), folder, new TransferStatus());
        final Path subfolder = new FTPDirectoryFeature(session).mkdir(new FTPWriteFeature(session), new Path(folder, UUID.randomUUID().toString(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        // Listing leaves working directory within the tree to delete
        new FTPListService(session).list(subfolder, new DisabledListProgressListener());
        feature.delete(Collections.singletonList(folder), LoginCallback.noop, new Delete.DisabledCallback());
        assertEquals(home.getAbsolute(), session.getClient().printWorkingDirectory());
        assertFalse(new FTPFindFeature(session).find(folder));
    }

    @Test
    public void testDeleteDirectoryWithContents() throws Exception {
        final Path folder = new Path(new FTPWorkdirService(session).find(), UUID.randomUUID().toString(), EnumSet.of(Path.Type.directory));
        new FTPDirectoryFeature(session).mkdir(new FTPWriteFeature(session), folder, new TransferStatus());
        final Path file = new FTPTouchFeature(session).touch(new FTPWriteFeature(session), new Path(folder, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file)), new TransferStatus());
        new DeleteWorker(LoginCallback.noop, Collections.singletonList(folder), ProgressListener.noop).run(session);
        assertFalse(new FTPFindFeature(session).find(file));
        assertFalse(new FTPFindFeature(session).find(folder));
    }
}
