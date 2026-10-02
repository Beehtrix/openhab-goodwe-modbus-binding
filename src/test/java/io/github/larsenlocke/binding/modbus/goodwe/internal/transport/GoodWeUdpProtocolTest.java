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

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.HexFormat;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;

import io.github.larsenlocke.binding.modbus.goodwe.internal.transport.GoodWeUdpProtocol.Validation;

/**
 * Tests for {@link GoodWeUdpProtocol}.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
class GoodWeUdpProtocolTest {

    private static byte[] hex(String hex) {
        return HexFormat.of().parseHex(hex.replace(" ", ""));
    }

    /** A response as the dongle sends it: AA 55 header, then Modbus RTU frame with CRC over everything after it. */
    private static byte[] response(String body) {
        byte[] frame = hex("AA55" + body.replace(" ", ""));
        byte[] result = Arrays.copyOf(frame, frame.length + 2);
        int crc = GoodWeUdpProtocol.crc(frame, 2, frame.length);
        result[frame.length] = (byte) crc;
        result[frame.length + 1] = (byte) (crc >> 8);
        return result;
    }

    @Test
    void requestUsesStandardModbusCrc() {
        // Well-known Modbus RTU example: read 10 holding registers of slave 1 from address 0
        assertArrayEquals(hex("01 03 00 00 00 0A C5 CD"), GoodWeUdpProtocol.request(1, 3, 0, 10));
    }

    @Test
    void readRequestForDeviceInfo() {
        byte[] request = GoodWeUdpProtocol.request(0xF7, 3, 35000, 33);
        assertArrayEquals(hex("F7 03 88 B8 00 21"), Arrays.copyOf(request, 6));
        assertEquals(8, request.length);
    }

    @Test
    void writeMultipleRequestLayout() {
        byte[] request = GoodWeUdpProtocol.writeMultipleRequest(0xF7, 47511, hex("000B 0BB8"));
        assertArrayEquals(hex("F7 10 B9 97 00 02 04 00 0B 0B B8"), Arrays.copyOf(request, 11));
        int crc = GoodWeUdpProtocol.crc(request, 0, 11);
        assertEquals((byte) crc, request[11]);
        assertEquals((byte) (crc >> 8), request[12]);
    }

    @Test
    void validReadResponse() throws GoodWeRejectedException {
        byte[] data = response("F7 03 04 0001 0002");
        assertEquals(Validation.VALID, GoodWeUdpProtocol.validate(data, 3, 35000, 2));
        assertArrayEquals(hex("0001 0002"), GoodWeUdpProtocol.readPayload(data));
    }

    @Test
    void responseSplitOverTwoDatagramsIsPartial() throws GoodWeRejectedException {
        byte[] data = response("F7 03 04 0001 0002");
        assertEquals(Validation.PARTIAL, GoodWeUdpProtocol.validate(Arrays.copyOf(data, 6), 3, 35000, 2));
    }

    @Test
    void corruptedResponseIsInvalid() throws GoodWeRejectedException {
        byte[] data = response("F7 03 04 0001 0002");
        data[6] ^= 0x01;
        assertEquals(Validation.INVALID, GoodWeUdpProtocol.validate(data, 3, 35000, 2));
    }

    @Test
    void wrongLengthIsInvalid() throws GoodWeRejectedException {
        assertEquals(Validation.INVALID, GoodWeUdpProtocol.validate(response("F7 03 04 0001 0002"), 3, 35000, 3));
    }

    @Test
    void exceptionResponseIsRejected() {
        GoodWeRejectedException e = assertThrows(GoodWeRejectedException.class,
                () -> GoodWeUdpProtocol.validate(response("F7 83 02"), 3, 36052, 6));
        assertEquals(GoodWeUdpProtocol.ILLEGAL_DATA_ADDRESS, e.getExceptionCode());
    }

    @Test
    void writeSingleEcho() throws GoodWeRejectedException {
        assertEquals(Validation.VALID, GoodWeUdpProtocol.validate(response("F7 06 B9 97 0002"), 6, 47511, 2));
        assertEquals(Validation.INVALID, GoodWeUdpProtocol.validate(response("F7 06 B9 97 0003"), 6, 47511, 2));
        // Negative values are echoed as signed 16 bit
        assertEquals(Validation.VALID, GoodWeUdpProtocol.validate(response("F7 06 B8 00 FF9C"), 6, 47104, 0xFF9C));
    }

    @Test
    void writeMultipleEchoContainsRegisterCount() throws GoodWeRejectedException {
        assertEquals(Validation.VALID, GoodWeUdpProtocol.validate(response("F7 10 B9 97 0002"), 0x10, 47511, 2));
    }
}
