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

import org.eclipse.jdt.annotation.NonNullByDefault;

/**
 * The inverter answered a request with a Modbus exception response.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public class GoodWeRejectedException extends Exception {

    private static final long serialVersionUID = 1L;

    private final int exceptionCode;

    public GoodWeRejectedException(int exceptionCode) {
        super("Request rejected by inverter, Modbus exception code " + exceptionCode + " (" + describe(exceptionCode)
                + ")");
        this.exceptionCode = exceptionCode;
    }

    public int getExceptionCode() {
        return exceptionCode;
    }

    private static String describe(int code) {
        return switch (code) {
            case 1 -> "illegal function";
            case 2 -> "illegal data address";
            case 3 -> "illegal data value";
            case 4 -> "slave device failure";
            case 5 -> "acknowledge";
            case 6 -> "slave device busy";
            case 7 -> "negative acknowledge";
            case 8 -> "memory parity error";
            case 10 -> "gateway path unavailable";
            case 11 -> "gateway target device failed to respond";
            default -> "unknown";
        };
    }
}
