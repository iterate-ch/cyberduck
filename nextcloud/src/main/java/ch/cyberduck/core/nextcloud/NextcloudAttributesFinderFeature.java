package ch.cyberduck.core.nextcloud;

/*
 * Copyright (c) 2002-2018 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathAttributes;
import ch.cyberduck.core.URIEncoder;
import ch.cyberduck.core.dav.DAVAttributesFinderFeature;
import ch.cyberduck.core.dav.DAVPathEncoder;
import ch.cyberduck.core.dav.DAVMetadataFeature;
import ch.cyberduck.core.dav.DAVSession;
import ch.cyberduck.core.dav.DAVTimestampFeature;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.io.Checksum;
import ch.cyberduck.core.io.HashAlgorithm;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.xml.namespace.QName;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.github.sardine.DavResource;

public class NextcloudAttributesFinderFeature extends DAVAttributesFinderFeature {
    private static final Logger log = LogManager.getLogger(NextcloudAttributesFinderFeature.class);

    public static final String CUSTOM_NAMESPACE_PREFIX = "oc";
    public static final String CUSTOM_NAMESPACE_URI = "http://owncloud.org/ns";

    public static final QName OC_FILEID_CUSTOM_NAMESPACE = new QName(CUSTOM_NAMESPACE_URI, "fileid", CUSTOM_NAMESPACE_PREFIX);
    /**
     * The value is a string containing letters for all available permissions of the current user. Empty for read-only access.
     * S: Shared
     * M: Mounted
     * D: Deletable
     * N: Renameable
     * V: Moveable
     * W: Updateable (file)
     * C: Create file (folders only)
     * K: Create folder (folders only)
     * Z: Deniable
     * P: Trashbin Purgable
     */
    public static final QName OC_PERMISSIONS_CUSTOM_NAMESPACE = new QName(CUSTOM_NAMESPACE_URI, "permissions", CUSTOM_NAMESPACE_PREFIX);
    /**
     * Similar to getcontentlength but it also works for folders.
     */
    public static final QName OC_SIZE_CUSTOM_NAMESPACE = new QName(CUSTOM_NAMESPACE_URI, "size", CUSTOM_NAMESPACE_PREFIX);
    /**
     * <oc:checksum>
     * SHA1:1c68ea370b40c06fcaf7f26c8b1dba9d9caf5dea MD5:2205e48de5f93c784733ffcca841d2b5 ADLER32:058801ab
     * </oc:checksum>
     * Due to a bug in the very early development of ownCloud, this value is not an array, but a string separated by whitespaces.
     */
    public static final QName OC_CHECKSUMS_CUSTOM_NAMESPACE = new QName(CUSTOM_NAMESPACE_URI, "checksums", CUSTOM_NAMESPACE_PREFIX);

    private final DAVSession session;

    public NextcloudAttributesFinderFeature(DAVSession session) {
        super(session);
        this.session = session;
    }

    @Override
    public PathAttributes find(final Path file, final ListProgressListener listener) throws BackgroundException {
        final PathAttributes attr = super.find(file, listener);
        if(StringUtils.isNotBlank(file.attributes().getVersionId())) {
            return attr.setVersionId(file.attributes().getVersionId()).setFileId(file.attributes().getFileId());
        }
        return attr;
    }

    @Override
    protected PathAttributes head(final Path file) {
        return PathAttributes.EMPTY;
    }

    @Override
    protected List<DavResource> list(final Path file) throws IOException, BackgroundException {
        final String path;
        if(StringUtils.isNotBlank(file.attributes().getVersionId())) {
            path = URIEncoder.encode(String.format("%s/versions/%s/%s",
                    new NextcloudHomeFeature(session.getHost()).find(NextcloudHomeFeature.Context.versions).getAbsolute(),
                    file.attributes().getFileId(), file.attributes().getVersionId()));
        }
        else {
            path = new DAVPathEncoder(session).encode(file);
        }
        return session.getClient().list(path, 0,
                Stream.of(OC_FILEID_CUSTOM_NAMESPACE, OC_CHECKSUMS_CUSTOM_NAMESPACE, OC_SIZE_CUSTOM_NAMESPACE,
                        OC_PERMISSIONS_CUSTOM_NAMESPACE,
                        DAVTimestampFeature.LAST_MODIFIED_CUSTOM_NAMESPACE,
                        DAVTimestampFeature.LAST_MODIFIED_SERVER_CUSTOM_NAMESPACE,
                        DAVMetadataFeature.METADATA_CUSTOM_NAMESPACE).collect(Collectors.toSet()));
    }

    @Override
    public PathAttributes toAttributes(final DavResource resource) {
        final PathAttributes attributes = super.toAttributes(resource);
        final Map<QName, String> properties = resource.getCustomPropsNS();
        if(null != properties) {
            if(properties.containsKey(OC_FILEID_CUSTOM_NAMESPACE)) {
                final String value = properties.get(OC_FILEID_CUSTOM_NAMESPACE);
                attributes.setFileId(value);
            }
            if(properties.containsKey(OC_PERMISSIONS_CUSTOM_NAMESPACE)) {
                attributes.setAcl(NextcloudPermissions.toAcl(StringUtils.defaultString(properties.get(OC_PERMISSIONS_CUSTOM_NAMESPACE))));
            }
            if(resource.isDirectory()) {
                if(properties.containsKey(OC_SIZE_CUSTOM_NAMESPACE)) {
                    final String value = properties.get(OC_SIZE_CUSTOM_NAMESPACE);
                    attributes.setSize(Long.parseLong(value));
                }
            }
            if(properties.containsKey(OC_CHECKSUMS_CUSTOM_NAMESPACE)) {
                // Multiple checksums may be listed, e.g. SHA1:... MD5:... ADLER32:... Keep SHA-1 if listed
                Checksum checksum = Checksum.NONE;
                for(String v : StringUtils.split(properties.get(OC_CHECKSUMS_CUSTOM_NAMESPACE), StringUtils.SPACE)) {
                    try {
                        final Checksum parsed = new Checksum(HashAlgorithm.valueOf(StringUtils.lowerCase(StringUtils.split(v, ":")[0])),
                                StringUtils.lowerCase(StringUtils.split(v, ":")[1]));
                        if(HashAlgorithm.sha1 != checksum.algorithm) {
                            checksum = parsed;
                        }
                    }
                    catch(IllegalArgumentException e) {
                        log.warn("Unsupported checksum {}", v);
                    }
                }
                attributes.setChecksum(checksum);
            }
        }
        return attributes;
    }
}
