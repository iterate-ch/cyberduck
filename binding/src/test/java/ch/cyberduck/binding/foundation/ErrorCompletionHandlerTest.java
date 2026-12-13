package ch.cyberduck.binding.foundation;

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

import org.rococoa.cocoa.foundation.FoundationConstants;
import org.rococoa.cocoa.foundation.NSError;
import org.junit.Test;
import org.rococoa.ID;
import org.rococoa.ObjCBlock;
import org.rococoa.Rococoa;

import java.util.ArrayList;
import java.util.List;

import com.sun.jna.Callback;
import com.sun.jna.Pointer;

import static org.junit.Assert.*;

public class ErrorCompletionHandlerTest {

    /**
     * Completion handler of type <code>void (^)(NSError *)</code>
     */
    public interface ErrorBlock extends Callback {
        void callback(Pointer block, ID error);
    }

    /**
     * Records errors passed to completion handler block. Contains null for invocations with no error.
     */
    private static final class Recorder implements ErrorBlock {
        final List<NSError> errors = new ArrayList<>();

        @Override
        public void callback(final Pointer block, final ID error) {
            errors.add(error.isNull() ? null : Rococoa.wrap(error, NSError.class));
        }
    }

    @Test
    public void testSuccess() {
        final Recorder recorder = new Recorder();
        try (ObjCBlock block = ObjCBlock.create("v@?@", recorder)) {
            new ErrorCompletionHandler(block.id()).success();
        }
        assertEquals(1, recorder.errors.size());
        assertNull(recorder.errors.get(0));
    }

    @Test
    public void testFailure() {
        final Recorder recorder = new Recorder();
        try (ObjCBlock block = ObjCBlock.create("v@?@", recorder)) {
            new ErrorCompletionHandler(block.id()).failure("Disk full");
        }
        assertEquals(1, recorder.errors.size());
        final NSError error = recorder.errors.get(0);
        assertNotNull(error);
        assertEquals(FoundationConstants.NSCocoaErrorDomain().toString(), error.domain());
        assertEquals(FoundationConstants.NSFileWriteUnknownError, error.code().intValue());
        assertEquals("Disk full", error.localizedDescription());
    }

    @Test
    public void testInvokeOnlyOnce() {
        final Recorder recorder = new Recorder();
        try (ObjCBlock block = ObjCBlock.create("v@?@", recorder)) {
            final ErrorCompletionHandler handler = new ErrorCompletionHandler(block.id());
            handler.failure("Disk full");
            handler.success();
            handler.failure("Again");
        }
        assertEquals(1, recorder.errors.size());
        assertEquals("Disk full", recorder.errors.get(0).localizedDescription());
    }

    @Test
    public void testInvokeAfterBlockReleasedByCaller() {
        final Recorder recorder = new Recorder();
        final ErrorCompletionHandler handler;
        try (ObjCBlock block = ObjCBlock.create("v@?@", recorder)) {
            handler = new ErrorCompletionHandler(block.id());
        }
        // Caller has released its reference to the block when delegate callback returns
        handler.success();
        assertEquals(1, recorder.errors.size());
        assertNull(recorder.errors.get(0));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testMissingBlock() {
        new ErrorCompletionHandler(ID.fromLong(0));
    }
}
