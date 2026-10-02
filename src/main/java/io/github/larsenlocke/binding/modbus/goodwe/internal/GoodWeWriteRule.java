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

import java.util.Set;

import org.eclipse.jdt.annotation.NonNullByDefault;

/**
 * Allowed values for writing a register. Every write is checked against its rule before it is sent, so an item or
 * rule can never put an out-of-range value into the inverter.
 *
 * @param min lowest allowed value (in the channel's unit)
 * @param max highest allowed value (in the channel's unit)
 * @param ratedPowerLimit if set, {@code min}/{@code max} are further limited to -/+ the inverter's rated power
 * @param allowed if not empty, only these values are allowed
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public record GoodWeWriteRule(int min, int max, boolean ratedPowerLimit, Set<Integer> allowed) {

    /** Fallback when the rated power is not known. */
    static final int DEFAULT_RATED_POWER = 30000;

    public static GoodWeWriteRule range(int min, int max) {
        return new GoodWeWriteRule(min, max, false, Set.of());
    }

    /** 0 .. rated power, or -rated power .. rated power if {@code signed}. */
    public static GoodWeWriteRule ratedPower(boolean signed) {
        return new GoodWeWriteRule(signed ? Integer.MIN_VALUE : 0, Integer.MAX_VALUE, true, Set.of());
    }

    public static GoodWeWriteRule oneOf(Set<Integer> values) {
        return new GoodWeWriteRule(Integer.MIN_VALUE, Integer.MAX_VALUE, false, values);
    }

    /**
     * Checks a value.
     *
     * @param ratedPower rated power of the inverter in W, or 0 if unknown
     * @return {@code null} if allowed, otherwise the reason
     */
    public @org.eclipse.jdt.annotation.Nullable String check(long value, int ratedPower) {
        if (!allowed.isEmpty()) {
            return allowed.contains((int) value) ? null : "allowed values are " + allowed;
        }
        long lower = min;
        long upper = max;
        if (ratedPowerLimit) {
            int limit = ratedPower > 0 ? ratedPower : DEFAULT_RATED_POWER;
            lower = Math.max(lower, -limit);
            upper = Math.min(upper, limit);
        }
        return value >= lower && value <= upper ? null : "allowed range is " + lower + ".." + upper;
    }
}
