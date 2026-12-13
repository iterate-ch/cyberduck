package ch.cyberduck.binding.foundation;

/*
 * Copyright (c) 2002-2022 iterate GmbH. All rights reserved.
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
import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.Rococoa;

public abstract class NSProgress extends org.rococoa.cocoa.foundation.NSProgress {
    public static final _Class CLASS = Rococoa.createClass("NSProgress", _Class.class);

    public interface _Class extends org.rococoa.cocoa.foundation.NSProgress._Class {
        NSProgress alloc();

        NSProgress progressWithTotalUnitCount(long count);

        NSProgress discreteProgressWithTotalUnitCount(long count);

        NSProgress currentProgress();
    }

    public static NSProgress progressWithParent(NSProgress parent, NSDictionary userInfo) {
        return CLASS.alloc().initWithParent_userInfo(parent, userInfo);
    }

    /**
     * Creates and returns an NSProgress instance, initialized using initWithParent:userInfo:.
     * <p>
     * The initializer is passed the current progress object, if there is one, and the value of the totalUnitCount property is set.
     * <p>
     * In many cases you can simply precede code that does a substantial amount of work with an invocation of this method, then repeatedly set the completedUnitCount or cancelled property in the loop that does the work.
     * <p>
     * You can invoke this method on one thread and then message the returned NSProgress on another thread. For example, you can capture the created progress instance in a block that you pass to dispatch_async. In that block you can invoke methods like becomeCurrentWithPendingUnitCount: or resignCurrent, and set the completedUnitCount or cancelled properties as work is carried out.
     *
     * @param unitCount The total number of units of work to be carried out.
     * @return Creates and returns an NSProgress instance
     */
    public static NSProgress progressWithTotalUnitCount(long unitCount) {
        return CLASS.progressWithTotalUnitCount(unitCount);
    }

    /**
     * Creates and returns an NSProgress instance with the specified totalUnitCount that is not part of any existing
     * progress tree. The instance is initialized using initWithParent:userInfo: with the parent set to nil.
     * <p>
     * Use this method to create the top level progress object returned by your own custom classes. The user of the returned progress object can add it to a progress tree using addChild:withPendingUnitCount:.
     * <p>
     * You are responsible for updating the progress count of the created progress object. You can invoke this method on one thread and then message the returned NSProgress on another thread. For example, you can capture the created progress instance in a block that you pass to dispatch_async. In that block you can invoke methods like becomeCurrentWithPendingUnitCount: or resignCurrent, and set the completedUnitCount or cancelled properties as work is carried out.
     *
     * @param unitCount The total number of units of work to be carried out.
     * @return Creates and returns an NSProgress instance
     */
    public static NSProgress discreteProgressWithTotalUnitCount(long unitCount) {
        return CLASS.discreteProgressWithTotalUnitCount(unitCount);
    }

    /**
     * Returns the NSProgress instance, if any, associated with the current thread by a previous invocation of becomeCurrentWithPendingUnitCount:.
     * <p>
     * Use this per-thread currentProgress value to allow code that performs work to report useful progress even when it
     * is widely separated from the code that actually presents progress information to the user, without requiring layers
     * of intervening code to pass around an NSProgress instance.
     * <p>
     * When reporting progress, you typically work with a child progress object, created by calling
     * discreteProgressWithTotalUnitCount:, to ensure that you report progress in known units of work.
     *
     * @return The NSProgress instance associated with the current thread, if any.
     */
    public static NSProgress currentProgress() {
        return CLASS.currentProgress();
    }

    /**
     * Initializes a newly allocated NSProgress instance.
     *
     * @param parent   The parent NSProgress object, if any, to notify when reporting progress or to consult
     *                 when checking for cancellation.
     *                 <p>
     *                 The only valid values are [NSProgress currentProgress] or nil.
     * @param userInfo The user information dictionary for the progress object. May be nil.
     * @return This is the designated initializer for the NSProgress class.
     */
    public abstract NSProgress initWithParent_userInfo(org.rococoa.cocoa.foundation.NSProgress parentProgressOrNil, org.rococoa.cocoa.foundation.NSDictionary userInfoOrNil);






    /**
     * If the receiver is a suboperation of another progress object, the system invokes the cancellationHandler
     * block when canceling the containing progress object.
     * <p>
     * You’re responsible for canceling any work for the progress object.
     * <p>
     * You can invoke the cancellation handler on any queue. If you must do work on a specific queue, dispatch to
     * that queue from within the cancellation handler block.
     *
     * @param completionHandler The block to invoke when canceling progress.
     * @since macOS 10.9+
     */
    public abstract void registerCancellationHandler(ID completionHandler);





    /**
     * If the current progress is operating on a set of files, set this property to the total number of files in the operation.
     * <p>
     * If present, NSProgress presents additional information in its localized description by setting a value in the userInfo dictionary.
     *
     * @return The total number of files for a file progress object.
     */
    public abstract NSNumber fileTotalCount();

    /**
     * If the current progress is operating on a set of files, set this property to the number of completed files in the operation.
     * <p>
     * If present, NSProgress presents additional information in its localized description by setting a value in the userInfo dictionary.
     *
     * @return The number of completed files for a file progress object.
     */
    public abstract NSNumber fileCompletedCount();

    /**
     * A KVO-compliant dictionary that changes in response to setUserInfoObject:forKey:. The dictionary sends all of
     * its KVO notifications on the thread that updates the property.
     * <p>
     * Some entries have meanings that the NSProgress class recognizes. For more information, see Recognizing Kinds of Progress, Using General Keys, Using
     * File Operation Keys, and Recognizing Kinds of File Operations.
     *
     * @return A dictionary of arbitrary values for the receiver.
     */
    public abstract NSDictionary userInfo();








    /**
     * The value that indicates that the progress is tracking a file operation.
     * If you set this value for the progress kind, set a value in the user info dictionary for the NSProgressFileOperationKindKey.
     *
     * @since macOS 10.9+
     */
    public static final String NSProgressKindFile = "NSProgressKindFile";
    /**
     * A key with a corresponding value that indicates the kind of file operation a progress object represents.
     *
     * @since macOS 10.9+
     */
    public static final String NSProgressFileOperationKindKey = "NSProgressFileOperationKindKey";
    /**
     * A key with a corresponding value that represents the file URL of a file operation for the progress object.
     *
     * @since macOS 10.9+
     */
    public static final String NSProgressFileURLKey = "NSProgressFileURLKey";
    /**
     * The progress is tracking a file upload operation.
     *
     * @since macOS 10.9+
     */
    public static final String NSProgressFileOperationKindUploading = "NSProgressFileOperationKindUploading";
    /**
     * The progress is tracking a file download operation.
     *
     * @since macOS 10.9+
     */
    public static final String NSProgressFileOperationKindDownloading = "NSProgressFileOperationKindDownloading";
    /**
     * The progress is tracking file decompression after a download.
     *
     * @since macOS 10.9+
     */
    public static final String NSProgressFileOperationKindDecompressingAfterDownloading = "NSProgressFileOperationKindDecompressingAfterDownloading";
    /**
     * A key with a corresponding value that represents the time remaining, in seconds.
     *
     * @since macOS 10.9+
     */
    public static final String NSProgressEstimatedTimeRemainingKey = "NSProgressEstimatedTimeRemainingKey";
    /**
     * A key with a corresponding value that indicates the speed of data processing, in bytes per second.
     *
     * @since macOS 10.9+
     */
    public static final String NSProgressThroughputKey = "NSProgressThroughputKey";
}
