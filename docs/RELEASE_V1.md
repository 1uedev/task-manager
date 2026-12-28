# Bericht zur Freigabe von Version 1

Stand 22. Dezember 2026 (überarbeitet nach der Schlussprüfung von TASK-168, TASK-169, DEC-199; die Entscheidungen vom 28. Dezember 2026 sind im Abschnitt „Entscheidungen für Holger“ nachgetragen, DEC-205) · TASK-134 (DEC-164) · Regel: [RELEASE.md](RELEASE.md)

Dieser Bericht führt jede Anforderung aus [REQUIREMENTS.md](../REQUIREMENTS.md) mit Stand, Beleg und Lücke und hält die Nachweise für Messung, Wiederherstellung, Update und Schwachstellen fest. Er schließt keine Lücke selbst und stuft keine Lücke als akzeptierte Abweichung ein: Das entscheidet Holger Gerlach je Eintrag. Die Sitzung hat nur gelesen, was im Repository steht, und die Messungen auf GitHub gestartet. Ein Eintrag „umgesetzt“ bedeutet, dass die zugehörigen Aufgaben in DONE.md abgenommen sind und der Beleg dort und in den genannten Dateien nachzulesen ist; die fachliche Abnahme der Gesamtfunktion nach Bedingung 7 ist damit nicht ersetzt.

## Ergebnis in Kürze

Nach der Regel in [RELEASE.md](RELEASE.md) ist Version 1 **noch nicht freigabefähig**. Die Bedingungen 4 und 5 sind auf dem Stand des Pull Requests belegt (siehe unten) und für den Freigabestand zu wiederholen, Bedingung 6 ist offen, weil Maven Abhängigkeiten und Images ohne Dependabot und Code Scanning ungeprüft sind (der kritische Fund in der Entwicklungsabhängigkeit `vite` ist mit TASK-171 behoben), die Bedingungen 1 bis 3 und 7 sind offen:

- Von 74 Anforderungen mit Zuordnung zu V1 sind 41 umgesetzt, 8 mit einer benannten Grenze umgesetzt, 9 umgesetzt mit noch offenem Nachweis, 13 teilweise und 3 nicht umgesetzt. 15 weitere Anforderungen sind Planung, spätere Ausbaustufen oder Entwicklungsregeln. Die Stände sind gegenüber der ersten Fassung des Berichts strenger geworden (REQ-SEC-001, REQ-OPS-001, REQ-OPS-006, REQ-AI-001, REQ-I18N-002, REQ-DATA-004) und REQ-MIG-002 ist neu in der Tabelle; die Aussage zu Bedingung 1 bleibt „offen“.
- Offen sind vor allem Kommentare und interne Notizen, Beziehungen zwischen Tickets, Benachrichtigungen, gespeicherte Ansichten, Formulare und Automationen, Projektvorlagen und Archivierung, Portal Wiki, der KI Prüfsatz (TASK-128), Aufbewahrungsregeln (OPEN-016) und der Nachweis der Git Anbindung gegen die echten Dienste. Jeder Punkt brauchte Ihre Entscheidung: nachholen, als Abweichung bestätigen oder aus V1 herausnehmen. Sie haben am 28. Dezember 2026 alle Empfehlungen der Entscheidungsvorlage angenommen (DEC-205, Abschnitt „Entscheidungen für Holger“); die Tabelle unten zeigt weiter den Stand vom 22. Dezember und ändert sich mit jeder nachgeholten Aufgabe.
- Messung (Abschnitt unten, nach der Schlussprüfung von TASK-168 neu gemessen, Lauf 51003364804 auf dem Stand von TASK-169): Das vollständige T15 Profil mit 15 Sitzungen, Portal, zufällig eintreffenden Mails, belasteten Servicefristen und laufender Sicherung auf 90.000 Tickets hatte 5.529 Aktionen ohne Fehler, der erreichte Mix liegt bei 45,1 / 24,4 / 15,4 / 10,4 / 4,7 Prozent gegen 45 / 25 / 15 / 10 / 5. Alle 29 Klassen mit Ziel sind nach der strengeren Regel des Werkzeugs im Ziel. Mail (59,5 s p95) und SLA Eskalation (51 s, 20 unabhängige Beobachtungen) liegen jetzt beim Halben des von Ihnen am 22. Dezember 2026 auf 120 Sekunden angehobenen Ziels; gegen das alte Ziel von 60 Sekunden war ein Versuch von sechs rot, das alte Ziel wurde nur zufällig eingehalten (Tabelle „Alle Läufe mit Mail und Eskalation“). Alle anderen Klassen liegen beim 3 fachen oder weiter unter dem Ziel. Die Wiederherstellung mit vollem Ticketbestand brauchte 224 s bei 77 s Datenverlust; die Zeit für 234 GB Dateien ist ein Szenario (1,41 h), kein Nachweis. Der Browserlauf mit der Trefferregel (keine einzige Antwort ohne Treffer in 3 Strecken und 5 Klassen) liegt auf Loopback, nachgebildetem LAN und langsamer Strecke bei höchstens 311 ms p95 (Ziel 1.000 ms); die Nachbildung ist nach Richtung, Bandbreite und Isolation bewiesen, mit den genannten Grenzen der Beweise. Das Update von v0.1.0 auf diesen Stand lief durch.
- Schwachstellen: Frontend ohne Fund, auch einschließlich der Entwicklungsabhängigkeiten (der kritische Fund in `vite` 8.3.4 ist mit TASK-171 durch die Anhebung auf 8.3.8 behoben). Maven Abhängigkeiten und Images sind ohne Dependabot und Code Scanning ungeprüft.
- Zwei Aufgaben sind nicht abgenommen: TASK-128 (blockiert, kein Auftrag) und TASK-151 (blockiert, kein Auftrag); TASK-134 ist dieser Bericht.

## Bedingungen der Freigaberegel

