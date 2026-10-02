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

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;

import org.eclipse.jdt.annotation.NonNullByDefault;

/**
 * Device information of a GoodWe inverter (registers 35000..35032) and the model/family detection derived from it.
 * <p>
 * The detection is a port of goodwe/model.py of the goodwe Python library
 * (https://github.com/marcelblijleven/goodwe): the inverter family is identified by a model tag contained in the
 * serial number. The feature flags follow ET.read_device_info() in goodwe/et.py.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public final class GoodWeModel {

    static final List<String> PLATFORM_205_MODELS = List.of("ETU", "ETL", "ETR", "BHN", "EHU", "BHU", "EHR", "BTU");
    static final List<String> PLATFORM_745_LV_MODELS = List.of("ESN", "EBN", "EMN", "SPN", "ERN", "ESC", "HLB", "HMB",
            "HBB", "EOA");
    static final List<String> PLATFORM_745_HV_MODELS = List.of("ETT", "HTA", "HUB", "AEB", "SPB", "CUB", "EUB", "HEB",
            "ERB", "BTT", "ETF", "ARB", "URB", "EBR", "NAH");
    static final List<String> PLATFORM_753_MODELS = List.of("AES", "HHI", "ABP", "EHB", "HSB", "HUA", "CUA");
    static final List<String> QIANHAI_MODELS = List.of("ETC", "BTC", "BTN");

    static final List<String> ET_MODEL_TAGS = Stream.of(PLATFORM_205_MODELS, PLATFORM_745_LV_MODELS,
            PLATFORM_745_HV_MODELS, PLATFORM_753_MODELS, QIANHAI_MODELS).flatMap(List::stream).toList();

    static final List<String> SINGLE_PHASE_MODELS = List.of("EHB", "EHU", "EHR", "HSB", "ESN", "EMN", "ERN", "EBN",
            "HLB", "HMB", "HBB", "SPN", "NAH");
    static final List<String> MPPT4_MODELS = List.of("HSB", "EHB", "GW8K-EHA-G20", "GW10K-EHA-G20");
    static final List<String> BAT_2_MODELS = List.of("25KET", "29K9ET");

    /** Number of registers of the device information block. */
    public static final int REGISTER_COUNT = 33;

    private final int modbusProtocolVersion;
    private final int ratedPower;
    private final int acOutputType;
    private final String serialNumber;
    private final String modelName;
    private final int dsp1Version;
    private final int dsp2Version;
    private final int armVersion;
    private final String firmware;
    private final String armFirmware;

    GoodWeModel(int modbusProtocolVersion, int ratedPower, int acOutputType, String serialNumber, String modelName,
            int dsp1Version, int dsp2Version, int armVersion, String firmware, String armFirmware) {
        this.modbusProtocolVersion = modbusProtocolVersion;
        this.ratedPower = ratedPower;
        this.acOutputType = acOutputType;
        this.serialNumber = serialNumber;
        this.modelName = modelName;
        this.dsp1Version = dsp1Version;
        this.dsp2Version = dsp2Version;
        this.armVersion = armVersion;
        this.firmware = firmware;
        this.armFirmware = armFirmware;
    }

    /**
     * Parses the 66 bytes of registers 35000..35032.
     *
     * @throws IllegalArgumentException if fewer bytes are given
     */
    public static GoodWeModel parse(byte[] bytes) {
        if (bytes.length < REGISTER_COUNT * 2) {
            throw new IllegalArgumentException(
                    "Device info needs " + REGISTER_COUNT * 2 + " bytes, got " + bytes.length);
        }
        return new GoodWeModel(u16(bytes, 0), u16(bytes, 2), u16(bytes, 4), ascii(bytes, 6, 16), ascii(bytes, 22, 10),
                u16(bytes, 32), u16(bytes, 34), u16(bytes, 38), ascii(bytes, 42, 12), ascii(bytes, 54, 12));
    }

    private static int u16(byte[] bytes, int offset) {
        return ((bytes[offset] & 0xFF) << 8) | (bytes[offset + 1] & 0xFF);
    }

    private static String ascii(byte[] bytes, int offset, int length) {
        // Unused characters are 0x00 or spaces; drop everything that is not printable ASCII
        return new String(bytes, offset, length, StandardCharsets.US_ASCII).replaceAll("[^\\x21-\\x7E]", "");
    }

    private boolean serialContains(List<String> tags) {
        return tags.stream().anyMatch(serialNumber::contains);
    }

    /** Whether the inverter belongs to the ET/EH/BT/BH family (platform 205/745/753) this binding supports. */
    public boolean isEtFamily() {
        return serialContains(ET_MODEL_TAGS);
    }

    public String getPlatform() {
        if (serialContains(PLATFORM_205_MODELS)) {
            return "205";
        } else if (serialContains(PLATFORM_745_LV_MODELS) || serialContains(PLATFORM_745_HV_MODELS)) {
            return "745";
        } else if (serialContains(PLATFORM_753_MODELS)) {
            return "753";
        } else if (serialContains(QIANHAI_MODELS)) {
            return "Qianhai";
        }
        return "unknown";
    }

    public boolean isSinglePhase() {
        return serialContains(SINGLE_PHASE_MODELS);
    }

    /** PV strings 3 and 4 exist (goodwe filters them out for smaller inverters without 4 MPPTs). */
    public boolean hasPv3And4() {
        return serialContains(MPPT4_MODELS) || ratedPower >= 15000;
    }

    public boolean hasBattery2() {
        return serialContains(BAT_2_MODELS) || ratedPower >= 25000;
    }

    /** MPPT data (35301..) and extended smart meter data are available. */
    public boolean hasExtendedData() {
        return getPlatform().equals("745") || ratedPower >= 15000;
    }

    public boolean has(GoodWeFeature feature) {
        return switch (feature) {
            case ALWAYS -> true;
            case THREE_PHASE -> !isSinglePhase();
            case PV3_4 -> hasPv3And4();
            case EXTENDED -> hasExtendedData();
            case BATTERY2 -> hasBattery2();
        };
    }

    public int getModbusProtocolVersion() {
        return modbusProtocolVersion;
    }

    public int getRatedPower() {
        return ratedPower;
    }

    public int getAcOutputType() {
        return acOutputType;
    }

    /** Model name, or the serial number if the inverter reports no model name (seen on platform 745). */
    public String getDisplayName() {
        return modelName.isEmpty() ? serialNumber : modelName;
    }

    public String getSerialNumber() {
        return serialNumber;
    }

    public String getModelName() {
        return modelName;
    }

    public int getDsp1Version() {
        return dsp1Version;
    }

    public int getDsp2Version() {
        return dsp2Version;
    }

    public int getArmVersion() {
        return armVersion;
    }

    public String getFirmware() {
        return firmware;
    }

    public String getArmFirmware() {
        return armFirmware;
    }

    @Override
    public String toString() {
        return modelName + " (S/N " + serialNumber + ", " + ratedPower + " W, platform " + getPlatform() + ")";
    }
}
