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
 * Deny renaming without permission to rename and moving without permission to move or to create in target folder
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
                if(!NextcloudPermissions.containsRole(source, NextcloudPermissions.MOVE)) {
                    throw new AccessDeniedException(MessageFormat.format(LocaleFactory.localizedString(
                            "Cannot rename {0}", "Error"), source.getName())).withFile(source);
                }
                if(!NextcloudPermissions.containsRole(target.get().getParent(), source.isDirectory()
                        ? NextcloudPermissions.CREATE_FOLDER : NextcloudPermissions.CREATE_FILE)) {
                    throw new AccessDeniedException(MessageFormat.format(LocaleFactory.localizedString(
                            "Cannot rename {0}", "Error"), source.getName())).withFile(source);
                }
            }
        }
        else {
            if(!NextcloudPermissions.containsRole(source, NextcloudPermissions.RENAME)
                    && !NextcloudPermissions.containsRole(source, NextcloudPermissions.MOVE)) {
                throw new AccessDeniedException(MessageFormat.format(LocaleFactory.localizedString(
                        "Cannot rename {0}", "Error"), source.getName())).withFile(source);
            }
        }
        super.preflight(source, target);
    }
}
