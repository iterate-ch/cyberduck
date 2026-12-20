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
import org.apache.http.HttpResponse;
import org.apache.http.HttpStatus;
import org.apache.http.HttpVersion;
import org.apache.http.auth.AUTH;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.config.AuthSchemes;
import org.apache.http.client.protocol.HttpClientContext;
import org.apache.http.config.RegistryBuilder;
import org.apache.http.auth.AuthSchemeProvider;
import org.apache.http.impl.auth.BasicScheme;
import org.apache.http.impl.auth.BasicSchemeFactory;
import org.apache.http.impl.auth.DigestScheme;
import org.apache.http.impl.auth.DigestSchemeFactory;
import org.apache.http.impl.auth.NTLMScheme;
import org.apache.http.impl.client.BasicAuthCache;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.apache.http.message.BasicHeader;
import org.apache.http.message.BasicHttpResponse;
import org.junit.Test;

import java.util.Map;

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
        context.setAuthCache(new BasicAuthCache());
        final BasicCredentialsProvider credentials = new BasicCredentialsProvider();
        credentials.setCredentials(AuthScope.ANY, new UsernamePasswordCredentials("u", "p"));
        context.setCredentialsProvider(credentials);
        context.setAuthSchemeRegistry(RegistryBuilder.<AuthSchemeProvider>create()
                .register(AuthSchemes.BASIC, new BasicSchemeFactory())
                .register(AuthSchemes.DIGEST, new DigestSchemeFactory()).build());
        return context;
    }
}
