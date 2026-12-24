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

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Download link on storage server
 *
 * @see <a href="https://docs.pcloud.com/methods/streaming/getfilelink.html">getfilelink</a>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PcloudLinkResponse extends PcloudResponse {
    /**
     * Path on storage server
     */
    public String path;
    /**
     * Storage server hostnames with the best one first
     */
    public List<String> hosts;
    public String expires;
}
