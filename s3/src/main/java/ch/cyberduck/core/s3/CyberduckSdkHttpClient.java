package ch.cyberduck.core.s3;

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

import org.apache.commons.io.input.NullInputStream;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.Header;
import org.apache.http.HttpEntity;
import org.apache.http.HttpHeaders;
import org.apache.http.HttpStatus;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.Configurable;
import org.apache.http.client.methods.HttpEntityEnclosingRequestBase;
import org.apache.http.client.methods.HttpRequestBase;
import org.apache.http.entity.AbstractHttpEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.protocol.BasicHttpContext;
import org.apache.http.protocol.HttpContext;
import org.apache.http.util.EntityUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.http.ContentStreamProvider;
import software.amazon.awssdk.http.ExecutableHttpRequest;
import software.amazon.awssdk.http.HttpExecuteRequest;
import software.amazon.awssdk.http.HttpExecuteResponse;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.SdkHttpFullResponse;
import software.amazon.awssdk.http.SdkHttpRequest;

/**
 * Send requests from AWS SDK with the HTTP client configured in {@link ch.cyberduck.core.http.HttpConnectionPoolBuilder}
 * with support for proxy, trust and key management, connection pooling and transcript logging.
 */
public class CyberduckSdkHttpClient implements SdkHttpClient {
    private static final Logger log = LogManager.getLogger(CyberduckSdkHttpClient.class);

    /**
     * Name of bucket for request set in {@link HttpContext} if known
     */
    public static final String CONTEXT_BUCKET = "bucket";
    /**
     * Internal header with the URI encoded bucket name set by the endpoint resolver. Never sent to the server.
     */
    static final String HEADER_BUCKET = "x-cyberduck-bucket";
    /**
     * Added to the response if a request body that is not repeatable has been written to the connection
     */
    static final String HEADER_CONSUMED = "x-cyberduck-body-consumed";

    /**
     * Region of bucket in response
     */
    static final String HEADER_BUCKET_REGION = "x-amz-bucket-region";
    private static final Pattern ERROR_REGION = Pattern.compile("<Region>\\s*([^<\\s]+)\\s*</Region>");

    /**
     * Headers managed by the HTTP client or not known by the server
     */
    private static final Set<String> excludes = new HashSet<>(Arrays.asList(
            "host", "content-length", "transfer-encoding", "user-agent", "expect",
            "amz-sdk-invocation-id", "amz-sdk-request", HEADER_BUCKET));

    private final CloseableHttpClient client;
    private final RequestConfig config;
    private final String prefix;

    public CyberduckSdkHttpClient(final CloseableHttpClient client) {
        this(client, S3RequestSigner.AMZ_HEADER_PREFIX);
    }

    /**
     * @param client HTTP client with lifecycle managed by session
     * @param prefix Vendor specific header prefix replaced in response
     */
    public CyberduckSdkHttpClient(final CloseableHttpClient client, final String prefix) {
        this.client = client;
        this.prefix = prefix;
        this.config = RequestConfig.copy(client instanceof Configurable && ((Configurable) client).getConfig() != null
                        ? ((Configurable) client).getConfig() : RequestConfig.DEFAULT)
                // Signature includes hostname. Handled in S3RecoveringClient
                .setRedirectsEnabled(false)
                // Signature is for path as given
                .setNormalizeUri(false)
                .build();
    }

    @Override
    public ExecutableHttpRequest prepareRequest(final HttpExecuteRequest request) {
        final SdkHttpRequest message = request.httpRequest();
        final ContentStreamProviderEntity entity = request.contentStreamProvider()
                .map(provider -> new ContentStreamProviderEntity(provider, message)).orElse(null);
        final HttpRequestBase method = toRequest(message, entity);
        final HttpContext context = new BasicHttpContext();
        message.firstMatchingHeader(HEADER_BUCKET).ifPresent(bucket -> context.setAttribute(CONTEXT_BUCKET, bucket));
        return new ExecutableHttpRequest() {
            @Override
            public HttpExecuteResponse call() throws IOException {
                return toResponse(method, client.execute(method, context), entity);
            }

            @Override
            public void abort() {
                method.abort();
            }
        };
    }

    private HttpRequestBase toRequest(final SdkHttpRequest message, final HttpEntity entity) {
        final HttpRequestBase method;
        switch(message.method()) {
            case PUT:
            case POST:
            case PATCH:
                final EntityRequest enclosing = new EntityRequest(message.method().name());
                enclosing.setEntity(entity);
                method = enclosing;
                break;
            default:
                // Must not send header for content length
                method = new EmptyRequest(message.method().name());
        }
        method.setURI(message.getUri());
        method.setConfig(config);
        message.forEachHeader((header, values) -> {
            if(!excludes.contains(header.toLowerCase(Locale.ROOT))) {
                values.forEach(value -> method.addHeader(header, value));
            }
        });
        return method;
    }

