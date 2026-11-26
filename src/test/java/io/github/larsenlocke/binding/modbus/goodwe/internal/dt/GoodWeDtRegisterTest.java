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

import java.util.HashSet;
import java.util.Set;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;
import org.openhab.core.library.types.DecimalType;
import org.openhab.core.library.types.QuantityType;
import org.openhab.core.library.unit.SIUnits;
import org.openhab.core.library.unit.Units;
import org.openhab.core.types.UnDefType;

/**
 * Tests for {@link GoodWeDtRegister} and {@link GoodWeDtPollBlock}.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
class GoodWeDtRegisterTest {

    @Test
    void everyRegisterIsInExactlyOneBlock() {
        for (GoodWeDtRegister register : GoodWeDtRegister.values()) {
            int blocks = 0;
            for (GoodWeDtPollBlock block : GoodWeDtPollBlock.values()) {
                if (block.contains(register)) {
                    blocks++;
                }
            }
            assertEquals(1, blocks, register.name());
        }
    }

    @Test
    void blocksAreTheRequestsOfGoodweDtPy() {
        // _READ_RUNNING_DATA = read_command(0x7594, 0x0049), _READ_METER_DATA = read_command(0x75F3, 0xF)
        assertEquals(0x7594, GoodWeDtPollBlock.RUNNING.getStart());
        assertEquals(0x49, GoodWeDtPollBlock.RUNNING.getLength());
        assertEquals(0x75F3, GoodWeDtPollBlock.METER.getStart());
        assertEquals(0xF, GoodWeDtPollBlock.METER.getLength());
    }

    @Test
    void channelIdsAreUnique() {
        Set<String> ids = new HashSet<>();
        for (GoodWeDtRegister register : GoodWeDtRegister.values()) {
            assertTrue(ids.add(register.getChannelId()), "duplicate " + register.getChannelId());
        }
        for (GoodWeDtDerivedChannel derived : GoodWeDtDerivedChannel.values()) {
            assertTrue(ids.add(derived.getChannelId()), "duplicate " + derived.getChannelId());
        }
    }

    @Test
    void scaling() {
        byte[] none = new byte[2];
        assertEquals(new QuantityType<>(new java.math.BigDecimal("231.5"), Units.VOLT),
                GoodWeDtRegister.GRID_L1_VOLTAGE.toState(none, 0, new DecimalType(2315)));
        assertEquals(new QuantityType<>(new java.math.BigDecimal("50.02"), Units.HERTZ),
                GoodWeDtRegister.GRID_L1_FREQUENCY.toState(none, 0, new DecimalType(5002)));
        assertEquals(new QuantityType<>(new java.math.BigDecimal("12.345"), Units.KILOWATT_HOUR),
                GoodWeDtRegister.METER_EXPORT_TOTAL.toState(none, 0, new DecimalType(12345)));
        assertEquals(new DecimalType(new java.math.BigDecimal("0.998")),
                GoodWeDtRegister.POWER_FACTOR.toState(none, 0, new DecimalType(998)));
    }

    @Test
    void notAvailableValuesAreUndef() {
        byte[] none = new byte[2];
        assertEquals(UnDefType.UNDEF, GoodWeDtRegister.PV1_VOLTAGE.toState(none, 0, new DecimalType(0xFFFF)));
        assertEquals(UnDefType.UNDEF, GoodWeDtRegister.TOTAL_POWER.toState(none, 0, new DecimalType(0xFFFFFFFFL)));
        assertEquals(UnDefType.UNDEF, GoodWeDtRegister.TEMPERATURE.toState(none, 0, new DecimalType(-1)));
        assertEquals(new QuantityType<>(new java.math.BigDecimal("41.2"), SIUnits.CELSIUS),
                GoodWeDtRegister.TEMPERATURE.toState(none, 0, new DecimalType(412)));
        // Codes keep all bits
        assertEquals(new DecimalType(0xFFFF), GoodWeDtRegister.WARNING_CODE.toState(none, 0, new DecimalType(0xFFFF)));
    }
}
