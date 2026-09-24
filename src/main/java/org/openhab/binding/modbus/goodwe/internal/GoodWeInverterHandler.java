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
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.modbus.goodwe.internal.GoodWeRequestPlanner.Block;
import org.openhab.binding.modbus.handler.BaseModbusThingHandler;
import org.openhab.core.io.transport.modbus.AsyncModbusFailure;
import org.openhab.core.io.transport.modbus.AsyncModbusReadResult;
import org.openhab.core.io.transport.modbus.ModbusBitUtilities;
import org.openhab.core.io.transport.modbus.ModbusReadFunctionCode;
import org.openhab.core.io.transport.modbus.ModbusReadRequestBlueprint;
import org.openhab.core.io.transport.modbus.ModbusRegisterArray;
import org.openhab.core.io.transport.modbus.ModbusWriteRegisterRequestBlueprint;
import org.openhab.core.io.transport.modbus.ModbusWriteRequestBlueprint;
import org.openhab.core.io.transport.modbus.exception.ModbusSlaveErrorResponseException;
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
 * Polls a GoodWe ET/EH/BT/BH hybrid inverter over the Modbus bridge and writes its EMS control registers.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public class GoodWeInverterHandler extends BaseModbusThingHandler {

    private final Logger logger = LoggerFactory.getLogger(GoodWeInverterHandler.class);

    private final List<Block> blocks = GoodWeRequestPlanner.plan(Arrays.asList(GoodWeRegister.values()));

    /** Start addresses of blocks the inverter refused, so the warning is logged once and not on every poll. */
    private final Set<Integer> refusedBlocks = ConcurrentHashMap.newKeySet();

    private GoodWeInverterConfiguration config = new GoodWeInverterConfiguration();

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
        logger.debug("GoodWe {}: polling {} register blocks: {}", getThing().getUID(), blocks.size(), blocks);

        submitOneTimePoll(readRequest(DEVICE_INFO_START, DEVICE_INFO_LENGTH), this::updateDeviceInfo,
                failure -> logger.debug("Could not read GoodWe device information: {}",
                        failure.getCause().getMessage()));

        for (Block block : blocks) {
            registerRegularPoll(readRequest(block.start(), block.length()), config.pollInterval, 0,
                    result -> readSuccessful(block, result), failure -> readFailed(block, failure));
        }
    }

    @Override
    public void handleCommand(ChannelUID channelUID, Command command) {
        GoodWeRegister register = findRegister(channelUID);
        if (register == null) {
            return;
        }
        if (command instanceof RefreshType) {
            pollBlockOf(register);
        } else if (register.isWritable()) {
            write(register, command);
        } else {
            logger.debug("Channel {} is read-only, ignoring command {}", channelUID, command);
        }
    }

    private void write(GoodWeRegister register, Command command) {
        int raw;
        try {
            raw = register.toRawValue(command);
        } catch (IllegalArgumentException e) {
            logger.warn("GoodWe: {}", e.getMessage());
            return;
        }
        logger.debug("GoodWe: writing {} (raw {}) to register {}", command, raw, register.getAddress());
        ModbusWriteRequestBlueprint request = new ModbusWriteRegisterRequestBlueprint(getSlaveId(),
                register.getAddress(), new ModbusRegisterArray(raw), false, config.maxTries);
        submitOneTimeWrite(request, result -> pollBlockOf(register),
                failure -> logger.warn("GoodWe: writing {} to register {} failed: {}", command,
                        register.getAddress(), failure.getCause().getMessage()));
    }

    private void pollBlockOf(GoodWeRegister register) {
        for (Block block : blocks) {
            if (block.contains(register)) {
                submitOneTimePoll(readRequest(block.start(), block.length()), result -> readSuccessful(block, result),
                        failure -> readFailed(block, failure));
                return;
            }
        }
    }

    private ModbusReadRequestBlueprint readRequest(int start, int length) {
        return new ModbusReadRequestBlueprint(getSlaveId(), ModbusReadFunctionCode.READ_MULTIPLE_REGISTERS, start,
                length, config.maxTries);
    }

    private void readSuccessful(Block block, AsyncModbusReadResult result) {
        result.getRegisters().ifPresent(registers -> {
            if (getThing().getStatus() != ThingStatus.ONLINE) {
                updateStatus(ThingStatus.ONLINE);
            }
            if (refusedBlocks.remove(block.start())) {
                logger.info("GoodWe: registers {} are readable again", block);
            }
            for (GoodWeRegister register : block.registers()) {
                int index = register.getAddress() - block.start();
                try {
                    ModbusBitUtilities.extractStateFromRegisters(registers, index, register.getType())
                            .map(register::toState)
                            .ifPresent(state -> updateState(register.getChannelId(), state));
                } catch (RuntimeException e) {
                    // One bad value must not stop the remaining channels from updating
                    logger.debug("GoodWe: could not decode register {}: {}", register.getAddress(), e.getMessage());
                }
            }
        });
    }

    private void readFailed(Block block, AsyncModbusFailure<ModbusReadRequestBlueprint> failure) {
        Exception cause = failure.getCause();
        if (cause instanceof ModbusSlaveErrorResponseException) {
            // The inverter answered but refused this range, e.g. no smart meter or battery on this model.
            // The connection itself is fine, so the thing stays online.
            if (refusedBlocks.add(block.start())) {
                logger.warn("GoodWe: inverter refused reading registers {}: {}. Related channels stay UNDEF.",
                        block, cause.getMessage());
            }
            block.registers().forEach(register -> updateState(register.getChannelId(), UnDefType.UNDEF));
            return;
        }
        logger.debug("GoodWe: reading registers {} failed", block, cause);
        updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.COMMUNICATION_ERROR,
                "Failed to read registers " + block + ": " + cause.getMessage());
    }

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
