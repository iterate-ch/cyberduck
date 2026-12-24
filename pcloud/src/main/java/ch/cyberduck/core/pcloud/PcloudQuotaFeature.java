package ch.cyberduck.core.pcloud;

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

import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Quota;
import ch.cyberduck.core.pcloud.model.PcloudUserInfoResponse;

import java.io.IOException;
import java.util.EnumSet;

/**
 * @see <a href="https://docs.pcloud.com/methods/general/userinfo.html">userinfo</a>
 */
public class PcloudQuotaFeature implements Quota {

    private final PcloudSession session;

    public PcloudQuotaFeature(final PcloudSession session) {
        this.session = session;
    }

    @Override
    public Space get() throws BackgroundException {
        try {
            final PcloudUserInfoResponse response = new PcloudApiClient(session).get("userinfo", PcloudUserInfoResponse.class);
            if(null == response.quota || null == response.usedquota) {
                return unknown;
            }
            return new Space(response.usedquota, response.quota - response.usedquota);
        }
        catch(IOException e) {
            throw new PcloudExceptionMappingService(null).map("Failure to read attributes of {0}", e,
                    new Path(String.valueOf(Path.DELIMITER), EnumSet.of(Path.Type.volume, Path.Type.directory)));
        }
    }
}
