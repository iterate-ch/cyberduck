package ch.cyberduck.core.worker;

import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.ListService;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.features.Metadata;
import ch.cyberduck.core.transfer.TransferStatus;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.*;

public class WriteMetadataWorkerTest {

    @Test
    public void testRunEmpty() throws Exception {
        final List<Path> files = new ArrayList<>();
        WriteMetadataWorker worker = new WriteMetadataWorker(files, Collections.emptyMap(), false, ProgressListener.noop) {
            @Override
            public void cleanup(final Boolean result) {
                fail();
            }
        };
        worker.run(new NullSession(new Host(new TestProtocol())) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Metadata.class) {
                    return (T) new Metadata() {
                        @Override
                        public Map<String, String> getDefault(final Path file) {
                            return Collections.emptyMap();
                        }

                        @Override
                        public Map<String, String> getMetadata(final Path file) {
                            fail();
                            return null;
                        }

                        @Override
                        public void setMetadata(final Path file, final TransferStatus status) {
                            fail();
                        }
                    };
                }
                return super._getFeature(type);
            }
        });
    }

    @Test
    public void testRunEqual() throws Exception {
        final List<Path> files = new ArrayList<>();
        final Path p = new Path("a", EnumSet.of(Path.Type.file));
        final Map<String, String> previous = new HashMap<>();
        previous.put("key", "v1");
        p.attributes().setMetadata(previous);
        files.add(p);
        final Map<String, String> updated = new HashMap<>();
        updated.put("key", "v1");

        WriteMetadataWorker worker = new WriteMetadataWorker(files, updated, false, ProgressListener.noop) {
            @Override
            public void cleanup(final Boolean map) {
                fail();
            }
        };
        worker.run(new NullSession(new Host(new TestProtocol())) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Metadata.class) {
                    return (T) new Metadata() {
                        @Override
                        public Map<String, String> getDefault(final Path file) {
                            return Collections.emptyMap();
                        }

                        @Override
                        public Map<String, String> getMetadata(final Path file) {
                            throw new UnsupportedOperationException();
                        }

                        @Override
                        public void setMetadata(final Path file, final TransferStatus status) {
                            fail();
                        }
                    };
                }
                return super._getFeature(type);
            }
        });
    }

    @Test
    public void testRunUpdated() throws Exception {
        final List<Path> files = new ArrayList<>();
        final Path p = new Path("a", EnumSet.of(Path.Type.file));
        files.add(p);
        final Map<String, String> previous = new HashMap<>();
        previous.put("nullified", "hash");
        previous.put("key", "v1");
        p.attributes().setMetadata(previous);
        final Map<String, String> updated = new HashMap<>();
        updated.put("nullified", null);
        updated.put("key", "v2");

        WriteMetadataWorker worker = new WriteMetadataWorker(files, updated, false, ProgressListener.noop) {
            @Override
            public void cleanup(final Boolean map) {
                fail();
            }
        };
        final AtomicBoolean call = new AtomicBoolean();
        worker.run(new NullSession(new Host(new TestProtocol())) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Metadata.class) {
                    return (T) new Metadata() {
                        @Override
                        public Map<String, String> getDefault(final Path file) {
                            return Collections.emptyMap();
                        }

                        @Override
                        public Map<String, String> getMetadata(final Path file) {
                            throw new UnsupportedOperationException();
                        }

                        @Override
                        public void setMetadata(final Path file, final TransferStatus status) {
                            assertTrue(status.getMetadata().containsKey("nullified"));
                            assertTrue(status.getMetadata().containsKey("key"));
                            assertEquals("v2", status.getMetadata().get("key"));
                            assertEquals("hash", status.getMetadata().get("nullified"));
                            call.set(true);
                        }
                    };
                }
                return super._getFeature(type);
            }
        });
        assertTrue(call.get());
    }

    @Test
    public void testRunAdd() throws Exception {
        final List<Path> files = new ArrayList<>();
        final Path p = new Path("a", EnumSet.of(Path.Type.file));
        files.add(p);
        final Map<String, String> previous = new HashMap<>();
        previous.put("k1", "v1");
        p.attributes().setMetadata(previous);
        final Map<String, String> updated = new HashMap<>();
        updated.put("k1", "v1");
        updated.put("k2", "v2");

        WriteMetadataWorker worker = new WriteMetadataWorker(files, updated, false, ProgressListener.noop) {
            @Override
            public void cleanup(final Boolean map) {
                fail();
            }
        };
        final AtomicBoolean call = new AtomicBoolean();
        worker.run(new NullSession(new Host(new TestProtocol())) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Metadata.class) {
                    return (T) new Metadata() {
                        @Override
                        public Map<String, String> getDefault(final Path file) {
                            return Collections.emptyMap();
                        }

                        @Override
                        public Map<String, String> getMetadata(final Path file) {
                            throw new UnsupportedOperationException();
                        }

                        @Override
                        public void setMetadata(final Path file, final TransferStatus status) {
                            assertTrue(status.getMetadata().containsKey("k1"));
                            assertTrue(status.getMetadata().containsKey("k2"));
                            assertEquals("v1", status.getMetadata().get("k1"));
                            assertEquals("v2", status.getMetadata().get("k2"));
                            call.set(true);
                        }
                    };
                }
                return super._getFeature(type);
            }
        });
        assertTrue(call.get());
    }

    @Test
    public void testRunResponseWithoutMetadata() throws Exception {
        final Path p = new Path("a", EnumSet.of(Path.Type.file));
        p.attributes().setMetadata(Collections.singletonMap("k1", "v1"));
        new WriteMetadataWorker(Collections.singletonList(p), Collections.emptyMap(), false, ProgressListener.noop).run(new NullSession(new Host(new TestProtocol())) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Metadata.class) {
                    return (T) new Metadata() {
                        @Override
                        public Map<String, String> getDefault(final Path file) {
                            return Collections.emptyMap();
                        }

                        @Override
                        public Map<String, String> getMetadata(final Path file) {
                            throw new UnsupportedOperationException();
                        }

                        @Override
                        public void setMetadata(final Path file, final TransferStatus status) {
                            // Response with attributes but no metadata
                            status.setResponse(new DefaultPathAttributes().setVersionId("v"));
                        }
                    };
                }
                return super._getFeature(type);
            }
        });
        assertEquals("v", p.attributes().getVersionId());
        // Removal of all entries applied
        assertTrue(p.attributes().getMetadata().isEmpty());
        assertNotSame(Metadata.EMPTY, p.attributes().getMetadata());
    }

    @Test
    public void testRunDifferent() throws Exception {
        final PathAttributes attributesA = new
                DefaultPathAttributes();
        {
            final Map<String, String> map = new HashMap<>();
            map.put("equal", "equal");
            map.put("different", "diff1");
            map.put("unique", "unique");
            attributesA.setMetadata(map);
        }
        final PathAttributes attributesB = new DefaultPathAttributes();
        {
            final Map<String, String> map = new HashMap<>();
            map.put("equal", "equal");
            map.put("different", "diff2");
            attributesB.setMetadata(map);
        }
        final List<Path> files = Arrays.asList(
            new Path("a", EnumSet.of(Path.Type.file),
                attributesA),
            new Path("b", EnumSet.of(Path.Type.file),
                attributesB));

        final Map<String, String> updated = new HashMap<>();
        updated.put("equal", "equal-changed");
        updated.put("unique", null);
        updated.put("different", null);

        WriteMetadataWorker worker = new WriteMetadataWorker(files, updated, false, ProgressListener.noop) {
            @Override
            public void cleanup(final Boolean map) {
                fail();
            }
        };
        final AtomicBoolean call = new AtomicBoolean();
        worker.run(new NullSession(new Host(new TestProtocol())) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Metadata.class) {
                    return (T) new Metadata() {
                        @Override
                        public Map<String, String> getDefault(final Path file) {
                            return Collections.emptyMap();
                        }

                        @Override
                        public Map<String, String> getMetadata(final Path file) {
                            throw new UnsupportedOperationException();
                        }

                        @Override
                        public void setMetadata(final Path file, final TransferStatus status) {
                            assertTrue(status.getMetadata().containsKey("equal"));
                            assertTrue(status.getMetadata().containsKey("different"));
                            assertEquals("equal-changed", status.getMetadata().get("equal"));

                            switch(file.getName()) {
                                case "a":
                                    assertTrue(status.getMetadata().containsKey("unique"));

                                    assertEquals("diff1", status.getMetadata().get("different"));
                                    assertEquals("unique", status.getMetadata().get("unique"));
                                    break;
                                case "b":
                                    assertFalse(status.getMetadata().containsKey("unique"));

                                    assertEquals("diff2", status.getMetadata().get("different"));
                                    break;
                                default:
                                    fail();
                                    break;
                            }
                            call.set(true);
                        }
                    };
                }
                return super._getFeature(type);
            }
        });
        assertTrue(call.get());
    }

    @Test
    public void testRunRecursiveNullValue() throws Exception {
        final Path folder = new Path("/f", EnumSet.of(Path.Type.directory));
        {
            final Map<String, String> map = new HashMap<>();
            map.put("equal", "equal");
            map.put("different", "folder");
            folder.attributes().setMetadata(map);
        }
        // Child with metadata included in listing
        final Path listed = new Path(folder, "listed", EnumSet.of(Path.Type.file));
        {
            final Map<String, String> map = new HashMap<>();
            map.put("equal", "equal");
            map.put("different", "listed");
            listed.attributes().setMetadata(map);
        }
        // Child without metadata in listing such as for S3 and Swift
        final Path unlisted = new Path(folder, "unlisted", EnumSet.of(Path.Type.file));
        final Map<String, String> updated = new HashMap<>();
        updated.put("equal", "equal-changed");
        updated.put("different", null);
        final Map<String, Map<String, String>> written = new HashMap<>();
        new WriteMetadataWorker(Collections.singletonList(folder), updated, true, ProgressListener.noop).run(new NullSession(new Host(new TestProtocol())) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Metadata.class) {
                    return (T) new Metadata() {
                        @Override
                        public Map<String, String> getDefault(final Path file) {
                            return Collections.emptyMap();
                        }

                        @Override
                        public Map<String, String> getMetadata(final Path file) {
                            // Only read for file with metadata not retrieved
                            assertEquals(unlisted, file);
                            final Map<String, String> map = new HashMap<>();
                            map.put("equal", "equal");
                            map.put("different", "unlisted");
                            return map;
                        }

                        @Override
                        public void setMetadata(final Path file, final TransferStatus status) {
                            written.put(file.getName(), status.getMetadata());
                        }
                    };
                }
                if(type == ListService.class) {
                    return (T) (ListService) (directory, listener) -> new AttributedList<>(Arrays.asList(listed, unlisted));
                }
                return super._getFeature(type);
            }
        });
        {
            final Map<String, String> expected = new HashMap<>();
            expected.put("equal", "equal-changed");
            expected.put("different", "folder");
            assertEquals(expected, written.get("f"));
        }
        {
            // Own value kept for key with null value
            final Map<String, String> expected = new HashMap<>();
            expected.put("equal", "equal-changed");
            expected.put("different", "listed");
            assertEquals(expected, written.get("listed"));
        }
        {
            // Own value read from server kept for key with null value when metadata not retrieved in listing
            final Map<String, String> expected = new HashMap<>();
            expected.put("equal", "equal-changed");
            expected.put("different", "unlisted");
            assertEquals(expected, written.get("unlisted"));
        }
    }

    @Test
    public void testRunSkippedEntryWithoutResponse() throws Exception {
        final Path p = new Path("a", EnumSet.of(Path.Type.file));
        p.attributes().setMetadata(new HashMap<>());
        final Map<String, String> updated = new HashMap<>();
        updated.put("small", "v");
        updated.put("large", "vvvvvvvvvv");
        final WriteMetadataWorker worker = new WriteMetadataWorker(Collections.singletonList(p), updated, false, ProgressListener.noop);
        assertTrue(worker.run(this.session(new PathAttributes[]{PathAttributes.EMPTY})));
        // Only metadata written by feature is set on file
        assertEquals(Collections.singletonMap("small", "v"), p.attributes().getMetadata());
    }

    @Test
    public void testRunSkippedEntryWithResponseWithoutMetadata() throws Exception {
        final Path p = new Path("a", EnumSet.of(Path.Type.file));
        p.attributes().setMetadata(new HashMap<>());
        final Map<String, String> updated = new HashMap<>();
        updated.put("small", "v");
        updated.put("large", "vvvvvvvvvv");
        final WriteMetadataWorker worker = new WriteMetadataWorker(Collections.singletonList(p), updated, false, ProgressListener.noop);
        assertTrue(worker.run(this.session(new PathAttributes[]{new DefaultPathAttributes().setVersionId("v2")})));
        assertEquals("v2", p.attributes().getVersionId());
        assertEquals(Collections.singletonMap("small", "v"), p.attributes().getMetadata());
    }

    /**
     * @param response Response set by feature
     * @return Session with metadata feature skipping entries with values larger than 1 byte
     */
    private NullSession session(final PathAttributes[] response) {
        return new NullSession(new Host(new TestProtocol())) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Metadata.class) {
                    return (T) new Metadata() {
                        @Override
                        public Map<String, String> getDefault(final Path file) {
                            return Collections.emptyMap();
                        }

                        @Override
                        public Map<String, String> getMetadata(final Path file) {
                            throw new UnsupportedOperationException();
                        }

                        @Override
                        public void setMetadata(final Path file, final TransferStatus status) {
                            final Map<String, String> written = new HashMap<>(status.getMetadata());
                            written.values().removeIf(value -> value.length() > 1);
                            status.setMetadata(written);
                            status.setResponse(response[0]);
                        }
                    };
                }
                return super._getFeature(type);
            }
        };
    }
}
