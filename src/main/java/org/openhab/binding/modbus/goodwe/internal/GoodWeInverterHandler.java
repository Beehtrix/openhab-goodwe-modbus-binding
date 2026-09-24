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

import static org.openhab.binding.modbus.goodwe.internal.GoodWeBindingConstants.*;

import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.modbus.handler.BaseModbusThingHandler;
import org.openhab.core.io.transport.modbus.AsyncModbusReadResult;
import org.openhab.core.io.transport.modbus.ModbusBitUtilities;
import org.openhab.core.io.transport.modbus.ModbusConstants.ValueType;
import org.openhab.core.io.transport.modbus.ModbusReadFunctionCode;
import org.openhab.core.io.transport.modbus.ModbusReadRequestBlueprint;
import org.openhab.core.io.transport.modbus.ModbusRegisterArray;
import org.openhab.core.io.transport.modbus.ModbusWriteRegisterRequestBlueprint;
import org.openhab.core.io.transport.modbus.exception.ModbusSlaveErrorResponseException;
import org.openhab.core.library.types.DecimalType;
import org.openhab.core.library.types.QuantityType;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.types.Command;
import org.openhab.core.types.RefreshType;
import org.openhab.core.types.UnDefType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Polls a GoodWe ET series hybrid inverter over the Modbus bridge and writes its control registers.
 * <p>
 * Each poll cycle sends one read request per {@link GoodWePollBlock} back to back and only publishes the channel
 * states once all answers of the cycle have arrived. All channels are therefore updated together from one consistent
 * set of readings, instead of independently like separate poller things.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public class GoodWeInverterHandler extends BaseModbusThingHandler {

    private final Logger logger = LoggerFactory.getLogger(GoodWeInverterHandler.class);

    /** Blocks the inverter refused, so the warning is logged once and not on every poll. */
    private final Set<GoodWePollBlock> refusedBlocks = ConcurrentHashMap.newKeySet();

    private GoodWeInverterConfiguration config = new GoodWeInverterConfiguration();
    private @Nullable ScheduledFuture<?> pollJob;
    private volatile @Nullable PollCycle currentCycle;

    public GoodWeInverterHandler(Thing thing) {
        super(thing);
    }

    @Override
    public void modbusInitialize() {
        config = getConfigAs(GoodWeInverterConfiguration.class);
        if (config.pollInterval < 100) {
            updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.CONFIGURATION_ERROR,
                    "Invalid poll interval: " + config.pollInterval);
            return;
        }
        if (config.maxTries < 1) {
            updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.CONFIGURATION_ERROR,
                    "Invalid maximum tries: " + config.maxTries);
            return;
        }
        updateStatus(ThingStatus.UNKNOWN);
        refusedBlocks.clear();

        try {
            submitOneTimePoll(readRequest(DEVICE_INFO_START, DEVICE_INFO_LENGTH), this::updateDeviceInfo,
                    failure -> logger.debug("GoodWe: could not read device information: {}",
                            failure.getCause().getMessage()));
        } catch (IllegalStateException e) {
            logger.debug("GoodWe: cannot read device information yet: {}", e.getMessage());
        }

        pollJob = scheduler.scheduleWithFixedDelay(this::startCycle, 0, config.pollInterval, TimeUnit.MILLISECONDS);
    }

    @Override
    public void dispose() {
        ScheduledFuture<?> job = pollJob;
        if (job != null) {
            job.cancel(true);
            pollJob = null;
        }
        currentCycle = null;
        super.dispose();
    }

    @Override
    public void handleCommand(ChannelUID channelUID, Command command) {
        GoodWeRegister register = findRegister(channelUID);
        if (register == null) {
            return;
        }
        if (command instanceof RefreshType) {
            pollSingleBlock(blockOf(register));
            return;
        }
        ValueType writeType = register.getWriteType();
        if (writeType == null) {
            logger.debug("GoodWe: channel {} is read-only, ignoring command {}", channelUID, command);
            return;
        }

        // A Number:Power item may send "3000 W"; the register takes the bare number like the data thing did
        Command bare = command instanceof QuantityType<?> quantity ? new DecimalType(quantity.toBigDecimal())
                : command;
        ModbusRegisterArray registers;
        try {
            // Same conversion the Modbus data thing uses for writeValueType
            registers = ModbusBitUtilities.commandToRegisters(bare, writeType);
        } catch (IllegalArgumentException e) {
            logger.warn("GoodWe: cannot write {} to register {}: {}", command, register.getAddress(), e.getMessage());
            return;
        }
        logger.debug("GoodWe: writing {} to register {}", bare, register.getAddress());
        submitOneTimeWrite(
                new ModbusWriteRegisterRequestBlueprint(getSlaveId(), register.getAddress(), registers, false,
                        config.maxTries),
                result -> pollSingleBlock(blockOf(register)),
                failure -> logger.warn("GoodWe: writing {} to register {} failed: {}", bare, register.getAddress(),
                        failure.getCause().getMessage()));
    }

    // --- Polling ---

    /** Collects the answers of one poll cycle; publishes once every block has answered or failed. */
    private class PollCycle {
        private final long startedAt = System.currentTimeMillis();
        private final Map<GoodWePollBlock, ModbusRegisterArray> results = new EnumMap<>(GoodWePollBlock.class);
        private final Map<GoodWePollBlock, Exception> failures = new EnumMap<>(GoodWePollBlock.class);
        private int pending = GoodWePollBlock.values().length;

        synchronized void success(GoodWePollBlock block, ModbusRegisterArray registers) {
            results.put(block, registers);
            countDown();
        }

        synchronized void failure(GoodWePollBlock block, Exception cause) {
            failures.put(block, cause);
            countDown();
        }

        synchronized boolean isDone() {
            return pending == 0;
        }

        private void countDown() {
            if (--pending == 0 && currentCycle == this) {
                publish(results, failures);
            }
        }
    }

    private void startCycle() {
        PollCycle previous = currentCycle;
        if (previous != null && !previous.isDone()
                && System.currentTimeMillis() - previous.startedAt < Math.max(config.pollInterval, 30000)) {
            logger.debug("GoodWe: previous poll cycle still running, skipping this one");
            return;
        }
        PollCycle cycle = new PollCycle();
        currentCycle = cycle;
        try {
            for (GoodWePollBlock block : GoodWePollBlock.values()) {
                submitOneTimePoll(readRequest(block.getStart(), block.getLength()),
                        result -> result.getRegisters().ifPresentOrElse(r -> cycle.success(block, r),
                                () -> cycle.failure(block, new IllegalStateException("empty response"))),
                        failure -> cycle.failure(block, failure.getCause()));
            }
        } catch (RuntimeException e) {
            // Usually the bridge is not (yet) connected; the base class has already set the thing status.
            // Must not propagate: an exception would silently end the scheduled poll job for good.
            logger.debug("GoodWe: cannot poll: {}", e.getMessage());
            currentCycle = null;
        }
    }

    /** Re-reads one block right away, e.g. after a write or on REFRESH. */
    private void pollSingleBlock(GoodWePollBlock block) {
        submitOneTimePoll(readRequest(block.getStart(), block.getLength()),
                result -> result.getRegisters().ifPresent(r -> publish(Map.of(block, r), Map.of())),
                failure -> publish(Map.of(), Map.of(block, failure.getCause())));
    }

    private ModbusReadRequestBlueprint readRequest(int start, int length) {
        return new ModbusReadRequestBlueprint(getSlaveId(), ModbusReadFunctionCode.READ_MULTIPLE_REGISTERS, start,
                length, config.maxTries);
    }

    private synchronized void publish(Map<GoodWePollBlock, ModbusRegisterArray> results,
            Map<GoodWePollBlock, Exception> failures) {
        Exception communicationError = null;
        for (Map.Entry<GoodWePollBlock, Exception> entry : failures.entrySet()) {
            GoodWePollBlock block = entry.getKey();
            Exception cause = entry.getValue();
            if (cause instanceof ModbusSlaveErrorResponseException) {
                // The inverter answered but refused this range; the connection itself is fine
                if (refusedBlocks.add(block)) {
                    logger.warn("GoodWe: inverter refused reading registers {}: {}. Related channels stay UNDEF.",
                            block, cause.getMessage());
                }
                for (GoodWeRegister register : GoodWeRegister.values()) {
                    if (block.contains(register)) {
                        updateState(register.getChannelId(), UnDefType.UNDEF);
                    }
                }
            } else {
                // Timeout or connection problem: keep the last values, like a Modbus data thing does
                logger.debug("GoodWe: reading registers {} failed", block, cause);
                communicationError = cause;
            }
        }

        if (!results.isEmpty()) {
            if (getThing().getStatus() != ThingStatus.ONLINE) {
                updateStatus(ThingStatus.ONLINE);
            }
        } else if (communicationError != null) {
            updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.COMMUNICATION_ERROR,
                    "Failed to read from inverter: " + communicationError.getMessage());
        }

        for (Map.Entry<GoodWePollBlock, ModbusRegisterArray> entry : results.entrySet()) {
            GoodWePollBlock block = entry.getKey();
            if (refusedBlocks.remove(block)) {
                logger.info("GoodWe: registers {} are readable again", block);
            }
            for (GoodWeRegister register : GoodWeRegister.values()) {
                if (!block.contains(register)) {
                    continue;
                }
                int index = register.getAddress() - block.getStart();
                try {
                    ModbusBitUtilities.extractStateFromRegisters(entry.getValue(), index, register.getReadType())
                            .map(register::toState).ifPresent(state -> updateState(register.getChannelId(), state));
                } catch (RuntimeException e) {
                    // One bad value must not stop the remaining channels from updating
                    logger.debug("GoodWe: could not decode register {}: {}", register.getAddress(), e.getMessage());
                }
            }
        }
    }

    // --- Device information ---

    private void updateDeviceInfo(AsyncModbusReadResult result) {
        result.getRegisters().ifPresent(registers -> {
            byte[] bytes = registers.getBytes();
            getThing().setProperty(PROP_MODBUS_PROTOCOL, String.valueOf(ModbusBitUtilities.extractUInt16(bytes, 0)));
            getThing().setProperty(PROP_RATED_POWER, ModbusBitUtilities.extractUInt16(bytes, 2) + " W");
            getThing().setProperty(PROP_SERIAL_NUMBER, readString(registers, 3, 16));
            getThing().setProperty(PROP_MODEL_NAME, readString(registers, 11, 10));
            getThing().setProperty(PROP_FIRMWARE, readString(registers, 21, 12));
            getThing().setProperty(PROP_ARM_FIRMWARE, readString(registers, 27, 12));
        });
    }

    private static String readString(ModbusRegisterArray registers, int registerIndex, int byteLength) {
        return ModbusBitUtilities.extractStringFromRegisters(registers, registerIndex, byteLength,
                StandardCharsets.US_ASCII).trim();
    }

    // --- Helpers ---

    static GoodWePollBlock blockOf(GoodWeRegister register) {
        for (GoodWePollBlock block : GoodWePollBlock.values()) {
            if (block.contains(register)) {
                return block;
            }
        }
        throw new IllegalStateException("Register " + register.getAddress() + " is not in any poll block");
    }

    private static @Nullable GoodWeRegister findRegister(ChannelUID channelUID) {
        String id = channelUID.getId();
        for (GoodWeRegister register : GoodWeRegister.values()) {
            if (register.getChannelId().equals(id)) {
                return register;
            }
        }
        return null;
    }
}
