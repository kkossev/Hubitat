# Consolidated TODO — Zigbee TRV folder

Cross-checked against open GitHub issues in `kkossev/Hubitat` on 2026-08-04. This file tracks
forum/GitHub-issue-derived device-support requests and user reports — **not** the same as
`BUGS.md` in this folder, which is a separate static code-review bug work-list; keep both, they
cover different material. This folder holds multiple drivers (Fibaro TRV FGT-001, Namron Zigbee
Thermostat, Sonoff Zigbee TRV, Tuya Zigbee Thermostat, Zigbee TRVs and Thermostats (Misc)) — see
`AGENTS.md` for the layout. Items below are scoped to the specific driver named in each entry.

The Tuya thermostat forum topic 128916 was fully reviewed through post 178 on 2026-08-15.

Status legend:

- `OPEN` — requested or reported and not implemented/resolved.
- `NEEDS_EVIDENCE` — requires a textual fingerprint, logs, or hardware confirmation.
- `RESOLVED` — implemented or confirmed working later in the topic.

## 1. `[ ]` `OPEN` — Tuya Zigbee Thermostat: temperature formatting

GitHub issue: https://github.com/kkossev/Hubitat/issues/132. Forum thread:
https://community.hubitat.com/t/release-tuya-zigbee-thermostats-and-trvs-driver/128916/160.

Driver: `Tuya Zigbee Thermostat.groovy` (source) / `Tuya_Zigbee_Thermostat_lib_included.groovy`
(amalgam), both via `thermostatLib`.

Known data: temperature values already go through a rounding/formatting step (thermostatLib,
`.setScale(1, BigDecimal.ROUND_HALF_UP)` before `sendEvent`) — cannot confirm from the code alone
whether this already addresses the reporter's specific complaint, or whether it's about a different
formatting aspect (e.g. decimal-place count, unit suffix, or a specific attribute not going through
that path). Needs the actual forum post content re-checked against current driver behavior on a
live device before deciding if this is still open.

## 2. `[ ]` `NEEDS_EVIDENCE` — MOES ZHT-S03 battery and power source

Forum thread: https://community.hubitat.com/t/-/128916/170.

Driver: `Tuya Zigbee Thermostat.groovy`, profile `MOES_ZHT_S03_THERMOSTAT`.

The newly added profile's hysteresis behavior was confirmed working, but the reporter said battery
never reports and Hubitat still shows `powerSource` as `ac`. Obtain a complete debug capture after a
fresh battery insertion/check-in and verify the device's actual battery DP before changing the
profile. **VERIFY ON DEVICE** — do not infer a DP from another TS0601 thermostat family.

## 3. `[ ]` `NEEDS_EVIDENCE` — ENGO EONE-BATW support

Forum thread: https://community.hubitat.com/t/-/128916/171.

The public thread does not contain enough fingerprint/DP evidence to add a safe profile. Request
the textual manufacturer/model data, Tuya DP debug logs for every control, and the modified driver
profile discussed later in the thread.

## 4. `[ ]` `NEEDS_EVIDENCE` — `_TZE204_cvub6xbb` Vancoo/Beok thermostat profile

Forum thread: https://community.hubitat.com/t/-/128916/175.

The device pairs against a nearby profile but exposes mismatched behavior. Capture its complete
fingerprint and DP traffic for mode, setpoint, local temperature, operating state, and preferences;
create a separate profile if its DP semantics differ. **VERIFY ON DEVICE**.

## 5. `[ ]` `OPEN` — Tuya Zigbee Thermostat: TV02-Zigbee family (BSEED / Moes TV01-ZB `_TZE200_e9ba97vf`)

Source: user report, 2026-12 (no public forum post located). Device: TS0601 `_TZE200_e9ba97vf`,
branded BSEED Melody / Zonnsmart TV01-ZG, on driver 3.6.1. No profile matched; with `Tuya_TRV602Z`
forced, `heatingSetpoint` stayed 0.0 °C and the setpoint arrived as `NOT PROCESSED Tuya cmd: dp=16`
with values 50/55/60 at a display of 5.0–6.0 °C (dp16 = setpoint, scale 10).

Reference: zigbee-herdsman-converters `TV02-Zigbee` (`src/devices/tuya.ts` at commit `fd62d6d7`, 15
manufacturer IDs); ZHA quirk `ZonnsmartTV01_ZG` agrees on the DP numbers.

Driver: `Tuya Zigbee Thermostat.groovy`, new profile `TUYA_TV02_TRV` (3.7.0, dev branch; bundle
regenerated 2026-12-21). Mapped: dp2 preset → `thermostatMode` (0 auto, 1 heat, 2/3 holiday), dp8
`windowOpenDetection`, dp10 `antiFreeze` (read-only), dp16 `heatingSetpoint` (/10), dp24 `temperature`
(/10), dp27 `calibrationTemp` (/10, ±5), dp40 `childLock`, dp104 `comfortTemp` and dp105 `ecoTemp`
(read-only), dp107 heating stop → `systemMode` (inverted: 1 = off). Only `_TZE200_e9ba97vf` has a
tester; the other 14 fingerprints are *Implemented unverified*.

Deferred until device logs are available: dp35 battery low (Z2M `trueFalse0` vs ZHA value type — check
the DP type byte), dp45 error status, dp101 boost countdown, dp102 open-window temperature, dp32
holiday temperature, dp31 working day, dp46 holiday start/stop, dp106–114 schedules, dp115 online;
writable comfort/eco temperatures. The device has no valve-position or operating-state DP.

Verification: profile auto-selected on pairing or via the Device Profile preference; valve knob
changes report the matching `heatingSetpoint` with no dp16 NOT PROCESSED line; `setHeatingSetpoint(21.5)`
reaches the display; `temperature` is plausible; `off` shows HS on the valve with `systemMode` off,
`heat`/`auto` select manual/schedule (whether the device also accepts dp107 = false is
**VERIFY ON DEVICE**); child lock, window detection and ±1.0 calibration round-trip.
