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
import org.openhab.binding.modbus.ModbusBindingConstants;
import org.openhab.core.thing.ThingTypeUID;

/**
 * Constants shared across the GoodWe Modbus binding.
 *
 * @author Carsten Mogge - Initial contribution
 */
@NonNullByDefault
public class GoodWeBindingConstants {

    /** Like the other Modbus sub-bindings, the thing types live in the "modbus" binding namespace. */
    public static final ThingTypeUID THING_TYPE_ET_INVERTER = new ThingTypeUID(ModbusBindingConstants.BINDING_ID,
            "goodwe-et-inverter");
    public static final ThingTypeUID THING_TYPE_ET_INVERTER_UDP = new ThingTypeUID(ModbusBindingConstants.BINDING_ID,
            "goodwe-et-inverter-udp");

    public static final String PROP_SERIAL_NUMBER = "serialNumber";
    public static final String PROP_MODEL_NAME = "modelName";
    public static final String PROP_RATED_POWER = "ratedPower";
    public static final String PROP_FIRMWARE = "firmwareVersion";
    public static final String PROP_ARM_FIRMWARE = "armFirmwareVersion";
    public static final String PROP_ARM_VERSION = "armVersion";
    public static final String PROP_DSP_VERSION = "dspVersion";
    public static final String PROP_MODBUS_PROTOCOL = "modbusProtocolVersion";
    public static final String PROP_FAMILY = "family";
    public static final String PROP_PLATFORM = "platform";
    public static final String PROP_PHASES = "phases";

    /** Device information block (serial number, model, firmware), read at startup to verify the model. */
    public static final int DEVICE_INFO_START = 35000;

    /** Registers written by the operation mode change sequence of goodwe/et.py. */
    public static final int REGISTER_COLD_START = 45248;
    public static final int REGISTER_BACKUP_SUPPLY = 45252;
    public static final int REGISTER_CLEAR_BATTERY_MODE = 47533;

    /** GoodWe UDP protocol. */
    public static final int DEFAULT_UDP_PORT = 8899;
    public static final int DISCOVERY_UDP_PORT = 48899;
    public static final String DISCOVERY_MESSAGE = "WIFIKIT-214028-READ";
    /** Default Modbus unit id of ET family inverters (0xF7). */
    public static final int DEFAULT_UNIT_ID = 247;
}
