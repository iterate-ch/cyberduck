package ch.cyberduck.core.openstack;

/*
 * Copyright (c) 2013 David Kocher. All rights reserved.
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
 * Bug fixes, suggestions and comments should be sent to:
 * feedback@cyberduck.ch
 */

import ch.cyberduck.core.BytecountStreamListener;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.DefaultIOExceptionMappingService;
import ch.cyberduck.core.DefaultPathContainerService;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.concurrency.Interruptibles;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.http.HttpUploadFeature;
import ch.cyberduck.core.io.BandwidthThrottle;
import ch.cyberduck.core.io.HashAlgorithm;
import ch.cyberduck.core.io.StreamListener;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.threading.BackgroundExceptionCallable;
import ch.cyberduck.core.threading.ThreadPool;
import ch.cyberduck.core.threading.ThreadPoolFactory;
import ch.cyberduck.core.transfer.SegmentRetryCallable;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;

import ch.iterate.openstack.swift.Constants;
import ch.iterate.openstack.swift.exception.GenericException;
import ch.iterate.openstack.swift.model.StorageObject;

public class SwiftLargeObjectUploadFeature extends HttpUploadFeature<StorageObject> {
    private static final Logger log = LogManager.getLogger(SwiftLargeObjectUploadFeature.class);

    private final SwiftSession session;
    private final PathContainerService containerService = new DefaultPathContainerService();
    private final SwiftSegmentService segmentService;
    private final SwiftObjectListService listService;
    private final SwiftRegionService regionService;
    private final Long segmentSize;
    private final Integer concurrency;

    public SwiftLargeObjectUploadFeature(final SwiftSession session, final SwiftRegionService regionService) {
        this(session, regionService, HostPreferencesFactory.get(session.getHost()).getLong("openstack.upload.largeobject.size"),
                HostPreferencesFactory.get(session.getHost()).getInteger("openstack.upload.largeobject.concurrency"));
    }

    public SwiftLargeObjectUploadFeature(final SwiftSession session, final SwiftRegionService regionService,
                                         final Long segmentSize, final Integer concurrency) {
        this(session, regionService, new SwiftObjectListService(session, regionService), new SwiftSegmentService(session, regionService),
                segmentSize, concurrency);
    }

    public SwiftLargeObjectUploadFeature(final SwiftSession session,
                                         final SwiftRegionService regionService,
                                         final SwiftObjectListService listService,
                                         final SwiftSegmentService segmentService,
                                         final Long segmentSize, final Integer concurrency) {
        this.session = session;
        this.regionService = regionService;
        this.segmentSize = segmentSize;
        this.segmentService = segmentService;
        this.listService = listService;
        this.concurrency = concurrency;
    }

