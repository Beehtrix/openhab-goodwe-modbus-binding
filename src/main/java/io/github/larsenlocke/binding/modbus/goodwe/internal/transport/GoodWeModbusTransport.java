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
package io.github.larsenlocke.binding.modbus.goodwe.internal.transport;

import java.util.function.Consumer;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.openhab.binding.modbus.handler.BaseModbusThingHandler;
import org.openhab.core.io.transport.modbus.ModbusReadFunctionCode;
import org.openhab.core.io.transport.modbus.ModbusReadRequestBlueprint;
import org.openhab.core.io.transport.modbus.ModbusRegisterArray;
import org.openhab.core.io.transport.modbus.ModbusWriteRegisterRequestBlueprint;
import org.openhab.core.io.transport.modbus.exception.ModbusSlaveErrorResponseException;

/**
 * Transport through the bridge of the openHAB Modbus binding (Modbus TCP or serial). Connection handling, retries
 * and the time between transactions are configured on the bridge.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public class GoodWeModbusTransport implements GoodWeTransport {

    private final BaseModbusThingHandler handler;
    private final int maxTries;

    public GoodWeModbusTransport(BaseModbusThingHandler handler, int maxTries) {
        this.handler = handler;
        this.maxTries = maxTries;
    }

    @Override
    public void read(int address, int count, Consumer<byte[]> onSuccess, Consumer<Exception> onFailure) {
        try {
            handler.submitOneTimePoll(
                    new ModbusReadRequestBlueprint(handler.getSlaveId(), ModbusReadFunctionCode.READ_MULTIPLE_REGISTERS,
                            address, count, maxTries),
                    result -> result.getRegisters().ifPresentOrElse(registers -> onSuccess.accept(registers.getBytes()),
                            () -> onFailure.accept(new IllegalStateException("Empty response"))),
                    failure -> onFailure.accept(failure.getCause()));
        } catch (IllegalStateException e) {
            // Bridge not initialized
            onFailure.accept(e);
        }
    }

    @Override
    public void write(int address, int[] registers, Runnable onSuccess, Consumer<Exception> onFailure) {
        try {
            // Function code 06 for a single register, like a Modbus data thing; 16 for several registers
            handler.submitOneTimeWrite(
                    new ModbusWriteRegisterRequestBlueprint(handler.getSlaveId(), address,
                            new ModbusRegisterArray(registers), registers.length > 1, maxTries),
                    result -> onSuccess.run(), failure -> onFailure.accept(failure.getCause()));
        } catch (IllegalStateException e) {
            onFailure.accept(e);
        }
    }

    @Override
    public boolean isUnsupportedAddress(Exception cause) {
        return cause instanceof ModbusSlaveErrorResponseException rejected
                && rejected.getExceptionCode() == ModbusSlaveErrorResponseException.ILLEGAL_DATA_ACCESS;
    }

    @Override
    public boolean isRejected(Exception cause) {
        return cause instanceof ModbusSlaveErrorResponseException;
    }

    @Override
    public void dispose() {
        // The bridge owns the connection
    }
}
