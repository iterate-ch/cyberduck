package ch.cyberduck.core.dav.sabre;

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

import ch.cyberduck.core.dav.DAVSession;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.Header;
import org.apache.http.HttpResponse;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.Arrays;

import com.github.sardine.impl.handler.ValidatingResponseHandler;

/**
 * Parse compliance classes in DAV header of OPTIONS response for features advertised by SabreDAV plugins
 */
public final class SabreDAVFeaturesResponseHandler extends ValidatingResponseHandler<Void> {
    private static final Logger log = LogManager.getLogger(SabreDAVFeaturesResponseHandler.class);

    /**
     * Feature advertised by Sabre\DAV\PartialUpdate\Plugin
     */
    public static final String PARTIAL_UPDATE = "sabredav-partialupdate";

    private final DAVSession.HttpCapabilities capabilities;

    public SabreDAVFeaturesResponseHandler(final DAVSession.HttpCapabilities capabilities) {
        this.capabilities = capabilities;
    }

    @Override
    public Void handleResponse(final HttpResponse response) throws IOException {
        this.validateResponse(response);
        for(Header header : response.getHeaders("DAV")) {
            if(Arrays.stream(StringUtils.split(header.getValue(), ',')).map(StringUtils::trim)
                    .anyMatch(PARTIAL_UPDATE::equalsIgnoreCase)) {
                log.info("Partial update with PATCH supported in response {}", response);
                capabilities.withPartialUpdate(true);
            }
        }
        return null;
    }
}
