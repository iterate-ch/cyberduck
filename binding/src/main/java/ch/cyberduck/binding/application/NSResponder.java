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

import ch.cyberduck.binding.foundation.NSError;
import org.rococoa.cocoa.foundation.NSObject;

import org.rococoa.ID;

/// <i>native declaration : :11</i>
public abstract class NSResponder extends org.rococoa.cocoa.appkit.NSResponder {

    public abstract NSResponder init();

    /**
     * Original signature : <code>NSResponder* nextResponder()</code><br>
     * <i>native declaration : :17</i>
     */
    public abstract NSResponder NSResponder_nextResponder();



























    /**
     * Original signature : <code>NSMenu* menu()</code><br>
     * <i>native declaration : :54</i>
     */
    public abstract NSMenu menu();










































































    /**
     * Given that the receiver is about to present an error (perhaps by just forwarding it to the next responder), return the error that should actually be presented. The default implementation of this method merely returns the passed-in error.<br>
     * You can override this method to customize the presentation of errors by examining the passed-in error and if, for example, its localized description or recovery information is unsuitably generic, returning a more specific one. When you override this method always check the NSError's domain and code to discriminate between errors whose presentation you want to customize and those you don't. For those you don't just return [super willPresentError:error]. Don't make decisions based on the NSError's localized description, recovery suggestion, or recovery options because it's usually not a good idea to try to parse localized text.<br>
     * Original signature : <code>NSError* willPresentError(NSError*)</code><br>
     * <i>from NSErrorPresentation native declaration : :236</i>
     */
    public abstract NSError willPresentError(org.rococoa.cocoa.foundation.NSError error);
}
