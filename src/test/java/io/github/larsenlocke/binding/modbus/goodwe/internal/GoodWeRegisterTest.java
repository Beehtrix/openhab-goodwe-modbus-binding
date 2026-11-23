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

import static org.junit.jupiter.api.Assertions.*;
import static org.openhab.core.io.transport.modbus.ModbusConstants.ValueType.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.Test;
import org.openhab.core.io.transport.modbus.ModbusBitUtilities;
import org.openhab.core.io.transport.modbus.ModbusConstants;
import org.openhab.core.io.transport.modbus.ModbusConstants.ValueType;
import org.openhab.core.io.transport.modbus.ModbusRegisterArray;
import org.openhab.core.library.types.DateTimeType;
import org.openhab.core.library.types.DecimalType;
import org.openhab.core.library.types.QuantityType;
import org.openhab.core.library.types.StringType;
import org.openhab.core.library.unit.SIUnits;
import org.openhab.core.library.unit.Units;
import org.openhab.core.types.State;
import org.openhab.core.types.UnDefType;

/**
 * Tests for {@link GoodWeRegister}, {@link GoodWePollBlock}, {@link GoodWeDerivedChannel} and {@link GoodWeWriteRule}.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
class GoodWeRegisterTest {

    /** One data thing of the proven PV.things configuration. */
    private record DataThing(GoodWeRegister register, int readStart, ValueType readValueType,
            @Nullable ValueType writeValueType, int pollerStart, int pollerLength) {
    }

    /** Every data thing of PV.things, including the commented-out ones inside active pollers. */
    private static final DataThing[] PV_THINGS = {
            new DataThing(GoodWeRegister.COMPAT_BATTERY_POWER, 35182, INT32, null, 35182, 121),
            new DataThing(GoodWeRegister.COMPAT_BATTERY_MODE, 35184, UINT16, null, 35182, 121),
            new DataThing(GoodWeRegister.COMPAT_WORK_MODE, 35187, UINT16, null, 35182, 121),
            new DataThing(GoodWeRegister.COMPAT_PV_ENERGY_TODAY, 35193, UINT32, null, 35182, 121),
            new DataThing(GoodWeRegister.COMPAT_BATTERY_CHARGE_TODAY, 35208, UINT16, null, 35182, 121),
            new DataThing(GoodWeRegister.COMPAT_BATTERY_DISCHARGE_TODAY, 35211, UINT16, null, 35182, 121),
            new DataThing(GoodWeRegister.COMPAT_PV_POWER, 35301, UINT32, null, 35182, 121),
            new DataThing(GoodWeRegister.COMPAT_METER_TOTAL_POWER, 36025, INT32, null, 36025, 2),
            new DataThing(GoodWeRegister.COMPAT_BMS_STATUS, 37002, UINT16, null, 37002, 12),
            new DataThing(GoodWeRegister.COMPAT_BMS_CHARGE_LIMIT, 37004, UINT16, null, 37002, 12),
            new DataThing(GoodWeRegister.COMPAT_BMS_DISCHARGE_LIMIT, 37005, UINT16, null, 37002, 12),
            new DataThing(GoodWeRegister.COMPAT_BMS_SOC, 37007, UINT16, null, 37002, 12),
            new DataThing(GoodWeRegister.COMPAT_BMS_SOH, 37008, UINT16, null, 37002, 12),
            new DataThing(GoodWeRegister.COMPAT_METER_TARGET_POWER_OFFSET, 47120, INT16, INT16, 47120, 8),
            new DataThing(GoodWeRegister.COMPAT_EMS_MODE, 47511, UINT16, INT16, 47511, 16),
            new DataThing(GoodWeRegister.COMPAT_EMS_POWER_SET, 47512, UINT16, INT16, 47511, 16) };

    private static State decode(GoodWeRegister register, int... registerValues) {
        ModbusRegisterArray registers = new ModbusRegisterArray(registerValues);
        DecimalType raw = register.getDecoder() == GoodWeRegister.Decoder.TIMESTAMP ? null
                : ModbusBitUtilities.extractStateFromRegisters(registers, 0, register.getType()).orElseThrow();
        return register.toState(registers.getBytes(), 0, raw);
    }

    // ===== Compatibility with PV.things =====

    @Test
    void compatRegistersAreReadExactlyLikeTheDataThings() {
        for (DataThing dataThing : PV_THINGS) {
            GoodWeRegister register = dataThing.register();
            assertEquals(GoodWeChannelGroup.COMPAT, register.getGroup(), register.name());
            assertEquals(dataThing.readStart(), register.getAddress(), register.name());
            assertEquals(dataThing.readValueType(), register.getType(), register.name());
            assertEquals(dataThing.writeValueType(), register.getWriteType(), register.name());

            GoodWePollBlock block = GoodWeInverterCore.blockOf(register);
            assertEquals(dataThing.pollerStart(), block.getStart(), register.name() + " poller start");
            assertEquals(dataThing.pollerLength(), block.getLength(), register.name() + " poller length");
            assertFalse(block.isSettings(), register.name() + " must be read every cycle like before");
        }
    }

    @Test
    void compatRegistersDeliverTheRawValue() {
        for (DataThing dataThing : PV_THINGS) {
            int[] registers = dataThing.register().getRegisterCount() == 2 ? new int[] { 0x0001, 0x2345 }
                    : new int[] { 0x1234 };
            DecimalType expected = ModbusBitUtilities
                    .extractStateFromRegisters(new ModbusRegisterArray(registers), 0, dataThing.readValueType())
                    .orElseThrow();
            State actual = decode(dataThing.register(), registers);
            assertInstanceOf(DecimalType.class, actual, dataThing.register().name());
            assertEquals(expected, actual, dataThing.register().name());
        }
        assertEquals(new DecimalType(-1500), decode(GoodWeRegister.COMPAT_BATTERY_POWER, 0xFFFF, 0xFA24));
        assertEquals(new DecimalType(123), decode(GoodWeRegister.COMPAT_PV_ENERGY_TODAY, 0, 123)); // 12.3 kWh
        assertEquals(new DecimalType(-100), decode(GoodWeRegister.COMPAT_METER_TARGET_POWER_OFFSET, 0xFF9C));
    }

    @Test
    void provenPollersAreUnchanged() {
        Map<GoodWePollBlock, int[]> proven = Map.of(GoodWePollBlock.RUN_INFO, new int[] { 35182, 121 },
                GoodWePollBlock.METER, new int[] { 36025, 2 }, GoodWePollBlock.BATTERY, new int[] { 37002, 12 },
                GoodWePollBlock.METER_OFFSET, new int[] { 47120, 8 }, GoodWePollBlock.BATTERY_CONTROL,
                new int[] { 47511, 16 });
        proven.forEach((block, range) -> {
            assertEquals(range[0], block.getStart(), block.name());
            assertEquals(range[1], block.getLength(), block.name());
            assertEquals(GoodWeFeature.ALWAYS, block.getFeature(), block.name());
        });
    }

    // ===== Scaling and units =====

    @Test
    void typedRegistersAreScaled() {
        assertEquals(new QuantityType<>("398.7 V"), decode(GoodWeRegister.PV1_VOLTAGE, 3987));
        assertEquals(new QuantityType<>(50.02, Units.HERTZ), decode(GoodWeRegister.GRID_L1_FREQUENCY, 5002));
        assertEquals(new QuantityType<>(12.3, Units.KILOWATT_HOUR), decode(GoodWeRegister.PV_ENERGY_TODAY, 0, 123));
        assertEquals(new QuantityType<>(-1500, Units.WATT), decode(GoodWeRegister.BATTERY_POWER, 0xFFFF, 0xFA24));
        assertEquals(new QuantityType<>(-2.5, Units.AMPERE), decode(GoodWeRegister.BATTERY_CURRENT, 0xFFE7));
        assertEquals(new QuantityType<>(87, Units.PERCENT), decode(GoodWeRegister.BMS_SOC, 87));
        assertEquals(new QuantityType<>(3.312, Units.VOLT), decode(GoodWeRegister.BMS_MAX_CELL_VOLTAGE, 3312));
    }

    @Test
    void thirtyTwoBitPowerValuesAboveInt16Range() {
        // Doc: S32 at 35137 - the goodwe library reads only the lower word at 35138
        assertEquals(new QuantityType<>(40000, Units.WATT), decode(GoodWeRegister.INVERTER_POWER, 0x0000, 0x9C40));
    }

    @Test
    void meterEnergyIsFloatInWh() {
        int bits = Float.floatToIntBits(12345678f);
        State state = decode(GoodWeRegister.METER_EXPORT_TOTAL, bits >>> 16, bits & 0xFFFF);
        assertInstanceOf(QuantityType.class, state);
        assertEquals(12345.678, ((QuantityType<?>) state).doubleValue(), 0.001);
    }

    @Test
    void missingTemperatureIsUndef() {
        assertEquals(UnDefType.UNDEF, decode(GoodWeRegister.TEMPERATURE_AIR, 0x7FFF));
        assertEquals(UnDefType.UNDEF, decode(GoodWeRegister.BMS_TEMPERATURE, 0xFFFF));
        assertEquals(new QuantityType<>(-3.5, SIUnits.CELSIUS), decode(GoodWeRegister.BMS_TEMPERATURE, 0xFFDD));
    }

    @Test
    void inverterTime() {
        // 2026-09-24 13:45:07
        State state = decode(GoodWeRegister.INVERTER_TIME, 0x1A09, 0x180D, 0x2D07);
        assertEquals(new DateTimeType(LocalDateTime.of(2026, 9, 24, 13, 45, 7).atZone(ZoneId.systemDefault())), state);
        assertEquals(UnDefType.UNDEF, decode(GoodWeRegister.INVERTER_TIME, 0, 0, 0));
    }

    @Test
    void depthOfDischargeIsStoredAsMinimumSoc() {
        assertEquals(new QuantityType<>(90, Units.PERCENT), decode(GoodWeRegister.BATTERY_DOD, 10));
        assertEquals(10, GoodWeRegister.BATTERY_DOD.toRawValue(BigDecimal.valueOf(90)));
    }

    // ===== Derived channels =====

    @Test
    void houseConsumption() {
        // 3000 W PV, battery discharging 500 W, exporting 1000 W -> house uses 2500 W
        Map<GoodWeRegister, DecimalType> values = Map.of(GoodWeRegister.PV1_POWER, new DecimalType(2000),
                GoodWeRegister.PV2_POWER, new DecimalType(1000), GoodWeRegister.BATTERY_POWER, new DecimalType(500),
                GoodWeRegister.ACTIVE_POWER, new DecimalType(1000));
        assertEquals(new QuantityType<>(2500, Units.WATT), GoodWeDerivedChannel.HOUSE_CONSUMPTION.calculate(values));
        assertEquals(new DecimalType(1), GoodWeDerivedChannel.GRID_DIRECTION.calculate(values));
        assertEquals(new QuantityType<>(3000, Units.WATT), GoodWeDerivedChannel.PV_TOTAL.calculate(values));
        assertEquals(UnDefType.UNDEF, GoodWeDerivedChannel.HOUSE_CONSUMPTION.calculate(Map.of()));
    }

    @Test
    void errorTexts() {
        assertEquals(new StringType(""),
                GoodWeDerivedChannel.ERROR_TEXT.calculate(Map.of(GoodWeRegister.ERROR_CODES, new DecimalType(0))));
        assertEquals(new StringType("Utility Loss, Isolation Failure"), GoodWeDerivedChannel.ERROR_TEXT
                .calculate(Map.of(GoodWeRegister.ERROR_CODES, new DecimalType((1 << 9) | (1 << 18)))));
        // BMS: high word bits 16.. are unnamed, low word bits use the alarm table
        assertEquals(new StringType("Battery lock, err16"),
                GoodWeDerivedChannel.BMS_ERROR_TEXT.calculate(Map.of(GoodWeRegister.BMS_ERROR_H, new DecimalType(1),
                        GoodWeRegister.BMS_ERROR_L, new DecimalType(1 << 9))));
    }

    // ===== Structure =====

    @Test
    void everyRegisterIsInExactlyOneBlock() {
        for (GoodWeRegister register : GoodWeRegister.values()) {
            int count = 0;
            for (GoodWePollBlock block : GoodWePollBlock.values()) {
                if (block.contains(register)) {
                    count++;
                }
            }
            assertEquals(1, count, register.name());
        }
    }

    @Test
    void blocksRespectModbusLimitAndDoNotOverlap() {
        GoodWePollBlock[] blocks = GoodWePollBlock.values();
        for (int i = 0; i < blocks.length; i++) {
            assertTrue(blocks[i].getLength() <= ModbusConstants.MAX_REGISTERS_READ_COUNT, blocks[i].name());
            if (i > 0) {
                assertTrue(blocks[i - 1].getStart() + blocks[i - 1].getLength() <= blocks[i].getStart(),
                        blocks[i - 1] + " overlaps " + blocks[i]);
            }
        }
    }

    @Test
    void blockFeatureCoversItsRegisters() {
        // A register must not need a feature its block does not have, or it would never be read
        for (GoodWeRegister register : GoodWeRegister.values()) {
            GoodWePollBlock block = GoodWeInverterCore.blockOf(register);
            if (block.getFeature() == GoodWeFeature.EXTENDED
                    && register.getFeature() == GoodWeFeature.EXTENDED_THREE_PHASE) {
                continue; // read with the block, only on three phase models
            }
            if (block.getFeature() != GoodWeFeature.ALWAYS) {
                assertEquals(block.getFeature(), register.getFeature(), register.name());
            }
        }
    }

    @Test
    void channelIdsAreUnique() {
        Set<String> ids = new HashSet<>();
        for (GoodWeRegister register : GoodWeRegister.values()) {
            assertTrue(ids.add(register.getChannelId()), "duplicate " + register.getChannelId());
        }
        for (GoodWeDerivedChannel derived : GoodWeDerivedChannel.values()) {
            assertTrue(ids.add(derived.getChannelId()), "duplicate " + derived.getChannelId());
        }
    }

    @Test
    void writableRegistersHaveRulesAndWritableChannelTypes() {
        for (GoodWeRegister register : GoodWeRegister.values()) {
            assertEquals(register.isWritable(), register.getWriteRule() != null, register.name());
            assertEquals(register.isWritable(), !register.getChannelType().isReadOnly(), register.name());
            if (register.isWritable()) {
                assertEquals(1, register.getRegisterCount(), register.name());
            }
        }
    }

    // ===== Write rules =====

    @Test
    void writeRules() {
        GoodWeWriteRule emsMode = GoodWeRegister.EMS_MODE.getWriteRule();
        assertNotNull(emsMode);
        assertNull(emsMode.check(11, 15000));
        assertNull(emsMode.check(255, 15000));
        assertNotNull(emsMode.check(0, 15000));
        assertNotNull(emsMode.check(13, 15000));

        GoodWeWriteRule power = GoodWeRegister.EMS_POWER_SET.getWriteRule();
        assertNotNull(power);
        assertNull(power.check(15000, 15000));
        assertNotNull(power.check(15001, 15000));
        assertNotNull(power.check(-1, 15000));

        GoodWeWriteRule offset = GoodWeRegister.METER_TARGET_POWER_OFFSET.getWriteRule();
        assertNotNull(offset);
        assertNull(offset.check(-500, 15000));
        assertNotNull(offset.check(-20000, 15000));

        // The compatibility registers are protected the same way
        assertEquals(emsMode, GoodWeRegister.COMPAT_EMS_MODE.getWriteRule());
        assertEquals(power, GoodWeRegister.COMPAT_EMS_POWER_SET.getWriteRule());
    }
}
