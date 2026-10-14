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
package io.github.larsenlocke.binding.modbus.goodwe.internal.discovery;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;

/**
 * Gives tests in other packages access to package-private discovery helpers.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public final class GoodWeUdpDiscoveryServiceTestAccess {

    private GoodWeUdpDiscoveryServiceTestAccess() {
    }

    public static @Nullable String parse(String response) {
        return GoodWeUdpDiscoveryService.parseSearchResponse(response);
    }
}
