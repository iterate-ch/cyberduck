package ch.cyberduck.core.s3;

/*
 * Copyright (c) 2002-2014 David Kocher. All rights reserved.
 * http://cyberduck.io/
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
 * feedback@cyberduck.io
 */

import ch.cyberduck.core.Acl;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathContainerService;
import ch.cyberduck.core.cache.LRUCache;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.InteroperabilityException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.AclPermission;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.AccessControlPolicy;
import software.amazon.awssdk.services.s3.model.GetBucketAclRequest;
import software.amazon.awssdk.services.s3.model.GetBucketAclResponse;
import software.amazon.awssdk.services.s3.model.GetBucketOwnershipControlsRequest;
import software.amazon.awssdk.services.s3.model.GetObjectAclRequest;
import software.amazon.awssdk.services.s3.model.GetObjectAclResponse;
import software.amazon.awssdk.services.s3.model.Grant;
import software.amazon.awssdk.services.s3.model.Grantee;
import software.amazon.awssdk.services.s3.model.ObjectOwnership;
import software.amazon.awssdk.services.s3.model.Owner;
import software.amazon.awssdk.services.s3.model.OwnershipControls;
import software.amazon.awssdk.services.s3.model.OwnershipControlsRule;
import software.amazon.awssdk.services.s3.model.Permission;
import software.amazon.awssdk.services.s3.model.PutBucketAclRequest;
import software.amazon.awssdk.services.s3.model.PutObjectAclRequest;
import software.amazon.awssdk.services.s3.model.Type;

public class S3AccessControlListFeature implements AclPermission {
    private static final Logger log = LogManager.getLogger(S3AccessControlListFeature.class);

    public static final Set<? extends Acl> CANNED_LIST = new LinkedHashSet<>(Arrays.asList(
            Acl.CANNED_PRIVATE,
            Acl.CANNED_PUBLIC_READ,
            Acl.CANNED_PUBLIC_READ_WRITE,
            Acl.CANNED_BUCKET_OWNER_READ,
            Acl.CANNED_BUCKET_OWNER_FULLCONTROL,
            Acl.CANNED_AUTHENTICATED_READ)
    );

    private static final String GROUP_ALL_USERS = "http://acs.amazonaws.com/groups/global/AllUsers";
    private static final String GROUP_AUTHENTICATED_USERS = "http://acs.amazonaws.com/groups/global/AuthenticatedUsers";

    private final S3Session session;
    private final PathContainerService containerService;

    /**
     * Cache for buckets with object ownership enforced
     */
    private final LRUCache<Path, Boolean> cache
            = LRUCache.build(10);

    public S3AccessControlListFeature(final S3Session session) {
        this.session = session;
        this.containerService = new S3PathContainerService(session.getHost());
    }

    private boolean isBucketOwnerEnforced(final Path bucket) throws BackgroundException {
        if(!cache.contains(bucket)) {
            cache.put(bucket, this.readBucketOwnerEnforced(bucket));
        }
        return cache.get(bucket);
    }

