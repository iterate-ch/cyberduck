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

import ch.cyberduck.core.Profile;
import ch.cyberduck.core.Protocol;
import ch.cyberduck.core.ProtocolFactory;
import ch.cyberduck.core.serializer.impl.dd.ProfilePlistReader;

import org.junit.Test;

import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashSet;

import static org.junit.Assert.*;

public class PcloudProfileTest {

    private static Profile read(final InputStream in) throws Exception {
        final ProtocolFactory factory = new ProtocolFactory(new HashSet<>(Collections.singleton(new PcloudProtocol())));
        return new ProfilePlistReader(factory).read(in);
    }

    @Test
    public void testProfile() throws Exception {
        final Profile profile = read(this.getClass().getResourceAsStream("/pCloud.cyberduckprofile"));
        assertNotNull(profile);
        assertEquals("pcloud", profile.getIdentifier());
        assertTrue(profile.isBundled());
        assertEquals("api.pcloud.com", profile.getDefaultHostname());
        assertEquals("https://my.pcloud.com/oauth2/authorize", profile.getOAuthAuthorizationUrl());
        assertEquals("https://api.pcloud.com/oauth2_token", profile.getOAuthTokenUrl());
        assertEquals("MEJs1uvnOip", profile.getOAuthClientId());
        assertNotNull(profile.getOAuthClientSecret());
        assertTrue(profile.getOAuthRedirectUrl().endsWith(":oauth"));
        assertFalse(profile.isOAuthPKCE());
        assertEquals(Protocol.Case.sensitive, profile.getCaseSensitivity());
        assertFalse(profile.isHostnameConfigurable());
        assertFalse(profile.isUsernameConfigurable());
        assertFalse(profile.isPasswordConfigurable());
        // Custom disk icon instead of protocol default
        assertNotEquals(new PcloudProtocol().disk(), profile.disk());
        assertEquals(profile.disk(), profile.icon());
    }

    @Test
    public void testProfileCommandLine() throws Exception {
        try(InputStream in = new FileInputStream("../cli/profiles/default/pCloud.cyberduckprofile")) {
            final Profile profile = read(in);
            assertNotNull(profile);
            assertEquals("http://localhost/oauth/callback", profile.getOAuthRedirectUrl());
            assertEquals("MEJs1uvnOip", profile.getOAuthClientId());
            assertNotEquals(new PcloudProtocol().disk(), profile.disk());
        }
    }
}
