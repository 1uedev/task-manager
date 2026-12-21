# Freigaberegel für Version 1

Stand 19. Dezember 2026 · TASK-134 (DEC-164) · Regel nach dem Vorschlag der Sitzung, von Holger mit der Bestätigung der Vorschläge zu Paket A18 am 23. November 2026 angenommen

Diese Datei legt fest, wann Version 1 freigegeben werden darf und wie das geprüft wird. Sie ersetzt keine fachliche Abnahme: Ob die Software seine Anforderungen erfüllt, entscheidet Holger Gerlach. Der Stand je Anforderung steht in [RELEASE_V1.md](RELEASE_V1.md), die Veröffentlichung selbst beschreibt [INSTALL.md](INSTALL.md) (Abschnitt „Veröffentlichen einer Version“).

## Die Regel

Version 1 ist freigabefähig, wenn alle sieben Bedingungen für denselben Stand gelten. Der Stand ist ein Commit auf `main`, der später das Tag `v1.0.0` erhält.

**Vorschlag zur Bestätigung durch Holger (nicht sein Wortlaut, TASK-168):** Spätere Commits, die nur Dokumente oder Messergebnisse ändern, zählen als derselbe Stand, wenn der Bericht ihren Unterschied zum gemessenen Commit nennt und der Git Baum außerhalb dieser Dateien gleich ist. Bis Sie das bestätigen oder verwerfen, gilt die strenge Lesart von Holgers Regel 3: Läufe müssen auf genau dem Commit stehen, der das Tag erhält.

| Nr. | Bedingung | Wie sie geprüft wird | Wer entscheidet |
|---|---|---|---|
| 1 | Jede Anforderung mit Zuordnung V1 oder V1 Architektur ist umgesetzt oder als Abweichung von Holger bestätigt. | [RELEASE_V1.md](RELEASE_V1.md) führt jede Anforderung mit Stand, Beleg und Lücke. Ein Eintrag mit Lücke ist erst erledigt, wenn die Lücke geschlossen oder von Holger als Abweichung bestätigt ist (Eintrag in DECISIONS.md). | Holger je Eintrag |
| 2 | Alle Aufgaben des Umfangs sind in DONE.md abgenommen. | `python3 scripts/task_board.py --check` zeigt keine Aufgabe außer den ausdrücklich zurückgestellten und von Holger so benannten. | Holger |
| 3 | Es gibt keine offenen Prüfbefunde ohne Entscheidung von Holger. | Die Berichte `docs/REVIEW_*` der abgenommenen Aufgaben werden gelesen; jeder Befund ist behoben, als benannte Grenze festgehalten oder von Holger zurückgestellt. | Holger |
| 4 | Die Prüfungen der CI sind auf diesem Stand grün. | Die Workflows Backend, Frontend, Image, Update, Restore, GitLab 16 und Repository checks auf dem Commit; ein Lauf nur auf einem Zweig vor dem Squash zählt nicht. | automatisch, Holger sieht das Ergebnis |
| 5 | Wiederherstellung, Update und Messung sind auf genau diesem Stand bestanden. Zusätzlich vor der ersten Kundenzusage: Nachweis auf echter Hardware mit vollem Daten und Dateibestand (DEC-038, Abschnitt „Nachweis auf echter Hardware“). | Workflow „Restore“ (Wiederherstellung mit Datenverlust und Wiederanlaufzeit), Workflow „Update“ (Aktualisierung von der veröffentlichten Vorversion mit Datenerhalt) und Workflow „Reference measurement“ mit dem Profil `full` (T15 Profil, Browserlauf, Wiederherstellung mit dem vollen Ticketbestand), je auf dem Commit der Freigabe. | Holger anhand des Berichts |
| 6 | Die Schwachstellenprüfung zeigt keine offenen kritischen oder hohen Befunde. | Siehe den Abschnitt „Schwachstellenprüfung“. | Holger |
| 7 | Holger nimmt fachlich ab. | Er nimmt den Stand in einem eigenen Pull Request ab, der DONE.md fortschreibt. Required Checks und KI Prüfungen ersetzen das nicht. | Holger |

Eine zusätzliche menschliche technische Prüfung ist keine Bedingung. DEC-040 wählt wechselseitige KI Prüfungen als Weg; dass kein Mensch mit eigener technischer Sicht den Code gelesen hat, bleibt ein bekanntes Risiko und steht im Bericht, bis Holger es anders entscheidet.

## Ablauf der Freigabe

