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
import org.apache.http.HttpStatus;
import org.apache.http.HttpVersion;
import org.apache.http.message.BasicHttpResponse;
import org.apache.http.protocol.BasicHttpContext;
import org.apache.http.protocol.HttpContext;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ExpectContinueConnectionReuseStrategyTest {

    @Test
    public void testKeepAlive() {
        final HttpResponse response = new BasicHttpResponse(HttpVersion.HTTP_1_1, HttpStatus.SC_UNAUTHORIZED, "Unauthorized");
        response.setHeader("Content-Length", "0");
        final HttpContext context = new BasicHttpContext();
        assertTrue(new ExpectContinueConnectionReuseStrategy().keepAlive(response, context));
        context.setAttribute(ExpectContinueConnectionReuseStrategy.REQUEST_ENTITY_NOT_SENT, Boolean.TRUE);
        assertFalse(new ExpectContinueConnectionReuseStrategy().keepAlive(response, context));
    }
}
