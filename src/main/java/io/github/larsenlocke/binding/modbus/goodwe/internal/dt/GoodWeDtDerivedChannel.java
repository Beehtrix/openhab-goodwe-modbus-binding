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
package io.github.larsenlocke.binding.modbus.goodwe.internal.dt;

import static io.github.larsenlocke.binding.modbus.goodwe.internal.dt.GoodWeDtRegister.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.function.Function;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.library.types.DateTimeType;
import org.openhab.core.library.types.QuantityType;
import org.openhab.core.library.types.StringType;
import org.openhab.core.library.unit.Units;
import org.openhab.core.types.State;
import org.openhab.core.types.UnDefType;

import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeChannelGroup;
import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeChannelType;
import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeCodes;

/**
 * Channels of a DT inverter calculated from several registers of the same poll cycle, like the Calculated sensors of
 * goodwe/dt.py.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public enum GoodWeDtDerivedChannel {

    PV1_POWER(GoodWeChannelGroup.PV, "pv1-power", GoodWeChannelType.POWER, "PV1 Power", "PV1 Leistung",
            GoodWeDtFeature.ALWAYS, values -> power(values, PV1_VOLTAGE, PV1_CURRENT)),
    PV2_POWER(GoodWeChannelGroup.PV, "pv2-power", GoodWeChannelType.POWER, "PV2 Power", "PV2 Leistung",
            GoodWeDtFeature.ALWAYS, values -> power(values, PV2_VOLTAGE, PV2_CURRENT)),
    PV3_POWER(GoodWeChannelGroup.PV, "pv3-power", GoodWeChannelType.POWER, "PV3 Power", "PV3 Leistung",
            GoodWeDtFeature.PV3, values -> power(values, PV3_VOLTAGE, PV3_CURRENT)),
    PV4_POWER(GoodWeChannelGroup.PV, "pv4-power", GoodWeChannelType.POWER, "PV4 Power", "PV4 Leistung",
            GoodWeDtFeature.PV4, values -> power(values, PV4_VOLTAGE, PV4_CURRENT)),
    /** ppv: sum of the string powers. */
    PV_TOTAL(GoodWeChannelGroup.PV, "total-power", GoodWeChannelType.POWER, "PV Strings Total", "PV-Strings gesamt",
            GoodWeDtFeature.ALWAYS, values -> {
                Long pv = pvTotal(values);
                return pv == null ? UnDefType.UNDEF : new QuantityType<>(pv, Units.WATT);
            }),
    GRID_L1_POWER(GoodWeChannelGroup.GRID, "l1-power", GoodWeChannelType.POWER_ADV, "L1 Power", "L1 Leistung",
            GoodWeDtFeature.ALWAYS, values -> power(values, GRID_L1_VOLTAGE, GRID_L1_CURRENT)),
    GRID_L2_POWER(GoodWeChannelGroup.GRID, "l2-power", GoodWeChannelType.POWER_ADV, "L2 Power", "L2 Leistung",
            GoodWeDtFeature.THREE_PHASE, values -> power(values, GRID_L2_VOLTAGE, GRID_L2_CURRENT)),
    GRID_L3_POWER(GoodWeChannelGroup.GRID, "l3-power", GoodWeChannelType.POWER_ADV, "L3 Power", "L3 Leistung",
            GoodWeDtFeature.THREE_PHASE, values -> power(values, GRID_L3_VOLTAGE, GRID_L3_CURRENT)),
    /** |ppv - meter active power|, as patched into read_runtime_data() of goodwe/dt.py; needs the meter block. */
    HOUSE_CONSUMPTION(GoodWeChannelGroup.OVERVIEW, "house-consumption", GoodWeChannelType.POWER, "House Consumption",
            "Hausverbrauch", GoodWeDtFeature.ALWAYS, values -> {
                Long pv = pvTotal(values);
                BigDecimal meter = values.get(METER_POWER);
                if (pv == null || meter == null) {
                    return UnDefType.UNDEF;
                }
                return new QuantityType<>(Math.abs(pv - meter.longValue()), Units.WATT);
            }),
    DERATING_TEXT(GoodWeChannelGroup.OVERVIEW, "derating", GoodWeChannelType.TEXT_ADV, "Derating Mode",
            "Leistungsreduzierung", GoodWeDtFeature.ALWAYS, values -> {
                BigDecimal value = values.get(DERATING_MODE);
                if (value == null) {
                    return UnDefType.UNDEF;
                }
                long bits = value.longValue();
                // All ones means "not available", like EnumBitmap4 in goodwe/sensor.py
                return new StringType(
                        GoodWeCodes.decodeBitmap(bits == 0xFFFFFFFFL ? 0 : bits, GoodWeCodes.DT_DERATING_CODES));
            }),
    /** Time of the last successful poll cycle, throttled by {@code lastSeenInterval}. */
    LAST_SEEN(GoodWeChannelGroup.OVERVIEW, "last-seen", GoodWeChannelType.LAST_SEEN, "Last Seen", "Zuletzt gesehen",
            GoodWeDtFeature.ALWAYS, values -> new DateTimeType());

    private final GoodWeChannelGroup group;
    private final String channel;
    private final GoodWeChannelType channelType;
    private final String label;
    private final String labelDe;
    private final GoodWeDtFeature feature;
    private final Function<Map<GoodWeDtRegister, BigDecimal>, State> calculation;

    GoodWeDtDerivedChannel(GoodWeChannelGroup group, String channel, GoodWeChannelType channelType, String label,
            String labelDe, GoodWeDtFeature feature, Function<Map<GoodWeDtRegister, BigDecimal>, State> calculation) {
        this.group = group;
        this.channel = channel;
        this.channelType = channelType;
        this.label = label;
        this.labelDe = labelDe;
        this.feature = feature;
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

    public GoodWeDtFeature getFeature() {
        return feature;
    }

    /**
     * Calculates the state.
     *
     * @param values scaled register values of one poll cycle; registers that were not read or are not available are
     *            missing
     */
    public State calculate(Map<GoodWeDtRegister, BigDecimal> values) {
        return calculation.apply(values);
    }

    /** round(V * I) like goodwe; UNDEF if one of the inputs is missing. */
    private static State power(Map<GoodWeDtRegister, BigDecimal> values, GoodWeDtRegister voltage,
            GoodWeDtRegister current) {
        Long power = powerValue(values, voltage, current);
        return power == null ? UnDefType.UNDEF : new QuantityType<>(power, Units.WATT);
    }

    private static @Nullable Long powerValue(Map<GoodWeDtRegister, BigDecimal> values, GoodWeDtRegister voltage,
            GoodWeDtRegister current) {
        BigDecimal v = values.get(voltage);
        BigDecimal i = values.get(current);
        if (v == null || i == null) {
            return null;
        }
        return v.multiply(i).setScale(0, RoundingMode.HALF_EVEN).longValue();
    }

    /** Sum of the strings that were read; null if not even PV1 is available. */
    private static @Nullable Long pvTotal(Map<GoodWeDtRegister, BigDecimal> values) {
        Long pv1 = powerValue(values, PV1_VOLTAGE, PV1_CURRENT);
        if (pv1 == null) {
            return null;
        }
        long sum = pv1;
        for (GoodWeDtRegister[] string : new GoodWeDtRegister[][] { { PV2_VOLTAGE, PV2_CURRENT },
                { PV3_VOLTAGE, PV3_CURRENT }, { PV4_VOLTAGE, PV4_CURRENT } }) {
            Long power = powerValue(values, string[0], string[1]);
            if (power != null) {
                sum += power;
            }
        }
        return sum;
    }
}
