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

import static io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeChannelGroup.*;
import static io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeChannelType.*;
import static io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeFeature.*;
import static org.openhab.core.io.transport.modbus.ModbusConstants.ValueType.*;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Set;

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

/**
 * Modbus registers of GoodWe ET family hybrid inverters (ET, EH, BT, BH; platforms 205, 745, 753) and the channel
 * each one is published to.
 * <p>
 * Addresses are the raw register addresses as sent on the wire (the {@code readStart} of a Modbus data thing).
 * Register map, value types and scaling follow goodwe/et.py of the goodwe Python library
 * (https://github.com/marcelblijleven/goodwe). Where the GoodWe Modbus protocol map (ARM745, 2022-12-31) defines a
 * 32-bit value but the library reads only its lower 16-bit word, the 32-bit value from the protocol map is used.
 * <p>
 * The {@link GoodWeChannelGroup#COMPAT} registers are taken 1:1 from a proven poller/data thing configuration: same
 * address, {@code readValueType} and {@code writeValueType}, raw value without scaling or unit, so items migrated from
 * data things keep working unchanged. Do not add scaling or units to them.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public enum GoodWeRegister {

    // ===== Running data 35100..35181 =====
    INVERTER_TIME(35100, UINT16, 0, null, OVERVIEW, "inverter-time", TIMESTAMP_ADV, "Inverter Time",
            "Wechselrichter-Uhrzeit", ALWAYS, Decoder.TIMESTAMP, null, null),
    PV1_VOLTAGE(35103, UINT16, 1, Units.VOLT, PV, "pv1-voltage", VOLTAGE_ADV, "PV1 Voltage", "PV1 Spannung"),
    PV1_CURRENT(35104, UINT16, 1, Units.AMPERE, PV, "pv1-current", CURRENT_ADV, "PV1 Current", "PV1 Strom"),
    PV1_POWER(35105, UINT32, 0, Units.WATT, PV, "pv1-power", POWER, "PV1 Power", "PV1 Leistung"),
    PV2_VOLTAGE(35107, UINT16, 1, Units.VOLT, PV, "pv2-voltage", VOLTAGE_ADV, "PV2 Voltage", "PV2 Spannung"),
    PV2_CURRENT(35108, UINT16, 1, Units.AMPERE, PV, "pv2-current", CURRENT_ADV, "PV2 Current", "PV2 Strom"),
    PV2_POWER(35109, UINT32, 0, Units.WATT, PV, "pv2-power", POWER, "PV2 Power", "PV2 Leistung"),
    PV3_VOLTAGE(35111, UINT16, 1, Units.VOLT, PV, "pv3-voltage", VOLTAGE_ADV, "PV3 Voltage", "PV3 Spannung", PV3_4),
    PV3_CURRENT(35112, UINT16, 1, Units.AMPERE, PV, "pv3-current", CURRENT_ADV, "PV3 Current", "PV3 Strom", PV3_4),
    PV3_POWER(35113, UINT32, 0, Units.WATT, PV, "pv3-power", POWER, "PV3 Power", "PV3 Leistung", PV3_4),
    PV4_VOLTAGE(35115, UINT16, 1, Units.VOLT, PV, "pv4-voltage", VOLTAGE_ADV, "PV4 Voltage", "PV4 Spannung", PV3_4),
    PV4_CURRENT(35116, UINT16, 1, Units.AMPERE, PV, "pv4-current", CURRENT_ADV, "PV4 Current", "PV4 Strom", PV3_4),
    PV4_POWER(35117, UINT32, 0, Units.WATT, PV, "pv4-power", POWER, "PV4 Power", "PV4 Leistung", PV3_4),

    GRID_L1_VOLTAGE(35121, UINT16, 1, Units.VOLT, GRID, "l1-voltage", VOLTAGE_ADV, "L1 Voltage", "L1 Spannung"),
    GRID_L1_CURRENT(35122, UINT16, 1, Units.AMPERE, GRID, "l1-current", CURRENT_ADV, "L1 Current", "L1 Strom"),
    GRID_L1_FREQUENCY(35123, UINT16, 2, Units.HERTZ, GRID, "l1-frequency", FREQUENCY_ADV, "L1 Frequency",
            "L1 Frequenz"),
    GRID_L1_POWER(35124, INT32, 0, Units.WATT, GRID, "l1-power", POWER_ADV, "L1 Power", "L1 Leistung"),
    GRID_L2_VOLTAGE(35126, UINT16, 1, Units.VOLT, GRID, "l2-voltage", VOLTAGE_ADV, "L2 Voltage", "L2 Spannung",
            THREE_PHASE),
    GRID_L2_CURRENT(35127, UINT16, 1, Units.AMPERE, GRID, "l2-current", CURRENT_ADV, "L2 Current", "L2 Strom",
            THREE_PHASE),
    GRID_L2_FREQUENCY(35128, UINT16, 2, Units.HERTZ, GRID, "l2-frequency", FREQUENCY_ADV, "L2 Frequency", "L2 Frequenz",
            THREE_PHASE),
    GRID_L2_POWER(35129, INT32, 0, Units.WATT, GRID, "l2-power", POWER_ADV, "L2 Power", "L2 Leistung", THREE_PHASE),
    GRID_L3_VOLTAGE(35131, UINT16, 1, Units.VOLT, GRID, "l3-voltage", VOLTAGE_ADV, "L3 Voltage", "L3 Spannung",
            THREE_PHASE),
    GRID_L3_CURRENT(35132, UINT16, 1, Units.AMPERE, GRID, "l3-current", CURRENT_ADV, "L3 Current", "L3 Strom",
            THREE_PHASE),
    GRID_L3_FREQUENCY(35133, UINT16, 2, Units.HERTZ, GRID, "l3-frequency", FREQUENCY_ADV, "L3 Frequency", "L3 Frequenz",
            THREE_PHASE),
    GRID_L3_POWER(35134, INT32, 0, Units.WATT, GRID, "l3-power", POWER_ADV, "L3 Power", "L3 Leistung", THREE_PHASE),
    GRID_MODE(35136, UINT16, 0, null, OVERVIEW, "grid-mode", GRID_MODE_ADV, "Grid Mode", "Netzstatus"),
    INVERTER_POWER(35137, INT32, 0, Units.WATT, OVERVIEW, "inverter-power", POWER, "Inverter Power",
            "Wechselrichterleistung"),
    ACTIVE_POWER(35139, INT32, 0, Units.WATT, OVERVIEW, "active-power", POWER, "Active Power", "Wirkleistung"),
    REACTIVE_POWER(35141, INT32, 0, Units.VAR, OVERVIEW, "reactive-power", REACTIVE_POWER_ADV, "Reactive Power",
            "Blindleistung"),
    APPARENT_POWER(35143, INT32, 0, Units.VOLT_AMPERE, OVERVIEW, "apparent-power", APPARENT_POWER_ADV, "Apparent Power",
            "Scheinleistung"),

    BACKUP_L1_VOLTAGE(35145, UINT16, 1, Units.VOLT, BACKUP, "l1-voltage", VOLTAGE_ADV, "L1 Voltage", "L1 Spannung"),
    BACKUP_L1_CURRENT(35146, UINT16, 1, Units.AMPERE, BACKUP, "l1-current", CURRENT_ADV, "L1 Current", "L1 Strom"),
    BACKUP_L1_FREQUENCY(35147, UINT16, 2, Units.HERTZ, BACKUP, "l1-frequency", FREQUENCY_ADV, "L1 Frequency",
            "L1 Frequenz"),
    BACKUP_L1_MODE(35148, UINT16, 0, null, BACKUP, "l1-mode", LOAD_MODE_ADV, "L1 Load Mode", "L1 Lastmodus"),
    BACKUP_L1_POWER(35149, INT32, 0, Units.WATT, BACKUP, "l1-power", POWER_ADV, "L1 Power", "L1 Leistung"),
    BACKUP_L2_VOLTAGE(35151, UINT16, 1, Units.VOLT, BACKUP, "l2-voltage", VOLTAGE_ADV, "L2 Voltage", "L2 Spannung",
            THREE_PHASE),
    BACKUP_L2_CURRENT(35152, UINT16, 1, Units.AMPERE, BACKUP, "l2-current", CURRENT_ADV, "L2 Current", "L2 Strom",
            THREE_PHASE),
    BACKUP_L2_FREQUENCY(35153, UINT16, 2, Units.HERTZ, BACKUP, "l2-frequency", FREQUENCY_ADV, "L2 Frequency",
            "L2 Frequenz", THREE_PHASE),
    BACKUP_L2_MODE(35154, UINT16, 0, null, BACKUP, "l2-mode", LOAD_MODE_ADV, "L2 Load Mode", "L2 Lastmodus",
            THREE_PHASE),
    BACKUP_L2_POWER(35155, INT32, 0, Units.WATT, BACKUP, "l2-power", POWER_ADV, "L2 Power", "L2 Leistung", THREE_PHASE),
    BACKUP_L3_VOLTAGE(35157, UINT16, 1, Units.VOLT, BACKUP, "l3-voltage", VOLTAGE_ADV, "L3 Voltage", "L3 Spannung",
            THREE_PHASE),
    BACKUP_L3_CURRENT(35158, UINT16, 1, Units.AMPERE, BACKUP, "l3-current", CURRENT_ADV, "L3 Current", "L3 Strom",
            THREE_PHASE),
    BACKUP_L3_FREQUENCY(35159, UINT16, 2, Units.HERTZ, BACKUP, "l3-frequency", FREQUENCY_ADV, "L3 Frequency",
            "L3 Frequenz", THREE_PHASE),
    BACKUP_L3_MODE(35160, UINT16, 0, null, BACKUP, "l3-mode", LOAD_MODE_ADV, "L3 Load Mode", "L3 Lastmodus",
            THREE_PHASE),
    BACKUP_L3_POWER(35161, INT32, 0, Units.WATT, BACKUP, "l3-power", POWER_ADV, "L3 Power", "L3 Leistung", THREE_PHASE),
    LOAD_L1_POWER(35163, INT32, 0, Units.WATT, OVERVIEW, "load-l1-power", POWER_ADV, "Load L1", "Last L1"),
    LOAD_L2_POWER(35165, INT32, 0, Units.WATT, OVERVIEW, "load-l2-power", POWER_ADV, "Load L2", "Last L2", THREE_PHASE),
    LOAD_L3_POWER(35167, INT32, 0, Units.WATT, OVERVIEW, "load-l3-power", POWER_ADV, "Load L3", "Last L3", THREE_PHASE),
    BACKUP_TOTAL_POWER(35169, INT32, 0, Units.WATT, BACKUP, "total-power", POWER, "Backup Load", "Backup-Last"),
    LOAD_POWER(35171, INT32, 0, Units.WATT, OVERVIEW, "load-power", POWER, "Load", "Last (ohne Backup)"),
    TEMPERATURE_AIR(35174, INT16, 1, SIUnits.CELSIUS, OVERVIEW, "temperature-air", TEMPERATURE,
            "Inverter Temperature (Air)", "Temperatur (Luft)"),
    TEMPERATURE_MODULE(35175, INT16, 1, SIUnits.CELSIUS, OVERVIEW, "temperature-module", TEMPERATURE_ADV,
            "Inverter Temperature (Module)", "Temperatur (Modul)"),
    TEMPERATURE_RADIATOR(35176, INT16, 1, SIUnits.CELSIUS, OVERVIEW, "temperature-radiator", TEMPERATURE_ADV,
            "Inverter Temperature (Radiator)", "Temperatur (Kühlkörper)"),
    BUS_VOLTAGE(35178, UINT16, 1, Units.VOLT, OVERVIEW, "bus-voltage", VOLTAGE_ADV, "Bus Voltage", "Bus-Spannung"),
    NBUS_VOLTAGE(35179, UINT16, 1, Units.VOLT, OVERVIEW, "nbus-voltage", VOLTAGE_ADV, "NBus Voltage", "NBus-Spannung"),
    BATTERY_VOLTAGE(35180, UINT16, 1, Units.VOLT, BATTERY, "voltage", VOLTAGE_ADV, "Battery Voltage",
            "Batteriespannung"),
    BATTERY_CURRENT(35181, INT16, 1, Units.AMPERE, BATTERY, "current", CURRENT_ADV, "Battery Current", "Batteriestrom"),

    // ===== Running data 35182..35302 (proven poller) =====
    BATTERY_POWER(35182, INT32, 0, Units.WATT, BATTERY, "power", POWER, "Battery Power", "Batterieleistung"),
    BATTERY_MODE(35184, UINT16, 0, null, BATTERY, "mode", GoodWeChannelType.BATTERY_MODE, "Battery Mode",
            "Batteriemodus"),
    WARNING_CODE(35185, UINT16, 0, null, OVERVIEW, "warning-code", NUMBER_ADV, "Warning Code", "Warncode"),
    SAFETY_COUNTRY(35186, UINT16, 0, null, OVERVIEW, "safety-country", NUMBER_ADV, "Safety Country Code",
            "Ländereinstellung (Code)"),
    WORK_MODE(35187, UINT16, 0, null, OVERVIEW, "work-mode", GoodWeChannelType.WORK_MODE, "Work Mode",
            "Betriebszustand"),
    ERROR_CODES(35189, UINT32, 0, null, OVERVIEW, "error-code", NUMBER_ADV, "Error Code", "Fehlercode"),
    PV_ENERGY_TOTAL(35191, UINT32, 1, Units.KILOWATT_HOUR, GoodWeChannelGroup.ENERGY, "pv-total", ENERGY_ADV,
            "PV Generation Total", "PV-Erzeugung gesamt"),
    PV_ENERGY_TODAY(35193, UINT32, 1, Units.KILOWATT_HOUR, GoodWeChannelGroup.ENERGY, "pv-today",
            GoodWeChannelType.ENERGY, "PV Generation Today", "PV-Erzeugung heute"),
    EXPORT_ENERGY_TOTAL(35195, UINT32, 1, Units.KILOWATT_HOUR, GoodWeChannelGroup.ENERGY, "export-total", ENERGY_ADV,
            "Grid Export Total", "Einspeisung gesamt"),
    OPERATING_HOURS(35197, UINT32, 0, Units.HOUR, GoodWeChannelGroup.ENERGY, "operating-hours", DURATION_ADV,
            "Operating Hours", "Betriebsstunden"),
    EXPORT_ENERGY_TODAY(35199, UINT16, 1, Units.KILOWATT_HOUR, GoodWeChannelGroup.ENERGY, "export-today",
            GoodWeChannelType.ENERGY, "Grid Export Today", "Einspeisung heute"),
    IMPORT_ENERGY_TOTAL(35200, UINT32, 1, Units.KILOWATT_HOUR, GoodWeChannelGroup.ENERGY, "import-total", ENERGY_ADV,
            "Grid Import Total", "Netzbezug gesamt"),
    IMPORT_ENERGY_TODAY(35202, UINT16, 1, Units.KILOWATT_HOUR, GoodWeChannelGroup.ENERGY, "import-today",
            GoodWeChannelType.ENERGY, "Grid Import Today", "Netzbezug heute"),
    LOAD_ENERGY_TOTAL(35203, UINT32, 1, Units.KILOWATT_HOUR, GoodWeChannelGroup.ENERGY, "load-total", ENERGY_ADV,
            "Load Total", "Verbrauch gesamt"),
    LOAD_ENERGY_TODAY(35205, UINT16, 1, Units.KILOWATT_HOUR, GoodWeChannelGroup.ENERGY, "load-today",
            GoodWeChannelType.ENERGY, "Load Today", "Verbrauch heute"),
    BATTERY_CHARGE_TOTAL(35206, UINT32, 1, Units.KILOWATT_HOUR, GoodWeChannelGroup.ENERGY, "battery-charge-total",
            ENERGY_ADV, "Battery Charge Total", "Batterieladung gesamt"),
    BATTERY_CHARGE_TODAY(35208, UINT16, 1, Units.KILOWATT_HOUR, GoodWeChannelGroup.ENERGY, "battery-charge-today",
            GoodWeChannelType.ENERGY, "Battery Charge Today", "Batterieladung heute"),
    BATTERY_DISCHARGE_TOTAL(35209, UINT32, 1, Units.KILOWATT_HOUR, GoodWeChannelGroup.ENERGY, "battery-discharge-total",
            ENERGY_ADV, "Battery Discharge Total", "Batterieentladung gesamt"),
    BATTERY_DISCHARGE_TODAY(35211, UINT16, 1, Units.KILOWATT_HOUR, GoodWeChannelGroup.ENERGY, "battery-discharge-today",
            GoodWeChannelType.ENERGY, "Battery Discharge Today", "Batterieentladung heute"),
    DIAG_STATUS(35220, UINT32, 0, null, OVERVIEW, "diag-code", NUMBER_ADV, "Diagnostic Status Code",
            "Diagnosestatus (Code)"),
    BATTERY2_VOLTAGE(35262, UINT16, 1, Units.VOLT, GoodWeChannelGroup.BATTERY2, "voltage", VOLTAGE_ADV,
            "Battery 2 Voltage", "Batterie 2 Spannung", GoodWeFeature.BATTERY2),
    BATTERY2_CURRENT(35263, INT16, 1, Units.AMPERE, GoodWeChannelGroup.BATTERY2, "current", CURRENT_ADV,
            "Battery 2 Current", "Batterie 2 Strom", GoodWeFeature.BATTERY2),
    BATTERY2_POWER(35264, INT32, 0, Units.WATT, GoodWeChannelGroup.BATTERY2, "power", POWER, "Battery 2 Power",
            "Batterie 2 Leistung", GoodWeFeature.BATTERY2),
    BATTERY2_MODE(35266, UINT16, 0, null, GoodWeChannelGroup.BATTERY2, "mode", GoodWeChannelType.BATTERY_MODE,
            "Battery 2 Mode", "Batterie 2 Modus", GoodWeFeature.BATTERY2),
    PV_POWER(35301, UINT32, 0, Units.WATT, OVERVIEW, "pv-power", POWER, "PV Power", "PV-Leistung"),

    // ===== MPPT data 35337..35364 =====
    MPPT1_POWER(35337, UINT16, 0, Units.WATT, PV, "mppt1-power", POWER_ADV, "MPPT1 Power", "MPPT1 Leistung", EXTENDED),
    MPPT2_POWER(35338, UINT16, 0, Units.WATT, PV, "mppt2-power", POWER_ADV, "MPPT2 Power", "MPPT2 Leistung", EXTENDED),
    MPPT3_POWER(35339, UINT16, 0, Units.WATT, PV, "mppt3-power", POWER_ADV, "MPPT3 Power", "MPPT3 Leistung", EXTENDED),
    MPPT4_POWER(35340, UINT16, 0, Units.WATT, PV, "mppt4-power", POWER_ADV, "MPPT4 Power", "MPPT4 Leistung", EXTENDED),
    MPPT1_CURRENT(35345, UINT16, 1, Units.AMPERE, PV, "mppt1-current", CURRENT_ADV, "MPPT1 Current", "MPPT1 Strom",
            EXTENDED),
    MPPT2_CURRENT(35346, UINT16, 1, Units.AMPERE, PV, "mppt2-current", CURRENT_ADV, "MPPT2 Current", "MPPT2 Strom",
            EXTENDED),
    MPPT3_CURRENT(35347, UINT16, 1, Units.AMPERE, PV, "mppt3-current", CURRENT_ADV, "MPPT3 Current", "MPPT3 Strom",
            EXTENDED),
    MPPT4_CURRENT(35348, UINT16, 1, Units.AMPERE, PV, "mppt4-current", CURRENT_ADV, "MPPT4 Current", "MPPT4 Strom",
            EXTENDED),
    GRID_L1_REACTIVE_POWER(35353, INT32, 0, Units.VAR, GRID, "l1-reactive-power", REACTIVE_POWER_ADV,
            "L1 Reactive Power", "L1 Blindleistung", EXTENDED),
    GRID_L2_REACTIVE_POWER(35355, INT32, 0, Units.VAR, GRID, "l2-reactive-power", REACTIVE_POWER_ADV,
            "L2 Reactive Power", "L2 Blindleistung", EXTENDED_THREE_PHASE),
    GRID_L3_REACTIVE_POWER(35357, INT32, 0, Units.VAR, GRID, "l3-reactive-power", REACTIVE_POWER_ADV,
            "L3 Reactive Power", "L3 Blindleistung", EXTENDED_THREE_PHASE),
    GRID_L1_APPARENT_POWER(35359, INT32, 0, Units.VOLT_AMPERE, GRID, "l1-apparent-power", APPARENT_POWER_ADV,
            "L1 Apparent Power", "L1 Scheinleistung", EXTENDED),
    GRID_L2_APPARENT_POWER(35361, INT32, 0, Units.VOLT_AMPERE, GRID, "l2-apparent-power", APPARENT_POWER_ADV,
            "L2 Apparent Power", "L2 Scheinleistung", EXTENDED_THREE_PHASE),
    GRID_L3_APPARENT_POWER(35363, INT32, 0, Units.VOLT_AMPERE, GRID, "l3-apparent-power", APPARENT_POWER_ADV,
            "L3 Apparent Power", "L3 Scheinleistung", EXTENDED_THREE_PHASE),

    // ===== Smart meter 36000..36057 =====
    METER_COMMUNICATION(36004, UINT16, 0, null, METER, "communication", METER_STATUS_ADV, "Meter Communication",
            "Meter-Kommunikation"),
    METER_POWER_FACTOR(36013, INT16, 3, null, METER, "power-factor", POWER_FACTOR_ADV, "Power Factor",
            "Leistungsfaktor"),
    METER_FREQUENCY(36014, UINT16, 2, Units.HERTZ, METER, "frequency", FREQUENCY_ADV, "Grid Frequency", "Netzfrequenz"),
    METER_EXPORT_TOTAL(36015, FLOAT32, 3, Units.KILOWATT_HOUR, METER, "export-total", ENERGY_ADV, "Meter Export Total",
            "Zähler Einspeisung gesamt"),
    METER_IMPORT_TOTAL(36017, FLOAT32, 3, Units.KILOWATT_HOUR, METER, "import-total", ENERGY_ADV, "Meter Import Total",
            "Zähler Bezug gesamt"),
    METER_L1_POWER(36019, INT32, 0, Units.WATT, METER, "l1-power", POWER_ADV, "Grid Power L1", "Netzleistung L1"),
    METER_L2_POWER(36021, INT32, 0, Units.WATT, METER, "l2-power", POWER_ADV, "Grid Power L2", "Netzleistung L2",
            THREE_PHASE),
    METER_L3_POWER(36023, INT32, 0, Units.WATT, METER, "l3-power", POWER_ADV, "Grid Power L3", "Netzleistung L3",
            THREE_PHASE),
    METER_TOTAL_POWER(36025, INT32, 0, Units.WATT, METER, "power", POWER, "Grid Power", "Netzleistung"),
    METER_REACTIVE_POWER(36033, INT32, 0, Units.VAR, METER, "reactive-power", REACTIVE_POWER_ADV, "Reactive Power",
            "Blindleistung"),
    METER_APPARENT_POWER(36041, INT32, 0, Units.VOLT_AMPERE, METER, "apparent-power", APPARENT_POWER_ADV,
            "Apparent Power", "Scheinleistung"),
    METER_L1_VOLTAGE(36052, UINT16, 1, Units.VOLT, METER, "l1-voltage", VOLTAGE_ADV, "L1 Voltage", "L1 Spannung",
            EXTENDED),
    METER_L2_VOLTAGE(36053, UINT16, 1, Units.VOLT, METER, "l2-voltage", VOLTAGE_ADV, "L2 Voltage", "L2 Spannung",
            EXTENDED_THREE_PHASE),
    METER_L3_VOLTAGE(36054, UINT16, 1, Units.VOLT, METER, "l3-voltage", VOLTAGE_ADV, "L3 Voltage", "L3 Spannung",
            EXTENDED_THREE_PHASE),
    METER_L1_CURRENT(36055, UINT16, 1, Units.AMPERE, METER, "l1-current", CURRENT_ADV, "L1 Current", "L1 Strom",
            EXTENDED),
    METER_L2_CURRENT(36056, UINT16, 1, Units.AMPERE, METER, "l2-current", CURRENT_ADV, "L2 Current", "L2 Strom",
            EXTENDED_THREE_PHASE),
    METER_L3_CURRENT(36057, UINT16, 1, Units.AMPERE, METER, "l3-current", CURRENT_ADV, "L3 Current", "L3 Strom",
            EXTENDED_THREE_PHASE),

    // ===== BMS 37002..37023 =====
    BMS_STATUS(37002, UINT16, 0, null, BATTERY, "bms-status", NUMBER_ADV, "BMS Status", "BMS-Status"),
    BMS_TEMPERATURE(37003, INT16, 1, SIUnits.CELSIUS, BATTERY, "temperature", TEMPERATURE, "Battery Temperature",
            "Batterietemperatur"),
    BMS_CHARGE_LIMIT(37004, UINT16, 0, Units.AMPERE, BATTERY, "charge-current-limit", CURRENT_ADV,
            "Charge Current Limit", "Ladestrom-Limit"),
    BMS_DISCHARGE_LIMIT(37005, UINT16, 0, Units.AMPERE, BATTERY, "discharge-current-limit", CURRENT_ADV,
            "Discharge Current Limit", "Entladestrom-Limit"),
    BMS_ERROR_L(37006, UINT16, 0, null, BATTERY, "error-code-low", NUMBER_ADV, "BMS Error Code L", "BMS-Fehlercode L"),
    BMS_SOC(37007, UINT16, 0, Units.PERCENT, BATTERY, "soc", PERCENT, "State of Charge", "Ladezustand"),
    BMS_SOH(37008, UINT16, 0, Units.PERCENT, BATTERY, "soh", PERCENT_ADV, "State of Health", "Gesundheitszustand"),
    BMS_MODULES(37009, UINT16, 0, null, BATTERY, "modules", NUMBER_ADV, "Battery Modules", "Batteriemodule"),
    BMS_WARNING_L(37010, UINT16, 0, null, BATTERY, "warning-code-low", NUMBER_ADV, "BMS Warning Code L",
            "BMS-Warncode L"),
    BMS_ERROR_H(37012, UINT16, 0, null, BATTERY, "error-code-high", NUMBER_ADV, "BMS Error Code H", "BMS-Fehlercode H"),
    BMS_WARNING_H(37013, UINT16, 0, null, BATTERY, "warning-code-high", NUMBER_ADV, "BMS Warning Code H",
            "BMS-Warncode H"),
    BMS_MAX_CELL_TEMPERATURE(37020, INT16, 1, SIUnits.CELSIUS, BATTERY, "max-cell-temperature", TEMPERATURE_ADV,
            "Max Cell Temperature", "Max. Zelltemperatur"),
    BMS_MIN_CELL_TEMPERATURE(37021, INT16, 1, SIUnits.CELSIUS, BATTERY, "min-cell-temperature", TEMPERATURE_ADV,
            "Min Cell Temperature", "Min. Zelltemperatur"),
    BMS_MAX_CELL_VOLTAGE(37022, UINT16, 3, Units.VOLT, BATTERY, "max-cell-voltage", CELL_VOLTAGE_ADV,
            "Max Cell Voltage", "Max. Zellspannung"),
    BMS_MIN_CELL_VOLTAGE(37023, UINT16, 3, Units.VOLT, BATTERY, "min-cell-voltage", CELL_VOLTAGE_ADV,
            "Min Cell Voltage", "Min. Zellspannung"),

    // ===== BMS of battery 2, 39000..39006 =====
    BATTERY2_STATUS(39000, UINT16, 0, null, GoodWeChannelGroup.BATTERY2, "bms-status", NUMBER_ADV,
            "Battery 2 BMS Status", "Batterie 2 BMS-Status", GoodWeFeature.BATTERY2),
    BATTERY2_TEMPERATURE(39001, INT16, 1, SIUnits.CELSIUS, GoodWeChannelGroup.BATTERY2, "temperature", TEMPERATURE_ADV,
            "Battery 2 Temperature", "Batterie 2 Temperatur", GoodWeFeature.BATTERY2),
    BATTERY2_SOC(39005, UINT16, 0, Units.PERCENT, GoodWeChannelGroup.BATTERY2, "soc", PERCENT,
            "Battery 2 State of Charge", "Batterie 2 Ladezustand", GoodWeFeature.BATTERY2),
    BATTERY2_SOH(39006, UINT16, 0, Units.PERCENT, GoodWeChannelGroup.BATTERY2, "soh", PERCENT_ADV,
            "Battery 2 State of Health", "Batterie 2 Gesundheitszustand", GoodWeFeature.BATTERY2),

    // ===== Settings =====
    BATTERY_CAPACITY(45350, UINT16, 0, null, SETTINGS, "battery-capacity", NUMBER_ADV, "Battery Capacity (Ah)",
            "Batteriekapazität (Ah)"),
    BATTERY_CHARGE_VOLTAGE(45352, UINT16, 1, Units.VOLT, SETTINGS, "battery-charge-voltage", VOLTAGE_ADV,
            "Battery Max Charge Voltage", "Batterie max. Ladespannung"),
    BATTERY_CHARGE_CURRENT(45353, UINT16, 1, Units.AMPERE, SETTINGS, "battery-charge-current", CURRENT_ADV,
            "Battery Max Charge Current", "Batterie max. Ladestrom"),
    BATTERY_DISCHARGE_VOLTAGE(45354, UINT16, 1, Units.VOLT, SETTINGS, "battery-discharge-voltage", VOLTAGE_ADV,
            "Battery Min Discharge Voltage", "Batterie min. Entladespannung"),
    BATTERY_DISCHARGE_CURRENT(45355, UINT16, 1, Units.AMPERE, SETTINGS, "battery-discharge-current", CURRENT_ADV,
            "Battery Max Discharge Current", "Batterie max. Entladestrom"),
    BATTERY_DOD(45356, UINT16, 0, Units.PERCENT, CONTROL, "battery-dod", PERCENT_WRITABLE,
            "Depth of Discharge (On-Grid)", "Entladetiefe (netzgekoppelt)", ALWAYS, Decoder.INVERTED_PERCENT, UINT16,
            GoodWeWriteRule.range(0, 100)),
    BATTERY_OFFLINE_MIN_SOC(45358, UINT16, 0, Units.PERCENT, SETTINGS, "battery-offline-min-soc", PERCENT_ADV,
            "Min SOC (Off-Grid)", "Min. Ladezustand (netzunabhängig)"),
    POWER_FACTOR_SETTING(45482, UINT16, 2, null, SETTINGS, "power-factor", POWER_FACTOR_ADV, "Fixed Power Factor",
            "Fester Leistungsfaktor"),
    OPERATION_MODE(47000, UINT16, 0, null, CONTROL, "operation-mode", GoodWeChannelType.OPERATION_MODE,
            "Operation Mode", "Betriebsart", ALWAYS, Decoder.SCALED, UINT16,
            GoodWeWriteRule.oneOf(GoodWeCodes.OPERATION_MODES.keySet())),
    API_TIMEOUT_ENABLED(47117, UINT16, 0, null, SETTINGS, "remote-timeout-enabled", NUMBER_ADV,
            "Remote Control Timeout Enabled", "Fernsteuerungs-Timeout aktiv"),
    API_TIMEOUT(47118, UINT16, 0, null, SETTINGS, "remote-timeout", NUMBER_ADV, "Remote Control Timeout (min)",
            "Fernsteuerungs-Timeout (min)"),
    METER_TARGET_POWER_OFFSET(47120, INT16, 0, Units.WATT, CONTROL, "meter-target-power-offset", POWER_WRITABLE,
            "Meter Target Power Offset", "Regelziel-Offset Netzleistung", ALWAYS, Decoder.SCALED, INT16,
            GoodWeWriteRule.ratedPower(true)),
    SOC_PROTECTION(47500, UINT16, 0, null, SETTINGS, "soc-protection", NUMBER_ADV, "Battery SOC Protection",
            "Batterie-SOC-Schutz"),
    EXPORT_LIMIT_ENABLED(47509, UINT16, 0, null, SETTINGS, "export-limit-enabled", NUMBER_ADV,
            "Grid Export Limit Enabled", "Einspeisebegrenzung aktiv"),
    EXPORT_LIMIT(47510, INT16, 0, Units.WATT, CONTROL, "export-limit", POWER_WRITABLE, "Grid Export Limit",
            "Einspeisebegrenzung", ALWAYS, Decoder.SCALED, INT16, GoodWeWriteRule.ratedPower(false)),
    EMS_MODE(47511, UINT16, 0, null, CONTROL, "ems-mode", GoodWeChannelType.EMS_MODE, "EMS Mode", "EMS-Modus", ALWAYS,
            Decoder.SCALED, UINT16, GoodWeWriteRule.oneOf(GoodWeCodes.EMS_MODES.keySet())),
    EMS_POWER_SET(47512, UINT16, 0, Units.WATT, CONTROL, "ems-power-set", POWER_WRITABLE, "EMS Power Set",
            "EMS-Leistungsvorgabe", ALWAYS, Decoder.SCALED, UINT16, GoodWeWriteRule.ratedPower(false)),

    // ===== Compatibility: exactly the data things of the proven PV.things configuration =====
    COMPAT_BATTERY_POWER(35182, INT32, COMPAT, "battery-power", "Batterieladeleistung", null),
    COMPAT_BATTERY_MODE(35184, UINT16, COMPAT, "battery-mode", "Batterielademodus", null),
    COMPAT_WORK_MODE(35187, UINT16, COMPAT, "work-mode", "Systemstatus", null),
    COMPAT_PV_ENERGY_TODAY(35193, UINT32, COMPAT, "pv-today", "PV Tagesproduktion", null),
    COMPAT_BATTERY_CHARGE_TODAY(35208, UINT16, COMPAT, "battery-charge-today", "Batterieladung Day", null),
    COMPAT_BATTERY_DISCHARGE_TODAY(35211, UINT16, COMPAT, "battery-discharge-today", "BatterieEntladung Day", null),
    COMPAT_PV_POWER(35301, UINT32, COMPAT, "pv-power", "Erzeugungsleistung", null),
    COMPAT_METER_TOTAL_POWER(36025, INT32, COMPAT, "meter-total-power", "Netzeinspeisung", null),
    COMPAT_BMS_STATUS(37002, UINT16, COMPAT, "bms-status", "Batterie Status", null),
    COMPAT_BMS_CHARGE_LIMIT(37004, UINT16, COMPAT, "bms-charge-limit", "Batterieladelimit", null),
    COMPAT_BMS_DISCHARGE_LIMIT(37005, UINT16, COMPAT, "bms-discharge-limit", "Batterieentladelimit", null),
    COMPAT_BMS_SOC(37007, UINT16, COMPAT, "battery-soc", "Batterie State of Charge", null),
    COMPAT_BMS_SOH(37008, UINT16, COMPAT, "battery-soh", "Batterie State of Health", null),
    COMPAT_METER_TARGET_POWER_OFFSET(47120, INT16, COMPAT, "meter-target-power-offset", "BezugEinspeisungAbgleich",
            INT16),
    COMPAT_EMS_MODE(47511, UINT16, COMPAT, "ems-mode", "Lademodus Batterie", INT16),
    COMPAT_EMS_POWER_SET(47512, UINT16, COMPAT, "ems-power-set", "batteryEMSPowerSet", INT16);

    /** How the register value becomes a channel state. */
    public enum Decoder {
        /** Plain decoded number, identical to a Modbus data thing. */
        RAW,
        /** Scaled by 10^-decimals, with unit if given. Temperatures of 0x7FFF / -1 mean "no sensor". */
        SCALED,
        /** Three registers: year-2000, month, day, hour, minute, second (one byte each), inverter local time. */
        TIMESTAMP,
        /** Percentage shown as 100 - value (depth of discharge stored as minimum SOC). */
        INVERTED_PERCENT
    }

    private final int address;
    private final ValueType type;
    private final int decimals;
    private final @Nullable Unit<?> unit;
    private final GoodWeChannelGroup group;
    private final String channel;
    private final GoodWeChannelType channelType;
    private final String label;
    private final String labelDe;
    private final GoodWeFeature feature;
    private final Decoder decoder;
    private final @Nullable ValueType writeType;
    private final @Nullable GoodWeWriteRule writeRule;

    /** Read-only register available on all models. */
    GoodWeRegister(int address, ValueType type, int decimals, @Nullable Unit<?> unit, GoodWeChannelGroup group,
            String channel, GoodWeChannelType channelType, String label, String labelDe) {
        this(address, type, decimals, unit, group, channel, channelType, label, labelDe, ALWAYS);
    }

    /** Read-only register that needs a model feature. */
    GoodWeRegister(int address, ValueType type, int decimals, @Nullable Unit<?> unit, GoodWeChannelGroup group,
            String channel, GoodWeChannelType channelType, String label, String labelDe, GoodWeFeature feature) {
        this(address, type, decimals, unit, group, channel, channelType, label, labelDe, feature, Decoder.SCALED, null,
                null);
    }

    /** Compatibility register: raw value, written like a Modbus data thing with {@code writeValueType}. */
    GoodWeRegister(int address, ValueType type, GoodWeChannelGroup group, String channel, String label,
            @Nullable ValueType writeType) {
        this(address, type, 0, null, group, channel, writeType == null ? RAW : RAW_WRITABLE, label, label, ALWAYS,
                Decoder.RAW, writeType, writeType == null ? null : compatRule(address));
    }

    GoodWeRegister(int address, ValueType type, int decimals, @Nullable Unit<?> unit, GoodWeChannelGroup group,
            String channel, GoodWeChannelType channelType, String label, String labelDe, GoodWeFeature feature,
            Decoder decoder, @Nullable ValueType writeType, @Nullable GoodWeWriteRule writeRule) {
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
        this.decoder = decoder;
        this.writeType = writeType;
        this.writeRule = writeRule;
    }

    /** Value checks of the writable compatibility registers, the same as their typed counterparts. */
    private static GoodWeWriteRule compatRule(int address) {
        return switch (address) {
            case 47511 -> GoodWeWriteRule.oneOf(Set.copyOf(GoodWeCodes.EMS_MODES.keySet()));
            case 47512 -> GoodWeWriteRule.ratedPower(false);
            default -> GoodWeWriteRule.ratedPower(true);
        };
    }

    public int getAddress() {
        return address;
    }

    public ValueType getType() {
        return type;
    }

    /** Number of 16-bit registers this value occupies. */
    public int getRegisterCount() {
        return decoder == Decoder.TIMESTAMP ? 3 : type.getBits() / 16;
    }

    public GoodWeChannelGroup getGroup() {
        return group;
    }

    public String getChannel() {
        return channel;
    }

    /** Channel id relative to the thing, e.g. {@code battery#soc}. */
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

    public GoodWeFeature getFeature() {
        return feature;
    }

    public Decoder getDecoder() {
        return decoder;
    }

    public int getDecimals() {
        return decimals;
    }

    public @Nullable Unit<?> getUnit() {
        return unit;
    }

    /** Value type used for writing, or {@code null} for read-only registers. */
    public @Nullable ValueType getWriteType() {
        return writeType;
    }

    public @Nullable GoodWeWriteRule getWriteRule() {
        return writeRule;
    }

    public boolean isWritable() {
        return writeType != null;
    }

    /**
     * Converts the register bytes into the channel state.
     *
     * @param bytes register bytes of the whole block
     * @param index register index of this value within {@code bytes}
     * @param raw the value decoded with {@link #getType()}, or {@code null} for {@link Decoder#TIMESTAMP}
     */
    public State toState(byte[] bytes, int index, @Nullable DecimalType raw) {
        if (decoder == Decoder.TIMESTAMP) {
            return timestamp(bytes, index * 2);
        }
        if (raw == null) {
            return UnDefType.UNDEF;
        }
        switch (decoder) {
            case RAW:
                return raw;
            case INVERTED_PERCENT:
                return new QuantityType<>(BigDecimal.valueOf(100).subtract(raw.toBigDecimal()), Units.PERCENT);
            default:
                break;
        }
        Unit<?> localUnit = unit;
        // GoodWe reports an unavailable temperature sensor as 0x7FFF or 0xFFFF (like read_temp in goodwe/sensor.py)
        if (localUnit == SIUnits.CELSIUS && (raw.intValue() == Short.MAX_VALUE || raw.intValue() == -1)) {
            return UnDefType.UNDEF;
        }
        BigDecimal value = raw.toBigDecimal().movePointLeft(decimals);
        return localUnit == null ? new DecimalType(value) : new QuantityType<>(value, localUnit);
    }

    /**
     * Converts a value given in the channel's unit into the raw register value to write.
     */
    public long toRawValue(BigDecimal channelValue) {
        BigDecimal value = decoder == Decoder.INVERTED_PERCENT ? BigDecimal.valueOf(100).subtract(channelValue)
                : channelValue;
        return value.movePointRight(decimals).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact();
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
