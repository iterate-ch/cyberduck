package ch.cyberduck.core.brick;

/*
 * Copyright (c) 2002-2021 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.AbstractExceptionMappingService;
import ch.cyberduck.core.DefaultIOExceptionMappingService;
import ch.cyberduck.core.DefaultSocketExceptionMappingService;
import ch.cyberduck.core.brick.io.swagger.client.ApiException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConflictException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.LockedException;
import ch.cyberduck.core.http.DefaultHttpResponseExceptionMappingService;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.apache.http.HttpStatus;
import org.apache.http.client.HttpResponseException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.StringReader;
import java.net.SocketException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

public class BrickExceptionMappingService extends AbstractExceptionMappingService<ApiException> {
    private static final Logger log = LogManager.getLogger(BrickExceptionMappingService.class);

    private static final String ERROR_CLASS_RESPONSE_HEADER = "X-Files-Error-Class";

    @Override
    public BackgroundException map(final ApiException failure) {
        log.warn("Map failure {}", failure.toString());
        for(Throwable cause : ExceptionUtils.getThrowableList(failure)) {
            if(cause instanceof SocketException) {
                // Map Connection has been shutdown: javax.net.ssl.SSLException: java.net.SocketException: Broken pipe
                return new DefaultSocketExceptionMappingService().map((SocketException) cause);
            }
            if(cause instanceof HttpResponseException) {
                return new DefaultHttpResponseExceptionMappingService().map((HttpResponseException) cause);
            }
            if(cause instanceof IOException) {
                return new DefaultIOExceptionMappingService().map((IOException) cause);
            }
            if(cause instanceof IllegalStateException) {
                // Caused by: ch.cyberduck.core.sds.io.swagger.client.ApiException: javax.ws.rs.ProcessingException: java.lang.IllegalStateException: Connection pool shut down
                return new ConnectionCanceledException(cause);
            }
        }
        final StringBuilder buffer = new StringBuilder();
        this.parse(buffer, failure.getResponseBody());
        switch(failure.getCode()) {
            case HttpStatus.SC_UNPROCESSABLE_ENTITY:
                for(String t : getHeader(failure.getResponseHeaders(), ERROR_CLASS_RESPONSE_HEADER)) {
                    switch(t) {
                        case "processing-failure/destination-exists":
                            return new ConflictException(StringUtils.EMPTY, failure);
                    }
                }
                return new LockedException(StringUtils.EMPTY, failure);
        }
        return new DefaultHttpResponseExceptionMappingService().map(failure, buffer, failure.getCode(), failure.getResponseHeaders());
    }

    private void parse(final StringBuilder buffer, final String message) {
        if(StringUtils.isBlank(message)) {
            return;
        }
        try {
            final JsonElement element = JsonParser.parseReader(new StringReader(message));
            if(element.isJsonObject()) {
                final JsonObject json = element.getAsJsonObject();
                final JsonPrimitive error = json.getAsJsonPrimitive("error");
                if(null == error) {
                    this.append(buffer, message);
                }
                else {
                    this.append(buffer, error.getAsString());
                }
            }
            if(element.isJsonPrimitive()) {
                this.append(buffer, element.getAsString());
            }
        }
        catch(JsonParseException e) {
            // Ignore
        }
    }

    /**
     * Case-insensitive lookup of response headers as header names are not guaranteed to be returned in canonical case
     *
     * @param headers Response headers
     * @param name    Header name
     * @return All values for header matching name ignoring case or empty list
     */
    public static List<String> getHeader(final Map<String, List<String>> headers, final String name) {
        if(null == headers) {
            return Collections.emptyList();
        }
        return headers.entrySet().stream()
                .filter(entry -> StringUtils.equalsIgnoreCase(entry.getKey(), name))
                .map(Map.Entry::getValue)
                .filter(Objects::nonNull)
                .flatMap(List::stream)
                .collect(Collectors.toList());
    }
}
