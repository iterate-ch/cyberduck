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

import org.rococoa.cocoa.appkit.NSTableCellView;
import ch.cyberduck.binding.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSEnumerator;
import ch.cyberduck.binding.foundation.NSIndexSet;
import ch.cyberduck.binding.foundation.NSNotification;
import org.rococoa.cocoa.foundation.NSObject;

import org.rococoa.ID;
import org.rococoa.Selector;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSPoint;
import org.rococoa.cocoa.foundation.NSRect;
import org.rococoa.cocoa.foundation.NSUInteger;

/// <i>native declaration : :69</i>

public abstract class NSTableView extends org.rococoa.cocoa.appkit.NSTableView {

    /// <i>native declaration : :60</i>
    public static final NSUInteger NSTableViewDropOn = new NSUInteger(0);
    /// <i>native declaration : :60</i>
    public static final NSUInteger NSTableViewDropAbove = new NSUInteger(1);

    public static final String NSTableViewSelectionDidChangeNotification = "NSTableViewSelectionDidChangeNotification";
    public static final String NSTableViewColumnDidMoveNotification = "NSTableViewColumnDidMoveNotification";
    public static final String NSTableViewColumnDidResizeNotification = "NSTableViewColumnDidResizeNotification";
    public static final String NSTableViewSelectionIsChangingNotification = "NSTableViewSelectionIsChangingNotification";

    public static final NSUInteger NSTableViewGridNone = new NSUInteger(0);
    public static final NSUInteger NSTableViewSolidVerticalGridLineMask = new NSUInteger(1);
    public static final NSUInteger NSTableViewSolidHorizontalGridLineMask = new NSUInteger(2);

    public static final NSUInteger NSTableViewNoColumnAutoresizing = new NSUInteger(0);
    public static final NSUInteger NSTableViewUniformColumnAutoresizingStyle = new NSUInteger(1);
    public static final NSUInteger NSTableViewSequentialColumnAutoresizingStyle = new NSUInteger(2);
    public static final NSUInteger NSTableViewReverseSequentialColumnAutoresizingStyle = new NSUInteger(3);
    public static final NSUInteger NSTableViewLastColumnOnlyAutoresizingStyle = new NSUInteger(4);
    public static final NSUInteger NSTableViewFirstColumnOnlyAutoresizingStyle = new NSUInteger(5);

    /**
     * The regular highlight style of NSTableView. On 10.5, a light blue ([NSColor alternateSelectedControlColor]) or
     * light gray color ([NSColor secondarySelectedControlColor]) is used to highlight selected rows.
     */
    public static final NSInteger NSTableViewSelectionHighlightStyleRegular = new NSInteger(0);

    /**
     * The source list style of NSTableView. On 10.5, a light blue gradient is used to highlight selected rows. Note:
     * Cells that have a drawsBackground property should have it set to NO. Otherwise, they will draw over the
     * highlighting that NSTableView does. Setting this style will have the side effect of setting the background color
     * to the "source list" background color. Additionally in NSOutlineView, the following properties are changed to get
     * the standard "source list" look: indentationPerLevel, rowHeight and intercellSpacing. After calling
     * setSelectionHighlightStyle: one can change any of the other properties as required.
     */
    public static final NSInteger NSTableViewSelectionHighlightStyleSourceList = new NSInteger(1);

    public interface DataSource {
        NSInteger numberOfRowsInTableView(NSTableView view);

        NSObject tableView_objectValueForTableColumn_row(NSTableView view, NSTableColumn tableColumn, NSInteger row);

        void tableView_setObjectValue_forTableColumn_row(NSTableView view, NSObject value, NSTableColumn tableColumn, NSInteger row);

        NSUInteger tableView_validateDrop_proposedRow_proposedDropOperation(NSTableView view, NSDraggingInfo info, NSInteger row, NSUInteger operation);

        boolean tableView_acceptDrop_row_dropOperation(NSTableView view, NSDraggingInfo draggingInfo, NSInteger row, NSUInteger operation);
    }

    public interface Delegate {
        void tableView_willDisplayCell_forTableColumn_row(NSTableView view, NSCell cell, NSTableColumn tableColumn, NSInteger row);
    }









    /**
     * Original signature : <code>NSView* cornerView()</code><br>
     * <i>native declaration : :108</i>
     */
    public abstract NSView cornerView();











