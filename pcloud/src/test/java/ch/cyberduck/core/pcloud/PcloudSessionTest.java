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

import ch.cyberduck.core.features.Quota;
import ch.cyberduck.test.IntegrationTest;

import org.apache.commons.lang3.StringUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import static org.junit.Assert.*;

@Category(IntegrationTest.class)
public class PcloudSessionTest extends AbstractPcloudTest {

    @Test
    public void testLogin() {
        assertTrue(StringUtils.isNotBlank(session.getHost().getCredentials().getUsername()));
        assertTrue(StringUtils.endsWith(session.getApiHostname(), ".pcloud.com"));
    }

    @Test
    public void testLoginWithoutApiHostname() throws Exception {
        // Saved access token found when connecting without bookmark such as from command line
        final PcloudSession session = this.connect(null);
        try {
            assertEquals(this.getApiHostname(), session.getApiHostname());
            assertEquals(this.getApiHostname(), session.getHost().getProperty(PcloudSession.API_HOSTNAME_PROPERTY));
            assertNotNull(session.getFeature(Quota.class).get().used);
        }
        finally {
            session.close();
        }
    }

    @Test
    public void testLoginWithApiHostnameOfOtherRegion() throws Exception {
        final String other = StringUtils.equals("api.pcloud.com", this.getApiHostname()) ? "eapi.pcloud.com" : "api.pcloud.com";
        final PcloudSession session = this.connect(other);
        try {
            assertEquals(this.getApiHostname(), session.getApiHostname());
            assertNotNull(session.getFeature(Quota.class).get().used);
        }
        finally {
            session.close();
        }
    }

    @Test
    public void testQuota() throws Exception {
        final Quota.Space quota = session.getFeature(Quota.class).get();
        assertNotNull(quota.used);
        assertNotNull(quota.available);
        assertTrue(quota.used >= 0L);
    }
}
