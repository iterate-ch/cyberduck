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

import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.pcloud.model.PcloudResponse;

import org.apache.http.HttpEntity;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpUriRequest;
import org.apache.http.client.utils.URIBuilder;
import org.apache.http.impl.client.AbstractResponseHandler;
import org.apache.http.message.BasicNameValuePair;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Minimal client for the pCloud HTTP JSON API. All methods are called on the API host for the data region of the account.
 *
 * @see <a href="https://docs.pcloud.com/protocols/http_json_protocol/">HTTP Json protocol</a>
 */
public class PcloudApiClient {

    private static final ObjectMapper mapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private final PcloudSession session;

    public PcloudApiClient(final PcloudSession session) {
        this.session = session;
    }

    /**
     * @param method API method name
     * @return Builder with timestamps requested as seconds since epoch
     */
    public URIBuilder builder(final String method) {
        return new URIBuilder()
                .setScheme(Scheme.https.name())
                .setHost(session.getApiHostname())
                .setPath(String.format("/%s", method))
                .addParameter("timeformat", "timestamp");
    }

    /**
     * @param parameters Alternating parameter names and values
     */
    public <T extends PcloudResponse> T get(final String method, final Class<T> type, final String... parameters) throws IOException {
        final URIBuilder builder = this.builder(method);
        for(int i = 0; i + 1 < parameters.length; i += 2) {
            builder.addParameter(parameters[i], parameters[i + 1]);
        }
        return this.execute(new HttpGet(build(builder)), type);
    }

    /**
     * Send parameters in form body for methods changing state. Not retried on I/O failure after the request was sent.
     *
     * @param parameters Alternating parameter names and values
     */
    public <T extends PcloudResponse> T post(final String method, final Class<T> type, final String... parameters) throws IOException {
        final List<BasicNameValuePair> form = new ArrayList<>();
        for(int i = 0; i + 1 < parameters.length; i += 2) {
            form.add(new BasicNameValuePair(parameters[i], parameters[i + 1]));
        }
        final HttpPost request = new HttpPost(build(this.builder(method)));
        request.setEntity(new UrlEncodedFormEntity(form, StandardCharsets.UTF_8));
        return this.execute(request, type);
    }

    public <T extends PcloudResponse> T execute(final HttpUriRequest request, final Class<T> type) throws IOException {
        return session.getClient().execute(request, new AbstractResponseHandler<T>() {
            @Override
            public T handleEntity(final HttpEntity entity) throws IOException {
                return read(entity.getContent(), type);
            }
        });
    }

    /**
     * @throws PcloudApiException Non-zero result code in response
     */
    public static <T extends PcloudResponse> T read(final InputStream in, final Class<T> type) throws IOException {
        final T response = mapper.readValue(in, type);
        if(response.result != 0) {
            throw new PcloudApiException(response.result, response.error);
        }
        return response;
    }

    public static URI build(final URIBuilder builder) throws IOException {
        try {
            return builder.build();
        }
        catch(URISyntaxException e) {
            throw new IOException(e.getMessage(), e);
        }
    }
}
