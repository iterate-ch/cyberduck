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

import ch.cyberduck.core.AbstractProtocol;
import ch.cyberduck.core.Protocol;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.synchronization.ComparisonService;
import ch.cyberduck.core.synchronization.DefaultComparisonService;
import ch.cyberduck.core.synchronization.TimestampComparisonService;

import com.google.auto.service.AutoService;

/**
 * @see <a href="https://docs.pcloud.com/">pCloud API</a>
 */
@AutoService(Protocol.class)
public class PcloudProtocol extends AbstractProtocol {

    @Override
    public String getIdentifier() {
        return "pcloud";
    }

    @Override
    public String getName() {
        return "pCloud";
    }

    @Override
    public String getDescription() {
        return "pCloud";
    }

    @Override
    public Type getType() {
        return Type.pcloud;
    }

    @Override
    public Scheme getScheme() {
        return Scheme.https;
    }

    @Override
    public String disk() {
        return String.format("%s.tiff", "ftp");
    }

    @Override
    public DirectoryTimestamp getDirectoryTimestamp() {
        return DirectoryTimestamp.implicit;
    }

    /**
     * PKCE is not documented and the code verifier is not sent with the token request
     */
    @Override
    public boolean isOAuthPKCE() {
        return false;
    }

    @Override
    public Case getCaseSensitivity() {
        return Case.sensitive;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getFeature(final Class<T> type) {
        if(type == ComparisonService.class) {
            return (T) new DefaultComparisonService(new TimestampComparisonService(), ComparisonService.disabled);
        }
        return super.getFeature(type);
    }
}
