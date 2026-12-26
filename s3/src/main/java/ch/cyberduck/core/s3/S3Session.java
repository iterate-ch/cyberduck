package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2010 David Kocher. All rights reserved.
 *
 * http://cyberduck.ch/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * Bug fixes, suggestions and comments should be sent to:
 * dkocher@cyberduck.ch
 */

import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.DefaultIOExceptionMappingService;
import ch.cyberduck.core.DisabledListProgressListener;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostKeyCallback;
import ch.cyberduck.core.ListService;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.Profile;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.TemporaryAccessTokens;
import ch.cyberduck.core.UrlProvider;
import ch.cyberduck.core.auth.AWSSessionCredentialsRetriever;
import ch.cyberduck.core.cdn.Distribution;
import ch.cyberduck.core.cdn.DistributionConfiguration;
import ch.cyberduck.core.cloudfront.CloudFrontDistributionConfigurationPreloader;
import ch.cyberduck.core.cloudfront.WebsiteCloudFrontDistributionConfiguration;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.features.*;
import ch.cyberduck.core.http.CustomServiceUnavailableRetryStrategy;
import ch.cyberduck.core.http.ExpectContinueStrategy;
import ch.cyberduck.core.http.HttpSession;
import ch.cyberduck.core.kms.KMSEncryptionFeature;
import ch.cyberduck.core.oauth.OAuth2AuthorizationService;
import ch.cyberduck.core.oauth.OAuth2RequestInterceptor;
import ch.cyberduck.core.proxy.ProxyFinder;
import ch.cyberduck.core.restore.Glacier;
import ch.cyberduck.core.shared.DefaultPathHomeFeature;
import ch.cyberduck.core.shared.DelegatingHomeFeature;
import ch.cyberduck.core.shared.DisabledBulkFeature;
import ch.cyberduck.core.signin.AWSConsoleLoginCredentialsStrategy;
import ch.cyberduck.core.ssl.X509KeyManager;
import ch.cyberduck.core.ssl.X509TrustManager;
import ch.cyberduck.core.sso.IdentityCenterAuthorizationService;
import ch.cyberduck.core.sso.IdentityCenterCredentialsStrategy;
import ch.cyberduck.core.sso.RegisterClientOAuth2RequestInterceptor;
import ch.cyberduck.core.sts.STSAssumeRoleCredentialsStrategy;
import ch.cyberduck.core.sts.STSAssumeRoleWithWebIdentityCredentialsStrategy;
import ch.cyberduck.core.sts.STSAuthorizationService;
import ch.cyberduck.core.sts.STSGetSessionTokenCredentialsStrategy;
import ch.cyberduck.core.threading.CancelCallback;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpEntity;
import org.apache.http.HttpEntityEnclosingRequest;
import org.apache.http.HttpHeaders;
import org.apache.http.HttpHost;
import org.apache.http.HttpRequest;
import org.apache.http.HttpRequestInterceptor;
import org.apache.http.client.methods.HttpPut;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.protocol.HTTP;
import org.apache.http.protocol.HttpContext;
import org.apache.http.protocol.HttpCoreContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.amazonaws.auth.profile.internal.BasicProfile;
import software.amazon.awssdk.awscore.retry.AwsRetryStrategy;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.http.auth.aws.signer.AwsV4HttpSigner;
import software.amazon.awssdk.http.auth.spi.scheme.AuthSchemeOption;
import software.amazon.awssdk.profiles.ProfileFile;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

import static ch.cyberduck.core.s3.S3CredentialsConfigurator.toSsoPredicate;

public class S3Session extends HttpSession<S3Client> {
    private static final Logger log = LogManager.getLogger(S3Session.class);

