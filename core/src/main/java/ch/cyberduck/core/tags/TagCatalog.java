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

import ch.cyberduck.core.Local;
import ch.cyberduck.core.LocalFactory;
import ch.cyberduck.core.exception.LocalAccessDeniedException;
import ch.cyberduck.core.preferences.SupportDirectoryFinderFactory;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.dd.plist.NSArray;
import com.dd.plist.NSDictionary;
import com.dd.plist.NSObject;
import com.dd.plist.NSString;

/**
 * Global catalog of available tags with their display color.
 * <p>
 * Renaming and removing a tag only updates the local catalog and local tag files. A protocol
 * implementation with native server-side tags must not expect these changes to be synchronized
 * to the server.
 */
public class TagCatalog {
    private static final Logger log = LogManager.getLogger(TagCatalog.class);

    private static final class Holder {
        private static final TagCatalog CATALOG = new TagCatalog(
                LocalFactory.get(SupportDirectoryFinderFactory.get().find(), "Tags"),
                TagsCollection.defaultCollection());
    }

    /**
     * Default tags matching the Finder tag colors.
     */
    public static final List<Tag> DEFAULT = Collections.unmodifiableList(Arrays.asList(
            new Tag("Red", Tag.Color.red),
            new Tag("Orange", Tag.Color.orange),
            new Tag("Yellow", Tag.Color.yellow),
            new Tag("Green", Tag.Color.green),
            new Tag("Blue", Tag.Color.blue),
            new Tag("Purple", Tag.Color.purple),
            new Tag("Gray", Tag.Color.gray)));

    private final Local file;
    private final TagsCollection collection;
    private final Object lock = new Object();
    private volatile List<Tag> tags;

    public TagCatalog(final Local folder) {
        this(folder, new TagsCollection(folder));
    }

    public TagCatalog(final Local folder, final TagsCollection collection) {
        this.file = LocalFactory.get(folder, "catalog.plist");
        this.collection = collection;
    }

    /**
     * @return Singleton instance
     */
    public static TagCatalog defaultCatalog() {
        return Holder.CATALOG;
    }

    /**
     * @return Tags in catalog
     */
    public List<Tag> list() {
        try {
            return this.ensureLoaded();
        }
        catch(LocalAccessDeniedException e) {
            log.warn("Failure reading tag catalog", e);
            return DEFAULT;
        }
    }

    private List<Tag> ensureLoaded() throws LocalAccessDeniedException {
        List<Tag> current = tags;
        if(null == current) {
            synchronized(lock) {
                current = tags;
                if(null == current) {
                    tags = current = this.load();
                }
            }
        }
        return current;
    }

    /**
     * Find tag by name ignoring case.
     *
     * @param name Tag name
     * @return Tag or null when not in catalog
     */
    public Tag find(final String name) {
        return TagCatalog.find(this.list(), name);
    }

    private static Tag find(final List<Tag> tags, final String name) {
        if(StringUtils.isBlank(name)) {
            return null;
        }
        return tags.stream().filter(t -> t.getName().equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    /**
     * Add tag to catalog unless a tag with the same name ignoring case already exists.
     *
     * @param tag Tag
     * @return Existing tag or the tag added
     */
    public Tag add(final Tag tag) throws LocalAccessDeniedException {
        synchronized(lock) {
            final List<Tag> current = this.ensureLoaded();
            final Tag existing = TagCatalog.find(current, tag.getName());
            if(null != existing) {
                return existing;
            }
            final List<Tag> updated = new ArrayList<>(current);
            updated.add(tag);
            this.save(updated);
            return tag;
        }
    }

    /**
     * Rename tag in catalog and in all bookmark tag files.
     * <p>
     * Native server-side tag backends are not updated.
     *
     * @param from Current tag name, matched ignoring case
     * @param to   New tag name
     * @throws IllegalArgumentException When another tag with the new name already exists
     */
    public void rename(final String from, final String to) throws LocalAccessDeniedException {
        if(StringUtils.isBlank(to)) {
            throw new IllegalArgumentException("Missing tag name");
        }
        synchronized(lock) {
            final List<Tag> current = this.ensureLoaded();
            final Tag source = TagCatalog.find(current, from);
            if(null == source) {
                return;
            }
            final Tag target = TagCatalog.find(current, to);
            if(null != target && !target.getName().equalsIgnoreCase(source.getName())) {
                throw new IllegalArgumentException(String.format("Tag %s already exists", target.getName()));
            }
            collection.rename(source.getName(), to);
            final List<Tag> updated = new ArrayList<>(current);
            for(int i = 0; i < updated.size(); i++) {
                if(updated.get(i).getName().equalsIgnoreCase(source.getName())) {
                    updated.set(i, new Tag(to, source.getColor()));
                    break;
                }
            }
            this.save(updated);
        }
    }

    /**
     * Update color of tag in catalog.
     *
     * @param name  Tag name, matched ignoring case
     * @param color Display color
     */
    public void setColor(final String name, final Tag.Color color) throws LocalAccessDeniedException {
        synchronized(lock) {
            final List<Tag> updated = new ArrayList<>(this.ensureLoaded());
            boolean changed = false;
            for(int i = 0; i < updated.size(); i++) {
                if(updated.get(i).getName().equalsIgnoreCase(name)) {
                    updated.set(i, new Tag(updated.get(i).getName(), color));
                    changed = true;
                }
            }
            if(changed) {
                this.save(updated);
            }
        }
    }

    /**
     * Remove tag from catalog and from all bookmark tag files.
     * <p>
     * Native server-side tag backends are not updated.
     *
     * @param name Tag name, matched ignoring case
     */
    public void remove(final String name) throws LocalAccessDeniedException {
        synchronized(lock) {
            final List<Tag> current = this.ensureLoaded();
            final Tag source = TagCatalog.find(current, name);
            if(null == source) {
                return;
            }
            collection.remove(source.getName());
            final List<Tag> updated = new ArrayList<>(current);
            updated.removeIf(t -> t.getName().equalsIgnoreCase(source.getName()));
            this.save(updated);
        }
    }

    private List<Tag> load() throws LocalAccessDeniedException {
        final NSObject root = TagsPlist.read(file);
        if(root instanceof NSArray) {
            final List<Tag> list = new ArrayList<>();
            final NSArray array = (NSArray) root;
            for(int i = 0; i < array.count(); i++) {
                final NSObject entry = array.objectAtIndex(i);
                if(entry instanceof NSDictionary) {
                    final NSDictionary dict = (NSDictionary) entry;
                    final NSObject name = dict.objectForKey("name");
                    if(null == name || StringUtils.isBlank(name.toString())) {
                        continue;
                    }
                    final NSObject color = dict.objectForKey("color");
                    list.add(new Tag(name.toString(), null == color ? Tag.Color.none : Tag.Color.parse(color.toString())));
                }
            }
            return Collections.unmodifiableList(list);
        }
        return DEFAULT;
    }

    private void save(final List<Tag> updated) throws LocalAccessDeniedException {
        final NSArray array = new NSArray(updated.size());
        int i = 0;
        for(Tag tag : updated) {
            final NSDictionary dict = new NSDictionary();
            dict.put("name", new NSString(tag.getName()));
            dict.put("color", new NSString(tag.getColor().name()));
            array.setValue(i++, dict);
        }
        TagsPlist.write(file, array);
        tags = Collections.unmodifiableList(updated);
    }
}
