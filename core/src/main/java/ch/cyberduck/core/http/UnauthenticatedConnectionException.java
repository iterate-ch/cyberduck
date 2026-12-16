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

import ch.cyberduck.core.exception.RetriableAccessDeniedException;

import org.apache.http.client.HttpResponseException;

/**
 * Challenge for connection based authentication such as NTLM received in reply to a request with
 * <code>Expect: 100-continue</code> before the request body was sent. The handshake cannot be completed with this
 * request as the server closes the connection or reads the request body that is not sent. Authenticate the connection
 * with a request without body prior to repeating the request.
 */
public class UnauthenticatedConnectionException extends HttpResponseException {

    public UnauthenticatedConnectionException(final int statusCode, final String reasonPhrase, final String method) {
        super(statusCode, reasonPhrase);
        this.initCause(new RetriableAccessDeniedException(String.format("Authentication cannot proceed for %s", method)));
    }
}
