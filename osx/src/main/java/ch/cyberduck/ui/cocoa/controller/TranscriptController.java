package ch.cyberduck.ui.cocoa.controller;

/*
 * Copyright (c) 2002-2016 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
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
 */

import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.appkit.AppKitConstants;
import ch.cyberduck.binding.FoundationFactory;
import ch.cyberduck.binding.BundleController;
import ch.cyberduck.binding.Outlet;
import org.rococoa.cocoa.appkit.NSColor;
import org.rococoa.cocoa.appkit.NSFont;
import org.rococoa.cocoa.appkit.NSTextView;
import org.rococoa.cocoa.appkit.NSView;
import org.rococoa.cocoa.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSAttributedString;
import org.rococoa.cocoa.foundation.NSDictionary;
import org.rococoa.cocoa.foundation.NSRange;
import ch.cyberduck.core.TranscriptListener;
import ch.cyberduck.core.threading.ControllerMainAction;

import org.apache.commons.lang3.StringUtils;
import org.rococoa.cocoa.foundation.NSUInteger;

public abstract class TranscriptController extends BundleController implements TranscriptListener {

    public static final NSDictionary FIXED_WITH_FONT_RESPONSE_ATTRIBUTES = NSDictionary.CLASS.dictionaryWithObjects_forKeys(
        FoundationFactory.array(
            NSFont.CLASS.userFixedPitchFontOfSize(new CGFloat(9.0f)),
            NSColor.CLASS.disabledControlTextColor()),
        FoundationFactory.array(
            AppKitConstants.NSFontAttributeName().toString(),
            AppKitConstants.NSForegroundColorAttributeName().toString()
        )
    );
    protected static final NSDictionary FIXED_WITH_FONT_REQUEST_ATTRIBUTES = NSDictionary.CLASS.dictionaryWithObjects_forKeys(
        FoundationFactory.array(
            NSFont.CLASS.userFixedPitchFontOfSize(new CGFloat(9.0f)),
            NSColor.CLASS.controlTextColor()
        ),
        FoundationFactory.array(
            AppKitConstants.NSFontAttributeName().toString(),
            AppKitConstants.NSForegroundColorAttributeName().toString()
        )
    );
    @Outlet
    private NSView logView;
    @Outlet
    private NSTextView logTextView;

    public NSView getLogView() {
        return logView;
    }

    public void setLogView(NSView logView) {
        this.logView = logView;
    }

    public void setLogTextView(NSTextView logTextView) {
        this.logTextView = logTextView;
    }

    @Override
    protected String getBundleName() {
        return "Transcript";
    }

    public abstract boolean isOpen();

    @Override
    public void log(final Type request, final String transcript) {
        if(this.isOpen()) {
            this.invoke(new ControllerMainAction(this) {
                @Override
                public void run() {
                    switch(request) {
                        case request:
                        case requestheader:
                            write(FIXED_WITH_FONT_REQUEST_ATTRIBUTES, transcript);
                            break;
                        case response:
                        case responseheader:
                            write(FIXED_WITH_FONT_RESPONSE_ATTRIBUTES, transcript);
                            break;
                    }
                }
            });
        }
    }

    private void write(final NSDictionary font, final String transcript) {
        logTextView.textStorage().appendAttributedString(
            FoundationFactory.attributedString(transcript + "\n", font)
        );
        logTextView.scrollRangeToVisible(FoundationFactory.range(logTextView.textStorage().length(), new NSUInteger(0)));
    }

    public void clear() {
        logTextView.setString(StringUtils.EMPTY);
    }
}
