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
 * Configuration shared by both GoodWe thing types.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public class GoodWeInverterConfiguration {

    /** Time between poll cycles in ms. */
    public int pollInterval = 20000;
    /** Time between reads of the settings blocks in s. */
    public int settingsPollInterval = 300;
    /** Minimum time between two updates of the last-seen channel in s. */
    public int lastSeenInterval = 30;
    /** Attempts per request (Modbus bridge only). */
    public int maxTries = 3;
    /** Allow writing to the inverter. */
    public boolean writeAccess = false;
    /** Read an inverter whose model is not recognized as ET family (never written to). */
    public boolean allowUnknownModel = false;

    // UDP thing type only
    public String hostname = "";
    public int port = GoodWeBindingConstants.DEFAULT_UDP_PORT;
    public int unitId = GoodWeBindingConstants.DEFAULT_UNIT_ID;
    /** Response timeout per attempt in ms. */
    public int timeout = 1000;
    /** Retries after a timeout. */
    public int retries = 3;
}
