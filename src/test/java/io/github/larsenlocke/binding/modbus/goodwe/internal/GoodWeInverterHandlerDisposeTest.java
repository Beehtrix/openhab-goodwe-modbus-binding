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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.lang.reflect.Proxy;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingTypeUID;
import org.openhab.core.thing.ThingUID;
import org.openhab.core.thing.binding.ThingHandlerCallback;
import org.openhab.core.thing.binding.builder.ThingBuilder;

import io.github.larsenlocke.binding.modbus.goodwe.internal.dt.GoodWeDtInverterHandler;

/**
 * Disposing an inverter handler must not fail when the Modbus bridge was removed first.
 */
@NonNullByDefault
class GoodWeInverterHandlerDisposeTest {

    private static Thing thingWithMissingBridge(ThingTypeUID thingTypeUID, String thingTypeId) {
        ThingUID bridgeUID = new ThingUID("modbus", "tcp", "test");
        ThingUID thingUID = new ThingUID("modbus", thingTypeId, "test", "inverter");
        return ThingBuilder.create(thingTypeUID, thingUID).withBridge(bridgeUID).build();
    }

    private static ThingHandlerCallback callbackWithoutBridge() {
        return (ThingHandlerCallback) Proxy.newProxyInstance(ThingHandlerCallback.class.getClassLoader(),
                new Class<?>[] { ThingHandlerCallback.class }, (proxy, method, args) -> null);
    }

    @Test
    void disposeDoesNotThrowWhenBridgeIsAlreadyRemoved() {
        GoodWeInverterHandler handler = new GoodWeInverterHandler(
                thingWithMissingBridge(GoodWeBindingConstants.THING_TYPE_ET_INVERTER, "goodwe-et-inverter"));
        handler.setCallback(callbackWithoutBridge());
        assertDoesNotThrow(handler::dispose);
    }

    @Test
    void dtDisposeDoesNotThrowWhenBridgeIsAlreadyRemoved() {
        GoodWeDtInverterHandler handler = new GoodWeDtInverterHandler(
                thingWithMissingBridge(GoodWeBindingConstants.THING_TYPE_DT_INVERTER, "goodwe-dt-inverter"));
        handler.setCallback(callbackWithoutBridge());
        assertDoesNotThrow(handler::dispose);
    }
}
