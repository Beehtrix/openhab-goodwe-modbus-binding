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

import static io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeRegister.*;

import java.util.Map;
import java.util.function.Function;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.library.types.DateTimeType;
import org.openhab.core.library.types.DecimalType;
import org.openhab.core.library.types.QuantityType;
import org.openhab.core.library.types.StringType;
import org.openhab.core.library.unit.Units;
import org.openhab.core.types.State;
import org.openhab.core.types.UnDefType;

/**
 * Channels calculated from several registers of the same poll cycle, like the Calculated / EnumBitmap sensors of
 * goodwe/et.py. Because all blocks of a cycle are published together, the inputs always come from the same cycle.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public enum GoodWeDerivedChannel {

    /** ppv1 + ppv2 + ppv3 + ppv4 + pbattery - active power ("house_consumption"). */
    HOUSE_CONSUMPTION(GoodWeChannelGroup.OVERVIEW, "house-consumption", GoodWeChannelType.POWER, "House Consumption",
            "Hausverbrauch", values -> {
                Long battery = value(values, BATTERY_POWER);
                Long active = value(values, ACTIVE_POWER);
                if (battery == null || active == null) {
                    return UnDefType.UNDEF;
                }
                long pv = valueOrZero(values, PV1_POWER) + valueOrZero(values, PV2_POWER)
                        + valueOrZero(values, PV3_POWER) + valueOrZero(values, PV4_POWER);
                return new QuantityType<>(pv + battery - active, Units.WATT);
            }),
    /** Import / export / idle from the active power ("grid_in_out"). */
    GRID_DIRECTION(GoodWeChannelGroup.OVERVIEW, "grid-direction", GoodWeChannelType.GRID_DIRECTION, "Grid Direction",
            "Netzrichtung", values -> {
                Long active = value(values, ACTIVE_POWER);
                if (active == null) {
                    return UnDefType.UNDEF;
                }
                return new DecimalType(active < -90 ? 2 : active >= 90 ? 1 : 0);
            }),
    ERROR_TEXT(GoodWeChannelGroup.OVERVIEW, "errors", GoodWeChannelType.TEXT, "Errors", "Fehler",
            values -> bitmap(value(values, ERROR_CODES), GoodWeCodes.ERROR_CODES)),
    DIAG_TEXT(GoodWeChannelGroup.OVERVIEW, "diagnostics", GoodWeChannelType.TEXT_ADV, "Diagnostic Status",
            "Diagnosestatus", values -> bitmap(value(values, DIAG_STATUS), GoodWeCodes.DIAG_STATUS_CODES)),
    PV_TOTAL(GoodWeChannelGroup.PV, "total-power", GoodWeChannelType.POWER, "PV Strings Total", "PV-Strings gesamt",
            values -> {
                if (value(values, PV1_POWER) == null) {
                    return UnDefType.UNDEF;
                }
                long sum = Math.max(0, valueOrZero(values, PV1_POWER)) + Math.max(0, valueOrZero(values, PV2_POWER))
                        + Math.max(0, valueOrZero(values, PV3_POWER)) + Math.max(0, valueOrZero(values, PV4_POWER));
                return new QuantityType<>(sum, Units.WATT);
            }),
    BMS_ERROR_TEXT(GoodWeChannelGroup.BATTERY, "errors", GoodWeChannelType.TEXT_ADV, "BMS Errors", "BMS-Fehler",
            values -> bitmap(combine(values, BMS_ERROR_H, BMS_ERROR_L), GoodWeCodes.BMS_ALARM_CODES)),
    BMS_WARNING_TEXT(GoodWeChannelGroup.BATTERY, "warnings", GoodWeChannelType.TEXT_ADV, "BMS Warnings",
            "BMS-Warnungen",
            values -> bitmap(combine(values, BMS_WARNING_H, BMS_WARNING_L), GoodWeCodes.BMS_WARNING_CODES)),
    /**
     * Time of the last successful poll cycle. Published at most every {@code lastSeenInterval} seconds, see
     * GoodWeInverterCore.
     */
    LAST_SEEN(GoodWeChannelGroup.OVERVIEW, "last-seen", GoodWeChannelType.LAST_SEEN, "Last Seen", "Zuletzt gesehen",
            values -> new DateTimeType());

    private final GoodWeChannelGroup group;
    private final String channel;
    private final GoodWeChannelType channelType;
    private final String label;
    private final String labelDe;
    private final Function<Map<GoodWeRegister, DecimalType>, State> calculation;

    GoodWeDerivedChannel(GoodWeChannelGroup group, String channel, GoodWeChannelType channelType, String label,
            String labelDe, Function<Map<GoodWeRegister, DecimalType>, State> calculation) {
        this.group = group;
        this.channel = channel;
        this.channelType = channelType;
        this.label = label;
        this.labelDe = labelDe;
        this.calculation = calculation;
    }

    public GoodWeChannelGroup getGroup() {
        return group;
    }

    public String getChannel() {
        return channel;
    }

    public String getChannelId() {
        return group.getId() + "#" + channel;
    }

    public GoodWeChannelType getChannelType() {
        return channelType;
    }

    public String getLabel() {
        return label;
    }

    public String getLabelDe() {
        return labelDe;
    }

    /**
     * Calculates the state.
     *
     * @param values decoded (unscaled) register values of one poll cycle; registers that were not read are missing
     */
    public State calculate(Map<GoodWeRegister, DecimalType> values) {
        return calculation.apply(values);
    }

    private static @Nullable Long value(Map<GoodWeRegister, DecimalType> values, GoodWeRegister register) {
        DecimalType value = values.get(register);
        return value == null ? null : value.longValue();
    }

    private static long valueOrZero(Map<GoodWeRegister, DecimalType> values, GoodWeRegister register) {
        Long value = value(values, register);
        return value == null ? 0 : value;
    }

    private static @Nullable Long combine(Map<GoodWeRegister, DecimalType> values, GoodWeRegister high,
            GoodWeRegister low) {
        Long h = value(values, high);
        Long l = value(values, low);
        return h == null || l == null ? null : (h << 16) | l;
    }

    private static State bitmap(@Nullable Long value, Map<Integer, String> texts) {
        if (value == null) {
            return UnDefType.UNDEF;
        }
        // An all-ones value means "not available", like EnumBitmap4 in goodwe/sensor.py
        return new StringType(GoodWeCodes.decodeBitmap(value == 0xFFFFFFFFL ? 0 : value, texts));
    }
}
