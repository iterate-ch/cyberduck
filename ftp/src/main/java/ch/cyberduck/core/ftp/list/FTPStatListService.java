package ch.cyberduck.core.ftp.list;

/*
 * Copyright (c) 2002-2017 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.ListService;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.ftp.FTPException;
import ch.cyberduck.core.ftp.FTPExceptionMappingService;
import ch.cyberduck.core.ftp.FTPSession;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.net.ftp.FTPFileEntryParser;
import org.apache.commons.net.ftp.FTPReply;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class FTPStatListService implements ListService {

    private final FTPSession session;
    private final FTPDataResponseReader reader;

    public FTPStatListService(final FTPSession session, final FTPFileEntryParser parser) {
        this.session = session;
        this.reader = new FTPListResponseReader(parser, true);
    }

    @Override
    public AttributedList<Path> list(final Path directory, final ListProgressListener listener) throws BackgroundException {
        try {
            final int response = session.getClient().stat(directory.getAbsolute());
            if(FTPReply.isPositiveCompletion(response)) {
                return reader.read(directory, this.parse(response, session.getClient().getReplyStrings()));
            }
            else {
                throw new FTPException(session.getClient().getReplyCode(), session.getClient().getReplyString());
            }
        }
        catch(IOException e) {
            throw new FTPExceptionMappingService().map("Listing directory {0} failed", e, directory);
        }
    }

    protected List<String> parse(final int response, final String[] reply) {
        final List<String> result = new ArrayList<String>(reply.length);
        for(final String line : reply) {
            String stripped = line;
            // Some servers include the status code for every line.
            if(StringUtils.startsWith(stripped, String.format("%d-", response))) {
                stripped = StringUtils.removeStart(stripped, String.format("%d-", response));
            }
            else if(StringUtils.startsWith(stripped, String.valueOf(response))) {
                stripped = StringUtils.removeStart(stripped, String.valueOf(response));
            }
            // Only remove leading padding as trailing whitespace is significant in filenames
            stripped = StringUtils.stripStart(stripped, null);
            // Some servers terminate lines with CR CR LF leaving a carriage return not part of the filename
            result.add(StringUtils.stripEnd(stripped, "\r"));
        }
        return result;
    }
}
