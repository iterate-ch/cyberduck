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
/// Executables of MIT Kerberos for Windows used to export the ticket from the in-memory default credentials cache.
/// </summary>
public static class MitKerberosFinder
{
    private static readonly string[] Variables = ["ProgramW6432", "ProgramFiles", "ProgramFiles(x86)"];

    /// <summary>
    /// Look up the executables in the default installation folder of MIT Kerberos for Windows when enabled with
    /// <c>ssh.authentication.gssapi.mit.directory.find</c>.
    /// </summary>
    /// <returns>Directory with klist.exe and kcpytkt.exe or empty when disabled or MIT Kerberos is not installed</returns>
    public static string Find(ch.cyberduck.core.preferences.Preferences preferences)
    {
        if (!preferences.getBoolean("ssh.authentication.gssapi.mit.directory.find"))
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

            var directory = Path.Combine(root, "MIT", "Kerberos", "bin");
            if (File.Exists(Path.Combine(directory, "klist.exe")))
            {
                return directory;
            }
        }

        return string.Empty;
    }
}
