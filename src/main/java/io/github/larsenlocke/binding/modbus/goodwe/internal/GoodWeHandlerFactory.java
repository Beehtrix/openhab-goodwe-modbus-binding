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

import static io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeBindingConstants.*;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingTypeUID;
import org.openhab.core.thing.binding.BaseThingHandlerFactory;
import org.openhab.core.thing.binding.ThingHandler;
import org.openhab.core.thing.binding.ThingHandlerFactory;
import org.osgi.service.component.annotations.Component;

import io.github.larsenlocke.binding.modbus.goodwe.internal.dt.GoodWeDtInverterHandler;
import io.github.larsenlocke.binding.modbus.goodwe.internal.dt.GoodWeDtUdpInverterHandler;

/**
 * Creates handlers for GoodWe inverter things.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
@Component(configurationPid = "binding.goodwe", service = ThingHandlerFactory.class)
public class GoodWeHandlerFactory extends BaseThingHandlerFactory {

    @Override
    public boolean supportsThingType(ThingTypeUID thingTypeUID) {
        return THING_TYPE_ET_INVERTER.equals(thingTypeUID) || THING_TYPE_ET_INVERTER_UDP.equals(thingTypeUID)
                || THING_TYPE_DT_INVERTER.equals(thingTypeUID) || THING_TYPE_DT_INVERTER_UDP.equals(thingTypeUID);
    }

    @Override
    protected @Nullable ThingHandler createHandler(Thing thing) {
        ThingTypeUID thingTypeUID = thing.getThingTypeUID();
        if (THING_TYPE_ET_INVERTER.equals(thingTypeUID)) {
            return new GoodWeInverterHandler(thing);
        } else if (THING_TYPE_ET_INVERTER_UDP.equals(thingTypeUID)) {
            return new GoodWeUdpInverterHandler(thing);
        } else if (THING_TYPE_DT_INVERTER.equals(thingTypeUID)) {
            return new GoodWeDtInverterHandler(thing);
        } else if (THING_TYPE_DT_INVERTER_UDP.equals(thingTypeUID)) {
            return new GoodWeDtUdpInverterHandler(thing);
        }
        return null;
    }
}
