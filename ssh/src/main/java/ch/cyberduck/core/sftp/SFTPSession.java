package ch.cyberduck.core.sftp;

/*
 *  Copyright (c) 2007 David Kocher. All rights reserved.
 *  http://cyberduck.ch/
 *
 *  This program is free software; you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation; either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  Bug fixes, suggestions and comments should be sent to:
 *  dkocher@cyberduck.ch
 */

import ch.cyberduck.core.*;
import ch.cyberduck.core.Factory.Platform;
import ch.cyberduck.core.cdn.DistributionConfiguration;
import ch.cyberduck.core.cloudfront.CustomOriginCloudFrontDistributionConfiguration;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.ConnectionRefusedException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.LoginCanceledException;
import ch.cyberduck.core.exception.LoginFailureException;
import ch.cyberduck.core.features.*;
import ch.cyberduck.core.proxy.ProxyFinder;
import ch.cyberduck.core.proxy.ProxySocketFactory;
import ch.cyberduck.core.sftp.auth.IdentityAuthenticationProvider;
import ch.cyberduck.core.sftp.auth.SFTPAgentAuthentication;
import ch.cyberduck.core.sftp.auth.SFTPChallengeResponseAuthentication;
import ch.cyberduck.core.sftp.auth.SFTPGssApiAuthentication;
import ch.cyberduck.core.sftp.auth.SFTPNoneAuthentication;
import ch.cyberduck.core.sftp.auth.SFTPPKCS11Authentication;
import ch.cyberduck.core.sftp.auth.SFTPPasswordAuthentication;
import ch.cyberduck.core.sftp.auth.SFTPPublicKeyAuthentication;
import ch.cyberduck.core.sftp.compression.JcraftDelayedZlibCompression;
import ch.cyberduck.core.sftp.compression.JcraftZlibCompression;
import ch.cyberduck.core.sftp.openssh.OpenSSHAgentAuthenticator;
import ch.cyberduck.core.sftp.openssh.OpenSSHHostnameConfigurator;
import ch.cyberduck.core.sftp.openssh.OpenSSHIdentityAgentConfigurator;
import ch.cyberduck.core.sftp.openssh.OpenSSHPKCS11ProviderConfigurator;
import ch.cyberduck.core.sftp.openssh.OpenSSHPreferredAuthenticationsConfigurator;
import ch.cyberduck.core.sftp.openssh.OpenSSHProxyCommandConnector;
import ch.cyberduck.core.sftp.openssh.WindowsOpenSSHAgentAuthenticator;
import ch.cyberduck.core.shared.DelegatingHomeFeature;
import ch.cyberduck.core.shared.TildeResolvingHomeFeature;
import ch.cyberduck.core.shared.WorkdirHomeFeature;
import ch.cyberduck.core.ssl.X509KeyManager;
import ch.cyberduck.core.ssl.X509TrustManager;
import ch.cyberduck.core.threading.CancelCallback;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.charset.Charset;
import java.security.PublicKey;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import com.hierynomus.sshj.key.KeyAlgorithm;
import com.hierynomus.sshj.key.KeyAlgorithms;
import net.schmizz.concurrent.Promise;
import net.schmizz.keepalive.KeepAlive;
import net.schmizz.keepalive.KeepAliveProvider;
import net.schmizz.sshj.Config;
import net.schmizz.sshj.DefaultConfig;
import net.schmizz.sshj.SSHClient;
import net.schmizz.sshj.common.DisconnectReason;
import net.schmizz.sshj.common.Factory.Named;
import net.schmizz.sshj.common.KeyType;
import net.schmizz.sshj.common.SSHException;
import net.schmizz.sshj.connection.channel.direct.DirectConnection;
import net.schmizz.sshj.sftp.Request;
import net.schmizz.sshj.sftp.Response;
import net.schmizz.sshj.sftp.SFTPEngine;
import net.schmizz.sshj.sftp.SFTPException;
import net.schmizz.sshj.signature.Signature;
import net.schmizz.sshj.signature.SignatureRSA;
import net.schmizz.sshj.transport.DisconnectListener;
import net.schmizz.sshj.transport.NegotiatedAlgorithms;
import net.schmizz.sshj.transport.Transport;
import net.schmizz.sshj.transport.cipher.Cipher;
import net.schmizz.sshj.transport.compression.NoneCompression;
import net.schmizz.sshj.transport.verification.AlgorithmsVerifier;
import net.schmizz.sshj.transport.verification.HostKeyVerifier;

