package ch.cyberduck.core.nextcloud;

/*
 * Copyright (c) 2002-2024 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.DisabledLoginCallback;
import ch.cyberduck.core.DisabledPasswordStore;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.LoginConnectionService;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.dav.DAVDeleteFeature;
import ch.cyberduck.core.exception.LoginFailureException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.proxy.DisabledProxyFinder;
import ch.cyberduck.core.shared.DefaultHomeFinderService;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.lang3.RandomUtils;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.util.Collections;
import java.util.EnumSet;

import static org.junit.Assert.*;

public class NextcloudSessionTest extends AbstractNextcloudTest {

    @Test
    public void testCapabilities() {
        assertNotNull(session.ocs.webdav);
        assertTrue(session.ocs.versioning);
        assertTrue(session.ocs.locking);
    }

    @Test
    public void testUserIdentifier() {
        assertEquals(NextcloudTestServer.USER, session.getHost().getCredentials().getProperty(NextcloudHomeFeature.USER_ID_PROPERTY));
    }

    @Test(expected = LoginFailureException.class)
    public void testLoginFailure() throws Exception {
        final Host host = new Host(new NextcloudProtocol() {
            @Override
            public Scheme getScheme() {
                return Scheme.http;
            }
        }, server.host(), server.port(), new Credentials(NextcloudTestServer.USER, "invalid"));
        final NextcloudSession session = new NextcloudSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        session.open(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop);
        try {
            session.login(LoginCallback.noop, CancelCallback.noop);
        }
        finally {
            session.close();
        }
    }

    @Test
    public void testLoginWithEmail() throws Exception {
        this.assumeOnly(NextcloudTestServer.NEXTCLOUD, "E-mail address set for user in Nextcloud only");
        final Host host = new Host(new NextcloudProtocol() {
            @Override
            public Scheme getScheme() {
                return Scheme.http;
            }
        }, server.host(), server.port(), new Credentials(NextcloudTestServer.EMAIL, NextcloudTestServer.PASSWORD));
        final NextcloudSession session = new NextcloudSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        new LoginConnectionService(new DisabledLoginCallback() {
            @Override
            public Credentials prompt(final Host bookmark, final String title, final String reason, final LoginOptions options) {
                fail(reason);
                return null;
            }

            @Override
            public void warn(final Host bookmark, final String title, final String message, final String continueButton, final String disconnectButton, final String preference) {
                //
            }
        }, HostKeyCallback.noop, new DisabledPasswordStore(), ProgressListener.noop).check(session, CancelCallback.noop);
        // Login name is retained for authentication
        assertEquals(NextcloudTestServer.EMAIL, host.getCredentials().getUsername());
        assertEquals(NextcloudTestServer.USER, host.getCredentials().getProperty(NextcloudHomeFeature.USER_ID_PROPERTY));
        final NextcloudHomeFeature home = new NextcloudHomeFeature(host);
        assertEquals(new Path("/remote.php/dav/files/admin", EnumSet.of(Path.Type.directory)), home.find(NextcloudHomeFeature.Context.files));
        assertEquals(new Path("/remote.php/dav/versions/admin", EnumSet.of(Path.Type.directory)), home.find(NextcloudHomeFeature.Context.versions));
        final Path test = new Path(new DefaultHomeFinderService(session).find(), new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final NextcloudVersioningFeature versioning = new NextcloudVersioningFeature(session);
        {
            final byte[] content = RandomUtils.nextBytes(128);
            final TransferStatus status = new TransferStatus().setLength(content.length);
            new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), new NextcloudWriteFeature(session).write(test, status, ConnectionCallback.noop));
        }
        // Current version is not listed
        assertEquals(0, versioning.list(test.withAttributes(new NextcloudAttributesFinderFeature(session).find(test)), new DisabledListProgressListener()).size());
        // Versions are named by modification date with a resolution of seconds. Writes within the same second would overwrite a version
        Thread.sleep(1100L);
        {
            final byte[] content = RandomUtils.nextBytes(64);
            final TransferStatus status = new TransferStatus().setLength(content.length).setExists(true);
            new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), new NextcloudWriteFeature(session).write(test, status, ConnectionCallback.noop));
        }
        assertEquals(1, versioning.list(test.withAttributes(new NextcloudAttributesFinderFeature(session).find(test)), new DisabledListProgressListener()).size());
        new DAVDeleteFeature(session).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
        session.close();
    }
}