1. **Stand festlegen.** Der Commit auf `main`, der freigegeben werden soll, wird im Bericht genannt. Bis zur Freigabe ändert niemand mehr Produktverhalten; eine spätere Änderung beginnt die Schritte 2 bis 5 für den neuen Stand.
2. **CI prüfen.** Alle Workflows der Bedingung 4 sind auf dem Commit grün. Ein roter Lauf wegen eines externen Dienstes (Maven Central, Docker Hub: HTTP 429) wird nach einer Wartezeit einmal wiederholt und im Bericht vermerkt.
3. **Messungen starten.** `Actions`, `Reference measurement`, `Run workflow` mit dem Profil `full` auf `main`. Der Lauf dauert etwa drei Stunden. Er liefert die Beweise der Bedingungen 5 und 6 in Artefakten (30 Tage Aufbewahrung); die Ergebnisse gehören in `docs/measurements/` und in den Bericht, bevor sie ablaufen. Die Workflows „Restore“ und „Update“ laufen auf `main` mit.
4. **Bericht fortschreiben.** [RELEASE_V1.md](RELEASE_V1.md) nennt für jede Anforderung Stand, Beleg und Lücke; die Abschnitte zu Messung und Wiederherstellung nennen Commit, Profil, Zahlen und Grenzen.
5. **Entscheidungen einholen.** Für jeden Eintrag mit Lücke entscheidet Holger: nachholen (neue Aufgabe), als Abweichung bestätigen (DECISIONS.md) oder aus V1 herausnehmen (REQUIREMENTS.md mit Begründung). Ohne Entscheidung bleibt der Eintrag offen und Bedingung 1 unerfüllt.
6. **Abnahme.** Holger nimmt ab. Erst danach wird das Tag `v1.0.0` nach dem Verfahren in [INSTALL.md](INSTALL.md) gesetzt, das die Veröffentlichung in der Umgebung `release` von seiner Freigabe abhängig macht.

## Messungen und ihre Grenzen

- **Referenzhost.** Gemessen wird auf den von GitHub bereitgestellten Läufern mit 4 vCPU und 16 GB (Ubuntu 24.04). Das ist die Messreferenz aus [OPERATIONS.md](OPERATIONS.md), keine zugesagte Mindesthardware und keine Kundenhardware. Anwendung, Datenbank, Sicherungsdienst, Mailserver und Messwerkzeug teilen sich den Läufer. Ein Lauf auf anderer Hardware liefert andere Werte; die Zahlen im Bericht gelten für diese Läufer.
- **T15 Profil.** Fünfzehn gleichzeitige Sitzungen, davon drei Portalkonten, mit einer mittleren Pause von 5 Sekunden, dem Mix aus OPERATIONS.md (Lesen und Listen, Suche, Ändern und Antworten, Zeit, Wiki), dem Hintergrund aus Mailzufluss (zwei Mails je Minute über IMAP), Servicefristen mit Eskalationsstufen und dem Sicherungsdienst in seiner Schleife. Zehn Minuten Aufwärmen, 30 Minuten Messung. Die Spitzen (30 Sitzungen, 30 Mails je Minute, KI Last) sind eigene Läufe und nicht Teil dieser Messung.
- **Bestand.** 20 Projekte, 90.000 Tickets, 100 Konten, 2.000 Wikiseiten und 10.000 Anforderungen, erzeugt über die öffentliche API (`tools/demo/demo.py seed --profile reference`). Der Dateibestand ist verkleinert (siehe Wiederherstellung); die Suche über Dateiinhalte gehört nicht zu V1.
- **Browserlauf.** Das Netz zwischen Browser und Anwendung ist eine Nachbildung auf einer Maschine (`tc netem`: feste Verzögerung und Bandbreite nur für den Anwendungsport). Sie ersetzt kein echtes Netz, keinen Verlust und keinen Jitter und kein WLAN. Der Lauf misst dieselbe Installation dreimal: über die Loopback Strecke, über die nachgebildete LAN Strecke (2 ms je Richtung, 100 Mbit/s) und über eine langsame Strecke (15 ms je Richtung, 20 Mbit/s), die den Einfluss der Strecke auch bei den kurzen Antwortzeiten der Suche sichtbar macht. Vor jedem nachgebildeten Durchlauf zeigt eine Prüfung mit curl und eine Prüfung der Anfragen im Browser, dass die Strecke wirkt; sonst bricht der Lauf ab.
- **Zielwerte.** Die Zielwerte aus OPERATIONS.md sind Vorschläge unter OPEN-014. Der Bericht vergleicht mit ihnen und passt sie nicht nachträglich an die Ergebnisse an. Eine Klasse „erfüllt“ ihr Ziel nur, wenn sie genug gültige Werte hat und das Perzentil darunter liegt.
- **Wiederherstellung.** Der Lauf spielt den Verlust des Hosts auf dem vollen Ticketbestand durch (Datenverlust und Wiederanlaufzeit gegen 60 und 240 Minuten). Der Dateibestand ist verkleinert; die Zeit für den vollen Dateibestand aus OPERATIONS.md (234 GB Ticketdateien im Fünfjahresbeispiel) wird aus dem gemessenen Durchsatz hochgerechnet und als Hochrechnung ausgewiesen, nicht gemessen. Der Durchsatz des Laufs ist eine untere Schranke.