public class SFTPSession extends Session<SSHClient> {
    private static final Logger log = LogManager.getLogger(SFTPSession.class);

    private LoggingSFTPEngine sftp;
    private StateDisconnectListener disconnectListener;
    private NegotiatedAlgorithms algorithms;
    private OpenSSHProxyCommandConnector proxycommand;

    private final X509TrustManager trust;
    private final X509KeyManager key;

    public SFTPSession(final Host h, final X509TrustManager trust, final X509KeyManager key) {
        super(h);
        this.trust = trust;
        this.key = key;
    }

    @Override
    public boolean isConnected() {
        if(super.isConnected()) {
            return client.isConnected();
        }
        return false;
    }

    @Override
    protected SSHClient connect(final ProxyFinder proxy, final HostKeyCallback key, final LoginCallback prompt, final CancelCallback cancel) throws BackgroundException {
        final DefaultConfig configuration = new DefaultConfig();
        if("zlib".equals(preferences.getProperty("ssh.compression"))) {
            configuration.setCompressionFactories(Arrays.asList(
                    new JcraftDelayedZlibCompression.Factory(),
                    new JcraftZlibCompression.Factory(),
                    new NoneCompression.Factory()));
        }
        else {
            configuration.setCompressionFactories(Collections.singletonList(new NoneCompression.Factory()));
        }
        configuration.setVersion(new PreferencesUseragentProvider().get());
        final KeepAliveProvider heartbeat;
        if(preferences.getProperty("ssh.heartbeat.provider").equals("keep-alive")) {
            heartbeat = KeepAliveProvider.KEEP_ALIVE;
        }
        else {
            heartbeat = AuthenticatedHeartbeater.PROVIDER;
        }
        configuration.setKeepAliveProvider(heartbeat);
        configuration.setCipherFactories(this.lowestPriorityForCBC(configuration.getCipherFactories()));
        configuration.setKeyAlgorithms(withRsaSha2Certificates(configuration.getKeyAlgorithms()));
        return this.connect(key, prompt, configuration);
    }

    protected SSHClient connect(final HostKeyCallback key, final LoginCallback prompt, final Config configuration) throws BackgroundException {
        final SSHClient connection = this.toClient(key, configuration);
        try {
            // Look for jump host configuration
            final Host proxy = host.getJumphost();
            if(null != proxy) {
                log.info("Connect using jump host configuration {}", proxy);
                final SSHClient hop = this.toClient(key, configuration);
                hop.connect(proxy.getHostname(), proxy.getPort());
                // Authenticate with jump host
                this.authenticate(hop, proxy, prompt, CancelCallback.noop);
                log.debug("Authenticated with jump host {}", proxy);
                final DirectConnection tunnel = hop.newDirectConnection(
                        new OpenSSHHostnameConfigurator().getHostname(host.getHostname()), host.getPort());
                // Connect to internal host
                connection.connectVia(tunnel);
            }
            else {
                // Look for proxy command configuration (OpenSSH ProxyCommand)
                final String command = JumpHostConfiguratorFactory.get(host.getProtocol()).getProxyCommand(host.getHostname());
                if(null != command) {
                    log.info("Connect using proxy command {}", command);
                    proxycommand = new OpenSSHProxyCommandConnector().connect(command,
                            new OpenSSHHostnameConfigurator().getHostname(host.getHostname()), host.getPort(),
                            host.getCredentials().getUsername());
                    // Tunnel the transport through the standard streams of the helper process
                    connection.connectVia(proxycommand.getInputStream(), proxycommand.getOutputStream());
                }
                else {
                    connection.connect(new OpenSSHHostnameConfigurator().getHostname(host.getHostname()), host.getPort());
                }
            }
            return connection;
        }
        catch(IOException e) {
            if(null != proxycommand) {
                proxycommand.close();
            }
            throw new SFTPExceptionMappingService().map(e);
        }
    }

