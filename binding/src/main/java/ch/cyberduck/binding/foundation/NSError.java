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

import org.rococoa.cocoa.foundation.NSObject;
import org.rococoa.ObjCClass;
import org.rococoa.Rococoa;
import org.rococoa.cocoa.foundation.NSInteger;

/**
 * Information about an error condition including a domain, a domain-specific error code, and application-specific
 * information. Mapping of <code>NSError.h</code> and the Cocoa error codes in <code>FoundationErrors.h</code>.
 * <p>
 * The user info value provider methods <code>setUserInfoValueProviderForDomain:provider:</code> and
 * <code>userInfoValueProviderForDomain:</code> are not mapped as Rococoa has no support for blocks.
 */
public abstract class NSError extends NSObject {
    public static final _Class CLASS = Rococoa.createClass("NSError", _Class.class);

    /*
     * Error domains
     */
    public static final String NSCocoaErrorDomain = "NSCocoaErrorDomain";
    public static final String NSPOSIXErrorDomain = "NSPOSIXErrorDomain";
    public static final String NSOSStatusErrorDomain = "NSOSStatusErrorDomain";
    public static final String NSMachErrorDomain = "NSMachErrorDomain";
    public static final String NSURLErrorDomain = "NSURLErrorDomain";

    /*
     * Keys in user info dictionary
     */
    /**
     * The value of this key should be an NSError
     */
    public static final String NSUnderlyingErrorKey = "NSUnderlyingError";
    /**
     * The value of this key should be an NSArray of NSError. Available in macOS 11.3+
     */
    public static final String NSMultipleUnderlyingErrorsKey = "NSMultipleUnderlyingErrorsKey";
    /**
     * NSString, a complete sentence (or more) describing ideally both what failed and why it failed
     */
    public static final String NSLocalizedDescriptionKey = "NSLocalizedDescription";
    /**
     * NSString, a complete sentence (or more) describing why the operation failed
     */
    public static final String NSLocalizedFailureReasonErrorKey = "NSLocalizedFailureReason";
    /**
     * NSString, a complete sentence (or more) describing what the user can do to fix the problem
     */
    public static final String NSLocalizedRecoverySuggestionErrorKey = "NSLocalizedRecoverySuggestion";
    /**
     * NSArray of NSStrings corresponding to button titles
     */
    public static final String NSLocalizedRecoveryOptionsErrorKey = "NSLocalizedRecoveryOptions";
    /**
     * Instance of a subclass of NSObject that conforms to the NSErrorRecoveryAttempting informal protocol
     */
    public static final String NSRecoveryAttempterErrorKey = "NSRecoveryAttempter";
    /**
     * NSString containing a help anchor
     */
    public static final String NSHelpAnchorErrorKey = "NSHelpAnchor";
    /**
     * NSString. This provides a string which will be shown when constructing the debugDescription of the NSError
     */
    public static final String NSDebugDescriptionErrorKey = "NSDebugDescription";
    /**
     * NSString, a complete sentence (or more) describing what failed
     */
    public static final String NSLocalizedFailureErrorKey = "NSLocalizedFailure";
    /**
     * NSNumber containing NSStringEncoding
     */
    public static final String NSStringEncodingErrorKey = "NSStringEncoding";
    /**
     * NSURL
     */
    public static final String NSURLErrorKey = "NSURL";
    /**
     * NSString
     */
    public static final String NSFilePathErrorKey = "NSFilePath";

