# Browser Lauf des Volllaufs von TASK-169 (Lauf 51003364804, Auftrag browser, Pull Request #431)

Aus dem Protokoll des Auftrags kopiert (Artefakte sind nicht abrufbar). Gemessen mit der Trefferregel.

```
transport: 50 requests of the page, p50 2 ms, max 3.2 ms
Tickets ein Wort: 200 values, 0 failures, 0 without a hit, p95 208.8 ms
Wiki ein Wort: 200 values, 0 failures, 0 without a hit, p95 115.6 ms
Anforderung ein Wort: 200 values, 0 failures, 0 without a hit, p95 118.3 ms
Übersicht Alle: 200 values, 0 failures, 0 without a hit, p95 305.9 ms
Schnellsuche mit Kennung: 200 values, 0 failures, 0 without a hit, p95 81.5 ms
| Messklasse | Messwerte | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | erfüllt |
|---|---:|---:|---:|---:|---:|---:|---|
| Tickets ein Wort | 200 | 0 | 57.9 | 208.8 | 211.7 | 1000 | ja |
| Wiki ein Wort | 200 | 0 | 105.1 | 115.6 | 137.4 | 1000 | ja |
| Anforderung ein Wort | 200 | 0 | 66.3 | 118.3 | 137.9 | 1000 | ja |
| Übersicht Alle | 200 | 0 | 109 | 305.9 | 309.8 | 1000 | ja |
| Schnellsuche mit Kennung | 200 | 0 | 71.8 | 81.5 | 90.2 | 1000 | ja |
== Proof of the direction in of the emulated LAN link (2 ms, 100 Mbit/s)
lan: ports 8080 8081 of 8724a350a18183f9fa29d18a3280cee285268870b3bfb15b076723f0797668ad (in): TCP delayed by 2 ms each way and limited to 100 Mbit/s (host end veth8a28911)
ok   delay of the shaped port: in: 4.02 ms more than without shaping, expected between 2.80 and 6.00 ms (0.64 before, 4.66 after)
ok   isolation of the control port: 0.01 ms change at the port that is not shaped, at most 1.00 ms
ok   packets at the host end: 298 packets in the delayed band, more than 0 expected for direction in
ok   packets inside the container: 0 packets in the delayed band, none expected for direction in
proof lan (in): application port 0.64 -> 4.66 ms, control port 0.41 -> 0.42 ms, shaped 2268.0 and control 16254.7 Mbit/s, packets host=0 inside=0 -> host=298 inside=0
lan: shaping of 8724a350a18183f9fa29d18a3280cee285268870b3bfb15b076723f0797668ad removed
== Proof of the direction out of the emulated LAN link (2 ms, 100 Mbit/s)
lan: ports 8080 8081 of 8724a350a18183f9fa29d18a3280cee285268870b3bfb15b076723f0797668ad (out): TCP delayed by 2 ms each way and limited to 100 Mbit/s (host end veth8a28911)
ok   delay of the shaped port: out: 4.07 ms more than without shaping, expected between 2.80 and 6.00 ms (0.60 before, 4.67 after)
ok   isolation of the control port: 0.01 ms change at the port that is not shaped, at most 1.00 ms
ok   packets at the host end: 0 packets in the delayed band, none expected for direction out
ok   packets inside the container: 4323 packets in the delayed band, more than 0 expected for direction out
ok   bandwidth of the shaped port: 94.3 Mbit/s measured, between 40.0 and 115.0 expected for 100 Mbit/s
ok   bandwidth of the control port: 14488.4 Mbit/s measured, at least 200.0 expected
proof lan (out): application port 0.60 -> 4.67 ms, control port 0.43 -> 0.44 ms, shaped 94.3 and control 14488.4 Mbit/s, packets host=0 inside=0 -> host=0 inside=4323
lan: shaping of 8724a350a18183f9fa29d18a3280cee285268870b3bfb15b076723f0797668ad removed
== Browser measurement over the emulated LAN link (2 ms each way, 100 Mbit/s)
lan: ports 8080 8081 of 8724a350a18183f9fa29d18a3280cee285268870b3bfb15b076723f0797668ad (both): TCP delayed by 2 ms each way and limited to 100 Mbit/s (host end veth8a28911)
ok   delay of the shaped port: both: 8.11 ms more than without shaping, expected between 6.00 and 12.00 ms (0.63 before, 8.74 after)
ok   isolation of the control port: 0.00 ms change at the port that is not shaped, at most 1.00 ms
ok   packets at the host end: 704 packets in the delayed band, more than 0 expected for direction both
ok   packets inside the container: 4323 packets in the delayed band, more than 0 expected for direction both
ok   bandwidth of the shaped port: 92.7 Mbit/s measured, between 40.0 and 115.0 expected for 100 Mbit/s
ok   bandwidth of the control port: 14967.3 Mbit/s measured, at least 200.0 expected
proof lan (both): application port 0.63 -> 8.74 ms, control port 0.42 -> 0.42 ms, shaped 92.7 and control 14967.3 Mbit/s, packets host=0 inside=0 -> host=704 inside=4323
-- host end veth8a28911
qdisc prio 7a11: root refcnt 5 bands 3 priomap 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1
qdisc netem 30: parent 7a11:3 limit 20000 delay 2ms rate 100Mbit
filter protocol ip pref 1 u32 chain 0 
filter protocol ip pref 1 u32 chain 0 fh 800: ht divisor 1 
filter protocol ip pref 1 u32 chain 0 fh 800::800 order 2048 key ht 800 bkt 0 *flowid 7a11:3 not_in_hw 
  match 00060000/00ff0000 at 8
  match 00001f90/0000ffff at 20
filter protocol ip pref 1 u32 chain 0 fh 800::801 order 2049 key ht 800 bkt 0 *flowid 7a11:3 not_in_hw 
  match 00060000/00ff0000 at 8
  match 00001f91/0000ffff at 20
-- eth0 inside 8724a350a18183f9fa29d18a3280cee285268870b3bfb15b076723f0797668ad
qdisc prio 7a11: root refcnt 5 bands 3 priomap 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1
qdisc netem 30: parent 7a11:3 limit 20000 delay 2ms rate 100Mbit
filter protocol ip pref 1 u32 chain 0 
filter protocol ip pref 1 u32 chain 0 fh 800: ht divisor 1 
filter protocol ip pref 1 u32 chain 0 fh 800::800 order 2048 key ht 800 bkt 0 *flowid 7a11:3 not_in_hw 
  match 00060000/00ff0000 at 8
  match 1f900000/ffff0000 at 20
filter protocol ip pref 1 u32 chain 0 fh 800::801 order 2049 key ht 800 bkt 0 *flowid 7a11:3 not_in_hw 
  match 00060000/00ff0000 at 8
  match 1f910000/ffff0000 at 20
transport: 50 requests of the page, p50 5.5 ms, max 5.7 ms
Tickets ein Wort: 200 values, 0 failures, 0 without a hit, p95 208.8 ms
Wiki ein Wort: 200 values, 0 failures, 0 without a hit, p95 139.2 ms
Anforderung ein Wort: 200 values, 0 failures, 0 without a hit, p95 137.4 ms
Übersicht Alle: 200 values, 0 failures, 0 without a hit, p95 306.1 ms
Schnellsuche mit Kennung: 200 values, 0 failures, 0 without a hit, p95 89 ms
| Messklasse | Messwerte | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | erfüllt |
|---|---:|---:|---:|---:|---:|---:|---|
| Tickets ein Wort | 200 | 0 | 60.1 | 208.8 | 212.4 | 1000 | ja |
| Wiki ein Wort | 200 | 0 | 106.5 | 139.2 | 140.7 | 1000 | ja |
| Anforderung ein Wort | 200 | 0 | 86.7 | 137.4 | 141.2 | 1000 | ja |
| Übersicht Alle | 200 | 0 | 111.6 | 306.1 | 309.5 | 1000 | ja |
| Schnellsuche mit Kennung | 200 | 0 | 78.7 | 89 | 104.7 | 1000 | ja |
lan: shaping of 8724a350a18183f9fa29d18a3280cee285268870b3bfb15b076723f0797668ad removed
plain requests of the page: p50 2 ms over the loopback, 5.5 ms over the emulated link
== Browser measurement over an emulated slow link (office over VPN) (15 ms each way, 20 Mbit/s)
lan: ports 8080 8081 of 8724a350a18183f9fa29d18a3280cee285268870b3bfb15b076723f0797668ad (both): TCP delayed by 15 ms each way and limited to 20 Mbit/s (host end veth8a28911)
ok   delay of the shaped port: both: 60.86 ms more than without shaping, expected between 45.00 and 90.00 ms (0.59 before, 61.45 after)
ok   isolation of the control port: 0.01 ms change at the port that is not shaped, at most 3.75 ms
ok   packets at the host end: 2256 packets in the delayed band, more than 0 expected for direction both
ok   packets inside the container: 4323 packets in the delayed band, more than 0 expected for direction both
ok   bandwidth of the shaped port: 18.3 Mbit/s measured, between 8.0 and 23.0 expected for 20 Mbit/s
ok   bandwidth of the control port: 13789.1 Mbit/s measured, at least 40.0 expected
proof slow (both): application port 0.59 -> 61.45 ms, control port 0.42 -> 0.43 ms, shaped 18.3 and control 13789.1 Mbit/s, packets host=0 inside=0 -> host=2256 inside=4323
-- host end veth8a28911
qdisc prio 7a11: root refcnt 5 bands 3 priomap 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1
qdisc netem 30: parent 7a11:3 limit 20000 delay 15ms rate 20Mbit
filter protocol ip pref 1 u32 chain 0 
filter protocol ip pref 1 u32 chain 0 fh 800: ht divisor 1 
filter protocol ip pref 1 u32 chain 0 fh 800::800 order 2048 key ht 800 bkt 0 *flowid 7a11:3 not_in_hw 
  match 00060000/00ff0000 at 8
  match 00001f90/0000ffff at 20
filter protocol ip pref 1 u32 chain 0 fh 800::801 order 2049 key ht 800 bkt 0 *flowid 7a11:3 not_in_hw 
  match 00060000/00ff0000 at 8
  match 00001f91/0000ffff at 20
-- eth0 inside 8724a350a18183f9fa29d18a3280cee285268870b3bfb15b076723f0797668ad
qdisc prio 7a11: root refcnt 5 bands 3 priomap 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1
qdisc netem 30: parent 7a11:3 limit 20000 delay 15ms rate 20Mbit
filter protocol ip pref 1 u32 chain 0 
filter protocol ip pref 1 u32 chain 0 fh 800: ht divisor 1 
filter protocol ip pref 1 u32 chain 0 fh 800::800 order 2048 key ht 800 bkt 0 *flowid 7a11:3 not_in_hw 
  match 00060000/00ff0000 at 8
  match 1f900000/ffff0000 at 20
filter protocol ip pref 1 u32 chain 0 fh 800::801 order 2049 key ht 800 bkt 0 *flowid 7a11:3 not_in_hw 
  match 00060000/00ff0000 at 8
  match 1f910000/ffff0000 at 20
transport: 50 requests of the page, p50 32.3 ms, max 33.5 ms
Tickets ein Wort: 200 values, 0 failures, 0 without a hit, p95 213.2 ms
Wiki ein Wort: 200 values, 0 failures, 0 without a hit, p95 147.6 ms
Anforderung ein Wort: 200 values, 0 failures, 0 without a hit, p95 147.9 ms
Übersicht Alle: 200 values, 0 failures, 0 without a hit, p95 310.6 ms
Schnellsuche mit Kennung: 200 values, 0 failures, 0 without a hit, p95 178.5 ms
| Messklasse | Messwerte | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | erfüllt |
|---|---:|---:|---:|---:|---:|---:|---|
| Tickets ein Wort | 200 | 0 | 109.1 | 213.2 | 216.4 | 1000 | ja |
| Wiki ein Wort | 200 | 0 | 109.9 | 147.6 | 207.4 | 1000 | ja |
| Anforderung ein Wort | 200 | 0 | 105 | 147.9 | 171.8 | 1000 | ja |
| Übersicht Alle | 200 | 0 | 206.6 | 310.6 | 810.2 | 1000 | ja |
| Schnellsuche mit Kennung | 200 | 0 | 160.6 | 178.5 | 187.8 | 1000 | ja |
```
