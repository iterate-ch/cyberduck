package ch.cyberduck.core.importer;

/*
 * Copyright (c) 2002-2014 David Kocher. All rights reserved.
 * http://cyberduck.io/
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
 * feedback@cyberduck.io
 */

import ch.cyberduck.core.Host;
import ch.cyberduck.core.HostParser;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.LocalFactory;
import ch.cyberduck.core.ProtocolFactory;
import ch.cyberduck.core.exception.HostParserException;
import ch.cyberduck.core.preferences.PreferencesFactory;
import ch.cyberduck.core.serializer.impl.jna.PlistDeserializer;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.rococoa.cocoa.foundation.NSDictionary;

import java.util.List;

public class InterarchyBookmarkCollection extends ThirdpartyBookmarkCollection {
    private static final Logger log = LogManager.getLogger(InterarchyBookmarkCollection.class);

    private static final long serialVersionUID = 999209774019642938L;

    @Override
    public String getBundleIdentifier() {
        return "com.nolobe.interarchy";
    }

    @Override
    public String getName() {
        return "Interarchy";
    }

    @Override
    public Local getFile() {
        return LocalFactory.get(PreferencesFactory.get().getProperty("bookmark.import.interarchy.location"));
    }

    @Override
    protected void parse(final ProtocolFactory protocols, final Local file) {
        NSDictionary serialized = NSDictionary.CLASS.dictionaryWithContentsOfFile(file.getAbsolute());
        if(null == serialized) {
            log.error("Invalid bookmark file:{}", file);
            return;
        }
        List<NSDictionary> items = new PlistDeserializer(serialized).listForKey("Children");
        if(null == items) {
            log.error("Invalid bookmark file:{}", file);
            return;
        }
        for(NSDictionary item : items) {
            this.parse(protocols, item);
        }
    }

    private void parse(final ProtocolFactory protocols, NSDictionary item) {
        final PlistDeserializer bookmark = new PlistDeserializer(item);
        final List<NSDictionary> children = bookmark.listForKey("Children");
        if(null != children) {
            for(NSDictionary child : children) {
                this.parse(protocols, child);
            }
            return;
        }
        final String url = bookmark.stringForKey("URL");
        if(StringUtils.isBlank(url)) {
            // Possibly a folder
            return;
        }
        final Host host;
        try {
            host = new HostParser(protocols).get(url);
        }
        catch(HostParserException e) {
            log.warn(e);
            return;
        }
        final String title = bookmark.stringForKey("Title");
        if(StringUtils.isNotBlank(title)) {
            host.setNickname(title);
        }
        this.add(host);
    }
}
