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

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.eclipse.jdt.annotation.NonNullByDefault;

/**
 * Device information of a GoodWe DT family grid inverter (DT, MS, D-NS, XS; registers 30001..30040), parsed like
 * DT.read_device_info() in goodwe/dt.py. Model tags and feature lists follow goodwe/model.py.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public class GoodWeDtModel {

    static final List<String> DT_MODEL_TAGS = List.of("DTU", "DTS", "KMT", "MSU", "MST", "MSC", "DSN", "DTN", "DST",
            "NSU", "SSN", "SST", "SSX", "SSY", "PSB", "PSC");
    static final List<String> SINGLE_PHASE_MODELS = List.of("DSN", "DST", "NSU", "SSN", "SST", "SSX", "SSY", "MSU",
            "MST", "PSB", "PSC", "MSC");
    static final List<String> MPPT3_MODELS = List.of("MSU", "MST", "PSC", "MSC", "25KMT");
    static final List<String> MPPT4_MODELS = List.of("DTB", "KMT");

    /** Number of registers of the device information block. */
    public static final int REGISTER_COUNT = 40;

    private final String serialNumber;
    private final String modelName;
    private final int dsp1Version;
    private final int dsp2Version;
    private final int armVersion;

    GoodWeDtModel(String serialNumber, String modelName, int dsp1Version, int dsp2Version, int armVersion) {
        this.serialNumber = serialNumber;
        this.modelName = modelName;
        this.dsp1Version = dsp1Version;
        this.dsp2Version = dsp2Version;
        this.armVersion = armVersion;
    }

    /**
     * Parses the 80 bytes of registers 30001..30040.
     *
     * @throws IllegalArgumentException if fewer bytes are given
     */
    public static GoodWeDtModel parse(byte[] bytes) {
        if (bytes.length < REGISTER_COUNT * 2) {
            throw new IllegalArgumentException(
                    "Device info needs " + REGISTER_COUNT * 2 + " bytes, got " + bytes.length);
        }
        // 30004..30011 serial number, 30012..30016 model name, 30034/30035 DSP, 30036 ARM version
        return new GoodWeDtModel(ascii(bytes, 6, 16), ascii(bytes, 22, 10), u16(bytes, 66), u16(bytes, 68),
                u16(bytes, 70));
    }

    private static int u16(byte[] bytes, int offset) {
        return ((bytes[offset] & 0xFF) << 8) | (bytes[offset + 1] & 0xFF);
    }

    private static String ascii(byte[] bytes, int offset, int length) {
        return new String(bytes, offset, length, StandardCharsets.US_ASCII).replaceAll("[^\\x21-\\x7E]", "");
    }

    private boolean serialContains(List<String> tags) {
        return tags.stream().anyMatch(serialNumber::contains);
    }

    /** Whether the serial number carries a DT family model tag of the goodwe library. */
    public boolean isDtFamily() {
        return serialContains(DT_MODEL_TAGS);
    }

    public boolean isSinglePhase() {
        return serialContains(SINGLE_PHASE_MODELS);
    }

    /** PV string 4: only on 4 MPPT models (goodwe drops pv4 otherwise). */
    public boolean hasPv4() {
        return serialContains(MPPT4_MODELS);
    }

    /** PV string 3: on 3 and 4 MPPT models. */
    public boolean hasPv3() {
        return hasPv4() || serialContains(MPPT3_MODELS);
    }

    public boolean has(GoodWeDtFeature feature) {
        return switch (feature) {
            case ALWAYS -> true;
            case THREE_PHASE -> !isSinglePhase();
            case PV3 -> hasPv3();
            case PV4 -> hasPv4();
        };
    }

    public String getSerialNumber() {
        return serialNumber;
    }

    public String getModelName() {
        return modelName;
    }

    public String getDisplayName() {
        return modelName.isEmpty() ? serialNumber : modelName;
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

    /** Firmware like goodwe: {@code dsp1.dsp2.arm} with the ARM version in hex. */
    public String getFirmware() {
        return dsp1Version + "." + dsp2Version + "." + String.format("%02x", armVersion);
    }

    @Override
    public String toString() {
        return getDisplayName() + " (S/N " + serialNumber + ", firmware " + getFirmware() + ")";
    }
}
