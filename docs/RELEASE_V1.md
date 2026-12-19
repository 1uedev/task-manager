# Bericht zur Freigabe von Version 1

Stand 19. Dezember 2026 · TASK-134 (DEC-164) · Regel: [RELEASE.md](RELEASE.md)

Dieser Bericht führt jede Anforderung aus [REQUIREMENTS.md](../REQUIREMENTS.md) mit Stand, Beleg und Lücke und hält die Nachweise für Messung, Wiederherstellung, Update und Schwachstellen fest. Er schließt keine Lücke selbst und stuft keine Lücke als akzeptierte Abweichung ein: Das entscheidet Holger Gerlach je Eintrag. Die Sitzung hat nur gelesen, was im Repository steht, und die Messungen auf GitHub gestartet. Ein Eintrag „umgesetzt“ bedeutet, dass die zugehörigen Aufgaben in DONE.md abgenommen sind und der Beleg dort und in den genannten Dateien nachzulesen ist; die fachliche Abnahme der Gesamtfunktion nach Bedingung 7 ist damit nicht ersetzt.

## Ergebnis in Kürze

Nach der Regel in [RELEASE.md](RELEASE.md) ist Version 1 **noch nicht freigabefähig**. Die Bedingungen 4 bis 6 lassen sich auf einem Stand belegen (siehe unten), die Bedingungen 1 bis 3 und 7 sind offen:

- Von 73 Anforderungen mit Zuordnung zu V1 sind 45 umgesetzt, 7 mit einer benannten Grenze umgesetzt, 7 umgesetzt mit noch offenem Nachweis, 10 teilweise und 4 nicht umgesetzt. 16 weitere Anforderungen sind Planung, spätere Ausbaustufen oder Entwicklungsregeln.
- Offen sind vor allem Kommentare und interne Notizen, Beziehungen zwischen Tickets, Benachrichtigungen, gespeicherte Ansichten, Formulare und Automationen, Projektvorlagen und Archivierung, Portal Wiki, der KI Prüfsatz (TASK-128), Aufbewahrungsregeln (OPEN-016) und der Nachweis der Git Anbindung gegen die echten Dienste. Jeder Punkt braucht Ihre Entscheidung: nachholen, als Abweichung bestätigen oder aus V1 herausnehmen.
- Zwei Aufgaben sind nicht abgenommen: TASK-128 (blockiert, kein Auftrag) und TASK-151 (blockiert, kein Auftrag); TASK-134 ist dieser Bericht.

## Bedingungen der Freigaberegel

| Nr. | Bedingung | Stand | Beleg und Lücke |
|---|---|---|---|
| 1 | Anforderungen umgesetzt oder als Abweichung bestätigt | offen | Tabelle unten; 14 Punkte brauchen Ihre Entscheidung (Abschnitt „Entscheidungen für Holger“). |
| 2 | Alle Aufgaben in DONE.md abgenommen | offen | TODO.md enthält TASK-128 (blockiert), TASK-151 (blockiert) und TASK-134 (dieser Bericht). Alle anderen Aufgaben stehen in DONE.md. |
| 3 | Keine offenen Prüfbefunde ohne Entscheidung | offen | Zurückgestellte Hinweise ohne Auftrag sind im Abschnitt „Hinweise ohne Auftrag“ gelistet; Ihre Entscheidung steht aus. |
| 4 | CI grün auf dem Stand | siehe Stand der Prüfung | Die Workflows laufen auf dem Pull Request; maßgeblich ist der Lauf auf `main` nach dem Merge. |
| 5 | Wiederherstellung, Update und Messung auf diesem Stand | siehe Abschnitte unten | Wird nach dem Volllauf ergänzt. |
| 6 | Keine offenen kritischen oder hohen Schwachstellen | teilweise belegt | Abschnitt „Schwachstellen“. |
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
| REQ-I18N-002 Erweiterbare Sprachpakete | B · V1 Architektur | umgesetzt | TASK-023 Sprachpakete getrennt von der Fachlogik | Eine zusätzliche Testsprache ist nicht eingespielt worden; der Weg ist vorbereitet. |
| REQ-I18N-003 Regionale Darstellung | B · V1 | teilweise | Datum, Zahl und Dauer folgen der gewählten Sprache (frontend/src/i18n/format.ts), gespeicherte Zeitpunkte als ISO 8601, Zeiten ohne Zeitzoneneinfluss (TASK-069) | Eine eigene Zeitzoneneinstellung je Person fehlt; Zeitpunkte erscheinen in der Zeitzone des Browsers. |
| REQ-UX-001 Verständliche und zugängliche Bedienung | V · V1 | umgesetzt, mit Grenze | TASK-023, 030, 036 Bedienung mit Tastatur, Fokusführung, Beschriftungen; Browsertests in beiden Sprachen mit Tastatur (Workflow Frontend) | Ein verbindlicher Barrierefreiheitsstandard, die unterstützten Browser und Mindestansichten sind nicht festgelegt; eine Prüfung gegen WCAG ist nicht erfolgt. |

### KI

