package ch.cyberduck.core.s3;

import ch.cyberduck.core.Acl;
import ch.cyberduck.core.AlphanumericRandomStringService;
import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DefaultPathPredicate;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.Profile;
import ch.cyberduck.core.ProtocolFactory;
import ch.cyberduck.core.SimplePathPredicate;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.http.HttpResponseOutputStream;
import ch.cyberduck.core.io.StreamCopier;
import ch.cyberduck.core.proxy.DisabledProxyFinder;
import ch.cyberduck.core.serializer.impl.dd.ProfilePlistReader;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.test.TestcontainerTest;

import org.apache.commons.lang3.RandomUtils;
import org.apache.commons.lang3.StringUtils;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.io.ByteArrayInputStream;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

import static org.junit.Assert.*;

@Category(TestcontainerTest.class)
public class S3WriteFeatureTest extends AbstractS3Test {

    @Test
    public void testWritePublicReadCannedAcl() throws Exception {
        this.assumeNot(S3TestServer.MINIO, "Canned ACL ignored and object ACL always reported as owner full control only");
        this.assumeNot(S3TestServer.RUSTFS, "Canned ACL ignored and object ACL always reported as owner full control only");
        this.assumeNot(S3TestServer.LOCALSTACK, "Bucket reports BucketOwnerEnforced but still stores object ACL, so ACL ignored by getPermission");
        this.assumeNot(S3TestServer.SEAWEEDFS, "Bucket reports BucketOwnerEnforced but still stores object ACL, so ACL ignored by getPermission");
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Path test = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final TransferStatus status = new TransferStatus();
        final byte[] content = RandomUtils.nextBytes(RandomUtils.nextInt(1, 2096));
        status.setLength(content.length);
        status.setAcl(Acl.CANNED_PUBLIC_READ);
        final HttpResponseOutputStream<HeadObjectResponse> out = new S3WriteFeature(session, new S3AccessControlListFeature(session)).write(test, status, ConnectionCallback.noop);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(new ByteArrayInputStream(content), out);
        out.close();
        assertTrue(new S3FindFeature(session, new S3AccessControlListFeature(session)).find(test));
        assertTrue(new S3AccessControlListFeature(session).getPermission(test).asList()
                .contains(new Acl.UserAndRole(new Acl.GroupUser(Acl.GroupUser.EVERYONE), new Acl.Role(Acl.Role.READ))));
        new S3DefaultDeleteFeature(session, new S3AccessControlListFeature(session)).delete(Collections.singletonList(test), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testWriteCustomTimestamp() throws Exception {
        this.assumeNot(S3TestServer.SEAWEEDFS, "Custom timestamp metadata not supported");
        final Path container = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Path test = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final TransferStatus status = new TransferStatus().setModified(1630305150672L).setCreated(1695159781972L);
        final byte[] content = RandomUtils.nextBytes(RandomUtils.nextInt(1, 2096));
        status.setLength(content.length);
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final HttpResponseOutputStream<HeadObjectResponse> out = new S3WriteFeature(session, acl).write(test, status, ConnectionCallback.noop);
        new StreamCopier(new TransferStatus(), new TransferStatus()).transfer(new ByteArrayInputStream(content), out);
        out.close();
        test.withAttributes(new S3AttributesAdapter(session.getHost()).toAttributes(out.getStatus()));
        assertTrue(new S3FindFeature(session, acl).find(test));
        final PathAttributes attributes = new S3AttributesFinderFeature(session, acl).find(test);
        assertEquals(1630305150000L, attributes.getModificationDate());
        assertEquals(1695159781000L, attributes.getCreationDate());
        assertEquals(1630305150000L, new S3ObjectListService(session, acl, true).list(container,
                new DisabledListProgressListener()).find(new DefaultPathPredicate(test)).attributes().getModificationDate());
        assertEquals(1630305150000L, new S3VersionedObjectListService(session, acl, 50, true).list(container,
                new DisabledListProgressListener()).find(new DefaultPathPredicate(test)).attributes().getModificationDate());
        assertNotEquals(1630305150000L, new S3ObjectListService(session, acl, false).list(container,
                new DisabledListProgressListener()).find(new SimplePathPredicate(test)).attributes().getModificationDate());
        assertNotEquals(1630305150000L, new S3VersionedObjectListService(session, acl, 50, false).list(container,
                new DisabledListProgressListener()).find(new SimplePathPredicate(test)).attributes().getModificationDate());
        final Path moved = new S3MoveFeature(session, acl).move(test, new Path(container,
                new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file)), new TransferStatus(), new Delete.DisabledCallback(), ConnectionCallback.noop);
        assertEquals(1630305150000L, new S3AttributesFinderFeature(session, acl).find(moved).getModificationDate());
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(moved), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    @RunOn(S3TestServer.AWS)
    public void testWriteAWS2Signature() throws Exception {
        final ProtocolFactory factory = new ProtocolFactory(new HashSet<>(Collections.singleton(new S3Protocol())));
        final Profile profile = new ProfilePlistReader(factory).read(
                this.getClass().getResourceAsStream("/S3 AWS2 Signature Version (HTTPS).cyberduckprofile"));
        final Host host = new Host(profile, profile.getDefaultHostname(), new Credentials(
                PROPERTIES.get("s3.user"), PROPERTIES.get("s3.secret")
        ));
        final S3Session session = new S3Session(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        assertNotNull(session.open(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop));
        session.login(LoginCallback.noop, CancelCallback.noop);
        final S3WriteFeature feature = new S3WriteFeature(session, new S3AccessControlListFeature(session));
        final Path container = new Path("test-us-east-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Path file = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(RandomUtils.nextInt(1, 2096));
        final TransferStatus status = new TransferStatus();
        status.setLength(content.length);
        final HttpResponseOutputStream<HeadObjectResponse> out = feature.write(file, status, ConnectionCallback.noop);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        out.close();
        final PathAttributes attr = new S3AttributesFinderFeature(session, new S3AccessControlListFeature(session)).find(file);
        assertEquals(status.getResponse().getChecksum(), attr.getChecksum());
        assertEquals(status.getResponse().getETag(), attr.getETag());
        assertEquals(content.length, attr.getSize());
        new S3DefaultDeleteFeature(session, new S3AccessControlListFeature(session)).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
        session.close();
    }

    @Test
    @RunOn(S3TestServer.AWS)
    public void testWriteAWS2SignaturePathStyle() throws Exception {
        final ProtocolFactory factory = new ProtocolFactory(new HashSet<>(Collections.singleton(new S3Protocol())));
        final Profile profile = new ProfilePlistReader(factory).read(
                this.getClass().getResourceAsStream("/S3 AWS2 Signature Version (HTTPS).cyberduckprofile"));
        final Host host = new Host(profile, profile.getDefaultHostname(), new Credentials(
                PROPERTIES.get("s3.user"), PROPERTIES.get("s3.secret")
        )) {
            @Override
            public String getProperty(final String key) {
                if("s3.bucket.virtualhost.disable".equals(key)) {
                    return String.valueOf(true);
                }
                return super.getProperty(key);
            }
        };
        final S3Session session = new S3Session(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        assertNotNull(session.open(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop));
        session.login(LoginCallback.noop, CancelCallback.noop);
        final S3WriteFeature feature = new S3WriteFeature(session, new S3AccessControlListFeature(session));
        final Path container = new Path("test-us-east-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Path file = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(RandomUtils.nextInt(1, 2096));
        final TransferStatus status = new TransferStatus();
        status.setLength(content.length);
        final HttpResponseOutputStream<HeadObjectResponse> out = feature.write(file, status, ConnectionCallback.noop);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        out.close();
        final PathAttributes attr = new S3AttributesFinderFeature(session, new S3AccessControlListFeature(session)).find(file);
        assertEquals(status.getResponse().getChecksum(), attr.getChecksum());
        assertEquals(status.getResponse().getETag(), attr.getETag());
        assertEquals(content.length, attr.getSize());
        new S3DefaultDeleteFeature(session, new S3AccessControlListFeature(session)).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
        session.close();
    }

    @Test
    public void testWrite() throws Exception {
        final S3WriteFeature feature = new S3WriteFeature(session, new S3AccessControlListFeature(session));
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Path file = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(1024);
        final TransferStatus status = new TransferStatus();
        status.setLength(content.length);
        final HttpResponseOutputStream<HeadObjectResponse> out = feature.write(file, status, ConnectionCallback.noop);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        out.close();
        assertEquals(content.length, status.getResponse().getSize());
        final PathAttributes attr = new S3AttributesFinderFeature(session, new S3AccessControlListFeature(session)).find(file);
        assertEquals(status.getResponse().getChecksum(), attr.getChecksum());
        assertEquals(status.getResponse().getETag(), attr.getETag());
        assertEquals(content.length, attr.getSize());
        new S3DefaultDeleteFeature(session, new S3AccessControlListFeature(session)).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    @RunOn(S3TestServer.AWS_VIRTUALHOST)
    public void testWriteVirtualHostBucket() throws Exception {
        final S3WriteFeature feature = new S3WriteFeature(session, new S3AccessControlListFeature(session));
        final Path file = new Path(new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(1024);
        final TransferStatus status = new TransferStatus();
        status.setLength(content.length);
        final HttpResponseOutputStream<HeadObjectResponse> out = feature.write(file, status, ConnectionCallback.noop);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        out.close();
        assertEquals(content.length, status.getResponse().getSize());
        final PathAttributes attr = new S3AttributesFinderFeature(session, new S3AccessControlListFeature(session)).find(file);
        assertEquals(status.getResponse().getChecksum(), attr.getChecksum());
        assertEquals(status.getResponse().getETag(), attr.getETag());
        assertEquals(content.length, attr.getSize());
        new S3DefaultDeleteFeature(session, new S3AccessControlListFeature(session)).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    public void testWriteVersionedBucket() throws Exception {
        final S3WriteFeature feature = new S3WriteFeature(session, new S3AccessControlListFeature(session));
        final Path container = new Path("versioning-test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Path file = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(RandomUtils.nextInt(1, 2096));
        final TransferStatus status = new TransferStatus();
        status.setLength(content.length);
        final HttpResponseOutputStream<HeadObjectResponse> out = feature.write(file, status, ConnectionCallback.noop);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        out.close();
        assertNotNull(status.getResponse().getVersionId());
        final PathAttributes attr = new S3AttributesFinderFeature(session, new S3AccessControlListFeature(session)).find(file);
        assertEquals(status.getResponse().getVersionId(), attr.getVersionId());
        assertEquals(status.getResponse().getChecksum(), attr.getChecksum());
        assertEquals(status.getResponse().getETag(), attr.getETag());
        assertEquals(content.length, attr.getSize());
        new S3DefaultDeleteFeature(session, new S3AccessControlListFeature(session)).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }

    @Test
    @RunOn({S3TestServer.AWS, S3TestServer.CLOUDSERVER})
    public void testWriteMetadataTooLarge() throws Exception {
        final S3WriteFeature feature = new S3WriteFeature(session, new S3AccessControlListFeature(session));
        assertTrue(feature.features(null).contains(Write.Flags.metadata));
        final Path container = new Path("test-eu-central-1-cyberduck", EnumSet.of(Path.Type.volume, Path.Type.directory));
        final Path file = new Path(container, new AlphanumericRandomStringService().random(), EnumSet.of(Path.Type.file));
        final byte[] content = RandomUtils.nextBytes(1024);
        // User-defined metadata limited to 2 KB
        final Map<String, String> metadata = new HashMap<>();
        metadata.put("k", StringUtils.repeat('a', 4096));
        metadata.put("small", "v");
        final TransferStatus status = new TransferStatus().setLength(content.length).setMetadata(metadata);
        final HttpResponseOutputStream<HeadObjectResponse> out = feature.write(file, status, ConnectionCallback.noop);
        new StreamCopier(status, status).transfer(new ByteArrayInputStream(content), out);
        out.close();
        // Entry exceeding limit of user-defined metadata is skipped
        final S3AccessControlListFeature acl = new S3AccessControlListFeature(session);
        final Map<String, String> result = new S3MetadataFeature(session, acl).getMetadata(file);
        assertFalse(result.containsKey("k"));
        assertEquals("v", result.get("small"));
        new S3DefaultDeleteFeature(session, acl).delete(Collections.singletonList(file), LoginCallback.noop, new Delete.DisabledCallback());
    }
}
