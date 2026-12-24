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

import ch.cyberduck.core.Host;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.LoginCanceledException;
import ch.cyberduck.core.exception.LoginFailureException;
import ch.cyberduck.core.oauth.OAuth2AuthorizationResponse;
import ch.cyberduck.core.oauth.OAuth2RequestInterceptor;
import ch.cyberduck.core.pcloud.model.PcloudTokenResponse;
import ch.cyberduck.core.threading.CancelCallback;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpEntity;
import org.apache.http.HttpException;
import org.apache.http.HttpRequest;
import org.apache.http.client.HttpClient;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpRequestWrapper;
import org.apache.http.client.utils.URIBuilder;
import org.apache.http.impl.client.AbstractResponseHandler;
import org.apache.http.message.BasicNameValuePair;
import org.apache.http.protocol.HttpContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import com.google.api.client.auth.oauth2.AuthorizationCodeFlow;
import com.google.api.client.auth.openidconnect.IdTokenResponse;

/**
 * Obtain access token from API host in data region of account passed as <code>hostname</code> parameter with the
 * redirect from the authorization server. Access tokens do not expire and no refresh token is issued.
 *
 * @see <a href="https://docs.pcloud.com/methods/oauth_2.0/authorize.html">authorize</a>
 * @see <a href="https://docs.pcloud.com/methods/oauth_2.0/oauth2_token.html">oauth2_token</a>
 */
public class PcloudOAuth2RequestInterceptor extends OAuth2RequestInterceptor {
    private static final Logger log = LogManager.getLogger(PcloudOAuth2RequestInterceptor.class);

    /**
     * Domain of API hosts for all data regions
     */
    private static final String DOMAIN = ".pcloud.com";

    private final HttpClient client;
    private final Host host;

    public PcloudOAuth2RequestInterceptor(final HttpClient client, final Host host, final LoginCallback prompt, final CancelCallback cancel) throws LoginCanceledException {
        super(client, host, prompt, cancel);
        this.client = client;
        this.host = host;
    }

    /**
     * Only add access token to requests for API host and not storage servers for downloads
     */
    @Override
    public void process(final HttpRequest request, final HttpContext context) throws HttpException, IOException {
        if(request instanceof HttpRequestWrapper) {
            final HttpRequestWrapper wrapper = (HttpRequestWrapper) request;
            if(null != wrapper.getTarget()) {
                if(StringUtils.equalsIgnoreCase(wrapper.getTarget().getHostName(), PcloudSession.toApiHostname(host))) {
                    super.process(request, context);
                }
            }
        }
    }

    @Override
    protected IdTokenResponse exchangeToken(final AuthorizationCodeFlow flow, final OAuth2AuthorizationResponse authorization, final String redirectUri) throws BackgroundException {
        final String hostname = this.toHostname(authorization.getParameter("hostname"));
        log.debug("Request tokens from {} for location {}", hostname, authorization.getParameter("locationid"));
        try {
            final HttpPost request = new HttpPost(PcloudApiClient.build(new URIBuilder()
                    .setScheme(Scheme.https.name()).setHost(hostname).setPath("/oauth2_token")));
            // Send client secret in body and not in query string
            request.setEntity(new UrlEncodedFormEntity(Arrays.asList(
                    new BasicNameValuePair("client_id", this.getClientid()),
                    new BasicNameValuePair("client_secret", this.getClientsecret()),
                    new BasicNameValuePair("code", authorization.getCode())), StandardCharsets.UTF_8));
            final PcloudTokenResponse response = client.execute(request, new AbstractResponseHandler<PcloudTokenResponse>() {
                @Override
                public PcloudTokenResponse handleEntity(final HttpEntity entity) throws IOException {
                    return PcloudApiClient.read(entity.getContent(), PcloudTokenResponse.class);
                }
            });
            // Remember API host for data region of account
            host.setProperty(PcloudSession.API_HOSTNAME_PROPERTY, hostname);
            return new IdTokenResponse()
                    .setAccessToken(response.access_token)
                    .setTokenType(StringUtils.defaultIfBlank(response.token_type, "bearer"));
        }
        catch(PcloudApiException e) {
            // Invalid or expired authorization code
            throw new LoginFailureException(e.getError(), e);
        }
        catch(IOException e) {
            throw new PcloudExceptionMappingService(null).map(e);
        }
    }

    /**
     * @param parameter Hostname parameter from redirect
     * @return API hostname for data region of account or default hostname when missing or not in pCloud domain
     */
    protected String toHostname(final String parameter) {
        if(StringUtils.isBlank(parameter)) {
            log.warn("Missing hostname in redirect for {}", host);
            return PcloudSession.toApiHostname(host);
        }
        if(!StringUtils.endsWithIgnoreCase(parameter, DOMAIN) || !StringUtils.containsOnly(StringUtils.lowerCase(parameter), "abcdefghijklmnopqrstuvwxyz0123456789.-")) {
            log.warn("Ignore hostname {} in redirect not in domain {}", parameter, DOMAIN);
            return PcloudSession.toApiHostname(host);
        }
        return StringUtils.lowerCase(parameter);
    }
}
