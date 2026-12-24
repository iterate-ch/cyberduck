package ch.cyberduck.core.pcloud.model;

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

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * @see <a href="https://docs.pcloud.com/methods/general/userinfo.html">userinfo</a>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PcloudUserInfoResponse extends PcloudResponse {
    public Long userid;
    public String email;
    /**
     * Quota in bytes
     */
    public Long quota;
    /**
     * Used quota in bytes
     */
    public Long usedquota;
}
