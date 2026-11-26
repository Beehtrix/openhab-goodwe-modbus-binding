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

import static io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeBindingConstants.*;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.io.transport.modbus.ModbusBitUtilities;
import org.openhab.core.io.transport.modbus.ModbusRegisterArray;
import org.openhab.core.library.types.DecimalType;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.types.State;
import org.openhab.core.types.UnDefType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeConfigValidator;
import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeInverterConfiguration;
import io.github.larsenlocke.binding.modbus.goodwe.internal.GoodWeInverterCore;
import io.github.larsenlocke.binding.modbus.goodwe.internal.transport.GoodWeTransport;

/**
 * Transport independent logic of a GoodWe DT family grid inverter thing: model check, poll cycles and publishing.
 * Read-only: nothing is ever written to the inverter. Independent of the ET family logic in
 * {@link GoodWeInverterCore}; only the transport and the listener interface are shared.
 * <p>
 * A poll cycle reads the running data block and then, if the model has one, the meter block, and publishes both
 * together, like DT.read_runtime_data() of goodwe/dt.py.
 *
 * @author Larsen-Locke - Initial contribution
 */
@NonNullByDefault
public class GoodWeDtCore {

    /** A refused or silent meter block is retried after this time. */
    static final long METER_RETRY_MILLIS = TimeUnit.HOURS.toMillis(1);

    /** The meter block is switched off after this many consecutive timeouts while the running data answers. */
    static final int METER_SILENT_LIMIT = 3;

    private final Logger logger = LoggerFactory.getLogger(GoodWeDtCore.class);

    private final GoodWeTransport transport;
    private final GoodWeInverterConfiguration config;
    private final ScheduledExecutorService scheduler;
    private final GoodWeInverterCore.Listener listener;
    private final String name;

    private volatile @Nullable GoodWeDtModel model;
    private volatile @Nullable ScheduledFuture<?> job;
    private volatile boolean disposed;
    private volatile boolean cycleRunning;
    private volatile long cycleStarted;
    private volatile long lastSuccess;
    private volatile long lastSeenPublished;
    private volatile long meterDisabledUntil;
    private volatile boolean meterDisabledLogged;
    private int meterSilent;

    public GoodWeDtCore(GoodWeTransport transport, GoodWeInverterConfiguration config,
            ScheduledExecutorService scheduler, GoodWeInverterCore.Listener listener, String name) {
        this.transport = transport;
        this.config = config;
        this.scheduler = scheduler;
        this.listener = listener;
        this.name = name;
    }

    public void start() {
        identify();
    }

    public void dispose() {
        disposed = true;
        ScheduledFuture<?> localJob = job;
        if (localJob != null) {
            localJob.cancel(true);
        }
        job = null;
        transport.dispose();
    }

    public @Nullable GoodWeDtModel getModel() {
        return model;
    }

    // ===== Model check =====

