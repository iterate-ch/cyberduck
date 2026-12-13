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

import org.rococoa.cocoa.appkit.NSResponder;
import ch.cyberduck.binding.foundation.NSArray;
import ch.cyberduck.binding.foundation.NSDate;
import ch.cyberduck.binding.foundation.NSDictionary;
import ch.cyberduck.binding.foundation.NSNotification;
import org.rococoa.cocoa.foundation.NSObject;
import ch.cyberduck.binding.foundation.NSURL;

import org.rococoa.Foundation;
import org.rococoa.ID;
import org.rococoa.ObjCClass;
import org.rococoa.Rococoa;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.foundation.NSInteger;
import org.rococoa.cocoa.foundation.NSPoint;
import org.rococoa.cocoa.foundation.NSRect;
import org.rococoa.cocoa.foundation.NSSize;
import org.rococoa.cocoa.foundation.NSUInteger;

/// <i>native declaration : :119</i>
public abstract class NSWindow extends org.rococoa.cocoa.appkit.NSWindow {
    public static final _Class CLASS = org.rococoa.Rococoa.createClass("NSWindow", _Class.class);

    /**
     * used with NSRunLoop's performSelector:target:argument:order:modes:<br>
     * <i>native declaration : line 55</i>
     */
    public static final int NSDisplayWindowRunLoopOrdering = 600000;
    /**
     * used with NSRunLoop's performSelector:target:argument:order:modes:<br>
     * <i>native declaration : line 56</i>
     */
    public static final int NSResetCursorRectsRunLoopOrdering = 700000;
    /**
     * Window contents may not be read by another process<br>
     * <i>native declaration : line 62</i>
     */
    public static final int NSWindowSharingNone = 0;
    /**
     * Window contents may be read but not modified by another process<br>
     * <i>native declaration : line 63</i>
     */
    public static final int NSWindowSharingReadOnly = 1;
    /**
     * Window contents may be read or modified by another process<br>
     * <i>native declaration : line 64</i>
     */
    public static final int NSWindowSharingReadWrite = 2;
    /**
     * System determines if window backing store is in VRAM or main memory<br>
     * <i>native declaration : line 70</i>
     */
    public static final int NSWindowBackingLocationDefault = 0;
    /**
     * Window backing store is in VRAM<br>
     * <i>native declaration : line 71</i>
     */
    public static final int NSWindowBackingLocationVideoMemory = 1;
    /**
     * Window backing store is in main memory<br>
     * <i>native declaration : line 72</i>
     */
    public static final int NSWindowBackingLocationMainMemory = 2;
    /// <i>native declaration : line 78</i>
    public static final int NSWindowCollectionBehaviorDefault = 0;
    /// <i>native declaration : line 79</i>
    public static final int NSWindowCollectionBehaviorCanJoinAllSpaces = 1 << 0;
    /// <i>native declaration : line 80</i>
    public static final int NSWindowCollectionBehaviorMoveToActiveSpace = 1 << 1;
    /**
     * You may specify at most one of NSWindowCollectionBehaviorManaged, NSWindowCollectionBehaviorTransient, or
     * NSWindowCollectionBehaviorStationary.  If unspecified, the window gets the default behavior determined by its
     * window level<br> participates in spaces, expos\u00e9.  Default behavior if windowLevel ==
     * NSNormalWindowLevel<br>
     * <i>native declaration : line 86</i>
     */
    public static final int NSWindowCollectionBehaviorManaged = 1 << 2;
    /**
     * You may specify at most one of NSWindowCollectionBehaviorManaged, NSWindowCollectionBehaviorTransient, or
     * NSWindowCollectionBehaviorStationary.  If unspecified, the window gets the default behavior determined by its
     * window level<br> floats in spaces, hidden by expos\u00e9.  Default behavior if windowLevel !=
     * NSNormalWindowLevel<br>
     * <i>native declaration : line 87</i>
     */
    public static final int NSWindowCollectionBehaviorTransient = 1 << 3;
    /**
     * You may specify at most one of NSWindowCollectionBehaviorManaged, NSWindowCollectionBehaviorTransient, or
     * NSWindowCollectionBehaviorStationary.  If unspecified, the window gets the default behavior determined by its
     * window level<br> unaffected by expos\u00e9.  Stays visible and stationary, like desktop window<br>
     * <i>native declaration : line 88</i>
     */
    public static final int NSWindowCollectionBehaviorStationary = 1 << 4;
    /**
     * You may specify at most one of NSWindowCollectionBehaviorParticipatesInCycle or
     * NSWindowCollectionBehaviorIgnoresCycle.  If unspecified, the window gets the default behavior determined by its
     * window level<br> default behavior if windowLevel == NSNormalWindowLevel<br>
     * <i>native declaration : line 93</i>
     */
    public static final int NSWindowCollectionBehaviorParticipatesInCycle = 1 << 5;
    /**
     * You may specify at most one of NSWindowCollectionBehaviorParticipatesInCycle or
     * NSWindowCollectionBehaviorIgnoresCycle.  If unspecified, the window gets the default behavior determined by its
     * window level<br> default behavior if windowLevel != NSNormalWindowLevel<br>
     * <i>native declaration : line 94</i>
     */
    public static final int NSWindowCollectionBehaviorIgnoresCycle = 1 << 6;

