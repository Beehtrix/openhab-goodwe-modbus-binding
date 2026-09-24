# GoodWe Modbus Binding

openHAB Modbus sub-binding for GoodWe **ET** series hybrid inverters.

Like the other inverter bindings in the Modbus family (Sungrow, SunSpec, E3DC, ...), it does not open its own
connection. It is a thing under an existing `modbus:tcp` (or `modbus:serial`) bridge of the openHAB **Modbus
binding**, which therefore has to be installed.

One `goodwe-et-inverter` thing replaces the `poller` bridges and `data` things. The pollers are internal: they are
no longer visible as things.

## Two kinds of channels

- **Raw channels** carry the registers of the original hand-written configuration (`PV.things`). They use the same
  address, the same `readValueType` / `writeValueType` and the same poller range, and deliver the plain number
  exactly like a Modbus `data` thing, without scaling or unit. Existing items and rules can be linked to them
  unchanged. Example: `energy#pv-today` still delivers `123` for 12.3 kWh.
- **Additional channels** carry further registers from the
  [goodwe Python library](https://github.com/marcelblijleven/goodwe) (`goodwe/et.py`). They are scaled and have units
  (V, A, W, kWh, °C).

## Polling

Registers are read in blocks, one Modbus request each (maximum 125 registers per request, a Modbus protocol limit):

| Block | Registers | Content |
|---|---|---|
| 35182–35302 | 121 | as in `PV.things`: battery power/mode, work mode, energy counters, PV power |
| 36025–36026 | 2 | as in `PV.things`: grid power (meter) |
| 37002–37013 | 12 | as in `PV.things`: BMS status, limits, SOC, SOH |
| 47120–47127 | 8 | as in `PV.things`: meter target power offset |
| 47511–47526 | 16 | as in `PV.things`: EMS mode, EMS power |
| 35103–35181 | 79 | additional: PV strings, AC output, load, temperatures, battery voltage/current |
| 36013–36024 | 12 | additional: meter per phase, frequency, power factor |

Each poll cycle sends all requests back to back. The channels are updated only once every answer of the cycle has
arrived, so all values come from the same cycle (a few hundred milliseconds apart) and a rule never sees a mix of
old and new values.

If the inverter refuses a block, a warning is logged once and that block's channels become `UNDEF`. The other blocks
keep working. The five blocks from `PV.things` are unchanged, so the additional blocks cannot break them.

## Configuration

| Parameter      | Default | Description                                         |
|----------------|---------|-----------------------------------------------------|
| `pollInterval` | 20000   | Time between poll cycles in ms                      |
| `maxTries`     | 3       | Attempts per read/write before it counts as failed  |

```java
Bridge modbus:tcp:GoodWe "GoodWe Modbus TCP" [ host="192.168.1.108", port=502, id=247, connectMaxTries=5 ] {
    Thing goodwe-et-inverter inverter "GoodWe Inverter" [ pollInterval=20000 ]
}
```

## Mapping from `PV.things` (raw channels)

Channel UID prefix: `modbus:goodwe-et-inverter:GoodWe:inverter:`

| PV.things data thing | Register | Type | Channel |
|---|---|---|---|
| Batterieladeleistung | 35182 | int32 | `battery#power` |
| BatterieModus (commented out) | 35184 | uint16 | `battery#mode` |
| GoodWeSystemStatus (commented out) | 35187 | uint16 | `overview#work-mode` |
| GoodWePVTagesproduktion | 35193 | uint32 | `energy#pv-today` |
| GoodWeBatterieladungDay | 35208 | uint16 | `energy#battery-charge-today` |
| GoodWeBatterieEntladungDay | 35211 | uint16 | `energy#battery-discharge-today` |
| GoodWeErzeugung | 35301 | uint32 | `overview#pv-power` |
| Netzeinspeisung | 36025 | int32 | `meter#total-power` |
| batteryStatus (commented out) | 37002 | uint16 | `battery#bms-status` |
| batteryChargeLimit (commented out) | 37004 | uint16 | `battery#charge-limit` |
| batteryDischargeLimit (commented out) | 37005 | uint16 | `battery#discharge-limit` |
| batterySOC | 37007 | uint16 | `battery#soc` |
| batterySOH (commented out) | 37008 | uint16 | `battery#soh` |
| Goodwe_BezugEinspeisungAbgleich | 47120 | int16, write int16 | `control#meter-target-power-offset` |
| batteryEMSPowerMode | 47511 | uint16, write int16 | `control#ems-mode` |
| batteryEMSPowerSet | 47512 | uint16, write int16 | `control#ems-power-set` |

Writes use function code 06 (single register), like a `data` thing with one register.

## Additional channels

| Channel | Register | Unit |
|---|---|---|
| `pv#pv1..4-voltage` / `-current` / `-power` | 35103–35118 | V / A / W |
| `grid#l1..3-voltage` / `-current` / `-frequency` / `-power` | 35121–35135 | V / A / Hz / W |
| `overview#grid-mode` | 35136 | 0 not connected, 1 connected, 2 fault |
| `overview#inverter-power` / `active-power` | 35138 / 35140 | W |
| `overview#backup-load-power` / `load-power` | 35170 / 35172 | W |
| `overview#temperature-air` / `temperature-radiator` | 35174 / 35176 | °C |
| `overview#warning-code` / `error-codes` | 35185 / 35189 | raw codes |
| `battery#voltage` / `current` | 35180 / 35181 | V / A |
| `battery#temperature` | 37003 | °C |
| `energy#pv-total`, `export-today/-total`, `import-today/-total`, `load-today/-total`, `battery-charge-total`, `battery-discharge-total` | 35191–35209 | kWh |
| `energy#operating-hours` | 35197 | h |
| `meter#l1..3-power` | 36019–36024 | W |
| `meter#frequency` / `power-factor` | 36014 / 36013 | Hz / – |

The thing also shows serial number, model, rated power and firmware versions as properties. They are read once at
startup from registers 35000–35032.

## Build

```
mvn clean install
```

The jar is written to `target/` with a build timestamp in its name. Before copying a new build, delete older
`org.openhab.binding.modbus.goodwe*.jar` files from `addons/`. Otherwise both versions load at once.
