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
import ch.cyberduck.core.dav.DAVCopyFeature;
import ch.cyberduck.core.dav.DAVSession;
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;

import java.text.MessageFormat;
import java.util.Optional;

/**
 * Deny copying to folders without permission to create files or folders and overwriting files without write permission
 */
public class NextcloudCopyFeature extends DAVCopyFeature {

    public NextcloudCopyFeature(final DAVSession session) {
        super(session);
    }

    @Override
    public void preflight(final Path source, final Optional<Path> target) throws BackgroundException {
        if(target.isPresent()) {
            if(!NextcloudPermissions.containsRole(target.get().getParent(), source.isDirectory()
                    ? NextcloudPermissions.CREATE_FOLDER : NextcloudPermissions.CREATE_FILE)) {
                throw new AccessDeniedException(MessageFormat.format(LocaleFactory.localizedString(
                        "Cannot copy {0}", "Error"), source.getName())).withFile(source);
            }
            if(!NextcloudPermissions.isOverwritable(source, target.get())) {
                throw new AccessDeniedException(MessageFormat.format(LocaleFactory.localizedString(
                        "Cannot copy {0}", "Error"), source.getName())).withFile(target.get());
            }
        }
        super.preflight(source, target);
    }
}
