package ch.cyberduck.core.dav;

/*
 * Copyright (c) 2002-2011 David Kocher. All rights reserved.
 *
 * http://cyberduck.ch/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * Bug fixes, suggestions and comments should be sent to:
 * dkocher@cyberduck.ch
 */

import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.HostUrlProvider;
import ch.cyberduck.core.ListService;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.ProtocolFactory;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.dav.microsoft.MicrosoftIISDAVAttributesFinderFeature;
import ch.cyberduck.core.dav.microsoft.MicrosoftIISDAVFindFeature;
import ch.cyberduck.core.dav.microsoft.MicrosoftIISDAVListService;
import ch.cyberduck.core.dav.microsoft.MicrosoftIISDAVReadFeature;
import ch.cyberduck.core.dav.microsoft.MicrosoftIISDAVTimestampFeature;
import ch.cyberduck.core.dav.microsoft.MicrosoftIISFeaturesResponseHandler;
import ch.cyberduck.core.dav.sabre.SabreDAVFeaturesResponseHandler;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.ListCanceledException;
import ch.cyberduck.core.exception.LoginCanceledException;
import ch.cyberduck.core.features.*;
import ch.cyberduck.core.http.CustomServiceUnavailableRetryStrategy;
import ch.cyberduck.core.http.HttpExceptionMappingService;
import ch.cyberduck.core.http.HttpSession;
import ch.cyberduck.core.http.PreferencesRedirectCallback;
import ch.cyberduck.core.http.RedirectCallback;
import ch.cyberduck.core.oauth.OAuth2AuthorizationService;
import ch.cyberduck.core.oauth.OAuth2ErrorResponseInterceptor;
import ch.cyberduck.core.oauth.OAuth2RequestInterceptor;
import ch.cyberduck.core.preferences.PreferencesReader;
import ch.cyberduck.core.proxy.ProxyFinder;
import ch.cyberduck.core.shared.DefaultPathHomeFeature;
import ch.cyberduck.core.shared.DelegatingHomeFeature;
import ch.cyberduck.core.ssl.X509KeyManager;
import ch.cyberduck.core.ssl.X509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.Header;
import org.apache.http.HttpHeaders;
import org.apache.http.HttpResponse;
import org.apache.http.HttpResponseInterceptor;
import org.apache.http.HttpStatus;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.NTCredentials;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.config.AuthSchemes;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.Configurable;
import org.apache.http.client.methods.HttpHead;
import org.apache.http.client.methods.HttpOptions;
import org.apache.http.impl.auth.win.CurrentWindowsCredentials;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.protocol.HttpContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.Charset;
import java.text.MessageFormat;
import java.util.Arrays;

import com.github.sardine.impl.SardineException;
import com.github.sardine.impl.handler.ValidatingResponseHandler;

public class DAVSession extends HttpSession<DAVClient> {
    private static final Logger log = LogManager.getLogger(DAVSession.class);

    private final RedirectCallback redirect;
    private final HttpCapabilities capabilities = new HttpCapabilities(preferences);

    private OAuth2RequestInterceptor authorizationService;

    public DAVSession(final Host host, final X509TrustManager trust, final X509KeyManager key) {
        this(host, trust, key, new PreferencesRedirectCallback());
    }

    public DAVSession(final Host host, final X509TrustManager trust, final X509KeyManager key, final RedirectCallback redirect) {
        super(host, trust, key);
        this.redirect = redirect;
    }

    @Override
    protected DAVClient connect(final ProxyFinder proxy, final HostKeyCallback key, final LoginCallback prompt, final CancelCallback cancel) throws BackgroundException {
        final HttpClientBuilder configuration = this.getConfiguration(proxy, prompt, cancel);
        return new DAVClient(new HostUrlProvider().withUsername(false).get(host), configuration);
    }

