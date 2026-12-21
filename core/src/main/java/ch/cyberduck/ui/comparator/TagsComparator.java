package ch.cyberduck.ui.comparator;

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
import ch.cyberduck.core.features.Tags;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Set;
import java.util.TreeSet;

public class TagsComparator extends BrowserComparator {
    private static final long serialVersionUID = -324936321478219358L;
    private static final Logger log = LogManager.getLogger(TagsComparator.class);

    private final transient Tags feature;

    public TagsComparator(final Tags feature, final boolean ascending) {
        super(ascending, new FilenameComparator(ascending));
        this.feature = feature;
    }

    @Override
    protected int compareFirst(final Path p1, final Path p2) {
        final String t1 = this.toString(p1);
        final String t2 = this.toString(p2);
        return ascending ? t1.compareTo(t2) : -t1.compareTo(t2);
    }

    private String toString(final Path file) {
        if(!Tags.isSupported(file)) {
            return StringUtils.EMPTY;
        }
        if(null == feature) {
            return String.valueOf(file.getName());
        }
        try {
            final Set<String> tags = new TreeSet<>(feature.get(file));
            return String.join(", ", tags);
        }
        catch(BackgroundException e) {
            log.warn("Failure reading tags for {}", file, e);
            return String.valueOf(file.getName());
        }
    }
}
