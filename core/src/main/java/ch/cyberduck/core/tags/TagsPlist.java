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
import ch.cyberduck.core.exception.AccessDeniedException;
import ch.cyberduck.core.exception.LocalAccessDeniedException;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

import com.dd.plist.NSObject;
import com.dd.plist.PropertyListParser;

/**
 * Read and write property lists for tag storage with atomic replacement.
 */
final class TagsPlist {
    private static final Logger log = LogManager.getLogger(TagsPlist.class);

    private TagsPlist() {
        //
    }

    /**
     * @param file Property list file
     * @return Parsed property list or null when file is missing or cannot be parsed
     * @throws LocalAccessDeniedException When the file cannot be read
     */
    public static NSObject read(final Local file) throws LocalAccessDeniedException {
        if(!file.exists()) {
            return null;
        }
        try (InputStream in = file.getInputStream()) {
            return PropertyListParser.parse(in);
        }
        catch(AccessDeniedException e) {
            throw new LocalAccessDeniedException(e.getDetail(), e);
        }
        catch(IOException e) {
            throw new LocalAccessDeniedException(String.format("Cannot read file %s", file.getAbsolute()), e);
        }
        catch(Exception e) {
            log.warn("Failure parsing tag file {}", file.getAbsolute(), e);
            backup(file);
            return null;
        }
    }

    public static void write(final Local file, final NSObject value) throws LocalAccessDeniedException {
        final Path target = Paths.get(file.getAbsolute());
        Path temporary = null;
        try {
            Files.createDirectories(target.getParent());
            temporary = Files.createTempFile(target.getParent(), target.getFileName().toString(), ".tmp");
            Files.write(temporary, value.toXMLPropertyList().getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            }
            catch(AtomicMoveNotSupportedException e) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        catch(IOException e) {
            throw new LocalAccessDeniedException(String.format("Cannot write file %s", file.getAbsolute()), e);
        }
        finally {
            if(null != temporary) {
                try {
                    Files.deleteIfExists(temporary);
                }
                catch(IOException e) {
                    log.warn("Failure removing temporary file {}", temporary, e);
                }
            }
        }
    }

    private static void backup(final Local file) {
        try {
            final Path source = Paths.get(file.getAbsolute());
            final Path backup = source.resolveSibling(String.format("%s.corrupt-%d",
                    source.getFileName(), System.currentTimeMillis()));
            Files.move(source, backup, StandardCopyOption.REPLACE_EXISTING);
            log.warn("Moved corrupt tag file {} to {}", source, backup);
        }
        catch(IOException e) {
            log.warn("Failure to backup corrupt tag file {}", file.getAbsolute(), e);
        }
    }
}
