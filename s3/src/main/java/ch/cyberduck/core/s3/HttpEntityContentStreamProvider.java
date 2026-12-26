package ch.cyberduck.core.s3;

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

import org.apache.commons.io.IOUtils;
import org.apache.commons.io.input.NullInputStream;
import org.apache.http.HttpEntity;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.ContentStreamProvider;

/**
 * Request body from HTTP entity that may only support writing to the output stream of the connection but not allow to read
 * from it as {@link ch.cyberduck.core.http.DelayedHttpEntity}. The SDK wraps the provider prior to passing it to the
 * HTTP client. The output stream of the connection is therefore made available with a reference scoped to the thread
 * when opening the stream.
 */
public final class HttpEntityContentStreamProvider implements ContentStreamProvider {

    private static final ThreadLocal<Sink> sink = new ThreadLocal<>();

    private final HttpEntity entity;

    public HttpEntityContentStreamProvider(final HttpEntity entity) {
        this.entity = entity;
    }

    /**
     * @param entity Content to send
     * @return Request body for use with SDK
     */
    public static RequestBody toRequestBody(final HttpEntity entity) {
        final String mime = null == entity.getContentType() ? "application/octet-stream" : entity.getContentType().getValue();
        if(entity.getContentLength() < 0L) {
            return RequestBody.fromContentProvider(new HttpEntityContentStreamProvider(entity), mime);
        }
        return RequestBody.fromContentProvider(new HttpEntityContentStreamProvider(entity), entity.getContentLength(), mime);
    }

    @Override
    public InputStream newStream() {
        try {
            final Sink out = sink.get();
            if(null == out) {
                return entity.getContent();
            }
            out.written = true;
            out.repeatable = entity.isRepeatable();
            entity.writeTo(out.stream);
            return new NullInputStream(0L);
        }
        catch(IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Write content to connection
     *
     * @param provider Body as passed from SDK
     * @param out      Connection output stream
     */
    static void writeTo(final ContentStreamProvider provider, final Sink out) throws IOException {
        sink.set(out);
        try(InputStream in = provider.newStream()) {
            if(!out.written) {
                // Not backed by HTTP entity
                IOUtils.copy(in, out.stream);
            }
        }
        catch(UncheckedIOException e) {
            throw e.getCause();
        }
        finally {
            sink.remove();
        }
    }

    static final class Sink {
        private final OutputStream stream;
        private boolean written = false;
        private boolean repeatable = true;

        Sink(final OutputStream stream) {
            this.stream = stream;
        }

        /**
         * @return True if content was written that cannot be sent again
         */
        boolean isConsumed() {
            return written && !repeatable;
        }
    }
}
