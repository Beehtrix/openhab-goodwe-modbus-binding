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

    /** Like the other Modbus sub-bindings, the thing type lives in the "modbus" binding namespace. */
    public static final ThingTypeUID THING_TYPE_ET_INVERTER = new ThingTypeUID(ModbusBindingConstants.BINDING_ID,
            "goodwe-et-inverter");

    public static final String PROP_SERIAL_NUMBER = "serialNumber";
    public static final String PROP_MODEL_NAME = "modelName";
    public static final String PROP_RATED_POWER = "ratedPower";
    public static final String PROP_FIRMWARE = "firmwareVersion";
    public static final String PROP_ARM_FIRMWARE = "armFirmwareVersion";
    public static final String PROP_MODBUS_PROTOCOL = "modbusProtocolVersion";

    /** Device information block (serial number, model, firmware), read once at startup. */
    public static final int DEVICE_INFO_START = 35000;
    public static final int DEVICE_INFO_LENGTH = 33;
}
