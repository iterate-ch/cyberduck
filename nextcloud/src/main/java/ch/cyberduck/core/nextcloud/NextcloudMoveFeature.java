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

import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.SimplePathPredicate;
import ch.cyberduck.core.dav.DAVMoveFeature;
import ch.cyberduck.core.dav.DAVSession;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;

import java.text.MessageFormat;
import java.util.Optional;

/**
 * Deny renaming without permission to rename and moving without permission to delete source or to create in target folder.
 * Deny overwriting files without write permission.
 */
public class NextcloudMoveFeature extends DAVMoveFeature {

    public NextcloudMoveFeature(final DAVSession session) {
        super(session);
    }

    @Override
    public void preflight(final Path source, final Optional<Path> target) throws BackgroundException {
        if(target.isPresent()) {
            if(new SimplePathPredicate(source.getParent()).test(target.get().getParent())) {
                if(!NextcloudPermissions.containsRole(source, NextcloudPermissions.RENAME)) {
                    throw new AccessDeniedException(MessageFormat.format(LocaleFactory.localizedString(
                            "Cannot rename {0}", "Error"), source.getName())).withFile(source);
                }
            }
            else {
                if(!this.isMovable(source)) {
                    throw new AccessDeniedException(MessageFormat.format(LocaleFactory.localizedString(
                            "Cannot rename {0}", "Error"), source.getName())).withFile(source);
                }
                if(!NextcloudPermissions.containsRole(target.get().getParent(), source.isDirectory()
                        ? NextcloudPermissions.CREATE_FOLDER : NextcloudPermissions.CREATE_FILE)) {
                    throw new AccessDeniedException(MessageFormat.format(LocaleFactory.localizedString(
                            "Cannot rename {0}", "Error"), source.getName())).withFile(source);
                }
            }
            if(!NextcloudPermissions.isOverwritable(source, target.get())) {
                throw new AccessDeniedException(MessageFormat.format(LocaleFactory.localizedString(
                        "Cannot rename {0}", "Error"), source.getName())).withFile(target.get());
            }
        }
        else {
            if(!NextcloudPermissions.containsRole(source, NextcloudPermissions.RENAME)
                    && !this.isMovable(source)) {
                throw new AccessDeniedException(MessageFormat.format(LocaleFactory.localizedString(
                        "Cannot rename {0}", "Error"), source.getName())).withFile(source);
            }
        }
        super.preflight(source, target);
    }

    /**
     * The server requires the source to be deletable when moving to a different folder regardless of the permission to
     * update denoted by {@link NextcloudPermissions#MOVE}
     *
     * @param source File or folder
     * @return False if moving to a different folder is not permitted
     */
    protected boolean isMovable(final Path source) {
        return NextcloudPermissions.containsRole(source, NextcloudPermissions.DELETE);
    }
}
