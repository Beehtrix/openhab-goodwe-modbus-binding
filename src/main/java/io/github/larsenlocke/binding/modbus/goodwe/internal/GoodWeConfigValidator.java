/*
 * Copyright (c) 2026 Larsen-Locke and contributors
 *
 * See the NOTICE file distributed with this work for additional information.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0
 *
 * SPDX-License-Identifier: EPL-2.0
 */
package io.github.larsenlocke.binding.modbus.goodwe.internal;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;

/**
 * Checks a thing configuration before the handler starts.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public final class GoodWeConfigValidator {

    private GoodWeConfigValidator() {
    }

    /**
     * Builds a translatable thing status description: {@code @text/<key> ["arg", ...]}. Quotes inside an argument
     * would end it early, so they are replaced.
     */
    public static String text(String key, Object... args) {
        StringBuilder text = new StringBuilder("@text/").append(key);
        for (int i = 0; i < args.length; i++) {
            text.append(i == 0 ? " [\"" : ", \"").append(String.valueOf(args[i]).replace("\"", "'")).append('"');
        }
        return args.length == 0 ? text.toString() : text.append(']').toString();
    }

    /** @return {@code null} if valid, otherwise the error message as a translatable status description */
    public static @Nullable String validate(GoodWeInverterConfiguration config, boolean udp) {
        if (config.pollInterval < 1000) {
            return text("offline.conf-error.poll-interval", config.pollInterval);
        }
        if (config.settingsPollInterval < 10) {
            return text("offline.conf-error.settings-poll-interval", config.settingsPollInterval);
        }
        if (config.lastSeenInterval < 0) {
            return text("offline.conf-error.last-seen-interval", config.lastSeenInterval);
        }
        if (config.maxTries < 1) {
            return text("offline.conf-error.max-tries", config.maxTries);
        }
        if (udp) {
            if (config.hostname.isBlank()) {
                return text("offline.conf-error.missing-hostname");
            }
            if (config.port < 1 || config.port > 65535) {
                return text("offline.conf-error.port", config.port);
            }
            if (config.unitId < 0 || config.unitId > 255) {
                return text("offline.conf-error.unit-id", config.unitId);
            }
            if (config.timeout < 100) {
                return text("offline.conf-error.timeout", config.timeout);
            }
            if (config.retries < 0 || config.retries > 10) {
                return text("offline.conf-error.retries", config.retries);
            }
        }
        return null;
    }
}
