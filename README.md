# GoodWe ET Binding

This binding connects GoodWe hybrid inverters of the **ET family** to openHAB: the ET, EH, BT and BH series (GoodWe platforms 205, 745 and 753, e.g. GW5K-ET … GW30K-ET, GW5000-EH, GW8K-BT).
It reads PV, grid, backup, smart meter, battery and energy values and can control the energy management (EMS mode, export limit, operation mode).
It talks to the inverter in the local network and needs no GoodWe cloud account.

The register map, model detection, value tables, UDP protocol and control sequences are ports of the [goodwe Python library](https://github.com/marcelblijleven/goodwe) by Marcel Blijleven (MIT).
Register types were cross-checked with GoodWe's Modbus protocol map (ARM745, 2022-12-31).

> [!WARNING]
> **Use at your own risk.** This is an independent community add-on, not made, tested or supported by GoodWe or the
> openHAB project. It comes without any warranty (see [LICENSE](LICENSE), sections 5 and 6).
>
> **Writing is the dangerous part.** With `writeAccess = true` the binding changes settings of the inverter: EMS mode
> and power, export limit, depth of discharge, operation mode (including off-grid). Wrong values can make the battery
> charge from or discharge into the grid, stop self-consumption, cut the house off the grid or conflict with the
> settings of your installer, grid operator or the SolarGo/SEMS app. Writing may also affect your warranty. Only enable
> it if you know what each register does on your model, and check the result in the SolarGo/SEMS app.
> Reading values never changes anything on the inverter.

> **Status:** Reading over Modbus TCP runs stably on a GW15K-ET (platform 745, ARM firmware 8) with a BYD Battery-Box
> Premium HVM since September 2026. Writing (EMS mode and power) has only been used lightly on that inverter.
> Not tested: the UDP connection, other models, the operation mode change. Start with `writeAccess = false` and
> compare the values with the SolarGo/SEMS app before enabling writes. Feedback welcome.

## Supported Things

| Thing type | Connection | Needs |
|------------|------------|-------|
| `goodwe-et-inverter` | Modbus TCP (port 502) or Modbus RTU, through a bridge of the openHAB **Modbus binding** | Modbus binding, `modbus:tcp` or `modbus:serial` bridge |
| `goodwe-et-inverter-udp` | GoodWe's own UDP protocol (port 8899 of the WiFi/LAN dongle) | only the IP address |
| `goodwe-dt-inverter` | **experimental**, DT family grid inverters, Modbus TCP or RTU through a Modbus bridge | see [DT grid inverters](#dt-grid-inverters-experimental) |
| `goodwe-dt-inverter-udp` | **experimental**, DT family grid inverters, GoodWe UDP protocol | see [DT grid inverters](#dt-grid-inverters-experimental) |

All ET family inverters share one register map.
They differ in what they have, which the binding detects the same way the goodwe library does:

| Difference | Detection | Effect |
|------------|-----------|--------|
| Single phase (EH, BH, …) | model tag in the serial number | L2/L3 channels stay `UNDEF` |
| PV strings 3/4 | 4-MPPT models or ≥ 15 kW | PV3/PV4 channels stay `UNDEF` otherwise |
| MPPT data, extended meter data | platform 745 or ≥ 15 kW | read only if available |
| Second battery | 25 / 29.9 kW models | `battery2` group read only if available |
| Firmware dependent registers | inverter refuses the range | block disabled for an hour, channels `UNDEF` |

## Installation

1. Install the **Modbus binding** in openHAB (Add-ons → Bindings → Modbus).
   This add-on plugs into it and is listed under it, for both thing types.
2. Install this add-on, either
   - from the **Community Marketplace**: Add-on Store → Bindings → search "GoodWe" (the community marketplace must be
     enabled under Settings → Community Marketplace), or
   - from this repository's add-on list: Settings → Json 3rd Party Add-on Service → Add-on Service URLs, add
     `https://raw.githubusercontent.com/Larsen-Locke/openhab-goodwe-modbus-binding/main/addon.json`, then install it
     from the Add-on Store, or
   - manually: copy `io.github.larsenlocke.binding.modbus.goodwe-<version>.jar` from the
     [releases](https://github.com/Larsen-Locke/openhab-goodwe-modbus-binding/releases) into the `addons/` folder.
     When updating, delete the older `io.github.larsenlocke.binding.modbus.goodwe*.jar` first, otherwise both versions
     load.

Requires openHAB 5.2 or newer (5.x).

## Discovery

- `goodwe-et-inverter`: with discovery enabled on a Modbus bridge, the inverter behind it is found automatically.
- `goodwe-et-inverter-udp`: a scan in the Inbox finds GoodWe dongles in the local network with the broadcast the goodwe library uses (UDP port 48899).

## Thing Configuration

The unit id of ET inverters is 247; set it on the Modbus bridge (`id`) or on the UDP thing (`unitId`).

| Parameter | Default | Thing types | Description |
|-----------|---------|-------------|-------------|
| `hostname` | – | UDP | IP address or hostname of the inverter |
| `port` | 8899 | UDP | UDP port |
| `unitId` | 247 | UDP | Modbus address of the inverter |
| `timeout` | 1000 | UDP | Time to wait for a response per attempt, ms |
| `retries` | 3 | UDP | Retries after a timeout |
| `pollInterval` | 20000 | both | Time between poll cycles, ms |
| `settingsPollInterval` | 300 | both | Time between reads of the settings, s |
| `lastSeenInterval` | 30 | both | Minimum time between two updates of `overview#last-seen`, s (0 = every cycle) |
| `maxTries` | 3 | Modbus | Attempts per request |
| `writeAccess` | false | both | Allow writing to the inverter |
| `allowUnknownModel` | false | both | Read an inverter not recognized as ET family (never written to) |

## Safety

Reading registers cannot change anything on the inverter.
Writing can, so the binding protects writes in three layers:

1. **Model check.** At startup the binding reads the device information (registers 35000–35032) and checks the serial number against the ET family model tags of the goodwe library (e.g. `ETU`, `ETT`, `EHU`, `BTU`).
   Other GoodWe families (DT, ES, XS, …) use different register maps.
   An unrecognized model goes `OFFLINE` with a configuration error.
   `allowUnknownModel = true` allows reading it anyway, but **such a device is never written to**.
2. **Write access is off by default.** Nothing is written unless `writeAccess = true` is set on the thing.
3. **Value checks.** Every value is checked before it is sent: EMS mode must be one of the known modes, powers must be between 0 (or −rated power) and the rated power read from the inverter, percentages 0–100, and the value must fit the register type.
   Rejected commands are logged as warnings and not sent.

Every write is logged at INFO level.

## Polling

Registers are read in blocks of up to 125 registers (a limit of the Modbus protocol).
One poll cycle sends all blocks back to back, and the channels are updated once the answers of the cycle have arrived, so all values, including calculated ones like the house consumption, come from the same cycle.
A block the inverter does not answer holds a cycle back at most until its deadline (three quarters of the poll interval).
Settings change rarely and are read every `settingsPollInterval` seconds.

## Migrating from Modbus `poller`/`data` things

The group `compat` (Compatibility) contains the registers of a typical hand-written GoodWe configuration with exactly
the behaviour of a Modbus `data` thing: same address, same `readValueType` and `writeValueType`, the same poller
ranges, and the **raw value without scaling or unit** (for example `compat#pv-today` delivers `123` for 12.3 kWh).
Existing items and rules can be linked to these channels unchanged:

| Former data thing | `readStart` / type | Channel |
|---|---|---|
| Battery power | 35182 int32 | `compat#battery-power` |
| Battery mode | 35184 uint16 | `compat#battery-mode` |
| Work mode | 35187 uint16 | `compat#work-mode` |
| PV today (0.1 kWh) | 35193 uint32 | `compat#pv-today` |
| Battery charge today (0.1 kWh) | 35208 uint16 | `compat#battery-charge-today` |
| Battery discharge today (0.1 kWh) | 35211 uint16 | `compat#battery-discharge-today` |
| PV power | 35301 uint32 | `compat#pv-power` |
| Grid power (meter) | 36025 int32 | `compat#meter-total-power` |
| BMS status | 37002 uint16 | `compat#bms-status` |
| BMS charge limit | 37004 uint16 | `compat#bms-charge-limit` |
| BMS discharge limit | 37005 uint16 | `compat#bms-discharge-limit` |
| SOC | 37007 uint16 | `compat#battery-soc` |
| SOH | 37008 uint16 | `compat#battery-soh` |
| Meter target power offset | 47120 int16, write int16 | `compat#meter-target-power-offset` |
| EMS mode | 47511 uint16, write int16 | `compat#ems-mode` |
| EMS power set | 47512 uint16, write int16 | `compat#ems-power-set` |

Writes to these channels are protected like all others (`writeAccess`, value checks). New setups should use the
typed channels of the other groups instead.

## Rule actions

```java
val actions = getActions("modbus.goodwe", "modbus:goodwe-et-inverter:GoodWe:inverter")
// EMS mode and power in one write (function code 16): charge battery with 3000 W
actions.setEmsMode(11, 3000)
// Operation mode like the SolarGo app: 0 General, 1 Off-Grid, 2 Backup, 3 Eco, 4 Peak Shaving, 5 Self-Use
actions.setOperationMode(0)
```

Both return `OK` or the reason why nothing was written.

### EMS modes (register 47511)

| Value | Mode | Meaning of the EMS power set (47512) |
|---|---|---|
| 1 | Auto (Self-Use) | – |
| 2 | Charge PV | Upper limit of grid power used for charging (0 = PV only) |
| 3 | Discharge PV | Upper limit of battery discharge |
| 4 | Import AC | Target power bought from the grid |
| 5 | Export AC | Target power sold to the grid |
| 6 | Conserve | – (battery charges from PV only) |
| 7 | Off-Grid | – |
| 8 | Battery Standby | – |
| 9 | Buy Power | Target grid import |
| 10 | Sell Power | Target grid export |
| 11 | Charge Battery | Target charge power |
| 12 | Discharge Battery | Target discharge power |
| 255 | Stopped | – |

If *Remote Control Timeout* (settings, register 47117/47118) is enabled on the inverter, it falls back from remote
EMS control after that many minutes without a new command.

## Channels

Channels marked [FEATURE] are only read on models with that feature (see above). Many measurement channels are
marked *advanced* and only shown in the UI with "Show advanced".

### Overview (`overview`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `house-consumption` | calculated | Number:Power | House Consumption |
| `grid-direction` | calculated | Number | Grid Direction |
| `errors` | calculated | String | Errors |
| `diagnostics` | calculated | String | Diagnostic Status |
| `last-seen` | calculated | DateTime | Last Seen |
| `inverter-time` | 35100-35102 | DateTime | Inverter Time |
| `grid-mode` | 35136 uint16 | Number | Grid Mode |
| `inverter-power` | 35137 int32 | Number:Power | Inverter Power |
| `active-power` | 35139 int32 | Number:Power | Active Power |
| `reactive-power` | 35141 int32 | Number:Power | Reactive Power |
| `apparent-power` | 35143 int32 | Number:Power | Apparent Power |
| `load-l1-power` | 35163 int32 | Number:Power | Load L1 |
| `load-l2-power` | 35165 int32 | Number:Power | Load L2 [THREE_PHASE] |
| `load-l3-power` | 35167 int32 | Number:Power | Load L3 [THREE_PHASE] |
| `load-power` | 35171 int32 | Number:Power | Load |
| `temperature-air` | 35174 int16 | Number:Temperature | Inverter Temperature (Air) |
| `temperature-module` | 35175 int16 | Number:Temperature | Inverter Temperature (Module) |
| `temperature-radiator` | 35176 int16 | Number:Temperature | Inverter Temperature (Radiator) |
| `bus-voltage` | 35178 uint16 | Number:ElectricPotential | Bus Voltage |
| `nbus-voltage` | 35179 uint16 | Number:ElectricPotential | NBus Voltage |
| `warning-code` | 35185 uint16 | Number | Warning Code |
| `safety-country` | 35186 uint16 | Number | Safety Country Code |
| `work-mode` | 35187 uint16 | Number | Work Mode |
| `error-code` | 35189 uint32 | Number | Error Code |
| `diag-code` | 35220 uint32 | Number | Diagnostic Status Code |
| `pv-power` | 35301 uint32 | Number:Power | PV Power |

### PV Strings (`pv`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `total-power` | calculated | Number:Power | PV Strings Total |
| `pv1-voltage` | 35103 uint16 | Number:ElectricPotential | PV1 Voltage |
| `pv1-current` | 35104 uint16 | Number:ElectricCurrent | PV1 Current |
| `pv1-power` | 35105 uint32 | Number:Power | PV1 Power |
| `pv2-voltage` | 35107 uint16 | Number:ElectricPotential | PV2 Voltage |
| `pv2-current` | 35108 uint16 | Number:ElectricCurrent | PV2 Current |
| `pv2-power` | 35109 uint32 | Number:Power | PV2 Power |
| `pv3-voltage` | 35111 uint16 | Number:ElectricPotential | PV3 Voltage [PV3_4] |
| `pv3-current` | 35112 uint16 | Number:ElectricCurrent | PV3 Current [PV3_4] |
| `pv3-power` | 35113 uint32 | Number:Power | PV3 Power [PV3_4] |
| `pv4-voltage` | 35115 uint16 | Number:ElectricPotential | PV4 Voltage [PV3_4] |
| `pv4-current` | 35116 uint16 | Number:ElectricCurrent | PV4 Current [PV3_4] |
| `pv4-power` | 35117 uint32 | Number:Power | PV4 Power [PV3_4] |
| `mppt1-power` | 35337 uint16 | Number:Power | MPPT1 Power [EXTENDED] |
| `mppt2-power` | 35338 uint16 | Number:Power | MPPT2 Power [EXTENDED] |
| `mppt3-power` | 35339 uint16 | Number:Power | MPPT3 Power [EXTENDED] |
| `mppt4-power` | 35340 uint16 | Number:Power | MPPT4 Power [EXTENDED] |
| `mppt1-current` | 35345 uint16 | Number:ElectricCurrent | MPPT1 Current [EXTENDED] |
| `mppt2-current` | 35346 uint16 | Number:ElectricCurrent | MPPT2 Current [EXTENDED] |
| `mppt3-current` | 35347 uint16 | Number:ElectricCurrent | MPPT3 Current [EXTENDED] |
| `mppt4-current` | 35348 uint16 | Number:ElectricCurrent | MPPT4 Current [EXTENDED] |

### Inverter AC Output (`grid`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `l1-voltage` | 35121 uint16 | Number:ElectricPotential | L1 Voltage |
| `l1-current` | 35122 uint16 | Number:ElectricCurrent | L1 Current |
| `l1-frequency` | 35123 uint16 | Number:Frequency | L1 Frequency |
| `l1-power` | 35124 int32 | Number:Power | L1 Power |
| `l2-voltage` | 35126 uint16 | Number:ElectricPotential | L2 Voltage [THREE_PHASE] |
| `l2-current` | 35127 uint16 | Number:ElectricCurrent | L2 Current [THREE_PHASE] |
| `l2-frequency` | 35128 uint16 | Number:Frequency | L2 Frequency [THREE_PHASE] |
| `l2-power` | 35129 int32 | Number:Power | L2 Power [THREE_PHASE] |
| `l3-voltage` | 35131 uint16 | Number:ElectricPotential | L3 Voltage [THREE_PHASE] |
| `l3-current` | 35132 uint16 | Number:ElectricCurrent | L3 Current [THREE_PHASE] |
| `l3-frequency` | 35133 uint16 | Number:Frequency | L3 Frequency [THREE_PHASE] |
| `l3-power` | 35134 int32 | Number:Power | L3 Power [THREE_PHASE] |
| `l1-reactive-power` | 35353 int32 | Number:Power | L1 Reactive Power [EXTENDED] |
| `l2-reactive-power` | 35355 int32 | Number:Power | L2 Reactive Power [EXTENDED_THREE_PHASE] |
| `l3-reactive-power` | 35357 int32 | Number:Power | L3 Reactive Power [EXTENDED_THREE_PHASE] |
| `l1-apparent-power` | 35359 int32 | Number:Power | L1 Apparent Power [EXTENDED] |
| `l2-apparent-power` | 35361 int32 | Number:Power | L2 Apparent Power [EXTENDED_THREE_PHASE] |
| `l3-apparent-power` | 35363 int32 | Number:Power | L3 Apparent Power [EXTENDED_THREE_PHASE] |

### Backup Output (`backup`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `l1-voltage` | 35145 uint16 | Number:ElectricPotential | L1 Voltage |
| `l1-current` | 35146 uint16 | Number:ElectricCurrent | L1 Current |
| `l1-frequency` | 35147 uint16 | Number:Frequency | L1 Frequency |
| `l1-mode` | 35148 uint16 | Number | L1 Load Mode |
| `l1-power` | 35149 int32 | Number:Power | L1 Power |
| `l2-voltage` | 35151 uint16 | Number:ElectricPotential | L2 Voltage [THREE_PHASE] |
| `l2-current` | 35152 uint16 | Number:ElectricCurrent | L2 Current [THREE_PHASE] |
| `l2-frequency` | 35153 uint16 | Number:Frequency | L2 Frequency [THREE_PHASE] |
| `l2-mode` | 35154 uint16 | Number | L2 Load Mode [THREE_PHASE] |
| `l2-power` | 35155 int32 | Number:Power | L2 Power [THREE_PHASE] |
| `l3-voltage` | 35157 uint16 | Number:ElectricPotential | L3 Voltage [THREE_PHASE] |
| `l3-current` | 35158 uint16 | Number:ElectricCurrent | L3 Current [THREE_PHASE] |
| `l3-frequency` | 35159 uint16 | Number:Frequency | L3 Frequency [THREE_PHASE] |
| `l3-mode` | 35160 uint16 | Number | L3 Load Mode [THREE_PHASE] |
| `l3-power` | 35161 int32 | Number:Power | L3 Power [THREE_PHASE] |
| `total-power` | 35169 int32 | Number:Power | Backup Load |

### Smart Meter (`meter`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `communication` | 36004 uint16 | Number | Meter Communication |
| `power-factor` | 36013 int16 | Number | Power Factor |
| `frequency` | 36014 uint16 | Number:Frequency | Grid Frequency |
| `export-total` | 36015 float32 | Number:Energy | Meter Export Total |
| `import-total` | 36017 float32 | Number:Energy | Meter Import Total |
| `l1-power` | 36019 int32 | Number:Power | Grid Power L1 |
| `l2-power` | 36021 int32 | Number:Power | Grid Power L2 [THREE_PHASE] |
| `l3-power` | 36023 int32 | Number:Power | Grid Power L3 [THREE_PHASE] |
| `power` | 36025 int32 | Number:Power | Grid Power |
| `reactive-power` | 36033 int32 | Number:Power | Reactive Power |
| `apparent-power` | 36041 int32 | Number:Power | Apparent Power |
| `l1-voltage` | 36052 uint16 | Number:ElectricPotential | L1 Voltage [EXTENDED] |
| `l2-voltage` | 36053 uint16 | Number:ElectricPotential | L2 Voltage [EXTENDED_THREE_PHASE] |
| `l3-voltage` | 36054 uint16 | Number:ElectricPotential | L3 Voltage [EXTENDED_THREE_PHASE] |
| `l1-current` | 36055 uint16 | Number:ElectricCurrent | L1 Current [EXTENDED] |
| `l2-current` | 36056 uint16 | Number:ElectricCurrent | L2 Current [EXTENDED_THREE_PHASE] |
| `l3-current` | 36057 uint16 | Number:ElectricCurrent | L3 Current [EXTENDED_THREE_PHASE] |

### Battery (`battery`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `errors` | calculated | String | BMS Errors |
| `warnings` | calculated | String | BMS Warnings |
| `voltage` | 35180 uint16 | Number:ElectricPotential | Battery Voltage |
| `current` | 35181 int16 | Number:ElectricCurrent | Battery Current |
| `power` | 35182 int32 | Number:Power | Battery Power |
| `mode` | 35184 uint16 | Number | Battery Mode |
| `bms-status` | 37002 uint16 | Number | BMS Status |
| `temperature` | 37003 int16 | Number:Temperature | Battery Temperature |
| `charge-current-limit` | 37004 uint16 | Number:ElectricCurrent | Charge Current Limit |
| `discharge-current-limit` | 37005 uint16 | Number:ElectricCurrent | Discharge Current Limit |
| `error-code-low` | 37006 uint16 | Number | BMS Error Code L |
| `soc` | 37007 uint16 | Number:Dimensionless | State of Charge |
| `soh` | 37008 uint16 | Number:Dimensionless | State of Health |
| `modules` | 37009 uint16 | Number | Battery Modules |
| `warning-code-low` | 37010 uint16 | Number | BMS Warning Code L |
| `error-code-high` | 37012 uint16 | Number | BMS Error Code H |
| `warning-code-high` | 37013 uint16 | Number | BMS Warning Code H |
| `max-cell-temperature` | 37020 int16 | Number:Temperature | Max Cell Temperature |
| `min-cell-temperature` | 37021 int16 | Number:Temperature | Min Cell Temperature |
| `max-cell-voltage` | 37022 uint16 | Number:ElectricPotential | Max Cell Voltage |
| `min-cell-voltage` | 37023 uint16 | Number:ElectricPotential | Min Cell Voltage |

### Battery 2 (`battery2`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `voltage` | 35262 uint16 | Number:ElectricPotential | Battery 2 Voltage [BATTERY2] |
| `current` | 35263 int16 | Number:ElectricCurrent | Battery 2 Current [BATTERY2] |
| `power` | 35264 int32 | Number:Power | Battery 2 Power [BATTERY2] |
| `mode` | 35266 uint16 | Number | Battery 2 Mode [BATTERY2] |
| `bms-status` | 39000 uint16 | Number | Battery 2 BMS Status [BATTERY2] |
| `temperature` | 39001 int16 | Number:Temperature | Battery 2 Temperature [BATTERY2] |
| `soc` | 39005 uint16 | Number:Dimensionless | Battery 2 State of Charge [BATTERY2] |
| `soh` | 39006 uint16 | Number:Dimensionless | Battery 2 State of Health [BATTERY2] |

### Energy (`energy`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `pv-total` | 35191 uint32 | Number:Energy | PV Generation Total |
| `pv-today` | 35193 uint32 | Number:Energy | PV Generation Today |
| `export-total` | 35195 uint32 | Number:Energy | Grid Export Total |
| `operating-hours` | 35197 uint32 | Number:Time | Operating Hours |
| `export-today` | 35199 uint16 | Number:Energy | Grid Export Today |
| `import-total` | 35200 uint32 | Number:Energy | Grid Import Total |
| `import-today` | 35202 uint16 | Number:Energy | Grid Import Today |
| `load-total` | 35203 uint32 | Number:Energy | Load Total |
| `load-today` | 35205 uint16 | Number:Energy | Load Today |
| `battery-charge-total` | 35206 uint32 | Number:Energy | Battery Charge Total |
| `battery-charge-today` | 35208 uint16 | Number:Energy | Battery Charge Today |
| `battery-discharge-total` | 35209 uint32 | Number:Energy | Battery Discharge Total |
| `battery-discharge-today` | 35211 uint16 | Number:Energy | Battery Discharge Today |

### Settings (`settings`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `battery-capacity` | 45350 uint16 | Number | Battery Capacity (Ah) |
| `battery-charge-voltage` | 45352 uint16 | Number:ElectricPotential | Battery Max Charge Voltage |
| `battery-charge-current` | 45353 uint16 | Number:ElectricCurrent | Battery Max Charge Current |
| `battery-discharge-voltage` | 45354 uint16 | Number:ElectricPotential | Battery Min Discharge Voltage |
| `battery-discharge-current` | 45355 uint16 | Number:ElectricCurrent | Battery Max Discharge Current |
| `battery-offline-min-soc` | 45358 uint16 | Number:Dimensionless | Min SOC (Off-Grid) |
| `power-factor` | 45482 uint16 | Number | Fixed Power Factor |
| `remote-timeout-enabled` | 47117 uint16 | Number | Remote Control Timeout Enabled |
| `remote-timeout` | 47118 uint16 | Number | Remote Control Timeout (min) |
| `soc-protection` | 47500 uint16 | Number | Battery SOC Protection |
| `export-limit-enabled` | 47509 uint16 | Number | Grid Export Limit Enabled |

### Control (`control`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `battery-dod` | 45356 uint16 | Number:Dimensionless | Depth of Discharge (On-Grid) (writable) |
| `operation-mode` | 47000 uint16 | Number | Operation Mode (writable) |
| `meter-target-power-offset` | 47120 int16 | Number:Power | Meter Target Power Offset (writable) |
| `export-limit` | 47510 int16 | Number:Power | Grid Export Limit (writable) |
| `ems-mode` | 47511 uint16 | Number | EMS Mode (writable) |
| `ems-power-set` | 47512 uint16 | Number:Power | EMS Power Set (writable) |

### Compatibility (Raw Values) (`compat`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `battery-power` | 35182 int32 | Number | Batterieladeleistung |
| `battery-mode` | 35184 uint16 | Number | Batterielademodus |
| `work-mode` | 35187 uint16 | Number | Systemstatus |
| `pv-today` | 35193 uint32 | Number | PV Tagesproduktion |
| `battery-charge-today` | 35208 uint16 | Number | Batterieladung Day |
| `battery-discharge-today` | 35211 uint16 | Number | BatterieEntladung Day |
| `pv-power` | 35301 uint32 | Number | Erzeugungsleistung |
| `meter-total-power` | 36025 int32 | Number | Netzeinspeisung |
| `bms-status` | 37002 uint16 | Number | Batterie Status |
| `bms-charge-limit` | 37004 uint16 | Number | Batterieladelimit |
| `bms-discharge-limit` | 37005 uint16 | Number | Batterieentladelimit |
| `battery-soc` | 37007 uint16 | Number | Batterie State of Charge |
| `battery-soh` | 37008 uint16 | Number | Batterie State of Health |
| `meter-target-power-offset` | 47120 int16 | Number | BezugEinspeisungAbgleich (writable) |
| `ems-mode` | 47511 uint16 | Number | Lademodus Batterie (writable) |
| `ems-power-set` | 47512 uint16 | Number | batteryEMSPowerSet (writable) |

## DT Grid Inverters (experimental)

> [!IMPORTANT]
> **Alpha, untested on real hardware.** The DT thing types are a port of `goodwe/dt.py` of the goodwe library and have
> only been checked against a simulated inverter. Feedback from owners of these inverters is very welcome, ideally with
> a TRACE log (`log:set TRACE io.github.larsenlocke.binding.modbus.goodwe`).

The thing types `goodwe-dt-inverter` (Modbus bridge) and `goodwe-dt-inverter-udp` (UDP) read GoodWe grid inverters
without battery of the DT family: the DT, MS, D-NS and XS series (e.g. GW3600D-NS, GW5000-MS, GW10K-DT).
They are **read-only**: nothing is ever written to the inverter, there are no write settings and no rule actions.
They are independent of the ET thing types; an ET inverter is not affected by them.

- At startup the binding reads the device information (registers 30001-30040) and checks the serial number against
  the DT model tags of the goodwe library. Other models go OFFLINE unless `allowUnknownModel` is set.
- Every poll cycle reads the running data (30100-30172) and the meter data (30195-30209). Inverters without meter data
  refuse that block; it is then not read for an hour and the `meter` channels stay `UNDEF`.
- Single phase models (D-NS, XS, MS, ...) leave the L2/L3 channels `UNDEF`; PV3/PV4 are only read on 3/4 MPPT models.
- The UDP thing uses unit id 127 (0x7F) by default, as the goodwe library does for DT inverters.
- Grid inverters and their WiFi module switch off at night, so the thing goes OFFLINE after sunset and comes back in
  the morning. Discovery does not find DT inverters yet; add the thing manually.

```java
Thing modbus:goodwe-dt-inverter-udp:roof "GoodWe GW3600D-NS" [ hostname="192.168.1.60" ]
```

### DT Channels

#### Overview (`overview`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `house-consumption` | calculated | Number:Power | House Consumption |
| `derating` | calculated | String | Derating Mode |
| `last-seen` | calculated | DateTime | Last Seen |
| `inverter-time` | 30100-30102 | DateTime | Inverter Time |
| `work-mode` | 30129 uint16 | Number | Work Mode |
| `error-codes` | 30130 uint32 | Number | Error Codes |
| `warning-code` | 30132 uint16 | Number | Warning Code |
| `temperature` | 30141 int16 | Number:Temperature | Inverter Temperature |
| `heatsink-temperature` | 30142 int16 | Number:Temperature | Heatsink Temperature |
| `safety-country` | 30149 uint16 | Number | Safety Country Code |
| `bus-voltage` | 30163 uint16 | Number:ElectricPotential | Bus Voltage |
| `nbus-voltage` | 30164 uint16 | Number:ElectricPotential | NBus Voltage |
| `derating-code` | 30165 uint32 | Number | Derating Mode Code |
| `rssi` | 30172 uint16 | Number | RSSI |

#### PV Strings (`pv`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `pv1-power` | calculated | Number:Power | PV1 Power |
| `pv2-power` | calculated | Number:Power | PV2 Power |
| `pv3-power` | calculated | Number:Power | PV3 Power [PV3] |
| `pv4-power` | calculated | Number:Power | PV4 Power [PV4] |
| `total-power` | calculated | Number:Power | PV Strings Total |
| `pv1-voltage` | 30103 uint16 | Number:ElectricPotential | PV1 Voltage |
| `pv1-current` | 30104 uint16 | Number:ElectricCurrent | PV1 Current |
| `pv2-voltage` | 30105 uint16 | Number:ElectricPotential | PV2 Voltage |
| `pv2-current` | 30106 uint16 | Number:ElectricCurrent | PV2 Current |
| `pv3-voltage` | 30107 uint16 | Number:ElectricPotential | PV3 Voltage [PV3] |
| `pv3-current` | 30108 uint16 | Number:ElectricCurrent | PV3 Current [PV3] |
| `pv4-voltage` | 30109 uint16 | Number:ElectricPotential | PV4 Voltage [PV4] |
| `pv4-current` | 30110 uint16 | Number:ElectricCurrent | PV4 Current [PV4] |
| `input-power` | 30137 int16 | Number:Power | Total Input Power |

#### Inverter AC Output (`grid`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `l1-power` | calculated | Number:Power | L1 Power |
| `l2-power` | calculated | Number:Power | L2 Power [THREE_PHASE] |
| `l3-power` | calculated | Number:Power | L3 Power [THREE_PHASE] |
| `l1-l2-voltage` | 30115 uint16 | Number:ElectricPotential | L1-L2 Voltage [THREE_PHASE] |
| `l2-l3-voltage` | 30116 uint16 | Number:ElectricPotential | L2-L3 Voltage [THREE_PHASE] |
| `l3-l1-voltage` | 30117 uint16 | Number:ElectricPotential | L3-L1 Voltage [THREE_PHASE] |
| `l1-voltage` | 30118 uint16 | Number:ElectricPotential | L1 Voltage |
| `l2-voltage` | 30119 uint16 | Number:ElectricPotential | L2 Voltage [THREE_PHASE] |
| `l3-voltage` | 30120 uint16 | Number:ElectricPotential | L3 Voltage [THREE_PHASE] |
| `l1-current` | 30121 uint16 | Number:ElectricCurrent | L1 Current |
| `l2-current` | 30122 uint16 | Number:ElectricCurrent | L2 Current [THREE_PHASE] |
| `l3-current` | 30123 uint16 | Number:ElectricCurrent | L3 Current [THREE_PHASE] |
| `l1-frequency` | 30124 int16 | Number:Frequency | L1 Frequency |
| `l2-frequency` | 30125 int16 | Number:Frequency | L2 Frequency [THREE_PHASE] |
| `l3-frequency` | 30126 int16 | Number:Frequency | L3 Frequency [THREE_PHASE] |
| `power` | 30127 uint32 | Number:Power | Output Power |
| `apparent-power` | 30133 int32 | Number:Power | Apparent Power |
| `reactive-power` | 30135 int32 | Number:Power | Reactive Power |
| `power-factor` | 30139 int16 | Number | Power Factor |

#### Smart Meter (`meter`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `power` | 30195 int32 | Number:Power | Meter Active Power |
| `export-total` | 30197 uint32 | Number:Energy | Meter Export Total |
| `import-total` | 30199 uint32 | Number:Energy | Meter Import Total |
| `communication` | 30209 uint16 | Number | Meter Communication |

#### Energy (`energy`)

| Channel | Register | Type | Description |
|---|---|---|---|
| `pv-today` | 30144 uint16 | Number:Energy | PV Generation Today |
| `pv-total` | 30145 uint32 | Number:Energy | PV Generation Total |
| `hours-total` | 30147 uint32 | Number:Time | Operating Hours |

## Full Example

### `goodwe.things`

```java
Bridge modbus:tcp:GoodWe "GoodWe Modbus TCP" [ host="192.168.1.50", port=502, id=247 ] {
    Thing goodwe-et-inverter inverter "GoodWe Inverter" [ pollInterval=20000, writeAccess=false ]
}

// or, without the Modbus bridge:
Thing modbus:goodwe-et-inverter-udp:inverter "GoodWe Inverter" [ hostname="192.168.1.50", writeAccess=false ]
```

### `goodwe.items`

```java
Number:Power         GoodWe_PV_Power    "PV Power [%.0f W]"          { channel="modbus:goodwe-et-inverter:GoodWe:inverter:overview#pv-power" }
Number:Power         GoodWe_House_Power "House Consumption [%.0f W]" { channel="modbus:goodwe-et-inverter:GoodWe:inverter:overview#house-consumption" }
Number:Power         GoodWe_Grid_Power  "Grid Power [%.0f W]"        { channel="modbus:goodwe-et-inverter:GoodWe:inverter:meter#power" }
Number:Dimensionless GoodWe_Battery_SOC "Battery [%.0f %%]"          { channel="modbus:goodwe-et-inverter:GoodWe:inverter:battery#soc" }
Number               GoodWe_EMS_Mode    "EMS Mode"                   { channel="modbus:goodwe-et-inverter:GoodWe:inverter:control#ems-mode" }
DateTime             GoodWe_Last_Seen   "Last Seen [%1$tH:%1$tM]"    { channel="modbus:goodwe-et-inverter:GoodWe:inverter:overview#last-seen" }
```

## Notes

- **Sign conventions** (goodwe library): battery power positive = discharging; grid/meter power positive = export.
- **Power factor of the meter (36013)** is scaled by 1/1000 like the goodwe library; GoodWe's protocol map says 1/100.
- Values the protocol map defines as 32 bit (phase, inverter, active, backup and load power) are read as 32 bit,
  while the goodwe library reads only their lower 16 bits.

## Building

```bash
mvn -B clean verify
```

The jar is written to `target/`, named `<artifactId>-<version>.jar`. `thing-types.xml` and the German translation are
generated from the Java register map: after changing `GoodWeRegister`, `GoodWeDerivedChannel`, `GoodWeChannelGroup`
or `GoodWeChannelType`, run `ThingTypesGenerator` (in `src/test`) from the project root and then
`mvn spotless:apply`. A unit test fails while the generated files are out of date. The English `goodwe.properties` is
generated with openHAB's i18n tool; the Javadoc of `ThingTypesGenerator` describes how.

`mvn verify` also runs the checks openHAB applies to its official add-ons: Spotless for the code style (`mvn
spotless:apply` fixes it) and the static code analysis (Checkstyle, PMD, SpotBugs), whose report ends up in
`target/code-analysis/report.html`. `sat/` holds the rule parameters and general suppressions of openhab-addons.

## License

EPL-2.0, see [LICENSE](LICENSE). Third-party notices, including the MIT license of the goodwe library, are in
[NOTICE](NOTICE).

This is an independent add-on, not part of the official openHAB distribution, and not affiliated with, authorized or endorsed by GoodWe; "GoodWe" is a name of its respective owner.

Most of the code, the tests and the documentation were written with the help of an AI coding assistant (Claude by Anthropic). The maintainer reviews the changes and tests every release on real hardware before publishing it.
