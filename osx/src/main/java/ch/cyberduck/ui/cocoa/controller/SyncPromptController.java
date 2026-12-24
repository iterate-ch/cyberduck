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

import ch.cyberduck.binding.WindowController;
import ch.cyberduck.core.pool.SessionPool;
import ch.cyberduck.core.transfer.SyncTransfer;
import ch.cyberduck.ui.cocoa.datasource.SyncPromptDataSource;

import org.apache.commons.lang3.StringUtils;
import org.rococoa.Rococoa;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.appkit.NSCell;
import org.rococoa.cocoa.appkit.NSOutlineView;
import org.rococoa.cocoa.appkit.NSTableColumn;
import org.rococoa.cocoa.appkit.NSTableColumnResizingOptions;
import org.rococoa.cocoa.appkit.NSTextAlignment;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSUInteger;

public class SyncPromptController extends TransferPromptController {

    private final TableColumnFactory tableColumnsFactory
            = new TableColumnFactory();

    public SyncPromptController(final WindowController parent, final SyncTransfer transfer,
                                final SessionPool source, final SessionPool destination) {
        super(parent, transfer);
        browserModel = new SyncPromptDataSource(this, source, destination, transfer, cache);
    }

    @Override
    public void setBrowserView(NSOutlineView view) {
        super.setBrowserView(view);
        {
            NSTableColumn c = tableColumnsFactory.create(SyncPromptDataSource.Column.sync.name());
            c.headerCell().setStringValue(StringUtils.EMPTY);
            c.setMinWidth(new CGFloat(20f));
            c.setWidth(new CGFloat(20f));
            c.setMaxWidth(new CGFloat(20f));
            c.setResizingMask(new NSUInteger(NSTableColumnResizingOptions.NSTableColumnAutoresizingMask));
            c.setEditable(false);
            c.setDataCell(imageCellPrototype.id());
            Rococoa.cast(c.dataCell(), NSCell.class).setAlignment(new NSInteger(NSTextAlignment.NSTextAlignmentCenter));
            view.addTableColumn(c);
        }
        {
            NSTableColumn c = tableColumnsFactory.create(SyncPromptDataSource.Column.create.name());
            c.headerCell().setStringValue(StringUtils.EMPTY);
            c.setMinWidth(new CGFloat(20f));
            c.setWidth(new CGFloat(20f));
            c.setMaxWidth(new CGFloat(20f));
            c.setResizingMask(new NSUInteger(NSTableColumnResizingOptions.NSTableColumnAutoresizingMask));
            c.setEditable(false);
            c.setDataCell(imageCellPrototype.id());
            Rococoa.cast(c.dataCell(), NSCell.class).setAlignment(new NSInteger(NSTextAlignment.NSTextAlignmentCenter));
            view.addTableColumn(c);
        }
        view.sizeToFit();
    }
}