    protected HttpClientBuilder getConfiguration(final ProxyFinder proxy, final LoginCallback prompt, final CancelCallback cancel) throws ConnectionCanceledException {
        final HttpClientBuilder configuration = builder.build(proxy, this, prompt);
        if(host.getProtocol().isOAuthConfigurable()) {
            authorizationService = new OAuth2RequestInterceptor(configuration.build(), host, prompt, cancel)
                    .setRedirectUri(host.getProtocol().getOAuthRedirectUrl());
            if(host.getProtocol().getAuthorization() != null) {
                authorizationService.setFlowType(OAuth2AuthorizationService.FlowType.valueOf(host.getProtocol().getAuthorization()));
            }
            configuration.addInterceptorLast(authorizationService);
            configuration.setServiceUnavailableRetryStrategy(new CustomServiceUnavailableRetryStrategy(host,
                    new OAuth2ErrorResponseInterceptor(host, authorizationService, cancel)));
        }
        // Reuse Digest scheme accepted by server in subsequent requests
        configuration.setTargetAuthenticationStrategy(new DAVTargetAuthenticationStrategy());
        configuration.setRedirectStrategy(new DAVRedirectStrategy(redirect));
        configuration.addInterceptorLast(new MicrosoftIISPersistentAuthResponseInterceptor());
        return configuration;
    }

    @Override
    public void disconnect() throws BackgroundException {
        try {
            if(client != null) {
                client.shutdown();
            }
        }
        catch(IOException e) {
            throw new HttpExceptionMappingService().map(e);
        }
        super.disconnect();
    }

    @Override
    public void login(final LoginCallback prompt, final CancelCallback cancel) throws BackgroundException {
        final Credentials credentials = host.getCredentials();
        if(host.getProtocol().isOAuthConfigurable()) {
            credentials.setOauth(authorizationService.validate(credentials.getOauth(), cancel));
        }
        if(host.getProtocol().isTokenConfigurable()) {
            for(String scheme : Arrays.asList(AuthSchemes.NTLM, AuthSchemes.SPNEGO)) {
                log.debug("Set {} credentials {} for {}", CurrentWindowsCredentials.INSTANCE, credentials, scheme);
                client.setCredentials(
                        new AuthScope(AuthScope.ANY_HOST, AuthScope.ANY_PORT, AuthScope.ANY_REALM, scheme),
                        CurrentWindowsCredentials.INSTANCE
                );
            }
        }
        if(host.getProtocol().isPasswordConfigurable()) {
            final String domain, username;
            if(credentials.getUsername().contains("\\")) {
                domain = StringUtils.substringBefore(credentials.getUsername(), "\\");
                username = StringUtils.substringAfter(credentials.getUsername(), "\\");
                log.debug("Parsed domain {} and username {}", domain, username);
            }
            else {
                username = credentials.getUsername();
                domain = preferences.getProperty("webdav.ntlm.domain");
            }
            for(String scheme : Arrays.asList(AuthSchemes.NTLM, AuthSchemes.SPNEGO)) {
                log.debug("Set NT credentials {} for {}", credentials, scheme);
                client.setCredentials(
                        new AuthScope(AuthScope.ANY_HOST, AuthScope.ANY_PORT, AuthScope.ANY_REALM, scheme),
                        new NTCredentials(username, credentials.getPassword(),
                                preferences.getProperty("webdav.ntlm.workstation"), domain)

                );
            }
            for(String scheme : Arrays.asList(AuthSchemes.BASIC, AuthSchemes.DIGEST, AuthSchemes.KERBEROS)) {
                log.debug("Set username/password credentials {} for {}", credentials, scheme);
                client.setCredentials(
                        new AuthScope(AuthScope.ANY_HOST, AuthScope.ANY_PORT, AuthScope.ANY_REALM, scheme),
                        new UsernamePasswordCredentials(username, credentials.getPassword()));
            }
            if(preferences.getBoolean("webdav.basic.preemptive")) {
                client.enablePreemptiveAuthentication(host.getHostname(),
                        host.getPort(),
                        host.getPort(),
                        Charset.forName(preferences.getProperty("http.credentials.charset"))
                );
            }
            else {
                client.disablePreemptiveAuthentication();
            }
        }
        this.authorized();
        try {
            final Path home = this.getFeature(Home.class).find();
            final HttpHead head = new HttpHead(new DAVPathEncoder(this).encode(home));
            try {
                client.execute(head, new MicrosoftIISFeaturesResponseHandler(capabilities));
            }
            catch(SardineException e) {
                switch(e.getStatusCode()) {
                    case HttpStatus.SC_NOT_FOUND:
                        log.warn("Ignore failure {}", e.getMessage());
                        break;
                    case HttpStatus.SC_NOT_IMPLEMENTED:
                    case HttpStatus.SC_FORBIDDEN:
                    case HttpStatus.SC_UNSUPPORTED_MEDIA_TYPE:
                    case HttpStatus.SC_METHOD_NOT_ALLOWED:
                        log.warn("Failed HEAD request to {} with {}. Retry with PROPFIND.", host, e.getResponsePhrase());
                        cancel.verify();
                        // Possibly only HEAD requests are not allowed
                        final ListService list = this.getFeature(ListService.class);
                        list.list(home, new DisabledListProgressListener() {
                            @Override
                            public void chunk(final Path parent, final AttributedList<Path> list) throws ListCanceledException {
                                try {
                                    cancel.verify();
                                }
                                catch(ConnectionCanceledException e) {
                                    throw new ListCanceledException(list, e);
                                }
                            }
                        });
                        break;
                    case HttpStatus.SC_BAD_REQUEST:
                        if(preferences.getBoolean("webdav.basic.preemptive")) {
                            log.warn("Disable preemptive authentication for {} due to failure {}", host, e.getResponsePhrase());
                            cancel.verify();
                            client.disablePreemptiveAuthentication();
                            client.execute(head, new MicrosoftIISFeaturesResponseHandler(capabilities));
                        }
                        else {
                            throw new DAVExceptionMappingService().map(e);
                        }
                        break;
                    default:
                        throw new DAVExceptionMappingService().map(e);
                }
            }
            if(!capabilities.iis) {
                cancel.verify();
                try {
                    client.execute(new HttpOptions(new DAVPathEncoder(this).encode(home)), new SabreDAVFeaturesResponseHandler(capabilities));
                }
                catch(SardineException e) {
                    log.warn("Ignore failed OPTIONS request to {} with {}", host, e.getResponsePhrase());
                }
            }
        }
        catch(SardineException e) {
            throw new DAVExceptionMappingService().map(e);
        }
        catch(IOException e) {
            throw new HttpExceptionMappingService().map(e);
        }
    }

