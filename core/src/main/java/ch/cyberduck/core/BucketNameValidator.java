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

import java.util.regex.Pattern;

public final class BucketNameValidator {

    private static final Pattern CHARACTERS = Pattern.compile("[a-z0-9][a-z0-9.-]+");
    private static final Pattern ADDRESS = Pattern.compile("([0-9]{1,3}\\.){3}[0-9]{1,3}");

    private BucketNameValidator() {
        //
    }

    /**
     * @param bucket Bucket name
     * @return True if the bucket name can be used as a label in a virtual hosted style hostname
     */
    public static boolean isValidDNSName(final String bucket) {
        if(StringUtils.length(bucket) < 3 || StringUtils.length(bucket) > 63) {
            return false;
        }
        // Only lower-case letters, numbers, '.' or '-' characters allowed
        if(!CHARACTERS.matcher(bucket).matches()) {
            return false;
        }
        // Cannot be an IP address
        if(ADDRESS.matcher(bucket).matches()) {
            return false;
        }
        // Labels cannot start or end with '-' and cannot be empty
        for(String label : bucket.split("\\.")) {
            if(label.isEmpty() || label.startsWith("-") || label.endsWith("-")) {
                return false;
            }
        }
        return true;
    }
}
