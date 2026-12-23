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
import org.apache.http.auth.AuthOption;
import org.apache.http.auth.AuthScheme;
import org.apache.http.auth.MalformedChallengeException;
import org.apache.http.client.AuthCache;
import org.apache.http.client.config.AuthSchemes;
import org.apache.http.client.protocol.HttpClientContext;
import org.apache.http.impl.auth.DigestScheme;
import org.apache.http.impl.client.TargetAuthenticationStrategy;
import org.apache.http.protocol.HttpContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.LinkedList;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;

/**
 * Each request is executed with a new context sharing the authentication cache of the client. Cache the scheme
 * accepted by the server for subsequent requests to authenticate preemptively. Request bodies streamed cannot be
 * repeated after a challenge when the body is sent before the final response is received.
 */
public class DAVTargetAuthenticationStrategy extends TargetAuthenticationStrategy {
    private static final Logger log = LogManager.getLogger(DAVTargetAuthenticationStrategy.class);

    /**
     * Cache Digest in addition to Basic. Connection based schemes such as NTLM and Negotiate are not cached.
     */
    @Override
    protected boolean isCachable(final AuthScheme authScheme) {
        if(authScheme == null || !authScheme.isComplete()) {
            return false;
        }
        final String name = authScheme.getSchemeName();
        return AuthSchemes.BASIC.equalsIgnoreCase(name) || AuthSchemes.DIGEST.equalsIgnoreCase(name);
    }

    /**
     * Remove cached scheme not offered in challenge by server. Not removed by HttpClient as the authentication state
     * remains unchallenged when authenticating preemptively with a scheme from the cache.
     */
    @Override
    public Queue<AuthOption> select(final Map<String, Header> challenges, final HttpHost host,
                                    final HttpResponse response, final HttpContext context) throws MalformedChallengeException {
        final AuthCache cache = HttpClientContext.adapt(context).getAuthCache();
        if(cache != null) {
            final AuthScheme cached = cache.get(host);
            if(cached != null && !challenges.containsKey(cached.getSchemeName().toLowerCase(Locale.ROOT))) {
                log.debug("Remove cached {} scheme not offered in challenge from {}", cached.getSchemeName(), host);
                cache.remove(host);
            }
        }
        final Queue<AuthOption> options = new LinkedList<>();
        for(AuthOption option : super.select(challenges, host, response, context)) {
            if(option.getAuthScheme() instanceof DigestScheme && !(option.getAuthScheme() instanceof DAVAuthCache.SharedDigestScheme)) {
                // Replace with scheme that can be shared by concurrent requests when cached
                final DAVAuthCache.SharedDigestScheme digest = new DAVAuthCache.SharedDigestScheme(((DigestScheme) option.getAuthScheme()).getCredentialsCharset());
                digest.processChallenge(challenges.get(AuthSchemes.DIGEST.toLowerCase(Locale.ROOT)));
                options.add(new AuthOption(digest, option.getCredentials()));
            }
            else {
                options.add(option);
            }
        }
        return options;
    }
}
