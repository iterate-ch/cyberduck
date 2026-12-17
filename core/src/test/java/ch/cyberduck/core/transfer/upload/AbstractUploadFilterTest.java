package ch.cyberduck.core.transfer.upload;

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


import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.NullLocal;
import ch.cyberduck.core.NullSession;
import ch.cyberduck.core.NullWriteFeature;
import ch.cyberduck.core.PasswordCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.VersioningConfiguration;
import ch.cyberduck.core.exception.ChecksumException;
import ch.cyberduck.core.features.AttributesFinder;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Find;
import ch.cyberduck.core.features.Metadata;
import ch.cyberduck.core.features.Move;
import ch.cyberduck.core.features.Upload;
import ch.cyberduck.core.features.Versioning;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.io.HashAlgorithm;
import ch.cyberduck.core.shared.DefaultUploadFeature;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.transfer.symlink.DisabledUploadSymlinkResolver;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class AbstractUploadFilterTest {

    private static final Checksum MD5 = new Checksum(HashAlgorithm.md5, "d41d8cd98f00b204e9800998ecf8427e");
    private static final Checksum MD5_OTHER = new Checksum(HashAlgorithm.md5, "d41d8cd98f00b204e9800998ecf8427f");
    private static final Checksum SHA1 = new Checksum(HashAlgorithm.sha1, "da39a3ee5e6b4b0d3255bfef95601890afd80709");

    private final Host host = new Host(new TestProtocol());
    private final Path file = new Path("/f", EnumSet.of(Path.Type.file));

    private OverwriteFilter filter(final boolean checksum, final Upload.Flags... flags) {
        return new OverwriteFilter(new DisabledUploadSymlinkResolver(), new NullSession(host) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Upload.class) {
                    return (T) new DefaultUploadFeature<>(flags.length == 0 ? EnumSet.noneOf(Upload.Flags.class) : EnumSet.copyOf(Arrays.asList(flags)), HashAlgorithm.md5);
                }
                if(type == Write.class) {
                    return (T) new NullWriteFeature();
                }
                return super._getFeature(type);
            }
        }, new UploadFilterOptions(host).withChecksum(checksum));
    }

    /**
     * Checksum calculated while streaming
     */
    private TransferStatus streamed(final Checksum digest, final Checksum response) {
        return new TransferStatus().setVerify(digest.algorithm).setDigest(digest)
                .setResponse(new DefaultPathAttributes().setChecksum(response)).setComplete();
    }

    /**
     * Checksum calculated prior to the transfer
     */
    private TransferStatus precalculated(final Checksum checksum, final Checksum response) {
        return new TransferStatus().setChecksum(checksum)
                .setResponse(new DefaultPathAttributes().setChecksum(response)).setComplete();
    }

    private void assertMismatch(final TransferStatus status) throws Exception {
        try {
            this.filter(true).complete(file, new NullLocal("f"), status, ProgressListener.noop);
            fail();
        }
        catch(ChecksumException e) {
            assertEquals("Upload f failed", e.getMessage());
            assertEquals("Mismatch between MD5 hash d41d8cd98f00b204e9800998ecf8427e of transferred data and checksum d41d8cd98f00b204e9800998ecf8427f returned by the server.", e.getDetail());
        }
    }

    @Test
    public void testDigestMatch() throws Exception {
        this.filter(true).complete(file, new NullLocal("f"), this.streamed(MD5, MD5), ProgressListener.noop);
    }

    @Test
    public void testDigestMismatch() throws Exception {
        this.assertMismatch(this.streamed(MD5, MD5_OTHER));
    }

    @Test
    public void testDigestDifferentAlgorithm() throws Exception {
        this.filter(true).complete(file, new NullLocal("f"), this.streamed(MD5, SHA1), ProgressListener.noop);
    }

    @Test
    public void testDigestMissingChecksumInResponse() throws Exception {
        this.filter(true).complete(file, new NullLocal("f"), this.streamed(MD5, Checksum.NONE), ProgressListener.noop);
    }

    @Test
    public void testDigestNotCalculated() throws Exception {
        this.filter(true).complete(file, new NullLocal("f"), this.streamed(Checksum.NONE, MD5), ProgressListener.noop);
    }

    @Test
    public void testPrecalculatedMatch() throws Exception {
        this.filter(true, Upload.Flags.checksumOptional).complete(file, new NullLocal("f"), this.precalculated(MD5, MD5), ProgressListener.noop);
    }

    @Test
    public void testPrecalculatedMismatch() throws Exception {
        this.assertMismatch(this.precalculated(MD5, MD5_OTHER));
    }

    @Test
    public void testPrecalculatedDifferentAlgorithm() throws Exception {
        this.filter(true, Upload.Flags.checksumOptional).complete(file, new NullLocal("f"), this.precalculated(MD5, SHA1), ProgressListener.noop);
    }

    @Test
    public void testPrecalculatedMissingChecksumInResponse() throws Exception {
        this.filter(true, Upload.Flags.checksumOptional).complete(file, new NullLocal("f"), this.precalculated(MD5, Checksum.NONE), ProgressListener.noop);
    }

    @Test
    public void testPrecalculatedNotCalculated() throws Exception {
        this.filter(true, Upload.Flags.checksumOptional).complete(file, new NullLocal("f"), this.precalculated(Checksum.NONE, MD5), ProgressListener.noop);
    }

    @Test
    public void testDigestIgnoredWithoutVerify() throws Exception {
        // Checksum calculated prior to the transfer is verified when not calculated while streaming
        this.filter(true, Upload.Flags.checksumOptional).complete(file, new NullLocal("f"), new TransferStatus().setDigest(MD5_OTHER).setChecksum(MD5)
                .setResponse(new DefaultPathAttributes().setChecksum(MD5)).setComplete(), ProgressListener.noop);
    }

    @Test
    public void testChecksumIgnoredWithVerify() throws Exception {
        // Checksum calculated while streaming is verified
        this.filter(true).complete(file, new NullLocal("f"), new TransferStatus().setVerify(HashAlgorithm.md5).setDigest(MD5).setChecksum(MD5_OTHER)
                .setResponse(new DefaultPathAttributes().setChecksum(MD5)).setComplete(), ProgressListener.noop);
    }

    @Test
    public void testNotComplete() throws Exception {
        this.filter(true).complete(file, new NullLocal("f"), new TransferStatus().setVerify(HashAlgorithm.md5).setDigest(MD5)
                .setResponse(new DefaultPathAttributes().setChecksum(MD5_OTHER)), ProgressListener.noop);
    }

    @Test
    public void testMismatchVerificationDisabled() throws Exception {
        this.filter(false).complete(file, new NullLocal("f"), this.streamed(MD5, MD5_OTHER), ProgressListener.noop);
        this.filter(false, Upload.Flags.checksumOptional).complete(file, new NullLocal("f"), this.precalculated(MD5, MD5_OTHER), ProgressListener.noop);
    }

    @Test
    public void testPrepareNothingWithoutFlags() throws Exception {
        final TransferStatus status = this.filter(true).prepare(file, new NullLocal("f"), new TransferStatus(), ProgressListener.noop);
        assertFalse(status.isVerify());
        assertEquals(Checksum.NONE, status.getChecksum());
    }

    @Test
    public void testPrepareVerifyWithChecksumResponse() throws Exception {
        final TransferStatus status = this.filter(true, Upload.Flags.checksumResponse).prepare(file, new NullLocal("f"), new TransferStatus(), ProgressListener.noop);
        assertTrue(status.isVerify());
        assertEquals(Checksum.NONE, status.getChecksum());
    }

    @Test
    public void testPrepareChecksumOptional() throws Exception {
        final TransferStatus status = this.filter(true, Upload.Flags.checksumOptional).prepare(file, new NullLocal("f"), new TransferStatus(), ProgressListener.noop);
        assertFalse(status.isVerify());
        assertEquals(HashAlgorithm.md5, status.getChecksum().algorithm);
    }

    @Test
    public void testPrepareChecksumOptionalAndResponse() throws Exception {
        // Calculated prior to the transfer and not while streaming
        final TransferStatus status = this.filter(true, Upload.Flags.checksumOptional, Upload.Flags.checksumResponse).prepare(file, new NullLocal("f"), new TransferStatus(), ProgressListener.noop);
        assertFalse(status.isVerify());
        assertEquals(HashAlgorithm.md5, status.getChecksum().algorithm);
    }

    @Test
    public void testPrepareChecksumRequired() throws Exception {
        // Calculated regardless of the preference
        for(boolean preference : new boolean[]{true, false}) {
            final TransferStatus status = this.filter(preference, Upload.Flags.checksumRequired).prepare(file, new NullLocal("f"), new TransferStatus(), ProgressListener.noop);
            assertFalse(status.isVerify());
            assertEquals(HashAlgorithm.md5, status.getChecksum().algorithm);
        }
    }

    @Test
    public void testPrepareDisabled() throws Exception {
        for(Upload.Flags flag : new Upload.Flags[]{Upload.Flags.checksumOptional, Upload.Flags.checksumResponse}) {
            final TransferStatus status = this.filter(false, flag).prepare(file, new NullLocal("f"), new TransferStatus(), ProgressListener.noop);
            assertFalse(status.isVerify());
            assertEquals(Checksum.NONE, status.getChecksum());
        }
    }

    @Test
    public void testPrepareDirectory() throws Exception {
        for(Upload.Flags flag : new Upload.Flags[]{Upload.Flags.checksumRequired, Upload.Flags.checksumOptional, Upload.Flags.checksumResponse}) {
            final TransferStatus status = this.filter(true, flag).prepare(new Path("/d", EnumSet.of(Path.Type.directory)), new NullLocal("d"), new TransferStatus(), ProgressListener.noop);
            assertFalse(status.isVerify());
            assertEquals(Checksum.NONE, status.getChecksum());
        }
    }

    /**
     * @param written Metadata written with additional request or null if not written
     * @param server  Metadata of existing file returned by metadata feature
     */
    private OverwriteFilter metadata(final AtomicReference<Map<String, String>> written, final Map<String, String> server, final Write.Flags... flags) {
        final NullSession session = new NullSession(host) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Write.class) {
                    return (T) new NullWriteFeature() {
                        @Override
                        public EnumSet<Flags> features(final Path file) {
                            return flags.length == 0 ? EnumSet.noneOf(Flags.class) : EnumSet.copyOf(Arrays.asList(flags));
                        }
                    };
                }
                if(type == Metadata.class) {
                    return (T) new Metadata() {
                        @Override
                        public Map<String, String> getDefault(final Path file) {
                            return Metadata.EMPTY;
                        }

                        @Override
                        public Map<String, String> getMetadata(final Path file) {
                            return server;
                        }

                        @Override
                        public void setMetadata(final Path file, final TransferStatus status) {
                            written.set(status.getMetadata());
                        }
                    };
                }
                return super._getFeature(type);
            }
        };
        return new OverwriteFilter(new DisabledUploadSymlinkResolver(), session, new Find() {
            @Override
            public boolean find(final Path file, final ListProgressListener listener) {
                return true;
            }
        }, new AttributesFinder() {
            @Override
            public PathAttributes find(final Path file, final ListProgressListener listener) {
                // Metadata not retrieved
                return new DefaultPathAttributes();
            }
        }, new UploadFilterOptions(host));
    }

    private TransferStatus existing(final Map<String, String> server, final Map<String, String> metadata) {
        return new TransferStatus().setExists(true).setRemote(new DefaultPathAttributes().setMetadata(server))
                .setMetadata(metadata).setComplete();
    }

    @Test
    public void testCompleteSetMetadata() throws Exception {
        final AtomicReference<Map<String, String>> written = new AtomicReference<>();
        this.metadata(written, Collections.emptyMap()).complete(file, new NullLocal("f"),
                new TransferStatus().setMetadata(Collections.singletonMap("k", "v")).setComplete(), ProgressListener.noop);
        assertEquals(Collections.singletonMap("k", "v"), written.get());
    }

    @Test
    public void testCompleteMetadataSetByWrite() throws Exception {
        final AtomicReference<Map<String, String>> written = new AtomicReference<>();
        this.metadata(written, Collections.emptyMap(), Write.Flags.metadata).complete(file, new NullLocal("f"),
                new TransferStatus().setMetadata(Collections.singletonMap("k", "v")).setComplete(), ProgressListener.noop);
        assertNull(written.get());
    }

    @Test
    public void testCompleteSkipMetadataNotRetrieved() throws Exception {
        final AtomicReference<Map<String, String>> written = new AtomicReference<>();
        this.metadata(written, Collections.emptyMap()).complete(file, new NullLocal("f"),
                new TransferStatus().setMetadata(Metadata.EMPTY).setComplete(), ProgressListener.noop);
        assertNull(written.get());
    }

    @Test
    public void testCompleteSkipUnchangedMetadata() throws Exception {
        final AtomicReference<Map<String, String>> written = new AtomicReference<>();
        this.metadata(written, Collections.emptyMap()).complete(file, new NullLocal("f"),
                this.existing(Collections.singletonMap("k", "v"), Collections.singletonMap("k", "v")), ProgressListener.noop);
        assertNull(written.get());
    }

    @Test
    public void testCompleteSkipUnchangedEmptyMetadata() throws Exception {
        final AtomicReference<Map<String, String>> written = new AtomicReference<>();
        // Existing file without metadata on server
        this.metadata(written, Collections.emptyMap()).complete(file, new NullLocal("f"),
                this.existing(Collections.emptyMap(), Collections.emptyMap()), ProgressListener.noop);
        assertNull(written.get());
    }

    @Test
    public void testCompleteSetChangedMetadata() throws Exception {
        final AtomicReference<Map<String, String>> written = new AtomicReference<>();
        this.metadata(written, Collections.emptyMap()).complete(file, new NullLocal("f"),
                this.existing(Collections.singletonMap("k", "v"), Collections.singletonMap("k", "w")), ProgressListener.noop);
        assertEquals(Collections.singletonMap("k", "w"), written.get());
    }

    @Test
    public void testCompleteRemoveAllMetadata() throws Exception {
        final AtomicReference<Map<String, String>> written = new AtomicReference<>();
        this.metadata(written, Collections.emptyMap()).complete(file, new NullLocal("f"),
                this.existing(Collections.singletonMap("k", "v"), Collections.emptyMap()), ProgressListener.noop);
        assertEquals(Collections.emptyMap(), written.get());
    }

    @Test
    public void testCompleteSetMetadataNotRetrievedFromServer() throws Exception {
        final AtomicReference<Map<String, String>> written = new AtomicReference<>();
        // Compare by identity as marker for metadata not retrieved equals empty map
        this.metadata(written, Collections.emptyMap()).complete(file, new NullLocal("f"),
                this.existing(Metadata.EMPTY, Collections.emptyMap()), ProgressListener.noop);
        assertEquals(Collections.emptyMap(), written.get());
    }

    @Test
    public void testPrepareKeepMetadataReadFromServer() throws Exception {
        final AtomicReference<Map<String, String>> written = new AtomicReference<>();
        final OverwriteFilter filter = this.metadata(written, Collections.singletonMap("k", "v"));
        final TransferStatus status = filter.prepare(file, new NullLocal("f"), new TransferStatus().setExists(true), ProgressListener.noop);
        assertTrue(status.isExists());
        assertEquals(Collections.singletonMap("k", "v"), status.getMetadata());
        assertEquals(Collections.singletonMap("k", "v"), status.getRemote().getMetadata());
        filter.complete(file, new NullLocal("f"), status.setComplete(), ProgressListener.noop);
        assertNull(written.get());
    }

    @Test
    public void testApplyVersioningWithTemporaryFilename() throws Exception {
        final AtomicReference<Path> saved = new AtomicReference<>();
        final NullSession session = new NullSession(host) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T _getFeature(final Class<T> type) {
                if(type == Move.class) {
                    return (T) new Move() {
                        @Override
                        public Path move(final Path source, final Path target, final TransferStatus status, final Delete.Callback delete, final ConnectionCallback prompt) {
                            return target;
                        }
                    };
                }
                if(type == Versioning.class) {
                    return (T) new Versioning() {
                        @Override
                        public VersioningConfiguration getConfiguration(final Path container) {
                            return new VersioningConfiguration(true);
                        }

                        @Override
                        public void setConfiguration(final Path container, final PasswordCallback prompt, final VersioningConfiguration configuration) {
                            fail();
                        }

                        @Override
                        public boolean save(final Path f) {
                            saved.set(f);
                            return true;
                        }

                        @Override
                        public void revert(final Path f) {
                            fail();
                        }

                        @Override
                        public AttributedList<Path> list(final Path f, final ListProgressListener listener) {
                            return AttributedList.emptyList();
                        }
                    };
                }
                return super._getFeature(type);
            }
        };
        final OverwriteFilter filter = new OverwriteFilter(new DisabledUploadSymlinkResolver(), session, new Find() {
            @Override
            public boolean find(final Path f, final ListProgressListener listener) {
                // Only target file exists
                return f.equals(file);
            }
        }, new AttributesFinder() {
            @Override
            public PathAttributes find(final Path f, final ListProgressListener listener) {
                return new DefaultPathAttributes();
            }
        }, new UploadFilterOptions(host).withTemporary(true).withVersioning(true));
        final TransferStatus status = filter.prepare(file, new NullLocal("f"), new TransferStatus().setExists(true), ProgressListener.noop);
        assertNotNull(status.getRename().remote);
        assertNotEquals(file, status.getRename().remote);
        assertEquals(file, status.getDisplayname().remote);
        // Filter is applied with temporary filename
        filter.apply(status.getRename().remote, new NullLocal("f"), status, ProgressListener.noop);
        // Existing target file must be versioned
        assertEquals(file, saved.get());
        assertFalse(status.isExists());
        assertFalse(status.getDisplayname().exists);
    }
}
