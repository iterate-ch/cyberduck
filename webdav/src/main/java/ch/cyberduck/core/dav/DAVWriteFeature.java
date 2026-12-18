package ch.cyberduck.core.dav;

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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.VoidAttributesAdapter;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConflictException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.UnsupportedException;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.http.AbstractHttpWriteFeature;
import ch.cyberduck.core.http.DelayedHttpEntityCallable;
import ch.cyberduck.core.http.ExpectContinueStrategy;
import ch.cyberduck.core.http.HttpExceptionMappingService;
import ch.cyberduck.core.http.HttpRange;
import ch.cyberduck.core.http.HttpResponseOutputStream;
import ch.cyberduck.core.http.UnauthenticatedConnectionException;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.http.Header;
import org.apache.http.HttpEntity;
import org.apache.http.HttpHeaders;
import org.apache.http.HttpStatus;
import org.apache.http.client.methods.HttpHead;
import org.apache.http.client.methods.HttpPatch;
import org.apache.http.message.BasicHeader;
import org.apache.http.protocol.HTTP;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import com.github.sardine.impl.SardineException;
import com.github.sardine.impl.handler.ETagResponseHandler;

public class DAVWriteFeature extends AbstractHttpWriteFeature<Void> implements Write<Void> {
    private static final Logger log = LogManager.getLogger(DAVWriteFeature.class);

    /**
     * Byte range to update with PATCH request in SabreDAV partial update
     */
    private static final String X_UPDATE_RANGE = "X-Update-Range";
    private static final String PARTIAL_UPDATE_CONTENT_TYPE = "application/x-sabredav-partialupdate";

    /**
     * Number of times to authenticate a connection and repeat the upload. Concurrent uploads share the connection
     * pool and may lease the authenticated connection before the repeated upload.
     */
    private static final int AUTHENTICATION_RETRY = 3;

    private final DAVSession session;

    /**
     * Use Expect directive
     */
    private final DAVSession.HttpCapabilities capabilities;

    private final ExpectContinueStrategy expect;

    public DAVWriteFeature(final DAVSession session) {
        this(session, session.getCapabilities());
    }

    public DAVWriteFeature(final DAVSession session, final DAVSession.HttpCapabilities capabilities) {
        super(session.getHost(), new VoidAttributesAdapter());
        this.session = session;
        this.capabilities = capabilities;
        this.expect = new ExpectContinueStrategy(session.getHost());
    }

    @Override
    public HttpResponseOutputStream<Void> write(final Path file, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
        // Failure response is only received before the output stream is returned when waiting for 100 Continue
        final boolean expectdirective = capabilities.expectcontinue && expect.isEnabled(status.getLength());
        try {
            return this.write(file, this.toHeaders(file, status, expectdirective), status);
        }
        catch(ConflictException e) {
            if(expectdirective) {
                if(null != status.getLockId()) {
                    // Handle 412 Precondition Failed with expired token
                    log.warn("Retry failure {} with lock id {} removed", e, status.getLockId());
                    return this.write(file, this.toHeaders(file, status.setLockId(null), expectdirective), status);
                }
            }
            throw e;
        }
        catch(InteroperabilityException e) {
            if(expectdirective) {
                // Handle 417 Expectation Failed
                log.warn("Retry failure {} with Expect: Continue removed", e.getMessage());
                return this.write(file, this.toHeaders(file, status.setLockId(null), false), status);
            }
            throw e;
        }
    }

