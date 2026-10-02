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
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.automation.annotation.ActionInput;
import org.openhab.core.automation.annotation.ActionOutput;
import org.openhab.core.automation.annotation.RuleAction;
import org.openhab.core.thing.binding.ThingActions;
import org.openhab.core.thing.binding.ThingActionsScope;
import org.openhab.core.thing.binding.ThingHandler;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.ServiceScope;

/**
 * Rule actions of the GoodWe inverter things.
 * <p>
 * Usage in a DSL rule: {@code getActions("modbus.goodwe", "modbus:goodwe-et-inverter:GoodWe:inverter")
 * .setEmsMode(11, 3000)}
 *
 * @author Carsten Mogge - Initial contribution
 */
@Component(scope = ServiceScope.PROTOTYPE, service = GoodWeActions.class)
@ThingActionsScope(name = "modbus.goodwe")
@NonNullByDefault
public class GoodWeActions implements ThingActions {

    private @Nullable ThingHandler handler;

    @Override
    public void setThingHandler(@Nullable ThingHandler handler) {
        this.handler = handler;
    }

    @Override
    public @Nullable ThingHandler getThingHandler() {
        return handler;
    }

    private @Nullable GoodWeInverterCore core() {
        return handler instanceof GoodWeActionsTarget target ? target.getCore() : null;
    }

    @RuleAction(label = "set EMS mode", description = "Sets EMS mode and EMS power in one write. Requires write access to be enabled on the thing.")
    public @ActionOutput(type = "java.lang.String", label = "Result", description = "OK, or why nothing was written") String setEmsMode(
            @ActionInput(name = "mode", label = "EMS Mode", description = "1 Auto, 2 Charge PV, 3 Discharge PV, 4 Import AC, 5 Export AC, 6 Conserve, 7 Off-Grid, 8 Battery Standby, 9 Buy Power, 10 Sell Power, 11 Charge Battery, 12 Discharge Battery, 255 Stopped") int mode,
            @ActionInput(name = "power", label = "Power (W)", description = "Power limit or target of the mode") int power) {
        GoodWeInverterCore localCore = core();
        if (localCore == null) {
            return "Thing is not initialized";
        }
        String refusal = localCore.setEmsMode(mode, power);
        return refusal == null ? "OK" : refusal;
    }

    @RuleAction(label = "set operation mode", description = "Sets the operation mode like the SolarGo app. Also resets the EMS mode to Auto. Requires write access to be enabled on the thing.")
    public @ActionOutput(type = "java.lang.String", label = "Result", description = "OK, or why nothing was written") String setOperationMode(
            @ActionInput(name = "mode", label = "Operation Mode", description = "0 General, 1 Off-Grid, 2 Backup, 3 Eco, 4 Peak Shaving, 5 Self-Use") int mode) {
        GoodWeInverterCore localCore = core();
        if (localCore == null) {
            return "Thing is not initialized";
        }
        String refusal = localCore.setOperationMode(mode);
        return refusal == null ? "OK" : refusal;
    }

    public static String setEmsMode(ThingActions actions, int mode, int power) {
        return ((GoodWeActions) actions).setEmsMode(mode, power);
    }

    public static String setOperationMode(ThingActions actions, int mode) {
        return ((GoodWeActions) actions).setOperationMode(mode);
    }
}
