package ch.cyberduck.binding.application;

/*
 * Copyright (c) 2002-2009 David Kocher. All rights reserved.
 *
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

import ch.cyberduck.binding.foundation.NSArray;
import ch.cyberduck.binding.foundation.NSNotificationCenter;
import org.rococoa.cocoa.foundation.NSObject;
import ch.cyberduck.binding.foundation.NSURL;

import org.rococoa.ObjCClass;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSUInteger;

import com.sun.jna.Pointer;

/// <i>native declaration : :43</i>
public abstract class NSWorkspace extends org.rococoa.cocoa.appkit.NSWorkspace {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSWorkspace", _Class.class);

    public static final String WorkspaceDidLaunchApplicationNotification = "NSWorkspaceDidLaunchApplicationNotification";
    public static final String WorkspaceDidMountNotification = "NSWorkspaceDidMountNotification";
    public static final String WorkspaceDidPerformFileOperationNotification = "NSWorkspaceDidPerformFileOperationNotification";
    public static final String WorkspaceDidTerminateApplicationNotification = "NSWorkspaceDidTerminateApplicationNotification";
    public static final String WorkspaceDidUnmountNotification = "NSWorkspaceDidUnmountNotification";
    public static final String WorkspaceDidWakeNotification = "NSWorkspaceDidWakeNotification";
    public static final String WorkspaceWillLaunchApplicationNotification = "NSWorkspaceWillLaunchApplicationNotification";
    public static final String WorkspaceWillPowerOffNotification = "NSWorkspaceWillPowerOffNotification";
    public static final String WorkspaceWillSleepNotification = "NSWorkspaceWillSleepNotification";
    public static final String WorkspaceWillUnmountNotification = "NSWorkspaceWillUnmountNotification";
    public static final String WorkspaceSessionDidBecomeActiveNotification = "NSWorkspaceSessionDidBecomeActiveNotification";
    public static final String WorkspaceSessionDidResignActiveNotification = "NSWorkspaceSessionDidResignActiveNotification";

    /// <i>native declaration : :13</i>
    public static final int NSWorkspaceLaunchAndPrint = 2;
    /// <i>native declaration : :14</i>
    public static final int NSWorkspaceLaunchInhibitingBackgroundOnly = 128;
    /// <i>native declaration : :15</i>
    public static final int NSWorkspaceLaunchWithoutAddingToRecents = 256;
    /// <i>native declaration : :16</i>
    public static final int NSWorkspaceLaunchWithoutActivation = 512;
    /// <i>native declaration : :17</i>
    public static final int NSWorkspaceLaunchAsync = 65536;
    /// <i>native declaration : :18</i>
    public static final int NSWorkspaceLaunchAllowingClassicStartup = 131072;
    /// <i>native declaration : :19</i>
    public static final int NSWorkspaceLaunchPreferringClassic = 262144;
    /// <i>native declaration : :20</i>
    public static final int NSWorkspaceLaunchNewInstance = 524288;
    /// <i>native declaration : :21</i>
    public static final int NSWorkspaceLaunchAndHide = 1048576;
    /// <i>native declaration : :22</i>
    public static final int NSWorkspaceLaunchAndHideOthers = 2097152;
    /**
     * NSWorkspaceLaunchAndDisplayFailures<br>
     * <i>native declaration : :24</i>
     */
    public static final int NSWorkspaceLaunchDefault = NSWorkspaceLaunchAsync | NSWorkspaceLaunchAllowingClassicStartup;
    /// <i>native declaration : :32</i>
    public static final int NSExcludeQuickDrawElementsIconCreationOption = 1 << 1;
    /// <i>native declaration : :33</i>
    public static final int NSExclude10_4ElementsIconCreationOption = 1 << 2;

    public static final String ApplicationName = "NSApplicationName";
    public static final String DevicePath = "NSDevicePath";
    public static final String OperationNumber = "NSOperationNumber";
    public static final String PlainFileType = "";
    public static final String DirectoryFileType = "NXDirectoryFileType";
    public static final String ApplicationFileType = "app";
    public static final String FilesystemFileType = "NXFilesystemFileType";
    public static final String ShellCommandFileType = "NXShellCommandFileType";
    public static final String MoveOperation = "move";
    public static final String CopyOperation = "copy";
    public static final String LinkOperation = "link";
    public static final String CompressOperation = "compress";
    public static final String DecompressOperation = "decompress";
    public static final String EncryptOperation = "encrypt";
    public static final String DecryptOperation = "decrypt";
    public static final String DestroyOperation = "destroy";
    public static final String RecycleOperation = "recycle";
    public static final String DuplicateOperation = "duplicate";

    public interface _Class extends org.rococoa.cocoa.appkit.NSWorkspace._Class {
        /**
         * Original signature : <code>NSWorkspace* sharedWorkspace)</code><br>
         * <i>native declaration : :54</i>
         */
        NSWorkspace sharedWorkspace();
    }

    public static NSWorkspace sharedWorkspace() {
        return CLASS.sharedWorkspace();
    }


    /**
     * Original signature : <code>NSNotificationCenter* notificationCenter)</code><br>
     * <i>native declaration : :56</i>
     */
    public abstract NSNotificationCenter notificationCenter();



    public boolean openFile(String fullPath1, String appName2) {
        return this.openFile_withApplication(fullPath1, appName2);
    }







    /**
     * @param fullpath The full path of the file to select.
     * @param rootpath If a path is specified, a new file viewer is opened. If you specify an
     *                 empty string (@"") for this parameter, the file is selected in the main viewer.
     * @return YES if the file was successfully selected; otherwise, NO.
     */
    public boolean selectFile(String fullpath, String rootpath) {
        return selectFile_inFileViewerRootedAtPath(fullpath, rootpath);
    }









    /**
     * Original signature : <code>NSImage* iconForFile(NSString*)</code><br>
     * <i>native declaration : :85</i>
     */
    public abstract NSImage iconForFile(String fullPath1);

    /**
     * Original signature : <code>NSImage* iconForFiles(NSArray*)</code><br>
     * <i>native declaration : :86</i>
     */
    public abstract NSImage iconForFiles(org.rococoa.cocoa.foundation.NSArray fullPaths);

    /**
     * Original signature : <code>NSImage* iconForFileType(NSString*)</code><br>
     * <i>native declaration : :87</i>
     */
    public abstract NSImage iconForFileType(String fileType1);




    public boolean performFileOperation(String operation, String source, String destination, NSArray files) {
        return this.performFileOperation_source_destination_files_tag(operation, source, destination, files, new org.rococoa.cocoa.foundation.NSIntegerByReference());
    }



    /**
     * Original signature : <code>NSArray* mountedLocalVolumePaths)</code><br>
     * <i>native declaration : :103</i>
     */
    public abstract NSArray mountedLocalVolumePaths();

    /**
     * Original signature : <code>NSArray* mountedRemovableMedia)</code><br>
     * <i>native declaration : :104</i>
     */
    public abstract NSArray mountedRemovableMedia();

    /**
     * Original signature : <code>NSArray* mountNewRemovableMedia)</code><br>
     * <i>native declaration : :105</i>
     */
    public abstract NSArray mountNewRemovableMedia();





    /**
     * Original signature : <code>NSArray* launchedApplications)</code><br>
     * Returns an array of dictionaries, one for each running application.<br>
     * <i>native declaration : :127</i>
     */
    public abstract NSArray launchedApplications();








    /**
     * macOS 12.0+
     */
    public abstract NSArray URLsForApplicationsToOpenURL(org.rococoa.cocoa.foundation.NSURL url);

    /**
     * Returns the URL to the default app that would be opened.
     * macOS 10.6+
     *
     * @param url The URL of the file to open.
     * @return The URL of the default app that would open the specified url. Returns nil if no app is able to open the URL, or if the file URL does not exist.
     */
    public abstract NSURL URLForApplicationToOpenURL(org.rococoa.cocoa.foundation.NSURL url);

}