| Anforderung | Zuordnung | Stand | Beleg | Lücke und Entscheidung |
|---|---|---|---|---|
| REQ-AI-001 Nutzen pro Anwendungsfall planen | B · Planung und V1 | umgesetzt | TASK-126 Zusammenfassung und Antwortentwurf, TASK-127 Anforderungsprüfung und Wiki Überarbeitung, docs/AI_USE_CASES.md; Portalnutzer ausgeschlossen (TASK-141) | Prüfsatz und Qualitätsnachweis fehlen (TASK-128, siehe REQ-AI-009). |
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
| REQ-DATA-004 Aufbewahrung und Löschung | V · V1 | nicht umgesetzt | Nur technische Bereinigungen (Uploadreste, verworfene Vorschläge nach 24 Stunden, Inhalte entfernter Anhänge nach 7 Tagen) | Aufbewahrungs und Löschregeln für Fachinhalte, Protokolle, Mails, KI Inhalte und Sicherungen sind nicht entschieden (OPEN-016); keine automatische Löschung aktiv. |

### Betrieb, Sicherheit und Leistung

| Anforderung | Zuordnung | Stand | Beleg | Lücke und Entscheidung |
|---|---|---|---|---|
| REQ-OPS-001 Docker Auslieferung | B · V1 | umgesetzt | TASK-031 Vorführimage, TASK-132 Installation und Update aus veröffentlichten Images (deploy/compose.yaml, docs/INSTALL.md), Release v0.1.0 vom 18. Dezember 2026 | Die Pakete in der GitHub Container Registry sind noch privat; Holger muss sie für Kunden freigeben. |
| REQ-OPS-002 Wartung durch Anbieter oder Kunden | B · V1 | umgesetzt | TASK-132 Zuständigkeiten, Betriebsinformationen und Anleitung in docs/INSTALL.md; keine eingebauten Zugangsdaten | Keine. |
| REQ-OPS-003 Internetzugang | B · V1 | umgesetzt | TASK-132 Liste der ausgehenden Verbindungen und Proxy (docs/INSTALL.md, Abschnitt „Ausgehende Verbindungen“); keine Telemetrie | Keine. |
| REQ-OPS-004 Sicherung und Wiederherstellung | B · V1-Planungsziele; Verfahren vorgeschlagen | umgesetzt, Nachweis offen | TASK-131, 135 bis 137, 139, 140, 146, 156 Sicherung mit restic auf ein SFTP Ziel, Wiederherstellung in eine frische Umgebung, Übung mit Datenverlust und Wiederanlaufzeit (Workflow Restore) | Der Nachweis mit dem vollen Ticketbestand und die Hochrechnung der Dateizeit stehen im Abschnitt Wiederherstellung. |
| REQ-OPS-005 Updates und Schemaänderungen | V · V1 | umgesetzt, Nachweis offen | TASK-132, 136, 137, 139, 140, 146, 156 Update mit Datenerhalt, Rückweg, Prüfung der Veröffentlichung (Workflow Update, Release) | Das Update von der veröffentlichten Version v0.1.0 auf den Freigabestand wird mit dem Workflow Update auf diesem Stand belegt. |
| REQ-OPS-006 Betriebszustand und Fehler | V · V1 | umgesetzt | TASK-133 Seite „Betrieb“, Überwachungsendpunkt, Befehle `backup-status` und `diagnostics`; TASK-054 bis 056 Aufträge | Kein Alarmversand durch das Produkt (ausgeschlossen); die Überwachung wertet der Betreiber aus. |
| REQ-PERF-001 Referenzlast | B · V1 | umgesetzt, Nachweis offen | TASK-031 Referenzbestand mit 90.000 Tickets; TASK-134 vollständiges T15 Profil | Siehe Abschnitt Messung. |
| REQ-PERF-003 Messbare Antwortzeiten | V · V1 | umgesetzt, Nachweis offen | TASK-031, 104, 110 Messungen gegen die Ziele aus OPERATIONS.md; TASK-134 Messung auf dem Läufer | Die Ziele sind Vorschläge unter OPEN-014 und von Holger noch nicht bestätigt. |
| REQ-SEC-001 Sicherheitsanforderungen | V · V1 | umgesetzt, mit Grenze | Negative Zugriffstests in den Modulen, geprüfte Uploads (TASK-051), HTML Prüfung des Servers (TASK-093), SSRF Grenzen der ausgehenden Verbindungen (TASK-111, 125), getrennte Datenbankrollen und Geheimnisse (TASK-136, 137) | Eine eigene Bedrohungsanalyse und ein Test durch Dritte fehlen. Schwachstellenprüfung der Abhängigkeiten siehe Abschnitt Schwachstellen. |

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
| REQ-PERF-004 Getrennte KI Dimensionierung | V · Ab lokaler KI-Anbindung | Ab lokaler KI Anbindung: Ollama läuft außerhalb des Anwendungscontainers; die Dimensionierung hängt an TASK-128 |
| REQ-MIG-001 Migration zeitnah nach Version 1 | B · Früh danach | Früh danach (DEC-041): Redmine Import folgt nach V1 |
| REQ-MIG-002 Migration vorbereiten | V · V1 Architektur und früh danach | Architektur und früh danach: stabile Kennungen sind vorhanden, der Import ist nicht Teil von V1 |
| REQ-EXT-001 Weitere Fachmodule bewerten | B · Planung für die Roadmap | Planung für die Roadmap erledigt (docs/FUNCTION_INVENTORY.md) |
| REQ-DEV-001 Gemeinsame Projektregeln | B · Planung und Entwicklung | Entwicklungsregel, erfüllt durch AGENTS.md und CLAUDE.md |
| REQ-DEV-002 Zentrale Aufgaben und Ergebnisse | B · Planung und Entwicklung | Entwicklungsregel, erfüllt durch TODO.md, DONE.md und das Aufgabenbrett |
| REQ-DEV-003 Gleichzeitige Arbeit koordinieren | V · Vor paralleler Entwicklung | Entwicklungsregel, erfüllt durch das Reservierungsverfahren in AGENTS.md |
| REQ-DEV-004 Fachliche Abnahme | B · Alle Lieferstände | Entwicklungsregel: Holger nimmt fachlich ab (Bedingung 7 der Freigaberegel) |
| REQ-DEV-005 Nachvollziehbare Änderungen | V · Entwicklungsdetails; Review-Weg durch DEC-040 bestätigt | Entwicklungsregel, erfüllt durch Pull Requests mit Prüfberichten unter docs/REVIEW_* |

