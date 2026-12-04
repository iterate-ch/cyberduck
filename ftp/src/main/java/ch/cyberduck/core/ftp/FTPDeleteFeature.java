package ch.cyberduck.core.ftp;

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

import ch.cyberduck.core.PasswordCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.net.ftp.FTPCmd;

import java.io.IOException;
import java.util.EnumSet;
import java.util.Map;

public class FTPDeleteFeature implements Delete {

    private final FTPSession session;

    public FTPDeleteFeature(final FTPSession session) {
        this.session = session;
    }

    @Override
    public void delete(final Map<Path, TransferStatus> files, final PasswordCallback prompt, final Callback callback) throws BackgroundException {
        for(Path file : files.keySet()) {
            callback.delete(file);
            try {
                if(file.isFile() || file.isSymbolicLink()) {
                    if(!session.getClient().deleteFile(file.getAbsolute())) {
                        throw new FTPException(session.getClient().getReplyCode(), session.getClient().getReplyString());
                    }
                }
                else if(file.isDirectory()) {
                    // Change working directory to parent to not remain within the deleted directory tree
                    if(!session.getClient().changeWorkingDirectory(file.getParent().getAbsolute())) {
                        throw new FTPException(session.getClient().getReplyCode(), session.getClient().getReplyString());
                    }
                    if(this.isRecursive(file)) {
                        // Remove directory including its contents with SITE RMDIR from ProFTPD mod_site_misc
                        if(!session.getClient().sendSiteCommand(String.format("RMDIR %s", file.getAbsolute()))) {
                            throw new FTPException(session.getClient().getReplyCode(), session.getClient().getReplyString());
                        }
                    }
                    else {
                        if(!session.getClient().removeDirectory(file.getAbsolute())) {
                            throw new FTPException(session.getClient().getReplyCode(), session.getClient().getReplyString());
                        }
                    }
                }
            }
            catch(IOException e) {
                throw new FTPExceptionMappingService().map("Cannot delete {0}", e, file);

            }
        }
    }

    @Override
    public EnumSet<Flags> features(final Path file) {
        if(this.isRecursive(file)) {
            return EnumSet.of(Flags.recursive);
        }
        return EnumSet.noneOf(Flags.class);
    }

    /**
     * @return True if server advertises SITE RMDIR to remove directories recursively and the path is passed verbatim
     */
    private boolean isRecursive(final Path file) {
        if(!session.getClient().hasFeature(FTPCmd.SITE.getCommand(), "RMDIR")) {
            return false;
        }
        // ProFTPD splits SITE arguments into words, handling quotes and joining them with a single space. Fall back to
        // RMD for paths that would not survive this tokenization to not delete a different directory recursively
        return !StringUtils.containsAny(file.getAbsolute(), '"', ' ', '\t', '\n', '\r');
    }

    @Override
    public void preflight(final Path file) {
        // Skip checking permission mask
    }
}
