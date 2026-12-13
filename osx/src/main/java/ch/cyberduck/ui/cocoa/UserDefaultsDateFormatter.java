package ch.cyberduck.ui.cocoa;

/*
 *  Copyright (c) 2005 David Kocher. All rights reserved.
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

import ch.cyberduck.core.LocaleFactory;
import ch.cyberduck.core.date.AbstractUserDateFormatter;
import ch.cyberduck.core.date.UserDateFormatter;

import org.rococoa.cocoa.foundation.NSDate;
import org.rococoa.cocoa.foundation.NSDateFormatter;
import org.rococoa.cocoa.foundation.NSDateFormatterStyle;
import org.rococoa.cocoa.foundation.NSLocale;
import org.rococoa.cocoa.foundation.NSTimeZone;
import org.rococoa.cocoa.foundation.NSUInteger;

public class UserDefaultsDateFormatter extends AbstractUserDateFormatter implements UserDateFormatter {

    private static final NSLocale locale = NSLocale.CLASS.currentLocale();

    private final String timezone;

    public UserDefaultsDateFormatter(final String timezone) {
        this.timezone = timezone;
    }

    private static NSLocale locale() {
        return locale;
    }

    private static final NSDateFormatter longDateFormatter = NSDateFormatter.CLASS.alloc().init();

    static {
        longDateFormatter.setDateStyle(new NSUInteger(NSDateFormatterStyle.NSDateFormatterLongStyle));
        longDateFormatter.setTimeStyle(new NSUInteger(NSDateFormatterStyle.NSDateFormatterLongStyle));
        longDateFormatter.setLocale(locale());
    }

    private static final NSDateFormatter shortDateFormatter = NSDateFormatter.CLASS.alloc().init();

    static {
        shortDateFormatter.setDateStyle(new NSUInteger(NSDateFormatterStyle.NSDateFormatterShortStyle));
        shortDateFormatter.setTimeStyle(new NSUInteger(NSDateFormatterStyle.NSDateFormatterShortStyle));
        shortDateFormatter.setLocale(locale());
    }

    private static final NSDateFormatter mediumDateFormatter = NSDateFormatter.CLASS.alloc().init();

    static {
        mediumDateFormatter.setDateStyle(new NSUInteger(NSDateFormatterStyle.NSDateFormatterMediumStyle));
        mediumDateFormatter.setTimeStyle(new NSUInteger(NSDateFormatterStyle.NSDateFormatterMediumStyle));
        mediumDateFormatter.setLocale(locale());
    }

    private static final NSDateFormatter longDateNaturalFormatter = NSDateFormatter.CLASS.alloc().init();

    static {
        longDateNaturalFormatter.setDateStyle(new NSUInteger(NSDateFormatterStyle.NSDateFormatterLongStyle));
        longDateNaturalFormatter.setTimeStyle(new NSUInteger(NSDateFormatterStyle.NSDateFormatterLongStyle));
        longDateNaturalFormatter.setLocale(locale());
        longDateNaturalFormatter.setDoesRelativeDateFormatting(true);
    }

    private static final NSDateFormatter shortDateNaturalFormatter = NSDateFormatter.CLASS.alloc().init();

    static {
        shortDateNaturalFormatter.setDateStyle(new NSUInteger(NSDateFormatterStyle.NSDateFormatterShortStyle));
        shortDateNaturalFormatter.setTimeStyle(new NSUInteger(NSDateFormatterStyle.NSDateFormatterShortStyle));
        shortDateNaturalFormatter.setLocale(locale());
        shortDateNaturalFormatter.setDoesRelativeDateFormatting(true);
    }

    private static final NSDateFormatter mediumDateNaturalFormatter = NSDateFormatter.CLASS.alloc().init();

    static {
        mediumDateNaturalFormatter.setDateStyle(new NSUInteger(NSDateFormatterStyle.NSDateFormatterMediumStyle));
        mediumDateNaturalFormatter.setTimeStyle(new NSUInteger(NSDateFormatterStyle.NSDateFormatterMediumStyle));
        mediumDateNaturalFormatter.setLocale(locale());
        mediumDateNaturalFormatter.setDoesRelativeDateFormatting(true);
    }

    /**
     * @param milliseconds Milliseconds since January 1, 1970, 00:00:00 GMT
     * @return Seconds since the first instant of 1 January 2001, GMT
     */
    private static NSDate toDate(long milliseconds) {
        // first convert to seconds instead of milliseconds
        return NSDate.CLASS.dateWithTimeIntervalSince1970(milliseconds / 1000d);
    }

    /**
     * Date represented as new NSUInteger(NSDateFormatterStyle.NSDateFormatterShortStyle)
     *
     * @param milliseconds Milliseconds since January 1, 1970, 00:00:00 GMT
     * @param natural      Use natural language
     * @return A short format string or "Unknown" if there is a problem converting the time to a string
     */
    @Override
    public String getShortFormat(final long milliseconds, boolean natural) {
        synchronized(shortDateFormatter) {
            if(-1 == milliseconds) {
                return LocaleFactory.localizedString("Unknown");
            }
            shortDateNaturalFormatter.setTimeZone(NSTimeZone.CLASS.timeZoneWithName(timezone));
            if(natural) {
                return shortDateNaturalFormatter.stringFromDate(toDate(milliseconds));
            }
            return shortDateFormatter.stringFromDate(toDate(milliseconds));
        }
    }

    /**
     * Date represented as new NSUInteger(NSDateFormatterStyle.NSDateFormatterMediumStyle)
     *
     * @param milliseconds Milliseconds since January 1, 1970, 00:00:00 GMT
     * @param natural      Use natural language
     * @return A medium format string or "Unknown" if there is a problem converting the time to a string
     */
    @Override
    public String getMediumFormat(final long milliseconds, boolean natural) {
        synchronized(mediumDateFormatter) {
            if(-1 == milliseconds) {
                return LocaleFactory.localizedString("Unknown");
            }
            mediumDateNaturalFormatter.setTimeZone(NSTimeZone.CLASS.timeZoneWithName(timezone));
            if(natural) {
                return mediumDateNaturalFormatter.stringFromDate(toDate(milliseconds));
            }
            return mediumDateFormatter.stringFromDate(toDate(milliseconds));
        }
    }

    /**
     * Date represented as new NSUInteger(NSDateFormatterStyle.NSDateFormatterLongStyle)
     *
     * @param milliseconds Milliseconds since January 1, 1970, 00:00:00 GMT
     * @param natural      Use natural language
     * @return A long format string or "Unknown" if there is a problem converting the time to a string
     */
    @Override
    public String getLongFormat(final long milliseconds, boolean natural) {
        synchronized(longDateFormatter) {
            if(-1 == milliseconds) {
                return LocaleFactory.localizedString("Unknown");
            }
            longDateFormatter.setTimeZone(NSTimeZone.CLASS.timeZoneWithName(timezone));
            if(natural) {
                return longDateNaturalFormatter.stringFromDate(toDate(milliseconds));
            }
            return longDateFormatter.stringFromDate(toDate(milliseconds));
        }
    }
}
