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

import static io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeChannelGroup.*;
import static io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeChannelType.*;
import static io.github.larsenlocke.binding.modbus.goodwe.internal.dt.GoodWeDtFeature.*;
import static org.openhab.core.io.transport.modbus.ModbusConstants.ValueType.*;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;

import javax.measure.Unit;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.io.transport.modbus.ModbusConstants.ValueType;
import org.openhab.core.library.types.DateTimeType;
import org.openhab.core.library.types.DecimalType;
import org.openhab.core.library.types.QuantityType;
import org.openhab.core.library.unit.SIUnits;
import org.openhab.core.library.unit.Units;
import org.openhab.core.types.State;
import org.openhab.core.types.UnDefType;

import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeChannelGroup;
import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeChannelType;

/**
 * Modbus registers of GoodWe DT family grid inverters (DT, MS, D-NS, XS) and the channel each one is published to.
 * Register map, value types and scaling follow the sensors of goodwe/dt.py of the goodwe Python library
 * (https://github.com/marcelblijleven/goodwe). Only read, never written.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public enum GoodWeDtRegister {

    // ===== Running data 30100..30172 =====
    INVERTER_TIME(30100, UINT16, 0, null, OVERVIEW, "inverter-time", TIMESTAMP_ADV, "Inverter Time",
            "Wechselrichter-Uhrzeit", ALWAYS, true),
    PV1_VOLTAGE(30103, UINT16, 1, Units.VOLT, PV, "pv1-voltage", VOLTAGE_ADV, "PV1 Voltage", "PV1 Spannung"),
    PV1_CURRENT(30104, UINT16, 1, Units.AMPERE, PV, "pv1-current", CURRENT_ADV, "PV1 Current", "PV1 Strom"),
    PV2_VOLTAGE(30105, UINT16, 1, Units.VOLT, PV, "pv2-voltage", VOLTAGE_ADV, "PV2 Voltage", "PV2 Spannung"),
    PV2_CURRENT(30106, UINT16, 1, Units.AMPERE, PV, "pv2-current", CURRENT_ADV, "PV2 Current", "PV2 Strom"),
    PV3_VOLTAGE(30107, UINT16, 1, Units.VOLT, PV, "pv3-voltage", VOLTAGE_ADV, "PV3 Voltage", "PV3 Spannung", PV3),
    PV3_CURRENT(30108, UINT16, 1, Units.AMPERE, PV, "pv3-current", CURRENT_ADV, "PV3 Current", "PV3 Strom", PV3),
    PV4_VOLTAGE(30109, UINT16, 1, Units.VOLT, PV, "pv4-voltage", VOLTAGE_ADV, "PV4 Voltage", "PV4 Spannung", PV4),
    PV4_CURRENT(30110, UINT16, 1, Units.AMPERE, PV, "pv4-current", CURRENT_ADV, "PV4 Current", "PV4 Strom", PV4),
    INPUT_POWER(30137, INT16, 0, Units.WATT, PV, "input-power", POWER_ADV, "Total Input Power", "Eingangsleistung"),

    LINE1_VOLTAGE(30115, UINT16, 1, Units.VOLT, GRID, "l1-l2-voltage", VOLTAGE_ADV, "L1-L2 Voltage", "L1-L2 Spannung",
            THREE_PHASE),
    LINE2_VOLTAGE(30116, UINT16, 1, Units.VOLT, GRID, "l2-l3-voltage", VOLTAGE_ADV, "L2-L3 Voltage", "L2-L3 Spannung",
            THREE_PHASE),
    LINE3_VOLTAGE(30117, UINT16, 1, Units.VOLT, GRID, "l3-l1-voltage", VOLTAGE_ADV, "L3-L1 Voltage", "L3-L1 Spannung",
            THREE_PHASE),
    GRID_L1_VOLTAGE(30118, UINT16, 1, Units.VOLT, GRID, "l1-voltage", VOLTAGE_ADV, "L1 Voltage", "L1 Spannung"),
    GRID_L2_VOLTAGE(30119, UINT16, 1, Units.VOLT, GRID, "l2-voltage", VOLTAGE_ADV, "L2 Voltage", "L2 Spannung",
            THREE_PHASE),
    GRID_L3_VOLTAGE(30120, UINT16, 1, Units.VOLT, GRID, "l3-voltage", VOLTAGE_ADV, "L3 Voltage", "L3 Spannung",
            THREE_PHASE),
    GRID_L1_CURRENT(30121, UINT16, 1, Units.AMPERE, GRID, "l1-current", CURRENT_ADV, "L1 Current", "L1 Strom"),
    GRID_L2_CURRENT(30122, UINT16, 1, Units.AMPERE, GRID, "l2-current", CURRENT_ADV, "L2 Current", "L2 Strom",
            THREE_PHASE),
    GRID_L3_CURRENT(30123, UINT16, 1, Units.AMPERE, GRID, "l3-current", CURRENT_ADV, "L3 Current", "L3 Strom",
            THREE_PHASE),
    GRID_L1_FREQUENCY(30124, INT16, 2, Units.HERTZ, GRID, "l1-frequency", FREQUENCY_ADV, "L1 Frequency", "L1 Frequenz"),
    GRID_L2_FREQUENCY(30125, INT16, 2, Units.HERTZ, GRID, "l2-frequency", FREQUENCY_ADV, "L2 Frequency", "L2 Frequenz",
            THREE_PHASE),
    GRID_L3_FREQUENCY(30126, INT16, 2, Units.HERTZ, GRID, "l3-frequency", FREQUENCY_ADV, "L3 Frequency", "L3 Frequenz",
            THREE_PHASE),
    TOTAL_POWER(30127, UINT32, 0, Units.WATT, GRID, "power", POWER, "Output Power", "Ausgangsleistung"),
    APPARENT_POWER(30133, INT32, 0, Units.VOLT_AMPERE, GRID, "apparent-power", APPARENT_POWER_ADV, "Apparent Power",
            "Scheinleistung"),
    REACTIVE_POWER(30135, INT32, 0, Units.VAR, GRID, "reactive-power", REACTIVE_POWER_ADV, "Reactive Power",
            "Blindleistung"),
    POWER_FACTOR(30139, INT16, 3, null, GRID, "power-factor", POWER_FACTOR_ADV, "Power Factor", "Leistungsfaktor"),

    WORK_MODE(30129, UINT16, 0, null, OVERVIEW, "work-mode", DT_WORK_MODE, "Work Mode", "Arbeitsmodus"),
    ERROR_CODES(30130, UINT32, 0, null, OVERVIEW, "error-codes", NUMBER_ADV, "Error Codes", "Fehlercodes"),
    WARNING_CODE(30132, UINT16, 0, null, OVERVIEW, "warning-code", NUMBER_ADV, "Warning Code", "Warncode"),
    TEMPERATURE(30141, INT16, 1, SIUnits.CELSIUS, OVERVIEW, "temperature", GoodWeChannelType.TEMPERATURE,
            "Inverter Temperature", "Wechselrichtertemperatur"),
    HEATSINK_TEMPERATURE(30142, INT16, 1, SIUnits.CELSIUS, OVERVIEW, "heatsink-temperature", TEMPERATURE_ADV,
            "Heatsink Temperature", "Kühlkörpertemperatur"),
    SAFETY_COUNTRY(30149, UINT16, 0, null, OVERVIEW, "safety-country", NUMBER_ADV, "Safety Country Code",
            "Ländernorm-Code"),
    BUS_VOLTAGE(30163, UINT16, 1, Units.VOLT, OVERVIEW, "bus-voltage", VOLTAGE_ADV, "Bus Voltage", "Bus-Spannung"),
    NBUS_VOLTAGE(30164, UINT16, 1, Units.VOLT, OVERVIEW, "nbus-voltage", VOLTAGE_ADV, "NBus Voltage", "NBus-Spannung"),
    DERATING_MODE(30165, UINT32, 0, null, OVERVIEW, "derating-code", NUMBER_ADV, "Derating Mode Code",
            "Leistungsreduzierung Code"),
    RSSI(30172, UINT16, 0, null, OVERVIEW, "rssi", NUMBER_ADV, "RSSI", "RSSI"),

    PV_ENERGY_TODAY(30144, UINT16, 1, Units.KILOWATT_HOUR, GoodWeChannelGroup.ENERGY, "pv-today",
            GoodWeChannelType.ENERGY, "PV Generation Today", "PV-Erzeugung heute"),
    PV_ENERGY_TOTAL(30145, UINT32, 1, Units.KILOWATT_HOUR, GoodWeChannelGroup.ENERGY, "pv-total",
            GoodWeChannelType.ENERGY, "PV Generation Total", "PV-Erzeugung gesamt"),
    HOURS_TOTAL(30147, UINT32, 0, Units.HOUR, GoodWeChannelGroup.ENERGY, "hours-total", DURATION_ADV, "Operating Hours",
            "Betriebsstunden"),

    // ===== Meter data 30195..30209 =====
    METER_POWER(30195, INT32, 0, Units.WATT, METER, "power", POWER, "Meter Active Power", "Zähler Wirkleistung"),
    METER_EXPORT_TOTAL(30197, UINT32, 3, Units.KILOWATT_HOUR, METER, "export-total", ENERGY_ADV, "Meter Export Total",
            "Zähler Einspeisung gesamt"),
    METER_IMPORT_TOTAL(30199, UINT32, 3, Units.KILOWATT_HOUR, METER, "import-total", ENERGY_ADV, "Meter Import Total",
            "Zähler Bezug gesamt"),
    METER_COMMUNICATION(30209, UINT16, 0, null, METER, "communication", DT_METER_STATUS_ADV, "Meter Communication",
            "Zähler-Kommunikation");

    private final int address;
    private final ValueType type;
    private final int decimals;
    private final @Nullable Unit<?> unit;
    private final GoodWeChannelGroup group;
    private final String channel;
    private final GoodWeChannelType channelType;
    private final String label;
    private final String labelDe;
    private final GoodWeDtFeature feature;
    private final boolean timestamp;

    GoodWeDtRegister(int address, ValueType type, int decimals, @Nullable Unit<?> unit, GoodWeChannelGroup group,
            String channel, GoodWeChannelType channelType, String label, String labelDe) {
        this(address, type, decimals, unit, group, channel, channelType, label, labelDe, ALWAYS, false);
    }

    GoodWeDtRegister(int address, ValueType type, int decimals, @Nullable Unit<?> unit, GoodWeChannelGroup group,
            String channel, GoodWeChannelType channelType, String label, String labelDe, GoodWeDtFeature feature) {
        this(address, type, decimals, unit, group, channel, channelType, label, labelDe, feature, false);
    }

    GoodWeDtRegister(int address, ValueType type, int decimals, @Nullable Unit<?> unit, GoodWeChannelGroup group,
            String channel, GoodWeChannelType channelType, String label, String labelDe, GoodWeDtFeature feature,
            boolean timestamp) {
        this.address = address;
        this.type = type;
        this.decimals = decimals;
        this.unit = unit;
        this.group = group;
        this.channel = channel;
        this.channelType = channelType;
        this.label = label;
        this.labelDe = labelDe;
        this.feature = feature;
        this.timestamp = timestamp;
    }

    public int getAddress() {
        return address;
    }

    public ValueType getType() {
        return type;
    }

    /** Number of 16-bit registers this value occupies. */
    public int getRegisterCount() {
        return timestamp ? 3 : type.getBits() / 16;
    }

    public boolean isTimestamp() {
        return timestamp;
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

    public int getDecimals() {
        return decimals;
    }

    public @Nullable Unit<?> getUnit() {
        return unit;
    }

    /**
     * The scaled value, or {@code null} if the register reports "not available": all bits set for unsigned
     * measurements (goodwe reads 0xFFFF voltages and currents as 0 and 0xFFFFFFFF powers as None), 0x7FFF or -1 for
     * temperatures (read_temp).
     */
    public @Nullable BigDecimal scaled(DecimalType raw) {
        long value = raw.longValue();
        if (unit != null && ((type == UINT16 && value == 0xFFFFL) || (type == UINT32 && value == 0xFFFFFFFFL))) {
            return null;
        }
        if (unit == SIUnits.CELSIUS && (value == Short.MAX_VALUE || value == -1)) {
            return null;
        }
        return raw.toBigDecimal().movePointLeft(decimals);
    }

    /**
     * Converts the register value into the channel state.
     *
     * @param bytes register bytes of the whole block
     * @param index register index of this value within {@code bytes}
     * @param raw the value decoded with {@link #getType()}, or {@code null} for the timestamp
     */
    public State toState(byte[] bytes, int index, @Nullable DecimalType raw) {
        if (timestamp) {
            return timestamp(bytes, index * 2);
        }
        if (raw == null) {
            return UnDefType.UNDEF;
        }
        BigDecimal value = scaled(raw);
        if (value == null) {
            return UnDefType.UNDEF;
        }
        Unit<?> localUnit = unit;
        return localUnit == null ? new DecimalType(value) : new QuantityType<>(value, localUnit);
    }

    private static State timestamp(byte[] bytes, int offset) {
        if (bytes.length < offset + 6) {
            return UnDefType.UNDEF;
        }
        try {
            LocalDateTime time = LocalDateTime.of(2000 + (bytes[offset] & 0xFF), bytes[offset + 1] & 0xFF,
                    bytes[offset + 2] & 0xFF, bytes[offset + 3] & 0xFF, bytes[offset + 4] & 0xFF,
                    bytes[offset + 5] & 0xFF);
            return new DateTimeType(time.atZone(ZoneId.systemDefault()));
        } catch (DateTimeException e) {
            return UnDefType.UNDEF;
        }
    }
}
