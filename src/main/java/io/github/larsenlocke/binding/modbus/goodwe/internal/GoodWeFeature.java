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

import org.eclipse.jdt.annotation.NonNullByDefault;

/**
 * Model dependent features. A register or block that needs a feature the detected model does not have is not read,
 * and its channels stay UNDEF - the same filtering goodwe/et.py applies after read_device_info().
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public enum GoodWeFeature {
    /** Available on every ET family inverter. */
    ALWAYS,
    /** Phase 2 and 3 values; not on single phase models (EH, BH, ...). */
    THREE_PHASE,
    /** PV strings 3 and 4. */
    PV3_4,
    /** MPPT data (35301..) and extended smart meter data (36045..): platform 745 or at least 15 kW. */
    EXTENDED,
    /** Second battery: 25/29.9 kW models. */
    BATTERY2
}