    private SSHClient toClient(final HostKeyCallback key, final Config configuration) {
        final SSHClient connection = new SSHClient(configuration);
        final KeepAlive keepalive = connection.getConnection().getKeepAlive();
        keepalive.setKeepAliveInterval(preferences.getInteger("ssh.heartbeat.seconds"));
        final int timeout = ConnectionTimeoutFactory.get(preferences).getTimeout() * 1000;
        connection.getTransport().setTimeoutMs(timeout);
        connection.setTimeout(timeout);
        connection.setSocketFactory(new ProxySocketFactory(host));
        connection.addHostKeyVerifier(new HostKeyVerifier() {
            @Override
            public boolean verify(final String hostname, final int port, final PublicKey publicKey) {
                try {
                    return key.verify(host, publicKey);
                }
                catch(BackgroundException e) {
                    log.warn("Error {} verifying host key {} connecting to {}:{}", e, publicKey, hostname, port);
                    return false;
                }
            }

            @Override
            public List<String> findExistingAlgorithms(final String hostname, final int port) {
                return Collections.emptyList();
            }
        });
        connection.addAlgorithmsVerifier(new AlgorithmsVerifier() {
            @Override
            public boolean verify(final NegotiatedAlgorithms negotiatedAlgorithms) {
                log.info("Negotiated algorithms {}", negotiatedAlgorithms);
                algorithms = negotiatedAlgorithms;
                return true;
            }
        });
        final Charset charset = Charset.forName(host.getEncoding());
        log.debug("Use character encoding {}", charset);
        connection.setRemoteCharset(charset);
        disconnectListener = new StateDisconnectListener();
        final Transport transport = connection.getTransport();
        transport.setDisconnectListener(disconnectListener);
        return connection;
    }

    @Override
    public boolean alert(final ConnectionCallback prompt) throws BackgroundException {
        if(null == algorithms) {
            return super.alert(prompt);
        }
        if(!preferences.getBoolean(String.format("ssh.algorithm.whitelist.%s", host.getHostname()))) {
            if(preferences.getList("ssh.algorithm.cipher.blacklist").contains(algorithms.getClient2ServerCipherAlgorithm())) {
                this.alert(prompt, algorithms.getClient2ServerCipherAlgorithm());
            }
            if(preferences.getList("ssh.algorithm.cipher.blacklist").contains(algorithms.getServer2ClientCipherAlgorithm())) {
                this.alert(prompt, algorithms.getServer2ClientCipherAlgorithm());
            }
            if(preferences.getList("ssh.algorithm.mac.blacklist").contains(algorithms.getClient2ServerMACAlgorithm())) {
                this.alert(prompt, algorithms.getClient2ServerMACAlgorithm());
            }
            if(preferences.getList("ssh.algorithm.mac.blacklist").contains(algorithms.getServer2ClientMACAlgorithm())) {
                this.alert(prompt, algorithms.getServer2ClientMACAlgorithm());
            }
            if(preferences.getList("ssh.algorithm.kex.blacklist").contains(algorithms.getKeyExchangeAlgorithm())) {
                this.alert(prompt, algorithms.getKeyExchangeAlgorithm());
            }
            if(preferences.getList("ssh.algorithm.signature.blacklist").contains(algorithms.getSignatureAlgorithm())) {
                this.alert(prompt, algorithms.getSignatureAlgorithm());
            }
        }
        return super.alert(prompt);
    }

    private void alert(final ConnectionCallback prompt, final String algorithm) throws ConnectionCanceledException {
        prompt.warn(host, MessageFormat.format(LocaleFactory.localizedString("Insecure algorithm {0} negotiated with server", "Credentials"),
                        algorithm),
                new StringAppender()
                        .append(LocaleFactory.localizedString("The algorithm is possibly too weak to meet current cryptography standards", "Credentials"))
                        .append(LocaleFactory.localizedString("Please contact your web hosting service provider for assistance", "Support")).toString(),
                LocaleFactory.localizedString("Continue", "Credentials"),
                LocaleFactory.localizedString("Disconnect", "Credentials"),
                String.format("ssh.algorithm.whitelist.%s", host.getHostname()));
    }

