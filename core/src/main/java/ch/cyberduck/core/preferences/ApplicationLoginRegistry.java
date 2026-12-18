package ch.cyberduck.core.preferences;

/*
 * Copyright (c) 2002-2015 David Kocher. All rights reserved.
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
 * Bug fixes, suggestions and comments should be sent to feedback@cyberduck.ch
 */

import ch.cyberduck.core.local.Application;

public interface ApplicationLoginRegistry {

    /**
     * Register helper application to be launched when the user logs in to the system
     *
     * @param application Bundle identifier
     * @return False on failure
     */
    boolean register(Application application);

    /**
     * @param application Bundle identifier
     * @return False on failure
     */
    boolean unregister(Application application);

    /**
     * @param application Bundle identifier
     * @return Status of application registered to be launched when the user logs in to the system
     */
    Status getStatus(Application application);

    /**
     * Status of application registered to be launched when the user logs in to the system
     */
    enum Status {
        /**
         * Registered and launched at login
         */
        enabled,
        /**
         * Enabled by administrator policy and cannot be changed by the application
         */
        enabledByPolicy,
        /**
         * Not registered. Can be registered by the application
         */
        disabled,
        /**
         * Disabled by the user in system settings and cannot be enabled by the application
         */
        disabledByUser,
        /**
         * Disabled by administrator policy and cannot be changed by the application
         */
        disabledByPolicy,
        /**
         * Registered but requires approval by the user in system settings to be launched at login. Returned when the
         * user has turned off the login item in system settings and cannot be enabled by the application
         */
        requiresApproval,
        /**
         * Status cannot be determined
         */
        unknown;

        /**
         * @return True if application is launched at login
         */
        public boolean isEnabled() {
            switch(this) {
                case enabled:
                case enabledByPolicy:
                    return true;
            }
            return false;
        }

        /**
         * @return True if the application can register or unregister itself
         */
        public boolean isModifiable() {
            switch(this) {
                case enabled:
                case disabled:
                    return true;
            }
            return false;
        }
    }
}
