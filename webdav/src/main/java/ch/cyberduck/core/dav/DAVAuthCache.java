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
import org.apache.http.auth.AuthScheme;
import org.apache.http.client.AuthCache;
import org.apache.http.conn.SchemePortResolver;
import org.apache.http.conn.UnsupportedSchemeException;
import org.apache.http.impl.client.BasicAuthCache;
import org.apache.http.impl.conn.DefaultSchemePortResolver;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Share Digest scheme between requests instead of a serialized copy for every request. The nonce count of the
 * shared scheme is incremented with every request as required by servers rejecting a repeated nonce count.
 */
public class DAVAuthCache implements AuthCache {

    private final BasicAuthCache copies = new BasicAuthCache();
    private final Map<HttpHost, AuthScheme> shared = new ConcurrentHashMap<>();
    private final SchemePortResolver resolver = DefaultSchemePortResolver.INSTANCE;

    @Override
    public void put(final HttpHost host, final AuthScheme scheme) {
        if(scheme instanceof DAVTargetAuthenticationStrategy.RenewableDigestScheme) {
            copies.remove(host);
            shared.put(this.key(host), scheme);
        }
        else {
            shared.remove(this.key(host));
            copies.put(host, scheme);
        }
    }

    @Override
    public AuthScheme get(final HttpHost host) {
        final AuthScheme scheme = shared.get(this.key(host));
        if(scheme != null) {
            return scheme;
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
}