    private static final String AWS_REGION = "[a-z]{2}(?:-[a-z]+)+-[0-9]+";
    private static final String AWS_HOSTNAME_PATTERN = "(?:[a-z0-9\\-]+\\.)*s3(?:-fips(?:-" + AWS_REGION + ")?|-external-1|-accesspoint|-" + AWS_REGION + ")?"
            + "(?:\\.dualstack)?(?:\\.[a-z0-9\\-]+)?(?:\\.vpce)?\\.amazonaws\\.com";
    private static final Pattern AWS_HOSTNAME = Pattern.compile(AWS_HOSTNAME_PATTERN, Pattern.CASE_INSENSITIVE);
    private static final Pattern AWS_CN_HOSTNAME = Pattern.compile(AWS_HOSTNAME_PATTERN + "(?:\\.cn)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern AWS_STANDARD_HOSTNAME = Pattern.compile("(?:([a-z0-9.\\-]+)\\.)?s3(?:-external-1|-" + AWS_REGION + "|(?:\\.dualstack)?\\." + AWS_REGION + ")?\\.amazonaws\\.com",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern AWS_VPCE_HOSTNAME = Pattern.compile("(?:[a-z0-9\\-]+\\.)?s3\\.[a-z0-9\\-]+\\.vpce\\.amazonaws\\.com", Pattern.CASE_INSENSITIVE);
    private static final Pattern AWS_GOVCLOUD_HOSTNAME = Pattern.compile(".*[.\\-]us-gov-[a-z]+-[0-9]+\\.amazonaws\\.com", Pattern.CASE_INSENSITIVE);

    private final S3AccessControlListFeature acl = new S3AccessControlListFeature(this);
    private final S3ThresholdUploadService upload = new S3ThresholdUploadService(this, acl);

    private final Versioning versioning = preferences.getBoolean("s3.versioning.enable")
            ? new S3VersioningFeature(this, acl) : null;

    private final S3RegionCache regions = new S3RegionCache();

    private final Glacier glacier = new Glacier(this);

    private final Encryption encryption = S3Session.isAwsHostname(host.getHostname())
            ? new KMSEncryptionFeature(this, new S3LocationFeature(this, regions), acl, trust, key) : null;

    private final WebsiteCloudFrontDistributionConfiguration cloudfront = new WebsiteCloudFrontDistributionConfiguration(this,
            new S3LocationFeature(this, regions), trust, key) {
        @Override
        public Distribution read(final Path container, final Distribution.Method method, final LoginCallback prompt) throws BackgroundException {
            final Distribution distribution = super.read(container, method, prompt);
            log.debug("Cache distribution {}", distribution);
            // Replace previously cached value
            final Set<Distribution> cached = distributions.getOrDefault(container, new HashSet<>());
            cached.add(distribution);
            distributions.put(container, cached);
            return distribution;
        }
    };

    private final Map<Path, Set<Distribution>> distributions = new ConcurrentHashMap<>();
    private final CloudFrontDistributionConfigurationPreloader scheduler = new CloudFrontDistributionConfigurationPreloader(this);

    private S3CredentialsStrategy authentication;
    private CloseableHttpClient http;

    private final S3Protocol.AuthenticationHeaderSignatureVersion authenticationHeaderSignatureVersion
            = S3Protocol.AuthenticationHeaderSignatureVersion.getDefault(host.getProtocol());

    public S3Session(final Host host, final X509TrustManager trust, final X509KeyManager key) {
        super(host, new S3BucketHostnameTrustManager(trust, host.getHostname()), key);
    }

    @Override
    protected void logout() throws BackgroundException {
        scheduler.shutdown(false);
        super.logout();
    }

    @Override
    public void disconnect() throws BackgroundException {
        try {
            if(client != null) {
                client.close();
            }
            if(http != null) {
                http.close();
            }
        }
        catch(IOException e) {
            throw new DefaultIOExceptionMappingService().map(e);
        }
        finally {
            http = null;
            super.disconnect();
        }
    }

    /**
     * @return Regions of buckets previously looked up
     */
    public S3RegionCache getRegionCache() {
        return regions;
    }

    /**
     * @return HTTP client used to send requests or null if not connected
     */
    public CloseableHttpClient getHttpClient() {
        return http;
    }

    public S3CredentialsStrategy getAuthentication() {
        return authentication;
    }

    /**
     * @return the identifier for the signature algorithm.
     */
    protected String getSignatureIdentifier() {
        return "AWS";
    }

    public S3Protocol.AuthenticationHeaderSignatureVersion getSignatureVersion() {
        return authenticationHeaderSignatureVersion;
    }

    /**
     * @return header prefix for general Google Storage headers: x-goog-.
     */
    protected String getRestHeaderPrefix() {
        return "x-amz-";
    }

    /**
     * @return header prefix for Google Storage metadata headers: x-goog-meta-.
     */
    protected String getRestMetadataPrefix() {
        return "x-amz-meta-";
    }

    /**
     * @return Builder for HTTP client with connection pool shared for all requests
     */
    protected HttpClientBuilder configure(final ProxyFinder proxy, final LoginCallback prompt) {
        return builder.build(proxy, this, prompt);
    }

    @Override
    protected S3Client connect(final ProxyFinder proxy, final HostKeyCallback hostkey, final LoginCallback prompt, final CancelCallback cancel) throws BackgroundException {
        final HttpClientBuilder configuration = this.configure(proxy, prompt);
        authentication = this.configureCredentialsStrategy(configuration, prompt, cancel);
        log.debug("Configured authentication strategy {}", authentication);
        configuration.setServiceUnavailableRetryStrategy(new CustomServiceUnavailableRetryStrategy(host));
        if(preferences.getBoolean("s3.upload.expect-continue")) {
            final String header = HTTP.EXPECT_DIRECTIVE;
            log.debug("Add request handler for {}", header);
            final ExpectContinueStrategy expect = new ExpectContinueStrategy(host);
            configuration.addInterceptorLast(new HttpRequestInterceptor() {
                @Override
                public void process(final HttpRequest request, final HttpContext context) {
                    if(HttpPut.METHOD_NAME.equals(request.getRequestLine().getMethod())) {
                        if(request instanceof HttpEntityEnclosingRequest) {
                            final HttpEntity entity = ((HttpEntityEnclosingRequest) request).getEntity();
                            if(null != entity && expect.isEnabled(entity.getContentLength())) {
                                // #7621
                                request.addHeader(header, HTTP.EXPECT_CONTINUE);
                            }
                        }
                    }
                }
            });
        }
        configuration.addInterceptorLast(new HttpRequestInterceptor() {
            @Override
            public void process(final HttpRequest request, final HttpContext context) {
                // Ensure the required Host header is set prior to signing.
                final HttpHost host = (HttpHost) context.getAttribute(HttpCoreContext.HTTP_TARGET_HOST);
                if(host != null) {
                    if(host.getPort() == S3Session.this.host.getProtocol().getScheme().getPort()) {
                        request.setHeader(HttpHeaders.HOST, host.getHostName());
                    }
                    else {
                        request.setHeader(HttpHeaders.HOST, host.toHostString());
                    }
                }
            }
        });
        if(S3Protocol.AuthenticationHeaderSignatureVersion.AWS2 == authenticationHeaderSignatureVersion) {
            configuration.addInterceptorLast(new S3AWS2SignatureRequestInterceptor(this));
        }
        http = configuration.build();
        final S3EndpointResolver resolver = new S3EndpointResolver(this, regions);
        final S3RequestSigner signer = new S3RequestSigner(host, authenticationHeaderSignatureVersion, this.getRestHeaderPrefix());
        final ClientOverrideConfiguration.Builder override = ClientOverrideConfiguration.builder()
                // Skip loading configuration from AWS CLI
                .defaultProfileFile(ProfileFile.aggregator().build())
                .retryStrategy(AwsRetryStrategy.doNotRetry())
                .addExecutionInterceptor(new S3BucketNameInterceptor());
        if(preferences.getBoolean("s3.bucket.requesterpays")) {
            // Only for AWS
            if(S3Session.isAwsHostname(host.getHostname())) {
                log.debug("Add request handler for {}", S3RequesterPaysInterceptor.REQUESTER_PAYS_HEADER);
                override.addExecutionInterceptor(new S3RequesterPaysInterceptor());
            }
        }
        return new S3RecoveringClient(S3Client.builder()
                .httpClient(new CyberduckSdkHttpClient(http, this.getRestHeaderPrefix()))
                .credentialsProvider(new S3CredentialsProvider(this::getAuthentication))
                .endpointProvider(resolver)
                .putAuthScheme(signer)
                .authSchemeProvider(params -> Collections.singletonList(AuthSchemeOption.builder().schemeId(signer.schemeId())
                        .putSignerProperty(AwsV4HttpSigner.SERVICE_SIGNING_NAME, "s3")
                        .putSignerProperty(AwsV4HttpSigner.REGION_NAME, S3LocationFeature.DEFAULT_REGION.getIdentifier()).build()))
                // Required but only used as a default. Region for signature is determined for every request
                .region(Region.US_EAST_1)
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .serviceConfiguration(S3Configuration.builder()
                        .chunkedEncodingEnabled(false)
                        .expectContinueEnabled(false).build())
                .overrideConfiguration(override.build())
                .build(), this, resolver, regions);
    }

    @Deprecated
    protected S3CredentialsStrategy configureCredentialsStrategy(final HttpClientBuilder configuration,
                                                                 final LoginCallback prompt) throws BackgroundException {
        return this.configureCredentialsStrategy(configuration, prompt, CancelCallback.noop);
    }

    protected S3CredentialsStrategy configureCredentialsStrategy(final HttpClientBuilder configuration,
                                                                 final LoginCallback prompt, final CancelCallback cancel) throws BackgroundException {
        if(host.getProtocol().isOAuthConfigurable()) {
            if(S3Session.isAwsHostname(host.getHostname())) {
                if(host.getProtocol().getOAuthScopes().contains(IdentityCenterCredentialsStrategy.SSO_ACCOUNT_ACCESS_SCOPE)) {
                    log.debug("Configure SSO");
                    final S3CredentialsConfigurator configurator = new S3CredentialsConfigurator().reload();
                    final Set<BasicProfile> profiles = configurator.getProfiles().values().stream().filter(toSsoPredicate()).collect(Collectors.toSet());
                    if(!profiles.isEmpty()) {
                        if(StringUtils.isBlank(host.getCredentials().getUsername())) {
                            try {
                                final String profile = IdentityCenterAuthorizationService.prompt(host, prompt,
                                        profiles.stream().map(p -> new Location.Name(p.getProfileName())).collect(Collectors.toSet()), null,
                                        LocaleFactory.localizedString("Select AWS CLI Profile Name", "Credentials"), null).getIdentifier();
                                log.debug("Configuring credentials from profile {}", profile);
                                host.setCredentials(configurator.configure(host.setCredentials(new Credentials(profile))));
                            }
                            catch(ConnectionCanceledException e) {
                                // Continue with manual configuration
                            }
                        }
                        else {
                            // Copy properties from AWS CLI profile
                            host.setCredentials(configurator.configure(host));
                        }
                    }
                    final OAuth2RequestInterceptor oauth = new RegisterClientOAuth2RequestInterceptor(configuration.build(), host, trust, key, prompt, cancel)
                            .setFlowType(OAuth2AuthorizationService.FlowType.AuthorizationCode);
                    final IdentityCenterCredentialsStrategy strategy = new IdentityCenterCredentialsStrategy(
                            oauth, host, trust, key, prompt, cancel);
                    log.debug("Return authenticator {}", strategy);
                    return strategy;
                }
                if(AWSConsoleLoginCredentialsStrategy.CLIENT_ID.equals(host.getProtocol().getOAuthClientId())) {
                    // AWS Console Sign-In
                    log.debug("Configure AWS Console Sign-In");
                    return new AWSConsoleLoginCredentialsStrategy(configuration.build(), host, prompt, cancel);
                }
            }
            final OAuth2RequestInterceptor oauth = new OAuth2RequestInterceptor(configuration.build(), host, prompt, cancel)
                    .setRedirectUri(host.getProtocol().getOAuthRedirectUrl());
            if(host.getProtocol().getAuthorization() != null) {
                oauth.setFlowType(OAuth2AuthorizationService.FlowType.valueOf(host.getProtocol().getAuthorization()));
            }
            final S3CredentialsStrategy strategy
                    = new STSAssumeRoleWithWebIdentityCredentialsStrategy(oauth, host, trust, key, prompt, cancel);
            log.debug("Return authenticator {}", strategy);
            return strategy;
        }
        if(S3Session.isAwsHostname(host.getHostname())) {
            // Try auto-configure
            final String context = preferences.getProperty(Profile.CONTEXT_KEY);
            if(Scheme.isURL(context)) {
                log.debug("Auto-configure credentials from HTTP endpoint {}", context);
                // Fetch temporary session token from instance metadata
                return new AWSSessionCredentialsRetriever(trust, key, context);
            }
        }
        if(host.getProtocol().isRoleConfigurable() || host.getProperty(Profile.STS_ROLE_ARN_PROPERTY_KEY) != null) {
            final S3CredentialsStrategy strategy = new STSAssumeRoleCredentialsStrategy(host, trust, key, prompt);
            log.debug("Return authenticator {}", strategy);
            return strategy;
        }
        if(host.getProtocol().isMultiFactorConfigurable() || host.getProperty(Profile.STS_MFA_ARN_PROPERTY_KEY) != null) {
            final S3CredentialsStrategy strategy = new STSGetSessionTokenCredentialsStrategy(host, trust, key, prompt);
            log.debug("Return authenticator {}", strategy);
            return strategy;
        }
        // Keep copy of credentials
        final Credentials credentials = host.getCredentials();
        if(credentials.isTokenAuthentication()) {
            // Tokens already configured from AWS CLI
            return () -> {
                final TemporaryAccessTokens tokens = credentials.getTokens();
                log.debug("Connect with session tokens {}", tokens);
                if(StringUtils.isNotBlank(credentials.getTokens().getSessionToken())) {
                    if(tokens.isExpired()) {
                        log.debug("Refresh expired tokens {} for {}", tokens, host);
                        final S3CredentialsConfigurator configurator = new S3CredentialsConfigurator().reload();
                        credentials.setTokens(configurator.configure(host).getTokens());
                        return credentials;
                    }
                }
                return credentials;
            };
        }
        credentials.setTokens(new TemporaryAccessTokens(host.getCredentials().getUsername(), host.getCredentials().getPassword()));
        return () -> credentials;
    }

    @Override
    public void login(final LoginCallback prompt, final CancelCallback cancel) throws BackgroundException {
        final Credentials credentials = authentication.get();
        final Path home = new DelegatingHomeFeature(new DefaultPathHomeFeature(host)).find();
        if(S3Session.isAwsHostname(host.getHostname(), false)) {
            // Default STS endpoint in commercial partition rejects GovCloud credentials
            final boolean sts = !S3Session.isAwsGovCloudHostname(host.getHostname())
                    || !StringUtils.equals(S3Protocol.DEFAULT_STS_ENDPOINT, host.getProtocol().getSTSEndpoint());
            if(sts && StringUtils.isEmpty(S3EndpointResolver.findBucketInHostname(host))) {
                if(!credentials.isAnonymousLogin()) {
                    // Returns details about the IAM user or role whose credentials are used to call the operation.
                    // No permissions are required to perform this operation.
                    new STSAuthorizationService(host, trust, key, prompt).getCallerIdentity(credentials);
                    return;
                }
            }
        }
        if(home.isRoot() && StringUtils.isEmpty(S3EndpointResolver.findBucketInHostname(host))) {
            log.debug("Skip querying region for {}", home);
            new S3ListService(this, acl).list(home, new DisabledListProgressListener());
        }
        else {
            final Location.Name location = new S3LocationFeature(this, regions).getLocation(home);
            log.debug("Retrieved region {}", location);
            if(!Location.unknown.equals(location)) {
                log.debug("Set default region to {} determined from {}", location, home);
                preferences.setProperty("s3.location", location.getIdentifier());
            }
        }
    }

    public static boolean isAwsHostname(final String hostname) {
        return isAwsHostname(hostname, true);
    }

    public static boolean isAwsHostname(final String hostname, boolean cn) {
        if(cn) {
            // Matches s3.amazonaws.com
            // Matches s3.cn-north-1.amazonaws.com.cn
            // Matches s3.cn-northwest-1.amazonaws.com.cn
            // Matches s3-us-gov-west-1.amazonaws.com
            // Matches s3-fips.dualstack.us-east-1.amazonaws.com
            // Matches ap-123456789012.s3-accesspoint.us-east-1.amazonaws.com
            return AWS_CN_HOSTNAME.matcher(hostname).matches();
        }
        return AWS_HOSTNAME.matcher(hostname).matches();
    }

    /**
     * @return True for regular service endpoints with optional bucket prefix and VPC interface endpoints that can be
     * replaced with a region specific endpoint. False for FIPS, access point and China endpoints.
     */
    public static boolean isAwsStandardHostname(final String hostname) {
        return AWS_STANDARD_HOSTNAME.matcher(hostname).matches() || AWS_VPCE_HOSTNAME.matcher(hostname).matches();
    }

    public static boolean isAwsChinaHostname(final String hostname) {
        return isAwsHostname(hostname, true) && !isAwsHostname(hostname, false);
    }

    /**
     * @return Bucket name prefixed to regular service endpoint or null
     */
    public static String findBucketInAwsHostname(final String hostname) {
        final Matcher matcher = AWS_STANDARD_HOSTNAME.matcher(hostname);
        if(matcher.matches()) {
            return StringUtils.lowerCase(matcher.group(1));
        }
        return null;
    }

    public static boolean isAwsGovCloudHostname(final String hostname) {
        return AWS_GOVCLOUD_HOSTNAME.matcher(hostname).matches();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T _getFeature(final Class<T> type) {
        if(type == ListService.class) {
            return (T) new S3ListService(this, acl);
        }
        if(type == Read.class) {
            return (T) new S3ReadFeature(this);
        }
        if(type == MultipartWrite.class) {
            return (T) new S3MultipartWriteFeature(this, acl);
        }
        if(type == Write.class) {
            return (T) new S3WriteFeature(this, acl);
        }
        if(type == Upload.class) {
            return (T) upload;
        }
        if(type == Directory.class) {
            return (T) new S3DirectoryFeature(this);
        }
        if(type == Move.class) {
            return (T) new S3MoveFeature(this, acl);
        }
        if(type == Copy.class) {
            if(S3Session.isAwsHostname(host.getHostname())) {
                return (T) new S3ThresholdCopyFeature(this);
            }
            return (T) new S3CopyFeature(this, acl);
        }
        if(type == Delete.class) {
            if(S3Session.isAwsHostname(host.getHostname())) {
                return (T) new S3ThresholdDeleteFeature(this, acl);
            }
            return (T) new S3DefaultDeleteFeature(this, acl);
        }
        if(type == AclPermission.class) {
            return (T) acl;
        }
        if(type == Metadata.class) {
            return (T) new S3MetadataFeature(this, acl);
        }
        if(type == Touch.class) {
            return (T) new S3TouchFeature(this);
        }
        if(type == Location.class) {
            return (T) new S3LocationFeature(this, regions);
        }
        if(type == Versioning.class) {
            return (T) versioning;
        }
        if(type == Logging.class) {
            return (T) new S3LoggingFeature(this);
        }
        if(type == Lifecycle.class) {
            return (T) new S3LifecycleConfiguration(this);
        }
        if(type == Encryption.class) {
            return (T) encryption;
        }
        if(type == Redundancy.class) {
            return (T) new S3StorageClassFeature(this, acl);
        }
        if(type == DistributionConfiguration.class) {
            return (T) cloudfront;
        }
        if(type == UrlProvider.class) {
            return (T) new S3UrlProvider(this, distributions);
        }
        if(type == Share.class) {
            return (T) new S3PublicUrlProvider(this, acl);
        }
        if(type == Find.class) {
            return (T) new S3FindFeature(this, acl);
        }
        if(type == AttributesFinder.class) {
            return (T) new S3AttributesFinderFeature(this, acl);
        }
        if(type == TransferAcceleration.class) {
            // Only for AWS. Disable transfer acceleration for AWS GovCloud
            if(host.getHostname().endsWith(preferences.getProperty("s3.hostname.default"))) {
                return (T) new S3TransferAccelerationService(this);
            }
            return null;
        }
        if(type == Bulk.class) {
            if(preferences.getBoolean("s3.accelerate.enable")) {
                // Only for AWS. Disable transfer acceleration for AWS GovCloud
                if(host.getHostname().endsWith(preferences.getProperty("s3.hostname.default"))) {
                    return (T) new S3BulkTransferAccelerationFeature(this, new S3TransferAccelerationService(this));
                }
            }
            return (T) new DisabledBulkFeature();
        }
        if(type == Search.class) {
            return (T) new S3SearchFeature(this, acl);
        }
        if(type == Scheduler.class) {
            if(preferences.getBoolean("s3.cloudfront.preload.enable")) {
                if(StringUtils.isEmpty(S3EndpointResolver.findBucketInHostname(host))) {
                    return (T) scheduler;
                }
            }
        }
        if(type == Restore.class) {
            return (T) glacier;
        }
        if(type == Timestamp.class) {
            if(preferences.getBoolean("s3.timestamp.enable")) {
                return (T) new S3TimestampFeature(this, acl);
            }
            return null;
        }
        if(type == PathContainerService.class) {
            return (T) new S3PathContainerService(host);
        }
        return super._getFeature(type);
    }
}
