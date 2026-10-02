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

import static io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeFeature.*;

import org.eclipse.jdt.annotation.NonNullByDefault;

/**
 * Register blocks, each read with one request (function code 03, holding registers).
 * <p>
 * GoodWe refuses a whole request if it touches a register the inverter does not provide, and one request can hold at
 * most 125 registers. The blocks marked "proven" are exactly the poller ranges of a hand-written configuration known
 * to work on a GW15K-ET - do not widen or merge them. The other blocks only carry additional registers, so if the
 * inverter refuses one of them, only those channels are affected.
 * <p>
 * Settings blocks change rarely and are read at the (longer) settings interval.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public enum GoodWePollBlock {

    RUNNING(35100, 82, ALWAYS, false, false),
    /** Proven: poller 35182, length 121. */
    RUN_INFO(35182, 121, ALWAYS, false, true),
    MPPT(35337, 28, EXTENDED, false, false),
    METER_BASIC(36004, 21, ALWAYS, false, false),
    /** Proven: poller 36025, length 2. */
    METER(36025, 2, ALWAYS, false, true),
    METER_TOTALS(36033, 10, ALWAYS, false, false),
    METER_EXTENDED(36052, 6, EXTENDED, false, false),
    /** Proven: poller 37002, length 12. */
    BATTERY(37002, 12, ALWAYS, false, true),
    BATTERY_CELLS(37020, 4, ALWAYS, false, false),
    BATTERY2(39000, 7, GoodWeFeature.BATTERY2, false, false),
    SETTINGS_BATTERY(45350, 9, ALWAYS, true, false),
    SETTINGS_POWER_FACTOR(45482, 1, ALWAYS, true, false),
    SETTINGS_OPERATION_MODE(47000, 1, ALWAYS, true, false),
    SETTINGS_REMOTE_TIMEOUT(47117, 2, ALWAYS, true, false),
    /** Proven: poller 47120, length 8. */
    METER_OFFSET(47120, 8, ALWAYS, false, true),
    SETTINGS_SOC_PROTECTION(47500, 1, ALWAYS, true, false),
    SETTINGS_EXPORT_LIMIT(47509, 2, ALWAYS, true, false),
    /** Proven: poller 47511, length 16. */
    BATTERY_CONTROL(47511, 16, ALWAYS, false, true);

    private final int start;
    private final int length;
    private final GoodWeFeature feature;
    private final boolean settings;
    private final boolean proven;

    GoodWePollBlock(int start, int length, GoodWeFeature feature, boolean settings, boolean proven) {
        this.start = start;
        this.length = length;
        this.feature = feature;
        this.settings = settings;
        this.proven = proven;
    }

    /**
     * Proven blocks are read first in every cycle and are never switched off automatically, even if they stop
     * answering for a while.
     */
    public boolean isProven() {
        return proven;
    }

    public int getStart() {
        return start;
    }

    public int getLength() {
        return length;
    }

    public GoodWeFeature getFeature() {
        return feature;
    }

    /** Settings blocks are read at the settings interval instead of every poll. */
    public boolean isSettings() {
        return settings;
    }

    public boolean contains(GoodWeRegister register) {
        return register.getAddress() >= start && register.getAddress() + register.getRegisterCount() <= start + length;
    }

    @Override
    public String toString() {
        return start + ".." + (start + length - 1);
    }
}
