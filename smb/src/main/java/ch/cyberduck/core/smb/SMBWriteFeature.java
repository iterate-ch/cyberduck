package ch.cyberduck.core.smb;

/*
 * Copyright (c) 2002-2023 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.ConnectionCallback;
import ch.cyberduck.core.Path;
import ch.cyberduck.core.exception.BackgroundException;
import ch.cyberduck.core.features.Write;
import ch.cyberduck.core.io.StatusOutputStream;
import ch.cyberduck.core.io.VoidStatusOutputStream;
import ch.cyberduck.core.transfer.TransferStatus;

import org.apache.commons.io.output.ProxyOutputStream;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Collections;
import java.util.EnumSet;

import com.hierynomus.msdtyp.AccessMask;
import com.hierynomus.msfscc.FileAttributes;
import com.hierynomus.mssmb2.SMB2CreateDisposition;
import com.hierynomus.mssmb2.SMB2CreateOptions;
import com.hierynomus.mssmb2.SMB2ShareAccess;
import com.hierynomus.smbj.common.SMBRuntimeException;
import com.hierynomus.smbj.share.File;
import com.hierynomus.smbj.share.SMB2Writer;

public class SMBWriteFeature implements Write<Void> {
    private static final Logger log = LogManager.getLogger(SMBWriteFeature.class);

    private final SMBSession session;

    public SMBWriteFeature(final SMBSession session) {
        this.session = session;
    }

    @Override
    public StatusOutputStream<Void> write(final Path file, final TransferStatus status, final ConnectionCallback callback) throws BackgroundException {
        final SMBSession.DiskShareWrapper share = session.openShare(file);
        try {
            final SMB2CreateDisposition disposition;
            if(status.isAppend()) {
                // Open existing file without truncating to resume at offset
                disposition = status.isExists() ? SMB2CreateDisposition.FILE_OPEN : SMB2CreateDisposition.FILE_CREATE;
            }
            else {
                disposition = status.isExists() ? SMB2CreateDisposition.FILE_OVERWRITE : SMB2CreateDisposition.FILE_CREATE;
            }
            final File entry = share.get().openFile(new SMBPathContainerService(session).getKey(file),
                    Collections.singleton(AccessMask.FILE_WRITE_DATA),
                    Collections.singleton(FileAttributes.FILE_ATTRIBUTE_NORMAL),
                    Collections.singleton(SMB2ShareAccess.FILE_SHARE_READ),
                    disposition,
                    Collections.singleton(SMB2CreateOptions.FILE_NON_DIRECTORY_FILE));
            final OutputStream stream;
            if(status.isAppend()) {
                log.debug("Skipping {} bytes", status.getOffset());
                // Open stream at offset
                stream = new SMB2Writer(entry.getDiskShare(), entry.getFileId(), entry.getUncPath()).getOutputStream(null, status.getOffset());
            }
            else {
                stream = entry.getOutputStream();
            }
            return new VoidStatusOutputStream(new SMBOutputStream(file, stream, entry));
        }
        catch(SMBRuntimeException e) {
            throw new SMBExceptionMappingService().map("Upload {0} failed", e, file);
        }
        finally {
            session.releaseShare(share);
        }
    }

    @Override
    public EnumSet<Flags> features(final Path file) {
        return EnumSet.of(Flags.random);
    }

    private final class SMBOutputStream extends ProxyOutputStream {
        private final Path file;
        private final File handle;

        private SMBSession.DiskShareWrapper share;

        public SMBOutputStream(final Path file, final OutputStream stream, final File handle) {
            super(stream);
            this.file = file;
            this.handle = handle;
        }

        @Override
        protected void beforeWrite(final int n) throws IOException {
            try {
                share = session.openShare(file);
            }
            catch(BackgroundException e) {
                throw new IOException(e);
            }
        }

        @Override
        protected void afterWrite(final int n) throws IOException {
            try {
                session.releaseShare(share);
            }
            catch(BackgroundException e) {
                throw new IOException(e);
            }
            finally {
                share = null;
            }
        }

        @Override
        protected void handleIOException(final IOException e) throws IOException {
            try {
                session.releaseShare(share);
            }
            catch(BackgroundException r) {
                e.addSuppressed(r);
                throw e;
            }
            finally {
                share = null;
            }
            throw e;
        }

        @Override
        public void write(final int b) throws IOException {
            try {
                super.write(b);
            }
            catch(SMBRuntimeException e) {
                handleIOException(new IOException(new SMBExceptionMappingService().map(e)));
            }
        }

        @Override
        public void write(final byte[] b) throws IOException {
            try {
                super.write(b);
            }
            catch(SMBRuntimeException e) {
                handleIOException(new IOException(new SMBExceptionMappingService().map(e)));
            }
        }

        @Override
        public void write(final byte[] b, final int off, final int len) throws IOException {
            try {
                super.write(b, off, len);
            }
            catch(SMBRuntimeException e) {
                handleIOException(new IOException(new SMBExceptionMappingService().map(e)));
            }
        }

        @Override
        public void close() throws IOException {
            IOException failure = null;
            try {
                super.close();
            }
            catch(IOException e) {
                failure = e;
            }
            catch(SMBRuntimeException e) {
                failure = this.failure(null, e);
            }
            try {
                handle.flush();
            }
            catch(SMBRuntimeException e) {
                failure = this.failure(failure, e);
            }
            finally {
                try {
                    // Always close handle to not leave file locked on server
                    handle.close();
                }
                catch(SMBRuntimeException e) {
                    failure = this.failure(failure, e);
                }
            }
            if(failure != null) {
                throw failure;
            }
        }

        /**
         * @param failure Previous failure or null
         * @param e       Failure to map
         * @return Previous failure with mapped failure added as suppressed or mapped failure if no previous failure
         */
        private IOException failure(final IOException failure, final SMBRuntimeException e) {
            final IOException mapped = new IOException(new SMBExceptionMappingService().map("Upload {0} failed", e, file));
            if(null == failure) {
                return mapped;
            }
            failure.addSuppressed(mapped);
            return failure;
        }
    }
}
