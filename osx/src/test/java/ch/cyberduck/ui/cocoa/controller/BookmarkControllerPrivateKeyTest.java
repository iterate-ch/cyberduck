package ch.cyberduck.ui.cocoa.controller;

/*
 * Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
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
 */

import ch.cyberduck.core.Local;
import ch.cyberduck.core.LocalFactory;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class BookmarkControllerPrivateKeyTest {

    @Test
    public void testRoundTripWithBookmark() {
        final String bookmark = "Ym9va2+/AAAAAAEQMAAAAA==";
        final Local key = LocalFactory.get("/Users/u/keys/id_rsa").setBookmark(bookmark);
        final String represented = BookmarkController.toRepresentedObject(key);
        assertEquals("/Users/u/keys/id_rsa#" + bookmark, represented);
        final Local decoded = BookmarkController.toPrivateKey(represented);
        assertEquals(key.getAbsolute(), decoded.getAbsolute());
        assertEquals(bookmark, decoded.getBookmark());
    }

    @Test
    public void testRoundTripWithoutBookmark() {
        final Local key = LocalFactory.get("/Users/u/.ssh/id_ed25519");
        final String represented = BookmarkController.toRepresentedObject(key);
        assertEquals("/Users/u/.ssh/id_ed25519#", represented);
        final Local decoded = BookmarkController.toPrivateKey(represented);
        assertEquals(key.getAbsolute(), decoded.getAbsolute());
        assertNull(decoded.getBookmark());
    }

    @Test
    public void testPathContainingSeparator() {
        final String bookmark = "Ym9va2+/AAAAAAEQMAAAAA==";
        final Local key = LocalFactory.get("/Users/u/My #1 Keys/id#rsa").setBookmark(bookmark);
        final Local decoded = BookmarkController.toPrivateKey(BookmarkController.toRepresentedObject(key));
        assertEquals(key.getAbsolute(), decoded.getAbsolute());
        assertEquals(bookmark, decoded.getBookmark());
        final Local plain = BookmarkController.toPrivateKey(BookmarkController.toRepresentedObject(LocalFactory.get("/Users/u/My #1 Keys/id#rsa")));
        assertEquals(key.getAbsolute(), plain.getAbsolute());
        assertNull(plain.getBookmark());
    }

    @Test
    public void testWithoutSeparator() {
        final Local decoded = BookmarkController.toPrivateKey("/Users/u/.ssh/id_rsa");
        assertEquals(LocalFactory.get("/Users/u/.ssh/id_rsa").getAbsolute(), decoded.getAbsolute());
        assertNull(decoded.getBookmark());
    }
}
