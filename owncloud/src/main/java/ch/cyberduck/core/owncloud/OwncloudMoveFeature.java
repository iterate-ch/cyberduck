package ch.cyberduck.core.owncloud;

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
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.UnsupportedException;
import ch.cyberduck.core.nextcloud.NextcloudMoveFeature;
import ch.cyberduck.core.nextcloud.NextcloudPermissions;

import java.text.MessageFormat;
import java.util.Optional;

/**
 * Deny renaming virtual folders and root folder of spaces and shares. Server side move is not supported between spaces.
 */
public class OwncloudMoveFeature extends NextcloudMoveFeature {

    private final OwncloudSession session;
    private final OwncloudPathContainerService containerService;

    public OwncloudMoveFeature(final OwncloudSession session) {
        super(session);
        this.session = session;
        this.containerService = new OwncloudPathContainerService(session.ocs);
    }

    @Override
    public void preflight(final Path source, final Optional<Path> target) throws BackgroundException {
        if(containerService.isVirtual(source) || containerService.isContainer(source)) {
            throw new AccessDeniedException(MessageFormat.format(LocaleFactory.localizedString(
                    "Cannot rename {0}", "Error"), source.getName())).withFile(source);
        }
        if(target.isPresent()) {
            if(containerService.isVirtual(target.get().getParent())) {
                throw new AccessDeniedException(MessageFormat.format(LocaleFactory.localizedString(
                        "Cannot rename {0}", "Error"), source.getName())).withFile(source);
            }
            if(!new SimplePathPredicate(containerService.getContainer(source)).test(containerService.getContainer(target.get()))) {
                throw new UnsupportedException(MessageFormat.format(LocaleFactory.localizedString(
                        "Cannot rename {0}", "Error"), source.getName())).withFile(source);
            }
        }
        super.preflight(source, target);
    }

    /**
     * Infinite Scale and OpenCloud require the permission to move only. ownCloud 10 requires the source to be deletable.
     */
    @Override
    protected boolean isMovable(final Path source) {
        if(session.ocs.spaces) {
            return NextcloudPermissions.containsRole(source, NextcloudPermissions.MOVE);
        }
        return super.isMovable(source);
    }
}
