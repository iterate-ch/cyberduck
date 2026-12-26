package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2013 David Kocher. All rights reserved.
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
 * Bug fixes, suggestions and comments should be sent to feedback@cyberduck.ch
 */

import ch.cyberduck.core.Acl;
import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.IndexedListProgressListener;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.NullFilter;
import ch.cyberduck.core.PasswordCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.ProxyListProgressListener;
import ch.cyberduck.core.VersioningConfiguration;
import ch.cyberduck.core.cache.LRUCache;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Versioning;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.EnumSet;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.BucketVersioningStatus;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetBucketVersioningRequest;
import software.amazon.awssdk.services.s3.model.GetBucketVersioningResponse;
import software.amazon.awssdk.services.s3.model.MFADelete;
import software.amazon.awssdk.services.s3.model.MFADeleteStatus;
import software.amazon.awssdk.services.s3.model.MetadataDirective;
import software.amazon.awssdk.services.s3.model.PutBucketVersioningRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

public class S3VersioningFeature implements Versioning {
    private static final Logger log = LogManager.getLogger(S3VersioningFeature.class);

    private final S3Session session;
    private final PathContainerService containerService;
    private final S3AccessControlListFeature acl;

    private final LRUCache<Path, VersioningConfiguration> cache
            = LRUCache.build(10);

    public S3VersioningFeature(final S3Session session, final S3AccessControlListFeature acl) {
        this.session = session;
        this.acl = acl;
        this.containerService = new S3PathContainerService(session.getHost());
    }

    @Override
    public void setConfiguration(final Path file, final PasswordCallback prompt, final VersioningConfiguration configuration) throws BackgroundException {
        final Path bucket = containerService.getContainer(file);
        try {
            final VersioningConfiguration current = this.getConfiguration(bucket);
            if(current.isMultifactor()) {
                // The bucket is already MFA protected.
                final Credentials factor = this.getToken(prompt);
                if(configuration.isEnabled()) {
                    if(current.isEnabled()) {
                        log.debug("Versioning already enabled for bucket {}", bucket);
                    }
                    else {
                        // Enable versioning if not already active.
                        log.debug("Enable bucket versioning with MFA {} for {}", factor.getUsername(), bucket);
                        this.setConfiguration(bucket, true, true, factor);
                    }
                }
                else {
                    log.debug("Suspend bucket versioning with MFA {} for {}", factor.getUsername(), bucket);
                    this.setConfiguration(bucket, false, false, factor);
                }
                if(configuration.isEnabled() && !configuration.isMultifactor()) {
                    log.debug("Disable MFA {} for {}", factor.getUsername(), bucket);
                    // User has choosen to disable MFA
                    final Credentials factor2 = this.getToken(prompt);
                    this.setConfiguration(bucket, true, false, factor2);
                }
            }
            else {
                if(configuration.isEnabled()) {
                    if(configuration.isMultifactor()) {
                        final Credentials factor = this.getToken(prompt);
                        log.debug("Enable bucket versioning with MFA {} for {}", factor.getUsername(), bucket);
                        this.setConfiguration(bucket, true, true, factor);
                    }
                    else {
                        if(current.isEnabled()) {
                            log.debug("Versioning already enabled for bucket {}", bucket);
                        }
                        else {
                            log.debug("Enable bucket versioning for {}", bucket);
                            this.setConfiguration(bucket, true, false, null);
                        }
                    }
                }
                else {
                    log.debug("Susped bucket versioning for {}", bucket);
                    this.setConfiguration(bucket, false, false, null);
                }
            }
            cache.remove(bucket);
        }
        catch(SdkException e) {
            throw new S3ExceptionMappingService().map("Failure to write attributes of {0}", e, bucket);
        }
    }

    /**
     * @param factor Serial number and token code for multi-factor authentication or null
     */
    private void setConfiguration(final Path bucket, final boolean enabled, final boolean multifactor, final Credentials factor) {
        session.getClient().putBucketVersioning(PutBucketVersioningRequest.builder()
                .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                .mfa(null == factor ? null : String.format("%s %s", factor.getUsername(), factor.getPassword()))
                .versioningConfiguration(software.amazon.awssdk.services.s3.model.VersioningConfiguration.builder()
                        .status(enabled ? BucketVersioningStatus.ENABLED : BucketVersioningStatus.SUSPENDED)
                        .mfaDelete(multifactor ? MFADelete.ENABLED : MFADelete.DISABLED).build()).build());
    }