    @Override
    public void login(final LoginCallback prompt, final CancelCallback cancel) throws BackgroundException {
        this.authenticate(client, host, prompt, cancel);
        try {
            sftp = new LoggingSFTPEngine(client, this).init();
            sftp.setTimeoutMs(ConnectionTimeoutFactory.get(preferences).getTimeout() * 1000);
        }
        catch(IOException e) {
            throw new SFTPExceptionMappingService().map(e);
        }
    }

    private void authenticate(final SSHClient client, final Host host, final LoginCallback prompt, final CancelCallback cancel) throws BackgroundException {
        final Credentials credentials = host.getCredentials();
        try {
            if(new SFTPNoneAuthentication(client).authenticate(host, prompt, cancel)) {
                return;
            }
        }
        catch(LoginFailureException e) {
            // Expected. The main purpose of sending this request is to get the list of supported methods from the server
        }
        // Ordered list of preferred authentication methods
        final List<IdentityAuthenticationProvider> defaultMethods = new ArrayList<>();
        if(preferences.getBoolean("ssh.authentication.agent.enable")) {
            final String configuration = new OpenSSHIdentityAgentConfigurator().getIdentityAgent(host.getHostname());
            if(configuration != null) {
                final String identityAgent = LocalFactory.get(configuration).getAbsolute();
                log.debug("Determined identity agent {} for {}", identityAgent, host.getHostname());
                switch(Platform.getDefault()) {
                    case windows:
                        defaultMethods.add(new SFTPAgentAuthentication(client, new WindowsOpenSSHAgentAuthenticator(identityAgent)));
                        break;
                    default:
                        defaultMethods.add(new SFTPAgentAuthentication(client, new OpenSSHAgentAuthenticator(identityAgent)));
                        break;
                }
            }
        }
        if(preferences.getBoolean("ssh.authentication.pkcs11.enable")) {
            // Equivalent to PKCS11Provider in ssh_config respectively ssh -I
            String library = new OpenSSHPKCS11ProviderConfigurator().getProvider(host.getHostname());
            if(null == library) {
                library = preferences.getProperty("connection.keystore.pkcs11.library");
            }
            if(StringUtils.isNotBlank(library)) {
                log.debug("Determined PKCS11 library {} for {}", library, host.getHostname());
                defaultMethods.add(new SFTPPKCS11Authentication(client, library));
            }
        }
        defaultMethods.add(new SFTPPublicKeyAuthentication(client));
        if(preferences.getBoolean("ssh.authentication.gssapi.enable")) {
            defaultMethods.add(new SFTPGssApiAuthentication(client));
        }
        if(credentials.isPasswordAuthentication()) {
            defaultMethods.add(0, new SFTPPasswordAuthentication(client));
            defaultMethods.add(0, new SFTPChallengeResponseAuthentication(client));
        }
        else {
            defaultMethods.add(new SFTPChallengeResponseAuthentication(client));
            defaultMethods.add(new SFTPPasswordAuthentication(client));
        }
        final LinkedHashMap<String, List<IdentityAuthenticationProvider>> methodsMap = new LinkedHashMap<>();
        defaultMethods.forEach(m -> methodsMap.computeIfAbsent(m.getMethod(), k -> new ArrayList<>()).add(m));
        final List<IdentityAuthenticationProvider> methods = new ArrayList<>();
        final String[] preferred = new OpenSSHPreferredAuthenticationsConfigurator().getPreferred(host.getHostname());
        if(preferred != null) {
            log.debug("Filter authentication methods with {}", Arrays.toString(preferred));
            for(String p : preferred) {
                final List<IdentityAuthenticationProvider> providers = methodsMap.remove(p);
                if(providers != null) {
                    methods.addAll(providers);
                }
            }
        }
        methodsMap.values().forEach(methods::addAll);
        log.debug("Attempt login with {} authentication methods {}", methods.size(), Arrays.toString(methods.toArray()));
        BackgroundException lastFailure = null;
        // A method not allowed initially may be allowed after partial success with another method, as with
        // AuthenticationMethods publickey,password in sshd_config. Repeat with methods not yet attempted or with
        // private key selected in login prompt since last attempt until no further attempt is possible
        // Private key identity of credentials after last attempt for each method. Empty when attempted without key
        final Map<IdentityAuthenticationProvider, Optional<Local>> attempted = new HashMap<>();
        // Set when any method was attempted in a pass. Without attempt no further pass is required as the list of
        // allowed methods on the server and the credentials have not changed since
        boolean progress;
        do {
            progress = false;
            for(IdentityAuthenticationProvider auth : methods) {
                final Optional<Local> identity = Optional.ofNullable(credentials.getIdentity());
                // Skip method already attempted with same private key. Matches when attempted with no key and still
                // no key in credentials. Never matches for method not yet attempted as null is not equal to any Optional
                if(identity.equals(attempted.get(auth))) {
                    continue;
                }
                if(attempted.containsKey(auth)) {
                    // Private key changed since last attempt, e.g. selected in login prompt of another method. Only
                    // attempt again with public key authentication using the selected key. Otherwise, agent would offer
                    // all its keys again exceeding MaxAuthTries before the selected key is tried
                    if(!identity.filter(key -> auth.accepts(host, key)).isPresent()) {
                        log.debug("Skip authentication method {} not using private key {}", auth, identity);
                        // Mark as done with selected key
                        attempted.put(auth, identity);
                        continue;
                    }
                }
                cancel.verify();
                try {
                    // Obtain latest list of allowed methods
                    final Collection<String> allowed = client.getUserAuth().getAllowedMethods();
                    log.debug("Remaining authentication methods {}", Arrays.toString(allowed.toArray()));
                    if(!allowed.contains(auth.getMethod())) {
                        log.warn("Skip authentication method {} not allowed", auth);
                        continue;
                    }
                    // Method is attempted in this pass. Its result may change allowed methods with partial success or
                    // set a private key in credentials from login prompt requiring another pass
                    progress = true;
                    log.info("Attempt authentication with credentials {} and authentication method {}", credentials, auth);
                    try {
                        if(auth.authenticate(host, prompt, cancel)) {
                            log.info("Authentication succeeded with credentials {} and authentication method {}", credentials, auth);
                            // Success
                            break;
                        }
                        else {
                            // Check if authentication is partial
                            if(client.getUserAuth().hadPartialSuccess()) {
                                log.info("Partial login success with credentials {} and authentication method {}", credentials, auth);
                            }
                            else {
                                log.warn("Login refused with credentials {} and authentication method {}", credentials, auth);
                            }
                            // Continue trying next authentication method
                        }
                    }
                    catch(LoginFailureException e) {
                        log.warn("Login failed with credentials {} and authentication method {}", credentials, auth);
                        if(!client.isConnected()) {
                            log.warn("Server disconnected after failed authentication attempt with method {}", auth);
                            // No more connected. When changing the username the connection is closed by the server.
                            throw e;
                        }
                        lastFailure = e;
                    }
                    finally {
                        // Identity possibly set in login prompt of this method
                        attempted.put(auth, Optional.ofNullable(credentials.getIdentity()));
                    }
                }
                catch(IllegalStateException ignored) {
                    log.warn("Server disconnected with {} while trying authentication method {}", disconnectListener.getFailure(), auth);
                    try {
                        if(null == disconnectListener.getFailure()) {
                            throw new ConnectionRefusedException(LocaleFactory.localizedString("Login failed", "Credentials"), ignored);
                        }
                        throw new SFTPExceptionMappingService().map(LocaleFactory.localizedString("Login failed", "Credentials"),
                                disconnectListener.getFailure());
                    }
                    catch(InteroperabilityException e) {
                        throw new LoginFailureException(e.getDetail(false), e);
                    }
                }
                catch(InteroperabilityException e) {
                    throw new LoginFailureException(e.getDetail(false), e);
                }
                if(!identity.equals(Optional.ofNullable(credentials.getIdentity()))) {
                    // Private key selected in login prompt of this method. Restart with first method to attempt public
                    // key authentication with selected key before the next method prompts again
                    log.debug("Restart with private key {} selected in authentication method {}", credentials.getIdentity(), auth);
                    break;
                }
            }
        }
        // Repeat until authenticated or a pass completes with no method attempted
        while(progress && !client.isAuthenticated());
        if(!client.isAuthenticated()) {
            if(null == lastFailure) {
                throw new LoginFailureException(MessageFormat.format(LocaleFactory.localizedString(
                        "Login {0} with username and password", "Credentials"), BookmarkNameProvider.toString(host)));
            }
            throw lastFailure;
        }
        final String banner = client.getUserAuth().getBanner();
        if(StringUtils.isNotBlank(banner)) {
            this.log(Type.response, banner);
        }
    }

