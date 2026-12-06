//
// Copyright (c) 2026 iterate GmbH. All rights reserved.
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
using System.IO;

namespace Ch.Cyberduck.Core.Preferences;

/// <summary>
/// PKCS#11 module installed with OpenSC for Windows. No module is bundled with the application on Windows.
/// </summary>
public static class OpenSCLibraryFinder
{
    /// <summary>
    /// Only the 64-bit module can be loaded. The 32-bit installation in Program Files (x86) is skipped.
    /// </summary>
    private static readonly string[] Variables = ["ProgramW6432", "ProgramFiles"];

    /// <summary>
    /// Look up the module in the default installation folder of OpenSC.
    /// </summary>
    /// <returns>
    /// Path of opensc-pkcs11.dll with forward slashes as required in the SunPKCS11 configuration or empty
    /// when OpenSC is not installed
    /// </returns>
    public static string Find()
    {
        foreach (var variable in Variables)
        {
            var root = Environment.GetEnvironmentVariable(variable);
            if (string.IsNullOrWhiteSpace(root))
            {
                continue;
            }

            var module = Path.Combine(root, "OpenSC Project", "OpenSC", "pkcs11", "opensc-pkcs11.dll");
            if (File.Exists(module))
            {
                return module.Replace('\\', '/');
            }
        }

        return string.Empty;
    }
}
