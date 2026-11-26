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
 * Model dependent features of DT family inverters. Channels of a feature the model does not have stay UNDEF, like the
 * sensor filters in DT.read_device_info() of goodwe/dt.py.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public enum GoodWeDtFeature {
    ALWAYS,
    /** Phase 2 and 3 values; not on single phase models (D-NS, XS, MS, ...). */
    THREE_PHASE,
    PV3,
    PV4
}
