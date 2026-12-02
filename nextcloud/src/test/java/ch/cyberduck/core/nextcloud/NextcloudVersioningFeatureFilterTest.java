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

import ch.cyberduck.core.DefaultPathAttributes;
import ch.cyberduck.core.Path;

import org.apache.http.HttpStatus;
import org.junit.Test;

import java.net.URI;
import java.util.EnumSet;

import com.github.sardine.DavResource;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class NextcloudVersioningFeatureFilterTest {

    private static final String FILEID = "1234";
    private static final String COLLECTION = "/remote.php/dav/versions/u/versions/" + FILEID;

    private final NextcloudVersioningFeature feature = new NextcloudVersioningFeature(null);

    private static DavResource resource(final String href, final int status) {
        final DavResource resource = mock(DavResource.class);
        when(resource.getHref()).thenReturn(URI.create(href));
        when(resource.getStatusCode()).thenReturn(status);
        return resource;
    }

    private static final long MODIFIED = 1795468058000L;

    private static Path file() {
        return file(MODIFIED);
    }

    /**
     * @param modified Modification date in file attributes possibly from custom property
     */
    private static Path file(final long modified) {
        return new Path("/f.txt", EnumSet.of(Path.Type.file),
                new DefaultPathAttributes().setFileId(FILEID).setModificationDate(modified));
    }

    @Test
    public void testFilterNotFound() {
        assertFalse(feature.filter(file(), resource(COLLECTION + "/1795460000", HttpStatus.SC_NOT_FOUND), MODIFIED));
    }

    @Test
    public void testFilterCollection() {
        assertFalse(feature.filter(file(), resource(COLLECTION, HttpStatus.SC_OK), MODIFIED));
        assertFalse(feature.filter(file(), resource(COLLECTION + "/", HttpStatus.SC_OK), MODIFIED));
    }

    @Test
    public void testFilterCurrentVersion() {
        // Version ID matches server-side modification date of file in seconds
        assertFalse(feature.filter(file(), resource(COLLECTION + "/1795468058", HttpStatus.SC_OK), MODIFIED));
        // Milliseconds of modification date are truncated
        assertFalse(feature.filter(file(), resource(COLLECTION + "/1795468058", HttpStatus.SC_OK), 1795468058999L));
    }

    @Test
    public void testFilterCurrentVersionCustomTimestamp() {
        // Modification date in attributes from custom property set with timestamp feature differs from server-side modification date
        final Path file = file(1704067200000L);
        assertFalse(feature.filter(file, resource(COLLECTION + "/1795468058", HttpStatus.SC_OK), MODIFIED));
        assertTrue(feature.filter(file, resource(COLLECTION + "/1704067200", HttpStatus.SC_OK), MODIFIED));
    }

    @Test
    public void testFilterPreviousVersion() {
        assertTrue(feature.filter(file(), resource(COLLECTION + "/1795460000", HttpStatus.SC_OK), MODIFIED));
        assertTrue(feature.filter(file(), resource(COLLECTION + "/1795468057", HttpStatus.SC_OK), MODIFIED));
        // Not confused with milliseconds of modification date
        assertTrue(feature.filter(file(), resource(COLLECTION + "/1795468058000", HttpStatus.SC_OK), MODIFIED));
    }

    @Test
    public void testFilterUnknownModificationDate() {
        assertTrue(feature.filter(file(), resource(COLLECTION + "/1795468058", HttpStatus.SC_OK), -1L));
        assertTrue(feature.filter(file(), resource(COLLECTION + "/0", HttpStatus.SC_OK), 0L));
    }
}
