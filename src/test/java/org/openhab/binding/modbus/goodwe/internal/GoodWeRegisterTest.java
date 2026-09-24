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

import static org.junit.jupiter.api.Assertions.*;
import static org.openhab.core.io.transport.modbus.ModbusConstants.ValueType.*;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.Test;
import org.openhab.core.io.transport.modbus.ModbusBitUtilities;
import org.openhab.core.io.transport.modbus.ModbusConstants;
import org.openhab.core.io.transport.modbus.ModbusConstants.ValueType;
import org.openhab.core.io.transport.modbus.ModbusRegisterArray;
import org.openhab.core.library.types.DecimalType;
import org.openhab.core.library.types.QuantityType;
import org.openhab.core.library.unit.SIUnits;
import org.openhab.core.library.unit.Units;
import org.openhab.core.types.State;
import org.openhab.core.types.UnDefType;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Tests for {@link GoodWeRegister} and {@link GoodWePollBlock}.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
class GoodWeRegisterTest {

    /** One data thing of the proven PV.things configuration. */
    private record DataThing(GoodWeRegister register, int readStart, ValueType readValueType,
            @Nullable ValueType writeValueType, int pollerStart, int pollerLength) {
    }

    /** Every data thing of PV.things, including the commented-out ones inside active pollers. */
    private static final DataThing[] PV_THINGS = {
            new DataThing(GoodWeRegister.BATTERY_POWER, 35182, INT32, null, 35182, 121),
            new DataThing(GoodWeRegister.BATTERY_MODE, 35184, UINT16, null, 35182, 121),
            new DataThing(GoodWeRegister.WORK_MODE, 35187, UINT16, null, 35182, 121),
            new DataThing(GoodWeRegister.PV_ENERGY_TODAY, 35193, UINT32, null, 35182, 121),
            new DataThing(GoodWeRegister.BATTERY_CHARGE_TODAY, 35208, UINT16, null, 35182, 121),
            new DataThing(GoodWeRegister.BATTERY_DISCHARGE_TODAY, 35211, UINT16, null, 35182, 121),
            new DataThing(GoodWeRegister.PV_POWER, 35301, UINT32, null, 35182, 121),
            new DataThing(GoodWeRegister.METER_TOTAL_POWER, 36025, INT32, null, 36025, 2),
            new DataThing(GoodWeRegister.BMS_STATUS, 37002, UINT16, null, 37002, 12),
            new DataThing(GoodWeRegister.BMS_CHARGE_LIMIT, 37004, UINT16, null, 37002, 12),
            new DataThing(GoodWeRegister.BMS_DISCHARGE_LIMIT, 37005, UINT16, null, 37002, 12),
            new DataThing(GoodWeRegister.BMS_SOC, 37007, UINT16, null, 37002, 12),
            new DataThing(GoodWeRegister.BMS_SOH, 37008, UINT16, null, 37002, 12),
            new DataThing(GoodWeRegister.METER_TARGET_POWER_OFFSET, 47120, INT16, INT16, 47120, 8),
            new DataThing(GoodWeRegister.EMS_MODE, 47511, UINT16, INT16, 47511, 16),
            new DataThing(GoodWeRegister.EMS_POWER_SET, 47512, UINT16, INT16, 47511, 16) };

    private static State decode(GoodWeRegister register, int... registerValues) {
        ModbusRegisterArray registers = new ModbusRegisterArray(registerValues);
        DecimalType raw = ModbusBitUtilities.extractStateFromRegisters(registers, 0, register.getReadType())
                .orElseThrow();
        return register.toState(raw);
    }

    // --- Compatibility with PV.things ---

    @Test
    void pvThingsRegistersAreReadExactlyLikeTheDataThings() {
        for (DataThing dataThing : PV_THINGS) {
            GoodWeRegister register = dataThing.register();
            assertEquals(dataThing.readStart(), register.getAddress(), register.name());
            assertEquals(dataThing.readValueType(), register.getReadType(), register.name());
            assertEquals(dataThing.writeValueType(), register.getWriteType(), register.name());

            GoodWePollBlock block = GoodWeInverterHandler.blockOf(register);
            assertEquals(dataThing.pollerStart(), block.getStart(), register.name() + " poller start");
            assertEquals(dataThing.pollerLength(), block.getLength(), register.name() + " poller length");
        }
    }

    @Test
    void pvThingsRegistersDeliverTheRawValue() {
        // A data thing delivers the bare decoded number - no scaling, no unit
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
        // Spot checks with realistic values
        assertEquals(new DecimalType(-1500), decode(GoodWeRegister.BATTERY_POWER, 0xFFFF, 0xFA24));
        assertEquals(new DecimalType(123), decode(GoodWeRegister.PV_ENERGY_TODAY, 0, 123)); // 12.3 kWh
        assertEquals(new DecimalType(87), decode(GoodWeRegister.BMS_SOC, 87));
        assertEquals(new DecimalType(-100), decode(GoodWeRegister.METER_TARGET_POWER_OFFSET, 0xFF9C));
    }

