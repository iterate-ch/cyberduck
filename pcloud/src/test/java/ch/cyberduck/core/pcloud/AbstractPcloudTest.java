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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DisabledLoginCallback;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.LoginConnectionService;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.Profile;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.ProtocolFactory;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.serializer.impl.dd.ProfilePlistReader;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.VaultTest;

import org.apache.commons.lang3.StringUtils;
import org.junit.After;
import org.junit.Before;

import java.io.ByteArrayInputStream;
import java.util.Collections;
import java.util.HashSet;
import java.util.concurrent.Callable;

import static org.junit.Assert.fail;

public class AbstractPcloudTest extends VaultTest {

    protected PcloudSession session;
    protected PcloudFileidProvider fileid;

    @After
    public void disconnect() throws Exception {
        if(session != null) {
            session.close();
        }
    }

    @Before
    public void setup() throws Exception {
        // API host for data region of test account otherwise saved with bookmark after authorization
        session = this.connect(this.getApiHostname());
        fileid = (PcloudFileidProvider) session.getFeature(ch.cyberduck.core.features.FileIdProvider.class);
    }

    /**
     * @return API host for data region of test account
     */
    protected String getApiHostname() {
        return StringUtils.defaultIfBlank(PROPERTIES.get("pcloud.api.hostname"), "eapi.pcloud.com");
    }

    /**
     * Connect with saved access token
     *
     * @param apiHostname API host property or null when not set
     */
    protected PcloudSession connect(final String apiHostname) throws Exception {
        final ProtocolFactory factory = new ProtocolFactory(new HashSet<>(Collections.singleton(new PcloudProtocol())));
        final Profile profile = new ProfilePlistReader(factory).read(
                this.getClass().getResourceAsStream("/pCloud.cyberduckprofile"));
        final Host host = new Host(profile, profile.getDefaultHostname(), new Credentials(PROPERTIES.get("pcloud.user")));
        if(apiHostname != null) {
            host.setProperty(PcloudSession.API_HOSTNAME_PROPERTY, apiHostname);
        }
        final PcloudSession session = new PcloudSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        final LoginConnectionService login = new LoginConnectionService(new DisabledLoginCallback() {
            @Override
            public Credentials prompt(final Host bookmark, final String title, final String reason, final LoginOptions options) {
                fail(reason);
                return null;
            }
        }, HostKeyCallback.noop,
                new TestPasswordStore(), ProgressListener.noop);
        login.check(session, CancelCallback.noop);
        return session;
    }

    /**
     * Upload file with content
     */
    protected Path write(final Path file, final byte[] content) throws Exception {
        final TransferStatus status = new TransferStatus().setLength(content.length);
        final ch.cyberduck.core.http.HttpResponseOutputStream<ch.cyberduck.core.pcloud.model.PcloudMetadata> out
                = new PcloudWriteFeature(session, fileid).write(file, status, ConnectionCallback.noop);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        return new Path(file).withAttributes(new PcloudAttributesFinderFeature(session, fileid).toAttributes(out.getStatus()));
    }

    /**
     * Wait for condition to be met. Listings may briefly lag behind changes.
     */
    protected static void await(final Callable<Boolean> condition) throws Exception {
        final long timeout = System.currentTimeMillis() + 10000L;
        while(!condition.call()) {
            if(System.currentTimeMillis() > timeout) {
                fail("Condition not met within 10s");
            }
            Thread.sleep(250L);
        }
    }
}