    /**
     * Invoked with OAuth tokens retrieved or credentials configured prior to verifying login with request for home folder
     */
    protected void authorized() throws BackgroundException {
        //
    }

    /**
     * @return Server capabilities detected on login
     */
    public HttpCapabilities getCapabilities() {
        return capabilities;
    }

    /**
     * @return Mapping of path in browser to path on server applied when building request URI
     */
    public DAVPathMapper getMapper() {
        return DAVPathMapper.noop;
    }

    @Override
    public boolean alert(final ConnectionCallback callback) throws BackgroundException {
        if(super.alert(callback)) {
            // Propose protocol change if HEAD request redirects to HTTPS
            final Path home = new DelegatingHomeFeature(new DefaultPathHomeFeature(host)).find();
            try {
                // Request configuration replaces client defaults. Copy from client to retain connect and pool timeouts
                final RequestConfig defaults = ((Configurable) client.getClient()).getConfig();
                final HttpHead request = new HttpHead(new DAVPathEncoder(this).encode(home));
                request.setConfig(RequestConfig.copy(defaults).setRedirectsEnabled(false).build());
                final Header location = client.execute(request, new ValidatingResponseHandler<Header>() {
                    @Override
                    public Header handleResponse(final HttpResponse response) {
                        if(response.getStatusLine().getStatusCode() == HttpStatus.SC_MOVED_PERMANENTLY) {
                            return response.getFirstHeader(HttpHeaders.LOCATION);
                        }
                        return null;
                    }
                });
                if(null != location) {
                    final URL url = new URL(location.getValue());
                    if(StringUtils.equals(Scheme.https.name(), url.getProtocol())) {
                        try {
                            callback.warn(host,
                                    MessageFormat.format(LocaleFactory.localizedString("Unsecured {0} connection", "Credentials"), host.getProtocol().getName()),
                                    MessageFormat.format("{0} {1}.", MessageFormat.format(LocaleFactory.localizedString("The server supports encrypted connections. Do you want to switch to {0}?", "Credentials"),
                                            new DAVSSLProtocol().getName()), LocaleFactory.localizedString("Please contact your web hosting service provider for assistance", "Support")),
                                    LocaleFactory.localizedString("Continue", "Credentials"),
                                    LocaleFactory.localizedString("Change", "Credentials"),
                                    String.format("connection.unsecure.%s", host.getHostname()));
                            // Continue chosen. Login using plain FTP.
                        }
                        catch(LoginCanceledException e) {
                            // Protocol switch
                            host.setHostname(url.getHost());
                            host.setProtocol(ProtocolFactory.get().forScheme(Scheme.davs));
                            return false;
                        }
                    }
                }
                // Continue with default alert
            }
            catch(SardineException e) {
                // Ignore failure
                log.warn("Ignore failed HEAD request to {} with {}.", host, e.getResponsePhrase());
            }
            catch(IOException e) {
                throw new HttpExceptionMappingService().map(e);
            }
            return preferences.getBoolean("webdav.basic.preemptive");
        }
        return false;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T _getFeature(final Class<T> type) {
        if(type == ListService.class) {
            if(capabilities.iis) {
                return (T) new MicrosoftIISDAVListService(this, new MicrosoftIISDAVAttributesFinderFeature(this));
            }
            return (T) new DAVListService(this, new DAVAttributesFinderFeature(this));
        }
        if(type == Directory.class) {
            return (T) new DAVDirectoryFeature(this);
        }
        if(type == Read.class) {
            if(capabilities.iis) {
                if(preferences.getBoolean("webdav.microsoftiis.header.translate")) {
                    return (T) new MicrosoftIISDAVReadFeature(this);
                }
            }
            return (T) new DAVReadFeature(this);
        }
        if(type == Write.class) {
            return (T) new DAVWriteFeature(this, capabilities);
        }
        if(type == Upload.class) {
            return (T) new DAVUploadFeature(this, capabilities);
        }
        if(type == Delete.class) {
            return (T) new DAVDeleteFeature(this);
        }
        if(type == Move.class) {
            return (T) new DAVMoveFeature(this);
        }
        if(type == Metadata.class) {
            return (T) new DAVMetadataFeature(this);
        }
        if(type == Copy.class) {
            return (T) new DAVCopyFeature(this);
        }
        if(type == Find.class) {
            if(capabilities.iis) {
                if(preferences.getBoolean("webdav.microsoftiis.header.translate")) {
                    return (T) new MicrosoftIISDAVFindFeature(this);
                }
            }
            return (T) new DAVFindFeature(this);
        }
        if(type == AttributesFinder.class) {
            if(capabilities.iis) {
                return (T) new MicrosoftIISDAVAttributesFinderFeature(this);
            }
            return (T) new DAVAttributesFinderFeature(this);
        }
        if(type == Timestamp.class) {
            if(capabilities.iis) {
                return (T) new MicrosoftIISDAVTimestampFeature(this);
            }
            return (T) new DAVTimestampFeature(this);
        }
        if(type == Quota.class) {
            return (T) new DAVQuotaFeature(this);
        }
        if(type == Lock.class) {
            if(preferences.getBoolean("webdav.lock.enable")) {
                return (T) new DAVLockFeature(this);
            }
            return null;
        }
        if(type == Touch.class) {
            return (T) new DAVTouchFeature(this);
        }
        return super._getFeature(type);
    }

    public static final class HttpCapabilities {
        /**
         * Support for Expect: Continue
         */
        public boolean expectcontinue;
        public boolean iis;
        /**
         * Support for PATCH with X-Update-Range header advertised with sabredav-partialupdate in DAV header
         */
        public boolean partialupdate;

        public HttpCapabilities(final PreferencesReader preferences) {
            this.expectcontinue = preferences.getBoolean("webdav.expect-continue");
        }

        public HttpCapabilities withPartialUpdate(final boolean partialupdate) {
            this.partialupdate = partialupdate;
            return this;
        }

        public HttpCapabilities withExpectcontinue(final boolean expectcontinue) {
            this.expectcontinue = expectcontinue;
            return this;
        }

        public HttpCapabilities withIIS(final boolean iis) {
            this.iis = iis;
            return this;
        }
    }

    private final class MicrosoftIISPersistentAuthResponseInterceptor implements HttpResponseInterceptor {
        @Override
        public void process(final HttpResponse response, final HttpContext context) {
            if(response.containsHeader("Persistent-Auth")) {
                if(response.getFirstHeader("Persistent-Auth").getValue().equals("true")) {
                    client.disablePreemptiveAuthentication();
                }
            }
        }
    }
}