    private void identify() {
        if (disposed) {
            return;
        }
        transport.read(DT_DEVICE_INFO_START, GoodWeDtModel.REGISTER_COUNT, bytes -> {
            if (disposed) {
                return;
            }
            GoodWeDtModel detected = GoodWeDtModel.parse(bytes);
            model = detected;
            listener.updateProperties(properties(detected));
            if (detected.isDtFamily()) {
                logger.info("GoodWe {}: detected {} (DT family)", name, detected);
                startPolling();
            } else if (config.allowUnknownModel) {
                logger.warn(
                        "GoodWe {}: {} is not a known DT family model. Reading anyway because allowUnknownModel is set.",
                        name, detected);
                startPolling();
            } else {
                listener.updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.CONFIGURATION_ERROR,
                        GoodWeConfigValidator.text("offline.conf-error.unsupported-dt-model", detected.getModelName(),
                                detected.getSerialNumber()));
            }
        }, cause -> {
            if (disposed) {
                return;
            }
            listener.updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.COMMUNICATION_ERROR,
                    GoodWeConfigValidator.text("offline.comm-error.device-info", cause.getMessage()));
            // Grid inverters switch off at night together with their WiFi module; try again later
            scheduler.schedule(this::identify, config.pollInterval, TimeUnit.MILLISECONDS);
        });
    }

    private Map<String, String> properties(GoodWeDtModel detected) {
        Map<String, String> properties = new HashMap<>();
        properties.put(PROP_SERIAL_NUMBER, detected.getSerialNumber());
        properties.put(PROP_MODEL_NAME, detected.getModelName());
        properties.put(PROP_FIRMWARE, detected.getFirmware());
        properties.put(PROP_ARM_VERSION, String.valueOf(detected.getArmVersion()));
        properties.put(PROP_DSP_VERSION, detected.getDsp1Version() + "/" + detected.getDsp2Version());
        properties.put(PROP_FAMILY, detected.isDtFamily() ? "DT/MS/D-NS/XS" : "unknown");
        properties.put(PROP_PHASES, detected.isSinglePhase() ? "1" : "3");
        return properties;
    }

    private void startPolling() {
        if (disposed) {
            return;
        }
        GoodWeDtModel detected = model;
        for (GoodWeDtRegister register : GoodWeDtRegister.values()) {
            if (detected != null && !detected.has(register.getFeature())) {
                listener.updateState(register.getChannelId(), UnDefType.UNDEF);
            }
        }
        for (GoodWeDtDerivedChannel derived : GoodWeDtDerivedChannel.values()) {
            if (detected != null && !detected.has(derived.getFeature())) {
                listener.updateState(derived.getChannelId(), UnDefType.UNDEF);
            }
        }
        job = scheduler.scheduleWithFixedDelay(this::startCycle, 0, config.pollInterval, TimeUnit.MILLISECONDS);
    }

    // ===== Polling =====

    private void startCycle() {
        try {
            long now = System.currentTimeMillis();
            if (cycleRunning && now - cycleStarted < 2L * config.pollInterval) {
                logger.debug("GoodWe {}: previous poll cycle still running, skipping this one", name);
                return;
            }
            cycleRunning = true;
            cycleStarted = now;
            GoodWeDtPollBlock running = GoodWeDtPollBlock.RUNNING;
            transport.read(running.getStart(), running.getLength(), bytes -> readMeter(bytes, null),
                    cause -> readMeter(null, cause));
        } catch (RuntimeException e) {
            // Must not propagate: an exception would silently end the scheduled poll job for good
            cycleRunning = false;
            logger.debug("GoodWe {}: cannot poll: {}", name, e.getMessage(), e);
        }
    }

    private void readMeter(byte @Nullable [] running, @Nullable Exception runningFailure) {
        if (disposed) {
            return;
        }
        // Without an answer to the running data the inverter is not reachable; do not queue the meter read as well
        if (running == null || System.currentTimeMillis() < meterDisabledUntil) {
            publish(running, runningFailure, null, null);
            return;
        }
        GoodWeDtPollBlock meter = GoodWeDtPollBlock.METER;
        transport.read(meter.getStart(), meter.getLength(), bytes -> publish(running, null, bytes, null),
                cause -> publish(running, null, null, cause));
    }

    /** Publishes one poll cycle. */
    synchronized void publish(byte @Nullable [] running, @Nullable Exception runningFailure, byte @Nullable [] meter,
            @Nullable Exception meterFailure) {
        cycleRunning = false;
        if (disposed) {
            return;
        }
        long now = System.currentTimeMillis();
        if (running != null) {
            lastSuccess = now;
            listener.updateStatus(ThingStatus.ONLINE, ThingStatusDetail.NONE, null);
        } else if (runningFailure != null) {
            logger.debug("GoodWe {}: reading registers {} failed: {}", name, GoodWeDtPollBlock.RUNNING,
                    runningFailure.getMessage());
            if (lastSuccess == 0 || now - lastSuccess >= 3L * config.pollInterval) {
                listener.updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.COMMUNICATION_ERROR,
                        GoodWeConfigValidator.text("offline.comm-error.read-failed", runningFailure.getMessage()));
            }
            return;
        }

        if (meterFailure != null) {
            if (transport.isRejected(meterFailure) || ++meterSilent >= METER_SILENT_LIMIT) {
                // Like goodwe/dt.py: "Meter values not supported, disabling further attempts" (here: for an hour)
                disableMeter(meterFailure);
            } else {
                logger.debug("GoodWe {}: reading registers {} failed: {}", name, GoodWeDtPollBlock.METER,
                        meterFailure.getMessage());
            }
        } else if (meter != null) {
            meterSilent = 0;
            if (meterDisabledLogged) {
                meterDisabledLogged = false;
                logger.info("GoodWe {}: meter registers {} are readable again", name, GoodWeDtPollBlock.METER);
            }
        }

        GoodWeDtModel detected = model;
        Map<GoodWeDtRegister, BigDecimal> values = new EnumMap<>(GoodWeDtRegister.class);
        if (running != null) {
            decode(GoodWeDtPollBlock.RUNNING, running, detected, values);
        }
        if (meter != null) {
            decode(GoodWeDtPollBlock.METER, meter, detected, values);
        }

        for (GoodWeDtDerivedChannel derived : GoodWeDtDerivedChannel.values()) {
            if (detected != null && !detected.has(derived.getFeature())) {
                continue;
            }
            if (derived == GoodWeDtDerivedChannel.LAST_SEEN) {
                if (now - lastSeenPublished < config.lastSeenInterval * 1000L) {
                    continue;
                }
                lastSeenPublished = now;
            }
            try {
                State state = derived.calculate(values);
                // Inputs missing from this cycle: keep the last value
                if (state != UnDefType.UNDEF) {
                    listener.updateState(derived.getChannelId(), state);
                }
            } catch (RuntimeException e) {
                logger.debug("GoodWe {}: could not calculate {}: {}", name, derived, e.getMessage());
            }
        }
    }

    private void decode(GoodWeDtPollBlock block, byte[] bytes, @Nullable GoodWeDtModel detected,
            Map<GoodWeDtRegister, BigDecimal> values) {
        ModbusRegisterArray registers = new ModbusRegisterArray(bytes);
        for (GoodWeDtRegister register : GoodWeDtRegister.values()) {
            if (!block.contains(register) || (detected != null && !detected.has(register.getFeature()))) {
                continue;
            }
            int index = register.getAddress() - block.getStart();
            try {
                DecimalType raw = register.isTimestamp() ? null
                        : ModbusBitUtilities.extractStateFromRegisters(registers, index, register.getType())
                                .orElse(null);
                if (raw != null) {
                    BigDecimal scaled = register.scaled(raw);
                    if (scaled != null) {
                        values.put(register, scaled);
                    }
                }
                listener.updateState(register.getChannelId(), register.toState(bytes, index, raw));
            } catch (RuntimeException e) {
                // One bad value must not stop the remaining channels from updating
                logger.debug("GoodWe {}: could not decode register {}: {}", name, register.getAddress(),
                        e.getMessage());
            }
        }
    }

    private void disableMeter(Exception cause) {
        meterDisabledUntil = System.currentTimeMillis() + METER_RETRY_MILLIS;
        meterSilent = 0;
        if (!meterDisabledLogged) {
            meterDisabledLogged = true;
            logger.info("GoodWe {}: meter registers {} not available ({}); not reading them for an hour", name,
                    GoodWeDtPollBlock.METER, cause.getMessage());
        }
        for (GoodWeDtRegister register : GoodWeDtRegister.values()) {
            if (GoodWeDtPollBlock.METER.contains(register)) {
                listener.updateState(register.getChannelId(), UnDefType.UNDEF);
            }
        }
        listener.updateState(GoodWeDtDerivedChannel.HOUSE_CONSUMPTION.getChannelId(), UnDefType.UNDEF);
    }
}
