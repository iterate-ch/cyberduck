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
 * @see <a href="https://docs.pcloud.com/structures/metadata.html">Metadata</a>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PcloudMetadata {
    /**
     * Unique identifier prefixed with <code>f</code> for files and <code>d</code> for folders
     */
    public String id;
    public String name;
    public boolean isfolder;
    public Long folderid;
    public Long fileid;
    public Long parentfolderid;
    /**
     * Modification time in seconds with global parameter <code>timeformat=timestamp</code>
     */
    public Long modified;
    /**
     * Creation time in seconds with global parameter <code>timeformat=timestamp</code>
     */
    public Long created;
    public Long size;
    public String contenttype;
    /**
     * 64 bit integer changing with file contents
     */
    public String hash;
    /**
     * Thumbnail can be generated for file
     */
    public boolean thumb;
    public boolean isshared;
    public boolean ismine;
    public boolean isdeleted;
    /**
     * Folder listing
     */
    public List<PcloudMetadata> contents;
}
