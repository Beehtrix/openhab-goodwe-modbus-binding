/*
 * Copyright (c) 2010-2026 Contributors to the openHAB project
 *
 * See the NOTICE file(s) distributed with this work for additional
 * information.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0
 *
 * SPDX-License-Identifier: EPL-2.0
 */
package io.github.larsenlocke.binding.modbus.goodwe.internal;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;

/**
 * Checks a thing configuration before the handler starts.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
final class GoodWeConfigValidator {

    private GoodWeConfigValidator() {
    }

    /** @return {@code null} if valid, otherwise the error message */
    static @Nullable String validate(GoodWeInverterConfiguration config, boolean udp) {
        if (config.pollInterval < 1000) {
            return "Poll interval must be at least 1000 ms: " + config.pollInterval;
        }
        if (config.settingsPollInterval < 10) {
            return "Settings poll interval must be at least 10 s: " + config.settingsPollInterval;
        }
        if (config.lastSeenInterval < 0) {
            return "Last seen interval must not be negative: " + config.lastSeenInterval;
        }
        if (config.maxTries < 1) {
            return "Maximum tries must be at least 1: " + config.maxTries;
        }
        if (udp) {
            if (config.hostname.isBlank()) {
                return "Hostname or IP address of the inverter is required";
            }
            if (config.port < 1 || config.port > 65535) {
                return "Invalid port: " + config.port;
            }
            if (config.unitId < 0 || config.unitId > 255) {
                return "Invalid unit id: " + config.unitId;
            }
            if (config.timeout < 100) {
                return "Timeout must be at least 100 ms: " + config.timeout;
            }
            if (config.retries < 0 || config.retries > 10) {
                return "Retries must be between 0 and 10: " + config.retries;
            }
        }
        return null;
    }
}