    /**
     * Original signature : <code>NSColor* backgroundColor()</code><br>
     * <i>native declaration : :139</i>
     */
    public abstract NSColor backgroundColor();


    /**
     * Original signature : <code>NSColor* gridColor()</code><br>
     * <i>native declaration : :142</i>
     */
    public abstract NSColor gridColor();






    /**
     * Original signature : <code>NSArray* tableColumns()</code><br>
     * <i>native declaration : :151</i>
     */
    public abstract NSArray tableColumns();





    /**
     * Original signature : <code>NSTableColumn* tableColumnWithIdentifier(id)</code><br>
     * <i>native declaration : :158</i>
     */
    public abstract NSTableColumn tableColumnWithIdentifier(String identifier);








    /**
     * Typically, identifier is associated with a cell view that’s contained in a table’s Nib file. When this method is
     * called, the table view automatically instantiates the cell view with the specified owner, which is usually the
     * table view’s delegate. (The owner is useful in setting up outlets and target/actions from the view.) Note that a
     * cell view’s identifier must be the same as its table column’s identifier for bindings to work. If you’re using
     * bindings, it’s recommended that you use the Automatic identifier setting in Interface Builder.
     *
     * @param identifier The view identifier. Must not be nil.
     * @param owner      The owner of the NIB that may be loaded and instantiated to create a new view with the
     *                   specified identifier.
     * @return A view for the row.
     */
    public abstract NSTableCellView makeViewWithIdentifier_owner(String identifier, ID owner);









    /**
     * Original signature : <code>NSArray* sortDescriptors()</code><br>
     * <i>native declaration : :183</i>
     */
    public abstract NSArray sortDescriptors();


    /**
     * Original signature : <code>NSImage* indicatorImageInTableColumn(NSTableColumn*)</code><br>
     * <i>native declaration : :188</i>
     */
    public abstract NSImage indicatorImageInTableColumn(org.rococoa.cocoa.appkit.NSTableColumn tableColumn);


    /**
     * Original signature : <code>NSTableColumn* highlightedTableColumn()</code><br>
     * <i>native declaration : :193</i>
     */
    public abstract NSTableColumn highlightedTableColumn();




    /**
     * @param row
     * @param op  operation
     */
    public void setDropRow(NSInteger row, NSUInteger op) {
        this.setDropRow_dropOperation(row, op);
    }










    public void selectRowIndexes(NSIndexSet indexes, boolean extend) {
        this.selectRowIndexes_byExtendingSelection(indexes, extend);
    }

    /**
     * Original signature : <code>NSIndexSet* selectedColumnIndexes()</code><br>
     * <i>native declaration : :250</i>
     */
    public abstract NSIndexSet selectedColumnIndexes();

    /**
     * Original signature : <code>NSIndexSet* selectedRowIndexes()</code><br>
     * <i>native declaration : :251</i>
     */
    public abstract NSIndexSet selectedRowIndexes();













    /**
     * <i>native declaration : :313</i><br>
     * Conversion Error : NSRect
     */
    /**
     * Returns the fully prepared cell that the view will normally use for drawing or any processing. The value for the
     * cell will be correctly set, and the delegate method 'willDisplayCell:' will have be called. You can override this
     * method to do any additional setting up of the cell that is required, or call it to retrieve a cell that will have
     * its contents properly set for the particular column and row.<br> Original signature : <code>NSCell*
     * preparedCellAtColumn(NSInteger, NSInteger)</code><br>
     * <i>native declaration : :319</i>
     */
    public abstract NSCell preparedCellAtColumn_row(NSInteger column, NSInteger row);











    public void editRow(NSInteger column, NSInteger row, boolean select) {
        this.editColumn_row_withEvent_select(column, row, NSApplication.sharedApplication().currentEvent(), select);
    }




    /**
     * Deprecated in Mac OS 10.3.  You should use selectedColumnIndexes instead.<br> Original signature :
     * <code>NSEnumerator* selectedColumnEnumerator()</code><br>
     * <i>from NSDeprecated native declaration : :515</i>
     */
    public abstract NSEnumerator selectedColumnEnumerator();

    /**
     * Deprecated in Mac OS 10.3.  You should use selectedRowIndexes instead.<br> Original signature :
     * <code>NSEnumerator* selectedRowEnumerator()</code><br>
     * <i>from NSDeprecated native declaration : :517</i>
     */
    public abstract NSEnumerator selectedRowEnumerator();


}
