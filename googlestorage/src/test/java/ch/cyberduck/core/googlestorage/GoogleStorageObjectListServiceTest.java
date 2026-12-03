package ch.cyberduck.core.googlestorage;

/*
 * Copyright (c) 2002-2019 iterate GmbH. All rights reserved.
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
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.IndexedListProgressListener;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.VersioningConfiguration;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.IntegrationTest;

import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class GoogleStorageObjectListServiceTest extends AbstractGoogleStorageTest {

    @Test
    public void testListObjects() throws Exception {
        final Path container = new Path("cyberduck-test-eu", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final AttributedList<Path> list = new GoogleStorageObjectListService(session).list(container, new DisabledListProgressListener());
        for(Path p : list) {
            assertSame(container, p.getParent());
            if(p.isFile()) {
                assertNotEquals(-1L, p.attributes().getSize());
                assertNotNull(p.attributes().getETag());
            }
        }
    }

    @Test
    public void testListLexicographicSortOrderAssumption() throws Exception {
        final Path container = new Path("cyberduck-test-eu", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path directory = new GoogleStorageDirectoryFeature(session).mkdir(
                new GoogleStorageWriteFeature(session), new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertTrue(new GoogleStorageObjectListService(session).list(directory, new DisabledListProgressListener()).isEmpty());
        final List<String> files = new ArrayList<>(Arrays.asList(
                "Z", "aa", "0a", "a", "AAA", "B", "~$a", ".c"
        ));
        for(String f : files) {
            new GoogleStorageTouchFeature(session).touch(new GoogleStorageWriteFeature(session), new Path(directory, f, EnumSet.of(Path.Type.file)), new TransferStatus());
        }
        final List<String> folders = Arrays.asList("b", "BB");
        for(String f : folders) {
            new GoogleStorageDirectoryFeature(session).mkdir(new GoogleStorageWriteFeature(session), new Path(directory, f, EnumSet.of(Path.Type.directory)), new TransferStatus());
        }
        files.addAll(folders);
        files.sort(session.getHost().getProtocol().getListComparator());
        final AttributedList<Path> list = new GoogleStorageObjectListService(session).list(directory, new IndexedListProgressListener() {
            @Override
            public void message(final String message) {
                //
            }

            @Override
            public void visit(final AttributedList<Path> list, final int index, final Path file) {
                assertEquals(files.get(index), file.getName());
            }
        });
        for(int i = 0; i < list.size(); i++) {
            assertEquals(files.get(i), list.get(i).getName());
            new GoogleStorageDeleteFeature(session).delete(Collections.singletonList(list.get(i)), LoginCallback.noop, new Delete.DisabledCallback());
        }
        new GoogleStorageDeleteFeature(session).delete(Collections.singletonList(directory), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListChunkedPreservesIndexOfPreviousChunks() throws Exception {
        final Path container = new Path("cyberduck-test-eu", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path directory = new GoogleStorageDirectoryFeature(session).mkdir(
                new GoogleStorageWriteFeature(session), new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final List<String> files = Arrays.asList("0a", "AAA", "B", "Z", "a", "aa", "~$a", ".c");
        for(String f : files) {
            new GoogleStorageTouchFeature(session).touch(new GoogleStorageWriteFeature(session), new Path(directory, f, EnumSet.of(Path.Type.file)), new TransferStatus());
        }
        final List<String> folders = Arrays.asList("b", "BB");
        for(String f : folders) {
            new GoogleStorageDirectoryFeature(session).mkdir(new GoogleStorageWriteFeature(session), new Path(directory, f, EnumSet.of(Path.Type.directory)), new TransferStatus());
        }
        // Replace visited items with renamed file in place like DecryptingListProgressListener
        final String marker = "\u00ff";
        final AttributedList<Path> list = new GoogleStorageObjectListService(session).list(directory, new IndexedListProgressListener() {
            private int visited = 0;

            @Override
            public void chunk(final Path folder, final AttributedList<Path> chunk) throws ConnectionCanceledException {
                // Items from previous chunks must not be reordered
                for(int i = 0; i < visited; i++) {
                    assertTrue(chunk.get(i).getName().startsWith(marker));
                }
                super.chunk(folder, chunk);
                visited = chunk.size();
            }

            @Override
            public void visit(final AttributedList<Path> chunk, final int index, final Path file) {
                assertFalse(file.getName().startsWith(marker));
                chunk.set(index, new Path(file.getParent(), marker + file.getName(), file.getType(), file.attributes()));
            }

            @Override
            public void message(final String message) {
                //
            }
        }, String.valueOf(Path.DELIMITER), 2, VersioningConfiguration.empty());
        assertEquals(files.size() + folders.size(), list.size());
        for(Path f : list) {
            assertTrue(f.getName().startsWith(marker));
        }
        new GoogleStorageDeleteFeature(session).delete(new GoogleStorageObjectListService(session).list(directory, new DisabledListProgressListener()).toList(),
                LoginCallback.noop, new Delete.DisabledCallback());
        new GoogleStorageDeleteFeature(session).delete(Collections.singletonList(directory), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListEncodedCharacterFile() throws Exception {
        final Path container = new Path("cyberduck-test-eu", EnumSet.of(Path.Type.directory, Path.Type.volume));
        container.attributes().setRegion("us-east-1");
        final Path placeholder = new GoogleStorageTouchFeature(session).touch(
                new GoogleStorageWriteFeature(session), new Path(container, String.format("^<%%%s", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file)), new TransferStatus());
        assertTrue(new GoogleStorageObjectListService(session).list(container, new DisabledListProgressListener()).contains(placeholder));
        new GoogleStorageDeleteFeature(session).delete(Collections.singletonList(placeholder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListEncodedCharacterFolderVersioned() throws Exception {
        final Path container = new Path("cyberduck-test-eu", EnumSet.of(Path.Type.directory, Path.Type.volume));
        container.attributes().setRegion("us-east-1");
        final Path placeholder = new GoogleStorageDirectoryFeature(session).mkdir(
                new GoogleStorageWriteFeature(session), new Path(container, String.format("%s +", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertTrue(new GoogleStorageObjectListService(session).list(container, new DisabledListProgressListener()).contains(placeholder));
        new GoogleStorageDeleteFeature(session).delete(Collections.singletonList(placeholder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListEncodedCharacterFolderNonVersioned() throws Exception {
        final Path container = new Path("cyberduck-test-eu", EnumSet.of(Path.Type.directory, Path.Type.volume));
        container.attributes().setRegion("us-east-1");
        final Path placeholder = new GoogleStorageDirectoryFeature(session).mkdir(
                new GoogleStorageWriteFeature(session), new Path(container, String.format("%s +", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertTrue(new GoogleStorageObjectListService(session).list(container, new DisabledListProgressListener(), String.valueOf(Path.DELIMITER),
                HostPreferencesFactory.get(session.getHost()).getInteger("googlestorage.listing.chunksize"), VersioningConfiguration.empty()).contains(placeholder));
        new GoogleStorageDeleteFeature(session).delete(Collections.singletonList(placeholder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListInvisibleCharacter() throws Exception {
        final Path container = new Path("cyberduck-test-eu", EnumSet.of(Path.Type.directory, Path.Type.volume));
        container.attributes().setRegion("us-east-1");
        final Path placeholder = new GoogleStorageTouchFeature(session).touch(
                new GoogleStorageWriteFeature(session), new Path(container, String.format("test-\u001F-%s", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file)), new TransferStatus());
        assertTrue(new GoogleStorageObjectListService(session).list(container, new DisabledListProgressListener()).contains(placeholder));
        new GoogleStorageDeleteFeature(session).delete(Collections.singletonList(placeholder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListFilePlusCharacter() throws Exception {
        final Path container = new Path("cyberduck-test-eu", EnumSet.of(Path.Type.directory, Path.Type.volume));
        container.attributes().setRegion("us-east-1");
        final Path placeholder = new GoogleStorageTouchFeature(session).touch(
                new GoogleStorageWriteFeature(session), new Path(container, String.format("test+%s", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.file)), new TransferStatus());
        assertTrue(new GoogleStorageObjectListService(session).list(container, new DisabledListProgressListener()).contains(placeholder));
        new GoogleStorageDeleteFeature(session).delete(Collections.singletonList(placeholder), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListPlaceholderPlusCharacter() throws Exception {
        final Path container = new Path("cyberduck-test-eu", EnumSet.of(Path.Type.directory, Path.Type.volume));
        container.attributes().setRegion("us-east-1");
        final Path directory = new GoogleStorageDirectoryFeature(session).mkdir(
                new GoogleStorageWriteFeature(session), new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.directory)), new TransferStatus());
        final Path placeholder = new GoogleStorageDirectoryFeature(session).mkdir(
                new GoogleStorageWriteFeature(session), new Path(directory, String.format("test+%s", new AlphanumericRandomStringService().random()), EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertTrue(new GoogleStorageObjectListService(session).list(directory, new DisabledListProgressListener()).contains(placeholder));
        assertTrue(new GoogleStorageObjectListService(session).list(placeholder, new DisabledListProgressListener()).isEmpty());
        new GoogleStorageDeleteFeature(session).delete(Arrays.asList(placeholder, directory), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testListPlaceholderDot() throws Exception {
        final Path container = new Path("cyberduck-test-eu", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path placeholder = new GoogleStorageDirectoryFeature(session).mkdir(
                new GoogleStorageWriteFeature(session), new Path(container, ".", EnumSet.of(Path.Type.directory)), new TransferStatus());
        assertTrue(new GoogleStorageObjectListService(session).list(container, new DisabledListProgressListener()).contains(placeholder));
        new GoogleStorageDeleteFeature(session).delete(Collections.singletonList(placeholder), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