    private boolean readBucketOwnerEnforced(final Path bucket) throws BackgroundException {
        try {
            final OwnershipControls controls = session.getClient().getBucketOwnershipControls(GetBucketOwnershipControlsRequest.builder()
                    .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket)).build()).ownershipControls();
            if(null == controls) {
                return false;
            }
            for(OwnershipControlsRule rule : controls.rules()) {
                if(rule.objectOwnership() == ObjectOwnership.BUCKET_OWNER_ENFORCED) {
                    log.debug("Bucket owner enforced policy set with disabled ACLs for bucket {}", bucket);
                    return true;
                }
            }
            return false;
        }
        catch(SdkException e) {
            try {
                throw new S3ExceptionMappingService().map("Failure to read attributes of {0}", e, bucket);
            }
            catch(NotfoundException n) {
                // Ignore or buckets with no x-amz-object-ownership set
                return false;
            }
            catch(AccessDeniedException | InteroperabilityException l) {
                log.warn("Missing permission to read bucket ownership configuration for {} {}", bucket.getName(), e.getMessage());
                return false;
            }
        }
    }

    @Override
    public Acl getDefault(final Path file) throws BackgroundException {
        final Acl preference = Acl.toAcl(HostPreferencesFactory.get(session.getHost()).getProperty("s3.acl.default"));
        if(containerService.isContainer(file)) {
            return preference;
        }
        if(Acl.EMPTY.equals(preference)) {
            // Selected "None" in preferences. No need to check if ACLs are disabled for the bucket
            return Acl.EMPTY;
        }
        final Path bucket = containerService.getContainer(file);
        if(this.isBucketOwnerEnforced(bucket)) {
            return Acl.EMPTY;
        }
        return preference;
    }

    @Override
    public Acl getPermission(final Path file) throws BackgroundException {
        try {
            if(file.getType().contains(Path.Type.upload)) {
                // Incomplete multipart upload has no ACL set
                return Acl.EMPTY;
            }
            final Path bucket = containerService.getContainer(file);
            final Acl acl;
            if(containerService.isContainer(file)) {
                // This method can be performed by anonymous services, but can only succeed if the
                // bucket's existing ACL already allows write access by the anonymous user.
                // In general, you can only access the ACL of a bucket if the ACL already in place
                // for that bucket (in S3) allows you to do so.
                final GetBucketAclResponse response = session.getClient().getBucketAcl(GetBucketAclRequest.builder()
                        .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket)).build());
                acl = S3AccessControlListFeature.toAcl(response.owner(), response.grants());
                if(this.isBucketOwnerEnforced(bucket)) {
                    acl.setEditable(false);
                }
            }
            else {
                if(this.isBucketOwnerEnforced(bucket)) {
                    // ACLs are disabled and cannot be set on objects
                    return Acl.EMPTY;
                }
                final GetObjectAclResponse response = session.getClient().getObjectAcl(GetObjectAclRequest.builder()
                        .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket))
                        .key(containerService.getKey(file))
                        .versionId(file.attributes().getVersionId()).build());
                acl = S3AccessControlListFeature.toAcl(response.owner(), response.grants());
            }
            return acl;
        }
        catch(SdkException e) {
            final BackgroundException failure = new S3ExceptionMappingService().map("Failure to read attributes of {0}", e, file);
            if(file.isDirectory()) {
                if(failure instanceof NotfoundException) {
                    // No placeholder file may exist, but we just have a common prefix
                    return Acl.EMPTY;
                }
            }
            if(failure instanceof InteroperabilityException) {
                // The specified method is not allowed against this resource. The case for delete markers in versioned buckets.
                return Acl.EMPTY;
            }
            if(failure instanceof AccessDeniedException) {
                // Missing s3:GetObjectAcl permission
                return Acl.EMPTY;
            }
            throw failure;
        }
    }

    @Override
    public void setPermission(final Path file, final TransferStatus status) throws BackgroundException {
        try {
            final Path bucket = containerService.getContainer(file);
            if(containerService.isContainer(file)) {
                this.putBucketAcl(bucket, status.getAcl());
            }
            else {
                // Read owner from bucket
                this.putObjectAcl(bucket, containerService.getKey(file), status.getAcl());
            }
        }
        catch(SdkException e) {
            final BackgroundException failure = new S3ExceptionMappingService().map("Cannot change permissions of {0}", e, file);
            if(file.isDirectory()) {
                if(failure instanceof NotfoundException) {
                    // No placeholder file may exist but we just have a common prefix
                    return;
                }
            }
            throw failure;
        }
    }

    /**
     * @param bucket Bucket
     * @param acl    Canned or custom ACL
     */
    protected void putBucketAcl(final Path bucket, final Acl acl) {
        final PutBucketAclRequest.Builder request = PutBucketAclRequest.builder()
                .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket));
        final String canned = toBucketCannedAcl(acl);
        if(null != canned) {
            // Canned ACL is sent as header with empty body as the XML representation requires an owner
            session.getClient().putBucketAcl(request.acl(canned).build());
            return;
        }
        final AccessControlPolicy policy = toAccessControlPolicy(acl);
        if(null == policy) {
            log.warn("Skip writing ACL {} for {}", acl, bucket);
            return;
        }
        session.getClient().putBucketAcl(request.accessControlPolicy(policy).build());
    }

    /**
     * @param bucket Bucket
     * @param key    Object key
     * @param acl    Canned or custom ACL
     */
    protected void putObjectAcl(final Path bucket, final String key, final Acl acl) {
        final PutObjectAclRequest.Builder request = PutObjectAclRequest.builder()
                .bucket(S3EndpointResolver.toBucketName(session.getHost(), bucket)).key(key);
        final String canned = toObjectCannedAcl(acl);
        if(null != canned) {
            // Canned ACL is sent as header with empty body as the XML representation requires an owner
            session.getClient().putObjectAcl(request.acl(canned).build());
            return;
        }
        final AccessControlPolicy policy = toAccessControlPolicy(acl);
        if(null == policy) {
            log.warn("Skip writing ACL {} for {}", acl, key);
            return;
        }
        session.getClient().putObjectAcl(request.accessControlPolicy(policy).build());
    }

    /**
     * @return Value for header <code>x-amz-acl</code> or null if not a canned ACL
     */
    protected static String toBucketCannedAcl(final Acl acl) {
        if(Acl.CANNED_BUCKET_OWNER_FULLCONTROL.equals(acl) || Acl.CANNED_BUCKET_OWNER_READ.equals(acl)) {
            // Only applicable to objects
            return Acl.CANNED_PRIVATE.getCannedString();
        }
        return toObjectCannedAcl(acl);
    }

    /**
     * @return Value for header <code>x-amz-acl</code> or null if not a canned ACL
     */
    protected static String toObjectCannedAcl(final Acl acl) {
        if(acl.isCanned()) {
            return acl.getCannedString();
        }
        final List<Acl.UserAndRole> grants = acl.asList();
        if(!grants.isEmpty()) {
            final String owner = grants.stream().map(Acl.UserAndRole::getUser).filter(user -> user instanceof Acl.Owner)
                    .map(Acl.User::getIdentifier).filter(StringUtils::isNotBlank).findFirst().orElse(null);
            if(null != owner && grants.stream().allMatch(grant -> (grant.getUser() instanceof Acl.Owner || grant.getUser() instanceof Acl.CanonicalUser)
                    && StringUtils.equals(owner, grant.getUser().getIdentifier())
                    && StringUtils.equals(Acl.Role.FULL, grant.getRole().getName()))) {
                // Same as canned ACL. Writing XML representation is not supported by all providers
                return Acl.CANNED_PRIVATE.getCannedString();
            }
        }
        return null;
    }

    /**
     * Convert ACL for writing to service.
     *
     * @param acl Edited ACL
     * @return ACL to write to server or null if owner is missing
     */
    protected static AccessControlPolicy toAccessControlPolicy(final Acl acl) {
        if(Acl.EMPTY.equals(acl)) {
            // Selected "None" in preferences
            return null;
        }
        Owner owner = null;
        // Skip duplicates
        final Set<Grant> grants = new LinkedHashSet<>();
        for(Acl.UserAndRole userAndRole : acl.asList()) {
            if(!userAndRole.isValid()) {
                continue;
            }
            final Acl.User user = userAndRole.getUser();
            final String permission = userAndRole.getRole().getName();
            if(user instanceof Acl.Owner) {
                owner = Owner.builder().id(user.getIdentifier()).displayName(user.getDisplayName()).build();
            }
            else if(user instanceof Acl.EmailUser) {
                grants.add(toGrant(Grantee.builder().type(Type.AMAZON_CUSTOMER_BY_EMAIL).emailAddress(user.getIdentifier()), permission));
            }
            else if(user instanceof Acl.GroupUser) {
                // Handle special cases
                if(user.getIdentifier().equals(Acl.GroupUser.EVERYONE)) {
                    grants.add(toGrant(Grantee.builder().type(Type.GROUP).uri(GROUP_ALL_USERS), permission));
                }
                else if(user.getIdentifier().equals(Acl.GroupUser.AUTHENTICATED)) {
                    grants.add(toGrant(Grantee.builder().type(Type.GROUP).uri(GROUP_AUTHENTICATED_USERS), permission));
                }
                else {
                    // Generic mappings
                    grants.add(toGrant(Grantee.builder().type(Type.GROUP).uri(user.getIdentifier()), permission));
                }
            }
            else if(user instanceof Acl.CanonicalUser) {
                grants.add(toGrant(Grantee.builder().type(Type.CANONICAL_USER).id(user.getIdentifier()), permission));
            }
            else {
                log.warn("Unsupported user {}", user);
            }
        }
        if(null == owner) {
            log.warn("Missing owner in {}", acl);
            return null;
        }
        return AccessControlPolicy.builder().owner(owner).grants(grants).build();
    }

    private static Grant toGrant(final Grantee.Builder grantee, final String permission) {
        return Grant.builder().grantee(grantee.build()).permission(permission).build();
    }

    /**
     * @param owner  Owner from server
     * @param grants Grants from server
     * @return Editable ACL
     */
    protected static Acl toAcl(final Owner owner, final List<Grant> grants) {
        if(null == owner) {
            log.warn("Missing owner in ACL {}", grants);
            return Acl.EMPTY;
        }
        final Acl.Owner user = new Acl.Owner(owner.id(), owner.displayName());
        if(!user.isValid()) {
            log.warn("Invalid owner {} in ACL", owner);
            return Acl.EMPTY;
        }
        final Acl acl = new Acl(user, new Acl.Role(Permission.FULL_CONTROL.toString(), false));
        for(Grant grant : grants) {
            final Acl.Role role = new Acl.Role(grant.permissionAsString());
            final Grantee grantee = grant.grantee();
            if(null == grantee) {
                log.warn("Missing grantee in ACL {}", grant);
                continue;
            }
            if(StringUtils.isNotBlank(grantee.uri())) {
                // Handle special cases
                if(grantee.uri().equals(GROUP_ALL_USERS)) {
                    acl.addAll(new Acl.GroupUser(Acl.GroupUser.EVERYONE), role);
                }
                else if(grantee.uri().equals(GROUP_AUTHENTICATED_USERS)) {
                    acl.addAll(new Acl.GroupUser(Acl.GroupUser.AUTHENTICATED), role);
                }
                else {
                    // Generic mappings
                    acl.addAll(new Acl.GroupUser(grantee.uri()), role);
                }
            }
            else if(StringUtils.isNotBlank(grantee.emailAddress())) {
                acl.addAll(new Acl.EmailUser(grantee.emailAddress()), role);
            }
            else {
                acl.addAll(new Acl.CanonicalUser(grantee.id(), grantee.displayName(), false), role);
            }
        }
        return acl;
    }

    @Override
    public List<Acl.Role> getAvailableAclRoles(final List<Path> files) {
        return Arrays.asList(
                new Acl.Role(Permission.FULL_CONTROL.toString()),
                new Acl.Role(Permission.READ.toString()),
                new Acl.Role(Permission.WRITE.toString()),
                new Acl.Role(Permission.READ_ACP.toString()),
                new Acl.Role(Permission.WRITE_ACP.toString())
        );
    }

    @Override
    public List<Acl.User> getAvailableAclUsers(final List<Path> files) {
        return new ArrayList<>(Arrays.asList(
                new Acl.CanonicalUser(),
                new Acl.GroupUser(Acl.GroupUser.AUTHENTICATED, false) {
                    @Override
                    public String getPlaceholder() {
                        return LocaleFactory.localizedString("http://acs.amazonaws.com/groups/global/AuthenticatedUsers", "S3");
                    }
                },
                new Acl.GroupUser(Acl.GroupUser.EVERYONE, false),
                new Acl.EmailUser() {
                    @Override
                    public String getPlaceholder() {
                        return LocaleFactory.localizedString("Amazon Customer Email Address", "S3");
                    }
                })
        );
    }
}
