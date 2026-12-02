//
// Copyright (c) 2002-2026 iterate GmbH. All rights reserved.
// https://cyberduck.io/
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

using System;
using System.Collections.Generic;
using ch.cyberduck.core;

namespace Ch.Cyberduck.Ui.Controller
{
    /// <summary>
    /// Menu entry for a URL type with preview of URLs for a limited number of selected files
    /// </summary>
    public class UrlMenuEntry
    {
        private readonly Func<IList<DescriptiveUrl>> _resolve;

        public UrlMenuEntry(string title, IList<DescriptiveUrl> preview, bool truncated,
            Func<IList<DescriptiveUrl>> resolve)
        {
            Title = title;
            Preview = preview;
            Truncated = truncated;
            _resolve = resolve;
        }

        public string Title { get; }

        /// <summary>
        /// URLs of previewed files only
        /// </summary>
        public IList<DescriptiveUrl> Preview { get; }

        /// <summary>
        /// More files selected than previewed
        /// </summary>
        public bool Truncated { get; }

        /// <summary>
        /// Resolve URLs for all selected files
        /// </summary>
        public IList<DescriptiveUrl> Resolve()
        {
            return _resolve();
        }
    }
}
