package ch.cyberduck.core.tags;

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

import ch.cyberduck.core.Local;
import ch.cyberduck.core.exception.LocalAccessDeniedException;

import org.junit.Assume;
import org.junit.Test;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.junit.Assert.*;

public class TagsCollectionTest {

    private Local folder() {
        return new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
    }

    @Test
    public void testAddRemove() throws Exception {
        final Local folder = this.folder();
        final TagsCollection collection = new TagsCollection(folder);
        final String bookmark = UUID.randomUUID().toString();
        assertTrue(collection.get(bookmark, "/file").isEmpty());
        collection.set(bookmark, "/file", new LinkedHashSet<>(Arrays.asList("Red", "Blue")));
        assertEquals(new LinkedHashSet<>(Arrays.asList("Red", "Blue")), collection.get(bookmark, "/file"));
        collection.set(bookmark, "/file", new LinkedHashSet<>(Collections.singletonList("Green")));
        assertEquals(Collections.singleton("Green"), collection.get(bookmark, "/file"));
        collection.set(bookmark, "/file", Collections.emptySet());
        assertTrue(collection.get(bookmark, "/file").isEmpty());
    }

    @Test
    public void testReload() throws Exception {
        final Local folder = this.folder();
        final String bookmark = UUID.randomUUID().toString();
        final TagsCollection collection = new TagsCollection(folder);
        collection.set(bookmark, "/folder/file", new LinkedHashSet<>(Arrays.asList("Red", "Yellow")));
        final TagsCollection reloaded = new TagsCollection(folder);
        assertEquals(new LinkedHashSet<>(Arrays.asList("Red", "Yellow")), reloaded.get(bookmark, "/folder/file"));
        assertTrue(reloaded.get(UUID.randomUUID().toString(), "/folder/file").isEmpty());
    }

    @Test
    public void testMoveFile() throws Exception {
        final Local folder = this.folder();
        final String bookmark = UUID.randomUUID().toString();
        final TagsCollection collection = new TagsCollection(folder);
        collection.set(bookmark, "/file", Collections.singleton("Red"));
        collection.set(bookmark, "/other", Collections.singleton("Blue"));
        collection.move(bookmark, "/file", "/renamed", false);
        assertTrue(collection.get(bookmark, "/file").isEmpty());
        assertEquals(Collections.singleton("Red"), collection.get(bookmark, "/renamed"));
        assertEquals(Collections.singleton("Blue"), collection.get(bookmark, "/other"));
    }

    @Test
    public void testMoveDirectoryWithChildren() throws Exception {
        final Local folder = this.folder();
        final String bookmark = UUID.randomUUID().toString();
        final TagsCollection collection = new TagsCollection(folder);
        collection.set(bookmark, "/a", Collections.singleton("Red"));
        collection.set(bookmark, "/a/b", Collections.singleton("Green"));
        collection.set(bookmark, "/a/b/c", Collections.singleton("Blue"));
        collection.set(bookmark, "/ab", Collections.singleton("Yellow"));
        collection.move(bookmark, "/a", "/x", true);
        assertTrue(collection.get(bookmark, "/a").isEmpty());
        assertTrue(collection.get(bookmark, "/a/b").isEmpty());
        assertEquals(Collections.singleton("Red"), collection.get(bookmark, "/x"));
        assertEquals(Collections.singleton("Green"), collection.get(bookmark, "/x/b"));
        assertEquals(Collections.singleton("Blue"), collection.get(bookmark, "/x/b/c"));
        assertEquals(Collections.singleton("Yellow"), collection.get(bookmark, "/ab"));
    }

    @Test
    public void testDeleteDirectoryWithChildren() throws Exception {
        final Local folder = this.folder();
        final String bookmark = UUID.randomUUID().toString();
        final TagsCollection collection = new TagsCollection(folder);
        collection.set(bookmark, "/a", Collections.singleton("Red"));
        collection.set(bookmark, "/a/b", Collections.singleton("Green"));
        collection.set(bookmark, "/a/b/c", Collections.singleton("Blue"));
        collection.set(bookmark, "/ab", Collections.singleton("Yellow"));
        collection.delete(bookmark, "/a", true);
        assertTrue(collection.get(bookmark, "/a").isEmpty());
        assertTrue(collection.get(bookmark, "/a/b").isEmpty());
        assertTrue(collection.get(bookmark, "/a/b/c").isEmpty());
        assertEquals(Collections.singleton("Yellow"), collection.get(bookmark, "/ab"));
    }

    @Test
    public void testCorruptFile() throws Exception {
        final Local folder = this.folder();
        final String bookmark = UUID.randomUUID().toString();
        final TagsCollection collection = new TagsCollection(folder);
        Files.createDirectories(Paths.get(folder.getAbsolute()));
        final Local file = new Local(folder, String.format("%s.plist", bookmark));
        try (OutputStream out = file.getOutputStream(false)) {
            out.write("not a property list".getBytes(StandardCharsets.UTF_8));
        }
        assertTrue(collection.get(bookmark, "/file").isEmpty());
        try (Stream<java.nio.file.Path> list = Files.list(Paths.get(folder.getAbsolute()))) {
            assertTrue(list.anyMatch(p -> p.getFileName().toString().startsWith(String.format("%s.plist.corrupt-", bookmark))));
        }
        collection.set(bookmark, "/file", Collections.singleton("Red"));
        assertEquals(Collections.singleton("Red"), new TagsCollection(folder).get(bookmark, "/file"));
    }

