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

import static org.junit.jupiter.api.Assertions.*;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link GoodWeConfigValidator}.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
class GoodWeConfigValidatorTest {

    @Test
    void textWithoutArguments() {
        assertEquals("@text/offline.conf-error.missing-hostname",
                GoodWeConfigValidator.text("offline.conf-error.missing-hostname"));
    }

    @Test
    void textArgumentsAreQuotedAndCannotEndEarly() {
        // An exception message with a quote must not cut the argument list short
        assertEquals("@text/offline.comm-error.read-failed [\"1\", \"Timeout 'x'\", \"null\"]", GoodWeConfigValidator
                .text("offline.comm-error.read-failed", 1, "Timeout \"x\"", String.valueOf((Object) null)));
    }

    @Test
    void validConfigurationPasses() {
        GoodWeInverterConfiguration config = new GoodWeInverterConfiguration();
        config.hostname = "192.168.1.108";
        assertNull(GoodWeConfigValidator.validate(config, false));
        assertNull(GoodWeConfigValidator.validate(config, true));
    }

    @Test
    void invalidValueIsReportedWithItsKey() {
        GoodWeInverterConfiguration config = new GoodWeInverterConfiguration();
        config.pollInterval = 500;
        assertEquals("@text/offline.conf-error.poll-interval [\"500\"]", GoodWeConfigValidator.validate(config, false));
    }
}
