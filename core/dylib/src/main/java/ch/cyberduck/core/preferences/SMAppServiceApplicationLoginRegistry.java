package ch.cyberduck.core.preferences;

/*
 * Copyright (c) 2002-2023 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 */

import ch.cyberduck.core.library.Native;
import ch.cyberduck.core.local.Application;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class SMAppServiceApplicationLoginRegistry implements ApplicationLoginRegistry {
    private static final Logger log = LogManager.getLogger(SMAppServiceApplicationLoginRegistry.class);

    static {
        Native.load("core");
    }

    /**
     * @return True if registered or already registered
     */
    @Override
    public boolean register(final Application application) {
        final SMAppService service = this.getService(application);
        if(SMAppService.SMAppServiceStatusEnabled == service.status().intValue()) {
            // Fails with kSMErrorAlreadyRegistered
            log.debug("Service {} already registered", application);
            return true;
        }
        if(service.registerAndReturnError(null)) {
            return true;
        }
        // Fails with kSMErrorLaunchDeniedByUser when disabled by user in System Settings
        log.warn("Failure registering {} with status {}", application, this.getStatus(application));
        return false;
    }

    @Override
    public boolean unregister(final Application application) {
        return this.getService(application).unregisterAndReturnError(null);
    }

    @Override
    public Status getStatus(final Application application) {
        switch(this.getService(application).status().intValue()) {
            case SMAppService.SMAppServiceStatusEnabled:
                return Status.enabled;
            case SMAppService.SMAppServiceStatusNotRegistered:
                return Status.disabled;
            case SMAppService.SMAppServiceStatusRequiresApproval:
                // Returned when the user has denied execution in System Settings
                return Status.requiresApproval;
            default:
                return Status.unknown;
        }
    }

    private SMAppService getService(final Application application) {
        if(application.equals(new Application(PreferencesFactory.get().getProperty("application.identifier")))) {
            return SMAppService.mainAppService();
        }
        return SMAppService.loginItemServiceWithIdentifier(application.getIdentifier());
    }
}
