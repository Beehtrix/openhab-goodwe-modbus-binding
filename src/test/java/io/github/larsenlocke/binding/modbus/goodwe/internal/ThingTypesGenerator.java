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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;

/**
 * Generates thing-types.xml and the German translation from {@link GoodWeRegister}, {@link GoodWeDerivedChannel},
 * {@link GoodWeChannelGroup} and {@link GoodWeChannelType}, so the XML can never drift from the Java register map.
 * <p>
 * After changing one of these enums, run {@link #main} (working directory = project root) and commit the result.
 * {@code ThingTypesGeneratorTest} fails while the committed files are out of date.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public class ThingTypesGenerator {

    static final Path THING_TYPES = Path.of("src/main/resources/OH-INF/thing/thing-types.xml");
    static final Path I18N_DE = Path.of("src/main/resources/OH-INF/i18n/goodwe_de.properties");

    private static final String THING_LABEL = "GoodWe ET/EH/BT/BH Inverter";
    private static final String THING_LABEL_DE = "GoodWe ET/EH/BT/BH Wechselrichter";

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

    public static void main(String[] args) throws IOException {
        Files.writeString(THING_TYPES, thingTypes(), StandardCharsets.UTF_8);
        Files.createDirectories(I18N_DE.getParent());
        Files.writeString(I18N_DE, germanProperties(), StandardCharsets.UTF_8);
        if (args.length > 0 && args[0].equals("--readme")) {
            System.out.println(channelTable());
        }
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
        thingType(xml, "goodwe-et-inverter", THING_LABEL + " (Modbus)",
                "GoodWe ET family hybrid inverter connected through a Modbus TCP or serial bridge of the Modbus binding.",
                true, "thing-type:modbus:goodwe-inverter");
        thingType(xml, "goodwe-et-inverter-udp", THING_LABEL + " (UDP)",
                "GoodWe ET family hybrid inverter connected through the GoodWe UDP protocol (port 8899 of the WiFi/LAN dongle). No Modbus bridge needed.",
                false, "thing-type:modbus:goodwe-inverter-udp");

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

        for (GoodWeChannelType type : usedChannelTypes()) {
            channelType(xml, type);
        }
        xml.append("</thing:thing-descriptions>\n");
        return xml.toString();
    }

    private static void thingType(StringBuilder xml, String id, String label, String description, boolean bridge,
            String config) {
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
        for (GoodWeChannelGroup group : GoodWeChannelGroup.values()) {
            xml.append("\t\t\t<channel-group id=\"").append(group.getId()).append("\" typeId=\"")
                    .append(group.getTypeId()).append("\"/>\n");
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
                if (channels(group).stream().anyMatch(channel -> channel.type() == type)) {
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
                "GoodWe-Hybridwechselrichter der ET-Familie, angebunden über das GoodWe-UDP-Protokoll (Port 8899 des WLAN/LAN-Moduls). Keine Modbus-Bridge nötig.\n\n");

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

        p.append("\n# channel group types\n\n");
        for (GoodWeChannelGroup group : GoodWeChannelGroup.values()) {
            p.append("channel-group-type.modbus.").append(group.getTypeId()).append(".label = ")
                    .append(group.getLabelDe()).append("\n");
            for (Channel channel : channels(group)) {
                p.append("channel-group-type.modbus.").append(group.getTypeId()).append(".channel.")
                        .append(channel.id()).append(".label = ").append(channel.labelDe()).append("\n");
            }
        }
        return p.toString();
    }

    private static void configEntry(StringBuilder p, String uri, String parameter) {
        String[] texts = CONFIG_DE.get(parameter);
        if (texts == null) {
            throw new IllegalStateException("No German text for config parameter " + parameter);
        }
        p.append("thing-type.config.modbus.").append(uri).append(".").append(parameter).append(".label = ")
                .append(texts[0]).append("\n");
        p.append("thing-type.config.modbus.").append(uri).append(".").append(parameter).append(".description = ")
                .append(texts[1]).append("\n");
    }
}