## Zustand je Bedingung und Nachweis auf echter Hardware

Der Bericht führt je Bedingung genau einen Zustand: **erfüllt** (Beleg auf dem Freigabestand), **belegt auf einem früheren Stand** (der Beleg nennt Commit und Lauf und ist für den Freigabestand zu wiederholen), **offen** (kein Beleg) oder **nicht erfüllt** (ein Beleg zeigt das Gegenteil). Zu jedem Beleg nennt er den gemessenen Commit, den Git Baum Bezug zum Freigabestand und den maßgeblichen Lauf (Nummer, Runnerimage, Werkzeugversionen). Ein Lauf auf einem Zweig vor dem Squash zählt für Bedingung 4 nicht, für die Bedingungen 5 und 6 nur, wenn der Bericht den Unterschied zum Freigabestand nennt.

Die Messungen dieser Regel laufen auf geteilten Rechnern von GitHub (4 vCPU, 16 GB) mit einem Dateibestand, der auf 4 GB verkleinert ist, und mit einem Ziel der Sicherung als Container auf demselben Rechner. Sie belegen die Werkzeuge und Größenordnungen, nicht die Leistung beim Kunden. **Vor der ersten Kundenzusage** ist deshalb ein Nachweis auf echter Hardware nach der Referenz von docs/OPERATIONS.md zu führen: der volle Ticketbestand, der volle Dateibestand (234 GB im Fünfjahresbeispiel), das T15 Profil mit einem Mailabruf und einer SLA Überwachung nach der Entscheidung zu Mailintervall und SLA Ziel, und eine Wiederherstellung über eine echte Leitung auf ein echtes Ziel. Die Hochrechnung der Wiederherstellungszeit im Bericht ist ein Szenario mit genannten Annahmen und ersetzt diesen Nachweis nicht.

## Schwachstellenprüfung

Bedingung 6 braucht einen Nachweis über Abhängigkeiten und Images. Der Stand ist im Bericht festgehalten. Der Workflow „Reference measurement“ prüft die Produktionsabhängigkeiten des Frontends gegen die Datenbank der npm Hinweise und schlägt bei hohen oder kritischen Befunden fehl. Dependabot Meldungen und Code Scanning von GitHub sind Einstellungen des Repositories, die Holger aktiviert (Settings, Code security); solange sie fehlen, deckt die Prüfung die Maven Abhängigkeiten des Backends und die Basisimages nicht ab und der Bericht führt das als offene Lücke.

Vorschlag für den Nachweis der Images (offen, Entscheidung bei Holger): Für jedes veröffentlichte Image wird über seinen Digest eine Liste der Bestandteile mit Syft erzeugt und mit Grype gegen die Schwachstellendatenbank geprüft; der Lauf nennt Digest, Werkzeugversion und Stand der Datenbank, und hohe oder kritische Funde in der Auslieferung machen Bedingung 6 nicht erfüllt. Einordnung von Funden in Entwicklungsabhängigkeiten: Ein Fund in einer Abhängigkeit, die nicht im Image liegt, zählt für Bedingung 6 nur, wenn er außerhalb des Entwicklungsrechners wirkt. Der Bericht nennt dazu die Bedingung des Herstellers; für `vite` (Entwicklungsserver, in der Standardkonfiguration an 127.0.0.1 gebunden, nicht im Image) ist es die Freigabe des Entwicklungsservers im Netz. Der Fund bleibt eine offene Entscheidung (anheben oder als Grenze bestätigen), bis Holger sie trifft.

## Abweichungen und offene Punkte

Eine Abweichung ist erst eine, wenn Holger sie bestätigt hat. Die Sitzung stuft nichts selbst als akzeptiert ein. Bekannte Punkte mit Bezug zur Freigabe: der Nachweis der Git Anbindung gegen die echten Dienste GitHub.com und GitLab.com mit registrierten Anwendungen (DEC-169, Kriterium 2 von TASK-113), die ausstehende Veröffentlichung der Pakete in der GitHub Container Registry für Kunden und die Frage aus [GIT_MIGRATION.md](GIT_MIGRATION.md), ob GitHub einem Zugang ohne Installation der Anwendung ein öffentliches Repository zeigt.
