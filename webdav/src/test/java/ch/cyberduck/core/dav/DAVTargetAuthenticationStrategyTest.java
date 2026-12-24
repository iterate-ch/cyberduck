package ch.cyberduck.core.dav;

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

import org.apache.http.Header;
import org.apache.http.HttpHost;
import org.apache.http.HttpRequest;
import org.apache.http.HttpResponse;
import org.apache.http.HttpStatus;
import org.apache.http.HttpVersion;
import org.apache.http.auth.AUTH;
import org.apache.http.auth.AuthOption;
import org.apache.http.auth.AuthProtocolState;
import org.apache.http.auth.AuthScheme;
import org.apache.http.auth.AuthSchemeProvider;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.AuthState;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.config.AuthSchemes;
import org.apache.http.client.protocol.HttpClientContext;
import org.apache.http.config.RegistryBuilder;
import org.apache.http.impl.auth.BasicScheme;
import org.apache.http.impl.auth.BasicSchemeFactory;
import org.apache.http.impl.auth.DigestScheme;
import org.apache.http.impl.auth.DigestSchemeFactory;
import org.apache.http.impl.auth.HttpAuthenticator;
import org.apache.http.impl.auth.NTLMScheme;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.apache.http.message.BasicHeader;
import org.apache.http.message.BasicHttpRequest;
import org.apache.http.message.BasicHttpResponse;
import org.junit.Test;