## Entscheidungen für Holger

Für jeden Punkt gilt: nachholen (neue Aufgabe), als Abweichung von V1 bestätigen (DECISIONS.md) oder aus V1 herausnehmen (REQUIREMENTS.md mit Begründung). Die Sitzung gibt keine Empfehlung ab, die eine dieser Entscheidungen vorwegnimmt; die Reihenfolge ist die der Anforderungen.

1. **Kommentare und interne Notizen an Tickets** (REQ-TKT-003). Fehlt ganz; Antworten des Supports und Beiträge des Kunden gibt es nur im Gespräch des Helpdesks.
2. **Beziehungen zwischen Tickets**, Unteraufgaben, Abhängigkeiten und die Verknüpfung eines Tickets mit einer Wikiseite (REQ-TKT-002).
3. **Benachrichtigungen** an Personen über Mail oder in der Anwendung (REQ-TKT-005) und der Versand von Eskalationen (REQ-HD-005). Beides ist in allen bisherigen Aufträgen ausgeschlossen worden.
4. **Gespeicherte Ansichten** der Ticketliste (REQ-TKT-004).
5. **Formulare und Automationen je Projekt** (REQ-ORG-003) und **Projektvorlagen, Archivieren und Wiederöffnen von Projekten** (REQ-ORG-004).
6. **Dokumentation im Portal** (REQ-PORTAL-002).
7. **KI Prüfsatz, Demodaten und Lauf gegen ein lokales Ollama** (TASK-128, REQ-AI-009 und Teile von REQ-AI-003, 007, 008): blockiert ohne Auftrag.
8. **Aufbewahrung und Löschung** (REQ-DATA-004, OPEN-016): keine Regeln entschieden, keine automatische Löschung aktiv.
9. **Zeitzone je Person** (REQ-I18N-003).
10. **Barrierefreiheit** (REQ-UX-001): kein verbindlicher Standard, keine Prüfung gegen WCAG, unterstützte Browser und Mindestansichten nicht festgelegt.
11. **Git Nachweis gegen GitHub.com und GitLab.com** (REQ-GIT-001, DEC-169): Sie registrieren je eine Anwendung nach dem Abschnitt „Einrichtung und Betrieb“ in [GIT_MIGRATION.md](GIT_MIGRATION.md) und tragen Kennung und Geheimnis in den Demoinstanzen ein; erst dann lässt sich der Nachweis führen. Offen ist auch, ob GitHub einem Zugang ohne Installation der App ein öffentliches Repository zeigt.
12. **Vergleich mit Easy8 oder Easy Redmine** (REQ-PROD-004): Bedienversuch und Vergleichsmessung nicht durchgeführt.
13. **Bedrohungsanalyse** (REQ-SEC-001) und **Schwachstellenprüfung der Maven Abhängigkeiten und Images** (Bedingung 6): Dependabot Meldungen und Code Scanning sind im Repository abgeschaltet beziehungsweise für die Integration nicht lesbar; Sie aktivieren sie unter Settings, Code security.
14. **Pakete in der GitHub Container Registry** (REQ-OPS-001): die Images von v0.1.0 sind noch privat; für eine Installation beim Kunden müssen sie öffentlich oder mit Zugang lesbar sein.

Außerdem zu bestätigen: die Zielwerte der Leistung (OPEN-014) sind Vorschläge; der Bericht vergleicht mit ihnen, sie sind nicht von Ihnen bestätigt.

_Wird nach dem Volllauf ergänzt._


## Hinweise ohne Auftrag

Diese Punkte sind in den Prüfberichten und der Projektnotiz festgehalten und ohne Auftrag zurückgestellt. Nach Bedingung 3 entscheiden Sie je Punkt, ob er beauftragt, als Grenze akzeptiert oder verworfen wird.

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
