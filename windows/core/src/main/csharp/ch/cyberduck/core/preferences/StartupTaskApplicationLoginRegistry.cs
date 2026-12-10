//
// Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
// https://cyberduck.io/
//
// This program is free software; you can redistribute it and/or modify
// it under the terms of the GNU General Public License as published by
// the Free Software Foundation, either version 3 of the License, or
// (at your option) any later version.
//
// This program is distributed in the hope that it will be useful,
// but WITHOUT ANY WARRANTY; without even the implied warranty of
// MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
// GNU General Public License for more details.
//

using System;
using ch.cyberduck.core.local;
using ch.cyberduck.core.preferences;
using org.apache.logging.log4j;
using Windows.ApplicationModel;

namespace Ch.Cyberduck.Core.Preferences;

/// <summary>
/// Login item registry for packaged (MSIX) installations using a <c>desktop:StartupTask</c>
/// declared in the package manifest.
/// </summary>
public class StartupTaskApplicationLoginRegistry : ApplicationLoginRegistry
{
    private static readonly Logger Log = LogManager.getLogger(typeof(StartupTaskApplicationLoginRegistry).FullName);

    /// <summary>
    /// Must match <c>TaskId</c> of the <c>desktop:StartupTask</c> extension in the package manifest
    /// </summary>
    public const string DefaultTaskId = "AppAutoStart";

    private readonly string taskId;

    public StartupTaskApplicationLoginRegistry() : this(DefaultTaskId)
    {
    }

    public StartupTaskApplicationLoginRegistry(string taskId)
    {
        this.taskId = taskId;
    }

    public bool register(Application application)
    {
        try
        {
            StartupTask task = StartupTask.GetAsync(taskId).AsTask().Result;
            // Fails silently when disabled by user in Task Manager or Settings or disabled by policy
            StartupTaskState state = task.RequestEnableAsync().AsTask().Result;
            Log.debug($"StartupTask {taskId} state {state} after enable request");
            return IsActive(state);
        }
        catch (Exception e)
        {
            Log.warn($"Failure enabling StartupTask {taskId}: {e.Message}");
            return false;
        }
    }

    public bool unregister(Application application)
    {
        try
        {
            StartupTask task = StartupTask.GetAsync(taskId).AsTask().Result;
            task.Disable();
            return true;
        }
        catch (Exception e)
        {
            Log.warn($"Failure disabling StartupTask {taskId}: {e.Message}");
            return false;
        }
    }

    public bool isRegistered(Application application)
    {
        try
        {
            StartupTask task = StartupTask.GetAsync(taskId).AsTask().Result;
            return IsActive(task.State);
        }
        catch (Exception e)
        {
            Log.warn($"Failure retrieving StartupTask {taskId}: {e.Message}");
            return false;
        }
    }

    private static bool IsActive(StartupTaskState state) => state switch
    {
        StartupTaskState.Enabled or StartupTaskState.EnabledByPolicy => true,
        _ => false,
    };
}
