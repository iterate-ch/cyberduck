package ch.cyberduck.core.ocs;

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
import ch.cyberduck.core.Host;
import ch.cyberduck.core.dav.DAVClient;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.http.DefaultHttpResponseExceptionMappingService;
import ch.cyberduck.core.http.HttpExceptionMappingService;
import ch.cyberduck.core.nextcloud.NextcloudHomeFeature;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpStatus;
import org.apache.http.client.HttpResponseException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;

/**
 * Resolve the user identifier of the authenticated account. The identifier used in WebDAV paths does not necessarily
 * match the login name, e.g. when logging in with an e-mail address or when the username is set from ID token claims.
 */
public class OcsUserService {
    private static final Logger log = LogManager.getLogger(OcsUserService.class);

    private final Host host;
    private final DAVClient client;

    public OcsUserService(final Host host, final DAVClient client) {
        this.host = host;
        this.client = client;
    }

    /**
     * Save user identifier in credentials to build WebDAV paths
     *
     * @see NextcloudHomeFeature#USER_ID_PROPERTY
     */
    public void resolve() throws BackgroundException {
        final Credentials credentials = host.getCredentials();
        if(credentials.isAnonymousLogin()) {
            log.debug("Skip retrieving user for anonymous login to {}", host);
            credentials.setProperty(NextcloudHomeFeature.USER_ID_PROPERTY, null);
            return;
        }
        try {
            final OcsUserRequest request = new OcsUserRequest(host);
            log.debug("Query OCS user at {}", request);
            final String id = client.execute(request, new OcsUserResponseHandler());
            if(StringUtils.isBlank(id)) {
                log.warn("Missing user identifier in response for {}", host);
                credentials.setProperty(NextcloudHomeFeature.USER_ID_PROPERTY, null);
                return;
            }
            log.debug("Set user identifier to {} from server", id);
            credentials.setProperty(NextcloudHomeFeature.USER_ID_PROPERTY, id);
            if(host.getProtocol().isOAuthConfigurable()) {
                // Username set from ID token claims is not used for authentication
                if(!StringUtils.equals(credentials.getUsername(), id)) {
                    log.debug("Set username to {} from server", id);
                    credentials.setUsername(id);
                }
            }
        }
        catch(HttpResponseException e) {
            if(e.getStatusCode() == HttpStatus.SC_UNAUTHORIZED) {
                throw new DefaultHttpResponseExceptionMappingService().map(e);
            }
            // Fallback to login name for WebDAV paths
            log.warn("Failure {} retrieving user for {}", e, host);
            credentials.setProperty(NextcloudHomeFeature.USER_ID_PROPERTY, null);
        }
        catch(IOException e) {
            throw new HttpExceptionMappingService().map(e);
        }
    }
}
