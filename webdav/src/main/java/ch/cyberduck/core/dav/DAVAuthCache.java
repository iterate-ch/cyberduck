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

import org.apache.commons.lang3.StringUtils;
import org.apache.http.Header;
import org.apache.http.HttpHost;
import org.apache.http.HttpRequest;
import org.apache.http.auth.AuthScheme;
import org.apache.http.auth.AuthenticationException;
import org.apache.http.auth.ContextAwareAuthScheme;
import org.apache.http.auth.Credentials;
import org.apache.http.auth.MalformedChallengeException;
import org.apache.http.client.AuthCache;
import org.apache.http.conn.SchemePortResolver;
import org.apache.http.conn.UnsupportedSchemeException;
import org.apache.http.impl.auth.DigestScheme;
import org.apache.http.impl.client.BasicAuthCache;
import org.apache.http.impl.conn.DefaultSchemePortResolver;
import org.apache.http.protocol.BasicHttpContext;
import org.apache.http.protocol.HttpContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.nio.charset.Charset;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Share Digest scheme between requests instead of a serialized copy for every request. The nonce count of the
 * shared scheme is incremented with every request as required by servers rejecting a repeated nonce count.
 */
public class DAVAuthCache implements AuthCache {
    private static final Logger log = LogManager.getLogger(DAVAuthCache.class);

    private final BasicAuthCache copies = new BasicAuthCache();
    private final Map<HttpHost, SharedDigestScheme> shared = new ConcurrentHashMap<>();
    private final SchemePortResolver resolver = DefaultSchemePortResolver.INSTANCE;

    @Override
    public void put(final HttpHost host, final AuthScheme scheme) {
        if(scheme instanceof PreemptiveDigestScheme) {
            this.put(host, ((PreemptiveDigestScheme) scheme).current);
        }
        else if(scheme instanceof SharedDigestScheme) {
            copies.remove(host);
            shared.put(this.key(host), (SharedDigestScheme) scheme);
        }
        else {
            shared.remove(this.key(host));
            copies.put(host, scheme);
        }
    }

    @Override
    public AuthScheme get(final HttpHost host) {
        final SharedDigestScheme scheme = shared.get(this.key(host));
        if(scheme != null) {
            return new PreemptiveDigestScheme(scheme);
        }
        return copies.get(host);
    }

    @Override
    public void remove(final HttpHost host) {
        shared.remove(this.key(host));
        copies.remove(host);
    }

    @Override
    public void clear() {
        shared.clear();
        copies.clear();
    }

    /**
     * @return Host with default port of scheme if missing
     */
    private HttpHost key(final HttpHost host) {
        if(host.getPort() <= 0) {
            try {
                return new HttpHost(host.getHostName(), resolver.resolve(host), host.getSchemeName());
            }
            catch(UnsupportedSchemeException e) {
                return host;
            }
        }
        return host;
    }

    /**
     * Digest scheme incrementing the nonce count when used by concurrent requests
     */
    static final class SharedDigestScheme extends DigestScheme {
        SharedDigestScheme(final Charset charset) {
            super(charset);
        }

        @Override
        public synchronized Header authenticate(final Credentials credentials, final HttpRequest request, final HttpContext context) throws AuthenticationException {
            return super.authenticate(credentials, request, context);
        }
    }

    /**
     * Digest scheme from cache used by a single request. When rejected by the server, the request continues with its
     * own scheme for the nonce received in the challenge and does not change the scheme shared with other requests.
     * HttpClient does not repeat a request rejected with a new nonce but without <code>stale=true</code> when
     * authenticated with a scheme from the cache.
     */
    static final class PreemptiveDigestScheme implements ContextAwareAuthScheme {
        private SharedDigestScheme current;
        /**
         * Only repeat request once with new nonce to fail for invalid credentials
         */
        private boolean renewed;
        /**
         * Challenge received but not yet answered
         */
        private boolean repeat;

        PreemptiveDigestScheme(final SharedDigestScheme shared) {
            this.current = shared;
        }

        @Override
        public void processChallenge(final Header header) throws MalformedChallengeException {
            final SharedDigestScheme next = new SharedDigestScheme(current.getCredentialsCharset());
            next.processChallenge(header);
            if(!next.isComplete()) {
                // Always repeat for stale nonce
                repeat = true;
            }
            else if(!renewed && !StringUtils.equals(current.getParameter("nonce"), next.getParameter("nonce"))) {
                log.debug("Repeat request with new nonce in challenge");
                renewed = true;
                repeat = true;
            }
            current = next;
        }

        @Override
        public boolean isComplete() {
            return !repeat;
        }

        @Override
        public Header authenticate(final Credentials credentials, final HttpRequest request, final HttpContext context) throws AuthenticationException {
            repeat = false;
            return current.authenticate(credentials, request, context);
        }

        @Override
        @Deprecated
        public Header authenticate(final Credentials credentials, final HttpRequest request) throws AuthenticationException {
            return this.authenticate(credentials, request, new BasicHttpContext());
        }

        @Override
        public String getSchemeName() {
            return current.getSchemeName();
        }

        @Override
        public String getParameter(final String name) {
            return current.getParameter(name);
        }

        @Override
        public String getRealm() {
            return current.getRealm();
        }

        @Override
        public boolean isConnectionBased() {
            return current.isConnectionBased();
        }
    }
}