    /**
     * If set, at least part of the window is visible; if not set, the entire window is occluded.
     * A window that has a nonrectangular shape can be entirely occluded onscreen, but if its bounding
     * box falls into a visible region, the window is considered to be visible. Note that a completely
     * transparent window may also be considered visible.
     *
     * @since macOS 10.9+
     */
    public static final int NSWindowOcclusionStateVisible = 1 << 1;

    /// enum values
    public interface NSWindowStyleMask {
        int NSWindowStyleMaskBorderless = 0;
        int NSWindowStyleMaskTitled = 1 << 0;
        int NSWindowStyleMaskClosable = 1 << 1;
        int NSWindowStyleMaskMiniaturizable = 1 << 2;
        int NSWindowStyleMaskResizable = 1 << 3;
        /**
         * @deprecated
         */
        int NSWindowStyleMaskTexturedBackground = 1 << 8;
        /**
         * Specifies a window whose titlebar and toolbar have a unified look - that is, a continuous background. Under
         * the titlebar and toolbar a horizontal separator line will appear.
         */
        int NSWindowStyleMaskUnifiedTitleAndToolbar = 1 << 12;
        /**
         * When present, the window will appear full screen. This mask is automatically toggled when \c -toggleFullScreen: is called.
         */
        int NSWindowStyleMaskFullScreen = 1 << 14;
        /**
         * If set, the \c contentView will consume the full size of the window; it can be combined with other window style masks,
         * but is only respected for windows with a titlebar. Utilizing this mask opts-in to layer-backing. Utilize
         * the \c contentLayoutRect or auto-layout \c contentLayoutGuide to layout views underneath the titlebar/toolbar area.
         */
        int NSWindowStyleMaskFullSizeContentView = 1 << 15;
        /**
         * Only applicable for \c NSPanel (or a subclass thereof).
         */
        int NSWindowStyleMaskUtilityWindow = 1 << 4;
        /**
         * Only applicable for \c NSPanel (or a subclass thereof).
         */
        int NSWindowStyleMaskDocModalWindow = 1 << 6;
        /**
         * Specifies that a panel that does not activate the owning application. Only applicable for \c NSPanel (or a subclass thereof).
         */
        int NSWindowStyleMaskNonactivatingPanel = 1 << 7;
        /**
         * Specifies a heads up display panel.  Only applicable for \c NSPanel (or a subclass thereof).
         */
        int NSWindowStyleMaskHUDWindow = 1 << 13;
    }

    /// enum values
    public interface NSWindowLevel {
        /**
         * The default level for NSWindow objects.
         */
        int NSNormalWindowLevel = 0;
        /**
         * Represents the level at which a floating window is positioned
         */
        int NSFloatingWindowLevel = 3;
        int NSSubmenuWindowLevel = NSFloatingWindowLevel;
        int NSTornOffMenuWindowLevel = NSFloatingWindowLevel;
        /**
         * Reserved for the application’s main menu.
         */
        int NSMainMenuWindowLevel = 24;
        /**
         * The level for a status window.
         */
        int NSStatusWindowLevel = 25;
        /**
         * The level for a modal panel.
         */
        int NSModalPanelWindowLevel = 8;
        /**
         * The level for a pop-up menu.
         */
        int NSPopUpMenuWindowLevel = 101;
        int NSScreenSaverWindowLevel = 1000;
    }

