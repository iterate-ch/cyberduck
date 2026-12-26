package ch.cyberduck.core.s3;

import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.BytecountStreamListener;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.http.HttpResponseOutputStream;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.kms.KMSEncryptionFeature;
import ch.cyberduck.core.shared.DefaultFindFeature;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.TestcontainerTest;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.RandomUtils;
import org.apache.commons.lang3.StringUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

import static org.junit.Assert.*;

@Category(TestcontainerTest.class)
public class S3MultipartWriteFeatureTest extends AbstractS3Test {

    @Test
    public void testWrite() throws Exception {
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final S3MultipartWriteFeature feature = new S3MultipartWriteFeature(session, acl);
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final TransferStatus status = new TransferStatus();
        status.setLength(-1L);
        final Path file = new Path(container, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        final HttpResponseOutputStream<HeadObjectResponse> out = feature.write(file, status, ConnectionCallback.noop);
        final byte[] content = RandomUtils.nextBytes(6 * 1024 * 1024);
        final ByteArrayInputStream in = new ByteArrayInputStream(content);
        final TransferStatus progress = new TransferStatus();
        final BytecountStreamListener count = new BytecountStreamListener();
        new StreamCopier(new TransferStatus(), progress).withListener(count).transfer(in, out);
        assertEquals(content.length, count.getSent());
        in.close();
        out.close();
        assertNotNull(out.getStatus());
        assertEquals(content.length, status.getResponse().getSize());
        assertEquals(content.length, out.getStatus().contentLength().longValue());
        assertTrue(new S3FindFeature(session, acl).find(file));
        final PathAttributes attr = new S3AttributesFinderFeature(session, acl).find(file);
        assertEquals(status.getResponse().getChecksum(), attr.getChecksum());
        assertEquals(content.length, attr.getSize());
        final byte[] compare = new byte[content.length];
        final InputStream stream = new S3ReadFeature(session).read(file, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        IOUtils.readFully(stream, compare);
        stream.close();
        assertArrayEquals(content, compare);
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    @RunOn(S3TestServer.AWS)
    public void testWriteEncrypted() throws Exception {
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final S3MultipartWriteFeature feature = new S3MultipartWriteFeature(session, acl);
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final TransferStatus status = new TransferStatus().setLength(-1L);
        status.setEncryption(KMSEncryptionFeature.SSE_KMS_DEFAULT);
        final Path file = new Path(container, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        final HttpResponseOutputStream<HeadObjectResponse> out = feature.write(file, status, ConnectionCallback.noop);
        final byte[] content = RandomUtils.nextBytes(6 * 1024 * 1024);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(new ByteArrayInputStream(content), out);
        out.close();
        // ETag of an object encrypted with SSE-KMS is not derived from the MD5 of the data and not verified
        assertEquals(Checksum.NONE, status.getDigest());
        assertEquals(Checksum.NONE, new S3AttributesFinderFeature(session, acl).find(file).getChecksum());
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    @RunOn(S3TestServer.AWS_VIRTUALHOST)
    public void testWriteVirtualHost() throws Exception {
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final S3MultipartWriteFeature feature = new S3MultipartWriteFeature(session, acl);
        final TransferStatus status = new TransferStatus();
        status.setLength(-1L);
        final Path file = new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final HttpResponseOutputStream<HeadObjectResponse> out = feature.write(file, status, ConnectionCallback.noop);
        final byte[] content = RandomUtils.nextBytes(6 * 1024 * 1024);
        final ByteArrayInputStream in = new ByteArrayInputStream(content);
        final TransferStatus progress = new TransferStatus();
        final BytecountStreamListener count = new BytecountStreamListener();
        new StreamCopier(new TransferStatus(), progress).withListener(count).transfer(in, out);
        assertEquals(content.length, count.getSent());
        in.close();
        out.close();
        assertNotNull(out.getStatus());
        assertEquals(content.length, status.getResponse().getSize());
        assertEquals(content.length, out.getStatus().contentLength().longValue());
        assertTrue(new S3FindFeature(session, acl).find(file));
        final PathAttributes attr = new S3AttributesFinderFeature(session, acl).find(file);
        assertEquals(status.getResponse().getChecksum(), attr.getChecksum());
        assertEquals(content.length, attr.getSize());
        final byte[] compare = new byte[content.length];
        final InputStream stream = new S3ReadFeature(session).read(file, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        IOUtils.readFully(stream, compare);
        stream.close();
        assertArrayEquals(content, compare);
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testWriteZeroLength() throws Exception {
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final S3MultipartWriteFeature feature = new S3MultipartWriteFeature(session, acl);
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final byte[] content = RandomUtils.nextBytes(0);
        final TransferStatus status = new TransferStatus();
        status.setLength(-1L);
        final Path file = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final HttpResponseOutputStream<HeadObjectResponse> out = feature.write(file, status, ConnectionCallback.noop);
        final ByteArrayInputStream in = new ByteArrayInputStream(content);
        assertEquals(content.length, IOUtils.copyLarge(in, out));
        in.close();
        out.close();
        assertTrue(new DefaultFindFeature(session).find(file));
        final byte[] compare = new byte[content.length];
        final InputStream stream = new S3ReadFeature(session).read(file, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        IOUtils.readFully(stream, compare);
        stream.close();
        assertArrayEquals(content, compare);
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testWriteZeroLengthVersioning() throws Exception {
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final S3MultipartWriteFeature feature = new S3MultipartWriteFeature(session, acl);
        final Path container = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final byte[] content = RandomUtils.nextBytes(0);
        final TransferStatus status = new TransferStatus();
        status.setLength(-1L);
        final Path file = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final HttpResponseOutputStream<HeadObjectResponse> out = feature.write(file, status, ConnectionCallback.noop);
        final ByteArrayInputStream in = new ByteArrayInputStream(content);
        assertEquals(content.length, IOUtils.copyLarge(in, out));
        in.close();
        out.close();
        assertNotSame(PathAttributes.EMPTY, status.getResponse());
        assertTrue(new DefaultFindFeature(session).find(file));
        final byte[] compare = new byte[content.length];
        final InputStream stream = new S3ReadFeature(session).read(file, new TransferStatus().setLength(content.length), ConnectionCallback.noop);
        IOUtils.readFully(stream, compare);
        stream.close();
        assertArrayEquals(content, compare);
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    @RunOn({S3TestServer.AWS, S3TestServer.CLOUDSERVER})
    public void testWriteMetadataTooLarge() throws Exception {
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final S3MultipartWriteFeature feature = new S3MultipartWriteFeature(session, acl);
        assertTrue(feature.features(null).contains(Write.Flags.metadata));
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.directory, Path.Type.volume));
        final Path file = new Path(container, UUID.randomUUID().toString(), EnumSet.of(Path.Type.file));
        // User-defined metadata limited to 2 KB
        final Map<String, String> metadata = new HashMap<>();
        metadata.put("k", StringUtils.repeat('a', 4096));
        metadata.put("small", "v");
        final TransferStatus status = new TransferStatus().setLength(-1L).setMetadata(metadata);
        final HttpResponseOutputStream<HeadObjectResponse> out = feature.write(file, status, ConnectionCallback.noop);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(new ByteArrayInputStream(RandomUtils.nextBytes(1024)), out);
        out.close();
        // Entry exceeding limit of user-defined metadata is skipped
        final Map<String, String> result = new S3MetadataFeature(session, acl).getMetadata(file);
        assertFalse(result.containsKey("k"));
        assertEquals("v", result.get("small"));
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
