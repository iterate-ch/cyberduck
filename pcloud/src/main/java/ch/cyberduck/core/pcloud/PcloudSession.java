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

import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DefaultIOExceptionMappingService;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.ListService;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.LoginFailureException;
import ch.cyberduck.core.features.AttributesFinder;
import ch.cyberduck.core.features.Copy;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Directory;
import ch.cyberduck.core.features.FileIdProvider;
import ch.cyberduck.core.features.Move;
import ch.cyberduck.core.features.Quota;
import ch.cyberduck.core.features.Read;
import ch.cyberduck.core.features.Share;
import ch.cyberduck.core.features.Thumbnail;
import ch.cyberduck.core.features.Touch;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.http.CustomServiceUnavailableRetryStrategy;
import ch.cyberduck.core.http.HttpSession;
import ch.cyberduck.core.oauth.OAuth2ErrorResponseInterceptor;
import ch.cyberduck.core.pcloud.model.PcloudUserInfoResponse;
import ch.cyberduck.core.proxy.ProxyFinder;
import ch.cyberduck.core.ssl.X509KeyManager;
import ch.cyberduck.core.ssl.X509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;

public class PcloudSession extends HttpSession<CloseableHttpClient> {
    private static final Logger log = LogManager.getLogger(PcloudSession.class);

    /**
     * Host property with API hostname for data region of account
     */
    public static final String API_HOSTNAME_PROPERTY = "pcloud.api.hostname";

    /**
     * API hosts for data regions in United States and Europe
     */
    private static final String US_API_HOSTNAME = "api.pcloud.com";
    private static final String EU_API_HOSTNAME = "eapi.pcloud.com";

    /**
     * Invalid access token. Also returned for valid token of account in other data region
     */
    private static final int INVALID_ACCESS_TOKEN = 2094;

    private final PcloudFileidProvider fileid = new PcloudFileidProvider(this);

    private PcloudOAuth2RequestInterceptor authorizationService;

    public PcloudSession(final Host host, final X509TrustManager trust, final X509KeyManager key) {
        super(host, trust, key);
    }

    /**
     * @return API hostname for data region of account
     */
    public String getApiHostname() {
        return toApiHostname(host);
    }

    /**
     * @return API hostname saved for bookmark or default hostname
     */
    public static String toApiHostname(final Host host) {
        return StringUtils.defaultIfBlank(host.getProperty(API_HOSTNAME_PROPERTY), host.getHostname());
    }

    @Override
    public CloseableHttpClient connect(final ProxyFinder proxy, final HostKeyCallback key, final LoginCallback prompt, final CancelCallback cancel) throws ConnectionCanceledException {
        final HttpClientBuilder configuration = builder.build(proxy, this, prompt);
        authorizationService = new PcloudOAuth2RequestInterceptor(configuration.build(), host, prompt, cancel);
        authorizationService.setRedirectUri(host.getProtocol().getOAuthRedirectUrl());
        configuration.addInterceptorLast(authorizationService);
        configuration.setServiceUnavailableRetryStrategy(new CustomServiceUnavailableRetryStrategy(host,
                new OAuth2ErrorResponseInterceptor(host, authorizationService, cancel)));
        return configuration.build();
    }

    @Override
    public void login(final LoginCallback prompt, final CancelCallback cancel) throws BackgroundException {
        final Credentials credentials = host.getCredentials();
        credentials.setOauth(authorizationService.validate(credentials.getOauth(), cancel));
        PcloudUserInfoResponse info;
        try {
            info = this.userinfo();
        }
        catch(LoginFailureException e) {
            // Access token revoked. No refresh token is issued
            log.warn("Failure {} validating saved access token. Start new authorization flow", e.getMessage());
            credentials.setOauth(authorizationService.save(authorizationService.authorize(cancel)));
            info = this.userinfo();
        }
        credentials.setUsername(info.email);
    }

    private PcloudUserInfoResponse userinfo() throws BackgroundException {
        try {
            return new PcloudApiClient(this).get("userinfo", PcloudUserInfoResponse.class);
        }
        catch(PcloudApiException e) {
            if(INVALID_ACCESS_TOKEN == e.getCode()) {
                // Access token is only valid for API host of data region of account. Saved tokens are found
                // without API hostname when not connecting with bookmark
                final String previous = this.getApiHostname();
                final String other = StringUtils.equalsIgnoreCase(previous, US_API_HOSTNAME) ? EU_API_HOSTNAME : US_API_HOSTNAME;
                log.warn("Retry with API host {} of other data region after failure {}", other, e.getMessage());
                host.setProperty(API_HOSTNAME_PROPERTY, other);
                try {
                    return new PcloudApiClient(this).get("userinfo", PcloudUserInfoResponse.class);
                }
                catch(IOException f) {
                    log.warn("Failure {} with API host {}. Restore {}", f.getMessage(), other, previous);
                    host.setProperty(API_HOSTNAME_PROPERTY, previous);
                }
            }
            throw new PcloudExceptionMappingService(fileid).map(e);
        }
        catch(IOException e) {
            throw new PcloudExceptionMappingService(fileid).map(e);
        }
    }

    @Override
    public void disconnect() throws BackgroundException {
        try {
            fileid.clear();
            if(client != null) {
                client.close();
            }
        }
        catch(IOException e) {
            throw new DefaultIOExceptionMappingService().map(e);
        }
        finally {
            super.disconnect();
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T _getFeature(final Class<T> type) {
        if(type == FileIdProvider.class) {
            return (T) fileid;
        }
        if(type == ListService.class) {
            return (T) new PcloudListService(this, fileid);
        }
        if(type == AttributesFinder.class) {
            return (T) new PcloudAttributesFinderFeature(this, fileid);
        }
        if(type == Read.class) {
            return (T) new PcloudReadFeature(this, fileid);
        }
        if(type == Write.class) {
            return (T) new PcloudWriteFeature(this, fileid);
        }
        if(type == Touch.class) {
            return (T) new PcloudTouchFeature(this);
        }
        if(type == Directory.class) {
            return (T) new PcloudDirectoryFeature(this, fileid);
        }
        if(type == Delete.class) {
            return (T) new PcloudDeleteFeature(this, fileid);
        }
        if(type == Move.class) {
            return (T) new PcloudMoveFeature(this, fileid);
        }
        if(type == Copy.class) {
            return (T) new PcloudCopyFeature(this, fileid);
        }
        if(type == Quota.class) {
            return (T) new PcloudQuotaFeature(this);
        }
        if(type == Share.class) {
            return (T) new PcloudShareFeature(this, fileid);
        }
        if(type == Thumbnail.class) {
            return (T) new PcloudThumbnailFeature(this, fileid);
        }
        return super._getFeature(type);
    }
}
