/*
 *  Copyright (c) 2008 David Kocher. All rights reserved.
 *  http://cyberduck.ch/
 *
 *  This program is free software; you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation; either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  Bug fixes, suggestions and comments should be sent to:
 *  dkocher@cyberduck.ch
 */

#import "CDOutlineView.h"

@interface CDOutlineView (Private)
+ (NSTableColumn *)_localSelectionColumn;
- (void)_scheduleAutoExpandTimerForItem:(id)object;
@end

@implementation CDOutlineView

static NSTableColumn *localSelectionColumn;

- (BOOL)acceptsFirstMouse:(NSEvent *)event
{
	return YES;
}

- (void)_scheduleAutoExpandTimerForItem:(id)object
{
	if(! [[NSUserDefaults standardUserDefaults] boolForKey:@"browser.view.autoexpand"]) {
		return;
	}
	if(NSEventTypeLeftMouseDragged == [[[NSApplication sharedApplication] currentEvent] type]) {
		if([[NSUserDefaults standardUserDefaults] boolForKey:@"browser.view.autoexpand.delay.enable"]) {
			if(nil == autoexpand_timer) {
				autoexpand_timer = [[NSTimer scheduledTimerWithTimeInterval:[[NSUserDefaults standardUserDefaults] floatForKey:@"browser.view.autoexpand.delay"]
																target:self
															  selector:@selector(_scheduleAutoExpandTimerForItemDelayed:) 
															  userInfo:[NSValue valueWithPoint:[self convertPoint:[[NSApp currentEvent] locationInWindow] fromView:nil]] 
															   repeats:NO] retain];
			}
			return;
		}
	}
	if([super respondsToSelector:@selector(_scheduleAutoExpandTimerForItem:)]) {
		[super _scheduleAutoExpandTimerForItem:object];
   		// Does not call super on < 10.5
		// [super performSelector:@selector(_scheduleAutoExpandTimerForItem:) withObject:object];
	}
}

- (void)_scheduleAutoExpandTimerForItemDelayed:(NSTimer *)sender
{
	if(NSEventTypeLeftMouseDragged == [[[NSApplication sharedApplication] currentEvent] type]) {
        NSInteger previousRow = [self rowAtPoint:[[sender userInfo] pointValue]];
		if(previousRow == [self rowAtPoint:[self convertPoint:[[NSApp currentEvent] locationInWindow] fromView:nil]]) {
			// Still dragging onto the same row; finally expand the item
			if([super respondsToSelector:@selector(_scheduleAutoExpandTimerForItem:)]) {
				[super _scheduleAutoExpandTimerForItem:[self itemAtRow:previousRow]];
        		// Does not call super on < 10.5
				// [super performSelector:@selector(_scheduleAutoExpandTimerForItem:) withObject:[self itemAtRow:previousRow]];
			}
		}
	}
	[autoexpand_timer release];
	autoexpand_timer = nil;
}

- (BOOL)shouldCollapseAutoExpandedItemsForDeposited:(BOOL)deposited
{
	return !deposited;
}

- (void)cancelOperation:(id)sender
{
	[self abortEditing];
    [[self window] makeFirstResponder:self];
}

// make return and tab only end editing, and not cause other cells to edit
// Taken from http://borkware.com/quickies/one?topic=NSTableView
- (void) textDidEndEditing: (NSNotification *) notification
{
    int textMovement = [[[notification userInfo] valueForKey:@"NSTextMovement"] intValue];
    if (textMovement == NSReturnTextMovement || textMovement == NSTabTextMovement || textMovement == NSBacktabTextMovement) {
        NSMutableDictionary *newInfo;
        newInfo = [NSMutableDictionary dictionaryWithDictionary: [notification userInfo]];
        [newInfo setObject: [NSNumber numberWithInt: NSIllegalTextMovement] forKey: @"NSTextMovement"];
        notification = [NSNotification notificationWithName: [notification name]
													 object: [notification object]
												   userInfo: newInfo];
		[super textDidEndEditing: notification];
		[[self window] makeFirstResponder:self];
    }
	else {
		[super textDidEndEditing: notification];
	}
}

// Taken from http://www.cocoadev.com/index.pl?RightClickSelectInTableView
- (NSMenu *) menuForEvent:(NSEvent *) event 
{
	NSPoint where = [self convertPoint:[event locationInWindow] fromView:nil];
	NSInteger row = [self rowAtPoint:where];
	NSObject *item = [self itemAtRow:row];
	if(row >= 0) {
		if([[self delegate] respondsToSelector:@selector(outlineView:shouldSelectItem:)]) {
			if([[self delegate] outlineView:self shouldSelectItem:item])
				[self selectRowIndexes:[NSIndexSet indexSetWithIndex:row] byExtendingSelection:[self isRowSelected:row]];
		} 
		else {
			[self selectRowIndexes:[NSIndexSet indexSetWithIndex:row] byExtendingSelection:[self isRowSelected:row]];
		}
		return [self menu];
	}
	[self deselectAll:nil];
	return [self menu];
}

// This is the Quick Look delegate method. It should return the frame for the item represented by the URL. If an 
// empty frame is returned then the panel will fade in/out instead
- (NSRect)previewPanel:(NSPanel*)panel frameForURL:(NSURL*)url
{
	NSRect frame = NSMakeRect(0, 0, 0, 0);
	NSRange visibleRows = [self rowsInRect:[self bounds]];
    NSInteger row, endRow;
	for(row = visibleRows.location, endRow = row + visibleRows.length; row <= endRow; ++row) {
		id item = [self itemAtRow:row];
		if(nil == item) {
			continue;
		}
		id path = [[self dataSource] outlineView:self
                       objectValueForTableColumn:[CDOutlineView _localSelectionColumn]
                                          byItem:item];
		if(nil == path) {
			continue;
		}
		if([[path string] isEqualToString:[url lastPathComponent]]) {
			frame           = [self rectOfRow:row];
			frame.origin    = [self convertPoint:frame.origin toView:nil];
			frame.origin    = [[self window] convertPointToScreen:frame.origin];
			frame.origin.y -= frame.size.height;
			break;
		}
	}
	return frame;
}

