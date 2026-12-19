package ch.cyberduck.core.worker;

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

import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.PasswordCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.PathCache;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.features.Find;
import ch.cyberduck.core.features.Move;
import ch.cyberduck.core.features.Tags;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.pool.SessionPool;
import ch.cyberduck.core.shared.DefaultTagsFeature;
import ch.cyberduck.core.tags.TagsCollection;
import ch.cyberduck.core.transfer.TransferStatus;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class MoveWorkerTest {

    @Test
    public void testCompile() throws Exception {
        final Session session = new NullSession(new Host(new TestProtocol())) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Delete.class) {
                    return (T) new Delete() {
                        private final AtomicInteger count = new AtomicInteger();

                        @Override
                        public void delete(final Map<Path, TransferStatus> files, final PasswordCallback prompt, final Callback callback) {
                            for(Path file : files.keySet()) {
                                if(count.get() == 0) {
                                    assertEquals(new Path("/t/d", EnumSet.of(Path.Type.directory)), file);
                                }
                                if(count.get() == 1) {
                                    assertEquals(new Path("/t", EnumSet.of(Path.Type.directory)), file);
                                }
                                count.incrementAndGet();
                            }
                        }
                    };
                }
                if(type == Directory.class) {
                    return (T) new Directory<Void>() {

                        @Override
                        public Path mkdir(final Write<Void> writer, final Path folder, final TransferStatus status) {
                            return folder;
                        }
                    };
                }
                if(type == Move.class) {
                    return (T) new Move() {
                        private final AtomicInteger count = new AtomicInteger();
                        private final PathAttributes attr = new DefaultPathAttributes().setSize(1L);

                        @Override
                        public Path move(final Path file, final Path renamed, final TransferStatus status, final Delete.Callback callback, final ConnectionCallback connectionCallback) {
                            if(count.get() == 0) {
                                assertEquals(new Path("/t/a", EnumSet.of(Path.Type.file)), file);
                                assertEquals(new Path("/t2/a", EnumSet.of(Path.Type.file)), renamed);
                            }
                            if(count.get() == 1) {
                                assertEquals(new Path("/t/d/b", EnumSet.of(Path.Type.file)), file);
                                assertEquals(new Path("/t2/d/b", EnumSet.of(Path.Type.file)), renamed);
                            }
                            if(count.get() == 2) {
                                assertEquals(new Path("/t/d", EnumSet.of(Path.Type.directory)), file);
                                assertEquals(new Path("/t2/d", EnumSet.of(Path.Type.directory)), renamed);
                            }
                            if(count.get() == 3) {
                                assertEquals(new Path("/t", EnumSet.of(Path.Type.directory)), file);
                                assertEquals(new Path("/t2", EnumSet.of(Path.Type.directory)), renamed);
                            }
                            count.incrementAndGet();
                            return renamed.withAttributes(attr);
                        }

                        @Override
                        public boolean isRecursive(final Path source, final Path target) {
                            return false;
                        }

                    };
                }
                return super._getFeature(type);
            }

            @Override
            public AttributedList<Path> list(final Path file, final ListProgressListener listener) {
                if(file.equals(new Path("/t", EnumSet.of(Path.Type.directory)))) {
                    return new AttributedList<>(Arrays.asList(
                            new Path("/t/a", EnumSet.of(Path.Type.file)),
                            new Path("/t/d", EnumSet.of(Path.Type.directory))
                    ));
                }
                if(file.equals(new Path("/t/d", EnumSet.of(Path.Type.directory)))) {
                    return new AttributedList<>(Collections.singletonList(
                            new Path("/t/d/b", EnumSet.of(Path.Type.file))
                    ));
                }
                if(file.equals(new Path("/", EnumSet.of(Path.Type.directory)))) {
                    return AttributedList.emptyList();
                }
                if(file.equals(new Path("/t2", EnumSet.of(Path.Type.directory)))) {
                    return AttributedList.emptyList();
                }
                if(file.equals(new Path("/t2/d", EnumSet.of(Path.Type.directory)))) {
                    return AttributedList.emptyList();
                }
                fail();
                return null;
            }
        };
        final MoveWorker worker = new MoveWorker(
                Collections.singletonMap(new Path("/t", EnumSet.of(Path.Type.directory)), new Path("/t2", EnumSet.of(Path.Type.directory))),
                new SessionPool.SingleSessionPool(session), PathCache.empty(), ProgressListener.noop, LoginCallback.noop);
        final Collection<Path> targets = worker.run(session).values();
        assertEquals(4, targets.size());
        assertTrue(targets.contains(new Path("/t2", EnumSet.of(Path.Type.directory))));
        assertTrue(targets.contains(new Path("/t2/a", EnumSet.of(Path.Type.file))));
        assertTrue(targets.contains(new Path("/t2/d", EnumSet.of(Path.Type.directory))));
        assertTrue(targets.contains(new Path("/t2/d/b", EnumSet.of(Path.Type.file))));
    }

    @Test
    public void testTagsMovedPerFileOnPartialFailure() throws Exception {
        final Host host = new Host(new TestProtocol());
        final Local folder = new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
        final TagsCollection collection = new TagsCollection(folder);
        final Path directory = new Path("/t", EnumSet.of(Path.Type.directory));
        final Path first = new Path("/t/child1", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setModificationDate(1L));
        final Path second = new Path("/t/child2", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setModificationDate(2L));
        collection.set(host.getUuid(), directory.getAbsolute(), Collections.singleton("Directory"));
        collection.set(host.getUuid(), first.getAbsolute(), Collections.singleton("First"));
        collection.set(host.getUuid(), second.getAbsolute(), Collections.singleton("Second"));
        final Session session = new NullSession(host) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Move.class) {
                    return (T) new Move() {
                        @Override
                        public Path move(final Path file, final Path renamed, final TransferStatus status, final Delete.Callback callback, final ConnectionCallback connectionCallback) throws AccessDeniedException {
                            if(file.equals(second)) {
                                throw new AccessDeniedException(file.getAbsolute());
                            }
                            return renamed.withAttributes(new DefaultPathAttributes().setSize(1L));
                        }

                        @Override
                        public boolean isRecursive(final Path source, final Path target) {
                            return false;
                        }
                    };
                }
                if(type == Directory.class) {
                    return (T) new Directory<Void>() {
                        @Override
                        public Path mkdir(final Write<Void> writer, final Path folder, final TransferStatus status) {
                            return folder;
                        }
                    };
                }
                if(type == Delete.class) {
                    return (T) new Delete() {
                        @Override
                        public void delete(final Map<Path, TransferStatus> files, final PasswordCallback prompt, final Callback callback) {
                            //
                        }
                    };
                }
                if(type == Tags.class) {
                    return (T) new DefaultTagsFeature(this, collection);
                }
                return super._getFeature(type);
            }

            @Override
            public AttributedList<Path> list(final Path file, final ListProgressListener listener) {
                if(file.equals(directory)) {
                    return new AttributedList<>(Arrays.asList(first, second));
                }
                return AttributedList.emptyList();
            }
        };
        try {
            new MoveWorker(Collections.singletonMap(directory, new Path("/t2", EnumSet.of(Path.Type.directory))),
                    new SessionPool.SingleSessionPool(session), PathCache.empty(), ProgressListener.noop, LoginCallback.noop).run(session);
            fail();
        }
        catch(AccessDeniedException e) {
            // Expected
        }
        assertEquals(Collections.singleton("First"), collection.get(host.getUuid(), "/t2/child1"));
        assertEquals(Collections.singleton("Second"), collection.get(host.getUuid(), "/t/child2"));
        assertEquals(Collections.singleton("Directory"), collection.get(host.getUuid(), "/t"));
    }

    @Test
    public void testTagsNotDeletedForCrossHostMove() throws Exception {
        final Host sourceHost = new Host(new TestProtocol());
        final Host targetHost = new Host(new TestProtocol());
        final Local folder = new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
        final TagsCollection collection = new TagsCollection(folder);
        final Path source = new Path("/t", EnumSet.of(Path.Type.directory));
        final Path target = new Path("/t2", EnumSet.of(Path.Type.directory));
        collection.set(sourceHost.getUuid(), target.getAbsolute(), Collections.singleton("Target"));
        final Session session = new NullSession(sourceHost) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Move.class) {
                    return (T) new Move() {
                        @Override
                        public Path move(final Path file, final Path renamed, final TransferStatus status, final Delete.Callback callback, final ConnectionCallback connectionCallback) {
                            return renamed.withAttributes(new DefaultPathAttributes().setSize(1L));
                        }

                        @Override
                        public boolean isRecursive(final Path source, final Path target) {
                            return true;
                        }
                    };
                }
                if(type == Tags.class) {
                    return (T) new DefaultTagsFeature(this, collection);
                }
                return super._getFeature(type);
            }

            @Override
            public AttributedList<Path> list(final Path file, final ListProgressListener listener) {
                if(file.isRoot()) {
                    return new AttributedList<>(Collections.singletonList(source));
                }
                return AttributedList.emptyList();
            }
        };
        final Session destination = new NullSession(targetHost) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Find.class) {
                    return (T) new Find() {
                        @Override
                        public boolean find(final Path file, final ListProgressListener listener) {
                            return file.equals(target);
                        }
                    };
                }
                return super._getFeature(type);
            }

            @Override
            public AttributedList<Path> list(final Path file, final ListProgressListener listener) {
                if(file.isRoot()) {
                    return new AttributedList<>(Collections.singletonList(target));
                }
                return AttributedList.emptyList();
            }
        };
        new MoveWorker(Collections.singletonMap(source, target),
                new SessionPool.SingleSessionPool(destination), PathCache.empty(), ProgressListener.noop, LoginCallback.noop).run(session);
        assertEquals(Collections.singleton("Target"), collection.get(sourceHost.getUuid(), target.getAbsolute()));
    }

    @Test
    public void testTagsMovedForNonRecursiveDirectory() throws Exception {
        final Host host = new Host(new TestProtocol());
        final Local folder = new Local(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString());
        final TagsCollection collection = new TagsCollection(folder);
        final Path directory = new Path("/t", EnumSet.of(Path.Type.directory));
        final Path first = new Path("/t/child1", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setModificationDate(1L));
        final Path second = new Path("/t/child2", EnumSet.of(Path.Type.file), new DefaultPathAttributes().setModificationDate(2L));
        collection.set(host.getUuid(), directory.getAbsolute(), Collections.singleton("Directory"));
        collection.set(host.getUuid(), first.getAbsolute(), Collections.singleton("First"));
        collection.set(host.getUuid(), second.getAbsolute(), Collections.singleton("Second"));
        final Session session = new NullSession(host) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Move.class) {
                    return (T) new Move() {
                        @Override
                        public Path move(final Path file, final Path renamed, final TransferStatus status, final Delete.Callback callback, final ConnectionCallback connectionCallback) {
                            return renamed.withAttributes(new DefaultPathAttributes().setSize(1L));
                        }

                        @Override
                        public boolean isRecursive(final Path source, final Path target) {
                            return false;
                        }
                    };
                }
                if(type == Directory.class) {
                    return (T) new Directory<Void>() {
                        @Override
                        public Path mkdir(final Write<Void> writer, final Path folder, final TransferStatus status) {
                            return folder;
                        }
                    };
                }
                if(type == Delete.class) {
                    return (T) new Delete() {
                        @Override
                        public void delete(final Map<Path, TransferStatus> files, final PasswordCallback prompt, final Callback callback) {
                            //
                        }
                    };
                }
                if(type == Tags.class) {
                    return (T) new DefaultTagsFeature(this, collection);
                }
                return super._getFeature(type);
            }

            @Override
            public AttributedList<Path> list(final Path file, final ListProgressListener listener) {
                if(file.equals(directory)) {
                    return new AttributedList<>(Arrays.asList(first, second));
                }
                return AttributedList.emptyList();
            }
        };
        new MoveWorker(Collections.singletonMap(directory, new Path("/t2", EnumSet.of(Path.Type.directory))),
                new SessionPool.SingleSessionPool(session), PathCache.empty(), ProgressListener.noop, LoginCallback.noop).run(session);
        assertEquals(Collections.singleton("Directory"), collection.get(host.getUuid(), "/t2"));
        assertEquals(Collections.singleton("First"), collection.get(host.getUuid(), "/t2/child1"));
        assertEquals(Collections.singleton("Second"), collection.get(host.getUuid(), "/t2/child2"));
        assertTrue(collection.get(host.getUuid(), "/t").isEmpty());
        assertTrue(collection.get(host.getUuid(), "/t/child1").isEmpty());
        assertTrue(collection.get(host.getUuid(), "/t/child2").isEmpty());
    }
}