    /*
     * Error codes in NSCocoaErrorDomain
     */
    /**
     * Attempt to do a file system operation on a non-existent file
     */
    public static final int NSFileNoSuchFileError = 4;
    /**
     * Couldn't get a lock on file
     */
    public static final int NSFileLockingError = 255;
    /**
     * Read error (reason unknown)
     */
    public static final int NSFileReadUnknownError = 256;
    /**
     * Read error (permission problem)
     */
    public static final int NSFileReadNoPermissionError = 257;
    /**
     * Read error (invalid file name)
     */
    public static final int NSFileReadInvalidFileNameError = 258;
    /**
     * Read error (file corrupt, bad format, etc)
     */
    public static final int NSFileReadCorruptFileError = 259;
    /**
     * Read error (no such file)
     */
    public static final int NSFileReadNoSuchFileError = 260;
    /**
     * Read error (string encoding not applicable)
     */
    public static final int NSFileReadInapplicableStringEncodingError = 261;
    /**
     * Read error (unsupported URL scheme)
     */
    public static final int NSFileReadUnsupportedSchemeError = 262;
    /**
     * Read error (file too large)
     */
    public static final int NSFileReadTooLargeError = 263;
    /**
     * Read error (string encoding of file contents could not be determined)
     */
    public static final int NSFileReadUnknownStringEncodingError = 264;
    /**
     * Write error (reason unknown)
     */
    public static final int NSFileWriteUnknownError = 512;
    /**
     * Write error (permission problem)
     */
    public static final int NSFileWriteNoPermissionError = 513;
    /**
     * Write error (invalid file name)
     */
    public static final int NSFileWriteInvalidFileNameError = 514;
    /**
     * Write error (file exists)
     */
    public static final int NSFileWriteFileExistsError = 516;
    /**
     * Write error (string encoding not applicable)
     */
    public static final int NSFileWriteInapplicableStringEncodingError = 517;
    /**
     * Write error (unsupported URL scheme)
     */
    public static final int NSFileWriteUnsupportedSchemeError = 518;
    /**
     * Write error (out of disk space)
     */
    public static final int NSFileWriteOutOfSpaceError = 640;
    /**
     * Write error (readonly volume)
     */
    public static final int NSFileWriteVolumeReadOnlyError = 642;
    /**
     * The volume could not be unmounted (reason unknown)
     */
    public static final int NSFileManagerUnmountUnknownError = 768;
    /**
     * The volume could not be unmounted because it is in use
     */
    public static final int NSFileManagerUnmountBusyError = 769;
    /**
     * User cancelled the operation (this error should not be displayed to the user)
     */
    public static final int NSUserCancelledError = 3072;
    /**
     * Feature not supported
     */
    public static final int NSFeatureUnsupportedError = 3328;

    public interface _Class extends ObjCClass {
        NSError alloc();

        /**
         * Creates and initializes an NSError object for a given domain and code with a given userInfo dictionary.
         *
         * @param domain   The error domain
         * @param code     The error code for the error
         * @param userInfo The userInfo dictionary for the error. userInfo may be nil.
         * @return An NSError object for domain with the specified error code and the dictionary of arbitrary data
         * userInfo
         */
        NSError errorWithDomain_code_userInfo(String domain, NSInteger code, NSDictionary userInfo);
    }

    /**
     * @param domain   The error domain
     * @param code     The error code for the error
     * @param userInfo The userInfo dictionary for the error. userInfo may be null.
     * @return An NSError object for domain with the specified error code and the dictionary of arbitrary data
     * userInfo
     */
    public static NSError errorWithDomain(final String domain, final int code, final NSDictionary userInfo) {
        return CLASS.errorWithDomain_code_userInfo(domain, new NSInteger(code), userInfo);
    }

    /**
     * @param domain      The error domain
     * @param code        The error code for the error
     * @param description Localized description of the error
     * @return An NSError object with the localized description set in the userInfo dictionary
     */
    public static NSError errorWithDescription(final String domain, final int code, final String description) {
        return errorWithDomain(domain, code, NSDictionary.dictionaryWithObjectsForKeys(
                NSArray.arrayWithObject(description), NSArray.arrayWithObject(NSLocalizedDescriptionKey)));
    }

    /**
     * Returns an NSError object initialized for a given domain and code with a given userInfo dictionary.
     *
     * @param domain   The error domain
     * @param code     The error code for the error
     * @param userInfo The userInfo dictionary for the error. userInfo may be nil.
     * @return An NSError object initialized for domain with the specified error code and the dictionary of arbitrary
     * data userInfo
     */
    public abstract NSError initWithDomain_code_userInfo(String domain, NSInteger code, NSDictionary userInfo);

    /**
     * @return The error code
     */
    public abstract NSInteger code();

    /**
     * @return A string containing the error domain
     */
    public abstract String domain();

    /**
     * @return The user info dictionary
     */
    public abstract NSDictionary userInfo();

    /**
     * @return A string containing the localized description of the error. Never nil
     */
    public abstract String localizedDescription();

    /**
     * @return A string containing the localized explanation of the reason for the error
     */
    public abstract String localizedFailureReason();

    /**
     * @return A string containing the localized recovery suggestion for the error
     */
    public abstract String localizedRecoverySuggestion();

    /**
     * @return An array containing the localized titles of buttons appropriate for displaying in an alert panel
     */
    public abstract NSArray localizedRecoveryOptions();

    /**
     * @return An object that conforms to the NSErrorRecoveryAttempting informal protocol
     */
    public abstract NSObject recoveryAttempter();

    /**
     * @return A string to display in response to an alert panel help anchor button being pressed
     */
    public abstract String helpAnchor();

    /**
     * @return A list of underlying errors, if any. Available in macOS 11.3+
     */
    public abstract NSArray underlyingErrors();
}
