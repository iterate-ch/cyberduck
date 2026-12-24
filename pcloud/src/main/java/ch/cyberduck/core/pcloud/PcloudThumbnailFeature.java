package ch.cyberduck.core.pcloud;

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

import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Thumbnail;
import ch.cyberduck.core.http.DefaultHttpResponseExceptionMappingService;
import ch.cyberduck.core.http.HttpMethodReleaseInputStream;
import ch.cyberduck.core.pcloud.model.PcloudResponse;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpEntity;
import org.apache.http.HttpStatus;
import org.apache.http.client.HttpResponseException;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.entity.ContentType;
import org.apache.http.util.EntityUtils;

import java.io.IOException;
import java.io.InputStream;

/**
 * Retrieve thumbnail generated on server. The aspect ratio of the original image is kept.
 *
 * @see <a href="https://docs.pcloud.com/methods/thumbnails/getthumb.html">getthumb</a>
 */
public class PcloudThumbnailFeature implements Thumbnail {

    /**
     * Minimum width and height
     */
    private static final int MIN = 16;
    /**
     * Maximum height. Width allows up to 2048 pixels.
     */
    private static final int MAX = 1024;

    private final PcloudSession session;
    private final PcloudFileidProvider fileid;

    public PcloudThumbnailFeature(final PcloudSession session, final PcloudFileidProvider fileid) {
        this.session = session;
        this.fileid = fileid;
    }

    @Override
    public InputStream thumbnail(final Path file, final int size) throws BackgroundException {
        try {
            final PcloudApiClient client = new PcloudApiClient(session);
            final int dimension = toDimension(size);
            final HttpGet request = new HttpGet(PcloudApiClient.build(client.builder("getthumb")
                    .addParameter("fileid", fileid.getNumericId(file))
                    .addParameter("size", String.format("%dx%d", dimension, dimension))));
            final CloseableHttpResponse response = session.getClient().execute(request);
            if(response.getStatusLine().getStatusCode() != HttpStatus.SC_OK) {
                EntityUtils.consumeQuietly(response.getEntity());
                throw new DefaultHttpResponseExceptionMappingService().map("Download {0} failed", new HttpResponseException(
                        response.getStatusLine().getStatusCode(), response.getStatusLine().getReasonPhrase()), file);
            }
            final HttpEntity entity = response.getEntity();
            if(null != entity && null != entity.getContentType()
                    && StringUtils.startsWithIgnoreCase(entity.getContentType().getValue(), ContentType.APPLICATION_JSON.getMimeType())) {
                // Error response with result code
                try {
                    PcloudApiClient.read(entity.getContent(), PcloudResponse.class);
                }
                finally {
                    EntityUtils.consumeQuietly(entity);
                    response.close();
                }
                throw new IOException(String.format("Unexpected response for thumbnail of %s", file));
            }
            return new HttpMethodReleaseInputStream(response);
        }
        catch(IOException e) {
            throw new PcloudExceptionMappingService(fileid).map("Download {0} failed", e, file);
        }
    }

    @Override
    public boolean isSupported(final Path file) {
        if(!file.isFile()) {
            return false;
        }
        // Flag only set when file metadata indicates no thumbnail is available
        return !Boolean.FALSE.toString().equals(file.attributes().getCustom().get(PcloudAttributesFinderFeature.THUMB));
    }

    /**
     * @param size Requested dimension of the longest edge
     * @return Dimension within the supported range of 16 to 1024 pixels and divisible by 4
     */
    protected static int toDimension(final int size) {
        final int clamped = Math.max(MIN, Math.min(MAX, size));
        return (clamped + 3) / 4 * 4;
    }
}
