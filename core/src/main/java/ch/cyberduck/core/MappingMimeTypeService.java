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

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;

public class MappingMimeTypeService implements MimeTypeService {
    private static final Logger log = LogManager.getLogger(MappingMimeTypeService.class);

    private static final String MIME_FILE = "core.mime.types";

    /**
     * Filename extension to media type
     */
    private static final Map<String, String> types = new HashMap<>();

    static {
        try {
            final ClassLoader loader = MappingMimeTypeService.class.getClassLoader();
            final Enumeration<URL> resources = loader.getResources(MIME_FILE);
            if(!resources.hasMoreElements()) {
                log.warn("No file {} in classpath {}", MIME_FILE, loader);
            }
            else {
                final URL url = resources.nextElement();
                log.info("Loading MIME types from {}", url);
                try(InputStream in = url.openStream()) {
                    load(in);
                }
            }
        }
        catch(IOException e) {
            log.error("Failure loading core.mime.types. {}", e.getMessage());
        }
    }

    private static void load(final InputStream in) throws IOException {
        final BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        String line;
        while((line = reader.readLine()) != null) {
            if(StringUtils.startsWith(StringUtils.trim(line), "#")) {
                continue;
            }
            // Media type followed by list of filename extensions
            final String[] tokens = StringUtils.split(line);
            for(int i = 1; i < tokens.length; i++) {
                types.put(tokens[i], tokens[0]);
            }
        }
    }

    @Override
    public String getMime(final String filename) {
        if(StringUtils.startsWith(filename, "._")) {
            return DEFAULT_CONTENT_TYPE;
        }
        // Reads from core.mime.types in classpath
        final int separator = StringUtils.lastIndexOf(filename, '.');
        if(separator > 0) {
            return types.getOrDefault(StringUtils.lowerCase(filename.substring(separator + 1)), DEFAULT_CONTENT_TYPE);
        }
        return DEFAULT_CONTENT_TYPE;
    }
}
