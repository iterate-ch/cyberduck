package ch.cyberduck.core;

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

import org.apache.commons.lang3.StringUtils;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BucketNameValidatorTest {

    @Test
    public void testValid() {
        assertTrue(BucketNameValidator.isValidDNSName("test-eu-central-1-cyberduck"));
        assertTrue(BucketNameValidator.isValidDNSName("a.b.c"));
        assertTrue(BucketNameValidator.isValidDNSName(StringUtils.repeat('a', 63)));
    }

    @Test
    public void testInvalid() {
        assertFalse(BucketNameValidator.isValidDNSName(null));
        assertFalse(BucketNameValidator.isValidDNSName("ab"));
        assertFalse(BucketNameValidator.isValidDNSName(StringUtils.repeat('a', 64)));
        assertFalse(BucketNameValidator.isValidDNSName("Uppercase"));
        assertFalse(BucketNameValidator.isValidDNSName("under_score"));
        assertFalse(BucketNameValidator.isValidDNSName("192.168.0.1"));
        assertFalse(BucketNameValidator.isValidDNSName("-leading"));
        assertFalse(BucketNameValidator.isValidDNSName("trailing-"));
        assertFalse(BucketNameValidator.isValidDNSName("empty..label"));
        assertFalse(BucketNameValidator.isValidDNSName("a.-b.c"));
    }
}
