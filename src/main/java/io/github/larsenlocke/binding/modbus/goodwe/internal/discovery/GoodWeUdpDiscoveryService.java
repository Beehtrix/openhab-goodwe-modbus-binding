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
package io.github.larsenlocke.binding.modbus.goodwe.internal.discovery;

import static io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeBindingConstants.*;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.config.discovery.AbstractDiscoveryService;
import org.openhab.core.config.discovery.DiscoveryResultBuilder;
import org.openhab.core.config.discovery.DiscoveryService;
import org.openhab.core.thing.ThingUID;
import org.osgi.service.component.annotations.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeModel;
import io.github.larsenlocke.binding.modbus.goodwe.internal.transport.GoodWeUdpTransport;

/**
 * Finds GoodWe inverters in the local network with the broadcast of goodwe.search_inverters() (UDP port 48899),
 * then reads each one's device information over the UDP protocol and proposes ET family inverters.
 * Only runs when a scan is started in the UI.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
@Component(service = DiscoveryService.class, configurationPid = "discovery.goodwe")
public class GoodWeUdpDiscoveryService extends AbstractDiscoveryService {

    private static final int SEARCH_TIMEOUT_SECONDS = 15;
    private static final int LISTEN_MILLIS = 3000;

    private final Logger logger = LoggerFactory.getLogger(GoodWeUdpDiscoveryService.class);

    public GoodWeUdpDiscoveryService() {
        super(Set.of(THING_TYPE_ET_INVERTER_UDP), SEARCH_TIMEOUT_SECONDS, false);
    }

    @Override
    protected void startScan() {
        scheduler.execute(this::scan);
    }

    private void scan() {
        for (String host : searchInverters()) {
            probe(host);
        }
    }

    /** Broadcasts the discovery message and collects the IP addresses from the answers ("ip,mac,name"). */
    private Set<String> searchInverters() {
        Set<String> hosts = new LinkedHashSet<>();
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);
            socket.setSoTimeout(500);
            byte[] message = DISCOVERY_MESSAGE.getBytes(StandardCharsets.US_ASCII);
            socket.send(new DatagramPacket(message, message.length, InetAddress.getByName("255.255.255.255"),
                    DISCOVERY_UDP_PORT));
            long end = System.currentTimeMillis() + LISTEN_MILLIS;
            while (System.currentTimeMillis() < end) {
                DatagramPacket packet = new DatagramPacket(new byte[256], 256);
                try {
                    socket.receive(packet);
                } catch (SocketTimeoutException e) {
                    continue;
                }
                String host = parseSearchResponse(
                        new String(packet.getData(), 0, packet.getLength(), StandardCharsets.US_ASCII));
                if (host != null) {
                    hosts.add(host);
                }
            }
        } catch (IOException e) {
            logger.debug("GoodWe discovery broadcast failed: {}", e.getMessage());
        }
        logger.debug("GoodWe discovery: devices answering the broadcast: {}", hosts);
        return hosts;
    }

    /** @return the IP address of a search response like {@code 192.168.1.10,60C5A8000000,Solar-WiFi}, or null */
    static @Nullable String parseSearchResponse(String response) {
        String host = response.split(",", 2)[0].trim();
        return host.matches("\\d{1,3}(\\.\\d{1,3}){3}") ? host : null;
    }

    private void probe(String host) {
        GoodWeUdpTransport transport = new GoodWeUdpTransport(host, DEFAULT_UDP_PORT, DEFAULT_UNIT_ID, 1000, 2);
        CompletableFuture<byte[]> result = new CompletableFuture<>();
        transport.read(DEVICE_INFO_START, GoodWeModel.REGISTER_COUNT, result::complete, result::completeExceptionally);
        try {
            GoodWeModel model = GoodWeModel.parse(result.get(10, TimeUnit.SECONDS));
            if (!model.isEtFamily() || model.getSerialNumber().isEmpty()) {
                logger.debug("GoodWe discovery: {} at {} is not an ET family inverter", model, host);
                return;
            }
            ThingUID uid = new ThingUID(THING_TYPE_ET_INVERTER_UDP,
                    model.getSerialNumber().replaceAll("[^A-Za-z0-9]", "").toLowerCase());
            thingDiscovered(DiscoveryResultBuilder.create(uid).withLabel("GoodWe " + model.getDisplayName() + " (UDP)")
                    .withProperties(Map.of("hostname", host, PROP_SERIAL_NUMBER, model.getSerialNumber(),
                            PROP_MODEL_NAME, model.getModelName()))
                    .withRepresentationProperty(PROP_SERIAL_NUMBER).build());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException | IllegalArgumentException e) {
            logger.debug("GoodWe discovery: {} did not answer the UDP protocol: {}", host, e.getMessage());
        } finally {
            transport.dispose();
        }
    }
}
