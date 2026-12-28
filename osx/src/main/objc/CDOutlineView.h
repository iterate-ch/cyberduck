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

#import <AppKit/AppKit.h>
#import <Quartz/Quartz.h>

@interface CDOutlineView : NSOutlineView {

@private
	NSTimer *autoexpand_timer;
}

@end

@interface NSObject (CDOutlineViewDelegate)
/**
 * Delay in seconds before spring-loading item while dragging. Zero for system default or negative value to disable.
 */
- (CGFloat)outlineView:(NSOutlineView *)outlineView autoExpandDelayForItem:(id)item;
@end

@interface NSObject (CDOutlineViewDataSource)
/**
 * Sent when a dragging session exits the view or the drop concludes
 */
- (void)outlineViewDraggingDestinationEnded:(NSOutlineView *)outlineView;
@end
