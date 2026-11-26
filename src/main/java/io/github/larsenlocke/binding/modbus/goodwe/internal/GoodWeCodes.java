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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.jdt.annotation.NonNullByDefault;

/**
 * Value tables of GoodWe ET inverters, from goodwe/const.py of the goodwe Python library and the GoodWe Modbus
 * protocol map (ARM745, tables 8-1, 8-9, 8-10, 8-16).
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public final class GoodWeCodes {

    private GoodWeCodes() {
    }

    private static Map<Integer, String> map(Object... pairs) {
        Map<Integer, String> result = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            result.put((Integer) pairs[i], (String) pairs[i + 1]);
        }
        return result;
    }

    /** Register 35187, WORK_MODES_ET. */
    public static final Map<Integer, String> WORK_MODES = map(0, "Wait", 1, "Normal (On-Grid)", 2, "Normal (Off-Grid)",
            3, "Fault", 4, "Flash / Firmware Update", 5, "Check");

    /** Register 35184, BATTERY_MODES. */
    public static final Map<Integer, String> BATTERY_MODES = map(0, "No Battery", 1, "Standby", 2, "Discharging", 3,
            "Charging", 4, "Waiting for Charge", 5, "Waiting for Discharge");

    /** Register 35136, GRID_MODES. */
    public static final Map<Integer, String> GRID_MODES = map(0, "Not Connected", 1, "Connected", 2, "Fault");

    /** Derived from the active power, GRID_IN_OUT_MODES. */
    public static final Map<Integer, String> GRID_DIRECTIONS = map(0, "Idle", 1, "Exporting", 2, "Importing");

    /** Registers 35148/35154/35160, LOAD_MODES. */
    public static final Map<Integer, String> LOAD_MODES = map(0, "Disconnected", 1, "Connected");

    /** Register 47511, EMSMode of goodwe/inverter.py and table 8-16 of the protocol map. */
    public static final Map<Integer, String> EMS_MODES = map(1, "Auto (Self-Use)", 2, "Charge PV", 3, "Discharge PV", 4,
            "Import AC", 5, "Export AC", 6, "Conserve", 7, "Off-Grid", 8, "Battery Standby", 9, "Buy Power", 10,
            "Sell Power", 11, "Charge Battery", 12, "Discharge Battery", 255, "Stopped");

    /** Register 47000, OperationMode of goodwe/inverter.py (without the emulated eco charge/discharge modes). */
    public static final Map<Integer, String> OPERATION_MODES = map(0, "General", 1, "Off-Grid", 2, "Backup", 3, "Eco",
            4, "Peak Shaving", 5, "Self-Use");

    /** Register 36004. */
    public static final Map<Integer, String> METER_STATUS = map(0, "Not OK", 1, "OK");

    /** Register 35189, ERROR_CODES (bit number to text; empty text = reserved bit). */
    public static final Map<Integer, String> ERROR_CODES = map(31, "Internal Communication Failure", 30,
            "EEPROM R/W Failure", 29, "Fac Failure", 28, "DSP communication failure", 27, "PhaseAngleFailure", 26, "",
            25, "Relay Check Failure", 24, "", 23, "Vac Consistency Failure", 22, "Fac Consistency Failure", 21, "", 20,
            "Back-Up Over Load", 19, "DC Injection High", 18, "Isolation Failure", 17, "Vac Failure", 16,
            "External Fan Failure", 15, "PV Over Voltage", 14, "Utility Phase Failure", 13, "Over Temperature", 12,
            "InternalFan Failure", 11, "DC Bus High", 10, "Ground I Failure", 9, "Utility Loss", 8, "AC HCT Failure", 7,
            "Relay Device Failure", 6, "GFCI Device Failure", 5, "", 4, "GFCI Consistency Failure", 3,
            "DCI Consistency Failure", 2, "", 1, "AC HCT Check Failure", 0, "GFCI Device Check Failure");

    /** Register 35220, DIAG_STATUS_CODES. */
    public static final Map<Integer, String> DIAG_STATUS_CODES = map(0, "Battery voltage low", 1, "Battery SOC low", 2,
            "Battery SOC in back", 3, "BMS: Discharge disabled", 4, "Discharge time on", 5, "Charge time on", 6,
            "Discharge Driver On", 7, "BMS: Discharge current low", 8, "APP: Discharge current too low", 9,
            "Meter communication failure", 10, "Meter connection reversed", 11, "Self-use load light", 12,
            "EMS: discharge current is zero", 13, "Discharge BUS high PV voltage", 14, "Battery Disconnected", 15,
            "Battery Overcharged", 16, "BMS: Temperature too high", 17, "BMS: Charge too high", 18,
            "BMS: Charge disabled", 19, "Self-use off", 20, "SOC delta too volatile", 21,
            "Battery self discharge too high", 22, "Battery SOC low (off-grid)", 23, "Grid wave unstable", 24,
            "Export power limit set", 25, "PF value set", 26, "Real power limit set", 27, "DC output on", 28,
            "SOC protect off", 30, "BMS: Emergency charging");

    /** Registers 37006/37012, BMS_ALARM_CODES. */
    public static final Map<Integer, String> BMS_ALARM_CODES = map(15, "Charging over-voltage 3", 14,
            "Discharging under-voltage 3", 13, "Cell temperature high 3", 12, "Communication failure 2", 11,
            "Charging circuit failure", 10, "Discharging circuit failure", 9, "Battery lock", 8, "Battery break", 7,
            "DC bus fault", 6, "Precharge fault", 5, "Discharging over-current 2", 4, "Charging over-current 2", 3,
            "Cell temperature low 2", 2, "Cell temperature high 2", 1, "Discharging under-voltage 2", 0,
            "Charging over-voltage 2");

    /** Registers 37010/37013, BMS_WARNING_CODES. */
    public static final Map<Integer, String> BMS_WARNING_CODES = map(11, "System temperature high", 10,
            "System temperature low 2", 9, "System temperature low 1", 8, "Cell imbalance", 7, "System reboot", 6,
            "Communication failure 1", 5, "Discharging over-current 1", 4, "Charging over-current 1", 3,
            "Cell temperature low 1", 2, "Cell temperature high 1", 1, "Discharging under-voltage 1", 0,
            "Charging over-voltage 1");

    // ===== DT family (goodwe/dt.py) =====

    /** DT register 30129, WORK_MODES. */
    public static final Map<Integer, String> DT_WORK_MODES = map(0, "Wait", 1, "Normal", 2, "Error", 4, "Check");

    /** DT register 30209, METER_COMMUNICATION_STATUS. */
    public static final Map<Integer, String> DT_METER_STATUS = map(1, "Normal", 2, "Disconnected");

    /** DT registers 30165/30166, DERATING_MODE_CODES; bits 11..31 are reserved. */
    public static final Map<Integer, String> DT_DERATING_CODES = deratingCodes();

    private static Map<Integer, String> deratingCodes() {
        Map<Integer, String> codes = map(0, "Overtemperature derating", 1, "Active power derating", 2,
                "Reactive power derating (PF/QU/FixQ)", 3, "Power vs frequency", 4, "PU curve", 5,
                "Export power derating", 6, "DRED derating", 7, "Limited power start derating", 8,
                "Maximum current derating", 9, "Overvoltage derating", 10, "Power calibration limit");
        for (int bit = 11; bit < 32; bit++) {
            codes.put(bit, "");
        }
        return Map.copyOf(codes);
    }

    /**
     * Texts of all set bits, like decode_bitmap in goodwe/sensor.py: unknown bits are named {@code errN}, bits with
     * an empty text (reserved) are skipped. Returns an empty string if no bit is set.
     */
    public static String decodeBitmap(long value, Map<Integer, String> texts) {
        List<String> result = new ArrayList<>();
        for (int bit = 0; bit < 32; bit++) {
            if ((value >> bit & 1) == 1) {
                String text = texts.getOrDefault(bit, "err" + bit);
                if (!text.isEmpty()) {
                    result.add(text);
                }
            }
        }
        return String.join(", ", result);
    }
}
