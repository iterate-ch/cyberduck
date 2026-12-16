package ch.cyberduck.core.http;

/*
 * Copyright (c) 2002-2014 David Kocher. All rights reserved.
 * http://cyberduck.io/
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
 * feedback@cyberduck.io
 */

import ch.cyberduck.core.PreferencesUseragentProvider;
import ch.cyberduck.core.TranscriptListener;
import ch.cyberduck.core.UseragentProvider;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.Header;
import org.apache.http.HttpClientConnection;
import org.apache.http.HttpException;
import org.apache.http.HttpHeaders;
import org.apache.http.HttpRequest;
import org.apache.http.HttpResponse;
import org.apache.http.HttpStatus;
import org.apache.http.auth.AUTH;
import org.apache.http.client.config.AuthSchemes;
import org.apache.http.message.BasicHeader;
import org.apache.http.protocol.HTTP;
import org.apache.http.protocol.HttpContext;
import org.apache.http.protocol.HttpRequestExecutor;

import java.io.IOException;
import java.util.Arrays;

public class CustomHttpRequestExecutor extends HttpRequestExecutor {

    private final UseragentProvider useragentProvider
            = new PreferencesUseragentProvider();

    private final TranscriptListener listener;

    public CustomHttpRequestExecutor(final TranscriptListener listener) {
        this.listener = listener;
    }

    @Override
    public HttpResponse execute(final HttpRequest request, final HttpClientConnection conn, final HttpContext context)
            throws IOException, HttpException {
        if(!request.containsHeader(HttpHeaders.USER_AGENT)) {
            request.addHeader(new BasicHeader(HttpHeaders.USER_AGENT, useragentProvider.get()));
        }
        return super.execute(request, conn, context);
    }

    @Override
    protected HttpResponse doSendRequest(final HttpRequest request, final HttpClientConnection conn, final HttpContext context) throws IOException, HttpException {
        synchronized(listener) {
            listener.log(TranscriptListener.Type.request, request.getRequestLine().toString());
            for(Header header : request.getAllHeaders()) {
                switch(header.getName()) {
                    case HttpHeaders.AUTHORIZATION:
                    case HttpHeaders.PROXY_AUTHORIZATION:
                    case "X-Auth-Key":
                    case "X-Auth-Token":
                    case "X-FilesAPI-Key":
                        listener.log(TranscriptListener.Type.requestheader, String.format("%s: %s", header.getName(),
                                StringUtils.repeat("*", Integer.min(8, StringUtils.length(header.getValue())))));
                        break;
                    default:
                        listener.log(TranscriptListener.Type.requestheader, header.toString());
                        break;
                }
            }
        }
        final HttpResponse response = super.doSendRequest(request, conn, context);
        if(null != response) {
            // Final response received while awaiting 100 Continue with request body not sent
            this.log(response);
            if(isNTLMChallenge(response)) {
                // Handshake cannot be completed on this connection without sending the request body
                throw new UnauthenticatedConnectionException(response.getStatusLine().getStatusCode(),
                        response.getStatusLine().getReasonPhrase(), request.getRequestLine().getMethod());
            }
            // Do not reuse connection as the server may read the announced length of the request body from it
            response.setHeader(HTTP.CONN_DIRECTIVE, HTTP.CONN_CLOSE);
        }
        return response;
    }

    /**
     * @return True for initial NTLM challenge from server or proxy
     */
    private static boolean isNTLMChallenge(final HttpResponse response) {
        switch(response.getStatusLine().getStatusCode()) {
            case HttpStatus.SC_UNAUTHORIZED:
                return isNTLMChallenge(response.getHeaders(AUTH.WWW_AUTH));
            case HttpStatus.SC_PROXY_AUTHENTICATION_REQUIRED:
                return isNTLMChallenge(response.getHeaders(AUTH.PROXY_AUTH));
        }
        return false;
    }

    private static boolean isNTLMChallenge(final Header[] challenges) {
        // Scheme names are case-insensitive
        return Arrays.stream(challenges).anyMatch(header -> StringUtils.equalsIgnoreCase(StringUtils.trim(header.getValue()), AuthSchemes.NTLM));
    }

    @Override
    protected HttpResponse doReceiveResponse(final HttpRequest request, final HttpClientConnection conn, final HttpContext context) throws HttpException, IOException {
        final HttpResponse response = super.doReceiveResponse(request, conn, context);
        this.log(response);
        return response;
    }

    private void log(final HttpResponse response) {
        synchronized(listener) {
            listener.log(TranscriptListener.Type.response, response.getStatusLine().toString());
            for(Header header : response.getAllHeaders()) {
                listener.log(TranscriptListener.Type.responseheader, header.toString());
            }
        }
    }
}
