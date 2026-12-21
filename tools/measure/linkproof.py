#!/usr/bin/env python3
"""Evaluation of the proofs for the emulated LAN link (TASK-168, DEC-198, F4 of the Codex review of TASK-134).

tools/measure/lan.sh shapes the traffic of the application port with tc netem. Whether the shaping works, in which direction,
at which bandwidth and whether it spares everything else is decided here from numbers that tools/measure/browser-check.sh
measures with curl and reads from the counters of the queue disciplines. The module has only pure functions and a small
command line: the JSON of the measurements comes on standard input, the checks go to standard output as JSON, and the exit
status is 1 when one check fails.

Facts the limits rest on (emulation on one machine, no loss, no jitter):
- The time to the first byte of a new connection holds two exchanges (handshake, request and answer). A delay in one
  direction is paid twice, so it adds 2 * d; a delay in both directions adds 4 * d.
- A port that is not shaped must not change: its time stays within max(1 ms, a quarter of d).
- A transfer of a large file over the shaped port may not exceed the rate (15 percent for the headers and the rounding of
  the measurement) and must reach at least 40 percent of it; the same file over a port that is not shaped is at least twice as fast.
- The packet counters of the delayed band must grow on exactly the ends that are meant to be shaped.
"""

import json
import sys

DIRECTIONS = ("both", "in", "out")
SINGLE_DIRECTION_RANGE = (1.4, 3.0)
BOTH_DIRECTIONS_RANGE = (3.0, 6.0)
CONTROL_SLACK_MS = 1.0
CONTROL_SLACK_SHARE = 0.25
RATE_CEILING = 1.15
RATE_FLOOR = 0.4
CONTROL_RATE_FACTOR = 2.0

REQUIRED = ("direction", "delay_ms", "rate_mbit", "base_ms", "shaped_ms", "control_base_ms", "control_shaped_ms",
            "counters_before", "counters_after", "shaped_mbit", "control_mbit")


def check(name, ok, detail):
    return {"name": name, "ok": bool(ok), "detail": detail}


def finite(value):
    return isinstance(value, (int, float)) and not isinstance(value, bool) and value == value and abs(value) != float("inf")


def parse_counters(text):
    """'host=12 inside=3' gives (12, 3); everything else raises ValueError."""
    parts = dict(item.split("=", 1) for item in str(text).split())
    if set(parts) != {"host", "inside"}:
        raise ValueError(f"counters need host and inside: {text!r}")
    values = {key: int(value) for key, value in parts.items()}
    if min(values.values()) < 0:
        raise ValueError(f"negative counter: {text!r}")
    return values["host"], values["inside"]


def evaluate(measured):
    """Returns the list of checks; every check carries name, ok and a detail with the numbers."""
    for key in REQUIRED:
        if key not in measured:
            raise ValueError(f"missing measurement: {key}")
    direction = measured["direction"]
    if direction not in DIRECTIONS:
        raise ValueError(f"unknown direction: {direction!r}")
    for key in REQUIRED[1:]:
        if key in ("counters_before", "counters_after"):
            continue
        if not finite(measured[key]) or measured[key] < 0:
            raise ValueError(f"not a finite number: {key}={measured[key]!r}")
    delay = float(measured["delay_ms"])
    rate = float(measured["rate_mbit"])
    if delay <= 0 or rate <= 0:
        raise ValueError("delay and rate must be positive")
    before = parse_counters(measured["counters_before"])
    after = parse_counters(measured["counters_after"])
    checks = []

    added = measured["shaped_ms"] - measured["base_ms"]
    low, high = BOTH_DIRECTIONS_RANGE if direction == "both" else SINGLE_DIRECTION_RANGE
    checks.append(check(
        "delay of the shaped port",
        low * delay <= added <= high * delay,
        f"{direction}: {added:.2f} ms more than without shaping, expected between {low * delay:.2f} and {high * delay:.2f} ms "
        f"({measured['base_ms']:.2f} before, {measured['shaped_ms']:.2f} after)"))

    control_change = abs(measured["control_shaped_ms"] - measured["control_base_ms"])
    allowed = max(CONTROL_SLACK_MS, CONTROL_SLACK_SHARE * delay)
    checks.append(check(
        "isolation of the control port",
        control_change <= allowed,
        f"{control_change:.2f} ms change at the port that is not shaped, at most {allowed:.2f} ms"))

    host_gain, inside_gain = after[0] - before[0], after[1] - before[1]
    want_host = direction in ("both", "in")
    want_inside = direction in ("both", "out")
    checks.append(check(
        "packets at the host end",
        host_gain > 0 if want_host else host_gain == 0,
        f"{host_gain} packets in the delayed band, {'more than 0' if want_host else 'none'} expected for direction {direction}"))
    checks.append(check(
        "packets inside the container",
        inside_gain > 0 if want_inside else inside_gain == 0,
        f"{inside_gain} packets in the delayed band, {'more than 0' if want_inside else 'none'} expected for direction {direction}"))

    if want_inside:
        shaped, control = float(measured["shaped_mbit"]), float(measured["control_mbit"])
        checks.append(check(
            "bandwidth of the shaped port",
            RATE_FLOOR * rate <= shaped <= RATE_CEILING * rate,
            f"{shaped:.1f} Mbit/s measured, between {RATE_FLOOR * rate:.1f} and {RATE_CEILING * rate:.1f} expected for {rate:g} Mbit/s"))
        checks.append(check(
            "bandwidth of the control port",
            control >= CONTROL_RATE_FACTOR * rate,
            f"{control:.1f} Mbit/s measured, at least {CONTROL_RATE_FACTOR * rate:.1f} expected"))
    return checks


def main():
    try:
        checks = evaluate(json.load(sys.stdin))
    except (ValueError, json.JSONDecodeError) as error:
        print(f"linkproof: {error}", file=sys.stderr)
        return 2
    json.dump({"ok": all(item["ok"] for item in checks), "checks": checks}, sys.stdout, indent=1)
    print()
    for item in checks:
        print(f"{'ok  ' if item['ok'] else 'FAIL'} {item['name']}: {item['detail']}", file=sys.stderr)
    return 0 if all(item["ok"] for item in checks) else 1


if __name__ == "__main__":
    sys.exit(main())
