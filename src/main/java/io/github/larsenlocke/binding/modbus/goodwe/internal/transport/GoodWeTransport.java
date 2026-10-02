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
package io.github.larsenlocke.binding.modbus.goodwe.internal.transport;

import java.util.function.Consumer;

import org.eclipse.jdt.annotation.NonNullByDefault;

/**
 * How requests reach the inverter: through the Modbus binding's bridge (Modbus TCP / serial) or GoodWe's own UDP
 * protocol. Callbacks may be invoked on any thread.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public interface GoodWeTransport {

    /**
     * Reads holding registers (function code 03).
     *
     * @param onSuccess receives the register bytes, big endian, 2 bytes per register
     * @param onFailure receives the cause; {@link #isUnsupportedAddress(Exception)} tells a refused range apart
     */
    void read(int address, int count, Consumer<byte[]> onSuccess, Consumer<Exception> onFailure);

    /**
     * Writes registers: function code 06 for one register, 16 for several.
     *
     * @param registers register values, one 16-bit value per element
     */
    void write(int address, int[] registers, Runnable onSuccess, Consumer<Exception> onFailure);

    /** Whether the failure is the inverter refusing a register range it does not provide. */
    boolean isUnsupportedAddress(Exception cause);

    /** Whether the failure is any Modbus exception response, i.e. the inverter is reachable. */
    boolean isRejected(Exception cause);

    void dispose();
}
