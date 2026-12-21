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

import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.ConflictException;
import ch.cyberduck.core.exception.ConnectionRefusedException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.LoginFailureException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.exception.QuotaException;
import ch.cyberduck.core.exception.RetriableAccessDeniedException;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class PcloudExceptionMappingServiceTest {

    @Test
    public void testMap() {
        final PcloudExceptionMappingService service = new PcloudExceptionMappingService(null);
        assertTrue(service.map(new PcloudApiException(1000, "Log in required.")) instanceof LoginFailureException);
        assertTrue(service.map(new PcloudApiException(2000, "Log in failed.")) instanceof LoginFailureException);
        assertTrue(service.map(new PcloudApiException(2094, "Invalid 'access_token' provided.")) instanceof LoginFailureException);
        assertTrue(service.map(new PcloudApiException(2009, "File not found.")) instanceof NotfoundException);
        assertTrue(service.map(new PcloudApiException(2005, "Directory does not exist.")) instanceof NotfoundException);
        assertTrue(service.map(new PcloudApiException(1014, "Thumb can not be created from this file type.")) instanceof NotfoundException);
        assertTrue(service.map(new PcloudApiException(2004, "File or folder alredy exists.")) instanceof ConflictException);
        assertTrue(service.map(new PcloudApiException(2008, "User is over quota.")) instanceof QuotaException);
        assertTrue(service.map(new PcloudApiException(2003, "Access denied. You do not have permissions to preform this operation.")) instanceof AccessDeniedException);
        assertTrue(service.map(new PcloudApiException(4000, "Too many login tries from this IP address.")) instanceof RetriableAccessDeniedException);
        assertTrue(service.map(new PcloudApiException(5000, "Internal error. Try again later.")) instanceof ConnectionRefusedException);
        assertTrue(service.map(new PcloudApiException(1004, "No fileid or path provided.")) instanceof InteroperabilityException);
    }

    @Test
    public void testDetail() {
        assertTrue(new PcloudExceptionMappingService(null).map(new PcloudApiException(2009, "File not found")).getDetail().startsWith("File not found"));
    }
}
