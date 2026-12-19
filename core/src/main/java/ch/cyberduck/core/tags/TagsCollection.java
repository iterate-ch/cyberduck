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
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.LocalAccessDeniedException;
import ch.cyberduck.core.preferences.SupportDirectoryFinderFactory;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.dd.plist.NSArray;
import com.dd.plist.NSDictionary;
import com.dd.plist.NSObject;
import com.dd.plist.NSString;

/**
 * Tag storage per bookmark serialized as property list in application support directory.
 */
public class TagsCollection {
    private static final class Holder {
        private static final TagsCollection COLLECTION = new TagsCollection(
                LocalFactory.get(SupportDirectoryFinderFactory.get().find(), "Tags"));
    }

    private final Local folder;
    private final ConcurrentHashMap<String, Map<String, Set<String>>> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Object> locks = new ConcurrentHashMap<>();

    public TagsCollection(final Local folder) {
        this.folder = folder;
    }

    /**
     * @return Singleton instance
     */
    public static TagsCollection defaultCollection() {
        return Holder.COLLECTION;
    }

    /**
     * @param bookmark Bookmark UUID
     * @param path     Absolute path on server
     * @return Tags assigned or empty set when none found
     */
    public Set<String> get(final String bookmark, final String path) throws LocalAccessDeniedException {
        return this.lookup(bookmark).getOrDefault(path, Collections.emptySet());
    }

    /**
     * @param bookmark Bookmark UUID
     * @param path     Absolute path on server
     * @param tags     Tags to assign. An empty set removes all tags.
     */
    public void set(final String bookmark, final String path, final Set<String> tags) throws LocalAccessDeniedException {
        synchronized(this.lock(bookmark)) {
            final Map<String, Set<String>> updated = new HashMap<>(this.lookup(bookmark));
            if(tags.isEmpty()) {
                updated.remove(path);
            }
            else {
                updated.put(path, Collections.unmodifiableSet(new LinkedHashSet<>(tags)));
            }
            this.save(bookmark, updated);
        }
    }

    /**
     * Move tags for path and all children when directory is set.
     *
     * @param bookmark  Bookmark UUID
     * @param source    Original absolute path
     * @param target    New absolute path
     * @param directory True when source is a directory to move all children as well
     */
    public void move(final String bookmark, final String source, final String target, final boolean directory) throws LocalAccessDeniedException {
        if(source.equals(target)) {
            return;
        }
        synchronized(this.lock(bookmark)) {
            final Map<String, Set<String>> current = this.lookup(bookmark);
            final Map<String, Set<String>> updated = new LinkedHashMap<>(current);
            boolean changed = false;
            // Overwritten target entry must not survive. Descendants are handled by the caller when a
            // directory is replaced as a whole.
            if(updated.remove(target) != null) {
                changed = true;
            }
            for(String path : new ArrayList<>(current.keySet())) {
                if(path.equals(source) || directory && TagsCollection.isChild(path, source)) {
                    final Set<String> tags = updated.remove(path);
                    if(null != tags) {
                        updated.put(TagsCollection.relocate(path, source, target), tags);
                        changed = true;
                    }
                }
            }
            if(changed) {
                this.save(bookmark, updated);
            }
        }
    }

    /**
     * Remove tags for path and all children when directory is set.
     *
     * @param bookmark  Bookmark UUID
     * @param path      Absolute path
     * @param directory True when path is a directory to remove all children as well
     */
    public void delete(final String bookmark, final String path, final boolean directory) throws LocalAccessDeniedException {
        synchronized(this.lock(bookmark)) {
            final Map<String, Set<String>> current = this.lookup(bookmark);
            final Map<String, Set<String>> updated = new LinkedHashMap<>(current);
            boolean changed = false;
            for(String candidate : new ArrayList<>(current.keySet())) {
                if(candidate.equals(path) || directory && TagsCollection.isChild(candidate, path)) {
                    updated.remove(candidate);
                    changed = true;
                }
            }
            if(changed) {
                this.save(bookmark, updated);
            }
        }
    }

    /**
     * Rename tag in all bookmark tag files.
     *
     * @param from Current tag name, matched ignoring case
     * @param to   New tag name
     */
    public void rename(final String from, final String to) throws LocalAccessDeniedException {
        this.rewrite(from, to);
    }

    /**
     * Remove tag from all bookmark tag files.
     *
     * @param name Tag name, matched ignoring case
     */
    public void remove(final String name) throws LocalAccessDeniedException {
        this.rewrite(name, null);
    }

