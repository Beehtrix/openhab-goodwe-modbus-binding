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
package io.github.larsenlocke.binding.modbus.goodwe.internal.dt;

import java.util.Map;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.thing.ThingStatusInfo;
import org.openhab.core.thing.binding.BaseThingHandler;
import org.openhab.core.types.Command;
import org.openhab.core.types.State;

import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeConfigValidator;
import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeInverterCore;
import io.github.larsenlocke.binding.modbus.goodwe.internal.transport.GoodWeUdpTransport;

/**
 * GoodWe DT family grid inverter connected through the GoodWe UDP protocol (port 8899 of the WiFi/LAN dongle), the
 * way the goodwe Python library reads these inverters. Needs no Modbus bridge. Read-only.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public class GoodWeDtUdpInverterHandler extends BaseThingHandler {

    private @Nullable GoodWeDtCore core;

    public GoodWeDtUdpInverterHandler(Thing thing) {
        super(thing);
    }

    @Override
    public void initialize() {
        GoodWeDtConfiguration config = getConfigAs(GoodWeDtConfiguration.class);
        String error = GoodWeConfigValidator.validate(config, true);
        if (error != null) {
            updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.CONFIGURATION_ERROR, error);
            return;
        }
        updateStatus(ThingStatus.UNKNOWN);
        GoodWeUdpTransport transport = new GoodWeUdpTransport(config.hostname.trim(), config.port, config.unitId,
                config.timeout, config.retries);
        GoodWeDtCore localCore = new GoodWeDtCore(transport, config, scheduler, new GoodWeInverterCore.Listener() {
            @Override
            public void updateState(String channelId, State state) {
                GoodWeDtUdpInverterHandler.this.updateState(channelId, state);
            }

            @Override
            public void updateStatus(ThingStatus status, ThingStatusDetail detail, @Nullable String description) {
                if (!getThing().getStatusInfo().equals(new ThingStatusInfo(status, detail, description))) {
                    GoodWeDtUdpInverterHandler.this.updateStatus(status, detail, description);
                }
            }

            @Override
            public void updateProperties(Map<String, String> properties) {
                GoodWeDtUdpInverterHandler.this.updateProperties(properties);
            }
        }, getThing().getUID().getId());
        core = localCore;
        localCore.start();
    }

    @Override
    public void handleCommand(ChannelUID channelUID, Command command) {
        // Read-only; REFRESH is answered by the next poll cycle
    }

    @Override
    public void dispose() {
        GoodWeDtCore localCore = core;
        if (localCore != null) {
            localCore.dispose();
        }
        core = null;
        super.dispose();
    }
}
