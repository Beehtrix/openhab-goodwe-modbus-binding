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

/**
 * Register blocks read in every poll cycle, the same requests as goodwe/dt.py sends.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public enum GoodWeDtPollBlock {
    /** _READ_RUNNING_DATA: 0x7594, 0x49 registers. */
    RUNNING(30100, 73),
    /** _READ_METER_DATA: 0x75F3, 0x0F registers. Not every model has it. */
    METER(30195, 15);

    private final int start;
    private final int length;

    GoodWeDtPollBlock(int start, int length) {
        this.start = start;
        this.length = length;
    }

    public int getStart() {
        return start;
    }

    public int getLength() {
        return length;
    }

    public boolean contains(GoodWeDtRegister register) {
        return register.getAddress() >= start && register.getAddress() + register.getRegisterCount() <= start + length;
    }

    @Override
    public String toString() {
        return start + ".." + (start + length - 1);
    }
}