    /// enum values
    public interface NSWindowCollectionBehavior {
        /**
         * The window appears in only one space at a time.
         */
        int NSWindowCollectionBehaviorDefault = 0;
        /**
         * The window can appear in all spaces.
         */
        int NSWindowCollectionBehaviorCanJoinAllSpaces = 1 << 0;
        /**
         * When the window becomes active, move it to the active space instead of switching spaces.
         */
        int NSWindowCollectionBehaviorMoveToActiveSpace = 1 << 1;
        /**
         * The window participates in Mission Control and Spaces.
         */
        int NSWindowCollectionBehaviorManaged = 1 << 2;
        /**
         * The window floats in Spaces and hides in Mission Control.
         */
        int NSWindowCollectionBehaviorTransient = 1 << 3;
        /**
         * Mission Control doesn’t affect the window, so it stays visible and stationary, like the desktop window.
         */
        int NSWindowCollectionBehaviorStationary = 1 << 4;
        /**
         * The window participates in the window cycle for use with the Cycle Through Windows menu item.
         */
        int NSWindowCollectionBehaviorParticipatesInCycle = 1 << 5;
        /**
         * The window isn’t part of the window cycle for use with the Cycle Through Windows menu item.
         */
        int NSWindowCollectionBehaviorIgnoresCycle = 1 << 6;
        /**
         * The window can enter full-screen mode.
         */
        int NSWindowCollectionBehaviorFullScreenPrimary = 1 << 7;
        /**
         * The window displays on the same space as the full screen window.
         */
        int NSWindowCollectionBehaviorFullScreenAuxiliary = 1 << 8;
        /**
         * The window doesn’t support full-screen mode.
         */
        int NSWindowCollectionBehaviorFullScreenNone = 1 << 9;
        /**
         * @since macOS 10.11
         */
        int NSWindowCollectionBehaviorFullScreenAllowsTiling = 1 << 11;
        /**
         * @since macOS 10.11
         */
        int NSWindowCollectionBehaviorFullScreenDisallowsTiling = 1 << 12;
        /**
         * The behavior marking this window as primary for both Stage Manager and full screen.
         *
         * @since macOS 13.0
         */
        int NSWindowCollectionBehaviorPrimary = 1 << 16;
        /**
         * @since macOS 13.0
         * The behavior marking this window as auxiliary for both Stage Manager and full screen.
         */
        int NSWindowCollectionBehaviorAuxiliary = 1 << 17;
        /**
         * @since macOS 13.0
         * The behavior marking this window as one that can join all apps for both Stage Manager and full screen.
         */
        int NSWindowCollectionBehaviorCanJoinAllApplications = 1 << 18;
    }

    /// enum values
    public interface NSSelectionDirection {
        int NSDirectSelection = 0;
        int NSSelectingNext = 1;
        int NSSelectingPrevious = 2;
    }

    /// enum values
    public interface NSWindowButton {
        int NSWindowCloseButton = 0;
        int NSWindowMiniaturizeButton = 1;
        int NSWindowZoomButton = 2;
        int NSWindowToolbarButton = 3;
        int NSWindowDocumentIconButton = 4;
    }

    /// enum values
    public interface NSWindowToolbarStyle {
        // The default value. The style will be determined by the window's given configuration
        int NSWindowToolbarStyleAutomatic = 0;
        // The toolbar will appear below the window title
        int NSWindowToolbarStyleExpanded = 1;
        // The toolbar will appear below the window title and the items in the toolbar will attempt to have equal widths when possible
        int NSWindowToolbarStylePreference = 2;
        // The window title will appear inline with the toolbar when visible
        int NSWindowToolbarStyleUnified = 3;
        // Same as NSWindowToolbarStyleUnified, but with reduced margins in the toolbar allowing more focus to be on the contents of the window
        int NSWindowToolbarStyleUnifiedCompact = 4;
    }

    /// enum values
    public interface NSTitlebarSeparatorStyle {
        int NSTitlebarSeparatorStyleAutomatic = 0;
        int NSTitlebarSeparatorStyleNone = 1;
        int NSTitlebarSeparatorStyleLine = 2;
        int NSTitlebarSeparatorStyleShadow = 3;
    }

    public interface _Class extends org.rococoa.cocoa.appkit.NSWindow._Class {






        /**
         * Original signature : <code>NSButton* standardWindowButton(NSWindowButton, NSUInteger)</code><br>
         * <i>native declaration : :513</i>
         */
        NSButton standardWindowButton_forStyleMask(org.rococoa.cocoa.foundation.NSUInteger b, org.rococoa.cocoa.foundation.NSUInteger styleMask);


    }

