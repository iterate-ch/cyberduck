package ch.cyberduck.core;

/*
 * Copyright (c) 2002-2013 David Kocher. All rights reserved.
 * http://cyberduck.ch/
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
 *
 * Bug fixes, suggestions and comments should be sent to feedback@cyberduck.ch
 */

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;

public class DescriptiveUrlBag extends LinkedHashSet<DescriptiveUrl> {
    private static final long serialVersionUID = 6056908616987839368L;

    public DescriptiveUrlBag() {
        //
    }

    public DescriptiveUrlBag(final java.util.Collection<? extends DescriptiveUrl> c) {
        super(c);
    }

    public static DescriptiveUrlBag empty() {
        return new DescriptiveUrlBag();
    }

    @Override
    public boolean add(final DescriptiveUrl url) {
        if(url.equals(DescriptiveUrl.EMPTY)) {
            return false;
        }
        return super.add(url);
    }

    /**
     * @param types Include
     * @return Copy of modified list
     */
    public DescriptiveUrlBag filter(final DescriptiveUrl.Type... types) {
        final DescriptiveUrlBag filtered = new DescriptiveUrlBag(this);
        filtered.removeIf(url -> !Arrays.asList(types).contains(url.getType()));
        return filtered;
    }

    /**
     * @return Empty if no such type
     * @see DescriptiveUrl#EMPTY
     */
    public DescriptiveUrl find(DescriptiveUrl.Type type) {
        for(DescriptiveUrl url : this) {
            if(url.getType().equals(type)) {
                return url;
            }
        }
        return DescriptiveUrl.EMPTY;
    }

    /**
     * Find URL corresponding to a URL selected from the URLs of another file as the list of URLs may differ between
     * files (e.g. file and directory). Matches by type and description first and falls back to the position among
     * URLs of the same type.
     *
     * @param reference URLs of other file
     * @param url       URL selected from reference
     * @return Empty if no URL of same type with same description or at same position
     * @see DescriptiveUrl#EMPTY
     */
    public DescriptiveUrl find(final Collection<DescriptiveUrl> reference, final DescriptiveUrl url) {
        for(DescriptiveUrl u : this) {
            if(u.getType().equals(url.getType()) && Objects.equals(u.getHelp(), url.getHelp())) {
                return u;
            }
        }
        int ordinal = 0;
        boolean found = false;
        for(DescriptiveUrl r : reference) {
            if(r == url || r.equals(url)) {
                found = true;
                break;
            }
            if(r.getType().equals(url.getType())) {
                ordinal++;
            }
        }
        if(!found) {
            return DescriptiveUrl.EMPTY;
        }
        for(DescriptiveUrl u : this) {
            if(u.getType().equals(url.getType())) {
                if(0 == ordinal--) {
                    return u;
                }
            }
        }
        return DescriptiveUrl.EMPTY;
    }
}
