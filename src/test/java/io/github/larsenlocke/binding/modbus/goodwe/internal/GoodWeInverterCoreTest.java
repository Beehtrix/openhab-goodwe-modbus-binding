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

import java.util.ArrayList;
import java.util.Arrays;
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

import io.github.larsenlocke.binding.modbus.goodwe.internal.transport.GoodWeRejectedException;
import io.github.larsenlocke.binding.modbus.goodwe.internal.transport.GoodWeTransport;

/**
 * Tests for {@link GoodWeInverterCore} against a simulated inverter.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
class GoodWeInverterCoreTest {

    /** Simulated inverter: a register memory; ranges listed in {@code unsupported} are refused. */
    private static class FakeInverter implements GoodWeTransport {
        final int[] memory = new int[65536];
        final Set<Integer> unsupported = ConcurrentHashMap.newKeySet();
        final List<Integer> reads = new CopyOnWriteArrayList<>();
        final List<int[]> writes = new CopyOnWriteArrayList<>();
        /** Blocks starting at these addresses never answer, like some firmware does for missing registers. */
        final Set<Integer> hanging = ConcurrentHashMap.newKeySet();

        @Override
        public void read(int address, int count, Consumer<byte[]> onSuccess, Consumer<Exception> onFailure) {
            reads.add(address);
            if (hanging.contains(address)) {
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
            int[] entry = new int[registers.length + 1];
            entry[0] = address;
            System.arraycopy(registers, 0, entry, 1, registers.length);
            writes.add(entry);
            for (int i = 0; i < registers.length; i++) {
                memory[address + i] = registers[i] & 0xFFFF;
            }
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

        void setDeviceInfo(int ratedPower, String serial, String model) {
            byte[] bytes = GoodWeModelTest.deviceInfo(ratedPower, serial, model);
            for (int i = 0; i < bytes.length / 2; i++) {
                memory[35000 + i] = ((bytes[2 * i] & 0xFF) << 8) | (bytes[2 * i + 1] & 0xFF);
            }
        }
    }

    private static class Recorder implements GoodWeInverterCore.Listener {
        final Map<String, State> states = new ConcurrentHashMap<>();
        volatile ThingStatus status = ThingStatus.UNKNOWN;
        volatile ThingStatusDetail detail = ThingStatusDetail.NONE;
        final Map<String, String> properties = new ConcurrentHashMap<>();

        @Override
        public void updateState(String channelId, State state) {
            states.put(channelId, state);
        }

        @Override
        public void updateStatus(ThingStatus status, ThingStatusDetail detail, @Nullable String description) {
            this.status = status;
            this.detail = detail;
        }

        @Override
        public void updateProperties(Map<String, String> properties) {
            this.properties.putAll(properties);
        }
    }

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final FakeInverter inverter = new FakeInverter();
    private final Recorder recorder = new Recorder();
    private final List<GoodWeInverterCore> cores = new ArrayList<>();

    @AfterEach
    void tearDown() {
        cores.forEach(GoodWeInverterCore::dispose);
        scheduler.shutdownNow();
    }

    private GoodWeInverterCore start(boolean writeAccess, boolean allowUnknownModel) {
        return start(writeAccess, allowUnknownModel, 30);
    }

    private GoodWeInverterCore start(boolean writeAccess, boolean allowUnknownModel, int lastSeenInterval) {
        return start(writeAccess, allowUnknownModel, lastSeenInterval, 60000);
    }

    private GoodWeInverterCore start(boolean writeAccess, boolean allowUnknownModel, int lastSeenInterval,
            int pollInterval) {
        GoodWeInverterConfiguration config = new GoodWeInverterConfiguration();
        config.pollInterval = pollInterval;
        config.writeAccess = writeAccess;
        config.allowUnknownModel = allowUnknownModel;
        config.lastSeenInterval = lastSeenInterval;
        GoodWeInverterCore core = new GoodWeInverterCore(inverter, config, scheduler, recorder, "test");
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

    private void setupGw15kEt() {
        inverter.setDeviceInfo(15000, "9015KETU224W0123", "GW15K-ET");
        inverter.memory[35105] = 0;
        inverter.memory[35106] = 3000; // PV1 3000 W
        inverter.memory[35182] = 0xFFFF;
        inverter.memory[35183] = 0xFE0C; // battery -500 W (charging)
        inverter.memory[35139] = 0;
        inverter.memory[35140] = 1000; // exporting 1000 W
        inverter.memory[35193] = 0;
        inverter.memory[35194] = 123; // 12.3 kWh
        inverter.memory[37007] = 87;
        inverter.memory[47511] = 1;
    }

    @Test
    void readsKnownModelAndPublishesConsistentCycle() throws InterruptedException {
        setupGw15kEt();
        start(false, false);
        await(() -> recorder.status == ThingStatus.ONLINE && recorder.states.containsKey("overview#house-consumption"));

        assertEquals("GW15K-ET", recorder.properties.get(GoodWeBindingConstants.PROP_MODEL_NAME));
        assertEquals("205", recorder.properties.get(GoodWeBindingConstants.PROP_PLATFORM));
        assertEquals(new DecimalType(123), recorder.states.get("compat#pv-today"));
        assertEquals(new QuantityType<>(12.3, Units.KILOWATT_HOUR), recorder.states.get("energy#pv-today"));
        assertEquals(new DecimalType(87), recorder.states.get("compat#battery-soc"));
        // 3000 PV - 500 charging - 1000 export = 1500 W house consumption
        assertEquals(new QuantityType<>(1500, Units.WATT), recorder.states.get("overview#house-consumption"));
        // Battery 2 needs a 25 kW model
        assertEquals(UnDefType.UNDEF, recorder.states.get("battery2#soc"));
        assertFalse(inverter.reads.contains(39000));
    }

    /** A second full cycle, published directly. */
    private static void publishCycle(GoodWeInverterCore core) {
        core.publish(Map.of(GoodWePollBlock.METER, new byte[4], GoodWePollBlock.BATTERY, new byte[24]), Map.of(), true);
    }

    @Test
    void lastSeenIsThrottled() throws InterruptedException {
        setupGw15kEt();
        GoodWeInverterCore core = start(false, false, 30);
        await(() -> recorder.states.containsKey("overview#last-seen"));
        assertInstanceOf(org.openhab.core.library.types.DateTimeType.class, recorder.states.get("overview#last-seen"));

        recorder.states.remove("overview#last-seen");
        publishCycle(core);
        assertTrue(recorder.states.containsKey("compat#battery-soc"));
        assertFalse(recorder.states.containsKey("overview#last-seen"), "must not be updated again within 30 s");
    }

    @Test
    void lastSeenIntervalZeroUpdatesEveryCycle() throws InterruptedException {
        setupGw15kEt();
        GoodWeInverterCore core = start(false, false, 0);
        await(() -> recorder.states.containsKey("overview#last-seen"));
        recorder.states.remove("overview#last-seen");
        publishCycle(core);
        assertTrue(recorder.states.containsKey("overview#last-seen"));
    }

    @Test
    void lastSeenNotUpdatedWhenNothingWasRead() throws InterruptedException {
        setupGw15kEt();
        GoodWeInverterCore core = start(false, false, 0);
        await(() -> recorder.states.containsKey("overview#last-seen"));
        recorder.states.remove("overview#last-seen");
        core.publish(Map.of(), Map.of(GoodWePollBlock.METER, new java.io.IOException("timeout"),
                GoodWePollBlock.BATTERY, new java.io.IOException("timeout")), true);
        assertFalse(recorder.states.containsKey("overview#last-seen"));
        // One failed cycle right after a successful one does not make the thing OFFLINE
        assertEquals(ThingStatus.ONLINE, recorder.status);
    }

    @Test
    void blockThatNeverAnswersDoesNotHoldBackTheOthers() throws InterruptedException {
        // Reproduces a GW15K-ET with ARM firmware 8: meter registers 36033.. never answer
        setupGw15kEt();
        inverter.memory[36025] = 0;
        inverter.memory[36026] = 1234;
        inverter.hanging.add(36033);
        start(false, false, 30, 2000);
        await(() -> new DecimalType(1234).equals(recorder.states.get("compat#meter-total-power")));
        assertEquals(new QuantityType<>(1234, Units.WATT), recorder.states.get("meter#power"));
        // Derived from several blocks and published after them, so on a slow machine it can trail the meter value
        await(() -> recorder.states.containsKey("overview#house-consumption"));
    }

    @Test
    void silentBlockIsSwitchedOffButProvenBlocksAreNot() throws InterruptedException {
        setupGw15kEt();
        GoodWeInverterCore core = start(false, false, 30);
        await(() -> recorder.status == ThingStatus.ONLINE);
        for (int i = 0; i < GoodWeInverterCore.SILENT_BLOCK_LIMIT; i++) {
            core.publish(Map.of(GoodWePollBlock.BATTERY, new byte[24]), Map.of(GoodWePollBlock.METER_TOTALS,
                    new java.io.IOException("timeout"), GoodWePollBlock.METER, new java.io.IOException("timeout")),
                    true);
        }
        assertEquals(UnDefType.UNDEF, recorder.states.get("meter#reactive-power"));
        int before = inverter.reads.size();
        core.handleCommand("meter#reactive-power", org.openhab.core.types.RefreshType.REFRESH);
        core.handleCommand("compat#meter-total-power", org.openhab.core.types.RefreshType.REFRESH);
        await(() -> inverter.reads.size() > before);
        Thread.sleep(100);
        // Only the proven meter block is still read
        assertEquals(List.of(36025), inverter.reads.subList(before, inverter.reads.size()));
    }

    @Test
    void unknownModelIsNotPolled() throws InterruptedException {
        inverter.setDeviceInfo(10000, "5010KDTU224W0123", "GW10K-DT");
        start(true, false);
        await(() -> recorder.detail == ThingStatusDetail.CONFIGURATION_ERROR);
        Thread.sleep(200);
        assertEquals(List.of(35000), inverter.reads);
    }

    @Test
    void unknownModelCanBeReadButNeverWritten() throws InterruptedException {
        inverter.setDeviceInfo(10000, "5010KDTU224W0123", "GW10K-DT");
        GoodWeInverterCore core = start(true, true);
        await(() -> recorder.status == ThingStatus.ONLINE);
        core.handleCommand("control#ems-mode", new DecimalType(2));
        assertNotNull(core.setEmsMode(2, 1000));
        assertTrue(inverter.writes.isEmpty());
    }

    @Test
    void writesNeedWriteAccess() throws InterruptedException {
        setupGw15kEt();
        GoodWeInverterCore core = start(false, false);
        await(() -> recorder.status == ThingStatus.ONLINE);
        core.handleCommand("compat#ems-mode", new DecimalType(2));
        core.handleCommand("control#ems-power-set", new QuantityType<>(2000, Units.WATT));
        assertNotNull(core.setEmsMode(2, 1000));
        assertTrue(inverter.writes.isEmpty());
    }

    @Test
    void compatWriteIsSingleRegisterLikeDataThing() throws InterruptedException {
        setupGw15kEt();
        GoodWeInverterCore core = start(true, false);
        await(() -> recorder.status == ThingStatus.ONLINE);
        core.handleCommand("compat#ems-mode", new DecimalType(2));
        core.handleCommand("compat#meter-target-power-offset", new DecimalType(-100));
        await(() -> inverter.writes.size() == 2);
        assertArrayEquals(new int[] { 47511, 2 }, inverter.writes.get(0));
        assertArrayEquals(new int[] { 47120, 0xFF9C }, inverter.writes.get(1));
    }

    @Test
    void outOfRangeValuesAreNotWritten() throws InterruptedException {
        setupGw15kEt();
        GoodWeInverterCore core = start(true, false);
        await(() -> recorder.status == ThingStatus.ONLINE);
        core.handleCommand("compat#ems-mode", new DecimalType(42));
        core.handleCommand("control#ems-power-set", new QuantityType<>(20, Units.KILOWATT_HOUR));
        core.handleCommand("control#ems-power-set", new QuantityType<>("16 kW"));
        core.handleCommand("control#battery-dod", new DecimalType(120));
        core.handleCommand("overview#pv-power", new DecimalType(1));
        Thread.sleep(200);
        assertTrue(inverter.writes.isEmpty());
    }

    @Test
    void unitsAreConverted() throws InterruptedException {
        setupGw15kEt();
        GoodWeInverterCore core = start(true, false);
        await(() -> recorder.status == ThingStatus.ONLINE);
        core.handleCommand("control#ems-power-set", new QuantityType<>("3 kW"));
        core.handleCommand("control#battery-dod", new QuantityType<>(90, Units.PERCENT));
        await(() -> inverter.writes.size() == 2);
        assertArrayEquals(new int[] { 47512, 3000 }, inverter.writes.get(0));
        assertArrayEquals(new int[] { 45356, 10 }, inverter.writes.get(1));
    }

    @Test
    void emsModeActionWritesBothRegistersAtOnce() throws InterruptedException {
        setupGw15kEt();
        GoodWeInverterCore core = start(true, false);
        await(() -> recorder.status == ThingStatus.ONLINE);
        assertNull(core.setEmsMode(11, 3000));
        await(() -> inverter.writes.size() == 1);
        assertArrayEquals(new int[] { 47511, 11, 3000 }, inverter.writes.get(0));
    }

    @Test
    void operationModeSequenceLikeGoodweLibrary() throws InterruptedException {
        setupGw15kEt();
        GoodWeInverterCore core = start(true, false);
        await(() -> recorder.status == ThingStatus.ONLINE);
        assertNull(core.setOperationMode(0));
        await(() -> inverter.writes.size() == 3);
        assertArrayEquals(new int[] { 47000, 0 }, inverter.writes.get(0));
        assertArrayEquals(new int[] { 47511, 1, 0 }, inverter.writes.get(1));
        assertArrayEquals(new int[] { 47533, 1 }, inverter.writes.get(2));

        inverter.writes.clear();
        assertNull(core.setOperationMode(1));
        await(() -> inverter.writes.size() == 5);
        assertEquals(List.of("47000:1", "47511:7,0", "45252:1", "45248:4", "47533:1"),
                inverter.writes.stream().map(w -> w[0] + ":" + Arrays.stream(w, 1, w.length).mapToObj(String::valueOf)
                        .reduce((a, b) -> a + "," + b).orElse("")).toList());

        // Self-Use exists only on platform 745
        assertNotNull(core.setOperationMode(5));
    }

    @Test
    void refusedBlockIsDisabledAndItsChannelsAreUndef() throws InterruptedException {
        setupGw15kEt();
        inverter.unsupported.add(36052); // no extended meter data
        GoodWeInverterCore core = start(false, false);
        await(() -> recorder.status == ThingStatus.ONLINE && recorder.states.containsKey("meter#l1-voltage"));
        assertEquals(UnDefType.UNDEF, recorder.states.get("meter#l1-voltage"));
        // Other blocks are fine
        assertEquals(new DecimalType(87), recorder.states.get("compat#battery-soc"));
        long before = inverter.reads.stream().filter(a -> a == 36052).count();
        core.handleCommand("meter#l1-voltage", org.openhab.core.types.RefreshType.REFRESH);
        Thread.sleep(100);
        assertEquals(before, inverter.reads.stream().filter(a -> a == 36052).count());
    }
}
