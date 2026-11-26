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

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link GoodWeDtModel}. Serial numbers are made up; only their model tags matter.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
class GoodWeDtModelTest {

    /** Registers 30001..30040 as goodwe/dt.py reads them. */
    static byte[] deviceInfo(String serial, String model, int dsp1, int dsp2, int arm) {
        byte[] bytes = new byte[GoodWeDtModel.REGISTER_COUNT * 2];
        byte[] s = serial.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(s, 0, bytes, 6, Math.min(16, s.length));
        byte[] m = model.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(m, 0, bytes, 22, Math.min(10, m.length));
        putU16(bytes, 66, dsp1);
        putU16(bytes, 68, dsp2);
        putU16(bytes, 70, arm);
        return bytes;
    }

    private static void putU16(byte[] bytes, int offset, int value) {
        bytes[offset] = (byte) (value >> 8);
        bytes[offset + 1] = (byte) value;
    }

    @Test
    void singlePhaseDns() {
        GoodWeDtModel model = GoodWeDtModel.parse(deviceInfo("53600DSN000A0001", "GW3600D-NS", 5, 6, 0x1A));
        assertEquals("53600DSN000A0001", model.getSerialNumber());
        assertEquals("GW3600D-NS", model.getModelName());
        assertEquals("5.6.1a", model.getFirmware());
        assertTrue(model.isDtFamily());
        assertTrue(model.isSinglePhase());
        assertFalse(model.has(GoodWeDtFeature.THREE_PHASE));
        assertFalse(model.hasPv3());
        assertFalse(model.hasPv4());
    }

    @Test
    void threePhaseDt() {
        GoodWeDtModel model = GoodWeDtModel.parse(deviceInfo("5010KDTU224W0001", "GW10K-DT", 1, 1, 1));
        assertTrue(model.isDtFamily());
        assertFalse(model.isSinglePhase());
        assertTrue(model.has(GoodWeDtFeature.THREE_PHASE));
        assertFalse(model.hasPv3());
    }

    @Test
    void mppt3And4() {
        assertTrue(GoodWeDtModel.parse(deviceInfo("53000MSU000A0001", "GW3000-MS", 1, 1, 1)).hasPv3());
        assertFalse(GoodWeDtModel.parse(deviceInfo("53000MSU000A0001", "GW3000-MS", 1, 1, 1)).hasPv4());
        GoodWeDtModel kmt = GoodWeDtModel.parse(deviceInfo("5050KKMT000A0001", "GW50K-MT", 1, 1, 1));
        assertTrue(kmt.hasPv3());
        assertTrue(kmt.hasPv4());
    }

    @Test
    void etAndUnknownAreNotDt() {
        assertFalse(GoodWeDtModel.parse(deviceInfo("9015KETU224W0001", "GW15K-ET", 1, 1, 1)).isDtFamily());
        assertFalse(GoodWeDtModel.parse(new byte[80]).isDtFamily());
        assertThrows(IllegalArgumentException.class, () -> GoodWeDtModel.parse(new byte[66]));
    }

    @Test
    void emptyModelNameFallsBackToSerial() {
        GoodWeDtModel model = GoodWeDtModel.parse(deviceInfo("53600DSN000A0001", "", 1, 1, 1));
        assertEquals("53600DSN000A0001", model.getDisplayName());
    }
}
