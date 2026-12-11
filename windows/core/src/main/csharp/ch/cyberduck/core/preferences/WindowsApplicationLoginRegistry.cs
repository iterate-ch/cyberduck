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
using Microsoft.Win32;
using org.apache.logging.log4j;

namespace Ch.Cyberduck.Core.Preferences;

public class WindowsApplicationLoginRegistry : ApplicationLoginRegistry
{
    private static readonly Logger Log = LogManager.getLogger(typeof(WindowsApplicationLoginRegistry).FullName);

    public const string RunKey = "SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Run";

    public bool register(Application application)
    {
        try
        {
            // Create key if missing for user profile
            using (RegistryKey rkApp = Registry.CurrentUser.CreateSubKey(RunKey))
            {
                // Value is a command line. Quote path to executable which may contain spaces
                rkApp.SetValue(application.getName(), $"\"{application.getIdentifier()}\"");
            }
            return true;
        }
        catch (Exception e)
        {
            Log.warn($"Failure enabling autostart: {e.Message}");
            return false;
        }
    }

    public bool unregister(Application application)
    {
        try
        {
            using (RegistryKey rkApp = Registry.CurrentUser.OpenSubKey(RunKey, true))
            {
                rkApp?.DeleteValue(application.getName(), false);
            }
            return true;
        }
        catch (Exception e)
        {
            Log.warn($"Failure disabling autostart: {e.Message}");
            return false;
        }
    }

    public ApplicationLoginRegistry.Status getStatus(Application application)
    {
        try
        {
            using (RegistryKey rkApp = Registry.CurrentUser.OpenSubKey(RunKey, false))
            {
                return rkApp?.GetValue(application.getName()) != null ? ApplicationLoginRegistry.Status.enabled : ApplicationLoginRegistry.Status.disabled;
            }
        }
        catch (Exception e)
        {
            Log.warn($"Failure reading autostart: {e.Message}");
            return ApplicationLoginRegistry.Status.unknown;
        }
    }
}