    /**
     * Rewrite tag name in all bookmark files. Files are updated in order with each file written atomically.
     * Repeating the same operation after a failure completes remaining files.
     */
    private void rewrite(final String from, final String to) throws LocalAccessDeniedException {
        for(Local file : this.files()) {
            final String bookmark = file.getName().substring(0, file.getName().length() - ".plist".length());
            synchronized(this.lock(bookmark)) {
                final Map<String, Set<String>> current = this.read(file);
                final Map<String, Set<String>> updated = new LinkedHashMap<>();
                boolean changed = false;
                for(Map.Entry<String, Set<String>> entry : current.entrySet()) {
                    final Set<String> tags = new LinkedHashSet<>();
                    for(String tag : entry.getValue()) {
                        if(tag.equalsIgnoreCase(from)) {
                            changed = true;
                            if(null != to) {
                                tags.add(to);
                            }
                        }
                        else {
                            tags.add(tag);
                        }
                    }
                    if(!tags.isEmpty()) {
                        updated.put(entry.getKey(), Collections.unmodifiableSet(tags));
                    }
                }
                if(changed) {
                    this.write(file, updated);
                    cache.put(bookmark, Collections.unmodifiableMap(updated));
                }
            }
        }
    }

    /**
     * @return Bookmark tag files excluding catalog, corrupt files and temporary files
     */
    private List<Local> files() {
        final List<Local> list = new ArrayList<>();
        final File[] files = new File(folder.getAbsolute()).listFiles();
        if(null == files) {
            return list;
        }
        Arrays.sort(files, Comparator.comparing(File::getName));
        for(File f : files) {
            final String name = f.getName();
            if(!f.isFile() || !name.endsWith(".plist")) {
                continue;
            }
            if(name.equals("catalog.plist") || name.contains(".corrupt-") || name.endsWith(".tmp")) {
                continue;
            }
            list.add(LocalFactory.get(folder, name));
        }
        return list;
    }

    private Object lock(final String bookmark) {
        return locks.computeIfAbsent(bookmark, k -> new Object());
    }

    private Local file(final String bookmark) {
        return LocalFactory.get(folder, String.format("%s.plist", bookmark));
    }

    private Map<String, Set<String>> lookup(final String bookmark) throws LocalAccessDeniedException {
        final Map<String, Set<String>> tags = cache.get(bookmark);
        if(null != tags) {
            return tags;
        }
        final Map<String, Set<String>> loaded = Collections.unmodifiableMap(this.read(this.file(bookmark)));
        final Map<String, Set<String>> previous = cache.putIfAbsent(bookmark, loaded);
        return null == previous ? loaded : previous;
    }

    private Map<String, Set<String>> read(final Local file) throws LocalAccessDeniedException {
        final NSObject root = TagsPlist.read(file);
        final Map<String, Set<String>> tags = new HashMap<>();
        if(root instanceof NSDictionary) {
            final NSDictionary dict = (NSDictionary) root;
            for(String path : dict.allKeys()) {
                final NSObject value = dict.objectForKey(path);
                if(value instanceof NSArray) {
                    final Set<String> list = new LinkedHashSet<>();
                    final NSArray array = (NSArray) value;
                    for(int i = 0; i < array.count(); i++) {
                        list.add(array.objectAtIndex(i).toString());
                    }
                    tags.put(path, Collections.unmodifiableSet(list));
                }
            }
        }
        return tags;
    }

    private void write(final Local file, final Map<String, Set<String>> tags) throws LocalAccessDeniedException {
        final NSDictionary dict = new NSDictionary();
        for(Map.Entry<String, Set<String>> entry : tags.entrySet()) {
            final NSArray array = new NSArray(entry.getValue().size());
            int i = 0;
            for(String tag : entry.getValue()) {
                array.setValue(i++, new NSString(tag));
            }
            dict.put(entry.getKey(), array);
        }
        TagsPlist.write(file, dict);
    }

    private void save(final String bookmark, final Map<String, Set<String>> tags) throws LocalAccessDeniedException {
        this.write(this.file(bookmark), tags);
        cache.put(bookmark, Collections.unmodifiableMap(new LinkedHashMap<>(tags)));
    }

    private static boolean isChild(final String path, final String parent) {
        return path.startsWith(parent.endsWith(String.valueOf(Path.DELIMITER)) ? parent : parent + Path.DELIMITER);
    }

    private static String relocate(final String path, final String source, final String target) {
        if(path.equals(source)) {
            return target;
        }
        final String suffix = path.substring(source.length());
        if(target.endsWith(String.valueOf(Path.DELIMITER))) {
            return target + suffix.substring(1);
        }
        return target + suffix;
    }
}
