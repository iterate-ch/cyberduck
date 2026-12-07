package ch.cyberduck.core.vault.registry;

/*
 * Copyright (c) 2002-2016 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Session;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Bulk;
import ch.cyberduck.core.transfer.Transfer;
import ch.cyberduck.core.transfer.TransferItem;
import ch.cyberduck.core.transfer.TransferStatus;
import ch.cyberduck.core.vault.VaultRegistry;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

public class VaultRegistryBulkFeature<R> implements Bulk<R> {

    private final Session<?> session;
    private final Bulk<R> proxy;
    private final VaultRegistry registry;

    public VaultRegistryBulkFeature(final Session<?> session, final Bulk<R> proxy, final VaultRegistry registry) {
        this.session = session;
        this.proxy = proxy;
        this.registry = registry;
    }

    @Override
    public R pre(final Transfer.Type type, final Map<TransferItem, TransferStatus> files, final ConnectionCallback callback) throws BackgroundException {
        for(Map.Entry<TransferItem, TransferStatus> file : files.entrySet()) {
            final Bulk<R> feature = registry.find(session, file.getKey().remote).getFeature(session, Bulk.class, proxy);
            return feature.pre(type, files, callback);
        }
        return null;
    }

    @Override
    public void prepare(final Transfer.Type type, final TransferItem file, final TransferStatus status, final TransferStatus parent,
            final ConnectionCallback callback) throws BackgroundException {
        registry.find(session, file.remote).getFeature(session, Bulk.class, proxy).prepare(type, file, status, parent, callback);
    }

    @Override
    public EnumSet<Flags> features(final Transfer.Type type, final List<TransferItem> roots) throws BackgroundException {
        final EnumSet<Flags> features = EnumSet.allOf(Flags.class);
        for(TransferItem root : roots) {
            // Only flags supported for all roots
            features.retainAll(registry.find(session, root.remote).getFeature(session, Bulk.class, proxy).features(type, roots));
        }
        return roots.isEmpty() ? proxy.features(type, roots) : features;
    }

    @Override
    public void post(final Transfer.Type type, final Map<TransferItem, TransferStatus> files, final ConnectionCallback callback) throws BackgroundException {
        for(Map.Entry<TransferItem, TransferStatus> file : files.entrySet()) {
            registry.find(session, file.getKey().remote).getFeature(session, Bulk.class, proxy).post(type, Collections.singletonMap(file.getKey(), file.getValue()), callback);
        }
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("VaultRegistryBulkFeature{");
        sb.append("proxy=").append(proxy);
        sb.append('}');
        return sb.toString();
    }
}
