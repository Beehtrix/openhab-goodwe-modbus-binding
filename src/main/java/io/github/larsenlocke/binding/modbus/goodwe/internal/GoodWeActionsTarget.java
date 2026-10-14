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

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;

/**
 * A thing handler that {@link GoodWeActions} can act on.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public interface GoodWeActionsTarget {

    /** The core of the running handler, or {@code null} if not initialized. */
    @Nullable
    GoodWeInverterCore getCore();
}
