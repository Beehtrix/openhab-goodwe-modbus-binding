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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;

import io.github.larsenlocke.binding.modbus.goodwe.internal.dt.GoodWeDtDerivedChannel;
import io.github.larsenlocke.binding.modbus.goodwe.internal.dt.GoodWeDtFeature;
import io.github.larsenlocke.binding.modbus.goodwe.internal.dt.GoodWeDtRegister;

/**
 * Generates thing-types.xml and the German translation from {@link GoodWeRegister}, {@link GoodWeDerivedChannel},
 * {@link GoodWeChannelGroup} and {@link GoodWeChannelType}, so the XML can never drift from the Java register map.
 * <p>
 * After changing one of these enums, run {@link #main} (working directory = project root), then regenerate the English
 * goodwe.properties: copy it to modbus.properties (the plugin only merges a file named after the binding id, and would
 * drop the status texts otherwise), run
 * {@code mvn org.openhab.core.tools:i18n-maven-plugin:5.2.1:generate-default-translations}, move modbus.properties
 * back over goodwe.properties with LF line endings, and commit the result.
 * {@code ThingTypesGeneratorTest} fails while the committed files are out of date.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public class ThingTypesGenerator {

    static final Path THING_TYPES = Path.of("src/main/resources/OH-INF/thing/thing-types.xml");
    static final Path I18N_DE = Path.of("src/main/resources/OH-INF/i18n/goodwe_de.properties");

    private static final String THING_LABEL = "GoodWe Inverter";
    private static final String THING_LABEL_DE = "GoodWe-Wechselrichter";
    private static final String DT_THING_LABEL = "GoodWe Grid Inverter";
    private static final String DT_THING_LABEL_DE = "GoodWe-Netzwechselrichter";
    private static final String DT_DESCRIPTION = "GoodWe DT family grid inverter (DT, MS, D-NS, XS) without battery";
    private static final String DT_DESCRIPTION_DE = "GoodWe-Netzwechselrichter der DT-Familie (DT, MS, D-NS, XS) ohne Batterie";

    /** German labels and descriptions of the configuration parameters (config.xml is written by hand). */
    private static final Map<String, String[]> CONFIG_DE = Map.ofEntries( //
            Map.entry("hostname", new String[] { "Hostname", "Hostname oder IP-Adresse des Wechselrichters." }), //
            Map.entry("port", new String[] { "Port", "UDP-Port des GoodWe-Protokolls, normalerweise 8899." }), //
            Map.entry("unitId", new String[] { "Unit-ID", "Modbus-Adresse des Wechselrichters, bei ET-Geräten 247." }), //
            Map.entry("timeout", new String[] { "Timeout", "Wartezeit auf eine Antwort pro Versuch in ms." }), //
            Map.entry("retries", new String[] { "Wiederholungen", "Wiederholungen nach einem Timeout." }), //
            Map.entry("pollInterval", new String[] { "Abfrageintervall", "Zeit zwischen zwei Abfragezyklen in ms." }), //
            Map.entry("settingsPollInterval",
                    new String[] { "Abfrageintervall Einstellungen",
                            "Zeit zwischen zwei Abfragen der Einstellungen in s." }), //
            Map.entry("lastSeenInterval", new String[] { "Intervall Zuletzt gesehen",
                    "Mindestabstand zwischen zwei Aktualisierungen des Kanals Zuletzt gesehen in s. 0 aktualisiert ihn bei jedem Abfragezyklus." }), //
            Map.entry("maxTries",
                    new String[] { "Maximale Versuche", "Versuche pro Anfrage, bevor sie als fehlgeschlagen gilt." }), //
            Map.entry("writeAccess", new String[] { "Schreibzugriff",
                    "Erlaubt das Schreiben von Einstellungen in den Wechselrichter (Kanäle der Gruppe Steuerung und Kompatibilität, Regel-Aktionen). Standardmäßig aus." }), //
            Map.entry("allowUnknownModel", new String[] { "Unbekanntes Modell zulassen",
                    "Liest auch einen Wechselrichter, der nicht als GoodWe ET/EH/BT/BH erkannt wird. In ein solches Gerät wird nie geschrieben." }));

    /** German texts of the DT config parameters that differ from the ET ones. */
    private static final Map<String, String[]> CONFIG_DT_DE = Map.of( //
            "unitId", new String[] { "Unit-ID", "Modbus-Adresse des Wechselrichters, bei DT-Geräten 127." }, //
            "allowUnknownModel", new String[] { "Unbekanntes Modell zulassen",
                    "Liest auch einen Wechselrichter, der nicht als GoodWe DT/MS/D-NS/XS erkannt wird." });

    /** German label and description (or null) of each channel type, keyed by channel type id. */
    private static final Map<String, String[]> CHANNEL_TYPE_DE = Map.ofEntries( //
            Map.entry("goodwe-raw", new String[] { "Rohwert", "Registerwert ohne Skalierung und Einheit." }), //
            Map.entry("goodwe-raw-writable", new String[] { "Rohwert", "Registerwert ohne Skalierung und Einheit." }), //
            Map.entry("goodwe-power", new String[] { "Leistung", null }), //
            Map.entry("goodwe-power-advanced", new String[] { "Leistung", null }), //
            Map.entry("goodwe-power-writable", new String[] { "Leistung", null }), //
            Map.entry("goodwe-reactive-power", new String[] { "Blindleistung", null }), //
            Map.entry("goodwe-apparent-power", new String[] { "Scheinleistung", null }), //
            Map.entry("goodwe-voltage", new String[] { "Spannung", null }), //
            Map.entry("goodwe-cell-voltage", new String[] { "Zellspannung", null }), //
            Map.entry("goodwe-current", new String[] { "Strom", null }), //
            Map.entry("goodwe-frequency", new String[] { "Frequenz", null }), //
            Map.entry("goodwe-temperature", new String[] { "Temperatur", null }), //
            Map.entry("goodwe-temperature-advanced", new String[] { "Temperatur", null }), //
            Map.entry("goodwe-energy", new String[] { "Energie", null }), //
            Map.entry("goodwe-energy-advanced", new String[] { "Energie", null }), //
            Map.entry("goodwe-duration", new String[] { "Dauer", null }), //
            Map.entry("goodwe-percent", new String[] { "Prozent", null }), //
            Map.entry("goodwe-percent-advanced", new String[] { "Prozent", null }), //
            Map.entry("goodwe-percent-writable", new String[] { "Prozent", null }), //
            Map.entry("goodwe-power-factor", new String[] { "Leistungsfaktor", null }), //
            Map.entry("goodwe-number", new String[] { "Code", null }), //
            Map.entry("goodwe-timestamp",
                    new String[] { "Wechselrichterzeit", "Uhrzeit des Wechselrichters zum Zeitpunkt der Abfrage." }), //
            Map.entry("goodwe-last-seen",
                    new String[] { "Zuletzt gesehen",
                            "Zeitpunkt der letzten erfolgreichen Abfrage des Wechselrichters." }), //
            Map.entry("goodwe-text", new String[] { "Statustext", null }), //
            Map.entry("goodwe-text-advanced", new String[] { "Statustext", null }), //
            Map.entry("goodwe-work-mode", new String[] { "Arbeitsmodus", null }), //
            Map.entry("goodwe-battery-mode", new String[] { "Batteriemodus", null }), //
            Map.entry("goodwe-grid-mode", new String[] { "Netzmodus", null }), //
            Map.entry("goodwe-grid-direction",
                    new String[] { "Netzrichtung",
                            "Ob Leistung ins Netz eingespeist oder aus dem Netz bezogen wird." }), //
            Map.entry("goodwe-load-mode", new String[] { "Lastmodus", null }), //
            Map.entry("goodwe-meter-status", new String[] { "Zählerkommunikation", null }), //
            Map.entry("goodwe-dt-work-mode", new String[] { "Arbeitsmodus", null }), //
            Map.entry("goodwe-dt-meter-status", new String[] { "Zählerkommunikation", null }), //
            Map.entry("goodwe-ems-mode", new String[] { "EMS-Modus",
                    "Energiemanagement-Modus (Tabelle 8-16 des GoodWe-Protokolls). Die meisten Modi verwenden den EMS-Leistungssollwert als Grenze oder Ziel." }), //
            Map.entry("goodwe-operation-mode", new String[] { "Betriebsmodus",
                    "Betriebsmodus des Wechselrichters, wie die Betriebsmodus-Auswahl in der SolarGo-App. Ein Moduswechsel setzt auch den EMS-Modus auf Auto zurück." }));

    /** German state options, keyed by channel type id and option value. */
    private static final Map<String, Map<Integer, String>> OPTIONS_DE = Map.of( //
            "goodwe-work-mode",
            Map.of(0, "Warten", 1, "Normal (Netzbetrieb)", 2, "Normal (Inselbetrieb)", 3, "Fehler", 4,
                    "Flash / Firmware-Update", 5, "Prüfung"), //
            "goodwe-battery-mode",
            Map.of(0, "Keine Batterie", 1, "Bereitschaft", 2, "Entladen", 3, "Laden", 4, "Wartet auf Laden", 5,
                    "Wartet auf Entladen"), //
            "goodwe-grid-mode", Map.of(0, "Nicht verbunden", 1, "Verbunden", 2, "Fehler"), //
            "goodwe-grid-direction", Map.of(0, "Ruhe", 1, "Einspeisung", 2, "Bezug"), //
            "goodwe-load-mode", Map.of(0, "Getrennt", 1, "Verbunden"), //
            "goodwe-meter-status", Map.of(0, "Nicht OK", 1, "OK"), //
            "goodwe-dt-work-mode", Map.of(0, "Warten", 1, "Normal", 2, "Fehler", 4, "Prüfung"), //
            "goodwe-dt-meter-status", Map.of(1, "Normal", 2, "Getrennt"), //
            "goodwe-ems-mode",
            Map.ofEntries(Map.entry(1, "Auto (Eigenverbrauch)"), Map.entry(2, "PV laden"), Map.entry(3, "PV entladen"),
                    Map.entry(4, "AC importieren"), Map.entry(5, "AC exportieren"), Map.entry(6, "Sparen"),
                    Map.entry(7, "Inselbetrieb"), Map.entry(8, "Batterie Bereitschaft"),
                    Map.entry(9, "Leistung kaufen"), Map.entry(10, "Leistung verkaufen"),
                    Map.entry(11, "Batterie laden"), Map.entry(12, "Batterie entladen"), Map.entry(255, "Gestoppt")), //
            "goodwe-operation-mode", Map.of(0, "Allgemein", 1, "Inselbetrieb", 2, "Notstrom", 3, "Eco", 4,
                    "Lastspitzenkappung", 5, "Eigenverbrauch"));

    /** German thing status descriptions (the English ones are in goodwe.properties). */
    private static final Map<String, String> STATUS_DE = Map.ofEntries( //
            Map.entry("offline.conf-error.poll-interval", "Das Abfrageintervall muss mindestens 1000 ms betragen: {0}"), //
            Map.entry("offline.conf-error.settings-poll-interval",
                    "Das Abfrageintervall der Einstellungen muss mindestens 10 s betragen: {0}"), //
            Map.entry("offline.conf-error.last-seen-interval",
                    "Das Intervall Zuletzt gesehen darf nicht negativ sein: {0}"), //
            Map.entry("offline.conf-error.max-tries", "Die maximalen Versuche müssen mindestens 1 sein: {0}"), //
            Map.entry("offline.conf-error.missing-hostname",
                    "Hostname oder IP-Adresse des Wechselrichters ist erforderlich"), //
            Map.entry("offline.conf-error.port", "Ungültiger Port: {0}"), //
            Map.entry("offline.conf-error.unit-id", "Ungültige Unit-ID: {0}"), //
            Map.entry("offline.conf-error.timeout", "Der Timeout muss mindestens 100 ms betragen: {0}"), //
            Map.entry("offline.conf-error.retries", "Die Wiederholungen müssen zwischen 0 und 10 liegen: {0}"), //
            Map.entry("offline.conf-error.unsupported-model",
                    "Modell {0} (S/N {1}) ist kein von diesem Binding unterstützter GoodWe-ET/EH/BT/BH-Wechselrichter. Mit allowUnknownModel wird es trotzdem gelesen."), //
            Map.entry("offline.conf-error.unsupported-dt-model",
                    "Modell {0} (S/N {1}) ist kein von diesem Binding unterstützter GoodWe-DT/MS/D-NS/XS-Wechselrichter. Mit allowUnknownModel wird es trotzdem gelesen."), //
            Map.entry("offline.comm-error.device-info", "Geräteinformationen können nicht gelesen werden: {0}"), //
            Map.entry("offline.comm-error.read-failed", "Lesen vom Wechselrichter fehlgeschlagen: {0}"));

    public static void main(String[] args) throws IOException {
        Files.writeString(THING_TYPES, thingTypes(), StandardCharsets.UTF_8);
        Files.createDirectories(I18N_DE.getParent());
        Files.writeString(I18N_DE, germanProperties(), StandardCharsets.UTF_8);
        if (args.length > 0 && args[0].equals("--readme")) {
            System.out.println(channelTable());
        }
        if (args.length > 0 && args[0].equals("--readme-dt")) {
            System.out.println(dtChannelTable());
        }
    }

    /** Markdown table of the DT channels for the README. */
    static String dtChannelTable() {
        StringBuilder md = new StringBuilder();
        for (GoodWeChannelGroup group : dtGroups()) {
            md.append("\n#### ").append(group.getLabel()).append(" (`").append(group.getId()).append("`)\n\n");
            md.append("| Channel | Register | Type | Description |\n|---|---|---|---|\n");
            for (GoodWeDtDerivedChannel derived : GoodWeDtDerivedChannel.values()) {
                if (derived.getGroup() == group) {
                    md.append("| `").append(derived.getChannel()).append("` | calculated | ")
                            .append(derived.getChannelType().getItemType()).append(" | ").append(derived.getLabel())
                            .append(derived.getFeature() != GoodWeDtFeature.ALWAYS ? " [" + derived.getFeature() + "]"
                                    : "")
                            .append(" |\n");
                }
            }
            for (GoodWeDtRegister register : GoodWeDtRegister.values()) {
                if (register.getGroup() != group) {
                    continue;
                }
                String registerText = register.isTimestamp() ? register.getAddress() + "-" + (register.getAddress() + 2)
                        : register.getAddress() + " " + register.getType().getConfigValue();
                md.append("| `").append(register.getChannel()).append("` | ").append(registerText).append(" | ")
                        .append(register.getChannelType().getItemType()).append(" | ").append(register.getLabel())
                        .append(register.getFeature() != GoodWeDtFeature.ALWAYS ? " [" + register.getFeature() + "]"
                                : "")
                        .append(" |\n");
            }
        }
        return md.toString();
    }

    /** Markdown table of all channels for the README. */
    static String channelTable() {
        StringBuilder md = new StringBuilder();
        for (GoodWeChannelGroup group : GoodWeChannelGroup.values()) {
            md.append("\n### ").append(group.getLabel()).append(" (`").append(group.getId()).append("`)\n\n");
            md.append("| Channel | Register | Type | Description |\n|---|---|---|---|\n");
            for (GoodWeDerivedChannel derived : GoodWeDerivedChannel.values()) {
                if (derived.getGroup() == group) {
                    md.append("| `").append(derived.getChannel()).append("` | calculated | ")
                            .append(derived.getChannelType().getItemType()).append(" | ").append(derived.getLabel())
                            .append(" |\n");
                }
            }
            for (GoodWeRegister register : GoodWeRegister.values()) {
                if (register.getGroup() != group) {
                    continue;
                }
                String registerText = register.getAddress() + " " + register.getType().getConfigValue();
                if (register.getDecoder() == GoodWeRegister.Decoder.TIMESTAMP) {
                    registerText = register.getAddress() + "-" + (register.getAddress() + 2);
                }
                StringBuilder description = new StringBuilder(register.getLabel());
                if (register.isWritable()) {
                    description.append(" (writable)");
                }
                if (register.getFeature() != GoodWeFeature.ALWAYS) {
                    description.append(" [").append(register.getFeature()).append("]");
                }
                md.append("| `").append(register.getChannel()).append("` | ").append(registerText).append(" | ")
                        .append(register.getChannelType().getItemType()).append(" | ").append(description)
                        .append(" |\n");
            }
        }
        return md.toString();
    }

    /** Channels of a group in display order: derived channels first, then registers. */
    record Channel(String id, GoodWeChannelType type, String label, String labelDe, @Nullable String description) {
    }

    static List<Channel> channels(GoodWeChannelGroup group) {
        List<Channel> result = new ArrayList<>();
        for (GoodWeDerivedChannel derived : GoodWeDerivedChannel.values()) {
            if (derived.getGroup() == group) {
                result.add(new Channel(derived.getChannel(), derived.getChannelType(), derived.getLabel(),
                        derived.getLabelDe(), null));
            }
        }
        for (GoodWeRegister register : GoodWeRegister.values()) {
            if (register.getGroup() == group) {
                result.add(new Channel(register.getChannel(), register.getChannelType(), register.getLabel(),
                        register.getLabelDe(), description(register)));
            }
        }
        return result;
    }

    /** Channels of a group of the DT thing types, in display order. */
    static List<Channel> dtChannels(GoodWeChannelGroup group) {
        List<Channel> result = new ArrayList<>();
        for (GoodWeDtDerivedChannel derived : GoodWeDtDerivedChannel.values()) {
            if (derived.getGroup() == group) {
                result.add(new Channel(derived.getChannel(), derived.getChannelType(), derived.getLabel(),
                        derived.getLabelDe(), null));
            }
        }
        for (GoodWeDtRegister register : GoodWeDtRegister.values()) {
            if (register.getGroup() == group) {
                result.add(new Channel(register.getChannel(), register.getChannelType(), register.getLabel(),
                        register.getLabelDe(), null));
            }
        }
        return result;
    }

    /** Channel groups of the DT thing types: the groups that have DT channels. */
    static List<GoodWeChannelGroup> dtGroups() {
        List<GoodWeChannelGroup> result = new ArrayList<>();
        for (GoodWeChannelGroup group : GoodWeChannelGroup.values()) {
            if (!dtChannels(group).isEmpty()) {
                result.add(group);
            }
        }
        return result;
    }

    /** Id of the channel group type of a DT group in thing-types.xml. */
    static String dtTypeId(GoodWeChannelGroup group) {
        return "goodwe-dt-" + group.getId();
    }

    private static @Nullable String descriptionDe(GoodWeRegister register) {
        if (register.getGroup() != GoodWeChannelGroup.COMPAT) {
            return null;
        }
        String type = register.getType().getConfigValue();
        var writeType = register.getWriteType();
        return "Rohwert von Register " + register.getAddress() + " (" + type
                + (writeType != null ? ", geschrieben als " + writeType.getConfigValue() : "")
                + "), wie ein Modbus-Data-Thing.";
    }

    private static @Nullable String description(GoodWeRegister register) {
        if (register.getGroup() != GoodWeChannelGroup.COMPAT) {
            return null;
        }
        String type = register.getType().getConfigValue();
        var writeType = register.getWriteType();
        return "Raw value of register " + register.getAddress() + " (" + type
                + (writeType != null ? ", written as " + writeType.getConfigValue() : "")
                + "), like a Modbus data thing.";
    }

    static String thingTypes() {
        StringBuilder xml = new StringBuilder();
        xml.append(
                """
                        <?xml version="1.0" encoding="UTF-8"?>
                        <!-- Generated by ThingTypesGenerator (src/test) from the Java register map. Do not edit by hand. -->
                        <thing:thing-descriptions bindingId="modbus"
                        \txmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                        \txmlns:thing="https://openhab.org/schemas/thing-description/v1.0.0"
                        \txsi:schemaLocation="https://openhab.org/schemas/thing-description/v1.0.0 https://openhab.org/schemas/thing-description-1.0.0.xsd">

                        """);
        Map<String, String> etGroups = new LinkedHashMap<>();
        for (GoodWeChannelGroup group : GoodWeChannelGroup.values()) {
            etGroups.put(group.getId(), group.getTypeId());
        }
        Map<String, String> dtGroups = new LinkedHashMap<>();
        for (GoodWeChannelGroup group : dtGroups()) {
            dtGroups.put(group.getId(), dtTypeId(group));
        }
        thingType(xml, "goodwe-et-inverter", THING_LABEL + " (Modbus)",
                "GoodWe ET family hybrid inverter connected through a Modbus TCP or serial bridge of the Modbus binding.",
                true, "thing-type:modbus:goodwe-inverter", etGroups);
        thingType(xml, "goodwe-et-inverter-udp", THING_LABEL + " (UDP)",
                "GoodWe ET family hybrid inverter connected through the GoodWe UDP protocol (port 8899 of the WiFi/LAN dongle). No Modbus bridge needed.",
                false, "thing-type:modbus:goodwe-inverter-udp", etGroups);
        thingType(xml, "goodwe-dt-inverter", DT_THING_LABEL + " (Modbus)", DT_DESCRIPTION
                + " connected through a Modbus TCP or serial bridge of the Modbus binding. Read-only, experimental.",
                true, "thing-type:modbus:goodwe-dt-inverter", dtGroups);
        thingType(xml, "goodwe-dt-inverter-udp", DT_THING_LABEL + " (UDP)", DT_DESCRIPTION
                + " connected through the GoodWe UDP protocol (port 8899 of the WiFi/LAN dongle). Read-only, experimental.",
                false, "thing-type:modbus:goodwe-dt-inverter-udp", dtGroups);

        for (GoodWeChannelGroup group : GoodWeChannelGroup.values()) {
            xml.append("\t<channel-group-type id=\"").append(group.getTypeId()).append("\">\n");
            xml.append("\t\t<label>").append(group.getLabel()).append("</label>\n");
            if (group == GoodWeChannelGroup.COMPAT) {
                xml.append(
                        "\t\t<description>Raw register values exactly like Modbus data things, for items migrated from a poller/data thing configuration.</description>\n");
            }
            xml.append("\t\t<channels>\n");
            for (Channel channel : channels(group)) {
                xml.append("\t\t\t<channel id=\"").append(channel.id()).append("\" typeId=\"")
                        .append(channel.type().getId()).append("\">\n");
                xml.append("\t\t\t\t<label>").append(channel.label()).append("</label>\n");
                String description = channel.description();
                if (description != null) {
                    xml.append("\t\t\t\t<description>").append(description).append("</description>\n");
                }
                xml.append("\t\t\t</channel>\n");
            }
            xml.append("\t\t</channels>\n\t</channel-group-type>\n\n");
        }
        for (GoodWeChannelGroup group : dtGroups()) {
            channelGroupType(xml, dtTypeId(group), group.getLabel(), dtChannels(group));
        }

        for (GoodWeChannelType type : usedChannelTypes()) {
            channelType(xml, type);
        }
        xml.append("</thing:thing-descriptions>\n");
        return xml.toString();
    }

    private static void channelGroupType(StringBuilder xml, String typeId, String label, List<Channel> channels) {
        xml.append("\t<channel-group-type id=\"").append(typeId).append("\">\n");
        xml.append("\t\t<label>").append(label).append("</label>\n");
        xml.append("\t\t<channels>\n");
        for (Channel channel : channels) {
            xml.append("\t\t\t<channel id=\"").append(channel.id()).append("\" typeId=\"")
                    .append(channel.type().getId()).append("\">\n");
            xml.append("\t\t\t\t<label>").append(channel.label()).append("</label>\n");
            xml.append("\t\t\t</channel>\n");
        }
        xml.append("\t\t</channels>\n\t</channel-group-type>\n\n");
    }

    private static void thingType(StringBuilder xml, String id, String label, String description, boolean bridge,
            String config, Map<String, String> groups) {
        xml.append("\t<thing-type id=\"").append(id).append("\">\n");
        if (bridge) {
            xml.append("\t\t<supported-bridge-type-refs>\n\t\t\t<bridge-type-ref id=\"tcp\"/>\n")
                    .append("\t\t\t<bridge-type-ref id=\"serial\"/>\n\t\t</supported-bridge-type-refs>\n\n");
        }
        xml.append("\t\t<label>").append(label).append("</label>\n");
        xml.append("\t\t<description>").append(description).append("</description>\n");
        xml.append("\t\t<category>Inverter</category>\n");
        xml.append("\t\t<semantic-equipment-tag>Inverter</semantic-equipment-tag>\n");
        xml.append("\t\t<channel-groups>\n");
        for (Map.Entry<String, String> group : groups.entrySet()) {
            xml.append("\t\t\t<channel-group id=\"").append(group.getKey()).append("\" typeId=\"")
                    .append(group.getValue()).append("\"/>\n");
        }
        xml.append("\t\t</channel-groups>\n");
        xml.append("\t\t<representation-property>").append(GoodWeBindingConstants.PROP_SERIAL_NUMBER)
                .append("</representation-property>\n");
        xml.append("\t\t<config-description-ref uri=\"").append(config).append("\"/>\n");
        xml.append("\t</thing-type>\n\n");
    }

    static Set<GoodWeChannelType> usedChannelTypes() {
        Set<GoodWeChannelType> used = new LinkedHashSet<>();
        for (GoodWeChannelType type : GoodWeChannelType.values()) {
            for (GoodWeChannelGroup group : GoodWeChannelGroup.values()) {
                if (channels(group).stream().anyMatch(channel -> channel.type() == type)
                        || dtChannels(group).stream().anyMatch(channel -> channel.type() == type)) {
                    used.add(type);
                }
            }
        }
        return used;
    }

    private static void channelType(StringBuilder xml, GoodWeChannelType type) {
        xml.append("\t<channel-type id=\"").append(type.getId()).append("\"")
                .append(type.isAdvanced() ? " advanced=\"true\"" : "").append(">\n");
        String unitHint = type.getUnitHint();
        xml.append("\t\t<item-type").append(unitHint != null ? " unitHint=\"" + unitHint + "\"" : "").append(">")
                .append(type.getItemType()).append("</item-type>\n");
        xml.append("\t\t<label>").append(type.getLabel()).append("</label>\n");
        String description = type.getDescription();
        if (description != null) {
            xml.append("\t\t<description>").append(description).append("</description>\n");
        }
        String category = type.getCategory();
        if (category != null) {
            xml.append("\t\t<category>").append(category).append("</category>\n");
        }
        if (!type.getTags().isEmpty()) {
            xml.append("\t\t<tags>\n");
            for (String tag : type.getTags()) {
                xml.append("\t\t\t<tag>").append(tag).append("</tag>\n");
            }
            xml.append("\t\t</tags>\n");
        }
        String pattern = type.getPattern();
        StringBuilder state = new StringBuilder("\t\t<state");
        if (type.isReadOnly()) {
            state.append(" readOnly=\"true\"");
        }
        if (pattern != null) {
            state.append(" pattern=\"").append(pattern).append("\"");
        }
        if (type.getOptions().isEmpty()) {
            xml.append(state).append("/>\n");
        } else {
            xml.append(state).append(">\n\t\t\t<options>\n");
            for (Map.Entry<Integer, String> option : type.getOptions().entrySet()) {
                xml.append("\t\t\t\t<option value=\"").append(option.getKey()).append("\">").append(option.getValue())
                        .append("</option>\n");
            }
            xml.append("\t\t\t</options>\n\t\t</state>\n");
        }
        xml.append("\t</channel-type>\n\n");
    }

    static String germanProperties() {
        StringBuilder p = new StringBuilder();
        p.append("# Generated by ThingTypesGenerator (src/test) from the Java register map. Do not edit by hand.\n\n");
        p.append("# thing types\n\n");
        p.append("thing-type.modbus.goodwe-et-inverter.label = ").append(THING_LABEL_DE).append(" (Modbus)\n");
        p.append("thing-type.modbus.goodwe-et-inverter.description = ").append(
                "GoodWe-Hybridwechselrichter der ET-Familie, angebunden über eine Modbus-TCP- oder serielle Bridge des Modbus-Bindings.\n");
        p.append("thing-type.modbus.goodwe-et-inverter-udp.label = ").append(THING_LABEL_DE).append(" (UDP)\n");
        p.append("thing-type.modbus.goodwe-et-inverter-udp.description = ").append(
                "GoodWe-Hybridwechselrichter der ET-Familie, angebunden über das GoodWe-UDP-Protokoll (Port 8899 des WLAN/LAN-Moduls). Keine Modbus-Bridge nötig.\n");
        p.append("thing-type.modbus.goodwe-dt-inverter.label = ").append(DT_THING_LABEL_DE).append(" (Modbus)\n");
        p.append("thing-type.modbus.goodwe-dt-inverter.description = ").append(DT_DESCRIPTION_DE).append(
                ", angebunden über eine Modbus-TCP- oder serielle Bridge des Modbus-Bindings. Nur lesend, experimentell.\n");
        p.append("thing-type.modbus.goodwe-dt-inverter-udp.label = ").append(DT_THING_LABEL_DE).append(" (UDP)\n");
        p.append("thing-type.modbus.goodwe-dt-inverter-udp.description = ").append(DT_DESCRIPTION_DE).append(
                ", angebunden über das GoodWe-UDP-Protokoll (Port 8899 des WLAN/LAN-Moduls). Nur lesend, experimentell.\n\n");

        p.append("# thing types config\n\n");
        List<String> parameters = List.of("pollInterval", "settingsPollInterval", "lastSeenInterval", "maxTries",
                "writeAccess", "allowUnknownModel");
        List<String> udpParameters = List.of("hostname", "port", "unitId", "timeout", "retries", "pollInterval",
                "settingsPollInterval", "lastSeenInterval", "writeAccess", "allowUnknownModel");
        for (String parameter : parameters) {
            configEntry(p, "goodwe-inverter", parameter);
        }
        for (String parameter : udpParameters) {
            configEntry(p, "goodwe-inverter-udp", parameter);
        }
        for (String parameter : List.of("pollInterval", "lastSeenInterval", "maxTries", "allowUnknownModel")) {
            configEntry(p, "goodwe-dt-inverter", parameter);
        }
        for (String parameter : List.of("hostname", "port", "unitId", "timeout", "retries", "pollInterval",
                "lastSeenInterval", "allowUnknownModel")) {
            configEntry(p, "goodwe-dt-inverter-udp", parameter);
        }
        p.append("thing-type.config.modbus.goodwe-inverter.group.safety.label = Sicherheit\n");
        p.append("thing-type.config.modbus.goodwe-inverter-udp.group.safety.label = Sicherheit\n");

        p.append("\n# channel group types\n\n");
        for (GoodWeChannelGroup group : GoodWeChannelGroup.values()) {
            p.append("channel-group-type.modbus.").append(group.getTypeId()).append(".label = ")
                    .append(group.getLabelDe()).append("\n");
            if (group == GoodWeChannelGroup.COMPAT) {
                p.append("channel-group-type.modbus.").append(group.getTypeId()).append(".description = ").append(
                        "Rohe Registerwerte genau wie bei Modbus-Data-Things, für Items aus einer Poller/Data-Thing-Konfiguration.\n");
            }
            for (Channel channel : channels(group)) {
                p.append("channel-group-type.modbus.").append(group.getTypeId()).append(".channel.")
                        .append(channel.id()).append(".label = ").append(channel.labelDe()).append("\n");
            }
            for (GoodWeRegister register : GoodWeRegister.values()) {
                String description = register.getGroup() == group ? descriptionDe(register) : null;
                if (description != null) {
                    p.append("channel-group-type.modbus.").append(group.getTypeId()).append(".channel.")
                            .append(register.getChannel()).append(".description = ").append(description).append("\n");
                }
            }
        }

        for (GoodWeChannelGroup group : dtGroups()) {
            p.append("channel-group-type.modbus.").append(dtTypeId(group)).append(".label = ")
                    .append(group.getLabelDe()).append("\n");
            for (Channel channel : dtChannels(group)) {
                p.append("channel-group-type.modbus.").append(dtTypeId(group)).append(".channel.").append(channel.id())
                        .append(".label = ").append(channel.labelDe()).append("\n");
            }
        }

        p.append("\n# channel types\n\n");
        for (GoodWeChannelType type : usedChannelTypes()) {
            String[] texts = CHANNEL_TYPE_DE.get(type.getId());
            if (texts == null) {
                throw new IllegalStateException("No German text for channel type " + type.getId());
            }
            p.append("channel-type.modbus.").append(type.getId()).append(".label = ").append(texts[0]).append("\n");
            if (type.getDescription() != null) {
                if (texts[1] == null) {
                    throw new IllegalStateException("No German description for channel type " + type.getId());
                }
                p.append("channel-type.modbus.").append(type.getId()).append(".description = ").append(texts[1])
                        .append("\n");
            }
            if (!type.getOptions().isEmpty()) {
                Map<Integer, String> options = OPTIONS_DE.get(type.getId());
                for (Integer value : type.getOptions().keySet()) {
                    String option = options == null ? null : options.get(value);
                    if (option == null) {
                        throw new IllegalStateException("No German text for option " + value + " of " + type.getId());
                    }
                    p.append("channel-type.modbus.").append(type.getId()).append(".state.option.").append(value)
                            .append(" = ").append(option).append("\n");
                }
            }
        }

        p.append("\n# thing status descriptions\n\n");
        STATUS_DE.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(entry -> p.append(entry.getKey()).append(" = ").append(entry.getValue()).append("\n"));
        return p.toString();
    }

    private static void configEntry(StringBuilder p, String uri, String parameter) {
        String[] texts = uri.startsWith("goodwe-dt-") && CONFIG_DT_DE.containsKey(parameter)
                ? CONFIG_DT_DE.get(parameter)
                : CONFIG_DE.get(parameter);
        if (texts == null) {
            throw new IllegalStateException("No German text for config parameter " + parameter);
        }
        p.append("thing-type.config.modbus.").append(uri).append(".").append(parameter).append(".label = ")
                .append(texts[0]).append("\n");
        p.append("thing-type.config.modbus.").append(uri).append(".").append(parameter).append(".description = ")
                .append(texts[1]).append("\n");
    }
}
