package ch.cyberduck.core.eue;

/*
 * Copyright (c) 2002-2021 iterate GmbH. All rights reserved.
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
import ch.cyberduck.core.ExpiringObjectHolder;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.ListService;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.PathNormalizer;
import ch.cyberduck.core.UrlProvider;
import ch.cyberduck.core.eue.io.swagger.client.ApiException;
import ch.cyberduck.core.eue.io.swagger.client.api.GetUserSharesApi;
import ch.cyberduck.core.eue.io.swagger.client.api.UserInfoApi;
import ch.cyberduck.core.eue.io.swagger.client.model.UserSharesModel;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.features.*;
import ch.cyberduck.core.http.CustomServiceUnavailableRetryStrategy;
import ch.cyberduck.core.http.DefaultHttpRateLimiter;
import ch.cyberduck.core.http.DefaultHttpResponseExceptionMappingService;
import ch.cyberduck.core.http.HttpSession;
import ch.cyberduck.core.http.RateLimitingHttpRequestInterceptor;
import ch.cyberduck.core.oauth.OAuth2ErrorResponseInterceptor;
import ch.cyberduck.core.oauth.OAuth2RequestInterceptor;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.core.proxy.ProxyFinder;
import ch.cyberduck.core.ssl.X509KeyManager;
import ch.cyberduck.core.ssl.X509TrustManager;
import ch.cyberduck.core.threading.BackgroundActionPauser;
import ch.cyberduck.core.threading.CancelCallback;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.Header;
import org.apache.http.HttpRequest;
import org.apache.http.HttpRequestInterceptor;
import org.apache.http.HttpResponse;
import org.apache.http.HttpResponseInterceptor;
import org.apache.http.HttpStatus;
import org.apache.http.client.HttpResponseException;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.message.BasicHeader;
import org.apache.http.protocol.HttpContext;
import org.apache.http.util.EntityUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.InterruptedIOException;
import java.io.Reader;
import java.net.URI;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.Optional;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class EueSession extends HttpSession<CloseableHttpClient> {
    private static final Logger log = LogManager.getLogger(EueSession.class);

    private OAuth2RequestInterceptor authorizationService;

    private String basePath;

    private final EueResourceIdProvider resourceid = new EueResourceIdProvider(this);

    private final ExpiringObjectHolder<UserSharesModel> userShares
            = new ExpiringObjectHolder<>(preferences.getLong("eue.shares.ttl"));

    public EueSession(final Host host, final X509TrustManager trust, final X509KeyManager key) {
        super(host, trust, key);
    }

    @Override
    protected CloseableHttpClient connect(final ProxyFinder proxy, final HostKeyCallback key, final LoginCallback prompt, final CancelCallback cancel) throws BackgroundException {
        final HttpClientBuilder configuration = builder.build(proxy, this, prompt);
        authorizationService = new OAuth2RequestInterceptor(configuration.build(), host, prompt, cancel)
                .setRedirectUri(host.getProtocol().getOAuthRedirectUrl()
                );
        configuration.setServiceUnavailableRetryStrategy(new CustomServiceUnavailableRetryStrategy(host,
                new OAuth2ErrorResponseInterceptor(host, authorizationService, cancel)));
        configuration.addInterceptorLast(authorizationService);
        configuration.addInterceptorLast(new HttpRequestInterceptor() {
            @Override
            public void process(final HttpRequest request, final HttpContext context) {
                final String identifier = preferences.getProperty("apikey");
                if(StringUtils.isNotBlank(identifier)) {
                    request.addHeader(new BasicHeader("X-UI-API-KEY", identifier));
                }
            }
        });
        configuration.addInterceptorLast(new HttpRequestInterceptor() {
            @Override
            public void process(final HttpRequest request, final HttpContext context) {
                final String identifier = preferences.getProperty("app");
                if(StringUtils.isNotBlank(identifier)) {
                    final String app = String.format("%s.%s",
                            PreferencesFactory.get().getProperty("application.version"),
                            PreferencesFactory.get().getProperty("application.revision"));
                    request.addHeader(new BasicHeader("X-UI-APP", MessageFormat.format(identifier, app)));
                }
            }
        });
        configuration.addInterceptorLast(new HttpResponseInterceptor() {
            @Override
            public void process(final HttpResponse response, final HttpContext context) throws IOException {
                final Optional<Header> hint = Arrays.asList(response.getAllHeaders()).stream()
                        .filter(header -> "X-UI-TRAFFIC-HINT".equalsIgnoreCase(header.getName())).findFirst();
                if(hint.isPresent()) {
                    // Any response can contain this header. If this happens, a client should take measures to
                    // reduce its request rate. We advise to wait two seconds before sending the next request.
                    log.warn("Retrieved throttle warning {}", hint.get());
                    final BackgroundActionPauser pause = new BackgroundActionPauser(new BackgroundActionPauser.Callback() {
                        @Override
                        public void validate() {
                        }

                        @Override
                        public void progress(final Integer seconds) {
                            log.warn("Pause for {} seconds because of traffic hint", seconds);
                        }
                    }, preferences.getInteger("eue.limit.hint.second"));
                    try {
                        pause.await();
                    }
                    catch(ConnectionCanceledException e) {
                        // Not retried in request retry handler
                        final InterruptedIOException f = new InterruptedIOException(e.getMessage());
                        f.initCause(e);
                        throw f;
                    }
                }
            }
        });
        if(preferences.getBoolean("eue.limit.requests.enable")) {
            configuration.addInterceptorLast(new RateLimitingHttpRequestInterceptor(new DefaultHttpRateLimiter(
                    preferences.getInteger("eue.limit.requests.second")
            )));
        }
        return configuration.build();
    }

    @Override
    public void login(final LoginCallback prompt, final CancelCallback cancel) throws BackgroundException {
        final Credentials credentials = host.getCredentials();
        credentials.setOauth(authorizationService.validate(credentials.getOauth(), cancel));
        try {
            final StringBuilder url = new StringBuilder();
            url.append(host.getProtocol().getScheme().toString()).append("://");
            url.append(host.getProtocol().getDefaultHostname());
            if(!(host.getProtocol().getScheme().getPort() == host.getPort())) {
                url.append(":").append(host.getPort());
            }
            final String context = PathNormalizer.normalize(host.getProtocol().getContext());
            // Custom authentication context
            url.append(context);
            // Determine RestFS URL from service discovery
            final HttpGet request = new HttpGet(url.toString());
            final CloseableHttpResponse response = client.execute(request);
            switch(response.getStatusLine().getStatusCode()) {
                case HttpStatus.SC_OK:
                    try(final Reader reader = new InputStreamReader(response.getEntity().getContent())) {
                        final JsonElement element = JsonParser.parseReader(reader);
                        if(element.isJsonObject()) {
                            final JsonObject json = element.getAsJsonObject();
                            final URI uri = URI.create(json.getAsJsonObject("serviceTarget").getAsJsonPrimitive("uri").getAsString());
                            log.info("Set base path to {}", url);
                            this.setBasePath(uri.toString());
                        }
                    }
                    break;
                default:
                    EntityUtils.consumeQuietly(response.getEntity());
                    throw new DefaultHttpResponseExceptionMappingService().map(new HttpResponseException(
                            response.getStatusLine().getStatusCode(), response.getStatusLine().getReasonPhrase()));
            }
            credentials.setUsername(new UserInfoApi(new EueApiClient(this))
                    .userinfoGet(null, null).getAccount().getOsServiceId());
            if(StringUtils.isNotBlank(host.getProperty("pacs.url"))) {
                try {
                    EntityUtils.consumeQuietly(client.execute(new HttpPost(host.getProperty("pacs.url"))).getEntity());
                }
                catch(IOException e) {
                    log.warn("Ignore failure {} running Personal Agent Context Service (PACS) request", e.getMessage());
                }
            }
        }
        catch(ApiException e) {
            throw new EueExceptionMappingService().map(e);
        }
        catch(HttpResponseException e) {
            throw new DefaultHttpResponseExceptionMappingService().map(e);
        }
        catch(IOException e) {
            throw new DefaultIOExceptionMappingService().map(e);
        }
    }

    @Override
    public void disconnect() throws BackgroundException {
        try {
            resourceid.clear();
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

    public String getBasePath() {
        return basePath;
    }

    public void setBasePath(String basePath) {
        this.basePath = basePath;
    }

    public UserSharesModel userShares() {
        if(userShares.get() == null) {
            try {
                userShares.set(new GetUserSharesApi(new EueApiClient(this)).shareGet(null, null));
            }
            catch(ApiException e) {
                log.warn("Failure {} retrieving user shares", e.toString());
                userShares.set(new UserSharesModel());
            }
        }
        return userShares.get();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T _getFeature(final Class<T> type) {
        if(type == FileIdProvider.class) {
            return (T) resourceid;
        }
        if(type == ListService.class) {
            return (T) new EueListService(this, resourceid);
        }
        if(type == Read.class) {
            return (T) new EueReadFeature(this, resourceid);
        }
        if(type == Write.class) {
            return (T) new EueWriteFeature(this, resourceid);
        }
        if(type == MultipartWrite.class) {
            return (T) new EueMultipartWriteFeature(this, resourceid);
        }
        if(type == Touch.class) {
            return (T) new EueTouchFeature(this, resourceid);
        }
        if(type == Move.class) {
            return (T) new EueMoveFeature(this, resourceid);
        }
        if(type == Copy.class) {
            return (T) new EueCopyFeature(this, resourceid);
        }
        if(type == Directory.class) {
            return (T) new EueDirectoryFeature(this, resourceid);
        }
        if(type == Delete.class) {
            return (T) new EueDeleteFeature(this, resourceid);
        }
        if(type == Trash.class) {
            return (T) new EueTrashFeature(this, resourceid);
        }
        if(type == Find.class) {
            return (T) new EueFindFeature(this, resourceid);
        }
        if(type == AttributesFinder.class) {
            return (T) new EueAttributesFinderFeature(this, resourceid);
        }
        if(type == Timestamp.class) {
            return (T) new EueTimestampFeature(this, resourceid);
        }
        if(type == Upload.class) {
            return (T) new EueThresholdUploadService(this, resourceid);
        }
        if(type == UrlProvider.class) {
            return (T) new EueShareUrlProvider(host, this.userShares());
        }
        if(type == Share.class) {
            return (T) new EueShareFeature(this, resourceid);
        }
        if(type == Quota.class) {
            return (T) new EueQuotaFeature(this);
        }
        return super._getFeature(type);
    }
}
