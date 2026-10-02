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

import static io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeBindingConstants.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import javax.measure.Unit;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.io.transport.modbus.ModbusBitUtilities;
import org.openhab.core.io.transport.modbus.ModbusConstants.ValueType;
import org.openhab.core.io.transport.modbus.ModbusRegisterArray;
import org.openhab.core.library.types.DecimalType;
import org.openhab.core.library.types.QuantityType;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.types.Command;
import org.openhab.core.types.RefreshType;
import org.openhab.core.types.State;
import org.openhab.core.types.UnDefType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.github.larsenlocke.binding.modbus.goodwe.internal.transport.GoodWeTransport;

/**
 * Transport independent logic of a GoodWe ET inverter thing: model check, poll cycles, publishing and writes.
 * <p>
 * Safety rules:
 * <ul>
 * <li>Before anything else the device information is read and the model is checked against the ET family model tags
 * of the goodwe Python library. An unknown model is not polled unless {@code allowUnknownModel} is set, and is never
 * written to.</li>
 * <li>Writes are only sent if {@code writeAccess} is enabled, and every value is checked against the register's
 * {@link GoodWeWriteRule} first.</li>
 * </ul>
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public class GoodWeInverterCore {

    /** Callbacks into the thing handler. */
    public interface Listener {
        void updateState(String channelId, State state);

        void updateStatus(ThingStatus status, ThingStatusDetail detail, @Nullable String description);

        void updateProperties(Map<String, String> properties);
    }

    /** A refused block is retried after this time, in case a firmware update added the registers. */
    static final long REFUSED_BLOCK_RETRY_MILLIS = TimeUnit.HOURS.toMillis(1);

    /** A non-proven block that times out this many times in a row while the inverter answers is switched off. */
    static final int SILENT_BLOCK_LIMIT = 3;

    private final Logger logger = LoggerFactory.getLogger(GoodWeInverterCore.class);

    private final GoodWeTransport transport;
    private final GoodWeInverterConfiguration config;
    private final ScheduledExecutorService scheduler;
    private final Listener listener;
    private final String name;

    private final Map<GoodWePollBlock, Long> refusedUntil = new EnumMap<>(GoodWePollBlock.class);
    /** Consecutive timeouts per block. */
    private final Map<GoodWePollBlock, Integer> silentCount = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile @Nullable GoodWeModel model;
    private volatile boolean modelVerified;
    private volatile boolean peakShavingSupported;
    private volatile @Nullable ScheduledFuture<?> job;
    private volatile @Nullable PollCycle currentCycle;
    private volatile long lastSettingsRead;
    private volatile long lastSeenPublished;
    private volatile long lastSuccess;
    private volatile boolean disposed;

    public GoodWeInverterCore(GoodWeTransport transport, GoodWeInverterConfiguration config,
            ScheduledExecutorService scheduler, Listener listener, String name) {
        this.transport = transport;
        this.config = config;
        this.scheduler = scheduler;
        this.listener = listener;
        this.name = name;
    }

    public void start() {
        identify();
    }

    public void dispose() {
        disposed = true;
        ScheduledFuture<?> localJob = job;
        if (localJob != null) {
            localJob.cancel(true);
        }
        job = null;
        currentCycle = null;
        transport.dispose();
    }

    public @Nullable GoodWeModel getModel() {
        return model;
    }

    // ===== Model check =====

    private void identify() {
        if (disposed) {
            return;
        }
        transport.read(DEVICE_INFO_START, GoodWeModel.REGISTER_COUNT, bytes -> {
            GoodWeModel detected = GoodWeModel.parse(bytes);
            model = detected;
            listener.updateProperties(properties(detected));
            if (detected.isEtFamily()) {
                modelVerified = true;
                logger.info("GoodWe {}: detected {} (ET family)", name, detected);
                probePeakShaving();
            } else if (config.allowUnknownModel) {
                modelVerified = false;
                logger.warn(
                        "GoodWe {}: {} is not a known ET family model. Reading anyway because allowUnknownModel is set; writing is disabled.",
                        name, detected);
                startPolling();
            } else {
                listener.updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.CONFIGURATION_ERROR, "Model "
                        + detected.getModelName() + " (S/N " + detected.getSerialNumber()
                        + ") is not a GoodWe ET/EH/BT/BH inverter supported by this binding. Set allowUnknownModel to read it anyway.");
            }
        }, cause -> {
            listener.updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.COMMUNICATION_ERROR,
                    "Cannot read device information: " + cause.getMessage());
            // Try again later; the inverter may be off at night or the connection not up yet
            if (!disposed) {
                scheduler.schedule(this::identify, config.pollInterval, TimeUnit.MILLISECONDS);
            }
        });
    }

    /** Peak shaving settings exist from ARM firmware 22 on; goodwe/et.py detects them by reading 47589. */
    private void probePeakShaving() {
        transport.read(47589, 6, bytes -> {
            peakShavingSupported = true;
            startPolling();
        }, cause -> {
            peakShavingSupported = false;
            startPolling();
        });
    }

    private Map<String, String> properties(GoodWeModel detected) {
        Map<String, String> properties = new HashMap<>();
        properties.put(PROP_SERIAL_NUMBER, detected.getSerialNumber());
        properties.put(PROP_MODEL_NAME, detected.getModelName());
        properties.put(PROP_RATED_POWER, detected.getRatedPower() + " W");
        properties.put(PROP_FIRMWARE, detected.getFirmware());
        properties.put(PROP_ARM_FIRMWARE, detected.getArmFirmware());
        properties.put(PROP_ARM_VERSION, String.valueOf(detected.getArmVersion()));
        properties.put(PROP_DSP_VERSION, detected.getDsp1Version() + "/" + detected.getDsp2Version());
        properties.put(PROP_MODBUS_PROTOCOL, String.valueOf(detected.getModbusProtocolVersion()));
        properties.put(PROP_FAMILY, detected.isEtFamily() ? "ET/EH/BT/BH" : "unknown");
        properties.put(PROP_PLATFORM, detected.getPlatform());
        properties.put(PROP_PHASES, detected.isSinglePhase() ? "1" : "3");
        return properties;
    }

    private void startPolling() {
        if (disposed) {
            return;
        }
        GoodWeModel detected = model;
        // Channels of features this model does not have stay UNDEF
        for (GoodWeRegister register : GoodWeRegister.values()) {
            if (detected != null && !detected.has(register.getFeature())) {
                listener.updateState(register.getChannelId(), UnDefType.UNDEF);
            }
        }
        lastSettingsRead = 0;
        job = scheduler.scheduleWithFixedDelay(this::startCycle, 0, config.pollInterval, TimeUnit.MILLISECONDS);
    }

    // ===== Polling =====

    /**
     * Collects the answers of one poll cycle and publishes them together, once every block has answered or failed,
     * or at the cycle deadline, whichever comes first. Answers arriving after the deadline are published one by one,
     * so a block that answers slowly or not at all can never hold back the others.
     */
    private class PollCycle {
        private final long startedAt = System.currentTimeMillis();
        private final Map<GoodWePollBlock, byte[]> results = new EnumMap<>(GoodWePollBlock.class);
        private final Map<GoodWePollBlock, Exception> failures = new EnumMap<>(GoodWePollBlock.class);
        private int pending;
        private boolean published;

        PollCycle(int blocks) {
            pending = blocks;
        }

        synchronized void success(GoodWePollBlock block, byte[] bytes) {
            if (published) {
                publish(Map.of(block, bytes), Map.of(), false);
                return;
            }
            results.put(block, bytes);
            countDown();
        }

        synchronized void failure(GoodWePollBlock block, Exception cause) {
            if (published) {
                publish(Map.of(), Map.of(block, cause), false);
                return;
            }
            failures.put(block, cause);
            countDown();
        }

        synchronized boolean isPending() {
            return pending > 0;
        }

        private void countDown() {
            if (--pending == 0) {
                flush();
            }
        }

        synchronized void flush() {
            if (published) {
                return;
            }
            published = true;
            if (pending > 0) {
                logger.debug("GoodWe {}: {} register blocks did not answer within the cycle deadline", name, pending);
            }
            publish(new EnumMap<>(results), new EnumMap<>(failures), true);
        }
    }

    /** Time after which a cycle publishes what it has, even if not every block has answered yet. */
    private long cycleDeadlineMillis() {
        return Math.max(2000, Math.min(config.pollInterval, 30000) * 3L / 4);
    }

    private void startCycle() {
        try {
            PollCycle previous = currentCycle;
            if (previous != null && previous.isPending()) {
                previous.flush();
                if (System.currentTimeMillis() - previous.startedAt < 2L * config.pollInterval) {
                    // Requests of the previous cycle are still queued; do not pile up more behind them
                    logger.debug("GoodWe {}: previous poll cycle still running, skipping this one", name);
                    return;
                }
            }
            long now = System.currentTimeMillis();
            boolean readSettings = now - lastSettingsRead >= config.settingsPollInterval * 1000L;
            if (readSettings) {
                lastSettingsRead = now;
            }
            // Proven blocks first, so they are read close together and are never delayed by the others
            List<GoodWePollBlock> blocks = new ArrayList<>();
            for (boolean proven : new boolean[] { true, false }) {
                for (GoodWePollBlock block : GoodWePollBlock.values()) {
                    if (block.isProven() == proven && isActive(block, now) && (readSettings || !block.isSettings())) {
                        blocks.add(block);
                    }
                }
            }
            PollCycle cycle = new PollCycle(blocks.size());
            currentCycle = cycle;
            scheduler.schedule(cycle::flush, cycleDeadlineMillis(), TimeUnit.MILLISECONDS);
            for (GoodWePollBlock block : blocks) {
                transport.read(block.getStart(), block.getLength(), bytes -> cycle.success(block, bytes),
                        cause -> cycle.failure(block, cause));
            }
        } catch (RuntimeException e) {
            // Must not propagate: an exception would silently end the scheduled poll job for good
            logger.debug("GoodWe {}: cannot poll: {}", name, e.getMessage(), e);
        }
    }

    private boolean isActive(GoodWePollBlock block, long now) {
        GoodWeModel detected = model;
        if (detected != null && !detected.has(block.getFeature())) {
            return false;
        }
        synchronized (refusedUntil) {
            Long until = refusedUntil.get(block);
            return until == null || now >= until;
        }
    }

    /** Re-reads one block right away, e.g. after a write or on REFRESH. */
    private void pollBlock(GoodWePollBlock block) {
        transport.read(block.getStart(), block.getLength(), bytes -> publish(Map.of(block, bytes), Map.of(), false),
                cause -> publish(Map.of(), Map.of(block, cause), false));
    }

    /**
     * Publishes the answers of a poll cycle ({@code cycle = true}) or of single, late or extra reads.
     */
    synchronized void publish(Map<GoodWePollBlock, byte[]> results, Map<GoodWePollBlock, Exception> failures,
            boolean cycle) {
        if (disposed) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!results.isEmpty()) {
            lastSuccess = now;
        }
        // The inverter counts as reachable while any block answered recently
        boolean reachable = lastSuccess > 0 && now - lastSuccess < 3L * config.pollInterval;

        Exception communicationError = null;
        for (Map.Entry<GoodWePollBlock, Exception> entry : failures.entrySet()) {
            GoodWePollBlock block = entry.getKey();
            Exception cause = entry.getValue();
            if (transport.isUnsupportedAddress(cause)) {
                // Like goodwe/et.py: a range the inverter does not provide is not read again (here: for an hour)
                disable(block, "the inverter does not provide registers " + block);
            } else if (transport.isRejected(cause)) {
                logger.debug("GoodWe {}: inverter rejected reading registers {}: {}", name, block, cause.getMessage());
            } else {
                // Timeout or connection problem: keep the last values, like a Modbus data thing does
                logger.debug("GoodWe {}: reading registers {} failed: {}", name, block, cause.getMessage());
                communicationError = cause;
                int silent = silentCount.merge(block, 1, Integer::sum);
                // Some firmware versions do not answer at all for registers they do not have. A block that stays
                // silent while others answer is switched off like a refused one - except the proven blocks.
                if (reachable && !block.isProven() && silent >= SILENT_BLOCK_LIMIT) {
                    disable(block, "registers " + block + " did not answer " + silent
                            + " times in a row although the inverter is reachable");
                }
            }
        }

        if (!results.isEmpty()) {
            listener.updateStatus(ThingStatus.ONLINE, ThingStatusDetail.NONE, null);
        } else if (communicationError != null && !reachable) {
            listener.updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.COMMUNICATION_ERROR,
                    "Failed to read from inverter: " + communicationError.getMessage());
        }

        GoodWeModel detected = model;
        Map<GoodWeRegister, DecimalType> values = new EnumMap<>(GoodWeRegister.class);
        for (Map.Entry<GoodWePollBlock, byte[]> entry : results.entrySet()) {
            GoodWePollBlock block = entry.getKey();
            byte[] bytes = entry.getValue();
            silentCount.remove(block);
            synchronized (refusedUntil) {
                if (refusedUntil.remove(block) != null) {
                    logger.info("GoodWe {}: registers {} are readable again", name, block);
                }
            }
            ModbusRegisterArray registers = new ModbusRegisterArray(bytes);
            for (GoodWeRegister register : GoodWeRegister.values()) {
                if (!block.contains(register)) {
                    continue;
                }
                if (detected != null && !detected.has(register.getFeature())) {
                    continue;
                }
                int index = register.getAddress() - block.getStart();
                try {
                    DecimalType raw = register.getDecoder() == GoodWeRegister.Decoder.TIMESTAMP ? null
                            : ModbusBitUtilities.extractStateFromRegisters(registers, index, register.getType())
                                    .orElse(null);
                    if (raw != null) {
                        values.put(register, raw);
                    }
                    listener.updateState(register.getChannelId(), register.toState(bytes, index, raw));
                } catch (RuntimeException e) {
                    // One bad value must not stop the remaining channels from updating
                    logger.debug("GoodWe {}: could not decode register {}: {}", name, register.getAddress(),
                            e.getMessage());
                }
            }
        }

        // Derived channels only from a poll cycle, so that all inputs come from the same cycle
        if (cycle && !results.isEmpty()) {
            for (GoodWeDerivedChannel derived : GoodWeDerivedChannel.values()) {
                if (derived == GoodWeDerivedChannel.LAST_SEEN) {
                    // Throttled, so a short poll interval does not flood the event bus and persistence
                    if (now - lastSeenPublished < config.lastSeenInterval * 1000L) {
                        continue;
                    }
                    lastSeenPublished = now;
                }
                try {
                    State state = derived.calculate(values);
                    // Inputs missing from this cycle: keep the last value instead of overwriting it with UNDEF
                    if (state != UnDefType.UNDEF) {
                        listener.updateState(derived.getChannelId(), state);
                    }
                } catch (RuntimeException e) {
                    logger.debug("GoodWe {}: could not calculate {}: {}", name, derived, e.getMessage());
                }
            }
        }
    }

    /** Stops reading a block for an hour and sets its channels UNDEF; logged once per block. */
    private void disable(GoodWePollBlock block, String reason) {
        boolean firstTime;
        synchronized (refusedUntil) {
            firstTime = refusedUntil.put(block, System.currentTimeMillis() + REFUSED_BLOCK_RETRY_MILLIS) == null;
        }
        silentCount.remove(block);
        if (firstTime) {
            logger.info("GoodWe {}: {}; not reading them for an hour, related channels stay UNDEF", name, reason);
        }
        setUndef(block);
    }

    private void setUndef(GoodWePollBlock block) {
        for (GoodWeRegister register : GoodWeRegister.values()) {
            if (block.contains(register)) {
                listener.updateState(register.getChannelId(), UnDefType.UNDEF);
            }
        }
    }

    // ===== Commands =====

    public void handleCommand(String channelId, Command command) {
        GoodWeRegister register = findRegister(channelId);
        if (register == null) {
            return;
        }
        if (command instanceof RefreshType) {
            GoodWePollBlock block = blockOf(register);
            if (isActive(block, System.currentTimeMillis())) {
                pollBlock(block);
            }
            return;
        }
        if (!register.isWritable()) {
            logger.debug("GoodWe {}: channel {} is read-only, ignoring command {}", name, channelId, command);
            return;
        }
        BigDecimal value;
        if (command instanceof QuantityType<?> quantity) {
            Unit<?> unit = register.getUnit();
            QuantityType<?> converted = unit == null ? quantity : quantity.toUnit(unit);
            if (converted == null) {
                logger.warn("GoodWe {}: cannot convert {} for channel {}", name, command, channelId);
                return;
            }
            value = converted.toBigDecimal();
        } else if (command instanceof DecimalType decimal) {
            value = decimal.toBigDecimal();
        } else {
            logger.warn("GoodWe {}: unsupported command {} for channel {}", name, command, channelId);
            return;
        }

        if (register == GoodWeRegister.OPERATION_MODE) {
            setOperationMode(value.intValue());
        } else {
            writeChecked(register, value, () -> pollBlock(blockOf(register)));
        }
    }

    /**
     * Sets EMS mode and power in one write (function code 16), so the inverter never runs the new mode with the old
     * power value.
     *
     * @return {@code null} if the write was sent, otherwise why not
     */
    public @Nullable String setEmsMode(int mode, int power) {
        String refusal = checkWriteAllowed();
        if (refusal == null) {
            refusal = check(GoodWeRegister.EMS_MODE, BigDecimal.valueOf(mode));
        }
        if (refusal == null) {
            refusal = check(GoodWeRegister.EMS_POWER_SET, BigDecimal.valueOf(power));
        }
        if (refusal != null) {
            logger.warn("GoodWe {}: not setting EMS mode {} / {} W: {}", name, mode, power, refusal);
            return refusal;
        }
        logger.info("GoodWe {}: setting EMS mode {} with power {} W", name, mode, power);
        transport.write(GoodWeRegister.EMS_MODE.getAddress(), new int[] { mode, power },
                () -> pollBlock(GoodWePollBlock.BATTERY_CONTROL),
                cause -> logger.warn("GoodWe {}: setting EMS mode {} / {} W failed: {}", name, mode, power,
                        cause.getMessage()));
        return null;
    }

    /**
     * Port of ET.set_operation_mode() of goodwe/et.py (without the emulated eco charge/discharge modes): writes the
     * work mode and the accompanying settings one after another.
     */
    public @Nullable String setOperationMode(int mode) {
        String refusal = checkWriteAllowed();
        if (refusal == null) {
            refusal = check(GoodWeRegister.OPERATION_MODE, BigDecimal.valueOf(mode));
        }
        GoodWeModel detected = model;
        if (refusal == null && mode == 5 && detected != null && !detected.getPlatform().equals("745")) {
            refusal = "Self-Use mode is only available on platform 745 inverters";
        }
        if (refusal == null && mode == 4 && !peakShavingSupported) {
            refusal = "Peak Shaving is not supported by this inverter firmware";
        }
        if (refusal != null) {
            logger.warn("GoodWe {}: not setting operation mode {}: {}", name, mode, refusal);
            return refusal;
        }

        List<int[]> steps = new ArrayList<>(); // {address, values...}
        steps.add(new int[] { GoodWeRegister.OPERATION_MODE.getAddress(), mode });
        if (mode == 1) {
            // Off-grid: EMS mode off-grid, backup supply on, cold start
            steps.add(new int[] { GoodWeRegister.EMS_MODE.getAddress(), 7, 0 });
            steps.add(new int[] { REGISTER_BACKUP_SUPPLY, 1 });
            steps.add(new int[] { REGISTER_COLD_START, 4 });
        } else {
            steps.add(new int[] { GoodWeRegister.EMS_MODE.getAddress(), 1, 0 });
        }
        if (mode != 3) {
            steps.add(new int[] { REGISTER_CLEAR_BATTERY_MODE, 1 });
        }
        logger.info("GoodWe {}: setting operation mode {} ({})", name, mode, GoodWeCodes.OPERATION_MODES.get(mode));
        writeSteps(steps, 0, () -> {
            pollBlock(GoodWePollBlock.SETTINGS_OPERATION_MODE);
            pollBlock(GoodWePollBlock.BATTERY_CONTROL);
        });
        return null;
    }

    private void writeSteps(List<int[]> steps, int index, Runnable done) {
        if (index >= steps.size()) {
            done.run();
            return;
        }
        int[] step = steps.get(index);
        int[] registers = new int[step.length - 1];
        System.arraycopy(step, 1, registers, 0, registers.length);
        transport.write(step[0], registers, () -> writeSteps(steps, index + 1, done),
                cause -> logger.warn("GoodWe {}: writing register {} failed, operation mode change aborted: {}", name,
                        step[0], cause.getMessage()));
    }

    private void writeChecked(GoodWeRegister register, BigDecimal value, Runnable done) {
        String refusal = checkWriteAllowed();
        if (refusal == null) {
            refusal = check(register, value);
        }
        if (refusal != null) {
            logger.warn("GoodWe {}: not writing {} to {}: {}", name, value, register.getChannelId(), refusal);
            return;
        }
        int raw = (int) register.toRawValue(value) & 0xFFFF;
        logger.info("GoodWe {}: writing {} to register {} ({})", name, value.toPlainString(), register.getAddress(),
                register.getChannelId());
        transport.write(register.getAddress(), new int[] { raw }, done, cause -> logger
                .warn("GoodWe {}: writing register {} failed: {}", name, register.getAddress(), cause.getMessage()));
    }

    private @Nullable String checkWriteAllowed() {
        if (!config.writeAccess) {
            return "write access is disabled in the thing configuration (writeAccess)";
        }
        if (!modelVerified) {
            return "the inverter model has not been verified as a GoodWe ET family inverter";
        }
        return null;
    }

    /** Checks a value against the register's rule and value type. */
    @Nullable
    String check(GoodWeRegister register, BigDecimal value) {
        GoodWeWriteRule rule = register.getWriteRule();
        ValueType writeType = register.getWriteType();
        if (rule == null || writeType == null) {
            return "register is read-only";
        }
        long raw;
        try {
            raw = register.toRawValue(value);
        } catch (ArithmeticException e) {
            return "value " + value + " is not a whole number";
        }
        GoodWeModel detected = model;
        String reason = rule.check(value.setScale(0, java.math.RoundingMode.HALF_UP).longValue(),
                detected == null ? 0 : detected.getRatedPower());
        if (reason != null) {
            return reason;
        }
        long min = writeType == ValueType.INT16 ? Short.MIN_VALUE : 0;
        long max = writeType == ValueType.INT16 ? Short.MAX_VALUE : 0xFFFF;
        return raw >= min && raw <= max ? null : "value does not fit into " + writeType;
    }

    static GoodWePollBlock blockOf(GoodWeRegister register) {
        for (GoodWePollBlock block : GoodWePollBlock.values()) {
            if (block.contains(register)) {
                return block;
            }
        }
        throw new IllegalStateException("Register " + register.getAddress() + " is not in any poll block");
    }

    private static @Nullable GoodWeRegister findRegister(String channelId) {
        for (GoodWeRegister register : GoodWeRegister.values()) {
            if (register.getChannelId().equals(channelId)) {
                return register;
            }
        }
        return null;
    }
}
