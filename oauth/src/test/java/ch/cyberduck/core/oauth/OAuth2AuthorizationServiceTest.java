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

import ch.cyberduck.core.DisabledLoginCallback;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.OAuthTokens;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.LoginCanceledException;
import ch.cyberduck.core.threading.BackgroundAction;
import ch.cyberduck.core.threading.CancelCallback;

import org.apache.commons.lang3.StringUtils;
import org.junit.Test;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;

import com.google.api.client.auth.oauth2.AuthorizationCodeFlow;
import com.google.api.client.auth.openidconnect.IdTokenResponse;
import com.google.api.client.http.GenericUrl;
import com.google.api.client.testing.http.MockHttpTransport;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class OAuth2AuthorizationServiceTest {

    @Test
    public void testTokenResponseExtensions() {
        final OAuth2AuthorizationService.PermissiveTokenResponse response = new OAuth2AuthorizationService.PermissiveTokenResponse();
        response.set("access_token", "access");
        response.set("token_type", "Bearer");
        response.set("expires_in", "300");
        response.set("files_api_key", Collections.singletonMap("password", "api-key"));
        final IdTokenResponse token = response.toTokenResponse();
        assertEquals("access", token.getAccessToken());
        assertEquals(Long.valueOf(300), token.getExpiresInSeconds());
        assertEquals(Collections.singletonMap("password", "api-key"), token.get("files_api_key"));
    }

    @Test
    public void testToRedirectUriLoopbackWithoutPort() throws Exception {
        final URI uri = URI.create(OAuth2AuthorizationService.toRedirectUri("http://localhost/"));
        assertEquals("http", uri.getScheme());
        assertEquals("localhost", uri.getHost());
        assertNotEquals(-1, uri.getPort());
        assertTrue(uri.getPort() > 0);
        assertEquals("/", uri.getPath());
    }

    @Test
    public void testToRedirectUriLoopbackAddressWithoutPort() throws Exception {
        final URI uri = URI.create(OAuth2AuthorizationService.toRedirectUri("http://127.0.0.1/oauth/callback?p=v"));
        assertEquals("127.0.0.1", uri.getHost());
        assertTrue(uri.getPort() > 0);
        assertEquals("/oauth/callback", uri.getPath());
        assertEquals("p=v", uri.getQuery());
    }

    @Test
    public void testToRedirectUriUnchanged() throws Exception {
        assertEquals("http://localhost:8765/", OAuth2AuthorizationService.toRedirectUri("http://localhost:8765/"));
        assertEquals(OAuth2AuthorizationService.OOB_REDIRECT_URI, OAuth2AuthorizationService.toRedirectUri(OAuth2AuthorizationService.OOB_REDIRECT_URI));
        assertEquals("x-cyberduck-action:oauth", OAuth2AuthorizationService.toRedirectUri("x-cyberduck-action:oauth"));
        assertEquals("http://192.0.2.1/", OAuth2AuthorizationService.toRedirectUri("http://192.0.2.1/"));
    }

    @Test
    public void testAuthorizeLoopbackRedirectUriWithoutPort() throws Exception {
        final AtomicReference<String> tokenRequestRedirectUri = new AtomicReference<>();
        final AtomicReference<String> promptedRedirectUri = new AtomicReference<>();
        final Host host = new Host(new TestProtocol());
        final OAuth2AuthorizationCodeProvider provider = mock(OAuth2AuthorizationCodeProvider.class, CALLS_REAL_METHODS);
        final OAuth2AuthorizationService service = new OAuth2AuthorizationService(new MockHttpTransport(), host,
                "http://localhost/token", "http://localhost/authorize", "client", null, Collections.emptyList(), true,
                new DisabledLoginCallback(), provider) {
            @Override
            protected IdTokenResponse exchangeToken(final AuthorizationCodeFlow flow, final String code, final String redirectUri) {
                tokenRequestRedirectUri.set(redirectUri);
                return new IdTokenResponse().setAccessToken("a").setRefreshToken("r").setExpiresInSeconds(3600L);
            }
        }.setRedirectUri("http://localhost/");
        doAnswer(invocation -> {
            final String redirectUri = invocation.getArgument(3);
            promptedRedirectUri.set(redirectUri);
            assertEquals(redirectUri, new GenericUrl(invocation.<String>getArgument(2)).getFirst("redirect_uri"));
            return "code";
        }).when(provider).prompt(eq(host), any(), anyString(), anyString(), anyString());
        assertEquals("a", service.authorize(CancelCallback.noop).getAccessToken());
        assertTrue(URI.create(promptedRedirectUri.get()).getPort() > 0);
        assertEquals(promptedRedirectUri.get(), tokenRequestRedirectUri.get());
        assertEquals("http://localhost/", service.getRedirectUri());
    }

    @Test(expected = LoginCanceledException.class)
    public void testAuthorizeScheduledDoesNotOpenBrowser() throws Exception {
        final OAuth2AuthorizationService service = new OAuth2AuthorizationService(new MockHttpTransport(), new Host(new TestProtocol()),
                "http://localhost/token", "http://localhost/authorize", "client", null, Collections.emptyList(), true,
                new DisabledLoginCallback());
        service.setFlowType(OAuth2AuthorizationService.FlowType.AuthorizationCode).authorize(new CancelCallback() {
            @Override
            public void verify() {
                //
            }

            @Override
            public BackgroundAction.Context getContext() {
                return BackgroundAction.Context.scheduled;
            }
        });
    }

    @Test
    public void testSaveUsernameFromClaims() throws Exception {
        final Host host = new Host(new TestProtocol());
        final OAuth2AuthorizationService service = new OAuth2AuthorizationService(new MockHttpTransport(), host,
                "http://localhost/token", "http://localhost/authorize", "client", null, Collections.emptyList(), true,
                new DisabledLoginCallback());
        service.save(new OAuthTokens("a", "r", Long.MAX_VALUE,
                idToken("{\"sub\":\"00000000-1111-2222-3333-444444444444\",\"preferred_username\":\"jane.doe@example.com\",\"oid\":\"11111111-2222-3333-4444-555555555555\"}")));
        assertEquals("jane.doe@example.com", host.getCredentials().getUsername());
    }

    @Test
    public void testSaveUsernameFromClaimsCustomOrder() throws Exception {
        final Host host = new Host(new TestProtocol());
        host.setProperty("oauth.username.claims", "oid preferred_username");
        final OAuth2AuthorizationService service = new OAuth2AuthorizationService(new MockHttpTransport(), host,
                "http://localhost/token", "http://localhost/authorize", "client", null, Collections.emptyList(), true,
                new DisabledLoginCallback());
        service.save(new OAuthTokens("a", "r", Long.MAX_VALUE,
                idToken("{\"sub\":\"00000000-1111-2222-3333-444444444444\",\"preferred_username\":\"jane.doe@example.com\",\"oid\":\"11111111-2222-3333-4444-555555555555\"}")));
        assertEquals("11111111-2222-3333-4444-555555555555", host.getCredentials().getUsername());
        // First claim not found in token
        service.save(new OAuthTokens("a", "r", Long.MAX_VALUE,
                idToken("{\"sub\":\"s\",\"preferred_username\":\"u\"}")));
        assertEquals("11111111-2222-3333-4444-555555555555", host.getCredentials().getUsername());
        host.getCredentials().setUsername(null);
        service.save(new OAuthTokens("a", "r", Long.MAX_VALUE,
                idToken("{\"sub\":\"s\",\"preferred_username\":\"u\"}")));
        assertEquals("u", host.getCredentials().getUsername());
    }

    @Test
    public void testSaveUsernameFromClaimsDisabled() throws Exception {
        final Host host = new Host(new TestProtocol());
        host.setProperty("oauth.username.claims.enable", String.valueOf(false));
        final OAuth2AuthorizationService service = new OAuth2AuthorizationService(new MockHttpTransport(), host,
                "http://localhost/token", "http://localhost/authorize", "client", null, Collections.emptyList(), true,
                new DisabledLoginCallback());
        service.save(new OAuthTokens("a", "r", Long.MAX_VALUE,
                idToken("{\"sub\":\"s\",\"preferred_username\":\"u\"}")));
        assertTrue(StringUtils.isBlank(host.getCredentials().getUsername()));
    }

    @Test
    public void testSaveUsernameConfiguredNotReplaced() throws Exception {
        final Host host = new Host(new TestProtocol());
        host.getCredentials().setUsername("configured");
        final OAuth2AuthorizationService service = new OAuth2AuthorizationService(new MockHttpTransport(), host,
                "http://localhost/token", "http://localhost/authorize", "client", null, Collections.emptyList(), true,
                new DisabledLoginCallback());
        service.save(new OAuthTokens("a", "r", Long.MAX_VALUE,
                idToken("{\"sub\":\"s\",\"preferred_username\":\"u\"}")));
        assertEquals("configured", host.getCredentials().getUsername());
    }

    /**
     * @return Unsigned ID token with payload
     */
    private static String idToken(final String payload) {
        final Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        return String.format("%s.%s.",
                encoder.encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8)),
                encoder.encodeToString(payload.getBytes(StandardCharsets.UTF_8)));
    }

}
