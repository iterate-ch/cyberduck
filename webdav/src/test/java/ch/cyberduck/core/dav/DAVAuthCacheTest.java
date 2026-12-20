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

import org.apache.http.HttpHost;
import org.apache.http.auth.AUTH;
import org.apache.http.auth.AuthScheme;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.impl.auth.BasicScheme;
import org.apache.http.message.BasicHeader;
import org.apache.http.message.BasicHttpRequest;
import org.apache.http.protocol.BasicHttpContext;
import org.junit.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class DAVAuthCacheTest {

    private static final HttpHost host = new HttpHost("example.net", 443, "https");

    @Test
    public void testDigestShared() throws Exception {
        final DAVAuthCache cache = new DAVAuthCache();
        final DAVTargetAuthenticationStrategy.RenewableDigestScheme digest = new DAVTargetAuthenticationStrategy.RenewableDigestScheme(StandardCharsets.UTF_8);
        digest.processChallenge(new BasicHeader(AUTH.WWW_AUTH, "Digest realm=\"WebDAV\",qop=\"auth\",nonce=\"66e2dc982acc9\",opaque=\"df58\""));
        cache.put(host, digest);
        assertSame(digest, cache.get(host));
        // Default port resolved
        assertSame(digest, cache.get(new HttpHost("example.net", -1, "https")));
        // Nonce count incremented for every request using the scheme from the cache
        assertTrue(this.authenticate(cache.get(host)).contains("nc=00000001"));
        assertTrue(this.authenticate(cache.get(host)).contains("nc=00000002"));
        assertTrue(this.authenticate(cache.get(host)).contains("nc=00000003"));
        cache.remove(host);
        assertNull(cache.get(host));
    }

    @Test
    public void testBasicCopy() {
        final DAVAuthCache cache = new DAVAuthCache();
        final BasicScheme basic = new BasicScheme();
        cache.put(host, basic);
        assertNotNull(cache.get(host));
        assertNotSame(basic, cache.get(host));
        cache.clear();
        assertNull(cache.get(host));
    }

    @Test
    public void testReplaceBasicWithDigest() throws Exception {
        final DAVAuthCache cache = new DAVAuthCache();
        cache.put(host, new BasicScheme());
        final DAVTargetAuthenticationStrategy.RenewableDigestScheme digest = new DAVTargetAuthenticationStrategy.RenewableDigestScheme(StandardCharsets.UTF_8);
        digest.processChallenge(new BasicHeader(AUTH.WWW_AUTH, "Digest realm=\"WebDAV\",qop=\"auth\",nonce=\"66e2dc982acc9\",opaque=\"df58\""));
        cache.put(host, digest);
        assertSame(digest, cache.get(host));
        cache.put(host, new BasicScheme());
        assertTrue(cache.get(host) instanceof BasicScheme);
    }

    private String authenticate(final AuthScheme scheme) throws Exception {
        return ((DAVTargetAuthenticationStrategy.RenewableDigestScheme) scheme).authenticate(
                new UsernamePasswordCredentials("u", "p"), new BasicHttpRequest("PUT", "/dav/f"), new BasicHttpContext()).getValue();
    }
}
