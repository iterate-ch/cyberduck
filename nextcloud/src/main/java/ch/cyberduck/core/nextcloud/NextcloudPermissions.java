package ch.cyberduck.core.nextcloud;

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

import ch.cyberduck.core.Acl;
import ch.cyberduck.core.Path;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Set;

/**
 * Permissions of the current user from the <code>oc:permissions</code> property mapped to roles of the canonical user.
 * Each letter in the property value is a role.
 */
public final class NextcloudPermissions {
    private static final Logger log = LogManager.getLogger(NextcloudPermissions.class);

    /**
     * Deletable
     */
    public static final Acl.Role DELETE = new Acl.Role("D");
    /**
     * Renameable
     */
    public static final Acl.Role RENAME = new Acl.Role("N");
    /**
     * Moveable
     */
    public static final Acl.Role MOVE = new Acl.Role("V");
    /**
     * Updateable (files only)
     */
    public static final Acl.Role WRITE = new Acl.Role("W");
    /**
     * Create file in folder (folders only)
     */
    public static final Acl.Role CREATE_FILE = new Acl.Role("C");
    /**
     * Create folder in folder (folders only)
     */
    public static final Acl.Role CREATE_FOLDER = new Acl.Role("K");

    private NextcloudPermissions() {
    }

    /**
     * @param value Value of <code>oc:permissions</code> property. Empty for no permissions
     * @return Roles of canonical user. Acl.EMPTY if property is missing
     */
    public static Acl toAcl(final String value) {
        if(null == value) {
            return Acl.EMPTY;
        }
        final Acl acl = new Acl(new Acl.CanonicalUser());
        for(char c : StringUtils.trim(value).toCharArray()) {
            acl.addAll(new Acl.CanonicalUser(), new Acl.Role(String.valueOf(c)));
        }
        return acl;
    }

    /**
     * @param file File with ACL from <code>oc:permissions</code>
     * @param role Required role
     * @return False if permissions are known for file and do not include role
     */
    public static boolean containsRole(final Path file, final Acl.Role role) {
        final Acl acl = file.attributes().getAcl();
        if(Acl.EMPTY == acl) {
            log.debug("Unknown permissions for {}", file);
            return true;
        }
        final Set<Acl.Role> roles = acl.get(new Acl.CanonicalUser());
        if(null == roles) {
            log.warn("Missing roles in ACL {} for {}", acl, file);
            return false;
        }
        if(!roles.contains(role)) {
            log.warn("Missing role {} in ACL {} for {}", role, acl, file);
            return false;
        }
        return true;
    }

    /**
     * Overwriting an existing file requires write permission. The role is not defined for folders.
     *
     * @param source File to copy or move
     * @param target Target that possibly exists
     * @return False if permissions are known for existing target file and do not allow to update
     */
    public static boolean isOverwritable(final Path source, final Path target) {
        if(target.isDirectory()) {
            return true;
        }
        final String fileId = target.attributes().getFileId();
        if(null != fileId && fileId.equals(source.attributes().getFileId())) {
            // Attributes copied from source do not describe an existing target
            return true;
        }
        // Defaults to Acl.EMPTY with no role checking if target does not exist
        return containsRole(target, WRITE);
    }
}