    @Override
    public StorageObject upload(final Write<StorageObject> write, final Path file, final Local local,
                                final BandwidthThrottle throttle,
                                final ProgressListener progress, final StreamListener listener,
                                final TransferStatus status,
                                final ConnectionCallback callback) throws BackgroundException {
        final ThreadPool pool = ThreadPoolFactory.get("multipart", concurrency);
        final List<Path> existingSegments = new ArrayList<>();
        if(status.isAppend()) {
            // Get a lexicographically ordered list of the existing file segments
            try {
                existingSegments.addAll(listService.list(segmentService.getSegmentsDirectory(file), new DisabledListProgressListener()).toList());
            }
            catch(NotfoundException e) {
                // Ignore
            }
        }
        else {
            if(status.isExists()) {
                // Delete existing segments
                if(HostPreferencesFactory.get(session.getHost()).getBoolean("openstack.upload.largeobject.cleanup")) {
                    // Clean up any old segments
                    new SwiftMultipleDeleteFeature(session).delete(
                            new SwiftSegmentService(session, regionService).list(file), callback, new Delete.DisabledCallback());
                }
            }
        }
        // Get the results of the uploads in the order they were submitted
        // this is important for building the manifest, and is not a problem in terms of performance
        // because we should only continue when all segments have uploaded successfully
        final List<StorageObject> completed = new ArrayList<>();
        // Submit file segments for concurrent upload
        final List<Future<StorageObject>> segments = new ArrayList<>();
        long remaining = status.getLength();
        long offset = 0;
        for(int segmentNumber = 1; remaining > 0; segmentNumber++) {
            final long length = Math.min(status.alignSegment(segmentSize), remaining);
            // Segment name with left padded segment number
            final Path segment = segmentService.getSegment(file, segmentNumber);
            if(existingSegments.contains(segment)) {
                final Path existingSegment = existingSegments.get(existingSegments.indexOf(segment));
                log.debug("Skip segment {}", existingSegment);
                final StorageObject stored = new StorageObject(containerService.getKey(segment));
                if(HashAlgorithm.md5.equals(existingSegment.attributes().getChecksum().algorithm)) {
                    stored.setMd5sum(existingSegment.attributes().getChecksum().hash);
                }
                stored.setSize(existingSegment.attributes().getSize());
                offset += existingSegment.attributes().getSize();
                completed.add(stored);
            }
            else {
                // Submit to queue
                segments.add(this.submit(pool, write, segment, local, throttle, listener, status, offset, length, callback));
                log.debug("Segment {} submitted with size {} and offset {}", segment, length, offset);
                remaining -= length;
                offset += length;
            }
        }
        try {
            completed.addAll(Interruptibles.awaitAll(segments));
        }
        finally {
            pool.shutdown(false);
        }
        log.info("Finished large file upload {} with {} parts", file, completed.size());
        // Create and upload the large object manifest. It is best to upload all the segments first and
        // then create or update the manifest.
        try {
            progress.message(MessageFormat.format(LocaleFactory.localizedString("Finalize {0}", "Status"),
                    file.getName()));
            // Static Large Object.
            final String manifest = segmentService.manifest(containerService.getContainer(file).getName(), completed);
            log.debug("Creating SLO manifest {} for {}", manifest, file);
            final StorageObject stored = new StorageObject(containerService.getKey(file));
            stored.setSize(status.getOffset() + status.getLength());
            final String checksum = session.getClient().createSLOManifestObject(regionService.lookup(
                            containerService.getContainer(file)),
                    containerService.getContainer(file).getName(),
                    status.getMime(),
                    containerService.getKey(file), manifest, SwiftMetadataFeature.filter(session.getHost(), file, toManifestMetadata(status)));
            // The value of the Content-Length header is the total size of all segment objects, and the value of the ETag header is calculated by taking
            // the ETag value of each segment, concatenating them together, and then returning the MD5 checksum of the result.
            stored.setMd5sum(checksum);
            // Mark parent status as complete
            status.setResponse(new SwiftAttributesFinderFeature(session).toAttributes(stored)).setComplete();
            return stored;
        }
        catch(GenericException e) {
            throw new SwiftExceptionMappingService().map("Upload {0} failed", e, file);
        }
        catch(IOException e) {
            throw new DefaultIOExceptionMappingService().map("Upload {0} failed", e, file);
        }
    }

    private Future<StorageObject> submit(final ThreadPool pool, final Write<StorageObject> write, final Path segment, final Local local,
                                         final BandwidthThrottle throttle, final StreamListener listener,
                                         final TransferStatus overall, final Long offset, final Long length, final ConnectionCallback callback) throws ConnectionCanceledException {
        overall.validate();
        log.info("Submit part {} to queue with offset {} and length {}", segment, offset, length);
        final BytecountStreamListener counter = new BytecountStreamListener(listener);
        return pool.execute(new SegmentRetryCallable<>(session.getHost(), new BackgroundExceptionCallable<StorageObject>() {
            @Override
            public StorageObject call() throws BackgroundException {
                overall.validate();
                final TransferStatus status = new TransferStatus()
                        .setSegment(true)
                        .setParent(overall)
                        .setLength(length)
                        .setOffset(offset);
                status.setHeader(overall.getHeader());
                // Optional checksum of the segment for the server to verify
                status.setChecksum(status.compute(local, HashAlgorithm.md5));
                return SwiftLargeObjectUploadFeature.this.upload(
                        write, segment, local, throttle, ProgressListener.noop, counter, status, overall, status, callback);
            }
        }, overall, counter));
    }

    @Override
    public Write.Append append(final Path file, final TransferStatus status) throws BackgroundException {
        final List<Path> segments;
        long size = 0L;
        try {
            segments = new SwiftObjectListService(session, regionService).list(new SwiftSegmentService(session, regionService)
                    .getSegmentsDirectory(file), new DisabledListProgressListener()).toList();
            if(segments.isEmpty()) {
                return Write.override;
            }
        }
        catch(NotfoundException e) {
            return Write.override;
        }
        for(Path segment : segments) {
            size += segment.attributes().getSize();
        }
        return new Write.Append(true).withStatus(status).withOffset(size);
    }

    /**
     * @param status Transfer status with metadata of overwritten file or defaults for new file
     * @return Metadata for manifest without large object header read from metadata of existing file
     */
    static Map<String, String> toManifestMetadata(final TransferStatus status) {
        final Map<String, String> metadata = new HashMap<>(status.getMetadata());
        metadata.remove(Constants.X_STATIC_LARGE_OBJECT);
        return metadata;
    }
}
