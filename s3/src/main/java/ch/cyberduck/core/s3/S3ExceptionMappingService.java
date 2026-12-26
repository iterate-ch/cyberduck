package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2013 David Kocher. All rights reserved.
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

import ch.cyberduck.core.AbstractExceptionMappingService;
import ch.cyberduck.core.DefaultIOExceptionMappingService;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.ConnectionTimeoutException;
import ch.cyberduck.core.exception.ExpiredTokenException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.LoginFailureException;
import ch.cyberduck.core.http.DefaultHttpResponseExceptionMappingService;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.apache.http.HttpStatus;
import org.apache.http.client.HttpResponseException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.xml.stream.XMLStreamException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.core.exception.AbortedException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.http.SdkHttpResponse;

public class S3ExceptionMappingService extends AbstractExceptionMappingService<SdkException> {
    private static final Logger log = LogManager.getLogger(S3ExceptionMappingService.class);

    private static final String MINIO_ERROR_CODE = "x-minio-error-code";
    private static final String MINIO_ERROR_DESCRIPTION = "x-minio-error-desc";

    private static final Pattern ATTEMPTS = Pattern.compile("\\s*\\(SDK Attempt Count: \\d+\\)");

    @Override
    public BackgroundException map(final SdkException e) {
        log.warn("Map failure {}", e.toString());
        if(e instanceof AwsServiceException) {
            return this.map((AwsServiceException) e);
        }
        final StringBuilder buffer = new StringBuilder();
        this.append(buffer, ATTEMPTS.matcher(StringUtils.defaultString(e.getMessage())).replaceAll(StringUtils.EMPTY));
        if(e instanceof AbortedException) {
            return new ConnectionCanceledException(buffer.toString(), e);
        }
        for(Throwable cause : ExceptionUtils.getThrowableList(e)) {
            if(cause instanceof BackgroundException) {
                // Failure retrieving credentials
                return (BackgroundException) cause;
            }
            if(cause instanceof AwsServiceException) {
                return this.map((AwsServiceException) cause);
            }
            if(cause instanceof InterruptedException) {
                return new ConnectionCanceledException(buffer.toString(), e);
            }
            if(cause instanceof XMLStreamException) {
                final InteroperabilityException failure = new InteroperabilityException(buffer.toString(), e);
                failure.setDetail(cause.getMessage());
                return failure;
            }
            if(cause instanceof UncheckedIOException) {
                continue;
            }
            if(cause instanceof IOException) {
                return new DefaultIOExceptionMappingService().map((IOException) cause);
            }
        }
        return new InteroperabilityException(buffer.toString(), e);
    }

    private BackgroundException map(final AwsServiceException e) {
        final AwsErrorDetails details = e.awsErrorDetails();
        final SdkHttpResponse response = null == details ? null : details.sdkHttpResponse();
        final Map<String, List<String>> headers = null == response ? Collections.emptyMap() : response.headers();
        String code = null == details ? null : details.errorCode();
        String message = null == details ? null : details.errorMessage();
        if(response != null) {
            // Error in headers for response with no content
            code = response.firstMatchingHeader(MINIO_ERROR_CODE).orElse(code);
            message = response.firstMatchingHeader(MINIO_ERROR_DESCRIPTION).orElse(message);
        }
        final StringBuilder buffer = new StringBuilder();
        if(StringUtils.isNotBlank(message)) {
            // S3 protocol message parsed from XML
            this.append(buffer, StringEscapeUtils.unescapeXml(message));
        }
        else {
            if(response != null) {
                this.append(buffer, response.statusText().orElse(null));
            }
            this.append(buffer, code);
        }
        switch(e.statusCode()) {
            case HttpStatus.SC_FORBIDDEN:
                if(StringUtils.isNotBlank(code)) {
                    switch(code) {
                        case "SignatureDoesNotMatch":
                        case "InvalidAccessKeyId":
                        case "InvalidClientTokenId":
                        case "InvalidSecurity":
                        case "MissingClientTokenId":
                        case "MissingAuthenticationToken":
                            return new LoginFailureException(buffer.toString(), e);
                    }
                }
            case HttpStatus.SC_BAD_REQUEST:
                if(StringUtils.isNotBlank(code)) {
                    switch(code) {
                        case "RequestTimeout":
                            return new ConnectionTimeoutException(buffer.toString(), e);
                        case "ExpiredToken":
                        case "InvalidToken":
                        case "TokenRefreshRequired":
                            return new ExpiredTokenException(buffer.toString(), e);
                    }
                }
        }
        if(0 == e.statusCode()) {
            return new InteroperabilityException(buffer.toString(), e);
        }
        return new DefaultHttpResponseExceptionMappingService().map(new HttpResponseException(e.statusCode(), buffer.toString()),
                buffer, e.statusCode(), headers);
    }
}
