package ch.cyberduck.core.http;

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

import org.apache.http.HttpResponse;
import org.apache.http.impl.client.DefaultClientConnectionReuseStrategy;
import org.apache.http.protocol.HttpContext;

/**
 * Do not reuse connection after a final response received while awaiting <code>100 Continue</code> with the request
 * body not sent. The server may read the announced length of the request body from the connection.
 */
public class ExpectContinueConnectionReuseStrategy extends DefaultClientConnectionReuseStrategy {

    /**
     * Context attribute set when the request body announced in the request headers was not sent
     */
    public static final String REQUEST_ENTITY_NOT_SENT = "ch.cyberduck.http.request-entity-not-sent";

    @Override
    public boolean keepAlive(final HttpResponse response, final HttpContext context) {
        if(Boolean.TRUE.equals(context.getAttribute(REQUEST_ENTITY_NOT_SENT))) {
            return false;
        }
        return super.keepAlive(response, context);
    }
}
