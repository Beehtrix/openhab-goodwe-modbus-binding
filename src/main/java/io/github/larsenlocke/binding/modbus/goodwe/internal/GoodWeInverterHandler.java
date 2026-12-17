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
package io.github.larsenlocke.binding.modbus.goodwe.internal;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.modbus.handler.BaseModbusThingHandler;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.thing.ThingStatusInfo;
import org.openhab.core.thing.binding.ThingHandlerService;
import org.openhab.core.types.Command;
import org.openhab.core.types.State;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.github.larsenlocke.binding.modbus.goodwe.internal.transport.GoodWeModbusTransport;

/**
 * GoodWe ET inverter connected through a bridge of the Modbus binding (Modbus TCP, port 502, or serial).
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public class GoodWeInverterHandler extends BaseModbusThingHandler implements GoodWeActionsTarget {

    private final Logger logger = LoggerFactory.getLogger(GoodWeInverterHandler.class);

    private @Nullable GoodWeInverterCore core;

    public GoodWeInverterHandler(Thing thing) {
        super(thing);
    }

    @Override
    public void modbusInitialize() {
        GoodWeInverterConfiguration config = getConfigAs(GoodWeInverterConfiguration.class);
        String error = GoodWeConfigValidator.validate(config, false);
        if (error != null) {
            updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.CONFIGURATION_ERROR, error);
            return;
        }
        updateStatus(ThingStatus.UNKNOWN);
        GoodWeInverterCore localCore = new GoodWeInverterCore(new GoodWeModbusTransport(this, config.maxTries), config,
                scheduler, new GoodWeInverterCore.Listener() {
                    @Override
                    public void updateState(String channelId, State state) {
                        GoodWeInverterHandler.this.updateState(channelId, state);
                    }

                    @Override
                    public void updateStatus(ThingStatus status, ThingStatusDetail detail,
                            @Nullable String description) {
                        if (!getThing().getStatusInfo().equals(new ThingStatusInfo(status, detail, description))) {
                            GoodWeInverterHandler.this.updateStatus(status, detail, description);
                        }
                    }

                    @Override
                    public void updateProperties(Map<String, String> properties) {
                        GoodWeInverterHandler.this.updateProperties(properties);
                    }
                }, getThing().getUID().getId());
        core = localCore;
        localCore.start();
    }

    @Override
    public void handleCommand(ChannelUID channelUID, Command command) {
        GoodWeInverterCore localCore = core;
        if (localCore != null) {
            localCore.handleCommand(channelUID.getId(), command);
        }
    }

    @Override
    public void dispose() {
        GoodWeInverterCore localCore = core;
        if (localCore != null) {
            localCore.dispose();
        }
        core = null;
        try {
            super.dispose();
        } catch (IllegalStateException e) {
            // The Modbus bridge can be removed together with this thing, leaving no pollers to unregister.
            logger.debug("Modbus bridge is not available on dispose; skipping poller cleanup", e);
        }
    }

    @Override
    public @Nullable GoodWeInverterCore getCore() {
        return core;
    }

    @Override
    public Collection<Class<? extends ThingHandlerService>> getServices() {
        return Set.of(GoodWeActions.class);
    }
}
