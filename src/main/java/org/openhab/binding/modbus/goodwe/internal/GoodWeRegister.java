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

import static org.openhab.core.io.transport.modbus.ModbusConstants.ValueType.*;

import java.math.BigDecimal;

import javax.measure.Unit;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.io.transport.modbus.ModbusConstants.ValueType;
import org.openhab.core.library.types.DecimalType;
import org.openhab.core.library.types.QuantityType;
import org.openhab.core.library.unit.SIUnits;
import org.openhab.core.library.unit.Units;
import org.openhab.core.types.State;
import org.openhab.core.types.UnDefType;

/**
 * Modbus registers of GoodWe ET series hybrid inverters.
 * <p>
 * Addresses are the raw register addresses as sent on the wire (the {@code readStart} of a Modbus data thing).
 * <p>
 * There are two kinds of registers:
 * <ul>
 * <li><b>Raw</b> (no unit): taken 1:1 from the proven hand-written configuration (PV.things) with the same
 * {@code readValueType} / {@code writeValueType}. They deliver exactly the number a Modbus data thing delivers, so
 * existing items and rules keep working unchanged. Do not add scaling or units to these.</li>
 * <li><b>Additional</b> (with unit): further registers from the goodwe Python library
 * (https://github.com/marcelblijleven/goodwe, goodwe/et.py), scaled and with units.</li>
 * </ul>
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public enum GoodWeRegister {

    // --- PV strings (additional) ---
    PV1_VOLTAGE(35103, UINT16, 1, Units.VOLT, "pv", "pv1-voltage"),
    PV1_CURRENT(35104, UINT16, 1, Units.AMPERE, "pv", "pv1-current"),
    PV1_POWER(35105, UINT32, 0, Units.WATT, "pv", "pv1-power"),
    PV2_VOLTAGE(35107, UINT16, 1, Units.VOLT, "pv", "pv2-voltage"),
    PV2_CURRENT(35108, UINT16, 1, Units.AMPERE, "pv", "pv2-current"),
    PV2_POWER(35109, UINT32, 0, Units.WATT, "pv", "pv2-power"),
    PV3_VOLTAGE(35111, UINT16, 1, Units.VOLT, "pv", "pv3-voltage"),
    PV3_CURRENT(35112, UINT16, 1, Units.AMPERE, "pv", "pv3-current"),
    PV3_POWER(35113, UINT32, 0, Units.WATT, "pv", "pv3-power"),
    PV4_VOLTAGE(35115, UINT16, 1, Units.VOLT, "pv", "pv4-voltage"),
    PV4_CURRENT(35116, UINT16, 1, Units.AMPERE, "pv", "pv4-current"),
    PV4_POWER(35117, UINT32, 0, Units.WATT, "pv", "pv4-power"),

    // --- AC output of the inverter (additional) ---
    GRID_L1_VOLTAGE(35121, UINT16, 1, Units.VOLT, "grid", "l1-voltage"),
    GRID_L1_CURRENT(35122, UINT16, 1, Units.AMPERE, "grid", "l1-current"),
    GRID_L1_FREQUENCY(35123, UINT16, 2, Units.HERTZ, "grid", "l1-frequency"),
    GRID_L1_POWER(35125, INT16, 0, Units.WATT, "grid", "l1-power"),
    GRID_L2_VOLTAGE(35126, UINT16, 1, Units.VOLT, "grid", "l2-voltage"),
    GRID_L2_CURRENT(35127, UINT16, 1, Units.AMPERE, "grid", "l2-current"),
    GRID_L2_FREQUENCY(35128, UINT16, 2, Units.HERTZ, "grid", "l2-frequency"),
    GRID_L2_POWER(35130, INT16, 0, Units.WATT, "grid", "l2-power"),
    GRID_L3_VOLTAGE(35131, UINT16, 1, Units.VOLT, "grid", "l3-voltage"),
    GRID_L3_CURRENT(35132, UINT16, 1, Units.AMPERE, "grid", "l3-current"),
    GRID_L3_FREQUENCY(35133, UINT16, 2, Units.HERTZ, "grid", "l3-frequency"),
    GRID_L3_POWER(35135, INT16, 0, Units.WATT, "grid", "l3-power"),
    GRID_MODE(35136, UINT16, 0, null, "overview", "grid-mode"),
    TOTAL_INVERTER_POWER(35138, INT16, 0, Units.WATT, "overview", "inverter-power"),
    ACTIVE_POWER(35140, INT16, 0, Units.WATT, "overview", "active-power"),
    BACKUP_LOAD_POWER(35170, INT16, 0, Units.WATT, "overview", "backup-load-power"),
    LOAD_POWER(35172, INT16, 0, Units.WATT, "overview", "load-power"),
    TEMPERATURE_AIR(35174, INT16, 1, SIUnits.CELSIUS, "overview", "temperature-air"),
    TEMPERATURE_RADIATOR(35176, INT16, 1, SIUnits.CELSIUS, "overview", "temperature-radiator"),
    BATTERY_VOLTAGE(35180, UINT16, 1, Units.VOLT, "battery", "voltage"),
    BATTERY_CURRENT(35181, INT16, 1, Units.AMPERE, "battery", "current"),

    // --- Proven poller 35182 (length 121) ---
    BATTERY_POWER(35182, INT32, "battery", "power"), // raw, PV.things "Batterieladeleistung"
    BATTERY_MODE(35184, UINT16, "battery", "mode"), // raw, PV.things "Batterielademodus"
    WARNING_CODE(35185, UINT16, 0, null, "overview", "warning-code"),
    WORK_MODE(35187, UINT16, "overview", "work-mode"), // raw, PV.things "Systemstatus"
    ERROR_CODES(35189, UINT32, 0, null, "overview", "error-codes"),
    PV_ENERGY_TOTAL(35191, UINT32, 1, Units.KILOWATT_HOUR, "energy", "pv-total"),
    PV_ENERGY_TODAY(35193, UINT32, "energy", "pv-today"), // raw, PV.things "PV Tagesproduktion"
    EXPORT_ENERGY_TOTAL(35195, UINT32, 1, Units.KILOWATT_HOUR, "energy", "export-total"),
    OPERATING_HOURS(35197, UINT32, 0, Units.HOUR, "energy", "operating-hours"),
    EXPORT_ENERGY_TODAY(35199, UINT16, 1, Units.KILOWATT_HOUR, "energy", "export-today"),
    IMPORT_ENERGY_TOTAL(35200, UINT32, 1, Units.KILOWATT_HOUR, "energy", "import-total"),
    IMPORT_ENERGY_TODAY(35202, UINT16, 1, Units.KILOWATT_HOUR, "energy", "import-today"),
    LOAD_ENERGY_TOTAL(35203, UINT32, 1, Units.KILOWATT_HOUR, "energy", "load-total"),
    LOAD_ENERGY_TODAY(35205, UINT16, 1, Units.KILOWATT_HOUR, "energy", "load-today"),
    BATTERY_CHARGE_TOTAL(35206, UINT32, 1, Units.KILOWATT_HOUR, "energy", "battery-charge-total"),
    BATTERY_CHARGE_TODAY(35208, UINT16, "energy", "battery-charge-today"), // raw, PV.things "Batterieladung Day"
    BATTERY_DISCHARGE_TOTAL(35209, UINT32, 1, Units.KILOWATT_HOUR, "energy", "battery-discharge-total"),
    BATTERY_DISCHARGE_TODAY(35211, UINT16, "energy", "battery-discharge-today"), // raw, "BatterieEntladung Day"
    PV_POWER(35301, UINT32, "overview", "pv-power"), // raw, PV.things "Erzeugungsleistung"

    // --- Smart meter per phase (additional) ---
    METER_POWER_FACTOR(36013, INT16, 3, null, "meter", "power-factor"),
    METER_FREQUENCY(36014, UINT16, 2, Units.HERTZ, "meter", "frequency"),
    METER_L1_POWER(36019, INT32, 0, Units.WATT, "meter", "l1-power"),
    METER_L2_POWER(36021, INT32, 0, Units.WATT, "meter", "l2-power"),
    METER_L3_POWER(36023, INT32, 0, Units.WATT, "meter", "l3-power"),

    // --- Proven poller 36025 (length 2) ---
    METER_TOTAL_POWER(36025, INT32, "meter", "total-power"), // raw, PV.things "Netzeinspeisung"

    // --- Proven poller 37002 (length 12) ---
    BMS_STATUS(37002, UINT16, "battery", "bms-status"), // raw, PV.things "Batterie Status"
    BMS_TEMPERATURE(37003, INT16, 1, SIUnits.CELSIUS, "battery", "temperature"),
    BMS_CHARGE_LIMIT(37004, UINT16, "battery", "charge-limit"), // raw, PV.things "Batterieladelimit"
    BMS_DISCHARGE_LIMIT(37005, UINT16, "battery", "discharge-limit"), // raw, PV.things "Batterieentladelimit"
    BMS_SOC(37007, UINT16, "battery", "soc"), // raw, PV.things "Batterie State of Charge"
    BMS_SOH(37008, UINT16, "battery", "soh"), // raw, PV.things "Batterie State of Health"

    // --- Proven poller 47120 (length 8) ---
    METER_TARGET_POWER_OFFSET(47120, INT16, "control", "meter-target-power-offset", INT16), // "BezugEinspeisungAbgleich"

    // --- Proven poller 47511 (length 16) ---
    EMS_MODE(47511, UINT16, "control", "ems-mode", INT16), // raw, PV.things "Lademodus Batterie"
    EMS_POWER_SET(47512, UINT16, "control", "ems-power-set", INT16); // raw, PV.things "batteryEMSPowerSet"

    private final int address;
    private final ValueType readType;
    private final int decimals;
    private final @Nullable Unit<?> unit;
    private final String group;
    private final String channel;
    private final @Nullable ValueType writeType;

    /** Raw read-only register, delivered exactly like a Modbus data thing. */
    GoodWeRegister(int address, ValueType readType, String group, String channel) {
        this(address, readType, 0, null, group, channel, null);
    }

    /** Raw writable register, written like a Modbus data thing with the given {@code writeValueType}. */
    GoodWeRegister(int address, ValueType readType, String group, String channel, ValueType writeType) {
        this(address, readType, 0, null, group, channel, writeType);
    }

    /** Additional read-only register, scaled by 10^-decimals and with an optional unit. */
    GoodWeRegister(int address, ValueType readType, int decimals, @Nullable Unit<?> unit, String group,
            String channel) {
        this(address, readType, decimals, unit, group, channel, null);
    }

    GoodWeRegister(int address, ValueType readType, int decimals, @Nullable Unit<?> unit, String group, String channel,
            @Nullable ValueType writeType) {
        this.address = address;
        this.readType = readType;
        this.decimals = decimals;
        this.unit = unit;
        this.group = group;
        this.channel = channel;
        this.writeType = writeType;
    }

    public int getAddress() {
        return address;
    }

    public ValueType getReadType() {
        return readType;
    }

    /** Value type used for writing, or {@code null} for read-only registers. */
    public @Nullable ValueType getWriteType() {
        return writeType;
    }

    /** Number of 16-bit registers this value occupies. */
    public int getRegisterCount() {
        return readType.getBits() / 16;
    }

    /** Channel id relative to the thing, e.g. {@code battery#soc}. */
    public String getChannelId() {
        return group + "#" + channel;
    }

    /** Converts the decoded register value into the channel state. */
    public State toState(DecimalType raw) {
        Unit<?> localUnit = unit;
        if (localUnit == null && decimals == 0) {
            return raw; // raw register: identical to a Modbus data thing
        }
        // GoodWe reports an unavailable temperature sensor as 0x7FFF or 0xFFFF
        if (localUnit == SIUnits.CELSIUS && (raw.intValue() == Short.MAX_VALUE || raw.intValue() == -1)) {
            return UnDefType.UNDEF;
        }
        BigDecimal value = raw.toBigDecimal().movePointLeft(decimals);
        return localUnit == null ? new DecimalType(value) : new QuantityType<>(value, localUnit);
    }
}
