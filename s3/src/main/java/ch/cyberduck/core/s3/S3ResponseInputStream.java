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

import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.io.input.CountingInputStream;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.concurrent.atomic.AtomicBoolean;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.AbortedException;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;

/**
 * Release connection to pool when content is fully read or force close connection otherwise
 */
public class S3ResponseInputStream extends CountingInputStream {
    private static final Logger log = LogManager.getLogger(S3ResponseInputStream.class);

    private final AtomicBoolean close = new AtomicBoolean();
    private final ResponseInputStream<GetObjectResponse> response;

    /**
     * @param response Content
     * @param status   Transfer status to reset content length when unknown such as for decompressed content
     */
    public S3ResponseInputStream(final ResponseInputStream<GetObjectResponse> response, final TransferStatus status) {
        super(response);
        this.response = response;
        if(null == response.response().contentLength()) {
            log.warn("Discard length in transfer status for unknown content length in response {}", response.response());
            status.setLength(TransferStatus.UNKNOWN_LENGTH);
        }
    }

    @Override
    public int read() throws IOException {
        try {
            return super.read();
        }
        catch(AbortedException e) {
            throw this.interrupted(e);
        }
    }

    @Override
    public int read(final byte[] b) throws IOException {
        return this.read(b, 0, b.length);
    }

    @Override
    public int read(final byte[] b, final int off, final int len) throws IOException {
        try {
            return super.read(b, off, len);
        }
        catch(AbortedException e) {
            throw this.interrupted(e);
        }
    }

    private IOException interrupted(final AbortedException e) {
        Thread.currentThread().interrupt();
        final InterruptedIOException failure = new InterruptedIOException(e.getMessage());
        failure.initCause(e);
        return failure;
    }

    @Override
    public void close() throws IOException {
        if(!close.compareAndSet(false, true)) {
            log.warn("Skip double close of stream {}", this);
            return;
        }
        final Long length = response.response().contentLength();
        if(null == length ? -1 == this.read() : this.getByteCount() == length) {
            // Fully consumed
            super.close();
        }
        else {
            log.warn("Abort connection for response '{}'", response.response());
            // Avoid reading remaining content at the expense of making connection unavailable for reuse
            response.abort();
        }
    }
}
