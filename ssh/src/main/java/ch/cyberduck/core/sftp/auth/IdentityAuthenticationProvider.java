package ch.cyberduck.core.sftp.auth;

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

import ch.cyberduck.core.AuthenticationProvider;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.Local;

/**
 * SSH authentication method aware of the private key selected in the credentials
 */
public interface IdentityAuthenticationProvider extends AuthenticationProvider<Boolean> {

    /**
     * Determine if another authentication attempt is reasonable after a different private key was selected since
     * the last attempt, e.g. in the login prompt of another authentication method. Must not prompt the user.
     *
     * @param bookmark Host
     * @param identity Private key file selected
     * @return False if the selected key is not used by this provider and another attempt would only offer keys
     * already refused by the server
     */
    boolean accepts(Host bookmark, Local identity);
}
