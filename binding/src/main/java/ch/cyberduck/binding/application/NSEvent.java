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

import ch.cyberduck.binding.foundation.NSArray;
import org.rococoa.cocoa.foundation.NSObject;

import org.rococoa.ObjCClass;
import org.rococoa.cocoa.CGFloat;
import org.rococoa.cocoa.foundation.NSPoint;

public abstract class NSEvent extends org.rococoa.cocoa.appkit.NSEvent {

    /// <i>native declaration : :12</i>
    public static final int NSLeftMouseDown = 1;
    /// <i>native declaration : :13</i>
    public static final int NSLeftMouseUp = 2;
    /// <i>native declaration : :14</i>
    public static final int NSRightMouseDown = 3;
    /// <i>native declaration : :15</i>
    public static final int NSRightMouseUp = 4;
    /// <i>native declaration : :16</i>
    public static final int NSMouseMoved = 5;
    /// <i>native declaration : :17</i>
    public static final int NSLeftMouseDragged = 6;
    /// <i>native declaration : :18</i>
    public static final int NSRightMouseDragged = 7;
    /// <i>native declaration : :19</i>
    public static final int NSMouseEntered = 8;
    /// <i>native declaration : :20</i>
    public static final int NSMouseExited = 9;
    /// <i>native declaration : :21</i>
    public static final int NSKeyDown = 10;
    /// <i>native declaration : :22</i>
    public static final int NSKeyUp = 11;
    /// <i>native declaration : :23</i>
    public static final int NSFlagsChanged = 12;
    /// <i>native declaration : :24</i>
    public static final int NSAppKitDefined = 13;
    /// <i>native declaration : :25</i>
    public static final int NSSystemDefined = 14;
    /// <i>native declaration : :26</i>
    public static final int NSApplicationDefined = 15;
    /// <i>native declaration : :27</i>
    public static final int NSPeriodic = 16;
    /// <i>native declaration : :28</i>
    public static final int NSCursorUpdate = 17;
    /// <i>native declaration : :29</i>
    public static final int NSScrollWheel = 22;
    /// <i>native declaration : :31</i>
    public static final int NSTabletPoint = 23;
    /// <i>native declaration : :32</i>
    public static final int NSTabletProximity = 24;
    /// <i>native declaration : :34</i>
    public static final int NSOtherMouseDown = 25;
    /// <i>native declaration : :35</i>
    public static final int NSOtherMouseUp = 26;
    /// <i>native declaration : :36</i>
    public static final int NSOtherMouseDragged = 27;
    /// <i>native declaration : :41</i>
    public static final int NSLeftMouseDownMask = 1 << NSLeftMouseDown;
    /// <i>native declaration : :42</i>
    public static final int NSLeftMouseUpMask = 1 << NSLeftMouseUp;
    /// <i>native declaration : :43</i>
    public static final int NSRightMouseDownMask = 1 << NSRightMouseDown;
    /// <i>native declaration : :44</i>
    public static final int NSRightMouseUpMask = 1 << NSRightMouseUp;
    /// <i>native declaration : :45</i>
    public static final int NSMouseMovedMask = 1 << NSMouseMoved;
    /// <i>native declaration : :46</i>
    public static final int NSLeftMouseDraggedMask = 1 << NSLeftMouseDragged;
    /// <i>native declaration : :47</i>
    public static final int NSRightMouseDraggedMask = 1 << NSRightMouseDragged;
    /// <i>native declaration : :48</i>
    public static final int NSMouseEnteredMask = 1 << NSMouseEntered;
    /// <i>native declaration : :49</i>
    public static final int NSMouseExitedMask = 1 << NSMouseExited;
    /// <i>native declaration : :50</i>
    public static final int NSKeyDownMask = 1 << NSKeyDown;
    /// <i>native declaration : :51</i>
    public static final int NSKeyUpMask = 1 << NSKeyUp;
    /// <i>native declaration : :52</i>
    public static final int NSFlagsChangedMask = 1 << NSFlagsChanged;
    /// <i>native declaration : :53</i>
    public static final int NSAppKitDefinedMask = 1 << NSAppKitDefined;
    /// <i>native declaration : :54</i>
    public static final int NSSystemDefinedMask = 1 << NSSystemDefined;
    /// <i>native declaration : :55</i>
    public static final int NSApplicationDefinedMask = 1 << NSApplicationDefined;
    /// <i>native declaration : :56</i>
    public static final int NSPeriodicMask = 1 << NSPeriodic;
    /// <i>native declaration : :57</i>
    public static final int NSCursorUpdateMask = 1 << NSCursorUpdate;
    /// <i>native declaration : :58</i>
    public static final int NSScrollWheelMask = 1 << NSScrollWheel;
    /// <i>native declaration : :60</i>
    public static final int NSTabletPointMask = 1 << NSTabletPoint;
    /// <i>native declaration : :61</i>
    public static final int NSTabletProximityMask = 1 << NSTabletProximity;
    /// <i>native declaration : :63</i>
    public static final int NSOtherMouseDownMask = 1 << NSOtherMouseDown;
    /// <i>native declaration : :64</i>
    public static final int NSOtherMouseUpMask = 1 << NSOtherMouseUp;
    /// <i>native declaration : :65</i>
    public static final int NSOtherMouseDraggedMask = 1 << NSOtherMouseDragged;
    /// Failed to infer type of NSUIntegerMax
    /// Failed to infer type of NX_TABLET_POINTER_UNKNOWN
    /// Failed to infer type of NX_TABLET_POINTER_PEN
    /// Failed to infer type of NX_TABLET_POINTER_CURSOR
    /// Failed to infer type of NX_TABLET_POINTER_ERASER
    /// Failed to infer type of NX_TABLET_BUTTON_PENTIPMASK
    /// Failed to infer type of NX_TABLET_BUTTON_PENLOWERSIDEMASK
    /// Failed to infer type of NX_TABLET_BUTTON_PENUPPERSIDEMASK
    /// <i>native declaration : :313</i>
    public static final int NSUpArrowFunctionKey = 63232;
    /// <i>native declaration : :314</i>
    public static final int NSDownArrowFunctionKey = 63233;
    /// <i>native declaration : :315</i>
    public static final int NSLeftArrowFunctionKey = 63234;
    /// <i>native declaration : :316</i>
    public static final int NSRightArrowFunctionKey = 63235;
    /// <i>native declaration : :317</i>
    public static final int NSF1FunctionKey = 63236;
    /// <i>native declaration : :318</i>
    public static final int NSF2FunctionKey = 63237;
    /// <i>native declaration : :319</i>
    public static final int NSF3FunctionKey = 63238;
    /// <i>native declaration : :320</i>
    public static final int NSF4FunctionKey = 63239;
    /// <i>native declaration : :321</i>
    public static final int NSF5FunctionKey = 63240;
    /// <i>native declaration : :322</i>
    public static final int NSF6FunctionKey = 63241;
    /// <i>native declaration : :323</i>
    public static final int NSF7FunctionKey = 63242;
    /// <i>native declaration : :324</i>
    public static final int NSF8FunctionKey = 63243;
    /// <i>native declaration : :325</i>
    public static final int NSF9FunctionKey = 63244;
    /// <i>native declaration : :326</i>
    public static final int NSF10FunctionKey = 63245;
    /// <i>native declaration : :327</i>
    public static final int NSF11FunctionKey = 63246;
    /// <i>native declaration : :328</i>
    public static final int NSF12FunctionKey = 63247;
    /// <i>native declaration : :329</i>
    public static final int NSF13FunctionKey = 63248;
    /// <i>native declaration : :330</i>
    public static final int NSF14FunctionKey = 63249;
    /// <i>native declaration : :331</i>
    public static final int NSF15FunctionKey = 63250;
    /// <i>native declaration : :332</i>
    public static final int NSF16FunctionKey = 63251;
    /// <i>native declaration : :333</i>
    public static final int NSF17FunctionKey = 63252;
    /// <i>native declaration : :334</i>
    public static final int NSF18FunctionKey = 63253;
    /// <i>native declaration : :335</i>
    public static final int NSF19FunctionKey = 63254;
    /// <i>native declaration : :336</i>
    public static final int NSF20FunctionKey = 63255;
    /// <i>native declaration : :337</i>
    public static final int NSF21FunctionKey = 63256;
    /// <i>native declaration : :338</i>
    public static final int NSF22FunctionKey = 63257;
    /// <i>native declaration : :339</i>
    public static final int NSF23FunctionKey = 63258;
    /// <i>native declaration : :340</i>
    public static final int NSF24FunctionKey = 63259;
    /// <i>native declaration : :341</i>
    public static final int NSF25FunctionKey = 63260;
    /// <i>native declaration : :342</i>
    public static final int NSF26FunctionKey = 63261;
    /// <i>native declaration : :343</i>
    public static final int NSF27FunctionKey = 63262;
    /// <i>native declaration : :344</i>
    public static final int NSF28FunctionKey = 63263;
    /// <i>native declaration : :345</i>
    public static final int NSF29FunctionKey = 63264;
    /// <i>native declaration : :346</i>
    public static final int NSF30FunctionKey = 63265;
    /// <i>native declaration : :347</i>
    public static final int NSF31FunctionKey = 63266;
    /// <i>native declaration : :348</i>
    public static final int NSF32FunctionKey = 63267;
    /// <i>native declaration : :349</i>
    public static final int NSF33FunctionKey = 63268;
    /// <i>native declaration : :350</i>
    public static final int NSF34FunctionKey = 63269;
    /// <i>native declaration : :351</i>
    public static final int NSF35FunctionKey = 63270;
    /// <i>native declaration : :352</i>
    public static final int NSInsertFunctionKey = 63271;
    /// <i>native declaration : :353</i>
    public static final int NSDeleteFunctionKey = 63272;
    /// <i>native declaration : :354</i>
    public static final int NSHomeFunctionKey = 63273;
    /// <i>native declaration : :355</i>
    public static final int NSBeginFunctionKey = 63274;
    /// <i>native declaration : :356</i>
    public static final int NSEndFunctionKey = 63275;
    /// <i>native declaration : :357</i>
    public static final int NSPageUpFunctionKey = 63276;
    /// <i>native declaration : :358</i>
    public static final int NSPageDownFunctionKey = 63277;
    /// <i>native declaration : :359</i>
    public static final int NSPrintScreenFunctionKey = 63278;
    /// <i>native declaration : :360</i>
    public static final int NSScrollLockFunctionKey = 63279;
    /// <i>native declaration : :361</i>
    public static final int NSPauseFunctionKey = 63280;
    /// <i>native declaration : :362</i>
    public static final int NSSysReqFunctionKey = 63281;
    /// <i>native declaration : :363</i>
    public static final int NSBreakFunctionKey = 63282;
    /// <i>native declaration : :364</i>
    public static final int NSResetFunctionKey = 63283;
    /// <i>native declaration : :365</i>
    public static final int NSStopFunctionKey = 63284;
    /// <i>native declaration : :366</i>
    public static final int NSMenuFunctionKey = 63285;
    /// <i>native declaration : :367</i>
    public static final int NSUserFunctionKey = 63286;
    /// <i>native declaration : :368</i>
    public static final int NSSystemFunctionKey = 63287;
    /// <i>native declaration : :369</i>
    public static final int NSPrintFunctionKey = 63288;
    /// <i>native declaration : :370</i>
    public static final int NSClearLineFunctionKey = 63289;
    /// <i>native declaration : :371</i>
    public static final int NSClearDisplayFunctionKey = 63290;
    /// <i>native declaration : :372</i>
    public static final int NSInsertLineFunctionKey = 63291;
    /// <i>native declaration : :373</i>
    public static final int NSDeleteLineFunctionKey = 63292;
    /// <i>native declaration : :374</i>
    public static final int NSInsertCharFunctionKey = 63293;
    /// <i>native declaration : :375</i>
    public static final int NSDeleteCharFunctionKey = 63294;
    /// <i>native declaration : :376</i>
    public static final int NSPrevFunctionKey = 63295;
    /// <i>native declaration : :377</i>
    public static final int NSNextFunctionKey = 63296;
    /// <i>native declaration : :378</i>
    public static final int NSSelectFunctionKey = 63297;
    /// <i>native declaration : :379</i>
    public static final int NSExecuteFunctionKey = 63298;
    /// <i>native declaration : :380</i>
    public static final int NSUndoFunctionKey = 63299;
    /// <i>native declaration : :381</i>
    public static final int NSRedoFunctionKey = 63300;
    /// <i>native declaration : :382</i>
    public static final int NSFindFunctionKey = 63301;
    /// <i>native declaration : :383</i>
    public static final int NSHelpFunctionKey = 63302;
    /// <i>native declaration : :384</i>
    public static final int NSModeSwitchFunctionKey = 63303;
    /// <i>native declaration : :389</i>
    public static final int NSWindowExposedEventType = 0;
    /// <i>native declaration : :390</i>
    public static final int NSApplicationActivatedEventType = 1;
    /// <i>native declaration : :391</i>
    public static final int NSApplicationDeactivatedEventType = 2;
    /// <i>native declaration : :392</i>
    public static final int NSWindowMovedEventType = 4;
    /// <i>native declaration : :393</i>
    public static final int NSScreenChangedEventType = 8;
    /// <i>native declaration : :394</i>
    public static final int NSAWTEventType = 16;
    /// <i>native declaration : :398</i>
    public static final int NSPowerOffEventType = 1;


