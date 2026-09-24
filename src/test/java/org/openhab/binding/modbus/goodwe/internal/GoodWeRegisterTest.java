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

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;
import org.openhab.binding.modbus.goodwe.internal.GoodWeRequestPlanner.Block;
import org.openhab.core.io.transport.modbus.ModbusBitUtilities;
import org.openhab.core.io.transport.modbus.ModbusConstants;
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
 * Tests for {@link GoodWeRegister} and {@link GoodWeRequestPlanner}.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
class GoodWeRegisterTest {

    private static State decode(GoodWeRegister register, int... registerValues) {
        ModbusRegisterArray registers = new ModbusRegisterArray(registerValues);
        DecimalType raw = ModbusBitUtilities.extractStateFromRegisters(registers, 0, register.getType()).orElseThrow();
        return register.toState(raw);
    }

    @Test
    void scalesVoltageAndEnergy() {
        assertEquals(new QuantityType<>("398.7 V"), decode(GoodWeRegister.PV1_VOLTAGE, 3987));
        // 35193 today's PV generation, uint32 in 0.1 kWh: 0x0001_0000 = 65536 -> 6553.6 kWh
        assertEquals(new QuantityType<>(6553.6, Units.KILOWATT_HOUR),
                decode(GoodWeRegister.PV_ENERGY_TODAY, 0x0001, 0x0000));
        assertEquals(new QuantityType<>(50.02, Units.HERTZ), decode(GoodWeRegister.GRID_L1_FREQUENCY, 5002));
    }

    @Test
    void decodesSignedValues() {
        // Battery power is a signed 32-bit value: -1500 W while charging
        assertEquals(new QuantityType<>(-1500, Units.WATT), decode(GoodWeRegister.BATTERY_POWER, 0xFFFF, 0xFA24));
        // Grid export from the meter, positive
        assertEquals(new QuantityType<>(2345, Units.WATT), decode(GoodWeRegister.METER_TOTAL_POWER, 0, 2345));
        assertEquals(new QuantityType<>(-2.5, Units.AMPERE), decode(GoodWeRegister.BATTERY_CURRENT, 0xFFE7));
    }

    @Test
    void plainNumbersForModes() {
        assertEquals(new DecimalType(1), decode(GoodWeRegister.WORK_MODE, 1));
        assertEquals(new QuantityType<>(87, Units.PERCENT), decode(GoodWeRegister.BMS_SOC, 87));
    }

    @Test
    void missingTemperatureIsUndef() {
        assertEquals(UnDefType.UNDEF, decode(GoodWeRegister.TEMPERATURE_AIR, 0x7FFF));
        assertEquals(UnDefType.UNDEF, decode(GoodWeRegister.BMS_TEMPERATURE, 0xFFFF));
        assertEquals(new QuantityType<>(-3.5, SIUnits.CELSIUS), decode(GoodWeRegister.BMS_TEMPERATURE, 0xFFDD));
    }

    @Test
    void convertsCommandsToRawValues() {
        assertEquals(2, GoodWeRegister.EMS_MODE.toRawValue(new DecimalType(2)));
        assertEquals(3000, GoodWeRegister.EMS_POWER_LIMIT.toRawValue(new QuantityType<>("3 kW")));
        assertEquals(1500, GoodWeRegister.EMS_POWER_LIMIT.toRawValue(new DecimalType(1500)));
        // Negative int16 is sent in two's complement
        assertEquals(0xFF9C, GoodWeRegister.METER_TARGET_POWER_OFFSET.toRawValue(new QuantityType<>("-100 W")));
    }

    @Test
    void rejectsInvalidCommands() {
        assertThrows(IllegalArgumentException.class,
                () -> GoodWeRegister.EMS_POWER_LIMIT.toRawValue(new DecimalType(-1)));
        assertThrows(IllegalArgumentException.class,
                () -> GoodWeRegister.EMS_POWER_LIMIT.toRawValue(new DecimalType(70000)));
        assertThrows(IllegalArgumentException.class,
                () -> GoodWeRegister.EMS_POWER_LIMIT.toRawValue(new QuantityType<>("5 V")));
    }

