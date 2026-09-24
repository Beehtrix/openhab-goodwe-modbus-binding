# GoodWe Modbus Binding

openHAB Modbus sub-binding for GoodWe **ET / EH / BT / BH** series hybrid inverters.

Like the other inverter bindings in the Modbus family (Sungrow, SunSpec, E3DC, ...), it does not open its own
connection. It is a thing that sits under an existing `modbus:tcp` (or `modbus:serial`) bridge of the openHAB
**Modbus binding**, which therefore has to be installed.

Instead of one `poller` bridge plus one `data` thing per value, a single `goodwe-et-inverter` thing reads all values
with scaling and units applied (V, A, W, kWh, °C, %).

The register map, value types and scaling follow the
[goodwe Python library](https://github.com/marcelblijleven/goodwe) (`goodwe/et.py`).

## Installation

1. Install the Modbus binding in openHAB (Add-ons → Bindings → Modbus).
2. Copy `org.openhab.binding.modbus.goodwe-*.jar` into the `addons/` folder of openHAB.

## Configuration

| Parameter      | Default | Description                                   |
|----------------|---------|-----------------------------------------------|
| `pollInterval` | 10000   | Time between polls in ms                      |
| `maxTries`     | 3       | Attempts per read/write before it counts as failed |

### Example `.things`

```java
Bridge modbus:tcp:GoodWe "GoodWe Modbus TCP" [ host="192.168.1.108", port=502, id=247, connectMaxTries=5 ] {
    Thing goodwe-et-inverter inverter "GoodWe Inverter" [ pollInterval=20000 ]
}
```

### Example `.items`

```java
Number:Power       PV_Erzeugung        "PV Leistung [%.0f W]"             { channel="modbus:goodwe-et-inverter:GoodWe:inverter:overview#pv-power" }
Number:Power       Netzeinspeisung     "Netz [%.0f W]"                    { channel="modbus:goodwe-et-inverter:GoodWe:inverter:meter#total-power" }
Number:Power       Batterieleistung    "Batterie [%.0f W]"                { channel="modbus:goodwe-et-inverter:GoodWe:inverter:battery#power" }
Number:Dimensionless Batterie_SOC      "Batterie SOC [%.0f %%]"           { channel="modbus:goodwe-et-inverter:GoodWe:inverter:battery#soc" }
Number:Energy      PV_Tagesproduktion  "PV heute [%.1f kWh]"              { channel="modbus:goodwe-et-inverter:GoodWe:inverter:energy#pv-today" }
Number             EMS_Modus           "EMS Modus"                        { channel="modbus:goodwe-et-inverter:GoodWe:inverter:control#ems-mode" }
Number:Power       EMS_Leistung        "EMS Leistung [%.0f W]"            { channel="modbus:goodwe-et-inverter:GoodWe:inverter:control#ems-power-limit" }
```

## Channels

Addresses are the raw register addresses (the same numbers used as `readStart` in a plain Modbus `data` thing).

| Channel | Register | Type | Description |
|---|---|---|---|
| `overview#pv-power` | 35301 | Number:Power | Total PV power |
| `overview#inverter-power` | 35138 | Number:Power | Total inverter power |
| `overview#active-power` | 35140 | Number:Power | Active power at the inverter's grid port |
| `overview#load-power` | 35172 | Number:Power | House consumption |
| `overview#backup-load-power` | 35170 | Number:Power | Load on the backup port |
| `overview#work-mode` | 35187 | Number | 0 Wait, 1 On-Grid, 2 Off-Grid, 3 Fault, 4 Flash, 5 Check |
| `overview#grid-mode` | 35136 | Number | 0 not connected, 1 connected, 2 fault |
| `overview#temperature-air` / `temperature-radiator` | 35174 / 35176 | Number:Temperature | Inverter temperatures |
| `overview#warning-code` / `error-codes` | 35185 / 35189 | Number | Raw warning code / error bitmap |
| `pv#pv1..4-voltage/-current/-power` | 35103–35118 | V / A / W | Per PV string |
| `grid#l1..3-voltage/-current/-frequency/-power` | 35121–35135 | V / A / Hz / W | Inverter AC output per phase |
| `meter#total-power` | 36025 | Number:Power | Grid power at the smart meter, positive = export |
| `meter#l1..3-power` | 36019–36024 | Number:Power | Grid power per phase |
| `meter#frequency` / `power-factor` | 36014 / 36013 | Hz / Number | |
| `battery#soc` / `soh` | 37007 / 37008 | Number:Dimensionless | State of charge / health (BMS) |
| `battery#power` | 35182 | Number:Power | Positive = discharging, negative = charging |
| `battery#voltage` / `current` | 35180 / 35181 | V / A | |
| `battery#mode` | 35184 | Number | 0 none, 1 standby, 2 discharging, 3 charging, 4/5 waiting |
| `battery#temperature` | 37003 | Number:Temperature | BMS temperature |
| `battery#bms-status` | 37002 | Number | Raw BMS status |
| `battery#charge-current-limit` / `discharge-current-limit` | 37004 / 37005 | Number:ElectricCurrent | BMS limits |
| `energy#pv-today` / `pv-total` | 35193 / 35191 | Number:Energy | PV generation |
| `energy#export-today` / `export-total` | 35199 / 35195 | Number:Energy | Grid export |
| `energy#import-today` / `import-total` | 35202 / 35200 | Number:Energy | Grid import |
| `energy#load-today` / `load-total` | 35205 / 35203 | Number:Energy | House consumption |
| `energy#battery-charge-today` / `-total` | 35208 / 35206 | Number:Energy | |
| `energy#battery-discharge-today` / `-total` | 35211 / 35209 | Number:Energy | |
| `energy#operating-hours` | 35197 | Number:Time | |
| `control#ems-mode` | 47511 | Number (writable) | 1 Auto, 2 Charge PV, 3 Discharge PV, 4 Import AC, 5 Export AC, 6 Conserve, 7 Off-Grid, 8 Battery Standby, 9 Buy Power, 10 Sell Power, 11 Charge Battery, 12 Discharge Battery |
| `control#ems-power-limit` | 47512 | Number:Power (writable) | Power for the selected EMS mode |
| `control#meter-target-power-offset` | 47120 | Number:Power (writable) | Offset of the grid power the inverter regulates to |

The thing also shows serial number, model, rated power and firmware versions as properties (registers 35000–35032).

## Behaviour

- Registers are read in a few blocks (inverter data, extended PV data, smart meter, BMS, control). If the inverter
  refuses one block, for example because there is no smart meter or battery, a warning is logged once, that block's
  channels become `UNDEF` and everything else keeps working.
- If the connection itself fails, the thing goes `OFFLINE` and comes back `ONLINE` with the next successful read.
- After a write, the affected register block is read again right away, so the channel shows the value the inverter
  actually accepted.

## Build

```
mvn clean install
```

The jar is written to `target/` with a build timestamp in its name. Before copying a new build, delete older
`org.openhab.binding.modbus.goodwe*.jar` files from `addons/`. Otherwise both versions load at once.