    public LoggingSFTPEngine sftp() throws LoginCanceledException {
        if(null == sftp) {
            throw new LoginCanceledException();
        }
        return sftp;
    }

    @Override
    public void logout() throws BackgroundException {
        try {
            if(null != sftp) {
                sftp.close();
            }
        }
        catch(IOException e) {
            throw new SFTPExceptionMappingService().map(e);
        }
        finally {
            super.logout();
        }
    }

    @Override
    public void disconnect() throws BackgroundException {
        try {
            if(client != null) {
                client.close();
            }
        }
        catch(IOException e) {
            log.warn("Ignore disconnect failure {}", e.getMessage());
        }
        if(null != proxycommand) {
            proxycommand.close();
        }
        super.disconnect();
    }

    /**
     * Offer RSA certificates with a SHA-2 signature which are not part of the default configuration. Required for
     * servers refusing the SHA-1 signature of ssh-rsa-cert-v01@openssh.com such as Azure Blob Storage.
     *
     * @see <a href="https://github.com/hierynomus/sshj/issues/1069">sshj#1069</a>
     */
    static List<Named<KeyAlgorithm>> withRsaSha2Certificates(final List<Named<KeyAlgorithm>> factories) {
        final List<String> names = factories.stream().map(Named::getName).collect(Collectors.toList());
        final List<Named<KeyAlgorithm>> missing = new ArrayList<>();
        if(!names.contains("rsa-sha2-512-cert-v01@openssh.com")) {
            missing.add(new KeyAlgorithms.Factory("rsa-sha2-512-cert-v01@openssh.com",
                    new RsaCertificateSignatureFactory("rsa-sha2-512-cert-v01@openssh.com", "SHA512withRSA", "rsa-sha2-512"),
                    KeyType.RSA_CERT));
        }
        if(!names.contains("rsa-sha2-256-cert-v01@openssh.com")) {
            missing.add(new KeyAlgorithms.Factory("rsa-sha2-256-cert-v01@openssh.com",
                    new RsaCertificateSignatureFactory("rsa-sha2-256-cert-v01@openssh.com", "SHA256withRSA", "rsa-sha2-256"),
                    KeyType.RSA_CERT));
        }
        if(missing.isEmpty()) {
            return factories;
        }
        // Ahead of legacy SHA-1 certificate
        int index = names.indexOf(KeyType.RSA_CERT.toString());
        if(index < 0) {
            index = factories.size();
        }
        final List<Named<KeyAlgorithm>> result = new ArrayList<>(factories);
        result.addAll(index, missing);
        return result;
    }

