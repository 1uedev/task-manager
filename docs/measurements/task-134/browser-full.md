# Browsermessung mit nachgebildeter Strecke (TASK-134, Volllauf)

Quelle: Workflow „Reference measurement“, Lauf 50494016128, Auftrag `browser`, Profil full, Stand f23e073. Referenzbestand mit dem Profil `reference` (90.000 Tickets, 2.000 Wikiseiten, 10.000 Anforderungen), erzeugt in 1927 s. 200 Wiederholungen je Klasse, Chromium auf demselben Rechner wie die Anwendung (GitHub Standardrechner, 4 vCPU, 16 GB). Die Strecken sind Nachbildungen mit `tc netem` nur für den Anwendungsport.

| Strecke | Verzögerung je Richtung | Bandbreite | Antwort der Anwendung auf eine Gesundheitsanfrage (Mittel) | einfache Anfragen der Seite p50 |
|---|---:|---:|---:|---:|
| Loopback | 0 ms | unbegrenzt | 0,72 ms | 2,7 ms |
| LAN (nachgebildet) | 2 ms | 100 Mbit/s | 8,96 ms | 5,8 ms |
| langsam (nachgebildet, Büro über VPN) | 15 ms | 20 Mbit/s | 61,41 ms | 32,6 ms |

## Loopback

| Messklasse | Messwerte | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | erfüllt |
|---|---:|---:|---:|---:|---:|---:|---|
| Tickets ein Wort | 200 | 0 | 72 | 212.7 | 220.9 | 1000 | ja |
| Wiki ein Wort | 200 | 0 | 117.8 | 210.9 | 316.5 | 1000 | ja |
| Anforderung ein Wort | 200 | 0 | 70 | 212.1 | 318.4 | 1000 | ja |
| Übersicht Alle | 200 | 0 | 214 | 314.6 | 328 | 1000 | ja |
| Schnellsuche mit Kennung | 200 | 0 | 100.8 | 228.7 | 365.2 | 1000 | ja |

## Nachgebildetes LAN (2 ms je Richtung, 100 Mbit/s)

| Messklasse | Messwerte | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | erfüllt |
|---|---:|---:|---:|---:|---:|---:|---|
| Tickets ein Wort | 200 | 0 | 104.5 | 214.6 | 222.8 | 1000 | ja |
| Wiki ein Wort | 200 | 0 | 135.4 | 207.3 | 320.6 | 1000 | ja |
| Anforderung ein Wort | 200 | 0 | 96.7 | 214.8 | 313.4 | 1000 | ja |
| Übersicht Alle | 200 | 0 | 208.2 | 310.4 | 811.4 | 1000 | ja |
| Schnellsuche mit Kennung | 200 | 0 | 107.7 | 259.6 | 393 | 1000 | ja |

## Langsame Strecke (15 ms je Richtung, 20 Mbit/s)

| Messklasse | Messwerte | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | erfüllt |
|---|---:|---:|---:|---:|---:|---:|---|
| Tickets ein Wort | 200 | 0 | 115.9 | 220.2 | 314.2 | 1000 | ja |
| Wiki ein Wort | 200 | 0 | 156.5 | 251.7 | 309.5 | 1000 | ja |
| Anforderung ein Wort | 200 | 0 | 115.4 | 222.8 | 255.6 | 1000 | ja |
| Übersicht Alle | 200 | 0 | 211 | 322.2 | 817.6 | 1000 | ja |
| Schnellsuche mit Kennung | 200 | 0 | 182.1 | 308 | 347.8 | 1000 | ja |
