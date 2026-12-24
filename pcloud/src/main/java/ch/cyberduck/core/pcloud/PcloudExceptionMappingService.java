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

import ch.cyberduck.core.AbstractExceptionMappingService;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConflictException;
import ch.cyberduck.core.exception.ConnectionRefusedException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.LoginFailureException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.exception.QuotaException;
import ch.cyberduck.core.exception.RetriableAccessDeniedException;
import ch.cyberduck.core.http.DefaultHttpResponseExceptionMappingService;
import ch.cyberduck.core.http.HttpExceptionMappingService;

import org.apache.http.client.HttpResponseException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;

/**
 * Map result codes in response
 *
 * @see <a href="https://docs.pcloud.com/errors/">Errors</a>
 */
public class PcloudExceptionMappingService extends AbstractExceptionMappingService<IOException> {
    private static final Logger log = LogManager.getLogger(PcloudExceptionMappingService.class);

    private final PcloudFileidProvider fileid;

    public PcloudExceptionMappingService(final PcloudFileidProvider fileid) {
        this.fileid = fileid;
    }

    @Override
    public BackgroundException map(final String message, final IOException failure, final Path file) {
        if(failure instanceof PcloudApiException) {
            switch(((PcloudApiException) failure).getCode()) {
                // Parent directory, directory or file does not exist
                case 2002:
                case 2005:
                case 2009:
                    if(null != fileid) {
                        fileid.cache(file, null);
                    }
            }
        }
        return super.map(message, failure, file);
    }

    @Override
    public BackgroundException map(final IOException failure) {
        log.warn("Map failure {}", failure.toString());
        if(failure instanceof PcloudApiException) {
            final PcloudApiException e = (PcloudApiException) failure;
            final StringBuilder buffer = new StringBuilder();
            this.append(buffer, e.getError());
            switch(e.getCode()) {
                // Log in required
                case 1000:
                    // Log in failed
                case 2000:
                    // Invalid or expired access token
                case 2094:
                case 2095:
                    return new LoginFailureException(buffer.toString(), failure);
                // Thumb can not be created from this file type
                case 1014:
                    // Could not create thumb from the file
                case 3001:
                    // A component of parent directory does not exist
                case 2002:
                    // Directory does not exist
                case 2005:
                    // File not found
                case 2009:
                    // Invalid file/folder name
                case 2010:
                    return new NotfoundException(buffer.toString(), failure);
                // File or folder already exists
                case 2004:
                    return new ConflictException(buffer.toString(), failure);
                // User is over quota
                case 2008:
                    return new QuotaException(buffer.toString(), failure);
                // Too many login tries from this IP address
                case 4000:
                    return new RetriableAccessDeniedException(buffer.toString(), failure);
                // Internal error
                case 5000:
                    // Internal upload error
                case 5001:
                    // No servers available
                case 5002:
                    return new ConnectionRefusedException(buffer.toString(), failure);
            }
            // Errors of type 2xxx indicate operation not possible with given data
            if(e.getCode() >= 2000 && e.getCode() < 3000) {
                return new AccessDeniedException(buffer.toString(), failure);
            }
            return new InteroperabilityException(buffer.toString(), failure);
        }
        if(failure instanceof HttpResponseException) {
            return new DefaultHttpResponseExceptionMappingService().map((HttpResponseException) failure);
        }
        return new HttpExceptionMappingService().map(failure);
    }
}