    @Test
    public void testConcurrentReadWrite() throws Exception {
        final Local folder = this.folder();
        final String bookmark = UUID.randomUUID().toString();
        final TagsCollection collection = new TagsCollection(folder);
        final int threads = 8;
        final int files = 25;
        final CountDownLatch start = new CountDownLatch(1);
        final ExecutorService executor = Executors.newFixedThreadPool(threads);
        final List<Future<?>> futures = new ArrayList<>();
        try {
            for(int i = 0; i < threads; i++) {
                final int thread = i;
                futures.add(executor.submit(() -> {
                    try {
                        start.await();
                        for(int j = 0; j < files; j++) {
                            final String path = String.format("/file-%d", j);
                            collection.set(bookmark, path, Collections.singleton(String.format("Tag-%d", thread)));
                            collection.get(bookmark, path);
                        }
                    }
                    catch(Exception e) {
                        throw new IllegalStateException(e);
                    }
                    return null;
                }));
            }
            start.countDown();
            for(Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        }
        finally {
            executor.shutdown();
            assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS));
        }
        final TagsCollection reloaded = new TagsCollection(folder);
        for(int j = 0; j < files; j++) {
            assertEquals(1, reloaded.get(bookmark, String.format("/file-%d", j)).size());
        }
    }

    @Test(expected = LocalAccessDeniedException.class)
    public void testWriteFailure() throws Exception {
        final Local folder = this.folder();
        try (OutputStream out = folder.getOutputStream(false)) {
            out.write("not a directory".getBytes(StandardCharsets.UTF_8));
        }
        new TagsCollection(folder).set(UUID.randomUUID().toString(), "/file", Collections.singleton("Red"));
    }

    @Test
    public void testRenameMultipleBookmarks() throws Exception {
        final Local folder = this.folder();
        final TagsCollection collection = new TagsCollection(folder);
        final String first = UUID.randomUUID().toString();
        final String second = UUID.randomUUID().toString();
        collection.set(first, "/file", new LinkedHashSet<>(Arrays.asList("Red", "Green")));
        collection.set(second, "/other", Collections.singleton("Red"));
        final TagsCollection unloaded = new TagsCollection(folder);
        unloaded.rename("red", "Blue");
        assertEquals(new LinkedHashSet<>(Arrays.asList("Blue", "Green")), unloaded.get(first, "/file"));
        final TagsCollection reloaded = new TagsCollection(folder);
        assertEquals(new LinkedHashSet<>(Arrays.asList("Blue", "Green")), reloaded.get(first, "/file"));
        assertEquals(Collections.singleton("Blue"), reloaded.get(second, "/other"));
    }

    @Test
    public void testRenameMerges() throws Exception {
        final Local folder = this.folder();
        final TagsCollection collection = new TagsCollection(folder);
        final String bookmark = UUID.randomUUID().toString();
        collection.set(bookmark, "/file", new LinkedHashSet<>(Arrays.asList("Red", "Blue")));
        collection.rename("Red", "Blue");
        assertEquals(Collections.singleton("Blue"), collection.get(bookmark, "/file"));
    }

    @Test
    public void testRemoveFromAllBookmarks() throws Exception {
        final Local folder = this.folder();
        final TagsCollection collection = new TagsCollection(folder);
        final String first = UUID.randomUUID().toString();
        final String second = UUID.randomUUID().toString();
        collection.set(first, "/file", new LinkedHashSet<>(Arrays.asList("Red", "Green")));
        collection.set(second, "/other", Collections.singleton("Red"));
        collection.remove("RED");
        assertTrue(collection.get(first, "/file").equals(Collections.singleton("Green")));
        assertTrue(collection.get(second, "/other").isEmpty());
        final TagsCollection reloaded = new TagsCollection(folder);
        assertTrue(reloaded.get(first, "/file").equals(Collections.singleton("Green")));
        assertTrue(reloaded.get(second, "/other").isEmpty());
    }

    @Test
    public void testRenameSkipsCatalogCorruptAndTemporaryFiles() throws Exception {
        final Local folder = this.folder();
        Files.createDirectories(Paths.get(folder.getAbsolute()));
        final String bookmark = UUID.randomUUID().toString();
        final TagsCollection collection = new TagsCollection(folder);
        collection.set(bookmark, "/file", Collections.singleton("Red"));
        final byte[] catalog = "catalog".getBytes(StandardCharsets.UTF_8);
        final byte[] corrupt = "corrupt".getBytes(StandardCharsets.UTF_8);
        final byte[] temporary = "temporary".getBytes(StandardCharsets.UTF_8);
        final java.nio.file.Path catalogFile = Paths.get(folder.getAbsolute(), "catalog.plist");
        final java.nio.file.Path corruptFile = Paths.get(folder.getAbsolute(), String.format("%s.plist.corrupt-1", UUID.randomUUID()));
        final java.nio.file.Path temporaryFile = Paths.get(folder.getAbsolute(), String.format("%s.plist999.tmp", UUID.randomUUID()));
        Files.write(catalogFile, catalog);
        Files.write(corruptFile, corrupt);
        Files.write(temporaryFile, temporary);
        collection.rename("Red", "Blue");
        assertArrayEquals(catalog, Files.readAllBytes(catalogFile));
        assertArrayEquals(corrupt, Files.readAllBytes(corruptFile));
        assertArrayEquals(temporary, Files.readAllBytes(temporaryFile));
        assertEquals(Collections.singleton("Blue"), new TagsCollection(folder).get(bookmark, "/file"));
    }

    @Test
    public void testRenameIdempotentAfterPartialWrite() throws Exception {
        final Local folder = this.folder();
        final TagsCollection collection = new TagsCollection(folder);
        final String first = UUID.randomUUID().toString();
        final String second = UUID.randomUUID().toString();
        collection.set(first, "/file", Collections.singleton("Beta"));
        collection.set(second, "/file", Collections.singleton("Alpha"));
        final TagCatalog catalog = new TagCatalog(folder, collection);
        catalog.add(new Tag("Alpha", Tag.Color.red));
        catalog.rename("Alpha", "Beta");
        assertEquals(Collections.singleton("Beta"), new TagsCollection(folder).get(first, "/file"));
        assertEquals(Collections.singleton("Beta"), new TagsCollection(folder).get(second, "/file"));
        assertEquals("Beta", catalog.find("Beta").getName());
    }

    @Test
    public void testReadFailureIsNotCorrupt() throws Exception {
        Assume.assumeFalse(System.getProperty("os.name").toLowerCase().contains("windows"));
        final Local folder = this.folder();
        final TagsCollection collection = new TagsCollection(folder);
        final String bookmark = UUID.randomUUID().toString();
        collection.set(bookmark, "/file", Collections.singleton("Red"));
        final java.nio.file.Path file = Paths.get(folder.getAbsolute(), String.format("%s.plist", bookmark));
        final Set<PosixFilePermission> original = Files.getPosixFilePermissions(file);
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("---------"));
        try {
            new TagsCollection(folder).get(bookmark, "/file");
            fail();
        }
        catch(LocalAccessDeniedException e) {
            // Expected
        }
        finally {
            Files.setPosixFilePermissions(file, original);
        }
        assertTrue(Files.exists(file));
        try (Stream<java.nio.file.Path> list = Files.list(Paths.get(folder.getAbsolute()))) {
            assertFalse(list.anyMatch(p -> p.getFileName().toString().contains(".corrupt-")));
        }
        final TagsCollection reloaded = new TagsCollection(folder);
        reloaded.set(bookmark, "/other", Collections.singleton("Blue"));
        assertEquals(Collections.singleton("Red"), reloaded.get(bookmark, "/file"));
        assertEquals(Collections.singleton("Blue"), reloaded.get(bookmark, "/other"));
    }

    @Test
    public void testMoveOverwriteUntaggedSource() throws Exception {
        final Local folder = this.folder();
        final String bookmark = UUID.randomUUID().toString();
        final TagsCollection collection = new TagsCollection(folder);
        collection.set(bookmark, "/target", Collections.singleton("Red"));
        collection.move(bookmark, "/source", "/target", false);
        assertTrue(collection.get(bookmark, "/target").isEmpty());
    }

    @Test
    public void testMoveOverwriteTaggedSource() throws Exception {
        final Local folder = this.folder();
        final String bookmark = UUID.randomUUID().toString();
        final TagsCollection collection = new TagsCollection(folder);
        collection.set(bookmark, "/source", Collections.singleton("Blue"));
        collection.set(bookmark, "/target", Collections.singleton("Red"));
        collection.move(bookmark, "/source", "/target", false);
        assertEquals(Collections.singleton("Blue"), collection.get(bookmark, "/target"));
    }

    @Test
    public void testMoveOverwriteDirectory() throws Exception {
        final Local folder = this.folder();
        final String bookmark = UUID.randomUUID().toString();
        final TagsCollection collection = new TagsCollection(folder);
        collection.set(bookmark, "/a", Collections.singleton("Blue"));
        collection.set(bookmark, "/a/child", Collections.singleton("Yellow"));
        collection.set(bookmark, "/b", Collections.singleton("Red"));
        collection.set(bookmark, "/b/child", Collections.singleton("Green"));
        collection.set(bookmark, "/b/other", Collections.singleton("Purple"));
        collection.move(bookmark, "/a", "/b", true);
        assertEquals(Collections.singleton("Blue"), collection.get(bookmark, "/b"));
        assertEquals(Collections.singleton("Yellow"), collection.get(bookmark, "/b/child"));
        // Only the target path itself is replaced. Descendants not present in source are kept and
        // are cleaned by MoveWorker when a whole directory is overwritten.
        assertEquals(Collections.singleton("Purple"), collection.get(bookmark, "/b/other"));
        assertTrue(collection.get(bookmark, "/a").isEmpty());
    }
}
