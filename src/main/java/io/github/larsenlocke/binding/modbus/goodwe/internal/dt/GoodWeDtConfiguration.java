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

import org.eclipse.jdt.annotation.NonNullByDefault;

import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeBindingConstants;
import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeInverterConfiguration;

/**
 * Configuration of the DT thing types: the same parameters as the ET ones, but DT inverters answer on unit id 127
 * (0x7F) by default. The write and settings parameters are not used.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public class GoodWeDtConfiguration extends GoodWeInverterConfiguration {

    public GoodWeDtConfiguration() {
        unitId = GoodWeBindingConstants.DT_DEFAULT_UNIT_ID;
    }
}