    @Override
    public VersioningConfiguration getConfiguration(final Path file) throws BackgroundException {
        final Path bucket = containerService.getContainer(file);
        if(cache.contains(bucket)) {
            return cache.get(bucket);
        }
        try {
            final GetBucketVersioningResponse status = session.getClient().getBucketVersioning(GetBucketVersioningRequest.builder()
                    .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket)).build());
            final VersioningConfiguration configuration = new VersioningConfiguration(BucketVersioningStatus.ENABLED == status.status(),
                    MFADeleteStatus.ENABLED == status.mfaDelete());
            cache.put(bucket, configuration);
            return configuration;
        }
        catch(SdkException e) {
            try {
                throw new S3ExceptionMappingService().map("Cannot read container configuration", e);
            }
            catch(AccessDeniedException l) {
                cache.put(bucket, VersioningConfiguration.empty());
                log.warn("Missing permission to read versioning configuration for {} {}", bucket, e.getMessage());
                return VersioningConfiguration.empty();
            }
            catch(InteroperabilityException | NotfoundException i) {
                cache.put(bucket, VersioningConfiguration.empty());
                log.warn("Not supported to read versioning configuration for {} {}", bucket, e.getMessage());
                return VersioningConfiguration.empty();
            }
        }
    }

    /**
     * Versioning support. Copy a previous version of the object into the same bucket. The copied object becomes the
     * latest version of that object and all object versions are preserved.
     */
    @Override
    public void revert(final Path file) throws BackgroundException {
        if(file.isFile()) {
            try {
                // Keep same storage class
                final PathAttributes attributes = new S3AttributesFinderFeature(session, acl).find(file);
                final Path bucket = containerService.getContainer(file);
                final PutObjectRequest.Builder destination = S3RequestMapper.withEncryption(PutObjectRequest.builder(), attributes.getEncryption())
                        .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                        .key(containerService.getKey(file))
                        .storageClass(attributes.getStorageClass());
                final Acl list = acl.getPermission(file);
                if(list.isEditable()) {
                    destination.acl(S3AccessControlListFeature.toObjectCannedAcl(list));
                }
                session.getClient().copyObject(S3RequestMapper.toCopy(destination.build(), MetadataDirective.COPY)
                        .sourceBucket(S3CopyFeature.toSourceBucketName(session.getHost(), bucket))
                        .sourceKey(containerService.getKey(file))
                        .sourceVersionId(file.attributes().getVersionId()).build());
                if(list.isEditable() && null == S3AccessControlListFeature.toObjectCannedAcl(list)) {
                    // Apply non-standard ACL
                    acl.putObjectAcl(bucket, containerService.getKey(file), list);
                }
                if(file.getParent().attributes().isTrashed()) {
                    // revert placeholder
                    session.getClient().deleteObject(DeleteObjectRequest.builder()
                            .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                            .key(containerService.getKey(file.getParent()))
                            .versionId(file.getParent().attributes().getVersionId()).build());
                }
            }
            catch(SdkException e) {
                throw new S3ExceptionMappingService().map("Cannot revert file", e, file);
            }
        }
    }

    /**
     * Prompt for MFA credentials
     *
     * @param callback Prompt controller
     * @return MFA one time authentication password.
     * @throws ch.cyberduck.core.exception.ConnectionCanceledException Prompt dismissed
     */
    protected Credentials getToken(final PasswordCallback callback) throws ConnectionCanceledException {
        // Prompt for multifactor authentication credentials
        final LoginOptions options = new LoginOptions().icon(session.getHost().getProtocol().disk())
                .password(true)
                .user(false)
                .keychain(false);
        final String serialNumber = callback.prompt(
                session.getHost(), LocaleFactory.localizedString("Provide additional login credentials", "Credentials"),
                LocaleFactory.localizedString("Multi-Factor Authentication", "S3"),
                options.passwordPlaceholder(LocaleFactory.localizedString("MFA Serial Number", "S3"))
        ).getPassword();
        final String code = callback.prompt(
                session.getHost(), LocaleFactory.localizedString("Provide additional login credentials", "Credentials"),
                LocaleFactory.localizedString("Multi-Factor Authentication", "S3"),
                options.passwordPlaceholder(LocaleFactory.localizedString("MFA Authentication Code", "S3"))
        ).getPassword();
        return new Credentials(serialNumber, code);
    }

    @Override
    public AttributedList<Path> list(final Path file, final ListProgressListener listener) throws BackgroundException {
        if(file.isDirectory()) {
            return AttributedList.emptyList();
        }
        return new S3VersionedObjectListService(session, acl).list(file, new ProxyListProgressListener(new IndexedListProgressListener() {
            @Override
            public void message(final String message) {
                listener.message(message);
            }

            @Override
            public void visit(final AttributedList<Path> list, final int index, final Path f) {
                if(!StringUtils.equals(f.getName(), file.getName())) {
                    log.debug("Skip file {}", f);
                    // List with prefix will also return other keys
                    list.remove(index);
                }
            }
        }, listener)).filter(new NullFilter<Path>() {
            @Override
            public boolean accept(final Path f) {
                return f.attributes().isDuplicate();
            }
        });
    }

    @Override
    public EnumSet<Flags> features(final Path file) {
        return EnumSet.of(Flags.configuration, Flags.list, Flags.revert);
    }
}