- (NSRect)previewPanel:(id)panel sourceFrameOnScreenForPreviewItem:(id)item
{
	if ([item respondsToSelector:@selector(previewItemURL)]) {
		return [self previewPanel:panel frameForURL:[item performSelector:@selector(previewItemURL)]];
	}
	return NSZeroRect;
}

- (void)keyDown:(NSEvent *)event
{
	NSString *str = [event charactersIgnoringModifiers];
	unichar key = [str length] ? [str characterAtIndex:0] : '\0';

	if (key == NSCarriageReturnCharacter || key == NSEnterCharacter) {
        if ([[self delegate] respondsToSelector:@selector(enterKeyPressed:)]) {
            [[self delegate] performSelector:@selector(enterKeyPressed:) withObject:self];
        }
		return;
    }
	else if (key == NSDeleteFunctionKey || key == NSDeleteCharacter || key == NSBackspaceCharacter) {
        if ([[self delegate] respondsToSelector:@selector(deleteKeyPressed:)]) {
            [[self delegate] performSelector:@selector(deleteKeyPressed:) withObject:self];
        }
		return;
	}
	else if (key == NSLeftArrowFunctionKey) {
		if([[QLPreviewPanel sharedPreviewPanel] isOpen]) {
			[[QLPreviewPanel sharedPreviewPanel] selectPreviousItem];
			return;
		}
		NSIndexSet *enumerator = [self selectedRowIndexes];
		NSUInteger index = [enumerator firstIndex];
        while(index != NSNotFound) {
			id object = [self itemAtRow:index];
			if (object && [self isExpandable:object] && [self isItemExpanded:object]) {
				[self collapseItem:object];
				enumerator = [self selectedRowIndexes];
				continue;
			}
			index = [enumerator indexGreaterThanIndex:index];
		}
		return;
	}
	else if (key == NSRightArrowFunctionKey) {
		if([[QLPreviewPanel sharedPreviewPanel] isOpen]) {
			[[QLPreviewPanel sharedPreviewPanel] selectNextItem];
			return;
		}
		NSIndexSet *enumerator = [self selectedRowIndexes];
		NSUInteger index = [enumerator firstIndex];
        while(index != NSNotFound) {
			id object = [self itemAtRow:index];
			if (object && [self isExpandable:object] && ![self isItemExpanded:object]) {
				[self expandItem:object];
				enumerator = [self selectedRowIndexes];
				continue;
			}
			index = [enumerator indexGreaterThanIndex:index];
		}
		return;
	}
	else if(key == ' ') {
        if ([[self delegate] respondsToSelector:@selector(spaceKeyPressed:)]) {
            [[[QLPreviewPanel sharedPreviewPanel] windowController] setDelegate:self];
            // Space bar invokes Quick Look
            [[self delegate] performSelector:@selector(spaceKeyPressed:) withObject:event];
        }
        return;
	}
	[super keyDown:event];
}

- (void)swipeWithEvent:(NSEvent *)event {
    if ([[self delegate] respondsToSelector:@selector(swipeWithEvent:)]) {
        [[self delegate] performSelector:@selector(swipeWithEvent:) withObject:event];
    }
    else {
        [super swipeWithEvent:event];
    }
}

+ (NSTableColumn *)_localSelectionColumn
{
	if(nil == localSelectionColumn) {
		localSelectionColumn = [[NSTableColumn alloc] initWithIdentifier:@"filename"];
	}
	return localSelectionColumn;
}

/**
 * Show the icon of the promised file type for each dragged row instead of the rendered row. The icon of the row under
 * the cursor is centered at the mouse location with other rows keeping their vertical offset. Set before the dragging
 * session begins as frames of dragging items are no longer in the coordinate system of the view in
 * draggingSession:willBeginAtPoint: and changes to a running session are animated.
 */
- (NSDraggingSession *)beginDraggingSessionWithItems:(NSArray<NSDraggingItem *> *)items event:(NSEvent *)event source:(id<NSDraggingSource>)source
{
	const NSPoint location = [self convertPoint:[event locationInWindow] fromView:nil];
	// Vertical offset of mouse location to the middle of the row under the cursor
	CGFloat offset = 0;
	for(NSDraggingItem *draggingItem in items) {
		if(NSPointInRect(location, [draggingItem draggingFrame])) {
			offset = location.y - NSMidY([draggingItem draggingFrame]);
			break;
		}
	}
	for(NSDraggingItem *draggingItem in items) {
		if(![[draggingItem item] isKindOfClass:[NSFilePromiseProvider class]]) {
			continue;
		}
		NSString *fileType = [(NSFilePromiseProvider *)[draggingItem item] fileType];
		// Accepts uniform type identifier. Not using iconForContentType: to avoid linking UniformTypeIdentifiers
		NSImage *icon = [[NSWorkspace sharedWorkspace] iconForFileType:fileType];
		const NSRect row = [draggingItem draggingFrame];
		[draggingItem setDraggingFrame:NSMakeRect(location.x - 16, NSMidY(row) + offset - 16, 32, 32) contents:icon];
	}
	return [super beginDraggingSessionWithItems:items event:event source:source];
}

@end
