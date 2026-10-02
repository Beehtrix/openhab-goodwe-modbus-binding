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

import java.util.Collection;
import java.util.Map;
import java.util.Set;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.thing.ThingStatusInfo;
import org.openhab.core.thing.binding.BaseThingHandler;
import org.openhab.core.thing.binding.ThingHandlerService;
import org.openhab.core.types.Command;
import org.openhab.core.types.State;

import io.github.larsenlocke.binding.modbus.goodwe.internal.transport.GoodWeUdpTransport;

/**
 * GoodWe ET inverter connected through GoodWe's own UDP protocol (port 8899 of the WiFi/LAN dongle), the connection
 * Home Assistant uses by default. Needs no Modbus bridge.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public class GoodWeUdpInverterHandler extends BaseThingHandler implements GoodWeActionsTarget {

    private @Nullable GoodWeInverterCore core;

    public GoodWeUdpInverterHandler(Thing thing) {
        super(thing);
    }

    @Override
    public void initialize() {
        GoodWeInverterConfiguration config = getConfigAs(GoodWeInverterConfiguration.class);
        String error = GoodWeConfigValidator.validate(config, true);
        if (error != null) {
            updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.CONFIGURATION_ERROR, error);
            return;
        }
        updateStatus(ThingStatus.UNKNOWN);
        GoodWeUdpTransport transport = new GoodWeUdpTransport(config.hostname.trim(), config.port, config.unitId,
                config.timeout, config.retries);
        GoodWeInverterCore localCore = new GoodWeInverterCore(transport, config, scheduler,
                new GoodWeInverterCore.Listener() {
                    @Override
                    public void updateState(String channelId, State state) {
                        GoodWeUdpInverterHandler.this.updateState(channelId, state);
                    }

                    @Override
                    public void updateStatus(ThingStatus status, ThingStatusDetail detail,
                            @Nullable String description) {
                        if (!getThing().getStatusInfo().equals(new ThingStatusInfo(status, detail, description))) {
                            GoodWeUdpInverterHandler.this.updateStatus(status, detail, description);
                        }
                    }

                    @Override
                    public void updateProperties(Map<String, String> properties) {
                        GoodWeUdpInverterHandler.this.updateProperties(properties);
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
        super.dispose();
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
