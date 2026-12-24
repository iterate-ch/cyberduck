package ch.cyberduck.core.oauth;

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

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Authorization code with all query parameters received with the redirect from the authorization server
 */
public final class OAuth2AuthorizationResponse {

    private final String code;
    private final Map<String, String> parameters;

    public OAuth2AuthorizationResponse(final String code) {
        this(code, Collections.emptyMap());
    }

    public OAuth2AuthorizationResponse(final String code, final Map<String, String> parameters) {
        this.code = code;
        this.parameters = null == parameters ? Collections.emptyMap() : Collections.unmodifiableMap(new HashMap<>(parameters));
    }

    /**
     * @return Authorization code or null when the flow was canceled
     */
    public String getCode() {
        return code;
    }

    /**
     * @return All query parameters of the redirect including code and state
     */
    public Map<String, String> getParameters() {
        return parameters;
    }

    /**
     * @param name Query parameter name
     * @return Parameter value or null if not set
     */
    public String getParameter(final String name) {
        return parameters.get(name);
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("OAuth2AuthorizationResponse{");
        sb.append("parameters=").append(parameters.keySet());
        sb.append('}');
        return sb.toString();
    }
}