    protected List<Header> toHeaders(final Path file, final TransferStatus status, final boolean expectdirective) throws UnsupportedException {
        final List<Header> headers = new ArrayList<>();
        if(status.isAppend()) {
            if(status.getLength() == TransferStatus.UNKNOWN_LENGTH) {
                throw new UnsupportedException("Content-Range with unknown file size is not supported");
            }
            final HttpRange range = HttpRange.withStatus(status);
            if(capabilities.partialupdate) {
                // PATCH request with byte range to update in existing file
                final String header = String.format("bytes=%d-%d", range.getStart(), range.getEnd());
                log.debug("Add update range header {} for file {}", header, file);
                headers.add(new BasicHeader(X_UPDATE_RANGE, header));
                headers.add(new BasicHeader(HttpHeaders.CONTENT_TYPE, PARTIAL_UPDATE_CONTENT_TYPE));
            }
            else {
                // Content-Range entity-header is sent with a partial entity-body to specify where
                // in the full entity-body the partial body should be applied.
                final String header = String.format("bytes %d-%d/%d", range.getStart(), range.getEnd(),
                        status.getOffset() + status.getLength());
                log.debug("Add range header {} for file {}", header, file);
                headers.add(new BasicHeader(HttpHeaders.CONTENT_RANGE, header));
            }
        }
        if(expectdirective) {
            headers.add(new BasicHeader(HTTP.EXPECT_DIRECTIVE, HTTP.EXPECT_CONTINUE));
        }
        DAVLockFeature.toHeaders(session, file, status).forEach((name, value) -> headers.add(new BasicHeader(name, value)));
        return headers;
    }

    private HttpResponseOutputStream<Void> write(final Path file, final List<Header> headers, final TransferStatus status)
            throws BackgroundException {
        // Submit store call to background thread
        final DelayedHttpEntityCallable<Void> command = new DelayedHttpEntityCallable<Void>(file) {
            /**
             * @return The ETag returned by the server for the uploaded object
             */
            @Override
            public Void call(final HttpEntity entity) throws BackgroundException {
                try {
                    // Rejection of last request to authenticate connection
                    SardineException unauthorized = null;
                    for(int attempt = 1; ; attempt++) {
                        try {
                            this.upload(entity);
                            return null;
                        }
                        catch(UnauthenticatedConnectionException e) {
                            if(attempt > AUTHENTICATION_RETRY) {
                                if(unauthorized != null) {
                                    // Connection not authenticated with credentials
                                    throw unauthorized;
                                }
                                throw e;
                            }
                            // Request body not sent and can be repeated
                            log.warn("Authenticate connection with request without body after failure {}", e.toString());
                            unauthorized = this.authenticate();
                        }
                    }
                }
                catch(SardineException e) {
                    throw new DAVExceptionMappingService().map("Upload {0} failed", e, file);
                }
                catch(IOException e) {
                    throw new HttpExceptionMappingService().map("Upload {0} failed", e, file);
                }
            }

            private void upload(final HttpEntity entity) throws IOException {
                if(status.isAppend() && capabilities.partialupdate) {
                    final HttpPatch request = new HttpPatch(new DAVPathEncoder(session).encode(file));
                    request.setEntity(entity);
                    headers.forEach(request::addHeader);
                    session.getClient().execute(request, new ETagResponseHandler());
                }
                else {
                    session.getClient().put(new DAVPathEncoder(session).encode(file), entity,
                            headers, new ETagResponseHandler());
                }
            }

            /**
             * Complete the connection based authentication handshake with a request without body. The authenticated
             * connection is released to the pool and usually leased again for the repeated upload.
             *
             * @return Failure for request rejected with 401 or 407. Not thrown as the response may also be sent for an
             * authenticated connection when the user is not allowed to read the parent folder such as with 401.3 from IIS.
             */
            private SardineException authenticate() throws IOException {
                return session.getClient().execute(new HttpHead(new DAVPathEncoder(session).encode(file.getParent())), response -> {
                    switch(response.getStatusLine().getStatusCode()) {
                        case HttpStatus.SC_UNAUTHORIZED:
                        case HttpStatus.SC_PROXY_AUTHENTICATION_REQUIRED:
                            log.warn("Request to authenticate connection rejected with {}", response.getStatusLine());
                            return new SardineException("Unexpected response", response.getStatusLine().getStatusCode(),
                                    response.getStatusLine().getReasonPhrase());
                    }
                    // Ignore other response status of parent folder
                    return null;
                });
            }

            @Override
            public long getContentLength() {
                return status.getLength();
            }
        };
        return this.write(file, status, command);
    }

    @Override
    public EnumSet<Flags> features(final Path file) {
        if(capabilities.iis) {
            return EnumSet.noneOf(Flags.class);
        }
        return EnumSet.of(Flags.random);
    }
}
