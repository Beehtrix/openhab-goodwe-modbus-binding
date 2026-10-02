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

import java.util.Arrays;

import org.eclipse.jdt.annotation.NonNullByDefault;

/**
 * Frames of the GoodWe UDP protocol (port 8899): Modbus RTU requests sent as UDP datagrams, answered with an
 * {@code AA 55} header followed by a Modbus RTU response.
 * <p>
 * Port of goodwe/modbus.py of the goodwe Python library (https://github.com/marcelblijleven/goodwe):
 * create_modbus_rtu_request, create_modbus_rtu_multi_request and validate_modbus_rtu_response.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public final class GoodWeUdpProtocol {

    public static final int READ = 0x03;
    public static final int WRITE_SINGLE = 0x06;
    public static final int WRITE_MULTIPLE = 0x10;

    /** Modbus exception code for a register range the inverter does not provide. */
    public static final int ILLEGAL_DATA_ADDRESS = 2;

    private static final int[] CRC_TABLE = createCrcTable();

    /** Result of validating a received datagram. */
    public enum Validation {
        VALID,
        /** The datagram is the first part of a longer response; wait for the rest. */
        PARTIAL,
        INVALID
    }

    private GoodWeUdpProtocol() {
    }

    private static int[] createCrcTable() {
        int[] table = new int[256];
        for (int i = 0; i < 256; i++) {
            int crc = 0;
            int buffer = i << 1;
            for (int bit = 8; bit > 0; bit--) {
                buffer >>= 1;
                if (((buffer ^ crc) & 0x0001) != 0) {
                    crc = (crc >> 1) ^ 0xA001;
                } else {
                    crc >>= 1;
                }
            }
            table[i] = crc;
        }
        return table;
    }

    /** Modbus CRC-16 of {@code data[from..to)}. */
    public static int crc(byte[] data, int from, int to) {
        int crc = 0xFFFF;
        for (int i = from; i < to; i++) {
            crc = (crc >> 8) ^ CRC_TABLE[(crc ^ data[i]) & 0xFF];
        }
        return crc;
    }

    /** Read holding registers (function 03) or write a single register (function 06). */
    public static byte[] request(int unitId, int function, int address, int value) {
        byte[] data = new byte[8];
        data[0] = (byte) unitId;
        data[1] = (byte) function;
        data[2] = (byte) (address >> 8);
        data[3] = (byte) address;
        data[4] = (byte) (value >> 8);
        data[5] = (byte) value;
        appendCrc(data, 6);
        return data;
    }

    /** Write multiple registers (function 16). {@code values} holds the register bytes, big endian. */
    public static byte[] writeMultipleRequest(int unitId, int address, byte[] values) {
        byte[] data = new byte[9 + values.length];
        data[0] = (byte) unitId;
        data[1] = (byte) WRITE_MULTIPLE;
        data[2] = (byte) (address >> 8);
        data[3] = (byte) address;
        data[4] = 0;
        data[5] = (byte) (values.length / 2);
        data[6] = (byte) values.length;
        System.arraycopy(values, 0, data, 7, values.length);
        appendCrc(data, 7 + values.length);
        return data;
    }

    private static void appendCrc(byte[] data, int length) {
        int crc = crc(data, 0, length);
        data[length] = (byte) crc;
        data[length + 1] = (byte) (crc >> 8);
    }

    /**
     * Validates a response.
     *
     * @param data the received bytes
     * @param function the function code of the request
     * @param address the register address of the request
     * @param value register count (read, write multiple) or register value (write single) of the request
     * @throws GoodWeRejectedException if the inverter answered with a Modbus exception
     */
    public static Validation validate(byte[] data, int function, int address, int value)
            throws GoodWeRejectedException {
        if (data.length <= 4) {
            return Validation.INVALID;
        }
        int responseFunction = data[3] & 0xFF;
        int expectedLength;
        if (responseFunction == READ) {
            if ((data[4] & 0xFF) != value * 2) {
                return Validation.INVALID;
            }
            expectedLength = (data[4] & 0xFF) + 7;
            if (data.length < expectedLength) {
                return Validation.PARTIAL;
            }
        } else if (responseFunction == WRITE_SINGLE || responseFunction == WRITE_MULTIPLE) {
            expectedLength = 10;
            if (data.length < expectedLength) {
                return Validation.INVALID;
            }
            if (u16(data, 4) != address || (short) u16(data, 6) != (short) value) {
                return Validation.INVALID;
            }
        } else {
            expectedLength = data.length;
        }

        int crcOffset = expectedLength - 2;
        int received = (data[crcOffset] & 0xFF) | ((data[crcOffset + 1] & 0xFF) << 8);
        if (crc(data, 2, crcOffset) != received) {
            return Validation.INVALID;
        }
        if (responseFunction != function) {
            throw new GoodWeRejectedException(data[4] & 0xFF);
        }
        return Validation.VALID;
    }

    /** Payload of a valid read response: the register bytes. */
    public static byte[] readPayload(byte[] data) {
        return Arrays.copyOfRange(data, 5, 5 + (data[4] & 0xFF));
    }

    private static int u16(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 8) | (data[offset + 1] & 0xFF);
    }
}