    @Test
    void writableRegistersAre16Bit() {
        for (GoodWeRegister register : GoodWeRegister.values()) {
            if (register.isWritable()) {
                assertEquals(1, register.getRegisterCount(), register.name());
            }
        }
    }

    @Test
    void channelIdsAreUnique() {
        Set<String> ids = new HashSet<>();
        for (GoodWeRegister register : GoodWeRegister.values()) {
            assertTrue(ids.add(register.getChannelId()), "duplicate channel " + register.getChannelId());
        }
    }

    @Test
    void plannerRespectsModbusLimitsAndSeparatesAreas() {
        List<Block> blocks = GoodWeRequestPlanner.plan(Arrays.asList(GoodWeRegister.values()));
        Set<GoodWeRegister> covered = new HashSet<>();
        for (Block block : blocks) {
            assertTrue(block.length() <= ModbusConstants.MAX_REGISTERS_READ_COUNT, block.toString());
            for (GoodWeRegister register : block.registers()) {
                assertTrue(register.getAddress() >= block.start());
                assertTrue(register.getAddress() + register.getRegisterCount() <= block.start() + block.length(),
                        register + " not fully inside " + block);
                covered.add(register);
            }
        }
        assertEquals(Set.of(GoodWeRegister.values()), covered);

        // Meter, BMS and control registers must never share a request with the core inverter data
        Block core = blocks.stream().filter(b -> b.contains(GoodWeRegister.PV1_VOLTAGE)).findFirst().orElseThrow();
        assertFalse(core.contains(GoodWeRegister.METER_TOTAL_POWER));
        assertFalse(core.contains(GoodWeRegister.BMS_SOC));
        Block meter = blocks.stream().filter(b -> b.contains(GoodWeRegister.METER_TOTAL_POWER)).findFirst()
                .orElseThrow();
        assertFalse(meter.contains(GoodWeRegister.BMS_SOC));
    }

    @Test
    void plannerSplitsLongRanges() {
        List<Block> blocks = GoodWeRequestPlanner
                .plan(List.of(GoodWeRegister.PV1_VOLTAGE, GoodWeRegister.BATTERY_DISCHARGE_TODAY));
        // 35103..35211 is only 109 registers, but the gap between them is too large to bridge
        assertEquals(2, blocks.size());
    }

    @Test
    void everyRegisterHasAChannelInThingTypes() throws Exception {
        Document doc = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder().parse(new File("src/main/resources/OH-INF/thing/thing-types.xml"));

        Map<String, String> groupTypeByGroupId = new HashMap<>();
        NodeList groups = doc.getElementsByTagName("channel-group");
        for (int i = 0; i < groups.getLength(); i++) {
            Element group = (Element) groups.item(i);
            groupTypeByGroupId.put(group.getAttribute("id"), group.getAttribute("typeId"));
        }

        Set<String> xmlChannels = new HashSet<>();
        NodeList groupTypes = doc.getElementsByTagName("channel-group-type");
        for (int i = 0; i < groupTypes.getLength(); i++) {
            Element groupType = (Element) groupTypes.item(i);
            String groupId = groupTypeByGroupId.entrySet().stream()
                    .filter(e -> e.getValue().equals(groupType.getAttribute("id"))).map(Map.Entry::getKey)
                    .findFirst().orElseThrow();
            NodeList channels = groupType.getElementsByTagName("channel");
            for (int j = 0; j < channels.getLength(); j++) {
                xmlChannels.add(groupId + "#" + ((Element) channels.item(j)).getAttribute("id"));
            }
        }

        Set<String> javaChannels = new HashSet<>();
        for (GoodWeRegister register : GoodWeRegister.values()) {
            javaChannels.add(register.getChannelId());
        }
        assertEquals(javaChannels, xmlChannels);
    }
}
