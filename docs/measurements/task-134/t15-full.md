# T15 Profil auf dem Referenzbestand (TASK-134, Volllauf)

Quelle: Workflow „Reference measurement“, Lauf 50494016128 (zweiter Versuch, erster Versuch an Maven Central 429 beim Bauen gescheitert), Auftrag `reference`, Profil full, Stand f23e073 (Merge Stand 01cc0ae). Rechner: GitHub Standardrechner Linux x86_64, 4 vCPU, 16 GB. Werkzeug: `tools/restore/restore-check.sh` mit `RESTORE_CHECK_PROFILE=reference RESTORE_CHECK_MEASURE=1`, `demo.py measure --t15`.

```
Bestand: 24 Projekte, 90043 Tickets, 110 Konten, 1875 veröffentlichte und 1962 Entwurfsfassungen im Wiki, 10001 Anforderungen; 5444 Aktionen, Fehlerquote 0.0
Gemessener Stand: Commit 01cc0ae4c6ea5f30941dac33ec448ecc447f82b8, Build tools/restore/restore-check.sh with RESTORE_CHECK_PROFILE=reference on Linux x86_64, 4 vCPU

| Messklasse | Messwerte | abgewiesen | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | erfüllt | mit Treffern | Treffer Median | Treffer max |
|---|---:|---:|---:|---:|---:|---:|---:|---|---:|---:|---:|
| Ticketliste | 794 | 0 | 0 | 4.3 | 5.3 | 11.8 | 500 | ja |  |  |  |
| Ticketdetail | 1014 | 0 | 0 | 3.9 | 4.8 | 11.2 | 500 | ja |  |  |  |
| Ticketänderung Speichern | 392 | 0 | 0 | 5.7 | 7.4 | 12.1 | 1000 | ja |  |  |  |
| Ticketänderung gesamt | 392 | 0 | 0 | 9.8 | 12.4 | 21.8 |  |  |  |  |  |
| Suche Kennung | 123 | 0 | 0 | 7.7 | 9.6 | 10.5 | 200 | ja | 123 von 123 | 1 | 1 |
| Suche ein Wort | 145 | 0 | 0 | 69.3 | 138.2 | 149.7 | 500 | ja | 145 von 145 | 12039 | 21802 |
| Suche zwei Wörter | 134 | 0 | 0 | 48.1 | 126.3 | 141.0 | 500 | ja | 133 von 134 | 1828 | 6801 |
| Suche häufiger Begriff | 116 | 0 | 0 | 69.5 | 100.4 | 103.8 | 500 | ja | 116 von 116 | 10816 | 13602 |
| Suche kurzer Präfix | 90 | 0 | 0 | 15.2 | 125.9 | 168.9 | 500 | ja | 90 von 90 | 544 | 22500 |
| Suche ohne Treffer | 79 | 0 | 0 | 6.5 | 9.7 | 15.3 | 500 | ja | 0 von 79 | 0 | 0 |
| Suche mit Filtern | 178 | 0 | 0 | 22.8 | 45.5 | 57.7 | 500 | ja | 177 von 178 | 819 | 2205 |
| Komplexe Suche mit Treffern | 56 | 0 | 0 | 12.9 | 23.5 | 30.2 | 1000 | ja | 56 von 56 | 1 | 22 |
| Komplexe Suche selektiv | 24 | 0 | 0 | 17.3 | 25.5 | 26.0 | 1000 | ja | 1 von 24 | 0 | 12 |
| Tagvorschlag | 82 | 0 | 0 | 3.5 | 4.8 | 5.1 | 200 | ja |  |  |  |
| Wikiseite lesen | 209 | 0 | 0 | 7.0 | 8.9 | 11.5 | 500 | ja |  |  |  |
| Wiki ein Wort | 96 | 0 | 0 | 30.9 | 41.1 | 64.0 | 500 | ja | 96 von 96 | 464 | 470 |
| Wiki Entwürfe | 7 | 0 | 0 | 34.6 | 39.7 | 39.7 | 500 | ja | 7 von 7 | 489 | 489 |
| Anforderung ein Wort | 34 | 0 | 0 | 20.2 | 34.4 | 37.3 | 500 | ja | 34 von 34 | 2380 | 2499 |
| Anforderung Kennung | 15 | 0 | 0 | 15.7 | 35.4 | 35.4 | 200 | ja | 15 von 15 | 1 | 1 |
| Anforderung mit Filtern | 15 | 0 | 0 | 9.4 | 11.1 | 11.1 | 500 | ja | 15 von 15 | 28 | 226 |
| Übersicht Alle | 89 | 0 | 0 | 128.1 | 193.8 | 229.3 | 1000 | ja | 89 von 89 | 8292 | 24765 |
| Schnellsuche mit Kennung | 45 | 0 | 0 | 45.2 | 59.5 | 66.0 | 200 | ja | 45 von 45 | 1 | 1 |
| Zeitbuchung | 415 | 0 | 0 | 9.7 | 13.4 | 20.0 | 1000 | ja |  |  |  |
| Wiki bearbeiten | 138 | 0 | 0 | 11.6 | 14.6 | 20.2 | 1000 | ja |  |  |  |
| Portal Liste | 476 | 0 | 0 | 4.4 | 5.4 | 7.7 | 500 | ja |  |  |  |
| Portal Detail | 347 | 0 | 0 | 3.7 | 4.8 | 9.6 | 500 | ja |  |  |  |
| Portal Aktivität | 157 | 0 | 0 | 7.3 | 10.5 | 17.9 | 500 | ja |  |  |  |
| Portal Antwort | 174 | 0 | 0 | 5.2 | 6.9 | 9.0 | 1000 | ja |  |  |  |
| Mailverarbeitung | 60 | 0 | 0 | 20417.8 | 48739.9 | 48766.5 | 60000 | ja |  |  |  |
```

Hintergrundlast während der Messung: Mailabruf eines Messpostfachs (2 Mails je Minute über GreenMail, 80 gesendet, 0 unerledigt), SLA Überwachung mit Eskalationsstufen, Sicherungsdienst in der Schleife (alle 10 Minuten ein Sicherungspunkt, der neueste bei Messende 549 s alt), Hintergrundaufträge (183 erfolgreich, 0 fehlgeschlagen, kein Rückstau). Der Betriebsstatus zeigt nach der Messung `ok` für Datenbank, Dateiablage, Aufträge, Mailantworten, Postfach und Sicherung.

Der Rechner ist ein geteilter Standardrechner von GitHub; die Dateiablage liegt auf dem Systemdatenträger des Rechners (Auslastung 46 bis 47 Prozent, das ist die Belegung des Rechners, nicht des Produkts).
