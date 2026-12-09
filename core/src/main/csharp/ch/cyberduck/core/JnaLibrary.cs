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

#if NETCOREAPP
using System;
using System.IO;
using System.Runtime.InteropServices;
using org.apache.logging.log4j;
using Windows.Win32.Foundation;
using static Windows.Win32.CorePInvoke;
using JavaSystem = java.lang.System;

namespace Ch.Cyberduck.Core;

public static class JnaLibrary
{
    private static readonly Logger Log = LogManager.getLogger(typeof(JnaLibrary).FullName);

    /// <summary>
    /// Disable thread notifications for the native library of JNA. When a thread exits that has called a native
    /// function through JNA, the library calls JavaVM->GetEnv on DLL_THREAD_DETACH to detach it. With IKVM this is
    /// managed code and the runtime terminates the process when managed code is entered after the thread state has
    /// been destroyed, which is the case in thread detach notifications since .NET 9.0.5. Without the notification,
    /// the storage JNA has allocated for a thread is not released when the thread exits.
    /// </summary>
    /// <remarks>
    /// Loads the native library on invocation. Must be called before the first use of JNA, which is then loading
    /// the same library from the application directory.
    /// </remarks>
    /// <returns>False if the library could not be loaded or thread notifications are still delivered</returns>
    public static bool DisableThreadNotifications()
    {
        // Must reference the library loaded below. Otherwise JNA extracts a copy to the temporary directory.
        JavaSystem.setProperty("jna.boot.library.path", AppContext.BaseDirectory);
        var library = Path.Combine(AppContext.BaseDirectory, "jnidispatch.dll");
        if (!NativeLibrary.TryLoad(library, out var handle))
        {
            Log.warn("Failure loading {}", library);
            return false;
        }

        if (!DisableThreadLibraryCalls((HMODULE)handle))
        {
            Log.warn("Failure {} disabling thread notifications for {}", Marshal.GetLastWin32Error(), library);
            return false;
        }

        Log.debug("Disabled thread notifications for {}", library);
        return true;
    }
}
#endif
