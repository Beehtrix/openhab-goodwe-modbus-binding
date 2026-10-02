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

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import javax.xml.parsers.DocumentBuilderFactory;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;

import io.github.larsenlocke.binding.modbus.goodwe.internal.discovery.GoodWeUdpDiscoveryServiceTestAccess;

/**
 * Checks that the generated resources are up to date. If this fails, run {@link ThingTypesGenerator#main}.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
class ThingTypesGeneratorTest {

    @Test
    void thingTypesAreUpToDate() throws IOException {
        // Compared by content: Spotless re-indents the generated file with tabs and wraps long descriptions.
        assertEquals(normalizeXml(ThingTypesGenerator.thingTypes()),
                normalizeXml(Files.readString(ThingTypesGenerator.THING_TYPES, StandardCharsets.UTF_8)),
                "thing-types.xml is out of date, run ThingTypesGenerator and then mvn spotless:apply");
    }

    /** The XML without layout: whitespace between tags removed, any other run collapsed to one space. */
    private static String normalizeXml(String xml) {
        return xml.replaceAll(">\\s+<", "><").replaceAll("\\s+", " ").trim();
    }

    @Test
    void germanTranslationIsUpToDate() throws IOException {
        assertEquals(ThingTypesGenerator.germanProperties(),
                Files.readString(ThingTypesGenerator.I18N_DE, StandardCharsets.UTF_8).replace("\r\n", "\n"),
                "goodwe_de.properties is out of date, run ThingTypesGenerator");
    }

    @Test
    void thingTypesAreWellFormed() throws Exception {
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ThingTypesGenerator.THING_TYPES.toFile());
    }

    @Test
    void searchResponseParsing() {
        assertEquals("192.168.1.108",
                GoodWeUdpDiscoveryServiceTestAccess.parse("192.168.1.108,60C5A8001122,Solar-WiFi224W0123"));
        assertNull(GoodWeUdpDiscoveryServiceTestAccess.parse("garbage"));
    }
}
