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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Read;
import ch.cyberduck.core.http.DefaultHttpResponseExceptionMappingService;
import ch.cyberduck.core.http.HttpMethodReleaseInputStream;
import ch.cyberduck.core.http.HttpRange;
import ch.cyberduck.core.pcloud.model.PcloudLinkResponse;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.io.input.NullInputStream;
import org.apache.http.HttpHeaders;
import org.apache.http.HttpStatus;
import org.apache.http.client.HttpResponseException;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.message.BasicHeader;
import org.apache.http.util.EntityUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumSet;

/**
 * Download from storage server with link obtained from API
 *
 * @see <a href="https://docs.pcloud.com/methods/streaming/getfilelink.html">getfilelink</a>
 */
public class PcloudReadFeature implements Read {
    private static final Logger log = LogManager.getLogger(PcloudReadFeature.class);

    private final PcloudSession session;
    private final PcloudFileidProvider fileid;

    public PcloudReadFeature(final PcloudSession session, final PcloudFileidProvider fileid) {
        this.session = session;
        this.fileid = fileid;
    }

    @Override
    public InputStream read(final Path file, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
        try {
            final PcloudLinkResponse link = new PcloudApiClient(session).get("getfilelink", PcloudLinkResponse.class,
                    "fileid", fileid.getNumericId(file), "forcedownload", "1");
            if(null == link.hosts || link.hosts.isEmpty()) {
                throw new NotfoundException(file.getAbsolute());
            }
            final HttpGet request;
            try {
                request = new HttpGet(String.format("https://%s%s", link.hosts.get(0), link.path));
            }
            catch(IllegalArgumentException e) {
                throw new InteroperabilityException(e.getMessage(), e);
            }
            if(status.isAppend()) {
                final HttpRange range = HttpRange.withStatus(status);
                final String header;
                if(-1 == range.getEnd()) {
                    header = String.format("bytes=%d-", range.getStart());
                }
                else {
                    header = String.format("bytes=%d-%d", range.getStart(), range.getEnd());
                }
                log.debug("Add range header {} for file {}", header, file);
                request.addHeader(new BasicHeader(HttpHeaders.RANGE, header));
            }
            final CloseableHttpResponse response = session.getClient().execute(request);
            switch(response.getStatusLine().getStatusCode()) {
                case HttpStatus.SC_OK:
                case HttpStatus.SC_PARTIAL_CONTENT:
                    return new HttpMethodReleaseInputStream(response, status);
                case HttpStatus.SC_REQUESTED_RANGE_NOT_SATISFIABLE:
                    // Offset beyond length of file. File may be shorter on server than expected
                    log.warn("Return EOF for range not satisfiable with offset {} for file {}", status.getOffset(), file);
                    EntityUtils.consumeQuietly(response.getEntity());
                    return new NullInputStream(0L);
                default:
                    EntityUtils.consumeQuietly(response.getEntity());
                    throw new DefaultHttpResponseExceptionMappingService().map("Download {0} failed", new HttpResponseException(
                            response.getStatusLine().getStatusCode(), response.getStatusLine().getReasonPhrase()), file);
            }
        }
        catch(IOException e) {
            throw new PcloudExceptionMappingService(fileid).map("Download {0} failed", e, file);
        }
    }

    @Override
    public EnumSet<Flags> features(final Path file) {
        return EnumSet.of(Flags.offset);
    }
}
