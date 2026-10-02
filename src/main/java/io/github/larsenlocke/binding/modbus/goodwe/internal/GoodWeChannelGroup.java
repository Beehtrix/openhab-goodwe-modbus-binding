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
 * Channel groups of the GoodWe inverter thing types.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public enum GoodWeChannelGroup {

    OVERVIEW("overview", "Overview", "Übersicht"),
    PV("pv", "PV Strings", "PV-Strings"),
    GRID("grid", "Inverter AC Output", "Wechselrichter AC-Ausgang"),
    BACKUP("backup", "Backup Output", "Backup-Ausgang"),
    METER("meter", "Smart Meter", "Smart Meter"),
    BATTERY("battery", "Battery", "Batterie"),
    BATTERY2("battery2", "Battery 2", "Batterie 2"),
    ENERGY("energy", "Energy", "Energie"),
    SETTINGS("settings", "Settings", "Einstellungen"),
    CONTROL("control", "Control", "Steuerung"),
    COMPAT("compat", "Compatibility (Raw Values)", "Kompatibilität (Rohwerte)");

    private final String id;
    private final String label;
    private final String labelDe;

    GoodWeChannelGroup(String id, String label, String labelDe) {
        this.id = id;
        this.label = label;
        this.labelDe = labelDe;
    }

    public String getId() {
        return id;
    }

    /** Id of the channel group type in thing-types.xml. */
    public String getTypeId() {
        return "goodwe-" + id;
    }

    public String getLabel() {
        return label;
    }

    public String getLabelDe() {
        return labelDe;
    }
}
