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

import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DisabledLoginCallback;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.TestProtocol;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.LoginCanceledException;

import org.junit.Test;

import java.net.HttpURLConnection;
import java.net.URI;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

public class BrowserOAuth2AuthorizationCodeProviderTest {

    @Test
    public void testAuthorizeKeepsRedirectParameters() throws Exception {
        final String redirect = OAuth2AuthorizationService.toRedirectUri("http://127.0.0.1/oauth/callback");
        // Default provider delegating to loopback provider for redirect URI
        final BrowserOAuth2AuthorizationCodeProvider provider = new BrowserOAuth2AuthorizationCodeProvider() {
            @Override
            protected OAuth2AuthorizationCodeProvider loopback() {
                return new LoopbackOAuth2AuthorizationCodeProvider() {
                    @Override
                    protected void open(final String url) {
                        // Requests are sent by the login callback once the listener is ready.
                    }
                };
            }
        };
        final OAuth2AuthorizationResponse authorization = provider.authorize(new Host(new TestProtocol(), "localhost"), new DisabledLoginCallback() {
            @Override
            public void await(final CountDownLatch signal, final Host bookmark, final String title, final String message) throws ConnectionCanceledException {
                try {
                    final HttpURLConnection valid = (HttpURLConnection) URI.create(redirect + "?code=secret-code&locationid=2&hostname=eapi.pcloud.com&state=expected").toURL().openConnection();
                    valid.setInstanceFollowRedirects(false);
                    valid.setConnectTimeout(5000);
                    valid.setReadTimeout(5000);
                    assertEquals(302, valid.getResponseCode());
                    valid.disconnect();
                    assertTrue(signal.await(5, TimeUnit.SECONDS));
                }
                catch(Exception e) {
                    throw new LoginCanceledException(e);
                }
            }
        }, "https://localhost/authorize", redirect, "expected");
        assertEquals("secret-code", authorization.getCode());
        assertEquals("eapi.pcloud.com", authorization.getParameter("hostname"));
        assertEquals("2", authorization.getParameter("locationid"));
    }

    @Test
    public void testPromptProviderAuthorize() throws Exception {
        final PromptOAuth2AuthorizationCodeProvider provider = new PromptOAuth2AuthorizationCodeProvider() {
            @Override
            protected void open(final String url) {
                //
            }
        };
        final OAuth2AuthorizationResponse authorization = provider.authorize(new Host(new TestProtocol(), "localhost"), new DisabledLoginCallback() {
            @Override
            public Credentials prompt(final Host bookmark, final String title, final String reason, final LoginOptions options) {
                return new Credentials().setPassword("pasted-code");
            }
        }, "https://localhost/authorize", OAuth2AuthorizationService.OOB_REDIRECT_URI, "expected");
        assertEquals("pasted-code", authorization.getCode());
        assertTrue(authorization.getParameters().isEmpty());
    }
}
