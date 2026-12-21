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

import java.io.IOException;

/**
 * Failure with non-zero result code in response
 *
 * @see <a href="https://docs.pcloud.com/errors/">Errors</a>
 */
public class PcloudApiException extends IOException {

    private final int code;
    private final String error;

    public PcloudApiException(final int code, final String error) {
        super(String.format("%s (%d)", error, code));
        this.code = code;
        this.error = error;
    }

    /**
     * @return Result code
     */
    public int getCode() {
        return code;
    }

    /**
     * @return Error message from server
     */
    public String getError() {
        return error;
    }
}