    public static void setAllowsAutomaticWindowTabbing(boolean automatic) {
        if(Rococoa.cast(CLASS, NSObject.class).respondsToSelector(
                Foundation.selector("setAllowsAutomaticWindowTabbing:"))) {
            CLASS.setAllowsAutomaticWindowTabbing(automatic);
        }
    }

    public interface Delegate {
        /**
         * Tells the delegate that the user has attempted to close a window or the window has received a performClose:
         * message. This method is optional.
         * <p/>
         * This method may not always be called during window closing. Specifically, this method is not called when a
         * user quits an application. You can find additional information on application termination in Graceful
         * Application Termination.
         *
         * @param sender
         * @return
         */
        boolean windowShouldClose(NSWindow sender);

        /**
         * Tells the delegate that the user has attempted to close a window or the window has received a performClose:
         * message. This method is optional.
         * <p/>
         * You can retrieve the NSWindow object in question by sending object to notification.
         *
         * @param notification
         */
        void windowWillClose(NSNotification notification);

        /**
         * Notifies the delegate that the window is about to open a sheet.
         *
         * @param notification
         */
        void windowWillBeginSheet(NSNotification notification);

        /**
         * Informs the delegate that the window has become the key window. This method is optional.
         * <p/>
         * You can retrieve the window object in question by sending object to notification.
         *
         * @param notification
         */
        void windowDidBecomeKey(NSNotification notification);

        void windowDidBecomeMain(NSNotification notification);

        /**
         * Informs the delegate that the window has resigned key window status. This method is optional.
         * <p/>
         * You can retrieve the window object in question by sending object to notification.
         *
         * @param notification
         */
        void windowDidResignKey(NSNotification notification);

        void windowDidResignMain(NSNotification notification);
    }

    /**
     * <i>native declaration : :223</i><br>
     * Conversion Error : NSRect
     */
    public static CGFloat minFrameWidthWithTitle_styleMask(String aTitle, org.rococoa.cocoa.foundation.NSUInteger aStyle) {
        return CLASS.minFrameWidthWithTitle_styleMask(aTitle, aStyle);
    }

    /**
     * Original signature : <code>+(CGFloat)minFrameWidthWithTitle:(NSString*) styleMask:(NSUInteger)</code><br>
     * <i>native declaration : line 248</i>
     */
    public static NSRect contentRectForFrameRect_styleMask(NSRect windowFrame, NSUInteger windowStyle) {
        return CLASS.contentRectForFrameRect_styleMask(windowFrame, windowStyle);
    }

    /**
     * <i>native declaration : :224</i><br>
     * Conversion Error : NSRect
     */
    public static NSRect frameRectForContentRect_styleMask(NSRect cRect, NSUInteger aStyle) {
        return CLASS.frameRectForContentRect_styleMask(cRect, aStyle);
    }







    /**
     * Original signature : <code>NSURL* representedURL()</code><br>
     * <i>native declaration : :238</i>
     */
    public abstract NSURL representedURL();







    /**
     * Original signature : <code>id contentView()</code><br>
     * <i>native declaration : :246</i>
     */
    public abstract NSView contentView();






    /**
     * Original signature : <code>NSText* fieldEditor(BOOL, id)</code><br>
     * <i>native declaration : :251</i>
     */
    public abstract NSText fieldEditor_forObject(boolean createFlag, org.rococoa.ID object);






















    /**
     * Original signature : <code>NSResponder* firstResponder()</code><br>
     * <i>native declaration : :306</i>
     */
    public abstract NSResponder firstResponder();











    /**
     * Original signature : <code>NSColor* backgroundColor()</code><br>
     * <i>native declaration : :320</i>
     */
    public abstract NSColor backgroundColor();


















    /**
     * Original signature : <code>NSImage* miniwindowImage()</code><br>
     * <i>native declaration : :352</i>
     */
    public abstract NSImage miniwindowImage();


    /**
     * Original signature : <code>NSDockTile* dockTile()</code><br>
     * <i>native declaration : :356</i>
     */
    public abstract NSDockTile dockTile();























































    /**
     * -setCanBeVisibleOnAllSpaces: controls whether a window can be visible on all spaces (YES) or is associated with
     * one space at a time (NO).  The default setting is NO.<br> Original signature : <code>BOOL
     * canBeVisibleOnAllSpaces()</code><br>
     * <i>native declaration : :462</i>
     */
    public abstract boolean canBeVisibleOnAllSpaces();

