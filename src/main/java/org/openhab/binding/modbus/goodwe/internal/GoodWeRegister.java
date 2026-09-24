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
import java.math.RoundingMode;

import javax.measure.Unit;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.io.transport.modbus.ModbusConstants.ValueType;
import org.openhab.core.library.types.DecimalType;
import org.openhab.core.library.types.QuantityType;
import org.openhab.core.library.unit.SIUnits;
import org.openhab.core.library.unit.Units;
import org.openhab.core.types.Command;
import org.openhab.core.types.State;
import org.openhab.core.types.UnDefType;

/**
 * Modbus registers of GoodWe ET/EH/BT/BH series hybrid inverters.
 * <p>
 * Addresses are the raw (0-based) register addresses as sent on the wire, exactly as GoodWe documents them and as
 * they are used in a plain openHAB Modbus {@code data} thing ({@code readStart}). The register map, value types and
 * scaling follow the goodwe Python library (https://github.com/marcelblijleven/goodwe, goodwe/et.py).
 * <p>
 * {@link GoodWeRequestPlanner} sorts by address itself; keeping the constants sorted just makes gaps in the map easy
 * to spot.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public enum GoodWeRegister {

    // --- PV strings ---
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

    // --- AC side of the inverter ---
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

    // --- Battery (inverter side) ---
    BATTERY_VOLTAGE(35180, UINT16, 1, Units.VOLT, "battery", "voltage"),
    BATTERY_CURRENT(35181, INT16, 1, Units.AMPERE, "battery", "current"),
    BATTERY_POWER(35182, INT32, 0, Units.WATT, "battery", "power"),
    BATTERY_MODE(35184, UINT16, 0, null, "battery", "mode"),
    WARNING_CODE(35185, UINT16, 0, null, "overview", "warning-code"),
    WORK_MODE(35187, UINT16, 0, null, "overview", "work-mode"),
    ERROR_CODES(35189, UINT32, 0, null, "overview", "error-codes"),

    // --- Energy counters ---
    PV_ENERGY_TOTAL(35191, UINT32, 1, Units.KILOWATT_HOUR, "energy", "pv-total"),
    PV_ENERGY_TODAY(35193, UINT32, 1, Units.KILOWATT_HOUR, "energy", "pv-today"),
    EXPORT_ENERGY_TOTAL(35195, UINT32, 1, Units.KILOWATT_HOUR, "energy", "export-total"),
    OPERATING_HOURS(35197, UINT32, 0, Units.HOUR, "energy", "operating-hours"),
    EXPORT_ENERGY_TODAY(35199, UINT16, 1, Units.KILOWATT_HOUR, "energy", "export-today"),
    IMPORT_ENERGY_TOTAL(35200, UINT32, 1, Units.KILOWATT_HOUR, "energy", "import-total"),
    IMPORT_ENERGY_TODAY(35202, UINT16, 1, Units.KILOWATT_HOUR, "energy", "import-today"),
    LOAD_ENERGY_TOTAL(35203, UINT32, 1, Units.KILOWATT_HOUR, "energy", "load-total"),
    LOAD_ENERGY_TODAY(35205, UINT16, 1, Units.KILOWATT_HOUR, "energy", "load-today"),
    BATTERY_CHARGE_TOTAL(35206, UINT32, 1, Units.KILOWATT_HOUR, "energy", "battery-charge-total"),
    BATTERY_CHARGE_TODAY(35208, UINT16, 1, Units.KILOWATT_HOUR, "energy", "battery-charge-today"),
    BATTERY_DISCHARGE_TOTAL(35209, UINT32, 1, Units.KILOWATT_HOUR, "energy", "battery-discharge-total"),
    BATTERY_DISCHARGE_TODAY(35211, UINT16, 1, Units.KILOWATT_HOUR, "energy", "battery-discharge-today"),

    // --- Extended PV data ---
    PV_POWER_TOTAL(35301, UINT32, 0, Units.WATT, "overview", "pv-power"),

    // --- External smart meter (GM1000/GM3000) ---
    METER_POWER_FACTOR(36013, INT16, 3, null, "meter", "power-factor"),
    METER_FREQUENCY(36014, UINT16, 2, Units.HERTZ, "meter", "frequency"),
    METER_L1_POWER(36019, INT32, 0, Units.WATT, "meter", "l1-power"),
    METER_L2_POWER(36021, INT32, 0, Units.WATT, "meter", "l2-power"),
    METER_L3_POWER(36023, INT32, 0, Units.WATT, "meter", "l3-power"),
    METER_TOTAL_POWER(36025, INT32, 0, Units.WATT, "meter", "total-power"),

    // --- Battery (BMS) ---
    BMS_STATUS(37002, UINT16, 0, null, "battery", "bms-status"),
    BMS_TEMPERATURE(37003, INT16, 1, SIUnits.CELSIUS, "battery", "temperature"),
    BMS_CHARGE_LIMIT(37004, UINT16, 0, Units.AMPERE, "battery", "charge-current-limit"),
    BMS_DISCHARGE_LIMIT(37005, UINT16, 0, Units.AMPERE, "battery", "discharge-current-limit"),
    BMS_SOC(37007, UINT16, 0, Units.PERCENT, "battery", "soc"),
    BMS_SOH(37008, UINT16, 0, Units.PERCENT, "battery", "soh"),

    // --- Control (writable holding registers) ---
    METER_TARGET_POWER_OFFSET(47120, INT16, 0, Units.WATT, "control", "meter-target-power-offset", true),
    EMS_MODE(47511, UINT16, 0, null, "control", "ems-mode", true),
    EMS_POWER_LIMIT(47512, UINT16, 0, Units.WATT, "control", "ems-power-limit", true);

    private final int address;
    private final ValueType type;
    private final int decimals;
    private final @Nullable Unit<?> unit;
    private final String group;
    private final String channel;
    private final boolean writable;

    GoodWeRegister(int address, ValueType type, int decimals, @Nullable Unit<?> unit, String group, String channel) {
        this(address, type, decimals, unit, group, channel, false);
    }

    GoodWeRegister(int address, ValueType type, int decimals, @Nullable Unit<?> unit, String group, String channel,
            boolean writable) {
        this.address = address;
        this.type = type;
        this.decimals = decimals;
        this.unit = unit;
        this.group = group;
        this.channel = channel;
        this.writable = writable;
    }

    public int getAddress() {
        return address;
    }

    public ValueType getType() {
        return type;
    }

    /** Number of 16-bit registers this value occupies. */
    public int getRegisterCount() {
        return type.getBits() / 16;
    }

    public String getGroup() {
        return group;
    }

    public String getChannel() {
        return channel;
    }

    /** Channel id relative to the thing, e.g. {@code battery#soc}. */
    public String getChannelId() {
        return group + "#" + channel;
    }

    public boolean isWritable() {
        return writable;
    }

    /**
     * Converts the raw register value into a channel state, applying scaling and unit.
     */
    public State toState(DecimalType raw) {
        // GoodWe reports an unavailable temperature sensor as 0x7FFF or 0xFFFF
        if (unit == SIUnits.CELSIUS && (raw.intValue() == Short.MAX_VALUE || raw.intValue() == -1)) {
            return UnDefType.UNDEF;
        }
        BigDecimal value = raw.toBigDecimal().movePointLeft(decimals);
        Unit<?> localUnit = unit;
        return localUnit == null ? new DecimalType(value) : new QuantityType<>(value, localUnit);
    }

    /**
     * Converts a command into the raw 16-bit register value to write.
     *
     * @throws IllegalArgumentException if the command is not numeric, cannot be converted to this register's unit or
     *             is out of the register's value range
     */
    public int toRawValue(Command command) {
        BigDecimal value;
        Unit<?> localUnit = unit;
        if (command instanceof QuantityType<?> quantity) {
            QuantityType<?> converted = localUnit == null ? quantity : quantity.toUnit(localUnit);
            if (converted == null) {
                throw new IllegalArgumentException(
                        "Cannot convert " + command + " to " + localUnit + " for channel " + getChannelId());
            }
            value = converted.toBigDecimal();
        } else if (command instanceof DecimalType decimal) {
            value = decimal.toBigDecimal();
        } else {
            throw new IllegalArgumentException("Unsupported command " + command + " for channel " + getChannelId());
        }

        int raw;
        try {
            raw = value.movePointRight(decimals).setScale(0, RoundingMode.HALF_UP).intValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Value " + value + " out of range for channel " + getChannelId());
        }
        int min = type == INT16 ? Short.MIN_VALUE : 0;
        int max = type == INT16 ? Short.MAX_VALUE : 0xFFFF;
        if (type != INT16 && type != UINT16) {
            throw new IllegalArgumentException("Only 16-bit registers can be written, channel " + getChannelId());
        }
        if (raw < min || raw > max) {
            throw new IllegalArgumentException(
                    "Value " + value + " out of range [" + min + ".." + max + "] for channel " + getChannelId());
        }
        return raw & 0xFFFF;
    }
}