import java.util.Map;
import java.util.Queue;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class DAVTargetAuthenticationStrategyTest {

    private static final HttpHost host = new HttpHost("example.net", 443, "https");

    @Test
    public void testCachable() throws Exception {
        final DAVTargetAuthenticationStrategy strategy = new DAVTargetAuthenticationStrategy();
        final BasicScheme basic = new BasicScheme();
        basic.processChallenge(new BasicHeader(AUTH.WWW_AUTH, "Basic realm=\"WebDAV\""));
        assertTrue(strategy.isCachable(basic));
        assertFalse(strategy.isCachable(new DigestScheme()));
        assertTrue(strategy.isCachable(this.digest()));
        assertFalse(strategy.isCachable(new NTLMScheme()));
        assertFalse(strategy.isCachable(null));
    }

    @Test
    public void testCacheDigestOnSuccess() throws Exception {
        final DAVTargetAuthenticationStrategy strategy = new DAVTargetAuthenticationStrategy();
        final HttpClientContext context = this.context();
        // Preemptive Basic
        context.getAuthCache().put(host, new BasicScheme());
        strategy.authSucceeded(host, this.digest(), context);
        assertTrue(AuthSchemes.DIGEST.equalsIgnoreCase(context.getAuthCache().get(host).getSchemeName()));
    }

    @Test
    public void testRemoveCachedSchemeNotInChallenge() throws Exception {
        final DAVTargetAuthenticationStrategy strategy = new DAVTargetAuthenticationStrategy();
        final HttpClientContext context = this.context();
        context.getAuthCache().put(host, new BasicScheme());
        final HttpResponse response = this.challenge();
        final Map<String, Header> challenges = strategy.getChallenges(host, response, context);
        assertFalse(strategy.select(challenges, host, response, context).isEmpty());
        assertNull(context.getAuthCache().get(host));
    }

    @Test
    public void testRetainCachedSchemeInChallenge() throws Exception {
        final DAVTargetAuthenticationStrategy strategy = new DAVTargetAuthenticationStrategy();
        final HttpClientContext context = this.context();
        context.getAuthCache().put(host, this.digest());
        final HttpResponse response = this.challenge();
        strategy.select(strategy.getChallenges(host, response, context), host, response, context);
        assertNotNull(context.getAuthCache().get(host));
    }

    @Test
    public void testSelectSharedDigest() throws Exception {
        final DAVTargetAuthenticationStrategy strategy = new DAVTargetAuthenticationStrategy();
        final HttpClientContext context = this.context();
        final HttpResponse response = this.challenge();
        final Queue<AuthOption> options = strategy.select(strategy.getChallenges(host, response, context), host, response, context);
        assertTrue(options.peek().getAuthScheme() instanceof DAVAuthCache.SharedDigestScheme);
        assertEquals("66e2dc982acc9", options.peek().getAuthScheme().getParameter("nonce"));
    }

    /**
     * Cached scheme rejected with new nonce without stale=true is repeated once
     */
    @Test
    public void testCachedDigestNewNonce() throws Exception {
        final DAVTargetAuthenticationStrategy strategy = new DAVTargetAuthenticationStrategy();
        final HttpClientContext context = this.cached(strategy);
        final HttpAuthenticator authenticator = new HttpAuthenticator();
        // Preemptive authentication with scheme from cache
        final AuthState state = this.preemptive(context);
        authenticator.generateAuthResponse(new BasicHttpRequest("PROPFIND", "/dav/"), state, context);
        assertTrue(authenticator.handleAuthChallenge(host, this.challenge("5f9a1b2c3d4e5"), strategy, state, context));
        assertEquals(AuthProtocolState.HANDSHAKE, state.getState());
        assertFalse(state.getAuthScheme().isComplete());
        // Repeated request with new nonce
        final HttpRequest repeated = new BasicHttpRequest("PROPFIND", "/dav/");
        authenticator.generateAuthResponse(repeated, state, context);
        assertTrue(repeated.getFirstHeader(AUTH.WWW_AUTH_RESP).getValue().contains("nonce=\"5f9a1b2c3d4e5\""));
        assertTrue(state.getAuthScheme().isComplete());
        // Success caches scheme with new nonce
        strategy.authSucceeded(host, state.getAuthScheme(), context);
        assertEquals("5f9a1b2c3d4e5", context.getAuthCache().get(host).getParameter("nonce"));
    }

    /**
     * Repeated request rejected again with new nonce fails for invalid credentials
     */
    @Test
    public void testCachedDigestNewNonceRejectedTwice() throws Exception {
        final DAVTargetAuthenticationStrategy strategy = new DAVTargetAuthenticationStrategy();
        final HttpClientContext context = this.cached(strategy);
        final HttpAuthenticator authenticator = new HttpAuthenticator();
        final AuthState state = this.preemptive(context);
        authenticator.generateAuthResponse(new BasicHttpRequest("PROPFIND", "/dav/"), state, context);
        assertTrue(authenticator.handleAuthChallenge(host, this.challenge("5f9a1b2c3d4e5"), strategy, state, context));
        authenticator.generateAuthResponse(new BasicHttpRequest("PROPFIND", "/dav/"), state, context);
        assertFalse(authenticator.handleAuthChallenge(host, this.challenge("7a8b9c0d1e2f3"), strategy, state, context));
        assertEquals(AuthProtocolState.FAILURE, state.getState());
        assertNull(context.getAuthCache().get(host));
    }

    /**
     * Cache keeps nonce from stale challenge after successful authentication
     */
    @Test
    public void testCachedDigestStaleNonce() throws Exception {
        final DAVTargetAuthenticationStrategy strategy = new DAVTargetAuthenticationStrategy();
        final HttpClientContext context = this.context();
        final HttpResponse response = this.challenge();
        final AuthScheme scheme = strategy.select(strategy.getChallenges(host, response, context), host, response, context).peek().getAuthScheme();
        scheme.authenticate(new UsernamePasswordCredentials("u", "p"), new BasicHttpRequest("HEAD", "/dav/"));
        strategy.authSucceeded(host, scheme, context);
        final HttpAuthenticator authenticator = new HttpAuthenticator();
        final AuthState state = this.preemptive(context);
        authenticator.generateAuthResponse(new BasicHttpRequest("PROPFIND", "/dav/"), state, context);
        final HttpResponse stale = new BasicHttpResponse(HttpVersion.HTTP_1_1, HttpStatus.SC_UNAUTHORIZED, "Unauthorized");
        stale.addHeader(AUTH.WWW_AUTH, "Digest realm=\"SabreDAV\",qop=\"auth\",nonce=\"5f9a1b2c3d4e5\",opaque=\"df58bdff8cf60599c939187d0b5c54de\",stale=true");
        assertTrue(authenticator.handleAuthChallenge(host, stale, strategy, state, context));
        assertEquals(AuthProtocolState.HANDSHAKE, state.getState());
        authenticator.generateAuthResponse(new BasicHttpRequest("PROPFIND", "/dav/"), state, context);
        strategy.authSucceeded(host, state.getAuthScheme(), context);
        // Next request uses new nonce from cache
        final HttpRequest next = new BasicHttpRequest("PUT", "/dav/file");
        authenticator.generateAuthResponse(next, this.preemptive(context), context);
        assertTrue(next.getFirstHeader(AUTH.WWW_AUTH_RESP).getValue().contains("nonce=\"5f9a1b2c3d4e5\""));
    }

    /**
     * Every concurrent request rejected with a new nonce is repeated with the nonce from its own challenge
     */
    @Test
    public void testCachedDigestNewNonceConcurrent() throws Exception {
        final DAVTargetAuthenticationStrategy strategy = new DAVTargetAuthenticationStrategy();
        final HttpClientContext context = this.cached(strategy);
        final HttpAuthenticator authenticator = new HttpAuthenticator();
        final AuthState first = this.preemptive(context);
        final AuthState second = this.preemptive(context);
        authenticator.generateAuthResponse(new BasicHttpRequest("PROPFIND", "/dav/"), first, context);
        authenticator.generateAuthResponse(new BasicHttpRequest("PROPFIND", "/dav/"), second, context);
        assertTrue(authenticator.handleAuthChallenge(host, this.challenge("5f9a1b2c3d4e5"), strategy, first, context));
        assertTrue(authenticator.handleAuthChallenge(host, this.challenge("7a8b9c0d1e2f3"), strategy, second, context));
        final HttpRequest firstRepeated = new BasicHttpRequest("PROPFIND", "/dav/");
        authenticator.generateAuthResponse(firstRepeated, first, context);
        assertTrue(firstRepeated.getFirstHeader(AUTH.WWW_AUTH_RESP).getValue().contains("nonce=\"5f9a1b2c3d4e5\""));
        final HttpRequest secondRepeated = new BasicHttpRequest("PROPFIND", "/dav/");
        authenticator.generateAuthResponse(secondRepeated, second, context);
        assertTrue(secondRepeated.getFirstHeader(AUTH.WWW_AUTH_RESP).getValue().contains("nonce=\"7a8b9c0d1e2f3\""));
        assertNotNull(context.getAuthCache().get(host));
    }

    /**
     * Request not repeated after challenge does not affect subsequent requests
     */
    @Test
    public void testCachedDigestNewNonceNotRepeated() throws Exception {
        final DAVTargetAuthenticationStrategy strategy = new DAVTargetAuthenticationStrategy();
        final HttpClientContext context = this.cached(strategy);
        final HttpAuthenticator authenticator = new HttpAuthenticator();
        final AuthState upload = this.preemptive(context);
        authenticator.generateAuthResponse(new BasicHttpRequest("PUT", "/dav/file"), upload, context);
        // Aborted with NonRepeatableRequestException after challenge
        assertTrue(authenticator.handleAuthChallenge(host, this.challenge("5f9a1b2c3d4e5"), strategy, upload, context));
        final AuthState next = this.preemptive(context);
        authenticator.generateAuthResponse(new BasicHttpRequest("PROPFIND", "/dav/"), next, context);
        assertTrue(authenticator.handleAuthChallenge(host, this.challenge("7a8b9c0d1e2f3"), strategy, next, context));
    }

    /**
     * Invalid credentials are only sent once with scheme not from cache
     */
    @Test
    public void testSelectedDigestNotRepeated() throws Exception {
        final DAVTargetAuthenticationStrategy strategy = new DAVTargetAuthenticationStrategy();
        final HttpClientContext context = this.context();
        final HttpAuthenticator authenticator = new HttpAuthenticator();
        final AuthState state = new AuthState();
        assertTrue(authenticator.handleAuthChallenge(host, this.challenge(), strategy, state, context));
        authenticator.generateAuthResponse(new BasicHttpRequest("HEAD", "/dav/"), state, context);
        assertFalse(authenticator.handleAuthChallenge(host, this.challenge("5f9a1b2c3d4e5"), strategy, state, context));
        assertEquals(AuthProtocolState.FAILURE, state.getState());
    }

    /**
     * Cache scheme selected for challenge after successful authentication
     */
    private HttpClientContext cached(final DAVTargetAuthenticationStrategy strategy) throws Exception {
        final HttpClientContext context = this.context();
        final HttpResponse response = this.challenge();
        final AuthScheme scheme = strategy.select(strategy.getChallenges(host, response, context), host, response, context).peek().getAuthScheme();
        scheme.authenticate(new UsernamePasswordCredentials("u", "p"), new BasicHttpRequest("HEAD", "/dav/"));
        strategy.authSucceeded(host, scheme, context);
        return context;
    }

    private AuthState preemptive(final HttpClientContext context) {
        final AuthState state = new AuthState();
        state.update(context.getAuthCache().get(host), new UsernamePasswordCredentials("u", "p"));
        assertEquals(AuthProtocolState.UNCHALLENGED, state.getState());
        return state;
    }

    private HttpResponse challenge(final String nonce) {
        final HttpResponse response = new BasicHttpResponse(HttpVersion.HTTP_1_1, HttpStatus.SC_UNAUTHORIZED, "Unauthorized");
        response.addHeader(AUTH.WWW_AUTH, String.format("Digest realm=\"SabreDAV\",qop=\"auth\",nonce=\"%s\",opaque=\"df58bdff8cf60599c939187d0b5c54de\"", nonce));
        return response;
    }

    private DigestScheme digest() throws Exception {
        final DigestScheme digest = new DigestScheme();
        digest.processChallenge(this.challenge().getFirstHeader(AUTH.WWW_AUTH));
        return digest;
    }

    private HttpResponse challenge() {
        final HttpResponse response = new BasicHttpResponse(HttpVersion.HTTP_1_1, HttpStatus.SC_UNAUTHORIZED, "Unauthorized");
        response.addHeader(AUTH.WWW_AUTH, "Digest realm=\"SabreDAV\",qop=\"auth\",nonce=\"66e2dc982acc9\",opaque=\"df58bdff8cf60599c939187d0b5c54de\"");
        return response;
    }

    private HttpClientContext context() {
        final HttpClientContext context = HttpClientContext.create();
        context.setAuthCache(new DAVAuthCache());
        final BasicCredentialsProvider credentials = new BasicCredentialsProvider();
        credentials.setCredentials(AuthScope.ANY, new UsernamePasswordCredentials("u", "p"));
        context.setCredentialsProvider(credentials);
        context.setAuthSchemeRegistry(RegistryBuilder.<AuthSchemeProvider>create()
                .register(AuthSchemes.BASIC, new BasicSchemeFactory())
                .register(AuthSchemes.DIGEST, new DigestSchemeFactory()).build());
        return context;
    }
}
