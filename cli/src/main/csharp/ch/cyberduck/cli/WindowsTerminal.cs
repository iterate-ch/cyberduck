// 
// Copyright (c) 2010-2015 Yves Langisch. All rights reserved.
// http://cyberduck.ch/
// 
// This program is free software; you can redistribute it and/or modify
// it under the terms of the GNU General Public License as published by
// the Free Software Foundation; either version 2 of the License, or
// (at your option) any later version.
// 
// This program is distributed in the hope that it will be useful,
// but WITHOUT ANY WARRANTY; without even the implied warranty of
// MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
// GNU General Public License for more details.
// 
// Bug fixes, suggestions and comments should be sent to:
// yves@cyberduck.ch
// 

using ch.cyberduck.cli;
using Ch.Cyberduck.Core;
using ikvm.runtime;
using IKVM.Attributes;
using org.apache.commons.cli;
using Console = System.Console;

[assembly: CustomAssemblyClassLoader(typeof(AppDomainAssemblyClassLoader))]

namespace Ch.Cyberduck.Cli
{
    internal class WindowsTerminal : Terminal
    {
        public WindowsTerminal(TerminalPreferences defaults, Options options, CommandLine input)
            : base(defaults, options, input)
        {
        }

        private static void Main(string[] args)
        {
            // set UTF-8 encoding, tested in mintty (cygwin, babun) and cmd.exe
            java.lang.System.setProperty("file.encoding", "UTF-8");
            Console.OutputEncoding = System.Text.Encoding.UTF8;

            // Any thread that has called a native function through JNA aborts the process on exit otherwise
            JnaLibrary.DisableThreadNotifications();

            open(args, new WindowsTerminalPreferences()); // This exits the application, nothing beyond will run.
        }
    }
}