    /**
     * Original signature : <code>void setCanBeVisibleOnAllSpaces(BOOL)</code><br>
     * <i>native declaration : :463</i>
     */
    public abstract void setCanBeVisibleOnAllSpaces(boolean flag);















    /**
     * Original signature : <code>NSEvent* nextEventMatchingMask(NSUInteger)</code><br>
     * <i>native declaration : :490</i>
     */
    public abstract NSEvent nextEventMatchingMask(long mask);

    /**
     * Original signature : <code>NSEvent* nextEventMatchingMask(NSUInteger, NSDate*, NSString*, BOOL)</code><br>
     * <i>native declaration : :491</i>
     */
    public abstract NSEvent nextEventMatchingMask_untilDate_inMode_dequeue(long mask, org.rococoa.cocoa.foundation.NSDate expiration, String mode, boolean deqFlag);



    /**
     * Original signature : <code>NSEvent* currentEvent()</code><br>
     * <i>native declaration : :494</i>
     */
    public abstract NSEvent currentEvent();





    /**
     * Original signature : <code>NSDictionary* deviceDescription()</code><br>
     * <i>native declaration : :501</i>
     */
    public abstract NSDictionary deviceDescription();






    /**
     * Original signature : <code>NSWindow* attachedSheet()</code><br>
     * <i>native declaration : :510</i>
     */
    public abstract NSWindow attachedSheet();


    /**
     * Original signature : <code>NSButton* standardWindowButton(NSWindowButton)</code><br>
     * <i>native declaration : :514</i>
     */
    public abstract NSButton standardWindowButton(org.rococoa.cocoa.foundation.NSUInteger b);

    /**
     * Original signature : <code>NSArray* childWindows()</code><br>
     * <i>native declaration : :520</i>
     */
    public abstract NSArray childWindows();

    /**
     * Original signature : <code>NSWindow* parentWindow()</code><br>
     * <i>native declaration : :522</i>
     */
    public abstract NSWindow parentWindow();





    /**
     * Original signature : <code>NSView* initialFirstResponder()</code><br>
     * <i>from NSKeyboardUI native declaration : :540</i>
     */
    public abstract NSView initialFirstResponder();







    /**
     * Original signature : <code>NSButtonCell* defaultButtonCell()</code><br>
     * <i>from NSKeyboardUI native declaration : :547</i>
     */
    public abstract NSButtonCell defaultButtonCell();








    /**
     * Original signature : <code>NSToolbar* toolbar()</code><br>
     * <i>from NSToolbarSupport native declaration : :559</i>
     */
    public abstract NSToolbar toolbar();






    public static final String WindowDidBecomeKeyNotification = "NSWindowDidBecomeKeyNotification";
    public static final String WindowDidBecomeMainNotification = "NSWindowDidBecomeMainNotification";
    public static final String WindowDidChangeScreenNotification = "NSWindowDidChangeScreenNotification";
    public static final String WindowDidChangeScreenProfileNotification = "NSWindowDidChangeScreenProfileNotification";
    public static final String WindowDidDeminiaturizeNotification = "NSWindowDidDeminiaturizeNotification";
    public static final String WindowDidEndSheetNotification = "NSWindowDidEndSheetNotification";
    public static final String WindowDidExposeNotification = "NSWindowDidExposeNotification";
    public static final String WindowDidMiniaturizeNotification = "NSWindowDidMiniaturizeNotification";
    public static final String WindowDidMoveNotification = "NSWindowDidMoveNotification";
    public static final String WindowDidResignKeyNotification = "NSWindowDidResignKeyNotification";
    public static final String WindowDidResignMainNotification = "NSWindowDidResignMainNotification";
    public static final String WindowDidResizeNotification = "NSWindowDidResizeNotification";
    public static final String WindowDidUpdateNotification = "NSWindowDidUpdateNotification";
    public static final String WindowWillBeginSheetNotification = "NSWindowWillBeginSheetNotification";
    public static final String WindowWillCloseNotification = "NSWindowWillCloseNotification";
    public static final String WindowWillMiniaturizeNotification = "NSWindowWillMiniaturizeNotification";
    public static final String WindowWillMoveNotification = "NSWindowWillMoveNotification";
    /**
     * A notification that the window object’s occlusion state changed.
     */
    public static final String WindowDidChangeOcclusionStateNotification = "NSWindowDidChangeOcclusionStateNotification";






}