    public static final int NSAlphaShiftKeyMask = 1 << 16;
    public static final int NSShiftKeyMask = 1 << 17;
    public static final int NSControlKeyMask = 1 << 18;
    public static final int NSAlternateKeyMask = 1 << 19;
    public static final int NSCommandKeyMask = 1 << 20;
    public static final int NSNumericPadKeyMask = 1 << 21;
    public static final int NSHelpKeyMask = 1 << 22;
    public static final int NSFunctionKeyMask = 1 << 23;

    public interface _Class extends org.rococoa.cocoa.appkit.NSEvent._Class {
        /**
         * +eventWithEventRef: returns an autoreleased NSEvent corresponding to the EventRef.  The EventRef is retained by the NSEvent and will be released when the NSEvent is freed.  If there is no NSEvent corresponding to the EventRef, +eventWithEventRef will return nil.<br>
         * Original signature : <code>NSEvent* eventWithEventRef(const void*)</code><br>
         * EventRef<br>
         * <i>native declaration : :232</i>
         */
        NSEvent eventWithEventRef(com.sun.jna.Pointer eventRef);

        /**
         * <i>native declaration : :300</i><br>
         * Conversion Error : NSPoint
         */
        /**
         * <i>native declaration : :301</i><br>
         * Conversion Error : NSPoint
         */
        /**
         * <i>native declaration : :302</i><br>
         * Conversion Error : NSPoint
         */
        /**
         * <i>native declaration : :303</i><br>
         * Conversion Error : NSPoint
         */
        /**
         * <i>native declaration : :306</i><br>
         * Conversion Error : NSPoint
         */
    }


    /**
     * <i>native declaration : :179</i><br>
     * Conversion Error : NSTimeInterval
     */
    /**
     * Original signature : <code>NSWindow* window()</code><br>
     * <i>native declaration : :180</i>
     */
    public abstract NSWindow window();





























    /**
     * NSArray of 3 vendor defined shorts<br>
     * Original signature : <code>vendorDefined()</code><br>
     * <i>native declaration : :269</i>
     */
    public abstract NSArray vendorDefined();










}
