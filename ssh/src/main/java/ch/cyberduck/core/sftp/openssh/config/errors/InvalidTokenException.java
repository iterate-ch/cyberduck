package ch.cyberduck.core.sftp.openssh.config.errors;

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

/**
 * Value to substitute for a token in an option contains characters not allowed
 */
public class InvalidTokenException extends Exception {
    private static final long serialVersionUID = 5413896072418475066L;

    private final String value;

    /**
     * @param message explains what was wrong with the value.
     * @param value   the refused value.
     */
    public InvalidTokenException(final String message, final String value) {
        super(message);
        this.value = value;
    }

    /**
     * @return the refused value.
     */
    public String getValue() {
        return value;
    }
}