| Nr. | Bedingung | Stand | Beleg und Lücke |
|---|---|---|---|
| 1 | Anforderungen umgesetzt oder als Abweichung bestätigt | offen | Tabelle unten. Die 14 Punkte sind am 28. Dezember 2026 entschieden (DEC-205), die Punkte 15 bis 17 am 22. Dezember 2026. Bedingung 1 wird erfüllt, sobald die nachzuholenden Punkte abgenommen sind; die bestätigten Abweichungen stehen in REQUIREMENTS.md. |
| 2 | Alle Aufgaben in DONE.md abgenommen | offen | TODO.md enthält TASK-128 (blockiert), TASK-151 (blockiert) und TASK-134 (dieser Bericht). Alle anderen Aufgaben stehen in DONE.md. |
| 3 | Keine offenen Prüfbefunde ohne Entscheidung | offen | Zurückgestellte Hinweise ohne Auftrag sind im Abschnitt „Hinweise ohne Auftrag“ gelistet; Sie haben sie am 28. Dezember 2026 als bekannte Grenzen angenommen und nur den Hinweis zur Ticketliste (H1 der Prüfung von Welle 2 und 3) und TASK-151 beauftragt (DEC-205). Bedingung 3 gilt als erfüllt, sobald beide erledigt sind. |
| 4 | CI grün auf dem Stand | belegt auf einem früheren Stand | Alle Prüfungen waren auf dem Kopf 9c1910a des Pull Requests #431 grün (Git Baum c58c8434fb21ce2d05fe6a470cb06750da5e9ade, Läufe in „Stand der Prüfung“). Auf `main` nach dem Merge von #425 (c7f3073) war dagegen der Auftrag „frontend“ rot (Test `design.test.mjs`, ein unregelmäßiger Test, siehe „Hinweise ohne Auftrag“); maßgeblich ist der Lauf auf `main` am Freigabestand. |
| 5 | Wiederherstellung, Update und Messung auf diesem Stand | belegt auf einem früheren Stand | Messung, Wiederherstellung und Update bestanden (Abschnitt „Messung, Wiederherstellung, Update und Schwachstellen“). Sie gelten für den gemessenen Stand 328196b (Merge Stand des Pull Requests #431, Kopf 9c1910a, Git Baum c58c8434fb21ce2d05fe6a470cb06750da5e9ade); für den Freigabestand sind sie zu wiederholen. Der Nachweis mit vollem Daten und Dateibestand auf echter Hardware (DEC-038) fehlt. |
| 6 | Keine offenen kritischen oder hohen Schwachstellen | offen | Frontend ohne Fund einschließlich Entwicklung (`vite` mit TASK-171 auf 8.3.8 angehoben); Maven Abhängigkeiten und Images ungeprüft, bis Dependabot und Code Scanning aktiviert sind. Abschnitt „Schwachstellen“. |
| 7 | Fachliche Abnahme durch Holger | offen | Nach Ihren Entscheidungen zu Bedingung 1. |

## Anforderungen mit Zuordnung zu V1

Stand: umgesetzt, umgesetzt mit Grenze (eine benannte Einschränkung bleibt), umgesetzt mit offenem Nachweis (der Beleg in diesem Bericht oder durch Sie steht aus), teilweise, nicht umgesetzt. Als Beleg stehen die tragenden Aufgaben in DONE.md; Behebungsaufgaben nach Prüfungen sind in der Regel mitgenannt, wo sie das Verhalten betreffen. Die Verträge liegen in `contracts/`, die Tests in `backend/src/test` und `frontend/tests`.

### Produkt und Organisation

| Anforderung | Zuordnung | Stand | Beleg | Lücke und Entscheidung |
|---|---|---|---|---|
| REQ-ORG-001 Eine Installation pro Unternehmen | B · V1 | umgesetzt | TASK-026 Projekte und Mitgliedschaften, TASK-039 Unternehmen der Installation, negative Zugriffstests in den Rechtetests; Portalgrenze TASK-075, 078 | Keine. |
| REQ-ORG-003 Konfiguration pro Projekt | B · V1 | teilweise | TASK-026 Konfiguration, TASK-044 Tickettypen, Abläufe je Tickettyp, Pflichtfelder je Übergang, eigene Felder mit Entwurf und Veröffentlichung, TASK-052 und 053 (Behebungen), Rechte je Gruppe (TASK-025) | Formulare und Automationen je Projekt gibt es nicht (TASK-044 schließt sie aus; Automationssprache bleibt OPEN-007). |
| REQ-ORG-004 Projektvorlagen und Projektlebenszyklus | V · V1 | nicht umgesetzt | Nur das Archivieren von Tags, Wikiseiten und Anforderungen; für Projekte nicht | Projektvorlagen, Archivieren und Wiederöffnen von Projekten fehlen. Auswirkungen auf neue Mails, Zeitbuchungen und KI Vorschläge sind nicht festgelegt. |
| REQ-PROD-001 Eigenständiges Produkt | B · V1 | umgesetzt | TASK-032 Funktionsinventar (docs/FUNCTION_INVENTORY.md); eigene Codebasis unter backend/ und frontend/ | Keine. Das Inventar behauptet keine volle Funktionsgleichheit mit Easy8. |
| REQ-PROD-002 Vollständiger Arbeitsablauf in Version 1 | B · V1 | teilweise | Bausteine abgenommen: Mail Eingang und Antwort (TASK-057, 058), Zeit (TASK-069), Portal (TASK-076), Wiki (TASK-093), Anforderungen mit Tickets (TASK-096, 097), Git (TASK-111, 112), KI (TASK-126, 127); Demodaten (TASK-031, 076, 094, 098, 113) | Ein Ticket lässt sich nicht mit einer Wikiseite verknüpfen (nur über eine Anforderung). Kommentare und Ticket Beziehungen fehlen (siehe REQ-TKT-002, REQ-TKT-003). Die Git Anbindung ist nicht gegen die echten Dienste belegt (REQ-GIT-001). |
| REQ-PROD-004 Moderne und messbar bessere Nutzung | B · V1 | umgesetzt, Nachweis offen | Antwortzeiten gegen Ziele gemessen (TASK-031, TASK-104, TASK-134, siehe unten); Oberfläche mit Tastaturbedienung (TASK-036) | Ein Vergleich von Bearbeitungsdauer und Bedienproblemen mit Easy8 oder Easy Redmine unter gleichen Bedingungen wurde nicht durchgeführt. Der Bericht behauptet keine Überlegenheit. |

### Rechte und Anmeldung

| Anforderung | Zuordnung | Stand | Beleg | Lücke und Entscheidung |
|---|---|---|---|---|
| REQ-ACL-001 Frei definierbare Benutzergruppen | B · V1 | umgesetzt | TASK-025 Rechtekern, TASK-030 Gruppenverwaltung, TASK-040, 041, 043 (Härtung); docs/PERMISSIONS.md | Keine. |
| REQ-ACL-002 Externe Teilnehmer | B · V1 | umgesetzt | TASK-075, 076, 077 Portal mit fester Kundenorganisation; TASK-078 bis 084 (Behebungen der Prüfungen); negative Tests fremder Organisationen | Welche zusätzlichen Sichtbereiche V1 anbietet, ist offen (Organisationssicht ist umgesetzt, weitere nicht). |
| REQ-ACL-003 Feldberechtigungen | B · V1 | umgesetzt | TASK-025, 027, 044 Feldrechte für Lesen und Schreiben getrennt; Historie, Suche, KI und Portal beachten sie (TASK-042, 029, 126, 076) | Feldrechte an Exporten und Benachrichtigungen: Es gibt außer dem CSV der Zeiten keine Exporte und keine Benachrichtigungen (siehe dort). |
| REQ-ACL-004 Einheitliche Durchsetzung | V · V1 | umgesetzt | TASK-025 zentrale Durchsetzung im Backend, TASK-043 Prüfung beim Commit, alle Fachmodule über denselben Port | Keine. |
| REQ-ACL-005 Nachvollziehbare Verwaltung | V · V1 | umgesetzt, mit Grenze | TASK-025 und 043 Protokoll der Rechte (`GET /api/v1/permissions/audit`), TASK-045 Protokoll der Konten, Audit je Modul | Aufbewahrungsfrist der Protokolle nicht festgelegt (OPEN-014, OPEN-016). |
| REQ-AUTH-001 Interne Konten | B · V1 | umgesetzt, mit Grenze | TASK-024 lokale Konten mit Einmalpasswort und Pflichtwechsel, TASK-045 Verwaltung, TASK-037, 039 bis 041 | Wiederherstellung nur durch Zurücksetzen der Administration; Selbstbedienung per Mail ist nicht gewählt (DEC-058). |
| REQ-AUTH-002 LDAP | B · V1 | umgesetzt | TASK-046 LDAP Anmeldung, TASK-047 unverzichtbare lokale Verwaltung, TASK-048 bis 050 (Behebungen); Lauf gegen einen LDAP Dienst in den Tests | Keine Gruppenzuordnung und keine Synchronisierung aus dem Verzeichnis (TASK-046 schließt sie aus). Kein Lauf gegen das LDAP des Kunden. |
| REQ-AUTH-003 Erweiterbare Anmeldeverfahren | B · V1 Architektur | umgesetzt | TASK-024 und 039 Trennung von Identität, Rechten und Anmeldeanbieter; LDAP als zweiter Anbieter ohne Änderung der Fachmodule (TASK-046) | Keine. |
| REQ-AUTH-005 Konfigurierbare automatische Abmeldung | B · V1 | umgesetzt | TASK-024 feste Dauer seit der Anmeldung, 24 Stunden Vorgabe (DEC-052), TASK-040 Recht `session_duration.manage`, Prüfung beim Commit (TASK-043) | Keine. |

### Tickets, Tags und Suche

| Anforderung | Zuordnung | Stand | Beleg | Lücke und Entscheidung |
|---|---|---|---|---|
| REQ-SRCH-001 Performante Suche ab V1 | B · V1 | umgesetzt, Nachweis offen | TASK-029 Ticket und Projektsuche, TASK-102 bis 110 Wiki, Anforderungen, Übersicht und Schnellsuche mit Messung; Laufzeitbeleg in docs/DEMO.md | Messung auf der Referenzhardware: siehe Abschnitt Messung. Laufzeit der Suchprojektion bei langen Folgen großer Sigma (TASK-151) ist eine blockierte Folgeaufgabe ohne Auftrag. Dateiinhalte sind später (DEC-050). |
| REQ-TAG-001 Umfangreiches Tag-System ab V1 | B · V1 | umgesetzt | TASK-028 Kern, TASK-072 Pflege, Zusammenführen, Vorschläge, TASK-073 Massenänderung und Filter, TASK-077 Tags im Portal, TASK-086 (Behebungen) | Zusammenführen zwischen Katalogen und Massenänderung von Projekten sind ausgeschlossen. |
| REQ-TKT-001 Ticketbearbeitung | B · V1 | umgesetzt | TASK-027 Ticketkern, TASK-044 Typen und Abläufe, TASK-030 Oberfläche, TASK-052 und 053 | Keine. |
| REQ-TKT-002 Beziehungen und Hierarchien | V · V1 | teilweise | Ticket mit Anforderung (TASK-097), mit Git Einträgen (TASK-112), mit Zeitbuchungen (TASK-069) | Verknüpfung von Tickets untereinander, Unteraufgaben, Abhängigkeiten und die Verknüpfung eines Tickets mit einer Wikiseite fehlen. |
| REQ-TKT-003 Kommentare und Anhänge | V · V1 | teilweise | Dateien: TASK-051, 053 (Anhänge, 25 MB, Sperrliste, nur Download); Zielgruppe intern oder Kunde bei Antworten und Anhängen des Portals (TASK-076, 079, 080, 083) | Kommentare und interne Notizen an Tickets gibt es nicht. Kein Virenscanner (OPEN-014). |
| REQ-TKT-004 Finden und Bearbeiten | V · V1 | teilweise | Suche und Filter über die Rechte (TASK-029, 102 bis 110), Tagfilter (TASK-073), Listenansicht (TASK-030), Sortierung der Ticketliste | Gespeicherte Ansichten fehlen. |
| REQ-TKT-005 Änderungen und Benachrichtigungen | V · V1 | teilweise | Historie mit Urheber und Zeitpunkt (TASK-027, 042), Versionskonflikte, unklarer SMTP Status erfasst und geklärt (TASK-058, 062 bis 064) | Benachrichtigungen an Personen (Mail oder in der Anwendung) gibt es nicht; die Eskalation zeigt sich nur in der Liste „SLA Eskalationen“ und am Ticket. |

### Zeit

| Anforderung | Zuordnung | Stand | Beleg | Lücke und Entscheidung |
|---|---|---|---|---|
| REQ-TIME-001 Zeit auf Arbeit buchen | B · V1 | umgesetzt | TASK-069 Buchung, Korrektur, Storno, Versionen; TASK-092 (Behebungen) | Keine. |
| REQ-TIME-002 Auswerten und weitergeben | V · V1 | umgesetzt | TASK-069 und 092 Auswertung nach Person, Projekt, Zeitraum; CSV Export mit denselben Rechten | Keine. |

### Helpdesk und Servicefristen

| Anforderung | Zuordnung | Stand | Beleg | Lücke und Entscheidung |
|---|---|---|---|---|
| REQ-HD-001 IMAP und SMTP | B · V1 | umgesetzt | TASK-057 IMAP Eingang mit Prüfwarteschlange, TASK-058 Antworten über SMTP, TASK-059 bis 064 (Behebungen), TASK-082 und 085 Mailvorlage | Antworten ohne Anhänge und ohne Entwürfe. Lauf gegen einen echten Mailanbieter nicht erfolgt; die Tests laufen gegen GreenMail und einen nachgebauten Server. Eine spezielle Microsoft 365 Anbindung ist nicht Teil von V1. |
| REQ-HD-002 Zuordnung und Wiederholungen | V · V1 | umgesetzt, mit Grenze | TASK-057 bis 063 Zuordnung, Wiederholungen, Prüfwarteschlange; TASK-067 und 088 neue Kundenantworten sichtbar | Neue Kundenantworten öffnen ein Ticket nicht selbst wieder und lösen keine Benachrichtigung aus (TASK-067 schließt das aus). |
| REQ-HD-003 SLA Fristen | B · V1 | umgesetzt, mit Grenze | TASK-068 Fristuhren für erste Antwort und Lösung mit Pause, Regeln, Priorität; docs/HELPDESK_SLA.md | Fristwerte und Berechnungsregeln sind die am 30. Oktober 2026 von Holger bestätigten Vorschläge (OPEN-008). Berichte über Fristen gibt es nicht. |
| REQ-HD-004 Geschäftszeiten | B · V1 | umgesetzt | TASK-068 Kalender mit Zeitzone, Ausnahmen und Zeitumstellung | Keine. |
| REQ-HD-005 Eskalationen | B · V1 | teilweise | TASK-070 und 071 Stufen, Überwachung `sla.watch`, Liste und Hinweis am Ticket; TASK-054 bis 056, 065, 066 Hintergrundaufträge | Die Eskalation sendet keine Mail und keine Benachrichtigung; Empfänger sind nur Mitglieder einer Gruppe, die die Liste lesen. Automatische Zuweisung oder Statuswechsel fehlen (TASK-070 schließt sie aus). |

### Kundenportal

| Anforderung | Zuordnung | Stand | Beleg | Lücke und Entscheidung |
|---|---|---|---|---|
| REQ-PORTAL-001 Kundenanfragen | B · V1 | umgesetzt | TASK-075 bis 077 Anfragen, Gespräch, Tags; TASK-078 bis 084 und 087 (Behebungen), TASK-081 Auftritt | Keine. |
| REQ-PORTAL-002 Freigegebenes Wissen | V · V1 | nicht umgesetzt | Wikiseiten haben eine Veröffentlichung für interne Leser (TASK-093, 094) | Veröffentlichte Dokumentation im Portal fehlt (TASK-093 und 094 schließen das Portalwiki aus). |
| REQ-PORTAL-003 Zugang und Kontoanlage | B · V1 | umgesetzt | TASK-075 lokale Portalkonten mit Einmalpasswort und Pflichtwechsel, TASK-078 bis 080, 083, 084 | Keine. |

### Wiki und Anforderungen

| Anforderung | Zuordnung | Stand | Beleg | Lücke und Entscheidung |
|---|---|---|---|---|
| REQ-DOC-001 Moderne Textbearbeitung | B · V1 | umgesetzt | TASK-093 Tiptap Editor mit vom Server geprüftem Dokument, Bilder im Dateispeicher, TASK-164 volle Breite | Import und Export von Wikiseiten sind nicht Teil von V1. |
| REQ-DOC-002 Versionen und Bearbeitungskonflikte | B · V1 | umgesetzt | TASK-093 gemeinsamer Entwurf mit If-Match, ausdrückliche Veröffentlichung, Historie und Vergleich | Keine. |
| REQ-DOC-003 Optionale Sprachfassungen | B · V1 | umgesetzt | TASK-094 und 095 Sprachfassungen Deutsch und Englisch mit Rückfallregel | Weitere Sprachen und automatische Übersetzung sind ausgeschlossen. |
| REQ-DOC-004 Wissensstruktur und Auffindbarkeit | V · V1 | umgesetzt | TASK-093 Seitenbaum, Verschieben, Archiv; TASK-102 bis 110 Suche über Wiki | Keine. |
| REQ-REQ-001 Strukturierte Anforderungen | B · V1 | umgesetzt | TASK-096 Anforderungen mit Abnahmekriterien, TASK-098 eigene Felder, TASK-099 bis 101 (Behebungen) | Keine. |
| REQ-REQ-002 Einfacher Freigabestatus und Historie | B · V1 | umgesetzt | TASK-096 Freigabe genau der gezeigten Revision, Historie, Vergleich | Keine. |
| REQ-REQ-003 Nachvollziehbare Umsetzung | B · V1 | umgesetzt | TASK-097 Verknüpfung mit Tickets und Wikiseiten, TASK-112 Git Einträge | Keine. |

### Git

| Anforderung | Zuordnung | Stand | Beleg | Lücke und Entscheidung |
|---|---|---|---|---|
| REQ-GIT-001 GitHub und GitLab | B · V1 | umgesetzt, Nachweis offen | TASK-111 Anbieter und OAuth, TASK-112 Verknüpfungen, TASK-113 Lauf gegen ein echtes GitLab 16 mit eigener CA, TASK-114 bis 124 (Behebungen) | Der Nachweis gegen GitHub.com und GitLab.com mit registrierten Anwendungen steht aus (DEC-169, Kriterium 2 von TASK-113): Holger muss je eine Anwendung registrieren. Offen ist außerdem, ob GitHub einem Zugang ohne Installation der App ein öffentliches Repository zeigt (docs/GIT_MIGRATION.md). |
| REQ-GIT-002 Anzeige ohne Schreibaktionen | B · V1 | umgesetzt | TASK-111, 112 nur lesende Rechte, Prüfung des Zugriffs vor jeder Anzeige, Verhalten bei Entzug (TASK-114 bis 124) | Keine. |
| REQ-GIT-003 Erweiterbare Integration | B · V1 Architektur und später | umgesetzt | TASK-111 und 113 getrennte Anbieter, Zuordnung und Anzeige; keine Schreibaktionen | Keine. |

### Sprache, Auftritt und Bedienung

| Anforderung | Zuordnung | Stand | Beleg | Lücke und Entscheidung |
|---|---|---|---|---|
| REQ-BRAND-001 Unternehmensauftritt | B · V1 | umgesetzt | TASK-036 Akzentfarbe und Logo, TASK-081 Name, Anmeldeseite, Portal und Vorschau, TASK-087 bis 090 (Behebungen), TASK-152 und 154 Beispiellogo | Keine. |
| REQ-BRAND-002 Vorlagen und spätere PDF Ausgaben | B · V1 E-Mails und später PDFs | umgesetzt | TASK-082 und 085 Mailvorlage „Antwort an Kunden“ mit Vorschau, Platzhaltern, Rückfall und Sprache | PDF Ausgaben und weitere Mailarten sind später. |
| REQ-I18N-001 Deutsch und Englisch | B · V1 | umgesetzt | TASK-023 Übersetzungsgerüst, TASK-030 Oberfläche in Deutsch und Englisch, Portal, Anmeldung, TASK-082 Mailvorlage je Sprache, TASK-094 Wiki | Keine. |
| REQ-I18N-002 Erweiterbare Sprachpakete | B · V1 Architektur | umgesetzt, mit Grenze | TASK-023 Sprachpakete getrennt von der Fachlogik; der Test `an additional test language works through the registry` belegt den Weg mit Polnisch als Testsprache ohne Änderung an Komponenten (frontend/README.md) | Keine zusätzliche Sprache ist ausgeliefert. Das Kriterium zu kundenseitig übersetzbaren Bezeichnungen von Feldern, Status und Typen der Fachkonfiguration ist nicht bewertet und nicht belegt. |
| REQ-I18N-003 Regionale Darstellung | B · V1 | teilweise | Datum, Zahl und Dauer folgen der gewählten Sprache (frontend/src/i18n/format.ts), gespeicherte Zeitpunkte als ISO 8601, Zeiten ohne Zeitzoneneinfluss (TASK-069) | Eine eigene Zeitzoneneinstellung je Person fehlt; Zeitpunkte erscheinen in der Zeitzone des Browsers. |
| REQ-UX-001 Verständliche und zugängliche Bedienung | V · V1 | umgesetzt, mit Grenze | TASK-023, 030, 036 Bedienung mit Tastatur, Fokusführung, Beschriftungen; Browsertests in beiden Sprachen mit Tastatur (Workflow Frontend) | Ein verbindlicher Barrierefreiheitsstandard, die unterstützten Browser und Mindestansichten sind nicht festgelegt; eine Prüfung gegen WCAG ist nicht erfolgt. |

### KI

| Anforderung | Zuordnung | Stand | Beleg | Lücke und Entscheidung |
|---|---|---|---|---|
| REQ-AI-001 Nutzen pro Anwendungsfall planen | B · Planung und V1 | umgesetzt, Nachweis offen | TASK-126 Zusammenfassung und Antwortentwurf, TASK-127 Anforderungsprüfung und Wiki Überarbeitung, docs/AI_USE_CASES.md; Portalnutzer ausgeschlossen (TASK-141) | Die Qualitätsprüfung je Anwendungsfall fehlt: Prüfsatz und Lauf gegen ein lokales Modell sind nicht vorhanden (TASK-128, siehe REQ-AI-009). |
| REQ-AI-002 Vom Administrator gepflegte Skills | B · V1 | umgesetzt | TASK-125, 129, 130, 138 Skills je Anwendungsfall und Sprache mit Entwurf, Aktivierung und Probelauf | Keine. |
| REQ-AI-003 Anbieter und Modelle konfigurieren | B · V1-Konfiguration; Lieferreihenfolge der drei Anbieter offen | umgesetzt, mit Grenze | TASK-125 Anbieter OpenAI, Anthropic und Ollama über HTTP mit verschlüsselten Schlüsseln, ein Modell je Anwendungsfall | Lauf gegen die echten Anbieter fehlt (TASK-128 blockiert). Keine Ersatzmodelle (siehe REQ-AI-007). |
| REQ-AI-004 Vorschläge und ausdrückliche Bestätigung | B · Für jede ausgelieferte KI-Funktion | umgesetzt | TASK-126 und 127 Vorschau, Kopieren, Einfügen nur in den Editor, Senden nur über die bestehende Bestätigung; Wiederholungen der Prüfungen TASK-141 bis 165 | Keine. |
| REQ-AI-005 Rechte und Quellen | V · Ab erster KI-Funktion | umgesetzt | TASK-126, 127, 141 bis 165 Kontext nur aus lesbaren Quellen, Rechte an den Routen | Keine. |
| REQ-AI-006 Kontrollierte Ausführung | V · Ab erster KI-Funktion | umgesetzt | TASK-126, 127 Prüfung unmittelbar vor der Übernahme, strenger Parser, Platzhalter; TASK-143 bis 165 | Keine. |
| REQ-AI-007 Datenwege und Ausfälle | V · Ab erster KI-Funktion | teilweise | TASK-125, 129, 130 Datenwege, Grenzen, Zeitüberschreitung, Ausfall ohne Wirkung auf den Kern | Ersatzmodelle sind ausgeschlossen (DEC-156); die Bewertung eines Ollama Endpunkts nach Betriebsart gehört zu TASK-128. |
| REQ-AI-008 Versionen und Nachvollziehbarkeit | V · Ab erster KI-Funktion | teilweise | TASK-125, 129, 130 Skills mit Versionen und Probelauf, Aufzeichnung ohne Inhalt, Limits | Der Betrieb mit Prüfsatz fehlt (TASK-128). |
| REQ-AI-009 Prüffälle je Anwendungsfall | V · Ab erster KI-Funktion | nicht umgesetzt | Tests gegen nachgebaute Anbieter in den Modulen `ai` und `assist` (Prüffälle A01 bis A16 sind in docs/AI_USE_CASES.md beschrieben) | Der Prüfsatz mit zehn Fällen je Funktion und Sprache, die Auswertung mit 80 Prozent Zielwert und der Lauf gegen ein lokales Ollama fehlen (TASK-128, blockiert). |

### Schnittstellen, Architektur und Daten

| Anforderung | Zuordnung | Stand | Beleg | Lücke und Entscheidung |
|---|---|---|---|---|
| REQ-API-001 API von Anfang an | B · V1 | umgesetzt | OpenAPI Verträge in contracts/ je Modul, geprüft in der CI; gleiche Rechte wie die Oberfläche | Keine. |
| REQ-API-002 Integrationen erweitern | V · V1 Architektur | umgesetzt | Abgegrenzte Schnittstellen für Mail (helpdesk), Git, Anmeldung (identity, LDAP) und KI (ai); je Modul ein Vertrag | Keine. |
| REQ-ARCH-002 Prüffähige Modulgrenzen | B · V1 Architektur | umgesetzt | TASK-022 und 035 modularer Monolith mit geprüften Modulgrenzen (Spring Modulith Prüfung in den Backend Tests) | Keine. |
| REQ-DATA-001 PostgreSQL | B · V1 | umgesetzt | TASK-022 PostgreSQL mit Flyway; Sicherung und Wiederherstellung geprüft (TASK-131); Image mit PostgreSQL 18.6 | Keine. |
| REQ-DATA-002 Weitere Datenbanken vorbereiten | B · V1 Architektur | umgesetzt | datenbankspezifische Teile sind abgegrenzt (Migrationen, Volltext und Trigramm Index in PostgreSQL) | Keine Zusage eines Treiberwechsels. |
| REQ-DATA-003 Dauerhafte Dateien | V · V1 | umgesetzt | TASK-051 Dateispeicher auf einem Volume, TASK-131 und 135 Sicherung mit Dateimanifest | Keine. |
| REQ-DATA-004 Aufbewahrung und Löschung | V · V1 | teilweise | Sicherungen werden nach 14 Tagen aufgeräumt (DEC-161); technische Bereinigungen (Uploadreste, verworfene Vorschläge nach 24 Stunden, Inhalte entfernter Anhänge nach 7 Tagen) | Das übergreifende Lösch und Aufbewahrungskonzept für Fachinhalte, Protokolle, Mails und KI Inhalte ist nicht entschieden (OPEN-016); keine automatische Löschung dieser Inhalte aktiv. |
| REQ-MIG-002 Migration vorbereiten | V · V1 Architektur und früh danach | teilweise | Stabile Kennungen aller Fachobjekte sind vorhanden; Planung von Herkunftsbezug, Zuordnungen und Importgrenze in docs/GIT_MIGRATION.md (Abschnitt „Erster Import nach V1: Redmine“) | Herkunftskennungen sind weder als Felder noch als Schnittstelle vorhanden, der Import ist nicht Teil von V1 (REQ-MIG-001). Ob der V1 Anteil damit erfüllt ist, entscheidet Holger (Entscheidung 15). |

### Betrieb, Sicherheit und Leistung

| Anforderung | Zuordnung | Stand | Beleg | Lücke und Entscheidung |
|---|---|---|---|---|
| REQ-OPS-001 Docker Auslieferung | B · V1 | umgesetzt, Nachweis offen | TASK-031 Vorführimage, TASK-132 Installation und Update aus veröffentlichten Images (deploy/compose.yaml, docs/INSTALL.md), Release v0.1.0 vom 18. Dezember 2026 | Die Pakete in der GitHub Container Registry sind noch privat; eine reproduzierbare Installation bei einem Kunden ist erst belegt, wenn Holger sie freigibt und die Installation von dort durchgespielt ist (Entscheidung 14). |
| REQ-OPS-002 Wartung durch Anbieter oder Kunden | B · V1 | umgesetzt | TASK-132 Zuständigkeiten, Betriebsinformationen und Anleitung in docs/INSTALL.md; keine eingebauten Zugangsdaten | Keine. |
| REQ-OPS-003 Internetzugang | B · V1 | umgesetzt | TASK-132 Liste der ausgehenden Verbindungen und Proxy (docs/INSTALL.md, Abschnitt „Ausgehende Verbindungen“); keine Telemetrie | Keine. |
| REQ-OPS-004 Sicherung und Wiederherstellung | B · V1-Planungsziele; Verfahren vorgeschlagen | umgesetzt, Nachweis offen | TASK-131, 135 bis 137, 139, 140, 146, 156 Sicherung mit restic auf ein SFTP Ziel, Wiederherstellung in eine frische Umgebung, Übung mit Datenverlust und Wiederanlaufzeit (Workflow Restore) | Der Nachweis mit dem vollen Ticketbestand und die Hochrechnung der Dateizeit stehen im Abschnitt Wiederherstellung. |
| REQ-OPS-005 Updates und Schemaänderungen | V · V1 | umgesetzt, Nachweis offen | TASK-132, 136, 137, 139, 140, 146, 156 Update mit Datenerhalt, Rückweg, Prüfung der Veröffentlichung (Workflow Update, Release) | Das Update von der veröffentlichten Version v0.1.0 auf den Freigabestand wird mit dem Workflow Update auf diesem Stand belegt. |
| REQ-OPS-006 Betriebszustand und Fehler | V · V1 | umgesetzt, mit Grenze | TASK-133 Seite „Betrieb“, Überwachungsendpunkt, Befehle `backup-status` und `diagnostics`; TASK-054 bis 056 Aufträge | Kein Alarmversand durch das Produkt (ausgeschlossen): Regeln für die Benachrichtigung bei einem Fehler legt der Betreiber außerhalb fest und wertet den Überwachungsendpunkt selbst aus. |
| REQ-PERF-001 Referenzlast | B · V1 | umgesetzt, Nachweis offen | TASK-031 Referenzbestand mit 90.000 Tickets; TASK-134 vollständiges T15 Profil | Siehe Abschnitt Messung. |
| REQ-PERF-003 Messbare Antwortzeiten | V · V1 | umgesetzt, Nachweis offen | TASK-031, 104, 110 Messungen gegen die Ziele aus OPERATIONS.md; TASK-134 Messung auf dem Läufer | Die Ziele aus OPEN-014 hat Holger am 28. Dezember 2026 bestätigt (DEC-205). |
| REQ-SEC-001 Sicherheitsanforderungen | V · V1 | teilweise | Negative Zugriffstests in den Modulen, geprüfte Uploads (TASK-051), HTML Prüfung des Servers (TASK-093), SSRF Grenzen der ausgehenden Verbindungen (TASK-111, 125), getrennte Datenbankrollen und Geheimnisse (TASK-136, 137) | Die verlangte Prüfung der Bedrohungen vor dem Kundeneinsatz fehlt: eine eigene Bedrohungsanalyse und ein Test durch Dritte sind nicht gemacht (Entscheidung 13). Schwachstellenprüfung der Abhängigkeiten siehe Abschnitt Schwachstellen. |

## Anforderungen ohne V1 Umfang

Diese Anforderungen sind Planung, spätere Ausbaustufe oder Regel der Entwicklung. Sie sind keine Lücke von V1, werden aber hier genannt, damit keine unerwähnt bleibt.

| Anforderung | Zuordnung | Behandlung |
|---|---|---|
| REQ-PROD-003 Erweiterungen vorab planen | B · Planung | Planungsanforderung erledigt: docs/FUNCTION_INVENTORY.md und ROADMAP.md (TASK-032) |
| REQ-ORG-002 Spätere Mandantenfähigkeit vorbereiten | B · Planung und später | Planung und später: der Unternehmenskontext steht in Modulen und Tabellen; die Isolation mehrerer Unternehmen gehört nicht zu V1 |
| REQ-AUTH-004 Zweiter Faktor | B · Früh danach | Früh danach (DEC-041): Zwei Faktor Anmeldung folgt nach V1 |
| REQ-TIME-003 Erweiterungen der Zeiterfassung | V · Später oder gesondert priorisieren | Später: Timer, Freigaben, Abrechnung |
| REQ-REQ-004 Formale Anforderungsstände | B · Später | Später: formale Anforderungsstände und Änderungsanträge |
| REQ-ARCH-001 Frontend und Backend | B · Planung | Planungsanforderung erledigt: Java mit Spring Boot, React mit TypeScript (DEC-039, 042) |
| REQ-PERF-002 RAM und Speicherbudget | B · Planung | Planung: Fünfjahresrechnung in docs/OPERATIONS.md, Messwerte siehe Abschnitt Messung |
| REQ-PERF-004 Getrennte KI Dimensionierung | V · Ab lokaler KI-Anbindung | Auslöser noch nicht erreicht: der Ollama Adapter (TASK-125) ist abgenommen, aber ein lokaler Betrieb ist nicht belegt; der Lauf gegen ein lokales Ollama gehört zu TASK-128 (blockiert, Entscheidung 7). Eine Hardwareempfehlung für den Modellbetrieb gibt es nicht; mit TASK-128 ist sie zu bewerten |
| REQ-MIG-001 Migration zeitnah nach Version 1 | B · Früh danach | Früh danach (DEC-041): Redmine Import folgt nach V1 |
| REQ-EXT-001 Weitere Fachmodule bewerten | B · Planung für die Roadmap | Planung für die Roadmap erledigt (docs/FUNCTION_INVENTORY.md) |
| REQ-DEV-001 Gemeinsame Projektregeln | B · Planung und Entwicklung | Entwicklungsregel, erfüllt durch AGENTS.md und CLAUDE.md |
| REQ-DEV-002 Zentrale Aufgaben und Ergebnisse | B · Planung und Entwicklung | Entwicklungsregel, erfüllt durch TODO.md, DONE.md und das Aufgabenbrett |
| REQ-DEV-003 Gleichzeitige Arbeit koordinieren | V · Vor paralleler Entwicklung | Entwicklungsregel, erfüllt durch das Reservierungsverfahren in AGENTS.md |
| REQ-DEV-004 Fachliche Abnahme | B · Alle Lieferstände | Entwicklungsregel: Holger nimmt fachlich ab (Bedingung 7 der Freigaberegel) |
| REQ-DEV-005 Nachvollziehbare Änderungen | V · Entwicklungsdetails; Review-Weg durch DEC-040 bestätigt | Entwicklungsregel, erfüllt durch Pull Requests mit Prüfberichten unter docs/REVIEW_* |

## Entscheidungen für Holger

Für jeden Punkt gilt: nachholen (neue Aufgabe), als Abweichung von V1 bestätigen (DECISIONS.md) oder aus V1 herausnehmen (REQUIREMENTS.md mit Begründung). Die Reihenfolge ist die der Anforderungen. **Entschieden am 28. Dezember 2026 (DEC-205):** Holger hat zu den Punkten 1 bis 14 die Empfehlungen der Entscheidungsvorlage angenommen („Alles wie empfohlen“). Je Punkt steht der Beschluss am Ende des Eintrags. Nachgeholt ist noch nichts; jede Aufgabe braucht ihre eigene Reservierung.

1. **Kommentare und interne Notizen an Tickets** (REQ-TKT-003). Fehlt ganz; Antworten des Supports und Beiträge des Kunden gibt es nur im Gespräch des Helpdesks. **Entschieden (DEC-205):** Nachholen. Offen für den Entwurf: ob kundensichtbare Kommentare und die Beiträge des Portalgesprächs dasselbe sind.
2. **Beziehungen zwischen Tickets**, Unteraufgaben, Abhängigkeiten und die Verknüpfung eines Tickets mit einer Wikiseite (REQ-TKT-002). **Entschieden (DEC-205):** Nachholen ohne Unteraufgaben und Hierarchien (diese als Abweichung).
3. **Benachrichtigungen** an Personen über Mail oder in der Anwendung (REQ-TKT-005) und der Versand von Eskalationen (REQ-HD-005). Beides ist in allen bisherigen Aufträgen ausgeschlossen worden. **Entschieden (DEC-205):** Nachholen als Mail in Stufe 1 (Zuweisung, neue Kundenantwort, SLA Eskalation), nach den Kommentaren; Einstellungen je Person und Anzeige in der Anwendung als Abweichung.
4. **Gespeicherte Ansichten** der Ticketliste (REQ-TKT-004). **Entschieden (DEC-205):** Als Abweichung bestätigt; es gelten die festen Ansichten aus TASK-181.
5. **Formulare und Automationen je Projekt** (REQ-ORG-003) und **Projektvorlagen, Archivieren und Wiederöffnen von Projekten** (REQ-ORG-004). **Entschieden (DEC-205):** Geteilt: Archivieren und Wiederöffnen von Projekten nachholen; Formulare, Automationen und Projektvorlagen als Abweichung.
6. **Dokumentation im Portal** (REQ-PORTAL-002). **Entschieden (DEC-205):** Als Abweichung bestätigt.
7. **KI Prüfsatz, Demodaten und Lauf gegen ein lokales Ollama** (TASK-128, REQ-AI-009 und Teile von REQ-AI-003, 007, 008): blockiert ohne Auftrag. **Entschieden (DEC-205):** Nachholen; Holger stellt einen Ollama Rechner und wählt das Modell.
8. **Aufbewahrung und Löschung** (REQ-DATA-004, OPEN-016): für Sicherungen gilt eine Aufbewahrung von 14 Tagen (DEC-161); für Fachinhalte, Protokolle, Mails und KI Inhalte sind keine Regeln entschieden und keine automatische Löschung aktiv. **Entschieden (DEC-205):** Als Abweichung bestätigt, mit einer kurzen Beschreibung, was wo liegt und was sich von selbst löscht.
9. **Zeitzone je Person** (REQ-I18N-003). **Entschieden (DEC-205):** Als Abweichung bestätigt; die Regel „Zeiten erscheinen in der Zeitzone des Browsers“ wird dokumentiert.
10. **Barrierefreiheit** (REQ-UX-001): kein verbindlicher Standard, keine Prüfung gegen WCAG, unterstützte Browser und Mindestansichten nicht festgelegt. **Entschieden (DEC-205):** Nachholen als Festlegen und Messen: WCAG 2.1 Stufe AA, jeweils aktuelle Versionen von Chrome, Edge, Firefox und Safari, kleinste Breite 360 Pixel, automatische Prüfung und Tastaturprobe.
11. **Git Nachweis gegen GitHub.com und GitLab.com** (REQ-GIT-001, DEC-169): Sie registrieren je eine Anwendung nach dem Abschnitt „Einrichtung und Betrieb“ in [GIT_MIGRATION.md](GIT_MIGRATION.md) und tragen Kennung und Geheimnis in den Demoinstanzen ein; erst dann lässt sich der Nachweis führen. Offen ist auch, ob GitHub einem Zugang ohne Installation der App ein öffentliches Repository zeigt. **Entschieden (DEC-205):** Nachholen, sobald Sie die Anwendungen registriert haben.
12. **Vergleich mit Easy8 oder Easy Redmine** (REQ-PROD-004): Bedienversuch und Vergleichsmessung nicht durchgeführt. **Entschieden (DEC-205):** Aus V1 gestrichen und in den Pilot verlegt.
13. **Bedrohungsanalyse** (REQ-SEC-001) und **Schwachstellenprüfung** (Bedingung 6). Erstens der kritische Fund in `vite` ist mit TASK-171 behoben (Version auf 8.3.8 angehoben, `npm audit` ohne Fund einschließlich Entwicklung); Sie müssen dazu nichts mehr entscheiden. Zweitens Dependabot Meldungen und Code Scanning für Maven Abhängigkeiten und Images: Sie aktivieren sie unter Settings, Code security; erst dann gibt es einen Nachweis. **Entschieden (DEC-205):** Dependabot und Code Scanning schalten Sie ein; die Bedrohungsanalyse wird nachgeholt; die Prüfung durch Dritte ist als Abweichung bis zur ersten Kundenzusage bestätigt.
14. **Pakete in der GitHub Container Registry** (REQ-OPS-001): die Images von v0.1.0 sind noch privat; für eine Installation beim Kunden müssen sie öffentlich oder mit Zugang lesbar sein. **Entschieden (DEC-205):** Öffentlich stellen, nach einer Prüfung der Images auf Internes.
15. **Anteil „V1 Architektur“ der Migration** (REQ-MIG-002): stabile Kennungen sind vorhanden, Herkunftskennungen und eine Importschnittstelle nicht. **Entschieden am 22. Dezember 2026:** für V1 bleibt es, wie es in der Tabelle steht (Holger: „15 für V1 passt es wie es ist“).
16. **Ziel der Mailverarbeitung** (REQ-HD-001, REQ-PERF-003): **entschieden am 22. Dezember 2026:** das Ziel ist p95 höchstens 120 Sekunden einschließlich Abruf (vorher 60), das Abrufintervall bleibt bei 60 Sekunden (Holger: „17 und 16 ziel auf 2 minuten erhöhen, das sollte auch reichen, gibt aber dem system mehr luft“). Grund: Bei zufällig eintreffenden Mails liegt das 95. Perzentil strukturell bei 57 bis 61 Sekunden; das alte Ziel wurde nur zufällig eingehalten (siehe „Alle Läufe mit Mail und Eskalation“).
17. **Ziel für die SLA Überwachung** (REQ-PERF-003): **entschieden am 22. Dezember 2026:** p95 höchstens 120 Sekunden nach Fälligkeit (vorher 60); `sla.watch` läuft weiter einmal in der Minute. Gleiche Begründung wie bei 16.

Die Zielwerte der Leistung (OPEN-014) hat Holger am 28. Dezember 2026 in der Fassung dieses Berichts bestätigt (DEC-205); der Bericht vergleicht mit ihnen.

## Messung, Wiederherstellung, Update und Schwachstellen

Die Messungen, die Wiederherstellung und der Browserlauf stammen aus dem Lauf 51003364804 des Workflows „Reference measurement“ (Profil `full`, Label `measure-full`) auf dem Pull Request #431 von TASK-169; gemessen wurde dessen Merge Stand 328196b (Kopf 9c1910a auf `main` 9857e54). Die Rohausgaben stehen unter [`docs/measurements/task-169/`](measurements/task-169/). **Gemessener Code:** Dieser Lauf hat das Werkzeug nach den Änderungen von TASK-169 gemessen, also mit der Trefferregel im Browserlauf, den getrennten Grenzen, den geprüften Kennungssuchen, den Zielen von 120 Sekunden und 20 Proben der Eskalation; der Lauf ist der erste Volllauf mit der Trefferregel des Browserlaufs. Spätere Änderungen betreffen nur Dokumente. Der Volllauf davor (Lauf 50790452160 auf aba48f1, Pull Request #428, Rohdaten unter [`docs/measurements/task-168/`](measurements/task-168/)) wurde **ohne die Trefferregel des Browserlaufs** gemessen und ist durch diesen Lauf ersetzt; die Messung der Anwendung (T15) blieb dabei gleich im Verfahren, die Zahlen unterscheiden sich innerhalb der Streuung (zum Beispiel Mail p95 59,1 s und 59,5 s). Der erste Stand des Berichts (Lauf 50494016128 auf f23e073, Pull Request #425) liegt unter [`docs/measurements/task-134/`](measurements/task-134/). Die Rechner sind die Standardrechner von GitHub für öffentliche Repositories (Ubuntu 24.04, 4 vCPU, 16 GB). Die Zielwerte sind die Vorschläge aus [OPERATIONS.md](OPERATIONS.md) (OPEN-014), am 28. Dezember 2026 von Ihnen bestätigt (DEC-205); für Mailverarbeitung und SLA Eskalation gilt seit dem 22. Dezember 2026 Ihre Entscheidung (120 Sekunden).

### Das vollständige T15 Profil (O14, nach der Schlussprüfung neu gemessen)

Lauf 51003364804 (Profil `full`) auf dem Pull Request #431; Merge Stand 328196b, Ubuntu 24.04, 4 vCPU. Rohausgabe: [`docs/measurements/task-169/t15-full.md`](measurements/task-169/t15-full.md) mit den Einzelwerten aller Mails und Eskalationsstufen.

Bestand: 24 Projekte, 90.043 Tickets, 110 Konten (20 Projekte und 100 Konten des Referenzbestands, dazu 4 Projekte und 10 Konten der Demodaten, die der Drill zuerst einspielt), 1.875 veröffentlichte und 1.962 Entwurfsfassungen im Wiki, 10.001 Anforderungen, 600 Dateien mit 600 MiB (verkleinerter Dateibestand). 15 Sitzungen (12 intern, 3 Portal) mit 5 Sekunden Denkzeit, 10 Minuten Aufwärmen und 30 Minuten Messung, **5.529 Aktionen**, technische Fehlerquote 0, abgewiesen 0. Der Lauf war ein Dienstag (22. Dezember 2026); die Servicefristen laufen rund um die Uhr (Kalender ohne Ruhezeiten, UTC).

**Mix.** Erreicht sind 45,14 Prozent Lesen und Listen, 24,42 Suche und Filter, 15,37 Ändern und Antworten, 10,40 Zeitbuchung und 4,67 Wiki bearbeiten gegen 45 / 25 / 15 / 10 / 5 des Profils; das Werkzeug lässt den Lauf scheitern, wenn eine Klasse mehr als 20 Prozent (mindestens 2 Punkte) vom Profil abweicht. Dem Mix liegen Gewichte je Sitzung zugrunde, die aus den Rechten der Sitzung und dem Anteil der Portalsitzungen so berechnet werden, dass die Summe das Profil trifft (4.375 interne und 1.154 Portalaktionen).

**Hintergrund.** Mailzufuhr zu zufälligen Zeitpunkten (je ein Zeitfenster von 30 Sekunden, ein Postfach über einen eigenen IMAP Server): 79 Mails geplant, 79 vom Mailserver angenommen, 0 Fehler, 79 verarbeitet, 59 davon im Messfenster. Servicefristen: 20 Messproben mit einem Budget von 7 Minuten, also 40 Stufen (80 und 100 Prozent), die alle im Messfenster fällig wurden und alle gespeichert sind (40 von 40); weil die zweite Stufe einer Probe aus der ersten folgt, sind es 20 unabhängige Beobachtungen (siehe „Mail und SLA stehen am Takt“). Zusätzlich fielen 122 Stufen der gemeinsam angelegten Anfragen aus dem Aufbau fällig (gespeichert nach 0 bis 60 s, Median 23 s), die als gleichzeitige Werte nicht zur Klasse zählen. Der Sicherungsdienst lief in der Schleife.

| Messklasse | Messwerte | gültig | abgewiesen | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | Ergebnis |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| Ticketliste | 587 | 587 | 0 | 0 | 3.8 | 5.3 | 13.7 | 500 | Ziel erfüllt |
| Ticketdetail | 794 | 794 | 0 | 0 | 3.5 | 4.5 | 11.7 | 500 | Ziel erfüllt |
| Ticketänderung Speichern | 676 | 676 | 0 | 0 | 5.3 | 6.8 | 12.7 | 1000 | Ziel erfüllt |
| Ticketänderung gesamt | 676 | 676 | 0 | 0 | 8.9 | 11.7 | 24.3 |  |  |
| Suche Kennung | 122 | 122 | 0 | 0 | 7.3 | 10.0 | 28.5 | 200 | Ziel erfüllt |
| Suche ein Wort | 166 | 166 | 0 | 0 | 63.1 | 129.6 | 136.4 | 500 | Ziel erfüllt |
| Suche zwei Wörter | 103 | 103 | 0 | 0 | 37.0 | 119.3 | 137.5 | 500 | Ziel erfüllt |
| Suche häufiger Begriff | 132 | 132 | 0 | 0 | 65.1 | 95.1 | 105.9 | 500 | Ziel erfüllt |
| Suche kurzer Präfix | 96 | 96 | 0 | 0 | 11.9 | 101.2 | 142.6 | 500 | Ziel erfüllt |
| Suche ohne Treffer | 92 | 92 | 0 | 0 | 5.7 | 9.5 | 26.2 | 500 | Ziel erfüllt |
| Suche mit Filtern | 176 | 176 | 0 | 0 | 22.0 | 41.9 | 54.8 | 500 | Ziel erfüllt |
| Komplexe Suche mit Treffern | 50 | 50 | 0 | 0 | 11.9 | 32.7 | 90.3 | 1000 | Ziel erfüllt |
| Komplexe Suche selektiv | 18 | 18 | 0 | 0 | 11.7 | 28.4 | 28.4 | 1000 | Ziel erfüllt |
| Tagvorschlag | 87 | 87 | 0 | 0 | 3.2 | 4.6 | 7.6 | 200 | Ziel erfüllt |
| Wikiseite lesen | 135 | 135 | 0 | 0 | 6.5 | 8.9 | 19.7 | 500 | Ziel erfüllt |
| Wiki ein Wort | 67 | 67 | 0 | 0 | 31.5 | 38.3 | 61.8 | 500 | Ziel erfüllt |
| Wiki Entwürfe | 12 | 12 | 0 | 0 | 29.4 | 37.9 | 37.9 | 500 | Ziel erfüllt |
| Anforderung ein Wort | 46 | 46 | 0 | 0 | 19.0 | 30.1 | 36.5 | 500 | Ziel erfüllt |
| Anforderung Kennung | 27 | 27 | 0 | 0 | 14.5 | 20.4 | 21.6 | 200 | Ziel erfüllt |
| Anforderung mit Filtern | 12 | 12 | 0 | 0 | 8.3 | 10.3 | 10.3 | 500 | Ziel erfüllt |
| Übersicht Alle | 89 | 89 | 0 | 0 | 127.2 | 191.6 | 226.1 | 1000 | Ziel erfüllt |
| Schnellsuche mit Kennung | 55 | 55 | 0 | 0 | 43.2 | 59.1 | 63.1 | 200 | Ziel erfüllt |
| Zeitbuchung | 575 | 575 | 0 | 0 | 9.3 | 11.6 | 22.2 | 1000 | Ziel erfüllt |
| Wiki bearbeiten | 258 | 258 | 0 | 0 | 10.8 | 15.0 | 24.0 | 1000 | Ziel erfüllt |
| Portal Liste | 476 | 476 | 0 | 0 | 4.0 | 6.0 | 14.4 | 500 | Ziel erfüllt |
| Portal Detail | 347 | 347 | 0 | 0 | 5.2 | 7.1 | 17.6 | 500 | Ziel erfüllt |
| Portal Aktivität | 157 | 157 | 0 | 0 | 7.3 | 11.3 | 16.3 | 500 | Ziel erfüllt |
| Portal Antwort | 174 | 174 | 0 | 0 | 4.1 | 5.5 | 8.3 | 1000 | Ziel erfüllt |
| Mailverarbeitung | 59 | 59 | 0 | 0 | 28977.7 | 59517.3 | 61258.8 | 120000 | Ziel erfüllt |
| SLA Eskalation | 40 | 40 | 0 | 0 | 27000.0 | 51000.0 | 55000.0 | 120000 | Ziel erfüllt |

**Ergebnis:** Alle 29 Klassen mit Ziel sind „erfüllt“ nach der Regel des Werkzeugs: mindestens 3 gültige Werte und 30 Prozent der geplanten Zahl je Klasse, höchstens 5 Prozent Fehler und leere Sichten und 10 Prozent Abweisungen je Klasse, jede Klasse mit Werten, p95 im Ziel. Folge der Regel: „Ziel erfüllt“ schließt vereinzelte Fehler einer Klasse (unter 5 Prozent) nicht aus; sie gehen in die Fehlerquote aller Aktionen ein (Grenze 0,5 Prozent), die im Lauf 0 betrug. Die Kennungssuchen („Suche Kennung“, „Anforderung Kennung“, „Schnellsuche mit Kennung“) zählen nur Antworten, die das gesuchte Objekt enthalten; die freien Suchen zeigen in 100 Prozent der gültigen Antworten Treffer (zum Beispiel „Wiki ein Wort“ 67 von 67). Die Abstände zum Ziel stehen in der Tabelle: Die Mailverarbeitung liegt mit **59,5 s p95 gegen das Ziel von 120 s** beim Halben (p99 und größter Wert 61,3 s; gegen das frühere Ziel von 60 s wäre das p95 mit 59,5 s nur knapp erfüllt gewesen, siehe unten); die SLA Eskalation liegt mit **51 s p95 gegen 120 s** (20 unabhängige Beobachtungen, größter Wert 55 s) darunter; die Suchklassen und die Übersicht „Alle“ liegen beim 3 fachen und mehr unter ihrem Ziel (zum Beispiel Suche ein Wort 129,6 ms gegen 500 ms, Schnellsuche mit Kennung 59,1 ms gegen 200 ms, die Kennungssuche der Anforderungen mit 20,4 ms gegen 200 ms fast beim 10 fachen), alle übrigen Klassen weiter darunter. Es sind p95 Werte, keine Mittelwerte.

**Mail und SLA stehen am Takt.** Die Anwendung ruft das Postfach alle 60 Sekunden ab, die Überwachung der Servicefristen läuft einmal in der Minute. Bei zufällig eintreffenden Mails ist die Verzögerung deshalb gleichverteilt über 0 bis 60 Sekunden plus Verarbeitung: das 95. Perzentil liegt strukturell bei 57 bis 61 Sekunden (in diesem Lauf 59,5 s, größter Wert 61,3 s), und das alte Ziel von 60 Sekunden wurde nur zufällig eingehalten (fünf von sechs Läufen) oder verfehlt (einer). Bei der Überwachung der Servicefristen gilt dasselbe: die Verzögerung einer Stufe ist gleichverteilt über 0 bis 60 Sekunden plus Laufzeit, strukturell also auch hier bis etwa 60 Sekunden; die 51 s dieses Laufs sind das 95. Perzentil von 40 Werten aus 20 Beobachtungen.

Zum Abstand der Stufen: Bei 84 Sekunden Abstand sind die beiden Verzüge einer Probe zwar nicht mehr gleich, aber der zweite folgt aus dem ersten (`d2 = (d1 − 24) mod 60`, die Überwachung läuft auf einem festen Raster). Die Regel gegen ein Vielfaches von 60 Sekunden breitet die Werte der Klasse über das Intervall, sie macht die Stichprobe nicht größer: Eine Probe bleibt eine Beobachtung. Für eine belastbarere Aussage braucht es mehr Proben, nicht einen anderen Abstand; der Standard des Werkzeugs ist deshalb seit TASK-169 20 Proben (20 unabhängige Beobachtungen, 40 Stufen) statt 10. Bei den 59 Mails der Messung gilt das nicht, sie treffen zu zufälligen Zeitpunkten ein. Die Mindestgrenze von 6 Minuten bleibt: `sla.watch` speichert nach einem Ausfall oder einem späten Lauf nur die höchste fällige Stufe, zwei Stufen unter 72 Sekunden Abstand können in einen Lauf fallen. Die Ziele beider Klassen sind auf 120 Sekunden angehoben (Entscheidung von Holger vom 22. Dezember 2026, Punkte 16 und 17); Abruf und Überwachung bleiben bei einer Minute. Mit dem Abstand zum neuen Ziel (rund das Doppelte des Taktes) ist die Einhaltung kein Zufall mehr, im Gegensatz zum alten Ziel (siehe „Alle Läufe mit Mail und Eskalation“).

### Browserlauf über die nachgebildete Strecke (O15, F8 der Prüfung von TASK-104)

Dieselbe Installation mit 90.000 Tickets, 2.000 Wikiseiten und 10.000 Anforderungen, gemessen mit Chromium und je 200 Wiederholungen (nach 10 zum Aufwärmen): über die Loopback Strecke, über ein nachgebildetes LAN (2 ms je Richtung, 100 Mbit/s) und über eine langsame Strecke (15 ms je Richtung, 20 Mbit/s, ein Büro über VPN). Lauf 51003364804, Auftrag „browser“ (beim ersten Versuch grün, Merge Stand 328196b). **Dieser Lauf wendet die Trefferregel an:** Eine Antwort ohne Treffer („Keine Treffer“) ist kein gültiger Wert; in allen drei Strecken und allen fünf Klassen waren es 0 von 210 Versuchen, auch bei „Wiki ein Wort“ (der Volllauf davor, 50790452160 auf aba48f1, hat die Regel noch nicht gekannt, seine Tabellen sind durch diese ersetzt). Die Befürchtung aus dem Lauf mit 200 Wikiseiten (5 von 52 leer) trifft beim vollen Bestand nicht zu; die Grenze von 5 Prozent wird nicht berührt. Die Strecke wird mit `tc netem` nur für die Ports der Anwendung nachgebildet, ein zweiter Port derselben Anwendung bleibt als Kontrolle ungeformt. Rohausgabe mit allen Nachweisen: [`docs/measurements/task-169/browser-full.md`](measurements/task-169/browser-full.md).

**Nachweis der Nachbildung** (die Zähler im Container und am Hostende zählen verschiedene Dinge: im Container die Pakete des verzögerten Bands mit der festen Größe der Bandbreitenprobe, am Hostende Anfragen und Bestätigungen; gleiche Zahlen im Container sind deshalb kein steckengebliebener Zähler; vor jedem Durchlauf, Prüfwerkzeug `tools/measure/linkproof.py`, jede Prüfung muss bestehen):

| Strecke und Richtung | Antwortzeit des geformten Ports | Erwartung | Kontrollport | Pakete im verzögerten Band | Durchsatz geformt / Kontrolle |
|---|---|---|---|---|---|
| LAN, nur eingehend | 0,64 auf 4,66 ms (+4,02) | +2,80 bis +6,00 ms | 0,41 auf 0,42 ms | 298 am Hostende, 0 im Container | nicht beurteilt |
| LAN, nur ausgehend | 0,60 auf 4,67 ms (+4,07) | +2,80 bis +6,00 ms | 0,43 auf 0,44 ms | 0 am Hostende, 4.323 im Container | 94,3 / 14.488 Mbit/s |
| LAN, beide (Messung) | 0,63 auf 8,74 ms (+8,11) | +6,00 bis +12,00 ms | 0,42 auf 0,42 ms | 704 am Hostende, 4.323 im Container | 92,7 / 14.967 Mbit/s |
| Langsam, beide (Messung) | 0,59 auf 61,45 ms (+60,86) | +45,00 bis +90,00 ms | 0,42 auf 0,43 ms | 2.256 am Hostende, 4.323 im Container | 18,3 / 13.789 Mbit/s |

Die Richtungen wirken, wie sie sollen: eingehend zählt nur das Hostende, ausgehend nur der Container, bei beiden wirken beide Enden, und die Verzögerung ist bei einer Richtung etwa das Doppelte, bei beiden das Vierfache der Einstellung. Der Kontrollport bleibt unverändert (höchstens 0,02 ms Änderung). Die Bandbreite wird dort beurteilt, wo der Datenstrom die geformte Richtung nimmt (ausgehend und beide): 94,3 und 92,7 Mbit/s für 100 Mbit/s, 18,3 Mbit/s für 20 Mbit/s, die Kontrolle läuft mit dem 150fachen oder mehr. **Was die Beweise genau zeigen (H6 der Schlussprüfung).** (a) Die einzelnen Richtungen (nur eingehend, nur ausgehend) sind für die LAN Strecke bewiesen, für die langsame Strecke nur „beide“. (b) Bandbreite und Kontrolle werden an einer Kopie des Anwendungsports (8081, derselbe Filter) über die Adresse des Containers gemessen, nicht am Port 8080 selbst. (c) Die Isolation ist für einen Kontrollport (8082, TCP, IPv4) bewiesen; dass Datenbank, andere Ports und IPv6 unberührt bleiben, folgt aus dem Aufbau des Filters (nur TCP und die genannten Ports) und ist nicht gemessen. (d) Die Untergrenze für eine einseitige Verzögerung (1,4 d statt 2 d) ist nicht getestet; die Richtung binden die Zähler an den Enden und die Obergrenze. (e) Der Beweis im Browser (p50 der einfachen Anfragen mindestens eine Verzögerung länger) unterscheidet keine Richtung.

Einfache Anfragen der Seite brauchen p50 2,0 ms über Loopback, 5,5 ms über das LAN und 32,3 ms über die langsame Strecke.

#### Loopback

| Messklasse | Messwerte | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | erfüllt |
|---|---:|---:|---:|---:|---:|---:|---|
| Tickets ein Wort | 200 | 0 | 57.9 | 208.8 | 211.7 | 1000 | ja |
| Wiki ein Wort | 200 | 0 | 105.1 | 115.6 | 137.4 | 1000 | ja |
| Anforderung ein Wort | 200 | 0 | 66.3 | 118.3 | 137.9 | 1000 | ja |
| Übersicht Alle | 200 | 0 | 109 | 305.9 | 309.8 | 1000 | ja |
| Schnellsuche mit Kennung | 200 | 0 | 71.8 | 81.5 | 90.2 | 1000 | ja |

#### Nachgebildetes LAN (2 ms je Richtung, 100 Mbit/s)

| Messklasse | Messwerte | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | erfüllt |
|---|---:|---:|---:|---:|---:|---:|---|
| Tickets ein Wort | 200 | 0 | 60.1 | 208.8 | 212.4 | 1000 | ja |
| Wiki ein Wort | 200 | 0 | 106.5 | 139.2 | 140.7 | 1000 | ja |
| Anforderung ein Wort | 200 | 0 | 86.7 | 137.4 | 141.2 | 1000 | ja |
| Übersicht Alle | 200 | 0 | 111.6 | 306.1 | 309.5 | 1000 | ja |
| Schnellsuche mit Kennung | 200 | 0 | 78.7 | 89 | 104.7 | 1000 | ja |

#### Langsame Strecke (15 ms je Richtung, 20 Mbit/s)

| Messklasse | Messwerte | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | erfüllt |
|---|---:|---:|---:|---:|---:|---:|---|
| Tickets ein Wort | 200 | 0 | 109.1 | 213.2 | 216.4 | 1000 | ja |
| Wiki ein Wort | 200 | 0 | 109.9 | 147.6 | 207.4 | 1000 | ja |
| Anforderung ein Wort | 200 | 0 | 105 | 147.9 | 171.8 | 1000 | ja |
| Übersicht Alle | 200 | 0 | 206.6 | 310.6 | 810.2 | 1000 | ja |
| Schnellsuche mit Kennung | 200 | 0 | 160.6 | 178.5 | 187.8 | 1000 | ja |

**Ergebnis:** Alle Klassen liegen auf allen drei Strecken im Ziel von 1.000 ms (höchster p95: 310,6 ms), ohne eine einzige Antwort ohne Treffer. Die Strecke ändert die Zeiten der Suche kaum, weil sie von Rechenzeit und nicht von der Strecke bestimmt wird; sichtbar ist der Einfluss nur beim p50 der Schnellsuche mit Kennung (71,8 auf 160,6 ms) und beim p99 der Übersicht „Alle“ (310 auf 810 ms, nur in der langsamen Strecke). Die Nachbildung ist keine echte Strecke: sie kennt weder Verlust noch Jitter noch WLAN, und der Browser läuft auf demselben Rechner wie die Anwendung.

### Wiederherstellung mit vollem Ticketbestand (O08, O14, nach der Schlussprüfung neu gemessen)

Dasselbe Wiederherstellungsstück aus [BACKUP_RESTORE.md](BACKUP_RESTORE.md) lief im Lauf 51003364804 (Merge Stand 328196b) auf dem Bestand der Messung (90.142 Tickets, 24 Projekte, 2.002 Wikiseiten, 10.001 Anforderungen, 600 Anhänge mit 600 MiB, Datenbank 767 MiB) und nach der Messung mit laufender Sicherung, auf einem Ziel über SFTP, das als Container auf demselben Rechner läuft. Beschädigte Sicherungspunkte (ersetzter Inhalt, fehlendes Segment, verlorene Basis) werden nacheinander verworfen, der unbeschädigte Punkt wird wiederhergestellt, die Anwendung verweigert den Start vor `after-restore`, danach sind Projekt, Ticketänderung, Suche, Anhänge und Wikibild bitgleich da und hängende Mailantworten stehen auf „unsicher“. Rohdaten: [`docs/measurements/task-169/restore-full.json`](measurements/task-169/restore-full.json) mit Commit, Lauf und dem Status der vorausgegangenen Messung. (Die Rohdatei des Vorlaufs unter `docs/measurements/task-168/` trägt noch die Notiz „so the throughput is a lower bound“ des damaligen Werkzeugs; sie ist überholt, der Durchsatz ist der eines Schrittes und die Hochrechnung ein Szenario, keine Grenze.)

| Kennzahl | Ergebnis | Ziel |
|---|---:|---:|
| Datenverlust (letzte bestätigte Schreibung bis zur jüngsten erhaltenen Schreibung) | 77 s | 3.600 s (RPO 60 min) |
| Alter des wiederhergestellten Punktes beim Ausfall | 90 s | 3.600 s |
| Wiederherstellungszeit bis zur Nutzbarkeit (bis zum Ende der Prüfung der Kernabläufe) | 224 s | 14.400 s (RTO 240 min) |
| Schritt der Wiederherstellung | 94 s für 4,53 GB (48 MB/s) | |
| Szenario für 234 GB Dateibestand | 5.068 s (1,41 h) | 14.400 s |

Die 30 Sekunden Beobachtung des Workers auf ausbleibende Mailwiederholungen folgen nach der Nutzbarkeit und gehören nicht zu den 224 Sekunden. Das Szenario ist die gemessene Wiederherstellungszeit plus die fehlenden Dateibytes bei dem Durchsatz des Wiederherstellungsschritts. Es ist **kein Grenzwert und keine Obergrenze der Zeit**: Es nimmt einen gleichbleibenden Durchsatz für die zusätzlichen Bytes an, ein Ziel als Container auf demselben Rechner ohne Leitung, keine wachsenden Kosten der späteren Prüfung der Inhalte und eine Dateigröße von 1 MiB; ein echtes Ziel kann langsamer sein. Es ersetzt nicht den Nachweis mit vollem Datenbestand und vollem Dateibestand auf echter Hardware, der nach DEC-038 vor der ersten Kundenzusage Pflicht bleibt (Abschnitt „Nachweis auf echter Hardware“ in [RELEASE.md](RELEASE.md)). Datenverlust und Wiederanlaufzeit sind über die Läufe nicht stabil (77 s und 67 s Datenverlust, 224 s und 219 s Wiederanlauf in den beiden Volläufen mit diesem Werkzeug); beides liegt weit unter den Zielen.

### Update

Der Workflow „Update“ hat auf dem Pull Request die veröffentlichte Version **v0.1.0** (Migrationen bis V0073, aus dem Release geladen) auf den Stand dieses Pull Requests (V0074) aktualisiert, mit Inhaltsvergleich vor und nach dem Update (912 Zeilen in 51 Tabellen, 3 Dateien) und dem Weg zurück über eine künstlich scheiternde Folgeversion. Ergebnis auf dem ersten Stand dieses Berichts: bestanden (Lauf 50494016195, Stand f23e073), der erste Lauf mit einer echten veröffentlichten Version als Basis. Auf dem Stand von TASK-168 (Kopf aba48f1) war der Workflow „Update“ ebenfalls grün (Lauf 50790452123), ebenso auf dem Stand dieser Nachbesserung (Kopf 9c1910a, Lauf 51003348872); die Zahlen des Inhaltsvergleichs oben stammen aus dem ersten Lauf.

### Stand der Prüfung

Auf dem Kopf 9c1910a des Pull Requests #431 (gemessen wird sein Merge Stand 328196b, weil `GITHUB_SHA` bei `pull_request` der Merge Stand ist) sind alle Prüfungen grün: Backend, Frontend, Image, Update, Restore, GitLab 16 (mit eigener CA), Repository checks, Technical qualification und die drei Aufträge von „Reference measurement“ (Lauf 51003364804, alle drei Aufträge beim ersten Versuch grün; Backend, Frontend, Image, Update, Restore, GitLab 16, Repository checks und Technical qualification als eigene Läufe 51003348924, 51003348977, 51003348865, 51003348872, 51003348992, 51003348983, 51003348878 und 51003348894). Der erste Bericht galt dem Stand f23e073 und war ebenfalls vollständig grün; auf dem Stand von TASK-168 (e3c962c) war ein Versuch des Messauftrags rot (siehe „Alle Läufe mit Mail und Eskalation“). Maßgeblich für Bedingung 4 ist der Lauf auf `main` nach dem Merge. Ein Hinweis zu Lauf und Zuverlässigkeit: Maven Central antwortet den GitHub Rechnern mehrfach mit 429. Das hat beim ersten Versuch des Messauftrags das Bauen des Images unterbrochen; der zweite Versuch lief durch. Das ist ein Zustand des Dienstes, kein Fehler des Produkts, und kann jeden Lauf treffen.

### Schwachstellen

- **Produktionsabhängigkeiten des Frontends:** `npm audit --omit=dev`: 0 Funde (kein niedriger, mittlerer, hoher oder kritischer).
- **Alle Abhängigkeiten des Frontends einschließlich Entwicklung: 0 Funde seit TASK-171.** Zum Messstand war `vite` 8.3.4 (Entwicklungsabhängigkeit) betroffen: GHSA-p4f5-76q4-ffq7, „Network-exposed development server permits remote code execution“, betroffen 8.3.0 bis 8.3.6, behoben ab 8.3.7; der Fund zählte nach Bedingung 6 als offen, obwohl der Entwicklungsserver (`npm run dev`) weder im Image noch im Betrieb noch in der CI läuft. TASK-171 hat `vite` auf 8.3.8 angehoben (gleiche Nebenversion, nur Patch); `npm audit` einschließlich Entwicklung zeigt danach 0 Funde. Die Messungen dieses Berichts gelten für den Stand davor; die Anhebung ändert nur das Bauwerkzeug, `vite build` erzeugt weiterhin statische Dateien. Der Workflow prüft nur die Produktionsabhängigkeiten auf hoch und kritisch; er hat den Fund deshalb nicht rot gemeldet.
- **Nicht abgedeckt:** Maven Abhängigkeiten des Backends und die Basisimages. Dependabot Meldungen und Code Scanning sind für das Repository nicht aktiviert (Settings, Code security); ohne sie gibt es dafür keinen Nachweis. Die Images von v0.1.0 sind außerdem noch privat.

### Grenzen der Messungen

- Die Läufer sind geteilte Standardrechner von GitHub; Anwendung, Datenbank, Sicherungsdienst, Mailserver und Messwerkzeug laufen auf derselben Maschine. Die Zahlen sind ein Anhaltspunkt für 4 vCPU und 16 GB, keine Zusage für Kundenhardware und kein Vergleich mit Easy8, Redmine oder Jira.
- Der Bestand ist synthetisch. Ein Pilotbestand mit echten Mustern von Tickets, Mails und Anhängen wurde nicht gemessen.
- Der Bestand weicht vom Profil in [OPERATIONS.md](OPERATIONS.md) ab: Es gibt keine vorab erzeugten Zeitbuchungen (das Profil nennt fünf je Ticket, hier nur die während der Messung gebuchten) und keine Kommentare (180.000 im Profil; die Funktion fehlt, siehe Entscheidung 1); die Zahl der Historieneinträge je Ticket (Profil: zehn) wurde nicht eigens hergestellt und nicht ausgewiesen. Tags (5.000 Tags, rund 450.000 Zuordnungen), 2.000 Wikiseiten, 10.000 Anforderungen und 90.000 Tickets entsprechen dem Profil.
- Die Servicefristen werden mit Messproben belastet (im ersten Volllauf nach der Nachbesserung 10 Proben mit 20 Stufen bei einem Budget von 10 Minuten, zehn unabhängige Beobachtungen; seit TASK-169 20 Proben bei 7 Minuten, 20 unabhängige Beobachtungen, weil beide Stufen einer Probe voneinander abhängen), die im Messfenster fällig werden; das Ziel ist seit dem 22. Dezember 2026 „120 Sekunden nach Fälligkeit“ (Entscheidung 17) und liegt beim Doppelten des Taktes der Überwachung. Die Liste „SLA Eskalationen“ zeigt nur Stufen von Gruppen, denen das Messkonto angehört; die Probe zählt nur die Stufen ihrer eigenen Tickets. Die Probe und die Mailzufuhr melden sich gleichzeitig als Verwaltung an (eigene Sitzungen von Mail Poller und Eskalationsprobe); die Anmeldung desselben Kontos sperrt dessen Zeile (siehe „Hinweise ohne Auftrag“), ein Fehler dort würde als Fehler eines Fadens im Lauf sichtbar, ist aber bisher nie aufgetreten.
- Der Dateibestand ist mit 600 MiB verkleinert; der volle Bestand (234 GB) ist nur hochgerechnet, siehe oben.
- Die Mailverarbeitung hängt am Abrufintervall (60 s) und an Mails zu zufälligen Zeitpunkten (79 Mails in 40 Minuten); sie sagt nichts über Spitzen. Die rund 59 Werte im Messfenster tragen ein p95 mit einer Unsicherheit von mehreren Sekunden, das Ziel von 120 Sekunden liegt beim Doppelten.
- Die Stichprobe der seltenen Klassen ist klein (zum Beispiel 12 Werte „Wiki Entwürfe“, 16 „Anforderung mit Filtern“, 18 „Komplexe Suche selektiv“); bei so wenigen Werten ist das p95 nahe am Höchstwert.
- Die drei Portalkonten sehen je Organisation rund 30 Anfragen (60 Anfragen, zwei Kunden); „Portal Liste“ misst keine Organisation mit tausenden Anfragen.
- 30 Minuten Messung zeigen keine Lecks und kein Wachstum über Tage. Es gibt keinen Dauerlauf.
- Die Strecken des Browserlaufs sind Nachbildungen auf einer Maschine ohne Verlust, Jitter und WLAN; der Browser läuft auf demselben Rechner wie die Anwendung.
- **Alle Läufe mit Mail und Eskalation** (F1 der Schlussprüfung). Die Streuung ist nicht gering: Das alte Ziel von 60 Sekunden wurde in fünf von sechs Läufen (Versuchen) auf gleichwertigem Code eingehalten, in einem nicht. Die Läufe, in der Reihenfolge ihrer Entstehung (Mail p95 mit Zahl der Werte, SLA p95 mit Zahl der Werte, gegen das damalige Ziel von 60 Sekunden):

  | Lauf | Kopf | Profil | Mail p95 | SLA p95 | Ergebnis |
  |---|---|---|---:|---:|---|
  | 50494016128 (erster Bericht, Pull Request #425) | f23e073 | full | 48,7 s | gemischte Klasse | erfüllt (Phase der Mails unglücklich günstig, F1 der Codex Prüfung) |
  | 50756509071 | c3f24e1 | full | 58,7 s (59 Werte) | 60,0 s (139 Werte, gemischte Klasse) | Messung erfüllt, der Lauf wurde danach abgebrochen |
  | 50790452160 | aba48f1 | full | 59,1 s (59 Werte) | 49 s (20 Werte, 10 unabhängig) | erfüllt |
  | 50828735717 | dda5907 | medium | 53,8 s (15 Werte) | 59 s (8 Werte) | erfüllt |
  | 50862230176, Versuch 1 | e3c962c | medium | **60,2 s (15 Werte)** | 59 s (8 Werte) | **rot: „Mailverarbeitung Ziel verfehlt“**, das Werkzeug wertete es richtig als Fehler |
  | 50862230176, Versuch 2 | e3c962c | medium | 56,0 s (15 Werte) | 55 s (8 Werte) | erfüllt (wiederholt auf demselben Code) |
  | 51003364804 (TASK-169, Pull Request #431) | 9c1910a | full | 59,5 s (59 Werte), größter Wert 61,3 s | 51 s (40 Werte, 20 unabhängig) | erfüllt gegen das neue Ziel von 120 s; gegen das alte Ziel von 60 s wäre der p95 mit 59,5 s knapp erfüllt gewesen, der größte Wert lag mit 61,3 s darüber |

  Zusammen sind das sechs Versuche der Profile medium und full mit Mail und Eskalation auf gleichwertigem Code (Zeilen 2 bis 7 der Tabelle), einer davon rot; ein roter Versuch von sechs, und bei den übrigen fünf zwischen 53,8 und 59,5 s, zeigt, dass das Ziel von 60 Sekunden nur zufällig eingehalten wurde (strukturell 57 bis 61 Sekunden), nicht dass die Anwendung fehlerhaft ist. Der rote Versuch wurde auf demselben Code wiederholt und ist dadurch grün geworden; der Bericht nennt ihn hier ausdrücklich, weil ein Lauf, der bis zum grünen Ergebnis wiederholt wird, sonst ein besseres Bild zeichnet, als die Messung hergibt. Das stützt die Entscheidungen 16 und 17 und widerspricht ihnen nicht.


## Hinweise ohne Auftrag

Diese Punkte sind in den Prüfberichten und der Projektnotiz festgehalten und ohne Auftrag zurückgestellt. Nach Bedingung 3 entscheiden Sie je Punkt, ob er beauftragt, als Grenze akzeptiert oder verworfen wird.

- Gleichzeitige Anmeldung eines Kontos (neu aus den Läufen von TASK-168): `SessionService.startSession` sperrt die Kontozeile mit `select ... for update`; wartet eine zweite Anmeldung desselben Kontos länger als die Sperrfrist der Datenbank, endet sie mit `PSQLException` (SQLSTATE 55P03) und wird als 500 `server.internal_error` beantwortet statt mit einer wiederholbaren Antwort. Sichtbar wurde es im Browserauftrag, wenn acht Aufbau Threads zugleich als dieselbe Verwaltung anmeldeten (drei von fünf Läufen mit diesem Aufbau). Auch in der Messung selbst melden sich der Mail Poller und die Eskalationsprobe gleichzeitig als Verwaltung an; das ist im Lauf nie aufgefallen, aber über denselben Weg nicht geschützt. Das Werkzeug meldet die Sitzungen jetzt nacheinander an; der Fehler der Anwendung ist nicht behoben und braucht eine eigene Aufgabe.
- Laufzeit der Suchprojektion bei langen Folgen großer Sigma (TASK-151, Hinweis H1 von TASK-149).
- Hinweise H1 bis H5 der Schlussprüfung von TASK-133 (`docs/REVIEW_TASK-133_PR-422.md`): `HEAD` im Vertrag, 404 statt 401 am Überwachungsendpunkt, Umfang von `diagnostics`, Zurückhalten späterer Mails bei vollem Speicher, Test der Betriebsseite.
- Hinweise H1 bis H3 der Schlussprüfung von TASK-156 (`docs/REVIEW_TASK-156_PR-396.md`): zu nachsichtiger YAML Leser, `$` statt `\z` in jq Prüfungen, eine Meldung als TypeError.
- Zurückgestellte Hinweise älterer Prüfungen: H1 bis H4 der Nachprüfung von TASK-054 und H1 von TASK-065, F1 und H1 der Prüfung von TASK-064, T1, H5 und H6 der Prüfung von TASK-057, R1 von TASK-053, H1 bis H8 von TASK-051, H1 bis H4 der Prüfung von TASK-091, N2 und N3 der Prüfung von TASK-100, H2 von TASK-098, H1 bis H3 von TASK-097 (TASK-097 wurde nie unabhängig geprüft), H2 der Prüfung von TASK-124.
- Entscheidung H1 aus dem Nachtrag zu DEC-067: Version und „zuletzt geändert von“ eines Tickets bleiben sichtbar, auch wenn nur ein verborgenes Feld geändert wurde.
- Unregelmäßige Tests: `JobExecutorTest`, `LdapLoginTest`, `portal.test.mjs`, `jobs.test.mjs`, `app.test.mjs`, `design.test.mjs` und Tests mit festen Wartezeiten bei den Tags. Sie sind in der Projektnotiz mit Ursache und Behebungsidee geführt; die Pull Requests laufen mit einem Wiederholungslauf durch.

## Bekannte Risiken

- **Keine zusätzliche menschliche technische Prüfung.** Der Code wurde von KI Sitzungen geschrieben und von anderen KI Sitzungen oder mit Codex geprüft (DEC-040); kein Mensch mit eigener technischer Sicht hat ihn gelesen. Das ist ausdrücklich keine Bedingung der Regel, aber ein Risiko für den Kundeneinsatz.
- **Messung auf Läufern, nicht auf Kundenhardware.** Die Zahlen gelten für 4 vCPU und 16 GB der GitHub Läufer mit allen Diensten auf einer Maschine und einem Netz, das auf einer Maschine nachgebildet ist.
- **Nur synthetische Daten.** Ein Pilotbestand mit echten Mustern von Tickets, Mails und Anhängen wurde nicht gemessen; das Mengengerüst ist eine Annahme (OPERATIONS.md).
- **Kein Betrieb unter Last über Wochen.** Die Messung dauert 30 Minuten nach 10 Minuten Aufwärmen; Lecks, Wachstum der Protokolle und Bereinigungen über Tage zeigt sie nicht.
- **Keine Virenprüfung und keine Prüfung durch Dritte.** Uploads laufen über Sperrliste und Prüfungen, nicht über einen Scanner (OPEN-014).
