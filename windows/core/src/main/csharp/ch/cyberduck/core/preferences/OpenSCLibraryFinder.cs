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
using System.Reflection.PortableExecutable;
using System.Runtime.InteropServices;

namespace Ch.Cyberduck.Core.Preferences;

/// <summary>
/// PKCS#11 module installed with OpenSC for Windows. No module is bundled with the application on Windows.
/// </summary>
public static class OpenSCLibraryFinder
{
    /// <summary>
    /// The 32-bit installation in Program Files (x86) is skipped. Program Files may hold an x64 or ARM64 installation,
    /// checked against the architecture of the process.
    /// </summary>
    private static readonly string[] Variables = ["ProgramW6432", "ProgramFiles"];

    /// <summary>
    /// Look up the module in the default installation folder of OpenSC when enabled with
    /// <c>connection.keystore.pkcs11.library.find</c>.
    /// </summary>
    /// <returns>
    /// Path of opensc-pkcs11.dll with forward slashes as required in the SunPKCS11 configuration or empty
    /// when disabled, OpenSC is not installed or built for a different architecture than the process, such as an x64
    /// installation with the ARM64 build of the application
    /// </returns>
    public static string Find(ch.cyberduck.core.preferences.Preferences preferences)
    {
        if (!preferences.getBoolean("connection.keystore.pkcs11.library.find"))
        {
            return string.Empty;
        }

        foreach (var variable in Variables)
        {
            var root = Environment.GetEnvironmentVariable(variable);
            if (string.IsNullOrWhiteSpace(root))
            {
                continue;
            }

            var module = Path.Combine(root, "OpenSC Project", "OpenSC", "pkcs11", "opensc-pkcs11.dll");
            if (File.Exists(module) && IsLoadable(module))
            {
                return module.Replace('\\', '/');
            }
        }

        return string.Empty;
    }

    /// <returns>True when the machine type of the library matches the architecture of the process</returns>
    private static bool IsLoadable(string module)
    {
        Machine expected;
        switch (RuntimeInformation.ProcessArchitecture)
        {
            case Architecture.X64:
                expected = Machine.Amd64;
                break;
            case Architecture.Arm64:
                expected = Machine.Arm64;
                break;
            default:
                return false;
        }

        try
        {
            using var stream = File.OpenRead(module);
            using var reader = new PEReader(stream);
            return reader.PEHeaders.CoffHeader.Machine == expected;
        }
        catch (Exception e) when (e is IOException or UnauthorizedAccessException or BadImageFormatException)
        {
            return false;
        }
    }
}
