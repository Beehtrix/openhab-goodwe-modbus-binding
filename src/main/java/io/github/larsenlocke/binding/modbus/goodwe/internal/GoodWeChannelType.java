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

import java.util.List;
import java.util.Map;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;

/**
 * Channel types of the GoodWe inverter thing types. thing-types.xml is generated from this enum,
 * {@link GoodWeRegister} and {@link GoodWeDerivedChannel} (see ThingTypesGenerator in the tests).
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public enum GoodWeChannelType {

    // Raw register values, identical to a Modbus data thing (for configurations migrated from poller/data things)
    RAW("goodwe-raw", "Number", null, null, false, true, "Raw Value", "Plain register value without scaling or unit.",
            null, List.of(), Map.of()),
    RAW_WRITABLE("goodwe-raw-writable", "Number", null, null, false, false, "Raw Value",
            "Plain register value without scaling or unit.", null, List.of(), Map.of()),

    // Measurements
    POWER("goodwe-power", "Number:Power", "W", "%.0f %unit%", false, true, "Power", null, "Energy",
            List.of("Measurement", "Power"), Map.of()),
    POWER_ADV("goodwe-power-advanced", "Number:Power", "W", "%.0f %unit%", true, true, "Power", null, "Energy",
            List.of("Measurement", "Power"), Map.of()),
    REACTIVE_POWER_ADV("goodwe-reactive-power", "Number:Power", "var", "%.0f %unit%", true, true, "Reactive Power",
            null, "Energy", List.of("Measurement", "Power"), Map.of()),
    APPARENT_POWER_ADV("goodwe-apparent-power", "Number:Power", "VA", "%.0f %unit%", true, true, "Apparent Power", null,
            "Energy", List.of("Measurement", "Power"), Map.of()),
    VOLTAGE_ADV("goodwe-voltage", "Number:ElectricPotential", "V", "%.1f %unit%", true, true, "Voltage", null, "Energy",
            List.of("Measurement", "Voltage"), Map.of()),
    CELL_VOLTAGE_ADV("goodwe-cell-voltage", "Number:ElectricPotential", "V", "%.3f %unit%", true, true, "Cell Voltage",
            null, "Energy", List.of("Measurement", "Voltage"), Map.of()),
    CURRENT_ADV("goodwe-current", "Number:ElectricCurrent", "A", "%.1f %unit%", true, true, "Current", null, "Energy",
            List.of("Measurement", "Current"), Map.of()),
    FREQUENCY_ADV("goodwe-frequency", "Number:Frequency", "Hz", "%.2f %unit%", true, true, "Frequency", null, null,
            List.of("Measurement", "Frequency"), Map.of()),
    TEMPERATURE("goodwe-temperature", "Number:Temperature", "°C", "%.1f %unit%", false, true, "Temperature", null,
            "Temperature", List.of("Measurement", "Temperature"), Map.of()),
    TEMPERATURE_ADV("goodwe-temperature-advanced", "Number:Temperature", "°C", "%.1f %unit%", true, true, "Temperature",
            null, "Temperature", List.of("Measurement", "Temperature"), Map.of()),
    ENERGY("goodwe-energy", "Number:Energy", "kWh", "%.1f %unit%", false, true, "Energy", null, "Energy",
            List.of("Measurement", "Energy"), Map.of()),
    ENERGY_ADV("goodwe-energy-advanced", "Number:Energy", "kWh", "%.1f %unit%", true, true, "Energy", null, "Energy",
            List.of("Measurement", "Energy"), Map.of()),
    DURATION_ADV("goodwe-duration", "Number:Time", "h", "%.0f %unit%", true, true, "Duration", null, null, List.of(),
            Map.of()),
    PERCENT("goodwe-percent", "Number:Dimensionless", "%", "%.0f %unit%", false, true, "Percentage", null, null,
            List.of("Measurement"), Map.of()),
    PERCENT_ADV("goodwe-percent-advanced", "Number:Dimensionless", "%", "%.0f %unit%", true, true, "Percentage", null,
            null, List.of("Measurement"), Map.of()),
    POWER_FACTOR_ADV("goodwe-power-factor", "Number", null, "%.3f", true, true, "Power Factor", null, null, List.of(),
            Map.of()),
    NUMBER_ADV("goodwe-number", "Number", null, "%d", true, true, "Code", null, null, List.of(), Map.of()),
    TIMESTAMP_ADV("goodwe-timestamp", "DateTime", null, null, true, true, "Inverter Time",
            "Clock of the inverter at the time of the reading.", "Time", List.of(), Map.of()),
    LAST_SEEN("goodwe-last-seen", "DateTime", null, null, false, true, "Last Seen",
            "Time of the last successful poll of the inverter.", "Time", List.of("Status", "Timestamp"), Map.of()),
    TEXT("goodwe-text", "String", null, null, false, true, "Status Text", null, null, List.of(), Map.of()),
    TEXT_ADV("goodwe-text-advanced", "String", null, null, true, true, "Status Text", null, null, List.of(), Map.of()),

    // Status values with options
    WORK_MODE("goodwe-work-mode", "Number", null, null, false, true, "Work Mode", null, null, List.of(),
            GoodWeCodes.WORK_MODES),
    BATTERY_MODE("goodwe-battery-mode", "Number", null, null, false, true, "Battery Mode", null, "Battery", List.of(),
            GoodWeCodes.BATTERY_MODES),
    GRID_MODE_ADV("goodwe-grid-mode", "Number", null, null, true, true, "Grid Mode", null, null, List.of(),
            GoodWeCodes.GRID_MODES),
    GRID_DIRECTION("goodwe-grid-direction", "Number", null, null, false, true, "Grid Direction",
            "Whether power is exported to or imported from the grid.", null, List.of(), GoodWeCodes.GRID_DIRECTIONS),
    LOAD_MODE_ADV("goodwe-load-mode", "Number", null, null, true, true, "Load Mode", null, null, List.of(),
            GoodWeCodes.LOAD_MODES),
    METER_STATUS_ADV("goodwe-meter-status", "Number", null, null, true, true, "Meter Communication", null, null,
            List.of(), GoodWeCodes.METER_STATUS),
    DT_WORK_MODE("goodwe-dt-work-mode", "Number", null, null, false, true, "Work Mode", null, null, List.of(),
            GoodWeCodes.DT_WORK_MODES),
    DT_METER_STATUS_ADV("goodwe-dt-meter-status", "Number", null, null, true, true, "Meter Communication", null, null,
            List.of(), GoodWeCodes.DT_METER_STATUS),

    // Writable settings
    EMS_MODE("goodwe-ems-mode", "Number", null, null, false, false, "EMS Mode",
            "Energy management mode (table 8-16 of the GoodWe protocol). Most modes use the EMS power set value as limit or target.",
            null, List.of(), GoodWeCodes.EMS_MODES),
    OPERATION_MODE("goodwe-operation-mode", "Number", null, null, false, false, "Operation Mode",
            "Operation mode of the inverter, like the operation mode selection in the SolarGo app. Switching the mode also resets the EMS mode to Auto.",
            null, List.of(), GoodWeCodes.OPERATION_MODES),
    POWER_WRITABLE("goodwe-power-writable", "Number:Power", "W", "%.0f %unit%", false, false, "Power", null, "Energy",
            List.of("Setpoint", "Power"), Map.of()),
    PERCENT_WRITABLE("goodwe-percent-writable", "Number:Dimensionless", "%", "%.0f %unit%", false, false, "Percentage",
            null, null, List.of("Setpoint"), Map.of());

    private final String id;
    private final String itemType;
    private final @Nullable String unitHint;
    private final @Nullable String pattern;
    private final boolean advanced;
    private final boolean readOnly;
    private final String label;
    private final @Nullable String description;
    private final @Nullable String category;
    private final List<String> tags;
    private final Map<Integer, String> options;

    GoodWeChannelType(String id, String itemType, @Nullable String unitHint, @Nullable String pattern, boolean advanced,
            boolean readOnly, String label, @Nullable String description, @Nullable String category, List<String> tags,
            Map<Integer, String> options) {
        this.id = id;
        this.itemType = itemType;
        this.unitHint = unitHint;
        this.pattern = pattern;
        this.advanced = advanced;
        this.readOnly = readOnly;
        this.label = label;
        this.description = description;
        this.category = category;
        this.tags = tags;
        this.options = options;
    }

    public String getId() {
        return id;
    }

    public String getItemType() {
        return itemType;
    }

    public @Nullable String getUnitHint() {
        return unitHint;
    }

    public @Nullable String getPattern() {
        return pattern;
    }

    public boolean isAdvanced() {
        return advanced;
    }

    public boolean isReadOnly() {
        return readOnly;
    }

    public String getLabel() {
        return label;
    }

    public @Nullable String getDescription() {
        return description;
    }

    public @Nullable String getCategory() {
        return category;
    }

    public List<String> getTags() {
        return tags;
    }

    public Map<Integer, String> getOptions() {
        return options;
    }

    /** Raw channels deliver the plain register value, exactly like a Modbus data thing. */
    public boolean isRaw() {
        return this == RAW || this == RAW_WRITABLE;
    }
}
