package ch.cyberduck.core.worker;

/*
 * Copyright (c) 2012 David Kocher. All rights reserved.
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
 * Bug fixes, suggestions and comments should be sent to:
 * dkocher@cyberduck.ch
 */

import ch.cyberduck.core.AttributedList;
import ch.cyberduck.core.Cache;
import ch.cyberduck.core.Filter;
import ch.cyberduck.core.ListProgressListener;
import ch.cyberduck.core.ListService;
import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.LoginCallback;
import ch.cyberduck.core.NullFilter;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.PathCache;
import ch.cyberduck.core.ProgressListener;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.exception.ConnectionCanceledException;
import ch.cyberduck.core.exception.NotfoundException;
import ch.cyberduck.core.features.Delete;
import ch.cyberduck.core.features.Find;
import ch.cyberduck.core.features.Tags;
import ch.cyberduck.core.features.Trash;
import ch.cyberduck.core.features.Versioning;
import ch.cyberduck.core.preferences.HostPreferences;
import ch.cyberduck.core.preferences.HostPreferencesFactory;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DeleteWorker extends Worker<List<Path>> {
    private static final Logger log = LogManager.getLogger(DeleteWorker.class);

    /**
     * Selected files.
     */
    private final List<Path> files;
    private final LoginCallback prompt;
    private final ProgressListener listener;
    private final Filter<Path> filter;
    /**
     * Trash instead of delete files if feature is available
     */
    private final boolean trash;
    private final Delete.Callback callback;
    /**
     * Cached listings to evict for deleted folders
     */
    private final Cache<Path> cache;

    public DeleteWorker(final LoginCallback prompt, final List<Path> files, final ProgressListener listener) {
        this(prompt, files, listener, new NullFilter<>());
    }

    public DeleteWorker(final LoginCallback prompt, final List<Path> files, final ProgressListener listener,
                        final Filter<Path> filter) {
        this(prompt, files, listener, filter, PreferencesFactory.get().getBoolean("browser.delete.trash"));
    }

    public DeleteWorker(final LoginCallback prompt, final List<Path> files, final ProgressListener listener,
                        final boolean trash) {
        this(prompt, files, listener, new NullFilter<>(), trash);
    }

    public DeleteWorker(final LoginCallback prompt, final List<Path> files, final ProgressListener listener,
                        final Filter<Path> filter, final boolean trash) {
        this(prompt, files, listener, filter, trash, new Delete.DisabledCallback());
    }

    public DeleteWorker(final LoginCallback prompt, final List<Path> files, final ProgressListener listener,
                        final Cache<Path> cache) {
        this(prompt, files, listener, cache, PreferencesFactory.get().getBoolean("browser.delete.trash"));
    }

    public DeleteWorker(final LoginCallback prompt, final List<Path> files, final ProgressListener listener,
                        final Cache<Path> cache, final boolean trash) {
        this(prompt, files, listener, new NullFilter<>(), trash, new Delete.DisabledCallback(), cache);
    }

    public DeleteWorker(final LoginCallback prompt, final List<Path> files, final ProgressListener listener,
                        final Filter<Path> filter, final boolean trash, final Delete.Callback callback) {
        this(prompt, files, listener, filter, trash, callback, PathCache.empty());
    }

    public DeleteWorker(final LoginCallback prompt, final List<Path> files, final ProgressListener listener,
                        final Filter<Path> filter, final boolean trash, final Delete.Callback callback, final Cache<Path> cache) {
        this.cache = cache;
        this.files = files;
        this.prompt = prompt;
        this.listener = listener;
        this.filter = filter;
        this.trash = trash;
        this.callback = callback;
    }

    @Override
    public List<Path> run(final Session<?> session) throws BackgroundException {
        final Delete delete;
        if(trash) {
            if(null == session.getFeature(Trash.class)) {
                log.warn("No trash feature available for {}", session);
                delete = session.getFeature(Delete.class);
            }
            else {
                delete = session.getFeature(Trash.class);
            }
        }
        else {
            delete = session.getFeature(Delete.class);
        }
        final ListService list = session.getFeature(ListService.class);
        final Map<Path, TransferStatus> recursive = new LinkedHashMap<>();
        for(Path file : files) {
            if(this.isCanceled()) {
                throw new ConnectionCanceledException();
            }
            recursive.putAll(this.compile(delete, list, new WorkerListProgressListener(this, listener), file));
        }
        // Iterate again to delete any files that can be omitted when recursive operation is supported
        for(Iterator<Path> it = recursive.keySet().iterator(); it.hasNext(); ) {
            final Path file = it.next();
            if(delete.features(file).contains(Delete.Flags.recursive)) {
                if(!file.getType().contains(Path.Type.decrypted)) {
                    if(recursive.keySet().stream().anyMatch(file::isChild)) {
                        it.remove();
                    }
                }
            }
        }
        // Folders to evict from cache. Includes folders moved to version directory instead of deleted
        final List<Path> folders = new ArrayList<>(recursive.keySet());
        final HostPreferences preferences = HostPreferencesFactory.get(session.getHost());
        if(preferences.getBoolean("versioning.enable") && preferences.getBoolean("versioning.delete.enable")) {
            switch(session.getHost().getProtocol().getVersioningMode()) {
                case custom:
                    final Versioning versioning = session.getFeature(Versioning.class);
                    if(versioning != null) {
                        for(Iterator<Path> iter = recursive.keySet().iterator(); iter.hasNext(); ) {
                            final Path f = iter.next();
                            if(versioning.getConfiguration(f).isEnabled()) {
                                if(versioning.save(f)) {
                                    log.debug("Skip deleting {}", f);
                                    iter.remove();
                                }
                            }
                        }
                    }
            }
        }
        try {
            if(!recursive.isEmpty()) {
                delete.delete(recursive, prompt, new Delete.Callback() {
                    @Override
                    public void delete(final Path file) {
                        listener.message(MessageFormat.format(LocaleFactory.localizedString("Deleting {0}", "Status"), file.getName()));
                        callback.delete(file);
                        if(file.isDirectory()) {
                            if(delete.features(file).contains(Delete.Flags.recursive)) {
                                files.stream().filter(f -> f.isChild(file)).forEach(callback::delete);
                            }
                        }
                    }
                });
            }
        }
        catch(BackgroundException e) {
            this.deleteTags(session, files, true);
            throw e;
        }
        finally {
            // Drop cached listings of deleted folders to not list previous contents when recreated with the same name.
            // Evict regardless of failure as some folders may already have been deleted before the error
            folders.forEach(this::evict);
        }
        this.deleteTags(session, files, false);
        return new ArrayList<>(recursive.keySet());
    }

    private void deleteTags(final Session<?> session, final List<Path> files, final boolean checkExists) {
        final Tags tags = session.getFeature(Tags.class);
        if(null == tags) {
            return;
        }
        final Find find = checkExists ? session.getFeature(Find.class) : null;
        for(Path file : files) {
            if(!Tags.isSupported(file)) {
                continue;
            }
            try {
                if(checkExists) {
                    if(null == find) {
                        log.warn("Skip tag cleanup for {} with unknown existence", file);
                        continue;
                    }
                    if(find.find(file)) {
                        continue;
                    }
                }
                tags.delete(file);
            }
            catch(BackgroundException e) {
                log.warn("Failure to delete tags for {}", file, e);
            }
        }
    }

    private void evict(final Path file) {
        if(file.isDirectory() && cache.isCached(file)) {
            for(Path child : cache.remove(file)) {
                this.evict(child);
            }
        }
    }

    protected Map<Path, TransferStatus> compile(final Delete delete, final ListService list, final ListProgressListener listener, final Path file) throws BackgroundException {
        // Compile recursive list
        final Map<Path, TransferStatus> recursive = new LinkedHashMap<>();
        if(file.isFile() || file.isSymbolicLink()) {
            if(null != file.attributes().getVersionId()) {
                if(file.attributes().isDuplicate() || file.attributes().isTrashed()) {
                    // Delete previous versions or pending upload
                    log.warn("Delete version {}", file);
                }
                else {
                    if(file.getType().contains(Path.Type.upload)) {
                        log.warn("Delete pending upload {}", file);
                    }
                    else {
                        // Add delete marker
                        log.warn("Nullify version to add delete marker for {}", file);
                        file.attributes().setVersionId(null);
                    }
                }
            }
            recursive.put(file, new TransferStatus().setLockId(this.getLockId(file)));
        }
        else if(file.isDirectory()) {
            if(!delete.features(file).contains(Delete.Flags.recursive) || file.getType().contains(Path.Type.decrypted)) {
                final AttributedList<Path> children;
                try {
                    children = list.list(file, listener);
                }
                catch(NotfoundException e) {
                    if(file.getType().contains(Path.Type.decrypted)) {
                        // Missing data directory in vault left behind by interrupted directory creation
                        log.warn("Ignore failure {} listing directory {} in vault", e, file);
                        recursive.put(file, new TransferStatus().setLockId(this.getLockId(file)));
                        return recursive;
                    }
                    throw e;
                }
                for(Path child : children.filter(filter)) {
                    if(this.isCanceled()) {
                        throw new ConnectionCanceledException();
                    }
                    recursive.putAll(this.compile(delete, list, listener, child));
                }
            }
            // Add parent after children
            recursive.put(file, new TransferStatus().setLockId(this.getLockId(file)));
        }
        return recursive;
    }

    protected String getLockId(final Path file) {
        return null;
    }

    @Override
    public String getActivity() {
        return MessageFormat.format(LocaleFactory.localizedString("Deleting {0}", "Status"),
                this.toString(files));
    }

    @Override
    public List<Path> initialize() {
        return Collections.emptyList();
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("DeleteWorker{");
        sb.append("files=").append(abbreviate(files));
        sb.append('}');
        return sb.toString();
    }
}
