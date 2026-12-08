package ch.cyberduck.core.tags;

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

import java.util.Objects;

/**
 * Tag with display color in catalog.
 */
public final class Tag implements Comparable<Tag> {

    /**
     * Colors matching the Finder tags palette.
     */
    public enum Color {
        red,
        orange,
        yellow,
        green,
        blue,
        purple,
        gray,
        none;

        public static Color parse(final String value) {
            for(Color color : values()) {
                if(color.name().equalsIgnoreCase(value)) {
                    return color;
                }
            }
            return none;
        }
    }

    private final String name;
    private final Color color;

    public Tag(final String name) {
        this(name, Color.none);
    }

    public Tag(final String name, final Color color) {
        this.name = name;
        this.color = color;
    }

    public String getName() {
        return name;
    }

    public Color getColor() {
        return color;
    }

    @Override
    public int compareTo(final Tag o) {
        return name.compareTo(o.name);
    }

    @Override
    public boolean equals(final Object o) {
        if(this == o) {
            return true;
        }
        if(!(o instanceof Tag)) {
            return false;
        }
        return Objects.equals(name, ((Tag) o).name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name);
    }

    @Override
    public String toString() {
        return String.format("Tag{name='%s', color=%s}", name, color);
    }
}