    @Test
    void writesUseTheSameConversionAsTheDataThing() {
        // writeValueType="int16": the data thing converts the command with commandToRegisters
        assertEquals(new ModbusRegisterArray(2), ModbusBitUtilities.commandToRegisters(new DecimalType(2), INT16));
        assertEquals(new ModbusRegisterArray(0xFF9C),
                ModbusBitUtilities.commandToRegisters(new DecimalType(-100), INT16));
    }

    @Test
    void provenPollersAreUnchanged() {
        assertEquals(35182, GoodWePollBlock.RUN_INFO.getStart());
        assertEquals(121, GoodWePollBlock.RUN_INFO.getLength());
        assertEquals(36025, GoodWePollBlock.METER.getStart());
        assertEquals(2, GoodWePollBlock.METER.getLength());
        assertEquals(37002, GoodWePollBlock.BATTERY.getStart());
        assertEquals(12, GoodWePollBlock.BATTERY.getLength());
        assertEquals(47120, GoodWePollBlock.METER_OFFSET.getStart());
        assertEquals(8, GoodWePollBlock.METER_OFFSET.getLength());
        assertEquals(47511, GoodWePollBlock.BATTERY_CONTROL.getStart());
        assertEquals(16, GoodWePollBlock.BATTERY_CONTROL.getLength());
    }

    // --- Additional registers ---

    @Test
    void additionalRegistersAreScaled() {
        assertEquals(new QuantityType<>("398.7 V"), decode(GoodWeRegister.PV1_VOLTAGE, 3987));
        assertEquals(new QuantityType<>(50.02, Units.HERTZ), decode(GoodWeRegister.GRID_L1_FREQUENCY, 5002));
        assertEquals(new QuantityType<>(6553.6, Units.KILOWATT_HOUR),
                decode(GoodWeRegister.PV_ENERGY_TOTAL, 0x0001, 0x0000));
        assertEquals(new QuantityType<>(-2.5, Units.AMPERE), decode(GoodWeRegister.BATTERY_CURRENT, 0xFFE7));
        assertEquals(new DecimalType(new java.math.BigDecimal("0.987")),
                decode(GoodWeRegister.METER_POWER_FACTOR, 987));
    }

    @Test
    void missingTemperatureIsUndef() {
        assertEquals(UnDefType.UNDEF, decode(GoodWeRegister.TEMPERATURE_AIR, 0x7FFF));
        assertEquals(UnDefType.UNDEF, decode(GoodWeRegister.BMS_TEMPERATURE, 0xFFFF));
        assertEquals(new QuantityType<>(-3.5, SIUnits.CELSIUS), decode(GoodWeRegister.BMS_TEMPERATURE, 0xFFDD));
    }

    // --- Structure ---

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
    void onlyPvThingsRegistersAreWritable() {
        Set<GoodWeRegister> writable = new HashSet<>();
        for (GoodWeRegister register : GoodWeRegister.values()) {
            if (register.getWriteType() != null) {
                writable.add(register);
            }
        }
        assertEquals(Set.of(GoodWeRegister.METER_TARGET_POWER_OFFSET, GoodWeRegister.EMS_MODE,
                GoodWeRegister.EMS_POWER_SET), writable);
    }

    @Test
    void everyRegisterHasAChannelInThingTypes() throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new File("src/main/resources/OH-INF/thing/thing-types.xml"));

        Map<String, String> groupIdByType = new HashMap<>();
        NodeList groups = doc.getElementsByTagName("channel-group");
        for (int i = 0; i < groups.getLength(); i++) {
            Element group = (Element) groups.item(i);
            groupIdByType.put(group.getAttribute("typeId"), group.getAttribute("id"));
        }

        Set<String> xmlChannels = new HashSet<>();
        NodeList groupTypes = doc.getElementsByTagName("channel-group-type");
        for (int i = 0; i < groupTypes.getLength(); i++) {
            Element groupType = (Element) groupTypes.item(i);
            String groupId = groupIdByType.get(groupType.getAttribute("id"));
            assertNotNull(groupId, "unused channel group type " + groupType.getAttribute("id"));
            NodeList channels = groupType.getElementsByTagName("channel");
            for (int j = 0; j < channels.getLength(); j++) {
                assertTrue(xmlChannels.add(groupId + "#" + ((Element) channels.item(j)).getAttribute("id")));
            }
        }

        Set<String> javaChannels = new HashSet<>();
        for (GoodWeRegister register : GoodWeRegister.values()) {
            assertTrue(javaChannels.add(register.getChannelId()), "duplicate " + register.getChannelId());
        }
        assertEquals(javaChannels, xmlChannels);
    }
}
