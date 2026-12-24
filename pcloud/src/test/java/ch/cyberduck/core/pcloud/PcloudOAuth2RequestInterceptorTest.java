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

import ch.cyberduck.core.DisabledLoginCallback;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.exception.LoginFailureException;
import ch.cyberduck.core.oauth.OAuth2AuthorizationResponse;
import ch.cyberduck.core.threading.CancelCallback;

import org.apache.http.HttpStatus;
import org.apache.http.HttpVersion;
import org.apache.http.client.HttpClient;
import org.apache.http.client.ResponseHandler;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpUriRequest;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.StringEntity;
import org.apache.http.message.BasicHttpResponse;
import org.apache.http.util.EntityUtils;
import org.junit.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import com.google.api.client.auth.openidconnect.IdTokenResponse;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class PcloudOAuth2RequestInterceptorTest {

    private static Host host() {
        return new Host(new PcloudProtocol() {
            @Override
            public String getOAuthClientId() {
                return "client";
            }

            @Override
            public String getOAuthClientSecret() {
                return "secret";
            }

            @Override
            public String getOAuthAuthorizationUrl() {
                return "https://my.pcloud.com/oauth2/authorize";
            }

            @Override
            public String getOAuthTokenUrl() {
                return "https://api.pcloud.com/oauth2_token";
            }
        }, "api.pcloud.com");
    }

    @Test
    public void testToHostname() throws Exception {
        final PcloudOAuth2RequestInterceptor interceptor = new PcloudOAuth2RequestInterceptor(mock(HttpClient.class), host(),
                new DisabledLoginCallback(), CancelCallback.noop);
        assertEquals("eapi.pcloud.com", interceptor.toHostname("eapi.pcloud.com"));
        assertEquals("eapi.pcloud.com", interceptor.toHostname("EAPI.pcloud.com"));
        assertEquals("api.pcloud.com", interceptor.toHostname(null));
        assertEquals("api.pcloud.com", interceptor.toHostname(""));
        assertEquals("api.pcloud.com", interceptor.toHostname("api.example.com"));
        assertEquals("api.pcloud.com", interceptor.toHostname("pcloud.com"));
        assertEquals("api.pcloud.com", interceptor.toHostname("example.com/.pcloud.com"));
        assertEquals("api.pcloud.com", interceptor.toHostname("example.com?.pcloud.com"));
    }

    @Test
    public void testExchangeTokenWithRegionHostname() throws Exception {
        final Host host = host();
        final HttpClient client = mock(HttpClient.class);
        final AtomicReference<HttpUriRequest> request = new AtomicReference<>();
        final AtomicReference<String> body = new AtomicReference<>();
        when(client.execute(any(HttpUriRequest.class), any(ResponseHandler.class))).thenAnswer(invocation -> {
            final HttpPost post = invocation.getArgument(0);
            request.set(post);
            body.set(EntityUtils.toString(post.getEntity()));
            final BasicHttpResponse response = new BasicHttpResponse(HttpVersion.HTTP_1_1, HttpStatus.SC_OK, "OK");
            response.setEntity(new StringEntity("{\"result\": 0, \"access_token\": \"token\", \"token_type\": \"bearer\", \"uid\": 1}", ContentType.APPLICATION_JSON));
            return invocation.<ResponseHandler<?>>getArgument(1).handleResponse(response);
        });
        final PcloudOAuth2RequestInterceptor interceptor = new PcloudOAuth2RequestInterceptor(client, host,
                new DisabledLoginCallback(), CancelCallback.noop);
        final Map<String, String> parameters = new HashMap<>();
        parameters.put("code", "c");
        parameters.put("state", "s");
        parameters.put("locationid", "2");
        parameters.put("hostname", "eapi.pcloud.com");
        final IdTokenResponse response = interceptor.exchangeToken(null, new OAuth2AuthorizationResponse("c", parameters), "x-cyberduck-action:oauth");
        assertEquals("token", response.getAccessToken());
        assertNull(response.getRefreshToken());
        assertNull(response.getExpiresInSeconds());
        assertEquals("https://eapi.pcloud.com/oauth2_token", request.get().getURI().toString());
        assertTrue(body.get().contains("client_secret=secret"));
        assertTrue(body.get().contains("code=c"));
        assertEquals("eapi.pcloud.com", host.getProperty(PcloudSession.API_HOSTNAME_PROPERTY));
        assertEquals("eapi.pcloud.com", PcloudSession.toApiHostname(host));
    }

    @Test
    public void testExchangeTokenFailure() throws Exception {
        final Host host = host();
        final HttpClient client = mock(HttpClient.class);
        when(client.execute(any(HttpUriRequest.class), any(ResponseHandler.class))).thenAnswer(invocation -> {
            final BasicHttpResponse response = new BasicHttpResponse(HttpVersion.HTTP_1_1, HttpStatus.SC_OK, "OK");
            response.setEntity(new StringEntity("{\"result\": 2012, \"error\": \"Invalid 'code' provided.\"}", ContentType.APPLICATION_JSON));
            return invocation.<ResponseHandler<?>>getArgument(1).handleResponse(response);
        });
        final PcloudOAuth2RequestInterceptor interceptor = new PcloudOAuth2RequestInterceptor(client, host,
                new DisabledLoginCallback(), CancelCallback.noop);
        assertThrows(LoginFailureException.class, () -> interceptor.exchangeToken(null, new OAuth2AuthorizationResponse("c"), "x-cyberduck-action:oauth"));
        assertNull(host.getProperty(PcloudSession.API_HOSTNAME_PROPERTY));
        assertEquals("api.pcloud.com", PcloudSession.toApiHostname(host));
    }
}
