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
package org.openhab.binding.modbus.goodwe.internal;

import org.eclipse.jdt.annotation.NonNullByDefault;

/**
 * Register blocks, each read with one Modbus request (function code 03, holding registers).
 * <p>
 * GoodWe refuses the whole request if it touches a register the inverter does not provide, and one request can hold
 * at most 125 registers. The blocks marked "proven" are exactly the poller ranges of the hand-written configuration
 * that is known to work (PV.things) - do not widen or merge them. The other blocks only carry additional registers,
 * so if the inverter refuses one of them, only those additional channels are affected.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public enum GoodWePollBlock {

    /** Additional: PV strings, AC output, load, temperatures, battery voltage/current. */
    INVERTER(35103, 79),
    /** Proven: poller 35182, length 121. */
    RUN_INFO(35182, 121),
    /** Additional: smart meter per phase. */
    METER_PHASES(36013, 12),
    /** Proven: poller 36025, length 2. */
    METER(36025, 2),
    /** Proven: poller 37002, length 12. */
    BATTERY(37002, 12),
    /** Proven: poller 47120, length 8. */
    METER_OFFSET(47120, 8),
    /** Proven: poller 47511, length 16. */
    BATTERY_CONTROL(47511, 16);

    private final int start;
    private final int length;

    GoodWePollBlock(int start, int length) {
        this.start = start;
        this.length = length;
    }

    public int getStart() {
        return start;
    }

    public int getLength() {
        return length;
    }

    public boolean contains(GoodWeRegister register) {
        return register.getAddress() >= start && register.getAddress() + register.getRegisterCount() <= start + length;
    }

    @Override
    public String toString() {
        return start + ".." + (start + length - 1);
    }
}
