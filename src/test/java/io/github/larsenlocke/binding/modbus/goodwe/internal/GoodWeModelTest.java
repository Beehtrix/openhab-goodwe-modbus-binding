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

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link GoodWeModel}.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
class GoodWeModelTest {

    /** Builds the 66 bytes of registers 35000..35032. */
    static byte[] deviceInfo(int ratedPower, String serial, String model) {
        byte[] bytes = new byte[66];
        bytes[0] = 0;
        bytes[1] = 1; // modbus protocol version
        bytes[2] = (byte) (ratedPower >> 8);
        bytes[3] = (byte) ratedPower;
        put(bytes, 6, 16, serial);
        put(bytes, 22, 10, model);
        bytes[39] = 23; // ARM version
        put(bytes, 42, 12, "04029-19-S11");
        put(bytes, 54, 12, "02041-23-S00");
        return bytes;
    }

    private static void put(byte[] bytes, int offset, int length, String text) {
        byte[] ascii = text.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(ascii, 0, bytes, offset, Math.min(length, ascii.length));
        for (int i = ascii.length; i < length; i++) {
            bytes[offset + i] = ' ';
        }
    }

    @Test
    void recognizesGw15kEt() {
        GoodWeModel model = GoodWeModel.parse(deviceInfo(15000, "9015KETU224W0123", "GW15K-ET"));
        assertEquals("9015KETU224W0123", model.getSerialNumber());
        assertEquals("GW15K-ET", model.getModelName());
        assertEquals(15000, model.getRatedPower());
        assertEquals(23, model.getArmVersion());
        assertEquals("02041-23-S00", model.getArmFirmware());
        assertTrue(model.isEtFamily());
        assertEquals("205", model.getPlatform());
        assertFalse(model.isSinglePhase());
        assertTrue(model.hasPv3And4());
        assertTrue(model.hasExtendedData());
        assertFalse(model.hasBattery2());
    }

    @Test
    void smallEtHasNoStrings3And4() {
        GoodWeModel model = GoodWeModel.parse(deviceInfo(10000, "9010KETU224W0123", "GW10K-ET"));
        assertTrue(model.isEtFamily());
        assertFalse(model.hasPv3And4());
        assertFalse(model.has(GoodWeFeature.EXTENDED));
    }

    @Test
    void platform745AndBattery2() {
        GoodWeModel et20 = GoodWeModel.parse(deviceInfo(10000, "9010KETT224W0123", "GW10K-ET"));
        assertEquals("745", et20.getPlatform());
        assertTrue(et20.hasExtendedData());

        GoodWeModel big = GoodWeModel.parse(deviceInfo(29900, "929K9ETT24W00001", "GW29.9K-ET"));
        assertTrue(big.hasBattery2());
    }

    @Test
    void singlePhaseEh() {
        GoodWeModel model = GoodWeModel.parse(deviceInfo(5000, "95000EHU224W0123", "GW5000-EH"));
        assertTrue(model.isEtFamily());
        assertTrue(model.isSinglePhase());
        assertFalse(model.has(GoodWeFeature.THREE_PHASE));
    }

    @Test
    void otherFamiliesAreNotEt() {
        // DT (grid inverter) and ES (other hybrid family) use different register maps
        assertFalse(GoodWeModel.parse(deviceInfo(10000, "5010KDTU224W0123", "GW10K-DT")).isEtFamily());
        assertFalse(GoodWeModel.parse(deviceInfo(5000, "95048ESU224W0123", "GW5048-ES")).isEtFamily());
        assertFalse(GoodWeModel.parse(new byte[66]).isEtFamily());
    }

    @Test
    void tooShortIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> GoodWeModel.parse(new byte[10]));
    }
}
