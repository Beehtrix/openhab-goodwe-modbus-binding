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
package org.openhab.binding.modbus.goodwe.internal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.openhab.core.io.transport.modbus.ModbusConstants;

/**
 * Groups registers into as few Modbus read requests as possible.
 * <p>
 * A new block is started when a request would exceed the Modbus limit of 125 registers, or when the gap to the next
 * register is larger than {@link #MAX_GAP}. The gap limit keeps unrelated register areas (e.g. inverter data, smart
 * meter, BMS) in separate requests: GoodWe answers a read that touches an unsupported area with an exception for the
 * whole request, so an inverter without meter or battery must not break the other readings.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public final class GoodWeRequestPlanner {

    static final int MAX_GAP = 16;

    /** A contiguous register range read with one request. */
    public record Block(int start, int length, List<GoodWeRegister> registers) {

        public boolean contains(GoodWeRegister register) {
            return registers.contains(register);
        }

        @Override
        public String toString() {
            return start + ".." + (start + length - 1) + " (" + length + " registers)";
        }
    }

    private GoodWeRequestPlanner() {
    }

    public static List<Block> plan(Collection<GoodWeRegister> registers) {
        List<GoodWeRegister> sorted = registers.stream().sorted(Comparator.comparingInt(GoodWeRegister::getAddress))
                .toList();
        List<Block> blocks = new ArrayList<>();
        List<GoodWeRegister> current = new ArrayList<>();
        int start = 0;
        int end = 0; // exclusive

        for (GoodWeRegister register : sorted) {
            int registerEnd = register.getAddress() + register.getRegisterCount();
            if (!current.isEmpty() && (register.getAddress() - end > MAX_GAP
                    || registerEnd - start > ModbusConstants.MAX_REGISTERS_READ_COUNT)) {
                blocks.add(new Block(start, end - start, List.copyOf(current)));
                current.clear();
            }
            if (current.isEmpty()) {
                start = register.getAddress();
                end = registerEnd;
            }
            current.add(register);
            end = Math.max(end, registerEnd);
        }
        if (!current.isEmpty()) {
            blocks.add(new Block(start, end - start, List.copyOf(current)));
        }
        return blocks;
    }
}
