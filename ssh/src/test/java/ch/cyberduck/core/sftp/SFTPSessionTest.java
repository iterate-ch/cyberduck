package ch.cyberduck.core.sftp;

import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DisabledLoginCallback;
import ch.cyberduck.core.DisabledPasswordStore;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.LoginConnectionService;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.NullLocal;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.cdn.DistributionConfiguration;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.ConnectionRefusedException;
import ch.cyberduck.core.exception.LoginCanceledException;
import ch.cyberduck.core.features.Command;
import ch.cyberduck.core.features.Compress;
import ch.cyberduck.core.features.Symlink;
import ch.cyberduck.core.features.Timestamp;
import ch.cyberduck.core.features.Touch;
import ch.cyberduck.core.features.UnixPermission;
import ch.cyberduck.core.features.Versioning;
import ch.cyberduck.core.proxy.DisabledProxyFinder;
import ch.cyberduck.core.sftp.openssh.OpenSSHHostKeyVerifier;
import ch.cyberduck.core.shared.DefaultVersioningFeature;
import ch.cyberduck.core.ssl.DefaultX509KeyManager;
import ch.cyberduck.core.ssl.DisabledX509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;

import org.junit.Ignore;
import org.junit.Test;

import java.security.PublicKey;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import net.schmizz.sshj.DefaultConfig;
import net.schmizz.sshj.SSHClient;
import net.schmizz.sshj.SecurityProfile;
import net.schmizz.sshj.common.Factory;
import net.schmizz.sshj.transport.cipher.AES256CTR;
import net.schmizz.sshj.transport.kex.Curve25519SHA256;
import net.schmizz.sshj.transport.kex.ECDHNistP;
import net.schmizz.sshj.transport.kex.KeyExchange;
import net.schmizz.sshj.transport.kex.MLKEM768X25519SHA256;
import net.schmizz.sshj.transport.mac.HMACSHA2256;
import net.schmizz.sshj.transport.mac.HMACSHA2512;
import net.schmizz.sshj.transport.mac.MAC;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class SFTPSessionTest extends AbstractSFTPTest {

    @Test
    public void testLoginPassword() {
        assertTrue(session.isConnected());
    }

    @Test
    public void testAllHMAC() throws Exception {
        final DefaultConfig defaultConfig = new DefaultConfig();
        defaultConfig.setMACFactories(
                new HMACSHA2256.Factory(),
                new HMACSHA2512.Factory()
        );
        int supported = 0;
        for(net.schmizz.sshj.common.Factory.Named<MAC> mac : defaultConfig.getMACFactories()) {
            final DefaultConfig configuration = new DefaultConfig();
            configuration.setMACFactories(Collections.singletonList(mac));
            try {
                final SSHClient client = session.connect(HostKeyCallback.noop, LoginCallback.noop, configuration);
                assertTrue(client.isConnected());
                client.close();
                supported++;
            }
            catch(ConnectionRefusedException e) {
                // No algorithm in common with server
            }
        }
        assertTrue("No MAC algorithm in common with server", supported > 0);
    }

    @Test
    public void testAES256CTRCipher() throws Exception {
        final DefaultConfig configuration = new DefaultConfig();
        configuration.setCipherFactories(Collections.singletonList(new AES256CTR.Factory()));
        final SSHClient client = session.connect(HostKeyCallback.noop, LoginCallback.noop, configuration);
        assertTrue(client.isConnected());
        client.close();
    }

    @Test
    public void testECDHNistPKeyExchange() throws Exception {
        final DefaultConfig configuration = new DefaultConfig();
        configuration.setKeyExchangeFactories(Collections.singletonList(new ECDHNistP.Factory256()));
        final SSHClient client = session.connect(HostKeyCallback.noop, LoginCallback.noop, configuration);
        assertTrue(client.isConnected());
        client.close();
    }

    /**
     * Records the key exchange algorithm created after negotiation with the server
     */
    private static List<Factory.Named<KeyExchange>> record(final List<Factory.Named<KeyExchange>> factories,
                                                           final AtomicReference<String> negotiated) {
        return factories.stream().map(factory -> new Factory.Named<KeyExchange>() {
            @Override
            public KeyExchange create() {
                negotiated.set(factory.getName());
                return factory.create();
            }

            @Override
            public String getName() {
                return factory.getName();
            }
        }).collect(Collectors.toList());
    }

    /**
     * Key exchange negotiated with the algorithms of the security profile used by default
     */
    @Test
    public void testKeyExchangeLegacyProfile() throws Exception {
        final DefaultConfig configuration = new DefaultConfig(SecurityProfile.LEGACY);
        final AtomicReference<String> negotiated = new AtomicReference<>();
        configuration.setKeyExchangeFactories(record(configuration.getKeyExchangeFactories(), negotiated));
        final SSHClient client = session.connect(HostKeyCallback.noop, LoginCallback.noop, configuration);
        assertTrue(client.isConnected());
        client.close();
        assertNotNull(negotiated.get());
        if(server != SFTPTestServer.PROFTPD) {
            // Preferred by sshj when supported by the runtime and available in OpenSSH 9.9+ and SFTPGo
            assumeTrue("No ML-KEM support in runtime", MLKEM768X25519SHA256.isSupported());
            assertEquals("mlkem768x25519-sha256", negotiated.get());
        }
    }

    /**
     * Hybrid post-quantum key exchange including transfer of data over the negotiated keys
     */
    @Test
    public void testMLKEM768X25519SHA256KeyExchange() throws Exception {
        assumeTrue("No ML-KEM support in runtime", MLKEM768X25519SHA256.isSupported());
        assumeTrue("No ML-KEM support in server", server != SFTPTestServer.PROFTPD);
        final DefaultConfig configuration = new DefaultConfig(SecurityProfile.LEGACY);
        final AtomicReference<String> negotiated = new AtomicReference<>();
        configuration.setKeyExchangeFactories(record(Collections.singletonList(new MLKEM768X25519SHA256.Factory()), negotiated));
        final SSHClient client = session.connect(HostKeyCallback.noop, LoginCallback.noop, configuration);
        assertTrue(client.isConnected());
        client.authPassword(SFTPTestServer.USER, SFTPTestServer.PASSWORD);
        assertTrue(client.isAuthenticated());
        client.newSFTPClient().ls(server.home());
        client.close();
        assertEquals("mlkem768x25519-sha256", negotiated.get());
    }

    /**
     * Classical key exchange as fallback without ML-KEM
     */
    @Test
    public void testCurve25519SHA256KeyExchange() throws Exception {
        final DefaultConfig configuration = new DefaultConfig(SecurityProfile.LEGACY);
        final AtomicReference<String> negotiated = new AtomicReference<>();
        configuration.setKeyExchangeFactories(record(Collections.singletonList(new Curve25519SHA256.Factory()), negotiated));
        final SSHClient client = session.connect(HostKeyCallback.noop, LoginCallback.noop, configuration);
        assertTrue(client.isConnected());
        client.authPassword(SFTPTestServer.USER, SFTPTestServer.PASSWORD);
        assertTrue(client.isAuthenticated());
        client.newSFTPClient().ls(server.home());
        client.close();
        assertEquals("curve25519-sha256", negotiated.get());
    }

    @Test(expected = LoginCanceledException.class)
    public void testLoginFailureTooManyAuthenticationFailures() throws Exception {
        final Host host = new Host(new SFTPProtocol(), "test.cyberduck.ch", new Credentials(
                "jenkins", "p"
        )) {
            @Override
            public String getProperty(final String key) {
                if("ssh.authentication.agent.enable".equals(key)) {
                    return String.valueOf(false);
                }
                return null;
            }
        };
        final SFTPSession session = new SFTPSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        final AtomicBoolean fail = new AtomicBoolean();
        final LoginConnectionService login = new LoginConnectionService(new DisabledLoginCallback() {
            @Override
            public Credentials prompt(final Host bookmark, String username,
                                      String title, String reason, LoginOptions options) throws LoginCanceledException {
                assertEquals("Login test.cyberduck.ch", title);
                assertEquals("Exhausted available authentication methods. Please contact your web hosting service provider for assistance.", reason);
                fail.set(true);
                throw new LoginCanceledException();
            }
        }, HostKeyCallback.noop, new DisabledPasswordStore(),
                ProgressListener.noop);
        try {
            login.connect(session, CancelCallback.noop);
        }
        catch(LoginCanceledException e) {
            assertTrue(fail.get());
            throw e;
        }
    }

    @Test(expected = LoginCanceledException.class)
    public void testWorkdir() throws Exception {
        final Host host = new Host(new SFTPProtocol(), "test.cyberduck.ch", new Credentials(
                System.getProperties().getProperty("sftp.user"), System.getProperties().getProperty("sftp.password")
        ));
        final SFTPSession session = new SFTPSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        assertNotNull(session.open(new DisabledProxyFinder(), HostKeyCallback.noop, LoginCallback.noop, CancelCallback.noop));
        new SFTPHomeDirectoryService(session).find();
    }

    @Test
    public void testFeatures() {
        final Host host = new Host(new SFTPProtocol(), "test.cyberduck.ch");
        final Session session = new SFTPSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        assertEquals(DefaultVersioningFeature.class, session.getFeature(Versioning.class).getClass());
        assertNotNull(session.getFeature(Compress.class));
        assertNotNull(session.getFeature(UnixPermission.class));
        assertNotNull(session.getFeature(Timestamp.class));
        assertNotNull(session.getFeature(Touch.class));
        assertNotNull(session.getFeature(Symlink.class));
        assertNotNull(session.getFeature(Command.class));
        assertNotNull(session.getFeature(DistributionConfiguration.class));
    }

    @Test(expected = ConnectionCanceledException.class)
    public void testConnectHostKeyDenied() throws Exception {
        final Host host = new Host(new SFTPProtocol(), "test.cyberduck.ch");
        final Session session = new SFTPSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        final AtomicBoolean verify = new AtomicBoolean();
        try {
            session.open(new DisabledProxyFinder(), new HostKeyCallback() {
                @Override
                public boolean verify(Host hostname, PublicKey key) throws ConnectionCanceledException {
                    verify.set(true);
                    throw new ConnectionCanceledException();
                }
            }, LoginCallback.noop, CancelCallback.noop);
        }
        catch(Exception e) {
            assertTrue(verify.get());
            throw e;
        }
    }

    @Test(expected = LoginCanceledException.class)
    public void testConnectNoValidCredentials() throws Exception {
        final Host host = new Host(new SFTPProtocol(), "test.cyberduck.ch", new Credentials("user", "p")) {
            @Override
            public String getProperty(final String key) {
                if("ssh.authentication.agent.enable".equals(key)) {
                    return String.valueOf(false);
                }
                return null;
            }
        };
        final Session session = new SFTPSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        final LoginConnectionService login = new LoginConnectionService(new DisabledLoginCallback() {
            @Override
            public Credentials prompt(final Host bookmark, String username, String title, String reason, LoginOptions options) throws LoginCanceledException {
                throw new LoginCanceledException();
            }
        }, HostKeyCallback.noop, new DisabledPasswordStore(),
                ProgressListener.noop);
        login.connect(session, CancelCallback.noop);
    }

    @Test(expected = LoginCanceledException.class)
    public void testValidateNoValidCredentials() throws Exception {
        final Host host = new Host(new SFTPProtocol(), "test.cyberduck.ch");
        final Session session = new SFTPSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        final AtomicBoolean change = new AtomicBoolean();
        final LoginConnectionService login = new LoginConnectionService(new DisabledLoginCallback() {
            @Override
            public Credentials prompt(final Host bookmark, String username,
                                      String title, String reason, LoginOptions options)
                    throws LoginCanceledException {
                assertEquals("Login test.cyberduck.ch", title);
                assertEquals("Login test.cyberduck.ch – SFTP with username and password. Select the private key in PEM or PuTTY format. No login credentials could be found in the Keychain.", reason);
                change.set(true);
                throw new LoginCanceledException();
            }
        }, HostKeyCallback.noop, new DisabledPasswordStore(),
                ProgressListener.noop);
        try {
            login.check(session, CancelCallback.noop);
        }
        catch(LoginCanceledException e) {
            assertTrue(change.get());
            throw e;
        }
    }

    @Test
    @Ignore
    public void testUsernameChangeReconnect() throws Exception {
        final Host host = new Host(new SFTPProtocol(), "test.cyberduck.ch", new Credentials("u1", "p1"));
        final Session session = new SFTPSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        final AtomicBoolean change = new AtomicBoolean();
        final LoginConnectionService login = new LoginConnectionService(new DisabledLoginCallback() {
            @Override
            public Local select(final Local identity) throws LoginCanceledException {
                return new NullLocal("k");
            }

            @Override
            public Credentials prompt(final Host bookmark, String username, String title, String reason, LoginOptions options) {
                if(change.get()) {
                    assertEquals("Change of username or service not allowed: (u1,ssh-connection) -> (jenkins,ssh-connection). Please contact your web hosting service provider for assistance.", reason);
                    return null;
                }
                else {
                    assertEquals("Login failed", title);
//                    assertEquals("Too many authentication failures for u1. Please contact your web hosting service provider for assistance.", reason);
//                    assertEquals("Exhausted available authentication methods. Please contact your web hosting service provider for assistance.", reason);
                    change.set(true);
                    return new Credentials(System.getProperties().getProperty("sftp.user"), System.getProperties().getProperty("sftp.password"));
                }
            }
        }, HostKeyCallback.noop, new DisabledPasswordStore(),
                ProgressListener.noop);
        login.connect(session, CancelCallback.noop);
        assertTrue(change.get());
    }

    @Test
    public void testHostKeySave() throws Exception {
        final Host host = new Host(new SFTPProtocol(), "test.cyberduck.ch", new Credentials("u1", "p1"));
        final Session session = new SFTPSession(host, new DisabledX509TrustManager(), new DefaultX509KeyManager());
        final Local f = new Local("test/ch/cyberduck/core/sftp", "known_hosts");
        final AtomicReference<String> fingerprint = new AtomicReference<String>();
        try {
            assertNotNull(session.open(new DisabledProxyFinder(), new OpenSSHHostKeyVerifier(f) {
                @Override
                public boolean verify(final Host hostname, final PublicKey key) throws BackgroundException {
                    fingerprint.set(new SSHFingerprintGenerator().fingerprint(key));
                    return super.verify(hostname, key);
                }

                @Override
                protected boolean isUnknownKeyAccepted(final Host hostname, final PublicKey key) {
                    this.allow(hostname, key, true);
                    return true;
                }

                @Override
                protected boolean isChangedKeyAccepted(final Host hostname, final PublicKey key) {
                    fail();
                    return false;
                }
            }, LoginCallback.noop, CancelCallback.noop));
            session.close();
            assertNotNull(session.open(new DisabledProxyFinder(), new OpenSSHHostKeyVerifier(f) {
                @Override
                public boolean verify(final Host hostname, final PublicKey key) throws BackgroundException {
                    assertEquals(fingerprint.get(), new SSHFingerprintGenerator().fingerprint(key));
                    return super.verify(hostname, key);
                }

                @Override
                protected boolean isUnknownKeyAccepted(final Host hostname, final PublicKey key) {
                    return false;
                }

                @Override
                protected boolean isChangedKeyAccepted(final Host hostname, final PublicKey key) {
                    return false;
                }
            }, LoginCallback.noop, CancelCallback.noop));
            session.close();
        }
        finally {
            f.delete();
        }
    }
}
