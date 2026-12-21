# Browser Lauf des zweiten Volllaufs (Lauf 50790452160, wiederholter Auftrag)

Aus dem Protokoll des Auftrags kopiert (Artefakte sind nicht abrufbar).

```
== /home/runner/work/task-manager/task-manager/browser-results/lan/browser-20261221-140831.md
Browsermessung 2026-12-21T14:08:31.358Z: ref001, 200 Wiederholungen je Klasse nach 10 zum Aufwärmen, 158.0.8127.88
Gemessener Stand: Commit 21a432e1c9183844d85565f6b0d618947aecde30, Build image of the Dockerfile on Linux x86_64, 4 vCPU; installation and browser on the same machine, Netz the emulated LAN link: 2 ms each way (round trip 4 ms), 100 Mbit/s, only the application port, tc netem
Transport der Seite: 50 einfache Anfragen, p50 5.6 ms, Maximum 6.6 ms

| Messklasse | Messwerte | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | erfüllt |
|---|---:|---:|---:|---:|---:|---:|---|
| Tickets ein Wort | 200 | 0 | 105 | 209.6 | 220.2 | 1000 | ja |
| Wiki ein Wort | 200 | 0 | 136.8 | 142.2 | 148.7 | 1000 | ja |
| Anforderung ein Wort | 200 | 0 | 75.1 | 140.6 | 147.5 | 1000 | ja |
| Übersicht Alle | 200 | 0 | 214.8 | 315.8 | 817.8 | 1000 | ja |
| Schnellsuche mit Kennung | 200 | 0 | 100.5 | 117.4 | 142.2 | 1000 | ja |

== /home/runner/work/task-manager/task-manager/browser-results/loopback/browser-20261221-140526.md
Browsermessung 2026-12-21T14:05:26.410Z: ref001, 200 Wiederholungen je Klasse nach 10 zum Aufwärmen, 158.0.8127.88
Gemessener Stand: Commit 21a432e1c9183844d85565f6b0d618947aecde30, Build image of the Dockerfile on Linux x86_64, 4 vCPU; installation and browser on the same machine, Netz loopback of the machine, no shaping
Transport der Seite: 50 einfache Anfragen, p50 2.8 ms, Maximum 5.4 ms

| Messklasse | Messwerte | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | erfüllt |
|---|---:|---:|---:|---:|---:|---:|---|
| Tickets ein Wort | 200 | 0 | 67 | 209.8 | 219.2 | 1000 | ja |
| Wiki ein Wort | 200 | 0 | 118.2 | 139.3 | 147.9 | 1000 | ja |
| Anforderung ein Wort | 200 | 0 | 71.7 | 124.1 | 148.6 | 1000 | ja |
| Übersicht Alle | 200 | 0 | 207.9 | 308.1 | 324.9 | 1000 | ja |
| Schnellsuche mit Kennung | 200 | 0 | 90.4 | 126 | 172.9 | 1000 | ja |

== /home/runner/work/task-manager/task-manager/browser-results/slow/browser-20261221-141210.md
Browsermessung 2026-12-21T14:12:10.963Z: ref001, 200 Wiederholungen je Klasse nach 10 zum Aufwärmen, 158.0.8127.88
Gemessener Stand: Commit 21a432e1c9183844d85565f6b0d618947aecde30, Build image of the Dockerfile on Linux x86_64, 4 vCPU; installation and browser on the same machine, Netz an emulated slow link (office over VPN): 15 ms each way (round trip 30 ms), 20 Mbit/s, only the application port, tc netem
Transport der Seite: 50 einfache Anfragen, p50 32.8 ms, Maximum 33.8 ms

| Messklasse | Messwerte | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | erfüllt |
|---|---:|---:|---:|---:|---:|---:|---|
| Tickets ein Wort | 200 | 0 | 112.6 | 220.1 | 309.8 | 1000 | ja |
| Wiki ein Wort | 200 | 0 | 122.9 | 218.8 | 251.5 | 1000 | ja |
| Anforderung ein Wort | 200 | 0 | 110.9 | 208.1 | 253.4 | 1000 | ja |
| Übersicht Alle | 200 | 0 | 210.1 | 318.2 | 815.4 | 1000 | ja |
| Schnellsuche mit Kennung | 200 | 0 | 178.3 | 190.9 | 200 | 1000 | ja |

== /home/runner/work/task-manager/task-manager/browser-results/lan-proof-both.input.json
{"direction": "both", "delay_ms": 2, "rate_mbit": 100, "base_ms": 0.69, "shaped_ms": 8.84, "control_base_ms": 0.42, "control_shaped_ms": 0.41, "counters_before": "host=0 inside=0", "counters_after": "host=702 inside=4323", "shaped_mbit": 92.7, "control_mbit": 12644.9}

== /home/runner/work/task-manager/task-manager/browser-results/lan-proof-both.json
{
 "ok": true,
 "checks": [
  {
   "name": "delay of the shaped port",
   "ok": true,
   "detail": "both: 8.15 ms more than without shaping, expected between 6.00 and 12.00 ms (0.69 before, 8.84 after)"
  },
  {
   "name": "isolation of the control port",
   "ok": true,
   "detail": "0.01 ms change at the port that is not shaped, at most 1.00 ms"
  },
  {
   "name": "packets at the host end",
   "ok": true,
   "detail": "702 packets in the delayed band, more than 0 expected for direction both"
  },
  {
   "name": "packets inside the container",
   "ok": true,
   "detail": "4323 packets in the delayed band, more than 0 expected for direction both"
  },
  {
   "name": "bandwidth of the shaped port",
   "ok": true,
   "detail": "92.7 Mbit/s measured, between 40.0 and 115.0 expected for 100 Mbit/s"
  },
  {
   "name": "bandwidth of the control port",
   "ok": true,
   "detail": "12644.9 Mbit/s measured, at least 200.0 expected"
  }
 ]
}

== /home/runner/work/task-manager/task-manager/browser-results/lan-proof-in.input.json
{"direction": "in", "delay_ms": 2, "rate_mbit": 100, "base_ms": 0.81, "shaped_ms": 4.71, "control_base_ms": 0.48, "control_shaped_ms": 0.42, "counters_before": "host=0 inside=0", "counters_after": "host=292 inside=0", "shaped_mbit": 2264.2, "control_mbit": 13329.6}

== /home/runner/work/task-manager/task-manager/browser-results/lan-proof-in.json
{
 "ok": true,
 "checks": [
  {
   "name": "delay of the shaped port",
   "ok": true,
   "detail": "in: 3.90 ms more than without shaping, expected between 2.80 and 6.00 ms (0.81 before, 4.71 after)"
  },
  {
   "name": "isolation of the control port",
   "ok": true,
   "detail": "0.06 ms change at the port that is not shaped, at most 1.00 ms"
  },
  {
   "name": "packets at the host end",
   "ok": true,
   "detail": "292 packets in the delayed band, more than 0 expected for direction in"
  },
  {
   "name": "packets inside the container",
   "ok": true,
   "detail": "0 packets in the delayed band, none expected for direction in"
  }
 ]
}

== /home/runner/work/task-manager/task-manager/browser-results/lan-proof-out.input.json
{"direction": "out", "delay_ms": 2, "rate_mbit": 100, "base_ms": 0.76, "shaped_ms": 4.92, "control_base_ms": 0.47, "control_shaped_ms": 0.43, "counters_before": "host=0 inside=0", "counters_after": "host=0 inside=4323", "shaped_mbit": 94.3, "control_mbit": 12628.3}

== /home/runner/work/task-manager/task-manager/browser-results/lan-proof-out.json
{
 "ok": true,
 "checks": [
  {
   "name": "delay of the shaped port",
   "ok": true,
   "detail": "out: 4.16 ms more than without shaping, expected between 2.80 and 6.00 ms (0.76 before, 4.92 after)"
  },
  {
   "name": "isolation of the control port",
   "ok": true,
   "detail": "0.04 ms change at the port that is not shaped, at most 1.00 ms"
  },
  {
   "name": "packets at the host end",
   "ok": true,
   "detail": "0 packets in the delayed band, none expected for direction out"
  },
  {
   "name": "packets inside the container",
   "ok": true,
   "detail": "4323 packets in the delayed band, more than 0 expected for direction out"
  },
  {
   "name": "bandwidth of the shaped port",
   "ok": true,
   "detail": "94.3 Mbit/s measured, between 40.0 and 115.0 expected for 100 Mbit/s"
  },
  {
   "name": "bandwidth of the control port",
   "ok": true,
   "detail": "12628.3 Mbit/s measured, at least 200.0 expected"
  }
 ]
}

== /home/runner/work/task-manager/task-manager/browser-results/slow-proof-both.input.json
{"direction": "both", "delay_ms": 15, "rate_mbit": 20, "base_ms": 0.71, "shaped_ms": 61.51, "control_base_ms": 0.41, "control_shaped_ms": 0.48, "counters_before": "host=0 inside=0", "counters_after": "host=2262 inside=4323", "shaped_mbit": 18.3, "control_mbit": 12532.6}

== /home/runner/work/task-manager/task-manager/browser-results/slow-proof-both.json
{
 "ok": true,
 "checks": [
  {
   "name": "delay of the shaped port",
   "ok": true,
   "detail": "both: 60.80 ms more than without shaping, expected between 45.00 and 90.00 ms (0.71 before, 61.51 after)"
  },
  {
   "name": "isolation of the control port",
   "ok": true,
   "detail": "0.07 ms change at the port that is not shaped, at most 3.75 ms"
  },
  {
   "name": "packets at the host end",
   "ok": true,
   "detail": "2262 packets in the delayed band, more than 0 expected for direction both"
  },
  {
   "name": "packets inside the container",
   "ok": true,
   "detail": "4323 packets in the delayed band, more than 0 expected for direction both"
  },
  {
   "name": "bandwidth of the shaped port",
   "ok": true,
   "detail": "18.3 Mbit/s measured, between 8.0 and 23.0 expected for 20 Mbit/s"
  },
  {
   "name": "bandwidth of the control port",
   "ok": true,
   "detail": "12532.6 Mbit/s measured, at least 40.0 expected"
  }
 ]
}
```
