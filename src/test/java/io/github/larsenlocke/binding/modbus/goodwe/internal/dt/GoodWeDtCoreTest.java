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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.openhab.core.library.types.DecimalType;
import org.openhab.core.library.types.QuantityType;
import org.openhab.core.library.unit.Units;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.types.State;
import org.openhab.core.types.UnDefType;

import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeBindingConstants;
import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeInverterConfiguration;
import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeInverterCore;
import io.github.larsenlocke.binding.modbus.goodwe.internal.transport.GoodWeRejectedException;
import io.github.larsenlocke.binding.modbus.goodwe.internal.transport.GoodWeTransport;

/**
 * Tests for {@link GoodWeDtCore} against a simulated DT inverter.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
class GoodWeDtCoreTest {

    /** Simulated inverter: a register memory; addresses in {@code unsupported} are refused. */
    private static class FakeInverter implements GoodWeTransport {
        final int[] memory = new int[65536];
        final Set<Integer> unsupported = ConcurrentHashMap.newKeySet();
        final List<Integer> reads = new CopyOnWriteArrayList<>();
        final List<Integer> writes = new CopyOnWriteArrayList<>();
        volatile boolean offline;

        @Override
        public void read(int address, int count, Consumer<byte[]> onSuccess, Consumer<Exception> onFailure) {
            reads.add(address);
            if (offline) {
                onFailure.accept(new java.io.IOException("timeout"));
                return;
            }
            for (int a = address; a < address + count; a++) {
                if (unsupported.contains(a)) {
                    onFailure.accept(new GoodWeRejectedException(2));
                    return;
                }
            }
            byte[] bytes = new byte[count * 2];
            for (int i = 0; i < count; i++) {
                bytes[2 * i] = (byte) (memory[address + i] >> 8);
                bytes[2 * i + 1] = (byte) memory[address + i];
            }
            onSuccess.accept(bytes);
        }

        @Override
        public void write(int address, int[] registers, Runnable onSuccess, Consumer<Exception> onFailure) {
            writes.add(address);
            onSuccess.run();
        }

        @Override
        public boolean isUnsupportedAddress(Exception cause) {
            return cause instanceof GoodWeRejectedException e && e.getExceptionCode() == 2;
        }

        @Override
        public boolean isRejected(Exception cause) {
            return cause instanceof GoodWeRejectedException;
        }

        @Override
        public void dispose() {
        }

        void setDeviceInfo(String serial, String model) {
            byte[] bytes = GoodWeDtModelTest.deviceInfo(serial, model, 5, 6, 0x1A);
            for (int i = 0; i < bytes.length / 2; i++) {
                memory[30001 + i] = ((bytes[2 * i] & 0xFF) << 8) | (bytes[2 * i + 1] & 0xFF);
            }
        }

        void set32(int address, long value) {
            memory[address] = (int) (value >> 16) & 0xFFFF;
            memory[address + 1] = (int) value & 0xFFFF;
        }
    }

    private static class Recorder implements GoodWeInverterCore.Listener {
        final Map<String, State> states = new ConcurrentHashMap<>();
        volatile ThingStatus status = ThingStatus.UNKNOWN;
        volatile ThingStatusDetail detail = ThingStatusDetail.NONE;
        volatile @Nullable String description;
        final Map<String, String> properties = new ConcurrentHashMap<>();

        @Override
        public void updateState(String channelId, State state) {
            states.put(channelId, state);
        }

        @Override
        public void updateStatus(ThingStatus status, ThingStatusDetail detail, @Nullable String description) {
            this.status = status;
            this.detail = detail;
            this.description = description;
        }

        @Override
        public void updateProperties(Map<String, String> properties) {
            this.properties.putAll(properties);
        }
    }

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final FakeInverter inverter = new FakeInverter();
    private final Recorder recorder = new Recorder();
    private final List<GoodWeDtCore> cores = new ArrayList<>();

    @AfterEach
    void tearDown() {
        cores.forEach(GoodWeDtCore::dispose);
        scheduler.shutdownNow();
    }

    private GoodWeDtCore start(boolean allowUnknownModel, int pollInterval) {
        GoodWeInverterConfiguration config = new GoodWeDtConfiguration();
        config.pollInterval = pollInterval;
        config.allowUnknownModel = allowUnknownModel;
        config.lastSeenInterval = 0;
        GoodWeDtCore core = new GoodWeDtCore(inverter, config, scheduler, recorder, "test");
        cores.add(core);
        core.start();
        return core;
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long end = System.currentTimeMillis() + 3000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > end) {
                fail("Condition not met in time");
            }
            Thread.sleep(10);
        }
    }

    /** A GW3600D-NS at noon: two strings, single phase, exporting. */
    private void setupDns() {
        inverter.setDeviceInfo("53600DSN000A0001", "GW3600D-NS");
        inverter.memory[30103] = 3500; // PV1 350.0 V
        inverter.memory[30104] = 52; // 5.2 A -> 1820 W
        inverter.memory[30105] = 3400; // PV2 340.0 V
        inverter.memory[30106] = 40; // 4.0 A -> 1360 W
        inverter.memory[30118] = 2310; // L1 231.0 V
        inverter.memory[30121] = 133; // 13.3 A
        inverter.memory[30124] = 5001; // 50.01 Hz
        inverter.set32(30127, 3050); // 3050 W
        inverter.memory[30129] = 1; // normal
        inverter.memory[30141] = 452; // 45.2 °C
        inverter.memory[30144] = 87; // 8.7 kWh today
        inverter.set32(30145, 123456); // 12345.6 kWh
        inverter.set32(30165, 1L << 5); // export power derating
        inverter.set32(30195, 1200); // meter: 1200 W
        inverter.set32(30197, 4567890); // 4567.890 kWh exported
        inverter.memory[30209] = 1; // meter normal
        // Phase 2/3 registers hold values the model does not have; they must not be published
        inverter.memory[30119] = 2300;
        inverter.memory[30107] = 3000;
    }

    @Test
    void readsSinglePhaseDnsAndPublishesCycle() throws InterruptedException {
        setupDns();
        start(false, 60000);
        await(() -> recorder.status == ThingStatus.ONLINE && recorder.states.containsKey("overview#house-consumption"));

        assertEquals("GW3600D-NS", recorder.properties.get(GoodWeBindingConstants.PROP_MODEL_NAME));
        assertEquals("1", recorder.properties.get(GoodWeBindingConstants.PROP_PHASES));
        assertEquals("DT/MS/D-NS/XS", recorder.properties.get(GoodWeBindingConstants.PROP_FAMILY));

        assertEquals(new QuantityType<>(1820, Units.WATT), recorder.states.get("pv#pv1-power"));
        assertEquals(new QuantityType<>(1360, Units.WATT), recorder.states.get("pv#pv2-power"));
        assertEquals(new QuantityType<>(3180, Units.WATT), recorder.states.get("pv#total-power"));
        assertEquals(new QuantityType<>(3050, Units.WATT), recorder.states.get("grid#power"));
        assertEquals(new QuantityType<>(new BigDecimal("50.01"), Units.HERTZ),
                recorder.states.get("grid#l1-frequency"));
        assertEquals(new QuantityType<>(new BigDecimal("12345.6"), Units.KILOWATT_HOUR),
                recorder.states.get("energy#pv-total"));
        assertEquals(new QuantityType<>(new BigDecimal("4567.890"), Units.KILOWATT_HOUR),
                recorder.states.get("meter#export-total"));
        assertEquals(new DecimalType(1), recorder.states.get("overview#work-mode"));
        // |ppv - meter| like goodwe/dt.py
        assertEquals(new QuantityType<>(1980, Units.WATT), recorder.states.get("overview#house-consumption"));
        assertEquals("Export power derating", recorder.states.get("overview#derating").toString());

        // Single phase: L2/L3 and PV3/PV4 stay UNDEF
        assertEquals(UnDefType.UNDEF, recorder.states.get("grid#l2-voltage"));
        assertEquals(UnDefType.UNDEF, recorder.states.get("grid#l2-power"));
        assertEquals(UnDefType.UNDEF, recorder.states.get("pv#pv3-voltage"));
        assertEquals(UnDefType.UNDEF, recorder.states.get("pv#pv3-power"));
        assertTrue(inverter.writes.isEmpty(), "a DT thing must never write");
    }

    @Test
    void etInverterIsRefused() throws InterruptedException {
        inverter.setDeviceInfo("9015KETU224W0001", "GW15K-ET");
        start(false, 60000);
        await(() -> recorder.detail == ThingStatusDetail.CONFIGURATION_ERROR);
        assertEquals(ThingStatus.OFFLINE, recorder.status);
        String description = recorder.description;
        assertNotNull(description);
        assertTrue(description.startsWith("@text/offline.conf-error.unsupported-dt-model"));
        assertFalse(inverter.reads.contains(GoodWeDtPollBlock.RUNNING.getStart()));
    }

    @Test
    void unknownModelIsReadWhenAllowed() throws InterruptedException {
        inverter.setDeviceInfo("12345XYZ000A0001", "GW-OTHER");
        inverter.memory[30129] = 1;
        start(true, 60000);
        await(() -> recorder.status == ThingStatus.ONLINE);
        assertEquals("unknown", recorder.properties.get(GoodWeBindingConstants.PROP_FAMILY));
    }

    @Test
    void missingMeterBlockIsSwitchedOff() throws InterruptedException {
        setupDns();
        inverter.unsupported.add(30200);
        start(false, 200);
        await(() -> recorder.status == ThingStatus.ONLINE && recorder.states.containsKey("meter#power"));
        assertEquals(UnDefType.UNDEF, recorder.states.get("meter#power"));
        assertEquals(UnDefType.UNDEF, recorder.states.get("overview#house-consumption"));
        // Not read again within the retry time
        await(() -> inverter.reads.stream().filter(a -> a == GoodWeDtPollBlock.RUNNING.getStart()).count() >= 3);
        assertEquals(1, inverter.reads.stream().filter(a -> a == GoodWeDtPollBlock.METER.getStart()).count());
        assertEquals(new QuantityType<>(3180, Units.WATT), recorder.states.get("pv#total-power"));
    }

    @Test
    void goesOfflineWhenInverterSleeps() throws InterruptedException {
        setupDns();
        start(false, 100);
        await(() -> recorder.status == ThingStatus.ONLINE);
        inverter.offline = true;
        await(() -> recorder.status == ThingStatus.OFFLINE);
        assertEquals(ThingStatusDetail.COMMUNICATION_ERROR, recorder.detail);
        inverter.offline = false;
        await(() -> recorder.status == ThingStatus.ONLINE);
    }

    @Test
    void retriesDeviceInfoUntilInverterWakesUp() throws InterruptedException {
        setupDns();
        inverter.offline = true;
        start(false, 100);
        await(() -> recorder.detail == ThingStatusDetail.COMMUNICATION_ERROR);
        inverter.offline = false;
        await(() -> recorder.status == ThingStatus.ONLINE);
    }
}
