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
package io.github.larsenlocke.binding.modbus.goodwe.internal.transport;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.openhab.core.common.NamedThreadFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.github.larsenlocke.binding.modbus.goodwe.internal.transport.GoodWeUdpProtocol.Validation;

/**
 * GoodWe UDP transport (default port 8899), as used by the GoodWe WiFi/LAN dongle and by the goodwe Python library.
 * <p>
 * Port of UdpInverterProtocol in goodwe/protocol.py of the goodwe Python library: one request at a time, a response
 * timeout per attempt, a number of retries, and reassembly of responses split over two datagrams.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public class GoodWeUdpTransport implements GoodWeTransport {

    private static final int MAX_DATAGRAM = 1024;

    private final Logger logger = LoggerFactory.getLogger(GoodWeUdpTransport.class);

    private final InetSocketAddress address;
    private final int unitId;
    private final int timeoutMillis;
    private final int retries;
    /** Requests are sent strictly one after another, like the asyncio lock in the Python library. */
    private final ExecutorService executor;

    public GoodWeUdpTransport(String host, int port, int unitId, int timeoutMillis, int retries) {
        this.address = new InetSocketAddress(host, port);
        this.unitId = unitId;
        this.timeoutMillis = timeoutMillis;
        this.retries = retries;
        this.executor = Executors.newSingleThreadExecutor(new NamedThreadFactory("binding-modbus-goodwe-udp-" + host));
    }

    @Override
    public void read(int address, int count, Consumer<byte[]> onSuccess, Consumer<Exception> onFailure) {
        byte[] request = GoodWeUdpProtocol.request(unitId, GoodWeUdpProtocol.READ, address, count);
        submit(() -> {
            byte[] response = exchange(request, GoodWeUdpProtocol.READ, address, count);
            onSuccess.accept(GoodWeUdpProtocol.readPayload(response));
        }, onFailure);
    }

    @Override
    public void write(int address, int[] registers, Runnable onSuccess, Consumer<Exception> onFailure) {
        byte[] request;
        int function;
        int value;
        if (registers.length == 1) {
            function = GoodWeUdpProtocol.WRITE_SINGLE;
            value = registers[0];
            request = GoodWeUdpProtocol.request(unitId, function, address, value);
        } else {
            function = GoodWeUdpProtocol.WRITE_MULTIPLE;
            value = registers.length;
            byte[] bytes = new byte[registers.length * 2];
            for (int i = 0; i < registers.length; i++) {
                bytes[2 * i] = (byte) (registers[i] >> 8);
                bytes[2 * i + 1] = (byte) registers[i];
            }
            request = GoodWeUdpProtocol.writeMultipleRequest(unitId, address, bytes);
        }
        submit(() -> {
            exchange(request, function, address, value);
            onSuccess.run();
        }, onFailure);
    }

    private interface Job {
        void run() throws Exception;
    }

    private void submit(Job job, Consumer<Exception> onFailure) {
        try {
            executor.execute(() -> {
                try {
                    job.run();
                } catch (Exception e) {
                    onFailure.accept(e);
                }
            });
        } catch (RejectedExecutionException e) {
            onFailure.accept(e);
        }
    }

    private byte[] exchange(byte[] request, int function, int address, int value)
            throws IOException, GoodWeRejectedException {
        IOException lastError = new SocketTimeoutException("No response");
        for (int attempt = 0; attempt <= retries; attempt++) {
            try (DatagramSocket socket = new DatagramSocket()) {
                socket.setSoTimeout(timeoutMillis);
                socket.connect(this.address);
                if (logger.isTraceEnabled()) {
                    logger.trace("GoodWe UDP {} sending {} (attempt {})", this.address, hex(request), attempt + 1);
                }
                socket.send(new DatagramPacket(request, request.length));

                byte[] response = new byte[0];
                while (true) {
                    DatagramPacket packet = new DatagramPacket(new byte[MAX_DATAGRAM], MAX_DATAGRAM);
                    socket.receive(packet);
                    byte[] part = Arrays.copyOf(packet.getData(), packet.getLength());
                    response = concat(response, part);
                    if (logger.isTraceEnabled()) {
                        logger.trace("GoodWe UDP {} received {}", this.address, hex(part));
                    }
                    Validation validation = GoodWeUdpProtocol.validate(response, function, address, value);
                    if (validation == Validation.VALID) {
                        return response;
                    } else if (validation == Validation.INVALID) {
                        logger.debug("GoodWe UDP {}: invalid response {}", this.address, hex(response));
                        break; // retry
                    }
                    // PARTIAL: wait for the rest of the response
                }
            } catch (SocketTimeoutException e) {
                logger.debug("GoodWe UDP {}: no response to request at {} within {} ms", this.address, address,
                        timeoutMillis);
                lastError = e;
            } catch (IOException e) {
                lastError = e;
            }
        }
        throw lastError;
    }

    private static byte[] concat(byte[] a, byte[] b) {
        byte[] result = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, result, a.length, b.length);
        return result;
    }

    private static String hex(byte[] bytes) {
        return HexFormat.of().formatHex(bytes);
    }

    @Override
    public boolean isUnsupportedAddress(Exception cause) {
        return cause instanceof GoodWeRejectedException rejected
                && rejected.getExceptionCode() == GoodWeUdpProtocol.ILLEGAL_DATA_ADDRESS;
    }

    @Override
    public boolean isRejected(Exception cause) {
        return cause instanceof GoodWeRejectedException;
    }

    @Override
    public void dispose() {
        executor.shutdownNow();
    }
}