    private static final class RsaCertificateSignatureFactory implements Named<Signature> {
        private final String name;
        private final String algorithm;
        private final String signature;

        private RsaCertificateSignatureFactory(final String name, final String algorithm, final String signature) {
            this.name = name;
            this.algorithm = algorithm;
            this.signature = signature;
        }

        @Override
        public Signature create() {
            return new SignatureRSA(algorithm, KeyType.RSA_CERT, signature);
        }

        @Override
        public String getName() {
            return name;
        }
    }

    private List<Named<Cipher>> lowestPriorityForCBC(final List<Named<Cipher>> factories) {
        return factories.stream().sorted((c1, c2) -> {
            if(c1.getName().endsWith("cbc")) {
                return 1;
            }
            if(c2.getName().endsWith("cbc")) {
                return -1;
            }
            return 0;

        }).collect(Collectors.toList());
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T _getFeature(final Class<T> type) {
        if(type == ListService.class) {
            return (T) new SFTPListService(this);
        }
        if(type == Find.class) {
            return (T) new SFTPFindFeature(this);
        }
        if(type == AttributesFinder.class) {
            return (T) new SFTPAttributesFinderFeature(this);
        }
        if(type == Read.class) {
            return (T) new SFTPReadFeature(this);
        }
        if(type == Upload.class) {
            return (T) new SFTPUploadFeature();
        }
        if(type == Write.class) {
            return (T) new SFTPWriteFeature(this);
        }
        if(type == Directory.class) {
            return (T) new SFTPDirectoryFeature(this);
        }
        if(type == Delete.class) {
            return (T) new SFTPDeleteFeature(this);
        }
        if(type == Move.class) {
            return (T) new SFTPMoveFeature(this);
        }
        if(type == Copy.class) {
            if(null != sftp && sftp.isExtensionSupported(SFTPCopyFeature.EXTENSION)) {
                return (T) new SFTPCopyFeature(this);
            }
            if(null != sftp && sftp.isExtensionSupported(SFTPCopyDataFeature.EXTENSION)) {
                return (T) new SFTPCopyDataFeature(this);
            }
            // Fallback to download and upload when server does not advertise extension
        }
        if(type == UnixPermission.class) {
            return (T) new SFTPUnixPermissionFeature(this);
        }
        if(type == Timestamp.class) {
            return (T) new SFTPTimestampFeature(this);
        }
        if(type == Touch.class) {
            return (T) new SFTPTouchFeature(this);
        }
        if(type == Symlink.class) {
            return (T) new SFTPSymlinkFeature(this);
        }
        if(type == Command.class) {
            return (T) new SFTPCommandFeature(this);
        }
        if(type == Compress.class) {
            return (T) new SFTPCompressFeature(this);
        }
        if(type == DistributionConfiguration.class) {
            return (T) new CustomOriginCloudFrontDistributionConfiguration(host, trust, key);
        }
        if(type == Home.class) {
            return (T) new DelegatingHomeFeature(new WorkdirHomeFeature(host), new TildeResolvingHomeFeature(host, new SFTPHomeDirectoryService(this)));
        }
        if(type == Quota.class) {
            return (T) new SFTPQuotaFeature(this);
        }
        return super._getFeature(type);
    }

    private static final class StateDisconnectListener implements DisconnectListener {
        private SSHException failure;

        @Override
        public void notifyDisconnect(final DisconnectReason reason, final String message) {
            log.warn("Disconnected {}", reason);
            failure = new SSHException(reason, message);
        }

        /**
         * @return Last disconnect reason
         */
        public SSHException getFailure() {
            return failure;
        }
    }

    public static final class LoggingSFTPEngine extends SFTPEngine {
        private final TranscriptListener transcript;

        public LoggingSFTPEngine(final SSHClient client, final TranscriptListener transcript) throws SSHException {
            super(client, String.valueOf(Path.DELIMITER));
            this.transcript = transcript;
        }

        @Override
        public LoggingSFTPEngine init() throws IOException {
            super.init();
            return this;
        }

        @Override
        protected LoggingSFTPEngine init(final int requestedVersion) throws IOException {
            super.init(requestedVersion);
            return this;
        }

        /**
         * @param name Extension name as advertised by the server in the version packet
         * @return True if the server advertised the given extension either as top-level key or by name within the
         * supported or supported2 extension lists
         */
        public boolean isExtensionSupported(final String name) {
            if(serverExtensions.containsKey(name)) {
                return true;
            }
            // The extension names are embedded as length-prefixed strings in the binary payload of supported and
            // supported2 (draft-ietf-secsh-filexfer-13 §5.4). Names are ASCII and survive the UTF-8 decoding in sshj
            // unchanged, so match the uint32 length prefix along with the name to avoid partial matches
            final String encoded = "\0\0\0" + (char) name.length() + name;
            for(final String list : new String[]{"supported", "supported2"}) {
                final String data = serverExtensions.get(list);
                if(null != data && data.contains(encoded)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public Promise<Response, SFTPException> request(final Request req) throws IOException {
            transcript.log(Type.request, String.format("%d %s", req.getRequestID(), req.getType()));
            return super.request(req);
        }
    }
}