    private HttpExecuteResponse toResponse(final HttpRequestBase request, final CloseableHttpResponse response, final ContentStreamProviderEntity body) throws IOException {
        final SdkHttpFullResponse.Builder message = SdkHttpFullResponse.builder()
                .statusCode(response.getStatusLine().getStatusCode())
                .statusText(response.getStatusLine().getReasonPhrase());
        for(Header header : response.getAllHeaders()) {
            message.appendHeader(this.toHeaderName(header.getName()), StringUtils.defaultString(header.getValue()));
        }
        if(null != body && body.isConsumed()) {
            message.putHeader(HEADER_CONSUMED, String.valueOf(true));
        }
        final HttpEntity entity = response.getEntity();
        if(null == entity) {
            log.debug("Release connection for response {} with no content", response);
            response.close();
            return HttpExecuteResponse.builder().response(message.build()).build();
        }
        if(HttpStatus.SC_BAD_REQUEST == response.getStatusLine().getStatusCode()) {
            // AuthorizationHeaderMalformed. The authorization header is malformed; the region 'us-east-1' is wrong; expecting 'eu-west-1'
            // Region element in error response is not retained in exception
            final byte[] content = EntityUtils.toByteArray(entity);
            response.close();
            final Matcher matcher = ERROR_REGION.matcher(new String(content, StandardCharsets.UTF_8));
            if(matcher.find() && !message.firstMatchingHeader(HEADER_BUCKET_REGION).isPresent()) {
                message.putHeader(HEADER_BUCKET_REGION, matcher.group(1));
            }
            return HttpExecuteResponse.builder().response(message.build())
                    .responseBody(AbortableInputStream.create(new ByteArrayInputStream(content))).build();
        }
        final InputStream in = entity.getContent();
        return HttpExecuteResponse.builder()
                .response(message.build())
                .responseBody(AbortableInputStream.create(null == in ? new NullInputStream(0L) : in, () -> {
                    // Force close connection
                    request.abort();
                    try {
                        response.close();
                    }
                    catch(IOException e) {
                        log.warn("Ignore failure {} closing response {}", e, response);
                    }
                })).build();
    }

    private String toHeaderName(final String name) {
        if(!S3RequestSigner.AMZ_HEADER_PREFIX.equals(prefix)) {
            if(StringUtils.startsWithIgnoreCase(name, prefix)) {
                return String.format("%s%s", S3RequestSigner.AMZ_HEADER_PREFIX, StringUtils.substring(name, prefix.length()));
            }
        }
        return name;
    }

    /**
     * No-op as HTTP client is closed with session
     */
    @Override
    public void close() {
        log.debug("Skip closing {}", client);
    }

    @Override
    public String clientName() {
        return "Cyberduck";
    }

    private static final class EntityRequest extends HttpEntityEnclosingRequestBase {
        private final String method;

        private EntityRequest(final String method) {
            this.method = method;
        }

        @Override
        public String getMethod() {
            return method;
        }
    }

    private static final class EmptyRequest extends HttpRequestBase {
        private final String method;

        private EmptyRequest(final String method) {
            this.method = method;
        }

        @Override
        public String getMethod() {
            return method;
        }
    }

    /**
     * Request body not buffered in memory
     */
    private static final class ContentStreamProviderEntity extends AbstractHttpEntity {
        private final ContentStreamProvider provider;
        private final long length;

        private boolean consumed;

        public ContentStreamProviderEntity(final ContentStreamProvider provider, final SdkHttpRequest request) {
            this.provider = provider;
            this.length = request.firstMatchingHeader(HttpHeaders.CONTENT_LENGTH).map(Long::parseLong).orElse(-1L);
        }

        /**
         * @return True if content cannot be sent again
         */
        public boolean isConsumed() {
            return consumed;
        }

        @Override
        public boolean isRepeatable() {
            return !consumed;
        }

        @Override
        public long getContentLength() {
            return length;
        }

        @Override
        public InputStream getContent() {
            return provider.newStream();
        }

        @Override
        public void writeTo(final OutputStream out) throws IOException {
            final HttpEntityContentStreamProvider.Sink sink = new HttpEntityContentStreamProvider.Sink(out);
            try {
                HttpEntityContentStreamProvider.writeTo(provider, sink);
            }
            finally {
                consumed = sink.isConsumed();
            }
        }

        @Override
        public boolean isStreaming() {
            return false;
        }
    }
}
