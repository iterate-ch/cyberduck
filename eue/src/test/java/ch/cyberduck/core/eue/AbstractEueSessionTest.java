package ch.cyberduck.core.eue;

/*
 * Copyright (c) 2002-2021 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.*;
import ch.cyberduck.core.eue.io.swagger.client.ApiException;
import ch.cyberduck.core.eue.io.swagger.client.api.CreateShareApi;
import ch.cyberduck.core.eue.io.swagger.client.model.ShareCreationRequestModel;
import ch.cyberduck.core.eue.io.swagger.client.model.ShareCreationResponseEntry;
import ch.cyberduck.core.eue.io.swagger.client.model.ShareCreationResponseModel;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Upload;
import ch.cyberduck.core.http.HttpResponseOutputStream;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.io.HashAlgorithm;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.serializer.impl.dd.ProfilePlistReader;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.vault.VaultVersion;
import ch.cyberduck.test.VaultTest;

import org.junit.After;
import org.junit.Before;
import org.junit.runners.Parameterized;

import java.io.ByteArrayInputStream;
import java.util.Collections;
import java.util.HashSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.fail;

public class AbstractEueSessionTest extends VaultTest {
    protected EueSession session;
    protected Profile profile;

    @Parameterized.Parameters(name = "vaultVersion = {0}")
    public static Object[] data() {
        return new Object[]{VaultVersion.Type.V8, VaultVersion.Type.UVF};
    }

    @Parameterized.Parameter
    public int vaultVersion;

    @Before
    public void setup() throws Exception {
        final ProtocolFactory factory = new ProtocolFactory(new HashSet<>(Collections.singleton(new EueProtocol())));
        profile = new ProfilePlistReader(factory).read(
                this.getClass().getResourceAsStream(String.format("/%s/GMX Cloud.cyberduckprofile", this.getSupportedPlatform().name())));
        final Host host = new Host(profile, profile.getDefaultHostname(), new Credentials(
                PROPERTIES.get("eue.user"), PROPERTIES.get("eue.password")
        )) {
            @Override
            public String getProperty(final String key) {
                if("eue.share.writable".equals(key)) {
                    return String.valueOf(true);
                }
                return super.getProperty(key);
            }
        };
        session = new EueSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        final LoginConnectionService login = new LoginConnectionService(new DisabledLoginCallback() {
            @Override
            public Credentials prompt(final Host bookmark, final String title, final String reason, final LoginOptions options) {
                fail(reason);
                return null;
            }
        }, HostKeyCallback.noop, new TestPasswordStore(), ProgressListener.noop);
        login.check(session, CancelCallback.noop);
    }

    private Factory.Platform.Name getSupportedPlatform() {
        switch(Factory.Platform.getDefault()) {
            case windows:
                return Factory.Platform.Name.windows;
            default:
                return Factory.Platform.Name.mac;
        }
    }

    @After
    public void disconnect() throws Exception {
        if(session != null) {
            session.close();
        }
    }

    protected Path createFile(final EueResourceIdProvider fileid, Path file, final byte[] content) throws Exception {
        final EueWriteFeature feature = new EueWriteFeature(session, fileid);
        final TransferStatus status = new TransferStatus()
                .setChecksum(session.getFeature(Upload.class).checksum(file, new TransferStatus().setLength(content.length)).compute(new ByteArrayInputStream(content), new TransferStatus().setLength(content.length)))
                .setLength(content.length);
        final HttpResponseOutputStream<EueWriteFeature.Chunk> out = feature.write(file, status, ConnectionCallback.noop);
        final ByteArrayInputStream in = new ByteArrayInputStream(content);
        final TransferStatus progress = new TransferStatus();
        final BytecountStreamListener count = new BytecountStreamListener();
        new StreamCopier(new TransferStatus(), progress).withListener(count).transfer(in, out);
        assertEquals(content.length, count.getSent());
        in.close();
        out.close();
        return file;
    }

    /**
     * Attributes returned with the upload response match the attributes found for the uploaded file
     */
    protected void assertResponseMatchesFinder(final EueResourceIdProvider fileid, final Path file, final TransferStatus status) throws BackgroundException {
        final PathAttributes found = new EueAttributesFinderFeature(session, fileid).find(file);
        final PathAttributes response = status.getResponse();
        assertNotEquals(PathAttributes.EMPTY, response);
        assertNotEquals(Checksum.NONE, found.getChecksum());
        assertEquals(HashAlgorithm.cdash64, found.getChecksum().algorithm);
        assertEquals(found.getChecksum(), response.getChecksum());
        assertEquals(found.getSize(), response.getSize());
        assertEquals(found.getFileId(), response.getFileId());
    }

    protected ShareCreationResponseEntry createShare(final EueResourceIdProvider fileid, final Path file) throws BackgroundException, ApiException {
        final EueShareFeature shareFeature = new EueShareFeature(session, fileid);
        final DisabledPasswordCallback disabledPasswordCallback = new DisabledPasswordCallback() {
            @Override
            public Credentials prompt(final Host bookmark, final String title, final String reason, final LoginOptions options) {
                return new Credentials(null, new AlphanumericRandomStringService().random());
            }
        };
        final ShareCreationRequestModel shareCreationRequestModel = shareFeature.createShareCreationRequestModel(file, disabledPasswordCallback);
        final EueApiClient client = new EueApiClient(session);
        final CreateShareApi createShareApi = new CreateShareApi(client);
        final ShareCreationResponseModel shareCreationResponseModel = createShareApi.resourceResourceIdSharePost(fileid.getFileId(file), shareCreationRequestModel, null, null);
        return shareCreationResponseModel.get("!ano");
    }
}
