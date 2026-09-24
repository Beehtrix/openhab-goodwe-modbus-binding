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
package org.openhab.binding.modbus.goodwe.internal.discovery;

import static org.openhab.binding.modbus.goodwe.internal.GoodWeBindingConstants.*;

import java.util.Map;
import java.util.Set;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.openhab.binding.modbus.discovery.ModbusDiscoveryListener;
import org.openhab.binding.modbus.discovery.ModbusDiscoveryParticipant;
import org.openhab.binding.modbus.goodwe.internal.GoodWeModel;
import org.openhab.binding.modbus.handler.EndpointNotInitializedException;
import org.openhab.binding.modbus.handler.ModbusEndpointThingHandler;
import org.openhab.core.config.discovery.DiscoveryResultBuilder;
import org.openhab.core.io.transport.modbus.ModbusCommunicationInterface;
import org.openhab.core.io.transport.modbus.ModbusReadFunctionCode;
import org.openhab.core.io.transport.modbus.ModbusReadRequestBlueprint;
import org.openhab.core.thing.ThingTypeUID;
import org.openhab.core.thing.ThingUID;
import org.osgi.service.component.annotations.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Finds a GoodWe ET family inverter behind a Modbus bridge (if discovery is enabled on the bridge) by reading its
 * device information and checking the model.
 *
 * @author Carsten Mogge - Initial contribution
 */
@Component
@NonNullByDefault
public class GoodWeModbusDiscoveryParticipant implements ModbusDiscoveryParticipant {

    private final Logger logger = LoggerFactory.getLogger(GoodWeModbusDiscoveryParticipant.class);

    @Override
    public Set<ThingTypeUID> getSupportedThingTypeUIDs() {
        return Set.of(THING_TYPE_ET_INVERTER);
    }

    @Override
    public void startDiscovery(ModbusEndpointThingHandler handler, ModbusDiscoveryListener listener) {
        ModbusCommunicationInterface comms = handler.getCommunicationInterface();
        int slaveId;
        try {
            slaveId = handler.getSlaveId();
        } catch (EndpointNotInitializedException e) {
            comms = null;
            slaveId = 0;
        }
        if (comms == null) {
            listener.discoveryFinished();
            return;
        }
        comms.submitOneTimePoll(
                new ModbusReadRequestBlueprint(slaveId, ModbusReadFunctionCode.READ_MULTIPLE_REGISTERS,
                        DEVICE_INFO_START, GoodWeModel.REGISTER_COUNT, 1),
                result -> {
                    result.getRegisters().ifPresent(registers -> {
                        GoodWeModel model = GoodWeModel.parse(registers.getBytes());
                        if (model.isEtFamily() && !model.getSerialNumber().isEmpty()) {
                            logger.debug("Found GoodWe inverter {} on {}", model, handler.getUID());
                            ThingUID uid = new ThingUID(THING_TYPE_ET_INVERTER, handler.getUID(),
                                    model.getSerialNumber().replaceAll("[^A-Za-z0-9]", "").toLowerCase());
                            listener.thingDiscovered(DiscoveryResultBuilder.create(uid).withBridge(handler.getUID())
                                    .withLabel("GoodWe " + model.getDisplayName())
                                    .withProperties(Map.of(PROP_SERIAL_NUMBER, model.getSerialNumber(),
                                            PROP_MODEL_NAME, model.getModelName()))
                                    .withRepresentationProperty(PROP_SERIAL_NUMBER).build());
                        }
                    });
                    listener.discoveryFinished();
                }, failure -> {
                    logger.debug("No GoodWe inverter on {}: {}", handler.getUID(), failure.getCause().getMessage());
                    listener.discoveryFinished();
                });
    }
}
