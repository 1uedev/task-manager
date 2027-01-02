# Zentrale abgeschlossene Aufgaben

Stand 18. Oktober 2026

Diese Datei enthält dauerhaft nachvollziehbare Ergebnisse abgeschlossener und gemäß ihren Kriterien geprüfter Aufgaben. Der Status offener Arbeit steht in [TODO.md](TODO.md). Fachliche Abnahme ist von technischer Eigenprüfung zu unterscheiden.

## Bisheriger Stand

Bis zum 18. Oktober 2026 lagen keine nach dem hier festgelegten Verfahren abgeschlossenen Aufgaben vor; TASK-034 und TASK-035 waren die ersten abgeschlossenen Einträge. TASK-022 ist als erste Produktimplementierung (Backendgrundlage ohne Fachfunktion) abgeschlossen, TASK-023 als Frontend-Grundfläche ohne Fachfunktion, TASK-024 als Identitätsmodul (lokale Anmeldung und feste Sitzungsfristen, ohne Anmeldeseite), TASK-025 als Berechtigungsmodul (Gruppen-, Projekt- und Feldrechte ohne HTTP und ohne echten Identitätsadapter) mit der Nachbesserung TASK-038, der echte Adapter zwischen Identität und Berechtigungen als TASK-039, das Projektmodul als TASK-026, der Ticketkern als TASK-027, die Serialisierung der Verwaltung als TASK-041, der Tag-Kern als TASK-028 und die Tagänderungen in der Tickethistorie als TASK-042; TASK-037 schließt eine Restlücke der Sitzungsfristen aus TASK-024. Nachtrag vom 28. Oktober 2026: Holger hat alle bis dahin zur Prüfung stehenden Aufgaben abgenommen, also die Planungs- und Einrichtungsaufgaben TASK-001 bis TASK-021, TASK-032 und TASK-033 sowie TASK-044 bis TASK-056. Die Planungsaufgaben stehen in Nummernfolge vor TASK-034, TASK-044 bis TASK-056 vor TASK-043. Nachtrag vom 29. Oktober 2026: Holger hat den Helpdesk Eingang TASK-057 mit den Korrekturen TASK-059 bis TASK-061 abgenommen (DEC-090); diese Einträge stehen vor TASK-056. Nachtrag vom 30. Oktober 2026: Holger hat die Antworten über SMTP TASK-058 mit den Korrekturen TASK-062 bis TASK-064 abgenommen; diese Einträge stehen vor TASK-061. Nachtrag vom 1. November 2026: Holger hat die Servicefristen TASK-068, die Eskalationen TASK-070 und deren Korrektur TASK-071 abgenommen; diese Einträge stehen vor TASK-066. Nachtrag vom 4. November 2026: Holger hat den Tag Bereich A3 mit TASK-072, TASK-073 und der Korrektur TASK-086 abgenommen; diese Einträge stehen vor TASK-085. Nachtrag vom 9. November 2026: Holger hat den Auftritt TASK-081 mit den Korrekturen TASK-087, TASK-089 und TASK-090 abgenommen; diese Einträge stehen vor TASK-086. Nachtrag vom 9. November 2026: Holger hat die Zeiterfassung TASK-069 mit der Korrektur TASK-092 abgenommen; diese Einträge stehen vor TASK-087. Nachtrag vom 9. November 2026: Holger hat die neuen Kundenantworten TASK-067 mit den Korrekturen TASK-088 und TASK-091 abgenommen; diese Einträge stehen vor TASK-090. Nachtrag vom 10. November 2026: Holger hat das Wiki TASK-093 und TASK-094 mit der Korrektur TASK-095 abgenommen; diese Einträge stehen vor TASK-091. Nachtrag vom 11. November 2026: Holger hat die Anforderungen TASK-096 bis TASK-098 mit den Korrekturen TASK-099 bis TASK-101 abgenommen (Paket A13); diese Einträge stehen vor TASK-095. Nachtrag vom 13. November 2026: Holger hat die Suche über Wiki und Anforderungen mit Übersicht, Schnellsuche und Messung TASK-102 bis TASK-104 mit den Korrekturen TASK-105 bis TASK-110 abgenommen (Paket A14); diese Einträge stehen vor TASK-101. Die Abnahme der Planungsaufgaben macht als Vorschlag gekennzeichnete Anforderungen und offene Fragen nicht zu Entscheidungen; maßgeblich bleiben REQUIREMENTS.md und DECISIONS.md.

## Angaben für spätere Einträge

Jeder Eintrag enthält:

- ursprüngliche TASK-ID und Titel;
- betroffene REQ-IDs;
- ursprüngliche Abnahmekriterien und tatsächlich erreichtes Ergebnis;
- verantwortliche KI-Sitzung beziehungsweise Bearbeiter;
- Abschlussdatum und betroffene Dateien;
- tatsächlich ausgeführte Prüfungen mit Ergebnis und Grenzen;
- Reviewer und Art der Prüfung, getrennt von einer Eigenprüfung;
- erforderliche fachliche Abnahme mit Person, Datum und Bezug zur Bestätigung;
- Commit- oder PR-Verweis, sofern vorhanden; andernfalls ausdrücklich kein Git-Verweis;
- verbleibende Einschränkungen und gegebenenfalls verknüpfte Folgeaufgaben.

## Historie erhalten

Abgeschlossene Einträge bleiben bestehen. Spätere Fehler oder Erweiterungen erzeugen neue, verknüpfte Aufgaben in TODO.md. Sachliche Berichtigungen werden als datierter Nachtrag kenntlich gemacht. Eine erledigte Spezifikationsaufgabe wird nicht als erledigte Produktfunktion bezeichnet.

## TASK-200 Titel archivierter Wikiseiten im Ticket nur mit Veröffentlichungsrecht zeigen

**Bezug:** TASK-193; REQ-TKT-002, REQ-ACL-004; DEC-207, DEC-210. **Abhängigkeiten:** keine, TASK-193 ist auf main. **Arbeitsstand:** Branch claude/project-thread-8d73za. Der schnelle Ablauf galt nicht (ändert, wer etwas sieht). **Verantwortlich:** claude-20261231-wikititle-01. **Abgeschlossen:** 2027-01-02.

**Grundlage:** Hinweis H2 der [Claude Schlussprüfung von TASK-193](docs/REVIEW_TASK-193_PR-474.md) und Holgers „ja“ vom 31. Dezember 2026. Das Wikimodul zeigt eine archivierte Seite, ihre Bilder und ihren Pfad nur mit `wiki.publish`; die Beziehungen zeigten den veröffentlichten Titel einer archivierten Seite bisher jeder Person mit `wiki.read`.

**Umfang:** Ein Ticket nennt den Titel einer archivierten Wikiseite nur Personen mit `wiki.publish` im Projekt der Seite. Alle anderen sehen die Verknüpfung mit der Marke „archiviert“ und ohne Titel, und das Lösen bleibt für jede Person mit Schreibrecht am Feld möglich. Dasselbe gilt für den Titel im Historieneintrag und für die Liste der Tickets einer archivierten Seite. Keine Migration, keine neuen Endpunkte, keine Rechteänderung am Wikimodul. Nicht Teil: die übrigen Hinweise H1, H3, H4 und H5 des Berichts, nicht archivierte Seiten, das Verknüpfen archivierter Seiten (bleibt abgelehnt).

**Abnahmekriterien:**
1. Ohne `wiki.publish` zeigt die Ansicht des Tickets für eine archivierte Seite die Marke und keinen Titel, mit `wiki.publish` den veröffentlichten Titel; nicht archivierte Seiten sind unverändert.
2. Der Historieneintrag zeigt den Titel einer archivierten Seite nur mit `wiki.publish`.
3. `GET /relations/pages/{id}/tickets` einer archivierten Seite antwortet ohne `wiki.publish` wie bei einer unbekannten Seite (404), mit `wiki.publish` unverändert.
4. Das Lösen der Verknüpfung einer archivierten Seite bleibt ohne Recht an der Seite möglich.

**Ergebnis:** Alle vier Kriterien erfüllt. `WikiService.pages` liefert für eine archivierte Seite ohne `wiki.publish` `PageInfo(null, true)` (Marke bleibt, Titel fehlt), `WikiService.readableProject` lässt eine archivierte Seite nur mit `wiki.publish` zu. Daraus folgen ohne weiteren Code die Ansicht ohne Titel („Seite nicht verfügbar“ mit der Marke), der Historieneintrag ohne Titel (`historyValue`), die Antwort 404 der Liste der Tickets der Seite und das unveränderte Lösen ohne Recht an der Seite. Vertragstext (`contracts/relations.openapi.yaml`), `backend/README.md` und die Javadoc der Ports `WikiPages` und `Relations` sind angeglichen; das Schema des Vertrags, die Oberfläche und die generierten Typen sind unverändert.

**Grenzen:** Frühere Historieneinträge speichern den Titel zum Zeitpunkt des Verknüpfens; er wird beim Lesen nach Rechten gefiltert, nichts wurde umgeschrieben. Der Browsertest der Oberfläche bildet archivierte Seiten nicht nach; die Sichtbarkeit ist im Backendtest belegt. Eine getrennte Prüfung wurde nicht angefordert.

**Prüfungen:** Gezielt: `RelationsApiTest` (10 von 10, PostgreSQL 16, Java 21); der erweiterte Test `wikiLinksFollowTheRightsOfTicketAndPage` ist ohne die Änderung rot (gegen main gelaufen, der Titel der archivierten Seite war für die Leserin nicht leer) und mit ihr grün. `validate_repository.py`, `task_board.py --check`, `git diff --check`. Die übrigen Suiten hat die CI des Ergebnis PR vollständig grün durchlaufen (fünf Prüfungen).

**Review:** Keine getrennte KI Prüfung angefordert; die Änderung ist klein und folgt der Entscheidung zu Hinweis H2.

**Abnahme:** Holger, 2027-01-02, im Projektgespräch: „abnahme eintragen“; bestätigt durch Merge dieses PR.

**Referenz:** Reservierung in PR #484, Ergebnis PR #486 (Commit `17b3b38`).

## TASK-196 Befunde der Prüfungen der Mail Benachrichtigungen beheben

**Bezug:** TASK-194; REQ-TKT-005, REQ-HD-005, REQ-ACL-003, REQ-ACL-004; DEC-208, DEC-209. **Abhängigkeiten:** Ergebnis von TASK-194 ist auf main (PR #477). **Arbeitsstand:** Branch claude/project-thread-ro84n4. Der schnelle Ablauf gilt nicht (Verhalten, Migration, Vertrag, Rechte, Mail). **Verantwortlich:** claude-20261229-notifyfix-01. **Abgeschlossen:** 2026-12-31.

**Grundlage:** [Codex Prüfung](docs/REVIEW_TASK-194_PR-477.md) und [Claude Prüfung mit Abgleich](docs/REVIEW_TASK-194_CLAUDE.md). Dort stehen Fundstellen, Abläufe und Folgen je Befund.

**Umfang:** Je Punkt die ganze Befundklasse.
1. *Rücksicherung* (Claude F1): `after-restore` hält Benachrichtigungen in `pending` und `sending`, auch mit eingereihtem, laufendem oder auf Wiederholung wartendem Auftrag, und nimmt sie nie von selbst wieder auf. Bericht, Audit, docs/BACKUP_RESTORE.md (Tabelle, Prüffall O09, Probe) und der Hinweis auf den erneuten Mailabruf.
2. *Rechte je Ereignisart* (Codex F1, Claude F2): Eine Mail geht nur an Personen, denen die Anwendung genau diese Auskunft selbst zeigt. Eskalation: die Leseregeln der SLA Ansicht (`customer`, `priority`). Kundenantwort per Mail und per Portalbeitrag: die Rechte, mit denen die Anwendung diesen Eintrag zeigt (bei Mails wie die Liste „Neue Kundenantworten“). Zuweisung: `ticket.read` und die Leseregel `title` für den Titel.
3. *Empfängerauswahl* (Codex F2, F5, F6): Die handelnde Person erhält bei keiner Ereignisart eine Mail, auch nicht bei selbst zugeordneter Kundenmail oder selbst ausgelöster Eskalation. Keine Obergrenze schließt eine berechtigte Person vor der Rechteprüfung aus. Adresse, Zuständigkeit, Gruppenmitgliedschaft und Schalter werden nach den Sperren gelesen.
4. *Ausfall des Mailservers* (Codex F4): Versandaufträge (Benachrichtigungen und Mailantworten) belegen zusammen nie alle Ausführer, auch bei einem Server, der die Verbindung annimmt und nicht antwortet; `sla.watch`, Mailabruf und andere Aufträge laufen weiter.
5. *Gehaltene Sperren* (Codex F3): Alle Endpunkte der Benachrichtigungen antworten 503 `notifications.busy` mit `Retry-After`, auch wenn schon die Vorprüfung des Rechts auf die gehaltene Rechtezeile wartet.
6. *Adresse* (Claude F3, Codex H2): Eine Regel für Konto, Datenbank und Versand (unter anderem höchstens 63 Zeichen je Namensteil). Bestandswerte, die sie verletzen, lassen die Migration nicht scheitern und sind benannt behandelt.
7. *Seite* (Claude F4, Codex F8): Jeder Ausgang des Speicherns (gespeichert, unverändert, Konflikt, Ablehnung, 503, Ladefehler) zeigt einen bleibenden Hinweis mit Fokus und passender Art. Der Browsertest zum Konflikt prüft, dass der Hinweis bleibt, und ist stabil.
8. *Klären* (Codex F7): Eine unklare Zeile kann mit `notifications.manage` als geklärt vermerkt werden, ohne erneuten Versand, mit Versions oder Sperrschutz, Audit und Anzeige.

**Nicht Teil:** erneutes Senden aus der Verwaltung, Portalbeiträge in „Neue Kundenantworten“ (TASK-197), die übrigen Hinweise beider Berichte, der Beispielabsender in den Demodaten (Holger entscheidet bei der Abnahme von TASK-194), dieselbe Vorprüfung der Rechte in den Verwaltungsendpunkten anderer Module.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Nach Sicherungspunkt, Versand, Rücksicherung und `after-restore` geht keine Benachrichtigung ein zweites Mal hinaus; nachgewiesen je Zustand der Zeile.
2. Je Ereignisart ist für jede fehlende Regel des Rechteprofils nachgewiesen, dass keine Mail geht, und mit allen Regeln, dass sie geht.
3. Handelnde Person, mehr als 200 Gruppenmitglieder und eine Änderung während der Vorbereitung sind je Fall nachgewiesen.
4. Mit hängendem SMTP Server und wartenden Versandaufträgen läuft `sla.watch` innerhalb seines Takts.
5. Gehaltene Rechtezeile und gehaltene Einstellungszeile antworten an jedem Endpunkt der Benachrichtigungen 503.
6. Grenzfälle der Adresse (63 und 64 Zeichen) sind an Konto und Datenbank nachgewiesen; was das Konto annimmt, nimmt der Versand an.
7. Jeder Ausgang der Seite ist im Browser nachgewiesen, mit Warten nach dem Erscheinen des Hinweises.
8. Vermerk „geklärt“ verändert nur unklare Zeilen, löst keinen Versand aus und steht im Protokoll.
9. Je Befund zuerst ein roter Test, eigene Gegenprüfung aller Varianten, getrennte Claude Prüfung vor dem Ergebnis PR; nur gezielte Tests, die übrigen Läufe übernimmt CI.

**Ergebnis:** Das Ergebnis liegt im Ergebnis PR dieser Aufgabe vor. Rücksicherung: `after-restore` hält offene Benachrichtigungen als `uncertain` mit dem Grund `notifications.restored` (Port `NotificationsRestore`, Bericht, Audit, docs/BACKUP_RESTORE.md). Rechteprofil je Art in `RecipientRights` mit den Gründen `no_read_right`, `no_answer_right` und `no_deadline_right`. Empfänger: die handelnde Person (Ereignisfeld `actor` oder Person der Anfrage) ist für alle Arten ausgenommen, die Obergrenze von 200 zählt nach der Rechteprüfung, Adresse, Zuständigkeit, Gruppe und Schalter werden nach den Sperren gelesen. Mailaufträge: `JobHandler.concurrencyGroup()` mit der Gruppe `mail.send` und höchstens Fäden minus eins je Ausführer. 503 `notifications.busy` auch bei der Vorprüfung des Rechts. Eine Adressregel in `platform.MailAddress` für Konto, Datenbank und Versand, Migration V0079 (setzt Bestandsadressen, die sie verletzen, auf null, und fügt `cleared_at` und `cleared_by` hinzu). Neuer Endpunkt `POST /notifications/items/{id}/clear` und die Seite mit bleibendem Hinweis, Fokus und der Schaltfläche „Als geklärt vermerken“. Der Konflikthinweis (TASK-198, PR #480) ist mit übernommen. Eigene Gegenprüfung: docs/REVIEW_TASK-196_SELF.md (19 Gegenproben, 18 gefangen) und getrennte Claude Prüfung docs/REVIEW_TASK-196_CLAUDE.md (nachbessern, klein; F1 bis F3 behoben: Zuweisung braucht die Leseregel `assignee`, Tests zu Zuständigkeit und Schalter, die Zusage zu den Arbeitsfäden gilt ab zwei Fäden). Benannte Grenzen: der Probelauf der Rücksicherung schaltet Benachrichtigungen nicht ein, der rote Beleg ist die Gegenprobe auf dem fertigen Stand und kein Lauf auf main, die Rechteprüfung beim Ereignis läuft nur oberhalb von 200 Kandidaten, Bestandsadressen gegen die Regel werden gelöscht, Portalantworten verlangen `ticket.read` und das lesbare Feld `mail` (Auslegung).

**Grenzen:** Der Probelauf der Rücksicherung (`tools/restore/drill.py`) schaltet Benachrichtigungen nicht ein; die Rücksicherung ist durch `AfterRestoreCommandTest` und `NotificationApiTest` belegt. Der rote Beleg ist die Gegenprobe auf dem fertigen Stand, kein Lauf auf main. Die Rechteprüfung beim Ereignis läuft nur oberhalb von 200 Kandidaten. Bestandsadressen, die die neue Adressregel verletzen, löscht V0079. Portalantworten verlangen `ticket.read` und das lesbare Feld `mail` (Auslegung). Die Zusage zu den Arbeitsfäden gilt ab zwei Fäden je Ausführer. Nicht Teil: erneutes Senden, Portalbeiträge in „Neue Kundenantworten“ (TASK-197), Vorprüfungen in den Verwaltungsendpunkten anderer Module.

**Prüfungen:** Gezielt: `NotificationApiTest` 29, `AfterRestoreCommandTest` 8, `JobExecutorTest` 27, `NotificationAddressMigrationTest` 2, `NotificationContractTest`, `ModuleStructureTest`, `DatabaseFoundationTest`, `IdentityContractTest`, `HelpdeskApiTest`, `PortalConversationApiTest`, `IdentityBusyApiTest`, Frontend `npm run verify` und `notifications.test.mjs` mit 21 Browsertests; 19 Gegenproben, 18 gefangen (docs/REVIEW_TASK-196_SELF.md). CI des Ergebnis PR vollständig grün (acht Prüfungen).

**Review:** Getrennte Claude Prüfung vor dem Ergebnis PR (docs/REVIEW_TASK-196_CLAUDE.md): nachbessern, klein; F1 bis F3 behoben, H1 bis H5 bearbeitet.

**Abnahme:** Holger, 2026-12-31, im Projektgespräch: „194 und 196 ist abgenommen“; bestätigt durch Merge dieses PR.

**Referenz:** Reservierung in PR #478, Ergebnis PR #481 (Commit `db11dc3`), Konflikthinweis PR #480.

## TASK-194 Mail Benachrichtigungen Stufe 1

**Bezug:** REQ-TKT-005, REQ-HD-005, REQ-ACL-003, REQ-ACL-004; DEC-205, DEC-208. **Abhängigkeiten:** TASK-192 ist auf main (PR #471); TASK-193 ist mit V0076 auf main (PR #474); diese Aufgabe nimmt V0077 und V0078. **Arbeitsstand:** Branch claude/project-thread-ro84n4. Der schnelle Ablauf gilt nicht (neues fachliches Verhalten, Migration, Vertrag, Rechte, Mail). **Verantwortlich:** claude-20261229-notify-01. **Abgeschlossen:** 2026-12-31.

**Auslegungen, die dieser Entwurf festlegt (Holger kann sie beim Merge der Reservierung ändern):**
1. *Empfängeradresse.* Konten haben bisher keine Mailadresse. Das Konto erhält ein optionales Feld „Mailadresse“, das die Verwaltung mit `accounts.manage` setzt und ändert (Kontenliste und Kontoformular, Prüfung des Formats, Eintrag im Prüfprotokoll der Kontenverwaltung). Eine Person ohne Adresse erhält keine Mail; das ist in der Kontenliste und in der Übersicht der Benachrichtigungen erkennbar. Das Lesen eines Mailattributs aus dem Verzeichnis ist nicht Teil (LDAP bleibt wie in DEC-075).
2. *Absender.* Die Mail geht über den SMTP Zugang einer vorhandenen Helpdesk Mailbox mit eingerichtetem SMTP, die eine Person mit dem neuen Unternehmensrecht `notifications.manage` als Absender der Benachrichtigungen wählt. Ohne Wahl wird nichts gesendet, und die Seite sagt das. Kein neuer Zugang, keine neuen Zugangsdaten.
3. *Inhalt.* Eine kurze Mail mit Art des Ereignisses, Ticketschlüssel, Projekt und Verweis auf das Ticket (Adresse der Anwendung aus der Mailvorlage, TASK-082). Der Titel erscheint nur, wenn die empfangende Person das Feld `title` lesen darf; der Text einer Kundenmail, einer Notiz oder einer Beschreibung steht nie in einer Benachrichtigung. Die Sprache (Deutsch oder Englisch) ist eine Einstellung des Unternehmens, Voreinstellung Deutsch.
4. *Empfänger je Ereignis.* Zuweisung: die neue zuständige Person, nicht wenn sie sich selbst zugewiesen hat. Neue Kundenantwort (Mail, die einem bestehenden Ticket zugeordnet wird, TASK-067, und Beitrag des Kunden im Portalgespräch): die zuständige Person des Tickets; ohne zuständige Person geht keine Mail, die Antwort bleibt in der Liste „Neue Kundenantworten“ sichtbar. SLA Eskalation: die lesenden Mitglieder der Gruppe der Stufe, dieselben Personen, die den Hinweis am Ticket sehen (TASK-070), je Stufe und Person eine Mail. Portalkonten, deaktivierte Konten und die handelnde Person selbst erhalten nie eine Mail.
5. *Einschalten.* Je Ereignisart ein Schalter des Unternehmens (Zuweisung, Kundenantwort, Eskalation), anfangs aus. Einstellungen je Person und eine Anzeige in der Anwendung bleiben die bestätigte Abweichung (Stufe 2, DEC-205).

**Umfang:**
1. Das Modul `notifications` mit der Warteschlange der Benachrichtigungen: Eine Zeile je Ereignis und Empfänger mit eindeutigem Schlüssel aus Art, Ticket, Ereignisnummer und Person, die im Commit der Änderung entsteht (die Zuweisung, die zugeordnete Kundenantwort, die gespeicherte Eskalationsstufe). Dieselbe Änderung wiederholt erzeugt keine zweite Zeile.
2. Der Versand als Hintergrundauftrag (TASK-054) mit den Zuständen wartend, gesendet, übersprungen (mit Grund), fehlgeschlagen und unklar, wie bei den Antworten an Kunden (TASK-058, 062 bis 064): Ein unklarer SMTP Zustand wird nicht von selbst wiederholt, sondern erfasst und von der Verwaltung geklärt; ein sicherer Fehlschlag wird begrenzt wiederholt.
3. Die Rechte werden beim Versand erneut geprüft: Konto aktiv und kein Portalkonto, Leserecht am Ticket, Leseregel der Felder des Inhalts, Schalter an. Wer das Ticket nicht mehr lesen darf, erhält nichts; die Zeile wird übersprungen.
4. Die Seite „Benachrichtigungen“ in der Verwaltung für `notifications.manage`: Absender wählen, drei Schalter, Sprache, die letzten Benachrichtigungen mit Zustand und Grund, Klärung unklarer Zeilen. Das Feld „Mailadresse“ im Kontoformular.
5. Migrationen V0077 (Identität: Mailadresse des Kontos) und V0078 (Benachrichtigungen), Vertrag `contracts/notifications.openapi.yaml` und die Erweiterung des Kontovertrags mit erzeugten Typen, Rechtekatalog, README und Dokumentation (PERMISSIONS, DEMO, FUNCTION_INVENTORY), Demodaten (Adresse der Demokonten, Beispielabsender ohne echten Versand).

**Nicht Teil:** Einstellungen je Person und Anzeige in der Anwendung (Stufe 2, bestätigte Abweichung), Benachrichtigungen bei Kommentaren, Erwähnungen, Statuswechseln, Fristen oder anderen Ereignissen, Mail an Kunden oder an Adressen außerhalb der Konten, Zusammenfassungen (Digest), Antworten auf eine Benachrichtigung per Mail, Push, automatische Zuweisung oder Statuswechsel durch die Eskalation, Lesen der Mailadresse aus LDAP, eigene Zugangsdaten für den Versand.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Eine Zuweisung, eine zugeordnete Kundenantwort und eine gespeicherte Eskalationsstufe erzeugen je Empfänger genau eine Mail mit dem beschriebenen Inhalt; ein wiederholter Lauf der Überwachung, ein erneutes Speichern derselben Zuweisung und eine Wiederholung des Auftrags erzeugen keine zweite Mail (nachgewiesen je Ereignisart).
2. Kein Empfänger erhält Inhalt, den er nicht lesen darf: ohne Leserecht am Ticket keine Mail, ohne Leserecht am Titel eine Mail ohne Titel; Text von Kundenmails, Portalbeiträgen und Notizen steht nie in einer Mail; ein Entzug der Rechte zwischen Ereignis und Versand verhindert den Versand.
3. Portalkonten, deaktivierte Konten, Konten ohne Adresse und die handelnde Person erhalten nichts; die Gründe stehen als übersprungen in der Übersicht, ohne Adresse oder Inhalt zu verraten, den die Verwaltung nicht lesen darf.
4. Ein Fehlschlag vor der Annahme wird begrenzt wiederholt; ein unklarer Zustand bleibt „unklar“ und wird nie von selbst erneut gesendet; die Verwaltung kann ihn klären. Ein Ausfall des Mailservers hält weder die Änderung am Ticket noch die Überwachung `sla.watch` auf.
5. Ohne gewählten Absender oder mit ausgeschaltetem Schalter wird nichts gesendet, und die Seite zeigt das; Format und Länge der Adresse werden geprüft (400 mit benannten Gründen); gehaltene Schlösser antworten 503 statt 500; Rechte, Sitzung und Konto werden am Commit erneut geprüft.
6. Gezielte Backend und Browser Tests mit einem Stand in des SMTP Servers; die übrigen Läufe übernimmt CI.

**Ergebnis:** Das Ergebnis liegt im Ergebnis PR dieser Aufgabe vor: Modul `notifications` mit Migration V0078 (Einstellungen, Warteschlange, Protokoll), Migration V0077 (Mailadresse am Konto mit `PUT /accounts/{id}/email`), Vertrag `contracts/notifications.openapi.yaml` und Erweiterung des Identitätsvertrags, Unternehmensrecht `notifications.manage`, die Ereignisse `TicketAssigned`, `CustomerAnswered` mit `entryId` und `EscalationReached`, der Versand als Auftrag `notifications.send` über den SMTP Zugang eines Helpdesk Postfachs mit den Zuständen wartend, gesendet, übersprungen, fehlgeschlagen und unklar, die Überwachung `notifications.watch`, die Prüfung der Rechte der Person beim Senden (`Permissions.inspectAccount`), die Seite „Benachrichtigungen“, die Mailadresse in der Kontenliste und synthetische Adressen der Demokonten, README, PERMISSIONS und DEMO. Eigene Gegenprüfung: docs/REVIEW_TASK-194_SELF.md mit gedeckten Varianten je Ereignisart und benannten Grenzen. Zwei Abweichungen vom Entwurf brauchen Holgers Urteil: keine Aktion „klären“ oder „erneut senden“ für unklare Zeilen (sie bleiben sichtbar und werden nie von selbst wiederholt) und kein Beispielabsender in den Demodaten (das Vorführimage hat keinen SMTP Server). Ausgeführt wurden nur gezielte Tests (Backend: NotificationApiTest 17, Vertrags und Strukturtests, Identitäts, Rechte, SLA, Ticket, Helpdesk und Portaltests der berührten Stellen; Frontend: tsc, 187 Unit Tests, Build, Browsertests notifications, accounts, navigation, jobs; Python: test_demo_tool); Gesamtläufe, Lifecycle Prüfung und Mutationen laufen in CI und bei Codex.

**Grenzen:** Stufe 1 ohne Einstellungen je Person, Anzeige in der Anwendung, Mails für Kommentare, Erwähnungen, Statuswechsel oder Fristen, Sammelmails und Antworten auf Benachrichtigungen. Die beiden Abweichungen der Übergabe sind mit TASK-196 teils aufgenommen: Eine Aktion „als geklärt vermerken“ gibt es seitdem (kein erneutes Senden); ein Beispielabsender fehlt in den Demodaten weiterhin, es geht in der Demo nie eine Mail hinaus. Portalbeiträge an Tickets ohne Zuständigkeit erscheinen nicht in „Neue Kundenantworten“ (TASK-197, blockiert).

**Prüfungen:** Gezielte Backend und Browser Tests der Aufgabe (`NotificationApiTest`, `NotificationContractTest`, Identitäts, Rechte, SLA, Ticket, Helpdesk und Portaltests der berührten Stellen, Frontend `npm run verify`, Browsertests); die übrigen Läufe übernahm CI. Eigene Gegenprüfung docs/REVIEW_TASK-194_SELF.md.

**Review:** Getrennte Prüfungen am 29. Dezember 2026: Codex (docs/REVIEW_TASK-194_PR-477.md) und Claude (docs/REVIEW_TASK-194_CLAUDE.md) empfehlen beide „nachbessern, dann annehmen“. Alle Befunde der beiden Berichte hat TASK-196 behoben (PR #481), bis auf die benannten Hinweise ohne Pflicht.

**Abnahme:** Holger, 2026-12-31, im Projektgespräch: „194 und 196 ist abgenommen“; bestätigt durch Merge dieses PR.

**Referenz:** Claim PR #472, Ergebnis PR #477, Prüfberichte PR #478; Nachbesserung TASK-196 (PR #481), Konflikthinweis TASK-198 (PR #480).

## TASK-199 Browsertest des Portals wartet auf die geladenen Daten

**Bezug:** REQ-PORTAL-001; DEC-197 (Schnellablauf); in der CI von PR #480 rot gewordener Browsertest `portal` (`0 !== 1` bei den Zeilen der Anfragenliste) und Holgers „Ja“ vom 30. Dezember 2026 auf den Vorschlag, das als kleinen PR zu beheben. **Verantwortlich:** claude-20261230-portaltest-01. **Abgeschlossen:** 2026-12-30.

**Abnahmekriterien:** (1) Der Test liest die Anfragenliste, die Breite der Seite und die Tagauswahl erst, wenn sie geladen sind, und ist auch mit verzögerten Antworten grün; (2) wo er erwartet, dass etwas fehlt, ist die zugehörige Antwort vorher da.

**Umfang:** Nur `frontend/tests/browser/portal.test.mjs`. Kein Produktcode, kein Testersatz, kein Vertrag.

**Ergebnis:** Die Überschrift der Seite ist vor den Listen da, die jeweils eigene Anfragen an den Server sind. Der Test wartet jetzt an vier Stellen auf den gelesenen Inhalt (Zeilen der Liste, Breite erst nach der Liste, zweimal die Tagauswahl) und an zwei Stellen auf die Antwort, bevor er ein Fehlen prüft (Markierung „neu“, interner Anhang). Die beiden letzten waren nie rot, hätten aber auch bei einem Fehler grün sein können. Im Produkt wurde kein Fehler gefunden: während des Ladens zeigt die Seite die Ladeanzeige und keinen falschen leeren Stand.

**Grenzen:** Andere Browsertests wurden nicht auf dasselbe Muster geprüft. Die Fälle, die eine verspätete Antwort mit fester Wartezeit von 300 Millisekunden prüfen, bleiben unverändert.

**Prüfungen:** Gezielt, Autor, Chromium und Playwright: Die Probe verzögert jeweils eine Art von Leseanfragen um 1,5 Sekunden. Vor der Änderung wurden damit vier Fälle rot, nach der Änderung sind mit verzögerten Listen, Tags, Aktivität, Anhängen, Gespräch und Sitzung sowie mit 0,6 Sekunden auf allen Leseanfragen 24 von 24 grün. Mit absichtlich falschem Testersatz (Markierung immer „neu“, interner Anhang im Portal) blieben die alten Prüfungen grün und die neuen werden rot. Ohne Probe dreimal 24 von 24 grün. Nicht gelaufen: übrige Browsertests und Backend Suiten, die übernimmt die CI.

**Review:** Keine getrennte KI Prüfung angefordert (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197).

**Referenz:** PR #482, Branch claude/project-thread-j61yc0.

## TASK-198 Benachrichtigungen: Konflikthinweis bleibt stehen

**Bezug:** REQ-TKT-005; DEC-197 (Schnellablauf); Befund F8 der Codex Prüfung und F4 der Claude Prüfung von TASK-194, Teil von Punkt 7 der TASK-196, und Holgers „Ja“ vom 29. Dezember 2026 auf den Vorschlag, das vorab im Schnellablauf zu beheben. **Verantwortlich:** claude-20261229-notifyreview-01. **Abgeschlossen:** 2026-12-29.

**Abnahmekriterien:** (1) Nach einem Versionskonflikt beim Speichern bleibt der Hinweis sichtbar, auch nachdem das Formular den neuen Stand zeigt; (2) der Browsertest wartet auf den neuen Stand, prüft dann den Hinweis und ist ohne die Änderung rot.

**Umfang:** `frontend/src/pages/NotificationsPage.tsx` (der Hinweis liegt bei der Seite statt im neu aufgebauten Formular), Browsertest `notifications`. Ohne Vertrag, Migration, Rechte und Verhalten des Servers.

**Ergebnis:** Der Hinweis „Die Einstellungen wurden inzwischen geändert.“ verschwindet nicht mehr beim Laden der aktuellen Fassung; „Aktualisieren“ räumt ihn weg. Der Browsertest, der auf main zeitabhängig rot war, ist damit stabil.

**Grenzen:** Fokus nach dem Speichern, Erfolgshinweis und die übrigen Ausgänge aus Punkt 7 bleiben in TASK-196.

**Prüfungen:** Gezielt, Autor, Chromium und Playwright: `notifications` dreimal 7 von 7 grün; ohne die Änderung dreimal rot; `tsc --noEmit`; `tests/*.test.ts` (187); `vite build`. Nicht gelaufen: übrige Browsertests und Backend Suiten, die übernimmt die CI.

**Review:** Keine getrennte KI Prüfung angefordert (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197).

**Referenz:** PR aus Branch claude/project-thread-j61yc0; Folge zu TASK-194.

## TASK-192 Kommentare und interne Notizen an Tickets

**Bezug:** REQ-TKT-003, REQ-ACL-003, REQ-ACL-004; DEC-205, DEC-206. **Abhängigkeiten:** keine. **Arbeitsstand:** Branch claude/project-thread-1ny51l, Claim PR #469, Ergebnis PR #471. Der schnelle Ablauf galt nicht (neues fachliches Verhalten, Migration, Vertrag, Rechte). **Verantwortlich:** claude-20261228-comments-01. **Abgeschlossen:** 2026-12-29.

**Entscheidung zur offenen Frage aus DEC-205:** Ein Kommentar ist eine interne Notiz und nie kundensichtbar. Die kundenlesbare Kommunikation bleibt die Mailantwort und der Beitrag des Portalgesprächs; sie tragen die Prüfung vor dem Versand, die Bindung an die Kundenorganisation (TASK-079) und die Zielgruppen der Anhänge und werden nicht ein zweites Mal als Kommentar abgebildet. Die Beiträge des Portalgesprächs sind also keine Kommentare. Die Ticketseite zeigt beides getrennt und klar gekennzeichnet.

**Umfang:**
1. Das Modul `comments` mit Notizen an Tickets: Klartext mit Zeilenumbrüchen von 1 bis 20.000 Zeichen, mit Autorin oder Autor, Zeit und Version.
2. Das Ticketfeld `comments` im Feldrechtemodell (Lesen und Schreiben getrennt) und die Projektaktion `ticket.comment` zum Schreiben. Portalkonten erhalten beides nie; die feste Feldliste der Portalregeln bleibt unverändert.
3. Ändern und Zurückziehen nur durch die Autorin oder den Autor, mit If-Match auf die Version. Frühere Fassungen bleiben erhalten und sind für Leser des Felds sichtbar; ein Löschen gibt es nicht.
4. Einträge in der Tickethistorie („Notiz hinzugefügt“, „geändert“, „zurückgezogen“) nur mit Art und Kennung, nie mit Text, sichtbar mit der Leseregel des Felds `comments`; die Version des Tickets bleibt.
5. Der Abschnitt „Interne Notizen“ auf der Ticketseite mit dem Hinweis „Nur intern, Kunden sehen das nicht“ vor dem Speichern, getrennt vom Abschnitt der Kundenkommunikation.
6. Migration V0075, Vertrag mit erzeugten Typen, README und Dokumentation (PERMISSIONS, DEMO, FUNCTION_INVENTORY), zwei Beispielnotizen in den Demodaten.

**Nicht Teil:** Kundensichtbare Kommentare, Dateien an einer Notiz (Anhänge bleiben am Ticket mit ihrer Zielgruppe), Erwähnungen von Personen, Benachrichtigungen (eigenes Paket danach), Suche in Notizen, Notizen als Quelle der KI Funktionen (die Antwortentwürfe an Kunden dürfen sie nicht kennen), Formatierung über Klartext hinaus, Löschen.

**Abnahmekriterien:**
1. Vor dem Speichern ist erkennbar, dass die Notiz nur intern ist; eine Notiz erscheint auf keinem Weg für ein Portalkonto (Portalendpunkte, Ticketantwort, Zeitleiste, Verlauf, Suche, KI Quellen), nachgewiesen je Weg. Einen Export von Notizen gibt es nicht.
2. Schreiben verlangt `ticket.comment` und die Schreibregel des Felds; ein Leseverbot des Felds verbirgt Notizen, Fassungen und Historieneinträge zugleich; fehlendes Recht antwortet wie ein unbekanntes Ticket.
3. Ändern und Zurückziehen nur durch die Autorin oder den Autor; ein zweiter gleichzeitiger Versuch auf dieselbe Version endet mit 412; Rechte, Sitzung und Konto werden am Commit erneut geprüft; ein gehaltenes Schloss antwortet 503 `comments.busy`.
4. Die Historie enthält nie den Text; die Ticketversion ändert sich nicht. Ein eigenes Prüfprotokoll gibt es nicht: die Fassungen mit Person und Zeit sind der Nachweis.
5. Leere, zu lange und ungültige Texte antworten 400 mit benannten Gründen; ein Ticket eines anderen Projekts oder Unternehmens ist nicht erreichbar.
6. Das Konto der Autorin oder des Autors kann deaktiviert werden; die Notizen bleiben mit ihrem Namen lesbar.
7. Gezielte Backend und Browser Tests; die übrigen Läufe übernimmt CI.

**Ergebnis:** Umgesetzt wie im Umfang beschrieben, Migration V0075 (`ticket_comment`, `ticket_comment_revision`), Vertrag `contracts/comments.openapi.yaml` mit `CommentContractTest` und erzeugten Typen, Oberfläche als Reiter „Interne Notizen“ der Ticketseite (Hinweis zur Zielgruppe vor dem Speichern, Ändern, Zurückziehen nach Rückfrage, Fassungen, Einträge ohne Text in der Historie), Rechtekatalog (`ticket.comment`, Feld `comments`), Stand in des Browsertests, Demodaten (Rechte der drei Gruppen, zwei Beispielnotizen an HELP-1, Prüfungen in `verify`) und README. Die Beiträge des Portalgesprächs und die Mailantworten sind keine Notizen (siehe Entscheidung oben).

**Grenzen:** Keine kundensichtbaren Kommentare, keine Dateien an Notizen, keine Erwähnungen, keine Benachrichtigungen, keine Suche in Notizen, keine Notizen als KI Quelle, kein Löschen. Ein zurückgezogener Text bleibt in den Fassungen für Leser des Felds lesbar (gewollt, Nachvollziehbarkeit). Die Reihenfolge der Reiter der Ticketseite hat sich geändert (Notizen vor Anhängen); der Browsertest der Pfeiltasten ist angepasst. Die Claude Prüfung nennt dazu: Die Notizen sind in docs/FUNCTION_INVENTORY.md und docs/RELEASE_V1.md noch nicht nachgeführt (H1), optisch leere Notizen aus unsichtbaren Zeichen werden gespeichert (H2), Zahlen und Wahrheitswerte werden als Text angenommen und ein einzelnes Ersatzzeichen wird verändert gespeichert (H3), eine 400 Antwort fehlt im Vertrag (H5) und der Testersatz antwortet ohne `ticket.read` mit einem anderen Code (H6).

**Prüfungen:** `CommentApiTest` (11 Fälle: Lebenslauf mit Versionen und Fassungen, nur die Autorin oder der Autor, Rechtematrix mit Leseverbot und Schreibverbot, Texte, Entzug, gleichzeitige Änderung, deaktiviertes Konto, Verlust der Schreibregel, gehaltene Schlösser für Hinzufügen, Ändern und Zurückziehen, Katalog, Suche), `CommentRequestsTest`, `CommentServicePortalGateTest`, `CommentContractTest`, `PortalAccountsApiTest#theInternalEndpointsStayClosed` (ein Portalkonto, auch mit ausdrücklich gegebenen Rechten, erreicht auf keiner Route eine Notiz und sieht keinen Text in Ticket, Gespräch oder Liste), `ModuleStructureTest` (kein Modul hängt von `comments` ab, daher keine Notiz in Suche, KI Quellen, Helpdesk oder Portal), `ApplicationLifecycleTest`, `DatabaseFoundationTest`, `MigrationConventionTest`, `PermissionsApiTest`, `PermissionsContractTest`; Frontend: Typprüfung, Einheitstests (187), Build, `comments.test.mjs` (9 Fälle) und die berührten Browserdateien (ticket-page, app, attachments, portal, helpdesk, accounts); `demo.py seed` und `verify` gegen die gepackte Anwendung mit PostgreSQL 16 (alle Prüfungen zu Notizen grün). Vier Gegenproben liefen rot (Autorenprüfung entfernt, Leseregel des Felds entfernt, Historienfilter entfernt, Text eines zurückgezogenen Eintrags in der Liste); die fünfte, das Portalgatter des Dienstes entfernt, überlebte alle API Tests, weil die Rechteprüfung des Kerns ein Portalkonto an dieser Stelle ohnehin abweist. Dafür gibt es jetzt `CommentServicePortalGateTest` mit einem Port, der alles erlaubt; mit entferntem Gatter ist er rot. Nicht gelaufen: die gesamten Backend und Browser Suiten, Mutationswerkzeug, Docker Image, CI übernimmt sie. CI auf dem Merge Commit `c4edba2`: alle sieben Prüfungen grün (backend, frontend, image, update, restore, repository-checks, qualification).

**Review:** Getrennte Claude Schlussprüfung am 29. Dezember 2026 (docs/REVIEW_TASK-192_PR-471.md, PR #473): annehmen, sechs Hinweise ohne Pflicht (H1 bis H6), kein Befund. Den Hinweis H4 (Text beim Zurückziehen) hat TASK-195 mit deutlicheren Texten aufgenommen (PR #475).

**Abnahme:** Holger, 2026-12-29, im Projektgespräch: „Abgenommen“; bestätigt durch Merge dieses PR. Die Hinweise H1, H2, H3, H5 und H6 sind damit nicht beauftragt.

**Referenz:** Claim PR #469, Ergebnis PR #471 (Commit `c4edba2`), Prüfbericht PR #473.

## TASK-193 Beziehungen zwischen Tickets und Verknüpfung mit Wikiseiten

**Bezug:** REQ-TKT-002, REQ-ACL-004; DEC-205, DEC-207. **Abhängigkeiten:** keine; TASK-097 und TASK-112 sind die Vorbilder für Feld, Historie und Rechte, die gleichzeitige Aufgabe „Kommentare an Tickets“ (DEC-205) läuft parallel und teilt sich nur TODO.md, AGENTS.md, CLAUDE.md und die Nummer der Migration. **Arbeitsstand:** Branch claude/project-thread-o3bome, Claim PR #470, Ergebnis PR #474. Der schnelle Ablauf galt nicht (neues fachliches Verhalten, Migration, Vertrag). **Verantwortlich:** claude-20261228-relations-01. **Abgeschlossen:** 2026-12-29.

**Umfang:**
1. Beziehungen zwischen Tickets der Arten „verwandt mit“ (gegenseitig), „blockiert“ mit der Gegenseite „blockiert durch“ und „Duplikat von“ mit der Gegenseite „hat Duplikate“, beidseitig am Ticket sichtbar und von beiden Seiten lösbar. Ein Ticket kann mit Tickets anderer Projekte desselben Unternehmens verbunden werden, jede Kombination aus Paar und Art einmal, höchstens 50 Beziehungen je Ticket.
2. Die Verknüpfung eines Tickets mit Wikiseiten desselben Projekts; die Wikiseite zeigt die lesbaren verknüpften Tickets in einem Abschnitt „Tickets“.
3. Das Ticketfeld `relations` mit eigenen Feldrechten (Ressourcentyp `ticket`), Einträge in der Historie beider Tickets ohne Änderung ihrer Version, Abschnitt „Beziehungen“ an der Ticketseite mit Suche und Verknüpfen, die Marke „blockiert“ an der Ticketseite und in der Ticketliste, solange ein lesbares blockierendes Ticket nicht erledigt ist.
4. Der Dienst `Relations` in einem Modul `relations` mit Migration, Vertrag `contracts/relations.openapi.yaml`, Oberfläche und Demodaten.

**Nicht Teil:** Unteraufgaben und Hierarchien (Abweichung, DEC-205), Beziehungen zu Anforderungen, Zeitbuchungen und Git Objekten (bestehen bereits), Beziehungen zwischen Wikiseiten, Suche und Filter nach Beziehungen, Massenänderung, Sperren von Statusübergängen durch „blockiert“, automatisches Schließen von Duplikaten, Benachrichtigungen, Beziehungen im Kundenportal.

**Abnahmekriterien:**
1. DEV-1 blockiert DEV-2: DEV-2 zeigt „blockiert durch DEV-1“, DEV-1 zeigt „blockiert DEV-2“; beide Historien zeigen den Eintrag, die Versionen beider Tickets bleiben unverändert; Lösen ist von beiden Seiten möglich.
2. Verknüpfen und Lösen verlangen `ticket.edit` am bearbeiteten Ticket, die Schreibregel des Feldes `relations` und `ticket.read` am Gegenstück; eine Wikiseite verlangt `wiki.read`. Ein nicht lesbares Gegenstück wird weder gezeigt noch gezählt und beim Verknüpfen wie ein unbekanntes behandelt; eine nicht lesbare Wikiseite erscheint nur als „Seite nicht verfügbar“ ohne Titel.
3. Zyklen werden abgelehnt: „blockiert“ bildet auch über Ketten (A blockiert B, B blockiert C, C blockiert A) und über nicht lesbare Tickets hinweg keinen Kreis, ohne in der Antwort etwas über nicht lesbare Tickets zu verraten; ein Ticket ist höchstens von einem anderen das Duplikat, nie von sich selbst und nie im Kreis.
4. Das Verhalten bei Archivierung ist festgelegt: Beziehungen bleiben bestehen; eine archivierte Wikiseite erscheint mit Marke „archiviert“ für Personen mit `wiki.read`.
5. Gleichzeitige Änderungen derselben Tickets sperren in fester Reihenfolge und antworten bei einem Sperrfehler wiederholbar (503) statt 500; Migration, Vertrag gegen Routen, Backend Tests, Browsertests an Ticketseite, Liste und Wikiseite, Demodaten.

**Ergebnis:** Modul `relations` mit Migration V0076 (`ticket_relation`, `ticket_wiki_link`), Vertrag `contracts/relations.openapi.yaml` (Routen unter `/api/v1/relations`), Ticketfeld `relations` mit Feldrechten (im Feldkatalog der Rechteverwaltung, Vertrag der Rechte 0.7.0), Historie in beiden Tickets ohne Versionsänderung, Zählung `blocked` in der Ticketliste, Abschnitt „Beziehungen“ an der Ticketseite, Abschnitt „Tickets“ an der Wikiseite und Demodaten (HELP-1 blockiert HELP-2, ist mit HELP-3 verwandt und mit der Wikiseite „Serviceanfrage ergänzen“ verknüpft). Gleichzeitige Änderungen sperren in fester Reihenfolge (Rechte, Unternehmenssperre, Ticketzeilen nach Textform der Bezeichner) und antworten bei einem Sperrfehler mit 503 `relation.busy`.

**Grenzen:** Die Kreisprüfung läuft über alle Beziehungen und kann schwach verraten, dass ein verborgener Pfad besteht; ebenso verraten `relation.has_original` und `relation.too_many` etwas über nicht lesbare Tickets (Hinweis H1 der Claude Prüfung, noch nicht in README und Vertrag benannt). Eine Beziehung zählt für die Grenze 50 auch mit nicht lesbarer Gegenseite; ein Blocker mit nicht lesbarem Status gilt als offen. Offen bleiben die Hinweise der Claude Prüfung: H2 (der Titel einer archivierten Wikiseite ist hier für `wiki.read` sichtbar, im Wikimodul nur für `wiki.publish`, Entscheidung Holgers steht aus), H3 (wer ein Ticket nur lesen darf, kann ihm Beziehungen anlegen lassen, nicht dokumentiert), H4 (ein Ladefehler des Abschnitts „Beziehungen“ bleibt unsichtbar) und H5 (Ladewege und gemeinsame Sperre nicht gemessen). Keine Unteraufgaben, keine Beziehungen zu Anforderungen, Zeiteinträgen und Git Objekten, keine Suche und Filter nach Beziehungen, kein Sperren von Statusübergängen, keine Benachrichtigungen, nichts im Kundenportal.

**Prüfungen:** Eigene Gegenprüfung docs/REVIEW_TASK-193_SELF.md. Gezielt, Autor: `RelationsApiTest` (10), `RelationsContractTest`, `TicketsApiTest` (14), `DatabaseFoundationTest`, `ModuleStructureTest`, `MigrationConventionTest`, `PermissionsContractTest`, `TicketsContractTest` gegen PostgreSQL 16; im Frontend `tsc --noEmit`, 187 Unit Tests und die Browsertests `relations`, `ticket-list`, `ticket-page`, `wiki` und `requirementLinks`. Die Claude Prüfung ließ `RelationsApiTest` (10), `RelationsContractTest`, `ModuleStructureTest`, `MigrationConventionTest`, das Erzeugen der Typen, `tsc`, `vite build` und den Browsertest `relations` (7) laufen, alle grün, dazu Gegenproben als Wegwerf Test (nicht im Bestand). Nicht gelaufen: Gesamtläufe, Mutationen, `lifecycle-check.sh`, Demo Lauf; die CI des Merge Commits `4109eae` und von PR #476 war grün.

**Review:** Getrennte Claude Schlussprüfung am 29. Dezember 2026 (docs/REVIEW_TASK-193_PR-474.md, PR #476): annehmen, fünf Hinweise ohne Pflicht (H1 bis H5), kein Befund.

**Abnahme:** Holger, 2026-12-29, im Projektgespräch: „193 ist abgenommen“; bestätigt durch Merge dieses PR. Die Hinweise H1 bis H5 sind damit nicht beauftragt.

**Referenz:** Claim PR #470, Ergebnis PR #474 (Commit `4109eae`), Prüfbericht PR #476.

## TASK-195 Interne Notizen: Hinweistexte zum Zurückziehen deutlicher machen

**Bezug:** REQ-TKT-003; DEC-197 (Schnellablauf); Hinweis H4 der Prüfung von TASK-192 (docs/REVIEW_TASK-192_PR-471.md) und Holgers Antwort „H4 das was du empfiehlst“ vom 29. Dezember 2026. **Verantwortlich:** claude-20261229-commentsreview-01. **Abgeschlossen:** 2026-12-29.

**Abnahmekriterien:** (1) Die Rückfrage vor dem Zurückziehen sagt, dass der Text in der Liste ausgeblendet wird, für alle Leser des Felds unter „Fassungen anzeigen“ lesbar bleibt und sich nicht löschen lässt; (2) die zurückgezogene Notiz sagt dasselbe kürzer; (3) das Eingabefeld für neue Notizen weist vorab auf das Fehlen des Löschens und auf Passwörter hin; (4) Deutsch und Englisch; (5) der Browsertest hält die Texte fest und ist mit den alten Texten rot.

**Umfang:** `frontend/src/i18n/de.ts` und `en.ts` (drei Texte), Browsertest `comments` (zwei Prüfungen im Test zum Zurückziehen). Ohne Vertrag, Migration, Rechte und Verhalten des Servers; das Zurückziehen blendet weiter nur aus (Grenze aus TASK-192 bleibt).

**Ergebnis:** Wer eine Notiz zurückzieht, erfährt vorher, dass der Text für andere Leser weiter in den Fassungen steht und nicht entfernt werden kann; wer eine Notiz schreibt, sieht das schon im Hinweis unter dem Feld.

**Grenzen:** Ein Weg, eine Notiz endgültig zu entfernen, besteht weiter nicht und wäre eine eigene Aufgabe auf Holgers Auftrag.

**Prüfungen:** Gezielt, Autor, Chromium und Playwright: `comments` (9 Fälle grün); mit den alten Texten ist der Test zum Zurückziehen rot; `tsc --noEmit`; Testdateien `tests/*.test.ts` (187); `vite build`. Nicht gelaufen: übrige Browsertests und Backend Suiten, die übernimmt die CI.

**Review:** Keine getrennte KI Prüfung angefordert (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197).

**Referenz:** PR aus Branch claude/project-thread-59d2ua; Folge zu TASK-192.

## TASK-001 Erste zentrale Spezifikation erstellen und prüfen

**GitHub:** [Issue #1](https://github.com/1uedev/task-manager/issues/1)

**Bezug:** REQ-PROD-003, REQ-DEV-001, REQ-DEV-002, REQ-DEV-004. **Abhängigkeiten:** keine. **Arbeitsstand:** Dokumentfassung im Repository; ursprüngliche Erstellung am 2026-10-12. **Verantwortlich:** Codex-Hauptsitzung-2026-10-12. **Abgeschlossen:** 2026-10-28.

**Umfang:** Gesprächsentscheidungen in Anforderungen, Abnahmekriterien, offene Fragen, Roadmap und gemeinsame Arbeitsregeln überführen.

**Abnahmekriterien:** Bestätigte Vorgaben und Vorschläge sind getrennt. IDs und Verweise sind konsistent. TODO und DONE unterscheiden Entwurf und Abnahme. Es wurde keine Anwendung implementiert. Holger hat die erste Dokumentfassung fachlich geprüft beziehungsweise Änderungswünsche benannt.

**Ergebnis:** README.md, REQUIREMENTS.md, DECISIONS.md, ROADMAP.md, AGENTS.md, CLAUDE.md, TODO.md und DONE.md liegen als erste Fassung vor. Fachliche Abnahme offen.

**Eigenprüfung am 2026-10-12:** 86 eindeutige Anforderungs-IDs mit Status und Abnahmekriterien, 24 Entscheidungs-IDs, 21 offene Fragen und 12 Aufgaben geprüft. Anforderungs-, Aufgaben- und Fragenverweise sowie lokale Dokumentlinks sind auf gültige Ziele geprüft; Pflichtangaben der Aufgaben sind vorhanden. Der Ordner enthält ausschließlich die acht Markdown-Dokumente. Diese Strukturprüfung ist kein unabhängiges Review und kein Nachweis implementierter Produktfunktionen.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-12“ festgehalten.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** [Issue #1](https://github.com/1uedev/task-manager/issues/1); kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-002 Umfang und spätere Funktionen vervollständigen

**GitHub:** [Issue #2](https://github.com/1uedev/task-manager/issues/2)

**Bezug:** REQ-PROD-002, REQ-PROD-003, REQ-EXT-001, REQ-TIME-003. **Abhängigkeiten:** Entwurf TASK-001 vorhanden; Priorisierung nach fachlicher Rückmeldung. **Arbeitsstand:** task/task-002-codex-inventory; Funktionsinventar und priorisierte Roadmap als Entwurf vorhanden. **Verantwortlich:** codex-20261016-inventory-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** V1-Vorschläge priorisieren, vollständiges Funktionsinventar der angestrebten Vergleichbarkeit erstellen und spätere Module abgrenzen. OPEN-020 und OPEN-021 einbeziehen.

**Abnahmekriterien:** Jeder Bereich hat Zweck, Mindestumfang, Abhängigkeit, Release-Status und Abnahmebeispiel. Bestätigte V1-Funktionen werden nicht ohne Entscheidung verschoben. Termine und Preise werden ohne Budget- und Kapazitätsbasis nicht zugesagt.

**Ergebnis:** [Funktionsinventar](docs/FUNCTION_INVENTORY.md) mit V1-Kern, Priorisierung aller V-Ergänzungen, späteren Funktionsbereichen, Mindestumfang, Abhängigkeiten, Abnahmebeispielen und KI-Nutzenbewertung. Roadmap verknüpft und konsolidiert. Bestätigte V1-Funktionen und frühe Ergänzungen bleiben erhalten; keine Preis-, Termin- oder Gleichheitszusage.

**Eigenprüfung am 2026-10-16:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Alle 86 REQ-IDs sind über Inventar und Bereichsverweise zugeordnet; V-Anforderungen auf Priorisierung geprüft. Herstellerseiten zur Bereichsabdeckung gelesen; eigene Mindestumfänge von Herstellerangaben getrennt. Keine Anwendungstests und keine unabhängige fachliche oder technische Abnahme.

**Nachtrag aus TASK-015 am 2026-10-16:** DEC-041 bestätigt die Priorität von Kanban, Gantt und einfachen Dashboards; die frühen Ergänzungen 2FA und Redmine-Import bleiben eingeplant. Übrige Prioritäten und Mindestumfänge bleiben Vorschläge.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-16“ festgehalten.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** [Issue #2](https://github.com/1uedev/task-manager/issues/2); kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-003 Architekturentscheidungen vorbereiten

**GitHub:** [Issue #3](https://github.com/1uedev/task-manager/issues/3)

**Bezug:** REQ-ARCH-001, REQ-ARCH-002, REQ-ORG-002, REQ-DATA-001, REQ-DATA-002, REQ-API-001. **Abhängigkeiten:** TASK-001; Abstimmung mit TASK-004 und TASK-005. **Arbeitsstand:** task/task-003-codex-architecture, separates Arbeitsverzeichnis; Architekturentwurf vorhanden. **Verantwortlich:** codex-20261013-architecture-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** OPEN-001, OPEN-002 und OPEN-013 bearbeiten. Go und Java bewerten, Modulgrenzen, Unternehmenskontext und API-Grundvertrag entwerfen.

**Abnahmekriterien:** Ein begründeter Entscheidungsvorschlag benennt Betrieb, Prüfbarkeit, Aufwand und Grenzen. PostgreSQL bleibt alleiniger V1-Datenbankumfang. Kein Technologie-Prototyp oder Anwendungscode ohne zusätzliche Beauftragung.

**Ergebnis:** [Architekturentwurf](docs/ARCHITECTURE.md) mit Go/Java-Vergleich, begründeter Empfehlung, Modul- und Datenhoheit, späteren Unternehmensgrenzen, API-Grundvertrag, Hintergrundaufträgen und Docker-Betriebsbild. PostgreSQL bleibt die einzige unterstützte Datenbank. Vorschläge für Leistung und Hardware sind keine Messergebnisse. Die Backendwahl war im ursprünglichen Entwurf offen; der nachstehende Nachtrag dokumentiert die bestätigte Auswahl. Detailverträge bleiben offen.

**Eigenprüfung am 2026-10-13:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Rechte- und Architekturentwurf auf konsistente Organisationsgrenzen, Feldrechte, Zugriffskontext und spätere 2FA geprüft. Quellen, Aufgabenverweise und Trennung von Vorschlag und Entscheidung geprüft. Keine Produkt-, Last- oder Integrationstests; keine unabhängige technische Prüfung.

**Nachtrag aus TASK-015 am 2026-10-16:** DEC-039 bestätigt Java mit Spring Boot; Versionen, TypeScript und Modulstruktur bleiben offen. DEC-040 legt zunächst gegenseitige KI-Reviews fest; zusätzliche menschliche Prüfung bleibt offen.

**Nachtrag aus TASK-017 am 2026-10-16:** DEC-042 bis DEC-044 bestätigen React/TypeScript, modularen Monolithen und HTTP/JSON im REST-Stil mit OpenAPI. Die frühere offene Grundauswahl ist damit entschieden; konkrete Modul- und API-Verträge bleiben prüfpflichtig.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-13“ festgehalten.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** [Issue #3](https://github.com/1uedev/task-manager/issues/3); kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-004 Identität und Berechtigungen spezifizieren

**GitHub:** [Issue #4](https://github.com/1uedev/task-manager/issues/4)

**Bezug:** REQ-ACL-001 bis REQ-ACL-005, REQ-AUTH-001 bis REQ-AUTH-004, REQ-PORTAL-003. **Abhängigkeiten:** TASK-001. **Arbeitsstand:** task/task-004-claude-rights, separates Arbeitsverzeichnis; koordinierte Übergabe an Codex am 2026-10-13. **Verantwortlich:** codex-20261013-rights-fallback-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** OPEN-004, OPEN-005 und OPEN-006 beantworten. Rechtekonflikte, externe Sicht, Feldrechte, LDAP-Lebenszyklus und 2FA-Termin festlegen.

**Abnahmekriterien:** Eine Rechte-Matrix und positive sowie negative Beispiele decken API, Suche, Exporte, E-Mail, Dateien und KI ab. Authentifizierung und fachliche Berechtigung bleiben getrennt. Fachliche Entscheidungen sind von technischen Vorschlägen unterscheidbar.

**Übergabe:** Die reservierte Claude-Sitzung konnte wegen eines ungültigen OAuth-Zugangs keinen Entwurf erzeugen. Die koordinierende Sitzung weist die Entwurfserstellung ausdrücklich Codex zu. Kein Claude-Review wird behauptet; ein späterer Einsatz erfordert erneute Anmeldung.

**Ergebnis:** [Rechteentwurf](docs/PERMISSIONS.md) mit Gruppenmatrix, Auswertungsregeln, Datenwegen, LDAP-Lebenszyklus und 16 fachlichen Prüfszenarien. Holgers drei Entscheidungen sind als DEC-027 bis DEC-029 in Anforderungen, Entscheidungen und Roadmap übernommen. Die weiteren Umsetzungsvorschläge bleiben offen.

**Eigenprüfung am 2026-10-13:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Dokumente auf Widersprüche zur Organisationssicht, Feldverbotsregel und 2FA-Einordnung geprüft. Keine Produkt- oder Sicherheitstests ausgeführt, da keine Anwendung implementiert ist. Keine unabhängige Prüfung und kein Claude-Review.

**Nachtrag aus TASK-015 am 2026-10-16:** DEC-040 bestätigt gegenseitige KI-Reviews auch für Rechte und Anmeldung. Zusätzliche menschliche Prüfung bleibt offen; die fachliche Gesamtprüfung ist damit nicht erfolgt.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-13“ festgehalten.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** [Issue #4](https://github.com/1uedev/task-manager/issues/4); kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-005 Fachmodell und Projektkonfiguration konkretisieren

**GitHub:** [Issue #5](https://github.com/1uedev/task-manager/issues/5)

**Bezug:** REQ-ORG-003, REQ-TKT-001 bis REQ-TKT-005, REQ-TIME-001, REQ-TIME-002, REQ-REQ-001 bis REQ-REQ-003. **Abhängigkeiten:** TASK-001; Abstimmung mit TASK-004. **Arbeitsstand:** task/task-005-codex-domain; Fachmodellentwurf vorhanden. **Verantwortlich:** codex-20261013-domain-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** OPEN-007 und OPEN-021 bearbeiten. Standardfelder, Beziehungen, Status, Regeln, Zeitkorrekturen und Anforderungsfreigaben beschreiben.

**Abnahmekriterien:** Änderungen bestehender Projektregeln sind durchgespielt. Verborgene Pflichtfelder, Archivierung und Änderungen nach Freigabe haben eindeutige Regeln. API und Oberfläche verwenden dieselbe Fachlogik.

**Ergebnis:** [Fachmodellentwurf](docs/DOMAIN_MODEL.md) mit Service- und Entwicklungsprojekt, Standardfeldern, Konfigurationsänderungen, verborgenen Pflichtfeldern, Beziehungen, Archivierung, Zeitkorrekturen und 16 fachlichen Prüffällen. Holgers Freigaberegel für neue Anforderungsrevisionen ist als DEC-030 in Anforderungen und Roadmap übernommen. Weitere Detailregeln bleiben Vorschläge.

**Eigenprüfung am 2026-10-13:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Objekt- und Rechteabgrenzung, Zeitkorrekturbeispiel und Trennung von neuer Revision und späterer Baseline geprüft. Keine Anwendungstests und kein unabhängiges technisches Review.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-13“ festgehalten.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** [Issue #5](https://github.com/1uedev/task-manager/issues/5); kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-006 Helpdesk Portal und SLA Regeln ausarbeiten

**GitHub:** [Issue #6](https://github.com/1uedev/task-manager/issues/6)

**Bezug:** REQ-HD-001 bis REQ-HD-005, REQ-PORTAL-001 bis REQ-PORTAL-003; Präzisierung des Abnahmevorschlags in REQ-TKT-005. **Abhängigkeiten:** TASK-001; Rechte aus TASK-004. **Arbeitsstand:** task/task-006-codex-helpdesk; Helpdesk- und SLA-Entwurf vorhanden. **Verantwortlich:** codex-20261013-helpdesk-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** OPEN-008 und OPEN-009 bearbeiten. Nachrichtenwege, Postfächer, Kundenidentität und Servicekalender festlegen.

**Abnahmekriterien:** Wochenenden, Feiertage, Zeitumstellung, Pausen, Wiedereröffnung und Prioritätswechsel sind anhand konkreter Zeitpunkte berechenbar. Doppelte Mails und Eskalationsversuche führen nicht zu unkontrollierten Doppelaktionen.

**Ergebnis:** [Helpdesk- und SLA-Entwurf](docs/HELPDESK_SLA.md) mit Mail-/Portalabläufen, Versandzuständen, Regel- und Kalenderzuordnung, 14 berechenbaren SLA-Fällen und zwölf weiteren Fachprüffällen. DEC-031 und DEC-032 dokumentieren Holgers Auswahl zur Prüfwarteschlange und Kundenpause. Anforderungen und Roadmap sind nachgeführt; andere Details bleiben Vorschläge.

**Eigenprüfung am 2026-10-13:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. 17 Termin-/Offsetberechnungen mit separater Python-datetime/zoneinfo-Hilfsrechnung geprüft. Abgleich mit Rechte- und Fachmodellentwurf durchgeführt. Keine implementierte SLA-Engine, keine Mailintegration und keine Anwendungstests; kein unabhängiges Review.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-13“ festgehalten.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** [Issue #6](https://github.com/1uedev/task-manager/issues/6); kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-007 Wiki Sprachen und Unternehmensauftritt spezifizieren

**GitHub:** [Issue #7](https://github.com/1uedev/task-manager/issues/7)

**Bezug:** REQ-DOC-001 bis REQ-DOC-004, REQ-I18N-001 bis REQ-I18N-003, REQ-BRAND-001, REQ-BRAND-002, REQ-UX-001. **Abhängigkeiten:** TASK-001. **Arbeitsstand:** task/task-007-codex-wiki, separates Arbeitsverzeichnis; Wiki-, Sprach- und Brandingentwurf vorhanden. **Verantwortlich:** codex-20261015-wiki-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** OPEN-011 und OPEN-015 bearbeiten. Editor, Dokumentformat, Sprachfassungen, Konfliktbehandlung und Vorlagen entwerfen.

**Abnahmekriterien:** Einsprachige Seiten sind ohne Übersetzungszwang nutzbar. Wiederholte Bearbeitung erhält Inhalte. Sprache, Zeitzone und Formatierung sind abgegrenzt. Anwendung, Portal, Anmeldung und E-Mail sind beim Branding berücksichtigt.

**Ergebnis:** [Wiki-, Sprach- und Brandingentwurf](docs/WIKI_I18N_BRANDING.md) mit bestätigter Entwurfs-/Veröffentlichungstrennung (DEC-033), Sprachfassungen, Konfliktablauf, zwei Editor-Kandidaten, synthetischer Beispielseite, DE/EN-Mailvorlage und 16 fachlichen Prüffällen. Anforderungen, Roadmap und offene Entscheidungen sind nachgeführt. Die weiteren Detailregeln bleiben Vorschläge.

**Eigenprüfung am 2026-10-15:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Veröffentlichung, Rechte, Sprachrückfall und Vorlagen mit den bestehenden Entwürfen abgeglichen; Editor-Grundlagen anhand zweier Primärquellen geprüft. Keine Editorimplementierung, Browser-, Mailclient- oder Anwendungstests und kein unabhängiges Review.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-15“ festgehalten.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** [Issue #7](https://github.com/1uedev/task-manager/issues/7); kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-008 KI Umfang und Freigabeablauf festlegen

**GitHub:** [Issue #8](https://github.com/1uedev/task-manager/issues/8)

**Bezug:** REQ-AI-001 bis REQ-AI-009, REQ-PERF-004; bestätigte V1-Ergänzung in REQ-PROD-002. **Abhängigkeiten:** TASK-001; Abstimmung mit TASK-004. **Arbeitsstand:** task/task-008-codex-ai, separates Arbeitsverzeichnis; KI-Anwendungsfallentwurf vorhanden. **Verantwortlich:** codex-20261015-ai-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** OPEN-003 und OPEN-019 entscheiden. Skills, Provider-Konfiguration, erste Anwendungsfälle und Datenwege konkretisieren.

**Abnahmekriterien:** Alle Fachbereiche besitzen eine Nutzenbewertung. Nur Administratoren konfigurieren Modelle und Skills. Jeder ändernde Anwendungsfall besitzt eine sichtbare Bestätigung, Konfliktbehandlung und erneute Rechteprüfung. Lokaler Betrieb wechselt nicht still in die Cloud.

**Ergebnis:** [KI-Anwendungsfallentwurf](docs/AI_USE_CASES.md) mit vier bestätigten V1-Funktionen für interne berechtigte Benutzer (DEC-034, DEC-035), Kontext- und Empfängergrenzen, versionierten Markdown-Skills, Providervertrag, Bestätigung, Kosten-/Ausfallvorschlägen und 16 fachlichen Prüffällen. Weitere Fachbereiche erhalten eine Nutzenbewertung. Anforderungen und Roadmap sind nachgeführt.

**Eigenprüfung am 2026-10-15:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Datenwege, Bestätigung, Anforderungsrevision, Wiki-Veröffentlichung und SMTP-Grenzen mit den bestehenden Entwürfen abgeglichen. Keine Modellaufrufe, Integrationstests, Qualitätsmessungen oder Produktimplementierung; kein unabhängiges technisches Review.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-15“ festgehalten.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** [Issue #8](https://github.com/1uedev/task-manager/issues/8); kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-009 Git und spätere Migration eingrenzen

**GitHub:** [Issue #9](https://github.com/1uedev/task-manager/issues/9)

**Bezug:** REQ-GIT-001 bis REQ-GIT-003, REQ-MIG-001, REQ-MIG-002, REQ-API-002. **Abhängigkeiten:** TASK-001. **Arbeitsstand:** task/task-009-codex-git, separates Arbeitsverzeichnis; Git- und Migrationsentwurf vorhanden. **Verantwortlich:** codex-20261015-git-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** OPEN-010 und den Migrationsteil von OPEN-016 bearbeiten. Git-Varianten und Objektarten wählen, Importquellen priorisieren.

**Abnahmekriterien:** Zuordnung und Anzeige sind klar von späteren Git-Schreibaktionen getrennt. Quellenzugriff, Metadatenrechte und Aktualisierung sind definiert. Die erste Version verspricht keinen Import; die anschließende Migration besitzt einen begrenzten, überprüfbaren Umfang.

**Ergebnis:** [Git- und Migrationsentwurf](docs/GIT_MIGRATION.md) mit drei vorgeschlagenen Objektarten, Benutzer-/Quellrechten, Aktualisierung und Fehlerfällen sowie begrenztem Redmine-Import, Zuordnung, Probelauf und Umschaltung. Acht Git- und acht Migrationsprüffälle sind beschrieben. DEC-036 und DEC-037 dokumentieren Holgers Auswahl; Anforderungen und Roadmap sind nachgeführt.

**Eigenprüfung am 2026-10-15:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Rechte, Wiki-Veröffentlichung und KI-Umfang mit bestehenden Entwürfen abgeglichen; technische Grundlagen anhand offizieller GitHub-, GitLab- und Redmine-Dokumentation geprüft. Keine Anbieteranbindung, Extraktion, Migration oder Anwendungstests ausgeführt; kein unabhängiges Review.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-15“ festgehalten.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** [Issue #9](https://github.com/1uedev/task-manager/issues/9); kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-010 Betrieb Sicherheit und Leistung planen

**GitHub:** [Issue #10](https://github.com/1uedev/task-manager/issues/10)

**Bezug:** REQ-OPS-001 bis REQ-OPS-006, REQ-SEC-001, REQ-PERF-001 bis REQ-PERF-004, REQ-DATA-003, REQ-DATA-004. **Abhängigkeiten:** TASK-001; Abstimmung mit TASK-003. **Arbeitsstand:** task/task-010-codex-ops, separates Arbeitsverzeichnis; Betriebs- und Lastentwurf vorhanden. **Verantwortlich:** codex-20261015-ops-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** OPEN-012, OPEN-014 und Aufbewahrung aus OPEN-016 bearbeiten. Docker-Betrieb, Persistenz, Internetbedarf, Sicherung, Updates, Risiken und Lastprofil beschreiben.

**Abnahmekriterien:** Ressourcenannahmen sind nachvollziehbar, ohne feste RAM-Grenze. Die SSD-Planung berücksichtigt Anhänge. Wiederanlauf, zulässiger Datenverlust und Leistungsziele sind vor Tests festgelegt. Vorschläge werden nicht als gemessene Systemanforderungen ausgegeben.

**Ergebnis:** [Betriebsentwurf](docs/OPERATIONS.md) mit Docker-Referenzinstallation, Persistenz, Netzwegen, gemeinsamen Sicherungspunkten, Wiederanlauf, Updates, Aufbewahrung, Fünfjahres-Speicherrechnung, Lastprofil und 16 vorgeschlagenen Prüffällen. DEC-038 dokumentiert Holgers RPO-/RTO-Ziele; Anforderungen und Roadmap sind nachgeführt. Hardware, Leistungswerte und Detailverfahren bleiben Vorschläge.

**Eigenprüfung am 2026-10-15:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Speicher-, Durchsatz- und Lastrechnungen separat mit Python geprüft; Docker-/PostgreSQL-Grundlagen anhand offizieller Dokumentation geprüft. Abgleich mit Mailversand, Wiki, Git, KI und Rechteentzug durchgeführt. Keine Containerinstallation, Sicherung, Wiederherstellung, Last- oder Sicherheitstests an einer Anwendung; kein unabhängiges technisches Review.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-15“ festgehalten.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** [Issue #10](https://github.com/1uedev/task-manager/issues/10); kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-011 Gemeinsamen Entwicklungs und Review Ablauf beschließen

**GitHub:** [Issue #11](https://github.com/1uedev/task-manager/issues/11)

**Bezug:** REQ-DEV-001 bis REQ-DEV-005. **Abhängigkeiten:** TASK-001. **Arbeitsstand:** task/task-011-codex-review; Entwicklungs- und Review-Vorschlag vorhanden. **Verantwortlich:** codex-20261016-review-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** OPEN-017 und OPEN-018 entscheiden. Koordination, getrennte Arbeitsstände, Aufgabenreservierung, PRs, technisches Review und fachliche Abnahme definieren.

**Abnahmekriterien:** Zwei gedachte gleichzeitige KI-Sitzungen können Aufgaben eindeutig übernehmen und übergeben. Eine veraltete TODO-Kopie überschreibt keinen aktuellen Stand. Fachliche Freigabe und technische Prüfung haben benannte Verantwortlichkeiten. Die technische GitHub-Einrichtung erfolgt separat in TASK-013. Weitergehende Review-Regeln werden hier geprüft.

**Ergebnis:** [Entwicklungs- und Review-Entwurf](docs/DEVELOPMENT_REVIEW.md) mit Rollen, risikogerechten Nachweisen, Commitbezug, acht Koordinations-/Unterbrechungsszenarien und klarer Trennung von Integration, technischer Prüfung und Fachabnahme. Bestehende AGENTS-Regeln bleiben gültig; zusätzliche Freigabeschwellen bleiben vorgeschlagen; den bestätigten anfänglichen Review-Weg ergänzt der nachstehende Nachtrag.

**Eigenprüfung am 2026-10-16:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Acht Ablaufszenarien gedanklich geprüft. Zwei Fälle zusätzlich in isolierten temporären Git-Repositories ausgeführt: konkurrierende Eigentümer derselben Aufgabe erzeugten einen Textkonflikt; unabhängige Aufgaben ließen sich unter Erhalt beider Eigentümer zusammenführen. Das beweist keine atomare Sperre, verhindert kein bewusstes Zurückkopieren veralteter Inhalte und ersetzt weder reale parallele KI-Tests noch unabhängiges technisches Review.

**Nachtrag aus TASK-015 am 2026-10-16:** DEC-040 bestätigt zunächst gegenseitige KI-Reviews; menschliche technische Prüfung bleibt ausdrücklich offen. Die Antwort nimmt weder alle Review-Details noch den Gesamtentwurf ab.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-16“ festgehalten.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** [Issue #11](https://github.com/1uedev/task-manager/issues/11); kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-012 Planungsstand zur Architekturfreigabe zusammenführen

**GitHub:** [Issue #12](https://github.com/1uedev/task-manager/issues/12)

**Bezug:** REQ-PROD-003, REQ-DEV-004, REQ-DEV-005. **Abhängigkeiten:** TASK-002 bis TASK-011 im für V1 und Architektur erforderlichen Umfang. **Arbeitsstand:** task/task-012-codex-readiness; zentrale Entscheidungsvorlage vorhanden, Architekturfreigabe weiterhin offen. **Verantwortlich:** codex-20261016-readiness-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** Entscheidungen, Anforderungskatalog, Abnahmeszenarien und Roadmap konsistent zusammenführen.

**Abnahmekriterien:** Kritische Architekturfragen sind entschieden. Restfragen haben Zuständigkeit und Fälligkeit. Der fachlich freigegebene Umfang ist sichtbar; keine Implementierung wird automatisch ausgelöst.

**Ergebnis:** [Entscheidungsübersicht zur Architekturfreigabe](docs/ARCHITECTURE_READINESS.md) mit bestätigtem Kern, allen 21 offenen Entscheidungsbereichen, Zuständigkeiten/Fälligkeiten, Prüfungspaketen und Nachweisübersicht. Sie verknüpft sämtliche Fachentwürfe. Kritische Entscheidungen und fachliche Abnahme stehen weiterhin aus; die Abnahmekriterien dieser Aufgabe sind daher noch nicht vollständig erfüllt. Keine Programmierung ausgelöst.

**Eigenprüfung am 2026-10-16:** Repository-Validator, elf Regressionstests und git diff --check erfolgreich. Alle 21 OPEN-IDs in der Entscheidungstabelle erfasst; 86 Anforderungen im Inventar zugeordnet, 31 V-Anforderungen dort priorisiert. Bestätigte DEC-001 bis DEC-038 bleiben unverändert. Nur vorhandene Dokument-, Rechen- und Git-Beispielnachweise angeführt; keine Produktmessung oder unabhängige Abnahme behauptet.

**Nachtrag aus TASK-015 am 2026-10-16:** Die drei Antworten sind in der Entscheidungsvorlage und den Fachentwürfen nachgeführt. Weitere Architekturentscheidungen und die fachliche Gesamtabnahme stehen weiterhin aus.

**Nachtrag aus TASK-017 am 2026-10-16:** DEC-042 bis DEC-044 bestätigen die weitere Grundauswahl. REQ-ARCH-002 wechselt von V zu B; der aktuelle Katalog enthält dadurch 56 B- und 30 V-Anforderungen. Die oben dokumentierte frühere Eigenprüfung mit 31 V bleibt als historischer Prüfstand erhalten.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-16“ festgehalten.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** [Issue #12](https://github.com/1uedev/task-manager/issues/12); kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-013 GitHub Arbeitsumgebung einrichten

**GitHub:** [Issue #13](https://github.com/1uedev/task-manager/issues/13)

**Bezug:** REQ-DEV-001, REQ-DEV-002, REQ-DEV-003, REQ-DEV-005. **Abhängigkeiten:** vorhandene Spezifikation und DEC-025. **Arbeitsstand:** Bootstrap-Commit 9b791e0 auf main; Verknüpfungen und Nachweise im Branch setup/task-013-task-links. **Verantwortlich:** Codex-Hauptsitzung-2026-10-13. **Abgeschlossen:** 2026-10-28.

**Umfang:** Das vom Auftraggeber angelegte Repository mit den zentralen Dokumenten, gemeinsamen KI-Regeln, Aufgaben-Issues, PR-Vorlage, Strukturprüfung und Schutz des Integrationsbranches einrichten. Die aktuelle Beauftragung umfasst die technische Einrichtung; die fachliche Abnahme der Produktspezifikation bleibt offen.

**Abnahmekriterien:** Dokumente sind auf GitHub erreichbar. Jede bestehende Aufgabe besitzt einen verknüpften Issue-Einstieg. Die lokale Strukturprüfung und GitHub CI laufen erfolgreich. main verlangt Pull Requests und den aktuellen erfolgreichen Prüfstatus; gewaltsames Überschreiben und Löschen sind gesperrt. Eine neue KI-Sitzung findet Start-, Reservierungs- und Übergabeanleitung. Einschränkungen der Review-Regeln sind dokumentiert.

**Ergebnis:** Dokumente, gemeinsame Regeln, Vorlagen und Prüfskripte sind veröffentlicht. Alle 13 Aufgaben haben Issues. main verlangt Pull Requests, einen aktuellen erfolgreichen repository-checks-Lauf von GitHub Actions und aufgelöste Review-Gespräche; Force-Push und Löschen sind auch für Administratoren gesperrt.

**Prüfungen:** Lokale Strukturprüfung und elf Regressionstests bestanden. [Erster GitHub-CI-Lauf](https://github.com/1uedev/task-manager/actions/runs/38366179158) erfolgreich. Repository-Einstellungen und Branchschutz über die GitHub-API zurückgelesen. Kein unabhängiges Review und keine fachliche Produktfreigabe behauptet.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** [Integrierter Ergebnis-PR #14](https://github.com/1uedev/task-manager/pull/14), einschließlich erfolgreicher PR-Prüfung. Abschluss PR #187.

## TASK-014 Regressionstest von freien Aufgaben entkoppeln

**Bezug:** REQ-DEV-002, REQ-DEV-003, REQ-DEV-005. **Abhängigkeiten:** TASK-013; Fehler durch Reservierung von TASK-012 sichtbar. **Arbeitsstand:** task/task-014-codex-contract-fix; korrigierter Regressionstest vorhanden. **Verantwortlich:** codex-20261016-contract-fix-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** Vorhandenen Test test_active_task_requires_owner unabhängig vom aktuellen Aufgabenbestand machen. Produktcode und Validatorregeln bleiben außerhalb des Umfangs.

**Abnahmekriterien:** Test prüft eine aktive Aufgabe ohne Besitzer auch dann, wenn keine freie Aufgabe mehr existiert. Alle vorhandenen Tests bestehen; der negative Nachweis bleibt wirksam. Keine Pflichtprüfung wird deaktiviert.

**Ergebnis:** Der Test verwendet eine eigene synthetische Aufgabe und prüft sowohl IN ARBEIT als auch BEREIT ZUR PRÜFUNG auf fehlenden Besitzer. Ein gültiger Besitzer beseitigt den Fehler. Der produktive Validator und seine Regeln bleiben unverändert.

**Eigenprüfung am 2026-10-16:** Repository-Validator, elf Regressionstests und git diff --check erfolgreich. Zusätzlich eine temporäre Repository-Kopie ohne irgendeine OFFEN-Aufgabe validiert und alle elf Tests dort erfolgreich ausgeführt. Der vorherige Fehlschlag der TASK-012-Reservierung ist damit lokal reproduzierbar behoben; deren GitHub-Prüfung muss nach Integration erneut laufen.

**Nachtrag am 2026-10-16:** Fix über PR #39 integriert; Reservierung PR #37 auf aktuellen main aktualisiert, alle elf Tests und GitHub-Pflichtprüfung erfolgreich, anschließend regulär integriert. Keine Schutzregel umgangen.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-16“ festgehalten.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-015 Bestätigte Backend-, Review- und Prioritätsentscheidungen eintragen

**Bezug:** REQ-ARCH-001, REQ-DEV-004, REQ-DEV-005, REQ-PROD-003, REQ-EXT-001. **Abhängigkeiten:** TASK-002, TASK-003, TASK-011, TASK-012 als Entwürfe und Holgers ausdrückliche Auswahl vom 16. Oktober 2026. **Arbeitsstand:** task/task-015-codex-decisions; bestätigte Auswahl und betroffene Planungsdokumente nachgeführt. **Verantwortlich:** codex-20261016-decisions-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** Drei bestätigte Auswahlentscheidungen mit neuen DEC-IDs festhalten und betroffene Anforderungen, Architektur, Review-Regeln, Roadmap und KI-Einstiegsdateien konsistent nachführen. Keine weiteren Detailvorschläge als bestätigt behandeln.

**Abnahmekriterien:** Java/Spring Boot ist als Backend gesetzt; zunächst gegenseitige KI-Reviews bei weiterhin offener menschlicher Prüfung; Kanban, Gantt und einfache Dashboards nach den frühen Ergänzungen 2FA/Redmine-Import priorisiert. Versionen, TypeScript, Modulstruktur und weitere Details bleiben offen. Keine Programmierung oder Gesamtfreigabe abgeleitet.

**Ergebnis:** DEC-039 bis DEC-041 halten die ausdrücklichen Antworten fest. Zentrale Spezifikation, offene Entscheidungen, Architektur, Review-Dokumente, Funktionsinventar, Roadmap, Einstiegsregeln und betroffene Übergaben sind konsistent nachgeführt. TypeScript, Versionen, Modulstruktur, zusätzliche Sprintfunktionen und übrige Detailvorschläge bleiben offen. Keine Anwendung implementiert.

**Eigenprüfung am 2026-10-16:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Entscheidungseinträge, Anforderungs-/Fragenverweise und verbliebene Formulierungen zur Backendwahl, menschlichen Prüfung und Roadmap-Priorität auf Widersprüche geprüft. Keine zusätzliche KI-Gegenprüfung oder menschliche technische Prüfung als erfolgt behauptet; reine Dokumentnachführung, keine Anwendungstests.

**Nachtrag aus TASK-017 am 2026-10-16:** Die damals noch offene Auswahl von TypeScript, modularem Monolithen und HTTP/JSON/OpenAPI ist inzwischen durch DEC-042 bis DEC-044 bestätigt. Die früheren Aussagen oben beschreiben den Stand bei Bearbeitung von TASK-015.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-16“ festgehalten.

**Review:** Keine getrennte KI-Prüfung vermerkt; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-016 Frontend-, Modul- und API-Verträge konkretisieren

**Bezug:** REQ-ARCH-001, REQ-ARCH-002, REQ-API-001, REQ-API-002, REQ-DEV-004. **Abhängigkeiten:** TASK-003, TASK-004, TASK-005, TASK-008 und TASK-012 als Entwürfe; DEC-039 und DEC-040. **Arbeitsstand:** task/task-016-codex-contracts; Vertragsentwurf im separaten Arbeitsverzeichnis erstellt. **Verantwortlich:** codex-20261016-contracts-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** Prüffähige Vorschläge zu TypeScript, Datenhoheit und Modulabhängigkeiten sowie API-Verträgen mit konkreten Abläufen und Fehlerfällen ausarbeiten. Offene Grundentscheidungen unter OPEN-001, OPEN-002 und OPEN-013 gezielt vorlegen; nur ausdrückliche Antworten als bestätigt eintragen. Keine Produktimplementierung.

**Abnahmekriterien:** Vorschläge enthalten Verantwortlichkeiten, Vertragsänderungen bei paralleler KI-Arbeit, Rechte- und Versionsprüfung, Wiederholbarkeit sowie prüfbare positive und negative Beispiele. Bestehende Fachentscheidungen bleiben erhalten. Ausgeführte Dokumentprüfungen und KI-Gegenprüfung werden von künftigen Anwendungstests getrennt. Offene Details und nicht bestätigte Entscheidungen bleiben sichtbar.

**Ergebnis:** [TECHNICAL_CONTRACTS.md](docs/TECHNICAL_CONTRACTS.md) konkretisiert TypeScript-Datenverträge, Modulordnung, Transaktionen, API-Abläufe, Feldrechte, Konflikte und Wiederholung mit 16 vorgeschlagenen Prüffällen. Entscheidungsübersicht, Architektur und Einstieg verweisen darauf. Die drei Grundentscheidungen wurden Holger vorgelegt; ohne Antwort bleiben sie offen. Keine neuen Entscheidungen, Anwendungsdateien oder zusätzlichen Pflichtdienste angelegt.

**KI-Gegenprüfung am 2026-10-16:** Eine getrennte Codex-Prüfsitzung contracts_review las den Entwurf in Commit 5bba988c15a918363069fab309887c9d75f16c0d gegen die bestehenden Fachverträge. Zwei P2-Befunde: Freigabe benötigte zusätzlich die technische Inhaltsversion; fachliche Einmaligkeit einer KI-Aktionskennung musste vom HTTP-Wiederholungsfenster getrennt werden. Korrektur in 484d85e74cdc5044079c78000346bda10fc77556, einschließlich C14/C15. Dieselbe separate Prüfsitzung bestätigte in gezielter Nachprüfung beide dokumentarischen Korrekturen ohne weiteren konkreten Widerspruch. Kein Claude-Review, Anwendungstest oder Sicherheitsnachweis behauptet.

**Eigenprüfung am 2026-10-16:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Technische Primärquellen zu TypeScript, Spring Modulith, OpenAPI und HTTP geprüft. Die 16 Produktfälle sind erst beschrieben, nicht ausgeführt. Holgers fachliche Abnahme bleibt ausstehend.

**Nachtrag aus TASK-017 am 2026-10-16:** Holger hat die drei zuvor vorgelegten Grundentscheidungen bestätigt (DEC-042 bis DEC-044). Der Ergebnis- und Reviewbericht oben bleibt als historischer Stand erhalten. Detailregeln und die 16 Prüffälle sind damit nicht pauschal abgenommen.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-16“ festgehalten.

**Review:** Getrennte KI-Prüfung wie in dem Absatz „KI-Gegenprüfung am 2026-10-16“ festgehalten.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-017 Bestätigte Frontend-, Modul- und API-Auswahl eintragen

**Bezug:** REQ-ARCH-001, REQ-ARCH-002, REQ-API-001. **Abhängigkeiten:** TASK-003, TASK-012, TASK-016 und Holgers ausdrückliche Auswahl vom 16. Oktober 2026. **Arbeitsstand:** task/task-017-codex-architecture-decisions; Entscheidungen im eigenen Arbeitsverzeichnis nachgeführt. **Verantwortlich:** codex-20261016-architecture-decisions-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** TypeScript, modularen Monolithen und HTTP/JSON im REST-Stil mit OpenAPI als bestätigte Grundentscheidungen erfassen; Anforderungen, Entwürfe, offene Fragen und KI-Einstiegsregeln konsistent nachführen.

**Abnahmekriterien:** Drei neue DEC-IDs erfassen ausschließlich die ausgewählten Grundentscheidungen. Sprach-/Werkzeugversionen, konkrete Modul-/Transaktionsverträge, Authentifizierung, Laufzeiten und weitere Detailregeln bleiben offen. Keine Gesamtfreigabe, Anwendung oder Implementierungsbeauftragung ableiten. Historische Prüfstände erhalten.

**Ergebnis:** DEC-042 bis DEC-044 bestätigen React/TypeScript, modularen Monolithen und HTTP/JSON im REST-Stil mit OpenAPI. Anforderungen sind auf Version 0.11 angehoben; REQ-ARCH-002 ist im Kern B. Offene Fragen, technische Entwürfe, Funktionsinventar, Roadmap, KI-Einstieg und frühere Übergaben sind nachgeführt. Details bleiben Vorschläge; keine Produktimplementierung oder Gesamtfreigabe abgeleitet.

**KI-Gegenprüfung am 2026-10-16:** Eine getrennte Codex-Sitzung architecture_decisions_review prüfte alle zehn geänderten Dokumente in 119d20622483b534f1d9a2a9dead5ab122814a08 gegenüber 3e42d6d2c81254271620b2baaeea562d512cafc7 auf korrekte Übernahme, Überbestätigung und Widersprüche. Keine konkreten Befunde; offene Details und historische Nachträge waren konsistent. Dieser nachträgliche Prüfbericht ist Eigenprotokoll der koordinierenden Sitzung und nicht Teil des genannten Review-Commits. Kein Claude-Review, Produkt- oder Sicherheitsnachweis behauptet.

**Eigenprüfung am 2026-10-16:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Gezielter Vergleich: alle 86 REQ-IDs erhalten, nur REQ-ARCH-002 wechselt V zu B; 56 B und 30 V. Alle früheren DEC-Einträge unverändert, genau DEC-042 bis DEC-044 ergänzt; 21 OPEN-IDs und DONE.md unverändert. Keine Anwendungstests.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-16“ festgehalten.

**Review:** Getrennte KI-Prüfung wie in dem Absatz „KI-Gegenprüfung am 2026-10-16“ festgehalten.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-018 Sitzungsfristen, V1-Tags und Suche spezifizieren

**Bezug:** REQ-AUTH-001, REQ-AUTH-005, REQ-ORG-003, REQ-TKT-004, REQ-TAG-001, REQ-SRCH-001, REQ-PERF-002, REQ-PERF-003, REQ-ARCH-002, REQ-API-001. **Abhängigkeiten:** TASK-003, TASK-004, TASK-005, TASK-010, TASK-016 und Holgers Ergänzungen vom 17. Oktober 2026. **Arbeitsstand:** task/task-018-codex-tags-search; Entwurf im separaten Arbeitsverzeichnis nach Reservierung #47. **Verantwortlich:** codex-20261017-tags-search-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** Konfigurierbare automatische Abmeldung und umfangreiches Tag-System für Tickets/Tasks und Projekte sowie performante Suche für V1 in die Anforderungen aufnehmen. Sitzungssemantik, Tag-Verwaltung und Suchumfang gezielt klären. Direkte Modulaufrufe, REST und gRPC für den bestätigten modularen Monolithen einordnen. Keine Produktimplementierung.

**Abnahmekriterien:** Bestätigte Kernvorgaben erhalten stabile REQ-/DEC-IDs; Detailvorschläge und offene Antworten bleiben getrennt. Tags, Suche und Sitzungsablauf berücksichtigen API, Portal, Rechte, Konflikte und messbare spätere Prüffälle. Keine unbelegte Leistungszusage oder Jira-Funktionsgleichheit. Der interne Kommunikationsvorschlag widerspricht nicht DEC-043/DEC-044.

**Ergebnis:** REQ-AUTH-005, REQ-TAG-001 und REQ-SRCH-001 sowie DEC-045 bis DEC-047 erfassen die neuen V1-Kernvorgaben. Anforderungen Version 0.12, Roadmap, Funktionsinventar, Architektur-/Betriebsentwurf und KI-Einstieg sind nachgeführt. PERMISSIONS.md beschreibt konfigurierbare Sitzungsfristen mit acht späteren Prüffällen; TAGS_SEARCH.md beschreibt Katalogpflege, Massenaktionen, Sichtgrenzen, PostgreSQL-Suchvorschlag, Lastprofil und 17 spätere Prüffälle. Direkte Java-Modulaufrufe im selben Prozess sind empfohlen, REST bleibt an Frontend-/Integrationsgrenzen bestätigt; gRPC ist keine neue Pflicht. Detailwerte und zusätzliche Suchbereiche bleiben Vorschläge.

**KI-Gegenprüfung am 2026-10-17:** Die getrennte Codex-Sitzung sessions_tags_search_review prüfte alle 14 geänderten Dateien in c556ee17db8d5d55fb4080ac428ae108ad427f29 gegenüber c8b7d188562cddab0f202a603f2677d2004cd19a. Zwei Befunde: Namenskonflikte könnten verborgene Tags verraten; der ältere Rechtealgorithmus verlangte auch für angenommene Hintergrundaufträge eine aktive Browsersitzung. Korrektur 422025389caaa5183f1757277325a3ce49534998 bindet Namenseindeutigkeit an die Entdeckungsgrenze und trennt interaktive, Integrations- und Auftragskontexte. Die gezielte Nachprüfung beider Korrekturen fand keine weiteren konkreten Widersprüche. Dieser nachträgliche Bericht ist Eigenprotokoll der koordinierenden Sitzung; kein Claude-Review oder vollständiger Produkt-/Sicherheitsnachweis.

**Eigenprüfung am 2026-10-17:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Gezielter Vergleich: 89 Anforderungen, davon 59 B und 30 V; alle früheren 86 REQ-IDs und deren Status erhalten. Genau drei neue DEC-IDs, alle 44 früheren DEC-Zeilen unverändert; 21 OPEN-IDs und DONE.md unverändert. Keine Anwendungs-, Last- oder Sicherheitstests; die 25 beschriebenen neuen Prüffälle sind nicht ausgeführt.

**Nachtrag aus TASK-019 am 2026-10-17:** Die drei Antworten sind durch DEC-048 bis DEC-050 erfasst: ausschließlich feste Dauer seit Anmeldung, Tag-Erstellung auch durch berechtigte Portalbenutzer und gemeinsame Suche einschließlich Wiki/Anforderungen; Dateiinhalte später. Die oben dokumentierten Prüfstände bleiben historisch erhalten; der frühere Zwei-Fristen-Vorschlag ist ersetzt.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-17“ festgehalten.

**Review:** Getrennte KI-Prüfung wie in dem Absatz „KI-Gegenprüfung am 2026-10-17“ festgehalten.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-019 Bestätigte Sitzungs-, Portal-Tag- und Suchauswahl eintragen

**Bezug:** REQ-AUTH-005, REQ-TAG-001, REQ-SRCH-001, REQ-DOC-004, REQ-PERF-003. **Abhängigkeiten:** TASK-004, TASK-007, TASK-010, TASK-012, TASK-018 und Holgers ausdrückliche Auswahl vom 17. Oktober 2026. **Arbeitsstand:** task/task-019-codex-v1-decisions; Übernahme im separaten Arbeitsverzeichnis nach Reservierung #49. **Verantwortlich:** codex-20261017-v1-decisions-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** Ausschließlich feste Sitzungsdauer seit Anmeldung, Tag-Erstellung auch durch berechtigte externe Portalbenutzer und gemeinsame V1-Suche über Tickets/Tasks, Projekte, Wiki und Anforderungen bestätigen; Dateiinhalte später. Anforderungen, Entwürfe, Roadmap und offene Fragen konsistent nachführen.

**Abnahmekriterien:** Genau diese Auswahl als drei neue Entscheidungen erfassen; frühere Entscheidungen und Prüfberichte erhalten. Keine Inaktivitätsfrist in den V1-Vertrag übernehmen. Externe Tag-Erstellung erweitert nicht automatisch Katalogverwaltung, Fachrechte oder Sichtbarkeit. Dateiinhalte bleiben außerhalb V1; Dateinamen-/Metadatenumfang und übrige Detailvorschläge sind nicht pauschal freigegeben. Keine Umsetzung oder fachliche Gesamtabnahme ableiten.

**Ergebnis:** DEC-048 bis DEC-050 erfassen ausschließlich die drei bestätigten Antworten. REQUIREMENTS.md steht auf Version 0.13. PERMISSIONS.md verwendet feste Dauer seit Anmeldung ohne Inaktivitätsfrist; TAGS_SEARCH.md berücksichtigt berechtigte externe Ersteller und gemeinsame Suche einschließlich Wiki/Anforderungen bei späteren Dateiinhalten. Sitzungsfälle angepasst, drei weitere Tag-/Suchfälle beschrieben. Inventar, Roadmap, Messprofil, Wiki-Vertrag, offene Fragen und KI-Einstieg sind konsistent nachgeführt; übrige Detailvorschläge bleiben offen.

**KI-Gegenprüfung am 2026-10-17:** Die getrennte Codex-Sitzung sessions_tags_search_review prüfte alle 13 geänderten Planungsdateien in 6d27a003774a93fadc7a48af52b31e132b0ff1ff gegenüber 1d3f7722d19a7c4dce44e04b915284083a5cf574, einschließlich umgebender Sitzungs-, Katalog-, Rechte- und Suchregeln. Keine konkreten Befunde: Auswahl korrekt übertragen, keine weitere Inaktivitätsfrist, keine automatische Rechteausweitung durch externe Tag-Erstellung, Wiki/Anforderungen in Suchumfang und Messprofil enthalten. Dieser anschließend ergänzte Bericht ist Eigenprotokoll der koordinierenden Sitzung; kein Claude-Review oder Produktnachweis.

**Eigenprüfung am 2026-10-17:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Alle 89 REQ-IDs samt Status erhalten (59 B/30 V), genau drei DEC-IDs ergänzt; alle 47 vorherigen DEC-Zeilen unverändert. 21 OPEN-IDs und DONE.md unverändert. Acht Sitzungs- und 20 Tag-/Suchfälle sind beschrieben, nicht als Anwendungstests ausgeführt; keine Leistungs- oder Sicherheitsmessungen.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-17“ festgehalten.

**Review:** Getrennte KI-Prüfung wie in dem Absatz „KI-Gegenprüfung am 2026-10-17“ festgehalten.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-020 Entscheidungsvorlage und Aufgabenplan für den Entwicklungsstart

**Bezug:** REQ-PROD-002, REQ-ARCH-001, REQ-ARCH-002, REQ-API-001, REQ-DATA-001, REQ-AUTH-001, REQ-AUTH-005, REQ-ACL-001, REQ-ACL-003, REQ-TKT-001, REQ-TAG-001, REQ-SRCH-001, REQ-I18N-001, REQ-DEV-001 bis REQ-DEV-005. **Abhängigkeiten:** TASK-003, TASK-004, TASK-005, TASK-010, TASK-012, TASK-016, TASK-018 und TASK-019. **Arbeitsstand:** task/task-020-codex-start-plan; eigenes Arbeitsverzeichnis nach integrierter Reservierung #51. **Verantwortlich:** codex-20261017-start-plan-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** Bestehende Entwürfe zu einer kompakten Entscheidungsvorlage mit technischen Empfehlungen, offenen Fachfragen, erstem durchgängigen Entwicklungsablauf und kleinen KI-Arbeitspaketen mit Schnittstellen, Abhängigkeiten und Prüfungen zusammenführen. Werkzeugempfehlungen aus Primärquellen prüfen. Künftige Aufgaben ausschließlich zentral in TODO.md vormerken.

**Abnahmekriterien:** Erster Abschnitt ist vom vollständigen V1-Umfang getrennt; keine bestätigte V1-Funktion wird gestrichen. Bestätigte Vorgaben, Empfehlungen und unbeantwortete Fragen sind unterscheidbar. Künftige Aufgaben sind bis zum gesonderten Implementierungsauftrag gesperrt, ohne vorgetäuschte Besitzer oder fertiggestellte Funktionen. Kritische Übergaben und Review-Nachweise sind benannt. Kein Anwendungscode, Gerüst, Datenbank oder Container wird erstellt.

**Ergebnis:** [DEVELOPMENT_START.md](docs/DEVELOPMENT_START.md) bündelt einen ersten internen Ablauf, technische Werkzeug-/Vertragsempfehlungen, drei offene Fachfragen, Abhängigkeiten und zehn geplante Nachweise. TASK-021 bis TASK-031 sind zentral als BLOCKIERT und unbesetzt vorgemerkt, mit Arbeitsgrenzen, Übergaben und Review-Kriterien. Einstieg, offene Entscheidungen, Roadmap und KI-Regeln verweisen darauf. Keine bestätigte V1-Funktion verschoben, keine neue Entscheidung vorweggenommen, keine Anwendung erstellt.

**KI-Gegenprüfung am 2026-10-17:** Die getrennte Codex-Sitzung sessions_tags_search_review prüfte alle acht geänderten Planungsdateien in 9cf25809fee3869c7f4a7c605ce8834b86d117d5 gegenüber 40e3d8f1eddce9ccf1b94a3bcee36098074daa82 einschließlich Folgeaufgaben und umgebender Fachverträge. Keine konkreten Befunde: V1-Umfang erhalten, Aufgabenabhängigkeiten zyklenfrei, Konten-/SMTP-/Bootstrap-Fragen sowie feste Frist, Rechte, Transaktionen und Suchgeheimhaltung konsistent. Dieser anschließend ergänzte Bericht ist Eigenprotokoll der koordinierenden Sitzung; kein Claude-Review, Anwendungstest oder Sicherheitsnachweis.

**Eigenprüfung am 2026-10-17:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Alle 89 Anforderungen samt Status unverändert (59 B/30 V), alle 50 bisherigen DEC-Zeilen unverändert; 21 OPEN-IDs erhalten. TASK-001 bis TASK-019 und DONE.md unverändert; elf Folgeaufgaben blockiert/unbesetzt, ausschließlich acht Markdown-Dateien geändert. Werkzeugempfehlungen anhand offizieller Primärquellen eingeordnet, nicht praktisch qualifiziert. Die zehn Start-Szenarien sind nur geplant.

**Nachtrag aus TASK-032 am 2026-10-17:** Die drei damaligen Auswahlfragen sind durch DEC-051 bis DEC-053 beantwortet: erster interner Ablauf, LDAP/Portal anschließend innerhalb V1; 24 Stunden als Standard neuer Installationen; administrative lokale Kontoanlage mit Einmalpasswort und Pflichtwechsel. Die oben berichteten Ergebnisse/Prüfungen bleiben historisch erhalten. Technische Detailfreigaben und Implementierungsauftrag sind weiterhin offen.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-17“ festgehalten.

**Review:** Getrennte KI-Prüfung wie in dem Absatz „KI-Gegenprüfung am 2026-10-17“ festgehalten.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-021 Werkzeugbasis und gemeinsame Verträge qualifizieren

**Bezug:** REQ-ARCH-001, REQ-ARCH-002, REQ-API-001, REQ-DATA-001, REQ-DEV-005. **Abhängigkeiten:** TASK-020 sowie ausdrücklich beauftragter Umfang und ausgewählte Kandidaten P1 bis P4. **Arbeitsstand:** task/task-021-codex-qualification, separates Arbeitsverzeichnis nach Reservierung #55. Holgers Fortsetzungsauftrag vom 17. Oktober 2026 beauftragt den angekündigten begrenzten Werkzeug-/Vertragsnachweis. P1 bis P4 werden dafür als zu prüfende Kandidaten verwendet, nicht als pauschal abgenommene Produktarchitektur; keine Fachimplementierung aus TASK-022 bis TASK-031. **Verantwortlich:** codex-20261017-qualification-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** Exakte Werkzeug-/Bibliotheksversionen, Komponentenlizenzen, Modulordnung, Datenhoheit, Identitäts-/Rechtekontext und API-/Fehler-/Versionsvertrag für den ersten Abschnitt festlegen. Nach gesonderter Beauftragung einen begrenzten Build-/Generator-/Transaktionsnachweis erstellen; keine Fachmodule vorwegnehmen.

**Schnittstellen und Arbeitsbereich:** [TECHNICAL_BASELINE.md](docs/TECHNICAL_BASELINE.md), synthetische Quellen unter `qualification/`, Vertragsbeispiel unter `contracts/` und eigener CI-Workflow. Produktpfade `backend/` und `frontend/` existieren noch nicht. Die Übergabe liefert die qualifizierten Werkzeugversionen und gemeinsamen Vertragsregeln für TASK-022 und TASK-023; fachliche Typen und produktive API bleiben in deren Folgeaufgaben zu konkretisieren.

**Abnahmekriterien:** Java/Boot/PostgreSQL und React/TypeScript/Buildwerkzeuge gemeinsam qualifiziert; Generator verarbeitet Erfolgs-, Fehler- und Konfliktantworten. Modulprüfung, JPA-/JDBC-Transaktion und Rückabwicklung nachgewiesen. Lizenz-/Wartungsinformationen und verbleibende Lücken dokumentiert; keine ungeprüfte Alternativdatenbankzusage. Getrennte KI prüft Verträge und Nachweise.

**Ergebnis:** Der [Qualifikationsbericht](docs/TECHNICAL_BASELINE.md) hält exakte Versionen, gemeinsame Modul-/Daten-/API-Regeln, Herkunft, direkte Lizenzangaben, Wartungsgrenzen und Fehlerkorrekturen fest. Der [vollständige CI-Lauf 39063473112](https://github.com/1uedev/task-manager/actions/runs/39063473112) auf `79ad5fe18dfbbffeabbd46cd4643cf9bf01459c1` besteht: acht Java-Tests mit echtem PostgreSQL, sechs Clienttests mit den Java-JSON-Fixtures, Typgenerierung ohne Drift, strenge Typprüfung und React-Build. TypeScript 5.9.3 ersetzt im Versuch den mit dem Generator inkompatiblen 6.0.3-Kandidaten; keine erzwungene Peer-Auflösung. Kein Produkt, keine Anmeldung, Fachrechte, Suchmessung oder Restore-Prüfung erstellt.

**KI-Gegenprüfung am 2026-10-17:** Die getrennte Codex-Sitzung sessions_tags_search_review prüfte `ac27dc2d30434f49f130afca55867fffeb8a1a5d` gegen `970242b8083a5b64de54a7facc922f4d9301a6a9` sowie gezielt die Änderungen bis `94fa49c4f82a6905c902930072e0426cea825b05` und `79ad5fe18dfbbffeabbd46cd4643cf9bf01459c1`. Ein kleiner YAML-Beschreibungsfehler wurde korrigiert und nachgeprüft; danach keine offenen Befunde. Das letzte Nachreview las die heruntergeladenen Berichte und das CI-Protokoll und bestätigte die genannten Testzahlen. Keine eigenen Java-/Docker-Läufe des Reviewers, kein Claude-Review. Die abschließend ergänzte Ergebnisdokumentation und dieser Bericht sind Eigenprotokoll der koordinierenden Sitzung, keine zusätzliche unabhängige Freigabe.

**Eigenprüfung am 2026-10-17:** Repository-Validator, zwölf Regressionstests und git diff --check erfolgreich. Lokale Typgenerierung, Typprüfung und React-Build erfolgreich; Java-/PostgreSQL-/Client-Gesamtlauf auf dem flüchtigen GitHub-Runner. Frühere fehlgeschlagene Versuche sind im Bericht verlinkt. Die 89 Anforderungen mit Status (60 B/29 V), 53 historischen DEC-Zeilen, TASK-022 bis TASK-031 und DONE.md bleiben unverändert. DEC-054 ergänzt ausschließlich den begrenzten Auftrag. Die technische Prüfung ist keine fachliche Abnahme.

**Nachtrag aus TASK-034 am 2026-10-18:** Die Claude-Sitzung claude-20261018-review-01 hat das Ergebnis gegengeprüft; siehe [Prüfbericht](docs/REVIEW_TASK-021_TASK-033.md). Keine blockierenden Befunde; ein mittlerer Befund (fehlender Negativtest für die Transaktionspflicht) und mehrere niedrige Befunde und Hinweise zur Übergabe an TASK-022/TASK-023. Status, Zuständigkeit und Ergebnis bleiben unverändert; keine fachliche Abnahme.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-17“ festgehalten.

**Review:** Getrennte KI-Prüfung wie in den Absätzen „KI-Gegenprüfung am 2026-10-17“, „Nachtrag aus TASK-034 am 2026-10-18“ festgehalten.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-032 Bestätigten Startumfang, Sitzungsstandard und Kontoanlage eintragen

**Bezug:** REQ-PROD-001, REQ-PROD-002, REQ-AUTH-001, REQ-AUTH-005, REQ-PORTAL-003, REQ-DEV-004. **Abhängigkeiten:** TASK-004, TASK-006, TASK-012, TASK-020 und Holgers ausdrückliche Auswahl vom 17. Oktober 2026. **Arbeitsstand:** task/task-032-codex-start-decisions; separates Arbeitsverzeichnis nach integrierter Reservierung #53. **Verantwortlich:** codex-20261017-start-decisions-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** Ersten internen Ablauf mit Anmeldung, Projekten, Tickets, Tags und Suche bei LDAP/Portal anschließend innerhalb V1, 24 Stunden feste Standardsitzungsdauer und administrative Kontoanlage mit Einmalpasswort und Pflichtwechsel bei erster Anmeldung als bestätigte Auswahl erfassen. Betroffene Anforderungen, Entwürfe, offene Fragen und gesperrte Folgeaufgaben konsistent nachführen.

**Abnahmekriterien:** Genau die drei Antworten als neue Entscheidungen aufnehmen; keine technische Umsetzung, Gesamtfreigabe oder weitere Detailentscheidung ableiten. Einmalpasswort und erzwungener Wechsel gelten auch für lokale Portalzugänge; sichere Ausgestaltung und Wiederherstellung bleiben ausdrücklich zur Konkretisierung. Frühere Entscheidungseinträge und Prüfberichte erhalten. TASK-021 bis TASK-031 bleiben blockiert/unbesetzt. Keine Anwendung erstellen.

**Ergebnis:** DEC-051 bis DEC-053 erfassen den ersten internen Abschnitt, 24 Stunden als Standardsitzungsdauer neuer Installationen und administrative lokale Kontoanlage mit Einmalpasswort/Pflichtwechsel. Anforderungen Version 0.14, Startvorlage, Rechte-/Portal-/API-Entwurf, Roadmap, Inventar und Einstieg sind konsistent nachgeführt. REQ-PORTAL-003 besitzt nun bestätigten Zugangskern; technische Detailverfahren bleiben offen. TASK-024/TASK-030 sind angepasst, alle elf Implementierungsaufgaben weiterhin BLOCKIERT/unbesetzt. Neun Sitzungs- und vier Kontoanlagefälle sind im Rechteentwurf beschrieben, nicht ausgeführt.

**KI-Gegenprüfung am 2026-10-17:** Die getrennte Codex-Sitzung sessions_tags_search_review prüfte alle 13 geänderten Dokumentdateien in 5245104b5fd519220ce96907d4d56b28f7c1b540 gegenüber 6a9c6fd12091ffbcb48326c09a990aae87d182c9. Keine konkreten Befunde: Auswahl korrekt, Sitzungsstandard von Einmalpasswortgültigkeit und API-Wiederholungsfenster getrennt, Pflichtwechsel für UI/API einschließlich lokaler Portalzugänge berücksichtigt. LDAP, Rechte und 2FA unverändert; sichere Detailverfahren offen. Historische Berichte erhalten. Dieser nachträglich ergänzte Bericht ist Eigenprotokoll der koordinierenden Sitzung; kein Claude-Review, Anwendungstest oder Sicherheitsnachweis.

**Eigenprüfung am 2026-10-17:** Repository-Validator, elf vorhandene Regressionstests und git diff --check erfolgreich. Alle 89 REQ-IDs erhalten, nur REQ-PORTAL-003 wechselt V zu B (60 B/29 V). Genau drei DEC-IDs ergänzt; alle 50 früheren DEC-Zeilen unverändert. 21 OPEN-IDs, TASK-001 bis TASK-019 und DONE.md unverändert; TASK-020 hat einen datierten Nachtrag, TASK-024/TASK-030 die nötige Folgeplanung. Keine Anwendung, Last- oder Sicherheitstests erstellt oder ausgeführt.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-17“ festgehalten.

**Review:** Getrennte KI-Prüfung wie in dem Absatz „KI-Gegenprüfung am 2026-10-17“ festgehalten.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-033 Bearbeitbare und reservierte Aufgaben übersichtlich anzeigen

**Bezug:** REQ-DEV-001, REQ-DEV-002, REQ-DEV-003, REQ-DEV-005. **Abhängigkeiten:** vorhandene zentrale Aufgabenverwaltung aus TASK-013; ausdrücklicher Auftrag vom 18. Oktober 2026 zur Übersicht bearbeitbarer und durch KI reservierter Aufgaben. **Arbeitsstand:** task/task-033-codex-overview, separates Arbeitsverzeichnis nach integrierter Reservierung #57. **Verantwortlich:** codex-20261018-task-board-01. **Abgeschlossen:** 2026-10-28.

**Umfang:** Kompakte, aus den Aufgabeneinträgen erzeugte Übersicht in TODO.md für bearbeitbare, reservierte, blockierte und zur Prüfung bereite Aufgaben. Zuständigkeit und letzter Aktualisierungsstand sichtbar machen, Aktualisierung und Konsistenzprüfung automatisieren und den Einstieg für neue KI-Sitzungen erklären. Bestehende Produktaufgaben nicht eigenmächtig freigeben.

**Abnahmekriterien:** Jede offene Aufgabe erscheint genau in der passenden Statusgruppe. Reservierte Aufgaben nennen die zuständige Sitzung. Freie und blockierte Arbeit ist eindeutig getrennt; offene Aufgaben mit zugeordnetem Besitzer werden nicht als frei angeboten. Die Übersicht ist eine abgeleitete Ansicht derselben TODO-Datei, keine zweite Statusquelle. Veraltete Übersichten werden von CI erkannt. Bestehende Aufgaben, Entscheidungen und Abnahmen bleiben erhalten. Getrennte KI prüft Verfahren und Nachweise.

**Ergebnis:** Die Aufgabenübersicht oben in TODO.md zeigt alle Einträge nach Verfügbarkeit, Reservierung, Blockade und Prüfbereitschaft mit Aufgabenlink, zuständiger Sitzung und Aktualisierungsdatum. scripts/task_board.py erzeugt sie aus derselben Datei; der verpflichtende repository-checks-Job weist eine veraltete Ansicht zurück. Gemeinsame Arbeitsregeln und Einstieg für Codex/Claude erklären Aktualisierung und Reservierung. Keine automatische Vergabe, Freigabe oder zeitliche Aufhebung einer Reservierung.

**KI-Gegenprüfung am 2026-10-18:** Die getrennte Codex-Sitzung sessions_tags_search_review prüfte zunächst 11fb6d57c295e045f0bb87d2979c2fb22f4bc1b1 gegenüber dem integrierten Claim #57. Die Befunde zu unvollständigen Aufgabenüberschriften und einer vollständig abgearbeiteten TODO-Liste wurden in 37556037ae57ec0539ce47342da26f9c6bf3f8ab korrigiert. Die anschließende Prüfung erkannte noch eingerückte Überschriften; cdbe689fcc3fa891bea9fa34be81e30968c1f101 behebt diesen Fall. Die erneute gezielte Prüfung bestätigte die Korrektur ohne weitere konkrete Befunde. Der Reviewer prüfte Fälle im Speicher sowie Validator, Übersichtsprüfung und Diff; die vollständige Testsuite wurde von der koordinierenden Sitzung ausgeführt. Dieser nachträglich ergänzte Bericht ist Eigenprotokoll, kein Claude-Review oder Nachweis einer fachlichen Abnahme.

**Eigenprüfung am 2026-10-18:** Repository-Validator, Übersichtsprüfung, alle 25 Regressionstests und git diff --check erfolgreich. Tests prüfen unter anderem eindeutige Zuordnung, inkonsistente Besitzer, beschädigte Marker, leere Listen, Erhalt der Aufgaben und schreibfreie Zurückweisung fehlerhafter Überschriften. TASK-001 bis TASK-032 sowie Anforderungen, Entscheidungen, Roadmap und DONE.md bleiben unverändert. Für cdbe689 bestehen auch die GitHub-Läufe [Repository checks](https://github.com/1uedev/task-manager/actions/runs/39112206093) und [Technical qualification](https://github.com/1uedev/task-manager/actions/runs/39112206092); der Ergebnis-PR #58 prüft die abschließende Übergabefassung erneut.

**Nachtrag aus TASK-034 am 2026-10-18:** Die Claude-Sitzung claude-20261018-review-01 hat das Ergebnis gegengeprüft; siehe [Prüfbericht](docs/REVIEW_TASK-021_TASK-033.md). Keine blockierenden Befunde; ein niedriger Befund zu nicht geprüften Ankerlinks und ein Hinweis zum Whitespace-Schritt der CI. Status, Zuständigkeit und Ergebnis bleiben unverändert; keine fachliche Abnahme.

**Prüfungen:** Wie in dem Absatz „Eigenprüfung am 2026-10-18“ festgehalten.

**Review:** Getrennte KI-Prüfung wie in den Absätzen „KI-Gegenprüfung am 2026-10-18“, „Nachtrag aus TASK-034 am 2026-10-18“ festgehalten.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch: „ja dsa gilt auch für die anderen offenen tasks“ und auf der Rückfrage zu TASK-001 bis TASK-033 die Wahl „Ja, alles in PR #187“; bestätigt durch Merge dieses Abschluss PR. Die Abnahme gilt dem Arbeitsstand dieser Aufgabe. Als Vorschlag (V) gekennzeichnete Anforderungen, offene Fragen und nicht bestätigte technische Vorschläge bleiben, was sie sind; DECISIONS.md und REQUIREMENTS.md bleiben maßgeblich.

**Referenz:** kein einzelner Commit Verweis vermerkt, das Ergebnis liegt auf main; Abschluss PR #187.

## TASK-034 Claude-Gegenprüfung von TASK-021 und TASK-033 durchführen

**Bezug:** REQ-ARCH-001, REQ-API-001, REQ-DATA-001, REQ-DEV-002, REQ-DEV-003, REQ-DEV-005. **Verantwortlich:** claude-20261018-review-01. **Abgeschlossen:** 2026-10-18.

**Abnahmekriterien:** Prüfbericht nennt geprüfte Commits, ausgeführte und nicht ausgeführte Prüfungen, Befunde mit Datei- und Zeilenbezug sowie verbleibende Grenzen. Bestätigte Entscheidungen, Vorschläge und geprüfte Ergebnisse bleiben getrennt. TASK-021 und TASK-033 behalten Status und Zuständigkeit; Übergaben werden nur als Verweis auf den Bericht ergänzt. Holger entscheidet über Annahme der Befunde.

**Ergebnis:** [Prüfbericht](docs/REVIEW_TASK-021_TASK-033.md) mit geprüften Commits, Prüfumgebungen und Befunden. TASK-033: keine blockierenden Befunde, T1 (niedrig) und T2 (Hinweis). TASK-021: keine blockierenden Befunde, Q1 (mittel), Q2 bis Q4 (niedrig), Q5 bis Q7 (Hinweise). Versionen, Prüfsummen und Testzahlen aus TASK-021 unabhängig bestätigt. TASK-021 und TASK-033 erhielten nur Verweise; Status und Zuständigkeit unverändert. Holger entschied, Q1 bis Q4 sofort zu beheben (TASK-035). T1, T2 und Q5 bis Q7 bleiben offen. Betroffene Dateien: docs/REVIEW_TASK-021_TASK-033.md, TODO.md.

**Prüfungen:** Repository-Validator, Übersichtsprüfung, 25 Regressionstests und git diff --check erfolgreich. Gegenprüfung lokal mit Java 21 statt 25 und Node 22 statt 24; PostgreSQL-Tests nur über das CI-Protokoll, da lokal kein Docker. Repository- und Qualifikationsläufe des Ergebnis-PR #60 erfolgreich.

**Review:** Der Bericht ist selbst die nach DEC-040 vorgesehene KI-Gegenprüfung von TASK-021 und TASK-033. Eine weitere unabhängige Prüfung des Berichts fand nicht statt.

**Abnahme:** Holger, 2026-10-18, im Projektgespräch erklärte Annahme von TASK-034; bestätigt durch Merge dieses Abschluss-PR.

**Referenz:** Reservierung #59 (c341fd4), Ergebnis #60 (39491aa).

## TASK-035 Befunde Q1 bis Q4 der Claude-Gegenprüfung im Qualifikationsversuch beheben

**Bezug:** REQ-ARCH-002, REQ-DATA-001, REQ-DEV-005. **Verantwortlich:** claude-20261018-qualfix-01. **Abgeschlossen:** 2026-10-18.

**Abnahmekriterien:** Der neue Negativtest schlägt nachweislich fehl, wenn die Transaktionspflicht entfernt wird, und besteht mit ihr. Die Modulith-Negativtests prüfen die erwartete Verstoßart. `mvnw.cmd` wird mit CRLF ausgecheckt und ist inhaltlich gleich mit dem Wrapper-Archiv 3.3.4. Keine Deprecation-Warnung mehr aus TransportFixtureTest. Der vollständige Qualifikationslauf mit PostgreSQL ist grün. Getrennte KI prüft die Änderung.

**Ergebnis:** Q1 bis Q4 behoben, beschrieben im Nachtrag aus TASK-035 in [TECHNICAL_BASELINE.md](docs/TECHNICAL_BASELINE.md). Neuer Test für die Transaktionspflicht, Verstoßarten in den Modulith-Negativtests, `*.cmd text eol=crlf` in `.gitattributes`, `asString()` statt `asText()`. Java jetzt 9 Tests. Keine Versions-, Vertrags- oder Produktänderung. Betroffene Dateien: .gitattributes, drei Testklassen unter qualification/backend/src/test, qualification/README.md, docs/TECHNICAL_BASELINE.md, docs/REVIEW_TASK-021_TASK-033.md, TODO.md.

**Prüfungen:** Gegenprobe ohne Transaktionspflicht: genau der neue Test scheitert ([Lauf 39116009163](https://github.com/1uedev/task-manager/actions/runs/39116009163)). Mit Transaktionspflicht 9/9 Java-Tests mit PostgreSQL 18.6, keine Deprecation-Meldung ([Lauf 39116142898](https://github.com/1uedev/task-manager/actions/runs/39116142898)). `mvnw.cmd` nach frischem Auschecken mit CRLF und bytegleich mit dem Wrapper-Archiv. Repository-Validator, Übersichtsprüfung, 25 Regressionstests und git diff --check erfolgreich.

**Review:** Die im Kriterium vorgesehene getrennte KI-Prüfung der Änderung fand nicht statt. Holger hat TASK-035 ohne diese Prüfung angenommen; die Nachweise oben sind Eigenprüfung der umsetzenden Sitzung.

**Abnahme:** Holger, 2026-10-18, im Projektgespräch erklärte Annahme von TASK-035; bestätigt durch Merge dieses Abschluss-PR.

**Referenz:** Reservierung #61 (05fc08a), Ergebnis #62 (03350ba).

## TASK-022 Backend und PostgreSQL-Grundlage aufbauen

**Bezug:** REQ-ARCH-001, REQ-ARCH-002, REQ-DATA-001, REQ-OPS-005, REQ-DEV-005. **Verantwortlich:** claude-20261018-backend-01. **Abgeschlossen:** 2026-10-18.

**Abnahmekriterien:** Sauberer Build, Start/Stopp, leere Datenbankmigration und Wiederanlauf reproduzierbar; fehlende notwendige Konfiguration scheitert nachvollziehbar. Echtes PostgreSQL in Integrationstests, keine Produktions-Schemaautomatik. Getrennte KI prüft insbesondere Migrations- und Modulgrenzen.

**Ergebnis:** [Backendgrundlage](backend/README.md) unter `backend/` mit den Versionen aus TASK-021 ohne Abweichung: Spring Boot 4.1.1, Spring Modulith 2.1.1, Flyway, PostgreSQL 18.6 mit festem Digest, Temurin 25.0.4.1+1, Maven-Wrapper 3.3.4. Sieben leere Modulgrenzen mit erlaubten Abhängigkeiten nach TECHNICAL_CONTRACTS.md. Pflichtkonfiguration `TASK_MANAGER_DB_URL`, `TASK_MANAGER_DB_USER`, `TASK_MANAGER_DB_PASSWORD`; fehlt eine Angabe, bricht der Start vor Webserver und Datenbankverbindung ab und nennt alle fehlenden Variablen. Alle Fehler als Problem Details mit stabilem `code`, serverseitiger `correlationId` und `instance` als `urn:uuid:`, ohne Anfragepfad, Query, `detail`, Stacktrace oder Ausnahmemeldung, auch außerhalb der Controller. Flyway als einziger Schemaweg (`ddl-auto: validate`, `clean` abgeschaltet), Migrationskonvention `V<NNNN>__<modul>_<beschreibung>.sql` mit leerer Startmigration. Nur `/actuator/health` mit Liveness/Readiness ohne Details. Workflow [backend.yml](.github/workflows/backend.yml). Auftrag als DEC-055 eingetragen. Keine Fachfunktion, keine Anmeldung, kein Frontend, kein Docker-Image. Betroffene Dateien: `backend/`, `.github/workflows/backend.yml`, DECISIONS.md, AGENTS.md, CLAUDE.md, README.md, docs/AI_WORKFLOW.md, TODO.md.

**Prüfungen:** [CI-Lauf 39121322406](https://github.com/1uedev/task-manager/actions/runs/39121322406) auf `62a9d4c`: Temurin 25.0.4.1, 14/14 Tests ohne übersprungene Tests gegen PostgreSQL 18.6; danach gepacktes JAR gegen leere Datenbank: Abweisung ohne Einstellungen ohne Datenbankänderung, erster Start mit genau einer Migration, Stopp per SIGTERM mit geordnetem Herunterfahren (Exitcode 143), Neustart mit „No migration necessary“ und unveränderter Historie, ohne verwaiste Prozesse. Repository-, Qualifikations- und Backendläufe auf dem letzten Stand `8635a54` erfolgreich. Gegenproben: eingefügter Zugriff `identity` → `tickets` von der Modulprüfung abgewiesen; alte Fehlerbehandlung lässt vier der fünf Problemtests scheitern; nicht erreichbare Datenbank bricht das Lebenszyklusskript nach 8 s mit Phasenangabe ab. Repository-Validator, Übersichtsprüfung, 25 Regressionstests und `git diff --check` erfolgreich. Lokal nur OpenJDK 21 und PostgreSQL 16 ohne Docker (Entwicklerhilfe); ein hängender Stopp wurde nicht simuliert.

**Review:** Getrennte KI-Gegenprüfung nach DEC-040 durch die Codex-Sitzung codex-20261018-backend-review-01 auf `bc48d12` ([Prüfbericht in PR #66](https://github.com/1uedev/task-manager/blob/d5e8f3dec4c334d38a379791324904069eb8ad88/docs/REVIEW_TASK-022_PR-65.md)): keine Befunde an Startmigration und Moduldeklarationen, R1 (mittel, `instance` spiegelte den Anfragepfad) und R2 (niedrig, Lebenszyklusskript ohne Zeitlimits und Bereinigung). Beide in PR #65 behoben. Die Korrekturen wurden nicht erneut durch Codex geprüft; ihre Nachweise oben sind Eigenprüfung der umsetzenden Sitzung.

**Abnahme:** Holger, 2026-10-18, im Projektgespräch erklärte Annahme von TASK-022 („task22 passt“) nach Merge von PR #65; bestätigt durch Merge dieses Abschluss-PR.

**Offen und Folgeaufgaben:** Q5 (Problem-Schema im Produktvertrag für Standard- und Erweiterungsfelder öffnen) und Q6 (wer flusht) aus der Gegenprüfung von TASK-021 bleiben für TASK-023 beziehungsweise die ersten Fachmodule offen. Fachcodes, `type`-URIs, Absicherung der Endpunkte (TASK-024), Zusammensetzung von Tickets, Tags und Suche (TASK-027 bis TASK-029) sowie Image und Betrieb (TASK-031) sind nicht Teil dieses Ergebnisses. TASK-023 bis TASK-031 bleiben blockiert.

**Referenz:** Reservierung #64 (26ac52d), Ergebnis #65 (4be10f7).

## TASK-023 React-Grundfläche mit Sprachen und API-Anbindung aufbauen

**Bezug:** REQ-ARCH-001, REQ-API-001, REQ-I18N-001, REQ-I18N-002, REQ-BRAND-001, REQ-UX-001. **Verantwortlich:** claude-20261018-frontend-01. **Abgeschlossen:** 2026-10-18.

**Abnahmekriterien:** Reproduzierbarer Build mit strenger Typprüfung, Sprachumschaltung und Tastaturbedienung geprüft; keine hart verdrahteten Fachtexte oder Sitzungstokens im Lokalspeicher. Testantworten ausdrücklich synthetisch, keine behauptete Backendfunktion. Getrennte KI prüft Client-/Fehlervertrag und UI-Zustände.

**Ergebnis:** Die [Frontend-Grundfläche](frontend/README.md) unter `frontend/` verwendet die Versionen aus TASK-021 ohne Abweichung: Node 24.22.0, npm 11.19.1, React 19.3.1, TypeScript 5.9.3, Vite 8.3.4, openapi-typescript 7.13.0 und openapi-fetch 0.17.0; hinzu kommen nur die Prüfwerkzeuge `playwright-core` 1.64.1 und `@types/node`. Laufzeitabhängigkeiten sind React, React DOM und openapi-fetch. Streng gesetzte Compileroptionen (`strict`, `noUncheckedIndexedAccess`, `exactOptionalPropertyTypes`, `erasableSyntaxOnly`). Oberflächenrahmen mit Sprunglink, Landmarken, Navigation und Seitenwahl über den URL-Anker. Sprachumschaltung Deutsch und Englisch mit Katalogen, Rückfallregel (gewählte Sprache, Englisch, Schlüssel), Mehrzahlformen, Sprachwahl aus gespeicherter Wahl, Browser und Deutsch, sowie einer weiteren Sprache nur über den Katalog (Test mit Polnisch). Datum, Zeit und Zahlen nach Sprache bei unverändertem Austauschwert; Dezimaleingaben nach Schreibweise der Sprache. Unternehmensauftritt aus einer geprüften Einstellung (Farben, Logo, Kontrast), zurücksetzbar. API Client aus dem synthetischen Vertrag erzeugt, mit Laufzeitprüfung der Antworten, getrennter `ETag` und Fachversion. Gemeinsame Zustände für Laden, leere Daten, Erfolg, fehlende Rechte, nicht gefunden, Konflikt (412), fehlende Vorbedingung (428), nicht erreichbar, Serverfehler und Netzwerkfehler; Fehlertexte stammen aus Status und stabilem Code, nie vom Server, mit Referenzkennung für den Support. Beispielformular mit Fehlerzusammenfassung und Fehlerkorrektur. Browserspeicher nur für die Sprachwahl, keine Sitzungstokens. Neuer Workflow [frontend.yml](.github/workflows/frontend.yml). Keine Fachfunktion, keine Anmeldung, keine Backendanbindung, kein Docker-Image. Alle Daten sind synthetisch und als solche gekennzeichnet.

**Prüfungen:** Lokal mit dem offiziellen Node 24.22.0 (SHA-256 geprüft) und npm 11.19.1: `npm ci --ignore-scripts`, Typerzeugung ohne Abweichung, strenge Typprüfung, 53 Unit-Tests ohne Auslassung (Sprachkataloge, Rückfall, Mehrzahl, Formate, Auftritt, Fehlerabbildung, Client gegen synthetische Antworten, Formularregeln, statische Regeln für Text, Speicher und Netzzugriff), Build. 19 Browserprüfungen mit Chromium 141 und Tastatur, Deutsch und Englisch: Sprachumschaltung und Wiederherstellung nach Neuladen, Sprunglink, Navigation, Fokus auf die neue Überschrift, sichtbarer Fokus, jeder Zustand einschließlich Laden und veralteter Antwort, Wiederherstellungsaktionen, Formular mit Fehlerzusammenfassung und Sprungverweisen, Auftritt anwenden und zurücksetzen, keine horizontale Verschiebung bei 320 Pixel, keine Konsolenwarnungen oder Fehler in allen Abläufen. Gegenproben: ohne Fokus auf die Überschrift und ohne `aria-describedby` scheitern genau die zwei zugehörigen Browserprüfungen; ein fest eingebauter Text in einer Komponente wird von der statischen Prüfung abgewiesen. Repository-Validator, Übersichtsprüfung, 25 Regressionstests und `git diff --check` erfolgreich. [CI-Lauf 39129923486](https://github.com/1uedev/task-manager/actions/runs/39129923486) auf `287f53b` mit Node 24.22.0, npm 11.19.1 und Google Chrome 155 auf dem Runner: Typerzeugung ohne Abweichung, 53 Unit-Tests und 19 Browserprüfungen ohne übersprungene Tests, Build erfolgreich; Repository-, Backend- und Qualifikationsläufe desselben Stands ebenfalls grün. Nach der Nachbesserung (siehe Review) lokal: Typprüfung, 59 Unit-Tests und Build sowie 21 Browserprüfungen (Chromium 141) ohne Auslassung, auch aus einem Verzeichnis mit Leerzeichen und Umlaut; Gegenprobe mit absichtlich zu dunkler Hinweisfarbe lässt genau die Browserprüfung zum dunklen Auftritt scheitern; [CI auf PR #72](https://github.com/1uedev/task-manager/pull/72) mit allen vier Läufen (Repository, Frontend, Backend, Qualifikation) grün. Windows wurde nicht ausgeführt.

**Review:** Getrennte KI-Gegenprüfung nach DEC-040 durch die Codex-Sitzung codex-20261018-frontend-review-01 auf PR #70 ([Prüfbericht](https://github.com/1uedev/task-manager/blob/6ab54470e0d622273f24a6eb8f674dd8d409ca09/docs/REVIEW_TASK-023_PR-70.md)): keine blockierenden Befunde, drei mittlere (F1 Dezimaleingabe, F2 Logo-Adresse, F3 Kontraste) und ein niedriger Befund (F4 Testpfade unter Windows). (F1) `parseDecimal` akzeptiert nur noch die Trennzeichen der gewählten Sprache und Gruppen aus genau drei Ziffern; `1 5` ist in Deutsch, Englisch und Französisch ein Fehler, auch mit geschütztem und schmalem geschütztem Leerzeichen. Sprachen mit Leerzeichen als Gruppentrenner (Französisch) bleiben mit vollständigen Gruppen gültig. (F2) Das Logo wird gegen eine feste Basis geparst; Rückwärtsschrägstriche, Steuer- und Leerzeichen werden abgewiesen, eine lokale Adresse muss auf der Basisherkunft bleiben, gespeichert wird der normalisierte Wert. (F3) Die Texte für Hinweise, Rahmen, Fehler, Fokus und Verweise werden aus Hintergrund, Text und Primärfarbe abgeleitet und im Zweifel auf die Textfarbe zurückgesetzt, die ohnehin Kontrast 4,5 erreicht. Zusätzlich gibt es einen dunklen Beispielauftritt (Codex Kombination) und eine Browserprüfung dafür. (F4) Dateipfade der Tests werden mit `fileURLToPath` gebildet, der Testserver prüft, dass der aufgelöste Pfad in `dist` bleibt. Der Prüfweg lief lokal von einem Verzeichnis mit Leerzeichen und Umlaut. Unter Windows wurde **nicht** gelaufen; die Korrektur ist dort ungeprüft. Lokal nach der Nachbesserung: Typprüfung, 59 Unit-Tests und Build sowie 21 Browserprüfungen (Chromium 141) ohne Auslassung; Gegenprobe mit einer absichtlich zu dunklen Hinweisfarbe lässt genau die Browserprüfung zum dunklen Auftritt scheitern. Die Korrekturen wurden nicht erneut durch Codex geprüft; ihre Nachweise sind Eigenprüfung der umsetzenden Sitzung, die Korrektur zu F4 ist unter Windows ungeprüft.

**Abnahme:** Holger, 2026-10-18, im Projektgespräch erklärte Annahme von TASK-023 („ich nehme task 023 so ab“) nach Bericht über die Nachbesserung in PR #72, ausdrücklich ohne erneute Codex Prüfung; bestätigt durch Merge dieses Abschluss-PR.

**Offen und Folgeaufgaben:** (1) Das Schema `Problem` im synthetischen Vertrag kennt `correlationId` und `instance` nicht und ist geschlossen; der Produktvertrag muss beides aufnehmen und für Erweiterungsfelder öffnen (Q5). (2) Noch nicht festgelegt: verbindlicher Barrierefreiheitsstandard, unterstützte Browser außerhalb von Chromium, mobile Mindestansichten (REQ-UX-001). Es gab weder eine automatische Barrierefreiheitsprüfung noch eine Prüfung mit Screenreader. (3) Seitenwahl, Übersetzungs- und Komponentenbibliothek bleiben eine spätere Entscheidung. (4) Verwaltung des Unternehmensauftritts, Benutzereinstellung für Zeitzone, Anmeldung mit Cookie und CSRF sowie Übersetzung konfigurierbarer Feldbezeichnungen folgen mit den Fachaufgaben (TASK-024 und später). Die Prüfbericht-Datei `docs/REVIEW_TASK-023_PR-70.md` liegt nur auf dem Codex Branch (Commit 6ab5447), nicht auf main. TASK-024 und TASK-026 bis TASK-031 bleiben blockiert; TASK-025 liegt bei Codex.

**Referenz:** Reservierung #68 (71291c9), Ergebnis #70 (fad1648), Nachbesserung #72.

## TASK-024 Lokale Anmeldung und feste Sitzungsfristen implementieren

**Bezug:** REQ-AUTH-001, REQ-AUTH-003, REQ-AUTH-005, REQ-SEC-001. **Verantwortlich:** claude-20261018-identity-01. **Abgeschlossen:** 2026-10-18.

**Abnahmekriterien:** Neue Installation mit 24 Stunden voreingestellt, andere gültige Stundenwerte administrativ änderbar. Vor Pflichtwechsel kein regulärer Fachzugriff über UI/API oder Ausgabe von Integrationszugängen; verbrauchtes Einmalpasswort nicht wiederverwendbar. Kein zusätzliches Inaktivitätslimit, keine Fristverlängerung durch Aktivität, Rotation oder Neustart; Ablauf und Deaktivierung serverseitig wirksam. Cookie-/CSRF- und negative Anmeldefälle geprüft. Keine produktiven Standardpasswörter. Getrennte KI prüft Sicherheitsgrenzen; Umfang des Kontenwegs bleibt in Ergebnis und Vorführung sichtbar.

**Ergebnis:** Das Identitätsmodul im [Backend](backend/README.md#identität-task-024) setzt die zehn Beschlüsse um. Migration `V0003__identity_accounts.sql` (V0002 gehört der Berechtigung aus TASK-025) mit fünf eigenen Tabellen: Konten, Sitzungen, Einstellung, Fehlversuchzähler, Prüfprotokoll; kein Konto und kein Standardpasswort in der Migration. Containerbefehle `bootstrap-admin NAME` (nur ohne vorhandene Konten) und `reset-admin-password NAME` (Notweg, protokolliert). Lokale Konten mit Einmalpasswort (20 Zeichen, 72 Stunden, genau eine erfolgreiche Anmeldung, nur als Argon2id Hash gespeichert, einmalig in der Antwort), Anmeldung, Abmeldung, Deaktivierung und Reaktivierung (letzter aktiver Administrator geschützt), Zurücksetzen durch Administratoren. Eingeschränkte Sitzung bis zum Pflichtwechsel (nur Passwortwechsel und Abmeldung, höchstens 30 Minuten), danach neue Sitzungskennung mit unverändertem Ablauf; alle anderen Sitzungen des Kontos enden. Feste Sitzungsdauer, 24 Stunden voreingestellt, 1 bis 720 Stunden einstellbar, nicht abschaltbar, ohne Verlängerung durch Aktivität, Rotation oder Neustart; Verkürzung wirkt bei der nächsten Anfrage, Verlängerung nur auf neue Anmeldungen. Serverseitige Sitzungen mit Token Hash, Cookies `__Host-tm-session` (HttpOnly) und `__Host-tm-csrf` (Secure, SameSite=Lax), CSRF per Doppelcookie mit Sitzungsbindung und Herkunftsprüfung, Standardverweigerung für jeden Pfad unter `/api`, `Cache-Control: no-store`. Wartezeit nach fünf Fehlversuchen je Name und je Adresse ohne Kontosperre; gleiche Antwort für bekannte, unbekannte und deaktivierte Konten. Produkt API Vertrag [identity.openapi.yaml](contracts/identity.openapi.yaml) mit einem Test gegen Abweichungen von den Routen. Zugriffskontext für Fachmodule über `taskmanager.identity.AccessContexts`. Mit dem Ergebnis eingetragen: DEC-058. Stand nach der Nachbesserung zur Sicherheitsprüfung: Eine Verkürzung der Sitzungsdauer wird beim Ändern in alle offenen Sitzungen geschrieben und nie zurückgenommen; ein Einmalpasswort wird mit der ersten erfolgreichen Anmeldung verbraucht; der Filter unter `/api` entscheidet auf dem von Spring MVC zugeordneten Pfad; die Adressschwelle liegt bei fünf Fehlversuchen; vier Migrationen (V0001 bis V0004).

**Prüfungen:** Erste Lieferung (PR #75): Lokal mit OpenJDK 21 (nur Entwicklerhilfe, CI nutzt Temurin 25) gegen PostgreSQL 16: 59 Tests ohne Fehler und ohne übersprungene Tests, darunter 29 HTTP Integrationstests (Standardverweigerung, CSRF, Cookie Attribute, Pflichtwechsel, verbrauchtes und abgelaufenes Einmalpasswort, gleichzeitige Wechsel, feste Frist über 23 Stunden Aktivität und Ablauf, Verkürzung und Verlängerung, Deaktivierung, Zurücksetzen, Wartezeiten, Protokoll ohne Geheimnisse, Prüfprotokoll), 5 Tests der Containerbefehle gegen frische Datenbanken, Regel und Tokentests sowie die Vertragsprüfung. Das gepackte JAR bestand `lifecycle-check.sh` einschließlich `bootstrap-admin` und der Ablehnung eines zweiten Aufrufs. Vor dem Ergebnis gefundene und behobene Fehler: Zeitstempel wurden von PostgreSQL auf Mikrosekunden gerundet und konnten Wartezeiten um eine Sekunde verlängern (jetzt abgeschnitten), der Problemschreiber warf bei fehlendem `type` einen Nullzeiger. Repository Prüfungen (`validate_repository.py`, `task_board.py --check`, `unittest` mit 25 Tests, `git diff --check`) bestanden. Nicht lokal ausgeführt: Java 25, PostgreSQL 18.6 und Docker. [CI-Lauf 39146584613](https://github.com/1uedev/task-manager/actions/runs/39146584613) auf dem mit main (TASK-025) zusammengeführten Stand `8b000f1`: Temurin 25.0.4.1 und PostgreSQL 18.6, 73 Tests ohne Fehler und ohne übersprungene Tests (14 davon aus TASK-025), danach das gepackte JAR gegen eine leere Datenbank: Abweisung ohne Einstellungen, erster Start mit genau den drei Migrationen V0001 bis V0003, Neustart ohne Änderung, `bootstrap-admin` mit einmaliger Ausgabe, Ablehnung des zweiten Aufrufs und Start mit vorhandenem Konto. Frontend, Repository und Qualifikation derselben Prüfung ebenfalls erfolgreich. Nach der Nachbesserung (PR #79): lokal mit OpenJDK 21 gegen PostgreSQL 16 83 Tests ohne Fehler und ohne übersprungene Tests (73 bisherige und 10 neue Regressionstests in `IdentityHardeningTest`); auf dem Stand vor der Korrektur scheitern 9 der 10 neuen Tests, einer ist die positive Kontrolle des Pflichtwechsels. `backend/scripts/lifecycle-check.sh` am gepackten JAR lokal bestanden. [CI-Lauf 39153055006](https://github.com/1uedev/task-manager/actions/runs/39153055006) auf `eaa9c35` mit Temurin 25 und PostgreSQL 18.6: 83 Tests ohne Fehler und ohne übersprungene Tests, vier Migrationen angewendet, Lifecycle-Prüfung einschließlich `bootstrap-admin` und Neustart bestanden; Auf dem Merge Commit `5381db3` in main liefen Backend ([Lauf 39155818999](https://github.com/1uedev/task-manager/actions/runs/39155818999)), Repository checks, Frontend und Technical qualification ebenfalls erfolgreich durch. Nicht ausgeführt: Browser-CSRF-Angriff, Last- und Abhängigkeitsschwachstellenscan, Windows.

**Review:** Getrennte KI-Sicherheitsprüfung nach DEC-040 durch die Codex-Sitzung codex-20261018-identity-security-01 auf PR #75 ([Bericht](docs/REVIEW_TASK-024_PR-75.md), PR #77, mit reproduzierbaren Gegenproben unter `docs/review-evidence`): fünf Befunde, zwei hohe und drei mittlere. Alle fünf waren im Code nachvollziehbar und wurden mit Holgers Entscheidung "Alle beheben" über Claim PR #78 und Ergebnis PR #79 behoben. Alle fünf Befunde waren im Code nachvollziehbar und sind behoben; die Gegenproben aus `docs/review-evidence` wurden als negative Regressionstests in `IdentityHardeningTest` umgekehrt (10 Tests). Gegenprobe der Tests: Auf dem Stand vor der Korrektur scheitern 9 davon, mit der Korrektur laufen alle. R1 (hoch): `login` sperrt die Kontozeile vor dem Anlegen der Sitzung, liest sie neu und startet nur, wenn Hash und Aktivstatus noch dem geprüften Zustand entsprechen, sonst `auth.invalid_credentials` und Fehlzähler; zusätzlich gilt eine volle Sitzung bei einem Konto mit offenem Pflichtwechsel nicht mehr als lebendig. Der Test hält den Login deterministisch am Zeilenlock (`pg_blocking_pids`). R2 (hoch): Eine Verkürzung wird beim Ändern in alle offenen Sitzungen geschrieben und nie zurückgenommen; die Dauer wird beim Anlegen einer Sitzung mit gemeinsamer Sperre gelesen, damit ein gleichzeitiges Ändern sie ebenfalls erfasst. R3 (mittel): Neue Migration `V0004__identity_one_time_consumption.sql` (Spalte `one_time_used_at`); die erste erfolgreiche Anmeldung verbraucht das Einmalpasswort in derselben Transaktion, jede weitere (auch parallel und nach Ablauf der eingeschränkten Sitzung) liefert `auth.one_time_password_used`, bis ein Administrator ein neues ausgibt; der Pflichtwechsel in der verbrauchenden Sitzung funktioniert weiter. R4 (mittel): Der Filter entscheidet auf dem von Spring MVC zugeordneten Pfad (Pfadparameter entfernt, Kodierung aufgelöst) statt auf `getRequestURI()`; Tests mit neun Schreibweisen für einen Testhandler sowie für Login ohne CSRF und mit fremdem Origin. R5 (mittel): Standard der Adressschwelle fünf statt 20 nach DEC-058 und Holgers Entscheidung "Alle beheben"; hinter gemeinsamem Proxy oder NAT teilen sich Nutzer eine Adresse, die Schwelle bleibt einstellbar. Angepasst: Vertrag (neuer Fehlercode), README, Foundation-, Lebenszyklus- und Lifecycle-Skript auf vier Migrationen. Lokal (OpenJDK 21, PostgreSQL 16): 83 Tests ohne Fehler und ohne übersprungene Tests, gepacktes JAR mit `lifecycle-check.sh` bestanden. CI-Nachweis im Ergebnis PR. Nicht erneut geprüft: Java 25, PostgreSQL 18.6 und Browser-CSRF lokal. Eine Nachprüfung durch Codex am Korrekturcommit steht aus. Die Korrekturen wurden **nicht** erneut durch Codex geprüft; ihre Nachweise sind die Eigenprüfung der umsetzenden Sitzung und die CI.

**Abnahme:** Holger, 2026-10-18, im Projektgespräch erklärte Annahme von TASK-024 („Ist ohne Nachprüfung abgenommen“) nach Bericht über die Korrekturen in PR #79, ausdrücklich ohne erneute Codex Prüfung; bestätigt durch Merge dieses Abschluss-PR.

**Offen und Folgeaufgaben:** (1) Der Anschluss an das Berechtigungsmodul fehlt weiter: Der Port `IdentityAccess` aus TASK-025 erwartet Mandant, Organisation, Rechteversion und einen Adapter außerhalb des Identitätsmoduls, der Konto und Sitzung unter einer bis zum Commit gehaltenen Sperre prüft; das Identitätsmodul führt diese Daten und Sperren auf seinen Entzugswegen (Deaktivieren, Zurücksetzen, Abmelden, Passwortwechsel) nicht. Das Feld `administrator` ist nur eine vorläufige technische Kennzeichnung. Für diesen Adapter ist keine Sitzung zugewiesen und er wird nicht ohne Auftrag gebaut. (2) Nicht Teil dieser Aufgabe: Anmeldeseite (TASK-030), LDAP, Portalkonten, zweiter Faktor. (3) Hinter einem gemeinsamen Proxy oder NAT teilen sich Nutzer eine Quelladresse; die Schwelle ist einstellbar (`taskmanager.identity.source-failure-threshold`). Kleine Passwortliste und Aufbewahrung des Prüfprotokolls (OPEN-014) sind in `backend/README.md` als Grenzen vermerkt. (4) `docs/review-evidence/IdentitySecurityProbeTest.java` beschreibt den fehlerhaften Zustand vor der Korrektur und ist durch `IdentityHardeningTest` ersetzt. (5) TASK-026 bis TASK-031 bleiben blockiert; TASK-025 liegt bei Codex und ist nicht abgenommen.

**Referenz:** Reservierung #73 (8a39c05), Ergebnis #75 (508f0df), Sicherheitsprüfung #77 (7a1bd34), Reservierung der Nachbesserung #78 (9d65106), Nachbesserung #79 (5381db3).

## TASK-025 Gruppen-, Projekt- und Feldrechte implementieren

**Bezug:** REQ-ACL-001, REQ-ACL-003, REQ-ACL-004, REQ-ACL-005. **Verantwortlich:** codex-20261018-permissions-01 (Umsetzung), claude-20261018-permissions-01 (Nachbesserung P1 und P7 nach Übergabe im Claim PR #81). **Abgeschlossen:** 2026-10-19.

**Abnahmekriterien:** Positive, negative und Mehrgruppenfälle einschließlich Feldverbot, Rechteentzug und konkurrierender Änderung geprüft. Fehlender Kontext verweigert Zugriff; Testdoubles werden im integrierten Betrieb ersetzt. Getrennte KI prüft Rechtealgorithmus, Auditgrenzen und konkurrierenden Entzug.

**Ergebnis:** Das Berechtigungsmodul im [Backend](backend/PERMISSIONS.md) (PR #74) verwaltet Gruppen und Mitgliedschaften, Unternehmens- und Projektaktionen und getrennte Lese- und Schreibrechte je Feld. Aktionsfreigaben mehrerer Gruppen werden vereinigt, ohne Freigabe gibt es keinen Zugriff, ausdrückliche Feldverbote gewinnen, Schreiben verlangt zusätzlich Lesen. Eine Systemverwaltung hat keinen impliziten Zugriff auf Fachinhalte, eine Projektdelegation ist begrenzt. Rechteänderung, Revision und unternehmensgetrenntes Audit mit eigenem Leserecht laufen atomar in der Transaktion des Aufrufers unter einer Revisionssperre; alte Aufträge nach einem Entzug werden verweigert. Migration `V0002__permissions_baseline.sql` ohne Konten, Startdaten oder Defaultrechte. Ohne genau einen Identitätsadapter, bei fehlendem oder altem Kontext, Pflichtwechsel oder fremdem Mandanten wird verweigert; synthetische Adapter gibt es nur im Test. Keine HTTP Endpunkte und keine fremden Tabellenzugriffe. DEC-057 führt den Auftrag nach. Nachbesserung nach dem Gegenreview (DEC-059, PR #82): (P1) Änderungen, nach denen keine Gruppe mit `permissions.manage` auf Unternehmensebene mehr ein Mitglied hat, werden verweigert und zurückgerollt; (P7) eine Projektdelegation ändert nur Verbote, die sie selbst gesetzt hat, dafür Migration `V0005__permissions_rule_origin.sql` (`set_by`). Die Folgeaufgabe TASK-038 (DEC-062, PR #90) hat danach die beiden Befunde R1 und K1 der Nachprüfung behoben (siehe dort).

**Prüfungen:** Erste Lieferung (PR #74): Lokal sieben datenbankfreie Backendtests; [Backend-CI 39135636061](https://github.com/1uedev/task-manager/actions/runs/39135636061) auf `19a6755` mit PostgreSQL 18.6: 28 Tests ohne Fehler und ohne übersprungene Tests, darunter 10 Berechtigungsintegrationstests mit Konkurrenzfällen in beiden Reihenfolgen und echter Sperrwartebeziehung (`pg_blocking_pids`), gepacktes JAR mit Start, Stopp und Neustart. Nachbesserung (PR #82): lokal 87 Tests mit OpenJDK 21 und PostgreSQL 16, [Backend-CI 39164298025](https://github.com/1uedev/task-manager/actions/runs/39164298025) auf `c27d5a6` mit Temurin 25 und PostgreSQL 18.6: 87 Tests, Lifecycle-Prüfung bestanden. Grenze: Der Test des gleichzeitigen Entzugs bestand schon vor der Nachbesserung, er belegt nur die Serialisierung. Alle Lieferungen liefen nur gegen synthetische Adapter.

**Review:** (1) [Bericht](docs/REVIEW_TASK-025.md) des getrennten Codex Prüfers `permissions_review` zur ersten Lieferung (statisch, mittlerer Befund R1 zur Sperrpflicht der Adapter adressiert, keine offenen Befunde, ohne eigene Testläufe). (2) Gegenreview durch Claude nach DEC-040 ([Bericht](docs/REVIEW_TASK-025_PR-74.md), PR #76): Holger entschied P1 und P7 mit „Beide wie vorgeschlagen umsetzen“, P2 bis P6 sind nicht entschieden. (3) Gezielte Nachprüfung der Nachbesserung durch codex-20261019-permissions-followup-01 ([Bericht](https://github.com/1uedev/task-manager/blob/review/task-025-pr82-codex/docs/REVIEW_TASK-025_PR-82.md), [PR #87](https://github.com/1uedev/task-manager/pull/87), mit eigener Ausführung von 87 Tests und Gegenproben): R1 (deaktiviertes Konto zählt als verbleibende Administration) und K1 (Herkunft nach Rollenwechsel), beide über TASK-038 behoben.

**Abnahme:** Holger, 2026-10-19, im Projektgespräch („task 25 und 38 sind abgenommen“), gemeinsam mit TASK-038; bestätigt durch Merge dieses Abschluss PR. Eine erneute gezielte Nachprüfung der Korrekturen aus TASK-038 (PR #90) durch eine getrennte KI hat nicht stattgefunden und wurde nicht angefordert.

**Offen und Folgeaufgaben:** (1) Der echte Identitätsadapter, der Konto und Sitzung unter einer bis zum Commit gehaltenen Sperre prüft und Mandant, Organisation und Rechteversion führt, fehlt weiter und ist keiner Sitzung zugewiesen; er muss auch die Schranke für die letzte Administration auf dem Entzugsweg des Identitätsmoduls selbst durchsetzen. Ebenso fehlen Projekt- und Objektadapter (TASK-026). (2) P2 bis P6 des Gegenreviews sind weder entschieden noch umgesetzt; ob sie mit der Abnahme zurückgestellt sind, hat Holger nicht ausdrücklich gesagt. (3) Das Audit ist nur mit den letzten 100 Einträgen lesbar, Seitenweise Lesen gehört zu TASK-030, die Aufbewahrung zu OPEN-014. Projektverwalter können `groups()` nicht aufrufen, die Delegation braucht in TASK-030 einen eingeschränkten Lesepfad. (4) TASK-026 bis TASK-031 bleiben blockiert.

**Referenz:** Reservierung #69 (0619b65), Ergebnis #74 (d60c554), Gegenreview #76 (54245fd), Reservierung der Nachbesserung #81 (370a69c), Nachbesserung #82 (dbc188b), Nachprüfbericht #87 (offen), Folgeaufgabe TASK-038 mit Reservierung #89 (d837463) und Ergebnis #90 (5dbe32e).

## TASK-190 Anforderungen, Wiki, Zeiten und Verwaltung angleichen (Welle 4 Teil 4)

**Bezug:** REQ-UX-001; Befunde B15 bis B19 des Reviews; DEC-204. **Verantwortlich:** claude-20261226-uiwave4-01. **Abgeschlossen:** 2026-12-28.

**Umfang:**
1. Anforderungen mit Filterleiste, Dialog zum Anlegen und Seitenkopf mit dem Titel der Anforderung.
2. Wiki zeigt ohne gewählte Seite einen Einstieg und „Neue Seite“ als Knopf mit Dialog.
3. Zeiten mit „Zeit buchen“ als Hauptaktion und Auswertung in einer Zeile; Konten und Helpdesk mit Zustandsmarken und Zeilenmenüs.

**Nicht Teil:** Neue Fachfunktionen, Vertrag, Migration, Rechte.

**Abnahmekriterien:** (als Vorschlag gestellt, mit dieser Abnahme bestätigt)
1. Jede bisherige Aktion bleibt erreichbar und verhält sich gleich, einschließlich Versionskonflikt und Feldrechten.

**Ergebnis:** Anforderungen haben „Neue Anforderung“ im Seitenkopf mit Dialog, die Filter stehen in einer Zeile, Revision und Freigabe sind zwei Marken, die Detailseite trägt Kennung und Titel als Seitenkopf mit einem Rückweg zur Liste und nur eine Hauptaktion (Einreichen oder Freigeben vor Bearbeiten). Das Wiki zeigt ohne gewählte Seite die zuletzt geänderten Seiten; „Neue Seite“ am Baum und „Unterseite anlegen“ öffnen denselben Dialog, der Archivfilter steht am Baumkopf. „Zeit buchen“ ist die Hauptaktion im Seitenkopf der Zeiten und öffnet einen Dialog, der für die nächste Buchung offen bleibt; die Filter der Auswertung stehen in einer Zeile. Konten zeigen ihren Zustand als Marken, die Kunden stehen in einer Tabelle wie die Kontakte, Postfächer, Kunden und Kontakte haben Zeilenmenüs. Alle Dialoge fragen nur bei Eingaben nach (gemeinsamer Baustein `FormDialog`, auch für neue Tickets). Verknüpfte Schaltflächen wie „Alle Projekte“ sehen jetzt als zweite Aktion aus.

**Prüfungen:** `npm run typecheck`, Unit Tests (187), `vite build` und alle Browsertests (504, Stellvertreter des Servers, kein echtes Backend) mit neuen Fällen für den Dialog der Anforderungen, den Einstieg und die Dialoge des Wiki und das Schließen der Zeitbuchung; bestehende Fälle nutzen die neuen Knöpfe. Bildschirmfotos mit dem Stellvertreter. Kein Lauf gegen ein echtes Backend, kein Screenreader, das Aufnahmewerkzeug `take.cjs` ist nicht ausgeführt. Die CI des Ergebnis PR war beim Merge grün.

**Grenzen:** Aus den Befunden B15 bis B19 nicht umgesetzt, weil außerhalb des Umfangs: Abschnitte der Anforderung als Reiter, die Woche als Tabelle, gemerkte Zeiträume, Suche und Filter der Kontenliste, das Protokoll als eigener Reiter und ein Leerzustand mit Einrichtungsknopf im Helpdesk. Die Zeitbuchung am Ticket bleibt aufklappbar.

**Review:** Getrennte Claude Prüfung der ganzen Welle 4 (docs/REVIEW_UI_WELLE_4_CLAUDE.md, PR #465). Ergebnis „Nachbessern, klein“ für die ganze Welle; Befund F1 (Nachfrage nach gelungener Zeitbuchung) ist mit TASK-191 behoben. Offene Hinweise der Welle: H5 und H7.

**Abnahme:** Holger, 28. Dezember 2026, im Projektthread: „Wella 4 abgenommen“ (gelesen als Welle 4, TASK-187 bis TASK-190).

**Referenz:** PR #464, Commit 50875c2; Folge TASK-191 (PR #466, Commit a98483d).

## TASK-189 Projekteinstellungen in Reitern (Welle 4 Teil 3)

**Bezug:** REQ-UX-001; Befunde B7 und B14 des Reviews; DEC-204. **Verantwortlich:** claude-20261226-uiwave4-01. **Abgeschlossen:** 2026-12-28.

**Umfang:**
1. Reiter für Tickettypen, Status und Abläufe, eigene Felder und Anforderungen mit einer sichtbaren Leiste zum Speichern und Veröffentlichen.
2. Interne Schlüssel stehen nicht mehr in den Beschriftungen, Erklärtexte einmal statt je Zeile.

**Nicht Teil:** Neue Konfigurationsmöglichkeiten, Vertrag, Migration, Rechte.

**Abnahmekriterien:** (als Vorschlag gestellt, mit dieser Abnahme bestätigt)
1. Entwurf, Veröffentlichung, Versionskonflikt und Zuordnung beim Entfernen verhalten sich wie bisher; Eingaben gehen beim Reiterwechsel nicht verloren.
2. Ein Fehler in einem verdeckten Reiter wird sichtbar gemacht.

**Ergebnis:** Die Einstellungen haben die Reiter Allgemein, Tickettypen, Status und Abläufe, Felder (Pflichtfelder bei der Anlage und eigene Felder) und Anforderungen. Alle Reiter bleiben geladen, sodass Eingaben beim Wechsel erhalten bleiben. „Entwurf speichern“, „Veröffentlichen“ und „Entwurf verwerfen“ stehen in einer Leiste, die unten sichtbar bleibt; auf „Allgemein“ erscheint sie nur bei Änderungen, einem Entwurf oder einer Meldung. Lehnt der Server ab, stehen die Gründe über den Reitern und jeder betroffene Reiter zeigt die Zahl der Fehler; die Zuordnung beim Entfernen steht ebenfalls darüber und wird in den sichtbaren Bereich geholt. Die Beschriftungen heißen „Name“ und „Entfernen“, die Schaltflächen behalten für Screenreader den vollen Namen, die technischen Schlüssel stehen eingeklappt je Liste, der Hinweis zu den Servicefristen und zum festen Typ steht einmal.

**Prüfungen:** `npm run typecheck`, Unit Tests (187), `vite build` und alle Browsertests (502, Stellvertreter des Servers, kein echtes Backend) mit zwei neuen Fällen in `configuration.test.mjs`; bestehende Fälle wählen ihren Reiter. Die Fehlermarke ist gegen eine nachgestellte Ablehnung geprüft, weil der Stellvertreter Entwürfe nicht prüft. Kein Lauf gegen ein echtes Backend, kein Screenreader, das Aufnahmewerkzeug `take.cjs` ist angepasst, aber nicht ausgeführt. Die CI des Ergebnis PR war beim Merge grün.

**Grenzen:** Kein Ablauf als Matrix oder Diagramm und kein Ziehen zur Statusreihenfolge (Empfehlung B14, nicht im Umfang). Der gewählte Reiter steht nicht in der Adresse; nach einem Neuladen beginnt „Allgemein“.

**Review:** Getrennte Claude Prüfung der ganzen Welle 4 (docs/REVIEW_UI_WELLE_4_CLAUDE.md, PR #465). Ergebnis „Nachbessern, klein“ für die ganze Welle; Befund F2 (Leiste verdeckt den Tastaturfokus) und Hinweis H3 (Fokus nach dem Speichern) sind mit TASK-191 behoben.

**Abnahme:** Holger, 28. Dezember 2026, im Projektthread: „Wella 4 abgenommen“ (gelesen als Welle 4, TASK-187 bis TASK-190).

**Referenz:** PR #463, Commit 10f68f4; Folge TASK-191 (PR #466, Commit a98483d).

## TASK-188 Kopfleiste, Schnellsuche mit Treffern und Suchseite (Welle 4 Teil 2)

**Bezug:** REQ-SRCH-001, REQ-UX-001; Befunde B6 und B12 des Reviews; DEC-204. **Verantwortlich:** claude-20261226-uiwave4-01. **Abgeschlossen:** 2026-12-28.

**Umfang:**
1. Schmale Kopfleiste; die Schnellsuche zeigt beim Tippen die besten Treffer je Bereich und ist mit Pfeiltasten bedienbar.
2. Die Suchseite übernimmt den Text der Kopfleiste, zeigt Bereiche als Reiter und Treffer mit dem, was die Schnittstelle heute liefert.

**Nicht Teil:** Änderungen an der Suche im Server, neue Filter, die die Schnittstelle nicht kennt.

**Abnahmekriterien:** (als Vorschlag gestellt, mit dieser Abnahme bestätigt)
1. Vorschläge zeigen nur, was die Suche der Person heute zeigt; späte Antworten älterer Eingaben werden verworfen.
2. Die Eingabetaste führt wie bisher zur Suchseite; ungespeicherte Eingaben werden vor dem Verlassen erfragt.

**Ergebnis:** Die Kopfleiste ist schmal und ohne Karte, die Schnellsuche links, das Konto Menü rechts. Ab dem zweiten Zeichen und 250 ms nach der letzten Eingabe zeigt die Schnellsuche die ersten Treffer je Bereich aus `/search/all`, also nur das, was die Suche der Person zeigt; Entwürfe erscheinen nicht. Die Pfeiltasten wählen (der Fokus bleibt im Feld), die Eingabetaste oder ein Klick öffnet, Esc und das Verlassen des Felds schließen, ungespeicherte Eingaben werden vor dem Wechsel erfragt. Antworten zu älteren Eingaben, anderer Sprache oder einer verlassenen Seite werden verworfen. Ohne gewählten Treffer bleibt die Eingabetaste wie bisher (exakte Kennung direkt, sonst „Alle“). Auf der Suchseite sind die Bereiche Reiter, mit Pfeiltasten, Pos1 und Ende bedienbar. Das Messwerkzeug für die Suche im Browser sucht das Feld jetzt als Auswahlfeld.

**Prüfungen:** `npm run typecheck`, Unit Tests (187), `vite build` und alle Browsertests (500, Stellvertreter des Servers, kein echtes Backend) mit sechs neuen Fällen in `search-overview.test.mjs`; bestehende Tests an Auswahlfeld und Reiter angeglichen. Kein Lauf gegen ein echtes Backend, kein Lauf des Messwerkzeugs, kein Screenreader. Die CI des Ergebnis PR war beim Merge grün.

**Grenzen:** Keine letzten Suchbegriffe (im Browser werden nur Anzeigeeinstellungen und zuletzt geöffnete Tickets gespeichert) und keine Zahlen in den Reitern, wie im Review angeregt. Keine neuen Filter. Jede Eingabepause löst eine zusätzliche Suchanfrage über alle vier Bereiche aus. Bei einer Ablehnung oder einem Fehler der Anfrage zeigt sich keine Liste; die Eingabetaste führt wie bisher zur Suchseite, die den Fall erklärt.

**Review:** Getrennte Claude Prüfung der ganzen Welle 4 (docs/REVIEW_UI_WELLE_4_CLAUDE.md, PR #465). Ergebnis „Nachbessern, klein“ für die ganze Welle; zu diesem Teil nur Hinweise. H1 (Trefferliste blinkt beim Weitertippen) bleibt offen. H2 war ein Irrtum der Prüfung: die Schnellsuche zeigt im Wiki nur veröffentlichte Fassungen (siehe TASK-191).

**Abnahme:** Holger, 28. Dezember 2026, im Projektthread: „Wella 4 abgenommen“ (gelesen als Welle 4, TASK-187 bis TASK-190).

**Referenz:** PR #462, Commit 268073d; Folge TASK-191 (PR #466, Commit a98483d).

## TASK-187 Navigation mit Projektkontext und Konto Menü (Welle 4 Teil 1)

**Bezug:** REQ-UX-001; Befunde B1 und B2 des UI und UX Reviews vom 24. Dezember 2026; DEC-204. **Verantwortlich:** claude-20261226-uiwave4-01. **Abgeschlossen:** 2026-12-28.

**Umfang:**
1. Die Hauptnavigation zeigt Start, Projekte, Suche, Zeiten, Prüfwarteschlange und SLA Eskalationen; Wiki und Anforderungen wandern in den Projektkontext.
2. Ein geöffnetes Projekt hat eine gemeinsame Unternavigation mit Tickets, Wiki, Anforderungen und den bisherigen Projektbereichen.
3. Die Verwaltung ist eine einklappbare Gruppe mit den Untergruppen Menschen, Service und System.
4. Name, Sprache, Anzeige und Abmelden stehen in einem Konto Menü oben rechts; auf dem Telefon liegt die Navigation hinter einem Menüknopf.

**Nicht Teil:** Neue Fachfunktionen, Backend, Vertrag, Migration, Rechte, das Kundenportal.

**Abnahmekriterien:** (als Vorschlag gestellt, mit dieser Abnahme bestätigt)
1. Alle bisherigen Adressen (auch zu Wikiseiten und Anforderungen) funktionieren weiter.
2. Jede Person erreicht genau die Bereiche, die sie heute erreicht; Verborgenes bleibt verborgen.
3. Navigation und Menüs sind vollständig mit der Tastatur bedienbar, der Fokus ist sichtbar, das Menü schließt mit Escape.
4. Auf 360 Pixel Breite wird kein Eintrag abgeschnitten.

**Ergebnis:** Die Hauptnavigation zeigt Start, Projekte, Suche, Prüfwarteschlange, SLA Eskalationen und Zeiten. Projekt, Wiki und Anforderungen eines Projekts teilen eine Unternavigation; sie bietet Tickets, Mitglieder, Tags und Git nur bei lesbarem Projekt, Einstellungen und Rechte wie bisher, Wiki und Anforderungen nur, wenn die jeweilige Liste der Person das Projekt enthält. Die Listen aller Projekte bleiben unter `#/wiki` und `#/requirements` und sind auf der Seite Projekte verlinkt, damit auch Personen ohne Zugriff auf das Projekt selbst ihr Wiki erreichen. Die Verwaltung ist zugeklappt, öffnet sich auf ihren eigenen Seiten und gliedert sich in Menschen, Service und System. Name, Sprache, Anzeige und Abmelden stehen im Konto Menü oben rechts; unter 48rem liegt die Navigation hinter einem Menüknopf, die Bereiche eines Projekts brechen um. Das Feld der Schnellsuche steht ohne Kartenrahmen bündig neben dem Konto Menü.

**Prüfungen:** `npm run typecheck`, Unit Tests (187) und die Browsertests (Stellvertreter des Servers, kein echtes Backend) mit sechs neuen Fällen in `navigation.test.mjs`; bestehende Tests an Konto Menü, Verwaltungsgruppe und Sektion der Wiki und Anforderungen angeglichen. Kein Lauf gegen ein echtes Backend, kein Screenreader. Die CI des Ergebnis PR war beim Merge grün.

**Grenzen:** Die Ticketseite behält ihre Brotkrumen und hat keine Unternavigation. Eine untere Leiste auf dem Telefon, wie im Review angeregt, ist nicht gebaut. Der Zustand der Verwaltungsgruppe wird nicht gespeichert. Wiki und Anforderungen laden für die Unternavigation zusätzlich Projekt, Rechte und die beiden Projektlisten.

**Review:** Getrennte Claude Prüfung der ganzen Welle 4 (docs/REVIEW_UI_WELLE_4_CLAUDE.md, PR #465). Ergebnis „Nachbessern, klein“ für die ganze Welle; zu diesem Teil nur Hinweise (H4 und H6). H6 b (Anleitung) ist mit TASK-191 behoben, H4 und H6 a und c bleiben offen.

**Abnahme:** Holger, 28. Dezember 2026, im Projektthread: „Wella 4 abgenommen“ (gelesen als Welle 4, TASK-187 bis TASK-190).

**Referenz:** PR #461, Commit ea031ac; Folge TASK-191 (PR #466, Commit a98483d).

## TASK-191 Befunde der Prüfung von Welle 4: Zeitbuchung, verdeckter Fokus und Kleinigkeiten

**Bezug:** REQ-UX-001; DEC-197 (Schnellablauf); Befunde F1 und F2 und Hinweise H2, H3 und H6 b der Claude Prüfung von TASK-187 bis TASK-190 (docs/REVIEW_UI_WELLE_4_CLAUDE.md, PR #465), Holgers Wahl „2 Befunde und 3 Hinweise beheben“ vom 27. Dezember 2026. **Verantwortlich:** claude-20261226-uiwave4-01. **Abgeschlossen:** 2026-12-27.

**Abnahmekriterien:** (1) F1: nach einer gelungenen Buchung mit anderem Datum oder Projekt schließt der Dialog „Zeit buchen“ ohne Frage, eine danach geänderte Eingabe wird weiter erfragt; (2) F2: die untere Leiste der Projekteinstellungen verdeckt den Tastaturfokus nicht, auch nicht bei 360 × 640 Pixeln; (3) H3: nach Speichern, Veröffentlichen und Verwerfen in dieser Leiste liegt der Fokus nicht auf dem Seitenkörper; (4) H6 b: die Anleitung nennt für Wiki und Anforderungen den Weg über das Projekt; (5) H2: geklärt, ob der Schnellsuche eine Entwurfsmarke fehlt; (6) jeder neue Test ist auf main rot.

**Umfang:** `frontend/src/pages/TimePage.tsx`, `ProjectConfigurationEditor.tsx`, `TicketPage.tsx` (nutzt jetzt denselben Höhenhaken), `frontend/src/app/hooks.ts` (`useBarHeight`), `frontend/src/styles.css`, `docs/DEMO.md`, zwei Browsertests (`time`, `configuration`). Ohne Vertrag, Migration, Server und Rechte.

**Ergebnis:** Gebuchte Werte gelten nicht mehr als ungespeicherte Eingabe. Die Leiste der Projekteinstellungen meldet ihre Höhe an den Bildlaufabstand, fokussierte Felder landen darüber. Nach Speichern und Veröffentlichen steht der Fokus auf der Meldung der Leiste, nach Verwerfen eines Entwurfs auf dem gewählten Reiter. H2 ist ein Irrtum der Prüfung und wurde nicht geändert: die Schnellsuche fragt die Übersicht `/search/all`, und diese sucht im Wiki nur veröffentlichte Fassungen (`SearchService.overview`, `drafts = false`). Entwurfstreffer gibt es nur auf der Suchseite mit der Auswahl „Entwürfe“; der Satz „Entwürfe erscheinen nicht“ bei TASK-188 stimmt.

**Grenzen:** Die Hinweise H1 (Trefferliste der Schnellsuche blinkt beim Weitertippen), H4, H5, H6 a und c (Werkzeuge und Screenshots) und H7 bleiben offen.

**Prüfungen:** Gezielt, Autor, Chromium und Playwright: `tsc --noEmit`, 187 Unit Tests, `vite build`, alle Browsertests (508 von 508), `validate_repository.py`, `task_board.py --check`, 356 Repository Tests und `git diff --check origin/main...HEAD`. Die vier neuen Tests (F1, F2 in zwei Fenstergrößen, H3) waren vor der Behebung rot und sind danach grün. Nicht gelaufen: die übrigen Browsertests und die Backend Suiten, die übernimmt die CI.

**Review:** Keine getrennte KI Prüfung angefordert (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197).

**Referenz:** PR aus Branch claude/project-thread-cgczv6; Folge zu TASK-187 bis TASK-190 und docs/REVIEW_UI_WELLE_4_CLAUDE.md.

## TASK-184 Kundenportal mit Gesprächsansicht und Statusband (Welle 3 Teil 4)

**Bezug:** REQ-PORTAL-001, REQ-UX-001; Befund B20 des Reviews; DEC-203. **Verantwortlich:** claude-20261225-uiwave2-01. **Abgeschlossen:** 2026-12-26.

**Umfang:**
1. Gespräch als Sprechblasen mit Absender und Zeit, Antwortfeld am Ende mit sichtbarer Dateiablage.
2. Statusband am Kopf der Anfrage (Eingegangen, In Bearbeitung, Erledigt); Filter in einer Zeile.

**Nicht Teil:** Neue Rechte oder Sichtbarkeiten; interne Angaben; eine Vertragsergänzung nur lesend, falls das Statusband sie braucht.

**Abnahmekriterien:** (als Vorschlag gestellt, mit dieser Abnahme bestätigt)
1. Das Portal zeigt keine Angabe, die es heute nicht zeigt, außer der Einordnung des sichtbaren Status in die drei Stufen.
2. Antworten und Anhängen verhalten sich wie bisher.

**Ergebnis:** Statusband Eingegangen, In Bearbeitung, Erledigt am Kopf der Anfrage aus der Kategorie des sichtbaren Status (ohne Leserecht auf den Status oder bei einem nicht mehr angebotenen Status fehlt es), Gespräch als Sprechblasen mit Absender und Zeit, Dateiablage zum Ziehen oder Auswählen bei Antwort und neuer Anfrage, Filter auf breiten Fenstern in einer Zeile, Portal bis 64 rem breit. Ohne Vertrag, Migration und Rechte.

**Prüfungen:** Browsertest `portal` (23 Fälle, einer neu), Typprüfung, Testdateien, Build.

**Grenzen:** Ein wieder geöffnetes Ticket erscheint je nach Status erneut als Eingegangen oder In Bearbeitung. Die Absender bleiben Support, Sie und Ihre Organisation; Namen zeigt das Portal weiterhin nicht. Die Browsertests laufen gegen das Modell im Speicher.

**Review:** Getrennte Claude Prüfung von TASK-180 bis TASK-185 (docs/REVIEW_UI_WELLE_2_3_CLAUDE.md, PR #457), Ergebnis „Nachbessern, klein“, Rechte und Servergrenzen ohne Befund. Hinweis H7 (Dateien während des Sendens) mit TASK-186 behoben. TASK-186 (PR #458) hatte keine eigene getrennte Prüfung.

**Abnahme:** Holger, 26. Dezember 2026, im Projektchat auf die Frage nach der Abnahme von TASK-180 bis TASK-184: „Ja 180 und 184“, gelesen als TASK-180 bis TASK-184. Der Merge des PR, der diesen Eintrag anlegt, bestätigt diese Lesart.

**Referenz:** PR #456, Commit 514248b; Folge TASK-186 (PR #458, Commit 25e95e4).

## TASK-183 Start als persönlicher Arbeitsplatz (Welle 3 Teil 3)

**Bezug:** REQ-UX-001; Befund B9 des Reviews; DEC-203. **Verantwortlich:** claude-20261225-uiwave2-01. **Abgeschlossen:** 2026-12-26.

**Umfang:**
1. Karten „Mir zugewiesen“, „Fristen in Gefahr“, „Zuletzt angesehen“, „Neue Kundenantworten“ und „Meine Woche“, jeweils nur mit dem, was die Person heute lesen darf.
2. Kurze Begrüßung; die Karte zum Unternehmensauftritt entfällt; das Anordnen der Karten bleibt.

**Nicht Teil:** Benachrichtigungen, serverseitig gespeicherte Vorlieben, neue Rechte; eine Vertragsergänzung nur lesend, falls die vorhandenen Endpunkte nicht reichen.

**Abnahmekriterien:** (als Vorschlag gestellt, mit dieser Abnahme bestätigt)
1. Jede Karte hat Lade, Leer und Fehlerzustand und zeigt ohne Recht nichts.
2. „Zuletzt angesehen“ liegt nur im Browser und enthält nach dem Abmelden nichts für die nächste Person.

**Ergebnis:** Startseite mit den Karten Mir zugewiesen, Fristen in Gefahr, Neue Kundenantworten, Zuletzt angesehen, Meine Woche und Meine Projekte; die Karten zur Suche und zum Auftritt entfallen. Dazu der lesende Endpunkt `GET /api/v1/tickets/work` (Vertrag ergänzt, ohne Migration und neue Rechte), weil kein vorhandener Endpunkt die eigenen offenen und die fristgefährdeten Tickets über alle Projekte liefert. „Zuletzt angesehen“ speichert im Browser nur Anmeldenamen, Projektkennung und Nummer, liest die Tickets mit den heutigen Rechten neu und wird beim Abmelden gelöscht.

**Prüfungen:** `SlaApiTest` (neuer Fall zu Rechten und Fristen), `TicketsContractTest`, `TicketsApiTest`, `ModuleStructureTest`, `SlaContractTest` gegen PostgreSQL 16; Browsertests `start` (neu), `design`, `app`, `components`, `ticket-page`; Typprüfung, Testdateien, Build.

**Grenzen:** Der neue Endpunkt liest je Projekt die Ticketliste und ist nicht mit dem Lastprofil T15 gemessen. Je Karte höchstens zehn Tickets (fünf Antworten und zuletzt angesehene), ohne Seite für alle eigenen Tickets über Projekte. Zuletzt angesehen gilt nur für diesen Browser; läuft eine Sitzung ohne Abmelden ab, bleiben die Kennungen gespeichert und werden nur derselben Anmeldung wieder gezeigt. Ein Projekt, in dem die Person Status oder Zuständigkeit nicht lesen darf, erscheint in den beiden Ticketkarten nicht. Die Browsertests laufen gegen das Modell im Speicher.

**Review:** Getrennte Claude Prüfung von TASK-180 bis TASK-185 (docs/REVIEW_UI_WELLE_2_3_CLAUDE.md, PR #457), Ergebnis „Nachbessern, klein“, Rechte und Servergrenzen ohne Befund. Die Hinweise H6 und H8 a mit TASK-186 behoben. TASK-186 (PR #458) hatte keine eigene getrennte Prüfung.

**Abnahme:** Holger, 26. Dezember 2026, im Projektchat auf die Frage nach der Abnahme von TASK-180 bis TASK-184: „Ja 180 und 184“, gelesen als TASK-180 bis TASK-184. Der Merge des PR, der diesen Eintrag anlegt, bestätigt diese Lesart.

**Referenz:** PR #455, Commit 63cfed0; Folge TASK-186 (PR #458, Commit 25e95e4).

## TASK-182 Neue Ticketseite (Welle 3 Teil 2)

**Bezug:** REQ-TKT-001, REQ-UX-001; Befunde B7 und B11 des Reviews; DEC-203. **Verantwortlich:** claude-20261225-uiwave2-01. **Abgeschlossen:** 2026-12-26.

**Umfang:**
1. Kopf mit Kennung, Titel, Status, Zuständigkeit, Priorität und Frist.
2. Hauptspalte mit Beschreibung und den Reitern „Aktivität“ (Kundengespräch und Historie), „Zeiten“ und „Anhänge“; Randspalte nur mit Eigenschaften.
3. Ungespeicherte Änderungen mit einer sichtbaren Leiste zum Speichern.

**Nicht Teil:** Interne Notizen oder Kommentare, neue Fachfunktionen, Vertrag, Migration, Rechte.

**Abnahmekriterien:** (als Vorschlag gestellt, mit dieser Abnahme bestätigt)
1. Alle heutigen Aktionen der Ticketseite sind weiter erreichbar und verhalten sich gleich, einschließlich Versionskonflikt und Feldrechten.
2. Auf dem Telefon stehen Gespräch und Beschreibung vor den Eigenschaften.

**Ergebnis:** Kopf mit Status, Zuständigkeit, Priorität und nächster Frist (dieselbe Regel wie in der Ticketliste); Hauptspalte mit Titel und Beschreibung und den Reitern Aktivität (KI Zusammenfassung, Kundengespräch, Historie), Zeiten und Anhänge; Randspalte mit Status, Zuständigkeit, Typ, eigenen Feldern, Priorität und Fristen, Kunde und Kontakt, Tags, Anforderungen und Git; Leiste mit den ungespeicherten Feldern, Speichern und Verwerfen mit Nachfrage. Speichern, Versionskonflikt, Feldrechte, KI Zusammenfassung und Antworten arbeiten wie bisher, ohne neuen Vertrag, Migration oder Rechte.

**Prüfungen:** (laut PR #453) Repositoryprüfungen und 356 Python Tests, Typprüfung, 187 Unit Tests und die Browsertests app, ai-assist, attachments, configuration, design, gitLinks, helpdesk, portal, requirementLinks, search-overview, sla, tags, ticket-page, time und ticket-list. In ai-assist schlug beim vollen Lauf ein Fall fehl, weil der Knopf zum Kunden umgezogen war; nach der Anpassung wurde nur dieser Fall erneut ausgeführt und war grün. Backendtests liefen nur in der CI.

**Grenzen:** Titel, Status und Zuständigkeit lassen sich nicht direkt im Kopf ändern, sondern in Inhalt und Eigenschaften. Git, Anhänge und Anforderungen sind nicht einklappbar (B7 nur teilweise). Die Reiter stehen nicht in der Adresse. Browsertests laufen gegen das Modell im Speicher, nicht gegen den echten Server.

**Review:** Getrennte Claude Prüfung von TASK-180 bis TASK-185 (docs/REVIEW_UI_WELLE_2_3_CLAUDE.md, PR #457), Ergebnis „Nachbessern, klein“, Rechte und Servergrenzen ohne Befund. Befund F2 (Speicherleiste verdeckt den Fokus) und die Hinweise H3 und H4 mit TASK-186 behoben; die volle Breite von Titel und Beschreibung kam mit TASK-185. TASK-186 (PR #458) hatte keine eigene getrennte Prüfung.

**Abnahme:** Holger, 26. Dezember 2026, im Projektchat auf die Frage nach der Abnahme von TASK-180 bis TASK-184: „Ja 180 und 184“, gelesen als TASK-180 bis TASK-184. Der Merge des PR, der diesen Eintrag anlegt, bestätigt diese Lesart.

**Referenz:** PR #453, Commit 8a075ef; Folge TASK-186 (PR #458, Commit 25e95e4).

## TASK-181 Ticketliste mit Filtern, Sortierung und Ansichten (Welle 3 Teil 1)

**Bezug:** REQ-TKT-004, REQ-UX-001, REQ-PERF-003; Befunde B8 und B10 des Reviews; DEC-203. **Verantwortlich:** claude-20261225-uiwave2-01. **Abgeschlossen:** 2026-12-26.

**Umfang:**
1. Werkzeugleiste mit Textsuche, Filtern für Status, Zuständigkeit (mit „Ich“), Typ, Priorität und Tags; Filter stehen in der Adresse.
2. Feste Ansichten „Alle“, „Meine offenen“ und „Überfällig“; Sortierung in den Spaltenköpfen; Spalten für Priorität, Tags und Frist; ganze Zeile als Verweis.
3. „Neues Ticket“ als Hauptaktion mit Dialog; die Mehrfachauswahl zeigt eine schmale Leiste statt eines großen Felds.
4. Lesende Erweiterung der Ticketliste im Vertrag um Filter, Sortierung und die neuen Spalten mit denselben Feldrechten wie heute; Migration nur, falls für die Laufzeit nötig.

**Nicht Teil:** Eigene gespeicherte Ansichten, Massenänderung von Status oder Zuständigkeit, neue Schreibwege, neue Rechte.

**Abnahmekriterien:** (als Vorschlag gestellt, mit dieser Abnahme bestätigt)
1. Filtern, Sortieren und Spalten zeigen nichts, was die Person heute nicht lesen darf, auch nicht durch Reihenfolge oder Trefferzahl; Tests decken verborgene Felder ab.
2. Filter und Sortierung wirken auf alle Tickets des Projekts, nicht nur auf die geladene Seite.
3. Die Liste bleibt mit dem Datenbestand der Referenzlast innerhalb der Antwortzeitziele.
4. Vertrag, erzeugte Typen, Testersatz und Server stimmen überein.

**Ergebnis:** `GET /projects/{projectId}/tickets` nimmt Filter für Status, offen oder erledigt, Typ, Zuständigkeit (mit „me“ und „none“), Priorität, Tags, Text und überschrittene Fristen an, sortiert nach Kennung, Titel, Status, Zuständigkeit, Typ, Priorität oder Frist und blättert mit `offset`; die Antwort trägt zusätzlich Priorität, Tags, nächste Frist und „überfällig“, je nach Leserecht. Priorität, Fristen und Tags kommen über zwei neue lesende Ports aus den Modulen SLA und Tags; keine Migration. Die Oberfläche (pages/TicketList.tsx) zeigt die Ansichten Alle, Meine offenen und Überfällige, die Filterleiste, sortierbare Spaltenköpfe, anklickbare Zeilen, „Neues Ticket“ als Dialog mit Nachfrage vor dem Verwerfen und eine schmale Auswahlleiste; der Zustand steht in der Adresse.

**Prüfungen:** Lokal mit PostgreSQL 16 und Java 21: TicketsApiTest, SlaApiTest, TagsApiTest, die Vertragstests und ModuleStructureTest grün; 187 Unit Tests, Typprüfung und die Browsertests ticket-list, app, design, tags-bulk und portal grün. Zeitmessung lokal mit einem Projekt mit 4501 Tickets und je 20 Aufrufen: p95 unter 90 ms für die gemessenen Sortierungen und Filter; die volle Referenzlast T15 wurde nicht gemessen.

**Grenzen und Auslegungen:** Die Oberfläche wählt je Filter einen Wert, der Server nimmt mehrere. Filter und Sortierungen ohne Leserecht bleiben wählbar; die Liste nennt dann den Grund und bietet „Filter zurücksetzen“. Die Textsuche der Liste sucht Teiltext in Titel und Beschreibung und die Kennung, sie ist nicht die Volltextsuche der Seite „Suche“. Tags und Änderungsdatum sind nicht sortierbar. Der Tagfilter ist eingeklappt und die Massenänderung öffnet sich erst mit „Tags ändern“. Die Projektseite mit Ticketliste nutzt die volle Breite.

**Review:** Getrennte Claude Prüfung von TASK-180 bis TASK-185 (docs/REVIEW_UI_WELLE_2_3_CLAUDE.md, PR #457), Ergebnis „Nachbessern, klein“, Rechte und Servergrenzen ohne Befund. Befund F1 (doppelte Zeilen beim Nachladen) und Hinweis H5 mit TASK-186 behoben. Hinweis H1 bleibt offen: Abnahmekriterium 3 ist nur mit 4501 Tickets in einem Projekt nachgewiesen, nicht mit der Referenzlast; bei rund 60 000 Tickets in einem Projekt lag die Sortierung nach Titel im Median bei etwa 500 ms. TASK-186 (PR #458) hatte keine eigene getrennte Prüfung.

**Abnahme:** Holger, 26. Dezember 2026, im Projektchat auf die Frage nach der Abnahme von TASK-180 bis TASK-184: „Ja 180 und 184“, gelesen als TASK-180 bis TASK-184. Der Merge des PR, der diesen Eintrag anlegt, bestätigt diese Lesart.

**Referenz:** PR #452, Commit 69102a8; Folge TASK-186 (PR #458, Commit 25e95e4).

## TASK-180 Gemeinsame Bausteine der Oberfläche (Welle 2)

**Bezug:** REQ-UX-001; Befunde B2, B3, B4, B8 und B23 des UI und UX Reviews vom 24. Dezember 2026; DEC-203. **Verantwortlich:** claude-20261225-uiwave2-01. **Abgeschlossen:** 2026-12-26.

**Umfang:**
1. Vier Stufen für Aktionen (primär höchstens einmal je Ansicht, sekundär, tertiär, destruktiv) und ein Menü für Zeilenaktionen, mit Tastatur bedienbar.
2. Ein eigener Bestätigungsdialog mit Titel, Folge und beschrifteten Knöpfen; er ersetzt die bestehenden Nachfragen der erprobten Seiten.
3. Eine Tabelle mit Sortierung im Browser und fester Kopfzeile, ein Seitenkopf mit Hauptaktion, Fehler am Feld mit Fokus.
4. Erprobung an den Seiten „Konten“ und „Erscheinungsbild“.

**Nicht Teil:** Andere Seiten, Navigation, Backend, Vertrag, Migration, Rechte, neue Nachfragen vor Aktionen, die heute ohne Nachfrage laufen, und die Kennzeichnung der Pflichtfelder.

**Abnahmekriterien:** (als Vorschlag gestellt, mit dieser Abnahme bestätigt)
1. Auf beiden Seiten gibt es höchstens eine primäre Aktion; jede Zeile der Kontenliste ist eine Zeile hoch, alle Zeilenaktionen sind über ein Menü mit vollem Namen für Screenreader erreichbar.
2. Menü und Dialog sind nur mit der Tastatur bedienbar, Escape bricht ab, der Fokus kehrt an den Auslöser zurück.
3. Die Kontenliste lässt sich nach Anmeldename, Anzeigename und Status sortieren, die Richtung ist für Screenreader erkennbar.
4. Jede Aktion der beiden Seiten tut dasselbe wie vorher; Browsertests halten das fest.

**Ergebnis:** Menü für Zeilenaktionen, Bestätigungsdialog, Dialog für ein neues Konto, sortierbare Tabelle mit fester Kopfzeile und die vier Stufen für Aktionen als gemeinsame Bausteine unter frontend/src/app (menu.tsx, dialog.tsx, sort.tsx) und in styles.css. Auf „Konten“ ist „Neues Konto anlegen“ die einzige Hauptaktion und öffnet einen Dialog, die Liste steht in einer Zeile je Konto mit Menü. Die Nachfragen zum Umstellen eines Verzeichniskontos, zu „Alles zurücksetzen“ und zur Mailvorlage sind Dialoge.

**Prüfungen:** Browsertests: tests/browser/components.test.mjs, accounts, ldap, app, portal und design lokal grün.

**Grenzen und Auslegungen:** Auf „Erscheinungsbild“ gibt es je Abschnitt eine Speichertaste; hervorgehoben ist nur, was gerade Änderungen hat, bei zwei geänderten Abschnitten also zwei. Die Tabelle der Portalkonten ist unverändert. Ein Abbrechen oder Escape im Dialog für ein neues Konto verwirft die Eingabe (vorher behielt der zugeklappte Bereich sie). Der Zusatz beim Verzeichniskonto steht jetzt in der Einleitung der Seite statt in jeder Zeile.

**Review:** Getrennte Claude Prüfung von TASK-180 bis TASK-185 (docs/REVIEW_UI_WELLE_2_3_CLAUDE.md, PR #457), Ergebnis „Nachbessern, klein“, Rechte und Servergrenzen ohne Befund. Hinweis H2 (mehrfaches Escape im Dialog) mit TASK-186 behoben. TASK-186 (PR #458) hatte keine eigene getrennte Prüfung.

**Abnahme:** Holger, 26. Dezember 2026, im Projektchat auf die Frage nach der Abnahme von TASK-180 bis TASK-184: „Ja 180 und 184“, gelesen als TASK-180 bis TASK-184. Der Merge des PR, der diesen Eintrag anlegt, bestätigt diese Lesart.

**Referenz:** PR #451, Commit f9e3a58; Folge TASK-186 (PR #458, Commit 25e95e4).

## TASK-186 Befunde der Prüfung von Welle 2 und 3: Doppelklick, Speicherleiste und Kleinigkeiten

**Bezug:** REQ-UX-001; DEC-197 (Schnellablauf); Befunde F1 und F2 und Hinweise H2 bis H7 und H8 a der Claude Prüfung von TASK-180 bis TASK-185 (docs/REVIEW_UI_WELLE_2_3_CLAUDE.md, PR #457), Holgers „Ja“ vom 26. Dezember 2026. **Verantwortlich:** claude-20261226-uifix-01. **Abgeschlossen:** 2026-12-26.

**Abnahmekriterien:** (1) F1: „Weitere Tickets laden“ lässt sich nicht doppelt auslösen, und kein Ticket erscheint zweimal in der Liste; (2) H5: scheitert das Nachladen, steht eine Meldung unter der Liste statt Stille; (3) F2: auf der Ticketseite verdeckt die feste Speicherleiste keinen Fokus, auch nicht auf dem Telefon bei 360 × 640 Pixeln; (4) H4: ein leerer Titel wird am Feld gemeldet und der Fokus steht dort; (5) H3: die Erfolgsmeldung nach dem Speichern liegt im sichtbaren Bereich; (6) H2: mehrfaches Escape lässt Dialog und Anzeige nicht auseinanderlaufen; (7) H6: nach Ende der Sitzung sind die zuletzt geöffneten Tickets gelöscht; (8) H7: im Portal lassen sich während des Sendens keine Dateien mehr hinzufügen oder entfernen; (9) H8 a: die Startseite zeigt statt „KEY-12“ ein „#12“, solange der Projektschlüssel unbekannt ist; (10) jeder neue Test ist auf main rot.

**Umfang:** `frontend/src/pages/TicketList.tsx`, `TicketPage.tsx`, `PortalPage.tsx`, `StartPage.tsx`, `frontend/src/app/dialog.tsx`, `session.tsx`, `frontend/src/styles.css` (Bildlauf Abstand unter der Speicherleiste aus ihrer gemessenen Höhe), `i18n` de und en (ein neuer Text), vier Browsertests (`ticket-list`, `ticket-page`, `start`, `portal`). Ohne Vertrag, Migration, Server und Rechte.

**Ergebnis:** Die Liste lädt jede Seite einmal und zeigt jedes Ticket einmal; ein Fehler beim Nachladen wird gemeldet. Der Dialog hört auf Escape selbst und kann nicht mehr nativ schließen, ohne dass React es merkt. Die Speicherleiste legt über den Bildlaufabstand fest, dass fokussierte Felder darüber landen; die Erfolgsmeldung wird in den sichtbaren Bereich gerollt.

**Grenzen:** Hinweis H1 (Antwortzeit der Liste bei rund 60 000 Tickets in einem Projekt, Sortierung nach Titel im Median etwa 500 ms) ist nicht Teil dieses Eintrags und wird erst am Referenzbestand (rund 3 750 Tickets je Projekt) bewertet. Hinweise H8 b bis e (Browseruhr bei der Überfälligkeit, Sichtbarkeit des Tagfilters, Rückfrage beim Verwerfen im Kontodialog, feste Wartezeiten in Tests) bleiben offen.

**Prüfungen:** Gezielt, Autor, Chromium und Playwright: `ticket-list`, `ticket-page`, `start`, `portal`, `components`, `accounts`, `ldap`, `app`, `design`, `attachments`, `helpdesk`, `time`, `ai-assist`, `tags-bulk` (296 von 296); die fünf neuen Tests sind mit den alten Quelldateien rot und danach grün; `tsc --noEmit`; 187 Unit Tests; `vite build`. Nicht gelaufen: übrige Browsertests und Backend Suiten, die übernimmt die CI.

**Review:** Keine getrennte KI Prüfung angefordert (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197).

**Referenz:** PR aus Branch claude/project-thread-dzc2p5; Folge zu TASK-180 bis TASK-185 und docs/REVIEW_UI_WELLE_2_3_CLAUDE.md.

## TASK-185 Ticketseite: Titel und Beschreibung über die volle Breite

**Bezug:** REQ-UX-001; DEC-197 (Schnellablauf); Kommentar von Holger zur neuen Ticketseite (TASK-182) vom 25. Dezember 2026. **Verantwortlich:** claude-20261225-uiwave2-01. **Abgeschlossen:** 2026-12-25.

**Abnahmekriterien:** (1) Titel und Beschreibung nehmen auf der Ticketseite die ganze Breite des Arbeitsbereichs ein, Reiter und Eigenschaften stehen darunter wie bisher nebeneinander; (2) das Beschreibungsfeld wächst mit seinem Text bis 70 Prozent der Fensterhöhe; (3) auf dem Telefon bleibt die Reihenfolge Beschreibung, Gespräch, Eigenschaften; (4) ein Test hält Breite und Wachsen fest und ist auf main rot.

**Umfang:** `frontend/src/pages/TicketPage.tsx` (der Kasten „Inhalt“ steht über beiden Spalten), `frontend/src/styles.css` (volle Breite, `field-sizing: content`), Browsertest `ticket-page` (ein neuer Test). Ohne Vertrag, Migration und Rechte.

**Ergebnis:** Auf einem 1280 Pixel breiten Fenster wächst der Kasten „Inhalt“ von 569 auf 944 Pixel, und lange Beschreibungen sind ohne Scrollen im Feld lesbar.

**Grenzen:** Browser ohne `field-sizing` (derzeit vor allem ältere Fassungen) zeigen das Feld mit mindestens 10 rem Höhe und lassen es von Hand vergrößern. Das Kundengespräch bleibt in der linken Spalte.

**Prüfungen:** Gezielt, Autor, Chromium und Playwright: `ticket-page`, `helpdesk`, `attachments`, `time`, `sla`, `requirementLinks`, `gitLinks`; der neue Test ist mit den alten Quelldateien rot (569 von 944 Pixel) und danach grün; `tsc --noEmit`; Testdateien `tests/*.test.ts`; `vite build`. Nicht gelaufen: übrige Browsertests und Backend Suiten, die übernimmt die CI.

**Review:** Keine getrennte KI Prüfung angefordert (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197).

**Referenz:** PR aus Branch claude/project-thread-cgczv6; Folge zu TASK-182.

## TASK-179 Fehler am Feld beim Anlegen eines Tickets

**Bezug:** REQ-UX-001; DEC-197 (Schnellablauf); Befund B4 des UI und UX Reviews vom 24. Dezember 2026 (Welle 1). **Verantwortlich:** claude-20261224-uxreview-01. **Abgeschlossen:** 2026-12-24.

**Abnahmekriterien:** (1) Ein leerer Titel im Formular „Neues Ticket“ wird am Feld gemeldet: das Feld ist als ungültig markiert, die Meldung steht unter dem Feld und ist mit ihm verbunden (`aria-invalid`, `aria-describedby`), der Fokus liegt auf dem Feld; (2) die Meldung verschwindet, sobald man tippt; (3) es wird nichts angelegt; (4) ein Test hält das fest und ist auf main rot.

**Umfang:** `frontend/src/app/ui.tsx` (`TextField` nimmt optional eine `inputRef` für einzeilige Felder an), `frontend/src/pages/ProjectPage.tsx` (eigener Fehlerzustand des Titels, Fokus beim Ablehnen, Löschen beim Tippen), Browsertest `app` (ein neuer Test). Der Wortlaut „Bitte einen Titel eingeben.“ bleibt, Fehler des Servers stehen weiter am Ende des Formulars. Grenze: Die gleiche Behandlung für die Titel der Anforderungen, Wikiseiten und Portal Anfragen ist nicht Teil dieses Eintrags.

**Ergebnis:** Statt einer Meldung am Knopf, die kein Feld benennt, führt der Fokus jetzt zum Titel, und Bildschirmleser lesen die Meldung beim Feld vor.

**Prüfungen:** Gezielt, Autor, Chromium und Playwright: die ganze Datei `app` (36 von 36); der neue Test ist mit den alten Quelldateien rot und danach grün; `tsc --noEmit`; `vite build`. Nicht gelaufen: übrige Browsertests und Backend Suiten, die übernimmt die CI.

**Review:** Keine getrennte KI Prüfung angefordert (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197).

**Referenz:** PR #449; Review Dokument „UI und UX Review Task Manager“ (Befund B4).

## TASK-178 Kundenportal: Seitenbreite, Antwortformular, Dateiauswahl und Verlauf

**Bezug:** REQ-UX-001; DEC-197 (Schnellablauf); Befund B20 des UI und UX Reviews vom 24. Dezember 2026 (Welle 1). **Verantwortlich:** claude-20261224-uxreview-01. **Abgeschlossen:** 2026-12-24.

**Abnahmekriterien:** (1) Das Portal nutzt die Fensterbreite bis 60 rem statt einer 30 rem Spalte; (2) die Überschrift „Antworten“ steht über dem Nachrichtenfeld, das Feld ist so breit wie das Formular; (3) die Dateiauswahl ist wie ein Knopf der Anwendung gestaltet; (4) im Verlauf sind Einträge des Supports und eigene Einträge unterscheidbar; (5) Titel der Anfragen in der Liste sind linksbündig; (6) ein Test hält Breite, Überschrift über dem Feld und die Unterscheidung der Einträge fest und ist auf main rot.

**Umfang:** `frontend/src/styles.css` (die Regel für schmale Anmeldeseiten gilt nicht mehr für das Portal, das ebenfalls die Klasse `gate` trägt; Regeln für gestapelte Formulare, `input[type=file]` und den Verlauf; `.link-button` linksbündig), `frontend/src/pages/PortalPage.tsx` (Klassen `search-form` am Filter, `stacked` am Antwortformular, `entry-own` an eigenen Einträgen), Browsertest `portal` (ein neuer Test). Kein neuer Text, keine Änderung an Schnittstelle, Rechten oder Daten.

**Ergebnis:** Gegen die laufende Anwendung mit Demodaten gemessen und angesehen: Liste und Anfrage nutzen jetzt die Breite (vorher 480 Pixel Hauptspalte bei 1280 Pixel Fenster), die Filter stehen in einer Zeile, der Verlauf zeigt Support mit Akzentlinie und eigene Nachrichten eingerückt auf Akzentgrund.

**Prüfungen:** Gezielt, Autor, Chromium und Playwright: die ganze Datei `portal` (22 von 22); der neue Test ist mit dem alten `PortalPage.tsx` und `styles.css` rot („was 480px“) und danach grün; `vite build`; Sichtprüfung der Seiten bei 1280 und 390 Pixel Breite. Nicht gelaufen: übrige Browsertests und Backend Suiten, die übernimmt die CI.

**Review:** Keine getrennte KI Prüfung angefordert (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197).

**Referenz:** PR #448; Review Dokument „UI und UX Review Task Manager“ (Befund B20).

## TASK-177 Board Vorschau aus der Navigation nehmen, Zielgrößen und Kontrast beheben

**Bezug:** REQ-UX-001; DEC-197 (Schnellablauf); Befunde B13 und B23 des UI und UX Reviews vom 24. Dezember 2026 (Welle 1), Holgers Entscheidung „Board ausblenden“ („ja genau“) vom selben Tag. **Verantwortlich:** claude-20261224-uxreview-01. **Abgeschlossen:** 2026-12-24.

**Abnahmekriterien:** (1) Die Navigation bietet das Board nicht mehr an, die Vorschau bleibt unter `#/board` erreichbar und eine gespeicherte Reihenfolge mit „Board“ wird ohne Fehler übernommen; (2) Links in Listen, Tabellen und der Brotkrume sowie die Textknöpfe sind mindestens 24 Pixel hoch (WCAG 2.5.8); (3) der Zustand „In Ordnung“ der Betriebsseite hat mindestens 4,5 zu 1 Kontrast; (4) ein Test hält die Zielgröße ein und ist auf main rot.

**Umfang:** `frontend/src/app/App.tsx` (Liste der Hauptseiten ohne `board`), `frontend/src/styles.css` (Mindesthöhe 1,5 rem für Links in `li`, `td` und `p.hint` als einziges Kind sowie in der Brotkrume und für `.link-button`; Farbe `--ok` im hellen Aussehen von `#1f9d55` auf `#177a40`), Browsertests `design` (Reihenfolge der Navigation ohne Board, neuer Test „nicht in der Navigation, aber unter der Adresse erreichbar“) und `app` (neuer Test der Zielgrößen), `frontend/README.md`. Das Board selbst, seine Route und sein Test bleiben.

**Ergebnis:** Die Messung gegen die laufende Anwendung mit Demodaten (Desktop und Telefon, alle 24 geprüften Seiten) fand vorher Ziele unter 24 Pixel auf Start, Zeiten, Wiki, Anforderungen, Projekt und Ticket sowie fünf Textstellen mit 3,5 zu 1 auf der Betriebsseite; nachher keines mehr. Die Zielgrößen gelten für Links, die allein in einer Zeile stehen; Links mitten in einem Satz bleiben unverändert (Ausnahme der Norm).

**Prüfungen:** Gezielt, Autor, Chromium und Playwright: `design` (70 von 70), `app` (35 von 35); der neue Test der Zielgrößen ist mit dem alten `styles.css` rot (Fall `#/start`, „PLAT · Plattform“) und danach grün; `vite build`; Messung der Seiten gegen die laufende Anwendung vor und nach der Änderung. Nicht gelaufen: übrige Browsertests und Backend Suiten, die übernimmt die CI. Grenze: Die Mindesthöhe gilt nicht für jeden denkbaren Link, nur für die genannten Muster; neue Muster brauchen eine eigene Regel.

**Review:** Keine getrennte KI Prüfung angefordert (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197).

**Referenz:** PR #447; Review Dokument „UI und UX Review Task Manager“ (Befunde B13, B23).

## TASK-176 Einheitliche Anrede mit Sie in allen deutschen Texten der Oberfläche

**Bezug:** REQ-UX-001; DEC-197 (Schnellablauf); Befund B5 des UI und UX Reviews vom 24. Dezember 2026 (Welle 1), Holgers Entscheidung „einheitlich Sie“ vom selben Tag. **Verantwortlich:** claude-20261224-uxreview-01. **Abgeschlossen:** 2026-12-24.

**Abnahmekriterien:** (1) Kein deutscher Text der Oberfläche spricht die Person mit Du an, weder mit Pronomen noch mit Befehlsformen; (2) die Texte behalten ihre Bedeutung und ihre Platzhalter; (3) ein Test hält die Regel dauerhaft ein und ist auf main rot; (4) die Browsertests, die einen geänderten Text erwarten, sind angepasst und grün.

**Umfang:** 53 Texte in `frontend/src/i18n/de.ts` (Zeiten, Wiki, Anforderungen, Git, KI und KI Unterstützung); gleiche Wörter in den erwartenden Browsertests (`time`, `git`, `gitLinks`, `requirementLinks`, `requirements`, `ai`, `ai-assist`). Eine Wortlaut Korrektur nebenbei: „Es gibt es nicht“ in `git.reason.object_not_found` heißt jetzt „Es existiert nicht“. Nicht geändert: die englischen Texte, die Anweisungen an das Modell im Backend (`BuiltinSkills`, `AiFrame`, kein Text der Oberfläche) und der erzeugte Typ `git.d.ts`.

**Ergebnis:** Alle Stellen mit Du Formen wurden durch Suche nach den Pronomen und nach den Befehlsformen gefunden (53 Texte, vorher etwa 45 Zeilen mit Pronomen plus die Befehlsformen „Wähle“, „Prüfe“, „Verbinde“, „Lege“ und „speichere“). Der neue Test `German texts address the reader formally with Sie` prüft jeden deutschen Text gegen die Pronomen und die Liste der Befehlsformen; „ihr“ bleibt erlaubt, weil es auch das Possessivpronomen der dritten Person ist.

**Prüfungen:** Gezielt, Autor: `node --test tests/i18n.test.ts` (12 von 12; der neue Test ist mit dem alten `de.ts` rot, Fall `time.noProjects`), `tsc --noEmit`, `vite build`, danach die Browsertests `time` (7), `git` (3), `gitLinks` (6), `requirementLinks` (4), `requirements` (24), `ai` (9) und `ai-assist` (65), alle grün (Chromium, Playwright). Nicht gelaufen: die übrigen Browsertests und die Backend Suiten, die übernimmt die CI. Grenze: Der Test erkennt die Befehlsformen nur aus der Liste; ein neues Verb in der Du Form würde er nicht finden.

**Review:** Keine getrennte KI Prüfung angefordert (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197).

**Referenz:** PR #446; Review Dokument „UI und UX Review Task Manager“ (Befund B5).

## TASK-175 Log Einstellungen nach Kommandotests wiederherstellen

**Bezug:** REQ-DEV-004; DEC-197. **Verantwortlich:** claude-20261223-busyfix-02. **Abgeschlossen:** 2026-12-24.

**Abnahmekriterien:** Tests, die ein Kommando der Anwendung in der Test JVM ausführen, lassen die gemeinsame Log Einstellung so zurück, wie sie sie vorgefunden haben; Tests, die eine Log Zeile prüfen, sind von der Reihenfolge der Testklassen unabhängig; ein Test ist ohne die Änderung rot.

**Ergebnis:** Ursache der zweimal roten Prüfung `backend` auf PR #444: `DiagnosticsCommandTest` führt das Kommando mit `logging.console.enabled=false` aus, Spring Boot behält das als Systemeigenschaft `CONSOLE_LOG_THRESHOLD=OFF`, danach schreibt die Test JVM nichts mehr auf die Konsole. Lief diese Klasse früher als `IdentityBusyApiTest` oder `IdentityBusyTransactionTest`, fanden drei Fälle ihre Log Zeile nicht. Prüfungen, dass ein Geheimnis im Log fehlt, konnten dann auch ohne Aussage grün sein. Die Test Erweiterung `RestoresLogging` stellt Konsole und Level nach jedem Test wieder her und steht an allen sieben Testklassen, die ein Kommando ausführen; die Kommandos setzen außerdem das Level der ganzen JVM auf WARN, auch das wird zurückgesetzt. Ein Wächtertest verlangt die Erweiterung für jede solche Klasse. Nur Testcode, kein Produktverhalten.

**Prüfungen:** Autor, gezielt, PostgreSQL 16.16, Reihenfolge alphabetisch (Kommandoklassen zuerst): die sieben Kommandoklassen, `RestoresLoggingTest`, `IdentityBusyApiTest` und `IdentityBusyTransactionTest`. Mit abgeschalteter Wiederherstellung sind `RestoresLoggingTest` (Konsole wieder an) und `IdentityBusyTransactionTest` rot. Nicht gelaufen: ganze Suiten, die übernimmt die CI.

**Review:** Keine getrennte KI Prüfung angefordert (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197). Den Vorschlag hat Holger beim Anlegen noch nicht selbst beantwortet; die Koordination hat die Korrektur veranlasst. Will er sie nicht, wird ihr Commit aus diesem PR zurückgenommen.

**Referenz:** PR #444, gemeinsam mit der Abnahme von TASK-170, TASK-172 und TASK-173; Befund aus der Prüfung `backend` dieses PR.

## TASK-174 Prüfung auf wiederholbare Datenbankfehler in allen Modulen vereinheitlichen und gegen fehlenden SQLSTATE absichern

**Bezug:** REQ-OPS-004; DEC-197 (Schnellablauf); Hinweis H4 der Codex Prüfung von TASK-170 (docs/REVIEW_TASK-170_CODEX_PR-436.md), bestätigt im Bericht zu TASK-173. **Verantwortlich:** claude-20261224-retryfix-01. **Abgeschlossen:** 2026-12-24.

**Abnahmekriterien:** (1) Kein Controller und keine Hilfsklasse der Module wirft bei einem Datenbankfehler ohne SQLSTATE (`SQLException.getSQLState()` ist `null`) eine `NullPointerException` aus der Prüfung, die den ursprünglichen Fehler ersetzt. (2) Die ganze Klasse ist gefunden und geschlossen, nicht nur die zwei genannten Beispiele: alle Kopien der Prüfung. (3) Die Antworten 503 bei Sperrfehlern (55P03, 40P01, 40001) bleiben unverändert. (4) Kein Vertrag, keine Migration, keine Rechteänderung.

**Umfang:** Neue Klasse `taskmanager.platform.RetryableFailures` mit der einen Entscheidung `isRetryable(Throwable)`; die 17 Kopien der Prüfung (16 mit dem Fehler: `TicketController`, `ProjectController`, `TagController`, `TagBulk`, `PermissionsController`, `PortalAccountsController`, `AttachmentController`, `SearchController` und die Anfrageklassen von AI, Assist, Git, Helpdesk, Anforderungen, SLA, Zeit und Wiki; die 17. im Identitätsmodul war schon sicher) rufen sie auf. Dazu vier Testklassen.

**Ergebnis:** Gefunden wurden alle Stellen, die einen SQLSTATE lesen, durch Suche nach `getSQLState`, `RETRYABLE_STATES`, den drei Codes und `PessimisticLockingFailureException` im ganzen Quellbaum (nicht nur die zwölf Controller des Berichts: es sind 16 fehlerhafte Kopien, darunter `TagBulk` und die Anfrageklassen). Die gemeinsame Klasse sucht in der ganzen Ursachenkette, ist für `null` sicher und beendet die Suche bei einer Kette, die zu einer früheren Ursache zurückführt (vorher nur bei Selbstbezug). Das Verhalten für die drei Sperrzustände ist gleich geblieben.

**Prüfungen:** Rot auf main, grün danach (gezielt, `./mvnw -Djava.version=21`, JDK 21, ohne Datenbank): `TicketControllerRetryingTest` und `ProjectControllerRetryingTest` (Fehler ohne SQLSTATE wird unverändert weitergegeben; auf main `NullPointerException` aus `Set.contains(null)`; der Fall „503 bei 55P03“ war auf main schon grün), `RetryableFailuresUsageTest` (nur die gemeinsame Klasse liest einen SQLSTATE oder nennt die Sperrcodes; auf main 16 Fundstellen und 0 Aufrufer, danach keine und 17), `RetryableFailuresTest` (neu, alle drei Codes in jeder Verpackung, Zustände ohne Wert in jeder Tiefe, leere und abweichende Schreibweisen, Zyklen, Kette von 5000 Gliedern), `BusyResponsesTest` (unverändert grün) und `ModuleStructureTest` (Modulgrenzen). 18 Tests grün. Nicht ausgeführt: die übrigen Backend Tests, die Integrationstests mit Datenbank und die anderen Controller auf dem HTTP Weg. Für die übrigen 14 Stellen belegt der Nachweis, dass sie nur noch die gemeinsame Klasse aufrufen, nicht ihr Verhalten über HTTP. Das läuft in der CI.

**Einordnung als Schnellablauf:** Die Änderung berührt 16 Dateien in vielen Modulen, darunter Dateien und KI, aber nur an einer Stelle jeder Datei (der Prüfung, ob ein Fehler wiederholbar ist); sie ändert weder Rechte noch Sitzungen noch Verträge. Wer das für zu groß hält, kann sie ablehnen.

**Review:** Keine getrennte KI Prüfung beauftragt (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197); der Auftrag stammt aus seinem „Ja zum Folgeauftrag“ im Projektgespräch am 2026-12-24.

**Referenz:** Dieser PR als einziger PR.
## TASK-173 Befunde der Codex Prüfung von TASK-172 beheben

**Bezug:** REQ-AUTH-001, REQ-OPS-004; DEC-202, DEC-201; docs/REVIEW_TASK-172_PR-439.md (Codex, F1 bis F3, H1 bis H4). **Verantwortlich:** claude-20261223-busyfix-02. **Abgeschlossen:** 2026-12-24.

**Abnahmekriterien:**
1. Nach dem Sperren der alten Sitzung wartet die Anmeldung auf keine Zeile mehr; kein Sammelwiderruf, keine Verwaltungsaktion und kein Passwortwechsel bildet mit ihr einen Sperrkreis; die Sonde dazu ist ein Test.
2. Ein Fehler nach den ersten erfolgreichen Writes rollt Verbrauch, Konto, Audit und Sitzung zurück, lokal und bei der ersten Verzeichnisanmeldung; der zweite Versuch der Verzeichnisanmeldung hat einen HTTP Nachweis.
3. Der Fortbestand einer alten Sitzung ist in Umfang, Vertrag und README genau und einheitlich beschrieben.
4. Wegetabelle, Texte und Tests stimmen mit dem Code überein; gezielte Tests laufen, die übrigen Prüfungen übernimmt die CI.

**Befund:** (F1) Die Anmeldung hält die frei vorgefundene alte Sitzung bis zum Commit und löscht danach mit `purgeOld` abgelaufene Sitzungen; ein gleichzeitiger Sammelwiderruf (Passwortwechsel, Deaktivieren, Zurücksetzen, Konvertieren, Notreset) kann eine solche Zeile halten und auf die alte Sitzung warten: ein weiterer Sperrkreis. (F2) Die neue Grenze, dass eine übersprungene alte Sitzung bis zu ihrem Ablauf gültig bleiben kann, steht noch im Widerspruch zum Umfang 2 und zur Abnahme von TASK-172 und braucht eine ausdrückliche Fassung. (F3) Mehrere Nachweise waren auf main schon grün; es fehlen ein Fehler nach den ersten erfolgreichen Writes (lokal mit Einmalpasswort und bei der ersten Verzeichnisanmeldung samt Konto und Audit), der zweite Versuch der Verzeichnisanmeldung als HTTP Test und ein Test, der den Rollback eines schon eingefügten Kontos belegt. Hinweise: H1 Wegetabelle ergänzen (Sammelwiderrufe, Kontoanlage, Betriebswege, genaue Verweise), H2 Aussagen zum Zustand nach 503 und zur Diagnose, H3 festere Tests (konkreter Wartender, Commit vor Freigabe, getrennte Clients, vorbereitete Clients mit gemeinsamer Startfreigabe, Statistik und Verklemmungszähler), H4 Texte in Vertrag, README, Javadoc und Controller Kommentar (Reichweite der Sitzungssuche, Halter der Zeile, Wartezeit des Nachlaufs).

**Umfang:**
1. Rote Tests zuerst, jeweils auf main rot: F1 (Sammelwiderruf einer abgelaufenen, noch nicht widerrufenen Sitzung von A gehalten, der wartet auf die alte Sitzung S, die Anmeldung in B über S wartet beim Löschen auf diese Zeile; feste Warteschlange, kein Kreis, kein 503), F3 (Fehler nach den ersten erfolgreichen Writes, lokal mit Einmalpasswort und bei der ersten Verzeichnisanmeldung: Rollback von Verbrauch, Konto, Audit und Sitzung; zweiter Versuch der Verzeichnisanmeldung über HTTP mit kontrolliertem Dienst Doppel, das beide Fehler nacheinander auslöst).
2. F1 ganz schließen: Nach dem Sperren der alten Sitzung wartet die Anmeldung auf keine weitere Zeile; das Löschen abgelaufener Sitzungen läuft ohne Warten (`skip locked`) und vor dem Sperren der alten Sitzung; die Sperrfolge aller Schreibschritte der Anmeldung ist aufgezählt und geprüft, auch gegen die Sammelwiderrufe aller Wege.
3. F2: Die Grenze der verbleibenden alten Sitzung wird in Umfang, Abnahme, Vertrag und README ausdrücklich so gefasst, dass der Fortbestand eines zuvor gültigen Tokens nur bei einer zum Zeitpunkt der Anmeldung gehaltenen Zeile und dem Scheitern des Nachlaufs möglich ist; dem Fall, in dem der Nachlauf auch an anderen Datenzugriffsfehlern scheitert, und der Wartezeit des Nachlaufs bis zur Sperrfrist sind Text und Test gewidmet. Die Entscheidung, den Fortbestand zuzulassen, trifft Holger mit der Abnahme.
4. F3 und H1 bis H4: Wegetabelle ergänzt und berichtigt, Aussagen zum Zustand nach 503 und zur Diagnose bei verschlucktem Fehler (Logzeile mit Klasse), Tests mit festem Warter und Commit vor der Freigabe, getrennten Clients und gemeinsamer Startfreigabe, Wartezeit der Statistik bis zum Fortschritt des Zählers statt fester Pause, Texte in Vertrag (Reichweite der Sitzungssuche „bei vorhandenem Sitzungscookie, vor dem Dispatcher unter /api“, Halter der Zeile), README, Javadoc und Kommentar des Controllers.
5. Eigene Gegenprüfung mit Weg für Weg Tabelle und Sperrfolge aller Schreibschritte, getrennte Claude Prüfung vor dem Ergebnis PR.

**Nicht Teil:** Migration, Änderung der Sperrfrist oder der Sperrfolge der Rechteprüfung, andere Module, serverseitige Wiederholung, neues Anmeldeverhalten. Hinweis H4 des Codex Berichts zu TASK-170 (`retryable()` anderer Module bei SQLSTATE `null`) ist weiter nicht Teil.

**Ergebnis:** Die Bereinigung abgelaufener Sitzungen (`purgeOld`) überspringt Zeilen, die eine andere Transaktion hält (`skip locked`), und läuft vorsorglich vor der alten Sitzung; ab dem Sperren der alten Sitzung wartet die Anmeldung auf keine Zeile mehr (F1). Der Kreis war am echten Code belegt (`deadlock detected` zwischen `delete from identity_session` und dem Sammelwiderruf, Test mit fester Warteschlange auf main rot). Die Grenze der alten Sitzung (Zeile gehalten und Nachlauf gescheitert: gültig bis zu ihrem eigenen Ende, Beginn plus feste Dauer höchstens) ist in Vertrag, README, Javadoc und Kommentar einheitlich gefasst; Holger hat sie am 23. Dezember 2026 im Thread bestätigt (F2). F3: Fehler nach den ersten Writes lokal (Einmalpasswort) und bei der ersten Verzeichnisanmeldung (Konto, Audit), zweiter Versuch der Verzeichnisanmeldung über HTTP mit skriptbarem Testersatz des Kontospeichers (drei Ausgänge), Nachlauf bei Fehlern ohne Sperrfehler, beim Festschreiben und bei nicht öffenbarer Transaktion, zweiter Versuch über gehaltene alte Sitzung. Rot auf main sind nur die zwei Tests von F1; alle anderen waren auf main grün und sind Nachweise, deren Wirksamkeit je durch eine Mutation gezeigt ist. H1 bis H4 des Codex Berichts: Wegetabelle und Sperrfolge, Aussagen zum Zustand nach 503, festere Tests (konkrete Wartende, Commit vor Freigabe, getrennte Clients, gemeinsame Startfreigabe), Texte. Benannte Abweichung: Die Statistik des Verklemmungszählers wartet mit einer festen Pause von 2,5 Sekunden statt bis zum Fortschritt des Zählers (kein Signal dafür; zweite Linie hinter den Statusprüfungen). Eigene Gegenprüfung: docs/REVIEW_TASK-173_SELF.md. Getrennte Claude Prüfung: docs/REVIEW_TASK-173_CLAUDE.md (nachbessern, klein: F1, H1 bis H5 behoben). Keine Migration.

**Prüfungen:** Autor, gezielt: `IdentityBusyApiTest` (29), `IdentityBusyConcurrencyTest` (3), `IdentityBusyTransactionTest` (1), `LdapLoginTest` (37), `IdentityContractTest`, `SessionServiceRaceTest`, `BusyResponsesTest`, `IdentityApiTest`, `IdentityHardeningTest`, Typprüfung des Frontends und die Repository Prüfungen. Alle sechs Prüfungen (repository-checks, backend, frontend, image, qualification, gitlab) auf dem Kopf des Ergebnis PR #442 (3141450) grün. Die Schlussprüfung hat die Tests mit PostgreSQL 16 selbst ausgeführt, nicht mit der gepinnten Version 18.6.

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-173_SELF.md, getrennte Claude Prüfung vor dem Ergebnis PR (docs/REVIEW_TASK-173_CLAUDE.md, Befunde behoben). [Schlussprüfung der ganzen Kette](docs/REVIEW_TASK-173_PR-442.md) durch eine getrennte Claude Sitzung (PR #443): annehmen. Claude Prüfungen sind keine unabhängige Prüfung im Sinn von DEC-040.

**Abnahme:** Holger, 2026-12-24, im Projektgespräch mit „Nehme zusammen ab“ als Antwort auf die Frage, ob er TASK-170, TASK-172 und TASK-173 zusammen abnimmt und die feste Pause von 2,5 Sekunden in einem Test als benannte Abweichung akzeptiert; bestätigt durch Merge dieses PR.

**Offen und Folgeaufgaben:** Benannte und von Holger akzeptierte Abweichung: ein Test wartet fest 2,5 Sekunden vor dem Lesen des Verklemmungszählers. Die Grenze der alten Sitzung (Zeile bei der Anmeldung gehalten und Nachlauf gescheitert: gültig bis zu ihrem eigenen Ende) hat Holger zuvor am 23. Dezember 2026 mit „F2 ist OK so wie beschrieben“ bestätigt. Die Hinweise H1 bis H6 der Schlussprüfung (Vorbedingung und Zeitfenster zweier Tests, Formulierungen in Vertrag und Texten, Grenzen der Nachweise) sind nicht beauftragt. H7 (zwölf Controller anderer Module mit `NullPointerException` bei SQLSTATE `null`) wird als eigene Aufgabe bearbeitet und ist nicht Teil dieser Abnahme.

**Referenz:** Reservierung #440 (1c2a27f), Ergebnis #442 (a1ed441), Schlussprüfung #443; DEC-202.

## TASK-172 Befunde der Prüfungen von TASK-170 beheben

**Bezug:** REQ-AUTH-001, REQ-OPS-004; DEC-201, DEC-200; docs/REVIEW_TASK-170_CODEX_PR-436.md (Codex, F1 bis F4, H1 bis H4) und docs/REVIEW_TASK-170_PR-436.md (Claude, F1, F2, H1 bis H4, PR #437). **Verantwortlich:** claude-20261223-busyfix-01. **Abgeschlossen:** 2026-12-24.

**Abnahmekriterien:**
1. Eine Anmeldung, die eine Sperre nicht rechtzeitig bekommt, endet nie mit 500 und hinterlässt nie ein verbrauchtes Einmalpasswort, eine festgeschriebene unzugestellte Sitzung oder eine halb beendete alte Sitzung; die unveränderte Wiederholung gelingt, sobald die Sperre frei ist, auch beim Wechsel auf ein Konto mit Einmalpasswort.
2. Jeder HTTP Weg der Klasse nach TASK-170 und nach beiden Berichten hat einen Test, der auf main rot war; die Tabelle der Wege stimmt mit dem Code überein.
3. Die gelungene Anmeldung und der Passwortwechsel bleiben nach einem Fehler der Zählerbereinigung bei 200, auch bei einem Transaktionsfehler.
4. Vertrag, erzeugte Typen, README, Meldung und Testersatz stimmen mit dem Verhalten überein; gezielte Tests laufen, die übrigen Prüfungen übernimmt die CI.

**Befund:** Die Behebung der Hauptklasse trägt, aber: (F1, beide Berichte) Beim Ersetzen einer Sitzung wird die neue Sitzung samt verbrauchtem Einmalpasswort festgeschrieben, bevor die alte Sitzung beendet wird; wartet deren Zeile zu lange, antwortet der Server 503, die Person erhält kein Cookie und die Wiederholung scheitert mit 401 `auth.one_time_password_used`. (Codex F2, Claude F2 und H1, H3) `GET /session` und `DELETE /session` nehmen Sperren und können `auth.busy` liefern, sind in der Eigenprüfung aber als sperrfrei geführt, im Vertrag fehlt der 503 bei `GET /session`, und für mehrere Wege (Audit Liste, Sitzungsdauer lesen, LDAP Einstellungen lesen und prüfen, zweiter LDAP Versuch, Warten beim Einfügen der ersten Verzeichnisanmeldung) gibt es keinen HTTP Nachweis. (Codex F3) `forgetFailures` fängt nur `DataAccessException`; ein Transaktionsfehler der eigenen Zählertransaktion kann nach dem Commit die gelungene Anmeldung noch kippen. (Codex F4, Claude H2) Vertrag, README und Meldung der Oberfläche versprechen mehr als der Ablauf, die Meldung nennt auf der Seite der Passwortänderung die Anmeldung, der Testersatz hat weder `Retry-After` noch einen Fall beim Passwortwechsel.

**Umfang:**
1. Rote Tests zuerst, jeweils auf main rot: F1 (Wechsel von Konto A auf neu angelegtes Konto B mit Einmalpasswort, alte Sitzungszeile gehalten: 503, danach Sitzungszahl, `one_time_used_at`, kein Cookie, unveränderte Wiederholung gelingt), F2 (je ein HTTP Fall für `GET /session`, `DELETE /session`, `GET /accounts/audit`, `GET` und `PUT /settings/session-duration`, `GET /settings/ldap`, `POST /settings/ldap/test`; der zweite Versuch der ersten Verzeichnisanmeldung mit erzwungener `DuplicateKeyException` und gehaltener Kontozeile; Warten beim Einfügen der ersten Verzeichnisanmeldung mit Rollback aller schon begonnenen Schreibvorgänge), F3 (Transaktionsfehler beim Öffnen und beim Festschreiben der Zählertransaktion, bei Anmeldung, Verzeichnisanmeldung und Passwortwechsel).
2. F1 ganz schließen: Das Beenden der vorherigen Sitzung gehört in die Transaktion der Anmeldung (Anlage, Verbrauch des Einmalpassworts und Beenden der alten Sitzung gemeinsam, Sperrfolge wie die der Rechteprüfung geprüft, Gegenlauf mit einer Verwaltungsabfrage derselben Person), für lokale Anmeldung, Verzeichnisanmeldung und Passwortänderung; die genannte Grenze der unbenutzt ablaufenden Sitzung entfällt samt Vertragssatz und README.
3. F3: Transaktionsfehler der nachgelagerten Zählerbereinigung (`TransactionException`) werden wie `DataAccessException` behandelt und lassen die gelungene Anmeldung und den Passwortwechsel bei 200; Test für den 200 Pfad.
4. F2 und F4: Vertrag und erzeugte Typen (503 bei `GET /session`, Text der gemeinsamen Antwort `Busy` mit den betroffenen Rechte- und Sitzungszeilen, `Retry-After` bei `auth.directory_unavailable` geprüft und beschrieben), README und die Wegetabelle der Eigenprüfung (`GET /session` und `DELETE /session` nicht mehr als sperrfrei, Audit Liste, LDAP lesen und prüfen), Meldung `login.error.busy` ohne das Wort „Anmeldung“ und ohne das Konto als alleinigen Grund auf beiden Seiten, Testersatz mit `Retry-After` und einem Fall beim Passwortwechsel, Browsertest für den Passwortwechsel.
5. Hinweise: der Filter `AuthenticationFilter` löst die Sitzung vor dem Dispatcher auf; ein wiederholbarer Datenbankfehler dort (zum Beispiel Tabellensperre bei Wartung) wird beantwortet wie im Advice (503 `auth.busy`) oder, wo das nicht sauber geht, als benannte Grenze mit Test beschrieben (Codex H1); Rollback der Zähler für Name und Quelle bei einem Fehler während der Zählung direkt geprüft (Codex H2); der Acht Anfragen Test belegt über `pg_stat_activity` oder `pg_locks`, dass alle Anfragen warten, und prüft in beiden Wellen Status, Code und Header (Codex H3); die Oberfläche beim Laden des Sitzungszustands mit 503 von `GET /session` geprüft und bei Bedarf geführt (Claude H4); die Rechteprüfung `JdbcPermissions` mit ihren 5 s bleibt unverändert.
6. Eigene Gegenprüfung mit Weg für Weg Tabelle (alle Wege, auch die der beiden Berichte, je mit Nachweis), getrennte Claude Prüfung vor dem Ergebnis PR.

**Nicht Teil:** Migration, Änderung der Sperrfrist oder der Sperrfolge der Rechteprüfung, andere Module, serverseitige Wiederholung, neues Anmeldeverhalten. Hinweis H4 des Codex Berichts (`retryable()` anderer Module wirft bei SQLSTATE `null` eine `NullPointerException`) ist nicht Teil dieser Aufgabe.

**Ergebnis:** Das Beenden der Sitzung, mit der eine Anfrage kommt, liegt in der Transaktion der Anmeldung (lokal und Verzeichnis, nach Konto und vor dem Einfügen), wartet aber nie auf deren Zeile (`skip locked`, sonst Sperrkreis mit Aktionen der alten Sitzung, Befund F1 der getrennten Prüfung); eine gehaltene Zeile wird nach dem Commit einmal bestmöglich beendet und bleibt sonst bis zum Ablauf offen (benannte Grenze), ein Einmalpasswort wird nur mit einer ausgelieferten Sitzung verbraucht. `forgetFailures` fängt auch `TransactionException`. `AuthenticationFilter` beantwortet wiederholbare Fehler der Sitzungssuche mit 503 `auth.busy` und `Retry-After`. Vertrag (503 bei `GET /session`, Texte von Login, Abmelden und `Busy`), erzeugte Typen, README, Meldung `login.error.busy` (ohne „Anmeldung“ und ohne das Konto als alleinigen Grund), Testersatz mit `Retry-After` und Fällen für Passwortwechsel und Sitzungszustand sowie zwei Browsertests sind angeglichen. Rote Tests auf main: 6 (F1 lokal und Verzeichnis, F3 lokal und Verzeichnis, Filter, verschärfter Altfall); weitere Wege und die Fälle H3 der Prüfung sind Nachweise, die auf main schon grün waren und so benannt sind. Eigene Gegenprüfung mit Weg für Weg Tabelle und Berichtigung der Wegetabelle von TASK-170: docs/REVIEW_TASK-172_SELF.md. Keine Migration. Getrennte Claude Prüfung (docs/REVIEW_TASK-172_CLAUDE.md): F1 und H1 bis H3 behoben.

**Prüfungen:** Autor, gezielt: sechs zuerst auf main rote Tests und die betroffenen Klassen und Browsertests, Einzelheiten in docs/REVIEW_TASK-172_SELF.md. Alle sechs Prüfungen (repository-checks, backend, frontend, image, qualification, gitlab) auf dem Kopf des Ergebnis PR #439 (30c1ecd) grün.

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-172_SELF.md, getrennte Claude Prüfung vor dem Ergebnis PR (docs/REVIEW_TASK-172_CLAUDE.md, Befunde behoben), Codex Prüfung danach (docs/REVIEW_TASK-172_PR-439.md): nachbessern. [Schlussprüfung der ganzen Kette](docs/REVIEW_TASK-173_PR-442.md) durch eine getrennte Claude Sitzung (PR #443): annehmen. Claude Prüfungen sind keine unabhängige Prüfung im Sinn von DEC-040.

**Abnahme:** Holger, 2026-12-24, im Projektgespräch mit „Nehme zusammen ab“ als Antwort auf die Frage, ob er TASK-170, TASK-172 und TASK-173 zusammen abnimmt und die feste Pause von 2,5 Sekunden in einem Test als benannte Abweichung akzeptiert; bestätigt durch Merge dieses PR.

**Offen und Folgeaufgaben:** F1 bis F3 und H1 bis H4 der Codex Prüfung sind als TASK-173 behoben. Kriterium 1 gilt mit folgender Grenze. Die Grenze der alten Sitzung (Zeile bei der Anmeldung gehalten und Nachlauf gescheitert: gültig bis zu ihrem eigenen Ende) hat Holger zuvor am 23. Dezember 2026 mit „F2 ist OK so wie beschrieben“ bestätigt. Die Hinweise H1 bis H6 der Schlussprüfung (Vorbedingung und Zeitfenster zweier Tests, Formulierungen in Vertrag und Texten, Grenzen der Nachweise) sind nicht beauftragt. H7 (zwölf Controller anderer Module mit `NullPointerException` bei SQLSTATE `null`) wird als eigene Aufgabe bearbeitet und ist nicht Teil dieser Abnahme.

**Referenz:** Reservierung #438 (ed0e9f1), Ergebnis #439 (6472bc2); DEC-201.

## TASK-170 Gleichzeitige Anmeldung eines Kontos: wiederholbare Antwort statt 500

**Bezug:** REQ-AUTH-001, REQ-OPS-004; DEC-200, DEC-058, DEC-064; Befund aus den Läufen von TASK-168 (docs/REVIEW_TASK-168_SELF.md, docs/RELEASE_V1.md, Abschnitt „Hinweise ohne Auftrag“). **Verantwortlich:** claude-20261222-loginlock-01. **Abgeschlossen:** 2026-12-24.

**Abnahmekriterien:**
1. Eine Anmeldung, die eine Sperre nicht rechtzeitig bekommt, endet nie mit 500, sondern mit 503 `auth.busy` und `Retry-After`; die Wiederholung gelingt, sobald die Sperre frei ist.
2. Jeder Weg der Klasse nach Umfang 2 hat einen Test, der vor der Behebung rot war.
3. Ein verlorener Fehlversuch, ein verbrauchtes Einmalpasswort oder eine halbe Sitzung entstehen durch den 503 nie.
4. Vertrag, Oberfläche und README stimmen mit dem Verhalten überein; gezielte Tests laufen, die übrigen Prüfungen übernimmt die CI.

**Befund:** `SessionService.startSession` sperrt die Kontozeile mit `select ... for update` (`AccountRepository.findByIdForUpdate`). Wartet eine zweite Anmeldung desselben Kontos länger als die Sperrfrist der Datenbank (`lock_timeout` 5 s), endet sie mit `PSQLException` (SQLSTATE 55P03) und wird vom allgemeinen Handler als 500 `server.internal_error` beantwortet, statt wiederholbar mit 503 und `Retry-After` wie in den anderen Modulen. Sichtbar wurde es im Browserauftrag mit acht gleichzeitigen Anmeldungen derselben Verwaltung (drei von fünf Läufen), betroffen sind auch Mail Poller und Eskalationsprobe der Messung.

**Umfang:**
1. Roter Test zuerst: eine Anmeldung, die auf eine gehaltene Sperre der Kontozeile länger wartet als die Sperrfrist, endet auf `main` mit 500 (Lauf mit der Sperre aus einer zweiten Verbindung); dazu der Test mit mehreren gleichzeitigen Anmeldungen desselben Kontos.
2. Ganze Klasse: jeder HTTP Weg des Identitätsmoduls, der Kontozeilen, die Einstellungszeile der Sitzungsdauer oder die Verwaltungssperre nimmt, beantwortet einen wiederholbaren Datenbankfehler (55P03, 40P01, 40001, `PessimisticLockingFailureException`, an jeder Stelle der Ursachenkette) mit 503 `auth.busy` und `Retry-After`: Anmeldung mit lokalem Konto, Anmeldung über das Verzeichnis (auch der zweite Versuch nach `DuplicateKeyException`), Passwortänderung, Konten (anlegen, umbenennen, deaktivieren, wieder aktivieren, auf lokal umstellen, Passwort zurücksetzen, Wartezeit aufheben), Sitzungsdauer, LDAP Einstellungen und Verzeichnisliste. Der Weg der Anmeldung zählt einen solchen Fehler weder als Fehlversuch noch verbraucht er ein Einmalpasswort; die Transaktion macht keine halbe Sitzung.
3. Vertrag `contracts/identity.openapi.yaml` (503 `auth.busy` mit `Retry-After`), erzeugte Typen, Meldung auf Anmeldeseite und Passwortänderung, Testersatz der Oberfläche, README und Zuordnung der 503 Codes.
4. Eigene Gegenprüfung: alle Reihenfolgen (Sperre vor der Anmeldung, während des Einfügens, beim zweiten Versuch des Verzeichnisses, Wiederholung nach dem 503 gelingt), alle Wege der Klasse aufgezählt mit Nachweis je Weg.

**Nicht Teil:** Migration, Änderung der Sperrfrist oder der Sperrreihenfolge der Rechte, andere Module (haben ihre eigene Abbildung), neues Verhalten der Anmeldung, serverseitige Wiederholung.

**Ergebnis:** `identity.web.BusyResponses` beantwortet 55P03, 40P01 und 40001 (auch als `PessimisticLockingFailureException`, an jeder Stelle der Ursachenkette) an jeder Route des Identitätsmoduls mit 503 `auth.busy` und `Retry-After: 1`. Das Löschen des Fehlversuchszählers nach einer gelungenen Anmeldung ist nicht mehr fatal (`SessionService.forgetFailures`). `IdentityBusyApiTest` (14 Fälle mit gehaltenen Zeilen, auf main alle rot mit 500), ein Fall in `LdapLoginTest`, `BusyResponsesTest` und ein Browsertest; Vertrag mit 503 `Busy` an 18 Operationen, erzeugte Typen, Meldung `login.error.busy`, Testersatz und README. Gegenprüfung mit Weg für Weg Nachweis, Mutationen und Grenzen: docs/REVIEW_TASK-170_SELF.md. Keine Migration. Gezielt gelaufen: die genannten Klassen sowie `IdentityApiTest`, `IdentityContractTest`, `IdentityHardeningTest` und `AdministrationRightsWiringTest`; den Rest übernimmt die CI.

**Prüfungen:** Autor, gezielt: die im Ergebnis genannten Klassen und der Browsertest. Alle sechs Prüfungen (repository-checks, backend, frontend, image, qualification, gitlab) auf dem Kopf des Ergebnis PR #436 (4dcb8f6) grün.

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-170_SELF.md. Codex Prüfung (docs/REVIEW_TASK-170_CODEX_PR-436.md) und getrennte Claude Prüfung (docs/REVIEW_TASK-170_PR-436.md, PR #437), beide: nachbessern. [Schlussprüfung der ganzen Kette](docs/REVIEW_TASK-173_PR-442.md) durch eine getrennte Claude Sitzung (PR #443): annehmen. Claude Prüfungen sind keine unabhängige Prüfung im Sinn von DEC-040.

**Abnahme:** Holger, 2026-12-24, im Projektgespräch mit „Nehme zusammen ab“ als Antwort auf die Frage, ob er TASK-170, TASK-172 und TASK-173 zusammen abnimmt und die feste Pause von 2,5 Sekunden in einem Test als benannte Abweichung akzeptiert; bestätigt durch Merge dieses PR.

**Offen und Folgeaufgaben:** Die Befunde beider Prüfungen sind als TASK-172 und danach TASK-173 behoben; die Kriterien 1 bis 3 sind erst zusammen mit diesen beiden Aufgaben erfüllt. Die Grenze der alten Sitzung (Zeile bei der Anmeldung gehalten und Nachlauf gescheitert: gültig bis zu ihrem eigenen Ende) hat Holger zuvor am 23. Dezember 2026 mit „F2 ist OK so wie beschrieben“ bestätigt. Die Hinweise H1 bis H6 der Schlussprüfung (Vorbedingung und Zeitfenster zweier Tests, Formulierungen in Vertrag und Texten, Grenzen der Nachweise) sind nicht beauftragt. H7 (zwölf Controller anderer Module mit `NullPointerException` bei SQLSTATE `null`) wird als eigene Aufgabe bearbeitet und ist nicht Teil dieser Abnahme.

**Referenz:** Reservierung #434 (cdfdce0), Ergebnis #436 (37bb074), Prüfbericht #437 (d6e5345); DEC-200.


## TASK-171 Kritische Meldung zu vite im Frontend beheben (Bedingung 6)

**Bezug:** REQ-SEC-001; DEC-197 (Schnellablauf); docs/RELEASE_V1.md, Bedingung 6 und Abschnitt „Schwachstellen“. **Verantwortlich:** claude-20261222-vitefix-01. **Abgeschlossen:** 2026-12-22.

**Abnahmekriterien:** (1) Die Entwicklungsabhängigkeit `vite` liegt auf einer Version ab 8.3.7. (2) `npm audit` einschließlich Entwicklungsabhängigkeiten zeigt für das Frontend keinen Fund. (3) Bauen, Typprüfung und Frontend Tests laufen unverändert. (4) Kein Produktcode, keine Migration, kein Vertrag.

**Umfang:** `frontend/package.json` und `frontend/package-lock.json`, die Versionsangabe in `docs/TECHNICAL_BASELINE.md` und der Stand von Bedingung 6 in `docs/RELEASE_V1.md`.

**Ergebnis:** `vite` von 8.3.4 auf 8.3.8 angehoben (gleiche Nebenversion, nur Patch). Die Sperrdatei wurde mit npm 11.19.1 erneuert; mitgezogen wurden nur die Abhängigkeiten von `vite` (`rolldown` 1.2.14 auf 1.2.19 mit seinen Bindungen und `@rolldown/pluginutils`, `@oxc-project/types`, `postcss` 8.5.30 auf 8.5.35, `source-map-js`) sowie die neuen optionalen WASI Hilfspakete von `rolldown` (`@emnapi/*`, `@napi-rs/wasm-runtime`, `@tybys/wasm-util`, `tslib`). Bedingung 6 bleibt im Bericht offen, aber nur noch wegen der Maven Abhängigkeiten und Images, für die Dependabot und Code Scanning aktiviert werden müssen (Handgriff von Holger). Der Eintrag in `qualification/frontend/` (eigene, vom Frontend getrennte Qualifikationsumgebung nach DEC-054) wurde nicht angefasst.

**Prüfungen:** `npm ci` mit npm 11.19.1, `npm audit` (einschließlich Entwicklung): 0 Funde; `npm run verify` (Erzeugung der Typen ohne Änderung, Typprüfung, 186 Frontend Tests grün, `vite build` erfolgreich); `tests/browser/app.test.mjs` gegen den neuen Bau: 31 von 31 grün. Nicht ausgeführt: weitere Browser Dateien, Backend und Image (laufen in der CI). Ein dauerhafter roter Test für „alte Version“ ist nicht sinnvoll; der Nachweis ist der Audit. Lokal lief Node 22.24.0 statt der gepinnten 24.22.0.

**Review:** Keine getrennte KI Prüfung beauftragt (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197); der Auftrag stammt aus seinem „ja“ im Projektgespräch am 2026-12-22.

**Referenz:** Dieser PR als einziger PR.

## TASK-169 Befunde der Schlussprüfung von TASK-168 beheben (A18)

**Bezug:** REQ-PERF-001 bis REQ-PERF-004, REQ-OPS-004, REQ-DEV-004, REQ-DEV-005; DEC-199, DEC-198; docs/REVIEW_TASK-168_PR-428.md. **Verantwortlich:** claude-20261222-releasefix-02. **Abgeschlossen:** 2026-12-22.

**Abnahmekriterien:**
1. Jeder Befund (F1 bis F5) und jeder Hinweis (H1 bis H8) der Schlussprüfung ist behoben, als benannte Grenze begründet oder ausdrücklich Holger vorgelegt, mit den Varianten der ganzen Klasse je Befund.
2. Änderungen am Werkzeug haben Tests, die vor der Behebung rot waren, und eigene Gegenproben.
3. Die Berichte nennen alle Läufe mit Zahl und Ausgang, auch den roten, und stützen keine Aussage mit einem Lauf, den sie nicht zeigen.
4. Eine getrennte Claude Prüfung liegt vor dem Ergebnis PR vor.

**Umfang:** Berichte, Messwerkzeug, Skripte der Wiederherstellung, Aufräumen der Rohdatei und die von Holger am 22. Dezember 2026 entschiedenen Ziele. Nicht Teil: Schließen der Lücken des Berichts, neues Produktverhalten, Migration, der Fehler der gleichzeitigen Anmeldung, Git Nachweis gegen die echten Dienste, Nachweis auf echter Hardware.

**Ergebnis:** Werkzeug mit zuerst roten Tests: `--max-empty-share` wird geprüft (nur Dezimalzahl über 0 und unter 0,5), feste Klassenlisten für den Browserlauf und die Klassen mit Ziel, getrennte Grenzen für Ausfälle (5 Prozent, von keinem Profil gelockert) und leere Antworten, Kennungssuchen prüfen das gesuchte Objekt, „Portal Aktivität“ und „Tagvorschlag“ gelten bei leerer Sicht nicht als gültiger Wert, die Meldung der Budgetregel ist berichtigt und der Standard sind 20 Proben. Früh endende Leser hinter Schreibern unter `pipefail` sind in `restore-check.sh`, `update-check.sh` und `lan.sh` behoben, ein Test prüft alle fünf Formen und alle Werkzeugskripte unter `tools/`; `results/` ist ausgeschlossen. Die Ziele von Mailverarbeitung und SLA Eskalation sind nach Holgers Entscheidung vom 22. Dezember 2026 auf 120 Sekunden p95 angehoben (das Abrufintervall bleibt bei 60 Sekunden), REQ-MIG-002 bleibt für V1 wie dargestellt. Berichte: alle sechs Versuche mit Mail und Eskalation einschließlich des roten Versuchs (Lauf 50862230176, 60,2 s gegen das alte Ziel), Browserteil mit der Trefferregel, fünf Texte in RELEASE.md und DEMO.md, Handoff, Reichweite der Beweise der Strecke, Entscheidung 13 mit beiden Wegen. Neuer Volllauf mit der Trefferregel (Lauf 51003364804, Kopf 9c1910a): 5.529 Aktionen ohne Fehler, alle 29 Klassen mit Ziel im Ziel, Mail 59,5 s und SLA Eskalation 51 s (20 unabhängige Beobachtungen) gegen 120 s, Browser höchstens 311 ms p95 ohne eine Antwort ohne Treffer, Wiederherstellung 224 s bei 77 s Datenverlust. Rohdaten unter `docs/measurements/task-169/`.

**Prüfungen:** Autor, gezielt: `tests.test_demo_measurement`, `tests.test_demo_tool`, `tests.test_restore_script`, `tests.test_lan_script` (151 Tests), `browserMeasureRules.test.ts` (23 Tests), `tsc --noEmit`, 19 Gegenproben von Hand, alle erkannt. CI des Ergebnis PR #431 (Kopf cf7656c): alle elf Prüfungen grün, nach Behebung eines Fehlers der Prüfung „repository-checks“ auf dem Zwischenstand (Leerzeichen am Zeilenende in einer Rohdatei). Nicht gelaufen: ganze Suiten, Mutationswerkzeug, ein Test des Browserskripts selbst, `.github/` und `deploy/` bei der Klasse der früh endenden Leser (benannte Grenze).

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-169_SELF.md. Getrennte Claude Prüfung vor dem Ergebnis PR (docs/REVIEW_TASK-169_CLAUDE.md): Empfehlung annehmen, ein Befund F1 nur im Text (Verweis auf die Rohdaten, Dauer des Browserauftrags, Zählung der Versuche), im selben PR berichtigt, dazu fünf Hinweise. Diese Prüfung ersetzt Codex und ist keine unabhängige Instanz im Sinne von DEC-040.

**Abnahme:** Holger, 2026-12-22, im Projektgespräch mit „alle zusammen abnehmen“ für TASK-134, TASK-168 und TASK-169; bestätigt durch Merge dieses PR.

**Offen und Folgeaufgaben:** Hinweise ohne Auftrag: die Grenze 0,49 des Smoke Profils stammt aus der neuen Pflicht unter 0,5 und nicht aus einer Messung, zwei Klassen mit Filtern verlangen keinen Treffer, kleine Rundungshinweise. Offen für Holger: die Frage zu Bedingung 6 und `vite`, eine Aufgabe für den Fehler der gleichzeitigen Anmeldung (Antwort 500 statt Wiederholung, Sperrfrist der Kontozeile), Nachweis gegen GitHub.com und GitLab.com mit registrierten Anwendungen, Dependabot, Code Scanning, GHCR öffentlich. Die Abnahme der Aufgabe sagt nicht, dass Version 1 freigabefähig ist; maßgeblich ist docs/RELEASE_V1.md.

**Referenz:** Reservierung #430 (9857e54), Ergebnis #431 (e44175b); DEC-199.

## TASK-168 Befunde der Prüfungen von TASK-134 beheben (A18)

**Bezug:** REQ-PERF-001 bis REQ-PERF-004, REQ-OPS-004, REQ-DEV-004, REQ-DEV-005; DEC-198, DEC-164; docs/REVIEW_TASK-134_PR-425.md (Codex), docs/REVIEW_TASK-134_CLAUDE.md (Claude). **Verantwortlich:** claude-20261220-releasefix-01. **Abgeschlossen:** 2026-12-22.

**Abnahmekriterien:**
1. Jeder Befund und jeder Hinweis beider Berichte ist behoben, als benannte Grenze begründet oder ausdrücklich Holger vorgelegt, mit den Varianten der ganzen Klasse je Befund.
2. Änderungen am Messwerkzeug haben Tests, die vor der Behebung rot waren, und eigene Gegenproben.
3. Ein neuer Volllauf liegt vor, mit SLA Klasse, ausgewiesenem Mix, Rohwerten der Mailmessung und geprüften Nachweisen der Strecke; die Berichte nennen die Zahlen dieses Laufs.
4. Eine getrennte Claude Prüfung liegt vor dem Ergebnis PR vor.

**Umfang:** Messwerkzeug, Strecke, Workflow und Berichte zu den Befunden F1 bis F7 und H1 bis H3 der Codex Prüfung und F1 bis F6 und H1 bis H8 der Claude Prüfung von TASK-134. Nicht Teil: Schließen der Lücken des Berichts, neues Produktverhalten, Migration, Entscheidungen für Holger, Git Nachweis gegen die echten Dienste, Nachweis auf echter Hardware.

**Ergebnis:** Messwerkzeug (`tools/demo/demo.py`): SLA Eskalation als Klasse mit im Messfenster fälligen Stufen (Budget mindestens 6 Minuten, weil `sla.watch` bei mehreren fälligen Stufen nur die höchste speichert), erreichter Lastmix mit Toleranz, Erfolgsregel je Klasse (Mindestzahl gültiger Werte, Fehler, Abweisungen und leere Sichten getrennt, fehlgeschlagene Fäden im Exit Status), Portal Detail mit Konversation, Mailmessung mit zufälligen Sendezeiten, Rohwerten und Abgleich. Strecke (`tools/measure/lan.sh`, `linkproof.py`, `browser-check.sh`, `restore-check.sh`): nur eigene Qdisc, Rückbau, Richtungen, Zähler, Bandbreite, Isolation, laufbezogenes Compose Projekt. Workflow `measure.yml`: Gleichzeitigkeit, Stand und Läufer im Protokoll. Berichte: docs/RELEASE_V1.md (74 Anforderungen: 41 umgesetzt, 8 mit Grenze, 9 Nachweis offen, 13 teilweise, 3 nicht umgesetzt; Entscheidungen für Holger, neu 15 bis 17), docs/RELEASE.md (Nachweis auf echter Hardware, Zustand je Bedingung, Syft und Grype als Vorschlag), Hochrechnung als Szenario. Volllauf 50790452160 (Merge Stand 21a432e): 5.533 Aktionen ohne Fehler, alle 29 Klassen mit Ziel im Ziel, Mail 59,1 s und SLA Eskalation 49 s gegen damals 60 s am Takt, Browser höchstens 318 ms p95, Wiederherstellung 219 s bei 67 s Datenverlust. Die Schlussprüfung (Claude) fand Reste derselben Klassen, die TASK-169 behoben hat; die dort geführten Zahlen ersetzen die dieses Laufs.

**Prüfungen:** Autor: 61 Tests der Messlogik waren vor der Behebung rot (81 Fehlschläge und 64 Fehler gegen `main`), 18 von 21 Tests von `lan.sh`; 31 eigene Mutationen, alle erkannt; CI des Ergebnis PR #428 (Merge Commit 37a3963): alle Prüfungen grün, der Lauf `measure-medium` auf dem Kopf dda5907 grün. Schlussprüfung (Claude, PR #429): 153 Tests und 18 Browser Regeltests gezielt grün, Zahlen gegen Rohdaten geprüft. Nicht gelaufen: ganze Suiten, das Profil smoke auf GitHub zum Zeitpunkt des Berichts, Mailpfad und Docker Abläufe lokal.

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-168_SELF.md. Getrennte Claude Prüfung vor dem Ergebnis PR (docs/REVIEW_TASK-168_CLAUDE.md, nachbessern, klein, F1 bis F4 und H1 bis H8, eingearbeitet) und Schlussprüfung nach dem Merge (docs/REVIEW_TASK-168_PR-428.md, nachbessern, klein, F1 bis F5 und H1 bis H8, in TASK-169 behoben und dort von einer weiteren getrennten Claude Prüfung bestätigt). Codex stand nicht zur Verfügung; die Claude Prüfungen ersetzen ihn und sind keine unabhängige Instanz im Sinne von DEC-040.

**Abnahme:** Holger, 2026-12-22, im Projektgespräch mit „alle zusammen abnehmen“ für TASK-134, TASK-168 und TASK-169; bestätigt durch Merge dieses PR.

**Offen und Folgeaufgaben:** Der gefundene Fehler der Anwendung bei gleichzeitigen Anmeldungen desselben Kontos (Sperrfrist der Kontozeile, Antwort 500) ist nicht behoben und hat noch keine Aufgabe. Entscheidungen 15 bis 17 hat Holger am 22. Dezember 2026 getroffen (TASK-169). Grenzen: ein Lauf je Stand ohne Streuung, geteilte Rechner, Nachbildung der Strecke ohne Verlust und Jitter.

**Referenz:** Reservierung #427 (cb83e6a), Ergebnis #428 (37a3963), Schlussprüfung #429 (ab789dd); DEC-198.

## TASK-134 Referenzmessung und V1 Freigabeprüfung (A18 Teil 4)

**Bezug:** REQ-PERF-001 bis REQ-PERF-004, REQ-OPS-004, REQ-DEV-004, REQ-DEV-005; DEC-038, DEC-040, DEC-047, DEC-164; OPEN-014, OPEN-017; docs/OPERATIONS.md (Lastprofil und Messziele, Prüffälle O14, O15), docs/TAGS_SEARCH.md (T15), F8 der Prüfung von TASK-104. **Verantwortlich:** claude-20261219-release-01 (übernommen von claude-20261123-ops-01). **Abgeschlossen:** 2026-12-22.

**Abnahmekriterien:**
1. Der Messbericht weist je Klasse p50, p95, p99 und Ziel für das vollständige T15 Profil und den Browserlauf mit nachgebildeter LAN Strecke aus (O14, O15).
2. Der Wiederherstellungsnachweis mit vollem Ticketbestand und hochgerechneter Dateizeit liegt vor.
3. docs/RELEASE.md und docs/RELEASE_V1.md liegen vor; jede V1 Anforderung hat Stand, Nachweis und Lücke.

**Umfang:** Messung des vollständigen T15 Profils und des Browserlaufs über eine nachgebildete LAN Strecke auf einem Rechner mit 4 vCPU und 16 GB, Wiederherstellungsnachweis mit vollem Ticketbestand, die Freigaberegel docs/RELEASE.md und der Bericht docs/RELEASE_V1.md. Nicht Teil: das Schließen der im Bericht gefundenen Lücken, der Nachweis mit vollem Dateibestand auf Kundenhardware, eine zusätzliche menschliche technische Prüfung.

**Ergebnis:** Messwerkzeug erweitert (`tools/demo/demo.py`: T15 Profil mit Portalsitzungen, Zeitbuchung, Wiki bearbeiten, Mailzufuhr über GreenMail, Hintergrundzustand, `t15-setup`, `fill-files`), Workflow „Reference measurement“ mit den Aufträgen `reference`, `browser` und `vulnerabilities` (Profile smoke, medium, full über Labels), Nachbildung der Strecke mit `tc netem` (Loopback, LAN, langsam), `tools/restore/restore-check.sh` auf dem Referenzbestand mit Hochrechnung, `docs/RELEASE.md` (Freigaberegel) und `docs/RELEASE_V1.md` (Anforderungen mit Stand, Beleg und Lücke, Entscheidungen für Holger), Rohdaten unter `docs/measurements/task-134/`, Abschnitt in `docs/DEMO.md`. Der erste Volllauf (Lauf 50494016128) lieferte auf 90.043 Tickets 5.444 Aktionen ohne Fehler, einen Browserlauf mit höchstens 322 ms p95, eine Wiederherstellung in 217 s bei 77 s Datenverlust und das bestandene Update von v0.1.0. Ergebnis des Berichts: Version 1 ist nach der Regel noch nicht freigabefähig; neu gefunden wurde ein kritischer Fund in `vite` (Entwicklungsabhängigkeit). Die Messung ist nach den Prüfungen in TASK-168 und TASK-169 neu erfolgt; maßgeblich sind die Zahlen des Laufs 51003364804 in docs/RELEASE_V1.md.

**Prüfungen:** Autor: Messwerkzeug gezielt getestet, CI des Ergebnis PR #425 (Merge Commit c7f3073) mit allen elf Prüfungen grün, Volllauf wie oben. Codex Prüfung (docs/REVIEW_TASK-134_PR-425.md, Empfehlung nachbessern, F1 bis F7, H1 bis H3) und Claude Schlussprüfung (docs/REVIEW_TASK-134_CLAUDE.md, nachbessern, F1 bis F6, H1 bis H8) sind in TASK-168 und TASK-169 behoben. Nicht gelaufen: ganze Suiten, Nachweis auf echter Hardware, Nachweis gegen GitHub.com und GitLab.com.

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-134_SELF.md; Codex Prüfung und getrennte Claude Prüfung wie oben; die Claude Prüfung ist keine unabhängige Instanz im Sinne von DEC-040.

**Abnahme:** Holger, 2026-12-22, im Projektgespräch mit „alle zusammen abnehmen“ für TASK-134, TASK-168 und TASK-169; bestätigt durch Merge dieses PR. Die Abnahme der Aufgabe bedeutet, dass Messung, Freigaberegel und Bericht geliefert und nachgebessert sind; sie erklärt Version 1 nicht für freigabefähig.

**Offen und Folgeaufgaben:** Die im Bericht genannten Lücken und Entscheidungen für Holger bleiben bei ihm (docs/RELEASE_V1.md), darunter die Anwendungen für GitHub.com und GitLab.com, Dependabot und Code Scanning, GHCR öffentlich, `vite` und der Nachweis auf echter Hardware vor der ersten Kundenzusage. Der Fehler bei gleichzeitigen Anmeldungen desselben Kontos hat noch keine Aufgabe.

**Referenz:** Reservierung #424 (6311033), Ergebnis #425 (c7f3073), Claude Prüfung #426; DEC-164.

## TASK-133 Betriebszustand und Überwachung (A18 Teil 3)

**Bezug:** REQ-OPS-006, REQ-SEC-001; OPEN-012; DEC-163; docs/OPERATIONS.md (Betriebsverantwortung, Ressourcen und Speicherrechnung, Prüffälle O03, O04, O12, O16). **Verantwortlich:** claude-20261218-ops-02 (übernommen von claude-20261123-ops-01). **Abgeschlossen:** 2026-12-19.

**Abnahmekriterien:**
1. Die Seite „Betrieb“ zeigt alle Angaben nur mit `operations.read`; ohne das Recht wird abgewiesen.
2. Der Überwachungsendpunkt antwortet nur mit gültigem Schlüssel und ohne Fachinhalte; `backup-status` meldet Warnung und kritisch nach den Stufen aus TASK-131.
3. Uploads ab 90 Prozent werden mit 507 abgelehnt, ohne falschen Erfolg (O12); das Diagnosepaket enthält keine Geheimnisse und Fachinhalte (O16).
4. Migration, Vertrag gegen Routen, Backend Tests, Browser Tests für die Seite.

**Umfang:** Unternehmensrecht `operations.read`, Seite „Betrieb“, Endpunkt für externe Überwachung mit eigenem Schlüssel, Befehle `backup-status` und `diagnostics`, die Speichergrenze für Uploads, Migration V0074, Vertrag, Oberfläche und Tests. Nicht Teil: Alarmversand durch das Produkt, Telemetrie, Fernwartungszugang.

**Ergebnis:** Migration V0074 (`operations_backup_report`, Funktion nur für `taskmanager_backup`), Recht `operations.read`, Modul `operations` mit Bericht, Seite „Betrieb“, `GET /api/v1/operations/overview` und `GET /api/v1/operations/status` mit eigenem Schlüssel (`TASK_MANAGER_MONITORING_KEY`), Ausnahme im `AuthenticationFilter` nur für GET und HEAD genau dieses Pfads, Befehle `backup-status` (Exitcodes 0 bis 3) und `diagnostics`, 507 ab 90 Prozent belegtem Dateispeicher (Anhänge, Wikibilder; die Mail bleibt unverarbeitet), Vertrag `contracts/operations.openapi.yaml`, Doku in INSTALL.md, BACKUP_RESTORE.md, OPERATIONS.md und beiden READMEs, DEC-163 um die Umsetzung ergänzt.

**Prüfungen:** Autor: gezielt `OperationsStatusApiTest`, `DiagnosticsCommandTest`, `DiagnosticsAddressTest`, `OperationsContractTest`, Dateispeicher und Rollentests, Python `tests.test_backup_status` und `tests.test_backup_service`, Browser Tests der Seite; CI des Ergebnis PR #422 (Merge Commit 50606ab): Backend, Frontend, Image, Update, Restore, Qualifikation und Repository Prüfungen grün. Schlussprüfung (Claude): dieselben Klassen gezielt gegen PostgreSQL 16 grün (35 Tests, dazu `DatabaseRolesTest`, `AttachmentServiceTest`, `ImageStoreServiceTest`) und 50 rohe Anfragen gegen den laufenden Server zur Ausnahme im Filter. Nicht gelaufen: ganze Suiten, Mutationsläufe, `lifecycle-check.sh` lokal, Docker Aufbau des Sicherungsdienstes, `status.sh` gegen ein echtes restic Ziel (gehört in die Probe von TASK-134).

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-133_SELF.md. Codex stand wegen fehlenden Guthabens nicht zur Verfügung; auf Holgers Wunsch prüfte eine getrennte Claude Instanz den fertigen Stand: docs/REVIEW_TASK-133_PR-422.md (PR #423), Empfehlung annehmen, kein Befund, fünf Hinweise ohne Pflicht (H1 HEAD fehlt im Vertrag, H2 404 gegen 401 verrät, ob der Endpunkt eingeschaltet ist, H3 das Diagnosepaket nennt Pfad des Dateispeichers, Host und Benutzer der Datenbank und die Hosts für einfaches HTTP, H4 eine volle Ablage hält alle späteren Mails eines Postfachs auf, H5 Testlücke der späten älteren Antwort und alter Bericht neben der Fehlermeldung). Diese Prüfung ersetzt Codex und ist keine unabhängige Instanz im Sinne von DEC-040.

**Abnahme:** Holger, 2026-12-19, im Projektgespräch mit „ist abgenommen“ auf die Frage, ob er TASK-133 abnimmt; bestätigt durch Merge dieses PR.

**Offen und Folgeaufgaben:** Die Hinweise H1 bis H5 sind ohne Pflicht und nicht beauftragt; es sind Textänderungen und kleine Ergänzungen, geeignet für den Schnellablauf (DEC-197), wenn Holger sie will. TASK-134 ist weiter BLOCKIERT, weil seine Freigabe eine eigene Entscheidung ist; die Voraussetzung (Ergebnis von TASK-133 auf main) ist erfüllt. Grenzen: kein Alarmversand, keine Telemetrie, keine Fernwartung; die Meldung des Sicherungsalters an die Anwendung ist ein Hinweis (maßgeblich `backup-status`); bestehende Gruppen müssen `operations.read` selbst erhalten.

**Referenz:** Reservierung #421 (38ccfb3), Ergebnis #422 (50606ab), Schlussprüfung und Abschluss mit PR #423; DEC-163.

## TASK-156 Befunde F1, F3, F4 und F7 der Codex Nachprüfung von TASK-146 beheben

**Bezug:** REQ-OPS-004, REQ-OPS-005, REQ-OPS-006, REQ-SEC-001; ACC-008; DEC-162, DEC-166, DEC-167, DEC-170, DEC-171, DEC-178, DEC-187; docs/REVIEW_TASK-146_PR-377.md; docs/OPERATIONS.md (Prüffälle O01 und O11). **Verantwortlich:** claude-20261208-opsfix-07. **Abgeschlossen:** 2026-12-18.

**Abnahmekriterien:**
1. Jeder Befund ist nach seiner Regel behoben; zu jedem steht in der Übergabe der vorher rote und jetzt grüne Lauf.
2. Die Workflows Backend, Update, Restore und Repository Prüfungen sind grün.
3. Die Übergabe listet je Befund alle Wege der Klasse mit Beleg; die eigene Gegenprüfung und die getrennte Claude Prüfung liegen vor, ihre Befunde sind behoben.
4. docs/INSTALL.md, docs/BACKUP_RESTORE.md, TODO.md und DEC-187 entsprechen dem Code.

**Umfang:** Rückkehr der Anleitung (docs/INSTALL.md) mit tests/test_return_blocks.py und tools/update/update-check.sh, Tagprüfung (tools/release/check-tag.sh) und der Block vor dem Tag Push, Workflow „Release“ mit tests/test_release_tools.py, Sicherungsdienst (deploy/backup/backup.sh, lib.sh) mit tests/test_backup_service.py und tests/test_backup_names.py, SchemaGuard und SchemaGuardSettingsTest, docs/BACKUP_RESTORE.md, die eigene Gegenprüfung. Nicht Teil: Betriebsübersicht (TASK-133), Messung und Freigabe (TASK-134), die Einrichtung der Release Einstellungen durch Holger. Ohne Migration.

**Ergebnis:** Je Befund zuerst ein Test, der auf main (d1778bb) rot war, dann die Behebung; Läufe, Klassen und Mutationen in docs/REVIEW_TASK-156_SELF.md.
- F1: Jeder Sicherungsversuch entfernt gleich nach der Projektprüfung die Eintragung `sicherung-neueste`, legt ein neues Verzeichnis `gescheitert-ZEIT-ZUFALL` an und trägt nur dieses ein; der Löschblock gibt nur den eingetragenen Versuch frei, unabhängig von Uhr, Name und Fehlerstelle. Rot: 18 Fälle; grün: 20 Tests in tests/test_return_blocks.py.
- F3: Der Block vor dem Tag Push liest den Prüfer in eine Datei und pusht nur bei Erfolg und genau `VERSION COMMIT`; check-tag.sh liest die Rechte aller anderen Workflows mit einem strengen YAML Leser (nur Standardbibliothek) auf Workflow und Jobebene und lehnt vor beiden Lesern jedes Zeichen ab, das andere YAML Parser anders lesen (K1, 44 Teilfälle). Rot: 19 Fälle; grün: 20 Tests.
- F7: Jede JSON Antwort von restic und das Manifest werden mit `jq` als ein vollständiger Wert ohne doppelte Schlüssel in jeder Tiefe (K2) gelesen und je Sicherung geprüft; Form von Basis und Rücksicherungspunkt (H3). Rot: 18 Fälle; grün: 19 Tests.
- F4: Tagvergleich nach der Anmeldung und vor jedem Push; Rückweg mit Paketversionen über Digest oder Tag (`users/` zuerst, H2) und Releases mit Nummer über alle Seiten, auch als Entwurf. Rot: 4 Fälle; grün: 5 Tests in ReleaseFlowTest.
- F2: tools/update/update-check.sh führt alle zehn Blöcke ohne Vorlage aus und vergleicht Container und Volumes.
- F5: SchemaGuard nimmt genau `getCachedDataSources` und `getCachedResolvedEnvironments` nach Namen aus.
- Getrennte Claude Prüfung: K1 bis K3 und H1 bis H4 jeweils erst rot, dann behoben (K3: Löschfreigabe gleich nach der Projektprüfung entzogen).

**Prüfungen:** Lokal gezielt: `python3 -m unittest tests.test_return_blocks tests.test_release_tools tests.test_backup_service tests.test_backup_names` (76 Tests grün, 1 übersprungen, weil der früheste freigebbare Stand im flachen Klon fehlt), Repository Prüfungen, `git diff --check`. CI des Ergebnis PR #396 auf dem Kopf 2baad60: Backend, Frontend, Image, Restore, Repository Prüfungen und Update grün; der Lauf „Update“ auf main nach dem Merge (ec68422) scheiterte an einem 429 von Maven Central, nicht am Code. Am echten Release Lauf vom 2026-12-18 (Lauf 50246180126, Tag v0.1.0 auf d5de230, enthält diesen Code): Tagprüfung mit allen echten Workflows, Tagvergleich vor jedem Push und Veröffentlichung grün; der Schritt „Way back after a failure“ lief nicht, weil nichts scheiterte, seine Fälle sind nur durch Tests belegt. Nicht gelaufen: Vollsuiten, Mutationsläufe, die Datenbanktests von SchemaGuard lokal.

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-156_SELF.md (20 Mutationen, 18 erkannt, 2 gleichwertig). Getrennte Claude Prüfung (K1 bis K3, H1 bis H4, alle behoben). Codex stand wegen fehlenden Guthabens nicht zur Verfügung; auf Holgers Wunsch prüfte eine getrennte Claude Instanz den fertigen Stand: docs/REVIEW_TASK-156_PR-396.md (PR #420), Empfehlung annehmen, kein Befund, drei Hinweise ohne Pflicht (H1 YAML Leser liest Blockwerte und leere Einträge in Flow Listen großzügiger als die Spezifikation, H2 `$` statt `\z` in den jq Ausdrücken, H3 TypeError statt Meldung bei einem Mapping als Rechtewert). Diese Prüfungen ersetzen Codex und sind keine unabhängige Instanz im Sinne von DEC-040.

**Abnahme:** Holger, 2026-12-18, im Projektgespräch mit „ja ist abgenommen“ auf die Frage, ob er TASK-156 abnimmt; bestätigt durch Merge dieses PR.

**Offen und Folgeaufgaben:** Die Hinweise H1 bis H3 der Schlussprüfung sind ohne Pflicht und nicht beauftragt; sie eignen sich für eine kleine Folgeaufgabe, wenn Holger sie will. Der Rückweg des Workflows „Release“ ist im echten Lauf noch nicht ausgeführt worden.

**Referenz:** Reservierung #394 (d1778bb), Ergebnis #396 (ec68422), Schlussprüfung und Abschluss mit PR #420; DEC-187.

## TASK-167 Wettlauf im Test der Fälle „Lauf läuft noch“ der KI Übernahmerouten beheben

**Bezug:** REQ-AI-001, REQ-AI-004; DEC-197 (Schnellablauf); Lauf 50033867539 (Backend auf main nach PR #415, 2026-12-17). **Verantwortlich:** claude-20261218-testfix-01. **Abgeschlossen:** 2026-12-18.

**Abnahmekriterien:** (1) Der Test `AssistDocumentsApiTest.aBrokenRecordStandsAtItsPositionInTheChecksOfBothRoutes` schlägt nicht mehr abhängig von der Geschwindigkeit des Runners fehl. (2) Gleiche Lücke bei den Fällen „running“ der Übernahmeroute der Anforderung und der Ergebnisroute des Wikis geschlossen. (3) Kein Produktcode, keine Migration, kein Vertrag.

**Umfang:** Nur Testcode in `backend/src/test/java/taskmanager/assist/AssistDocumentsApiTest.java`.

**Ergebnis:** Ursache: Der Lauf eines Falls „running“ wird gestartet und sofort danach wird die Konfiguration geändert (Fälle mit „configuration changed“). Der Worker vergleicht die Konfiguration unmittelbar vor dem Senden (`RunService.execute`) und beendet den Lauf bei einer Änderung mit `ai.configuration_changed`. Auf einem langsamen Runner geschah dieser Vergleich nach der Änderung und vor dem Lesen der Antwort, der Test sah dann `409 ai.configuration_changed` statt `409 assist.not_ready`. Behebung: Die Fälle „running“ der Anforderung und des Wikis warten jetzt, bis die Anfrage des Laufs am Modell steht (`awaitHeldRequest`, gehaltene Anfrage mit dem Latch `entered`); erst danach wird verändert und gelesen. Damit ist der Lauf nachweislich im Zustand „läuft“ und hat den Vergleich vor dem Senden bestanden. In `AssistDocumentsApiTest` gibt es sonst keinen gehaltenen Lauf ohne Wartepunkt (die Prüfung der Wiederholung in `theResultRouteMatchesTheLanguageVersionBeforeTheState` wartet bereits auf `entered`) und keinen Fall „queued“ mit Konfigurationsänderung. Die gehaltenen Läufe in `AiApiTest` und `GitApiTest` nutzen eine eigene Hilfe `awaitHeld`; sie wurden hier nicht durchgesehen, ein Fehler dort ist nicht beobachtet.

**Prüfungen:** Lokal gegen PostgreSQL 16 (nicht die gepinnte Version 18.6, daher kein Nachweis dafür): Gegenprobe auf der alten Fassung mit zwei künstlichen Verzögerungen (400 ms im Worker vor dem Vergleich, 1 s im Test nach der Änderung) reproduziert genau den CI Fehler, rot für Anforderung und Wiki; dieselben Verzögerungen mit der Behebung grün; danach die Verzögerungen entfernt und `aBrokenRecordStandsAtItsPositionInTheChecksOfBothRoutes`, `theTakeOverOfTheRequirementAnswersEveryCaseOfTheSharedCatalog` und `theResultRouteOfTheWikiAnswersEveryCaseOfTheSharedCatalog` einzeln grün. Ohne die Verzögerungen ist der Fehler lokal nicht auslösbar, deshalb gibt es keinen dauerhaft roten Test auf main, nur die dokumentierte Gegenprobe. `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `git diff --check origin/main...HEAD`. Nicht gelaufen: die Vollsuiten (laufen in der CI).

**Review:** Keine getrennte KI Prüfung beauftragt (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197); der Auftrag stammt aus seinem „ja“ im Projektgespräch am 2026-12-18.

**Referenz:** Dieser PR als einziger PR; Ursprung: roter Backend Lauf 50033867539 auf Commit 92b572c (PR #415).

## TASK-165 Befunde F1 bis F3 und Hinweise H1 bis H3 der Codex Prüfung von TASK-163 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-HD-001; ACC-010; DEC-072 (P5), DEC-173, DEC-179 bis DEC-196; docs/REVIEW_TASK-163_PR-409.md; docs/REVIEW_TASK-163_SELF.md; docs/REVIEW_TASK-163_CLAUDE.md; docs/REVIEW_TASK-163_RED_RUNS.md. **Verantwortlich:** claude-20261216-aifix-22. **Abgeschlossen:** 2026-12-17.

**Abnahmekriterien:**
1. F1 bis F3 sind nach ihren Regeln behoben, H1 bis H3 sind erledigt; zu jedem Befund steht in der Übergabe der Lauf, der vorher rot war, und der Lauf, der jetzt grün ist.
2. Die Tests der berührten Klassen laufen lokal; die Vollsuiten und Browserdateien laufen in der CI und in der Codex Prüfung. Die neuen Gegenproben `T165` sind in sauberen Arbeitsbäumen ausgeführt, ihr Ergebnis steht mit Selektor und ID Liste in docs/REVIEW_TASK-165_SELF.md.
3. Die Klassen sind grundsätzlich geschlossen: die Übergabe listet je Befund alle Fälle, Rückwege, Modi und Zellen mit dem Beleg je Variante; jeder Fall der Drahttabelle wird nachweislich ausgeführt; jede Aussage mit „alle“, „nur“ oder „jeder“ ist durch Aufzählung belegt.
4. Vor dem Ergebnis PR stehen eine eigene Gegenprüfung und die Prüfung durch eine getrennte Claude Prüfung gegen den Codex Bericht; deren Befunde sind behoben.

**Umfang:** Behebung von F1 bis F3 und der Hinweise H1 bis H3 aus docs/REVIEW_TASK-163_PR-409.md an den Testwerkzeugen der KI Unterstützung (Drahttabelle `HeldStatementsRejectionOnTheWireTest`, Aufzeichner `HeldStatements`, `DescribeFlowTest`), an README, Javadoc, Regeltexten, Manifest und Selbstprüfung. Im Produktcode ändert sich nichts; keine neuen Anwendungsfälle, keine Migration; die benannten Grenzen F2 und F4 von TASK-160 und F2 von TASK-162 bleiben Grenzen.

**Ergebnis:** Ergebnis PR #415 (Reservierung #413). Nur Testwerkzeuge, Dokumentation und Manifest; kein Produktcode, keine Migration. F1: Ein Partitionstest ordnet jeden Fall der Drahttabelle genau einer von sechs benannten ausführenden Gruppen zu und prüft, dass jede Gruppe in ihrer Testmethode läuft und bis zum Ende durchläuft; der bisher von keiner Gruppe ausgeführte Fall `PreparedStatement.executeQuery(String) after keys` läuft jetzt, es sind 30 Fälle, 112 Lagen, 14 Wege und 6272 Zellen, alle ausgeführt. Neu sind die Wege über `first.getStatement()` je Schließmodus von `getMoreResults(int)` und ein Fall mit drei Ergebnissen für die Sprungidentität. F2: Die volle Aufschlüsselung der 230 Zeilen der Reichweitenmessung in 20 Fällen steht mit den Rohzeilen im Repository (docs/REVIEW_TASK-163_UNREACHED_MAIN.txt), ebenso die tatsächlichen Ausgaben der Gegenproben. F3: Der Auswerter kennt die Buchstaben `z`, `q`, `b` und `e` mit einer Wahrheitstabelle; die Aussagen zum späten `0100E`, zum ersten Aufbau mit 22012 und zu den verworfenen Fenstern sind auf die gemessene Reichweite begrenzt. H1 bis H3: Wortlaut, Sprungidentität und offenes erstes Ergebnis mit Gegenproben, drei isolierte Negativfälle der Paarprüfung für Sitzung, Instanz und Reihenfolge, der Lauf 3 von TASK-162 erklärt, die Proben als docs/probes/*.txt versioniert. Benannte Grenzen: 15 Zellen (30 Züge) bleiben nicht erreicht und stehen als Liste im Test (durch die drei neuen Wege von 12 auf 15 gewachsen); die Reihenfolge der Paare ist nur über die Listenreihenfolge erreichbar; die Zählung gegen die nominale Breite wirkt nur gegen Änderungen der Schleifen; 744 von 1344 Zellen der Wege über `first` laufen wirklich darüber, 600 fallen auf die Anweisung des Falls zurück.

**Prüfungen:** Lokal: `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `python3 -m unittest discover -s tests` (191 Tests), `python3 tools/mutations/run.py --check` (377 Einträge), `git diff --check origin/main...HEAD`; die Tests der berührten Klassen auf PostgreSQL 16.15 (Drahttabelle 15, `DescribeFlowTest` 9, `RejectedExecutionTest` 6, `RecordingTest` 18, `JdbcSurfaceTest` 14, `WireTapTest` 17). Gegenproben: 15 neue `T165` und 70 ältere der berührten Dateien (T157 bis T163), alle erkannt; die Einträge der Drahttabelle nach der letzten Codeänderung erneut (docs/REVIEW_TASK-165_RED_RUNS.md). Rote Läufe vorab in docs/REVIEW_TASK-165_RED_RUNS.md. CI des Ergebnis PR: alle fünf Prüfungen grün (die Prüfung `image` brauchte einen Lauf wegen eines 429 von Maven Central, kein Codefehler). Nicht gelaufen: die Vollsuiten lokal (laufen in der CI) und der volle Lauf der älteren Gegenproben, der nicht Teil des Nachweises ist.

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-165_SELF.md. Codex stand wegen fehlenden Guthabens nicht zur Verfügung; auf Holgers Wunsch prüfte eine getrennte Claude Instanz (docs/REVIEW_TASK-165_CLAUDE.md: nachbessern mit F1 mittel, F2, F3 und H1 bis H5, alle behoben) und danach der fertige Stand (docs/REVIEW_TASK-165_PR-415.md: annehmen, kein neuer Befund). Diese Prüfungen ersetzen Codex und sind keine unabhängige Instanz im Sinne von DEC-040.

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „abgenommen“ gemeinsam für TASK-160 bis TASK-165; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #413 (dcdfdf8), Ergebnis #415 (92b572c), Abschluss mit diesem PR; DEC-196; Folgeaufgabe aus docs/REVIEW_TASK-163_PR-409.md.

## TASK-163 Befunde F1 und F3 und Hinweise H4 und H5 der Codex Prüfung von TASK-162 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-HD-001; ACC-010; DEC-072 (P5), DEC-173, DEC-179 bis DEC-194; docs/REVIEW_TASK-162_PR-407.md; docs/REVIEW_TASK-162_SELF.md; docs/REVIEW_TASK-162_CLAUDE.md; docs/REVIEW_TASK-162_RED_RUNS.md. **Verantwortlich:** claude-20261216-aifix-21. **Abgeschlossen:** 2026-12-16.

**Abnahmekriterien:**
1. F1 und F3 sind nach ihren Regeln behoben, F2 ist nach Regel 6 als Grenze festgehalten und getestet, H4 und H5 sind erledigt; zu jedem Befund steht in der Übergabe der Lauf, der vorher rot war, und der Lauf, der jetzt grün ist.
2. Die Tests der berührten Klassen laufen lokal; die Vollsuiten und Browserdateien laufen in der CI und in der Codex Prüfung. Die neuen Gegenproben `T163` sind in sauberen Arbeitsbäumen ausgeführt, ihr Ergebnis steht mit Selektor und ID Liste in docs/REVIEW_TASK-163_SELF.md; der volle Lauf der älteren aktiven Einträge ist nicht Teil dieses Nachweises.
3. F1 und F3 sind grundsätzlich geschlossen: Die Übergabe listet je Befund alle Züge, Rückwege, Schließmodi, Ergebnisse und Paare mit dem Beleg je Variante, und jede Aussage mit „alle“, „nur“ oder „jeder“ ist durch Aufzählung belegt; was nicht modelliert wird (F2), ist als Grenze benannt und getestet.
4. Vor dem Ergebnis PR stehen eine eigene Gegenprüfung und die Prüfung durch eine getrennte Claude Prüfung gegen den Codex Bericht; deren Befunde sind behoben.

**Umfang:** Behebung von F1 und F3 und der Hinweise H4 und H5 aus docs/REVIEW_TASK-162_PR-407.md an den Testwerkzeugen der KI Unterstützung (Drahttabelle `HeldStatementsRejectionOnTheWireTest`, Aufzeichner `HeldStatements`, Mehrteiler Nachweis in `DescribeFlowTest`), an README, Javadoc, Regeltexten, Manifest und Selbstprüfung; F2 als benannte Grenze mit Texten und je einem festhaltenden Test. Im Produktcode ändert sich nichts; keine neuen Anwendungsfälle, keine Migration; die Grenzen F2 und F4 von TASK-160 bleiben Grenzen; H1 der Prüfung von TASK-153 bleibt bei TASK-151.

**Ergebnis:** Ergebnis PR #409 (Reservierung #408). Nur Testwerkzeuge, Dokumentation und Manifest; kein Produktcode, keine Migration. F1: In der Drahttabelle ist der vorbereitende Zug vom gemessenen Zug getrennt, das Messfenster öffnet vor dem Rückweg; der erreichte Index von Ergebnissprüngen wird geprüft, das gehaltene erste Ergebnis nach `KEEP_CURRENT_RESULT` und der alte Schlüsselcursor haben eigene Drahtfenster, der Schließmodus `CLOSE_ALL_RESULTS` ist abgedeckt. Die Reichweite auf main wurde gemessen (115 von 567 Zellen je Zug nie erreicht). F3: Der Mehrteiler Nachweis nutzt zwei erzwungene Paare aus `P` und `D` mit ihren Texten und eine positive Aussage zum Leerraum im Literal, dazu fünf Negativfälle. F2 ist als benannte Grenze festgehalten (die Überladungstabelle `OUTCOMES` gilt nur für die 26 Textsignaturen, einfache `Statement` Überladungen, leere Listen, gültige Schlüsselwerte, `null` und fehlgeschlagene Stapel ohne Schlüssel), mit je einem festhaltenden Test. H4 und H5: Texte und Nachweise zu den Läufen der Gegenproben, den Zahlen der Selbstprüfung von TASK-161 und der Kopie der Probe berichtigt. Eine getrennte Claude Prüfung (docs/REVIEW_TASK-163_CLAUDE.md) fand weitere Punkte, darunter C1 zum fehlgeschlagenen Stapel mit echtem Schlüsselcursor, alle behoben. Die Codex Prüfung (docs/REVIEW_TASK-163_PR-409.md: nachbessern F1 bis F3, H1 bis H3) wurde in TASK-165 behoben.

**Prüfungen:** Lokal: Tests der berührten Klassen als Ganzes auf PostgreSQL 16.15, `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `git diff --check origin/main...HEAD`; 15 neue Gegenproben `T163` in sauberen Arbeitsbäumen ausgeführt und alle erkannt (Selektor und ID Liste in docs/REVIEW_TASK-163_SELF.md, rote Läufe in docs/REVIEW_TASK-163_RED_RUNS.md), Manifest 362 aktive und 24 ausgemusterte Einträge. CI des Ergebnis PR: alle fünf Prüfungen grün. Nicht Teil des Nachweises: der volle Lauf der älteren Gegenproben. Grenze, die TASK-165 danach aufgedeckt hat: Ein Fall der Drahttabelle lief in keiner Gruppe (4620 von 4796 Zellen), die Aufschlüsselung der Reichweitenmessung nannte 158 statt 230 Zeilen; beides ist in TASK-165 behoben.

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-163_SELF.md, getrennte Claude Prüfung docs/REVIEW_TASK-163_CLAUDE.md (Befunde behoben), Codex Prüfung docs/REVIEW_TASK-163_PR-409.md (nachbessern, Behebung in TASK-165).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „abgenommen“ gemeinsam für TASK-160 bis TASK-165; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #408, Ergebnis #409, Abschluss mit diesem PR; DEC-194; Folgeaufgabe TASK-165 (DEC-196).

## TASK-162 Befunde F1 bis F3 und Hinweise H1 bis H5 der Codex Prüfung von TASK-161 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-HD-001; ACC-010; DEC-072 (P5), DEC-173, DEC-179 bis DEC-193; docs/REVIEW_TASK-161_PR-405.md; docs/REVIEW_TASK-161_SELF.md; docs/REVIEW_TASK-161_CLAUDE.md; docs/REVIEW_TASK-161_RED_RUNS.md. **Verantwortlich:** claude-20261215-aifix-20. **Abgeschlossen:** 2026-12-15.

**Abnahmekriterien:**
1. F1 bis F3 sind nach ihren Regeln behoben, H1 bis H5 sind erledigt; zu jedem Befund steht in der Übergabe der Lauf, der vorher rot war, und der Lauf, der jetzt grün ist.
2. Die Tests der berührten Klassen laufen lokal; die Vollsuiten und Browserdateien laufen in der CI und in der Codex Prüfung. Die neuen Gegenproben `T162` sind in sauberen Arbeitsbäumen ausgeführt, ihr Ergebnis mit Selektor und ID Liste steht in docs/REVIEW_TASK-162_SELF.md; der volle Lauf der älteren aktiven Einträge des Manifests ist nicht Teil dieses Nachweises, in der CI läuft nur die Manifestprüfung und Codex wendet keine Änderungen an Quelldateien an. Wo ältere Aufgaben (bis TASK-161) den Lauf der Gegenproben der CI oder der Codex Prüfung zuschreiben, gilt stattdessen dieser Satz.
3. F1 bis F3 sind grundsätzlich geschlossen: Die Übergabe listet je Befund alle Ausführungsarten, Ablehnungsstellen, Rückwege, Parse Instanzen und Sitzungen mit dem Beleg je Variante, und jede Aussage mit „alle“, „nur“ oder „jeder“ ist durch Aufzählung belegt; was nicht modelliert wird (F2 und F4 von TASK-160, mehrere SQL Teile, falls Grenze), ist als Grenze benannt und getestet.
4. Vor dem Ergebnis PR stehen eine eigene Gegenprüfung (docs/REVIEW_TASK-162_SELF.md) und die Prüfung durch eine getrennte Claude Prüfung gegen den Codex Bericht; deren Befunde sind behoben.

**Umfang:** Behebung von F1 bis F3 und der Hinweise H1 bis H5 aus docs/REVIEW_TASK-161_PR-405.md an den Testwerkzeugen der KI Unterstützung (Aufzeichner `HeldStatements`, Drahttests, Buchführung des Durchlaufs in `JdbcSurfaceTest`, Messung am Draht `WireTap`), an Vertrag, README, Regeltexten, Manifest und Selbstprüfung. Im Produktcode ändert sich nichts; keine neuen Anwendungsfälle, keine Migration; H1 der Prüfung von TASK-153 bleibt bei TASK-151. Die Grenzen F2 und F4 von TASK-160 bleiben Grenzen (Holgers Wahl bei TASK-161).

**Ergebnis:** Ergebnis PR #407 (Reservierung #406). Nur Testwerkzeuge, Dokumentation und Manifest; kein Produktcode, keine Migration. F1: Der Drahttest der Verweigerung je Rückweg vergleicht den Text jedes `E` mit der Aufzeichnung, verlangt null `E` bei Verweigerung und hat eine lesbare Kontrolle mit geholter Zeile; 22 Fälle, vier Lagen der Aufzeichnung, sieben Rückwege und drei Züge (1701 Zellen). F2: Die Klasse der Ablehnungs- und Rückwege (Stapel mit Schlüsseln, Callable mit OUT Ergebnissen, `getMoreResults` mit Schließmodus, `Statement` Überladungen, Serverfehler mit SQLSTATE) ist aufgezählt und mit Tabelle der Überladungen belegt; der Wortlaut in README und Kommentaren ist angepasst. F3: Die Ausnahme für beschreibende Methoden ist an die aktuelle Parse Instanz derselben Sitzung gebunden (Fälle: ersetzt, geschlossen, andere Verbindung, mehrere Teile, Semikolon im Literal). H1 bis H5: Texte und Nachweise zur Sitzungsmodellierung und zum Namen des Treibers, zum Wortlaut zum Plan, zur Zahl der Gegenproben mit Selektor und ID Liste, die vollen Texte der ausgemusterten Einträge und das Entfernen lokaler Projektpfade. Benannte Abweichungen: Der Durchlauf über alle JDBC Methoden bekommt die gezielten Folgen nicht (sie stehen in der Drahttabelle), und für F2 gibt es keinen roten Lauf auf main, weil dort das Verhalten schon stimmte. Die Codex Prüfung (docs/REVIEW_TASK-162_PR-407.md: nachbessern, F1 und F3 behoben in TASK-163, F2 als Grenze) ist abgearbeitet.

**Prüfungen:** Lokal: Tests der berührten Klassen als Ganzes auf PostgreSQL 16.15, `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `git diff --check origin/main...HEAD`; Gegenproben auf dem Stand nach der getrennten Prüfung: 53 Einträge (`T162-`, `T161-F1`, `T161-F2`, `T161-F3`, `T160-F1-wire`, `T160-F1-c1`, `T160-H4`, `T159-F2-wire`, `T158-F2.3-record-after-call`) und danach die zwölf `T162-F1` Einträge, alle erkannt (Ergebnis je Eintrag in docs/REVIEW_TASK-162_SELF.md), Manifest 347 aktive und 24 ausgemusterte Einträge. Rote Läufe in docs/REVIEW_TASK-162_RED_RUNS.md (F3 vier von sechs Tests rot auf main). CI des Ergebnis PR: alle fünf Prüfungen grün. Nicht Teil des Nachweises: der volle Lauf der älteren Gegenproben.

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-162_SELF.md, getrennte Claude Prüfung docs/REVIEW_TASK-162_CLAUDE.md (keine Verhaltensfehler, Lücken im Nachweis geschlossen), Codex Prüfung docs/REVIEW_TASK-162_PR-407.md (nachbessern, Behebung in TASK-163).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „abgenommen“ gemeinsam für TASK-160 bis TASK-165; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #406, Ergebnis #407, Abschluss mit diesem PR; DEC-193; Folgeaufgabe TASK-163 (DEC-194).

## TASK-161 Befunde F1 und F3 der Codex Prüfung von TASK-160 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-HD-001; ACC-010; DEC-072 (P5), DEC-173, DEC-179 bis DEC-192; docs/REVIEW_TASK-160_PR-403.md; docs/REVIEW_TASK-160_SELF.md; docs/REVIEW_TASK-160_CLAUDE.md; docs/REVIEW_TASK-160_CLAUDE_RECHECK.md. **Verantwortlich:** claude-20261215-aifix-19. **Abgeschlossen:** 2026-12-15.

**Abnahmekriterien:**
1. F1 und F3 sind nach ihren Regeln behoben, F2 und F4 sind nach den Regeln 4 und 5 als Grenzen festgehalten und getestet, H1 bis H4 sind erledigt; zu jedem Befund steht in der Übergabe der Lauf, der vorher rot war, und der Lauf, der jetzt grün ist.
2. Die Tests der berührten Klassen laufen lokal; die Vollsuiten und Browserdateien laufen in der CI und in der Codex Prüfung. Die neuen Gegenproben `T161` sind in sauberen Arbeitsbäumen ausgeführt, ihr Ergebnis steht in docs/REVIEW_TASK-161_SELF.md; der volle Lauf der älteren aktiven Einträge des Manifests ist nicht Teil dieses Nachweises, in der CI läuft nur die Manifestprüfung und Codex wendet keine Änderungen an Quelldateien an. Wo ältere Aufgaben (bis TASK-160) den Lauf der Gegenproben der CI oder der Codex Prüfung zuschreiben, gilt stattdessen dieser Satz.
3. F1 und F3 sind grundsätzlich geschlossen: Die Übergabe listet je Befund alle Ausführungsarten, Ablehnungsstellen, Rückwege, Reihenfolgen und Kennungen mit dem Beleg je Variante, und jede Aussage mit „alle“, „nur“ oder „jeder“ ist durch Aufzählung belegt; was nicht modelliert wird (F2, F4), ist als Grenze benannt und getestet.
4. Vor dem Ergebnis PR stehen eine eigene Gegenprüfung (docs/REVIEW_TASK-161_SELF.md) und die Prüfung durch eine getrennte Claude Prüfung gegen den Codex Bericht; deren Befunde sind behoben.

**Umfang:** Behebung von F1 und F3 und der Hinweise H1 bis H4 aus docs/REVIEW_TASK-160_PR-403.md an den Testwerkzeugen der KI Unterstützung (Aufzeichner `HeldStatements`, Buchführung des Durchlaufs in `JdbcSurfaceTest`, Messung am Draht `WireTap` nur soweit F3 sie braucht), an Vertrag, README und Regeltexten; F2 und F4 als benannte Grenzen mit je einem Test, der den beschriebenen Zustand festhält. Im Produktcode ändert sich nichts; keine neuen Anwendungsfälle, keine Migration; H1 der Prüfung von TASK-153 bleibt bei TASK-151.

**Ergebnis:** Ergebnis PR #405 (Reservierung #404). Nur Testwerkzeuge, Dokumentation und Manifest; kein Produktcode, keine Migration. F1: Die Öffnung einer Ausführung im Aufzeichner `HeldStatements` ändert sich erst, nachdem der Treiber die Ausführung angenommen hat; das gilt für alle Arten der Ausführung, Stellen der Ablehnung (SQLSTATE 42809, 0A000, 0100E, Serverfehler) und Wege, auf denen ein früheres Ergebnis erneut herausgegeben wird, an `Statement`, `PreparedStatement` und `CallableStatement`. F3: Die Ausnahme für beschreibende Methoden wird nur für ein `P` und ein folgendes `D` derselben Anweisungskennung gewährt, `UNKNOWN` ist eine Verletzung (beide Reihenfolgen, gleiche und verschiedene Kennung, ein Name mit zwei Texten, mehrere Beschreibungen). F2 und F4 sind als benannte Grenzen mit je einem festhaltenden Test eingetragen. H1 bis H4: der Satz im Vertrag zu fremden Läufen, die README zu Vorgaben im Plan und `VOLATILE`, das Javadoc der Typabfrage und die Zuordnung der neuen Gegenproben. Eine getrennte Claude Prüfung (docs/REVIEW_TASK-161_CLAUDE.md, C1 bis C5, N1 bis N4) ist abgearbeitet. Die Codex Prüfung (docs/REVIEW_TASK-161_PR-405.md: nachbessern) führte zu TASK-162.

**Prüfungen:** Lokal: Tests der berührten Klassen als Ganzes auf PostgreSQL 16.15, `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `git diff --check origin/main...HEAD`; 14 neue Gegenproben `T161` mit den umgestellten und berührten älteren Einträgen der Öffnung in sauberen Arbeitsbäumen, alle erkannt; Manifest 326 aktive und 24 ausgemusterte Einträge. Rote Läufe in docs/REVIEW_TASK-161_RED_RUNS.md (F1 auf main, C1 auf der ersten Fassung, F3 an zwei Fällen). CI des Ergebnis PR: alle fünf Prüfungen grün (nach einem Lauf wegen eines 429 von Maven Central). Nicht Teil des Nachweises: der volle Lauf der älteren Gegenproben. Grenzen: Ein Ersatz allein von `getGeneratedKeys` mit Spalten nach einer Ausnahme ist im Code berücksichtigt, in dieser Aufgabe aber irrtümlich als nicht erreichbar eingeschätzt (berichtigt in TASK-162); die Gleichwertigkeit der drei ausgemusterten Einträge von TASK-160 für die Zusage „immer“ ist nicht bewiesen und steht so im Manifest.

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-161_SELF.md, getrennte Claude Prüfung docs/REVIEW_TASK-161_CLAUDE.md (Befunde behoben), Codex Prüfung docs/REVIEW_TASK-161_PR-405.md (nachbessern, Behebung in TASK-162).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „abgenommen“ gemeinsam für TASK-160 bis TASK-165; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #404, Ergebnis #405, Abschluss mit diesem PR; DEC-192; Folgeaufgabe TASK-162 (DEC-193).

## TASK-160 Befunde der Codex Prüfung von TASK-159 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-HD-001; ACC-010; DEC-072 (P5), DEC-173, DEC-179 bis DEC-191; docs/REVIEW_TASK-159_PR-401.md; docs/REVIEW_TASK-159_SELF.md; docs/REVIEW_TASK-159_CLAUDE.md; docs/REVIEW_TASK-159_CLAUDE_RECHECK.md; docs/AI_USE_CASES.md (Prüffälle A04, A05, A09, A15). **Verantwortlich:** claude-20261214-aifix-18. **Abgeschlossen:** 2026-12-14.

**Abnahmekriterien:**
1. Jeder Befund ist nach seiner Regel behoben; zu jedem steht in der Übergabe der Lauf, der vorher rot war, und der Lauf, der jetzt grün ist.
2. Die Tests der berührten Klassen laufen lokal; die Vollsuiten und Browserdateien laufen in der CI und in der Codex Prüfung. Die neuen Gegenproben `T160` sind in sauberen Arbeitsbäumen ausgeführt, ihr Ergebnis steht in docs/REVIEW_TASK-160_SELF.md; der volle Lauf der älteren aktiven Einträge des Manifests ist nicht Teil dieses Nachweises, in der CI läuft nur die Manifestprüfung und Codex wendet keine Änderungen an Quelldateien an. Wo ältere Aufgaben (bis TASK-159) in ihrem Abnahmekriterium 2 den Lauf der Gegenproben der CI oder der Codex Prüfung zuschreiben, gilt stattdessen dieser Satz.
3. Jede Befundklasse ist grundsätzlich geschlossen: Die Übergabe listet je Befund alle Zustände, Schreibweisen und Einstiegspunkte der Klasse mit dem Beleg je Variante, und jede Aussage mit „alle“, „nur“ oder „jeder“ ist durch Aufzählung belegt.
4. Vor dem Ergebnis PR stehen eine eigene Gegenprüfung (docs/REVIEW_TASK-160_SELF.md) und die Prüfung durch eine getrennte Claude Prüfung gegen den Codex Bericht; deren Befunde sind behoben.

**Umfang:** Behebung aller Befunde und Hinweise aus docs/REVIEW_TASK-159_PR-401.md an den Testwerkzeugen der KI Unterstützung (Aufzeichner `HeldStatements`, Messung am Draht `WireTap` und die Buchführung des Durchlaufs, Lesebericht `ReadsSql` und `ReadsReport`, Typabfrage `TypeLookup`), an Vertrag, README und Regeltexten von TASK-159 sowie an den Abnahmekriterien. Im Produktcode ändert sich nichts, es sei denn, ein Befund erzwingt es; keine neuen Anwendungsfälle, keine Freigabe oder Veröffentlichung durch KI, keine Migration; H1 der Prüfung von TASK-153 bleibt bei TASK-151.

**Ergebnis:** Ergebnis PR #403 (Reservierung #402). Nur Testwerkzeuge, Dokumentation und Manifest; kein Produktcode, keine Migration. F1: `WireTap` bindet jede Ausführung (`Execute`) an Portal und SQL Text der Anweisung, die Fortsetzung eines vor der Aufzeichnung gebundenen Portals ist ein sichtbares Ereignis und eine Verletzung, alle 14 Nachrichtentypen des Frontend Protokolls stehen mit ihrer Klasse in einer Tabelle mit Vollständigkeitstest; der Durchlauf über alle JDBC Methoden hat ein Subjekt mit offenem Cursor. F2: `ReadsSql` liest durch Leerraum mit Zeilenwechsel fortgesetzte Zeichenkettenliterale wie der Scanner des Servers (alle 11111 Trenntexte gegen den Server geprüft) und setzt den `UESCAPE` Wert aus allen Teilen zusammen; die Plan Gegenprobe meldet volatile Systemfunktionen aus dem Katalog. H1: Die Zusage des technischen Fehlers (500) ist auf eine vorhandene, noch nicht abgelaufene Zeile bezogen, die Aussage zum eigenen Grund eines Laufs auf passende Zuordnung von Objekt und Sprachfassung. H2: Die Typabfrage verlangt `$1` bis `$n` lückenlos. H3: Abnahmekriterium 2 nennt Lauf und Quelle der Gegenproben. H4: Die Ausnahme für beschreibende Methoden folgt dem beobachteten Ablauf. Die getrennte Claude Prüfung (docs/REVIEW_TASK-160_CLAUDE.md und docs/REVIEW_TASK-160_CLAUDE_RECHECK.md: C1, C2, H1 bis H3) ist abgearbeitet. Die Codex Prüfung (docs/REVIEW_TASK-160_PR-403.md: nachbessern) führte zu TASK-161, dort wurden F1 und F3 behoben und F2 und F4 als Grenzen festgehalten. Benannte Grenzen: Der Leser folgt PostgreSQL 18 beim vertikalen Tabulator (auf dem lokalen 16er lässt die Gleichheitsprobe diese Formen aus, ein serverunabhängiger Test hält sie fest); die Liste der schreibenden Systemfunktionen im Leser ist eine benannte Handliste.

**Prüfungen:** Lokal: Tests aller berührten Klassen als Ganzes (159 Tests auf PostgreSQL 16.15), `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `git diff --check origin/main...HEAD`; 44 neue Gegenproben `T160` und 76 ältere Einträge der berührten Dateien in sauberen Arbeitsbäumen, alle erkannt. Rote Läufe vorab: sechs Tests auf main, für C1 drei Tests und der Durchlauf mit 42 Verletzungen. CI des Ergebnis PR: alle fünf Prüfungen grün (nach einem Lauf wegen eines 429 von Maven Central). Nicht Teil des Nachweises: der volle Lauf der älteren Gegenproben, der in der CI nur als Manifestprüfung läuft.

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-160_SELF.md, getrennte Claude Prüfung docs/REVIEW_TASK-160_CLAUDE.md mit Nachprüfung docs/REVIEW_TASK-160_CLAUDE_RECHECK.md (Befunde behoben), Codex Prüfung docs/REVIEW_TASK-160_PR-403.md (nachbessern, Behebung in TASK-161).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „abgenommen“ gemeinsam für TASK-160 bis TASK-165; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #402 (8bca182), Ergebnis #403, Abschluss mit diesem PR; DEC-191; Folgeaufgabe TASK-161 (DEC-192).

## TASK-159 Befunde der Codex Prüfung von TASK-158 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-HD-001; ACC-010; DEC-072 (P5), DEC-173, DEC-179 bis DEC-190; docs/REVIEW_TASK-158_PR-399.md; docs/REVIEW_TASK-158_SELF.md; docs/REVIEW_TASK-158_CLAUDE.md; docs/AI_USE_CASES.md (Prüffälle A04, A05, A09, A15). **Verantwortlich:** claude-20261210-aifix-17. **Abgeschlossen:** 2026-12-14.

**Abnahmekriterien:**
1. Jeder Befund ist nach seiner Regel behoben; zu jedem steht in der Übergabe der Lauf, der vorher rot war, und der Lauf, der jetzt grün ist.
2. Die Tests der berührten Klassen laufen lokal; die Vollsuiten und Browserdateien laufen in der CI und in der Codex Prüfung. Die neuen Gegenproben `T159` sind in sauberen Arbeitsbäumen ausgeführt, ihr Ergebnis steht in docs/REVIEW_TASK-159_SELF.md; der volle Lauf der älteren aktiven Einträge des Manifests ist nicht Teil dieses Nachweises, in der CI läuft nur die Manifestprüfung und Codex wendet keine Änderungen an Quelldateien an (Codex Prüfung von TASK-159, H3, und getrennte Claude Prüfung von TASK-160, C2).
3. Jede Befundklasse ist grundsätzlich geschlossen: Die Übergabe listet je Befund alle Zustände, Schreibweisen und Einstiegspunkte der Klasse mit dem Beleg je Variante, und jede Aussage mit „alle“, „nur“ oder „jeder“ ist durch Aufzählung belegt.
4. Vor dem Ergebnis PR stehen eine eigene Gegenprüfung (docs/REVIEW_TASK-159_SELF.md) und die Prüfung durch eine getrennte Claude Prüfung gegen den Codex Bericht; deren Befunde sind behoben.

**Umfang:** Behebung aller Befunde und Hinweise aus docs/REVIEW_TASK-158_PR-399.md an den Anwendungsfällen der KI Unterstützung: Modul `assist` (gespeicherte Bezüge von Anforderungsübernahme und Wiki Ergebnis), Modul `ai` (Laufabruf), Testwerkzeuge (Aufzeichner `HeldStatements`, Lesebericht `ReadsSql` und `ReadsReport`, Planleser), Vertrag, README, Aufgabenboard und Selbstprüfung von TASK-158. Keine neuen Anwendungsfälle, keine Freigabe oder Veröffentlichung durch KI, keine Migration; H1 der Prüfung von TASK-153 bleibt bei TASK-151.

**Ergebnis:** Ergebnis PR #401 (Reservierung #400). Im Hauptcode ändern sich nur `StoredReferences.absent` und Kommentare der beiden Leser; alles andere betrifft Prüfwerkzeuge, Vertrag, README und Berichte; ohne Migration. F1: `StoredReferences.absent` ist nur noch `node == null`; fehlender Schlüssel, JSON null, jeder andere Typ und ein falsches `sources` sind 500, nur eine fehlende oder abgelaufene Zeile bleibt 409 (19 Zustände an beiden Routen für drei Läufe). F2: `JdbcSurface` leitet Verweigerung und Beobachtung aus allen JDBC Schnittstellen ab, gemessen wird am Draht (`WireTap`), `JdbcSurfaceTest` ruft jede öffentliche Methode auf. F3: `ReadsSql` löst `U&"..."` mit `UESCAPE`, Ersatzpaaren und 63 Byte Kürzung wie der Server, Plan Gegenprobe für flüchtige Funktionen. H1 bis H3: Regeltexte, Richtung der Cursorfälle, Zählungen. Eigene Gegenprüfung docs/REVIEW_TASK-159_SELF.md, getrennte Claude Prüfung mit Nachprüfung (C1, C2, H1 bis H5, N1, N2 behoben). Die Codex Prüfung (docs/REVIEW_TASK-159_PR-401.md) empfahl nachbessern; Behebung in TASK-160.

**Prüfungen:** Lokal: Repository Prüfungen, `python3 -m unittest discover -s tests -v` (191 Tests), `git diff --check origin/main...HEAD`; die berührten Backend Klassen als Ganzes auf PostgreSQL 16 (unter anderem `JdbcSurfaceTest` 11, `WireTapTest` 6, `ReadsReportTest` 15, `StoredReferencesTest` 8, `AssistDocumentsApiTest` 38, `AssistApiTest` 26, `AiApiTest` 44). Gegenproben: 54 neue `T159-*` in sauberen Worktrees, alle zuletzt gefangen; `tools/mutations/run.py --check` bestätigt 268 aktive Einträge; die älteren Gegenproben wurden nicht erneut ausgeführt. Nicht gelaufen: Vollsuiten, übrige Browserdateien und der volle Lauf der älteren Gegenproben (CI und Codex Prüfung).

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-159_SELF.md; getrennte Claude Prüfung docs/REVIEW_TASK-159_CLAUDE.md mit Nachprüfung docs/REVIEW_TASK-159_CLAUDE_RECHECK.md; Codex Prüfung docs/REVIEW_TASK-159_PR-401.md (nachbessern F1, F2, H1 bis H4; Behebung in TASK-160).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #400, Ergebnis #401 (e584e98), Abschluss mit diesem PR; DEC-190; Folgeaufgabe TASK-160 (DEC-191).

## TASK-158 Befunde der Codex Prüfung von TASK-157 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-HD-001; ACC-010; DEC-072 (P5), DEC-173, DEC-179 bis DEC-189; docs/REVIEW_TASK-157_PR-397.md; docs/REVIEW_TASK-157_SELF.md; docs/REVIEW_TASK-157_CLAUDE.md; docs/AI_USE_CASES.md (Prüffälle A04, A05, A09, A15). **Verantwortlich:** claude-20261209-aifix-16. **Abgeschlossen:** 2026-12-10.

**Abnahmekriterien:**
1. Jeder Befund ist nach seiner Regel behoben; zu jedem steht in der Übergabe der Lauf, der vorher rot war (oder die ausgeführte Gegenprobe, wo main grün war), und der Lauf, der jetzt grün ist.
2. Die Tests der geänderten Klassen und Browserdateien und die Repository Prüfungen laufen, dazu die ausgeführten Gegenproben der betroffenen Bereiche; die Vollsuiten laufen in der CI und in der Codex Prüfung.
3. Jede Befundklasse ist grundsätzlich geschlossen: Die Übergabe listet je Befund alle Wege der Klasse mit dem Beleg je Variante.
4. Vor dem Ergebnis PR steht eine eigene Gegenprüfung (docs/REVIEW_TASK-158_SELF.md) und die Prüfung durch eine getrennte Claude Prüfung gegen den Codex Bericht; deren Befunde sind behoben.

**Umfang:** Behebung aller offenen Befunde und Hinweise aus docs/REVIEW_TASK-157_PR-397.md an den Anwendungsfällen der KI Unterstützung: Modul `ai` (Konfigurationsvektor, Statistik, Zeitgrundlage), Modul `assist` (gespeicherte Bezüge, Fehlerpriorität der Anforderungsübernahme), Testwerkzeuge (Lesebericht, Sperrgraph, Entzugsmatrix, Testersatz und Binder, Rohfälle), Vertrag, README und Gegenproben. Keine neuen Anwendungsfälle, keine Freigabe oder Veröffentlichung durch KI, keine Migration; H1 der Prüfung von TASK-153 bleibt bei TASK-151.

**Ergebnis:** Ergebnis PR #399 (Reservierung #398). Im Hauptcode ändert sich nur die Beschreibung von `AiStore.configurationVector`; die Befunde betrafen Nachweise, Prüfwerkzeuge, Testersatz und Textaussagen; ohne Migration. F2.1: Katalog `ConfigurationChanges` (fünf Änderungsarten, sechs Haltepunkte) für Ticket (90 Fälle) und Dokumente (60 Fälle), Verwaltungstest mit Entfernen des Zugangs und erneutem Speichern. F2.2: Sperrgraph an die geprüfte Aktion gebunden, später Inhalt aller sieben Pfade. F2.3: `ReadsSql` als Leser mit Gegenprobe am Plan und Formenkatalog in sechs Schreibweisen, Aufzeichnung beobachtet oder verweigert jedes JDBC Objekt. F3: Fehlerpriorität bei vorgezogener Entwertung. F4: UTC Tageswechsel mit verstellter Prozessuhr. F6: `before` rundet wie der Treiber, exakte `long`, Vertrag wie README. H2: Ergebnisliste der Gegenproben mit IDs. Getrennte Claude Prüfung docs/REVIEW_TASK-158_CLAUDE.md (C1 bis C4, H1 bis H6 behoben, 17 neue Gegenproben). Die Codex Prüfung (docs/REVIEW_TASK-158_PR-399.md) empfahl nachbessern; Behebung in TASK-159.

**Prüfungen:** Lokal: Repository Prüfungen, `python3 -m unittest discover -s tests -v` (191 Tests), `git diff --check origin/main...HEAD`; ganze Klassen `AiApiTest` 44, `AssistApiTest` 26, `AssistDocumentsApiTest` 34, `ReadsReportTest` 15, `ReadsReportFormsTest` 3, `HeldStatementsRecordingTest` 9, `HeldStatementsLockTest` 2; Browserdatei assist-cases (14), `npm run verify`; `python3 tools/mutations/run.py --check` (215 Einträge). Gegenproben in sauberen Worktrees: 48 `T158-*` und 116 ältere Einträge, alle gefangen. Nicht gelaufen lokal: Vollsuiten (CI und Codex), echte Anbieter (TASK-128).

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-158_SELF.md; getrennte Claude Prüfung docs/REVIEW_TASK-158_CLAUDE.md; Codex Prüfung docs/REVIEW_TASK-158_PR-399.md (nachbessern F1 bis F3, H1 bis H3; Behebung in TASK-159).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #398, Ergebnis #399 (e8dc320), Abschluss mit diesem PR; DEC-189; Folgeaufgabe TASK-159 (DEC-190).

## TASK-157 Befunde der Codex Prüfung von TASK-155 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-REQ-002, REQ-HD-001; ACC-010; DEC-072 (P5), DEC-173, DEC-179 bis DEC-188; docs/REVIEW_TASK-155_PR-393.md; docs/REVIEW_TASK-155_SELF.md; docs/AI_USE_CASES.md (Prüffälle A04, A05, A09, A15). **Verantwortlich:** claude-20261208-aifix-15. **Abgeschlossen:** 2026-12-09.

**Abnahmekriterien:**
1. Jeder Befund ist nach seiner Regel behoben; zu jedem steht in der Übergabe der Lauf, der vorher rot war (oder die ausgeführte Gegenprobe, wo main grün war), und der Lauf, der jetzt grün ist.
2. Die Tests der geänderten Klassen und Browserdateien und die Repository Prüfungen laufen, dazu die ausgeführten Gegenproben der betroffenen Bereiche; die Vollsuiten laufen in der CI und in der Codex Prüfung.
3. Jede Befundklasse ist grundsätzlich geschlossen: Die Übergabe listet je Befund alle Wege dieser Klasse mit dem Beleg je Variante.
4. Vor dem Ergebnis PR steht eine eigene Gegenprüfung (docs/REVIEW_TASK-157_SELF.md) und die Prüfung durch eine getrennte Claude Prüfung gegen den Codex Bericht; deren Befunde sind behoben.

**Umfang:** Behebung aller Befunde und Hinweise aus docs/REVIEW_TASK-155_PR-393.md an den Anwendungsfällen der KI Unterstützung: Modul `ai` (Eintrag und Vergleich der Konfiguration beim Start, Altersregel, Abbruch, Deaktivierung, Statistik), Modul `assist` (gespeicherte Bezüge, Anforderungsprüfung), Testwerkzeuge (Lesebericht, Entzugsmatrix, Testersatz und Binder, Rohfälle), Vertrag, README und Gegenproben. Keine neuen Anwendungsfälle, keine Freigabe oder Veröffentlichung durch KI, keine Migration; H1 der Prüfung von TASK-153 bleibt bei TASK-151.

**Ergebnis:** Ergebnis PR #397 (Reservierung #395), ohne Migration. F2: Die Konfigurationsgrenze des Starts ist eine letzte Abfrage über alle Versionen und Zähler (`AiStore.configurationVector`), die Entzugsmatrix prüft Sperrgraph, Zeilenzahl und Inhalt der späten Antworten, `ReadsReport` liest SQL als Text. F3: `null` bei `version` einer aktuellen Revision ist an Laufabruf und Übernahme ein technischer Fehler, mit vollständiger Nullmatrix. F4: Alter und alle Zeiten von `ai_run` kommen aus der Datenbankuhr, `failOpenOf` rechnet nach der Zeilensperre, der Abbruch eines alten wartenden Laufs schreibt das Ende. F6: Jahr null und Endpunkte des Cursors, Grenzen von `limit`, Zahlentoken im Testersatz wie am Server, README und Vertrag. H2, H3: Schichtname und 503 Codes. Benannte Grenzen: Die Konfigurationsgrenze setzt voraus, dass jede Änderung einen gelesenen Zähler erhöht; die Ablaufzeit eines Vorschlags kommt aus der Uhr des Prozesses; der Lesebericht prüft Text und Stapel, nicht den Inhalt einer Datenbankfunktion. Eigene Gegenprüfung docs/REVIEW_TASK-157_SELF.md, getrennte Claude Prüfung docs/REVIEW_TASK-157_CLAUDE.md (C1 bis C3, H1 bis H3 behoben). Die Codex Prüfung (docs/REVIEW_TASK-157_PR-397.md) empfahl nachbessern; Behebung in TASK-158.

**Prüfungen:** Lokal: Repository Prüfungen, `git diff --check`; ganze Klassen `AiApiTest` 43, `AssistDocumentsApiTest` 34, `AssistApiTest` 26, `ReadsReportTest` 12, `HeldStatementsLockTest` 1, `StoredReferencesTest` 8, `PortAnswersAtTheCheckTest` 3; Browserdateien assist-cases, ai, ai-assist, ai-documents (124); `npm run verify`. Gegenproben: 22 neue Einträge (21 gefangen, einer überlebte und wurde durch einen Test gefangen), 68 nachgeführte und 14 zur Claude Prüfung (alle zuletzt gefangen). Nicht gelaufen lokal: Vollsuiten (CI und Codex), echte Anbieter (TASK-128).

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-157_SELF.md; getrennte Claude Prüfung docs/REVIEW_TASK-157_CLAUDE.md; Codex Prüfung docs/REVIEW_TASK-157_PR-397.md (nachbessern; Behebung in TASK-158).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #395, Ergebnis #397 (54b623d), Abschluss mit diesem PR; DEC-188; Folgeaufgabe TASK-158 (DEC-189).

## TASK-155 Befunde F2 bis F6 und Hinweise H2 und H3 der Codex Prüfung von TASK-153 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-REQ-002, REQ-HD-001; ACC-010; DEC-072 (P5), DEC-173, DEC-179 bis DEC-186; docs/REVIEW_TASK-153_PR-391.md; docs/REVIEW_TASK-153_SELF.md; docs/AI_USE_CASES.md (Prüffälle A04, A05, A09, A15). **Verantwortlich:** claude-20261208-aifix-14. **Abgeschlossen:** 2026-12-08.

**Abnahmekriterien:**
1. Jeder Befund ist nach seiner Regel behoben; zu jedem steht in der Übergabe der Lauf, der vorher rot war, und der Lauf, der jetzt grün ist.
2. Die Tests der geänderten Klassen und Browserdateien und die Repository Prüfungen laufen, dazu die ausgeführten Gegenproben der betroffenen Bereiche; die Vollsuiten laufen in der CI und in der Codex Prüfung.
3. Jede Befundklasse ist grundsätzlich geschlossen: Die Übergabe listet je Befund alle Wege dieser Klasse mit dem Beleg je Variante.
4. Vor dem Ergebnis PR steht eine eigene Gegenprüfung (docs/REVIEW_TASK-155_SELF.md) und die Prüfung durch eine getrennte Claude Prüfung gegen den Codex Bericht; deren Befunde sind behoben.

**Umfang:** Behebung der Befunde F2 bis F6 und der Hinweise H2 und H3 sowie des fehlenden Browserfalls zu F1 aus docs/REVIEW_TASK-153_PR-391.md an den vier Anwendungsfällen der KI Unterstützung: Modul `ai` (Eintrag und Plan des Starts, Altlauf und Abbruch), Modul `assist` (gespeicherte Bezüge), die Test Hilfen (`ReadsReport`, `HeldStatements`), Vertrag contracts/assist.openapi.yaml und contracts/ai.openapi.yaml, die Kataloge unter contracts/cases/, der Testersatz (Paginierung der Läufe, Binder), Oberfläche (Browserfall zu F1), backend/README.md, tools/mutations/, die eigene Gegenprüfung. Nicht Teil: neue Anwendungsfälle, Freigabe, Statuswechsel oder Veröffentlichung durch KI, eine Migration, die serverseitige Idempotenz der Bestätigung (benannte Grenze von A11), H1 (TASK-151).

**Ergebnis:** Ergebnis PR #393 (Reservierung #392). Jeder Befund und jede wirkungslose Gegenprobe wurde zuerst als Test geschrieben und auf main rot gesehen, danach behoben; der fehlende Browserfall zu F1 ist geliefert. Zwei Funde der eigenen Prüfung gehen über den Bericht hinaus und sind behoben: S1 (500 statt „Vorschlag ungültig“ bei der Prüfung nach einer abgefangenen Ablehnung eines Anschlusses, behoben in `Snapshots.execute`, das jetzt im Rollback endet) und S2 (`GET /api/v1/ai/admin/runs?before=` mit einem Jahr außerhalb des Bereichs von PostgreSQL antwortete 500, jetzt 400). Eine getrennte Claude Prüfung fand P1 (Entzug beim Deaktivieren ohne Altersregel), P2 (Entzug zwischen Schnappschuss und Sperre) und vier Hinweise, alle behoben. Ohne Migration; H1 der Prüfung von TASK-153 bleibt bei TASK-151. Die Codex Prüfung (docs/REVIEW_TASK-155_PR-393.md) empfahl nachbessern; Behebung in TASK-157.

**Prüfungen:** Lokal: Repository Prüfungen, `python3 -m unittest discover -s tests -v` (172 Tests), `git diff --check origin/main...HEAD`; ganze Backend Klassen `AssistApiTest` (26), `AssistDocumentsApiTest` (33), `AiApiTest` (35), `StoredReferencesTest`, `ReadsReportTest`, `PortAnswersAtTheCheckTest`, `AssistContractTest`, `AssistInputsCoverageTest`, `UnicodeConversionSourceTest`; `npm run verify`; Browserdateien ai, ai-assist, assist-cases (85 Fälle), ai-documents (37). Gegenproben: 36 Einträge mit TASK-155 im Namen, alle gefangen. Nicht gelaufen: Backend und Browser Vollsuiten (CI und Codex Prüfung).

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-155_SELF.md; getrennte Claude Prüfung (P1, P2, H1 bis H4 behoben); Codex Prüfung docs/REVIEW_TASK-155_PR-393.md (nachbessern F2, F3, F4, F6, H3; Behebung in TASK-157).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #392, Ergebnis #393 (f66af8e), Abschluss mit diesem PR; DEC-186; Folgeaufgabe TASK-157 (DEC-188).

## TASK-153 Befunde F1 bis F6 und Hinweise H2 und H3 der Codex Prüfung von TASK-150 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-REQ-002, REQ-HD-001; ACC-010; DEC-072 (P5), DEC-173, DEC-179 bis DEC-184; docs/REVIEW_TASK-150_PR-385.md; docs/REVIEW_TASK-150_SELF.md; docs/AI_USE_CASES.md (Prüffälle A04, A05, A09, A15). **Verantwortlich:** claude-20261208-aifix-13. **Abgeschlossen:** 2026-12-08.

**Abnahmekriterien:**
1. Jeder Befund ist nach seiner Regel behoben und durch einen Test belegt, auch die im Bericht beschriebenen Szenarien (Titel und Kriterien nach Wechsel des Editors, Entzug der Sitzungszeile in beiden Reihenfolgen, beschädigter Bezug je Anwendungsfall, offener Alt Lauf, CA Leerraum, Transportfälle der Verwaltung, `Infinity`).
2. Gezielt gelaufen sind die Tests der geänderten Klassen und Browserdateien und die Repository Prüfungen; die Vollsuiten, die Browsertests aller Dateien und die Gegenproben laufen in der CI und in der Codex Prüfung (Holgers Vorgabe vom 2. Dezember 2026).
3. Jede Befundklasse ist grundsätzlich geschlossen: Die Übergabe listet je Befund alle Wege dieser Klasse in allen vier Anwendungsfällen mit dem Test, der ihn belegt.
4. Vor dem Ergebnis PR steht eine eigene Gegenprüfung im Stil der Codex Berichte gegen den fertigen Stand (docs/REVIEW_TASK-153_SELF.md); ihre Befunde sind behoben, und der Bericht liegt dem PR bei.

**Umfang:** Behebung der Befunde F1 bis F6 und der Hinweise H2 und H3 aus docs/REVIEW_TASK-150_PR-385.md an den vier Anwendungsfällen der KI Unterstützung: Oberfläche (Anforderungseditor und Übergabe, Schreibstelleninventar), Modul `assist`, Modul `ai` (Planung des Laufs, Vorschlagsprüfung, Bereinigung, Abbruch), die Quellports von `requirements` und Wiki, die Rechteprüfung mit ihren Tests, Vertrag contracts/assist.openapi.yaml, die Kataloge unter contracts/cases/, der Testersatz (KI Verwaltung, Status, Binder), Backend, Einheiten und Browsertests, backend/README.md, backend/PERMISSIONS.md, tools/mutations/, die eigene Gegenprüfung. Nicht Teil: neue Anwendungsfälle, Freigabe, Statuswechsel oder Veröffentlichung durch KI, eine Migration, eine serverseitige Idempotenz der Bestätigung (benannte Grenze von A11), das erneute Abfragen beim Kopieren eines Befunds an der Anforderung (benannte Grenze von TASK-147), die Behebung der Laufzeit der Suche (TASK-151), der reihenfolgeabhängige Tagtest „Beschreibung und Farbe“ (bereits am Basisstand vorhanden).

**Ergebnis:** Ergebnis PR #391 (Reservierung #389), ohne Migration. F1: Der Vorschlag der Anforderungsübernahme trägt Revision, Version und Rohwerte bis zum Schreibort in den Editor und wird nur bei genau diesem Stand geschrieben. F2: `platform.Snapshots`, ein Datenbankstand je Entscheidung bei Start, Vorschlagsprüfung, Übernahme und Wiki Ergebnis aller Anwendungsfälle, Entzug von Sitzung, Konto und Gruppe an den echten Adaptern in beiden Reihenfolgen, vollständige Lesetabellen; benannte Grenze beim Start (409 `ai.configuration_changed`). F3: `StoredReferences` liest gespeicherte Bezüge streng, nur erwartete fachliche Ablehnungen entwerten. F4: Offene Alt Läufe lesen sich unabhängig von der Bereinigung als `ai.interrupted`. F5: CA Eingabe des Testersatzes wie `ConfigService` mit zwölf CA Fällen. F6: 89 Rohfälle für die KI Verwaltung und den Status, nicht endliche Zahlen im Binder, Grenzen je Route in backend/README.md. H2, H3: 19 neue wirksame Gegenproben (5 ausgemustert), tiefere Schreibstellenprüfung. Eigene Gegenprüfung docs/REVIEW_TASK-153_SELF.md. Die Codex Prüfung (docs/REVIEW_TASK-153_PR-391.md) empfahl nachbessern; Behebung in TASK-155.

**Prüfungen:** Lokal: Repository Prüfungen, `python3 -m unittest discover -s tests -v` (172 Tests), `git diff --check origin/main...HEAD`; gezielt die ganzen Klassen `AssistApiTest` (25), `AssistDocumentsApiTest` (30), `StoredReferencesTest`, `AiApiTest` (31), Einheiten und Typprüfung der Oberfläche, Browserdateien ai, ai-documents, assist-cases. Nicht gelaufen: Vollsuiten, übrige Browserdateien, Gegenproben (`tools/mutations`), Image und GitLab Läufe (CI und Codex Prüfung).

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-153_SELF.md; Codex Prüfung docs/REVIEW_TASK-153_PR-391.md (nachbessern; Behebung in TASK-155).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #389, Ergebnis #391 (86530bb), Abschluss mit diesem PR; DEC-184; Folgeaufgabe TASK-155 (DEC-186).

## TASK-150 Befunde F1 bis F6 und Hinweise H1 bis H3 der Codex Prüfung von TASK-149 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-REQ-002, REQ-HD-001; ACC-010; DEC-072 (P5), DEC-173, DEC-179 bis DEC-182; docs/REVIEW_TASK-149_PR-382.md; docs/REVIEW_TASK-149_SELF.md; docs/AI_USE_CASES.md (Prüffälle A04, A05, A09, A15). **Verantwortlich:** claude-20261203-aifix-12. **Abgeschlossen:** 2026-12-07.

**Abnahmekriterien:**
1. Jeder Befund ist nach seiner Regel behoben und durch einen Test belegt; jedes Szenario des Berichts (Leeren und Leerraum während der Generierung in Mail und Portal, Kontakt A und B mit getrennt angehaltenen Abfragen, `XX000` in allen Anwendungsfällen, Ablauf zwischen Lesen der Zeile und Uhr mit beiden Reihenfolgen der Bereinigung, U+00A0 und U+001C im Probelauf, 20.000 Zeichen mit führendem Leerraum, ungültige UUID der Laufroute, `HEAD`, `OPTIONS`, `revision[]`, Hex Minima, kaputtes JSON) ist als Test nachgestellt.
2. Gezielt gelaufen sind die Tests der geänderten Klassen und Browserdateien und die Repository Prüfungen; die Vollsuiten, die Browsertests aller Dateien und die Gegenproben laufen in der CI und in der Codex Prüfung (Holgers Vorgabe vom 2. Dezember 2026). Die Tests von TASK-126, TASK-127 und TASK-141 bis TASK-149 bleiben grün und aussagekräftig.
3. Jede Befundklasse ist grundsätzlich geschlossen: Die Übergabe listet je Befund alle Wege dieser Klasse in allen vier Anwendungsfällen mit dem Test, der ihn belegt.
4. Vor dem Ergebnis PR steht eine eigene Gegenprüfung im Stil der Codex Berichte gegen den fertigen Stand (lesend, alle Reihenfolgen, Pfade und Randfälle); ihre Befunde sind behoben, und der Bericht liegt dem PR bei.

**Umfang:** Behebung der Befunde F1 bis F6 und der Hinweise H1 bis H3 aus docs/REVIEW_TASK-149_PR-382.md an den vier Anwendungsfällen der KI Unterstützung: Oberfläche (Antwortformulare von Mail und Portal, gemeinsame Schreibhilfen, Anforderung und Wiki), Modul `assist`, Modul `ai` (Lesen der Vorschläge, Bereinigung), die Lesewege der Ports in `tickets`, `helpdesk` und `sla`, die Zulassung von `REPEATABLE READ` in der Rechteprüfung (`JdbcPermissions.bounded`) mit ihren Tests, Vertrag contracts/assist.openapi.yaml, die Kataloge unter contracts/cases/, der Testersatz (auch die KI Verwaltung), Backend, Einheiten und Browsertests, backend/README.md, backend/PERMISSIONS.md, tools/mutations/, die eigene Gegenprüfung und der Eintrag einer Folgeaufgabe für die Laufzeit der Suche (H1). Nicht Teil: neue Anwendungsfälle, Freigabe, Statuswechsel oder Veröffentlichung durch KI, eine Migration, eine serverseitige Idempotenz der Bestätigung (benannte Grenze von A11), das erneute Abfragen beim Kopieren eines Befunds an der Anforderung (benannte Grenze von TASK-147), die Behebung der Laufzeit der Suche selbst.

**Ergebnis:** Ergebnis PR #385 (Reservierung #384), ohne Migration. F1: Automatisches Einsetzen des Entwurfs nur in ein beim Klick leeres und zeichengenau unverändertes Antwortfeld (`draftArrival`, Wahrheitstafel). F2: Start, Prüfung und Übernahme aller vier Anwendungsfälle lesen in einer `REPEATABLE READ` Transaktion (`assist.internal.Snapshot`); `JdbcPermissions` lässt sie zu, weil jede Sperre der Prüfung auf einer Zeile liegt, die jeder Entzug ändert (Abweichung von TASK-043, beschrieben in backend/PERMISSIONS.md). F3: nur fachliche Ablehnungen entwerten, Datenbankfehler und unlesbare Bezüge sind technische Fehler. F4: Uhr nach der Vorschlagszeile, Bereinigung 60 Sekunden nach Ablauf. F5: kein `trim` in Oberfläche und Testersatz, Katalog `contracts/cases/ai-admin-inputs.json`. F6: 110 rohe Anfragen im Abschnitt `raw` von `contracts/cases/assist-inputs.json`. H1: Folgeaufgabe TASK-151; H2: Läufer verlangt den ersten Fehlschlag, Schreibstellen syntaktisch erfasst; H3: Reihenfolge des Vertrags. Eigene Gegenprüfung docs/REVIEW_TASK-150_SELF.md (S1 bis S5). Die Codex Prüfung (docs/REVIEW_TASK-150_PR-385.md) empfahl nachbessern; Behebung in TASK-153.

**Prüfungen:** Lokal: Repository Prüfungen, `python3 -m unittest discover -s tests` (auch `tests/test_mutations.py`, `run.py --check` 85 Einträge), `git diff --check origin/main...HEAD`; gezielt `AiApiTest`, `AssistApiTest`, `AssistDocumentsApiTest`, `AssistInputsCoverageTest`, `AssistContractTest`, ganz `PermissionsIntegrationTest`; `npm run verify` (157 Einheitentests); Browserdateien ai, ai-assist, ai-documents, assist-cases, accounts, ldap, git, helpdesk, portal, tags, configuration, app, requirements. Nicht gelaufen: Vollsuiten, übrige Browserdateien, Gegenproben (CI und Codex).

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-150_SELF.md; Codex Prüfung docs/REVIEW_TASK-150_PR-385.md (nachbessern F1 bis F6, H2 und H3; Behebung in TASK-153).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #384, Ergebnis #385 (68bffb8), Abschluss mit diesem PR; DEC-182; Folgeaufgabe TASK-153 (DEC-184).

## TASK-149 Befunde F1 bis F6 und Hinweise H1 und H2 der Codex Prüfung von TASK-148 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-REQ-002, REQ-HD-001; ACC-010; DEC-173, DEC-179, DEC-180, DEC-181; docs/REVIEW_TASK-148_PR-380.md; docs/REVIEW_TASK-148_SELF.md; docs/AI_USE_CASES.md (Prüffälle A04, A05, A09, A15). **Verantwortlich:** claude-20261202-aifix-11. **Abgeschlossen:** 2026-12-02.

**Abnahmekriterien:**
1. Jeder Befund ist nach seiner Regel behoben und durch einen Test belegt, der ohne die Korrektur scheitert; jedes Szenario des Berichts (Mail und Portal mit einem einzigen verzögerten GET, Titel A mit neuer Priorität, abgelaufener Vorschlag nach Löschen der Zeile, U+00A0 an der Textstelle, große Sigma im Codezaun und im Link, U+00A0 und U+001C im Wiki Ziel, 999.950 Byte plus 50.000 Zeichen am Testersatz, fehlendes `revision`) ist als Test nachgestellt.
2. Die Tests von TASK-126, TASK-127 und TASK-141 bis TASK-148 bleiben grün und aussagekräftig; die Browsertests helpdesk, portal und sla laufen ebenfalls grün.
3. Die Backendtests der KI, des Assist Moduls, des Wikis, der Anforderungen, der Tickets und des Helpdesks mit Vertragstest und ModuleStructureTest, `npm run verify`, die Browsertests ai-documents, ai-assist, assist-cases, ai, wiki, requirements, requirementLinks und app und die Repository Prüfungen laufen grün.
4. Jede Befundklasse ist grundsätzlich geschlossen: Die Übergabe listet je Befund alle Wege dieser Klasse in allen vier Anwendungsfällen (jede Schreibstelle der Oberfläche; jedes Lesen aus mehreren Abfragen für Start, Prüfung oder Übernahme; jede Antwort, die vom Zeitpunkt der Bereinigung abhängen könnte; jede Stelle mit `trim` oder `strip`; jede Unicode abhängige Umwandlung unbegrenzter Werte; jede Eingabe jeder Route des Testersatzes) mit dem Test, der ihn belegt, und der Gegenprobe.
5. Vor dem Ergebnis PR steht eine eigene Gegenprüfung im Stil der Codex Berichte gegen den fertigen Stand, die ausdrücklich auch die Schreibstellen und Zeitfenster der Oberfläche ab dem Klick, den Datenbankstand jedes Lesens der Ticketläufe, die Abhängigkeit von der Bereinigung, die Unterschiede zwischen JavaScript und Java bei Leerraum und Groß und Kleinschreibung, die Laufzeit bei langen Unicode Zeilen und den Abgleich des Testersatzes über die Kataloge prüft; ihre Befunde sind behoben, bevor der PR zur Prüfung geht, und der Bericht liegt dem PR bei.

**Umfang:** Behebung der Befunde F1 bis F6 und der Hinweise H1 und H2 aus docs/REVIEW_TASK-148_PR-380.md an den vier Anwendungsfällen der KI Unterstützung: Oberfläche (Antwortformulare von Mail und Portal, Suche der Textstelle an der Anforderung, gemeinsame Hilfen), Modul `assist` (Ticketzusammenfassung und Antwortentwurf), Modul `ai` (Lesen der Vorschläge), Modul `wiki` (Umwandlung `WikiMarkdown`, `WikiDocument`) und die Formate der KI (`AiFormats`); Vertrag contracts/assist.openapi.yaml, die gemeinsamen Kataloge unter contracts/cases/, der Testersatz, Backend, Einheiten und Browsertests, backend/README.md, ein Werkzeug für die Gegenproben unter tools/mutations/, die eigene Gegenprüfung. Nicht Teil: neue Anwendungsfälle, Freigabe, Statuswechsel oder Veröffentlichung durch KI, Übersetzung, eine Migration, eine serverseitige Idempotenz der Bestätigung (benannte Grenze von A11), das erneute Abfragen beim Kopieren eines Befunds an der Anforderung (benannte Grenze von TASK-147).

**Ergebnis:** Ergebnis PR #382 (Reservierung #381), ohne Migration. Jede Befundklasse ist über alle vier Anwendungsfälle geschlossen. F1: jeder Schreibweg in Feld, Editor oder Zwischenablage hängt am Stand des Klicks (reine Funktionen `clickState.ts`, `wikiTakeOver.ts`, Test `writeSites.test.ts` gegen unbelegte Schreibstellen). F2: stabiler Stand für Zusammenfassung, Entwürfe und Vorschlagsprüfung, Sperrkonflikte sind 503 (`ai.db_busy`, `assist.busy`) statt „Quelle geändert“, umgesetzt als zwei übereinstimmende Durchläufe statt `REPEATABLE READ` (Abweichung, siehe unten). F3: abgelaufener Vorschlag antwortet unabhängig von der Bereinigung 409 `ai.suggestion_expired`. F4: `javaStrip` überall, Katalog `contracts/cases/strip-whitespace.json`. F5: Unicode Umwandlungen erst nach Länge und Zeichenvorrat. F6: Katalog `contracts/cases/assist-inputs.json` (510 Fälle) gegen Server und Testersatz. H1: Bytezahl im Positivfall. H2: ausführbare Liste `tools/mutations/` mit 70 Einträgen. Eigene Gegenprüfung docs/REVIEW_TASK-149_SELF.md (S1 bis S8). Zwei benannte Abweichungen: F2 ohne `REPEATABLE READ`, weil `JdbcPermissions.bounded()` es verweigerte (in TASK-150 behoben), und die quadratische Zeit von `SearchText.terms` bei langen Folgen großer Sigma (Folgeaufgabe TASK-151). Die Codex Prüfung (docs/REVIEW_TASK-149_PR-382.md) empfahl nachbessern; Behebung in TASK-150.

**Prüfungen:** Lokal: Repository Prüfungen, `python3 -m unittest discover -s tests -v` (172 Tests), `git diff --check`; Backend Pakete ai, assist, wiki, requirements mit Vertragstests, `ModuleStructureTest`, `MigrationConventionTest`, `DatabaseFoundationTest` und `ApplicationLifecycleTest` (170 Tests) sowie tickets, helpdesk, search, sla, projects, files und `PermissionsContractTest` (278 Tests) gegen PostgreSQL 16; `npm run verify` (153 Einheitentests); alle 424 Browsertests (23 Dateien). Gegenproben: alle 70 Einträge in sauberen Worktrees gefangen. Nicht getestet: echte KI Anbieter (TASK-128).

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-149_SELF.md; Codex Prüfung docs/REVIEW_TASK-149_PR-382.md (nachbessern F1 bis F6, H1 bis H3; Behebung in TASK-150).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #381, Ergebnis #382 (a1b621e), Abschluss mit diesem PR; DEC-181; Folgeaufgabe TASK-150 (DEC-182).

## TASK-148 Befunde F1 bis F6 und Hinweise H1 und H2 der Codex Prüfung von TASK-147 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-REQ-002, REQ-HD-001; ACC-010; DEC-173, DEC-179, DEC-180; docs/REVIEW_TASK-147_PR-378.md; docs/REVIEW_TASK-147_SELF.md; docs/AI_USE_CASES.md (Prüffälle A04, A05, A09, A15). **Verantwortlich:** claude-20261201-aifix-10. **Abgeschlossen:** 2026-12-01.

**Abnahmekriterien:**
1. Jeder Befund ist nach seiner Regel behoben und durch einen Test belegt, der ohne die Korrektur scheitert; jedes Szenario des Berichts ist als Test nachgestellt.
2. Die Tests von TASK-126, TASK-127 und TASK-141 bis TASK-147 bleiben grün und aussagekräftig; die Browsertests helpdesk, portal und sla laufen ebenfalls grün.
3. Die Backendtests der KI, des Assist Moduls, des Wikis und der Anforderungen mit Vertragstest, `npm run verify`, die Browsertests ai-documents, ai-assist, ai, wiki, requirements, requirementLinks und app und die Repository Prüfungen laufen grün.
4. Jede Befundklasse ist grundsätzlich geschlossen: Die Übergabe listet je Befund alle Wege dieser Klasse in allen vier Anwendungsfällen (jede Eingabe, an die eine Ausführung gebunden ist, und jedes Zeitfenster ab dem Klick; jedes Lesen aus mehreren Abfragen für Start, Prüfung oder Übernahme; jeder reguläre Ausdruck und jede Schleife der Umwandlung; jede Stelle, an der sichtbarer Text gebildet oder durchsucht wird; jede Route des Testersatzes; jede Art der Änderung mit ihrem Code) mit dem Test, der ihn belegt, und der Gegenprobe.
5. Vor dem Ergebnis PR steht eine eigene Gegenprüfung im Stil der Codex Berichte gegen den fertigen Stand, die ausdrücklich auch Nebenläufigkeit beim Lesen in der Datenbank, Laufzeit und Stapeltiefe bei langen Eingaben, Zeitfenster der Oberfläche ab dem Klick und den Abgleich des Testersatzes über die gemeinsamen Kataloge prüft; ihre Befunde sind behoben, bevor der PR zur Prüfung geht, und der Bericht liegt dem PR bei.

**Umfang:** Behebung der Befunde F1 bis F6 und der Hinweise H1 und H2 aus docs/REVIEW_TASK-147_PR-378.md an der KI Wiki Überarbeitung, der KI Anforderungsprüfung und, soweit dieselbe Klasse dort besteht, am Antwortentwurf und an der Ticketzusammenfassung: Module `assist`, `wiki` (Umwandlung `WikiMarkdown`, sichtbarer Text `WikiDocument`), `requirements` (Port `RequirementReviews`, Lesen für die Prüfung) und, soweit für F3 nötig, der Port `AiRuns`; Vertrag contracts/assist.openapi.yaml, Oberfläche, Testersatz, Backend, Einheiten und Browsertests, backend/README.md, die eigene Gegenprüfung. Nicht Teil: neue Anwendungsfälle, Freigabe, Statuswechsel oder Veröffentlichung durch KI, Übersetzung, eine serverseitige Idempotenz der Bestätigung (benannte Grenze von A11), das erneute Abfragen beim Kopieren eines Befunds an der Anforderung (benannte Grenze von TASK-147).

**Ergebnis:** Ergebnis PR #380 (Reservierung #379), ohne Migration. F1: Phase `starting` der gemeinsamen Laufsteuerung vom Klick bis zur Antwort des Starts, gesperrte Eingaben, Verwerfen bei jeder Änderung und Vergleich vor jedem Einsetzen in allen vier Anwendungsfällen. F2: Anforderung und Revision, Wikifassung und Entwurfsrevision je in einer Abfrage gelesen. F3: Reihenfolge der Übernahme und Ergebnisrouten (Revision und Version vor der allgemeinen Entwertung, dann Rechte), Fallkatalog `contracts/cases/assist-routes.json`. F4: Eindeutigkeit im sichtbaren Text über Block und Listengrenzen. F5: lineare Umwandlung der Zeilenformen. F6: Testersatz wie der Server mit gemeinsamem Katalog `contracts/cases/visible-text.json`. H1: benannte Größengrenze der zusammengeführten Version beim Abruf. H2: Gegenproben je Schutzschicht. Vertrag `contracts/assist.openapi.yaml` 0.2.0. Eigene Gegenprüfung docs/REVIEW_TASK-148_SELF.md (sieben weitere Punkte S1 bis S7 behoben). Die Codex Prüfung (docs/REVIEW_TASK-148_PR-380.md) empfahl nachbessern; Behebung in TASK-149.

**Prüfungen:** Lokal: Repository Prüfungen, `python3 -m unittest discover -s tests -v`, `git diff --check`; Backend Pakete ai, assist, wiki und requirements mit Vertragstests und `ModuleStructureTest` gegen PostgreSQL 16 (133 Tests); `npx tsc --noEmit`, 129 Einheitentests, `npm run verify`; Browsertests ai-documents 36, ai-assist 51, ai 9, wiki 42, requirements 24, requirementLinks 4, app 31, helpdesk 23, portal 21, sla 8, assist-cases 4. 26 Gegenproben des Autors. Nicht gelaufen: echte KI Anbieter (TASK-128).

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-148_SELF.md; Codex Prüfung docs/REVIEW_TASK-148_PR-380.md (nachbessern F1 bis F6, H1, H2; Behebung in TASK-149).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #379, Ergebnis #380 (0d36562), Abschluss mit diesem PR; DEC-180; Folgeaufgabe TASK-149 (DEC-181).

## TASK-147 Befunde der Codex Prüfung von TASK-127 und der Nachprüfung von TASK-145 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-REQ-002, REQ-HD-001; ACC-010; DEC-173, DEC-177, DEC-179; docs/REVIEW_TASK-127_PR-366.md; docs/REVIEW_TASK-145_PR-374.md; docs/AI_USE_CASES.md (Prüffälle A04, A05, A09, A15). **Verantwortlich:** claude-20261201-aifix-09. **Abgeschlossen:** 2026-12-01.

**Abnahmekriterien:**
1. Jeder Befund ist nach seiner Regel behoben und durch einen Test belegt, der ohne die Korrektur scheitert; jedes Szenario des Berichts ist als Test nachgestellt.
2. Die Tests von TASK-127 und TASK-141 bis TASK-145 bleiben grün und aussagekräftig; die Browsertests helpdesk, portal und sla laufen ebenfalls grün.
3. Die Backendtests der KI, des Assist Moduls, des Wikis und der Anforderungen mit Vertragstest, `npm run verify`, die Browsertests ai-documents, ai-assist, ai, wiki, requirements, requirementLinks und app und die Repository Prüfungen laufen grün.
4. Jede Befundklasse ist grundsätzlich geschlossen, nicht nur das genannte Szenario: Die Übergabe listet je Befund alle Wege dieser Klasse in beiden Anwendungsfällen (etwa jeder Weg, auf dem ein Ergebnis der KI in Editor oder Zwischenablage gelangt, jede Stelle, an der Platzhalter geschrieben oder gelesen werden, jede Route mit Sprachfassung) mit dem Test, der ihn belegt, und der Gegenprobe.
5. Vor dem Ergebnis PR steht eine eigene Gegenprüfung im Stil der Codex Berichte mit Gegenproben, Mutationen und Randfällen gegen den fertigen Stand; ihre Befunde sind behoben, bevor der PR zur Prüfung geht, und der Bericht liegt dem PR bei.

**Umfang:** Behebung der Befunde F1 bis F9 und der Hinweise H1 und H2 aus docs/REVIEW_TASK-127_PR-366.md an der KI Anforderungsprüfung und der KI Wiki Überarbeitung sowie des Befunds F1 und des Hinweises H1 aus docs/REVIEW_TASK-145_PR-374.md am Kopieren der KI Ticketzusammenfassung: Module `assist`, `wiki` (Umwandlung `WikiMarkdown`, Port `WikiDrafts`), `requirements` (Port `RequirementReviews`) und, soweit für F7 nötig, der Port `AiRuns`; Vertrag contracts/assist.openapi.yaml, Oberfläche, Testersatz, Backend, Einheiten und Browsertests, backend/README.md. Nicht Teil: neue Anwendungsfälle, Freigabe, Statuswechsel oder Veröffentlichung durch KI, Übersetzung, weitere Änderungen an der Ticketzusammenfassung und am Antwortentwurf, eine serverseitige Idempotenz der Bestätigung (benannte Grenze von A11).

**Ergebnis:** Ergebnis PR #378 (Reservierung #376), ohne Migration. Wiki Übernahme nur, wenn der Editor unmittelbar vor dem Einsetzen noch den Stand des Klicks zeigt (F1, F9); Start der Anforderungsprüfung mit der gezeigten Version (428 ohne, 412 bei anderer), ältere Revisionen nur lesend (F2); serverseitig geprüfte Übernahmeroute `GET /requirements/{id}/ai/review/{runId}?field=` (F3); Stelle eines Vorschlags nur bei genau einem sichtbaren Vorkommen (F4); verlustfreie Umwandlung `WikiMarkdown.write`, Platzhalter in der ganzen Antwort, Prüfung beim Laufende und Abruf (F5, F6, F8); Ergebnisroute mit Sprache, Sichtbarkeit und Laufdatensatz vor dem Zustand (F7); Testersatz wie der Server und genaues Warten im A04 Test (H1, H2); außerdem F1 und H1 der Nachprüfung von TASK-145 (Kopierversuch als reines Zustandsmodell `copyAttempt.ts`, Wartezeit von 5 s mit kontrollierter Uhr). Eigene Gegenprüfung docs/REVIEW_TASK-147_SELF.md (Befunde S1 und S4 behoben). Die Codex Prüfung (docs/REVIEW_TASK-147_PR-378.md) empfahl nachbessern; Behebung in TASK-148.

**Prüfungen:** Lokal: Repository Prüfungen, `python3 -m unittest discover -s tests -v`, `git diff --check`; Backend Module ai, assist, wiki, requirements, tickets, helpdesk und portal mit Vertragstests und `ModuleStructureTest` (37 Klassen, 258 Tests); `npm run verify` (119 Einheitentests); Browsertests ai-documents 30, ai-assist 47, ai 9, wiki 42, requirements 24, requirementLinks 4, app 31, helpdesk 23, portal 21, sla 8. Gegenproben je Befund am fertigen Stand (Tabelle im Bericht). Nicht gelaufen: echte KI Anbieter (TASK-128).

**Review:** Eigene Gegenprüfung docs/REVIEW_TASK-147_SELF.md; Codex Prüfung docs/REVIEW_TASK-147_PR-378.md (nachbessern F1 bis F6, H1, H2; Behebung in TASK-148).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #376, Ergebnis #378 (e3b9504), Abschluss mit diesem PR; DEC-179; Folgeaufgabe TASK-148 (DEC-180).

## TASK-145 Befunde F1 bis F3 und Hinweis H1 der Codex Nachprüfung von TASK-144 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-HD-001; ACC-010; DEC-157, DEC-173, DEC-174, DEC-175, DEC-176, DEC-177; docs/REVIEW_TASK-144_PR-372.md; docs/AI_USE_CASES.md (Prüffall A09). **Verantwortlich:** claude-20261130-aifix-08. **Abgeschlossen:** 2026-11-30.

**Abnahmekriterien:**
1. Jeder Befund ist nach seiner Regel behoben und durch einen Test belegt, der ohne die Korrektur scheitert; jedes Szenario des Berichts ist als Test nachgestellt.
2. Die Tests von TASK-142 bis TASK-144 bleiben grün und aussagekräftig.
3. `npm run verify`, die Browsertests der KI, des Helpdesk, des Portals, der Servicefristen, der Anforderungen, des Wikis und der Anwendung und die Repository Prüfungen laufen grün.

**Umfang:** Behebung der Befunde F1 bis F3 und des Hinweises H1 aus docs/REVIEW_TASK-144_PR-372.md an der KI Zusammenfassung des Tickets, einer gemeinsamen Hilfe für die Zwischenablage, die auch das Kopieren eines Vorschlags an der Anforderung nutzt, den Texten, einem Unit Test und den Browsertests. Nicht Teil: eine serverseitige Idempotenz der Bestätigung (benannte Grenze von A11) und jede weitere Änderung an der Anforderungsprüfung.

**Ergebnis:** Ergebnis PR #374 (Reservierung #373), ohne Migration. F1: Neue Hilfe `frontend/src/app/clipboard.ts` mit einer Sperre für die ganze Seite: höchstens ein Schreiben der KI Unterstützung in die Zwischenablage ist offen, auch über den Neuaufbau nach einer Ablehnung (403) und den Wechsel des Tickets hinweg; das Kopieren eines Vorschlags an der Anforderung nutzt dieselbe Hilfe. F2: Wartet nach einer Änderung noch eine Quelle auf ihre Antwort, prüft `TicketAiSummary` die Zusammenfassung spätestens nach `SOURCES_WAIT_MS` (5 Sekunden) und kennzeichnet die Vorschau bis dahin (`assist-checking`). F3: Der Hinweis zum erneuten Kopieren erscheint erst, wenn die neueste Prüfung desselben Laufs verwendbaren Inhalt bestätigt hat. H1: Der Sperrtest löst zwei Klicks unmittelbar nacheinander aus. Die Codex Nachprüfung (docs/REVIEW_TASK-145_PR-374.md) empfahl nachbessern; F1 und H1 behob TASK-147.

**Prüfungen:** Lokal: Repository Prüfungen, `python3 -m unittest discover -s tests -v` (112 Tests), `git diff --check`; `npm run verify` (109 Einheitentests); Browsertests ai-assist 44 (zweimal), ai-documents 11, ai 9, helpdesk 23, portal 21, sla 8, requirements 24, app 31, wiki 42; neu sieben Browsertests in ai-assist, einer in ai-documents und der Einheitentest `tests/clipboard.test.ts`. Gegenproben: jeweils ohne die Korrektur scheitern genau die zugehörigen Tests.

**Review:** Codex Nachprüfung docs/REVIEW_TASK-145_PR-374.md (nachbessern F1, H1; Behebung in TASK-147).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #373, Ergebnis #374 (2402679), Abschluss mit diesem PR; DEC-177; Folgeaufgabe TASK-147 (DEC-179).

## TASK-144 Befunde F1 bis F3 und Hinweis H1 der Codex Nachprüfung von TASK-143 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-HD-001; ACC-010; DEC-157, DEC-172, DEC-174, DEC-175, DEC-176; docs/REVIEW_TASK-143_PR-370.md; docs/AI_USE_CASES.md (Prüffall A09). **Verantwortlich:** claude-20261130-aifix-07. **Abgeschlossen:** 2026-11-30.

**Abnahmekriterien:**
1. Jeder Befund ist nach seiner Regel behoben und durch einen Test belegt, der ohne die Korrektur scheitert.
2. Die Tests von TASK-142 und TASK-143 bleiben aussagekräftig oder sind mit Begründung angepasst.
3. `npm run verify`, die Browsertests der KI, des Helpdesk, des Portals, der Servicefristen, der Anforderungen, des Wikis und der Anwendung und die Repository Prüfungen laufen grün.

**Umfang:** Behebung der Befunde F1 bis F3 und des Hinweises H1 aus docs/REVIEW_TASK-143_PR-370.md in der Ticketseite, den Teilen Helpdesk, Servicefristen und Portalverlauf, der KI Zusammenfassung am Ticket, den Ladehilfen der Oberfläche und den Browsertests. Nicht Teil: eine serverseitige Idempotenz der Bestätigung; sie bleibt eine benannte Grenze von A11. Anhänge bleiben ohne eigene Quellenmeldung, weil sie keine Quelle der Zusammenfassung sind.

**Ergebnis:** Ergebnis PR #372 (Reservierung #371), ohne Migration und ohne Backend Änderung außer einem Absatz in backend/README.md. F2: `useLoad` meldet jede Ladung einem Beobachter (Beginn, Ende mit `adopted` bei übernommener Erfolgsantwort); `useLoadWatch` fasst Helpdesk Angaben, Servicefristen und Portalverlauf in `TicketPage` zusammen, `useReloadNotice` entfällt. F1: `TicketAiSummary` prüft einmal für alle Änderungen zusammen, sobald nichts mehr wartet. F3: „Kopieren“ ist bis zum Ende des Schreibens gesperrt, nur die noch neueste Prüfung zeigt Erfolg oder Fehler. H1: Hat eine automatische Prüfung das Kopieren abgelöst, bittet die Oberfläche in Deutsch und Englisch, noch einmal zu kopieren. Die Codex Nachprüfung (docs/REVIEW_TASK-144_PR-372.md) empfahl nachbessern; Behebung in TASK-145.

**Prüfungen:** Lokal: Repository Prüfungen, `python3 -m unittest discover -s tests`, `git diff --check`; `npm run verify` (107 Einheitentests); Browsertests ai-assist 37 (zweimal), ai-documents 10, ai 9, helpdesk 23, portal 21, sla 8, requirements 24, app 31, wiki 42. Gegenproben: jeder neue Test scheitert ohne seine Korrektur. Backend Tests nicht erneut (Backend unverändert).

**Review:** Codex Nachprüfung docs/REVIEW_TASK-144_PR-372.md (nachbessern F1 bis F3, H1; Behebung in TASK-145).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #371, Ergebnis #372 (5aa3e76), Abschluss mit diesem PR; DEC-176; Folgeaufgabe TASK-145 (DEC-177).

## TASK-143 Befunde F1 bis F3 und Hinweis H1 der Codex Nachprüfung von TASK-142 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-HD-001; ACC-010; DEC-157, DEC-172, DEC-173, DEC-174, DEC-175; docs/REVIEW_TASK-142_PR-368.md; docs/AI_USE_CASES.md (Prüffall A09). **Verantwortlich:** claude-20261130-aifix-06. **Abgeschlossen:** 2026-11-30.

**Abnahmekriterien:**
1. Jeder Befund ist nach seiner Regel behoben und durch einen Test belegt, der ohne die Korrektur scheitert.
2. Testersatz und Server stimmen für die Leseregel eigener Felder im Assist Kontext überein.
3. `npm run verify`, die Browsertests der KI, des Helpdesk, des Portals, der Anforderungen und des Wikis und die Repository Prüfungen laufen grün.

**Umfang:** Behebung der Befunde F1 bis F3 und des Hinweises H1 aus docs/REVIEW_TASK-142_PR-368.md in der Oberfläche der KI am Ticket und an der Anforderung, in der gemeinsamen Laufsteuerung der KI Vorschläge, im Testersatz der Browsertests und in der Übergabe. Nicht Teil: eine serverseitige Idempotenz der Bestätigung; sie bleibt eine benannte Grenze von A11. Die grobe Abbildung eigener Felder an anderen Stellen des Testersatzes bleibt unverändert.

**Ergebnis:** Ergebnis PR #370 (Reservierung #369), ohne Migration und ohne Backend Code. F1: Neuer Hook `useReloadNotice`; Helpdesk und Servicefristen melden jedes erfolgreiche Neuladen genau einmal, die Zusammenfassung wird danach erneut geprüft. F2: `recheck()` liefert `overtaken`, wenn eine neuere Prüfung, ein späterer Start, das Zurücksetzen oder das Verlassen der Seite zuvorkam, sonst `checked` mit `valid()` direkt vor der Wirkung; Kopieren, Text ersetzen und Übernehmen an der Anforderung wirken nur bei der neuesten Prüfung. F3: `customFieldReadable` im Testersatz folgt der strengen Feldregel des Servers. H1: Übergabe benennt den eigenen Weg der Wiki Übernahme über `readWikiAiResult()`. Die Codex Nachprüfung (docs/REVIEW_TASK-143_PR-370.md) empfahl nachbessern; Behebung in TASK-144.

**Prüfungen:** Lokal: Repository Prüfungen, `python3 -m unittest discover -s tests -v`, `git diff --check`; `npm run verify` (107 Einheitentests); Browsertests ai-assist 29, ai-documents 10, ai 9, helpdesk 23, portal 21, sla 8, requirements 24, app 31, wiki 42. Gegenproben: F2 mit der Logik von TASK-142 (alle sechs neuen Tests scheitern), F1 ohne die Meldung von `useReloadNotice` (beide neuen Tests scheitern), F3 mit der Rückfallregel des Titels (die Proben scheitern). Backend Tests nicht lokal, Backend Code unverändert.

**Review:** Codex Nachprüfung docs/REVIEW_TASK-142_PR-368.md ist die Grundlage; Codex Nachprüfung docs/REVIEW_TASK-143_PR-370.md (nachbessern F1 bis F3, H1; Behebung in TASK-144).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #369, Ergebnis #370 (bb24fae), Abschluss mit diesem PR; DEC-175; Folgeaufgabe TASK-144 (DEC-176).

## TASK-142 Befunde F1 bis F4 und Hinweis H1 der Codex Nachprüfung von TASK-141 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-HD-001; ACC-010; DEC-157, DEC-172, DEC-174; docs/REVIEW_TASK-141_PR-363.md; docs/AI_USE_CASES.md (Prüffall A09). **Verantwortlich:** claude-20261127-aifix-05. **Abgeschlossen:** 2026-11-30.

**Abnahmekriterien:**
1. Jeder Befund und der Hinweis ist nach seiner Regel behoben und durch einen Test belegt, der ohne die Korrektur scheitert.
2. Testersatz und Server stimmen für die Assist Routen in Rechten, Feldregeln und Antworten überein.
3. `npm run verify`, die Browsertests der KI, des Helpdesk und des Portals, die betroffenen Backend Tests und die Repository Prüfungen laufen grün.

**Umfang:** Behebung der Befunde F1 bis F4 und des Hinweises H1 aus docs/REVIEW_TASK-141_PR-363.md in der Oberfläche der KI am Ticket, in der gemeinsamen Laufsteuerung der KI Vorschläge und im Testersatz der Browsertests. Nicht Teil: eine serverseitige Idempotenz der Bestätigung (H1 der Prüfung von TASK-126); sie bleibt eine benannte Grenze von A11.

**Ergebnis:** Ergebnis PR #368 (Reservierung #367), ohne Migration, Backend unverändert. F1: `TicketAiSummary` prüft eine angezeigte Zusammenfassung erneut, wenn sich die Änderungsrunde oder das geladene Ticket ändert, auch nach einem Konflikt 412. F2: `useAssistRun` nummeriert jede Gültigkeitsprüfung, eine überholte Antwort ändert nichts mehr (Kopieren und Text ersetzen am Ticket, Übernehmen an Anforderung und Wikiseite). F3: Der Testersatz lehnt Portalkonten an den Assist Routen vor jeder Suche mit 403 ab. F4: Eigene Felder kommen im Testersatz nur nach ihrer Leseregel in den Kontext. H1: dauerhafte Proben für fehlende Sprache, eigene Felder, Standardpriorität und Kontakt ohne Adresse. Die Codex Nachprüfung (docs/REVIEW_TASK-142_PR-368.md) empfahl nachbessern; Behebung in TASK-143.

**Prüfungen:** Lokal: Repository Prüfungen, `python3 -m unittest discover -s tests -v` (88 Tests), `git diff --check`; `npm run verify` (107 Einheitentests); Browsertests ai-assist 21 (8 neu), ai-documents 8, ai 9, helpdesk 23, portal 21, requirements 24, wiki 42 und app 31. Gegenproben: jede Korrektur einzeln zurückgenommen, der zugehörige Test scheitert. Backend Tests nicht erneut (Backend unverändert), sie laufen in der CI.

**Review:** Codex Nachprüfung docs/REVIEW_TASK-142_PR-368.md (nachbessern F1 bis F3, H1; Behebung in TASK-143).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #367, Ergebnis #368 (6fd9eae), Abschluss mit diesem PR; DEC-174; Folgeaufgabe TASK-143 (DEC-175).

## TASK-141 Befunde F1 bis F4 und Hinweise H2 und H3 der Codex Prüfung von TASK-126 beheben

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-HD-001; ACC-010; DEC-106, DEC-157, DEC-172; docs/REVIEW_TASK-126_PR-359.md; docs/AI_USE_CASES.md (Prüffälle A02, A09, A11). **Verantwortlich:** claude-20261126-aifix-04. **Abgeschlossen:** 2026-11-27.

**Abnahmekriterien:**
1. Jeder Befund und jeder gewählte Hinweis ist nach seiner Regel behoben und durch einen Test belegt, der ohne die Korrektur scheitert.
2. Vertrag, README, Testersatz und Server stimmen für die Assist Routen überein.
3. Backend Tests, `npm run verify`, die Browsertests der KI, des Helpdesk und des Portals sowie die Repository Prüfungen laufen grün.

**Umfang:** Behebung der Befunde F1 bis F4 und der Hinweise H2 und H3 aus docs/REVIEW_TASK-126_PR-359.md im Modul `assist`, in den Ports `helpdesk.TicketConversation` und `tickets.TicketReader`, in der Oberfläche der KI am Ticket, im Vertrag contracts/assist.openapi.yaml, im Testersatz und in backend/README.md. Nicht Teil: eine serverseitige Idempotenz der Bestätigung (H1); sie bleibt als benannte Grenze von A11 bestehen.

**Ergebnis:** Ergebnis PR #363 (Reservierung #362), ohne Migration. F1: Der Fingerabdruck eines Vorschlags enthält das Ticket, jede Quelle mit Art und echter Eintragskennung und beim Entwurf eine Bindung aus Kunde, Kontakt und Empfängerdaten. F2: `AiDraft` entscheidet nach dem aktuellen Feldinhalt bei Ankunft des Ergebnisses; zwischenzeitlich geschriebener Text bleibt stehen. F3: `TicketAiSummary` liest eine angezeigte Zusammenfassung nach jeder Änderungsrunde der Ticketseite erneut, „Kopieren“ und „Text ersetzen“ prüfen vorher neu. F4: Portalkonten an allen Assist Routen mit 403 `auth.forbidden` vor jedem Objektzugriff. H2: Testersatz baut den Kontext wie der Server (Sprache, Felder, Standardpriorität, Kontakt mit Adresse, Grenze von 500 Quellen). H3: `truncated` bei weggelassenen Einträgen, mit Hinweis im Modell und in der Oberfläche. H1 (serverseitige Idempotenz der Bestätigung) bleibt benannte Grenze von A11. Die Codex Nachprüfung (docs/REVIEW_TASK-141_PR-363.md) empfahl nachbessern; Behebung in TASK-142.

**Prüfungen:** Lokal: Repository Prüfungen, `python3 -m unittest discover -s tests -v`, `git diff --check`; volle Backend Suite gegen PostgreSQL 16 (787 Tests, 0 Fehler, `AssistApiTest` mit 11 Tests, davon 4 neu und einer verschärft); `npm run verify`; Browsertests `ai-assist`, `ai`, `helpdesk`, `portal` und `app` (97 von 97, 5 neue). Gegenproben: Korrekturen zurückgenommen, alle 5 betroffenen Backend Tests und alle 5 neuen Browsertests scheitern. Keine Aufrufe gegen echte Anbieter.

**Review:** Codex Nachprüfung docs/REVIEW_TASK-141_PR-363.md (nachbessern F1 bis F4, H1; Behebung in TASK-142).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #362, Ergebnis #363 (92003b8), Abschluss mit diesem PR; DEC-172; Folgeaufgabe TASK-142 (DEC-174).

## TASK-127 KI Anforderungsprüfung und Wiki Überarbeitung (A16 Teil 3)

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-REQ-001, REQ-REQ-002; DEC-030, DEC-033, DEC-034; ACC-010; docs/AI_USE_CASES.md (AI-UC-03, AI-UC-04, Prüffälle A04, A05, A09, A15). **Verantwortlich:** claude-20261117-ai-01. **Abgeschlossen:** 2026-11-27.

**Abnahmekriterien:**
1. Eine Prüfung liefert Befunde mit Textstelle; übernommene Änderungen an einer freigegebenen Anforderung erzeugen beim Speichern eine neue Revision zur erneuten Freigabe (A04).
2. Eine Wiki Überarbeitung zeigt den Vergleich, die Übernahme ändert nur den Entwurf, Bilder und Links bleiben erhalten oder das Ergebnis wird abgelehnt (A05).
3. Ändert sich die Quelle oder das Recht vor der Übernahme, ist der Vorschlag ungültig (A09); eine Ausgabe mit Skript wird nicht ausgeführt (A15).
4. Vertrag gegen Routen, Backend Tests, Browser Tests für Anforderung und Wiki.

**Umfang:** Die Funktionen Anforderungsprüfung und Wiki Überarbeitung mit Kontext, Validierung, Vergleich, Übernahme in den Editor, Vertrag, Oberfläche und Tests. Nicht Teil: Freigabe oder Statuswechsel durch KI, Veröffentlichung durch KI, Übersetzung, Bearbeitung mehrerer Seiten oder Anforderungen auf einmal.

**Ergebnis:** Ergebnis PR #366 (Reservierung #365), ohne Migration. Anforderungsprüfung: `POST /api/v1/requirements/{id}/ai/review` prüft genau die gezeigte Revision und liefert Befunde mit Textstelle, Begründung und optionaler Änderung; eine Änderung geht nur in den Editor und wird mit dem normalen Speichern mit If-Match gesichert, ein Vorschlag lässt sich nur übernehmen, wenn seine Stelle genau einmal vorkommt und das Feld beschreibbar ist. Wiki Überarbeitung: `POST /api/v1/wiki/pages/{id}/ai/revision` für einen Abschnitt oder die ganze Fassung des Entwurfs mit Ziel, Bilder, Seitenlinks und nicht abbildbare Blöcke als Platzhalter (`ai.placeholders_changed` bei Abweichung), Vergleich alt und neu, Übernahme nur in den Editor. Beide Vorschläge werden ungültig, sobald sich die Quelle ändert oder ein Recht entfällt (A09); Ausgabe nie als HTML, das Dokument prüft der Server wie beim Speichern. Grundlage: `AiRuns.suggestion` und `AiSuggestionGuard.contentProblem`. Keine Freigabe, kein Statuswechsel, keine Veröffentlichung durch KI. Die Codex Prüfung (docs/REVIEW_TASK-127_PR-366.md) empfahl nachbessern, F1 bis F9 und H1 und H2 behob TASK-147.

**Prüfungen:** Lokal: Repository Prüfungen, `python3 -m unittest discover -s tests -v` (88 Tests), `git diff --check`; Backend `AssistDocumentsApiTest` (8), `WikiMarkdownTest` (6), `AssistContractTest`, Einheitentest `requirementProposal` (5) und Browsertests `ai-documents` (8). Nicht gelaufen: echte KI Anbieter (TASK-128). Vollsuiten in der CI.

**Review:** Codex Prüfung docs/REVIEW_TASK-127_PR-366.md (nachbessern F1 bis F9, H1, H2; Behebung in TASK-147).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #365, Ergebnis #366 (694aa4f), Abschluss mit diesem PR; DEC-173; Folgeaufgabe TASK-147 (DEC-179).

## TASK-126 KI Ticketzusammenfassung und Antwortentwurf (A16 Teil 2)

**Bezug:** REQ-AI-001, REQ-AI-004, REQ-AI-005, REQ-AI-006, REQ-HD-001; DEC-034, DEC-035; ACC-010; docs/AI_USE_CASES.md (AI-UC-01, AI-UC-02, Prüffälle A01 bis A03, A08 bis A11). **Verantwortlich:** claude-20261117-ai-01. **Abgeschlossen:** 2026-11-25.

**Abnahmekriterien:**
1. Die Zusammenfassung trennt belegten Stand von offenen Punkten und verweist nur auf übergebene Einträge; unbekannte Quellen werden abgelehnt (A01, A03, A15).
2. Der Kontext des Antwortentwurfs enthält keine internen Felder und keine für die Person verbotenen Felder (A02); Anweisungen in einer Kundenmail ändern nichts (A08).
3. Ein Entwurf wird nur nach Prüfen und Bestätigen versendet; geänderter Text braucht eine neue Prüfung, doppelte Bestätigung erzeugt höchstens einen Versand (A10, A11).
4. Vertrag gegen Routen, Backend Tests, Browser Tests für Ticket, Antwortdialog und Portalantwort.

**Umfang:** Die Funktionen Ticketzusammenfassung und Antwortentwurf mit Kontext, Validierung, Vorschau, Vertrag, Oberfläche und Tests. Nicht Teil: Speichern der Zusammenfassung am Ticket, Wikiseiten als Quelle, automatischer Versand.

**Ergebnis:** Ergebnis PR #359 (Reservierung #356). Neues Modul `assist` („KI Assistenz“) mit drei Routen (Vertrag contracts/assist.openapi.yaml) und neuen öffentlichen Ports `tickets.TicketReader`, `sla.TicketPriorities`, `helpdesk.TicketConversation`; ohne Migration. Die Ticketzusammenfassung nutzt die lesbaren Felder, Mails, gesendete Antworten und Portalbeiträge, der Antwortentwurf (Mail oder Portal) nur Titel und die Einträge des aktuellen Kunden in der Sprache des Kontakts. Prüfer je Anwendungsfall und Objektart bauen den Kontext mit den heutigen Rechten neu und vergleichen einen SHA-256 Fingerabdruck der Quellen (`ai.source_changed`). Oberfläche: Panel „KI Zusammenfassung“ mit Quellen und „Kopieren“ (nichts wird gespeichert), „Entwurf mit KI“ im Dialog „Dem Kunden antworten“ und in der Portalantwort, eigener Text bleibt bis „Text ersetzen“, Schutz gegen doppelte Bestätigung. Auslegung: Der Support antwortet im Portal mit `helpdesk.reply` (DEC-106), nicht mit `portal.answer`; festgehalten in DEC-157 und im README. Die Codex Prüfung (docs/REVIEW_TASK-126_PR-359.md) empfahl nachbessern, F1 bis F4 und H2 und H3 behob TASK-141; H1 (serverseitige Idempotenz der Bestätigung) blieb eine benannte Grenze von A11.

**Prüfungen:** Lokal: `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `python3 -m unittest discover -s tests -v` (77 Tests), `git diff --check`; Backend gegen PostgreSQL 16 für `Ai*`, `Assist*`, `Helpdesk*`, `PortalConversation*`, `Sla*`, `Ticket*` und `ModuleStructureTest` (170 Tests, neu `AssistApiTest` mit 7 und `AssistContractTest`); `npm run verify`; Browsertests `ai-assist` (8 neue) mit `ai`, `helpdesk`, `portal`, `app` und `sla` (92 Tests). Nicht gelaufen: echte KI Anbieter (TASK-128). Vollsuiten in der CI.

**Review:** Codex Prüfung docs/REVIEW_TASK-126_PR-359.md (nachbessern F1 bis F4, H1 bis H3; Behebung in TASK-141).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #356, Ergebnis #359 (9ed6b50), Abschluss mit diesem PR; DEC-157; Folgeaufgabe TASK-141 (DEC-172).

## TASK-146 Befunde F1 bis F7 der Codex Prüfung von TASK-140 beheben

**Bezug:** REQ-OPS-004, REQ-OPS-005, REQ-OPS-006, REQ-SEC-001; ACC-008; DEC-162, DEC-166, DEC-167, DEC-170, DEC-171, DEC-178; docs/REVIEW_TASK-140_PR-364.md; docs/OPERATIONS.md (Prüffälle O01 und O11). **Verantwortlich:** claude-20261201-opsfix-06. **Abgeschlossen:** 2026-12-18.

**Abnahmekriterien:**
1. F1 bis F7 sind nach den Regeln behoben, mit den Gegenproben.
2. Backend Tests, Lebenszyklusprüfung und die Workflows „Update“ und „Restore“ sind grün.
3. docs/INSTALL.md, docs/BACKUP_RESTORE.md, TODO.md und DEC-178 entsprechen dem Code.

**Umfang:** Behebung der Befunde F1 bis F7 aus docs/REVIEW_TASK-140_PR-364.md in der Rückkehr der Anleitung und ihren Prüfungen, der Tagprüfung und dem Workflow „Release“, der Schemaprüfung des Backends und dem Sicherungsdienst, mit docs/INSTALL.md und docs/BACKUP_RESTORE.md. N6, H1 bis H3 sind laut Bericht erledigt. Nicht Teil: Betriebsübersicht (TASK-133), Messung und Freigabe (TASK-134), eine tatsächliche Veröffentlichung, die Einrichtung in GitHub durch Holger.

**Ergebnis:** Umgesetzt auf claude/project-thread-elfpvq ohne Migration. Je Befund die abgedeckten Varianten und die Gegenprobe (eine Mutation entfernt die Behebung, ein Test muss scheitern):
- F1: Jeder Sicherungsversuch hat ein eigenes Verzeichnis `gescheitert-ZEIT` (`mkdir` ohne `-p`, ein zweiter Versuch derselben Sekunde scheitert, ohne den ersten zu berühren). Der Satz (`satz`, erste Zeile `projekt NAME`, je Volume Erstellungszeit und SHA-256 des Archivs) entsteht erst nach beiden lesbar geprüften Archiven als `satz.neu` und wird dann umbenannt. Der Löschblock nimmt nur den neuesten Versuch und lehnt ab: keinen Versuch, einen unvollständigen neuesten neben vollständigen älteren, ein anderes Projekt, eine Zeile zu viel, ein fehlendes, ersetztes oder beschädigtes Archiv, neu angelegte Volumes (andere Erstellungszeit), einen Container, der ein Volume noch benutzt; `archive=nein` löscht nur als ausdrückliche Wahl. Die Gegenprobe der Prüfung (zwei gültige Altversuche, ein gescheiterter neuer) endet in `tests/test_return_blocks.py` und in der Updateprüfung mit echten Volumes vor jedem `docker volume rm`.
- F2: Alle zehn Blöcke der Rückkehr beginnen mit derselben Kontrolle in einer eigenen Shell, ein neuer erster Block „Kontrollieren“ ändert nichts. Geprüft wird jeder Block unter falschem Namen und ohne lesbare Vorlage, ohne einen einzigen ändernden Aufruf, dazu fremde Volume Etiketten (Projekt und Volume) und fehlende Volumes; die Updateprüfung vergleicht Container (mit Zustand) und Volumes vor und nach dem Durchlauf. Blöcke werden mit `tools/update/guide_blocks.py` aus der Anleitung gelesen, nicht nachgebaut.
- F3: `check-tag.sh` liest `release.yml` des getaggten Commits als Text und nimmt nur `on` auf oberster Ebene mit genau dem Ereignis `workflow_dispatch` als Block an; abgelehnt werden Einzelwert, Liste, Abbildung in einer Zeile oder über Zeilen, weitere Ereignisse, zweites `on`, YAML 1.1 Wahrheitsschlüssel, Tabulatoren, Anführungszeichen Varianten (rund 50 Schreibweisen), eine fehlende oder unlesbare Datei und jeder andere Workflow mit Schreibrecht auf Pakete oder Inhalte oder ohne eigene `permissions`. Der Stand von main besteht seine eigene Prüfung. Die Anleitung prüft das Tag vor dem Push mit genau diesem Skript aus `origin/main` und löscht es lokal bei Ablehnung (`PrePushBlockTest`); Rücknahme eines unveränderlichen Releases: erst Release, dann Tag, der Name bleibt gesperrt.
- F4: Unveränderliche Releases werden als Schritt 3 vor dem ersten Lauf eingeschaltet und vor jeder Freigabe mit `gh api repos/1uedev/task-manager/immutable-releases` kontrolliert (heute `"enabled":false`, Holgers Schritt). Der Workflow vergleicht das Tag vor dem ersten Push, verzeichnet jedes Image vor und nach seinem Push, verlangt nach der Veröffentlichung `immutable` gleich `true` und nennt im Schritt „Way back after a failure“ gepushte Images und ein bestehendes Release, auch einen Entwurf. `ReleaseFlowTest` führt die Schritte mit Ersatz für Docker und GitHub aus: stabiles Tag, Tag vor dem Push verschoben, verschoben bei Anmeldung, nach den Pushes, beim Entwurf, bei der Veröffentlichung, nicht unveränderlich, zweiter Push gescheitert. Grenze: das Token des Workflows darf die Einstellung selbst nicht lesen.
- F5: Der Vergleich lässt nur die Werte aus, deren Getter mit `getCached` beginnt (genau `getCachedDataSources` und `getCachedResolvedEnvironments`, per Test festgehalten). Positivfall: eine mit `load()` geladene, durch `info`, `migrate` und `validate` benutzte Konfiguration mit den Einstellungen des Images; ein geändertes Ziel wird weiter abgelehnt.
- F6: Referenz und jeder Spring Start sind an den Klassenlader des Images gebunden (`ImageClassLoader` über `spring.factories`), die Ausnahme für den Klassenlader von Tomcat entfällt. Positivfall: Webstart über `runWeb` und über einen einfachen `SpringApplicationBuilder`, auch wenn der Thread einen fremden Klassenlader mit eigener Migration trägt (die fremde Migration läuft nicht). Negativfall: ein delegierender Klassenlader ohne Ressourcen.
- F7: Unter der Sperre übernimmt `backup.sh` vor dem Aufräumen der Kandidaten die Namen, bei jedem Volume ohne Marke `names-taken-over`, auch mit Zähler aus TASK-139 oder TASK-140. Abgebrochen wird ohne Namen und ohne `forget` bei Warnung von restic (auch bei gleich langen Listen), unterschiedlichen Mengen aus `list snapshots` und `snapshots --json` (übersprungene Sicherung mit Status 0), fremder Zeile in der Liste, abgeschnittener Antwort, fehlgeschlagener Liste und jedem Etikett ohne gültige Sekunde (auch leer, mit Leerzeichen oder `*`, zeilenweise gelesen). Geprüft über `backup.sh once` in `tests/test_backup_service.py`. Grenze aus dem Bericht: der Suchpfad wird über `current_schemas(false)` geprüft, das nicht vorhandene oder nicht durchsuchbare Schemas weglässt; eine gesetzte Option, die heute ebenfalls nur `public` ergibt, ist daran allein nicht zu erkennen (docs/INSTALL.md).

Gegenproben: Backend M1 (Cache Ausnahme), M2 (Ausnahme wie für Tomcat), M4 (Initialisierer) scheitern; M3 (Klassenlader der Referenz) ist gleichwertig, weil Flyway Plugins über einen eigenen Lader findet. Sicherungsdienst B1 bis B11 scheitern alle. Tagprüfung und Workflow T1 bis T11, R1 bis R7 und P1 bis P3: T4, T7, T9, T10 und T11 überleben als zweite Schicht hinter einer anderen Prüfung, alle übrigen scheitern. Rückkehr: jede der zehn Kontrollen einzeln entfernt, Satz direkt geschrieben, ältester statt neuester Versuch, fehlende Satz-, Projekt-, Zeilen-, Datei-, Prüfsummen-, Etikett-, Container- und Beweisprüfung, `mkdir -p`, fehlende Lesbarkeitsprüfung beim Sichern scheitern; überlebt haben die Lesbarkeitsprüfung beim Löschen (die Prüfsumme bindet das beim Sichern geprüfte Archiv) und ein `mv` ohne Fehlerprüfung (ein Fehler des Umbenennens ist nicht nachstellbar). Grenze: zwischen Sichern und Löschen darf kein Container die Volumes benutzen; der Löschblock prüft Benutzung und Erstellungszeit, nicht aber einen Container, der dazwischen kam und wieder ging.

Nachtrag auf Holgers Hinweis vom 1. Dezember 2026 zu den roten Prüfungen Image, Restore und Update: Ursache waren Ausfälle externer Quellen im Imagebau (Ubuntu Spiegel nicht erreichbar, Maven Central mit 429), nicht der Code. Behoben als ganze Fehlerklasse: jeder Bau und jedes Ziehen von Images in den Workflows und Prüfskripten läuft über `tools/ci/net-retry.sh`, das nur bei erkannten Netzfehlern einer externen Quelle wiederholt (Wartezeiten 60, 120, 240 und 300 Sekunden) und jeden anderen Fehler sofort mit seinem Code meldet; `tools/ci/pull-pinned.sh` zieht vor dem ersten Start die per Digest festgelegten fremden Images der Prüfung ebenso. Ebenso holen die Workflows Backend und Qualifikation Maven und seine Abhängigkeiten vorab über `tools/ci/maven-fetch.sh` (mit `MVNW_VERBOSE`, weil der Wrapper den Grund eines gescheiterten Downloads sonst verschweigt), mit Maven Cache von `setup-java`; weil Maven Central einen Runner am 1. Dezember 2026 über zwölf Minuten mit 429 abwies, kommt die Maven Distribution danach aus Googles Spiegel von Maven Central, auch im Imagebau, und wird nur mit der Prüfsumme `distributionSha256Sum` des Repositorys angenommen. Jedes `npm ci` der Workflows läuft über den Helfer. `tests/test_net_retry.py` hält je Signatur eine echte Zeile, zehn Fehler ohne Wiederholung, Aufgeben mit dem Code des Befehls und die Regel fest, dass jeder Bau und jedes Ziehen in Workflows und Prüfskripten den Helfer nutzt; Gegenproben: jede einzelne Signatur, Wiederholen immer oder nie, verlorener Code, Zählfehler, fehlende Wartezeit, fehlende Wiederholung beim Ziehen und ein Bau ohne Helfer scheitern; `PIPESTATUS` statt `$?` ist mit `pipefail` gleichwertig. Grenze: ein Ausfall länger als etwa zwölf Minuten scheitert weiterhin, dann mit dem Hinweis, dass jede Wiederholung an der Netzverbindung scheiterte.

Ausgeführt: siehe Ergebnis PR.

Nachweis des Veröffentlichens am 2026-12-18: Holger hat die Umgebung `release` (Required reviewer, Branch Regel `main`, kein Bypass durch Administratoren), den Tag Regelsatz `release-tags` für `v*` und die unveränderlichen Releases eingerichtet und das Tag `v0.1.0` auf d5de230 gesetzt. Der Workflow `Release` (Lauf 50246180126, von Hand auf main gestartet) bestand: Job `check` grün, nach Holgers Freigabe baute der Job `release` beide Images, erzeugte SBOM und Schwachstellenbericht, veröffentlichte sie in ghcr.io, legte Digests, Berichte, Prüfsummen und das Paket der Vorlage an und veröffentlichte das Release, das sich als unveränderlich meldet; der Schritt „Way back after a failure“ wurde übersprungen, das Tag zeigt weiter auf d5de230. Release: https://github.com/1uedev/task-manager/releases/tag/v0.1.0 (Digests: `sha256:4a8531957e59b7db7f3b089a2f47f9102915d085735621c61323087c9b6ac1be` für die Anwendung, `sha256:903e7faafba3707a2ab8ab567524656bf69e84e26e421b613572ff82a4db046b` für den Sicherungsdienst). Ob Befunde des Schwachstellenberichts eine Freigabe verhindern, entscheidet die V1 Freigabeprüfung (TASK-134); die Pakete in ghcr.io sind bis zu Holgers Freigabe privat.

**Prüfungen:** Wie in der Übergabe unter „Ergebnis“ vermerkt und im Ergebnis PR ausgewiesen (Repository Prüfungen, gezielte Tests der geänderten Teile, Lauf der Updateprüfung und CI des Ergebnis PR). Hinzu kommt die Prüfung am echten Lauf des Workflows `Release` vom 2026-12-18 (siehe Ergebnis).

**Review:** Codex Nachprüfung [docs/REVIEW_TASK-146_PR-377.md](docs/REVIEW_TASK-146_PR-377.md): nachbessern, F1, F3, F4 und F7 offen, F2 und F5 als fehlender Lauf und Hinweis, F6 behoben. Die Nachbesserung ist TASK-156 (PR #396, Status BEREIT ZUR PRÜFUNG); sie ist nicht Teil dieser Abnahme.

**Abnahme:** Holger, 2026-12-18, im Projektgespräch mit „ja“ auf die Frage, ob TASK-132, TASK-136, TASK-137, TASK-139, TASK-140 und TASK-146 nach dem veröffentlichten Release v0.1.0 als Nachweis nach DONE.md verschoben werden, mit der Vorgabe, nur Aufgaben ohne offene rote Tests und ohne offene Fremddienst Integration abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** TASK-156 (Befunde F1, F3, F4 und F7 der Codex Nachprüfung von TASK-146, PR #396) bleibt BEREIT ZUR PRÜFUNG in TODO.md und ist nicht abgenommen.

**Referenz:** Reservierung #375 (f622daf), Ergebnis #377 (6fa96f6); DEC-178; Release [v0.1.0](https://github.com/1uedev/task-manager/releases/tag/v0.1.0) mit Lauf 50246180126; Abschluss mit diesem PR.

## TASK-140 Befunde N1 bis N6 und Hinweise H1 und H2 der Codex Prüfung von TASK-139 beheben

**Bezug:** REQ-OPS-004, REQ-OPS-005, REQ-OPS-006, REQ-SEC-001; ACC-008; DEC-162, DEC-166, DEC-167, DEC-170, DEC-171; docs/REVIEW_TASK-139_PR-360.md; docs/OPERATIONS.md (Prüffälle O01 und O11). **Verantwortlich:** claude-20261125-opsfix-05. **Abgeschlossen:** 2026-12-18.

**Abnahmekriterien:**
1. N1 bis N6 und H1 und H2 sind nach den Regeln behoben, mit den Gegenproben; die Einrichtung in GitHub bleibt als offener Schritt für Holger benannt.
2. Backend Tests, Lebenszyklusprüfung und die Workflows „Update“ und „Restore“ sind grün.
3. docs/INSTALL.md, docs/BACKUP_RESTORE.md, TODO.md und DEC-171 entsprechen dem Code.

**Umfang:** Behebung der Befunde N1 bis N6 und der Hinweise H1 und H2 aus docs/REVIEW_TASK-139_PR-360.md im Workflow „Release“ und seinen Prüfungen, der Schemaprüfung des Backends, dem Sicherungsdienst, der Updateprüfung, `deploy/check-images.sh` und in docs/INSTALL.md und docs/BACKUP_RESTORE.md. Hinweis H3 bestätigt nur den Stand und braucht keine Änderung. Nicht Teil: Betriebsübersicht (TASK-133), Messung und Freigabe (TASK-134), eine tatsächliche Veröffentlichung.

**Ergebnis:** Umgesetzt auf claude/project-thread-elfpvq ohne Migration. N1: `tools/release/first-releasable` nennt den Merge von PR #360 (9de437d), den ersten Stand, dessen Workflow `Release` nur von Hand startet. `check-tag.sh` liest die Datei aus dem Stand von main und lehnt ein Tag auf einem älteren Commit ab, ebenso ein Tag, dessen eigener Workflow noch auf `push` oder `create` reagiert, und einen Stand von main ohne diese Datei; Gegenproben in `tests/test_release_tools.py` mit einem Commit davor und einem späteren Commit mit wieder eingeführtem Tag Auslöser. docs/INSTALL.md beschreibt die historischen Auslöser (TASK-132 bis TASK-137) und was bei einem Tag darauf zu tun ist. N2: Der Job `release` vergleicht den Commit des Tags in `origin` (auch annotiert) unmittelbar vor dem Anlegen, legt das Release als Entwurf an, vergleicht erneut, löscht den Entwurf bei Abweichung und veröffentlicht erst dann, mit einem letzten Vergleich danach. Die Funktion steht im Workflow von main, weil der Job den getaggten Stand auscheckt; der Test führt genau diesen Block gegen ein synthetisches Remote mit leichtem, annotiertem, unbekanntem und später umgesetztem Tag aus. Schritt 4 der Anleitung schaltet unveränderliche Releases ein. N3: `CONNECTION_ONLY` nennt nur noch Datenquelle, Adresse, Konto, Passwort, Treiber, Wiederholungen und Protokollierung; JDBC Eigenschaften und Kerberos Datei werden verglichen. ClassLoader und Plugins sind an das Image gebunden (der des Images oder der eingebettete Tomcat direkt darüber ohne eigene Ressourcen; Pluginklassen mit allen Einstellungen wie bei einer frischen Konfiguration). Vor jeder Prüfung muss die Verbindung genau den Suchpfad `public` haben. Gegenproben in `SchemaGuardSettingsTest` mit einem ClassLoader mit zusätzlicher Migration, einem geänderten Plugin, `jdbcProperties(currentSchema)` und Verbindungen mit `currentSchema` und `options`. N4: `unique_name` liest beim ersten Lauf ohne Zähler zusätzlich die Namen aller Sicherungen im Ziel (`restic snapshots`, auch Kandidaten) und bricht ohne Namen ab, wenn das Ziel nicht lesbar ist; Regression in `tests/test_backup_names.py` mit aufbewahrtem Punkt 10:00:00, `latest-point` 09:59:59 und Basis 08:00:00. N5: Die Rückkehr kontrolliert nur lesend vor `docker compose down`; der Archivblock bricht beim ersten Fehler ab, benennt ein Archiv erst nach `tar -tzf` und meldet nur bei beiden Erfolg; der Löschblock verlangt beide lesbaren Archive oder ausdrücklich `archive=nein`. `tests/test_return_blocks.py` führt die Blöcke der Anleitung mit Ersatz für Docker aus, die Updateprüfung mit echten Volumes, je mit gescheitertem erstem Archiv. N6: Die Regel trägt `--ctdir ORIGINAL`; die Anleitung beschreibt die Prüfung vom Proxy mit Antwortverkehr, einen größeren Abruf, den zweiten Rechner und den Zähler der Regel. Eine echte Firewall wurde nicht geändert; die Prüfung bleibt beim Betreiber. H1: `up_ports` wählt nur selbst gewählte Ports neu, auch neben einem festen (`tests/test_update_ports.py`). H2: `check-images.sh` lehnt mehrzeilige Werte ausdrücklich ab (`tests/test_check_images.py`). H3 ohne Änderung.

Nachweis des Veröffentlichens am 2026-12-18: Holger hat die Umgebung `release` (Required reviewer, Branch Regel `main`, kein Bypass durch Administratoren), den Tag Regelsatz `release-tags` für `v*` und die unveränderlichen Releases eingerichtet und das Tag `v0.1.0` auf d5de230 gesetzt. Der Workflow `Release` (Lauf 50246180126, von Hand auf main gestartet) bestand: Job `check` grün, nach Holgers Freigabe baute der Job `release` beide Images, erzeugte SBOM und Schwachstellenbericht, veröffentlichte sie in ghcr.io, legte Digests, Berichte, Prüfsummen und das Paket der Vorlage an und veröffentlichte das Release, das sich als unveränderlich meldet; der Schritt „Way back after a failure“ wurde übersprungen, das Tag zeigt weiter auf d5de230. Release: https://github.com/1uedev/task-manager/releases/tag/v0.1.0 (Digests: `sha256:4a8531957e59b7db7f3b089a2f47f9102915d085735621c61323087c9b6ac1be` für die Anwendung, `sha256:903e7faafba3707a2ab8ab567524656bf69e84e26e421b613572ff82a4db046b` für den Sicherungsdienst). Ob Befunde des Schwachstellenberichts eine Freigabe verhindern, entscheidet die V1 Freigabeprüfung (TASK-134); die Pakete in ghcr.io sind bis zu Holgers Freigabe privat.

**Prüfungen:** Wie in der Übergabe unter „Ergebnis“ vermerkt und im Ergebnis PR ausgewiesen (Repository Prüfungen, gezielte Tests der geänderten Teile, Lauf der Updateprüfung und CI des Ergebnis PR). Hinzu kommt die Prüfung am echten Lauf des Workflows `Release` vom 2026-12-18 (siehe Ergebnis).

**Review:** Codex Prüfung [docs/REVIEW_TASK-140_PR-364.md](docs/REVIEW_TASK-140_PR-364.md) mit Befunden F1 bis F7; sie sind in TASK-146 behoben.

**Abnahme:** Holger, 2026-12-18, im Projektgespräch mit „ja“ auf die Frage, ob TASK-132, TASK-136, TASK-137, TASK-139, TASK-140 und TASK-146 nach dem veröffentlichten Release v0.1.0 als Nachweis nach DONE.md verschoben werden, mit der Vorgabe, nur Aufgaben ohne offene rote Tests und ohne offene Fremddienst Integration abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #361 (0ae4357), Ergebnis #364 (d46c1b4); DEC-171; Release [v0.1.0](https://github.com/1uedev/task-manager/releases/tag/v0.1.0) mit Lauf 50246180126; Abschluss mit diesem PR.

## TASK-139 Befunde F1 bis F10 und Hinweise H1 bis H4 der Codex Prüfung von TASK-137 beheben

**Bezug:** REQ-OPS-004, REQ-OPS-005, REQ-OPS-006, REQ-SEC-001; ACC-008; DEC-162, DEC-166, DEC-167, DEC-170; docs/REVIEW_TASK-137_PR-355.md; docs/OPERATIONS.md (Prüffälle O01 und O11). **Verantwortlich:** claude-20261125-opsfix-04. **Abgeschlossen:** 2026-12-18.

**Abnahmekriterien:**
1. F1 bis F10 und H1 bis H4 sind nach den Regeln behoben, mit den Gegenproben; die Einrichtung in GitHub bleibt als offener Schritt für Holger benannt.
2. Backend Tests, Lebenszyklusprüfung und die Workflows „Update“ und „Restore“ sind grün.
3. docs/INSTALL.md, docs/BACKUP_RESTORE.md, TODO.md und DEC-170 entsprechen dem Code.

**Umfang:** Behebung der Befunde F1 bis F10 und der Hinweise H1 bis H4 aus docs/REVIEW_TASK-137_PR-355.md in den Workflows „Release“ und „Update“, den Proben unter `tools/`, der Betriebsvorlage `deploy/`, dem Sicherungsdienst, der Schemaprüfung des Backends und in docs/INSTALL.md und docs/BACKUP_RESTORE.md. Nicht Teil: Betriebsübersicht (TASK-133), Messung und Freigabe (TASK-134), eine tatsächliche Veröffentlichung.

**Ergebnis:** Umgesetzt auf claude/project-thread-elfpvq ohne Migration. F1: Der Workflow `Release` hat keinen Push Auslöser mehr; Holger startet ihn auf main mit dem Tag als Eingabe (`workflow_dispatch`). Workflow und `tools/release/check-tag.sh` kommen damit aus dem Commit von main beim Start; der Job `check` checkt genau diesen Commit aus (`GITHUB_SHA`, Referenzzeitpunkt), holt vom Tag nur die Git Objekte, lehnt einen Lauf auf einem anderen Branch ab und prüft, dass der Commit des Tags in der Geschichte dieses Commits liegt; erst nach Prüfung und Freigabe läuft Code des Tags. Gegenproben in `tests/test_release_tools.py`: ein erst nach dem Start auf main gekommener Commit, eine bewegliche oder unbekannte Referenz, ein Lauf außerhalb von main, kein Push Auslöser. F2: docs/INSTALL.md legt den Tag Regelsatz über die REST Schnittstelle mit `actor_type` `User` an, mit Kontrolle der Bypass Liste (genau ein Eintrag mit Holgers Kontonummer) und der Ablehnung eines anderen Kontos; die Einrichtung bleibt Holgers offener Schritt, ebenso die Umgebung `release` jetzt mit dem Branch `main`. F3: `tools/update/release-files.sh` vergleicht je Datei genau die gezählte Zeile, Text- und Binärzeilen gleich; beide Kombinationen mit falscher Prüfsumme getestet. F4: `pg_trgm` behält die Rolle, die es angelegt hat (Verwaltungskonto, im Bestand aus TASK-136 `taskmanager_migrate`), beschrieben in deploy/db-roles.sql und docs/INSTALL.md; `DatabaseRolesTest.anInstallationOfTheTemplateOfTask136KeepsTheExtensionWithTheMigrationRole` spielt das Rollenskript von TASK-136 und V0033 mit der Migrationsrolle nach und prüft Eigentum, Funktionsrechte, Nutzung und Ablehnung von Änderungen durch die Laufzeitrolle. F5: `SchemaGuard.refuseChangedConfiguration` vergleicht jeden Wert von `Configuration` außer einer benannten Liste für Verbindung und Laden, Objekte nach Klasse; Platzhalter, Callbacks, Standard Callbacks, Schemaanlage und weitere sind in `SchemaGuardSettingsTest` geprüft. F6: `unique_name` übernimmt `base-name` und `latest-point` eines Volumes ohne Zähler und bricht bei unlesbarem Zustand ab; Altbestand mit eingefrorener und zurückgestellter Uhr in `tests/test_backup_names.py`. F7: Jeder Container der beiden Images prüft beide Angaben beim Start (`OperationsStart.imageRefusal`, Einstieg des Sicherungsimages), auch bei `run --no-deps`; Gegenprobe mit je einem falschen Wert neben einem gültigen in `OperationsStartImagesTest` und in der Updateprüfung. F8: Die Updateprüfung macht je Phase `files.cleanup` fällig, und die Probe zählt nur einen danach angelegten und beendeten Lauf, ein frischer Fehler beendet sie; `tools/update/files-fingerprint.sh` prüft jede Dateilesung einzeln; Gegenproben in `tests/test_update_probe.py`. F9: Der Rückkehrschritt 4 ist in Kontrolle, Sicherung und einen Löschblock getrennt, der Projekt und Labels beider Volumes gegen den eingetragenen Namen prüft; die Updateprüfung führt genau diesen Block aus, erst mit falschem Namen (abgelehnt), dann mit dem richtigen. F10: `tools/caddy/check-log.sh` übergibt die Werte nur per Namen aus der Umgebung und sucht sie aus geschützten Dateien; Befunde nennen nur Fall und Feld. H1: eigener synthetischer gespeicherter Fehler von V(n+1) in der Updateprüfung, `migrate` mit 2 und Start abgelehnt, jeweils mit der eigenen Meldung. H2: beschrifteter Zwischencontainer, bis zu drei Versuche mit neuen Ports. H3: Metadaten erst vollständig gelesen, dann durchsucht. H4: Firewall Regel mit `--ctorigdst` und `--ctorigdstport`. Prüfungen: siehe Ergebnis PR.

Nachweis des Veröffentlichens am 2026-12-18: Holger hat die Umgebung `release` (Required reviewer, Branch Regel `main`, kein Bypass durch Administratoren), den Tag Regelsatz `release-tags` für `v*` und die unveränderlichen Releases eingerichtet und das Tag `v0.1.0` auf d5de230 gesetzt. Der Workflow `Release` (Lauf 50246180126, von Hand auf main gestartet) bestand: Job `check` grün, nach Holgers Freigabe baute der Job `release` beide Images, erzeugte SBOM und Schwachstellenbericht, veröffentlichte sie in ghcr.io, legte Digests, Berichte, Prüfsummen und das Paket der Vorlage an und veröffentlichte das Release, das sich als unveränderlich meldet; der Schritt „Way back after a failure“ wurde übersprungen, das Tag zeigt weiter auf d5de230. Release: https://github.com/1uedev/task-manager/releases/tag/v0.1.0 (Digests: `sha256:4a8531957e59b7db7f3b089a2f47f9102915d085735621c61323087c9b6ac1be` für die Anwendung, `sha256:903e7faafba3707a2ab8ab567524656bf69e84e26e421b613572ff82a4db046b` für den Sicherungsdienst). Ob Befunde des Schwachstellenberichts eine Freigabe verhindern, entscheidet die V1 Freigabeprüfung (TASK-134); die Pakete in ghcr.io sind bis zu Holgers Freigabe privat.

**Prüfungen:** Wie in der Übergabe unter „Ergebnis“ vermerkt und im Ergebnis PR ausgewiesen (Repository Prüfungen, gezielte Tests der geänderten Teile, Lauf der Updateprüfung und CI des Ergebnis PR). Hinzu kommt die Prüfung am echten Lauf des Workflows `Release` vom 2026-12-18 (siehe Ergebnis).

**Review:** Codex Prüfung [docs/REVIEW_TASK-139_PR-360.md](docs/REVIEW_TASK-139_PR-360.md) mit Befunden N1 bis N6 und Hinweisen H1 und H2; sie sind in TASK-140 behoben.

**Abnahme:** Holger, 2026-12-18, im Projektgespräch mit „ja“ auf die Frage, ob TASK-132, TASK-136, TASK-137, TASK-139, TASK-140 und TASK-146 nach dem veröffentlichten Release v0.1.0 als Nachweis nach DONE.md verschoben werden, mit der Vorgabe, nur Aufgaben ohne offene rote Tests und ohne offene Fremddienst Integration abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #358 (59bd4cf), Ergebnis #360 (9de437d); DEC-170; Release [v0.1.0](https://github.com/1uedev/task-manager/releases/tag/v0.1.0) mit Lauf 50246180126; Abschluss mit diesem PR.

## TASK-137 Befunde N1 bis N12 und Hinweise H1 bis H5 der Codex Prüfung von TASK-136 beheben

**Bezug:** REQ-OPS-004, REQ-OPS-005, REQ-OPS-006, REQ-SEC-001; ACC-008; DEC-162, DEC-166, DEC-167; docs/REVIEW_TASK-136_PR-350.md; docs/OPERATIONS.md (Prüffälle O01 und O11). **Verantwortlich:** claude-20261123-opsfix-03. **Abgeschlossen:** 2026-12-18.

**Abnahmekriterien:**
1. N1 bis N12 und H1, H3, H5 sind nach den Regeln behoben, mit den Gegenproben; die Einrichtung in GitHub bleibt als offener Schritt für Holger benannt.
2. Backend Tests, Lebenszyklusprüfung und die Workflows „Update“ und „Restore“ sind grün.
3. docs/INSTALL.md, docs/BACKUP_RESTORE.md, TODO.md und DEC-167 entsprechen dem Code.

**Umfang:** Behebung der Befunde N1 bis N12 und der Hinweise H1, H3 und H5 aus docs/REVIEW_TASK-136_PR-350.md in der Schemaprüfung und den Einstiegen des Backends, den Datenbankrollen, der Betriebsvorlage `deploy/`, dem Sicherungsdienst, der Caddy Vorlage, den Workflows „Release“, „Update“ und „Restore“, den Proben unter `tools/` und in docs/INSTALL.md, docs/BACKUP_RESTORE.md und docs/OPERATIONS.md. Nicht Teil: Betriebsübersicht (TASK-133), Messung und Freigabe (TASK-134), weitere Proxys, Hochverfügbarkeit, eine tatsächliche Veröffentlichung.

**Ergebnis:** Umgesetzt auf claude/project-thread-elfpvq mit Migration V0073. N1: Die Vorlage startet jeden Prozess über `java -jar app.jar operations` (`OperationsStart`); so gestartet prüft `SchemaGuard` immer und lehnt jeden Modus außer leer und `verify` ab, nur `migrate` migriert (`MigrateCommandTest.aProcessOfTheOperationsTemplateNeverMigratesWhateverTheModeSays`, Profil und Umgebung). N2: typgerechter Vergleich der wirksamen Flyway Konfiguration mit exakter Ablage, leerer Satz abgelehnt (`SchemaGuardSettingsTest`, `aProfileAnExcludedFlywayAndAnotherSpellingAreRefused`). N3: V0073 nimmt der Laufzeitrolle Schreibrechte an `flyway_schema_history` und `files_purge_hold` und die Sperrfunktionen; `db-roles.sql` legt Schema an `taskmanager_migrate` und `pg_trgm` an das Verwaltungskonto, Übergang mit Folgen, Partition, Typen, Sichten und Funktion zweimal geprüft; `reset-admin-password`, `rebuild-search` und ein Ausführer laufen im Test als Laufzeitrolle (`DatabaseRolesTest`). N4: eindeutige Punkt- und Basisnamen (`tests/test_backup_names.py`). N5: Caddy ohne Query, Referrer, Cookies und querytragendes `Location` in Erfolg, Weiterleitung der Anwendung, HTTPS Weiterleitung und 502 (`tools/caddy/check-log.sh` grün, gegen TASK-136 rot). N6: Job `check` mit Leserechten beim Push, Job `release` baut genau den geprüften Commit; Anleitung ohne Bypass, nur Holgers Konto. N7: Vorlage kennt nur `…@${TASK_MANAGER_IMAGE_DIGEST}`; Updateprüfung zeigt mit lokal getaggten Images, dass pull, up --no-deps und run --no-deps von migrate und backup abgelehnt werden. N8: fester Stand nur ohne stabiles Release, sonst Rückgabewert 3; `tools/update/release-files.sh` verlangt je eine Prüfsummenzeile; kein zweiter Pull; Bericht mit Tag, Commit und Digests (`tests/test_update_base.py`, `tests/test_update_release_files.py`). N9: Inventar aller 51 vom Seed gefüllten Tabellen mit benannter Ausschluss- und Pflichtliste, Gegenprobe mit gelöschter Mailvorlage, Suche nach Projekt, Nummer und Titel, aktiver Ausführer mit erfolgreichem wiederkehrendem Auftrag, Abbruch bei Lesefehlern. N10: Punkt vor dem Wechsel, synthetische nächste Version mit bestätigter V0074 und wirklich scheiternder V0075, Rückkehr mit aufbewahrtem Paket und `.env`, Prüfung von Projekt und Volumes, Rückgabewert 3; Anleitung „Rückkehr“ in neun Schritten, `up -d --wait db`, Fehlertext mit Verweis auf den Rückweg. N11: entfernter Proxy über eigenes Netz oder `DOCKER-USER` mit Zugriffstest von zwei Rechnern; `tools/release/check-package.sh` im Workflow und in `tests/test_release_tools.py`; die Restore Probe verweist auf den Quellstand des Tags. N12: Suchmuster aus geschützter Datei, synthetischer Rollenfehler bei `log_statement=all` ohne Passwort in Ausgabe und Datenbanklog, Reichweite der Imageprüfung benannt, restore-check ohne Passwörter in Argumenten. H1: frühere Fehler einer unbekannten Migration benannt (`aFailedMigrationUnknownToTheImageIsNamedAsSuch`); in der Updateprüfung lehnt die vorherige Version die neuere Datenbank mit „newer than this image“ ab, weil PostgreSQL die gescheiterte Migration zurückrollt. H3: Netze und Testimages in der Abschlussaktion, Hostports je Lauf. H5: Ausschnitt und Passwortliste in docs/BACKUP_RESTORE.md. Nachweise: Repository Prüfungen, 77 Python Tests, Backend Tests der geänderten Klassen mit Java 21 und PostgreSQL 16, lokaler Lauf von `tools/update/update-check.sh` von V0069 auf V0073 grün (911 Zeilen in 51 Tabellen und 3 Dateien gleich, Rückkehr auf den Punkt mit Vorgängerpaket). **Offen für Holger:** Umgebung `release` und Tag Regelsatz nach docs/INSTALL.md, „Veröffentlichen einer Version“. Grenzen: das Holen privater Images mit Anmeldung läuft erst ab dem ersten Release mit; bis dahin belegt ein synthetisches Paar die Rückkehr.

Nachweis des Veröffentlichens am 2026-12-18: Holger hat die Umgebung `release` (Required reviewer, Branch Regel `main`, kein Bypass durch Administratoren), den Tag Regelsatz `release-tags` für `v*` und die unveränderlichen Releases eingerichtet und das Tag `v0.1.0` auf d5de230 gesetzt. Der Workflow `Release` (Lauf 50246180126, von Hand auf main gestartet) bestand: Job `check` grün, nach Holgers Freigabe baute der Job `release` beide Images, erzeugte SBOM und Schwachstellenbericht, veröffentlichte sie in ghcr.io, legte Digests, Berichte, Prüfsummen und das Paket der Vorlage an und veröffentlichte das Release, das sich als unveränderlich meldet; der Schritt „Way back after a failure“ wurde übersprungen, das Tag zeigt weiter auf d5de230. Release: https://github.com/1uedev/task-manager/releases/tag/v0.1.0 (Digests: `sha256:4a8531957e59b7db7f3b089a2f47f9102915d085735621c61323087c9b6ac1be` für die Anwendung, `sha256:903e7faafba3707a2ab8ab567524656bf69e84e26e421b613572ff82a4db046b` für den Sicherungsdienst). Ob Befunde des Schwachstellenberichts eine Freigabe verhindern, entscheidet die V1 Freigabeprüfung (TASK-134); die Pakete in ghcr.io sind bis zu Holgers Freigabe privat.

**Prüfungen:** Wie in der Übergabe unter „Ergebnis“ vermerkt und im Ergebnis PR ausgewiesen (Repository Prüfungen, gezielte Tests der geänderten Teile, Lauf der Updateprüfung und CI des Ergebnis PR). Hinzu kommt die Prüfung am echten Lauf des Workflows `Release` vom 2026-12-18 (siehe Ergebnis).

**Review:** Codex Prüfung [docs/REVIEW_TASK-137_PR-355.md](docs/REVIEW_TASK-137_PR-355.md) mit Befunden F1 bis F10 und Hinweisen H1 bis H4; sie sind in TASK-139 behoben.

**Abnahme:** Holger, 2026-12-18, im Projektgespräch mit „ja“ auf die Frage, ob TASK-132, TASK-136, TASK-137, TASK-139, TASK-140 und TASK-146 nach dem veröffentlichten Release v0.1.0 als Nachweis nach DONE.md verschoben werden, mit der Vorgabe, nur Aufgaben ohne offene rote Tests und ohne offene Fremddienst Integration abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #352 (f80502c), Ergebnis #355 (48bbbca); DEC-167; Release [v0.1.0](https://github.com/1uedev/task-manager/releases/tag/v0.1.0) mit Lauf 50246180126; Abschluss mit diesem PR.

## TASK-136 Befunde F1 bis F12 und Hinweise H1 bis H4 der Codex Prüfung von TASK-132 beheben

**Bezug:** REQ-OPS-004, REQ-OPS-005, REQ-OPS-006, REQ-SEC-001; ACC-008; DEC-162, DEC-166; docs/REVIEW_TASK-132_PR-347.md; docs/OPERATIONS.md (Prüffälle O01 und O11). **Verantwortlich:** claude-20261123-opsfix-02. **Abgeschlossen:** 2026-12-18.

**Abnahmekriterien:**
1. F1 bis F12 und H1 bis H4 sind nach den Regeln behoben, mit den Gegenproben; F7 ist in GitHub eingerichtet oder als offener Schritt für Holger benannt.
2. Backend Tests, Lebenszyklusprüfung und die Workflows „Update“ und „Restore“ sind grün.
3. docs/INSTALL.md, docs/BACKUP_RESTORE.md, TODO.md und DEC-166 entsprechen dem Code.

**Umfang:** Behebung der Befunde F1 bis F12 und der Hinweise H1 bis H4 aus docs/REVIEW_TASK-132_PR-347.md in der Schemaprüfung und den Einstiegen des Backends, der Betriebsvorlage `deploy/`, dem Sicherungsdienst, den Workflows „Release“ und „Update“, der Probe `tools/update` und in docs/INSTALL.md, docs/BACKUP_RESTORE.md und docs/OPERATIONS.md. Nicht Teil: Betriebsübersicht (TASK-133), Messung und Freigabe (TASK-134), weitere Proxys, Hochverfügbarkeit, eine tatsächliche Veröffentlichung.

**Ergebnis:** Umgesetzt auf claude/project-thread-elfpvq mit Migration V0072. F1: der Einstieg registriert den Befehl, `MigrateCommandRunner` und `RestoreCommandRunner` hängen an `@ConditionalOnContainerCommand`, keine Eigenschaft gibt das Recht (`MigrateCommandTest.noSettingLetsAWebProcessAWorkerOrAnotherCommandMigrate`). F2 und H1: `SchemaGuard` lehnt für `migrate` und `verify` abgeschaltetes Flyway und jede Flyway Einstellung außer den vier festen ab und verweigert einen Start ohne Prüfung; unbekannter Modus ohne Rohwert, Fehler „in this run“ und „in an earlier run“ getrennt (vier neue Tests). F3: `deploy/db-roles.sql` mit `DatabaseRolesTest` (neue Installation, Übergang einer älteren zweimal, Vorführung ohne Rollen; Laufzeitrolle ohne DDL, Sicherungsrolle nur mit ihrem Anteil), V0072. F4: Punkt der Updateprüfung mit drei Anhängen und Wikibild (4 Inhalte). F5: Sperre im Zustandsvolume für jeden Punkt, Gegenprobe in der Updateprüfung mit laufendem Punkt des Dienstes und Rückkehr auf genau diesen Punkt. F6: Filter in `Caddyfile`, `tools/caddy/check-log.sh` grün und gegen das alte Format rot. F7: `environment: release`, `tools/release/check-tag.sh` mit `tests/test_release_tools.py`; **offen für Holger:** Umgebung `release` und Tag Regelsatz nach docs/INSTALL.md, „Veröffentlichen einer Version“. F8: Dienst `images` mit `check-images.sh`, Testweg `tools/update/compose.test.yaml`, Tag in der Updateprüfung abgelehnt. F9: `tools/update/choose_base.py` mit `tests/test_update_base.py`, Weg über Release Paket und Digests im Workflow; bis zum ersten Release fester Stand. F10: 27 Tabellen und Inhalte des Dateispeichers, Hoch und Herunterladen vor und nach dem Austausch, Kernabläufe über TLS. F11: Abschnitt „Rückkehr“ und Lauf nach synthetisch gescheitertem Update. F12: `compose.proxy.yaml`, Paket nach `tools/release/bundle.py` mit Verweisprüfung, Registries genannt. H2: Passwörter nur über Umgebung, Dateien unter dem Arbeitsverzeichnis. H3: Pfadfilter, Projektname je Lauf, Aufräumfehler protokolliert, Schritt für abgebrochene Läufe. H4: Release nennt die Version von `openssh-client` aus dem SBOM. Nachweise: Repository Prüfungen und 63 Python Tests grün, Backend `./mvnw verify` mit Java 21, Lebenszyklusprüfung, lokaler Lauf von `tools/update/update-check.sh` von V0069 auf V0072 (461 Zeilen in 27 Tabellen und 3 Dateien gleich, Rückweg grün). Grenzen: der Weg über ein veröffentlichtes Release läuft erst mit dem ersten Release; die Probe der Rücksicherung behält für ihre eigenen Prozesse das Verwaltungskonto.

Nachweis des Veröffentlichens am 2026-12-18: Holger hat die Umgebung `release` (Required reviewer, Branch Regel `main`, kein Bypass durch Administratoren), den Tag Regelsatz `release-tags` für `v*` und die unveränderlichen Releases eingerichtet und das Tag `v0.1.0` auf d5de230 gesetzt. Der Workflow `Release` (Lauf 50246180126, von Hand auf main gestartet) bestand: Job `check` grün, nach Holgers Freigabe baute der Job `release` beide Images, erzeugte SBOM und Schwachstellenbericht, veröffentlichte sie in ghcr.io, legte Digests, Berichte, Prüfsummen und das Paket der Vorlage an und veröffentlichte das Release, das sich als unveränderlich meldet; der Schritt „Way back after a failure“ wurde übersprungen, das Tag zeigt weiter auf d5de230. Release: https://github.com/1uedev/task-manager/releases/tag/v0.1.0 (Digests: `sha256:4a8531957e59b7db7f3b089a2f47f9102915d085735621c61323087c9b6ac1be` für die Anwendung, `sha256:903e7faafba3707a2ab8ab567524656bf69e84e26e421b613572ff82a4db046b` für den Sicherungsdienst). Ob Befunde des Schwachstellenberichts eine Freigabe verhindern, entscheidet die V1 Freigabeprüfung (TASK-134); die Pakete in ghcr.io sind bis zu Holgers Freigabe privat.

**Prüfungen:** Wie in der Übergabe unter „Ergebnis“ vermerkt und im Ergebnis PR ausgewiesen (Repository Prüfungen, gezielte Tests der geänderten Teile, Lauf der Updateprüfung und CI des Ergebnis PR). Hinzu kommt die Prüfung am echten Lauf des Workflows `Release` vom 2026-12-18 (siehe Ergebnis).

**Review:** Codex Prüfung [docs/REVIEW_TASK-136_PR-350.md](docs/REVIEW_TASK-136_PR-350.md) mit Befunden N1 bis N12 und Hinweisen; sie sind in TASK-137 behoben.

**Abnahme:** Holger, 2026-12-18, im Projektgespräch mit „ja“ auf die Frage, ob TASK-132, TASK-136, TASK-137, TASK-139, TASK-140 und TASK-146 nach dem veröffentlichten Release v0.1.0 als Nachweis nach DONE.md verschoben werden, mit der Vorgabe, nur Aufgaben ohne offene rote Tests und ohne offene Fremddienst Integration abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #349 (2775567), Ergebnis #350 (135a2c3); DEC-166; Release [v0.1.0](https://github.com/1uedev/task-manager/releases/tag/v0.1.0) mit Lauf 50246180126; Abschluss mit diesem PR.

## TASK-132 Installation, Version und Update für den Betrieb (A18 Teil 2)

**Bezug:** REQ-OPS-001, REQ-OPS-002, REQ-OPS-003, REQ-OPS-005, REQ-SEC-001; OPEN-012; ACC-008; docs/OPERATIONS.md (Referenzinstallation, Updates und Rückkehr, Prüffälle O01, O11). **Verantwortlich:** claude-20261123-ops-01. **Abgeschlossen:** 2026-12-18.

**Abnahmekriterien:**
1. Eine Installation nach Anleitung mit `deploy/compose.yaml` startet mit TLS; ein Austausch der Container behält Daten und Konfiguration, das Image enthält keine Geheimnisse (O01).
2. Ein Start mit fehlender Migration oder neuerer Datenbank wird mit klarer Meldung abgewiesen; `migrate` läuft genau einmal (O11).
3. Der Workflow „Update“ besteht mit Datenerhalt; der Veröffentlichungsworkflow erzeugt Digest, SBOM und Schwachstellenbericht und veröffentlicht nur auf ein Tag.
4. Installations und Updateanleitung mit Versionsmatrix und Liste der ausgehenden Verbindungen.

**Umfang:** Betriebsvorlage `deploy/compose.yaml` mit TLS Einstieg, Versionen und Veröffentlichung des Images auf ein Tag von Holger, der Befehl `migrate` mit Startprüfung der Schemaversion, der Updatepfad mit Workflow und die Installations und Updateanleitung. Nicht Teil: unterbrechungsfreie Updates, automatische Updates, andere Plattformen, Fernwartungswerkzeug.

**Ergebnis:** - Befehl `migrate` (`MigrateCommandRunner`) und Startprüfung `SchemaGuard` mit `TASK_MANAGER_SCHEMA_MODE`: `migrate` (Vorgabe, Vorführung unverändert) oder `verify` (Betriebsvorlage). `verify` startet nicht bei fehlenden Migrationen, bei einer Datenbank, die neuer ist als das Image, oder nach einer gescheiterten Migration, jeweils mit klarer Meldung; `migrate` lehnt eine neuere Datenbank mit Rückgabewert 2 ab und läuft dank der Sperre von Flyway genau einmal.
- Betriebsvorlage `deploy/compose.yaml` mit Caddy 2.10.2 (ACME oder eigenes Zertifikat), Webprozess, Ausführer, PostgreSQL 18.6, Sicherungsdienst und Dienst `migrate`, Grenzen für Speicher und CPU, schreibgeschützte Dateisysteme, ohne Capabilities, Docker Socket und privilegierte Container; dazu `Caddyfile`, `db-init.sh` (Rolle des Sicherungsdienstes) und `.env.example`. Das Sicherungsimage enthält jetzt den ssh Client für SFTP.
- Versionsangaben im Image (`TASK_MANAGER_VERSION`, OCI Labels), Workflow `release.yml` nur auf ein Tag `vMAJOR.MINOR.PATCH` auf main (beide Images, SPDX Komponentenverzeichnis, Schwachstellenbericht, Digests, Vorlage mit Prüfsummen), Workflow `update.yml` mit der Prüfung `tools/update/update-check.sh` vom festen Stand 7731cd0 beziehungsweise der letzten Version.
- Anleitung `docs/INSTALL.md` (Versionsmatrix, Installation, eigener Proxy, Startprüfung, Update, Rückkehr, ausgehende Verbindungen, Grenzen), Entscheidung DEC-162, Hinweise in README.md, backend/README.md, docs/OPERATIONS.md und docs/BACKUP_RESTORE.md.

**Abweichung bei der Übergabe:** Der Veröffentlichungsworkflow wurde nicht ausgeführt, weil er nur auf ein Tag von Holger läuft; das Komponentenverzeichnis wurde lokal mit derselben syft Version aus dem Image erzeugt, der Schwachstellenbericht nicht. Das Sicherungsimage mit ssh Client ließ sich lokal nicht bauen (Paketquellen gesperrt); den Bau prüft die CI im Workflow „Update“. Befund F8 der Prüfung von TASK-131 ist damit erst teilweise behoben; der SFTP Nachweis gehört zur Behebung dieser Befunde.

Nachweis des Veröffentlichens am 2026-12-18: Holger hat die Umgebung `release` (Required reviewer, Branch Regel `main`, kein Bypass durch Administratoren), den Tag Regelsatz `release-tags` für `v*` und die unveränderlichen Releases eingerichtet und das Tag `v0.1.0` auf d5de230 gesetzt. Der Workflow `Release` (Lauf 50246180126, von Hand auf main gestartet) bestand: Job `check` grün, nach Holgers Freigabe baute der Job `release` beide Images, erzeugte SBOM und Schwachstellenbericht, veröffentlichte sie in ghcr.io, legte Digests, Berichte, Prüfsummen und das Paket der Vorlage an und veröffentlichte das Release, das sich als unveränderlich meldet; der Schritt „Way back after a failure“ wurde übersprungen, das Tag zeigt weiter auf d5de230. Release: https://github.com/1uedev/task-manager/releases/tag/v0.1.0 (Digests: `sha256:4a8531957e59b7db7f3b089a2f47f9102915d085735621c61323087c9b6ac1be` für die Anwendung, `sha256:903e7faafba3707a2ab8ab567524656bf69e84e26e421b613572ff82a4db046b` für den Sicherungsdienst). Ob Befunde des Schwachstellenberichts eine Freigabe verhindern, entscheidet die V1 Freigabeprüfung (TASK-134); die Pakete in ghcr.io sind bis zu Holgers Freigabe privat.

**Prüfungen:** `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `python3 -m unittest discover -s tests`, Backend `./mvnw test` mit Java 21 lokal (CI prüft Java 25) einschließlich der sechs Tests von `MigrateCommandTest`, `backend/scripts/lifecycle-check.sh` mit der neuen Phase `schema` und einem Start im Modus `verify`. Die Updateprüfung lief vollständig auf diesem Rechner: V0069 nach V0070 mit Demodaten hinter TLS mit eigener CA, Start vor `migrate` abgewiesen, zweiter `migrate` ohne Änderung, Datenfingerabdruck gleich (4 Projekte, 43 Tickets, 16 Tags, 7 Konten), Kernabläufe über TLS, Austausch der Container, Sicherungspunkt mit eigener Rolle, keine Geheimnisse im Image, keine privilegierten Container. Protokolle: update-2026-11-23/.

**Review:** Codex Prüfung [docs/REVIEW_TASK-132_PR-347.md](docs/REVIEW_TASK-132_PR-347.md) mit Befunden F1 bis F12 und Hinweisen H1 bis H4; sie sind in TASK-136 behoben.

**Abnahme:** Holger, 2026-12-18, im Projektgespräch mit „ja“ auf die Frage, ob TASK-132, TASK-136, TASK-137, TASK-139, TASK-140 und TASK-146 nach dem veröffentlichten Release v0.1.0 als Nachweis nach DONE.md verschoben werden, mit der Vorgabe, nur Aufgaben ohne offene rote Tests und ohne offene Fremddienst Integration abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Ergebnis #347 (0b79048); DEC-162; Release [v0.1.0](https://github.com/1uedev/task-manager/releases/tag/v0.1.0) mit Lauf 50246180126; Abschluss mit diesem PR.

## TASK-135 Befunde F1 bis F11 und Hinweise H1 bis H3 der Codex Prüfung von TASK-131 beheben

**Bezug:** REQ-OPS-004, REQ-OPS-006, REQ-DATA-003, REQ-SEC-001; ACC-008; DEC-161, DEC-165; docs/REVIEW_TASK-131_PR-345.md; docs/OPERATIONS.md (Prüffälle O06 bis O10). **Verantwortlich:** claude-20261123-opsfix-01. **Abgeschlossen:** 2026-11-23.

**Abnahmekriterien:**
1. F1 bis F11 und H1 bis H3 sind nach den Regeln behoben, mit den Gegenproben.
2. Backend Tests, Lebenszyklusprüfung und der Workflow „Restore“ mit den neuen Fehlerfällen sind grün.
3. docs/BACKUP_RESTORE.md, TODO.md und DEC-165 entsprechen dem Code.

**Umfang:** Behebung der Befunde F1 bis F11 und der Hinweise H1 bis H3 aus docs/REVIEW_TASK-131_PR-345.md im Sicherungsdienst `deploy/backup`, im Modul `operations` und seinen Zugängen, in der Probe `tools/restore`, im Workflow „Restore“ und in docs/BACKUP_RESTORE.md. Nicht Teil: Betriebsübersicht (TASK-133), Messung mit vollem Bestand und Freigabe (TASK-134), Hochverfügbarkeit, weitere Sicherungsziele.

**Ergebnis:** Ergebnis PR #348 (Reservierung #346), Migration V0071 (`files_purge_hold`). F1: Dauerbetrieb prüft jeden kritischen Schritt, ein Lauf wird erst nach erfolgreichem Snapshot als Punkt markiert, verwaiste restic Sperren werden unter `flock` aufgelöst. F2: Die Grenze ist ein benannter Wiederherstellungspunkt (`pg_create_restore_point`) mit archiviertem Segment, die Rücksicherung nutzt `recovery_target_name`. F3: `deploy/archive-wal.sh` archiviert atomar, die Segmentkette wird vor dem Punkt geprüft. F4: Während einer Sicherung löscht das Aufräumen keine Inhalte (`files_purge_hold`). F5: Ein Punkt gilt erst als erfolgreich, wenn eine abgeschottete Instanz isoliert gestartet ist und die Inhalte nach Prüfsumme und Größe geprüft sind (`restore-place`). F6: `ContainerCommand` bindet den Prozesstyp an den Anwendungstyp. F7: `after-restore` läuft in einer Transaktion mit `for update skip locked`. F8 bis F11: Probe über ssh auf ein synthetisches SFTP Ziel, neun ausführbare Schritte in docs/BACKUP_RESTORE.md, Probe mit Ausführer, Mail Senke, Antworten, Dateien und KI Lauf, stabile Messgrenzen. H1 bis H3: Pfadfilter, Passwörter nicht in Prozessargumenten, Aufräumen des lokalen WAL Archivs. Neu nötig: Inhalte des Dateispeichers sind 0640, der Sicherungsdienst liest über die Gruppe 10001. Gemessen: Datenverlust 77 s, Wiederanlauf 128 s (Ziele 3600 s und 14400 s). Bekannte Grenzen: Der KI Lauf entsteht in der Probe per SQL, eine verlangsamte Archivkopie ist nur durch den Aufbau von `archive-wal.sh` abgedeckt. Eine Codex Nachprüfung von TASK-135 liegt nicht vor; ein Bericht dazu ist im Repository nicht vorhanden.

**Prüfungen:** `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `python3 -m unittest discover -s tests`, `git diff --check`; Backend `./mvnw -Djava.version=21 verify` grün; `backend/scripts/lifecycle-check.sh` gegen ein leeres PostgreSQL 18.6 mit 68 Migrationen bestanden; vollständiger lokaler Lauf von `tools/restore/restore-check.sh` gegen das SFTP Ziel bestanden (beschädigte Punkte P5, P4, P3 verworfen, P2 zurückgesichert). Das Sicherungsimage wurde lokal gebaut, weil Paketquellen nicht erreichbar waren; der Workflow baut es wie geliefert. CI des Ergebnis PR beim Merge grün.

**Review:** Keine Codex Nachprüfung von TASK-135 vorhanden; Holger nimmt auf eigene Entscheidung ab. Die Befunde der Codex Prüfung von TASK-131 (docs/REVIEW_TASK-131_PR-345.md) sind in dieser Aufgabe behoben.

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #346, Ergebnis #348 (a667ef5), Abschluss mit diesem PR; DEC-165.

## TASK-131 Sicherung und Wiederherstellung mit praktischem Nachweis (A18 Teil 1)

**Bezug:** REQ-OPS-004, REQ-OPS-006, REQ-DATA-003, REQ-SEC-001; DEC-038; OPEN-012; ACC-008; docs/OPERATIONS.md (Sicherungsziel und vollständige Wiederherstellung, Prüffälle O06 bis O10). **Verantwortlich:** claude-20261123-ops-01. **Abgeschlossen:** 2026-11-23.

**Abnahmekriterien:**
1. Der Dienst `backup` legt alle 15 Minuten einen vollständigen Punkt auf dem Ziel an; eine fehlende Datei oder ein gescheiterter Upload ergibt keinen vollständigen Punkt (O06).
2. Die Rücksicherung auf einer frischen Umgebung stellt Datenbank bis T und passende Dateien wieder her; der Workflow weist Datenverlust unter 60 Minuten und Wiederanlauf unter 240 Minuten für den dokumentierten Bestand aus (O07).
3. Ein beschädigter Punkt oder fehlender Schlüssel führt zum Rückfall auf den älteren Punkt mit Meldung, nie zu einem falschen Erfolg (O08).
4. `after-restore` hält offene Mailantworten an, beendet Sitzungen, verwirft KI Vorschläge und meldet fehlende Inhalte (O09, O10); Tests dafür.
5. Anleitung mit Einrichtung, Schlüsselablage, Zielen, Rücksicherung und Vorlage für Zuständigkeiten.

**Umfang:** Dienst `backup` mit `pg_basebackup`, fortlaufender Archivierung der Schreibprotokolle und restic, gemeinsame Sicherungspunkte von Datenbank und Dateispeicher, Rücksicherung genau bis zum Zeitpunkt eines Punkts, der Befehl `after-restore`, die Prüfung der Dateiinhalte, die Anleitung und ein Workflow, der den vollständigen Ausfall durchspielt und Datenverlust und Wiederanlaufzeit misst. Nicht Teil: Betriebsvorlage mit TLS und Updates (TASK-132), Betriebsübersicht (TASK-133), Messung und Freigabe (TASK-134), Hochverfügbarkeit, automatischer Abgleich von Rechten nach dem Sicherungspunkt, Aufbewahrungsregeln mit Löschung von Fachdaten.

**Ergebnis:** Ergebnis PR #345 (Reservierung #344), Migration V0070 (Sicht `operations_backup_content`, Tabellen `operations_restore_pending` und `operations_audit_event`), Modul `operations`. Eigener Dienst `deploy/backup` (restic 0.18.1 im PostgreSQL 18.6 Image, unprivilegiertes Konto) mit `pg_basebackup`, fortlaufender Archivierung der Schreibprotokolle und je Sicherungspunkt einem restic Stand mit Beschreibung (`manifest.json` mit T, Schreibposition, Basissicherung, Schemaversion und Zahl der Inhalte). `restore.sh points|restore|mark` spielt einen Punkt in eine frische Umgebung zurück und prüft dabei Beschreibung, Basissicherung und Inhalte; ist der neueste Punkt unlesbar, wird der nächstältere genommen und das gesagt. Der Containerbefehl `after-restore <Name>` beendet alle Sitzungen, hält offene Mailantworten als `uncertain` mit `helpdesk.restored` an, verwirft die KI Vorschläge, prüft jeden Inhalt des Dateispeichers über Größe und SHA-256, nennt die Konten mit Rechten für das ganze Unternehmen und schreibt `restore.released`; Webserver und Ausführer verweigern den Start, solange die Vormerkung besteht. Dazu die Probe `tools/restore/`, der Workflow `Restore` und die Anleitung docs/BACKUP_RESTORE.md. Gemessen auf dem Entwicklungsrechner: Datenverlust 11 s, wieder nutzbar nach 105 s (Ziele 3600 s und 14400 s). Die Codex Prüfung (docs/REVIEW_TASK-131_PR-345.md) empfahl nachbessern; Behebung in TASK-135. Benannte Grenzen: Der Nachweis auf der Referenzumgebung mit vollem Bestand bleibt nach DEC-038 Teil von TASK-134; nicht Teil sind Hochverfügbarkeit, Aufbewahrungsregeln mit Löschung (OPEN-016), die Betriebsvorlage (TASK-132) und die Betriebsübersicht (TASK-133).

**Prüfungen:** Probe vollständig lokal: Punkt mit fehlendem Inhalt abgelehnt, beschädigter neuester Punkt übersprungen, `after-restore` beendete 7 Sitzungen und gab die Rechteliste aus, Anmeldung, Ticketliste und Suche danach in Ordnung. `backend/scripts/lifecycle-check.sh` bestanden (67 Migrationen angewendet), Backend `./mvnw test` mit Java 21 (736 Tests, neu `AfterRestoreCommandTest` mit 6), `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `python3 -m unittest discover -s tests`, `npm run verify`, `git diff --check`. CI des Ergebnis PR beim Merge grün. Grenze: Der Workflow `Restore` lief lokal, der erste Lauf auf GitHub erfolgte mit dem Pull Request.

**Review:** Codex Prüfung docs/REVIEW_TASK-131_PR-345.md (nachbessern F1 bis F11, H1 bis H3; Behebung in TASK-135).

**Abnahme:** Holger, 2026-12-17, im Projektgespräch mit „ja“ auf die Frage, ob die älteren Aufgaben mit Status BEREIT ZUR PRÜFUNG gemeinsam abgenommen werden, und mit der Vorgabe, nur Aufgaben ohne offene Fremddienst Integration und ohne offene rote Tests abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #344, Ergebnis #345 (2da1e79), Abschluss mit diesem PR; DEC-161; Folgeaufgabe TASK-135 (DEC-165).

## TASK-166 Schnellen Ablauf für kleine Änderungen einführen

**Bezug:** Arbeitsverfahren (AGENTS.md, docs/AI_WORKFLOW.md); DEC-197; keine Produktanforderung. **Verantwortlich:** claude-20261217-fastlane-01. **Abgeschlossen:** 2026-12-17.

**Abnahmekriterien:** (1) AGENTS.md beschreibt den schnellen Ablauf mit Voraussetzungen, Verfahren, Prüfungen und Rückfall auf den vollen Ablauf. (2) CLAUDE.md, docs/AI_WORKFLOW.md und die PR Vorlage verweisen darauf. (3) DEC-197 hält die Entscheidung fest. (4) Der Ablauf wird für diese Änderung selbst angewendet.

**Umfang:** Holger stimmte am 17. Dezember 2026 dem Vorschlag zu, für kleine Änderungen einen schnellen Ablauf einzuführen, weil der feste Ablauf (Reservierung, Ergebnis PR, Abnahme PR, Selbstprüfung, Codex Auftrag) für Änderungen wie die Breite der Wiki Oberfläche viel Aufwand erzeugt. Nur Regeltexte; keine Änderung am Produkt, an Skripten, Workflows oder Migrationen.

**Ergebnis:** Neuer Abschnitt „Fast lane for small changes (DEC-197)“ in AGENTS.md mit vier Voraussetzungen (eigener Auftrag Holgers, nur Oberfläche, Texte, Layout oder kleine Korrektur, keine Migration, kein Vertrag, keine Rechte, Anmeldung, Dateien, Mail, KI, Betrieb oder CI, eine in Minuten lesbare Änderung), dem Verfahren mit nächster freier TASK-ID ohne eigene DEC-ID, einem PR als Entwurf, dem fertigen DONE.md Eintrag und dem Merge durch Holger als Abnahme, den erlaubten Prüfungen und dem Rückfall auf den vollen Ablauf. Bezüge in CLAUDE.md, in der Liste der Beauftragungen von AGENTS.md, in docs/AI_WORKFLOW.md und in der PR Vorlage.

**Prüfungen:** `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `git diff --check origin/main...HEAD`. Nicht gelaufen: `python3 -m unittest discover -s tests`, weil keine Skripte geändert wurden; die CI führt es aus. Grenze: Der Merge als Abnahme setzt voraus, dass Holger den PR selbst liest und mergt; der Ablauf ersetzt keine fachliche Entscheidung über die Einstufung „klein“, die im Zweifel zum vollen Ablauf führt. Der Reservierungs PR #413 (zeitgleich gemergt) hat dieselben Listen berührt; der Zusammenführungskonflikt wurde durch Nebeneinanderstellen beider Sätze gelöst.

**Review:** Keine getrennte KI Prüfung beauftragt (Schnellablauf).

**Abnahme:** Holger durch Merge dieses PR (Schnellablauf, DEC-197); der Auftrag stammt aus seiner Zustimmung im Projektgespräch am 2026-12-17.

**Referenz:** Dieser PR als einziger PR; verknüpft mit DEC-197.

## TASK-164 Wiki Editor über die volle Breite

**Bezug:** REQ-DOC-001, REQ-DOC-002; DEC-123, DEC-195; frontend/src/styles.css, frontend/tests/browser/wiki.test.mjs. **Verantwortlich:** claude-20261216-wikiwidth-01. **Abgeschlossen:** 2026-12-16.

**Abnahmekriterien:** (1) Im Bearbeitungsmodus ist die Breite des Editors in einem breiten Fenster gleich der Breite des Arbeitsbereichs abzüglich Rand; im Lesemodus steht der Baum links neben der Seite. (2) Der Browsertest der Wikiseiten läuft grün; die vorhandenen Fälle des Editors bleiben unverändert.

**Umfang:** Holger schrieb am 16. Dezember 2026 mit einem Bild, die Breite zum Bearbeiten solle über die ganze Fläche gehen und nicht nur knapp rechts sein. Nur Stile und Layout der Wiki Oberfläche und ein Browsertest; keine Änderung an Server, Vertrag, Rechten, Texten oder Migration.

**Ergebnis:** Ergebnis PR #411. Ursache: Der Editor ist ein `form` und fiel unter die allgemeine Regel `form:not(.inline-form)` mit `max-width: 40rem`, und die Seite endete für alle Bereiche bei 64 rem. Zu den Kriterien: 1 `main.page-wiki`, Kopfzeile mit Schnellsuche und Fußzeile haben keine Höchstbreite mehr, `.wiki-layout form.wiki-editor` hat keine Höchstbreite, und solange das Formular des Editors im Layout steht, ist das Layout einspaltig und der Seitenbaum ausgeblendet; beim Schließen des Editors ist er wieder da. 2 Neuer Browsertest „the wiki uses the width of the workspace and the open editor stands alone in it“, die ganze Datei läuft grün.

**Prüfungen:** Der neue Test war ohne die Stiländerung rot („the page is wider than 64 rem, was 1024“) und ohne die Formularregel rot („640 of 1472“), mit ihr grün; `npm run verify`, ganze Datei `tests/browser/wiki.test.mjs` (43 von 43), Repository Prüfungen, `git diff --check`; CI des PR #411 mit allen fünf Prüfungen grün. Aufnahmen von Lese- und Bearbeitungsmodus bei 1600 Pixel Fensterbreite lagen dem Projektgespräch bei. Nicht gelaufen lokal: übrige Browserdateien und Backend, weil nicht berührt. Grenze: Der Lesetext des Wikis steht auf sehr großen Bildschirmen ebenfalls in voller Breite; eine Zeilenlänge für das Lesen ist nicht geregelt.

**Review:** Keine getrennte KI Prüfung beauftragt; fachliche Abnahme durch Holger.

**Abnahme:** Holger, 2026-12-16, im Projektgespräch mit „passt ist abgenommen“ nach Ansicht der Aufnahmen.

**Referenz:** Reservierung #410, Ergebnis #411, Abschluss mit diesem PR; verknüpft mit TASK-093 und DEC-195.

## TASK-154 Anmeldeseite mit dem Beispiellogo neu aufnehmen

**Bezug:** REQ-BRAND-001, REQ-UX-001; DEC-111, DEC-183, DEC-185; docs/screenshots/task-152, tools/screenshots/take.cjs. **Verantwortlich:** claude-20261208-loginlogo-01. **Abgeschlossen:** 2026-12-08.

**Abnahmekriterien:** (1) Die Aufnahme der Anmeldeseite unter docs/screenshots/task-152 zeigt das Beispiellogo. (2) Das Aufnahmewerkzeug nimmt keine Seite ohne Anmeldung mehr auf, bevor das Logo geladen ist, und bricht mit Fehler ab, wenn kein Logo erscheint. (3) Gezielte Prüfungen grün (Aufnahme, `verify`, Repository Prüfungen); keine Volltests.

**Umfang:** Holger schrieb am 8. Dezember 2026 „das logo soll auch schon beim anmeldescreen erscheinen“. Die Anmeldeseite zeigte das Logo nach TASK-081 bereits; die Aufnahme 01-anmeldung aus TASK-152 entstand vor dem Laden des öffentlichen Auftritts. Nicht Teil: Änderungen an Oberfläche oder Backend, Migration, neue Funktionen.

**Ergebnis:** Ergebnis PR #390, ohne Produktcode. Zu den Kriterien: 1 01-anmeldung.png neu mit Beispiellogo, dazu 36-anmeldung-englisch.png. 2 `take.cjs` wartet mit `waitForLogo` in `person()` vor jedem Bild ohne Anmeldung auf das sichtbare und geladene `.brand img.brand-logo` und das Ende der Anfragen, mit 10 Sekunden Grenze; README der Screenshots ergänzt. 3 siehe Prüfungen.

**Prüfungen:** Aufnahme gegen die lokale Anwendung (Java 21, PostgreSQL 16, Demodaten mit Beispiellogo); Gegenprobe mit blockierter Logoadresse bricht mit `TimeoutError` und Exit 1 ab, ohne Blockade läuft der Lauf durch; Repository Prüfungen, Unittests der Skripte, `node --check`. Nicht gelaufen: Backend und Browser Suiten, weil kein Produktcode geändert wurde.

**Review:** Keine getrennte KI Prüfung beauftragt; fachliche Abnahme durch Holger.

**Abnahme:** Holger, 2026-12-08, im Projektgespräch mit „task 154 ist abgenommen“; bestätigt durch Merge des PR #390, der Ergebnis und Abschluss zusammen enthält.

**Referenz:** Reservierung mit dem Abschluss von TASK-152 in #388, Ergebnis und Abschluss #390; verknüpft mit TASK-152, TASK-081 und DEC-185.

## TASK-152 Beispiellogo in den Demodaten, aktuelle Screenshots und Doku nachziehen

**Bezug:** REQ-BRAND-001, REQ-UX-001, REQ-OPS-001, REQ-I18N-001; DEC-060, DEC-071, DEC-111, DEC-183; docs/DEMO.md, docs/screenshots/task-152, README.md, frontend/README.md, backend/README.md. **Verantwortlich:** claude-20261207-screenshots-01. **Abgeschlossen:** 2026-12-08.

**Abnahmekriterien:** (1) Nach `seed --profile demo` zeigt die Vorführumgebung das Beispiellogo in Anwendung, Anmeldeseite und Portal; `verify` meldet einen Fehler, wenn das Logo fehlt. (2) Screenshots aller Bereiche liegen mit Übersicht im Repository, aufgenommen gegen Backend und PostgreSQL mit den Demodaten, ohne Kennwörter oder echte Daten. (3) Die Doku beschreibt den aktuellen Stand; die nachgezogenen Abweichungen sind im Ergebnis PR aufgezählt. (4) Gezielte Prüfungen grün (Demowerkzeug, Repository Prüfungen); keine Volltests.

**Umfang:** Holgers hochgeladenes Logo als Beispiellogo der Demodaten, neue Screenshots der aktuellen Oberfläche und Nutzer und Projektdoku auf den Stand des Codes. Nicht Teil: Änderungen am Produktverhalten, Migration, neue Funktionen, Demodaten für Zeiterfassung oder KI über das Logo hinaus.

**Ergebnis:** Ergebnis PR #387, ohne Produktcode und ohne Migration. Zu den Kriterien: 1 `tools/demo/demo-logo.png`, `seed_logo` setzt es über `PUT /appearance/logo` mit If-Match; `verify` prüft vor der Anmeldung, dass `GET /appearance/public` ein Logo nennt und `GET /appearance/public/logo` genau diese Bytes als image/png liefert; Gegenprobe ohne Logo und mit anderem PNG meldet FAILED. 2 35 Aufnahmen unter docs/screenshots/task-152 mit README (Bildtabelle, Vorgehen, Grenzen), Aufnahmewerkzeug unter tools/screenshots (`prepare.py`, `ai_standin.py` als fester lokaler Ersatz nur für Bilder, `take.cjs`, `reduce.py`), Kennwörter nur aus der Umgebung. 3 README.md, docs/DEMO.md (Rundgang Schritte 11 bis 16), frontend/README.md (Fachseiten seit TASK-030), backend/README.md (Modultabelle), Hinweise in den Übersichten von TASK-030 und TASK-036; Liste im PR #387. 4 siehe Prüfungen.

**Prüfungen:** `seed` und `verify` gegen frische Datenbank mit Java 21 und PostgreSQL 16 (alle Prüfungen bestanden), Repository Prüfungen, Unittests der Skripte, `py_compile` und `node --check` der Werkzeuge. CI des PR #387 grün außer dem Workflow „GitLab 16“, der an externen Ursachen scheiterte (Maven Central 429, danach GitLab Container 500 beim Umbenennen), am PR erklärt. Nicht gelaufen: Backend und Browser Suiten, weil kein Produktcode geändert wurde.

**Review:** Keine getrennte KI Prüfung beauftragt; fachliche Abnahme durch Holger. Die Eigenprüfung der Sitzung ist keine gegenseitige Prüfung.

**Abnahme:** Holger, 2026-12-08, im Projektgespräch mit „ist abgenommen“; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Die Startkarte „Suche“ nennt nur Tickets und Projekte, obwohl die Suche auch Wiki und Anforderungen findet. Die Demodaten enthalten weiter keine Rechte für Zeiterfassung und keine KI Einrichtung.

**Referenz:** Reservierung #386 (04d1be8), Ergebnis #387 (a0b0813); verknüpft mit TASK-031, TASK-036, TASK-081 und DEC-183.

## TASK-113 Git Demodaten, Nachweis gegen echte Anbieter und Betriebsdokumentation (A15 Teil 3)

**Bezug:** REQ-GIT-001, REQ-GIT-002, REQ-GIT-003; DEC-036, DEC-143, DEC-145, DEC-169; OPEN-010; ACC-006; docs/GIT_MIGRATION.md, docs/DEMO.md, README.md. **Verantwortlich:** claude-20261113-git-01. **Abgeschlossen:** 2026-11-25.

**Abnahmekriterien:** (1) Der Lauf gegen GitLab 16 im Container verknüpft und zeigt Repository, Commit und Merge Request, auch mit eigener CA. (2) Mit registrierten Anwendungen gelingt Verbinden, Verknüpfen und Anzeigen gegen GitHub.com und GitLab.com (ACC-006 Teil Git). (3) Das Vorführimage startet mit den Demodaten; ohne Verbindung erscheinen die Beispiele als „nicht verfügbar“. (4) Anleitung und Betriebsdokumentation liegen vor; OPEN-010 ist fortgeschrieben.

**Umfang:** Lauf gegen ein echtes GitLab 16 im Container, Anleitung zur Registrierung einer GitHub App und einer GitLab.com Anwendung, Demodaten im Vorführimage, Betriebsdokumentation und Fortschreibung von OPEN-010. Nicht Teil: dauerhafte Zugangsdaten im Repository, GitHub Enterprise Server.

**Fachliche Regeln** (von Holger am 13. November 2026 bestätigt):
1. Automatische Tests laufen gegen nachgebaute GitHub und GitLab Server ohne Abrufe ins Internet; dazu ein eigener Lauf gegen ein echtes GitLab 16 im Container für Version und eigene CA.
2. Für die Abnahme wird eine GitHub App und eine GitLab.com Anwendung für das Vorführimage eingerichtet; die Sitzung liefert dafür eine Schritt für Schritt Anleitung. Ohne Registrierung zeigt die Demo Verwaltung und „Git Konto verbinden“.
3. Das Vorführimage enthält vorbereitete Instanzen für GitHub.com und GitLab.com ohne Geheimnis und Beispielverknüpfungen auf öffentliche Repositories, die ohne Verbindung als „nicht verfügbar“ erscheinen.
4. README und docs/GIT_MIGRATION.md beschreiben Registrierung, nötige Rechte, Rückleitungsadresse, eigene CA, Proxy und das Verhalten bei Tokenentzug; OPEN-010 wird mit dem Ergebnis als entschieden geführt.

**Ergebnis:** Ergebnis PR #318, ohne Änderung am Backend und ohne Migration. Zu den Kriterien: 1 `tools/git/gitlab-check.sh` mit `tools/git/compose.gitlab.yaml`, `tools/git/gitlab-setup.rb` und `tools/git/gitlab_check.py`, Workflow `.github/workflows/gitlab.yml` („GitLab 16“): GitLab CE 16.11.10 mit HTTPS und eigener CA, Prüfen ohne CA `git.tls_failed` und mit CA erfolgreich, Verbinden mit Anmeldung bei GitLab und PKCE, Freigabe aus einer Untergruppe, Repository, Commit über kurzen SHA und Merge Request am Ticket, Merge Request über die Freigabe an einer Anforderung, Duplikat und fremder Rechner abgewiesen, „merged“ nach dem Zusammenführen, neuer Pfad nach dem Umbenennen (G05), nach dem Löschen der Anwendung nur `git.connection_renew` ohne Angaben; lokal mit Docker Compose bestanden, Ergebnis in gitlab-run.json. 2 nicht nachgewiesen: Holger nimmt TASK-113 nach DEC-169 ohne dieses Kriterium ab; der Nachweis mit der GitHub App und der GitLab.com Anwendung nach docs/GIT_MIGRATION.md, Abschnitt Einrichtung und Betrieb, folgt später. 3 `demo seed --profile demo` legt die Instanzen GitHub.com und GitLab.com ohne Geheimnis an und gibt den Demogruppen das Feld `git`; `tools/demo/git-examples.sql` speichert Freigaben und Beispielverknüpfungen an WEB-1 und ANF-1 mit Historie; `demo verify` prüft im Imagecheck Instanzen, `git.provider_incomplete`, die Beispiele als nicht verfügbar und nichts für carla; compose.yaml setzt `TASK_MANAGER_PUBLIC_URL`. 4 docs/GIT_MIGRATION.md (Einrichtung und Betrieb: Voraussetzungen, Rückleitungsadresse, GitHub App, GitLab.com, eigenes GitLab mit CA, Proxy, Tokenentzug, Vorführung, GitLab Lauf), README.md, docs/DEMO.md, backend/README.md, .env.example; OPEN-010 in DECISIONS.md und docs/ARCHITECTURE_READINESS.md entschieden. Präzisierungen in DEC-143. Die Befunde der Codex Prüfung behob TASK-115 (DEC-145, PR #320): Prüfung des Tokenentzugs an denselben Verknüpfungen von Ticket und Anforderung, Ausgabe und Artefakte des GitLab Laufs ohne Geheimnisse, eindeutige Läufe mit sicherem Abbau, Freigabegrenze und Audit im Demo SQL, vollständige Prüfung der Demobeispiele, genauere Betriebsanleitung und weitere Auslöser des Workflows; die Folgeaufgaben TASK-116 bis TASK-120 schärften GitLab Lauf und Demo SQL weiter nach.

**Prüfungen:** GitLab Lauf und Imagecheck mit Docker Compose gegen ein lokal aus demselben Stand gebautes Image (`GITLAB_CHECK_SKIP_BUILD=1`, `IMAGE_CHECK_SKIP_BUILD=1`, weil der Docker Build hier keinen Zugang zu den Paketquellen hat), Repository Prüfungen; der Docker Build selbst läuft nur in CI. CI des Ergebnis PR #318 grün, darunter der Workflow „GitLab 16“ mit GitLab CE 16.11.10 ([43610630636](https://github.com/1uedev/task-manager/actions/runs/43610630636), Ergebnis als Artefakt `gitlab-evidence` aus [43609756057](https://github.com/1uedev/task-manager/actions/runs/43609756057)) und der Imagecheck ([43610630648](https://github.com/1uedev/task-manager/actions/runs/43610630648)). Mit den Korrekturen lief „GitLab 16“ in der CI jeder Folgeaufgabe bis TASK-124 grün, zuletzt [44076702402](https://github.com/1uedev/task-manager/actions/runs/44076702402); ein Lauf mit erzwungenem Fehler `fail_at=4` scheitert wie vorgesehen an Schritt 4 (siehe TASK-115). Nicht gelaufen: Verbinden, Verknüpfen und Anzeigen gegen GitHub.com und GitLab.com mit registrierten Anwendungen (Kriterium 2).

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-113_PR-318.md)): „nachbessern“ mit F1 bis F6 und H1 bis H3; behoben mit TASK-115 (DEC-145), die Nachprüfungen führten zu TASK-116 bis TASK-124. Der Bericht vermerkt den Live Nachweis mit registrierten Anwendungen als ausstehendes Kriterium 2.

**Abnahme:** Holger, 2026-11-25, im Projektgespräch mit „später nachweis und task 114 ist ohne kriterium 2 abgenommen“ als Antwort auf den Vorschlag, TASK-113 ohne Kriterium 2 abzunehmen und den Nachweis später zu führen (gemeint ist TASK-113; TASK-114 war schon am 17. November abgenommen); ohne Abnahmekriterium 2, der Nachweis folgt nach DEC-169 später, spätestens in der V1 Freigabeprüfung (TASK-134); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Abnahmekriterium 2 (ACC-006 Teil Git): Holger registriert die GitHub App und die GitLab.com Anwendung nach docs/GIT_MIGRATION.md, Abschnitt Einrichtung und Betrieb, trägt Kennung und Geheimnis in den Demoinstanzen ein, danach Nachweis von Verbinden, Verknüpfen und Anzeigen gegen GitHub.com und GitLab.com; bis dahin führt die V1 Freigabeprüfung (TASK-134, docs/RELEASE_V1.md) ihn als offen (DEC-169). Dazu gehört auch, ob GitHub das öffentliche Repository einer Verbindung ohne Installation der App zeigt. GitHub Enterprise Server bleibt für später.

**Referenz:** Reservierung #315 (68de28b), Ergebnis mit Prüfbericht zu TASK-112 und Reservierung von TASK-114 #318 (2c3b45e), Prüfbericht in #319 (7c7fec7), Korrekturen mit TASK-115 #320 (34acdb9); verknüpft mit TASK-111, TASK-112, TASK-115, TASK-134, DEC-143, DEC-145 und DEC-169.

## TASK-138 Befunde F1 und F2 und Hinweise H1 bis H3 der Codex Prüfung von TASK-130 beheben

**Bezug:** REQ-AI-002, REQ-AI-006, REQ-AI-007, REQ-SEC-001; DEC-156, DEC-158, DEC-160, DEC-168; docs/REVIEW_TASK-130_PR-343.md. **Verantwortlich:** claude-20261123-aifix-03. **Abgeschlossen:** 2026-11-23.

**Abnahmekriterien:** (1) F1, F2 und H1 bis H3 sind nach den Regeln behoben, mit den Gegenproben. (2) Backend Tests, `npm run verify` und alle Browsertests sind grün. (3) Dokumentation und DEC-168 entsprechen den Regeln.

**Umfang:** Behebung der Befunde F1 und F2 und der Hinweise H1 bis H3 aus docs/REVIEW_TASK-130_PR-343.md im Modul `ai`, im Testersatz der Browsertests und in der Dokumentation. Nicht Teil: die vier Anwendungsfälle (TASK-126, TASK-127), Prüfsatz, Demo und Lauf gegen echte Anbieter (TASK-128), weitere Anbieter oder Funktionen.

**Fachliche Regeln** (Vorschlag mit der Wahl bestätigt; die Befunde dieses Berichts heißen hier F1, F2 und H1 bis H3):
1. F1: Der Stempel eines Probelaufs enthält zusätzlich die höchste je vergebene Entwurfsnummer seines Falls und seiner Sprache (verworfene Nummern bleiben belegt). Ein Probelauf vor dem Anlegen eines Entwurfs bleibt nach Speichern und Verwerfen dieses Entwurfs ungültig. Der Stempel fachlicher Läufe ändert sich durch bloße Entwurfsarbeit nicht. Gegenprobe mit derselben alten Lauf ID über alle drei Lesestände.
2. F2: Vom Anbieter gemeldete Tokenzahlen werden bei einem erkannten Schlüsseltreffer verworfen und bei jedem übrigen Abschluss vor dem Speichern mit dem verwendeten Schlüssel verglichen; eine Zahl, deren Dezimaldarstellung den Schlüssel enthält, wird nicht gespeichert. Gegenprobe mit einem zulässigen numerischen Schlüssel und mit unverfänglichen Tokenzahlen.
3. H1: Ein eigener dauerhafter Test hält die Schlüsselphase des Ausführers an, bricht den Lauf ab und belegt, dass danach kein Adapteraufruf beginnt; er schlägt ohne die Prüfung im Ausführer fehl.
4. H2: Nach dem Holen oder Erzeugen des HTTP Clients wird der Interrupt unmittelbar vor der Übergabe der Anfrage erneut geprüft. Die Grenze bleibt kooperativ; ein gleichzeitig eintreffender Abbruch kann den Versand nicht absolut verhindern, das ist dokumentiert.
5. H3: Der Testersatz der Browsertests antwortet bei gesperrter Adresse auch bei Zugangsprüfung und Modellprüfung wie der Server (`ok: false`, `code: ai.address_not_allowed`, `models: null`); der Browsertest prüft die angezeigte Meldung.

**Ergebnis:** Umgesetzt auf claude/project-thread-av1na6 ohne Migration. F1, F2 und H1 bis H3 sind nach den Regeln 1 bis 5 behoben. F1: Der Stempel eines Probelaufs trägt hinter `label@auswahl` die höchste je vergebene Entwurfsnummer (`#n`, gezählt über alle Skillstände einschließlich verworfener); fachliche Läufe behalten `label@auswahl`. F2: Tokenzahlen eines Abschlusses mit Schlüsseltreffer werden mit dem Lauf verworfen, bei jedem übrigen Abschluss wird eine Zahl, deren Dezimaldarstellung den Schlüssel enthält, leer gespeichert; Vertrag und Typ beschreiben das. H1: Die Testkonfiguration `HeldKeyPhase` hält die Schlüsselphase des Ausführers an und zählt Adapteraufrufe; der Test belegt null Aufrufe nach dem Abbruch. H2: `AiHttp` prüft den Interrupt nach dem Holen des Clients unmittelbar vor `sendAsync` erneut; die Grenze bleibt kooperativ und ist so im README beschrieben. H3: Der Testersatz antwortet bei gesperrter Adresse auch bei Zugangs und Modellprüfung mit `ok: false`, `ai.address_not_allowed` und `models: null`; der Browsertest prüft beide Meldungen auf Deutsch und Englisch. Gegenproben: `AiApiTest` (alte Lauf ID über alle drei Lesestände nach Speichern und Verwerfen eines Entwurfs, fachlicher Stempel unverändert; numerischer Schlüssel als Tokenzahl nicht gespeichert, unverfängliche Zahlen gespeichert; Abbruch in der gehaltenen Schlüsselphase), `AiInternalsTest` (Interrupt beim Erzeugen des Clients sendet nichts an einen zählenden Client; Zählungen mit Schlüssel werden geleert) und der Browsertest `ai`. Jeder neue Test schlägt ohne seine Behebung fehl (lokal je einzeln zurückgenommen). Ausgeführt (lokal, Java 21, PostgreSQL 16): alle 763 Backend Tests, `npm run verify`, alle 320 Browsertests (`app.test.mjs` fiel einmal auf Dateiebene durch einen späten Routenaufruf nach dem Schließen des Browsers bei grünen Einzeltests, die Wiederholung dieser Datei war mit 31 von 31 grün), `validate_repository.py`, `task_board.py --check`, `unittest`, `git diff --check`. `lifecycle-check.sh` nicht ausgeführt, da keine Migration.

**Prüfungen:** Lokal wie im Ergebnis beschrieben. CI des Ergebnis PR #353 grün (Repository, Backend, Frontend mit Browsertests, Qualifikation, Imagecheck).

**Review:** Getrennte Nachprüfung durch Codex ([Bericht](docs/REVIEW_TASK-138_PR-353.md), Sitzung codex-20261123-task138-review): „abnehmen“, keine neuen Befunde und Hinweise; jede Gegenprobe scheitert gezielt ohne ihre Korrektur. Der im Projektchat übergebene Bericht endet im Abschnitt „Ausgeführte Prüfungen“; das ist im Bericht vermerkt.

**Abnahme:** Holger, 2026-11-23, auf der Entscheidungskarte „Nimmst du TASK-125, 129, 130 und 138 nach dem Merge von PR 353 ab?“ mit „Alle vier abnehmen“, zusammen mit TASK-125, TASK-129, TASK-130 und TASK-138, einschließlich der Abweichung zu Regel 6 von TASK-130 (verworfene Entwurfsstände nie in der Versionsliste); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Die Grenze vor dem Versand bleibt kooperativ (backend/README.md). Probestempel aus der Zeit vor TASK-138 gelten als geändert.

**Referenz:** Reservierung #351 (3fbbba2), Ergebnis mit Prüfbericht #353 (822cf55); verknüpft mit TASK-130 und DEC-168.

## TASK-130 Befunde F1 bis F7 und Hinweise H1 und H2 der Codex Prüfung von TASK-129 beheben

**Bezug:** REQ-AI-002, REQ-AI-003, REQ-AI-006, REQ-AI-007, REQ-AI-008, REQ-SEC-001; DEC-156, DEC-158, DEC-160; docs/REVIEW_TASK-129_PR-341.md; docs/AI_USE_CASES.md (Prüffälle A06, A07, A12 bis A14). **Verantwortlich:** claude-20261118-aifix-02. **Abgeschlossen:** 2026-11-23.

**Abnahmekriterien:** (1) F1 bis F7, H1 und H2 sind nach den Regeln behoben, mit den Gegenproben. (2) Migration V0069, Vertrag, Backend Tests, `npm run verify` und alle Browsertests sind grün. (3) Dokumentation und DEC-160 entsprechen den Regeln.

**Umfang:** Behebung der Befunde F1 bis F7 und der Hinweise H1 und H2 aus docs/REVIEW_TASK-129_PR-341.md im Modul `ai`, seinem Vertrag, der Seite „KI“, dem Testersatz der Browsertests und der Dokumentation. Nicht Teil: die vier Anwendungsfälle (TASK-126, TASK-127), Prüfsatz, Demo und Lauf gegen echte Anbieter (TASK-128), weitere Anbieter oder Funktionen.

**Fachliche Regeln** (Vorschlag mit der Wahl bestätigt; die Befunde dieses Berichts heißen hier F1 bis F7 und H1, H2):
1. F1: Jeder bestehende Zugang wird vor jedem Aufruf nach den heutigen Adress- und Datenwegregeln geprüft (kanonische Adresse, unverschlüsseltes http nur für freigegebene Hosts mit dem Datenweg „lokal“, die Hosts von OpenAI und Anthropic nie „lokal“). Ein Zugang, der heute nicht mehr angelegt werden dürfte, gilt als nicht verfügbar; sein Schlüssel wird weder geöffnet noch versandt, auch nicht für die Modellliste und Prüfungen. Gegenprobe mit einer vor V0068 angelegten HTTP Zeile bei leerer Betreiberfreigabe und mit einem als „lokal“ gespeicherten Standardziel.
2. F2: Vor dem Speichern werden auch die dekodierten und bereinigten Textwerte der endgültigen Ausgabe auf den verwendeten Schlüssel geprüft; ein Treffer ergibt `ai.invalid_output` ohne Antwortinhalt in Fehler und Nachweis. Gegenproben mit JSON Escapes und einer erst durch die Bereinigung zusammengesetzten Wiederholung.
3. F3: Die Auswahl des geltenden Skills eines Anwendungsfalls und einer Sprache trägt eine monotone Revision, die in den Stempel eingeht und beim Aktivieren, Archivieren und Wiederherstellen nie zurückkehrt (Migration V0069). Dieselbe alte Lauf ID ist vor der Aktivierung gültig, nach der Aktivierung und nach der Wiederherstellung des eingebauten Skills ungültig.
4. F4: Ein bereits bekannter Abbruch oder Interrupt wird vor dem Adapteraufruf und vor dem Start des HTTP Aufrufs beachtet; Benutzer und Konfigurationsabbruch nutzen denselben kontrollierten Übergang. Gegenprobe mit gehaltener Schlüsselphase: danach hat kein Anbieteraufruf begonnen.
5. F5: Nach dem Entfernen genau eines äußeren Codeblocks wird dessen Inhalt nur mit dem strikten JSON Parser geprüft; Backticks innerhalb von JSON Zeichenketten bleiben erhalten, weitere äußere Blöcke scheitern weiter. Beide Fälle gemeinsam getestet.
6. F6: Der Status `discarded` einer Skillversion ist in Vertrag, erzeugten Typen, Texten (Deutsch und Englisch), Seite und Testersatz durchgängig festgelegt; der Ablauf Speichern, Verwerfen, Versionsliste ist mit einer Serverantwort dieses Zustands im Browsertest geprüft.
7. F7: Der Testguard erhält einen getrennten, veränderlichen Fachrechtewert; der Entzug des Fachrechts bei gültiger Quelle und bestehendem `ai.use` macht einen vorhandenen Vorschlag ohne Inhalt, getrennt vom Quellenfall.
8. H1: IPv6 Literale werden einheitlich dargestellt (Adresse und Freigabeeintrag in derselben Form, ohne DNS Auflösung); `https://[::1]` und `https://[0:0:0:0:0:0:0:1]` sind dieselbe kanonische Adresse.
9. H2: Ein Fachmodulaufruf aus einer bereits laufenden Transaktion, die nach der Ablehnung zurückgerollt wird, lässt den inhaltsfreien Ablehnungsnachweis bestehen.

**Ergebnis:** Umgesetzt auf claude/project-thread-av1na6 mit Migration V0069 (`ai_skill_selection`). F1 bis F7, H1 und H2 sind nach den Regeln 1 bis 9 behoben. Gegenproben: `AiApiTest` (Zugang mit heute unerlaubter Adresse vor jedem Aufruf, Schlüssel nur in dekodierten Werten, Rückkehr zum mitgelieferten Skill macht alte Vorschläge ungültig, Abbruch vor dem Aufruf bei gehaltener Auswahlsperre, Ablehnung unter zurückgerollter äußerer Transaktion, gleiche IPv6 Adressen, getrennter Fachrechtewert des Prüfers), `AiInternalsTest` (IPv6 Form und Freigabeeinträge, Schlüssel in jedem dekodierten Wert, Backticks im Codeblock, ein bereits unterbrochener Faden sendet keine Anfrage an einen zählenden Server) und der Browsertest `ai` (Verwerfen und Versionsliste, Adressgrund, je Deutsch und Englisch). Abweichung zu Regel 6: Der Server liefert verworfene Entwurfsstände nie in der Versionsliste; statt sie als Zustand zu zeigen, sind Vertrag und Typ jetzt so beschrieben, der Text `ai.skillState.discarded` steht vorsorglich in beiden Sprachen, und der Testersatz listet den Entwurf wie der Server mit dem Zustand `draft`. Hinweis zu Regel 4: Der Test mit der gehaltenen Auswahlsperre belegt den Ablauf, aber nicht allein die Prüfung im Ausführer (der Treiber bricht auch ohne sie ab); die Prüfung vor dem HTTP Aufruf belegt der Unit Test, der ohne sie fehlschlägt. Bestehende Läufe mit einem Stempel aus der Zeit vor V0069 gelten als geändert. Ausgeführt (lokal, Java 21, PostgreSQL 16): alle 730 Backend Tests, `lifecycle-check.sh` mit 66 angewandten Migrationen bis V0069, `npm run verify`, alle 319 Browsertests, `validate_repository.py`, `task_board.py --check`, `unittest`, `git diff --check`.

**Prüfungen:** Lokal wie im Ergebnis beschrieben. CI des Ergebnis PR #343 grün.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-130_PR-343.md)): „nachbessern“ mit F1 (Verwerfen eines Entwurfs macht einen alten Probelauf wieder gültig), F2 (numerischer Schlüssel als Tokenzahl im Nachweis) und H1 bis H3; behoben durch TASK-138 (DEC-168). Die Abweichung zu Regel 6 hielt Codex technisch für vertretbar.

**Abnahme:** Holger, 2026-11-23, auf der Entscheidungskarte „Nimmst du TASK-125, 129, 130 und 138 nach dem Merge von PR 353 ab?“ mit „Alle vier abnehmen“, zusammen mit TASK-125, TASK-129, TASK-130 und TASK-138, einschließlich der Abweichung zu Regel 6 von TASK-130 (verworfene Entwurfsstände nie in der Versionsliste); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Abweichung zu Regel 6 von Holger bestätigt: verworfene Entwurfsstände erscheinen nie in der Versionsliste.

**Referenz:** Reservierung #342 (1c995d1), Ergebnis #343 (7731cd0); verknüpft mit TASK-129, TASK-138 und DEC-160.

## TASK-129 Befunde F1 bis F12 und Hinweise H1 bis H4 der Codex Prüfung von TASK-125 beheben

**Bezug:** REQ-AI-002, REQ-AI-003, REQ-AI-006, REQ-AI-007, REQ-AI-008, REQ-SEC-001; DEC-156, DEC-158; docs/REVIEW_TASK-125_PR-339.md; docs/AI_USE_CASES.md (Prüffälle A06, A07, A12 bis A14). **Verantwortlich:** claude-20261117-aifix-01. **Abgeschlossen:** 2026-11-23.

**Abnahmekriterien:** (1) F1 bis F12 und H1 bis H4 sind nach den Regeln behoben, mit den Gegenproben. (2) Migration V0068, Vertrag, Backend Tests, `npm run verify` und alle Browsertests sind grün. (3) Dokumentation und DEC-158 entsprechen den Regeln.

**Umfang:** Behebung der Befunde F1 bis F12 und der Hinweise H1 bis H4 aus docs/REVIEW_TASK-125_PR-339.md im Modul `ai`, seinem Vertrag, der Seite „KI“, dem Testersatz der Browsertests und der Dokumentation, mit Migration V0068. Nicht Teil: die vier Anwendungsfälle (TASK-126, TASK-127), Prüfsatz, Demo und Lauf gegen echte Anbieter (TASK-128), weitere Anbieter oder Funktionen.

**Fachliche Regeln** (Vorschlag mit der Wahl bestätigt):
1. F1: Ein gespeicherter Schlüssel ist an die kanonische Adresse und die CA seines Zugangs gebunden. Ändert sich eines davon, wird der bisherige Schlüssel verworfen, es sei denn, im selben Schreibvorgang wird ein neuer eingegeben; ein Schlüssel geht nie an ein anderes Ziel als das, für das er gespeichert wurde. Gegenprobe mit zwei nachgebauten Anbietern: Der neue Empfänger erhält das alte Geheimnis nie.
2. F2: Ein Schlüssel besteht aus 1 bis 500 sichtbaren ASCII Zeichen und wird sonst vor dem Speichern mit 400 abgewiesen. Fehler beim Aufbau einer Anfrage werden ohne ihren Text gemeldet und protokolliert. Eine erfolgreiche Antwort, die den verwendeten Schlüssel wörtlich enthält, wird verworfen und als ungültige Ausgabe nachgewiesen. Tests prüfen API Antwort, Log und Vorschlag mit einem synthetischen Geheimnis.
3. F3: Adressen werden vor Vergleich und Speicherung kanonisiert (Schema und Host klein und in ASCII, ohne Punkt am Ende, ohne Standardport, ohne Anmeldedaten, Abfrage und Fragment). Die Hosts von OpenAI und Anthropic gelten immer als externer Datenweg. Unverschlüsseltes http ist nur für Hosts erlaubt, die der Betreiber in der Einstellung `TASK_MANAGER_AI_PLAIN_HTTP_HOSTS` ausdrücklich freigibt, und nur mit dem Datenweg „lokal“; die allgemeine http Freigabe gibt es nur in Tests. Freigabe und Beschriftung des Datenwegs werden gemeinsam getestet.
4. F4: Eine Ausführung hält beim Start die Versionen von Zuordnung, Zugang, Modell und angewandtem Skill fest. Vor dem Versand, beim Speichern des Ergebnisses und beim Lesen wird verglichen; bei einer Abweichung endet eine wartende oder laufende Ausführung mit `ai.configuration_changed`, eine laufende Anfrage wird abgebrochen, und ein gespeicherter Vorschlag gilt als ungültig. Auch Aus und wieder Einschalten einer Zuordnung erhöht ihre Version. Gegenproben für dieselbe Modell ID mit neuer Version, einen Skillwechsel und Aus und Einschalten.
5. F5: Kontodeaktivierung und Speichern eines Vorschlags sind für dieselbe Person geordnet: Die Deaktivierung beendet offene Ausführungen der Person, und ein später eintreffendes Ergebnis wird für ein inaktives Konto nicht gespeichert. Gegenprobe mit gehaltener Anbieterantwort und anschließender Reaktivierung.
6. F6: Eine gemeinsame Frist gilt für Verbindung, Antwortkopf und den ganzen begrenzten Antwortkörper. Bei Ablauf werden Anfrage und Lesen des Körpers abgebrochen, das Ergebnis ist `ai.timeout`, und der Platz wird frei. Gegenprobe mit sofortigem Kopf und offenem Körper.
7. F7: Platz und Ausführung werden gemeinsam verwaltet. Ein Abbruch vor dem Start entfernt die Ausführung aus der Warteschlange und gibt den Platz genau einmal frei; eine laufende Ausführung gibt ihren Platz erst nach dem tatsächlichen Ende frei. Gegenprobe: wiederholter Abbruch wartender Ausführungen, danach lassen sich wieder alle Plätze belegen.
8. F8: Eine fachliche Ausführung liefert Inhalt nur, wenn für ihren Anwendungsfall ein zuständiger Prüfer registriert ist; ohne ihn wird kein Inhalt ausgeliefert. Probeläufe ohne Fachkontext werden getrennt behandelt. Der Testcontroller erhält einen veränderlichen Prüfwert; Quellenänderung und Entzug eines Fachrechts werden getrennt geprüft.
9. F9: Die Ausgabe ist genau ein JSON Objekt ohne doppelte Schlüssel, nur von Leerraum oder einem einzelnen Codeblock umgeben, mit den Pflichtfeldern und zulässigen Werten des Anwendungsfalls, festgelegt in Code und Vertrag. Eine unbekannte Quelle bleibt ein eigener Fehler.
10. F10: Die erste Zuordnung eines Anwendungsfalls wird vor dem Lesen der Version serialisiert. Gegenprobe mit zwei Transaktionen auf denselben Ausgangsstand: genau eine erfolgreich, die andere 412.
11. F11: Ein Skillentwurf hat eine eindeutige, nie wiederverwendete Revision, auch nach einem Verwerfen; ETag und Nachweis des Probelaufs stützen sich darauf. Gegenprobe mit fester Uhr: zwei Änderungen in derselben Millisekunde und Aktivieren über ein altes Kennzeichen ergibt 412.
12. F12: Der Start einer berechtigten Person, der fachlich abgelehnt wird (keine oder ausgeschaltete Zuordnung, Tagesgrenze, Auslastung), wird ohne Inhalt als `refused` mit Grund nachgewiesen, auch nach dem Rollback, und zählt nicht gegen die Tagesgrenze.
13. H1: Übergabe und README beschreiben das Ende unterbrochener Ausführungen genau: fällig nach 14 Minuten, beendet beim nächsten Lauf von `ai.cleanup` im 15 Minuten Takt, also nach bis zu etwa 29 Minuten und später bei stehendem Worker. Die Plätze gelten je Prozess, und Regel 10 von TASK-125 wird in DEC-158 entsprechend eindeutig formuliert.
14. H2: Die Protokollseite mit `limit=200` liefert bei mehr Einträgen ihren Folgelink; Vertragstest mit genau 201 Einträgen.
15. H3: Der Testersatz antwortet wie der Server (kein Feld `sample`, `content: null` mit Grund bei ungültigem Vorschlag, laufender Probelauf); die Seite „KI“ zeigt einen ungültig gewordenen Vorschlag und den Abbruch eines laufenden Probelaufs, mit Browsertests.
16. H4: Ein lokaler HTTPS Test unterscheidet richtige CA, fehlende CA und falschen Hostnamen; ein echtes Portalkonto wird gegen Status, Lauf und Verwaltung mit 403 geprüft.

**Ergebnis:** Umgesetzt auf claude/project-thread-av1na6 mit Migration V0068 (Schlüsselziel, Entwurfsrevision, Versionsstempel, abgelehnte Starts). F1 bis F12 und H1 bis H4 sind nach den Regeln 1 bis 16 behoben; die Gegenproben stehen in `AiApiTest` (unter anderem zwei nachgebaute Anbieter für die Schlüsselbindung, gehaltene Antwort mit Deaktivierung und Reaktivierung, Körper mit offenem Ende, wiederholter Abbruch wartender Ausführungen, gehaltene Beratungssperre der ersten Zuordnung, lokaler HTTPS Server mit eigener CA, echtes Portalkonto), `AiInternalsTest` (Kanonisierung, Schlüsselformat, Anfragefehler ohne Text) und `AiRecordsPageTest` (201 Einträge, Folgelink bei `limit=200`) sowie in den Browsertests `ai` (laufender Probelauf abbrechen, ungültiger Vorschlag, verworfener Schlüssel nach Adresswechsel, abgelehnter Start im Protokoll). Vertrag, backend/README.md (Abschnitt KI Grundlage mit H1) und DEC-158 beschreiben das Verhalten. Abweichung zur Prüfung: H1 bleibt bei Plätzen je Prozess, wie in DEC-158 festgehalten; über mehrere Webserver gilt die Zahl je Prozess.

**Prüfungen:** Lokal wie im Ergebnis beschrieben. CI des Ergebnis PR #341 grün.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-129_PR-341.md)): „nachbessern“ mit F1 bis F7 und H1, H2; behoben durch TASK-130 (DEC-160) und TASK-138 (DEC-168).

**Abnahme:** Holger, 2026-11-23, auf der Entscheidungskarte „Nimmst du TASK-125, 129, 130 und 138 nach dem Merge von PR 353 ab?“ mit „Alle vier abnehmen“, zusammen mit TASK-125, TASK-129, TASK-130 und TASK-138, einschließlich der Abweichung zu Regel 6 von TASK-130 (verworfene Entwurfsstände nie in der Versionsliste); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Die Plätze für laufende und wartende Ausführungen gelten je Prozess (DEC-158).

**Referenz:** Reservierung #340 (0551bdc), Ergebnis #341 (30486f7); verknüpft mit TASK-125, TASK-130 und DEC-158.

## TASK-125 KI Grundlage mit Anbietern, Modellen, Skills, Grenzen und Nachweis (A16 Teil 1)

**Bezug:** REQ-AI-002, REQ-AI-003, REQ-AI-006, REQ-AI-007, REQ-AI-008, REQ-PERF-004, REQ-SEC-001; DEC-034, DEC-035; OPEN-003, OPEN-019; docs/AI_USE_CASES.md (Administrative Skills, Offene Anbieterarchitektur, Datenfreigabe, Kosten und Ausfall). **Verantwortlich:** claude-20261117-ai-01. **Abgeschlossen:** 2026-11-23.

**Abnahmekriterien:** (1) Mit `ai.manage` lassen sich Zugänge, Modelle, Skills und Zuordnungen anlegen, ändern und deaktivieren; der Schlüssel erscheint in keiner Antwort und keinem Log; ohne das Recht wird alles abgewiesen (A07). (2) Alle drei Adapter liefern gegen nachgebaute Anbieter ein Ergebnis und unterscheiden Erreichbarkeit, Anmeldung, Ratenlimit, ungeeignetes Modell, zu großen Kontext, ungültige Ausgabe, Abbruch und Zeitüberschreitung; kein Wechsel zu einem anderen Anbieter (A12). (3) Grenzen für Laufzeit, Gleichzeitigkeit und Tageslimits greifen; ein deaktivierter Zugang oder Skill stoppt die weitere Auslieferung (A13, A14). (4) Nachweis ohne Inhalt, Löschung der Vorschläge nach 24 Stunden, Portalkonten abgewiesen (A06). (5) Migration, Vertrag gegen Routen, Backend Tests, Browser Tests für die Verwaltung.

**Umfang:** Neues Modul `ai` mit Anbieterzugängen und Modellen, Adaptern für OpenAI, Anthropic und Ollama über HTTP, Skills mit Versionen und eingebauten Skills, der Zuordnung je Anwendungsfall, dem Unternehmensrecht `ai.manage`, der Projektaktion `ai.use`, Grenzen für Laufzeit, Gleichzeitigkeit und Tageslimits, der befristeten Ablage von Vorschlägen mit Löschauftrag, dem Nachweis ohne Inhalt, Migration, Vertrag, Verwaltungsoberfläche und Tests gegen nachgebaute Anbieter. Nicht Teil: die vier Funktionen selbst (TASK-126, TASK-127), Prüfsatz, Demo und echter Nachweis (TASK-128), Portal, Zuordnung je Projekt, Ersatzmodelle, Geldbudget.

**Fachliche Regeln** (von Holger am 17. November 2026 bestätigt):
1. Paket A16 liefert die vier bestätigten Funktionen, jede nur auf ausdrücklichen Klick, nie automatisch beim Öffnen. Nicht dabei: Portal und externe Personen, weitere KI Funktionen, Übersetzung, Chat oder freie Fragen, Suche mit KI, Vektordatenbank, Anhänge, Bilder, Git Inhalte und Links als Kontext, automatische Folgeaktionen, automatischer Anbieterwechsel, eingebauter Modellserver im Image.
2. V1 liefert alle drei Adapter: OpenAI, Anthropic und Ollama, jeweils direkt über die HTTP Schnittstelle ohne Hersteller SDK. Bei OpenAI ist die Adresse änderbar (Standard api.openai.com) für OpenAI kompatible Server, Anthropic hat eine feste Adresse, Ollama eine frei eingetragene.
3. Neues Unternehmensrecht `ai.manage`. Die Verwaltung legt Anbieterzugänge an (Art, Name, Adresse, API Schlüssel verschlüsselt wie die Postfachpasswörter und nie wieder ausgegeben, optional eigene CA) und darunter Modelle (Modellkennung, Kontextgrenze, maximale Ausgabe) und trägt je Zugang den Datenweg ein: „lokal im eigenen Netz“ oder „externer Dienst“. „Verbindung prüfen“ schickt ausdrücklich eine kleine Testanfrage; beim Speichern wird nichts aufgerufen.
4. Je Anwendungsfall genau ein Modell und ein aktiver Skill für das ganze Unternehmen. Fehlt die Zuordnung oder ist sie deaktiviert, ist die Funktion mit Erklärung ausgegraut. Kein Ersatzmodell und kein automatischer Wechsel bei Fehlern.
5. Ausgehende Verbindungen nur zu eingetragenen Adressen, keine Weiterleitungen, TLS immer geprüft (eigene CA möglich), Proxy über die Java Einstellungen; interne Adressen für Ollama erlaubt.
6. Skills sind Markdown Anweisungen je Anwendungsfall und Sprache (Deutsch, Englisch) mit Name, Status (Entwurf, aktiv, archiviert) und Version. Eine aktive Version ist unveränderlich; Bearbeiten erzeugt einen neuen Entwurf, der ausdrücklich aktiviert wird. Je Fall und Sprache gibt es einen eingebauten Skill, den die Verwaltung ersetzen und wiederherstellen kann.
7. Im Skill Editor kann die Verwaltung einen Entwurf mit eingegebenem Beispieltext ausdrücklich gegen das zugeordnete Modell testen; das zählt gegen die Grenzen und steht im Nachweis.
8. Rechte, Kontext, Ausgabeformat und erlaubte Aktionen legt die Anwendung fest, nicht der Skill. Der Skill wird in eine feste Rahmenanweisung eingebettet; Inhalte aus Tickets, Mails und Dokumenten werden als markierte Daten übergeben und nie als Anweisung behandelt.
9. Neue Projektaktion `ai.use`, ohne die keine KI Funktion im Projekt startet; bestehende Gruppen erhalten sie nicht von selbst. Dazu kommen die fachlichen Rechte des jeweiligen Falls. Portalkonten werden immer abgewiesen, auch über die API. Der Kontext wird mit denselben Lesewegen wie die Oberfläche zusammengestellt; ein KI Recht erweitert kein Fachrecht. Höchstens 60.000 Zeichen Kontext je Anfrage; ist er länger, werden die neuesten Einträge genommen und die Ansicht nennt die Kürzung.
10. Höchstens 90 Sekunden je Aufruf, höchstens zwei gleichzeitige Aufrufe je Installation und bis zu vier wartende; mehr ergibt „KI gerade ausgelastet“. Die Person kann abbrechen. Keine automatische Wiederholung. Ein KI Ausfall stört keine andere Funktion.
11. Die Installation nutzt eigene Schlüssel des Betreibers, der die Kosten trägt. Einstellbare Tageslimits statt Geldbudget: Standard 50 Aufrufe je Person und 500 je Installation, dazu die Ausgabegrenze je Modell. Gemeldete Token werden im Nachweis gezählt und in der Verwaltung je Tag und Fall angezeigt.
12. Prompts und Antworten kommen nicht ins Protokoll. Ein Vorschlag wird höchstens 24 Stunden nur für die erzeugende Person gespeichert und danach durch einen wiederkehrenden Auftrag gelöscht. Ändert sich eine Quelle oder ein Recht, ist er ungültig und wird nicht mehr angezeigt.
13. Jede Ausführung schreibt einen Nachweis ohne Inhalt: Person, Fall, Objekt und Version, Skill Version, Anbieter, Modell, Datenweg, Dauer, Token, Ergebnis (erfolgreich, abgelehnt, Fehler mit Art), lesbar mit `ai.manage`, aufbewahrt wie die übrigen Audits.

**Ergebnis:** Ergebnis im Ergebnis PR auf dem Branch claude/project-thread-av1na6 mit DEC-156. Modul `taskmanager.ai` mit Migration V0067, Vertrag contracts/ai.openapi.yaml (26 Routen, `AiContractTest`), Seite „KI“ für `ai.manage`, Port `taskmanager.ai.AiRuns` für TASK-126 und TASK-127. Nachweise: `AiApiTest` gegen einen nachgebauten Anbieter, der wie OpenAI, Anthropic und Ollama antwortet (Kriterium 1 bis 4), volle Backend Suite mit PostgreSQL 16, `npm run verify` und alle Browsertests einschließlich `ai`. Abweichungen zur Prüfung: „Verbindung prüfen“ liest die Modellliste und erzeugt keinen Text (keine Kosten); die Plätze für laufende und wartende Ausführungen gelten je Prozess; ein Abbruch durch Neustart endet nach höchstens 14 Minuten als `ai.interrupted`; `ai.use` lässt sich mangels Anwendungsfall bisher nur über einen Testcontroller im Backend Test prüfen. Beschreibung und Grenzen in backend/README.md, Abschnitt „KI Grundlage“.

**Prüfungen:** Lokal wie im Ergebnis beschrieben. CI des Ergebnis PR #339 grün.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-125_PR-339.md)): „nachbessern“ mit F1 bis F12 und H1 bis H4; behoben durch TASK-129 (DEC-158), TASK-130 (DEC-160) und TASK-138 (DEC-168). Die Nachprüfung von TASK-138 empfiehlt die Abnahme.

**Abnahme:** Holger, 2026-11-23, auf der Entscheidungskarte „Nimmst du TASK-125, 129, 130 und 138 nach dem Merge von PR 353 ab?“ mit „Alle vier abnehmen“, zusammen mit TASK-125, TASK-129, TASK-130 und TASK-138, einschließlich der Abweichung zu Regel 6 von TASK-130 (verworfene Entwurfsstände nie in der Versionsliste); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): TASK-126 bis TASK-128 (die vier Anwendungsfälle, Prüfsatz, Demo und Lauf gegen echte Anbieter) bleiben in TODO.md. `ai.use` ist bis zu den Anwendungsfällen nur über einen Testcontroller geprüft.

**Referenz:** Reservierung #338 (f9674fe), Ergebnis #339 (8e19865); verknüpft mit TASK-129, TASK-130, TASK-138 und DEC-156.

## TASK-124 Befunde F1 bis F3 und Hinweis H1 der Codex Prüfung von TASK-123 beheben

**Bezug:** REQ-GIT-001, REQ-GIT-002, REQ-GIT-003, REQ-SEC-001; DEC-144 bis DEC-155; docs/REVIEW_TASK-123_PR-334.md, docs/REVIEW_TASK-124_PR-336.md. **Verantwortlich:** claude-20261116-gitfix-10. **Abgeschlossen:** 2026-11-17.

**Abnahmekriterien:** (1) F1 bis F3 und H1 sind nach den Regeln behoben, mit den Gegenproben. (2) Backend, Frontend, Browsertests, GitLab Lauf und Imagecheck sind grün. (3) Dokumentation und DEC-154 entsprechen den Regeln.

**Umfang:** Behebung der Befunde F1 bis F3 und des Hinweises H1 aus docs/REVIEW_TASK-123_PR-334.md in der JDBC Testhülle der Tests des Git Moduls, mit Dokumentation. Nicht Teil: Änderungen am Produktcode oder am Demo SQL, weitere Git Funktionen, Registrierung bei GitHub.com und GitLab.com (Abnahmekriterium 2 von TASK-113).

**Fachliche Regeln** (Vorschlag mit der Wahl bestätigt):
1. F1: Die beobachtete Datenquelle führt jede Rückgabe über dieselbe Regel wie die Hülle der Verbindungen: Ein JDBC Objekt, das sie herausgibt, etwa aus `getDataSource()` oder aus `createConnectionBuilder()` und dessen `build()`, ist beobachtet oder wird während der Aufzeichnung verweigert. Eine Verbindung, die auf einem solchen Weg entsteht, zählt ihre Ausführungen. Gegenprobe mit einer am Hikari Pool explizit gesetzten Datenquelle.
2. F2: Objektarrays werden in beiden Richtungen rekursiv verarbeitet, mit erhaltenem Komponententyp und derselben Hülle je Objekt: Ein JDBC Objekt in einem inneren Array einer Rückgabe ist beobachtet, und ein beobachtetes Objekt in einem inneren Array eines Arguments erreicht den Treiber als Original. Gegenproben für beide Richtungen mit einem verschachtelten Array.
3. F3: Ein typisierter Abruf wie `getObject(1, Typ.class)` liefert einen Wert des angeforderten Typs. Erfüllt die Hülle den Typ nicht, scheitert der Aufruf während der Aufzeichnung mit `SQLException`; außerhalb erhält der Aufrufer den Originalwert. Gegenprobe mit einer konkreten Klasse, die ein JDBC Interface erfüllt.
4. H1: Die Gegenprobe über `unwrap(Statement.class)` bindet auch vor der ersten Ausführung einen Wert.

**Ergebnis:** Umgesetzt auf claude/project-thread-6p8449 nach der Reservierung (PR #335), ohne Migration und ohne Änderung am Produktcode oder Demo SQL. (1) F1: Die beobachtete Datenquelle beantwortet jeden Aufruf nach derselben Regel wie jede andere Hülle; jedes JDBC Objekt, das sie zurückgibt, ist beobachtet oder wird während der Aufzeichnung verweigert, auch die am Pool gesetzte Datenquelle, ein Verbindungs-Builder und dessen Verbindung, und jede so entstandene Verbindung zählt ihre Ausführungen. (2) F2: Objektarrays werden in beiden Richtungen in jeder Tiefe mit ihrem Typ kopiert; JDBC Objekte in Rückgaben sind beobachtet, mit derselben Hülle je Objekt, und beobachtete Objekte in Argumenten erreichen den Treiber als Original, auch wenn ein Array mehrfach vorkommt oder sich selbst enthält. (3) F3: Ein Aufruf, der die Klasse seines Ergebnisses nennt, erhält einen Wert dieser Klasse; erfüllt die Hülle sie nicht, scheitert er während der Aufzeichnung mit `SQLException` und liefert sonst das Original. (4) H1: Die Gegenprobe über `unwrap(Statement.class)` bindet vor beiden Ausführungen einen Wert. `ObservedConnectionsTest` hat fünf neue Gegenproben (am echten `HikariDataSource` gesetzte Datenquelle mit Builder, verschachteltes Array als Rückgabe und als Argument, konkrete Klasse mit JDBC Interface, `SQLData` Klasse); mit der Hülle von TASK-123 scheitern genau diese fünf. Zwei Punkte gehen in der Richtung der Befunde über den Wortlaut der Regeln hinaus und stehen mit zur Prüfung: Zu F3 wird ein Objekt einer Klasse der Anwendung (`SQLData`) nie umhüllt, es scheitert während der Aufzeichnung und bleibt sonst unverändert, auch ohne genannte Klasse, weil sonst derselbe Typfehler über `getObject(1)` mit einer Typzuordnung bliebe. Zu H1 binden jetzt alle Tests der Klasse ihre Parameter, und Statements ohne Parameter haben keinen Platzhalter. Die Grenzen der Hülle stehen im Kommentar von `ObservedConnections.recording` und in backend/README.md: Verbindungen außerhalb der beobachteten Datenquelle, außerhalb der Aufzeichnung geholte Originale, JDBC Objekte in Ergebnissen, die weder JDBC Objekt noch Objektarray sind, und Rückrufe des Treibers an Objekte der Anwendung; die Schlussprüfung nutzt nichts davon. Belege im Ergebnis PR.

**Prüfungen:** Lokal mit Java 21 und PostgreSQL 16: `ObservedConnectionsTest` (16) und die Git Tests grün. Gegenprobe: Mit der Hülle von TASK-123 scheitern genau die fünf neuen Tests; die Codex Prüfung bestätigt das mit eigener Ausführung gegen beide Fassungen. CI des Ergebnis PR #336 grün: Repository (50 Python Tests), Backend mit 693 Tests, Frontend mit 102 Unit Tests und 310 Browsertests, Imagecheck, GitLab 16 mit GitLab CE 16.11.10 ([44036885052](https://github.com/1uedev/task-manager/actions/runs/44036885052), nach dem Bericht [44076702402](https://github.com/1uedev/task-manager/actions/runs/44076702402)).

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-124_PR-336.md)): „nachbessern“ mit F1 (SQL, das der Treiber in einer Methode wie `getSchema()` ausführt, wird nicht gezählt), F2 (dieselbe Verbindung erhält zwei Hüllen), F3 (die beobachtete Datenquelle erreicht als Argument ein anderes JDBC Objekt als Mock), H1 (SQL auf einem anderen Thread) und H2 (Beispielparameter als UUID). Holger wählt am 17. November 2026 „Abnehmen, Grenzen dokumentieren“ (DEC-155): F1 bis F3 und H1 stehen als Grenzen der Hülle im Kommentar von `ObservedConnections.recording` und in backend/README.md, ohne neuen Code. Damit endet die Prüfschleife von A15.

**Abnahme:** Holger, 2026-11-17, auf der Entscheidungskarte „Nimmst du A15 Git mit TASK-111 bis TASK-124 ab?“ mit „Abnehmen, TASK-113 erst später“, zusammen mit TASK-111, TASK-112 und TASK-114 bis TASK-124; TASK-113 bleibt bis zur Registrierung der Anwendungen bei GitHub.com und GitLab.com (Kriterium 2) in TODO.md; die Grenzen der JDBC Testhülle gelten nach DEC-155; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): H2 der Codex Prüfung von TASK-124 (gebundene Beispielparameter mit dem SQL Typ UUID) bleibt offen. Die Grenzen F1 bis F3 und H1 nach DEC-155 betreffen nur die Testhülle, nicht den Produktcode.

**Referenz:** Reservierung #335 (1b484ae), Ergebnis mit Prüfbericht und DEC-155 #336 (1049a93); verknüpft mit TASK-123, DEC-154 und DEC-155.

## TASK-123 Befunde F1 und F2 und Hinweis H1 der Codex Nachprüfung von TASK-122 grundsätzlich beheben

**Bezug:** REQ-GIT-001, REQ-GIT-002, REQ-GIT-003, REQ-SEC-001; DEC-144 bis DEC-153; docs/REVIEW_TASK-122_PR-332.md. **Verantwortlich:** claude-20261116-gitfix-09. **Abgeschlossen:** 2026-11-17.

**Abnahmekriterien:** (1) F1, F2 und H1 sind nach den Regeln behoben, mit den Gegenproben. (2) Backend, Frontend, Browsertests, GitLab Lauf und Imagecheck sind grün. (3) Dokumentation und DEC-153 entsprechen den Regeln.

**Umfang:** Behebung der Befunde F1 und F2 und des Hinweises H1 aus docs/REVIEW_TASK-122_PR-332.md durch eine allgemeine Regel der JDBC Testhülle in den Tests des Git Moduls, mit Dokumentation. Nicht Teil: Änderungen am Produktcode oder am Demo SQL, weitere Git Funktionen, Registrierung bei GitHub.com und GitLab.com (Abnahmekriterium 2 von TASK-113).

**Fachliche Regeln** (Vorschlag mit der Wahl bestätigt):
1. Allgemeine Regel: Jedes Objekt aus `java.sql`, das die Hülle oder die beobachtete Datenquelle herausgibt, ist selbst beobachtet: Verbindungen, Statements, Ergebnisse, Beschreibungen, Arrays und große Objekte. Ein Objekt, das die Hülle nicht beobachten kann, gibt sie während der Aufzeichnung nicht heraus, sondern scheitert ausdrücklich. Rückwege zu einem bereits beobachteten Objekt liefern dieselbe Hülle.
2. F1: `unwrap` und `isWrapperFor` an der Datenquelle auf ein Ziel, das die beobachtete Datenquelle erfüllt, liefern die beobachtete Datenquelle selbst, nie den Pool; ein anderes Ziel scheitert während der Aufzeichnung. Gegenprobe über `unwrap(DataSource.class)` und `unwrap(HikariDataSource.class)` mit dem echten Hikari Pool.
3. F2: Ein Array, das die Hülle herausgibt, ist beobachtet; `getResultSet()` liefert ein beobachtetes Ergebnis, dessen `getStatement()` und Verbindung beobachtet sind oder während der Aufzeichnung verweigert werden. Wird ein beobachtetes Array als Parameter übergeben, erhält der Treiber das Original. Gegenprobe mit einer zweiten Ausführung nach `Array.getResultSet().getStatement()`.
4. H1: Die Gegenprobe über `unwrap(Statement.class)` führt die zweite Ausführung als `PreparedStatement` mit gebundenem Parameter und `executeQuery()` ohne Argument aus.

**Ergebnis:** Umgesetzt auf claude/project-thread-6p8449 nach der Reservierung (PR #333), ohne Migration und ohne Änderung am Produktcode oder Demo SQL. (1) `ObservedConnections` beobachtet jedes Objekt aus `java.sql` und `javax.sql`, das die Hülle herausgibt, mit allen JDBC Interfaces des Originals und immer derselben Hülle je Objekt, auch in zurückgegebenen Objektarrays; was sie nicht beobachtet herausgeben kann, scheitert während der Aufzeichnung; beobachtete Argumente erreichen den Treiber als Original. (2) Die Datenquelle beantwortet `unwrap` und `isWrapperFor` auf erfüllte Ziele selbst und erreicht den Pool nie; andere Ziele scheitern während der Aufzeichnung. (3) Die Gegenprobe über `unwrap(Statement.class)` nutzt einen gültigen JDBC Aufruf. `ObservedConnectionsTest` hat drei neue Gegenproben (echter `HikariDataSource`, `Array.getResultSet().getStatement()`, große Objekte und Rückgabe an den Treiber); mit der Hülle von TASK-122 scheitern genau diese drei. Belege im Ergebnis PR.

**Prüfungen:** CI des Ergebnis PR #334 grün: Repository (50 Python Tests), Backend mit 688 Tests (darunter `GitApiTest` 31 und `ObservedConnectionsTest` 11), Frontend mit 102 Unit Tests und 310 Browsertests, Imagecheck, GitLab 16 ([43953102006](https://github.com/1uedev/task-manager/actions/runs/43953102006)). Gegenprobe: Mit der Hülle von TASK-122 scheitern genau die drei neuen Tests (Eigenbeleg im PR); die Codex Prüfung erklärt alle drei aus dem Quellvergleich.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-123_PR-334.md)): „nachbessern“ mit F1 bis F3 und H1, behoben mit TASK-124.

**Abnahme:** Holger, 2026-11-17, auf der Entscheidungskarte „Nimmst du A15 Git mit TASK-111 bis TASK-124 ab?“ mit „Abnehmen, TASK-113 erst später“, zusammen mit TASK-111, TASK-112 und TASK-114 bis TASK-124; TASK-113 bleibt bis zur Registrierung der Anwendungen bei GitHub.com und GitLab.com (Kriterium 2) in TODO.md; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #333 (a9039cd), Ergebnis #334 (d804c63), Prüfbericht in #335 (1b484ae); verknüpft mit TASK-122, TASK-124 und DEC-153.

## TASK-122 Befund F1 und Hinweise H1 und H2 der Codex Nachprüfung von TASK-121 beheben

**Bezug:** REQ-GIT-001, REQ-GIT-002, REQ-GIT-003, REQ-SEC-001; DEC-144 bis DEC-152; docs/REVIEW_TASK-121_PR-330.md; docs/GIT_MIGRATION.md. **Verantwortlich:** claude-20261116-gitfix-08. **Abgeschlossen:** 2026-11-17.

**Abnahmekriterien:** (1) F1, H1 und H2 sind behoben, mit den Gegenproben aus Regel 1. (2) Backend, Frontend, Browsertests, GitLab Lauf und Imagecheck sind grün. (3) Dokumentation und DEC-152 entsprechen den Regeln.

**Umfang:** Behebung des Befunds F1 und der Hinweise H1 und H2 aus docs/REVIEW_TASK-121_PR-330.md in den Tests des Git Moduls und in der Dokumentation. Nicht Teil: Änderungen am Produktcode oder am Demo SQL, weitere Git Funktionen, Registrierung bei GitHub.com und GitLab.com (Abnahmekriterium 2 von TASK-113).

**Fachliche Regeln** (Vorschlag mit der Wahl bestätigt):
1. F1: Die JDBC Testhülle gibt auf jedem Rückweg nur beobachtete Objekte heraus: `ResultSet.getStatement()` liefert das umhüllte Statement, `Statement.getConnection()` und `DatabaseMetaData.getConnection()` die umhüllte Verbindung, und `unwrap` auf ein JDBC Interface, das die Hülle selbst erfüllt, die Hülle. Ein `unwrap` auf ein anderes Ziel während der Aufzeichnung scheitert ausdrücklich. Gegenproben mit einem zweiten `executeQuery()` über `getStatement()`, über `unwrap(Statement.class)` und über `getConnection()` zählen zwei Ausführungen.
2. H1: Die Kurzbeschreibung in docs/DEMO.md nennt als wartend die Transaktionen, die eine der 15 Tabellen ändern oder dort eine Zeile sperren.
3. H2: Der Kommentar des Tests mit zwei Instanzen ordnet die gemeinsame Abfrage über beide Instanzen dem Fall mit zwei aktiven Verbindungen zu und beschreibt im Trennfall die Reihenfolge und das Verwerfen des fertig gelesenen GitHub Eintrags.

**Ergebnis:** Umgesetzt auf claude/project-thread-6p8449 nach der Reservierung (PR #331), ohne Migration und ohne Änderung am Produktcode oder Demo SQL. (1) `ObservedConnections` umhüllt jedes Statement, Ergebnis und jede Datenbankbeschreibung, die die Hülle herausgibt, und führt jeden Rückweg zu einem bereits umhüllten Objekt (`ResultSet.getStatement()`, `Statement.getConnection()`, `DatabaseMetaData.getConnection()`) auf dieselbe Hülle zurück; `unwrap` und `isWrapperFor` auf ein Interface der Hülle liefern die Hülle, `unwrap` auf ein anderes Ziel scheitert während der Aufzeichnung, auch an der Datenquelle. `ObservedConnectionsTest` zählt ein zweites `executeQuery()` über `getStatement()`, über `unwrap(Statement.class)` und über `getConnection()` jeweils als zweite Ausführung; mit der Hülle von TASK-121 scheitern die vier neuen Tests. (2) docs/DEMO.md nennt als wartend die Transaktionen, die eine der Tabellen ändern oder dort eine Zeile sperren. (3) Der Kommentar im Trennfall des Tests mit zwei Instanzen beschreibt Reihenfolge und Verwerfen; die gemeinsame Abfrage gehört zum Fall mit zwei aktiven Verbindungen. Belege im Ergebnis PR.

**Prüfungen:** CI des Ergebnis PR #332 grün: Repository (50 Python Tests), Backend mit 685 Tests (darunter `GitApiTest` 31), Frontend mit 102 Unit Tests und 310 Browsertests, Imagecheck, GitLab 16 ([43920855871](https://github.com/1uedev/task-manager/actions/runs/43920855871)). Gegenprobe: Mit der Hülle von TASK-121 scheitern genau die vier neuen Tests; die Codex Nachprüfung bestätigt das mit eigener Ausführung gegen beide Fassungen.

**Review:** Codex Nachprüfung ([Bericht](docs/REVIEW_TASK-122_PR-332.md)): „nachbessern“ mit F1, F2 und H1, behoben mit TASK-123.

**Abnahme:** Holger, 2026-11-17, auf der Entscheidungskarte „Nimmst du A15 Git mit TASK-111 bis TASK-124 ab?“ mit „Abnehmen, TASK-113 erst später“, zusammen mit TASK-111, TASK-112 und TASK-114 bis TASK-124; TASK-113 bleibt bis zur Registrierung der Anwendungen bei GitHub.com und GitLab.com (Kriterium 2) in TODO.md; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #331 (32c1182), Ergebnis #332 (976d8a0), Prüfbericht in #333 (a9039cd); verknüpft mit TASK-121, TASK-123 und DEC-152.

## TASK-121 Befunde F1 und F2 und Hinweis H1 der Codex Nachprüfung von TASK-120 beheben

**Bezug:** REQ-GIT-001, REQ-GIT-002, REQ-GIT-003, REQ-SEC-001; DEC-144 bis DEC-151; docs/REVIEW_TASK-120_PR-329.md; docs/GIT_MIGRATION.md. **Verantwortlich:** claude-20261116-gitfix-07. **Abgeschlossen:** 2026-11-17.

**Abnahmekriterien:** (1) F1, F2 und H1 sind behoben, mit den Gegenproben aus Regel 1 und 2. (2) Backend, Frontend, Browsertests, GitLab Lauf und Imagecheck sind grün. (3) Dokumentation und DEC-151 entsprechen den Regeln.

**Umfang:** Behebung der Befunde F1 und F2 und des Hinweises H1 aus docs/REVIEW_TASK-120_PR-329.md in den Tests des Git Moduls und in der Dokumentation. Nicht Teil: Änderungen am Produktcode oder am Demo SQL, weitere Git Funktionen, Registrierung bei GitHub.com und GitLab.com (Abnahmekriterium 2 von TASK-113).

**Fachliche Regeln** (Vorschlag mit der Wahl bestätigt):
1. F1: Der Test der Schlussprüfung hält fest, wann die Testaktion (Trennen, Erneuern, Wechsel auf „erneuern“) vollständig abgeschlossen ist und wann der gehaltene zweite Abruf freigegeben wird, und prüft am Eingang der Schlussprüfung, dass beides in dieser Reihenfolge geschah und der zweite Abruf erst danach endete. Endet der gehaltene Abruf in der Anwendung vor seiner Freigabe, etwa durch die HTTP Frist oder einen Abbruch, ist das ein eigener Testfehler. Eine Gegenprobe verzögert das zweite Trennen über die HTTP Frist hinaus und muss scheitern.
2. F2: Die JDBC Testhülle merkt sich den SQL Text bei der Vorbereitung und zählt jede Ausführung, auch die wiederholte Ausführung desselben vorbereiteten Statements mit neuen Parametern; `nativeSQL` zählt nicht. Eine Gegenprobe mit einmal vorbereitetem und zweimal ausgeführtem Statement muss scheitern.
3. H1: docs/GIT_MIGRATION.md und docs/DEMO.md nennen nur die Transaktionen mit einem kollidierenden Zugriff auf die 15 Tabellen als wartend (etwa eine Anmeldung, nicht ein Logout, der nur `identity_session` ändert), behalten den Zeitpunkt direkt nach `demo seed` und raten bei einem Sperrkonflikt, nach Ende des laufenden Vorgangs erneut zu starten.

**Ergebnis:** F1 `ObservedConnections` meldet jeden Abruf bei seinem Ende, auch mit Fehler, mit einer Nummer einer gemeinsamen Folge, ebenso den Eingang der Schlussprüfung und die Schritte des Tests (`mark()`). `releaseAfterAction` beendet die Aktion, prüft, dass bis dahin kein weiterer Abruf geendet hat, und gibt erst dann das Tor frei; `heldEndedAfterRelease` prüft, dass der gehaltene Abruf genau einmal, nach der Freigabe, nicht am Anbieter gescheitert und vor dem Eingang der Schlussprüfung endete. Angewandt in `theFinalCheckOfTwoInstancesDropsEveryEndedConnection` und in allen drei Abschnitten von `aFullyReadEntryPassesTheFinalCheckOnlyWhileItsConnectionLasts`. Gegenprobe: 2,5 Sekunden Pause vor dem zweiten Trennen lässt den Test mit „the held read ended in the application before the test released it“ und `git.timeout` scheitern. F2 Die JDBC Hülle schreibt den SQL Text bei jeder Ausführung auf (`execute*`, je Stapeleintrag bei `executeBatch`), nicht bei `prepare*` oder `nativeSQL`; `ObservedConnectionsTest` belegt mit einem JDBC Testdoppel zwei Einträge für ein einmal vorbereitetes, zweimal ausgeführtes Statement. H1 docs/GIT_MIGRATION.md und docs/DEMO.md nennen als wartend nur Transaktionen mit Zugriff auf die 15 Tabellen, etwa eine Anmeldung, nicht ein Abmelden oder Lesen, und raten nach einem Sperrabbruch zum erneuten Start nach Ende des laufenden Vorgangs. Dokumentation in backend/README.md (Korrekturen (TASK-121)). Ohne Migration, ohne Änderung am Produktcode und am Demo SQL.

**Prüfungen:** CI des Ergebnis PR #330 grün: Repository (50 Python Tests), Backend mit 681 Tests (darunter `GitApiTest` 31), Frontend mit 102 Unit Tests und 310 Browsertests, Imagecheck, GitLab 16 ([43834486377](https://github.com/1uedev/task-manager/actions/runs/43834486377)). Gegenproben: 2,5 Sekunden Pause vor dem zweiten Trennen lässt den Test mit `git.timeout` scheitern; ein einmal vorbereitetes, zweimal ausgeführtes Statement ergibt zwei Einträge.

**Review:** Codex Nachprüfung ([Bericht](docs/REVIEW_TASK-121_PR-330.md)): „nachbessern“ mit F1, H1 und H2, behoben mit TASK-122.

**Abnahme:** Holger, 2026-11-17, auf der Entscheidungskarte „Nimmst du A15 Git mit TASK-111 bis TASK-124 ab?“ mit „Abnehmen, TASK-113 erst später“, zusammen mit TASK-111, TASK-112 und TASK-114 bis TASK-124; TASK-113 bleibt bis zur Registrierung der Anwendungen bei GitHub.com und GitLab.com (Kriterium 2) in TODO.md; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung in #329 (878f201), Ergebnis #330 (a635614), Prüfbericht in #331 (32c1182); verknüpft mit TASK-120, TASK-122 und DEC-151.

## TASK-120 Befunde F1 bis F3 und Hinweis H1 der Codex Nachprüfung von TASK-119 beheben

**Bezug:** REQ-GIT-001, REQ-GIT-002, REQ-GIT-003, REQ-SEC-001; DEC-144 bis DEC-150; docs/REVIEW_TASK-119_PR-327.md; docs/GIT_MIGRATION.md. **Verantwortlich:** claude-20261115-gitfix-06. **Abgeschlossen:** 2026-11-17.

**Abnahmekriterien:** (1) F1 bis F3 und H1 sind behoben, mit Sitzungsproben des Demo SQL gegen gesperrte Zeilen von WEB-1, ANF-1 und einer Instanz sowie gegen das Anlegen einer Instanz während des Starts, jeweils in beiden Reihenfolgen, und mit den Tests aus Regel 2 und 3. (2) Backend, Frontend, Browsertests, GitLab Lauf und Imagecheck sind grün. (3) Dokumentation und DEC-150 entsprechen den Regeln.

**Umfang:** Behebung der Befunde F1 bis F3 und des Hinweises H1 aus docs/REVIEW_TASK-119_PR-327.md im Demo SQL, in den Tests des Git Moduls und in der Dokumentation. Nicht Teil: weitere Git Funktionen, Änderungen am Verhalten der Anwendung, Registrierung bei GitHub.com und GitLab.com (Abnahmekriterium 2 von TASK-113).

**Fachliche Regeln** (Vorschlag mit der Wahl bestätigt):
1. F1 und F2: `git-examples.sql` sperrt nach seiner eigenen Sperre in einer einzigen Anweisung jede Tabelle, die es liest, schreibt oder über einen Fremdschlüssel berührt, im Modus EXCLUSIVE mit NOWAIT, bevor es irgendetwas prüft. Hält gerade eine andere Transaktion eine dieser Tabellen schreibend oder mit einer Zeilensperre, bricht das Skript sofort ohne Änderung mit einem Hinweis zum erneuten Start ab. Danach wartet das Skript auf nichts mehr; jede schreibende Transaktion der Anwendung wartet auf das Skript. Eine Verklemmung ist damit in keiner Reihenfolge möglich, und keine Instanz, kein Ticket und keine Anforderung kann zwischen Sperre und Prüfung entstehen oder sich ändern.
2. F3: Der Test der Schlussprüfung synchronisiert in der Anwendung, nicht am Anbieter: eine Testkonfiguration ohne Haken im Produktcode meldet, wenn der Abruf des ersten Eintrags einschließlich seiner Einzelprüfung fertig ist, und prüft am Eingang der Schlussprüfung, dass dieser Eintrag noch seine Git Daten und seine alte Generation trägt. Die Barriere des zweiten Abrufs öffnet erst nach der gezielten Aktion; ein Ablauf der Wartezeit am Anbieter ist ein Testfehler.
3. H1: Ein Test zählt über eine JDBC Testhülle die Abfragen der Schlussprüfung und belegt, dass sie zwei Instanzen mit genau einer Abfrage liest.

**Ergebnis:** F1 und F2 `tools/demo/git-examples.sql` nimmt nach der eigenen Sperre in einer Anweisung alle 15 berührten Tabellen im Modus EXCLUSIVE mit NOWAIT, bevor es prüft, und bricht bei `lock_not_available` ohne Änderung mit dem Hinweis zum erneuten Start ab. Sitzungsproben auf dem Demobestand mit gehaltener Zeilensperre vor dem ersten UPDATE oder INSERT, jeweils in beiden Startreihenfolgen: Speichern von WEB-1, Speichern von ANF-1, Ändern einer Instanz, Entfernen und Neuanlegen einer Instanz, Freigabe, Verknüpfung und zweiter Lauf; alle 14 enden ohne Verklemmung, die andere Transaktion zuerst lässt das Skript ohne Änderung abbrechen, das Skript zuerst lässt die anderen warten und danach gelingen. F3 Die Testkonfiguration `ObservedConnections` (nur Testcode) hüllt `ConnectionService` und die Datenquelle ein; `theFinalCheckOfTwoInstancesDropsEveryEndedConnection` und `aFullyReadEntryPassesTheFinalCheckOnlyWhileItsConnectionLasts` warten auf den fertig geprüften Abruf des Commits, handeln erst dann, öffnen danach das Tor des zweiten Abrufs und prüfen, dass der Commit mit Daten und früherer Generation in der Schlussprüfung ankommt; ein abgelaufenes Tor (20 Sekunden) ist ein Testfehler. H1 Die Hülle zählt die Anweisungen von `keepCurrent`: zwei Instanzen, genau eine Abfrage über `git_provider` und `git_connection`; eine Probe mit einer Abfrage je Instanz lässt den Test scheitern. Dokumentation in docs/GIT_MIGRATION.md, docs/DEMO.md und backend/README.md (Korrekturen (TASK-120)). Ohne Migration und ohne Änderung am Produktcode.

**Prüfungen:** CI des Ergebnis PR #329 grün: Repository (50 Python Tests), Backend mit 677 Tests (darunter `GitApiTest` 31), Frontend mit 102 Unit Tests und 310 Browsertests, Imagecheck. GitLab 16: Der erste Versuch scheiterte beim Umbenennen des Projekts in GitLab mit HTTP 500, die Wiederholung desselben Laufs war grün ([43823064060](https://github.com/1uedev/task-manager/actions/runs/43823064060)); ein Lauf mit erzwungenem Fehler ([43824602852](https://github.com/1uedev/task-manager/actions/runs/43824602852)) scheitert wie vorgesehen an Schritt 4 mit `forced.failure`, der Beleg wurde geprüft und hochgeladen; der geplante Lauf auf main nach dem Merge war grün ([43870254163](https://github.com/1uedev/task-manager/actions/runs/43870254163)). Sitzungsproben des Demo SQL: 14 Proben in beiden Startreihenfolgen ohne Verklemmung (Eigenbeleg im PR, von Codex über Abfragen, Fremdschlüssel und Sperrmodi nachvollzogen).

**Review:** Codex Nachprüfung ([Bericht](docs/REVIEW_TASK-120_PR-329.md)): „nachbessern“ mit F1, F2 und H1, behoben mit TASK-121.

**Abnahme:** Holger, 2026-11-17, auf der Entscheidungskarte „Nimmst du A15 Git mit TASK-111 bis TASK-124 ab?“ mit „Abnehmen, TASK-113 erst später“, zusammen mit TASK-111, TASK-112 und TASK-114 bis TASK-124; TASK-113 bleibt bis zur Registrierung der Anwendungen bei GitHub.com und GitLab.com (Kriterium 2) in TODO.md; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #328 (a120650), Ergebnis mit Prüfbericht zu TASK-120 und Reservierung von TASK-121 #329 (878f201); verknüpft mit TASK-119, TASK-121 und DEC-150.

## TASK-119 Befunde F1 bis F3 und Hinweis H1 der Codex Nachprüfung von TASK-118 beheben

**Bezug:** REQ-GIT-001, REQ-GIT-002, REQ-GIT-003, REQ-SEC-001; DEC-144 bis DEC-149; docs/REVIEW_TASK-118_PR-325.md; docs/GIT_MIGRATION.md. **Verantwortlich:** claude-20261115-gitfix-05. **Abgeschlossen:** 2026-11-17.

**Abnahmekriterien:** (1) F1 bis F3 und H1 sind behoben, mit Regressionstests für einen Verbindungswechsel zwischen den Anbieterabrufen und der abschließenden Prüfung bei zwei Instanzen, für den Überlauf über `--check` und mit Sitzungsproben des Demo SQL gegen Instanzänderung und Freigabe vor und nach dem ersten UPDATE in beiden Startreihenfolgen. (2) Backend, Frontend, Browsertests, GitLab Lauf (auch mit erzwungenem Fehler) und Imagecheck sind grün. (3) Dokumentation und DEC-149 entsprechen den Regeln.

**Umfang:** Behebung der Befunde F1 bis F3 und des Hinweises H1 aus docs/REVIEW_TASK-118_PR-325.md im Git Modul, im Demo SQL, in der Evidenzprüfung des GitLab Laufs und in der Dokumentation. Nicht Teil: weitere Git Funktionen, Registrierung bei GitHub.com und GitLab.com (Abnahmekriterium 2 von TASK-113).

**Fachliche Regeln** (Vorschlag mit der Wahl bestätigt):
1. F1: Die abschließende Prüfung einer Verknüpfungsliste, der Auswahl freigegebener Repositories und der Freigabeliste liest alle beteiligten Instanzen mit den aktiven Verbindungen der Person in einer einzigen Abfrage, also in einem gemeinsamen Datenbankstand, und prüft dort Mandant, Stand der Instanz und Identität der aktiven Verbindung. Ein von einem parallelen Abruf erneuertes Token derselben weiterhin aktiven Verbindung behält den Eintrag.
2. F2: Das Demo SQL sperrt nach seiner eigenen Sperre zuerst die beiden Demo Instanzzeilen mit FOR UPDATE und erst danach die Tabellen. Instanzänderung, Freigeben und Verknüpfen derselben Instanz warten damit auf das Skript oder das Skript auf sie, in keiner Startreihenfolge entsteht eine Verklemmung.
3. F3: Die Evidenzprüfung lehnt jede nicht endliche Zahl ab, auch eine, die erst durch Überlauf wie `1e999` entsteht.
4. H1: Ein deterministischer Test hält fest, dass ein vollständig gelesener Eintrag die abschließende Prüfung passiert, wenn ein zweiter Eintrag derselben Antwort das Token erneuert, und dass Trennen oder Wechsel auf „erneuern“ an derselben Stelle die Daten entfernen.

**Ergebnis:** F1 `ConnectionService.keepCurrent` liest alle beteiligten Instanzen mit den Verbindungen der Person in einer einzigen Abfrage (`GitStore.providersWithConnection`) und prüft dort Unternehmen, Stand der Instanz und aktive Verbindung; der Tokenstand bleibt bei derselben aktiven Verbindung ausgenommen (Test `theFinalCheckOfTwoInstancesDropsEveryEndedConnection`: Commit von GitHub gelesen, Merge Request von GitLab.com gehalten, beide Instanzen nacheinander getrennt, die Antwort zeigt von keiner Daten). Der Abstand zwischen zwei Abfragen der Fassung von TASK-118 lässt sich über die Schnittstelle nicht gezielt herbeiführen, dieser Test besteht daher auch gegen TASK-118; die einzige Abfrage beseitigt den Abstand. F2 `git-examples.sql` sperrt nach seiner eigenen Sperre zuerst alle Instanzzeilen in der Reihenfolge der Kennungen mit FOR UPDATE, erst danach die Tabellen. Sitzungsproben auf einer Kopie des Demobestands (PostgreSQL 16) mit gehaltener Zeilensperre vor dem ersten UPDATE oder INSERT: Instanzänderung, Freigabe und Verknüpfung jeweils in beiden Startreihenfolgen enden ohne Verklemmung (Instanzänderung zuerst: Skript bricht an der geänderten Instanz ab; Verknüpfung zuerst: Skript bricht an der vorhandenen Verknüpfung ab; Freigabe in APP zuerst: Skript gelingt; Skript zuerst: die anderen warten und gelingen), zwei Läufe ergeben genau einen Erfolg. Die Fassung von TASK-118 verklemmte sich in denselben Proben mit Instanzänderung und Freigabe (`deadlock detected`). F3 `redact.py` lehnt beim Decodieren jede nicht endliche Zahl ab (`parse_float`), auch `1e999` und `-1e999`; `tests/test_gitlab_evidence.py` prüft über `--check` NaN, Infinity, -Infinity, 1e999 und -1e999 (der Überlauf scheitert gegen TASK-118). H1 Test `aFullyReadEntryPassesTheFinalCheckOnlyWhileItsConnectionLasts` wartet, bis der Commit vollständig gelesen und nur der Pull Request gehalten ist, und zeigt an genau dieser Stelle: Erneuerung durch den zweiten Eintrag mit genau einem Refresh lässt beide Einträge sichtbar, Wechsel auf „erneuern“ und Trennen entfernen auch die Daten des fertigen Eintrags. Dokumentation in docs/GIT_MIGRATION.md, docs/DEMO.md und backend/README.md („Korrekturen (TASK-119)“).

**Prüfungen:** Lokal geprüft: `GitApiTest` (31), `GitCacheTest`, `GitAddressTest`, `GitContractTest`, `python3 -m unittest discover -s tests`, `validate_repository.py`, `task_board.py --check`, `git diff --check`; Frontend unverändert. CI des Ergebnis PR #327 grün: Repository (50 Python Tests), Backend mit 677 Tests, Frontend mit 102 Unit Tests und 310 Browsertests, Imagecheck, GitLab 16 ([43764879102](https://github.com/1uedev/task-manager/actions/runs/43764879102)); ein Lauf mit erzwungenem Fehler ([43764877284](https://github.com/1uedev/task-manager/actions/runs/43764877284)) scheitert wie vorgesehen an Schritt 4 mit `forced.failure`, der Beleg wurde geprüft und hochgeladen.

**Review:** Codex Nachprüfung ([Bericht](docs/REVIEW_TASK-119_PR-327.md)): „nachbessern“ mit F1 bis F3 und H1, behoben mit TASK-120.

**Abnahme:** Holger, 2026-11-17, auf der Entscheidungskarte „Nimmst du A15 Git mit TASK-111 bis TASK-124 ab?“ mit „Abnehmen, TASK-113 erst später“, zusammen mit TASK-111, TASK-112 und TASK-114 bis TASK-124; TASK-113 bleibt bis zur Registrierung der Anwendungen bei GitHub.com und GitLab.com (Kriterium 2) in TODO.md; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #326 (83fd0ee), Ergebnis #327 (6acd330), Prüfbericht in #328 (a120650); verknüpft mit TASK-118, TASK-120 und DEC-149.

## TASK-118 Befunde F1 bis F5 und Hinweise H1 und H2 der Codex Nachprüfung von TASK-117 beheben

**Bezug:** REQ-GIT-001, REQ-GIT-002, REQ-GIT-003, REQ-SEC-001; DEC-144 bis DEC-148; docs/REVIEW_TASK-117_PR-323.md; docs/GIT_MIGRATION.md. **Verantwortlich:** claude-20261115-gitfix-04. **Abgeschlossen:** 2026-11-17.

**Abnahmekriterien:** (1) F1 bis F5 und H1, H2 sind behoben, mit Regressionstests für einen abgeschlossenen und einen gehaltenen Abruf bei Neuverbindung und Erneuerung, für den Öffnungsfehler, für doppelte Schlüssel und für beide Startreihenfolgen von Demo SQL und Instanzänderung. (2) Backend, Frontend, Browsertests, GitLab Lauf (auch mit erzwungenem Fehler) und Imagecheck sind grün. (3) Dokumentation und DEC-148 entsprechen den Regeln.

**Umfang:** Behebung der Befunde F1 bis F5 und der Hinweise H1 und H2 aus docs/REVIEW_TASK-117_PR-323.md im Git Modul, im GitLab Lauf, im Demo SQL und in der Dokumentation. Nicht Teil: weitere Git Funktionen, Registrierung bei GitHub.com und GitLab.com (Abnahmekriterium 2 von TASK-113).

**Fachliche Regeln** (Vorschlag mit der Wahl bestätigt):
1. F1: Jeder Eintrag einer Verknüpfungsliste, der Auswahl freigegebener Repositories und der Freigabeliste behält bis zur Ausgabe die Generation, mit der er gelesen wurde. Unmittelbar vor der Ausgabe prüft die Anwendung alle Generationen gemeinsam; ein Eintrag einer nicht mehr gültigen Generation wird zum Platzhalter oder fällt aus der Auswahl.
2. F2: Trifft eine verspätete Ablehnung auf einen neueren Tokenstand derselben Verbindung, endet ein Fehler beim Öffnen dieses Tokens ohne Schreibzugriff; markiert wird nur ein Stand, mit dem der Abruf tatsächlich begonnen hat.
3. F3: Die Prüfung vor dem Upload lehnt doppelte JSON Schlüssel auf jeder Ebene ab und verwendet den einmal streng decodierten Wert für Schema und Geheimnissuche.
4. F4: `git-examples.sql` prüft auch die beim Seed erreichte Version der Beispielanforderung, sodass eine Bearbeitung innerhalb derselben Revision zum Abbruch ohne Änderung führt.
5. F5: Das Demo SQL nimmt zuerst eine eigene Sperre für parallele Läufe und sperrt die übrigen Tabellen in der Reihenfolge der normalen Schreibwege, sodass Demo SQL und Instanzänderung in beiden Startreihenfolgen terminieren.
6. H1: Tests belegen das wartende Trennen während einer aufgehaltenen Freigabe nach `holdCurrent` sowie den erfolgreichen Refresh durch einen zweiten Abruf mit Wiederverwendung des neuen Tokens durch den ersten und genau einem Refresh.
7. H2: Die Betriebsanleitung trennt die Suche nach den sieben bekannten Umgebungswerten von den Belegen des OAuth Ablaufs.

**Ergebnis:** F1 `ConnectionService.keepCurrent` prüft die Verbindungen aller Einträge einer Antwort gemeinsam unmittelbar vor der Ausgabe; `LinkService.list`, `LinkService.choices` und `ReleaseService.list` führen je Eintrag die Generation des Lesens mit, veraltete Einträge werden zum Platzhalter `git.unavailable` oder fallen aus der Auswahl, ein von einem parallelen Abruf erneuertes Token derselben Verbindung behält den Eintrag (Test `aFinishedReadOfAReplacedConnectionIsNotPartOfTheAnswer` für Verknüpfungen, Auswahl und Freigabeliste; scheitert gegen TASK-117). F2 der Zweig für einen neueren Tokenstand endet bei einem Öffnungsfehler ohne Schreibzugriff (Test `aLateRefusalNeverMarksANewerTokenItCannotOpen`; scheitert gegen TASK-117). F3 `redact.py` decodiert einmal streng, lehnt doppelte Schlüssel, NaN und Infinity ab und prüft Form und Geheimnisse an diesem Wert; Negativtests über `--check`. F4 `git-examples.sql` prüft die Version 4 der Beispielanforderung; ein Speichern innerhalb der Revision 2 bricht ohne Änderung ab (gegen eine Kopie des echten Demobestands geprüft). F5 eigene Sperre `pg_advisory_xact_lock` vor allen Tabellensperren, Audit zuletzt; mit zwei Sitzungen geprüft: alte Reihenfolge verklemmt sich mit einer Instanzänderung, neue endet in beiden Startreihenfolgen (Änderung zuerst: Skript bricht an der geänderten Instanz ab; Skript zuerst: Änderung wartet und gelingt), zwei Läufe ergeben einen Erfolg. H1 Tests `aTokenRenewedByAParallelReadIsUsedOnceRenewed` (genau eine Erneuerung, erneuertes Token im wartenden Abruf) und die aufgehaltene Freigabe nach `holdCurrent` mit wartendem Trennen in `disconnectingAndWritingALinkOrReleaseWaitForEachOther`. H2 docs/GIT_MIGRATION.md trennt die Suche nach den sieben Umgebungswerten von den Belegen des OAuth Ablaufs.

**Prüfungen:** Lokal: Git Backend Tests (29 API, Cache, Adresse, Vertrag) und Python Tests grün; GitLab Lauf und Imagecheck nur in CI. CI des Ergebnis PR #325 grün: Repository (50 Python Tests), Backend mit 675 Tests (darunter `GitApiTest` 29), Frontend mit 102 Unit Tests und 310 Browsertests, Imagecheck, GitLab 16 ([43719610745](https://github.com/1uedev/task-manager/actions/runs/43719610745)); ein Lauf mit erzwungenem Fehler ([43719608370](https://github.com/1uedev/task-manager/actions/runs/43719608370)) scheitert wie vorgesehen an Schritt 4 mit `forced.failure`, der Beleg wurde geprüft und hochgeladen.

**Review:** Codex Nachprüfung ([Bericht](docs/REVIEW_TASK-118_PR-325.md)): „nachbessern“ mit F1 bis F3 und H1, behoben mit TASK-119.

**Abnahme:** Holger, 2026-11-17, auf der Entscheidungskarte „Nimmst du A15 Git mit TASK-111 bis TASK-124 ab?“ mit „Abnehmen, TASK-113 erst später“, zusammen mit TASK-111, TASK-112 und TASK-114 bis TASK-124; TASK-113 bleibt bis zur Registrierung der Anwendungen bei GitHub.com und GitLab.com (Kriterium 2) in TODO.md; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung mit Prüfbericht zu TASK-117 #324 (ca41a5a), Ergebnis #325 (5808f2f), Prüfbericht in #326 (83fd0ee); verknüpft mit TASK-117, TASK-119 und DEC-148.

## TASK-117 Befunde F1 bis F4 und Hinweise H1 und H2 der Codex Nachprüfung von TASK-116 beheben

**Bezug:** REQ-GIT-001, REQ-GIT-002, REQ-GIT-003, REQ-SEC-001; DEC-144 bis DEC-147; docs/REVIEW_TASK-116_PR-322.md; docs/GIT_MIGRATION.md. **Verantwortlich:** claude-20261114-gitfix-03. **Abgeschlossen:** 2026-11-17.

**Abnahmekriterien:** (1) F1 bis F4 und H1, H2 sind behoben, mit Regressionstests für eine blockierte alte 401 bei gelingender und abgelehnter Erneuerung (Token, Zustand, Zahl der Erneuerungen) und für beide Reihenfolgen von Trennen und Schreiben. (2) Backend, Frontend, Browsertests, GitLab Lauf (auch mit erzwungenem Fehler) und Imagecheck sind grün. (3) Dokumentation und DEC-147 entsprechen den Regeln.

**Umfang:** Behebung der Befunde F1 bis F4 und der Hinweise H1 und H2 aus docs/REVIEW_TASK-116_PR-322.md im Git Modul, im GitLab Lauf, im Demo SQL und in der Dokumentation. Nicht Teil: weitere Git Funktionen, Registrierung bei GitHub.com und GitLab.com (Abnahmekriterium 2 von TASK-113).

**Fachliche Regeln** (Vorschlag mit der Wahl bestätigt):
1. F1: Die Generation enthält auch den Stand des Tokens. Ein Abruf erneuert ein Token nur, wenn die gesperrte Verbindungszeile noch genau den Stand hat, mit dem er begonnen hat; sonst endet er ohne Erneuerung, ohne Zustandsänderung und ohne Ausgabe. Eine Erneuerung durch den Abruf selbst gibt ihren neuen Stand zurück; Zwischenspeicher, Repository Nachweis, Ausgabe und die Markierung „erneuern“ hängen am tatsächlich verwendeten Stand.
2. F2: Verknüpfen und Freigeben sperren die geprüfte Verbindungszeile in der schreibenden Transaktion bis zum Commit und vergleichen ihren Stand; Trennen, neues Verbinden und Erneuern warten darauf. Ist das Trennen zuerst festgeschrieben, antworten beide mit 409 `git.provider_changed` ohne Verknüpfung, Freigabe, Historie oder Audit.
3. F3: Die Prüfung vor dem Upload erlaubt genau die Schritttexte und Fehlercodes des Laufs, Diagnosen nur für die Dienste des Laufs mit ihren Zustandswerten, und sucht Geheimnisse auch im decodierten JSON.
4. F4: `git-examples.sql` prüft auch Mitgliedschaften und Git Feldregeln der Demogruppen sowie die aktuelle Revision der gewählten Anforderung und hält die geprüften Stände bis zum Schreiben stabil; sonst bricht es ohne Änderung ab.
5. H1: Die Betriebsanleitung beschreibt die Felder der Diagnose und den Umfang des erzwungenen Fehlers genau.
6. H2: Ein Test mit gesteuerter Uhr zeigt nach Ablauf der 60 Sekunden beim normalen Abruf die Platzhalter für entzogenen Commit und Änderung bei weiter aktiver Verbindung.

**Ergebnis:** F1 `ConnectionService.generation` enthält den Stand des Tokens (Hash der verschlüsselten Form); `renew` vergleicht unter der Zeilensperre den erwarteten Stand, bevor das Erneuerungstoken gelesen oder der Zustand geändert wird, verwendet ein inzwischen erneuertes Token derselben Verbindung ohne Erneuerung und gibt nach eigener Erneuerung die neue Generation zurück; Test `aRunningReadOfAFormerConnectionShowsAndChangesNothing` mit gelingender und abgelehnter Erneuerung (Zahl der Erneuerungen, gespeichertes Token, Zustand). F2 `ConnectionService.holdCurrent` sperrt die geprüfte Verbindungszeile in Verknüpfen und Freigeben bis zum Commit; Test `disconnectingAndWritingALinkOrReleaseWaitForEachOther` mit beiden Reihenfolgen über gehaltene Sperren und `pg_blocking_pids`. Beide neuen Tests scheitern gegen den Code von TASK-116. F3 `tools/git/evidence.json` mit Schritten, Texten, Codes und Diensten, aus der `gitlab_check.py` schreibt und gegen die `redact.py --check` prüft, Geheimnissuche auch in decodierten JSON Zeichenketten; `tests/test_gitlab_evidence.py` mit unbekanntem Code, freiem Detail, Unicode Escape und fremdem Dienst. F4 `tools/demo/git-examples.sql` prüft Mitgliedschaften der Demogruppen, alle Regeln des Felds `git` und den aktuellen Stand von ANF-1 und hält die gelesenen Tabellen bis zum Commit gesperrt; gegen einen echten Demobestand geprüft (gültiger Lauf, sechs veränderte Bestände brechen ohne Änderung ab, zwei gleichzeitige Läufe ergeben einen Erfolg, ein gleichzeitiges Ändern der Mitgliedschaften wartet). H1 docs/GIT_MIGRATION.md beschreibt Felder der Belege und den Umfang des Fehlerlaufs. H2 der Objekttest stellt die Uhr der Anwendung um 61 Sekunden vor.

**Prüfungen:** CI des Ergebnis PR #323 grün: Repository (50 Python Tests), Backend mit 672 Tests (darunter `GitApiTest` 26), Frontend mit 102 Unit Tests und 310 Browsertests, Imagecheck, GitLab 16 ([43710039883](https://github.com/1uedev/task-manager/actions/runs/43710039883)). Der erste GitLab Lauf ([43709256742](https://github.com/1uedev/task-manager/actions/runs/43709256742)) fand einen Fehler: Ein paralleler Abruf derselben Person verglich nach der Ablehnung mit einer Zeile im Zustand „erneuern“ ohne Token und zeigte `git.unavailable` statt `git.connection_renew`; behoben in 35d7e52 mit Regressionstest. Ein Lauf mit erzwungenem Fehler auf dem Vorgänger 85a0473 ([43709261424](https://github.com/1uedev/task-manager/actions/runs/43709261424)) scheitert wie vorgesehen an Schritt 4 mit `forced.failure`; bis 35d7e52 änderten sich nur ConnectionService, GitApiTest und backend/README.md.

**Review:** Codex Nachprüfung ([Bericht](docs/REVIEW_TASK-117_PR-323.md)): „nachbessern“ mit F1 bis F5 und H1, H2, behoben mit TASK-118.

**Abnahme:** Holger, 2026-11-17, auf der Entscheidungskarte „Nimmst du A15 Git mit TASK-111 bis TASK-124 ab?“ mit „Abnehmen, TASK-113 erst später“, zusammen mit TASK-111, TASK-112 und TASK-114 bis TASK-124; TASK-113 bleibt bis zur Registrierung der Anwendungen bei GitHub.com und GitLab.com (Kriterium 2) in TODO.md; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung in #322 (6adb987), Ergebnis #323 (65acfe7), Prüfbericht in #324 (ca41a5a); verknüpft mit TASK-116, TASK-118 und DEC-147.

## TASK-116 Befunde F1 bis F6 und Hinweise H1 bis H3 der Codex Nachprüfung von TASK-114 und TASK-115 beheben

**Bezug:** REQ-GIT-001, REQ-GIT-002, REQ-GIT-003, REQ-SEC-001; DEC-144, DEC-145, DEC-146; docs/REVIEW_TASK-114-115_PR-320.md; docs/GIT_MIGRATION.md. **Verantwortlich:** claude-20261114-gitfix-02. **Abgeschlossen:** 2026-11-17.

**Abnahmekriterien:** (1) F1 bis F6 und H1 bis H3 sind behoben, mit Regressionstests für F1 und F2 bei blockierter Anbieterantwort. (2) Backend, Frontend, Browsertests, GitLab Lauf (auch mit erzwungenem Fehler) und Imagecheck sind grün. (3) Dokumentation und DEC-146 entsprechen den Regeln.

**Umfang:** Behebung der Befunde F1 bis F6 und der Hinweise H1 bis H3 aus docs/REVIEW_TASK-114-115_PR-320.md im Git Modul, im Browser Testersatz, im GitLab Lauf, im Demo SQL, im Workflow und in der Dokumentation. Nicht Teil: weitere Git Funktionen, Registrierung bei GitHub.com und GitLab.com (Abnahmekriterium 2 von TASK-113).

**Fachliche Regeln** (Vorschlag mit der Wahl bestätigt):
1. F1: Die Generation einer Verbindung stammt aus genau der Verbindungszeile, deren Token ein Abruf verwendet. Der Repository Nachweis innerhalb einer Anfrage gilt nur für dieselbe Generation. Vor dem Schreiben in den Zwischenspeicher, vor der Ausgabe und vor dem Wechsel auf „erneuern“ wird geprüft, ob die Generation noch gilt; sonst liefert der Abruf nichts und verändert die neue Verbindung nicht.
2. F2: Freigabe und Verknüpfung vergleichen in der abschließenden Transaktion den Stand der Instanz, mit dem der Anbieter befragt wurde, mit dem gesperrten Stand (Version der Instanz); bei Abweichung 409 `git.provider_changed` ohne Änderung in der Datenbank.
3. F3: Die Betriebsanleitung trennt den sofort wirksamen Entzug des Repositoryzugriffs vom Entzug eines einzelnen Objekts, der spätestens nach Ablauf des Zwischenspeichers (60 Sekunden) wirkt; ein Test zeigt den Wechsel der Objektantwort auf 403 und 404.
4. F4: Der GitLab Lauf gibt nur bekannte Fehlercodes und eng geprüfte Ergebnisfelder aus; die hochgeladenen Diagnosen entstehen aus festen Feldern (Containerzustand, HTTP Status, Schritt) statt aus Rohprotokollen; die Prüfung vor dem Hochladen erkennt auch JSON Felder, Cookies und kodierte Werte.
5. F5: `git-examples.sql` bindet die Beispiele an den Demobestand (Ersteller der Projekte, des Tickets und der Anforderung, Demogruppen und unveränderter Stand der Instanzen) und bricht sonst ohne Änderung ab.
6. F6: Der Lauf legt auch unter einem vorgegebenen Basisordner ein eigenes Unterverzeichnis atomar an; der Workflow lädt nur aus dem Ordner hoch, den der geprüfte Lauf ausdrücklich freigibt.
7. H1 bis H3: Server und Testersatz laufen über dieselben Adressvektoren einschließlich verschachtelter Instanzen, Grenzwerten und Wechsel der Client ID; der Lauf prüft Zielorigin und Fragment der Rückleitung und die Löseschlüssel bis zum Widerruf; der Vertrag nennt die Antwort auf syntaktisch falsche Eingaben, und der Sperrtest ordnet die wartenden Sitzungen über `pg_blocking_pids` zu.

**Ergebnis:** F1 `ConnectionService` liest Token und Generation aus derselben Zeile, `callWith` prüft sie nach dem Abruf, `GitCache.read` speichert und liefert nur bei gültiger Generation, `renewLater` markiert nur dieselbe Generation; Tests `aRunningReadOfAFormerConnectionShowsAndChangesNothing` und `anAnswerWhoseGenerationEndedDuringTheCallIsNeitherKeptNorHandedOn` mit gehaltener Anbieterantwort. F2 Freigabe und Verknüpfung vergleichen Version der Instanz und Generation in der schreibenden Transaktion (Test `aReleaseOrLinkReadWithAFormerStateOfTheInstanceIsRefused`). F3 Test `anObjectRefusedBelowAReadableRepositoryEndsWithTheCache` (403 und 404), docs/GIT_MIGRATION.md trennt Repository und Objektentzug. F4 und F6 `tools/git/redact.py` mit Diagnosen aus `docker compose ps` und strenger Prüfung von gitlab-run.json, bekannte Codes in `gitlab_check.py`, laufeigener Ordner per `mktemp -d` und Upload nur aus `steps.check.outputs.evidence`; `tests/test_gitlab_evidence.py`. F5 `tools/demo/git-examples.sql` gegen einen echten Demobestand geprüft (gültiger Lauf, sechs veränderte Bestände brechen ab, zwei gleichzeitige Läufe ergeben einen Erfolg). H1 `contracts/cases/git-addresses.json` mit `GitAddressTest` und Browsertest, Testersatz beendet Verbindungen bei neuer Adresse oder Client ID. H2 exakte Rückleitung und Löseschlüssel bis zum Widerruf im GitLab Lauf. H3 Vertrag nennt 400 `request.invalid` und 404 `git.link_not_found` vor der Leseprüfung, Sperrtest über `pg_blocking_pids`.

**Prüfungen:** Lokal: Backend, Frontend und alle Browsertests grün; GitLab Lauf und Imagecheck nur in CI. CI des Ergebnis PR #322 grün: Repository, Backend, Frontend mit Browsertests, Imagecheck, GitLab 16 ([43633921087](https://github.com/1uedev/task-manager/actions/runs/43633921087), nach den letzten Commits [43643792471](https://github.com/1uedev/task-manager/actions/runs/43643792471)); ein Lauf mit erzwungenem Fehler ([43633927264](https://github.com/1uedev/task-manager/actions/runs/43633927264)) scheitert wie vorgesehen an Schritt 4 mit `forced.failure`, das Artefakt enthält nur die geprüften Belege. Die Codex Nachprüfung führte die Git Backend Tests (29) und die Browsertests der Git Seiten selbst aus.

**Review:** Codex Nachprüfung ([Bericht](docs/REVIEW_TASK-116_PR-322.md)): „nachbessern“ mit F1 bis F4 und H1, H2, behoben mit TASK-117.

**Abnahme:** Holger, 2026-11-17, auf der Entscheidungskarte „Nimmst du A15 Git mit TASK-111 bis TASK-124 ab?“ mit „Abnehmen, TASK-113 erst später“, zusammen mit TASK-111, TASK-112 und TASK-114 bis TASK-124; TASK-113 bleibt bis zur Registrierung der Anwendungen bei GitHub.com und GitLab.com (Kriterium 2) in TODO.md; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung mit Prüfbericht zu TASK-114 und TASK-115 #321 (02be07a), Ergebnis mit Prüfbericht zu TASK-116 und Reservierung von TASK-117 #322 (6adb987); verknüpft mit TASK-114, TASK-115, TASK-117 und DEC-146.

## TASK-115 Befunde F1 bis F6 und Hinweise H1 bis H3 der Codex Prüfung von TASK-113 beheben

**Bezug:** REQ-GIT-001, REQ-GIT-002, REQ-GIT-003, REQ-SEC-001; DEC-143, DEC-145; docs/REVIEW_TASK-113_PR-318.md; docs/GIT_MIGRATION.md, docs/DEMO.md. **Verantwortlich:** claude-20261114-gitfix-01. **Abgeschlossen:** 2026-11-17.

**Abnahmekriterien:** (1) F1 bis F6 und H1 bis H3 sind behoben; der GitLab Lauf und der Imagecheck sind grün. (2) Ein Lauf mit erzwungenem Fehler zeigt keine Geheimnisse in Ausgabe und Artefakt. (3) Dokumentation und DEC-143 entsprechen den Regeln 4 und 6.

**Umfang:** Behebung der Befunde F1 bis F6 und der Hinweise H1 bis H3 aus docs/REVIEW_TASK-113_PR-318.md in Lauf, Werkzeugen, Demodaten, Workflow und Dokumentation. Nicht Teil: Änderungen am Backend außerhalb von TASK-114, Registrierung bei GitHub.com und GitLab.com (Abnahmekriterium 2 von TASK-113).

**Fachliche Regeln** (Vorschlag mit der Wahl bestätigt):
1. F1 und H1: Der GitLab Lauf prüft vor und nach dem Tokenentzug dieselben Link IDs, Arten und Anzahlen an Ticket und Anforderung, das vollständige Rückleitungsziel mit Challenge, exakte Linkanzahlen und unveränderte Ticketversion und Anforderungsrevision beim Zusammenführen.
2. F2: Fehlermeldungen des Laufs nennen nur Schritt, HTTP Status und Fehlercode; Zugangsdaten gehen nicht über die Argumentliste; der Workflow lädt nur Ergebnisdatei und geprüfte Diagnosen hoch.
3. F3: Compose Projekt und Ergebnisordner sind je Lauf eindeutig, das Aufräumen greift ab dem ersten temporären Ordner und ein fehlgeschlagener Abbau wird gemeldet.
4. F4: `git-examples.sql` prüft Anbieterart, Unternehmen, Demoakteur und Freigabegrenze und schreibt die Auditereignisse der Freigaben wie die API.
5. F5: `demo verify` prüft beide Instanzen, WEB-1 und ANF-1 mit Anzahl, Arten, leeren Git Daten und Historie sowie Carla und eine Person ohne Git Feldrecht.
6. F6 und H3: Die Betriebsanleitung trennt Tokenablauf, Widerruf, Verlust des Zugriffs und vorübergehende Fehler, beschreibt den Serverwechsel als neue Instanz und nennt genau die abgedeckten Prüffälle; die Vorführung nennt den Schlüssel vor dem Verbinden und den aktuellen Weg bei GitLab.com.
7. H2: Der Workflow „GitLab 16“ startet auch bei Änderungen am Git Vertrag, an V0064 und V0065 und an der Sitzungslogik.

**Ergebnis:** `tools/git/gitlab_check.py` (nummerierte Schritte, Fehler nur mit Schritt, Status und festem Code, vollständige Anmeldeadresse mit Rückleitung, Zustand und Challenge, genau drei Verknüpfungen am Ticket, beide Historien, Version, Revision und Status beim Zusammenführen, Tokenentzug an denselben Löseschlüsseln, Arten und Anzahlen von Ticket und Anforderung, `GITLAB_CHECK_FAIL_AT`), `tools/git/gitlab-check.sh` (Compose Projekt und Ergebnisordner je Lauf, Aufräumen ab dem ersten temporären Ordner, gemeldeter Abbaufehler, Zugangsdaten über die Standardeingabe), neues `tools/git/redact.py` mit `tests/test_gitlab_evidence.py`, Workflow `.github/workflows/gitlab.yml` (nur `gitlab-run.json` und `diagnostics.txt`, Eingabe `fail_at`, weitere Pfade), `tools/demo/git-examples.sql` (Demobestand, Grenze 50, Audit, Historie mit Art), `tools/demo/demo.py` (`demo verify` für beide Instanzen über die Verwaltung, WEB-1 und ANF-1, Historien, Carla, David mit der neuen Gruppe „Anforderungen lesen“), docs/GIT_MIGRATION.md, docs/DEMO.md und DEC-143. Das SQL ist lokal gegen PostgreSQL 16 mit synthetischem Bestand geprüft: Einspielung, zweiter Lauf, 50 vorhandene Freigaben, geänderte Instanz, anderes Projekt und fehlende ANF-1 brechen ohne Änderung ab. Grenze: Abnahmekriterium 2 von TASK-113 (Registrierung bei GitHub.com und GitLab.com) bleibt Holgers Schritt.

**Prüfungen:** CI des Ergebnis PR #320 grün: Repository (46 Python Tests), Backend, Frontend mit 308 Browsertests, Imagecheck, GitLab 16 mit GitLab CE 16.11.10 ([43620801012](https://github.com/1uedev/task-manager/actions/runs/43620801012)). Lauf mit erzwungenem Fehler `fail_at=4` ([43620805731](https://github.com/1uedev/task-manager/actions/runs/43620805731)): scheitert wie vorgesehen an Schritt 4 mit `forced.failure`; die Codex Nachprüfung lud das Artefakt, es enthält genau `gitlab-run.json` und `diagnostics.txt`, und die Suche nach Kennwort-, PAT-, OAuth- und Schlüsselformaten ergab in Ausgabe und Artefakt keine Treffer. Demo SQL lokal gegen PostgreSQL 16 mit synthetischem Bestand geprüft.

**Review:** Codex Nachprüfung zusammen mit TASK-114 ([Bericht](docs/REVIEW_TASK-114-115_PR-320.md)): „nachbessern“ mit F1 bis F6 und H1 bis H3, behoben mit TASK-116.

**Abnahme:** Holger, 2026-11-17, auf der Entscheidungskarte „Nimmst du A15 Git mit TASK-111 bis TASK-124 ab?“ mit „Abnehmen, TASK-113 erst später“, zusammen mit TASK-111, TASK-112 und TASK-114 bis TASK-124; TASK-113 bleibt bis zur Registrierung der Anwendungen bei GitHub.com und GitLab.com (Kriterium 2) in TODO.md; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Abnahmekriterium 2 von TASK-113 (Registrierung bei GitHub.com und GitLab.com) bleibt mit TASK-113 in TODO.md.

**Referenz:** Reservierung mit Prüfbericht zu TASK-113 #319 (7c7fec7), Ergebnis zusammen mit TASK-114 #320 (34acdb9), Prüfbericht in #321 (02be07a); verknüpft mit TASK-113, TASK-116, DEC-143 und DEC-145.

## TASK-114 Befunde F1 bis F9 und Hinweis H3 der Codex Prüfung von TASK-112 beheben

**Bezug:** REQ-GIT-001, REQ-GIT-002, REQ-GIT-003, REQ-SEC-001; DEC-036, DEC-142, DEC-144; docs/REVIEW_TASK-112_PR-317.md; docs/GIT_MIGRATION.md (Prüffälle G02 und G03). **Verantwortlich:** claude-20261114-gitfix-01. **Abgeschlossen:** 2026-11-17.

**Abnahmekriterien:** (1) F1 bis F9 sind behoben und je mit einem Regressionstest belegt, G02 und G03 auch am normalen Abruf. (2) Vertrag `contracts/git.openapi.yaml`, Oberfläche und README entsprechen den Regeln 4 bis 6. (3) Der Testersatz entspricht Regel 9; Backend, Frontend und Browsertests sind grün.

**Umfang:** Behebung der Befunde F1 bis F9 und des Hinweises H3 aus docs/REVIEW_TASK-112_PR-317.md mit Vertrag, Oberfläche und Tests. Nicht Teil: Hinweise H1, H2, H4 und H5 (später), weitere Git Funktionen.

**Fachliche Regeln** (Vorschlag mit der Wahl bestätigt):
1. F1: Positive Daten aus dem Cache erscheinen nur, wenn der aktuelle Zugriff der Person auf das Repository mit ihrer eigenen Verbindung nachgewiesen ist; ein normaler Abruf von Liste und Auswahl zeigt einen Rechteentzug beim Anbieter sofort.
2. F2: Cacheeinträge sind an eine Generation der Verbindung und an den Stand der Instanz gebunden; eine nachlaufende Antwort einer alten Verbindung wird nicht mehr gespeichert und nicht ausgegeben.
3. F3 und F7: Eine eingefügte Adresse wird je Instanz mit ihrer eigenen Auslegung zur Repository Kennung aufgelöst, dann wird die konkrete Projektfreigabe geprüft und erst danach das Objekt abgefragt; ein nicht freigegebenes Repository verrät nichts über das angefragte Objekt.
4. F4: Die Adresse einer Instanz mit Freigaben oder Verknüpfungen kann nicht mehr geändert werden; für einen neuen Server wird eine neue Instanz angelegt, alte Verknüpfungen bleiben als „nicht verfügbar“ erhalten. Vor dem Speichern wird der für den Abruf genutzte Stand der Instanz mit dem gesperrten verglichen.
5. F5: Alle Git Wege an Anforderungen und Tickets verlangen zuerst das Leserecht am Objekt (`requirement.read` beziehungsweise das Lesen des Tickets) und antworten sonst 404; Schreiben verlangt zusätzlich das Bearbeitungsrecht und die Schreibregel für `git`.
6. F6: Die Auswahl zeigt nur Repositories, die die Person lesen kann. Ein nicht verfügbarer Eintrag zeigt nur die Art und für Schreibberechtigte einen undurchsichtigen Löseschlüssel, ohne Link ID, Instanz, Zeit und Urheber. Die Historie nennt nur die Art ohne Link ID.
7. F8: Ein 403 von GitHub mit `Retry-After` oder dem Merkmal des sekundären Limits gilt als `git.rate_limited` und wird nicht gespeichert.
8. F9: Die Anlage sperrt die konkrete Freigabezeile bis zum Commit; Rücknahme und Anlage sind in beiden Reihenfolgen getestet.
9. H3: Der Testersatz der Browsertests antwortet bei Adressauswahl, Verbindungszustand `renew` und Ratenlimit wie der Server.

**Ergebnis:** Backend (`ConnectionService`, `GitCache`, `GitHttp`, `GitStore`, `LinkService`, `ProviderService`, `ReleaseService`, `GitLinkController`), Migration V0066, Vertrag `contracts/git.openapi.yaml` (Pfad `{key}`, `key` statt `id`, Auswahl ohne `available`, Codes `git.provider_in_use` und `git.provider_changed`) sowie die Historientexte in `tickets.openapi.yaml` und `requirements.openapi.yaml`, Oberfläche `GitLinks.tsx`, Testersatz `frontend/tests/browser/backend.mjs`, README Abschnitt „Korrekturen (TASK-114)“. Regressionstests: `GitApiTest` (unter anderem `aNewConnectionNeverSeesWhatTheFormerOneKept`, `theReleaseIsCheckedBeforeTheObjectIsFetched`, `overlappingInstancesKeepTheirOwnReading`, `anInstanceInUseKeepsItsAddress`, `everyGitRouteNeedsTheReadActionFirst`, `theChoiceHoldsOnlyReadableRepositories`, `theSecondaryRateLimitOfGitHubIsARateLimitAndNotKept`, `aWithdrawalAndALinkWaitForEachOther` in beiden Reihenfolgen, G03 am normalen Abruf in `withoutAccessOnlyTheKindIsShownAndAWithdrawnAccessEndsAtTheNextRead`), `GitCacheTest`, `GitHistoryMigrationTest` und der Browsertest „the address, the choice and the removal key follow the server“. Präzisierungen: der Löseschlüssel ist ein HMAC über Person und Verknüpfung mit einem Schlüssel je Serverprozess, also nach einem Neustart neu; jede Verknüpfung zählt in der Liste als ein Eintrag, auch ein Platzhalter; die Auswahl lässt nicht lesbare Repositories ganz weg; F5 gilt auch für Tickets (`ticket.read` vor jedem Git Weg). Grenzen: H1, H2, H4 und H5 bleiben für später.

**Prüfungen:** CI des Ergebnis PR #320 grün: Repository (46 Python Tests), Backend, Frontend mit 102 Unit Tests und 308 Browsertests, Imagecheck, GitLab 16 ([43620801012](https://github.com/1uedev/task-manager/actions/runs/43620801012)). Die Codex Nachprüfung führte `GitApiTest`, `GitCacheTest`, `GitHistoryMigrationTest` und `GitContractTest` (25 Tests) selbst aus und prüfte V0066 an einem isolierten Bestand.

**Review:** Codex Nachprüfung zusammen mit TASK-115 ([Bericht](docs/REVIEW_TASK-114-115_PR-320.md)): „nachbessern“ mit F1 bis F6 und H1 bis H3, behoben mit TASK-116.

**Abnahme:** Holger, 2026-11-17, auf der Entscheidungskarte „Nimmst du A15 Git mit TASK-111 bis TASK-124 ab?“ mit „Abnehmen, TASK-113 erst später“, zusammen mit TASK-111, TASK-112 und TASK-114 bis TASK-124; TASK-113 bleibt bis zur Registrierung der Anwendungen bei GitHub.com und GitLab.com (Kriterium 2) in TODO.md; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Hinweise H1, H2, H4 und H5 der Codex Prüfung von TASK-112 bleiben für später: vollständiger Abbruch der Abrufe nach den 20 Sekunden einer Liste, die Grenze des Zwischenspeichers unter Parallelität, genauere Angaben zu Adressen und Darstellung, die Abdeckung von G08 und des Fokus nach der Anlage durch Tests.

**Referenz:** Reservierung in #318 (2c3b45e), Ergebnis zusammen mit TASK-115 #320 (34acdb9), Prüfbericht in #321 (02be07a); verknüpft mit TASK-112, TASK-116 und DEC-144.

## TASK-112 Git Verknüpfung und Anzeige an Tickets und Anforderungen (A15 Teil 2)

**Bezug:** REQ-GIT-001, REQ-GIT-002, REQ-REQ-003, REQ-ACL-004; DEC-036, DEC-142; OPEN-010; ACC-006; docs/GIT_MIGRATION.md (Git-Umfang, Prüffälle G01 bis G04, G06, G08). **Verantwortlich:** claude-20261113-git-01. **Abgeschlossen:** 2026-11-17.

**Abnahmekriterien:** (1) Ein Commit, ein Pull Request und ein Merge Request lassen sich an Ticket und Anforderung verknüpfen; erneute Eingabe erzeugt kein Duplikat (G01). (2) Eine Person ohne Zugriff beim Anbieter sieht nur „Git Objekt nicht verfügbar“, auch in der Historie (G02); nach Entzug liefert der nächste Abruf nichts mehr (G03). (3) Ein zusammengeführter Merge Request zeigt den neuen Zustand, Ticket und Anforderung bleiben unverändert (G04); Ratenlimit und Ausfall lassen die Seite bedienbar (G06). (4) Suche, Export und Portal liefern keine Git Angaben (G08). (5) Migration, Vertrag gegen Routen, Backend Tests, Browser Tests für Ticket und Anforderung.

**Umfang:** Git Verknüpfungen an Tickets und Anforderungen mit den Feldern `git` beider Ressourcentypen, die Live Anzeige mit Aktualisieren, beide Historien, Migration, Vertrag, Oberfläche und Tests. Nicht Teil: Bezug auf Revisionen, automatische Erkennung, Git in Suche, Export, Portal und KI.

**Fachliche Regeln** (von Holger am 13. November 2026 bestätigt):
1. Verknüpft wird über die eingefügte Adresse eines Repositorys, Commits, Pull Requests oder Merge Requests oder über Auswahl von Repository und Nummer beziehungsweise Commit. Der Server erkennt die Instanz, prüft mit dem Token der Person Existenz und Lesbarkeit und speichert nur stabile Kennungen (Instanz, Repository Kennung, Objektart, voller Commit SHA oder Nummer). Dieselbe Verknüpfung entsteht nur einmal.
2. Neues Ticketfeld `git` im Feldrechtemodell und neues Anforderungsfeld `git` nach den Feldregeln des Ressourcentyps `requirement`; bestehende Gruppen erhalten die Regel nicht von selbst. Verknüpfen braucht das Schreibrecht des Felds, eine Verbindung mit Zugriff auf das Objekt und ein freigegebenes Repository; Lösen nur das Schreibrecht.
3. Angaben werden beim Öffnen live mit dem Token der betrachtenden Person geladen, die Fachseite lädt unabhängig. Repository: Name, Pfad, Link. Commit: Kurz SHA, erste Zeile der Nachricht, Autor, Zeitpunkt, Link. Pull/Merge Request: Nummer, Titel, Zustand (offen, Entwurf, zusammengeführt, geschlossen), Autor, Link. „Aktualisieren“ lädt neu.
4. Ohne Verbindung, ohne Zugriff, bei unbekanntem Objekt oder Anbieterfehler erscheint nur „Git Objekt nicht verfügbar“ mit der Objektart, ohne Pfad, Titel, Nachricht, Link oder Nummer und ohne Unterschied zwischen „gibt es nicht“ und „darfst du nicht“. Die Verknüpfung wird nie von selbst gelöscht.
5. Zwischenspeicher nur im Arbeitsspeicher je Person, Instanz und Objekt für 60 Sekunden, nie für eine andere Person; „Aktualisieren“ umgeht ihn, Trennen leert ihn. Angaben aus Git werden nicht in der Datenbank gespeichert.
6. Höchstens 50 Git Verknüpfungen je Ticket und je Anforderung, höchstens 4 gleichzeitige Abrufe je Anfrage, beim Ratenlimit „vorübergehend nicht verfügbar“ ohne Wiederholungsschleife.
7. Anlegen und Lösen erscheinen in Ticket und Anforderungshistorie mit Objektart und interner Kennung, sichtbar mit der Leseregel des Felds `git`; Pfad und Titel nur über die Live Anzeige. Eine Verknüpfung ändert die Version des Tickets oder der Anforderung nicht.
8. Die Verknüpfung einer Anforderung gilt für die Anforderung, nicht für eine Revision. Ein zusammengeführter Merge Request gibt nichts frei und ändert keinen Status.
9. Git Angaben kommen nicht in Suche, CSV Export, Portal, Kundenmails und KI Kontexte; Portalkonten verbinden kein Git Konto.

**Ergebnis:** Ergebnis PR #317. Migration V0065 mit der Tabelle `git_link` (nur Instanz, Repository Kennung, Objektart, voller SHA oder Nummer) und den Ereignissen `git_linked` und `git_unlinked` der Anforderungshistorie; Feld `git` der Ressourcentypen `ticket` und `requirement` im Rechtekatalog; acht Routen in contracts/git.openapi.yaml (jetzt 22), Ergänzungen in tickets, requirements und permissions; Bereich „Git“ am Ticket und an der Anforderung mit Adresse oder Auswahl aus freigegebenen Repositories, „Aktualisieren“ und Lösen; Beschreibung in backend/README.md, Abschnitt Git Anbindung. Zu den Kriterien: 1 `GitApiTest.commitsPullAndMergeRequestsAreLinkedOnceAtTicketAndRequirement` (kurzer und voller SHA ergeben dieselbe Verknüpfung, Version von Ticket und Anforderung unverändert, beide Historien); 2 `withoutAccessOnlyTheKindIsShownAndAWithdrawnAccessEndsAtTheNextRead` (ohne Verbindung und ohne Zugriff nur die Art, Historie nur mit Art und Kennung, nach Entzug liefert „Aktualisieren“ nichts mehr, Lösen ohne Verbindung); 3 `aMergedRequestShowsItsStateAndARateLimitKeepsThePageUsable` (Zustand zusammengeführt, Anforderung bleibt freigegeben, Ratenlimit mit genau einem Abruf je Objekt); 4 `atMostFiftyLinksAndNothingOfGitInSearch` (Grenze 50, höchstens vier gleichzeitige Abrufe, keine Git Angaben in Ticket, Suche und Anforderungssuche; Export und Portal lesen das Feld nicht); 5 `GitContractTest`, `DatabaseFoundationTest`, Browser Tests tests/browser/gitLinks.test.mjs. Präzisierungen in DEC-142: mehrere Instanzen mit derselben Adresse, Gesamtzeit von 20 Sekunden je Anfrage, Gründe der Nichtverfügbarkeit, Zwischenspeicher auch für „nicht verfügbar“.

**Prüfungen:** Lokal volle Backend Suite gegen PostgreSQL 16 mit Java 21 (654 Tests), `npm run verify`, alle Browser Tests (307), Repository Prüfungen; der Lifecycle Check mit Docker nur in CI. CI des Ergebnis PR #317 grün (Repository, Qualifikation, Backend mit Lifecycle Check, Frontend mit Browsertests, Image). Die Codex Prüfung bestätigte 654 Backend Tests mit Java 25 und PostgreSQL 18.6. Die Korrekturen aus TASK-114 bis TASK-124 liefen in deren CI, zuletzt das Backend mit 693 Tests auf PR #336.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-112_PR-317.md)): „nachbessern“ mit F1 bis F9 und H1 bis H5; F1 bis F9 und H3 behoben mit TASK-114 (DEC-144), die Folgeprüfungen führten zu TASK-116 bis TASK-124.

**Abnahme:** Holger, 2026-11-17, auf der Entscheidungskarte „Nimmst du A15 Git mit TASK-111 bis TASK-124 ab?“ mit „Abnehmen, TASK-113 erst später“, zusammen mit TASK-111, TASK-112 und TASK-114 bis TASK-124; TASK-113 bleibt bis zur Registrierung der Anwendungen bei GitHub.com und GitLab.com (Kriterium 2) in TODO.md; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Hinweise H1, H2, H4 und H5 der Prüfung (siehe TASK-114). Der Nachweis gegen GitHub.com und GitLab.com mit registrierten Anwendungen gehört zu Kriterium 2 von TASK-113. Nicht Teil: Bezug auf Revisionen, automatische Erkennung, Git in Suche, Export, Portal, Kundenmails und KI.

**Referenz:** Reservierung #315 (68de28b), Ergebnis #317 (ecbf9b8), Prüfbericht in #318 (2c3b45e); verknüpft mit TASK-111, TASK-113, TASK-114 und DEC-142.

## TASK-111 Git Anbieter, Kontoverbindung und Repository Freigabe (A15 Teil 1)

**Bezug:** REQ-GIT-001, REQ-GIT-002, REQ-GIT-003, REQ-SEC-001; DEC-036, DEC-141; OPEN-010; docs/GIT_MIGRATION.md (Verbindung und Berechtigungen, Aktualisierung, Prüffälle G05 bis G07). **Verantwortlich:** claude-20261113-git-01. **Abgeschlossen:** 2026-11-17.

**Abnahmekriterien:** (1) Mit `git.manage` lassen sich Instanzen anlegen, ändern und entfernen; das Geheimnis erscheint in keiner Antwort und keinem Log. (2) Eine Person verbindet ihr Konto über den OAuth Ablauf gegen einen nachgebauten Anbieter, erneuert es nach Ablauf und trennt es; Deaktivieren des Kontos löscht die Token. (3) Eine Projektverwaltung gibt ein Repository frei, das ihre Verbindung sieht; ein nicht sichtbares wird abgewiesen. (4) Eine nicht eingetragene Adresse, eine Weiterleitung auf einen anderen Rechner und ein ungültiges Zertifikat führen zu keinem Abruf beziehungsweise einem Fehler (G07); ein GitLab unter 16.0 wird abgewiesen. (5) Migration, Vertrag gegen Routen, Backend Tests, Browser Tests für Verwaltung, Kontoverbindung und Freigabe.

**Umfang:** Neues Modul `git` mit Anbieterinstanzen, dem Unternehmensrecht `git.manage`, der Verbindung des eigenen Git Kontos über OAuth, der verschlüsselten Ablage und Erneuerung der Token, der Freigabe von Repositories je Projekt, den Regeln für ausgehende Verbindungen, Migration, Vertrag, Oberfläche und Tests gegen nachgebaute Anbieter. Nicht Teil: Verknüpfungen und Anzeige an Tickets und Anforderungen (TASK-112), Demodaten und Nachweis gegen echte Anbieter (TASK-113), persönliche Zugriffstoken, Dienstkonten, Webhooks, Schreibaktionen in Git, GitHub Enterprise Server.

**Fachliche Regeln** (von Holger am 13. November 2026 bestätigt):
1. Paket A15 verknüpft Repositories (GitLab Projekte), Commits und Pull beziehungsweise Merge Requests mit Tickets und Anforderungen und zeigt sie mit aktuellen Angaben an. Nicht dabei: Schreibaktionen in Git, Klonen, Codebrowser, Diffs, Branchlisten, CI Ergebnisse, Releases, Webhooks, automatische Erkennung von Ticketnummern, Statusänderung durch Git, Git in Suche, Export, Portal, Kundenmails und KI, GitHub Enterprise Server.
2. Die Verwaltung legt Anbieterinstanzen an: Art (GitHub.com, GitLab.com, GitLab eigenes), Name, Basisadresse (bei GitHub.com und GitLab.com fest), Kennung und Geheimnis der registrierten Anwendung, optional ein eigenes CA Zertifikat. Neues Unternehmensrecht `git.manage`. Das Geheimnis wird verschlüsselt wie die Postfachpasswörter gespeichert und nie wieder ausgegeben.
3. Jede Person verbindet ihr eigenes Git Konto über OAuth im Browser: bei GitHub über eine GitHub App mit nur lesenden Rechten und deren Benutzertoken (die App muss in den Organisationen installiert sein, deren private Repositories verknüpft werden), bei GitLab über eine OAuth Anwendung mit `read_api`. Keine persönlichen Zugriffstoken in V1. Die Rückleitungsadresse ist die Adresse der Anwendung.
4. Jede Anzeige und Prüfung läuft mit dem Token der betrachtenden Person; kein Dienstkonto und kein Installationstoken als Rückfall. Ohne Verbindung erscheint „Git Konto verbinden“. Gleiche Mailadresse verbindet nichts automatisch.
5. Token und Erneuerungstoken liegen verschlüsselt je Person und Instanz; abgelaufene werden erneuert, sonst gilt „Verbindung erneuern“. Die Person kann trennen; Deaktivieren des Kontos oder Entfernen der Instanz löscht die Token sofort.
6. Wer `project.manage` hat, gibt im Projekt einzelne Repositories einer Instanz frei (Auswahl aus den Repositories der eigenen Verbindung, gespeichert mit der stabilen Kennung des Anbieters). Verknüpft wird nur in freigegebenen Repositories. Umbenennen ändert nichts, ein Umzug auf eine andere Instanz braucht eine neue Freigabe.
7. Abgerufen wird nur bei eingetragenen Instanzen, nie bei einer Adresse aus einer Eingabe. Weiterleitungen auf andere Rechner werden nicht verfolgt, TLS wird immer geprüft (eigene CA möglich), 5 Sekunden je Abruf. Interne Adressen sind erlaubt, die Verwaltung entscheidet mit dem Eintrag.
8. Unterstützt sind GitHub.com und GitLab.com im aktuellen Stand und eigenes GitLab ab Version 16.0 (REST API v4); ältere Versionen werden beim Anlegen abgewiesen.

**Ergebnis:** Ergebnis PR #316. Modul `git` mit Migration V0064, Vertrag contracts/git.openapi.yaml (14 Routen), Seite „Git“ mit eigenen Verbindungen und Anbieterverwaltung, Projektreiter „Git“ für Freigaben; Beschreibung in backend/README.md, Abschnitt Git Anbindung. Zu den Kriterien: 1 `GitApiTest.administrationKeepsTheSecretWriteOnlyAndChecksVersions` (Geheimnis in keiner Antwort, keinem Audit und keiner Logausgabe); 2 `connectingUsesPkceAStateOnceAndStoresTokensEncrypted`, `anEndingTokenIsRenewedAndARefusedRenewalAsksToReconnect`, `deactivationAndRemovalEndTheTokensAtOnce`; 3 `releasingNeedsARepositoryTheOwnConnectionMayRead`, `everyReadUsesTheTokenOfTheViewer`; 4 Weiterleitung 502 `git.redirect_refused`, `certificatesAreAlwaysCheckedAndAnOwnCaCanBeTrusted`, `aGitlabOfItsOwnNeedsVersion16`, keine Adresse aus Eingaben (Abrufe nur an die Adresse der Instanz, Repository Adresse gebaut); 5 `GitContractTest`, Browser Tests tests/browser/git.test.mjs. Präzisierungen in DEC-141: Regel 8 prüft die Version bei „Prüfen“, wenn das GitLab sie ohne Token nennt, und immer beim Verbinden; Regel 6 erlaubt auch `projects.manage`.

**Prüfungen:** Lokal volle Backend Suite gegen PostgreSQL 16 mit Java 21, `npm run verify`, alle Browser Tests, Repository Prüfungen; der Lifecycle Check mit Docker nur in CI. CI des Ergebnis PR #316 grün (Repository, Qualifikation, Backend mit Lifecycle Check, Frontend mit Browsertests, Image). Die Tests aus TASK-111 liefen danach in jeder CI von TASK-112 bis TASK-124 mit; der Lauf gegen ein echtes GitLab 16 mit eigener CA (TASK-113, Workflow „GitLab 16“) prüft Prüfen, eigene CA und Verbinden gegen einen echten Server.

**Review:** Keine eigene Codex Prüfung von PR #316. Die Codex Prüfung von TASK-112 ([Bericht](docs/REVIEW_TASK-112_PR-317.md)) prüfte den Stand mit dem Modul aus TASK-111 und fand dort unter anderem F4 (Adresse einer Instanz mit Freigaben oder Verknüpfungen), behoben mit TASK-114; die Folgeprüfungen bis TASK-124 deckten Verbindung, Erneuerung und Freigabe weiter ab.

**Abnahme:** Holger, 2026-11-17, auf der Entscheidungskarte „Nimmst du A15 Git mit TASK-111 bis TASK-124 ab?“ mit „Abnehmen, TASK-113 erst später“, zusammen mit TASK-111, TASK-112 und TASK-114 bis TASK-124; TASK-113 bleibt bis zur Registrierung der Anwendungen bei GitHub.com und GitLab.com (Kriterium 2) in TODO.md; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Kriterium 2 von TASK-113 (Verbinden gegen GitHub.com und GitLab.com mit registrierten Anwendungen) steht aus. Nicht Teil: persönliche Zugriffstoken, Dienstkonten, Webhooks, Schreibaktionen in Git, GitHub Enterprise Server.

**Referenz:** Reservierung #315 (68de28b), Ergebnis #316 (cdb76f1); verknüpft mit TASK-112, TASK-113 und DEC-141.

## TASK-110 Befunde der Codex Prüfung von TASK-104 beheben (A14)

**Bezug:** REQ-SRCH-001, REQ-PERF-003, REQ-ACL-004; DEC-134, DEC-140; docs/REVIEW_TASK-104_PR-303.md. **Verantwortlich:** claude-20261113-search-07. **Abgeschlossen:** 2026-11-13.

**Abnahmekriterien:** F1, F3, F4, F6 mit Browsertests der Wege aus dem Bericht. F2 mit Browsertest gegen Statuscodes wie beim Server und Backendtest der Rechtekombination. F5 mit Backendtest für `straße`, Zähler und Direkttreffer. F7 mit Testersatzfällen, die den Serverantworten entsprechen; H2 bis H5 in README, DEMO.md und Messcode; bestehende Tests bleiben grün.

**Umfang:** Befunde F1 bis F7 und Hinweise H2 bis H5 aus docs/REVIEW_TASK-104_PR-303.md:
1. F1: Die Schnellsuche fragt vor dem Verwerfen ungespeicherter Eingaben wie jeder andere Seitenwechsel.
2. F2: Wer ein Ticket lesen darf, aber nicht sein Projekt, sieht die Ticketseite mit den erlaubten Daten.
3. F3: Ein späterer Seitenwechsel macht eine laufende Schnellsuche ungültig.
4. F4: Die Schnellsuche öffnet „Alle“ mit dem aktuellen Text auch bei gleicher Adresse.
5. F5: Der normalisierte Projektschlüssel (etwa `straße` zu STRASSE) zählt in Filter, Zähler und Direkttreffer der Projektsuche.
6. F6: Nach „Alle anzeigen“ liegt der Fokus im gewählten Reiter.
7. F7: Der Testersatz bildet die Rechte der Projektsicht, die Kennungsnormalisierung der Ticketsuche, die Ticketfilter, Projekttags und Suchtexte ohne Wörter wie der Server ab.
8. H2 bis H5: Rechte im README richtig beschrieben, frische Ergebnisse und exakte Ziele in der Browsermessung, Zielwertung nur mit gültigen Werten und Treffern, genaue Bezeichnung des gemessenen Builds.

**Ergebnis:** Ohne Migration und ohne Vertragsänderung. F1: Die Schnellsuche öffnet ihr Ziel über `navigateAsked`, das wie jeder Seitenwechsel einer Person zuerst die Rückfrage bei ungespeicherten Eingaben stellt; wer bleibt, behält Seite, Eingabe und den Text der Schnellsuche. F3: Jeder Wechsel der Adresse macht eine laufende Schnellsuche ungültig, ihre späte Antwort öffnet nichts mehr. F4: Bei gleicher Adresse eines Suchbereichs zählt `useRoute` einen neuen Besuch, die Suchseite beginnt neu mit „Alle“ und dem Text; auf jeder anderen gleichen Adresse bleibt alles ohne Rückfrage, wie es ist. F6: Nach „Alle anzeigen“ liegt der Fokus im Suchfeld des gewählten Reiters. F2: Antwortet das Projekt mit 404 und das Ticket mit 200, zeigt die Ticketseite das Ticket ohne Projektkonfiguration mit einem Hinweis, Typ, Status und eigenen Feldern mit ihrem Schlüssel und ohne deren Änderung; Titel, Beschreibung, Zuständigkeit und die Bereiche am Ticket folgen weiter den Rechten des Tickets. Backendtest `whoMayReadATicketButNotItsProjectFindsTheTicketDirectly` (Direkttreffer, Ticket 200, Projekt 404, kein Projektbereich). F5: Die Projektsuche nimmt den normalisierten Schlüssel als Alternative in die gemeinsame Bedingung von Zähler und Seite (`theNormalizedProjectKeyFindsItsProjectInFilterCountAndDirectHit` mit `straße` für STRASSE, scheitert ohne die Änderung mit `total` 0). F7: Der Testersatz zeigt Projekte nur mit `projects.manage`, `project.read` oder `project.manage`, prüft Projekt, Mitglieder, Konfiguration und Projekttags mit diesen Rechten und Tickets mit ihren eigenen, normalisiert Text und Ticketkennung wie `SearchText`, wertet Projekt-, Status-, Typ-, Personen- und eigene Feldfilter nach den lesbaren Feldern aus, sucht in Tagnamen und Textfeldern, findet mit Text ohne Wörter nichts und in Projekten auch über Tagnamen und den normalisierten Schlüssel. Neue Browsertests für F1 bis F4, F6 und die Fälle des Testersatzes; die Tests für F1 bis F4 und F6 scheitern mit dem Stand vor TASK-110. H2: Rechte der Übersicht im Backend README richtig beschrieben. H3, H4: Die Browsermessung wartet auf Startseite und Reiter ohne frühere Antwort, prüft bei der Schnellsuche genau Pfad und Kennung des Tickets und wertet eine Klasse nur mit allen gültigen Werten als erfüllt; `demo measure` zählt eine Schnellsuche ohne Direkttreffer als Fehler. H5: DEMO.md nennt die für Java 21 gebaute Anwendung statt desselben Jars, beide Messwerkzeuge schreiben Commit und Build in ihre Messdateien.

**Prüfungen:** Backend lokal mit PostgreSQL 16 (641 Tests, darunter `theNormalizedProjectKeyFindsItsProjectInFilterCountAndDirectHit`, das ohne die Änderung scheitert, und `whoMayReadATicketButNotItsProjectFindsTheTicketDirectly`), `npm run verify` mit 102 Tests, Browsertests 301/301; die neuen Browsertests für F1 bis F4 und F6 scheitern mit dem Stand vor TASK-110. Repository Prüfungen grün, CI auf PR #313 grün.

**Review:** Keine weitere Prüfung; Holger hat nach dem Ergebnis abgenommen.

**Abnahme:** Holger, 2026-11-13, auf der Entscheidungskarte „Nimmst du TASK-102 bis TASK-110 (A14 Suche) jetzt ab?“ mit „Ja, alles abnehmen“, zusammen mit den übrigen Aufgaben von TASK-102 bis TASK-110; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): F8 aus der Prüfung von TASK-104 (LAN Lauf und vollständiges T15 Lastprofil) in A18.

**Referenz:** Reservierung #312 (613e67c), Ergebnis #313 (68fab81); verknüpft mit TASK-104 und DEC-140.

## TASK-109 Befunde der Codex Prüfung von TASK-108 beheben (A14)

**Bezug:** REQ-SRCH-001, REQ-DOC-004, REQ-ACL-004; DEC-132, DEC-138; docs/REVIEW_TASK-108_PR-309.md. **Verantwortlich:** claude-20261112-search-06. **Abgeschlossen:** 2026-11-13.

**Abnahmekriterien:** F1 mit einem Browsertest: Verschieben nach einem veröffentlichten Treffer, danach zeigt weder die aktuelle noch eine andere Sprache einen Entwurf ohne „Entwurf zeigen“. F2 mit einem Test für einen großen Text mit U+FDFA und einer Beschreibung des Speicherbedarfs. F3 mit Fällen am Testersatz für beide Texte des Berichts. F4 mit dem Fall `AΣ\u1ACFA` als benannte oder behobene Grenze; bestehende Tests bleiben grün.

**Umfang:** Befunde F1 bis F4 aus docs/REVIEW_TASK-108_PR-309.md:
1. F1: Nach einem veröffentlichten Suchtreffer bleibt der Vorrang der Veröffentlichung auch nach Verwaltungsaktionen wie dem Verschieben erhalten; Entwürfe erscheinen in keiner Sprache ohne „Entwurf zeigen“.
2. F2: Die Zuordnung der Originalzeichen braucht auch bei großen Kompatibilitätszerlegungen (etwa viele U+FDFA) begrenzten Speicher ohne Objekt je Zeichen.
3. F3: Der Testersatz verarbeitet ein Wort mit 150.000 Zeichen und A mit 150.000 U+0334 und U+0301 ohne `RangeError`.
4. F4: Die Grenze des Testersatzes bei Zeichen, die Java 21 und Node in unterschiedlichen Unicode Versionen kennen (etwa U+1ACF), ist benannt oder über dieselben Zeicheneigenschaften abgesichert.

**Ergebnis:** Ohne Migration und ohne Vertragsänderung; der Index ändert sich nicht. F1: `WikiPage` setzt den Vorrang der Veröffentlichung nach einer Änderung nicht mehr zurück; Verschieben, Archivieren und Wiederherstellen lassen den gezeigten Stand, Veröffentlichen, Zurückziehen, Übernehmen einer alten Revision und Hinzufügen einer Sprachfassung zählen wie „Entwurf zeigen“ nur für ihre Sprache (Browsertest: Verschieben, Archivieren, Wiederherstellen nach einem veröffentlichten Treffer, danach Englisch veröffentlicht und Entwurf nur über „Entwurf zeigen“; der Test scheitert mit dem Stand von TASK-108). F2: `Nfkc.origins` liefert `Origins` mit Normalform und zwei `int` Feldern, zerlegt in vorab bemessene Felder, ordnet Folgen kombinierender Zeichen durch Zählen ihrer Klassen und setzt an Ort und Stelle zusammen; `SearchSnippet` hält je UTF-16 Einheit nur den Index des Zeichens und besucht die Wörter einzeln. Der Text des Berichts (fast 1 MiB U+FDFA) wird mit 96 MiB Heap markiert, TASK-108 brach mit 256 MiB ab (`aLargeCompatibilityDecompositionIsMarkedWithASmallHeap` startet eine eigene JVM mit 128 MiB). F3: Testersatz ordnet Folgen nach Klassenrang und nimmt Zeichen und Wortgrenzen in Schleifen statt mit Spread (Test mit beiden Texten des Berichts, scheitert vorher mit `RangeError`). F4: Testersatz behandelt die 84 BMP Zeichen, die Java 21 nicht kennt und Node 24 kennt, wie Java (kein Wortteil, keine Kleinschreibung, keine Zerlegung, keine Verbindung); Abgleich der Suchwörter mit `SearchText.terms` für jedes BMP Zeichen in acht Umgebungen (507.648 Texte) ohne Abweichung (vorher 215), der Wortbereiche mit `SearchSnippet.words` für 100.000 Zufallstexte ohne Abweichung außer neben Zeichen außerhalb der BMP (benannte Grenze); Fälle `AΣ\u1ACFA`, `AΣ\uA7F1A`, `AΣ\u0334\u1ACFA` im Test. Beschreibung in backend/README.md, Abschnitt „Wiki in der Suche“.

**Prüfungen:** Backend lokal mit PostgreSQL 16 (639 Tests, darunter `aLargeCompatibilityDecompositionIsMarkedWithASmallHeap`), `npm run verify` und Browsertests 293/293, Abgleich des Testersatzes mit Java wie unter Ergebnis beschrieben. CI auf PR #311 grün.

**Review:** Keine weitere Prüfung; Holger hat mit „F1 bis F4 beheben, dann Abnahme“ (DEC-139) ohne weitere Codex Runde abgenommen.

**Abnahme:** Holger, 2026-11-13, auf der Entscheidungskarte „Nimmst du TASK-102 bis TASK-110 (A14 Suche) jetzt ab?“ mit „Ja, alles abnehmen“, zusammen mit den übrigen Aufgaben von TASK-102 bis TASK-110; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Der Testersatz weicht neben Zeichen außerhalb der BMP noch von Java ab (benannte Grenze).

**Referenz:** Reservierung #310 (de495f7), Ergebnis #311 (c4fb673); verknüpft mit TASK-108 und DEC-139.

## TASK-108 Befunde der Codex Prüfung von TASK-107 beheben (A14)

**Bezug:** REQ-SRCH-001, REQ-DOC-004, REQ-ACL-004; DEC-132, DEC-137; docs/REVIEW_TASK-107_PR-307.md. **Verantwortlich:** claude-20261112-search-05. **Abgeschlossen:** 2026-11-13.

**Abnahmekriterien:** F1 mit Browsertests für beide im Bericht genannten Wege. F2 mit einem Laufzeittest für späte Zusammensetzung. F3 mit Unit Tests für die vier Fälle des Berichts und einem Zufallstest, der den genauen Originalbereich jedes Worts prüft; Testersatz mit `½ᅡ`. F4 mit Fällen am Testersatz; H2 mit Test oder begründeter Beschreibung; bestehende Tests bleiben grün.

**Umfang:** Befunde F1 bis F4 und Hinweis H2 aus docs/REVIEW_TASK-107_PR-307.md:
1. F1: Nach einem veröffentlichten Suchtreffer ist jede Wahl einer Sprache, auch die erneute Wahl der gefundenen Sprache und eine Sprache nur mit Entwurf, eine neue Entscheidung für deren veröffentlichte Fassung. Fehlt sie, erscheint ein Hinweis mit eigener Aktion für den Entwurf. Eine gewählte Entwurfsansicht gilt nur für ihre Sprache.
2. F2: Die Markierung braucht auch bei später Zusammensetzung (etwa A, viele U+0334, dann U+0301) linearen Aufwand.
3. F3: Ergibt ein Normalisierungsabschnitt mehrere Indexwörter (etwa `½ᅡ`, `กำ`), umfasst jede Markierung nur die Originalzeichen ihres Worts, mit richtigen UTF-16 Positionen auch nach ergänzenden Zeichen; Testersatz gleich.
4. F4: Der Testersatz schreibt das Sigma an Doppelpunkt und Mittelpunkt (`AΣ:A`, `AΣ·A`) wie Java klein.
5. H2: Weicht die verkettete Abschnittsnormalform von NFKC des ganzen Texts ab, entstehen keine Markierungen aus einer anderen Form als der des Index.

**Ergebnis:** Ohne Migration und ohne Vertragsänderung; der Index ändert sich nicht. F1: `WikiPage` merkt sich die Sprache eines ausdrücklich gewählten Entwurfs; jede Wahl in der Sprachleiste vergisst sie und zeigt nach einem veröffentlichten Treffer die veröffentlichte Fassung, ohne Veröffentlichung „Nicht veröffentlicht“ mit „Entwurf zeigen“ (drei Browsertests: erneute Wahl der gefundenen Sprache, Sprache nur mit Entwurf, Entwurf Deutsch dann Englisch). F2, F3, H2: neue Methode `Nfkc.origins` bildet NFKC des ganzen Texts mit den Originalzeichen jedes Zeichens (Zerlegung je Zeichen, stabile Ordnung nach Kombinationsklasse, kanonische Zusammensetzung über den Normalizer), `SearchSnippet` markiert jedes Wort vom ersten bis zum letzten eigenen Originalzeichen und markiert nichts, wenn die Form vom Index abweicht; die Abschnitte und die Halbierung entfallen (Unit Tests `severalWordsOfOneCharacterAndItsMarksKeepTheirOwnPlaces` mit den vier Fällen des Berichts, `thePlacesComeFromTheNormalFormOfTheIndex` mit 5.000 Zufallstexten und genauer Prüfung jedes Wortbereichs, späte Zusammensetzung nach 480.000 Zeichen im Laufzeittest). Testersatz gleich. F4: Testersatz bildet die Wortgrenzen des JDK für das Sigma nach, abgeglichen mit Java 21 für jedes BMP Zeichen neben einem Sigma und 200.000 Zufallstexte ohne Abweichung; Fälle `AΣ:A`, `AΣ·A`, `AΣ"A`, `A1Σ,1`, `AΣ1,1A` im Test; Grenze bei Zeichen außerhalb der BMP benannt. Läufe: Backend `mvn verify` 638 Tests grün (Java 21, PostgreSQL 16), `npm run verify` grün, Browsertests 291 grün. Beschreibung in backend/README.md, Abschnitt „Wiki in der Suche“.

**Prüfungen:** Backend und Browsertests laut PR #309, CI grün.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-108_PR-309.md)): „nachbessern“, behoben mit TASK-109.

**Abnahme:** Holger, 2026-11-13, auf der Entscheidungskarte „Nimmst du TASK-102 bis TASK-110 (A14 Suche) jetzt ab?“ mit „Ja, alles abnehmen“, zusammen mit den übrigen Aufgaben von TASK-102 bis TASK-110; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): keine.

**Referenz:** Reservierung #308 (cafb856), Ergebnis #309 (c8fe69b); verknüpft mit TASK-107, TASK-109 und DEC-138.

## TASK-107 Befunde der Codex Prüfung von TASK-106 beheben (A14)

**Bezug:** REQ-SRCH-001, REQ-DOC-004, REQ-ACL-004; DEC-132, DEC-136; docs/REVIEW_TASK-106_PR-305.md. **Verantwortlich:** claude-20261112-search-04. **Abgeschlossen:** 2026-11-13.

**Abnahmekriterien:** F1 mit Browsertest für ein Konto mit Entwurfsrecht und unterschiedlichen englischen Titeln von Entwurf und Veröffentlichung. F2 mit einem Test, der einen langen Text aus U+FF9E und U+0334 in kurzer Zeit markiert. F3 mit Unit Tests für `カ\u3099\u3099\uFF9E\u0334\uFF9E\u0334 end` (Markierung nur `カ\u3099`) und einem Vergleich der Normalform mit `SearchText.terms` über viele zufällige Texte. F4 mit Fällen am Testersatz (`AΣ1A`, `AΣ-A`, `AΣ_A`); H1 im Browsertest; bestehende Tests bleiben grün.

**Umfang:** Befunde F1 bis F4 und Hinweis H1 aus docs/REVIEW_TASK-106_PR-305.md:
1. F1: Nach einem veröffentlichten Suchtreffer öffnet die Wahl einer Sprache in der Sprachleiste deren veröffentlichte Fassung, auch mit `wiki.edit` oder `wiki.publish`; den Entwurf zeigt nur die ausdrückliche Aktion.
2. F2: Die Markierung normalisiert keine wachsenden Teilstücke mehr; ihre Laufzeit wächst linear mit der Textlänge, auch bei langen Folgen kombinierender Zeichen.
3. F3: Wörter und Kleinschreibung der Markierung folgen genau der Normalform des Index, und eine Markierung umfasst nur die Originalzeichen, aus denen ihr Wort entsteht.
4. F4: Der Testersatz schreibt das Sigma wie Java klein, sodass Treffer und Markierungen auch bei `AΣ1A` gleich sind.
5. H1: Die Statuszeile einer Ersatzfassung erscheint erst mit ihr und nennt die Sprache.

**Ergebnis:** Ohne Migration und ohne Vertragsänderung; der Index ändert sich nicht. F1: `WikiPage` merkt sich die Sprache des gefundenen Treffers getrennt vom Vorrang der Veröffentlichung; die Wahl einer Sprache in der Sprachleiste oder „Fassung … zeigen“ zeigt deren veröffentlichte Fassung, den Entwurf nur „Entwurf zeigen“ (Browsertest mit Entwurfsrecht und unterschiedlichen englischen Titeln). F2: neue Klasse `Nfkc` mit demselben Ergebnis wie `java.text.Normalizer`, die lange Folgen kombinierender Zeichen selbst stabil nach Kombinationsklasse vorordnet; genutzt von `SearchText` (Index und Suchtext), `SearchService` (Kennungen) und `SearchSnippet`; 100.000 solcher Zeichen in rund 0,14 s (`aLongRunOfReorderedMarksIsMarkedQuickly`, `theLinearNormalFormIsNfkc` mit 3.000 Zufallstexten gegen den Normalizer). F3: `SearchSnippet` zerlegt an den Grenzen der Normalisierung und sucht den kürzesten Anfang eines Abschnitts mit allen seinen Buchstaben per Halbierung (`aMarkCoversOnlyTheCharactersOfItsWord`, `theWordsOfTheMarksAreThoseOfTheIndexForRandomTexts` mit 3.000 Zufallstexten gegen `SearchText.terms`); Testersatz gleich, ein Abgleich von 800 Zufallstexten mit Java ergab nur Abweichungen beim Sigma zwischen Buchstaben anderer Schriften. F4: Testersatz mit der Kleinschreibung des Sigma nach Javas Wortgrenzen für gängige Fälle (`AΣ1A`, `AΣ-A`, `AΣ_A`, `AΣ A`, `A1Σ`), Grenze im Test und in backend/README.md benannt. H1: keine Statuszeile neben „Nicht mehr veröffentlicht“, eine Ersatzfassung nennt ihre Sprache. Läufe: Backend `mvn verify` 636 Tests grün (Java 21, PostgreSQL 16), `npm run verify` grün, Browsertests 287 grün.

**Prüfungen:** Backend und Browsertests laut PR #307, CI grün.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-107_PR-307.md)): „nachbessern“, behoben mit TASK-108.

**Abnahme:** Holger, 2026-11-13, auf der Entscheidungskarte „Nimmst du TASK-102 bis TASK-110 (A14 Suche) jetzt ab?“ mit „Ja, alles abnehmen“, zusammen mit den übrigen Aufgaben von TASK-102 bis TASK-110; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): keine.

**Referenz:** Reservierung #306 (a5fbdf7), Ergebnis #307 (460ef96); verknüpft mit TASK-106, TASK-108 und DEC-137.

## TASK-106 Befunde der Codex Prüfung von TASK-105 beheben (A14)

**Bezug:** REQ-SRCH-001, REQ-DOC-004, REQ-ACL-004; DEC-132, DEC-135; docs/REVIEW_TASK-105_PR-302.md. **Verantwortlich:** claude-20261112-search-03. **Abgeschlossen:** 2026-11-13.

**Abnahmekriterien:** F1 mit Browsertests für ein reines Lesekonto: nur die gefundene Fassung zurückgezogen, und zusätzlich eine andere veröffentlichte Sprachfassung vorhanden. F2 mit Unit Tests (jedes Indexwort wird markiert, auch für ㄱㅏ und İ ΟΣ) und einem API Test bei Anforderungen. F3 mit Test am Testersatz; H2 im bestehenden API Test; bestehende Tests bleiben grün.

**Umfang:** Befunde F1 bis F3 und Hinweis H2 aus docs/REVIEW_TASK-105_PR-302.md:
1. F1: Wer eine veröffentlichte Wikiseite aus der Suche öffnet, deren gefundene Fassung inzwischen zurückgezogen ist, sieht auch mit reinem Leserecht einen Hinweis statt eines Fehlers oder einer stillen Ersatzfassung; eine andere veröffentlichte Sprachfassung öffnet sich nur über eine ausdrückliche Aktion.
2. F2: Markierungen in Titel und Ausschnitt folgen der Normalisierung des Index auch für Zeichenfolgen, die NFKC zusammensetzt (Hangul Kompatibilitätsjamo), und für die Kleinschreibung im Wortzusammenhang (Schluss Sigma); gilt für Wiki und Anforderungen.
3. F3: Der Testersatz behandelt einen Suchtext aus U+FEFF wie der Server.
4. H2: Der Test des Archivpfads nutzt je Stufe einen eigenen Titel der Wurzel.

**Ergebnis:** Ohne Migration und ohne Vertragsänderung. F1: `WikiPage` zeigt bei einem veröffentlichten Treffer, dessen gefundene Fassung nicht mehr veröffentlicht oder nicht mehr lesbar ist, „Nicht mehr veröffentlicht“ mit dem Hinweis, dass die gefundene Fassung nicht mehr zur Verfügung steht, auch bei 404 und auch statt einer stillen Ersatzfassung; „Entwurf zeigen“ nur in derselben Sprache, eine andere veröffentlichte Sprachfassung über „Fassung … zeigen“ (zwei Browsertests mit reinem Lesekonto). F2: `SearchSnippet` verbindet Zeichen, die NFKC zusammensetzt, zu einem Stück und bildet die Kleinschreibung über die ganze Normalform wie `SearchText.terms` (Unit Tests mit `ㄱㅏ` und `İ ΟΣ` in der Prüfung, dass jedes Indexwort markiert wird, API Test `composedJamoChooseTheirCriterionAndAFinalSigmaIsMarked`); der Testersatz markiert gleich. F3: Der Testersatz entfernt Leerraum wie Javas `strip()`, U+FEFF bleibt Inhalt (Test direkt am Testersatz). H2: `anArchivedParentKeepsThePathUpToTheRoot` mit Wurzeltitel „Wurzel“ veröffentlicht und „Wurzel Entwurf“ im Entwurf. Läufe: Backend `mvn verify` 631 Tests grün (Java 21, PostgreSQL 16), `npm run verify` grün, Browsertests 285 grün. Beschreibung in backend/README.md, Abschnitt „Wiki in der Suche“.

**Prüfungen:** Backend und Browsertests laut PR #305, CI grün.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-106_PR-305.md)): „nachbessern“, behoben mit TASK-107.

**Abnahme:** Holger, 2026-11-13, auf der Entscheidungskarte „Nimmst du TASK-102 bis TASK-110 (A14 Suche) jetzt ab?“ mit „Ja, alles abnehmen“, zusammen mit den übrigen Aufgaben von TASK-102 bis TASK-110; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): keine.

**Referenz:** Reservierung #304 (3b4a4a5), Ergebnis #305 (544906a); verknüpft mit TASK-105, TASK-107 und DEC-136.

## TASK-105 Befunde der Codex Nachprüfung von TASK-102 beheben (A14)

**Bezug:** REQ-SRCH-001, REQ-DOC-004, REQ-ACL-004; DEC-132, DEC-133; docs/REVIEW_TASK-102_PR-299_NACHPRUEFUNG.md. **Verantwortlich:** claude-20261111-search-02. **Abgeschlossen:** 2026-11-13.

**Abnahmekriterien:** R1 mit Browsertest: unterschiedliche Titel von Entwurf und Veröffentlichung, dazu eine zwischen Suche und Klick zurückgezogene Veröffentlichung. R2 mit API Test: Kind archiviert, dann Elternseite archiviert, Pfad bis zur Wurzel in beiden Ständen. R3 mit Test für `Ⓐlpha` im Titel und einem Treffer außerhalb des Anfangsausschnitts. R4 mit Test eines Publikationswechsels am Seitenende; N1 bis N3 mit Tests, bestehende Tests bleiben grün.

**Umfang:** Befunde R1 bis R4 und Hinweise N1 bis N4 aus docs/REVIEW_TASK-102_PR-299_NACHPRUEFUNG.md:
1. R1: Ein Treffer im veröffentlichten Stand zeigt Titel und Inhalt der veröffentlichten Revision; ist sie inzwischen zurückgezogen, wird das kenntlich gemacht und der Entwurf erst über eine ausdrückliche Aktion gezeigt.
2. R2: Der Pfad eines Treffers geht über archivierte Elternseiten bis zur Wurzel weiter; archivierte Ebenen erscheinen als „Seite nicht verfügbar“.
3. R3: Markierungen in Titel und Ausschnitt folgen derselben Normalisierung und Wortzerlegung wie der Index, auch für Kompatibilitätszeichen am Wortanfang; gilt für Wiki und Anforderungen.
4. R4: Zähler und Seite der Wikisuche kommen auch hinter der letzten Seite aus einer Anweisung (für Anforderungen schon mit PR #300 behoben).
5. N1: Der Testersatz folgt Rangfolge, Längengrenzen und Indexgrenze des Servers.
6. N2: Browsertest für den Wechsel in ein Projekt mit geringeren Rechten.
7. N3: Vertrag und Kommentare beschreiben den Pfad im Suchstand mit festen Kombinationen von `available`, `id` und `title`; Tests der vier 400 Gründe und einer Antwort mit Platzhalter.
8. N4: TODO nennt für veröffentlichte Inhalte eine der drei Wikiaktionen, für Entwürfe `wiki.edit` oder `wiki.publish`, das Archivrecht getrennt.

**Ergebnis:** Ohne Migration, Vertrag `contracts/search.openapi.yaml` 0.4.1. R1: Titel und Text einer Wikiseite kommen aus demselben Stand; eine seit der Suche zurückgezogene Veröffentlichung zeigt „Nicht mehr veröffentlicht“ und den Entwurf erst nach „Entwurf zeigen“ (zwei neue Browsertests, der bestehende mit unterschiedlichen Titeln). R2: `WikiService.searchPath` liest die Elternbeziehung archivierter Seiten und geht bis zur Wurzel (`anArchivedParentKeepsThePathUpToTheRoot`, Testersatz gleich). R3: `SearchSnippet.marks` normalisiert Zeichen für Zeichen samt kombinierenden Zeichen und bildet die Wörter der Normalform auf die Stellen im Originaltext ab (Unit Tests mit Ⓐ, ℡, ½, İ und einer Prüfung, dass jedes Indexwort markiert wird; API Tests für Wiki und Anforderungen). R4: Zählzeile und optionale Trefferzeilen in einer Anweisung (`pastTheLastPageTheTotalComesFromTheSameSnapshot` mit wiederholtem Veröffentlichen und Zurückziehen). N1: Testersatz mit Rang vor Titel, Längen in Codepoints nach NFKC und Indexgrenze, dieselben vier Fälle direkt am Testersatz und am Server. N2: Browsertest mit Wechsel in ein reines Leseprojekt. N3: `PathEntry` mit zwei festen Formen, Pfadbeschreibung, Kommentar von `WikiPages.paths`, Test der vier 400 Gründe und der Formen einer echten Antwort. N4: Regeln 2 und 5 und Kriterien 1 und 3 von TASK-102 nennen die Alternativen, das Archivrecht gesondert. Beschreibung in backend/README.md, Abschnitt „Wiki in der Suche“.

**Prüfungen:** Backend und Browsertests laut PR #302, CI grün.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-105_PR-302.md)): „nachbessern“, behoben mit TASK-106.

**Abnahme:** Holger, 2026-11-13, auf der Entscheidungskarte „Nimmst du TASK-102 bis TASK-110 (A14 Suche) jetzt ab?“ mit „Ja, alles abnehmen“, zusammen mit den übrigen Aufgaben von TASK-102 bis TASK-110; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): keine.

**Referenz:** Reservierung #301 (cce9eec), Ergebnis #302 (2f1a4a6); verknüpft mit TASK-102, TASK-103, TASK-106 und DEC-135.

## TASK-104 Gemeinsame Suchübersicht, Schnellsuche und Messung (A14 Teil 3)

**Bezug:** REQ-SRCH-001, REQ-PERF-003; DEC-047, DEC-050; OPEN-014; ACC-009; docs/TAGS_SEARCH.md (Messziele, Prüffälle T15, T20), docs/OPERATIONS.md, docs/DEMO.md. **Verantwortlich:** claude-20261111-search-01. **Abgeschlossen:** 2026-11-13.

**Abnahmekriterien:** Vier Begriffe in je einem Ticket, Projekt, veröffentlichten Wiki und einer aktuellen Anforderung erscheinen in „Alle“ (T20); Bereiche ohne Recht fehlen. Die Schnellsuche öffnet `HELP-1` und `HELP ANF-1` direkt, eine nicht lesbare Kennung führt zur leeren Suche. Messbericht in docs/DEMO.md und docs/measurements mit allen Klassen gegen die Ziele, ohne Mittelwerte als Ersatz (T15). Vertrag gegen Routen, Backend Tests, Browser Tests für Übersicht und Schnellsuche.

**Fachliche Regeln** (von Holger am 11. November 2026 bestätigt):
1. „Alle“ zeigt je Bereich die ersten fünf Treffer mit Anzahl und „Alle anzeigen“; die Reiter zeigen Filter und Seiten ihres Bereichs. Keine gemeinsame Rangliste über die Bereiche; Bereiche ohne Recht erscheinen nicht.
2. Ein Suchfeld oben in der Anwendung, erreichbar mit „/“. Enter öffnet „Alle“. Eine exakt passende Kennung (`HELP-12`, `HELP ANF-17`, Projektschlüssel) öffnet das lesbare Objekt direkt, sonst normale Suche ohne Hinweis auf Existenz.
3. Je Bereich ein eigener Endpunkt, dazu `/search/all` mit fünf Treffern und Anzahl je Bereich in einer Anfrage; Grenzen wie TASK-029.
4. Der Referenzbestand erhält zusätzlich 2.000 Wikiseiten (etwa ein Drittel mit englischer Fassung, ein Teil mit offenem Entwurf, einige archiviert) und 10.000 Anforderungen mit je ein bis acht Kriterien, ein Teil freigegeben und mit neuer Revision, über die öffentliche API.
5. Neue Messklassen: Wiki ein Wort, Wiki Entwürfe, Anforderung ein Wort, Anforderung Kennung, Anforderung mit Filtern, Übersicht „Alle“, Schnellsuche mit Kennung; bestehende Klassen bleiben, Last wie in TASK-031 mit Wikianteil.
6. Suchziele für V1 (Teil von OPEN-014), serverseitig p95 unter der Referenzlast: Kennung und Vorschläge höchstens 200 ms, reguläre Suche erste Seite höchstens 500 ms, komplexe Suche und Übersicht „Alle“ höchstens 1 s. Messrechner und Grenzen werden dokumentiert; der Nachweis auf 4 vCPU/16 GB bleibt Teil von A18.
7. Browsermessung vom Auslösen bis zur sichtbaren ersten Seite, 200 Wiederholungen je Klasse im lokalen Netz, Ziel p95 höchstens 1 s.
8. Eine Zielverfehlung wird offen dokumentiert und in A14 mit Indizes und Abfrageplänen nachgebessert; ein zusätzlicher Suchdienst nur mit eigener Entscheidung.

**Ergebnis:** Ohne Migration, Vertrag `contracts/search.openapi.yaml` 0.5.0, Beschreibung in backend/README.md (Abschnitt „Übersicht „Alle“ und Schnellsuche“), DEC-134 mit den Auslegungen (1) bis (6). Nachweise: Kriterium 1 und 2 in `SearchOverviewApiTest` (7 Fälle: vier Bereiche mit einem Wort und ohne Entwurf, Bereiche ohne Recht, fünf Treffer mit Anzahl, Direkttreffer für Ticket, Anforderung und Projekt, nicht lesbare Kennung wie unbekannte, Projektschlüssel vorn, 400 und 401) und `search-overview.test.mjs` (6 Fälle: „Alle“ mit vier Bereichen, fehlende Bereiche, „Alle anzeigen“, „/“, Direktöffnen, nicht lesbare Kennung führt zu „Alle“). Kriterium 3 in docs/DEMO.md (Abschnitt „Messung mit Wiki, Anforderungen und Übersicht“) und docs/measurements/task-104: Servermessung 5.415 Aktionen ohne Fehler, alle 22 Klassen im Ziel nach Regel 6, „Alle“ p95 269 ms; Browsermessung je 200 Werte, alle p95 unter 1 s, „Alle“ 320 ms; jeweils p50, p95, p99 statt Mittelwerten. Abweichung: Messung mit dem Jar (Java 21, PostgreSQL 16) auf der Maschine statt im Image, weil Docker Hub drosselte. Kriterium 4: `SearchContractTest` mit fünf Routen, voller Backendlauf 629 Tests, Frontend `npm run verify` und 282 Browsertests grün.

**Prüfungen:** `SearchOverviewApiTest`, Vertrag gegen Routen, Browsertests in `search-overview.test.mjs`, Server und Browsermessung in docs/measurements/task-104/. Läufe im PR #303, CI grün.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-104_PR-303.md)): „nachbessern“ mit F1 bis F8 und H1 bis H5; F1 bis F7 und H2 bis H5 behoben mit TASK-110, F8 auf Holgers Wahl als Abweichung angenommen.

**Abnahme:** Holger, 2026-11-13, auf der Entscheidungskarte „Nimmst du TASK-102 bis TASK-110 (A14 Suche) jetzt ab?“ mit „Ja, alles abnehmen“, zusammen mit den übrigen Aufgaben von TASK-102 bis TASK-110; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): F8: Browsermessung über eine LAN Strecke und das vollständige T15 Lastprofil mit Portalrechten und Hintergrundlast, Nachweis in A18 auf der Referenzumgebung; Vergleich mit dem Vorführimage (Java 25, PostgreSQL 18.6). H1 der Prüfung (kein kontrollierter Zeitvergleich verborgener und unbekannter Kennungen) bleibt als Hinweis.

**Referenz:** Reservierung #298 (890a7c9), Ergebnis #303 (a83c069); verknüpft mit TASK-110 und DEC-134.

## TASK-103 Anforderungen in der gemeinsamen Suche (A14 Teil 2)

**Bezug:** REQ-SRCH-001, REQ-REQ-001, REQ-ACL-004; DEC-050; docs/TAGS_SEARCH.md (Suchumfang, Prüffälle T09, T13, T20). **Verantwortlich:** claude-20261111-search-01. **Abgeschlossen:** 2026-11-13.

**Abnahmekriterien:** Ein Wort, das nur in Revision 2 im Entwurf steht, findet die Anforderung in der Standardsuche, nicht aber mit „zuletzt freigegeben“. Ein Wort in einem Feld ohne Leserecht erzeugt weder Treffer noch Rang noch Ausschnitt (T09). `HELP ANF-1` findet die Anforderung für Leser direkt, für andere nichts. Migration, Vertrag gegen Routen, Backend Tests, Browser Tests für den Bereich Anforderungen.

**Fachliche Regeln** (von Holger am 11. November 2026 bestätigt):
1. Gefunden werden die Kennung `ANF-n` (mit Projektschlüssel, etwa `HELP ANF-17`, oder `ANF-17` mit gewähltem Projekt), Titel, Beschreibung, Text der Abnahmekriterien und eigene Felder nach der Regel der Tickets (Textfelder im Volltext, Auswahl, Zahl, Datum und Person als Filter).
2. Standardmäßig wird die aktuelle Revision durchsucht; „Stand: zuletzt freigegeben“ sucht stattdessen in der jeweils letzten freigegebenen Revision. Ältere freigegebene Revisionen werden nicht durchsucht. Keine Mischung von Freigabe und neuem Entwurf.
3. Suchen verlangt Mitgliedschaft und `requirement.read`. Wörter treffen nur lesbare Felder, ein Filter auf ein nicht lesbares Feld trifft im Projekt nichts; Rang, Anzahl, Seite und Ausschnitt entstehen nur aus lesbaren Feldern. Die Kennung findet, wer die Anforderung lesen darf.
4. Filter: Projekt, Status, Priorität, verantwortliche Person und Freigabestand („mindestens einmal freigegeben“). Verworfene Anforderungen sind ausgeblendet und über den Statusfilter erreichbar.
5. Ein Treffer zeigt Kennung, Titel, Projekt, Status, Revision mit Freigabestand, Priorität und einen Ausschnitt wie im Wiki, bei einem Treffer im Kriterium mit dessen Kennung.

**Ergebnis:** DEC-133 mit den Auslegungen (1) bis (6), von Holger mit der Abnahme bestätigt. Migration V0063 mit `search_requirement`, `search_requirement_text` je Stand `current` oder `approved`, `search_requirement_criterion` und `search_requirement_custom`, geschrieben in der Transaktion jeder Änderung über `RequirementChanged` und beim Neuaufbau über `RequirementSources`; Endpunkt `GET /api/v1/search/requirements` mit Projekt, Stand, Status, Priorität, verantwortlicher Person, Freigabestand, eigenen Feldern und Seiten, Vertrag `contracts/search.openapi.yaml`; Bereich „Anforderungen“ der Suchseite. Beschreibung in backend/README.md.

**Prüfungen:** `RequirementSearchApiTest` (aktuelle und freigegebene Revision, Feldrechte für Treffer, Rang und Ausschnitt, Kennung mit und ohne Projektschlüssel, Filter, Seiten), Vertrag gegen Routen, Browsertests des Bereichs „Anforderungen“. Läufe im PR #300, CI grün.

**Review:** Keine eigene Codex Prüfung; R4 der Nachprüfung von TASK-102 (Zähler und Seite aus einer Anweisung) ist im PR #300 mit umgesetzt, die übrigen Befunde der Nachprüfung betrafen beide Bereiche und sind mit TASK-105 behoben. Holger hat ohne eigene Prüfung abgenommen.

**Abnahme:** Holger, 2026-11-13, auf der Entscheidungskarte „Nimmst du TASK-102 bis TASK-110 (A14 Suche) jetzt ab?“ mit „Ja, alles abnehmen“, zusammen mit den übrigen Aufgaben von TASK-102 bis TASK-110; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Ältere freigegebene Revisionen in der Suche, Tags an Anforderungen, Verknüpfungen als Filter, Filter auf eigene Felder in der Oberfläche, Anforderungen im Portal.

**Referenz:** Reservierung #298 (890a7c9), Ergebnis #300 (b542dd7); verknüpft mit TASK-105 und DEC-133.

## TASK-102 Wiki in der gemeinsamen Suche (A14 Teil 1)

**Bezug:** REQ-SRCH-001, REQ-DOC-004; DEC-047, DEC-050; docs/TAGS_SEARCH.md (Suchumfang, Prüffälle T09, T11, T13, T16). **Verantwortlich:** claude-20261111-search-01. **Abgeschlossen:** 2026-11-13.

**Abnahmekriterien:** Ein Wort, das nur im Entwurf einer veröffentlichten Seite steht, findet ein Leser nicht; mit „Entwürfe durchsuchen“ und `wiki.edit` oder `wiki.publish` erscheint die Seite als Entwurf (T11). Ein Wort der englischen Fassung findet die Seite mit Sprachkennzeichen; der Sprachfilter grenzt ein. Ohne Mitgliedschaft oder ohne jede der drei Wikiaktionen keine Treffer und keine Zähler; Entwürfe nur mit `wiki.edit` oder `wiki.publish`; archivierte Seiten gesondert nur mit dem Filter und `wiki.publish`. Nach Veröffentlichen ist der neue Stand in der folgenden Suche sichtbar (T13); `rebuild-search` liefert dieselben Treffer. Migration, Vertrag gegen Routen, Backend Tests, Browser Tests für den Bereich Wiki.

**Fachliche Regeln** (von Holger am 11. November 2026 bestätigt):
1. Gefunden werden Titel und Text jeder Sprachfassung. Der Server gewinnt den Text aus dem geprüften Dokument: Absätze, Überschriften, Listen, Tabellen, Zitate, Codeblöcke und sichtbare Linktexte; keine Bilder, Linkadressen oder internen Kennungen.
2. Standardmäßig wird nur die veröffentlichte Revision jeder Sprachfassung durchsucht, auch für Personen mit `wiki.edit`. Mit `wiki.edit` oder `wiki.publish` lässt sich „Entwürfe durchsuchen“ wählen; dann wird stattdessen der aktuelle Entwurf durchsucht und der Treffer als Entwurf gekennzeichnet. Nie gemischt.
3. Beide Sprachfassungen werden durchsucht, ein Treffer je Seite: Treffen beide, zeigt der Treffer die Fassung in der Oberflächensprache, sonst die getroffene, jeweils mit Sprachkennzeichen. Filter „Sprache“ mit Deutsch, Englisch oder beide.
4. Archivierte Seiten werden nicht gefunden; mit „Archivierte einbeziehen“ (nur mit `wiki.publish`, wie das Wiki selbst archivierte Seiten zeigt; von Holger am 11. November 2026 so entschieden, statt zuvor `wiki.edit`) erscheinen sie gekennzeichnet.
5. Suchen verlangt Mitgliedschaft und eine der drei Wikiaktionen `wiki.read`, `wiki.edit` oder `wiki.publish` (wie das Wiki selbst veröffentlichte Inhalte zeigt), Entwürfe `wiki.edit` oder `wiki.publish`. Das Archiv verlangt gesondert `wiki.publish` im jeweiligen Projekt. Ohne Recht weder Treffer noch Zähler noch Vorschau. Portalkonten erhalten keine Wikisuche (403).
6. Ein Treffer zeigt Titel, Projekt, Pfad der Elternseiten (nicht lesbare als „Seite nicht verfügbar“), Sprache, Stand, Zeitpunkt der Veröffentlichung und einen Ausschnitt als Klartext mit den Positionen der gefundenen Wörter, nie als HTML.
7. Textregeln wie TASK-029: keine Wortstämme, jedes Wort als Präfix, alle Wörter verlangt, keine Suchsyntax, dieselben Grenzen und 503 `search.busy`.
8. Die Projektion wird in derselben Transaktion geschrieben; Rechte gelten bei jeder Suche neu. `rebuild-search` baut auch das Wiki neu auf, die Migration löscht den Aufbauvermerk.

**Ergebnis:** Migration V0062, Vertrag `contracts/search.openapi.yaml` 0.3.1, Beschreibung in backend/README.md (Abschnitt „Wiki in der Suche“), DEC-132 mit Nachtrag. Die Codex Prüfung (docs/REVIEW_TASK-102_PR-299.md, nachbessern) ist in #299 selbst behoben: F1 von Holger entschieden (Archiv nur mit `wiki.publish`, Regeln 4 und 5 und Kriterium 3 angepasst), F2 Pfad mit jeder Ebene, „Seite nicht verfügbar“ und dem gesuchten Stand, F3 Markierung nach der Regel des Index, F4 Zähler, Treffer und Ausschnitt aus einer Anweisung, F5 Trefferlink mit Sprachfassung und Stand, dazu H1 bis H6 soweit in TASK-102 (H2 Messung in TASK-104). Nachweise: `WikiSearchApiTest` (12, darunter Pfad, jede Änderung, gleichzeitiges Veröffentlichen, Rangfolge, Seitenende, zerlegte Akzente, Wortgrenze), `SearchSnippetTest` (6), `WikiPlainTextTest`, `SearchContractTest`, Routentest, Browsertests in `wiki.test.mjs`, vollständige Läufe.

**Prüfungen:** `WikiSearchApiTest` (Rechte, Entwürfe, Archiv, Sprachfassungen, Pfad, Markierungen, Seiten), Vertrag gegen Routen, Browsertests des Bereichs „Wiki“. Läufe im PR #299, CI grün.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261111-search-wiki-01 ([Bericht](docs/REVIEW_TASK-102_PR-299.md)): „nachbessern“, im selben PR #299 behoben. Nachprüfung codex-20261111-search-wiki-02 ([Bericht](docs/REVIEW_TASK-102_PR-299_NACHPRUEFUNG.md)): „nachbessern“, behoben mit TASK-105; die Folgeprüfungen führten zu TASK-106 bis TASK-109.

**Abnahme:** Holger, 2026-11-13, auf der Entscheidungskarte „Nimmst du TASK-102 bis TASK-110 (A14 Suche) jetzt ab?“ mit „Ja, alles abnehmen“, zusammen mit den übrigen Aufgaben von TASK-102 bis TASK-110; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Dateiinhalte und Dateinamen in der Suche, Wiki im Portal, Wortstämme, Synonyme, Tippfehlertoleranz, Phrasensuche, gespeicherte Suchen. Der Testersatz weicht neben Zeichen außerhalb der BMP noch von Java ab (benannte Grenze aus TASK-109).

**Referenz:** Reservierung #298 (890a7c9), Ergebnis #299 (2c7bb37); verknüpft mit TASK-105 bis TASK-109 und DEC-132.

## TASK-101 Gespeicherte Person eines Personenfelds im Editor zeigen (A13)

**Bezug:** REQ-REQ-001, REQ-ACL-004; DEC-128, DEC-131. **Verantwortlich:** claude-20261111-requirements-03. **Abgeschlossen:** 2026-11-11.

**Abnahmekriterien:** Browsertest für Anforderungen: deaktiviertes Personenfeld und ehemaliges Mitglied zeigen die gespeicherte Person ausgewählt und gekennzeichnet, „Niemand“ leert das Feld; Browsertest für ein Ticket mit demselben Fall; bestehende Tests bleiben grün.

**Ergebnis:** DEC-131, ohne Migration und ohne Änderung an Server oder Verträgen. `CustomFieldInput` bietet bei einem Personenfeld die gespeicherte Person zusätzlich an, wenn sie nicht in der Auswahl steht, mit dem Zusatz „(nicht mehr wählbar)“; „Niemand“ leert das Feld. Gilt für Anforderungen und Tickets.

**Prüfungen:** Zwei Browsertests in `requirements.test.mjs` (deaktiviertes Feld, Person nicht mehr Mitglied) und einer in `configuration.test.mjs` (Ticket); ohne die Korrektur scheitern alle drei. `npm run verify` und Browsertests 264/264 grün, CI auf PR #296 grün.

**Review:** Der Hinweis stammt aus der Claude Nachprüfung von TASK-100 (N1, [Bericht](docs/REVIEW_TASK-100_PR-293.md)); die Behebung hat Holger ohne weitere Nachprüfung abgenommen.

**Abnahme:** Holger, 2026-11-11, auf der Entscheidungskarte „Nimmst du das Paket A13 mit den Auslegungen DEC-126 bis DEC-128 ab?“ mit „Ja, abnehmen“, zusammen mit TASK-096 bis TASK-100; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): keine.

**Referenz:** Reservierung #295 (70862eb), Ergebnis #296 (eceda80); verknüpft mit TASK-100 und DEC-131.

## TASK-100 Befunde der Codex Prüfung von TASK-098 beheben (A13)

**Bezug:** REQ-REQ-001, REQ-ACL-004; DEC-128, DEC-130. **Verantwortlich:** claude-20261111-requirements-02. **Abgeschlossen:** 2026-11-11.

**Abnahmekriterien:** F1 mit Backendtest: dasselbe eingeschränkte Mitglied sieht weder über die Anforderung noch über das Projektdetail die verborgene Definition; F2 mit Backend und Browsertest: beschreibbares Personenfeld ohne Schreibrecht auf `owner`; F3 mit Backendtest über viele lange Werte mit Mehrbytezeichen und einem kleinen PATCH an großem Bestand; F4 mit einer gemeinsamen Fallmatrix gegen Server und Testersatz; bestehende Tests bleiben grün.

**Ergebnis:** DEC-130, Migration V0061, Verträge `contracts/projects.openapi.yaml` 0.2.1 und `contracts/requirements.openapi.yaml` 0.3.1, Beschreibung in backend/README.md unter „Nachbesserung (TASK-100, DEC-130)“. F1: Projektdetail und gespeicherte Konfigurationsversionen nennen `requirementFields` nur bei `manageable`. F2: Die Personenauswahl öffnet sich auch über ein beschreibbares aktives eigenes Personenfeld, ohne `owner` zu öffnen; die Oberfläche zeigt einen Ladefehler mit „Erneut versuchen“. F3: Grenze von 4 MiB für die Werte je Revision, `customFields.too_large` (400) vor dem Schreiben. F4: Der Testersatz prüft und kanonisiert die Werte wie der Server; die Fallmatrix contracts/cases/requirement-custom-values.json (34 Fälle) läuft gegen beide Wege. Hinweis H1 der Prüfung von TASK-098 bleibt nach DEC-128 (a).

**Prüfungen:** Backend lokal mit PostgreSQL 16 (589 Tests), darunter `theProjectViewNamesCustomFieldsOfRequirementsOnlyToItsAdministration`, `aWritablePersonFieldOpensTheChoiceOfPersonsButNotTheOwner`, `theLargestPermittedValuesFitAndASmallChangeOnTopWorks` und `RequirementCustomSizeTest`; `npm run verify` und Browsertests 261/261. CI auf PR #293 grün.

**Review:** Getrennte Claude Prüfung statt Codex auf Holgers Wunsch, Sitzung claude-20261111-requirements-review-01 ([Bericht](docs/REVIEW_TASK-100_PR-293.md)): „abnehmen“, F1 bis F4 wirksam behoben, Hinweise N1 bis N3; N1 behoben mit TASK-101.

**Abnahme:** Holger, 2026-11-11, auf der Entscheidungskarte zur Abnahme von Paket A13 mit „Ja, abnehmen“, zusammen mit TASK-096 bis TASK-099 und TASK-101; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): N2, die Fallmatrix prüft nur neue Werte an einer frischen Anforderung (nicht deaktivierte Felder und Optionen, kanonisch unveränderte Werte, deaktivierte Konten und Portalkonten als Person, `customFields.too_large`); N3, die Antwort 400 `customFields.too_large` ist nur als Unittest von `customFits` belegt, weil gültige Konfigurationen die Grenze nicht erreichen.

**Referenz:** Reservierung #292 (8bb860e), Ergebnis #293 (cb1d463), Prüfbericht #294 (3f2007f); verknüpft mit TASK-098, TASK-101 und DEC-130.

## TASK-099 Befunde der Codex Nachprüfung von TASK-096 beheben (A13)

**Bezug:** REQ-REQ-001, REQ-REQ-002, REQ-ACL-004; DEC-126, DEC-129. **Verantwortlich:** claude-20261110-requirements-01. **Abgeschlossen:** 2026-11-11.

**Abnahmekriterien:** R1 mit Unittests für `[K1, Neu, K2]` und `[Neu, K1, K2]` und einem Browsertest bis zum gespeicherten Ergebnis; R2 mit Backendtest und Testersatz für Konten ohne Feldleseregel und nur mit `owner`; N1 mit den drei Paritätsfällen des Berichts gegen Server und Testersatz; bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-129, ohne Migration und ohne Vertragsänderung. R1: „Meine Eingaben behalten“ erhält die selbst gewählte Stelle eines neuen Kriteriums (`frontend/src/pages/requirementCriteria.ts`). R2: Das Anlegen nennt seine Person in `editors` nur, wenn der Aufrufer mindestens ein Inhaltsfeld lesen darf. N1: Der Testersatz prüft die Beschreibung über die Dokumentstruktur. Nach der Nachprüfung im selben PR S1, S2, M1 und M2: Der Testersatz bildet `WikiDocument.check` und `RichText.check` mit Normalisierung, Fehlerreihenfolge und den Leerzeichenregeln von Java nach.

**Prüfungen:** Drei neue Unittests der Kriterienübernahme, Browsertests bis zum gespeicherten Ergebnis und mit den Gegenbeispielen der Nachprüfung, Paritätsfälle in `RequirementApiTest` und `requirements.test.mjs`. CI auf PR #288 und #289 grün.

**Review:** Die Befunde stammen aus der Codex Nachprüfung codex-20261110-requirements-rereview-01 ([Bericht](docs/REVIEW_TASK-096_PR-286_NACHPRUEFUNG.md)). Nachprüfung codex-20261110-requirements-rereview-02 ([Bericht](docs/REVIEW_TASK-099_PR-288.md)): R1 und R2 behoben, S1, S2, M1 und M2 zum Testersatz, im selben PR behoben (#289); danach ohne weitere Nachprüfung abgenommen.

**Abnahme:** Holger, 2026-11-11, auf der Entscheidungskarte zur Abnahme von Paket A13 mit „Ja, abnehmen“, zusammen mit TASK-096 bis TASK-098, TASK-100 und TASK-101; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): keine.

**Referenz:** Reservierung #287 (4d3c978), Ergebnis #288 (0b7e233), Nachbesserung #289 (4eaf75f); verknüpft mit TASK-096 und DEC-129.

## TASK-098 Eigene Felder für Anforderungen (A13 Teil 3)

**Bezug:** REQ-REQ-001, REQ-ACL-004; TASK-044; DEC-128. **Verantwortlich:** claude-20261110-requirements-01. **Abgeschlossen:** 2026-11-11.

**Abnahmekriterien:** Ein veröffentlichtes eigenes Feld erscheint an Anforderungen und folgt den Feldrechten, seine Änderung nach Freigabe erzeugt eine neue Revision; ein leeres Pflichtfeld verhindert den Übergang nach Zur Prüfung mit 400 und Nennung des Felds; die Demo zeigt Freigabe, neue Revision und Revisionshinweis am Ticket; Migration, Vertrag gegen Routen, Backend Tests, Browser Tests für Konfiguration und Anforderung.

**Fachliche Regeln** (von Holger am 10. November 2026 bestätigt):
1. Eigene Felder für Anforderungen haben dieselben Typen wie bei Tickets und werden mit der Projektkonfiguration entworfen und veröffentlicht.
2. Eigene Felder zählen als inhaltlich, erscheinen in Historie, Vergleich und Freigabedialog und folgen den Feldrechten. Pflichtfelder gelten beim Übergang nach Zur Prüfung.
3. Das Vorführimage erhält im Demoprojekt die Beispielanforderung „Kunden sehen den Stand ihrer freigegebenen Supportanfragen“ mit drei Kriterien, Revision 1 freigegeben und Revision 2 im Entwurf, verknüpft mit einem Ticket auf Revision 1 und mit der Wikiseite „Serviceanfrage ergänzen“.

**Ergebnis:** DEC-128 mit den von Holger bestätigten Auslegungen (a) bis (e), Migration V0060 (Werte je Revision in `requirement_revision.custom`), Verträge `contracts/requirements.openapi.yaml` 0.3.0, `contracts/projects.openapi.yaml` 0.2.0 und `contracts/permissions.openapi.yaml` 0.5.0, Feldregeln `custom.<schlüssel>` des Ressourcentyps `requirement`, Bereich „Eigene Felder der Anforderungen“ im Konfigurationseditor, Felder in Bearbeitung, Ansicht, Freigabedialog, Revision, Vergleich und Historie sowie die Beispielanforderung ANF-1 im Demoprojekt HELP. Die Befunde der Codex Prüfung sind mit TASK-100 und TASK-101 behoben.

**Prüfungen:** Backend Tests der eigenen Felder, Pflichtfelder und Feldrechte, Vertrag gegen Routen, Browsertests für Konfiguration und Anforderung, Unittest der Demodaten. CI auf PR #291 grün. Die Codex Prüfung bestätigte zusätzlich mit einer lokalen Demo gegen den echten Server ANF-1 mit Revision 1 freigegeben, Revision 2 im Entwurf und den Hinweis „Neuere Revision 2 vorhanden“ an HELP-1.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261110-requirements-fields-01 ([Bericht](docs/REVIEW_TASK-098_PR-291.md)): „nachbessern“ mit F1 bis F4, H1 und H2; F1 bis F4 behoben mit TASK-100, H1 bleibt nach DEC-128 (a) und DEC-130.

**Abnahme:** Holger, 2026-11-11, auf der Entscheidungskarte „Nimmst du das Paket A13 mit den Auslegungen DEC-126 bis DEC-128 ab?“ mit „Ja, abnehmen“; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): H2 der Codex Prüfung, das gepinnte PostgreSQL 18.6, das Lifecycle Skript und das Vorführimage liefen in jener Prüfung nicht lokal, sondern nur in CI; weitere Feldtypen, Formulare, Automationen, eigene Felder in Liste und Filtern, Suche über Anforderungen (A14).

**Referenz:** Reservierung #285 (3f186a7), Ergebnis #291 (3e729f5); verknüpft mit TASK-096, TASK-097, TASK-100 und DEC-128.

## TASK-097 Verknüpfungen von Anforderungen mit Tickets und Wikiseiten (A13 Teil 2)

**Bezug:** REQ-REQ-003, REQ-ACL-004; ACC-006; DEC-127. **Verantwortlich:** claude-20261110-requirements-01. **Abgeschlossen:** 2026-11-11.

**Abnahmekriterien:** ANF-17 Revision 1 ist mit DEV-42 verknüpft, nach Revision 2 bleibt DEV-42 auf Revision 1 und zeigt den Hinweis, bis es ausdrücklich umgestellt wird; ein erledigtes Ticket ändert weder Freigabe noch Status der Anforderung (F-14); ohne Leserecht auf Ticket oder Anforderung erscheint die Verknüpfung nicht und wird nicht gezählt, eine verknüpfte Wikiseite ohne Leserecht erscheint nur als „Seite nicht verfügbar“ ohne Titel (angepasst nach Holgers Wahl vom 11. November 2026, siehe unten); Migration, Vertrag gegen Routen, Backend Tests, Browser Tests an Anforderung und Ticket.

**Fachliche Regeln** (von Holger am 10. November 2026 bestätigt):
1. Eine Anforderung lässt sich mit Tickets desselben Projekts verknüpfen, jede Kombination einmal. Die Verknüpfung bezieht sich auf eine Revision, beim Anlegen auf die neueste. Bei einer neueren Revision zeigen Ticket und Anforderung „Neuere Revision n vorhanden“; erst eine ausdrückliche Umstellung bindet das Ticket an sie.
2. Verknüpfen und Lösen mit `requirement.edit` an der Anforderung und `ticket.read` am Ticket. Sichtbar nur für Personen, die beide Seiten lesen dürfen; nicht lesbare Gegenstücke werden weder gezeigt noch gezählt. Verknüpfen ändert weder Status noch Version des Tickets und steht in beiden Historien.
3. Die Anforderung zeigt ihre lesbaren Tickets mit deren Status, etwa „3 Tickets, davon 2 erledigt“. Ein erledigtes Ticket gibt nie frei und erklärt die Anforderung nie für erfüllt.
4. Eine Anforderung lässt sich mit Wikiseiten desselben Projekts verknüpfen; gezeigt wird der veröffentlichte Titel in der Oberflächensprache für Personen mit `wiki.read`, sonst „Seite nicht verfügbar“ ohne Titel. Kein Revisionsbezug.
5. Das Ticket erhält ein Feld „Anforderungen“ mit den lesbaren verknüpften Anforderungen, ihrer Revision und dem Hinweis auf neuere Revisionen; verknüpfen ist von beiden Seiten möglich.

**Ergebnis:** DEC-127 mit den von Holger bestätigten Auslegungen (a) bis (f), Migration V0059, Dienst `RequirementLinks`, Vertrag `contracts/requirements.openapi.yaml` 0.2.0, Feld `requirements` in der Tickethistorie, Abschnitt „Verknüpfungen“ an der Anforderung mit Revision, Hinweis, Umstellen und Zählung „n Tickets, davon m erledigt“, Abschnitt „Anforderungen“ am Ticket mit Suche und Verknüpfen. Zum Widerspruch zwischen Regel 4 und dem ursprünglichen Abnahmekriterium 3 (Befund F1 der Codex Prüfung) hat Holger am 11. November 2026 „Platzhalter ohne Titel (Regel 4)“ gewählt; das Kriterium ist oben entsprechend gefasst, die Umsetzung bleibt unverändert.

**Prüfungen:** Backend Tests zu Verknüpfen, Lösen, Umstellen mit 412, Zählung, Rechten beider Seiten, Historien und unveränderten Versionen, Vertrag gegen Routen, Browsertests an Anforderung und Ticket. CI auf PR #290 grün.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261110-requirements-links-01 ([Bericht](docs/REVIEW_TASK-097_PR-290.md)): „Abnahme zurückstellen“ wegen F1, der fachlichen Abweichung, die Holger mit der Wahl oben entschieden hat. Die Hinweise H1 bis H3 halten fest, dass Codex Implementierung, Konkurrenz, Rechte, Migration und Oberfläche nicht im Einzelnen geprüft hat; eine vollständige unabhängige Implementierungsprüfung von TASK-097 liegt damit nicht vor. Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-11-11, auf der Entscheidungskarte „Nimmst du das Paket A13 mit den Auslegungen DEC-126 bis DEC-128 ab?“ mit „Ja, abnehmen“ und zu F1 mit „Platzhalter ohne Titel (Regel 4)“ (nach einem korrigierten Fehlklick im Thread); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): H1 bis H3 der Codex Prüfung als nachholbare unabhängige Implementierungsprüfung; projektübergreifende Verknüpfungen, Git Objekte (A15), Abnahme je Kriterium und Beziehungen zwischen Anforderungen.

**Referenz:** Reservierung #285 (3f186a7), Ergebnis #290 (c11cf7b); verknüpft mit TASK-096, TASK-098 und DEC-127.

## TASK-096 Anforderungen mit Kriterien, Revisionen und Freigabe (A13 Teil 1)

**Bezug:** REQ-REQ-001, REQ-REQ-002, REQ-ACL-004; DEC-030, DEC-126; OPEN-021; ACC-006. **Verantwortlich:** claude-20261110-requirements-01. **Abgeschlossen:** 2026-11-11.

**Abnahmekriterien:** Die Beispielanforderung „Kunden sehen den Stand ihrer freigegebenen Supportanfragen“ lässt sich mit prüfbaren Kriterien erfassen, zur Prüfung geben und freigeben (REQ-REQ-001, REQ-REQ-002); ein neues Kriterium nach der Freigabe erzeugt eine ungeprüfte Revision, die alte Freigabe mit Person, Zeit und Fassung bleibt sichtbar und wird nicht übertragen (F-13, DEC-030); eine Freigabe auf veralteter Version erhält 412, ohne Leserecht auf ein Inhaltsfeld keine Freigabe; ohne `requirement.read` keine Anforderung, ohne Leserecht eines Felds weder Wert noch Historie noch Vergleich dieses Felds; Migration, Vertrag gegen Routen, Backend Tests, Browser Tests für Liste, Bearbeitung, Konflikt, Freigabe, Historie und Vergleich.

**Fachliche Regeln** (von Holger am 10. November 2026 bestätigt):
1. Eine Anforderung gehört zu genau einem Projekt. Jedes Projekt zählt seine Anforderungen eigenständig, angezeigt als „ANF-17“ neben dem Projekt; die Kennung ändert sich nie.
2. Feste Felder: Titel (1 bis 200 Zeichen), Beschreibung, Verantwortliche Person (optional, internes Mitglied des Projekts, kein Portalkonto), Priorität niedrig, normal, hoch oder kritisch (Vorgabe normal) und Status.
3. Die Beschreibung nutzt Editor und vom Server geprüftes Format des Wikis ohne Bilder.
4. Abnahmekriterien sind eine geordnete Liste von 0 bis 50 Klartexten mit 1 bis 2000 Zeichen und fester Kennung innerhalb der Anforderung (K1, K2, nie neu vergeben), Reihenfolge per Ziehen und per Tastatur änderbar. Zur Prüfung geben setzt mindestens ein Kriterium voraus.
5. Fester Ablauf: Entwurf nach Zur Prüfung; Zur Prüfung nach Freigegeben oder mit Pflichtbegründung zurück nach Entwurf; jeder Stand nach Verworfen und von dort zurück nach Entwurf. Nicht je Projekt konfigurierbar.
6. Speichern im Entwurf ändert die laufende Revision und schreibt einen Historieneintrag. Erst die erste inhaltliche Änderung nach einer Freigabe öffnet Revision n+1 als Entwurf; die freigegebene Revision bleibt unverändert lesbar, angezeigt als „Revision 1 freigegeben, Revision 2 in Bearbeitung“.
7. Inhaltlich sind Titel, Beschreibung, Kriterien, Priorität und eigene Felder. Verantwortliche Person, Verknüpfungen und Verwerfen sind organisatorisch: keine neue Revision, aber ein Historieneintrag.
8. Der Freigabedialog zeigt die Revision mit allen Inhalten und gibt genau diese frei (If-Match, sonst 412). Freigebende Person, Zeitpunkt und Revision bleiben unveränderlich erhalten. Wer ein Inhaltsfeld nicht lesen darf, kann nicht freigeben (403).
9. Vier Augen werden nicht erzwungen; der Dialog nennt, wer die Revision bearbeitet hat.
10. `requirement.read` liest Anforderungen und Historie; `requirement.edit` legt an, bearbeitet, gibt zur Prüfung, verwirft und stellt wieder her; `requirement.approve` gibt frei und gibt zurück. Feldrechte je Feld über die Rechteverwaltung für den Ressourcentyp `requirement`. Portalkonten erhalten keine Anforderungsrechte.
11. Jede Änderung sendet die bekannte Version mit If-Match (428, 412); die eigene Eingabe bleibt erhalten, der neuere Stand erscheint mit markierten Unterschieden daneben.
12. Die Historie nennt Anlegen, Feldänderungen, Kriterienänderungen, Statuswechsel mit Begründung, Freigaben und neue Revisionen mit Person und Zeit; Einträge zu nicht lesbaren Feldern bleiben verborgen.
13. Zwei Revisionen lassen sich vergleichen: Felder einzeln, Kriterien nach Kennung, Beschreibung nach Blöcken; nur lesbare Felder.
14. Die Projektliste zeigt Kennung, Titel, Status, Revision, Priorität, Verantwortliche Person und Freigabestand, filterbar nach Status, Priorität, Verantwortlicher Person und Titeltext, sortiert nach Kennung, seitenweise.
15. Kein Löschen; verworfene Anforderungen bleiben mit Historie über einen Filter erreichbar.

**Ergebnis:** DEC-126 mit den von Holger bestätigten Auslegungen (a) bis (e) und seiner Wahl zu H3 („Ja, nach lesbaren Feldern“), Modul `requirements`, Migration V0058, Verträge `contracts/requirements.openapi.yaml` 0.1.0 und `contracts/permissions.openapi.yaml` 0.4.0 mit dem Ressourcentyp `requirement`, Seite „Anforderungen“ mit Liste, Filtern, Bearbeitung, Kriterien per Ziehen und Tastatur, Konflikt mit markierten Unterschieden, Freigabedialog, Zurückgeben, Verwerfen, Wiederherstellen, Historie und Vergleich sowie Feldregeln für Anforderungen in Gruppen und Projektrechten. Beschreibung in backend/README.md unter „Anforderungen (TASK-096)“. Nach der Codex Prüfung im selben PR F1 bis F7 und H1 bis H3 behoben; die Befunde der Nachprüfung mit TASK-099.

**Prüfungen:** `RequirementApiTest` (Ablauf, Revisionen, Freigabe mit 412 und 403, Feldrechte in Wert, Historie und Vergleich, Konflikte), Vertrag gegen Routen, Unittests der Kriterienübernahme, Browsertests für Liste, Bearbeitung, Konflikt, Freigabe, Historie und Vergleich. CI auf PR #286 grün. Die Codex Prüfung bestätigte den vollständigen Backendlauf ohne Umgehung der Rechte oder Überschreiben einer freigegebenen Revision.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261110-requirements-review-01 ([Bericht](docs/REVIEW_TASK-096_PR-286.md)): „nachbessern“ mit F1 bis F7 und H1 bis H3, im selben PR #286 behoben. Nachprüfung codex-20261110-requirements-rereview-01 ([Bericht](docs/REVIEW_TASK-096_PR-286_NACHPRUEFUNG.md)): R1, R2 und N1, behoben mit TASK-099.

**Abnahme:** Holger, 2026-11-11, auf der Entscheidungskarte „Nimmst du das Paket A13 mit den Auslegungen DEC-126 bis DEC-128 ab?“ mit „Ja, abnehmen“, zusammen mit TASK-097 bis TASK-101; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Suche über Anforderungen (A14), Git Objekte (A15), KI (A16), Portal, formale Stände und Änderungsanträge (REQ-REQ-004), Testfälle, Beziehungen zwischen Anforderungen, Import und Export, Kommentare, endgültiges Löschen, Verschieben in ein anderes Projekt, Bilder in der Beschreibung und eine Vier Augen Pflicht.

**Referenz:** Reservierung #285 (3f186a7), Ergebnis #286 (4a27aad); verknüpft mit TASK-097 bis TASK-099 und DEC-126.

## TASK-095 Befunde der Codex Nachprüfung von TASK-094 beheben (A12)

**Bezug:** REQ-DOC-003, REQ-I18N-001; DEC-124, DEC-125. **Verantwortlich:** claude-20261110-wikifix-01. **Abgeschlossen:** 2026-11-10.

**Abnahmekriterien:** R1 mit Browsertests in Deutsch und Englisch (Wechsel mit geöffneter Revision und Vergleich, verspätete Antwort), die ohne die Behebung fehlschlagen würden; N1 mit Paritätsfällen gegen Server und Testersatz, N2 mit gehaltener Sperre in `WikiApiTest`; bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-125, ohne Migration und ohne Vertragsänderung. Die Historie ist an Seite und Fassung gebunden und beginnt nach einem Wechsel der Fassung, etwa mit der Oberflächensprache, neu; Ansehen und Vergleichen werten nur die Antwort der letzten Anfrage aus; der Revisionsinhalt trägt die Sprache seiner Revision, der Historienvergleich die Sprache der Fassung (R1). Der Testersatz prüft die Sprache einer neuen Fassung vor der Seite wie der Server (N1). `concurrentLanguageChangesStaySeparate` hält die Zeilensperre der Seite, bis PostgreSQL alle Anfragen wartend zeigt (N2).

**Prüfungen:** Backend `verify` lokal mit PostgreSQL 16 (565 Tests), darunter der neue Fall `theLanguageOfANewVersionIsCheckedBeforeThePage`; `npm run verify` und Browsertests 233/233 mit zwei neuen R1 Fällen, die mit dem Stand vor der Behebung fehlschlagen. CI auf PR #283 grün.

**Review:** Der Befund stammt aus der Codex Nachprüfung codex-20261109-wiki-review-03 ([Bericht](docs/REVIEW_TASK-094_NACHPRUEFUNG.md)); die Behebung hat Holger ohne weitere Nachprüfung abgenommen.

**Abnahme:** Holger, 2026-11-10, im Thread zu Paket A12 mit „abgenommen“, zusammen mit TASK-093 und TASK-094; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): keine.

**Referenz:** Reservierung mit Nachprüfungsbericht #282 (553bdf8), Ergebnis #283 (65a2523); verknüpft mit TASK-094 und DEC-125.

## TASK-094 Sprachfassungen im Wiki (A12 Teil 2)

**Bezug:** REQ-DOC-003, REQ-I18N-001; OPEN-011; DEC-033, DEC-124. **Verantwortlich:** claude-20261109-wiki-01. **Abgeschlossen:** 2026-11-10.

**Abnahmekriterien:** Eine deutsche Seite ohne Übersetzung ist vollständig nutzbar (W01); ist die gewünschte Sprache nur Entwurf, erhalten Leser ausschließlich eine veröffentlichte Rückfallfassung mit Sprachhinweis (W08); nach neuer Veröffentlichung der Ausgangsfassung bleibt die Übersetzung erhalten und zeigt den Hinweis (W07); Migration, Vertrag gegen Routen, Backend Tests, Browser Tests in Deutsch und Englisch.

**Fachliche Regeln** (von Holger am 9. November 2026 bestätigt):
1. Sprachen sind Deutsch und Englisch. Die erste Fassung ist die Ausgangssprache; eine weitere Fassung ist freiwillig und hat eigenen Titel, Entwurf, Revisionen und Veröffentlichung. Eine rein deutsche Seite ist vollständig nutzbar.
2. Leser erhalten die veröffentlichte Fassung in ihrer Oberflächensprache, sonst die veröffentlichte Ausgangssprache, sonst die andere veröffentlichte Fassung, jeweils mit sichtbarem Sprachhinweis. Entwürfe sind nie Rückfallinhalt, ihr Bestehen wird Lesern nicht verraten.
3. Eine Fassung merkt sich die übersetzte Revision der anderen Sprache. Wird die Ausgangsfassung danach neu veröffentlicht, sehen Personen mit `wiki.edit` „Ausgangsfassung wurde geändert“ mit Vergleich, Leser einen dezenten Hinweis.
4. Das Vorführimage erhält im Demoprojekt einen kleinen Seitenbaum mit der Seite „Serviceanfrage ergänzen“, veröffentlicht auf Deutsch, mit englischem Entwurf.

**Ergebnis:** DEC-124, Migration V0057 (`wiki_revision.source_revision`, Ereignis `translated`), Vertrag `contracts/wiki.openapi.yaml` Version 0.2.1 (Parameter `language`, `POST /wiki/pages/{pageId}/languages`, `fallback`, `languages`, `translation`, `sourceRevision`). Oberfläche mit Sprachleiste, Sprachhinweis, Hinweis für Leser, „Ausgangsfassung wurde geändert“ mit Vergleich und Abgleich beim Speichern; Demoseiten „Helpdesk Handbuch“ und „Serviceanfrage ergänzen“ im Projekt HELP mit englischem Entwurf. Nach der Codex Prüfung erfahren Leser von einer unveröffentlichten Ausgangsfassung weder Sprache noch Übersetzungsbeziehung, die Seite folgt der Oberflächensprache, ein offener Editor behält Fassung und Eingabe, und der Ausgangsvergleich nennt einen geänderten Titel und gilt nur für sein Revisionspaar. Abweichung zu Regel 3: Nach der erweiterten Regel 3 von TASK-093 sehen auch Personen mit nur `wiki.publish` den Hinweis mit Vergleich, ohne abgleichen zu können.

**Prüfungen:** `WikiApiTest` (W01, W07, W08, Anlegen der Fassung mit 409, 400, 403, 404, Leserschutz für beide Ausgangssprachen, nur `wiki.publish`, alte Revisionen, gleichzeitiges Anlegen und Speichern je Sprache), `WikiContractTest` mit 16 Routen, Browsertests in Deutsch und Englisch, Unit Test der Demoseiten; das Demowerkzeug lief gegen ein frisch gestartetes Backend mit PostgreSQL 16. CI auf PR #281 grün.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261109-wiki-review-02 ([Bericht](docs/REVIEW_TASK-094_PR-281.md)): „nachbessern“ mit F1 bis F4 und H1 bis H4, im selben PR #281 behoben. Nachprüfung codex-20261109-wiki-review-03 ([Bericht](docs/REVIEW_TASK-094_NACHPRUEFUNG.md)): R1, N1 und N2, behoben mit TASK-095.

**Abnahme:** Holger, 2026-11-10, im Thread zu Paket A12 mit „abgenommen“, zusammen mit TASK-093 und TASK-095; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): weitere Sprachen, automatische oder KI Übersetzung, Wikisuche (A14) und Wiki im Kundenportal.

**Referenz:** Reservierung #280 (6bf37ed), Ergebnis #281 (042b738); verknüpft mit TASK-093, TASK-095 und DEC-124.

## TASK-093 Wikiseiten mit Entwurf, Veröffentlichung und Historie (A12 Teil 1)

**Bezug:** REQ-DOC-001, REQ-DOC-002, REQ-DOC-004; OPEN-011; DEC-033, DEC-123. **Verantwortlich:** claude-20261109-wiki-01. **Abgeschlossen:** 2026-11-10.

**Abnahmekriterien:** Ein gespeicherter Entwurf ändert die Leserfassung nicht, nur eine Veröffentlichung mit aktueller Version macht ihn lesbar (W03, W04, W06); zwei Bearbeitungen auf gleicher Grundlage ergeben 412 für die zweite ohne Überschreiben und mit erhaltener Eingabe (W05); die Beispielseite bleibt nach dreimaligem Bearbeiten strukturell erhalten, Skripte, freies HTML und externe Bilder werden abgewiesen oder entfernt (W02, W10); Leserechte für Seiten, Bilder, Verweistitel, Entwürfe und Historie (W09), Umbenennen und Verschieben erhalten Verweise (W11); Migration, Vertrag gegen Routen, Backend und Browser Tests.

**Fachliche Regeln** (von Holger am 9. November 2026 bestätigt):
1. Jedes Projekt hat ein Wiki; ein eigenes Unternehmenswiki gibt es nicht.
2. Eine Seite hat höchstens eine Elternseite im selben Projekt, höchstens 6 Ebenen tief, Geschwister alphabetisch nach Titel. Seiten haben eine feste Kennung; Umbenennen und Verschieben im Baum ändern keinen Verweis.
3. `wiki.read` liest veröffentlichte Seiten; `wiki.edit` liest Entwürfe und Historie, legt Seiten an, bearbeitet und verschiebt; `wiki.publish` liest ebenfalls Entwürfe und Historie, veröffentlicht, nimmt zurück, archiviert und stellt wieder her (ergänzt durch Holgers Wahl „Ja, Regel erweitern“ vom 9. November 2026 zu F5 der Codex Prüfung). Kein Vier Augen Verfahren. Portalkonten erhalten keine Wikirechte.
4. Titel mit 1 bis 200 Zeichen, nicht eindeutig erzwungen.
5. Je Seite und Sprache gibt es einen gemeinsamen Entwurf. „Entwurf speichern“ erzeugt eine neue Revision; Revisionen werden nie überschrieben. Kein automatisches Speichern; Speicherzustand sichtbar, Warnung beim Verlassen mit ungespeicherten Änderungen.
6. Speichern und Veröffentlichen senden die bekannte Version mit If-Match; ist der Entwurf neuer, lehnt der Server mit 412 ab. Die eigene Eingabe bleibt erhalten, daneben erscheint der neuere Entwurf mit markierten Unterschieden. Keine Sperren, keine automatische Zusammenführung.
7. Der Veröffentlichungsdialog zeigt Revision, Sprache und Leserkreis und veröffentlicht genau diese Revision. Leser sehen bis dahin die bisherige Veröffentlichung. „Veröffentlichung zurücknehmen“ entfernt die Leserfassung und behält die Historie.
8. Die Historie listet alle Revisionen mit Person, Zeit und Kennzeichen „veröffentlicht“. Eine alte Revision lässt sich ansehen, mit einer anderen nach Blöcken vergleichen und als neuer Entwurf übernehmen, der erneut veröffentlicht werden muss.
9. Eine archivierte Seite verschwindet für Leser und aus dem Baum, bleibt mit Historie für `wiki.publish` sichtbar und lässt sich wiederherstellen; Unterseiten wandern zur nächsthöheren Ebene.
10. Anlegen, Speichern, Veröffentlichen, Zurücknehmen, Archivieren und Wiederherstellen stehen mit Person und Zeit in der Seitenhistorie.
11. Editor Tiptap 3 nur mit freien Paketen unter MIT Lizenz, ohne kostenpflichtige Erweiterungen und Clouddienst. Gespeichert wird das strukturierte JSON mit Schemaversion; der Server prüft erlaubte Elemente, Größen und Verweise selbst und erzeugt daraus die Leseansicht.
12. Elemente: Absätze, Überschriften in drei Stufen, fett, kursiv, Code im Text, geordnete und ungeordnete Listen, Tabellen mit Kopfzeile, Links, Bilder mit Alternativtext, Zitate, Codeblöcke, Trennlinien. Tastaturbedienung mit sichtbarem Fokus. Kein freies HTML, keine Skripte, keine Fremdinhalte.
13. Links nur https, http und mailto sowie Verweise auf Wikiseiten desselben Projekts; ein Verweis auf eine archivierte oder nicht lesbare Seite zeigt „Seite nicht verfügbar“ ohne Titel.
14. Bilder als PNG, JPEG oder WebP bis 5 MB, keine SVG Dateien, im vorhandenen Dateispeicher, ausgeliefert mit dem Leserecht der Seite; Entwurfsbilder nur mit `wiki.edit` oder `wiki.publish`. Externe Bilder werden nie nachgeladen.
15. Beim Einfügen bleiben erlaubte Elemente erhalten, andere werden zu Text, mit Hinweis auf Entferntes. Eine Revision höchstens 1 MB und 50 Bilder; der Server nennt die Grenze mit 400.

**Ergebnis:** DEC-123 mit Nachtrag zu F5, Migrationen V0055 (`file_image`) und V0056 (Wikitabellen), Vertrag `contracts/wiki.openapi.yaml`, Port `files.ImageStore`, Oberfläche „Wiki“ mit Tiptap 3.32.0 (nur MIT Pakete), Beschreibung in backend/README.md unter „Wiki (TASK-093)“. Nach der Codex Prüfung bleiben Eingaben während des Speicherns erhalten, der Blockvergleich erkennt Marken, Linkziele, Bilder und Attribute, ein unveränderter Entwurf gilt als gespeichert, Listen und Steuerzeichen in Links werden wie vom Server behandelt; F5 wurde mit Holgers Wahl „Ja, Regel erweitern“ zur Regel.

**Prüfungen:** `WikiApiTest` (gleichzeitige Speicherungen mit genau einer neuen Revision, dreimaliges Bearbeiten, fremde Inhalte, Rechte für Seiten, Bilder und Verweise, Portalkonten, Baumregeln, Übernahme alter Revisionen), `WikiContractTest`, Unit Tests des Blockvergleichs und der Wiki Routen, Browsertests für Leser, Anlegen und Veröffentlichen, Konflikt, Einfügefilter, Historie, Archiv und Bilder. CI auf PR #278 und #279 grün.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261109-wiki-review-01 ([Bericht](docs/REVIEW_TASK-093_PR-278.md)): „nachbessern“ mit F1 bis F5, H1 und H2; F1 bis F4, H1 und H2 im selben PR #278 behoben, F5 als Regel übernommen (#279).

**Abnahme:** Holger, 2026-11-10, im Thread zu Paket A12 mit „abgenommen“, zusammen mit TASK-094 und TASK-095; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Hochgeladene, nie gespeicherte Bilder bleiben bis zu den Aufbewahrungsregeln im Dateispeicher; die Konfliktansicht vergleicht nach Blöcken, nicht nach Wörtern; Suche, Portal, KI, Import und Export, Kommentare und endgültiges Löschen bleiben außerhalb von A12.

**Referenz:** Reservierung #277 (e223ce2), Ergebnis #278 (de16aa5), Regelnachtrag #279 (df4cfb2); verknüpft mit TASK-094, TASK-095 und DEC-123.

## TASK-091 Befunde der Nachprüfung von TASK-088 beheben

**Bezug:** REQ-HD-002, REQ-TKT-005; DEC-097, DEC-118, DEC-121. **Verantwortlich:** claude-20261108-newanswersfix-02. **Abgeschlossen:** 2026-11-09.

**Abnahmekriterien:** R1 mit Browsertest in Deutsch; R2 mit API und Migrationstests gegen die echte Datenbank, die ohne die jeweilige Prüfung im Code fehlschlagen würden; bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-121, ohne Migration. Die Liste „Neue Kundenantworten“ zeigt beim Laden Überschrift und Ladeanzeige mit `aria-busy`; ladend, leer (Abschnitt ausgeblendet) und fehlgeschlagen (Fehler mit „Erneut versuchen“) sind unterscheidbar (R1). `NewAnswersMigrationTest` prüft das Upgrade über V0052 ohne nachträglich neue Antworten; `HelpdeskApiTest` prüft gleichzeitiges Markieren mit genau 200 und 412, einer Versionserhöhung und einem Audit, Anhängen und Markieren in beiden Reihenfolgen unter gehaltener Sperre und den Projektwechsel zwischen erster Prüfung und Ticketsperre, jeweils mit nachgewiesenen Wartezuständen (R2). Der bestehende Browsertest aus TASK-088 wartet seit B1 der Prüfung auf das Ausblenden der leeren Liste.

**Prüfungen:** Backend vollständig gegen PostgreSQL 16 lokal (545 Tests), Gegenproben: ohne die zweite Prüfung unter der Ticketsperre und mit einem Nachfüllen in V0052 schlagen die Tests fehl. Frontend `npm run verify` und Browsertests 210 von 210 nach B1, der betroffene Test zehnmal einzeln grün. CI auf PR #269 und PR #272 grün.

**Review:** Getrennte Prüfung durch Claude an Stelle von Codex, Sitzung claude-20261108-newanswersfix-review-01 ([Bericht](docs/REVIEW_TASK-091_PR-269.md), PR #272): R1 und R2 wirksam behoben, Befund B1 [P3] (Browsertest zählte die Liste während des Ladens) nach Holgers „B1 noch beheben“ im selben PR behoben, danach Empfehlung „abnehmen“. Die Prüfung ist von einer anderen Sitzung als der des Autors, aber nicht von einem anderen Modell.

**Abnahme:** Holger, 2026-11-09, im Thread „Neue Kundenantworten sichtbar machen“ mit „ja“ auf die Empfehlung, TASK-067, TASK-088 und TASK-091 abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): H1 der Prüfung, `lockWaiters()` zählt alle Wartenden der Testdatenbank statt der eigenen Verbindungen; H2, Personen ohne `helpdesk.reply` sehen beim ersten Laden kurz die Ladeanzeige; H3, die englische Ladeanzeige ist nur durch eine Probe belegt; H4, nach „Gesehen“ bleibt die Zeile bis zum Ende des Neuladens bedienbar. Die wechselnden Zeitüberschreitungen der Tag Browsertests (H1 der Nachprüfung von TASK-088) bleiben gesondert.

**Referenz:** Reservierung mit Codex Bericht der Nachprüfung von TASK-088 #266 (0319aeb), Ergebnis #269 (419d8b2), Prüfbericht mit Behebung von B1 #272 (9e77cd9); verknüpft mit TASK-067, TASK-088 und DEC-121.

## TASK-088 Befunde der Prüfung von TASK-067 beheben

**Bezug:** REQ-HD-002, REQ-TKT-005; DEC-097, DEC-118. **Verantwortlich:** claude-20261104-newanswersfix-01. **Abgeschlossen:** 2026-11-09.

**Abnahmekriterien:** F1 und H4 mit API Tests gegen die echte Datenbank; F2 und F3 mit Browsertests einschließlich `document.activeElement`; H2 mit einem Browsertest ohne Kontakt; bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-118, ohne Migration. `AnswerService.seen` prüft nach der Sperre der Mail, dass das Ticket noch im Unternehmen und im Projekt der Mail liegt, einmal vor und einmal unter der geteilten Sperre des Tickets, sonst 404 `helpdesk.message_not_found` ohne Änderung und Audit (F1). Meldung und Fokus liegen in Ticket und Liste an der Überschrift, mit Erfolgsmeldung und eigenem Konflikttext (F2). Ein Ladefehler der Liste zeigt Überschrift, Fehler und „Erneut versuchen“ (F3). Testersatz wie der Server (H1), `answerSeenAllowed` auch ohne Kontakt (H2), 503 mit Retry-After im Vertrag und berichtigte Texte zu V0052 und 36 Routen (H3), Regressionstests (H4). Die Unterscheidung von ladend und leer sowie die dauerhaften Sperr und Upgradetests aus der Nachprüfung ergänzt TASK-091.

**Prüfungen:** Backend vollständig gegen PostgreSQL 16, Browsertests mit Fokus und Meldungen in Liste und Ticket; CI auf PR #261 grün.

**Review:** Getrennte Nachprüfung durch Codex ([Bericht](docs/REVIEW_TASK-088_PR-261.md), PR #266): F1, F2, der Fehlerweg von F3 und H1 bis H3 wirksam; R1 und R2 offen, behoben mit TASK-091.

**Abnahme:** Holger, 2026-11-09, zusammen mit TASK-067 und TASK-091 (siehe TASK-091); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): keine eigenen; siehe TASK-091.

**Referenz:** Reservierung mit Codex Prüfbericht zu TASK-067 #260 (fc167e5), Ergebnis #261 (1a75e5d); verknüpft mit TASK-067, TASK-091 und DEC-118.

## TASK-067 Neue Kundenantworten an bestehenden Tickets sichtbar machen

**Bezug:** REQ-HD-002, REQ-TKT-005; DEC-097, DEC-118, DEC-121. **Verantwortlich:** claude-20261030-newanswers-01. **Abgeschlossen:** 2026-11-09.

**Abnahmekriterien:** Jede durch den Abruf oder durch `…/attach` an ein bestehendes Ticket angehängte Mail ist neu, eröffnende Mails nicht; die Liste der neuen Kundenantworten nennt nur Projekte mit Mitgliedschaft, `helpdesk.reply` und den Leseregeln für `mail` und `contact`, ohne `ticket.read` keine Spur des Tickets; Markieren mit denselben Rechten, versioniert (If-Match) und mit Audit, danach für alle aus der Liste; die Ticketansicht hebt neue Antworten nur mit der Leseregel für `mail` hervor; Migration, Vertrag gegen Routen, Backend und Browser Tests.

**Ergebnis:** DEC-097, Migration V0052 (`joined_at`, `seen_at`, `seen_by` an `helpdesk_message`). `TicketOpener.append` vermerkt das Anhängen für Abruf und `…/attach`. Endpunkte `GET /api/v1/helpdesk/answers` und `POST /api/v1/helpdesk/answers/{id}/seen` mit If-Match, Rechten wie beim Versand und Audit `answer.seen`; die Mails im Ticket tragen `newAnswer` und `version`. Oberfläche: Liste „Neue Kundenantworten“ in der Prüfwarteschlange und hervorgehobene Antwort mit „Gesehen“ im Ticket. Die Befunde der Prüfungen beheben TASK-088 und TASK-091. Beschreibung in backend/README.md, Abschnitt „Neue Kundenantworten (TASK-067)“.

**Prüfungen:** `HelpdeskApiTest.anAnswerThatJoinsATicketIsNewUntilSomeoneMarksItAsSeen` (Liste, Ticketansicht, 403, 404, 428, 412, 409, Audit, Anhängen über die Prüfwarteschlange), Vertrag gegen Routen (36), Browsertests; CI auf PR #221 grün.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-067_PR-221.md), PR #260) mit F1 bis F3 und H1 bis H4, behoben mit TASK-088; Nachprüfungen siehe TASK-088 und TASK-091.

**Abnahme:** Holger, 2026-11-09, zusammen mit TASK-088 und TASK-091 (siehe TASK-091); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): automatisches Wiederöffnen erledigter Tickets als Einstellung je Projekt, Benachrichtigungen (REQ-TKT-005), SLA Bezug und „gesehen“ je Person bleiben außerhalb.

**Referenz:** Reservierung #218 (678fed5), Ergebnis #221 (b4004be); verknüpft mit TASK-088, TASK-091 und DEC-097.

## TASK-090 Befunde der Prüfung von TASK-089 beheben (A17)

**Bezug:** REQ-BRAND-001, REQ-UX-001; DEC-119, DEC-120. **Verantwortlich:** claude-20261102-branding-01. **Abgeschlossen:** 2026-11-09.

**Abnahmekriterien:** T1 und T2 mit Browsertests, die die alte Antwort erst nach einem neueren gespeicherten Stand freigeben und prüfen, dass Name, Logo, Farbe und Version den neueren Stand behalten; ein Test, dass eine Logo Ablage während des Ladens keine Änderung sendet; Hinweise 1 und 2 mit API und Browsertests; bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-120 mit Nachtrag, ohne Migration. Die Seite „Erscheinungsbild“ ändert nach dem Verlassen keinen eigenen Zustand mehr; eine erfolgreiche Antwort erreicht aber weiter den gemeinsamen Auftritt (B1). `BrandProvider.accept` und das eigene Laden des Providers nehmen nie eine ältere Version als die bekannte (`newerOrSame` in `brand.ts`). Alle Schritte der Seite, auch Logo Ablage und Dateiauswahl, laufen über eine gemeinsame Sperre. `AppearanceApiTest.together` hält die Zeile gesperrt, bis `pg_stat_activity` beide Anfragen wartend zeigt, und nennt die Grenze durch `lock_timeout`. Wahrheitswerte und der Vorrang von 415 vor 412 beim Logo sind an Server und Testersatz getestet.

**Prüfungen:** Backend vollständig gegen PostgreSQL 16 lokal grün (545 Tests, `AppearanceApiTest` 25). Frontend `npm test` 84 Tests, `npm run verify`, `npm run test:browser` 210 von 210. Die Browsertests zu T1 und T2 scheitern mit der Seite von main, der Test zu B1 ohne die Behebung. CI auf PR #268 grün.

**Review:** Getrennte Prüfung durch Claude an Stelle von Codex, Sitzung claude-20261108-task090-review-01 ([Bericht](docs/REVIEW_TASK-090_PR-268.md), PR #270): zunächst „nachbessern“ mit B1 (gespeicherte Antwort nach dem Verlassen ging verloren) und drei Hinweisen, nach der Behebung in PR #268 Empfehlung „abnehmen“ mit eigenen Proben P1 bis P5.

**Abnahme:** Holger, 2026-11-09, im Thread zu Paket A17 mit „alles gut“ auf den Vorschlag, TASK-081, TASK-087, TASK-089 und TASK-090 nach grünem CI und der Empfehlung „abnehmen“ der Nachprüfung zusammen abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Ein Sperrablauf am Auftritt endet als 500 statt als wiederholbares 503 (Hinweis 4 der Prüfung). Ein Lesevorgang wird beim Verlassen der Seite nicht abgebrochen; eine Ablage während eines Vorgangs wird ohne eigene Meldung übergangen.

**Referenz:** Reservierung mit Codex Bericht zu TASK-089 #265 (7512d2a), Ergebnis #268 (62007bf), Prüfbericht #270 (da3c1e7); verknüpft mit TASK-089 und DEC-120.

## TASK-089 Befunde der zweiten Nachprüfung von TASK-087 beheben (A17)

**Bezug:** REQ-BRAND-001, REQ-UX-001; DEC-117, DEC-119. **Verantwortlich:** claude-20261102-branding-01. **Abgeschlossen:** 2026-11-09.

**Abnahmekriterien:** S1 mit Browsertests für gleiche Version, Ladefehler und eine danach folgende Bearbeitung eines anderen Teils; S2 und H2 mit Browsertests oder direkten Aufrufen des Testersatzes; H1 mit einem API Test gegen die echte Datenbank; bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-119, ohne Migration. „Aktuellen Stand laden“ nach einem Versionskonflikt liest den Auftritt in der Seite selbst und übernimmt genau diese Antwort für den gescheiterten Teil, auch bei gleicher Version; ein Lesefehler lässt alle Eingaben stehen und bietet „Erneut versuchen“. Der Testersatz antwortet auf falsche JSON Typen und Logotypen wie der Server; ein API Test belegt gleichzeitige Anfragen ohne Änderung und die Ablehnung einer veralteten Version.

**Prüfungen:** Backend vollständig gegen PostgreSQL 16 lokal grün (542 Tests). Frontend `npm run verify`, `npm run test:browser` 205 von 205. CI auf PR #263 grün.

**Review:** Getrennte Prüfung durch Codex, Sitzungen codex-20261106-task089-review-01 und codex-20261108-task089-review-01 ([Bericht](docs/REVIEW_TASK-089_PR-263.md), PR #264 und Nachtrag in #265): S1, S2, H1 und H2 wirksam, aber „nachbessern“ mit T1 und T2 und zwei Hinweisen; alle mit TASK-090 behoben und nachgeprüft.

**Abnahme:** Holger, 2026-11-09, im Thread zu Paket A17 mit „alles gut“ auf den Vorschlag, TASK-081, TASK-087, TASK-089 und TASK-090 nach grünem CI und der Empfehlung „abnehmen“ der Nachprüfung zusammen abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung mit Bericht der zweiten Nachprüfung von TASK-087 #262 (bff7a72), Ergebnis #263 (6f14fd7), Prüfbericht #264 (6719883); verknüpft mit TASK-087, TASK-090 und DEC-119.

## TASK-092 Befunde der Codex Prüfung von TASK-069 beheben (A6)

**Bezug:** REQ-TIME-001, REQ-TIME-002; DEC-099, DEC-122. **Verantwortlich:** claude-20261108-timefix-01. **Abgeschlossen:** 2026-11-09.

**Abnahmekriterien:** F1 bis F3 mit API Tests gegen die echte Datenbank und Browsertests in Deutsch, die ohne die jeweilige Behebung fehlschlagen würden; bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-122, ohne Migration. Anzahl, Gesamtsumme und Summen je Person, Ticket und Leistungsdatum (`perDate`) gelten für alle erlaubten Treffer ohne Obergrenze; nur die Zeilen sind auf 500 und der Export auf 50 000 begrenzt (F1). Buchung und Revision tragen `ticketHidden`; eine Korrektur ohne Ticketnummer behält ein verborgenes Ticket, nur `removeHiddenTicket: true` entfernt es (F2). `mine=true` und `perDate` speisen „Meine Zeiten“ aus Serversummen mit Hinweis auf eine gekürzte Liste (F3). Die bestätigten Abweichungen 412, UTC und „ohne sichtbares Ticket“ stehen in Regeln, DEC-122, Vertrag und README (H1). Nach R1 der Nachprüfung liest `TimeRepository.snapshot` Anzahl, Summen, Tagessummen und Zeilen in einer einzigen SQL Anweisung und damit aus einem Datenstand unter READ COMMITTED; mehr gelesene Zeilen als die Grenze ergeben eine gekürzte Liste beziehungsweise 400 beim Export.

**Prüfungen:** Backend vollständig gegen PostgreSQL 16 lokal (551 Tests), darunter die Mengenränder 500, 501, 50 000 und 50 001, das verborgene Ticket, `mine` mit 501 Wochenbuchungen, Portal und fremde Projekte sowie zwei Gleichzeitigkeitstests über `HeldTimeRepository`. Frontend `npm run verify` und Browsertests (212) mit verborgenem Ticket und 501 Wochenbuchungen. CI auf PR #274 grün.

**Review:** Getrennte Nachprüfungen durch Codex, Sitzungen codex-20261109-task092-review-01 ([Bericht](docs/REVIEW_TASK-092_PR-274.md)) mit R1, im selben PR #274 behoben, und codex-20261109-task092-r1-review-01 ([Bericht](docs/REVIEW_TASK-092-R1_PR-274.md)): R1 behoben, keine Pflichtbefunde.

**Abnahme:** Holger, 2026-11-09, auf der Entscheidungskarte „TASK-069 und TASK-092 jetzt abnehmen?“ mit „Ja, beide abnehmen“; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): H1 der Nachprüfung von R1, die gemeinsame CTE materialisiert alle Spalten einschließlich der Beschreibung und schreibt bei 50 000 Buchungen temporäre Dateien; bei einer Leistungsoptimierung eine schmalere CTE mit Beschreibungen nur für die ausgewählten Zeilen in derselben Anweisung prüfen und vor einer Leistungszusage auf PostgreSQL 18.6 nachmessen.

**Referenz:** Prüfbericht zu TASK-069 #267 (38ecc0b), Reservierung #271 (13ee71c), Ergebnis #274 (aa1030c), Nachprüfungsbericht und Abschluss #275; verknüpft mit TASK-069 und DEC-122.

## TASK-069 Zeiterfassung im Projekt und Ticketzusammenhang (Paket A6)

**Bezug:** REQ-TIME-001, REQ-TIME-002; Abgrenzung REQ-TIME-003; OPEN-021; DEC-099, DEC-122. **Verantwortlich:** claude-20261030-time-01. **Abgeschlossen:** 2026-11-09.

**Abnahmekriterien:** Die bestätigten Zeitregeln 1 bis 14 (Holger, 30. Oktober 2026, mit dem Nachtrag vom 8. November 2026) gelten in API und Oberfläche gleich; Summen entsprechen genau den wirksamen, lesbaren Buchungen (Rechenbeispiel 120, 105, 75 Minuten); ohne passende Aktion verrät weder Liste, Summe, Export noch Ticketansicht eine fremde Buchung; Rechteentzug zwischen Lesen und Speichern verhindert die Änderung; Migration, Vertrag gegen Routen, Backend und Browser Tests.

**Ergebnis:** DEC-099, Migration V0053 (`time_entry`, `time_entry_revision`). Modul `time` mit den Projektaktionen `time.book`, `time.read` und `time.manage`, Buchen, Korrigieren und Stornieren mit eigener Historie, Versionen und Prüfung beim Commit, Auswertung mit Summen je Person und je Ticket, CSV Export, Bereich „Zeiten“ am Ticket und Seite „Zeiten“ mit „Meine Zeiten“ und Auswertung. Bestätigte Abweichungen nach DEC-122: 412 bei veralteter Version, „heute“ in UTC plus ein Tag, Zeit an nicht lesbaren Tickets unter „ohne sichtbares Ticket“. Die Befunde der Prüfung behebt TASK-092.

**Prüfungen:** TimeApiTest (Rechenbeispiel, Rechte, Prüfung beim Commit, Konflikt, Export), TimeContractTest, Browsertests time.test.mjs; CI auf PR #256 grün.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261108-time-review-01 ([Bericht](docs/REVIEW_TASK-069_PR-256.md)) mit F1 bis F3, H1 und H2, behoben mit TASK-092.

**Abnahme:** Holger, 2026-11-09, zusammen mit TASK-092 auf der Entscheidungskarte „TASK-069 und TASK-092 jetzt abnehmen?“ mit „Ja, beide abnehmen“; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Unternehmenszeitzone, Regel für archivierte Projekte mit der Archivierung, Timer, Freigaben, Abrechnung und Suche über Zeiten bleiben außerhalb von A6.

**Referenz:** Reservierung #219 (87f405f), Ergebnis #256 (2222f68); verknüpft mit TASK-092, DEC-099 und DEC-122.

## TASK-087 Befunde der Prüfung von TASK-081 beheben (A17)

**Bezug:** REQ-BRAND-001, REQ-UX-001, REQ-PORTAL-001; DEC-111, DEC-117. **Verantwortlich:** claude-20261102-branding-01. **Abgeschlossen:** 2026-11-09.

**Abnahmekriterien:** F1 und H1 mit API und Migrationstests für U+00A0, U+2007, U+202F und einen einzelnen Surrogaten; F2, F3 und F4 mit Browsertests (verlorene Eingabe, Fokus über `document.activeElement`, sichtbare Ausdehnung des Namens mit und ohne Logo bei 1100 und 320 px); H2 mit einem API Test für ein identisches PUT; bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-117, Migration V0054. Eine ausgeschriebene Regel des Namens gilt gleich in `AppearanceService`, als Datenbankprüfung in V0054, in `frontend/src/api/client.ts` und im Testersatz; V0054 bereinigt gespeicherte Namen. Ein unverändertes `PUT`, Zurücksetzen im Standardzustand, Logo entfernen ohne Logo und dasselbe Logo lassen Version und Audit stehen; das Audit nennt nur geänderte Teile. Speichern und „Aktuellen Stand laden“ übernehmen nur den betroffenen Teil, der Fokus geht auf die Rückmeldung und nach „Abbrechen“ auf „Alles zurücksetzen“. Der Name ist neben dem Logo und bei schmaler Ansicht sichtbar. Vertrag appearance 0.3.2 mit HEAD der öffentlichen Pfade und der Normalisierung des Namens.

**Prüfungen:** Backend vollständig gegen PostgreSQL 16 lokal (522 Tests, ein Lauf ohne Bezug rot und in der Wiederholung grün), `AppearanceNameMigrationTest` von V0052 auf V0054. Frontend `npm run verify`, Browsertests mit erhaltenen Eingaben, Fokus und sichtbarem Namen. CI auf PR #259 grün einschließlich Lifecycle.

**Review:** Getrennte Nachprüfungen durch Codex, Sitzungen codex-20261104-branding-followup-01 ([Bericht](docs/REVIEW_TASK-087_PR-259.md)) mit R1, R2, H1 und H2, im selben PR #259 behoben, und codex-20261106-task087-followup-02 ([Bericht](docs/REVIEW_TASK-087_PR-259_2.md)) mit S1, S2, H1 und H2, behoben mit TASK-089.

**Abnahme:** Holger, 2026-11-09, im Thread zu Paket A17 mit „alles gut“ auf den Vorschlag, TASK-081, TASK-087, TASK-089 und TASK-090 nach grünem CI und der Empfehlung „abnehmen“ der Nachprüfung zusammen abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Die Liste der Formatzeichen folgt Unicode 15.1; V0054 schreibt für eine Bereinigung keinen Auditeintrag; die Stabilisierung der Tagtests (H4 der Prüfung von TASK-081) gehört zur Testpflege.

**Referenz:** Reservierung mit Codex Prüfbericht zu TASK-081 #255 (faf73a1), Ergebnis #259 (b783b35); verknüpft mit TASK-081, TASK-089 und DEC-117.

## TASK-081 Auftritt für Anmeldung und Portal (A17 Teil 1)

**Bezug:** REQ-BRAND-001, REQ-UX-001, REQ-PORTAL-001; OPEN-015; DEC-060, DEC-064, DEC-111. **Verantwortlich:** claude-20261102-branding-01. **Abgeschlossen:** 2026-11-09.

**Abnahmekriterien:** Eine Änderung von Name, Farbe und Logo wirkt auf Anwendung, Anmeldeseite und Portal und lässt sich zurücksetzen (W14); der öffentliche Lesepfad gibt nur Name, Farbe und Logo preis; ungültige Namen werden mit 400 abgelehnt; Änderungen ohne `appearance.manage` oder mit veralteter Version werden abgelehnt; Migration, Vertrag gegen Routen, Backend Tests, Browser Tests für Anmeldeseite, Portal und Vorschau in Hell und Dunkel.

**Fachliche Regeln** (von Holger am 2. November 2026 mit den Vorschlägen zu A17 bestätigt): Name mit 1 bis 80 Zeichen, Vorgabe „Task Manager“; öffentlicher Lesepfad nur für Name, Akzentfarbe und Logo; Auftritt auf Anmeldung, Pflichtwechsel und der Seite nach dem Abmelden; das Portal nutzt denselben Auftritt mit dem Zusatz „Kundenportal“; Schrift auf Akzentflächen automatisch schwarz oder weiß; Logo als PNG, JPEG oder WebP bis 512 KB; Änderungen sofort mit Version und Audit, „Alles zurücksetzen“ in einem Schritt; Vorschau von Anwendung, Anmeldeseite, Portal und Beispielmail auf Deutsch und Englisch; Recht `appearance.manage`.

**Ergebnis:** DEC-111, Migration V0046. `PUT /api/v1/appearance` für Farbe, Name oder beides, `DELETE /api/v1/appearance` setzt alles zurück, `GET` und `HEAD` von `/api/v1/appearance/public` und `/public/logo` ohne Sitzung. Oberfläche: Anmeldeseite, Passwortwechsel und Seite nach dem Abmelden mit dem öffentlichen Auftritt, Portal mit „Kundenportal“, Seite „Erscheinungsbild“ mit Name, „Alles zurücksetzen“ und Vorschau. Die Befunde der Prüfung wurden mit TASK-087, TASK-089 und TASK-090 behoben.

**Prüfungen:** `AppearanceApiTest`, `AppearanceContractTest`, `DatabaseFoundationTest`, `ApplicationLifecycleTest` und `lifecycle-check.sh` mit V0046, voller Backendlauf mit PostgreSQL 16, `npm run verify` und alle Browsertests einschließlich neuer Fälle in `design.test.mjs` und `portal.test.mjs` bei 320 px und mit Kontrast hell und dunkel. CI auf PR #243 grün.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261102-branding-review-01 ([Bericht](docs/REVIEW_TASK-081_PR-243.md), PR #255): „nachbessern“ mit F1 bis F4 und H1 bis H4; F1 bis F4 und H1 bis H3 mit TASK-087 behoben, die Folgebefunde mit TASK-089 und TASK-090, jeweils nachgeprüft.

**Abnahme:** Holger, 2026-11-09, im Thread zu Paket A17 mit „alles gut“ auf den Vorschlag, TASK-081, TASK-087, TASK-089 und TASK-090 nach grünem CI und der Empfehlung „abnehmen“ der Nachprüfung zusammen abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Ein geändertes Logo erscheint auf geöffneten Anmeldeseiten erst beim nächsten Laden.

**Referenz:** Reservierung #242 (e450c14), Ergebnis #243 (db2b62d), Prüfbericht mit der Reservierung von TASK-087 #255; verknüpft mit TASK-082, TASK-087, TASK-089, TASK-090 und DEC-111.

## TASK-086 Befunde beider Prüfungen von TASK-072 und TASK-073 beheben (A3)

**Bezug:** REQ-TAG-001, REQ-SRCH-001, REQ-TKT-004; DEC-102, DEC-103, DEC-116. **Verantwortlich:** claude-20261101-tags-01. **Abgeschlossen:** 2026-11-04.

**Abnahmekriterien:** F1 bis F3 der Codex Prüfung und F1, F2 der Claude Prüfung jeweils mit einem Regressionstest belegt (Backend für Sperrfolge, Entfernen nach Zusammenführen und Fehler beim Abschluss, Browser für archivierte Tags im Filter und die verspätete Suchantwort); bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-116, ohne Migration, Vertrag tags 0.5.0. Zusammenführungen eines Katalogs laufen nacheinander über eine Beratungssperre je Katalog vor den Tagsperren, damit das Umhängen früherer Verweise nicht mit einer gleichzeitigen Zusammenführung verklemmt (Codex F1). Das Massenentfernen sperrt seine Tags wie das Hinzufügen und lehnt ein Ticket mit dem Grund `tag.merged` ab, wenn ein Tag inzwischen zusammengeführt wurde; archivierte Tags bleiben entfernbar (Codex F2, Claude F1). Eine Ablehnung beim Commit oder ein Fehler beim Lesen des Schlüssels zählt das Ticket als abgelehnt, statt die ganze Anfrage ohne Ergebnis zu beenden (Claude F2). Die Vorschläge liefern mit `archived=true` auch archivierte Tags für Tagfilter und Entfernen, neue Zuordnungen schließen sie weiter aus (Codex F3). Suche und Ticketliste übernehmen nur die Antwort der zuletzt gestarteten Anfrage und wiederholen die abgeschickte Suche (Codex H1). Dazu der eigene Grund „zusammengeführt“, ein Hinweis an der Grenze von 1000 Treffern, die Namensauflösung der Historie in Paketen zu 100, die Testattrappe mit den Ablehnungen des Servers und stabile Katalogtests.

**Prüfungen:** Backend vollständig gegen PostgreSQL 16 lokal grün (520 Tests), darunter die neuen Nebenläufigkeitstests in `TagsApiTest`; die neuen Backend und Browsertests scheitern ohne die Korrektur. Frontend `npm run verify`, `npm run test:browser` 184 von 184. CI auf PR #257 grün.

**Review:** Die Korrekturen setzen die beiden Prüfberichte zu TASK-072 und TASK-073 um (siehe dort). Eine getrennte Nachprüfung der Korrekturen hat nicht stattgefunden; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-11-04, im Thread mit „ist abgenommen“ nach dem Merge von PR #257, gemeinsam mit TASK-072 und TASK-073; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Jede Ablehnung beim Commit erscheint im Ergebnis der Massenänderung als `auth.forbidden`, auch wenn die Ursache das Sitzungsende ist. Die Installationsanleitung für die Erweiterung `pg_trgm` bei einer eigenen Datenbank steht aus (Claude H5). Für die Grenze von 1000 Treffern gibt es keinen Browsertest.

**Referenz:** Codex Prüfbericht und Reservierung #254 (2769647), Ergebnis #257 (2b1d9eb); verknüpft mit TASK-072, TASK-073 und DEC-116.

## TASK-073 Tag Massenänderung und Filter (A3 Teil 2)

**Bezug:** REQ-TAG-001, REQ-SRCH-001, REQ-TKT-004; DEC-046, DEC-069, DEC-103; docs/TAGS_SEARCH.md (T05, T06, T07, T14). **Verantwortlich:** claude-20261101-tags-01. **Abgeschlossen:** 2026-11-04.

**Abnahmekriterien:** Massenänderung nach Rechteentzug an einem Teil der Auswahl (T06) und mit gleichzeitiger Einzeländerung (T07) ohne stillen Verlust und ohne fremde Namen im Ergebnis. Filter liefern dieselben Treffer in Ticketliste und Suche; verborgene Tags beeinflussen weder Treffer noch Zähler (T05, T14). Vertrag gegen Routen, Backend Tests für Rechte, Grenzen und Teilergebnisse, Browser Tests für Auswahl, Vorschau, Ergebnis und Filter.

**Fachliche Regeln** (von Holger am 1. November 2026 bestätigt): Bis 500 Tickets auswählbar, auch über Projekte, „Tags hinzufügen“ oder „Tags entfernen“ mit 1 bis 10 vorhandenen Tags; jedes Ticket für sich mit aktuellen Rechten geprüft und geändert, Projekttags nur im eigenen Projekt, keine Gesamttransaktion; Ergebnis mit Zahlen für geändert, schon so, nicht passend, abgelehnt und Schlüsseln nur lesbarer Tickets, direkt statt als Hintergrundauftrag; Filter „alle“, „mindestens einer“, „keiner“ und „ohne sichtbare Tags“ mit bis zu 10 Tags, nur Sichtbares zählt.

**Ergebnis:** DEC-103, ohne Migration, Verträge tags 0.3.0 und search 0.2.0. `POST /api/v1/tags/bulk` prüft die Tags vorab und jedes Ticket in eigener Transaktion und liefert vier Zahlen mit Schlüsseln nur lesbarer Tickets. `tagMatch` mit `all`, `any`, `none` und `untagged` in Ticket und Projektsuche. Oberfläche mit Tagfilter, Auswahl, Prüfung vor dem Ausführen und Ergebnis in Suche und Ticketliste; die Ticketliste nutzt mit Tagfilter die Suche.

**Prüfungen:** Backend vollständig gegen PostgreSQL 16 lokal grün (473 Tests), Frontend `npm run verify` und Browsertests für Auswahl, Ergebnis und Filter grün. CI auf PR #230 grün.

**Review:** (1) Getrennte Prüfung durch Claude ([Bericht](docs/REVIEW_TASK-072-073_PR-229-230_claude.md), PR #231): Empfehlung zur Abnahme mit F1 (Massenentfernen ohne Tagsperre) und F2 (Fehler beim Abschluss ohne Ergebnis) sowie Hinweisen H1 bis H5. (2) Getrennte Prüfung durch Codex, Sitzung codex-20261102-tags-review-01 ([Bericht](docs/REVIEW_TASK-072-073_PR-229-230.md), PR #254): F1 bis F3 und Empfehlung, vor der Abnahme nachzubessern. Alle Befunde beider Berichte mit TASK-086 behoben.

**Abnahme:** Holger, 2026-11-04, im Thread mit „ist abgenommen“, gemeinsam mit TASK-072 und TASK-086; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Eine abgebrochene Anfrage lässt die bis dahin geänderten Tickets geändert; Massenänderung an Projekten und gespeicherte Filter sind nicht Teil.

**Referenz:** Reservierung #228 (5422fb8), Ergebnis #230 (2fed223), Claude Prüfbericht #231 (35470ea), Codex Prüfbericht #254 (2769647), Korrekturen TASK-086 #257 (2b1d9eb).

## TASK-072 Tag Katalogpflege und Zusammenführen (A3 Teil 1)

**Bezug:** REQ-TAG-001, REQ-ACL-004, REQ-API-001; DEC-046, DEC-049, DEC-068, DEC-102; docs/TAGS_SEARCH.md (T02, T03, T08). **Verantwortlich:** claude-20261101-tags-01. **Abgeschlossen:** 2026-11-04.

**Abnahmekriterien:** Beschreibung, Farbe und Pflege nur mit `tags.manage` im passenden Bereich, mit Version (If-Match) und Audit; ungültige Farbe oder zu lange Beschreibung 400. Zusammenführen dedupliziert (T03), verschiebt keine Sichtbarkeit, hält historische Verweise auflösbar, führt die Suche nach und ist gegen gleichzeitige Zuordnung und gleichzeitiges Zusammenführen sicher. Vorschau und Nutzungszahlen verraten keine nicht lesbaren Tickets. Vorschläge zeigen keine archivierten, zusammengeführten oder verborgenen Tags; Obergrenze greift bei Ticket und Projekt. Migration, Vertrag gegen Routen, Backend Tests für Rechte, Zustände und Nebenläufigkeit, Browser Tests für Verwaltungsseite, Projektreiter, Zusammenführen und Vorschläge.

**Fachliche Regeln** (von Holger am 1. November 2026 mit „passt so“ bestätigt): Beschreibung bis 500 Zeichen, Farbe aus 12 Palettenfarben, Pflege mit `tags.manage`, Seite „Tags“ und Projektreiter, Nutzungszahlen nur über lesbare Objekte, Zusammenführen nur im selben Katalog mit Vorschau und Bestätigung, ohne neuen Historieneintrag je Ticket, bis 20.000 Zuordnungen, Vorschläge aus Unternehmens und Projektkatalog mit Trigrammindex, höchstens 30 Tags je Ticket und Projekt.

**Ergebnis:** DEC-102, Migration V0033 (Beschreibung, Farbe, Verweis der Zusammenführung, Trigrammindex), Vertrag tags 0.2.0. Backend mit Zusammenführen samt Vorschau, Vorschlägen, Namensabfrage für die Historie, Nutzungszahlen und Obergrenze; Oberfläche mit Seite „Tags“, Projektreiter und Auswahl mit Vorschlägen an Ticket und Projekt.

**Prüfungen:** Backend vollständig gegen PostgreSQL 16 lokal grün (467 Tests), Frontend `npm run verify`, Browsertests der Tags 8 von 8. CI auf PR #229 grün einschließlich Lifecycle mit der Migration V0033.

**Review:** Gemeinsam mit TASK-073 durch Claude (PR #231) und Codex (PR #254) geprüft, siehe TASK-073; der Codex Befund F1 (Sperrfolge beim Umhängen früherer Verweise) und F3 (archivierte Tags im Filter) betrafen diese Aufgabe und sind mit TASK-086 behoben.

**Abnahme:** Holger, 2026-11-04, im Thread mit „ist abgenommen“, gemeinsam mit TASK-073 und TASK-086; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Zusammenführen zwischen Katalogen, Hierarchien, Aliase und endgültiges Löschen sind nicht Teil; die Rechte werden zum Sperrzeitpunkt geprüft.

**Referenz:** Reservierung #228 (5422fb8), Ergebnis #229 (3ad1c89), Prüfberichte #231 und #254, Korrekturen TASK-086 #257 (2b1d9eb).

## TASK-085 Befunde der Prüfung von TASK-082 beheben (A17)

**Bezug:** REQ-BRAND-002, REQ-HD-001, REQ-UX-001; DEC-112, DEC-115. **Verantwortlich:** claude-20261102-branding-01. **Abgeschlossen:** 2026-11-03.

**Abnahmekriterien:** F1 ist mit einem Browsertest mit gehaltener Prüfung und zwischenzeitlicher Eingabe belegt, F2 und H2 mit Backendtests, H1 mit Fokusprüfungen im Browser; bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-115, ohne Migration. Die Bestätigung einer Antwort sendet genau die geprüfte Fassung (Postfach, Empfänger, Betreff, Text); eine Prüfung, die nach einer Änderung, einem Abbruch oder einer neuen Prüfung antwortet, wird verworfen. Das Schema der Adresse der Anwendung gilt in jeder Schreibweise und wird kleingeschrieben gespeichert, Pfad und Abfrage bleiben. Der Fokus geht nach dem Speichern der Vorlage auf die Bestätigung, beim Prüfen einer Antwort auf die fertige Mail und beim Zurückgehen auf „Antwort prüfen“. Die Vorlagenvorschau lehnt eine fehlende oder fremde Sprache mit 400 `mail_template.languages_missing` ab. Die Browsertests für Portalkopf und Farbwert warten auf den geladenen Auftritt; dabei behoben, dass eine halb eingetippte Farbe vom spät geladenen gespeicherten Auftritt überschrieben wurde.

**Prüfungen:** Backend vollständig gegen PostgreSQL 16 lokal grün (515 Tests), `AppearanceApiTest` mit `HTTPS://` und `Https://` in der Vorschau, `HTTPS://` beim Speichern und der abgelehnten Sprache. Frontend `npm run verify` mit 79 Tests, `npm run test:browser` 181 von 181. CI auf PR #250 grün.

**Review:** Getrennte Nachprüfung durch Codex, Sitzung codex-20261103-mailtemplate-review-02 ([Bericht](docs/REVIEW_TASK-085_PR-250.md), PR #253): F1, F2, H1 bis H3 und der Nachtrag wirksam, kein neuer Produktbefund, Empfehlung zur Abnahme; eigene Gegenproben mit gehaltener Prüfung in 14 Fallgruppen, 4 HTTPS Schreibweisen und 15 abgelehnten Adressen gegen die echte API.

**Abnahme:** Holger, 2026-11-03, im Projektgespräch mit „Ok“ auf den Vorschlag, TASK-082 und TASK-085 jetzt abzunehmen und TASK-081 erst nach einer eigenen Prüfung; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Testpflege nach N1 bis N3 der Nachprüfung: der Login Sprachtest wartet nur auf den Ladebildschirm, die neuen Verzögerungstests warten pauschal 300 ms statt auf die verarbeitete Antwort, und die Tag Testvorbereitung legt Tags erst nach dem Öffnen der Seite an.

**Referenz:** Reservierung und Prüfbericht zu TASK-082 #248 (86df764), Ergebnis #250 (010ad07), Nachprüfbericht und Abschluss #253; verknüpft mit TASK-082 und DEC-115.

## TASK-082 Mailvorlage für Antworten an Kunden (A17 Teil 2)

**Bezug:** REQ-BRAND-001, REQ-BRAND-002, REQ-I18N-001, REQ-HD-001; OPEN-015; DEC-091, DEC-112. **Verantwortlich:** claude-20261102-branding-01. **Abgeschlossen:** 2026-11-03.

**Abnahmekriterien:** Eine Antwort an einen deutschen und einen englischen Kontakt geht als HTML und Klartext mit Logo, Name und gespeicherter Vorlage in der jeweiligen Sprache, ohne gespeicherte Vorlage gilt die Rückfallvorlage; unbekannte Platzhalter werden abgelehnt (W15), Werte mit HTML Zeichen erscheinen maskiert, die Vorschau zeigt keine echten Daten; eine nach der Bestätigung geänderte Vorlage ändert eine wartende oder erneut versuchte Sendung nicht; Migration, Vertrag gegen Routen, Backend Tests mit dem SMTP Testserver, Browser Tests für Vorlagenpflege, Kontaktsprache und Vorschau.

**Fachliche Regeln** (von Holger am 2. November 2026 mit den Vorschlägen zu A17 bestätigt): Vorlage „Antwort an Kunden“ mit Anrede, Signatur und Fußzeile je Sprache als Klartext mit den festen Platzhaltern `{{company.name}}`, `{{contact.name}}`, `{{ticket.number}}`, `{{ticket.title}}`, `{{sender.name}}`, `{{mailbox.address}}` und `{{portal.url}}`; optionale Adresse der Anwendung nur mit https; Sprache am Kontakt Deutsch oder Englisch; jede Antwort als HTML und Klartext mit eingebettetem Logo; eingebaute Vorlage mit Zurücksetzen; die fertige Mail wird bei der Bestätigung festgehalten; Pflege mit `appearance.manage`, Version und Audit; Demosignatur und englischer Kontakt von Südtechnik.

**Ergebnis:** DEC-112, Migrationen V0049 (`appearance_mail_template`) und V0050 (Sprache am Kontakt, `helpdesk_reply_mail`, `helpdesk_reply_image`). Endpunkte für Vorlage und Vorschau im Erscheinungsbild, Vorschau der fertigen Antwort vor der Bestätigung, `SmtpMailSender` sendet `multipart/alternative` mit dem Logo als `cid:logo`. Oberfläche: Abschnitt „Mailvorlage“ auf der Seite „Erscheinungsbild“, Sprache in der Kontaktpflege, Prüfung einer Antwort mit der fertigen Mail. Verträge appearance und helpdesk ergänzt.

**Prüfungen:** Backend vollständig gegen PostgreSQL 16 lokal grün (515 Tests), darunter neue Tests in `AppearanceApiTest` und `HelpdeskApiTest` mit dem SMTP Testserver. Frontend `npm run verify` mit 79 Tests, `npm run test:browser` 179 von 179. CI auf PR #247 grün einschließlich Lifecycle mit 47 Migrationen.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261103-mailtemplate-review-01 ([Bericht](docs/REVIEW_TASK-082_PR-247.md), PR #248): Empfehlung „nachbessern“ mit F1 (Bestätigung einer ungeprüften Fassung), F2 (HTTPS in Großschreibung), H1 bis H3; alle mit TASK-085 behoben und nachgeprüft.

**Abnahme:** Holger, 2026-11-03, im Projektgespräch mit „Ok“, zusammen mit TASK-085; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Das HTML der Mail erscheint in der Anwendung nicht selbst, die Vorschau zeigt die gefüllten Teile und den Klartext; eine zwischen Prüfung und Bestätigung geänderte Vorlage gilt mit der Bestätigung; Antworten vor V0050 gehen weiter als reiner Text; ohne Leserecht auf den Titel bleibt `{{ticket.title}}` leer.

**Referenz:** Reservierung #242 (e450c14), Ergebnis #247 (c06a8a2), Prüfbericht #248 (86df764); verknüpft mit TASK-081, TASK-085 und DEC-112.

## TASK-084 Befund der Prüfung von TASK-083 beheben (A11)

**Bezug:** REQ-PORTAL-001, REQ-PORTAL-003, REQ-ACL-002; DEC-113, DEC-114. **Verantwortlich:** claude-20261103-portal-05. **Abgeschlossen:** 2026-11-03.

**Abnahmekriterien:** F1 und die Hinweise H1 und H3 aus docs/REVIEW_TASK-083_PR-245.md behoben und, soweit testbar, mit automatischen Tests belegt; bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-114, Migration V0051. Die Grenze zwischen alten Mailantworten und den nach V0043 von der Anwendung gespeicherten ist der Installationszeitpunkt von V0043, als UTC gelesen, plus 12 Stunden; sie hängt nicht mehr von der Zeitzone der Datenbanksitzung ab und liegt nie vor der echten Installation. Antworten davor werden nach der Regel aus TASK-083 neu berechnet, spätere behalten den Wert der Anwendung; V0047 bleibt unverändert. Testbeschreibung und backend/README.md präzisiert (H3).

**Prüfungen:** `PortalAudienceMigrationTest` mit vier Zeitzonenpaaren (UTC und Europe/Berlin, UTC−12 und UTC+14, jeweils beide Richtungen); ohne V0051 schlägt er für UTC nach Europe/Berlin fehl. Backend vollständig gegen PostgreSQL 16 lokal grün (516 Tests), CI auf PR #249 grün nach Übernahme von TASK-082 und TASK-085; 48 Migrationen.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261103-portal-review-06 ([Bericht](docs/REVIEW_TASK-084.md), PR #251): F1, H1 und H3 behoben, kein neuer Befund, Empfehlung zur Abnahme; eigene Gegenproben mit bereits angewendeter V0047, Mikrosekundengrenzen und der Formel über 598 Zeitzonen.

**Abnahme:** Holger, 2026-11-03, im Projektgespräch per Auswahl „Ja, alle abnehmen“ auf die Frage, ob er TASK-075 bis TASK-080, TASK-083 und TASK-084 abnimmt; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Mailantworten aus den ersten 12 Stunden (bei östlichen Zonen bis 26 Stunden) nach dem Update auf V0043 an zuvor umgezogene Kontakte bleiben verborgen; die Uhr der Datenbank muss damals gestimmt haben.

**Referenz:** Reservierung und Prüfbericht zu TASK-083 #246 (4d10360), Ergebnis #249 (2e714da), Prüfbericht #251 (b416f2b); verknüpft mit TASK-083 und DEC-114.

## TASK-083 Befunde der Prüfung von TASK-080 beheben (A11)

**Bezug:** REQ-PORTAL-001, REQ-PORTAL-003, REQ-ACL-002; DEC-110, DEC-113. **Verantwortlich:** claude-20261103-portal-04. **Abgeschlossen:** 2026-11-03.

**Abnahmekriterien:** F1 und F2 sowie H1 aus docs/REVIEW_TASK-080_PR-241.md ohne Zeitfenster behoben und mit automatischen Tests belegt; bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-113, Migrationen V0047 und V0048. Alte Mailantworten erhalten nur dann eine Organisation, wenn jede Anlage und Änderung des Kontakts bis zum Zeitpunkt der Antwort dieselbe nennt; Anhänge, deren jüngste Handlung ein Umschalten auf „Kunde“ vor TASK-079 ist, erhalten nur dann einen Kunden, wenn jede Kundenänderung des Tickets bis dahin denselben nennt. Sonst bleibt die Zielgruppe leer. Mailantworten, die die Anwendung nach V0043 gespeichert hat, behalten ihren Wert (F2).

**Prüfungen:** `PortalAudienceMigrationTest` mit drei Fällen (Upgrade von V0040, Korrektur nach V0042, Korrektur nach V0045 mit Zeilen der Anwendung), darin gehaltene Änderungen von Kontakt und Kunde, kurz vorher angelegter Kontakt und reine Namensänderung; voller Backendlauf, `npm run verify`, CI auf PR #245 grün.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261103-portal-review-05 ([Bericht](docs/REVIEW_TASK-083_PR-245.md), PR #246): Historienregel bestätigt, F1 (Grenze abhängig von der Zeitzone der Sitzung) mit TASK-084 behoben und nachgeprüft.

**Abnahme:** Holger, 2026-11-03, im Projektgespräch per Auswahl „Ja, alle abnehmen“, zusammen mit TASK-075 bis TASK-080 und TASK-084; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Mailantworten an einen Kontakt, der vorher die Organisation gewechselt hat, bleiben verborgen; H2 der Prüfung von TASK-080 bleibt als Hinweis.

**Referenz:** Reservierung und Prüfbericht zu TASK-080 #244 (8b06bea), Ergebnis #245 (bfff1bc); verknüpft mit TASK-080, TASK-084 und DEC-113.

## TASK-080 Befunde der Prüfung von TASK-079 beheben (A11)

**Bezug:** REQ-PORTAL-001, REQ-PORTAL-003, REQ-ACL-002; DEC-106, DEC-109, DEC-110. **Verantwortlich:** claude-20261102-portal-03. **Abgeschlossen:** 2026-11-03.

**Abnahmekriterien:** F1 bis F3 und der Zusatz zu H3 aus docs/REVIEW_TASK-079_PR-239.md behoben und, soweit testbar, mit automatischen Tests belegt; bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-110 nach Holgers Auswahl „Beheben, unklare Altdaten verbergen“, Migrationen V0043 bis V0045. Die Zielgruppe vorhandener Portalantworten, Mailantworten und kundensichtbarer Anhänge kommt nur aus der Historie und bleibt ohne sichere Quelle leer, auch nach V0041 und V0042 (F1). Der Lesestand im Portal richtet sich nach der Position der Antworten des Supports (`helpdesk_portal_position`, F2). Eine verspätete Folgeseite der Portalliste wird ab dem Filterwechsel verworfen (F3). Der Testersatz hält den Kunden einer Mailantwort fest.

**Prüfungen:** `PortalAudienceMigrationTest`, `PortalConversationApiTest` (gehaltene Portalantwort mit früherer Zeit bleibt neu), `HelpdeskApiTest`, drei neue Browsertests in `portal.test.mjs`; voller Backendlauf, `npm run verify`, alle Browsertests, CI auf PR #241 grün.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261102-portal-review-04 ([Bericht](docs/REVIEW_TASK-080_PR-241.md), PR #244): Positionslösung und Portalliste bestätigt, F1 und F2 zur historischen Zielgruppe mit TASK-083 und TASK-084 behoben und nachgeprüft.

**Abnahme:** Holger, 2026-11-03, im Projektgespräch per Auswahl „Ja, alle abnehmen“, zusammen mit TASK-075 bis TASK-079, TASK-083 und TASK-084; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Bestandsdaten ohne sichere Quelle bleiben verborgen, nur Dateien lassen sich freigeben; H4 der Prüfung von TASK-076 bis TASK-078 (Seitengröße begrenzt die Arbeit im Backend nicht) bleibt offen.

**Referenz:** Reservierung #240 (c0c1d73), Ergebnis #241 (42b1de4), Prüfbericht #244 (8b06bea); verknüpft mit TASK-079, TASK-083 und DEC-110.

## TASK-079 Befunde der Prüfung von TASK-076 bis TASK-078 beheben (A11)

**Bezug:** REQ-PORTAL-001, REQ-PORTAL-003, REQ-TAG-001, REQ-ACL-002; DEC-049, DEC-106, DEC-107, DEC-108, DEC-109. **Verantwortlich:** claude-20261102-portal-02. **Abgeschlossen:** 2026-11-03.

**Abnahmekriterien:** F1 bis F5 und H1 bis H3 aus docs/REVIEW_TASK-076-078_A11.md behoben und, soweit testbar, mit automatischen Tests belegt; bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-109 nach Holgers Auswahl „Nur neue Einträge“, Migrationen V0041 und V0042. Beiträge, gesendete Mailantworten und kundensichtbare Anhänge behalten die Organisation, für die sie geschrieben wurden; eine Datei eines früheren Kunden gibt der Support ausdrücklich frei (F1). Lesestand bis zum neuesten gezeigten Eintrag (F2), Verwerfen später Folgeseiten (F3), Katalogcursor aus Name und Kennung (F4), durchsuchbarer Tagfilter im Portal (F5), dokumentierte Zählung verborgener Tags (H1), Tests gehaltener Tagänderungen (H2), angeglichener Testersatz (H3).

**Prüfungen:** `PortalConversationApiTest`, `PortalAudienceMigrationTest`, `PortalTagsApiTest`, sechs neue Browsertests in `portal.test.mjs`; voller Backendlauf, `npm run verify`, alle Browsertests, CI auf PR #239 grün.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261102-portal-review-03 ([Bericht](docs/REVIEW_TASK-079_PR-239.md), PR #240): F4, F5 und H1 bis H3 bestätigt, F1 bis F3 mit TASK-080 und den Folgeaufgaben behoben und nachgeprüft.

**Abnahme:** Holger, 2026-11-03, im Projektgespräch per Auswahl „Ja, alle abnehmen“, zusammen mit TASK-075 bis TASK-078, TASK-080, TASK-083 und TASK-084; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Beiträge und Mailantworten lassen sich nicht für eine andere Organisation freigeben; H4 bleibt offen.

**Referenz:** Reservierung und Prüfbericht zu TASK-076 bis TASK-078 #238 (8f80168), Ergebnis #239 (a5b03ed); verknüpft mit TASK-076, TASK-077, TASK-078, TASK-080 und DEC-109.

## TASK-078 Befunde der Prüfung von TASK-075 beheben (A11)

**Bezug:** REQ-PORTAL-001, REQ-PORTAL-003, REQ-ACL-002, REQ-AUTH-001; DEC-027, DEC-105, DEC-106, DEC-107. **Verantwortlich:** claude-20261102-portal-01. **Abgeschlossen:** 2026-11-03.

**Abnahmekriterien:** F1 bis F6 und H1 bis H3 aus docs/REVIEW_TASK-075_PR-233.md sowie H5 nach Holgers Wahl behoben und, soweit testbar, mit automatischen Tests belegt; bestehende Backend und Browser Tests bleiben grün.

**Ergebnis:** DEC-107 nach Holgers Auswahl „Beheben, Entzug wirkt sofort“, ohne Migration. Fremde Anfrage antwortet auch bei gesperrter Zeile wie eine unbekannte Nummer (F1); `Permissions.current` mit geteilter Rechtesperre, sperrender Kontoprüfung und Projektreihenfolge der Datenbank (F2, F3); 400 bei fehlender Projektliste (F4); keine Portalkonten als Bearbeiter oder Personen (F5); weitere Seiten der Portalliste mit einfachem Schlüssel (F6, H1); 503 im Vertrag (H2); einzelne Gründe im Formular (H3); entzieht der Helpdesk einer Organisation ein Projekt, endet die Mitgliedschaft ihrer Portalkonten sofort (H5).

**Prüfungen:** fünf neue Tests in `PortalAccountsApiTest` (die zu F1 und F3 schlagen mit dem alten Verhalten fehl), zwei neue und ein geschärfter Browsertest in `portal.test.mjs`; voller Backendlauf, `npm run verify`, alle Browsertests, CI auf PR #236 grün.

**Review:** Die Codex Prüfung von TASK-076 bis TASK-078, Sitzung codex-20261102-portal-review-02 ([Bericht](docs/REVIEW_TASK-076-078_A11.md), PR #238), bestätigt den sofortigen Entzug; ihre Befunde wurden mit TASK-079 und den Folgeaufgaben behoben.

**Abnahme:** Holger, 2026-11-03, im Projektgespräch per Auswahl „Ja, alle abnehmen“, zusammen mit TASK-075 bis TASK-077, TASK-079, TASK-080, TASK-083 und TASK-084; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Die Portal Projektliste antwortet bei innerhalb des Aufrufs abgelaufener Sitzung mit 403; ein Kontakt, der die Organisation wechselt, bleibt am Konto.

**Referenz:** Reservierung #235 (f3933c3), Ergebnis #236 (9a9a6aa); verknüpft mit TASK-075 und DEC-107.

## TASK-077 Tags im Portal (A11 Teil 3)

**Bezug:** REQ-TAG-001, REQ-PORTAL-001, REQ-ACL-002; DEC-049, DEC-068, DEC-102, DEC-108; docs/TAGS_SEARCH.md (T04, T10, T18, T19). **Verantwortlich:** claude-20261102-portal-01. **Abgeschlossen:** 2026-11-03.

**Abnahmekriterien:** T04, T10, T18 und T19 als automatische Tests; Zuordnung durch Portalnutzer lässt interne Tags unverändert, auch bei gleichzeitiger interner Änderung; Migration, Vertrag gegen Routen, Backend Tests, Browser Tests für Anzeige, Anlage und Zuordnung im Portal und die Sichtbarkeit in der Tagpflege.

**Fachliche Regeln** (von Holger am 2. November 2026 mit den Vorschlägen 17 bis 19 bestätigt): Tags „intern“ oder „Kunde“ mit `tags.manage`; Anlage im Portal nur mit `tag.create` in einer Gruppe des Portalkontos, gebunden an die eigene Organisation bis zur Freigabe für alle Kunden; Setzen und Entfernen kundensichtbarer Tags nur mit Schreibregel für Tags, interne bleiben unberührt.

**Ergebnis:** DEC-108, Migration V0040. Sichtbarkeit je Tag, Bindung an die Organisation und Freigabe (`forAllCustomers`), Namen je Katalog und Zielgruppe; Portalpfade für Tags an Projekten und Anfragen; Tagfilter der Portalliste über den Port `TicketTagFilter`; Oberfläche im Portal und in der Tagpflege.

**Prüfungen:** `PortalTagsApiTest` mit T04, T10, T18, T19 und gleichzeitigen Zuordnungen; `TagsContractTest` mit 26 Routen; voller Backendlauf, `npm run verify`, alle Browsertests, CI auf PR #237 grün.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261102-portal-review-02 ([Bericht](docs/REVIEW_TASK-076-078_A11.md), PR #238): F4, F5 und H1 bis H3 zu den Tags mit TASK-079 behoben und nachgeprüft.

**Abnahme:** Holger, 2026-11-03, im Projektgespräch per Auswahl „Ja, alle abnehmen“, zusammen mit TASK-075, TASK-076, TASK-078 bis TASK-080, TASK-083 und TASK-084; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Die Obergrenze von 30 Tags zählt interne Tags mit; Katalogpflege und Massenänderung im Portal fehlen wie vereinbart; die Suche bleibt für Portalkonten verschlossen.

**Referenz:** Reservierung #232 (3b41da8), Ergebnis #237 (07968e7); verknüpft mit TASK-079 und DEC-108.

## TASK-076 Portalgespräch, Anhänge und Portalseiten (A11 Teil 2)

**Bezug:** REQ-PORTAL-001, REQ-HD-002, REQ-HD-003, REQ-TKT-004, REQ-ACL-003; DEC-027, DEC-035, DEC-091, DEC-098, DEC-106; docs/HELPDESK_SLA.md, docs/PERMISSIONS.md (Fall 8). **Verantwortlich:** claude-20261102-portal-01. **Abgeschlossen:** 2026-11-03.

**Abnahmekriterien:** Der Verlauf zeigt nur die vereinbarten Teile; ein interner Anhang ist über seinen direkten Link nicht erreichbar, ein kundensichtbarer derselben Anfrage schon (Fall 8); Portalbeitrag und Portalantwort wirken auf Kundenantworten und Servicefristen wie die Mailwege; Migration, Vertrag gegen Routen, Backend Tests für Rechte, Zustände und Nebenläufigkeit, Browser Tests für Liste, Anlage, Verlauf, Antworten und Anhänge.

**Fachliche Regeln** (von Holger am 2. November 2026 mit den Vorschlägen 10 bis 16 und 20 bestätigt): Anlage nur mit im Portal angebotenen Tickettypen, Kunde und Kontakt aus dem Konto; Kundenverlauf ohne Internes; Portalbeiträge zählen wie Kundenantworten per Mail; Support antwortet über Portal oder Mail mit `helpdesk.reply`; Status nur lesbar; Portalliste mit Filtern und Markierung neuer Antworten; Anhänge „intern“ oder „Kunde“; Demodaten Nordwerk und Südtechnik.

**Ergebnis:** DEC-106, Migrationen V0037 bis V0039. Tickettypen mit Markierung `portal`, Anlage im Portal, Gespräch je Anfrage, Beiträge mit eigenen Dateien und der Aktion `portal.answer`, „Im Portal antworten“ am Ticket, Sichtbarkeit je Anhang mit Umschalter, Portalliste mit Filtern, Statusnamen und Markierung, Demokonten `lea.nordwerk` und `tom.suedtechnik`.

**Prüfungen:** `PortalConversationApiTest` (Anlage, Verlauf, Fall 8, Umschalten, Filter, Markierung, gleichzeitige Beiträge, Ereignisse für die Servicefristen), angepasste Vertragstests, voller Backendlauf, `npm run verify`, alle Browsertests, CI auf PR #234 grün.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261102-portal-review-02 ([Bericht](docs/REVIEW_TASK-076-078_A11.md), PR #238): F1 bis F3 zum Gespräch mit TASK-079, TASK-080, TASK-083 und TASK-084 behoben und nachgeprüft.

**Abnahme:** Holger, 2026-11-03, im Projektgespräch per Auswahl „Ja, alle abnehmen“, zusammen mit TASK-075, TASK-077 bis TASK-080, TASK-083 und TASK-084; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Ein Beitrag ändert die Version des Tickets nicht; Anhänge aus der Zeit vor TASK-076 bleiben intern, bis jemand sie umschaltet; die Portalliste filtert in der Anwendung, für sehr viele Anfragen nicht gemessen.

**Referenz:** Reservierung #232 (3b41da8), Ergebnis #234 (7b1dc2e); verknüpft mit TASK-075, TASK-079 und DEC-106.

## TASK-075 Portalkonten, Sicht und Rechte (A11 Teil 1)

**Bezug:** REQ-PORTAL-001, REQ-PORTAL-003, REQ-ACL-002, REQ-AUTH-001, REQ-API-001; DEC-027, DEC-031, DEC-053, DEC-105; docs/PERMISSIONS.md (Organisationssicht, Fälle 1 bis 8), docs/HELPDESK_SLA.md. **Verantwortlich:** claude-20261102-portal-01. **Abgeschlossen:** 2026-11-03.

**Abnahmekriterien:** Fälle 1 bis 8 aus docs/PERMISSIONS.md als automatische Tests, soweit ihre Daten in V1 bestehen; ein Portalkonto vor dem Pflichtwechsel hat keinen Fachzugriff; Unternehmensrechte, fremde Organisation oder nicht zugeordnete Projekte werden abgelehnt, auch bei gleichzeitiger Änderung; Entzug der Projektfreigabe oder Deaktivierung wirkt sofort; Migration, Vertrag gegen Routen, Backend Tests für Rechte und Nebenläufigkeit, Browser Tests für die Kontenverwaltung.

**Fachliche Regeln** (von Holger am 2. November 2026 mit „passt so“ zu den 20 Vorschlägen bestätigt): lokale Portalkonten mit genau einer unveränderlichen Kundenorganisation und optionalem Kontakt, angelegt mit `accounts.manage`; nie Unternehmensrechte; nur Projekte der Organisation; Standardgruppe „Portal“; Sicht auf alle Anfragen der eigenen Organisation in den eigenen Projekten, andere antworten mit 404.

**Ergebnis:** DEC-105, Migrationen V0034 bis V0036. Portalkonten über `/api/v1/portal-accounts`, Gruppe „Portal“ mit Zweck `portal`, Ablehnung von Unternehmensrechten im Rechtekern, Organisationssicht über `/api/v1/portal/projects` und die Anfragen je Projekt; Abschnitt „Portalkonten“ in der Kontenverwaltung und die Sicht „Ihre Anfragen“.

**Prüfungen:** `PortalAccountsApiTest` (Fälle 1 bis 7, Pflichtwechsel, Gruppe und Unternehmensrechte, Entzug und Deaktivierung), `PortalContractTest`, voller Backendlauf, `npm run verify`, alle Browsertests, CI auf PR #233 grün.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261102-portal-review-01 ([Bericht](docs/REVIEW_TASK-075_PR-233.md), PR #234): F1 bis F6 und H1 bis H3 sowie H5 mit TASK-078 behoben; die Nachprüfung in docs/REVIEW_TASK-076-078_A11.md bestätigt den sofortigen Entzug.

**Abnahme:** Holger, 2026-11-03, im Projektgespräch per Auswahl „Ja, alle abnehmen“, zusammen mit TASK-076 bis TASK-080, TASK-083 und TASK-084; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Ein Kontakt, der später die Organisation wechselt, bleibt am Konto, bis die Verwaltung es ändert; Selbstregistrierung, Passwort vergessen per Mail, zweiter Faktor und Wissen im Portal gehören zu späteren Paketen.

**Referenz:** Reservierung #232 (3b41da8), Ergebnis #233 (59e8e08); verknüpft mit TASK-078 und DEC-105.

## TASK-071 Befunde der Codex Prüfung von TASK-070 beheben

**Bezug:** REQ-HD-005, ACC-002. **Verantwortlich:** claude-20261030-sla-01. **Abgeschlossen:** 2026-11-01.

**Abnahmekriterien:** Regressionstests für den Fall aus F1 (Pause nach der Schwelle), für H5 (Erfüllung nach der Schwelle vor der Prüfung) und für den kleineren Budgetwechsel; ein API Test mit mehr als 200 neueren nicht lesbaren und einer älteren lesbaren Stufe; API Test für `clock: null` mit 400; Browsertests gegen die angepasste Attrappe; volle Backend- und Frontend-Suites grün.

**Ergebnis:** DEC-101, ohne Migration. Holger hat am 31. Oktober 2026 zu H5 „Ja, Stufe nachtragen“ gewählt. `TicketSla.change` hält vor jedem Schreiben eines geänderten Zyklus (Statuswechsel, Kunde entfernt, Antwort gesendet, Priorität) die bis dahin erreichten Stufen unter derselben Sperre fest; die Überwachung nutzt dieselbe Methode `record`. `Escalations.due` nimmt einen Zeitpunkt vor dem letzten Stand als diesen Stand, so dass eine erst durch ein kleineres Budget fällige Stufe den Zeitpunkt der Budgetänderung erhält. Die Liste liest Kandidaten seitenweise (`SlaRepository.escalationsFor` mit Fortsetzung und ausgeschlossenen Projekten) bis 200 sichtbare Einträge. `Rule.Stage.violations` prüft eine fehlende Uhr zuerst. Testattrappe mit der Grenze von 200.

**Prüfungen:** Backend vollständig gegen PostgreSQL 16 lokal grün (55 Testklassen, 460 Tests), darunter `EscalationsTest` mit 8 Tests und 5 neue Tests in `SlaApiTest`. Frontend `tsc`, 77 Einheitentests und 139 Browsertests grün. CI auf PR #225 grün. Nicht lokal geprüft: Lifecycle Skript und Abbild ohne Docker, beides in der CI.

**Review:** Getrennte Nachprüfung durch Codex, Sitzung codex-20261101-task071-review-01, am festen Head 8602afe ([Bericht](docs/REVIEW_TASK-071_PR-225.md), PR #226): F1 bis F3 sowie H1, H2 und H5 behoben, kein neuer Befund, Empfehlung zur Abnahme. Codex hat 8 Tests aus `EscalationsTest`, 9 ausgewählte Fälle aus `SlaApiTest`, zwei eigene Zusatzfälle (zwei Prioritätswechsel ohne Überwachung dazwischen, Kunde nach der Schwelle entfernt) und die 8 SLA Browsertests ausgeführt, nicht die vollständigen Suites.

**Abnahme:** Holger, 2026-11-01, im Projektgespräch mit „gleich abnehmen“ auf die Frage, ob TASK-068, TASK-070 und TASK-071 ohne eigene Prüfung von TASK-068 abgenommen werden; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Aus der Nachprüfung H1 (die Liste ist bei gleichzeitigem Schreiben keine eingefrorene Momentaufnahme), H2 (der Nebenläufigkeitstest erzwingt nicht beide Reihenfolgen, gezielte Barrieren wären eine spätere Härtung), H3 (Zyklen, deren Stufen vor dieser Änderung nicht beim Anhalten gespeichert wurden, erhalten nach dem Fortsetzen den Zeitpunkt des Fortsetzens).

**Referenz:** Prüfbericht und Reservierung #224 (6ccb7eb), Ergebnis #225 (23afc8b), Nachprüfbericht #226 (a692820); verknüpft mit TASK-070 und DEC-101.

## TASK-070 SLA Eskalationen (A10 Teil 2)

**Bezug:** REQ-HD-005 (Eskalationen), ACC-002; OPEN-008. **Verantwortlich:** claude-20261030-sla-01. **Abgeschlossen:** 2026-11-01.

**Abnahmekriterien:** S-13 und H-11 als Tests, mehrere Ausführer erzeugen keine doppelte Stufe; die Liste zeigt nur Tickets, die die Person lesen darf, und nur Stufen ihrer Gruppen, Rechte werden beim Lesen geprüft; eine Pause oder Erfüllung vor der Schwelle erzeugt keine Stufe, eine bereits entstandene bleibt im Verlauf; Migration, Vertrag gegen Routen, Backend und Browser Tests.

**Fachliche Regeln** (von Holger am 30. Oktober 2026 mit den Vorschlägen 17 bis 20 zu OPEN-008 bestätigt): Stufen je Regel und Uhr mit Prozentwert und Empfängergruppe, Vorschlag 80 % und 100 % ohne feste Produktvorgabe; Hinweis am Ticket und Liste „SLA Eskalationen“ für Mitglieder der Gruppe mit Leserecht, keine Mail; jede Stufe je Ticket, Zyklus, Uhr und Stufe höchstens einmal, nach einem Ausfall nur die höchste fällige mit Protokoll der übersprungenen (H-11), Überwachung `sla.watch` jede Minute; keine automatische Zuweisung und kein Statuswechsel.

**Ergebnis:** DEC-100, Migration V0032. Stufen je Regelversion, wiederkehrende Aufgabe `sla.watch`, Tabelle `sla_escalation` mit einer Zeile je Zyklus, Uhr und Stufe, Port `GroupDirectory` des Berechtigungsmoduls, Liste `GET /api/v1/sla/escalations`, erreichte Stufen in der Ticketansicht; Vertrag [contracts/sla.openapi.yaml](contracts/sla.openapi.yaml), Beschreibung in [backend/README.md](backend/README.md#eskalationen-task-070). Oberfläche mit Stufen im Regelformular, Seite „SLA Eskalationen“ und Hinweis am Ticket; Demodaten mit Stufen je Uhr. Die Befunde der Prüfung sind mit TASK-071 behoben.

**Prüfungen:** Backend vollständig gegen PostgreSQL 16 lokal grün (55 Testklassen, 453 Tests), darunter `EscalationsTest` mit 6 Tests, vier neue Tests in `SlaApiTest` und `SlaContractTest` mit 12 Routen. Frontend `tsc`, 77 Einheitentests und 138 Browsertests grün. CI auf PR #223 grün, Lifecycle Skript und Abbild nur in der CI.

**Review:** Getrennte Prüfung durch Codex, Sitzung codex-20261031-task070-review-01 ([Bericht](docs/REVIEW_TASK-070_PR-223.md), PR #224): F1 und F2 (P2) und F3 (P3) sowie Hinweise H1 bis H5; F1 bis F3, H1, H2 und H5 mit TASK-071 behoben und nachgeprüft.

**Abnahme:** Holger, 2026-11-01, im Projektgespräch mit „gleich abnehmen“, zusammen mit TASK-068 und TASK-071; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): H3 der Prüfung (eine Stufe mit gelöschter Gruppe erreicht niemanden und muss vor dem Speichern repariert werden) und H4 („jede Minute“ ist das Intervall, keine harte Zusage der Verzögerung). Mail und Benachrichtigungen für Eskalationen gehören zu einem späteren Paket.

**Referenz:** Reservierung #220 (f55568c), Ergebnis #223 (f68438f), Prüfbericht #224 (6ccb7eb); verknüpft mit TASK-068, TASK-071 und DEC-100.

## TASK-068 SLA Fristen und Geschäftszeiten (A10 Teil 1)

**Bezug:** REQ-HD-003 (SLA Fristen), REQ-HD-004 (Geschäftszeiten), ACC-002; DEC-032; OPEN-008. **Verantwortlich:** claude-20261030-sla-01. **Abgeschlossen:** 2026-11-01.

**Abnahmekriterien:** Rechenbeispiele S-01 bis S-14 und H-09, H-10, H-12 aus docs/HELPDESK_SLA.md als Backend Tests, dazu Grenzauflösung bei Zeitumstellung; Kalender und Regeln versioniert, nur mit `sla.manage` änderbar, mit Audit, mehrdeutige Zuordnung mit 409 abgelehnt; Uhren in der Transaktion der auslösenden Änderung fortgeschrieben ohne doppelten oder verlorenen Zyklus; Fristen am Ticket nur mit Leserecht und ohne verborgene Felder; Migration, Vertrag, Backend Tests für Rechte, Zustände und Nebenläufigkeit, Browser Tests, Demodaten mit einem Kalender und einer Regel.

**Fachliche Regeln** (von Holger am 30. Oktober 2026 bestätigt, Klärung von OPEN-008):
1. Neues Ticketfeld `priority` mit den Werten Niedrig, Normal, Hoch, Kritisch, Vorgabe Normal, mit Feldregeln und Historie.
2. Budgets ohne Produktvorgabe: Erstreaktion und Lösung in Geschäftsminuten je Regel und Priorität; 120 und 480 Minuten nur in den Demodaten.
3. Zuordnung der Regel in der Reihenfolge Projekt mit Kunde und Tickettyp, Projekt mit Kunde, Standard des Projekts; zwei gleich passende Regeln werden beim Speichern abgelehnt; ohne Regel zeigt das Ticket „Keine SLA zugeordnet“.
4. Fristen nur für Tickets mit gesetztem Feld `customer`; ein später gesetzter Kunde startet mit dem Zeitpunkt aus Regel 7.
5. Neues Unternehmensrecht `sla.manage` für Kalender, Regeln und deren Zuordnung; Lesen der Fristen folgt der Leseregel des Tickets.
6. Kalender mit IANA Zeitzone, je Wochentag einem oder mehreren offenen Zeiträumen und datierten Ausnahmen; Zeitumstellung wie in docs/HELPDESK_SLA.md (nicht existierende Uhrzeit auf die nächste gültige, doppelte Startzeit auf das frühere, doppelte Endzeit auf das spätere Vorkommen). Ein laufender Zyklus behält die Fassung von Regel und Kalender, mit der er begann.
7. Start ist der erste dauerhafte Eingang: bei einer Mail der Zeitpunkt der Speicherung durch den Abruf, auch bei späterer Übernahme aus der Prüfwarteschlange (S-12); sonst die Anlage des Tickets. Der Date Header zählt nicht.
8. Qualifizierte Erstreaktion ist eine Antwort über SMTP im Zustand „gesendet“, zum Zeitpunkt der Annahme durch den Mailserver.
9. Jeder Status eines Ablaufs bekommt in der Projektkonfiguration eine SLA Art: offen (Vorgabe), wartet auf Kunde, gelöst, verworfen.
10. Kundenpause (DEC-032) beginnt mit dem Wechsel in „wartet auf Kunde“ und endet mit einer dem Ticket zugeordneten Kundenantwort oder dem nächsten Statuswechsel; eine Antwort des Supports beendet sie nicht.
11. Lösung ist erfüllt, wenn das Ticket in „gelöst“ steht und im Zyklus mindestens eine Antwort gesendet wurde, zum späteren der beiden Zeitpunkte (H-09); „verworfen“ beendet den Zyklus als Abbruch.
12. Rückkehr aus „gelöst“ in einen offenen Status beginnt einen neuen Zyklus mit neuem Budget (S-10); eine Kundenmail allein öffnet nicht wieder.
13. Prioritätswechsel: neues Budget minus verbrauchte Zeit, bei negativem Rest ab diesem Moment verletzt (S-09); erfüllte Uhren bleiben erfüllt.
14. Das Ticket zeigt je Uhr Zustand (läuft, pausiert, erfüllt, verletzt, abgebrochen), Fälligkeit mit Zeitzone, verbleibende Geschäftszeit, Regel und Kalender; während einer Pause nur das Restbudget.

**Ergebnis:** DEC-098, Migration V0030. Modul `sla` mit Kalendern, Regeln, Priorität und Zyklen mit je einer Uhr für Erstreaktion und Lösung, Vertrag [contracts/sla.openapi.yaml](contracts/sla.openapi.yaml), Beschreibung in [backend/README.md](backend/README.md#servicefristen-task-068). Der Helpdesk meldet `TicketCustomerChanged`, `ReplySent` und `CustomerAnswered` und stellt `CustomerDirectory` bereit; Tickets haben das Feld `priority`, die Projektkonfiguration je Status die SLA Art. Oberfläche: Seite „Servicefristen“, Abschnitt „Priorität und Fristen“ am Ticket, SLA Art in den Projekteinstellungen. Demodaten mit Kalender „Bürozeiten“ und Regel „Helpdesk Standard“.

**Prüfungen:** Backend vollständig gegen PostgreSQL 16 lokal grün (54 Testklassen, 443 Tests), darunter `SlaCalculationTest` mit 24 Tests, `SlaApiTest` mit 10 Tests, `SlaContractTest` mit 11 Routen und ein Test über den echten Mailweg in `HelpdeskApiTest`. Frontend `tsc`, 77 Einheitentests und 135 Browsertests grün. CI auf PR #222 grün, Bildprüfung mit Demodaten, Lifecycle Skript und Abbild nur in der CI.

**Review:** Keine eigene getrennte Prüfung. Die Codex Prüfung von TASK-070 und die Nachprüfung von TASK-071 haben die Fristuhren nur dort gelesen, wo die Eskalationen sie nutzen; die Nachprüfung weist ausdrücklich darauf hin, dass für TASK-068 keine eigene Prüfung vorliegt. Holger hat auf diese Frage hin ohne sie abgenommen.

**Abnahme:** Holger, 2026-11-01, im Projektgespräch mit „gleich abnehmen“, zusammen mit TASK-070 und TASK-071; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (nicht beauftragt): Eine geänderte SLA Art wirkt erst beim nächsten Statuswechsel eines Tickets; eine später angelegte Regel gilt nicht für Tickets, deren Kunde schon gesetzt war; ein Kundenwechsel von A nach B behält den laufenden Zyklus; laufende Zyklen werden nicht neu bewertet. Eine getrennte technische Prüfung von TASK-068 kann später nachgeholt werden.

**Referenz:** Reservierung #220 (f55568c), Ergebnis #222 (9f0abba); verknüpft mit TASK-070 und DEC-098.

## TASK-066 Befund F1 und Hinweis H2 der Codex Prüfung von TASK-065 beheben

**Bezug:** REQ-OPS-006 (Hintergrundaufträge). **Verantwortlich:** claude-20261030-jobsfix-04. **Abgeschlossen:** 2026-10-30.

**Abnahmekriterien:** Die neuen Browsertests sind mit dem Stand nach TASK-065 rot, sofern sie eine Lücke des Produkts zeigen, und mit der Korrektur grün; alle Frontend und Browsertests grün. Holger nimmt TASK-065 und TASK-066 zusammen ab.

**Ergebnis:** DEC-096. `JobsPage` zählt je Listenabruf und je Abruf der Übersicht eine eigene Nummer (`listRequest`, `summaryRequest`) und übernimmt nur die Antwort des zuletzt gestarteten Abrufs; das ersetzt die Laderunden aus TASK-065. `jobs.test.mjs` hat eine gemeinsame Hilfe `hold`, die passende Listenabrufe zurückhält und beim Freigeben bis zum Eintreffen der Antwort wartet, und zwei neue Tests (verspätete ältere Seite nach Filterwechsel, verspätetes erstes „Aktualisieren“).

**Prüfungen:** Frontend `npm run verify` mit 77 Tests und `npm run test:browser` mit 131 Tests grün; `jobs.test.mjs` dreimal hintereinander grün. Mit der Seite vor TASK-065 (main 72920f1) sind alle drei Tests der verspäteten Antworten rot; mit der Seite nach TASK-065 sind sie grün, weil die Laderunden diese Fälle schon abdeckten. Die Absicherung überlappender Abrufe derselben Runde (F1) ist über die Oberfläche nicht erreichbar, weil „Ältere Aufträge laden“ während eines Abrufs gesperrt ist, und hat deshalb keinen eigenen roten Browsertest. Backend unverändert, nicht erneut ausgeführt.

**Review:** Keine weitere getrennte Prüfung; Holger hat auf die Empfehlung hin ohne sie abgenommen, weil TASK-066 nur die Jobübersicht und ihre Tests ändert und die CI grün ist.

**Abnahme:** Holger, 2026-10-30, im Projektgespräch mit „Dann sind abgenommen“ auf die Empfehlung, TASK-065 und TASK-066 jetzt zusammen abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (gemeinsam für TASK-065 und TASK-066, nicht beauftragt):
1. Aus der Codex Nachprüfung von TASK-054 ([Bericht](docs/REVIEW_TASK-054_PR-179.md)): H1 (nach Verlust der Reservierung kann ein alter Versuch neben einem neuen weiterlaufen; Bearbeiter halten ihre Wirkung unter der Auftragskennung fest), H2 (Prozessuhren, Lebensdauer der Dedup-Schlüssel, Wiederholung alter wiederkehrender Aufgaben), H3 (Nutzdaten in `job.payload` liegen in der Verantwortung des Aufrufers), H4 (README Satz zum Ausführer im Webprozess und Kommentar in V0025).
2. Aus der Codex Prüfung von TASK-065: H1 (eine alte Antwort, die vor dem Start des neuen Abrufs ankommt, steht bis zu dessen Antwort kurz da).

**Referenz:** Reservierung mit Prüfbericht #215 (375c142), Ergebnis #216 (3c3ed3f); verknüpft mit TASK-065 und DEC-096.

## TASK-065 Befunde F1 und F2 der Codex Nachprüfung von TASK-054 beheben

**Bezug:** REQ-OPS-006 (Hintergrundaufträge), REQ-HD-005 (keine Mehrfachaktion nach Neustart oder Wiederholung). **Verantwortlich:** claude-20261030-jobsfix-03. **Abgeschlossen:** 2026-10-30.

**Abnahmekriterien:** Regressionstests mit echter Datenbank für beide Reihenfolgen verspäteter Ergebnisse (alter Erfolg vor neuem Fehler und alter Fehler vor neuem Erfolg) sowie für einen alten Versuch nach erneutem Einstellen durch die Verwaltung; ein Browsertest mit umgekehrter Antwortreihenfolge beim Filterwechsel; alle Backend Tests einschließlich der Helpdesk Tests, Frontend und Browsertests grün. Getrennte KI prüft das Ergebnis (DEC-040); Holger nimmt ab.

**Ergebnis:** DEC-095. F1: `JobRepository.claim` vergibt je Übernahme eine eigene Kennung in `lease_owner` (Ausführer, `#`, Zufallskennung); `renew`, `succeed`, `fail` und `giveBack` prüfen diese Kennung, `JobExecutor` führt seine laufenden Versuche je Kennung. F2: `JobsPage` zählt Laderunden und verwirft Antworten älterer Runden für Liste und Übersicht. README des Backends beschreibt die Grenze gleichzeitiger Versuche nach Verlust der Reservierung genauer.

**Prüfungen:** Backend `./mvnw verify` gegen lokales PostgreSQL 16 (JDK 21) mit 407 Tests grün, darunter drei neue Tests in `JobExecutorTest` (alter Erfolg vor neuem endgültigen Fehler mit Verlängerung des neuen Versuchs über die Reservierungsdauer hinaus, alter Fehler vor neuem Erfolg, alter Versuch nach erneutem Einstellen durch die Verwaltung) und alle 40 Helpdesk API Tests. Mit dem alten Verhalten (eine Kennung je Ausführer) sind alle drei neuen Tests rot. Frontend `npm run verify` mit 77 Tests und 129 Browsertests grün; der neue Browsertest hält die Antwort für „Gescheitert“ zurück und ist mit der alten Seite rot. Nicht lokal ausgeführt: PostgreSQL 18.6 im Container und `backend/scripts/lifecycle-check.sh` (keine Migration), beides läuft in CI.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-065_PR-214.md), PR #215): Kern von F1 und F2 plausibel behoben, kein P1 oder P2, F1 P3 (Seitenabrufe derselben Laderunde nicht einzeln versioniert) und H2 (fehlende Browsertests) durch TASK-066 behoben, H1 bleibt Hinweis. Codex hat keine Tests ausgeführt.

**Abnahme:** Holger, 2026-10-30, im Projektgespräch mit „Dann sind abgenommen“ auf die Empfehlung, TASK-065 und TASK-066 jetzt zusammen abzunehmen; bestätigt durch Merge dieses Abschluss PR.

**Referenz:** Reservierung #213 (ca618a1), Ergebnis #214 (7dd7c84); verknüpft mit TASK-054, TASK-066 und DEC-095.

## TASK-064 Befund F1 und Hinweis H2 der Codex Prüfung von TASK-063 beheben

**Bezug:** REQ-HD-001 (Antworten an Kunden), REQ-TKT-005 (unklare Zustellung). **Verantwortlich:** claude-20261030-replyfix-03. **Abgeschlossen:** 2026-10-30.

**Abnahmekriterien:** Ein Dekodierungs Roundtrip Test für normale, lange, internationale und wie kodierte Wörter aussehende Betreffe; der Abbruchtest erzwingt seine Reihenfolge selbst; alle Backend, Frontend und Browsertests grün. Holger nimmt TASK-058, TASK-062, TASK-063 und TASK-064 zusammen ab.

**Ergebnis:** DEC-094, keine Migration. `SmtpMailSender.subject` sendet einen Betreff mit `=?` immer als kodierte Wörter, sodass er beim Empfänger unverändert ankommt. `ScriptedSmtp` liest im Modus `DROP_IN_DATA` die Mail bis zur Abschlusszeile, verwirft sie und beendet die Verbindung ohne Antwort; der Absender hat damit immer die ganze Mail geschrieben, unabhängig von seinen Puffern. Neue Tests `ScriptedSmtpTest` treiben den Testserver zeilenweise. Die Zeitreserve einer SMTP Antwort in `HelpdeskApiTest` steigt von 20 auf 60 Sekunden; die übrigen Reserven (Verbindungsaufbau 5 Sekunden gegen die 6 Sekunden von `SLOW_ACCEPT`, 30 Sekunden für das Ende eines freigegebenen Auftrags) bleiben, weil sie dort Absicht oder unkritisch sind. Beschreibung in backend/README.md und docs/HELPDESK_SLA.md.

**Prüfungen:** Backend `./mvnw verify` gegen PostgreSQL 16 mit 404 Tests ohne Fehler, darunter der neue Einheitentest `everySubjectArrivesAsItWasTyped` (acht Betreffe, Rückdekodierung über die Bibliothek und über die gesendete Kopfzeile) und drei neue Tests in `ScriptedSmtpTest` (Verbindungsende vor der Abschlusszeile, verworfene Mail ohne Antwort, vollständige Mail). Gegen den Stand vor der Korrektur ist der Betrefftest rot (`=?UTF-8?B?SGFsbG8=?=` kam als `Hallo` an). Frontend und Browsertests nicht ausgeführt, weil sich dort nichts ändert; sie laufen in CI. Nicht lokal ausgeführt: `backend/scripts/lifecycle-check.sh` mit Docker (keine neue Migration), läuft in CI.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-064_PR-210.md), abgelegt mit diesem Abschluss PR): F1 und H2 behoben, kein neuer P1 oder P2 Befund, F1 P3 und H1 zur Testhärtung; Empfehlung gemeinsame Abnahme. Codex hat keine Tests ausgeführt.

**Abnahme:** Holger, 2026-10-30, im Projektgespräch mit der Wahl „Ja, jetzt abnehmen“ auf die Frage „Nimmst du TASK-058, 062, 063 und 064 jetzt zusammen ab?“ nach der Codex Prüfung von TASK-064; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben** (gemeinsam für TASK-058 und TASK-062 bis TASK-064, nicht beauftragt):
1. Aus der Claude Prüfung von TASK-058: H1 (eigene Antwort nur an der Message-ID erkannt), H2 (keine Wiederholungssicherheit der Bestätigung), H3 (Reihenfolge des Verlaufs nach Kopfdatum), H4 (kurzes Fenster für vorübergehende Fehler), H5 (Systemübergänge auf Personen gebucht), H6 (Testlücken), H7 (angehängte Kundenantworten fallen ohne Benachrichtigung nicht auf; braucht eine fachliche Entscheidung), H8 (Beschreibung der Sperrreihenfolge).
2. Aus der Codex Prüfung von TASK-058: H1 (Gruppenrechte bei der Bestätigung), H2 (Auftragsschlüssel sichert keine wiederholte HTTP Bestätigung), H3 (Übersicht kann offene Antworten ausblenden), H4 (Konfliktregel mehrerer Referenzen, Vertragsgrenzen), H5 (weitere Regressionen).
3. Aus der Codex Prüfung von TASK-062: H2 (bewusst enge Adressregel, auch Kleinschreibung des lokalen Teils), H3, H5 und die nicht garantierte Gesamtlaufzeit eines Auftrags aus C-F4.
4. Aus der Codex Prüfung von TASK-063: H1 (keine allgemeine Freigabe aller Sperrreihenfolgen) und H3 (Klärung über mehrere Transaktionen, neue Einträge hinter einer passierten Kennung erst im nächsten Lauf; `ScriptedSmtp.close` prüft das Threadende nicht).
5. Aus der Codex Prüfung von TASK-064: F1 P3 (Socket Selbsttests in `ScriptedSmtpTest` ohne Lesezeitlimit) und H1 (Offenprüfung vor der Abschlusszeile zu schwach); reine Testhärtung.
6. Ein Abbruch innerhalb der Maildaten bleibt für den Absender unklar (DEC-093).

**Referenz:** Reservierung #209 (a628d4f), Ergebnis #210 (a5e60ed); verknüpft mit TASK-063 und DEC-094.

## TASK-063 Befunde der Codex Prüfung von TASK-062 beheben

**Bezug:** REQ-HD-001 (erkennbare ausstehende Sendungen), REQ-HD-002 (Zuordnung von Antworten), REQ-TKT-005 (unklare Zustellung). **Verantwortlich:** claude-20261030-replyfix-02. **Abgeschlossen:** 2026-10-30.

**Abnahmekriterien:** Regressionstests für eine Wiederholung in der Jobverwaltung gleichzeitig mit der Klärung, lange Betreffe und Namen, beide Reihenfolgen der Kundengrenze, einen Abbruch im Inhalt der Mail, ein ungültiges `by` und mehr als 200 aktive Antworten vor einer verwaisten; alle Backend, Frontend und Browsertests grün. Getrennte KI prüft das Ergebnis (DEC-040); Holger nimmt TASK-058, TASK-062 und TASK-063 zusammen ab.

**Ergebnis:** DEC-093, keine Migration. `Jobs.active` liest den Auftrag mit geteilter Zeilensperre (`JobRepository.shareState`), Wiederholung und Abbruch der Jobverwaltung warten darauf; `SmtpMailSender` faltet den Betreff, zerlegt lange Folgen in kodierte Wörter, kürzt Namen auf 200 Zeichen, lehnt Steuerzeichen im Betreff ab und prüft jede Kopfzeile auf 998 Zeichen; ein ungültiges `by` endet als `helpdesk.job_invalid`; `ReplyWatch` geht seitenweise durch alle wartenden Antworten; `ScriptedSmtp` zählt nur vollständige Mails als übergeben (neuer Modus `DROP_IN_DATA`, Liste `broken`), schließt offene Verbindungen und wartet auf seinen Thread. Neuer Fehlercode `helpdesk.job_invalid` in Vertrag und Oberfläche. Beschreibung in backend/README.md und docs/HELPDESK_SLA.md.

**Prüfungen:** Backend `./mvnw verify` gegen PostgreSQL 16 mit 400 Tests, darunter vier neue API Tests (Wiederholung der Jobverwaltung gleichzeitig mit der Klärung in beiden Reihenfolgen, ungültiges `by`, 250 Antworten mit wartendem Auftrag vor einer verwaisten, Abbruch innerhalb der Maildaten), der neu geschriebene Test der Kundengrenze mit echtem Anhängen vor dem Kundenwechsel und zwei neue Einheitentests (lange Betreffe und Namen, Betreff mit Zeilenumbruch). Gegen den Stand vor der Korrektur (main ae1bd96) sind fünf der neuen Tests rot (Wiederholung, ungültiges `by`, viele Antworten, lange Kopfzeilen, Zeilenumbruch im Betreff); der Test der Kundengrenze und der Abbruch in den Daten sind dort grün, weil sie Testlücken schließen, keinen Fehler des Produkts. Frontend `npm run verify` mit 77 Tests und 128 Browser Tests grün. Nicht lokal ausgeführt: `backend/scripts/lifecycle-check.sh` mit Docker (keine neue Migration), läuft in CI.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-063_PR-208.md), PR #209): F1 bis F4, H1 und H6 behoben, H4 verbessert, neuer F1 P3 (Betreff wie kodiertes Wort) durch TASK-064 behoben, Hinweise H1 bis H3.

**Abnahme:** Holger, 2026-10-30, im Projektgespräch mit der Wahl „Ja, jetzt abnehmen“ auf die Frage „Nimmst du TASK-058, 062, 063 und 064 jetzt zusammen ab?“ nach der Codex Prüfung von TASK-064; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** siehe TASK-064.

**Referenz:** Reservierung #207 (ae1bd96), Ergebnis #208 (86c0faa), Prüfbericht #209 (a628d4f); verknüpft mit TASK-062, TASK-064 und DEC-093.

## TASK-062 Befunde der Prüfungen von TASK-058 beheben

**Bezug:** REQ-HD-001 (erkennbare ausstehende Sendungen), REQ-HD-002 (Zuordnung von Antworten), REQ-TKT-005 (unklare Zustellung). **Verantwortlich:** claude-20261030-replyfix-01. **Abgeschlossen:** 2026-10-30.

**Abnahmekriterien:** Regressionstests für die drei Fälle verwaister Antworten mit echter Lease Freigabe, für beide Ergebnisreihenfolgen eines alten Versuchs nach einer neuen Runde, für das erneute Senden nach Austritt des Urhebers, für Adressen mit Kommentar und Zeilenumbruch, Gruppen und Steuerzeichen bei Postfach und Kontakt, für die Zeilenlänge mit 20 langen Message-IDs, für die Einordnung vor und nach dem Datenende sowie eine späte Annahme innerhalb des neuen Zeitlimits und für einen Kundenwechsel zwischen Vergleich und Anhängen in beiden Commit Reihenfolgen; die neuen Tests sind vor der Korrektur rot und danach grün; alle Backend, Frontend und Browsertests grün. Getrennte KI prüft das Ergebnis (DEC-040); Holger nimmt TASK-058 und TASK-062 zusammen ab.

**Ergebnis:** DEC-092, keine Migration. Neue wiederkehrende Aufgabe `helpdesk.replies` (`ReplyWatch`) und Klärung bei jeder Aktion einer Person mit dem Port `Jobs.active`; Ausgang eines Versuchs nur für den eigenen Auftrag unter der Sperre der Antwort; Auftrag mit Nutzlast `by` der bestätigenden Person; strenge einfache Adressen in `DirectoryService.normalizedAddress`, Namen ohne Steuerzeichen, geprüfte und gefaltete Message-IDs; `SmtpMailSender` unterscheidet die Phasen über das Datenende und nutzt `taskmanager.helpdesk.smtp-timeout` (Standard zehn Minuten), Zeitlimit des Auftrags fünf Minuten darüber; Sperre je Ticket für Kundenvergleich, Kundenwechsel und Nehmen aus der Prüfwarteschlange. Neue Fehlercodes `helpdesk.job_ended` und `helpdesk.send_broken` in Vertrag und Oberfläche. Beschreibung in backend/README.md und docs/HELPDESK_SLA.md.

**Prüfungen:** Backend `./mvnw verify` gegen PostgreSQL 16 mit 394 Tests, darunter neun neue API Tests in `HelpdeskApiTest` (verwaiste Antworten mit echter Lease Freigabe und Abbruch in der Jobverwaltung, Klärung bei Aktion vor der Aufgabe, beide Reihenfolgen alter Versuche, Austritt der verfassenden und der bestätigenden Person, Adressen bei Kontakt und Postfach, früher gespeicherte Adresse, Abbruch vor dem Datenende, späte Annahme nach sechs Sekunden bei fünf Sekunden Verbindungszeitlimit, Kundenwechsel in beiden Sperrreihenfolgen) und fünf Einheitentests in `SmtpMailSenderTest` (Adressen, Gruppen, Namen mit Zeilenumbruch, ungültige Message-IDs, 20 Referenzen mit je etwa 250 Zeichen). Gegen den Stand vor der Korrektur (main 42f2183) sind 13 der 14 neuen Tests rot; grün blieb dort nur die Ablehnung zusammengesetzter Adressen über die API, die schon der alte Parser abwies. Zusätzlich gezielt geprüft: ohne die Auftragsprüfung beim Ausgang wird der Reihenfolgetest rot. Frontend `npm run verify` mit 77 Tests und 128 Browser Tests grün (ein erster paralleler Lauf hatte einen Ausreißer im Designtest „a typed color is checked before it is shown“ unter Last, der Wiederholungslauf war vollständig grün). Nicht lokal ausgeführt: `backend/scripts/lifecycle-check.sh` mit Docker, ohne neue Migration unverändert, läuft in CI.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-062_PR-206.md), PR #207): Korrekturen nachvollziehbar, F1 P2 (Klärung gegen Wiederholung der Jobverwaltung) und F2 bis F4 P3, durch TASK-063 behoben.

**Abnahme:** Holger, 2026-10-30, im Projektgespräch mit der Wahl „Ja, jetzt abnehmen“ auf die Frage „Nimmst du TASK-058, 062, 063 und 064 jetzt zusammen ab?“ nach der Codex Prüfung von TASK-064; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** siehe TASK-064.

**Referenz:** Reservierung #204 (42f2183) mit Nachtrag #205 (2751a28), Ergebnis #206 (e975fcb), Prüfbericht #207 (ae1bd96); verknüpft mit TASK-058, TASK-063 und DEC-092.

## TASK-058 Helpdesk Antworten über SMTP (Paket A9, Teil 2)

**Bezug:** REQ-HD-001 (Versand, erkennbare ausstehende Sendungen), REQ-HD-002 (Antworten zuordnen, Wiederholungen, Schleifen), REQ-HD-005, REQ-TKT-005 (interne Versandaufträge, unklare Zustellung). **Verantwortlich:** claude-20261028-helpdesk-01. **Abgeschlossen:** 2026-10-30.

**Abnahmekriterien:** Vorschlag der Sitzung, zur Prüfung:
1. Nur mit `helpdesk.reply`, `ticket.read` und den Leseregeln für `mail` und `contact`; Empfänger nur Adressen des Kontakts des Tickets, Absender nur sendende Postfächer des Projekts; ohne Kontakt 409. Die Oberfläche zeigt Empfänger und Absender vor der Bestätigung.
2. Je bestätigter Antwort genau ein Versandauftrag in derselben Transaktion wie Antwort, Historie und Audit, auch nach Neustart oder mit zwei Ausführern.
3. Vor dem Versand prüft der Auftrag Projekt, aktiven Urheber mit Mitgliedschaft, Postfach und Empfänger; eine geänderte Lage endet als nicht gesendet ohne Versand.
4. Vorübergehende Fehler vor der Übergabe werden wiederholt, endgültige Ablehnungen enden als nicht gesendet; eine fehlende Antwort des Servers nach der Übergabe und ein Versuch, der die Antwort noch im Versand findet, ergeben Versand unklar ohne automatische Wiederholung.
5. Erneut senden nur für nicht gesendete Antworten oder für unklare mit bestätigtem Duplikatrisiko; eine unklare lässt sich als angekommen festhalten.
6. Die Antwort des Kunden mit `In-Reply-To` oder `References` auf eine Antwort landet ohne neues Ticket im Ticket der Antwort nur bei bestätigtem Absender des Kunden des Tickets, sonst in der Prüfwarteschlange mit Verweis und Übernahme dorthin.
7. Keine Antwort auf automatische Mails; eine zurückkommende eigene Antwort wird als automatisch vermerkt. Keine Mailschleife mit einem Autoresponder.
8. Nicht angenommene Antworten sind für Personen mit `helpdesk.reply` im Projekt sichtbar; Protokolle enthalten keinen Text des Mailservers.

**Ergebnis:** Modul `helpdesk` mit `ReplyService`, `ReplySender`, `SmtpMailSender`, Migration V0028, Vertrag `contracts/helpdesk.openapi.yaml` (sechs neue Routen), Oberfläche am Ticket und in der Prüfwarteschlange, Beschreibung in backend/README.md und docs/HELPDESK_SLA.md, Entscheidung DEC-091.

**Prüfungen:** Backend `./mvnw verify` gegen PostgreSQL 16 mit 380 Tests, darunter sechs neue Tests der Antworten gegen GreenMail und `ScriptedSmtp` (Abbruch nach DATA, Ablehnung 550 und 451); Frontend `npm run verify` und 128 Browser Tests, davon vier neue. Nicht lokal ausgeführt: `backend/scripts/lifecycle-check.sh` mit Docker; die Migrationsliste ist angepasst, der Lauf erfolgt in CI.

**Review:** Zwei getrennte Prüfungen: Claude ([Bericht](docs/REVIEW_TASK-058_PR-202.md), PR #203, F1 P2, F2 bis F4 P3, Hinweise H1 bis H8) und Codex ([Bericht](docs/REVIEW_TASK-058_PR-202_CODEX.md), PR #205, F1 bis F4 P2, Hinweise H1 bis H5); alle Befunde durch TASK-062 bis TASK-064 behoben. Die geschärften Abnahmekriterien oben hat die Sitzung vorgeschlagen; Holger hat sie mit der Abnahme angenommen.

**Abnahme:** Holger, 2026-10-30, im Projektgespräch mit der Wahl „Ja, jetzt abnehmen“ auf die Frage „Nimmst du TASK-058, 062, 063 und 064 jetzt zusammen ab?“ nach der Codex Prüfung von TASK-064; bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** siehe TASK-064.

**Referenz:** Freigabe mit DEC-090 (#201, abbac70), Ergebnis #202 (ab9a6ee), Prüfberichte #203 (5ace9ab) und #205 (2751a28); verknüpft mit TASK-057, TASK-062 und DEC-091.

## TASK-061 Befunde S1 und S2 der Nachprüfung von TASK-060 beheben

**Bezug:** REQ-HD-002 (Duplikate, Zuordnung), REQ-ORG-002. **Verantwortlich:** claude-20261029-helpdeskfix-03. **Abgeschlossen:** 2026-10-29.

**Abnahmekriterien:** Regressionstest E1 des Prüfberichts: dieselbe Mail in alter und neuer Generation ergibt genau ein Ticket, auch in umgekehrter Reihenfolge; Regressionen für verschachtelte Gruppe, fehlendes Semikolon und nicht geschlossenen Anzeigenamen in To und Cc führen in die Prüfwarteschlange, auch über `headerOnly`; die neuen Tests sind vor der Korrektur rot und danach grün; alle Backend, Frontend und Browsertests grün, der Sitzungstest mehrfach hintereinander. Getrennte KI prüft das Ergebnis (DEC-040); Holger nimmt TASK-057, TASK-059, TASK-060 und TASK-061 zusammen ab.

**Ergebnis:** DEC-089, präzisiert durch DEC-090; keine Migration, keine Vertragsänderung (PR #199):
- S1: `HelpdeskRepository.lockCurrent` sperrt die Postfachzeile und prüft Quelle und UIDVALIDITY in der Transaktion des Eintrags. Ab dem Commit eines Neustarts des Ordners oder einer neuen Quelle schreibt ein überholter Abruf weder Eingang noch Ticket noch Position. Berichtigung durch DEC-090: Die ursprünglich zugesagte ausbleibende Lesemarkierung gilt nicht; eine schon gespeicherte Mail kann der überholte Abruf noch auf dem Server als gelesen markieren (T1).
- S2: Empfängerzeilen und Gruppen werden streng gelesen; verschachtelte, nicht abgeschlossene Gruppen und offene Anzeigenamen führen zu `recipients_incomplete`, auch über `headerOnly`.
- H1: Der Testadapter `ScriptedMailbox` liest übergroße Mails über `ParsedMail.headerOnly`.
- H2: Der Browsertest zum Sitzungsende wartet, bis die Seite keine Anfragen mehr offen hat; der Fall „a right withdrawn in another browser…“ wartet auf das Verschwinden des Titelfelds.
- H3: verbindlicher Zeitpunkt in DEC-089, backend/README.md und dem Nachtrag in docs/HELPDESK_SLA.md.

**Prüfungen:** CI grün auf PR #199. Lokal (Java 21, PostgreSQL 16): 374 Backendtests, Frontend `npm run verify`, alle 124 Browsertests, Sitzungsende-Test achtmal hintereinander grün; die Regressionen zu S1 und S2 waren ohne die Korrektur rot. Die Nachprüfung lief die Backendsuite selbst: 374 Tests mit einem Fehler in `LdapLoginTest` (siehe Offen), isoliert grün. Nicht lokal: Java 25, PostgreSQL 18 und Image (CI).

**Review:** Getrennte Nachprüfung durch Codex ([Bericht](docs/REVIEW_TASK-061_PR-199.md), PR #200): S1 und S2 behoben, Befund T1 (P3, Lesemarkierung nach neuer Quelle), Hinweise H1 bis H3.

**Abnahme:** Holger, 2026-10-29, im Projektgespräch mit der Wahl „Abnehmen, H2 und H4 klären“ und danach „Beides so lassen“ (DEC-090); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:**
1. T1: Ein überholter Abruf kann eine schon gespeicherte Mail noch als gelesen markieren; als schwächere Zusage in DEC-090 festgehalten, Korrektur nicht beauftragt.
2. `LdapLoginTest.java:515` (vier gleichzeitige Erstanmeldungen) war im Gesamtlauf der Nachprüfung einmal rot; nicht untersucht.

**Referenz:** Reservierung #198 (4b720c6), Ergebnis #199 (c49a53f), Prüfbericht #200 (80144bf); verknüpft mit TASK-060, DEC-089 und DEC-090.

## TASK-060 Befunde R1 bis R3 der Nachprüfung von TASK-059 beheben

**Bezug:** REQ-HD-002 (Duplikate, Zuordnung), REQ-ORG-002, Feldrechte nach DEC-067. **Verantwortlich:** claude-20261028-helpdeskfix-02. **Abgeschlossen:** 2026-10-29.

**Abnahmekriterien:** Für jeden Befund ein Regressionstest nach der Nachstellung im Prüfbericht (E6, E1, E2), der vor der Korrektur rot und danach grün ist; nach überlappenden Abrufen über einen Wechsel der UIDVALIDITY wird die neue Mail übernommen; ein fremder Kundenkontakt in einer Gruppe in To oder CC führt in die Prüfwarteschlange, ebenso insgesamt 1001 Empfänger bei beliebiger Aufteilung auf To und CC, 1000 dagegen nicht; alle Backend, Frontend und Browsertests grün. Getrennte KI prüft das Ergebnis (DEC-040); Holger nimmt fachlich ab.

**Ergebnis:** DEC-088, keine Migration und keine Vertragsänderung (PR #196):
- R1: Die Quelle ist die Abrufgeneration und wächst auch mit jedem neuen UIDVALIDITY; Beginn und Neustart eines Ordners gelten nur gegen den gelesenen Stand, die Position rückt nur für Quelle und UIDVALIDITY des Abrufs vor.
- R2: Adressgruppen werden in ihre Adressen aufgelöst, eine unlesbare Gruppe macht die Empfänger unvollständig.
- R3: Eine Grenze von 1000 Empfängern für To und Cc zusammen, auch beim Lesen nur des Kopfs.
- Testmodell der Browsertests: Kontakte in der Kundenauswahl nur mit Lese und Schreibregel für `contact`.
- Neuer Testadapter `ScriptedMailbox` für feste Abläufe des Abrufs.

**Prüfungen:** CI grün auf PR #196. Lokal (Java 21, PostgreSQL 16): 370 Backendtests, Frontend `npm run verify`, alle 124 Browsertests; die vier neuen Fälle in `HelpdeskApiTest` und der Browserfall „follows the field rules“ waren vor der Korrektur rot. Nicht lokal: Java 25, PostgreSQL 18 und Image (CI).

**Review:** Getrennte Nachprüfung durch Codex ([Bericht](docs/REVIEW_TASK-060_PR-196.md), PR #197): R1 bis R3 behoben, neue Befunde S1 (zweites Ticket aus überholtem Abruf) und S2 (nachsichtiges Lesen von Gruppen), beide über TASK-061 behoben; Hinweise H1 bis H3 ebenfalls in TASK-061.

**Abnahme:** Holger, 2026-10-29, gemeinsam mit TASK-057, TASK-059 und TASK-061 (DEC-090); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** Keine eigenen; siehe TASK-061.

**Referenz:** Reservierung #195 (463c3e4), Ergebnis #196 (c22d6f7), Prüfbericht #197 (e4c7bef); verknüpft mit TASK-059, TASK-061 und DEC-088.

## TASK-059 Befunde F1 bis F5 der Prüfung von TASK-057 beheben

**Bezug:** REQ-HD-001 (geschützte Zugangsdaten), REQ-HD-002 (Duplikate, Zuordnung), REQ-ORG-002, Feldrechte nach DEC-067. **Verantwortlich:** claude-20261028-helpdeskfix-01. **Abgeschlossen:** 2026-10-29.

**Abnahmekriterien:** Für jeden Befund ein Regressionstest nach der Nachstellung im Prüfbericht (E2, E3, E4, E6, E7), der vor der Korrektur rot und danach grün ist; kein Passwort im Protokoll bei einem Server, der die Anmeldung spiegelt; keine doppelten Tickets bei mehr wieder aufgetauchten Nachrichten als dem Paketlimit; keine übergangene Nachricht nach Wechsel von Konto oder Ordner; keine Kontaktdaten ohne Leserecht auf `contact`; ein fremder Kunde an beliebiger Empfängerposition führt in die Prüfwarteschlange; alle Backend, Frontend und Browsertests grün. Getrennte KI prüft das Ergebnis (DEC-040); Holger nimmt TASK-057 und TASK-059 zusammen ab.

**Ergebnis:** DEC-087 mit Korrekturmigration V0027 (PR #193):
- F1: Protokoll nur mit Postfach, Code und Klassen der Ursachen, nie mit dem Text des Mailservers.
- F2: Abgleichgrenze `compare_until` am Postfach, Abgleich und Eintrag unter Sperre des Postfachs, gültig über alle Pakete, Fehler und Neustarts.
- F3: Quelle `source` am Postfach und in der Herkunft jeder Mail, Positionen nur für die aktuelle Quelle.
- F4: Kundenauswahl nach den Lese und Schreibregeln für `customer` und `contact`.
- F5: Alle Empfänger bis 1000 werden geprüft, sonst Grund `recipients_incomplete`.
- H1: Vertrauensvoraussetzung an den eigenen Empfangsserver dokumentiert.
- H3: stabile Browsertests des Helpdesks; Backendtests mit höchstens acht offenen Spring Kontexten (`src/test/resources/spring.properties`).

**Prüfungen:** CI grün auf PR #193. Lokal (Java 21, PostgreSQL 16.15): `./mvnw clean verify` mit 366 Tests, `scripts/lifecycle-check.sh`, Frontend `npm run verify`, alle 124 Browsertests, `helpdesk.test.mjs` dreimal hintereinander; die fünf neuen Fälle waren vor der Korrektur rot. Nicht lokal: Java 25, PostgreSQL 18 und Image (CI).

**Review:** Getrennte Nachprüfung durch Codex ([Bericht](docs/REVIEW_TASK-059_PR-193.md), PR #194): F1 bis F5 behoben, neue Befunde R1 bis R3, über TASK-060 behoben.

**Abnahme:** Holger, 2026-10-29, gemeinsam mit TASK-057, TASK-060 und TASK-061 (DEC-090); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** Keine eigenen; siehe TASK-057 und TASK-061.

**Referenz:** Reservierung #192 (d65f05d), Ergebnis #193 (059de83), Prüfbericht #194 (6872405); verknüpft mit TASK-057, TASK-060 und DEC-087.

## TASK-057 Helpdesk Eingang über IMAP mit Prüfwarteschlange (Paket A9, Teil 1)

**Bezug:** REQ-HD-001 (Eingang, geschützte Zugangsdaten, erkennbare Verbindungsfehler), REQ-HD-002 (Duplikate, unbekannte Absender nach DEC-031, automatische Antworten und Schleifen beim Eingang), REQ-ORG-002 (Unternehmensgrenze), REQ-TKT-003 (nur Mailanhänge über das Modul `files`). **Verantwortlich:** claude-20261028-helpdesk-01. **Abgeschlossen:** 2026-10-29.

**Abnahmekriterien:** Eine Nachricht eines bestätigten bekannten Kontakts einer freigegebenen Organisation erzeugt genau ein Ticket mit Kunde, Kontakt, Text und Anhängen, auch nach erneutem Abruf, Neustart oder zwei gleichzeitigen Ausführern; ein unbekannter, nicht bestätigter oder mehrdeutiger Absender landet mit Grund in der Prüfwarteschlange und erzeugt kein Ticket; eine gefälschte From Adresse ohne `dmarc=pass` des eigenen Empfangsservers führt nie direkt zum Ticket; eine automatische Antwort erzeugt kein Ticket; ein Wechsel von UIDVALIDITY erzeugt keine Duplikate; die Prüfwarteschlange ist ohne `helpdesk.review` im Zielprojekt nicht sichtbar (403), eine doppelte Bearbeitung legt nichts doppelt an; Kennwörter erscheinen weder in Antworten noch im Protokoll noch unverschlüsselt in der Datenbank; ein falsches Kennwort oder ein nicht erreichbarer Server ist in der Postfachliste sichtbar; ohne Leserecht auf `mail`, `customer` oder `contact` erscheinen diese Felder weder in Ticket noch Historie noch Suche. Tests gegen GreenMail. Getrennte KI prüft das Ergebnis (DEC-040); Holger nimmt fachlich ab.

**Ergebnis:** DEC-086 mit Migration V0026 und Vertrag contracts/helpdesk.openapi.yaml (PR #189), korrigiert durch TASK-059 bis TASK-061:
- Modul `helpdesk` mit Kundenorganisationen, Kontakten und IMAP Postfächern; Kennwörter mit AES-GCM und `TASK_MANAGER_SECRET_KEY` verschlüsselt.
- Abruf als wiederkehrende Aufgabe im Modul `jobs`, Herkunft über Postfach, Quelle, UIDVALIDITY und UID; Mails bleiben auf dem Server.
- Absenderprüfung über `Authentication-Results` des eigenen Empfangsservers mit `dmarc=pass`; alles andere mit Grund in die Prüfwarteschlange, automatische Mails ohne Ticket.
- Prüfwarteschlange mit der Projektaktion `helpdesk.review`, Verwaltung mit dem Unternehmensrecht `helpdesk.manage`.
- Ticketfelder `customer`, `contact` und `mail` mit Feldrechten und Historie, Anhänge über den Port `AttachmentIntake` des Moduls `files`.
- Oberfläche Helpdesk, Prüfwarteschlange und Bereich „Kunde und Mails“ am Ticket, Katalog de und en.
- Abweichung, durch DEC-090 entschieden: Ohne `helpdesk.review` ist die Liste leer und eine einzelne Mail antwortet mit 404 statt 403 (H2). Betreff und Text stehen als Titel und Beschreibung im Ticket und folgen deren Feldrechten, nicht dem Feld `mail` (H4).

**Prüfungen:** CI grün auf PR #189 (Backend, Frontend, Image, Qualifikation, Repository). Lokal: `HelpdeskApiTest` gegen GreenMail und PostgreSQL, `SenderCheckTest`, `ParsedMailTest`, `SecretBoxTest`, `HelpdeskContractTest`, alle Backendtests mit `./mvnw verify` (Java 21, PostgreSQL 16), Frontend `npm run verify` und alle Browsertests einschließlich `helpdesk.test.mjs`. Nicht lokal: Java 25, PostgreSQL 18 und Image (CI); kein Test gegen einen produktiven Mailserver.

**Review:** Getrennte Prüfung durch Codex ([Bericht](docs/REVIEW_TASK-057_PR-189.md), PR #191): Befunde F1 bis F5 (alle P2), über TASK-059 behoben; Hinweise H1 und H3 in TASK-059, H2 und H4 durch Holger in DEC-090 entschieden, H5 und H6 offen. Nachprüfungen siehe TASK-059 bis TASK-061.

**Abnahme:** Holger, 2026-10-29, im Projektgespräch mit der Wahl „Abnehmen, H2 und H4 klären“ und „Beides so lassen“, gemeinsam mit TASK-059, TASK-060 und TASK-061 (DEC-090); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:**
1. H5: Größen und Zeitgrenzen ohne Last und Ressourcentest; eine als klein gemeldete Mail wird vollständig in den Speicher gelesen.
2. H6: ein Abrufauftrag arbeitet alle Postfächer nacheinander ab statt einer je Postfach; die Message-ID dient nur nach einem Wechsel von UIDVALIDITY dem Abgleich; ein Postfach ohne Passwort lässt sich auch ohne Schlüssel anlegen.
3. T1 und der LDAP-Test, siehe TASK-061.
4. TASK-058 (Antworten über SMTP) ist mit dieser Abnahme nicht mehr blockiert.

**Referenz:** Reservierung #188 (a4c2e0f), Ergebnis #189 (1d80f18), Prüfbericht #191 (71c0cbb); verknüpft mit TASK-058 bis TASK-061, DEC-086 und DEC-090.

## TASK-056 Befunde R1 bis R3 der Nachprüfung von TASK-055 beheben

**Bezug:** REQ-OPS-006, REQ-ACL-004 (nur der Teil Hintergrundprozess), REQ-HD-005 (nur die Grundlage: keine Mehrfachaktion nach Neustart oder Wiederholung). **Verantwortlich:** claude-20261028-jobsfix-02. **Abgeschlossen:** 2026-10-28.

**Abnahmekriterien:** Die Experimente des Berichts zu TASK-055 laufen mit umgekehrter Erwartung als Regression grün: nach einem fatalen Error mit dauerhaft scheiterndem Vermerk wird der Ausgang aufgerufen (R1); ein beim Stopp gemeldeter endgültiger Fachfehler endet als `failed` mit seinem Code (R2); ein Bearbeiter, der seine Stoppunterbrechung erst nach der Rückkehr von `stop()` weitergibt, wird ohne Zählung zurückgegeben (R3); alle bestehenden Tests bleiben grün. Getrennte KI prüft nach (DEC-040); Holger nimmt fachlich ab.

**Ergebnis:** DEC-085, keine Migration (PR #185):
- R1: `JobExecutor.execute` versucht den Vermerk eines fatalen Errors bestmöglich und wirft den Error danach in jedem Fall weiter, so dass der Prozess endet.
- R2: Ein vom Stopp unterbrochener Versuch wird nur zurückgegeben, wenn weder ein Error noch `JobFailure.permanent` gemeldet wurde.
- R3: Jeder Versuch führt seinen `Watchdog` mit den Merkmalen Zeitlimit und Stopp; die Markierung gilt bis zum tatsächlichen Ende des Versuchs. Die Wartezeit des Stopps ist einstellbar (`stopGrace`, sonst 15 Sekunden).
- backend/README.md beschreibt die Grenzen des kooperativen Stopps, docs/DEMO.md trennt die 15 Sekunden des Ausführers von den 30 Sekunden von Docker.

**Prüfungen:** CI grün auf PR #185. Lokal (Java 21, PostgreSQL 16): ganze Backend Suite mit 343 Tests ohne Fehler; die drei neuen Regressionen in `JobExecutorTest` scheitern gegen den Stand vor TASK-056. Nicht lokal: Frontend, Browsertests, Imageprüfung und ein echter `docker compose stop`; Imageprüfung, PostgreSQL 18.6 und Java 25 prüft CI.

**Review:** Getrennte Nachprüfung durch Claude (claude-20261028-review-056-01, Bericht [docs/REVIEW_TASK-056_PR-185.md](docs/REVIEW_TASK-056_PR-185.md) in PR #186): R1 bis R3 behoben, kein neuer Befund, Hinweise H1 bis H3.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch („dann sind die abgenommen“ nach dem Merge von PR #186); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:**
1. H1: Der bestmögliche Vermerk nach einem fatalen Error ist zeitlich nicht begrenzt; bei erschöpftem Pool oder hängender Verbindung kommt der Ausstieg spät oder gar nicht.
2. H2: Ein nicht fataler Error beim Stopp verbraucht jetzt den Versuch; so in DEC-085 gewollt.
3. H3: backend/README.md nennt weiter einen Ausführer im Webserver der Vorführumgebung (H6 aus TASK-054).
4. Ein Browsertest der Anhänge (`attachments.test.mjs`, Zählung der Liste) war in CI einmal unzuverlässig.

**Referenz:** Reservierung in PR #184 (cd25ff8), Ergebnis #185 (796acf1), Prüfbericht #186 (bf432fa); verknüpft mit TASK-054, TASK-055 und DEC-085.

## TASK-055 Befunde F1 bis F4 der Prüfung von TASK-054 beheben

**Bezug:** REQ-OPS-006, REQ-ACL-004 (nur der Teil Hintergrundprozess), REQ-HD-005 (nur die Grundlage: keine Mehrfachaktion nach Neustart oder Wiederholung). **Verantwortlich:** claude-20261028-jobsfix-01. **Abgeschlossen:** 2026-10-28.

**Abnahmekriterien:** Die Experimente E1 bis E3 aus docs/review-evidence/task-054 laufen mit umgekehrter Erwartung als Regression grün: nach einem Error läuft ein weiterer Auftrag, ein Stopp im letzten Versuch lässt den Auftrag wartend mit unverändertem Versuchszähler, nach dem erneuten Einstellen sieht der Bearbeiter `repeated() = true`; compose.yaml setzt eine Stoppfrist über der Gnadenfrist; alle bestehenden Tests und die Imageprüfung bleiben grün. Getrennte KI prüft nach (DEC-040); Holger nimmt fachlich ab.

**Ergebnis:** DEC-084, keine Migration (PR #183), nach Holgers Zustimmung zur Empfehlung des Berichts:
- F1: Ein Error eines Bearbeiters wird vermerkt und beendet keinen Ausführerfaden mehr; nur `VirtualMachineError` außer `StackOverflowError` beendet nach dem Vermerk den Prozess mit Code 70.
- F2: Ein durch den Stopp unterbrochener Versuch zählt nicht (`JobRepository.giveBack`, `job.interrupted`, sofort fällig, auch nach dem letzten Versuch). Ein Absturz ohne geordneten Stopp verbraucht weiter einen Versuch.
- F3: `JobExecution.repeated` ergibt sich aus `attempt > 1` oder einem früheren Start; `started_at` bleibt beim erneuten Einstellen erhalten.
- F4: `stop_grace_period: 30s` für `app` und `worker` in compose.yaml.
- Vertrag `contracts/jobs.openapi.yaml`, backend/README.md, docs/DEMO.md und die Testattrappe der Browsertests angeglichen.

**Prüfungen:** CI grün auf PR #183. Lokal (Java 21, PostgreSQL 16): ganze Backend Suite mit 340 Tests ohne Fehler, `npm run verify` und alle 114 Browsertests. Nicht lokal: Imageprüfung und echter `docker compose stop`; Imageprüfung, PostgreSQL 18.6 und Java 25 prüft CI.

**Review:** Unabhängige Nachprüfung durch Codex (codex-20261028-task055-review-01, Bericht [docs/REVIEW_TASK-055_PR-183.md](docs/REVIEW_TASK-055_PR-183.md) in PR #184): F1 bis F4 im Kern behoben; neue Befunde R1 (P2) sowie R2 und R3 (P3), behoben mit TASK-056.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch („dann sind die abgenommen“ nach dem Merge von PR #186); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** Keine eigenen; die Befunde R1 bis R3 sind mit TASK-056 erledigt, die übrigen Grenzen stehen bei TASK-054 und TASK-056.

**Referenz:** Reservierung #182 (2862665), Ergebnis #183 (1666f4c), Prüfbericht #184 (cd25ff8); verknüpft mit TASK-054, TASK-056 und DEC-084.

## TASK-054 Dauerhafte Hintergrundaufträge (Paket A8)

**Bezug:** REQ-OPS-006, REQ-ACL-004 (nur der Teil Hintergrundprozess), REQ-ORG-002 (Unternehmensgrenze der Aufträge), REQ-HD-005 (nur die Grundlage: keine Mehrfachaktion nach Neustart oder Wiederholung). **Verantwortlich:** claude-20261027-jobs-01. **Abgeschlossen:** 2026-10-28.

**Abnahmekriterien:** Ein in einer zurückgerollten Transaktion eingestellter Auftrag existiert nicht; ein bestätigter Auftrag wird genau einmal erfolgreich ausgeführt, auch mit zwei gleichzeitig laufenden Ausführern; ein Abbruch des Ausführers während der Ausführung führt nach Ablauf der Reservierung zu genau einer weiteren Ausführung, die den Wiederholungsnachweis sieht; ein immer scheiternder Auftrag erreicht nach der Höchstzahl den Zustand „endgültig gescheitert“, wird in Übersicht und Liste mit Fehlerkennung ohne Geheimnisse gezeigt und lässt sich mit `jobs.manage` erneut einstellen; ohne `jobs.manage` gibt es weder Übersicht noch Liste noch Aktion (403); eine wiederkehrende Aufgabe läuft mit zwei Prozessen nur einmal je Fälligkeit; der Aufräumlauf der Anhänge verhält sich wie vorher und seine Tests bleiben grün; Neustart von Webprozess und Ausführer verliert keinen bestätigten Auftrag. Getrennte KI prüft das Ergebnis (DEC-040); Holger nimmt fachlich ab.

**Ergebnis:** DEC-083 mit Migration V0025 (PR #179, Bestätigung der Rückstauanzeige in PR #180):
- Modul `jobs` mit dauerhaften Aufträgen in PostgreSQL, eingestellt über den Port `Jobs` in der Transaktion der Fachänderung, optionaler Eindeutigkeitsschlüssel je Unternehmen und Art.
- Ausführer mit `FOR UPDATE SKIP LOCKED`, befristeter Reservierung, Zeitlimit, Wiederholung mit wachsendem Abstand (5 Versuche ab 30 Sekunden, verdoppelt bis 1 Stunde) und Zustand „endgültig gescheitert“; die Auftragskennung dient als Wiederholungsnachweis.
- Wiederkehrende Aufgaben mit festem Abstand, einmal je Fälligkeit; der Aufräumlauf der Anhänge läuft darüber (`FilesCleanupTask`).
- Getrennter Prozess `worker` aus demselben Image; die Vorführumgebung startet ihn als eigenen Dienst mit eigener Speichergrenze.
- Unternehmensrecht `jobs.manage` mit Übersicht, Liste, erneutem Einstellen und Abbrechen im Audit, Seite Hintergrundaufträge in der Administration, Katalog de und en. Der Rückstau steht nach Holgers Bestätigung in der Übersicht und als Warnung im Protokoll, nicht in der Bereitschaftsanzeige.
- Aufbewahrung 7 Tage für erledigte, 30 Tage für gescheiterte und abgebrochene Aufträge, konfigurierbar.

**Prüfungen:** CI grün auf PR #179 und #180, darunter der Workflow `Image`. Lokal (Java 21, PostgreSQL 16): alle 44 Testklassen des Backends ohne Fehler, die Lebenszyklusprüfung mit dem Prozess `worker`, `npm run verify` und alle 114 Browsertests. Nicht lokal: die Imageprüfung (Docker Hub verweigerte die Basisimages); sie lief in CI.

**Review:** Getrennte Prüfung durch Claude statt Codex auf Holgers Wunsch (claude-20261027-review-054-01, Bericht [docs/REVIEW_TASK-054_PR-179.md](docs/REVIEW_TASK-054_PR-179.md) in PR #181): F1 (P2), F2 bis F4 (P3), behoben mit TASK-055 und nachgeprüft über TASK-056; Hinweise H1 bis H8.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch („dann sind die abgenommen“ nach dem Merge von PR #186); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** Die Hinweise H1 bis H8 des Berichts sind nicht beauftragt, unter anderem:
1. H1: Das Zeitlimit wirkt nur kooperativ; ein Bearbeiter, der die Unterbrechung nicht beachtet, verlängert seine Reservierung unbegrenzt.
2. H2: Reservierung und Ablauf nutzen die Uhren der Prozesse statt der Datenbank.
3. H3: Eine verlorene Reservierung wird vom Ausführer nicht bemerkt.
4. H4: Das erneute Einstellen einer wiederkehrenden Aufgabe prüft nicht auf einen laufenden Lauf derselben Art.
5. H5: Beim Herunterfahren kann Spring Bearbeiter vor dem Stopp des Ausführers zerstören.
6. H6: backend/README.md und der Kommentar in V0025 weichen von compose.yaml und dem Code ab.
7. H7: Der Eindeutigkeitsschlüssel bindet auch fertige Aufträge bis zur Aufbewahrung; vor dem ersten Mailverbraucher in der Javadoc festhalten.
8. H8: Ohne laufenden Ausführer findet kein Aufräumlauf statt; das gehört als Warnung in die Betriebsbeschreibung.

**Referenz:** Reservierung #178 (c3d66cd), Ergebnis #179 (dc99440) und #180 (23adfe3), Prüfbericht #181 (700d9d3); Korrekturen TASK-055 und TASK-056; verknüpft mit TASK-051 und DEC-083.

## TASK-053 Befunde der Prüfung von TASK-051 und der Nachprüfung von TASK-052 beheben

**Bezug:** REQ-TKT-003 (nur der Teil Dateien), REQ-DATA-003, REQ-SEC-001, REQ-ORG-003, REQ-TKT-001, REQ-API-001. **Verantwortlich:** claude-20261026-attachfix-01. **Abgeschlossen:** 2026-10-28.

**Abnahmekriterien:** Die Rechte für Anhänge gelten in Oberfläche, API und Historie gleich, belegt mit beiden Fällen aus F1 im Browsertest; die Sicherungshinweise beantworten die Punkte aus F2; der Nachweis zu N1 aus docs/review-evidence/task-052 läuft als Regression grün; der Fall aus N2 lässt sich allein über den Dialog veröffentlichen; alle bestehenden Tests bleiben grün. Getrennte KI prüft nach (DEC-040); Holger nimmt fachlich ab.

**Ergebnis:** DEC-082, keine Migration (PR #175, Warnhinweis für Makrodokumente als Nachtrag in PR #176):
- F1: `writableFields` nennt `tags` und `attachments`; die Oberfläche bietet Hochladen und Entfernen genau nach der Schreibregel an.
- F2: Vollständige Sicherungshinweise in backend/README.md und docs/DEMO.md.
- F3 bis F8: Zusammenfassung mehrerer Uploads, erklärter Download Fehler mit Frage per HEAD, erweiterte Sperrliste, Protokoll der Speicherfehler getrennt vom Abbruch (400 `attachment.incomplete`), Grenze vom Server (`X-Attachment-Max-Bytes`), Angleichung von TASK-051 an DEC-080.
- N1: Ein ausdrücklich mitgegebener unbekannter Status beim Typwechsel ergibt 400 `status.unavailable`. N2: Eigene Zuordnungszeilen für einen wegfallenden Typ.
- Makrodokumente bleiben nach Holgers Entscheidung vom 27. Oktober 2026 erlaubt und tragen in der Liste einen Warnhinweis.

**Prüfungen:** CI grün auf PR #175 und #176. Lokal (Java 21, PostgreSQL 16.15): 311 Backendtests ohne Ausfall, `npm run verify` (77 Tests) und 106 Browsertests; der Browsertest zu N2 scheitert gegen den Dialog vor TASK-053. Nicht lokal: PostgreSQL 18.6, Java 25 und der Docker Lauf (CI); die Sicherungsbefehle in docs/DEMO.md wurden nicht ausgeführt.

**Review:** Getrennte Nachprüfung durch Claude (claude-20261027-review-053-01, Bericht [docs/REVIEW_TASK-053_PR-175.md](docs/REVIEW_TASK-053_PR-175.md) in PR #177): F1 bis F8, N1 und N2 behoben; R1 (P3) und Hinweise H1 bis H5.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch („ja dsa gilt auch für die anderen offenen tasks“ im Anschluss an die Abnahme von TASK-054 bis TASK-056); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:**
1. R1: Die Frage mit HEAD liest auf dem Server den ganzen Inhalt; nicht beauftragt.
2. H1: `tags` in `writableFields` prüft nur der Browsertest gegen die Attrappe.
3. H2: Weitere seltene ausführbare Endungen werden noch angenommen.
4. H3 bis H5: Makrohinweis hängt an der Endung, Ortsangabe in docs/DEMO.md, doppelter Download bei Doppelklick.

**Referenz:** Reservierung #174 (ee4f03e), Ergebnis #175 (2bc252a) und #176 (cf08a67), Prüfbericht #177 (9d75046); verknüpft mit TASK-051, TASK-052 und DEC-082.

## TASK-052 Befunde F1 bis F5 der Prüfung von TASK-044 beheben

**Bezug:** REQ-ORG-003, REQ-TKT-001, REQ-ACL-003, REQ-API-001. **Verantwortlich:** claude-20261026-configfix-01. **Abgeschlossen:** 2026-10-28.

**Abnahmekriterien:** Die Prüftests E1 bis E5 aus docs/review-evidence/task-044 laufen in angepasster Form als Regression grün; E6 bleibt grün; bestehende Tests zu F-03 bis F-06 bleiben grün; F1 verrät in keiner Antwort, ob ein verborgenes Feld gefüllt ist; ein Typwechsel umgeht kein Pflichtfeld eines Übergangs. Getrennte KI prüft nach (DEC-040); Holger nimmt fachlich ab.

**Ergebnis:** DEC-081, keine Migration (PR #172):
- F1: Verlangt ein Übergang ein Feld, das die Person nicht lesen oder schreiben darf, antwortet der Server immer mit 409 `ticket.required_field_inaccessible`.
- F2: Ganzzahlfelder weisen Werte unter −(2^53 − 1) ab.
- F3: Ein Typwechsel behält den Status, wenn der neue Typ ihn kennt, sonst kommt das Ticket in den ersten Status des neuen Typs.
- F4: Statuszuordnung je Paar aus Typ und Status, auch im Dialog der Oberfläche.
- F5: Ein unbekanntes eigenes Feld ergibt 400 `customFields.unknown`.

**Prüfungen:** CI grün auf PR #172. Lokal (Java 21, PostgreSQL 16): 308 Backendtests ohne Ausfall, `npm run verify` (76 Tests), 102 Browsertests. E1 bis E5 als Regressionen in `ProjectConfigurationApiTest`. Nicht lokal: PostgreSQL 18.6, Java 25 und der Docker Lauf (CI).

**Review:** Getrennte Nachprüfung durch Claude (claude-20261026-review-052-01, Bericht [docs/REVIEW_TASK-052_PR-172.md](docs/REVIEW_TASK-052_PR-172.md) in PR #173): F1 bis F5 behoben; N1 und N2 (P3), behoben mit TASK-053.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch („ja dsa gilt auch für die anderen offenen tasks“ im Anschluss an die Abnahme von TASK-054 bis TASK-056); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** Keine eigenen; N1 und N2 sind mit TASK-053 erledigt.

**Referenz:** Reservierung in PR #169 (6424595), Ergebnis #172 (2616bb5), Prüfbericht #173 (c7a5fbb); verknüpft mit TASK-044, TASK-053 und DEC-081.

## TASK-051 Dateien und Anhänge an Tickets (Paket A7)

**Bezug:** REQ-TKT-003 (nur der Teil Dateien), REQ-DATA-003, REQ-SEC-001. **Verantwortlich:** claude-20261025-files-01. **Abgeschlossen:** 2026-10-28.

**Abnahmekriterien:** Ein berechtigtes Mitglied lädt eine Datei bis zur Grenze hoch, sieht sie in der Liste und lädt exakt dieselben Bytes herunter; zu große, gesperrte und leere Dateien werden mit stabilem Fehlercode abgelehnt, ohne dass Reste im Speicher oder in der Datenbank bleiben; ein Neustart oder Austausch des Anwendungscontainers mit demselben Volume behält alle Anhänge; ein Abbruch zwischen Ablegen und Zuordnung hinterlässt nur eine Datei, die der Aufräumlauf entfernt; wer das Ticket oder das Feld nicht lesen darf, erhält auch über den direkten Link 404 oder 403 nach der Rechtesemantik des Ticketkerns, ebenso nach Entzug des Rechts; Entfernen und Hinzufügen stehen in der Historie, sichtbar nur mit Leserecht am Feld; Dateiname und Inhalt können weder Pfade verlassen noch beim Download Skripte ausführen lassen; die Rechte gelten in Oberfläche, API und Historie gleich. Getrennte KI prüft das Ergebnis (DEC-040); Holger nimmt fachlich ab.

**Ergebnis:** DEC-080 mit Migration V0024 (PR #168):
- Modul `files` mit Speicherschnittstelle und Dateisystemadapter auf einem dauerhaften Verzeichnis, Upload mit Staging und atomarem Ablegen, Regeln für Name, Größe, Endung und Programmanfang, Aufräumlauf mit Quarantäne.
- Ticketfeld `attachments` mit getrennten Lese und Schreibregeln, Einträge in der Historie, Auslieferung nur als Download.
- Oberfläche im Ticket mit Liste, Auswahl und Ablegen, Herunterladen und Entfernen mit Rückfrage; Volume `files-data` im Vorführimage.
- Holger hat am 26. Oktober 2026 die Vorschläge angenommen (Nachtrag zu DEC-080, PR #170): 25 MB je Datei, kein Virenscanner in V1, nur interne Anhänge bis zum Helpdesk, Entfernen mit Frist von 7 Tagen.

**Prüfungen:** CI grün auf PR #168. Lokal: 303 Backendtests gegen PostgreSQL 16, `lifecycle-check.sh` mit 23 Migrationen, `npm run verify` (75 Tests), 102 Browsertests und der Demoablauf mit Neustart und unverändertem Anhang. Nicht lokal: PostgreSQL 18.6 und `image-check.sh` (CI), andere Dateisysteme, sehr große oder viele gleichzeitige Uploads, ein Virenscanner.

**Review:** Getrennte Prüfung durch Claude statt Codex (Bericht [docs/REVIEW_TASK-051_PR-168.md](docs/REVIEW_TASK-051_PR-168.md) in PR #171): F1 und F2 (P2), F3 bis F8 (P3), behoben mit TASK-053; Hinweise H1 bis H8.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch („ja dsa gilt auch für die anderen offenen tasks“ im Anschluss an die Abnahme von TASK-054 bis TASK-056); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** Die Hinweise H1 bis H8 sind nicht beauftragt, unter anderem der Fokus nach dem Entfernen (H1), kein Abbruch eines laufenden Uploads (H2), Fehler im Stil einer Information (H3), kein `fsync` des Zielverzeichnisses (H6) und der Rückstrich als Pfadtrenner (H7). Der Nachweis einer konsistenten Sicherung und Wiederherstellung gehört zu A18, ein Virenscanner bleibt bei OPEN-014.

**Referenz:** Reservierung #167 (6eb4db0), Ergebnis #168 (37580d0), Entscheidung #170 (f829fe5), Prüfbericht #171 (01a5df4); Korrekturen TASK-053; verknüpft mit DEC-080.

## TASK-050 Befund R1 der Nachprüfung von TASK-049 beheben

**Bezug:** REQ-AUTH-002, REQ-AUTH-003, REQ-UX-001. **Verantwortlich:** claude-20261025-reviewfix-03. **Abgeschlossen:** 2026-10-28.

**Abnahmekriterien:** Nach erfolgreicher Selbstumstellung bleibt das Einmalpasswort sichtbar, auch wenn danach eine geschützte Anfrage 401 erhält oder eine Kontenaktion ausgelöst wird; die Seite bietet dann keine geschützten Aktionen mehr an; „Zur Anmeldung“ führt zur Anmeldeseite und entfernt das Passwort aus dem Speicher; die Umstellung eines fremden Kontos und das normale Ende einer Sitzung verhalten sich unverändert; die zweite Reihenfolge der Umstellung gegen die laufende Verzeichnisanmeldung ergibt 401 ohne Sitzung. Getrennte KI prüft die Behebung gezielt nach; Holger nimmt fachlich ab.

**Ergebnis:** DEC-079, keine Migration und keine Vertragsänderung (PR #166): eine eigene Seite oberhalb aller Seiten hält das Einmalpasswort nach der Selbstumstellung (`Handover` in `session.tsx`), bietet keine geschützten Aktionen an und entfernt das Passwort bei „Zur Anmeldung“; Regression für die zweite Reihenfolge der Umstellung mit dem Testersatz `PausableAccountRepository`.

**Prüfungen:** CI grün auf PR #166. Lokal: 276 Backendtests gegen PostgreSQL 16, `npm run verify` (75 Tests) und 95 Browsertests; die drei neuen Browsertests scheitern gegen die Seiten vor TASK-050. Nicht lokal: PostgreSQL 18.6 (CI), ein echtes Verzeichnisprodukt, ein durchgängiger Browserlauf am echten Backend.

**Review:** Keine eigene Nachprüfung von TASK-050; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch („ja dsa gilt auch für die anderen offenen tasks“ im Anschluss an die Abnahme von TASK-054 bis TASK-056); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** Die Qualifikation mit dem vorgesehenen Verzeichnisprodukt bleibt eine eigene Aufgabe und braucht Holgers Auftrag.

**Referenz:** Reservierung #165 (0947847), Ergebnis #166 (6820bd4); Prüfbericht zu TASK-049 auf dem Branch review/task-049; verknüpft mit TASK-047, TASK-049 und DEC-079.

## TASK-049 Befunde der Nachprüfung von TASK-048 und der Prüfung von TASK-047 beheben

**Bezug:** REQ-AUTH-002, REQ-AUTH-003, REQ-API-001. **Verantwortlich:** claude-20261024-reviewfix-02. **Abgeschlossen:** 2026-10-28.

**Abnahmekriterien:** Die beiden Gegenbeispiele aus dem Bericht (Altschlüssel `hex:80` und `trim-id` auf einer befüllten V0022-Datenbank, danach Anmeldung eines anderen Eintrags mit kollidierendem Wert) führen nicht mehr zum Konto der anderen Person und ohne Rechte zu einem eigenen Konto oder zur Abweisung; das Altkonto selbst bleibt über sein Verzeichnis erreichbar oder ist sichtbar gesperrt, je nach der gewählten Lösung; der Anzeigename kommt auch bei gleichem Kennungs und Namensattribut an; eine laufende Verzeichnisanmeldung, die von einer Umstellung überholt wird, ergibt 401 ohne Sitzung und ohne verbrauchtes Einmalpasswort; bei der Selbstumstellung bleibt das Einmalpasswort sichtbar; bestehende Anmelde-, Umstell- und Sperrfälle bleiben grün. Getrennte KI prüft die Behebung gezielt nach; Holger nimmt fachlich ab.

**Ergebnis:** DEC-078 mit Migration V0023 (PR #164): Die Migration löst alle vorhandenen Verzeichniskonten vom Verzeichnis, deaktiviert sie und beendet ihre Sitzungen (N1); Prüfung von Kontotyp und Kennung nach der Kontosperre bei der Verzeichnisanmeldung (F1 aus TASK-047); Anzeigename aus den Rohbytes (N2); Selbstumstellung behält das Einmalpasswort (F2 aus TASK-047, vollständig erst mit TASK-050).

**Prüfungen:** CI grün auf PR #164. Lokal: 275 Backendtests gegen PostgreSQL 16, `lifecycle-check.sh` mit 22 Migrationen, `npm run verify` (75 Tests) und 93 Browsertests; die neuen Tests scheitern gegen den alten Code mit den berichteten Symptomen. Nicht lokal: PostgreSQL 18.6 (CI), ein echtes Verzeichnisprodukt.

**Review:** Getrennte Nachprüfung durch Codex (codex-20261025-task049-review-01, [Bericht](https://github.com/1uedev/task-manager/blob/review/task-049/docs/REVIEW_TASK-049.md) auf dem Branch review/task-049): N1, N2 und F1 behoben, F2 teilweise; R1 (P2), behoben mit TASK-050. Empfehlung „annehmbar nach Behebung von R1“.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch („ja dsa gilt auch für die anderen offenen tasks“ im Anschluss an die Abnahme von TASK-054 bis TASK-056); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** Verzeichniskonten, die vor V0023 bestanden, sind deaktiviert und müssen von der Verwaltung wieder freigegeben werden. Die Qualifikation mit einem echten Verzeichnisprodukt steht aus.

**Referenz:** Reservierung #162 (bc22999), Ergebnis #164 (ad44fdb); verknüpft mit TASK-046 bis TASK-048, TASK-050 und DEC-078.

## TASK-048 Befunde F1 bis F4 der Prüfung von TASK-046 beheben

**Bezug:** REQ-AUTH-002, REQ-AUTH-003, REQ-API-001. **Verantwortlich:** claude-20261024-reviewfix-01. **Abgeschlossen:** 2026-10-28.

**Abnahmekriterien:** Zwei Personen mit verschiedenen binären Kennungen und verschiedenen Rechten erreichen je ihr eigenes Konto; bestehende Zuordnungen über Textkennungen bleiben gültig; ein bekannter Eintrag mit dem Namen eines anderen Kontos wird abgewiesen, die Umbenennung desselben Eintrags funktioniert weiter; die drei leeren Varianten der Verschlüsselung ergeben 400; StartTLS ohne Unterstützung der Gegenstelle ergibt `directory.tls_failed`; beschädigte Alt-Zuordnungen werden von der Migration abgesichert; bestehende Anmelde-, Umstell- und Sperrfälle bleiben grün. Getrennte KI prüft die Behebung gezielt nach; Holger nimmt fachlich ab.

**Ergebnis:** DEC-077 mit Migration V0022 (PR #160): verlustfreier Zuordnungsschlüssel binärer Kennungen (F1), Abweisung eines bekannten Eintrags mit dem Namen eines anderen Kontos (F2), 400 bei unvollständiger Verschlüsselung (F3), `directory.tls_failed` bei abgelehntem StartTLS (F4).

**Prüfungen:** CI grün auf PR #160. Lokal: 272 Backendtests gegen PostgreSQL 16, `lifecycle-check.sh` mit 21 Migrationen, `npm run verify`; die vier Regressionen scheitern gegen den alten Code. Nicht lokal: PostgreSQL 18.6 (CI), ein echtes Verzeichnisprodukt.

**Review:** Getrennte Nachprüfung durch Codex (codex-20261024-task048-047-review-01, [Bericht](https://github.com/1uedev/task-manager/blob/review/task-048-nachpruefung/docs/REVIEW_TASK-048_NACHPRUEFUNG.md), PR #161): F2 bis F4 behoben, F1 teilweise; N1 (hoch) und N2 (niedrig), behoben mit TASK-049.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch („ja dsa gilt auch für die anderen offenen tasks“ im Anschluss an die Abnahme von TASK-054 bis TASK-056); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** Keine eigenen; N1 und N2 sind mit TASK-049 erledigt.

**Referenz:** Reservierung #159 (f858f56), Ergebnis #160 (1274c31), Prüfbericht PR #161; verknüpft mit TASK-046, TASK-049 und DEC-077.

## TASK-047 Interne Verwaltung bleibt erhalten und Umstellung von Verzeichniskonten (Nachtrag zu DEC-075)

**Bezug:** REQ-AUTH-002, REQ-AUTH-003, REQ-AUTH-005, REQ-API-001, REQ-UX-001. **Verantwortlich:** claude-20261023-localadmin-01. **Abgeschlossen:** 2026-10-28.

**Abnahmekriterien:** Das letzte aktive lokale Konto mit den beiden Verwaltungsrechten lässt sich weder deaktivieren noch durch eine Rechteänderung entkleiden, auch nicht durch gleichzeitige Änderungen, solange Verzeichniskonten dieselben Rechte halten; ein Verzeichniskonto lässt sich umstellen und meldet sich danach nur noch mit dem neuen Einmalpasswort an, behält seine Rechte und ist im Protokoll vermerkt; bei ausgefallenem Verzeichnis kann die lokale Verwaltung Konten einrichten und umstellen; bestehende Anmelde-, Sperr- und Rechtefälle bleiben grün. Getrennte KI prüft Sperre und Umstellung; Holger nimmt fachlich ab.

**Ergebnis:** DEC-076, keine Migration (PR #157): Sperre der letzten lokalen Verwaltung mit `permissions.manage` und `accounts.manage` (409 `permissions.last_local_administrator`), `POST /accounts/{id}/convert-to-local` mit neuem Einmalpasswort, Schaltfläche mit Bestätigung in der Kontenverwaltung, Backlog Eintrag für den Zertifikatswechsel ohne Neustart in ROADMAP.md.

**Prüfungen:** CI grün auf PR #157. Lokal: 262 Backendtests gegen PostgreSQL 16, `npm run verify`, 92 Browsertests. Nicht lokal: PostgreSQL 18.6 (CI), ein echtes Verzeichnis, gleichzeitige Umstellung und Deaktivierung unter Last.

**Review:** Getrennte Prüfung durch Codex (codex-20261024-task047-review-01, [Bericht](https://github.com/1uedev/task-manager/blob/review/task-047/docs/REVIEW_TASK-047.md), PR #163): die relative Sperre hält; F1 (hoch) und F2 (mittel), behoben mit TASK-049 und TASK-050.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch („ja dsa gilt auch für die anderen offenen tasks“ im Anschluss an die Abnahme von TASK-054 bis TASK-056); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** Die Sperre ist relativ: Sie greift nur, wenn es vorher eine lokale Verwaltung gab. Eine Umstellung lokaler Konten ins Verzeichnis und eine automatische Umstellung sind nicht Teil.

**Referenz:** Reservierung #156 (434592f), Ergebnis #157 (a1426fb), Prüfbericht PR #163; verknüpft mit TASK-046, TASK-049, TASK-050 und DEC-076.

## TASK-046 LDAP Anmeldung (Paket A5)

**Bezug:** REQ-AUTH-002, REQ-AUTH-003, REQ-API-001, REQ-UX-001. **Verantwortlich:** claude-20261023-ldap-01. **Abgeschlossen:** 2026-10-28.

**Abnahmekriterien:** Eine konfigurierte Anbindung lässt sich prüfen; ein LDAP Konto entsteht beim ersten Login, wird danach über die Kennung wiedergefunden und hat keine Rechte; eine gleichnamige lokale Identität übernimmt nie ein LDAP Konto und umgekehrt; Eingaben mit Sonderzeichen können weder den Suchfilter noch den Namen einschleusen; bei Ausfall scheitert nur die LDAP Anmeldung mit 503, ohne lokale Konten zu berühren; kein Passwort und kein Bindungsgeheimnis steht in Antworten, Protokoll oder Datenbank; bestehende Anmelde-, Pflichtwechsel- und Zurücksetzenfälle bleiben grün. Getrennte KI prüft Anmeldung und Zuordnung; Holger nimmt fachlich ab.

**Ergebnis:** DEC-075 mit Migration V0021 (PR #155): eine LDAPv3 Anbindung mit Prüfung, Anmeldung durch Bindung als Person, Zuordnung über die unveränderliche Kennung, Anlage ohne Rechte beim ersten Login, 503 bei Ausfall, Oberfläche in der Kontenverwaltung.

**Prüfungen:** CI grün auf PR #155. Lokal: 259 Backendtests gegen PostgreSQL 16 mit `LdapLoginTest` und `LdapTlsTest` gegen ein im Test gestartetes Verzeichnis, `lifecycle-check.sh`, `npm run verify` und 90 Browsertests. Nicht lokal: PostgreSQL 18.6 (CI), ein echtes Verzeichnisprodukt, sehr große Verzeichnisse.

**Review:** Getrennte Prüfung durch Codex (codex-20261023-task046-review-01, [Bericht](https://github.com/1uedev/task-manager/blob/review/task-046-pr-155/docs/REVIEW_TASK-046_PR-155.md), PR #158): F1 (hoch), F2 (mittel), F3 und F4 (niedrig), behoben mit TASK-048 und nachgeprüft über TASK-049.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch („ja dsa gilt auch für die anderen offenen tasks“ im Anschluss an die Abnahme von TASK-054 bis TASK-056); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:**
1. Die Qualifikation mit einem echten Verzeichnisprodukt (OpenLDAP, Active Directory) steht aus und braucht Holgers Auftrag.
2. Zertifikatswechsel ohne Neustart ist im Backlog (DEC-076).
3. Gruppenabbildung, Abgleich, Passwortverwaltung im Verzeichnis und ein zweites Verzeichnis sind nicht Teil.

**Referenz:** Reservierung #154 (a022836), Ergebnis #155 (6e40ebf), Prüfbericht PR #158; Korrekturen TASK-047 bis TASK-050; verknüpft mit DEC-075.

## TASK-045 Kontoverwaltung ergänzen (Rest von Paket A4)

**Bezug:** REQ-AUTH-001, REQ-PORTAL-003, REQ-API-001, REQ-UX-001. **Verantwortlich:** claude-20261023-accounts-01. **Abgeschlossen:** 2026-10-28.

**Abnahmekriterien:** Der Zustand des Einmalpassworts ist in API und Oberfläche richtig für offen, abgelaufen und verbraucht und verrät nie das Passwort; Anzeigename und Aufheben der Wartezeit verlangen `accounts.manage`, wirken sofort und stehen im Protokoll; das Protokoll lässt sich über Seitengrenzen lesen und enthält keine Geheimnisse; bestehende Anmelde-, Pflichtwechsel- und Zurücksetzenfälle bleiben grün. Getrennte KI prüft Anmeldung und Protokoll; Holger nimmt fachlich ab.

**Ergebnis:** DEC-074 (PR #153): Zustand des Einmalpassworts in der Kontenliste, Ändern des Anzeigenamens, Lesen des Protokolls der Kontenverwaltung und Aufheben der Wartezeit nach Fehlanmeldungen, jeweils mit Oberfläche und Vertrag identity.openapi.yaml.

**Prüfungen:** CI grün auf PR #153. Lokal: Backendtests gegen PostgreSQL 16 mit vier neuen Integrationstests in `IdentityApiTest`, `npm run verify`, 83 Browsertests. Nicht lokal: PostgreSQL 18.6 und der Workflow `Image` (CI).

**Review:** Keine eigene getrennte Prüfung von TASK-045; Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch („ja dsa gilt auch für die anderen offenen tasks“ im Anschluss an die Abnahme von TASK-054 bis TASK-056); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** Selbstbedienung per Mail, Portalkonten und zweiter Faktor sind nicht Teil (DEC-058).

**Referenz:** Reservierung #152 (4615e60), Ergebnis #153 (f4f62b7); verknüpft mit TASK-024, TASK-040 und DEC-074.

## TASK-044 Projektkonfiguration mit Tickettypen, Abläufen und eigenen Feldern

**Bezug:** REQ-ORG-003, REQ-ORG-004, REQ-TKT-001, REQ-ACL-003, REQ-API-001, REQ-UX-001. **Verantwortlich:** claude-20261023-projectconfig-02 (Übernahme der Reservierung von claude-20261023-projectconfig-01). **Abgeschlossen:** 2026-10-28.

**Abnahmekriterien:** Zwei Projekte mit unterschiedlichen Typen, Abläufen und Feldern nach den Beispielen A und B aus docs/DOMAIN_MODEL.md sind einrichtbar und bedienbar; die Prüffälle F-03 bis F-06 sind als Regression abgedeckt; ein nicht erlaubter Übergang und ein fehlendes Pflichtfeld lassen das Ticket unverändert; verborgene eigene Felder bleiben in API, Historie und Suche verborgen; Bestandstickets bleiben nach jeder Veröffentlichung gültig. Getrennte KI prüft Konfigurationsänderungen, Rechte und Bestandsdaten; Holger nimmt fachlich ab.

**Ergebnis:** DEC-073 mit den Migrationen V0018 bis V0020 (PR #151), beschrieben in [docs/PROJECT_CONFIGURATION.md](docs/PROJECT_CONFIGURATION.md): Tickettypen, Abläufe je Typ, Pflichtfelder je Übergang, sieben Arten eigener Felder, Entwurf und Veröffentlichung mit Zuordnung von Bestandstickets, eigene Felder in Rechten, Historie und Suche, Oberfläche dazu.

**Prüfungen:** CI grün auf PR #151. Lokal: 235 Backendtests gegen PostgreSQL 16, `npm run verify`, 78 Browsertests; F-03 bis F-06 als Regression. Nicht lokal: PostgreSQL 18.6 und der Workflow `Image` (CI).

**Review:** Getrennte Prüfung durch Claude statt Codex (claude-20261025-review-044-01, Bericht [docs/REVIEW_TASK-044_PR-151.md](docs/REVIEW_TASK-044_PR-151.md) in PR #169): F1 (P2), F2 bis F5 (P3), behoben mit TASK-052 und TASK-053. Die Veröffentlichung mit Zuordnung unter Last blieb ohne Befund.

**Abnahme:** Holger, 2026-10-28, im Projektgespräch („ja dsa gilt auch für die anderen offenen tasks“ im Anschluss an die Abnahme von TASK-054 bis TASK-056); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:**
1. Die drei offenen Punkte aus DEC-073 sind nicht entschieden: Löschen nie verwendeter Felder, nachträgliches Erzwingen von Pflichtfeldern bei Bestandstickets, Direktveröffentlichung neben dem Entwurf.
2. Filter auf eigene Felder in der Suchoberfläche, Mehrfachauswahl, Dezimalzahl, Formulare, Automationen, Projektvorlagen, Verschieben zwischen Projekten und Archivierung sind nicht Teil.

**Referenz:** Reservierung #150 (47eae91), Ergebnis #151 (8b7928d), Prüfbericht #169 (6424595); Korrekturen TASK-052 und TASK-053; verknüpft mit DEC-073.

## TASK-043 Rechtekern härten

**Bezug:** REQ-ACL-001, REQ-ACL-002, REQ-ACL-003, REQ-ACL-004, REQ-ACL-005, REQ-API-001, REQ-UX-001. **Verantwortlich:** claude-20261022-hardening-01. **Abgeschlossen:** 2026-10-23.

**Abnahmekriterien:** Jeder umgesetzte Punkt hat eine Regression, die ohne Korrektur fehlschlägt; ein zwischen Sperre und Commit entzogenes Recht verhindert die Änderung; Projektverwaltungen sehen nur die Gruppen, die sie delegieren dürfen; das Protokoll ist über 100 Einträge hinaus erreichbar. Getrennte KI prüft Rechtegrenzen und Nebenläufigkeit; Holger nimmt fachlich ab.

**Ergebnis:** DEC-072. Umfang nach Holgers Wahl „Alle fünf“ (PR #146):
- P2: Das Rechteprotokoll blättert mit `before` über die Rechteversion; jeder Eintrag nennt den ersetzten Zustand (Migration V0016). Die Gruppenverwaltung zeigt das Protokoll seitenweise.
- P3: Externe Konten verwalten nie Rechte.
- P4: Ein doppelter Gruppenname, ohne Rücksicht auf Groß- und Kleinschreibung, antwortet mit 409 `permissions.group_name_taken`. Sperrfehler sind als wiederholbar dokumentiert.
- P5: Die Sperrwartezeit von fünf Sekunden gilt nur für die Rechteprüfung.
- P6: Wirkungslose Änderungen schreiben weder eine neue Rechteversion noch einen Protokolleintrag.
- Prüfung beim Commit: `require` vergleicht das Sitzungsende unmittelbar vor dem Commit erneut mit der Uhr.
- Lesepfad `GET /api/v1/permissions/projects/{projectId}/groups` mit dem Reiter Rechte im Projekt.
- Restpunkte F1 bis F3 aus TASK-036 und F1 aus TASK-042.

Nachbesserung nach unabhängiger Prüfung (PR #148):
- F1: Ein animiertes WebP braucht den Animationskopf und eigene Bilddaten je Bild, sonst 415 `appearance.logo_unreadable`.
- F2: Die Rechteendpunkte mit Projektbezug beantworten ein verborgenes Projekt wie ein fehlendes mit 404 `project.not_found`.
- F3: Mit Logo bleibt der Markenname für Bildschirmleser erhalten.
- F4: `previousRecorded` (Migration V0017, Vertrag 0.3.0) unterscheidet „vorher nichts“ von „nicht erfasst“.

**Prüfungen:** CI mit Backend, Frontend, Qualifikation, Repository Prüfungen und Workflow `Image` grün auf PR #146 und #148; die Lebenszyklusprüfung wurde auf V0016 und V0017 nachgeführt. Zuletzt lokal grün: 218 Backendtests gegen PostgreSQL 16, Frontend `npm run verify`, 75 Browsertests und die Lebenszyklusprüfung gegen eine leere Datenbank. Jede neue Regression wurde gegen einen Stand ohne ihre Korrektur ausgeführt und schlägt dort fehl. Ausnahme ist die Backendregression zu F4: Sie setzt die neue Spalte voraus; ihre Browserregression ohne Korrektur ist rot.

**Review:** Unabhängige Prüfung durch Codex (codex-20261022-task043-review-01, Bericht `docs/REVIEW_TASK-043_PR-146.md` in PR #147): F1 (P2), F2 bis F4 (P3). Ohne Befund blieben Rechtegrenzen der Delegation, externe Konten, doppelte Namen, Sperrwartezeit, Prüfung beim Commit, Tagzeitpunkt, wirkungslose Änderungen und Protokollblättern. Eine Nachprüfung der Korrekturen hat Holger ausdrücklich nicht verlangt.

**Abnahme:** Holger, 2026-10-23, im Projektgespräch („keine nachprüfung und ist abgenommen“ nach dem Merge von PR #148); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:**
1. P7, also ob eine Projektverwaltung die Projektregeln jeder Gruppe ändern darf, bleibt Holgers Entscheidung.
2. Die Messung der Zeilensperre bei `inspect` und die unternehmensweite Ungültigkeit aller Kontexte aus P6 stehen aus.
3. Aufbewahrung und Schutz des Protokolls bleiben bei OPEN-014.
4. WebP wird nur auf seinen Aufbau geprüft, nicht vollständig dekodiert.
5. Es gab keinen manuellen Test mit einem Bildschirmleser.
6. Einträge zwischen V0016 und V0017 ohne erfassten Vorzustand gelten vorsichtig als nicht erfasst.

**Referenz:** Reservierung #145 (d04926b), Ergebnis #146 (a210423), Prüfbericht #147, Nachbesserung #148 (bc15ea8); verknüpft mit TASK-025, TASK-030, TASK-036, TASK-042 und DEC-072.

## TASK-030 Durchgängige Oberfläche und minimale Administration integrieren

**Bezug:** REQ-PROD-002, REQ-TKT-001, REQ-TAG-001, REQ-SRCH-001, REQ-I18N-001, REQ-UX-001, REQ-ACL-001, REQ-ACL-003. **Verantwortlich:** claude-20261021-ui-01. **Abgeschlossen:** 2026-10-22.

**Abnahmekriterien:** Administrative Kontoanlage und verpflichtender Erstwechsel sind bedienbar; direkter Fachzugriff vor dem Wechsel wird auch serverseitig abgewiesen. Zwei unterschiedlich berechtigte Benutzer durchlaufen den Ablauf in DE/EN. Ablaufende, verlorene Rechte, Konflikte und ungespeicherte Eingaben entsprechen dem ausgewählten UX-Vertrag. Direkte API-Negativfälle bleiben geschützt. Getrennte KI prüft Ablauf und sichtbare Grenzen; echte Browserprüfung dokumentiert.

**Ergebnis:** DEC-070. Teil 1 im Backend (PR #132): Gruppen, Mitglieder, Aktionen je Unternehmen oder Projekt und Feldregeln werden über `/api/v1/permissions` mit dem Recht `permissions.manage` verwaltet, das Protokoll mit `permissions.audit.read`; Schutz der letzten Verwaltung (409 `permissions.last_administrator`), Kontoverzeichnis `GET /api/v1/directory/accounts`, Verträge `contracts/permissions.openapi.yaml` und Ergänzungen in `contracts/identity.openapi.yaml`, keine Migration. Teil 2 in der Oberfläche (PR #133, DEC-070 Nachtrag 8 bis 13): Anmeldung mit Pflichtwechsel des Einmalpassworts, Konten mit Einmalpasswort, Projekte mit Mitgliedern, Tags und Einstellungen, Tickets mit Feldrechten, Historie und Konfliktbehandlung, Suche, Gruppen und Rechte sowie Erscheinungsbild, in Deutsch und Englisch; Schutz ungespeicherter Eingaben und Rückkehr zur Anmeldung bei Sitzungsende. Nachbesserung nach unabhängiger Prüfung (PR #141, DEC-070 Nachtrag 14): Historie und Tags laden nach einer Ablehnung beim Speichern neu (F1), Eingaben während einer Speicherung bleiben erhalten (F2), Anlegeformulare fragen vor dem Verlassen (F3), nach der Abmeldung wird das CSRF Cookie neu ausgestellt (F4), Sperrfehler der Rechteverwaltung antworten mit 503 `permissions.busy` (F5), jede 403 Antwort liest die Rechte der Sitzung neu (F6). Der Test des Demowerkzeugs zu Verbindungsfehlern läuft seit PR #143 systemunabhängig (H1 der Nachprüfung).

**Prüfungen:** Eigenprüfung: Unit Tests, 60 Browsertests gegen ein vertragstreues Testbackend und eine echte Browserprüfung gegen Backend und PostgreSQL mit zwei unterschiedlich berechtigten Konten ([Protokoll und Screenshots](docs/screenshots/task-030/README.md)). Nach der Nachbesserung lokal 208 Backendtests gegen PostgreSQL 16, 68 Unit Tests und 67 Browsertests, davon sieben neue Regressionen, die ohne Korrektur rot waren; Backendtest `aRightsLockNotGrantedInTimeAnswersRetryableBusy` mit echter Sperre. CI mit Backend, Frontend, Qualifikation, Repository Prüfungen und Workflow `Image` grün auf PR #132, #133, #141 und #143.

**Review:** Unabhängige Prüfung durch Codex (Bericht `docs/REVIEW_TASK-030_PR-133.md` in PR #140): F1 bis F5 (P2) und F6 (P3), Rechteendpunkte, Verzeichnis, letzte Verwaltung, verborgene Felder und Versionskonflikt ohne Befund. Nachprüfung durch Codex (codex-20261022-task030-followup-01, Bericht `docs/REVIEW_TASK-030_PR-141.md` in PR #142): F1 bis F6 im nachgespielten Umfang mit elf Gegenproben am echten Backend behoben, technisch abnahmefähig, kein neuer P1 oder P2; der Hinweis H1 (P3, Demotest unter Windows) ist mit PR #143 behoben, ohne weitere Nachprüfung.

**Abnahme:** Holger, 2026-10-22, im Projektgespräch („030 ist abgenommen“ nach dem Merge von PR #142 und #143); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** (1) Projektkonfiguration nur lesend; Gruppen lassen sich nicht umbenennen oder löschen; kein Bildschirm für das Rechteprotokoll. (2) Die Ticketanlage wird angeboten, weil die Projektantwort keine Projektaktionen nennt; der Server lehnt ohne Recht ab. (3) Suche ohne zusätzliche Fachfilter in der Oberfläche; Board bleibt Vorschau mit Beispieldaten. (4) Jede 403 Antwort löst eine zusätzliche Sitzungsabfrage aus, auch erwartete. (5) Kein Kanban, Portal, LDAP, Wiki und keine Anforderungen.

**Referenz:** Reservierung #131, Teil 1 #132 (4cbb0c9), Teil 2 #133 (58ffc87), Prüfbericht #140, Nachbesserung #141 (a8489bc), Nachprüfung #142, Korrektur H1 #143 (97633a9); verknüpft mit TASK-029, TASK-031, DEC-070.

## TASK-031 Docker-Vorführung und Nachweise des ersten Abschnitts liefern

**Bezug:** REQ-OPS-001, REQ-OPS-005, REQ-OPS-006, REQ-PERF-001, REQ-PERF-003, REQ-DEV-004. **Verantwortlich:** claude-20261021-demo-01. **Abgeschlossen:** 2026-10-22.

**Abnahmekriterien:** Frischer Start und Neustart erhalten Daten und feste Sitzungsfristen; keine Standardkennwörter im Image. Reproduzierbare Nachweise zu den zehn Start-Szenarien und dokumentierte 15-Nutzer-Suchmessung, mit gewähltem Profil und verbleibenden Grenzen. Getrennte KI prüft Ergebnis; Holger nimmt fachlich ab. Keine verkaufbare V1, RPO/RTO-Erfüllung oder Überlegenheit gegenüber Wettbewerbern ohne eigenen Nachweis behaupten.

**Ergebnis:** DEC-071. `Dockerfile` baut ein Image mit Backend und Oberfläche, die der Server unter `/` vom selben Ursprung wie die API mit Content Security Policy und Cacheregeln ausliefert (`WebInterfaceHeadersFilter`). `compose.yaml` startet es mit PostgreSQL 18.6 im benannten Volume; Pflichtwerte ohne Standard aus `.env` (Vorlage `.env.example`), Ersteinrichtung mit `bootstrap-admin`. `tools/demo/demo.py` legt über die öffentliche API Demodaten (vier Konten mit unterschiedlichen Rechten, vier Projekte, 43 Tickets) oder den Referenzbestand an, prüft Rechte, Konflikt, Suche und Sitzung (`verify`) und misst mit gleichzeitigen Sitzungen (`measure`). `tools/demo/image-check.sh` prüft das Image als Workflow `Image` in CI. [DEMO.md](docs/DEMO.md) beschreibt Start, Demodaten, den Ablauf zur fachlichen Abnahme, Nachweise zu den zehn Punkten aus DEVELOPMENT_START.md und die Messung. Messung mit 15 Sitzungen auf 90.000 Tickets, 5.000 Tags und rund 450.000 Zuordnungen: alle vorgeschlagenen p95 Ziele eingehalten, keine Fehler; Werte, Laststufen und Grenzen in DEMO.md. Nicht enthalten: TLS, Sicherung, Hochverfügbarkeit, Veröffentlichung, Zweistundenlauf, Browserzeit der Suche, Kommentare, Wiki und Anforderungen im Bestand. Nachbesserung nach unabhängiger Prüfung (PR #136 und #138, Nachtrag zu DEC-071): komplexe Suche in eine Klasse mit Treffern aus sichtbaren Tickets und eine selektive Klasse geteilt, Trefferzahl je Suche erfasst (F1); eine Änderung wird nach verlorener, abgeschnittener oder verspäteter Antwort nicht erneut gesendet, sondern als unklarer Ausgang gemeldet (F2, N1); Sitzungsfrist in UTC (F3); Ticketänderung als Speichern mit Vergleichswert 1 s und als ganze Aktion gemessen (F4). Nebenbefund behoben: Der Neuaufbau der Suchprojektion scheiterte ab 65.535 Tickets, der Server startete auf dem Referenzbestand nicht neu. Nachmessung am 2026-10-22 mit 15 Sitzungen auf 90.000 Tickets: 5.385 Aktionen, keine Fehler, alle vorgeschlagenen p95 Ziele eingehalten, komplexe Suche mit Treffern in 113 von 113 Fällen mit Treffer bei p95 43 ms, Speichern p95 16,7 ms.

**Prüfungen:** Eigenprüfung am 2026-10-21: `image-check.sh` lokal grün, Browserlauf gegen das Image ohne CSP Verstoß, `WebInterfaceHeadersTest`. Nach den Korrekturen: 13 Werkzeugtests unter `tests/test_demo_tool.py`, Backendtest mit 70.000 Tickets (ohne Korrektur rot), alle 207 Backendtests lokal, `image-check.sh` lokal. CI mit Backend, Frontend, Qualifikation, Repository Prüfungen und Workflow `Image` grün auf PR #134, #136 und #138.

**Review:** Unabhängige Prüfung durch Codex (codex-20261022-task031-review-01, Bericht `docs/REVIEW_TASK-031_PR-134.md` in PR #135): F1 und F2 (P2), F3 und F4 (P3). Nachprüfung durch Codex (codex-20261022-task031-followup-01, Bericht `docs/REVIEW_TASK-031_PR-136.md` in PR #137): im geprüften Umfang technisch abnahmefähig, F1 bis F4 und Nebenbefund geschlossen, kein P1 oder P2; der verbleibende P3 Befund N1 ist mit PR #138 behoben, ohne weitere Nachprüfung.

**Abnahme:** Holger, 2026-10-22, im Projektgespräch („ist abgenommen“ nach dem Merge von PR #138); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** (1) Kein TLS; die Anmeldung funktioniert nur im Browser auf derselben Maschine über localhost. (2) Keine Sicherung und Wiederherstellung, keine Hochverfügbarkeit, kein veröffentlichtes Image. (3) Kein zweistündiger Dauerlauf, keine Hintergrundlast, keine Browserzeit der Suche gemessen; Kommentare, Wiki und Anforderungen fehlen im Bestand. (4) Die komplexe Suche mit Treffern bleibt sehr selektiv (Median 1 Treffer); große Treffermengen mit vielen Filtern sind ungemessen. (5) Der erste Start nach `bootstrap-admin` baut die Suchprojektion einmal neu auf. (6) Messwerte gelten für die dokumentierte Maschine, keine Zusage für die Referenzhardware.

**Referenz:** Reservierung #131, Ergebnis #134 (28becad), Prüfbericht #135, Nachbesserung #136 (124d2d8), Nachprüfung #137, Korrektur N1 #138 (02a96a0); verknüpft mit TASK-029, TASK-030 und DEC-071.

## TASK-029 Berechtigte Suche für Tickets und Projekte implementieren

**Bezug:** REQ-SRCH-001, REQ-TKT-004, REQ-TAG-001, REQ-PERF-003. **Verantwortlich:** claude-20261021-search-01. **Abgeschlossen:** 2026-10-21.

**Abnahmekriterien:** Verborgene Inhalte beeinflussen weder Treffer noch Rang/Anzahl/Vorschläge. Neuanlage, Änderung, Rechteentzug, Rückabwicklung und Projektionserneuerung geprüft; veraltete Projektionen geben nichts unzulässig frei. Getrennte KI prüft insbesondere Negativfälle und Datenhoheit. Messung erst in TASK-031.

**Ergebnis:** Suchmodul nach DEC-069 mit eigener Projektion von Projekten, Tickets, Tags und Zuordnungen (Migrationen V0014 und V0015). Projekte, Tickets und Tags veröffentlichen jede Änderung als Ereignis in ihrer Transaktion; die Projektion folgt synchron und rollt mit zurück. `GET /api/v1/search/tickets` findet Tickets nach Kennung, Titel, Beschreibung und Tagnamen und filtert nach Projekt, Status, Typ, Zuständigkeit und Tags; `GET /api/v1/search/projects` findet Projekte nach Schlüssel, Name, Beschreibung und Tags des Unternehmenskatalogs. Rechte und lesbare Felder werden vor Vergleich, Rang und Zählung geprüft. PostgreSQL Volltext `simple` mit Präfixsuche und GIN Index je Feld, Suchwörter nach derselben Regel wie der Suchtext. Containerbefehl `rebuild-search` und einmaliger Aufbau beim ersten Start. Vertrag `contracts/search.openapi.yaml`, backend/README.md Abschnitt „Suche (TASK-029)“. Korrektur nach unabhängiger Prüfung (PR #130, Nachtrag (8) zu DEC-069, auf Holgers Wahl „Alle drei“): F1 gleiche Zerlegung von Anfrage und Index, F2 gemeinsame Sperrordnung für Neuaufbau und Projektion, F3 indexfähiger Vergleich je Feld.

**Prüfungen:** Backend `verify` gegen lokale PostgreSQL 16 mit 196 Tests ohne Fehler nach PR #130, darunter `SearchApiTest` (12 Fälle, davon drei Regressionstests zu F1 bis F3), `SearchContractTest` und `AdminCommandTest` für `rebuild-search`; Lifecycle Prüfung mit dem gepackten Programm einschließlich `rebuild-search` lokal bestanden. CI auf PostgreSQL 18.6 grün auf PR #128 und PR #130 sowie auf main nach dem Merge von PR #128.

**Review:** Unabhängige Prüfung durch Codex (codex-20261021-search-review-01, Bericht `docs/REVIEW_TASK-029_PR-128.md` in PR #129): Projekt und Feldgrenzen, Rang und Seitenstabilität bei verborgenen Änderungen, wartender Rechte, Feld und Mitgliedschaftsentzug sowie Rückabwicklung von Quelle, Historie und Projektion halten; keine Rechteumgehung. Befunde F1 (P2, unterschiedliche Textaufbereitung), F2 (P2, Verklemmung zwischen Neuaufbau und Tagumbenennung) und F3 (P3, Feldindizes für den Mehrfeldvergleich ungenutzt) sind mit PR #130 behoben, jeweils mit Regressionstest. Eine Nachprüfung der Korrekturen durch eine getrennte KI hat nicht stattgefunden und war nicht Voraussetzung der Abnahme.

**Abnahme:** Holger, 2026-10-21, im Projektgespräch („Ich nehme ab“ nach dem Merge von PR #130); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** (1) Wiki, Anforderungen, Kommentare, Anhänge und Dateinamen sind noch nicht durchsuchbar, ebenso fehlen Vorschläge und Autovervollständigung; das bleibt bestätigter V1 Umfang. (2) Portalkonten suchen nicht, bis das Portal entschieden ist. (3) Antwortzeiten sind nicht gemessen (TASK-031); Zählung aller erlaubten Treffer und Rechteprüfung je Mitgliedsprojekt können bei großen Datenmengen teuer werden. (4) Die Rechteprüfung gilt zum Sperrzeitpunkt der Suche. (5) Nach V0015 findet die Textsuche bis zum Ende des Aufbaus beim nächsten Start nichts. (6) Eine Suchoberfläche folgt mit TASK-030.

**Referenz:** Reservierung #127, Ergebnis #128 (90f43be), Prüfbericht #129 (2da06c1), Korrektur #130 (f662b6a); verknüpft mit TASK-026, TASK-027, TASK-028, TASK-042 und DEC-069.

## TASK-042 Tagänderungen in der Tickethistorie zeigen

**Bezug:** REQ-TKT-005, REQ-TAG-001, REQ-ACL-003. **Verantwortlich:** claude-20261020-taghistory-01. **Abgeschlossen:** 2026-10-21.

**Abnahmekriterien:** Zuordnen und Entfernen stehen in der Historie, mehrfaches Zuordnen erzeugt keinen doppelten Eintrag; ohne Leserecht auf `tags` fehlen die Einträge ganz; die Ticketversion bleibt unverändert, wie in DEC-068 festgelegt. Getrennte KI prüft Sichtbarkeit und Transaktion.

**Ergebnis:** Nachtrag (10) zu DEC-068, auf Holgers Wahl „In Tickethistorie“ zum Hinweis H1 der Prüfung von TASK-028. Jedes tatsächliche Zuordnen oder Entfernen eines Tags an einem Ticket schreibt in derselben Transaktion über den neuen Port `TicketAccess.recordTagChange` einen eigenen Eintrag in die Historie des Ticketmoduls: Feld `tags`, Kennung des Tags in `to` oder `from`, Zeitpunkt, Konto und die Version, die das Ticket dabei hat. Die Ticketversion ändert sich nicht; mehrere Einträge können dieselbe Version tragen. Wiederholtes Zuordnen und das Entfernen eines nicht zugeordneten Tags schreiben nichts. Sichtbar nur mit `ticket.read` und der Leseregel für `tags`. Der Port sperrt die Ticketzeile geteilt als letzte Sperre nach der Tagzeile. Keine Migration. Vertrag `contracts/tickets.openapi.yaml` (Feld `tags`), backend/README.md Abschnitte „Tickets“ und „Tags“.

**Prüfungen:** Backend `verify` gegen lokale PostgreSQL 16.15 mit 182 Tests ohne Fehler, darunter `assignmentsAndRemovalsAppearInTheTicketHistoryOnlyForReadersOfTheTags` und `TicketsContractTest`; Repository Validator, Übersichtsprüfung, Python Tests und git diff --check erfolgreich. CI auf PostgreSQL 18.6 grün auf PR #123 und auf main nach dem Merge (b85abdd). Lifecycle Prüfung nicht ausgeführt, da keine Migration.

**Review:** Unabhängige Prüfung durch eine getrennte Claude Sitzung (claude-20261020-taghistory-review-01), von Holger gewählt (Bericht `docs/REVIEW_TASK-042_PR-123.md` in PR #124): Sichtbarkeit, Projektgrenzen, Rechteentzug, Rückabwicklung und Sperrreihenfolge halten, unter gleichzeitigen Feld und Tagänderungen keine Verklemmung; `clean verify` mit 182 Tests und sieben eigene Proben. Kein Befund P1 oder P2. Befund F1 (P3): Eine Zuordnung, die auf eine laufende Feldänderung wartet, trägt einen Zeitpunkt vor dieser Änderung, obwohl sie danach in der Historie steht; Version und Reihenfolge stimmen. Holger hat die Behebung nicht beauftragt. Hinweise H1 bis H3 (nur Kennung statt Name, mehrere Einträge je Version, Port ohne eigene Prüfung) ohne Handlungsdruck.

**Abnahme:** Holger, 2026-10-21, im Projektgespräch („abgenommen 029“ auf die Frage nach der Abnahme von TASK-028 und TASK-042); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** (1) F1 der Prüfung bleibt bestehen: der Zeitpunkt einer wartenden Zuordnung kann bis zur Sperrwartezeit vor der vorangehenden Feldänderung liegen. (2) Der Eintrag nennt die Kennung, nicht den Namen des Tags; für die Oberfläche (TASK-030) zu entscheiden. (3) Zuordnungen an Projekten erscheinen in keiner Historie. (4) Ein späterer zweiter Aufrufer des Ports muss Rechte, Ticket und Tag selbst prüfen.

**Referenz:** Reservierung #122, Ergebnis #123 (b85abdd), Prüfbericht #124; verknüpft mit TASK-028, TASK-027 und DEC-068.

## TASK-028 Tag-Kern für Tickets und Projekte implementieren

**Bezug:** REQ-TAG-001, REQ-ACL-004, REQ-TKT-004. **Verantwortlich:** claude-20261020-tags-01. **Abgeschlossen:** 2026-10-21.

**Abnahmekriterien:** Mehrfachzuordnung, unberechtigtes Erstellen/Zuordnen und versteckte Katalognamen geprüft; kombinierte Erstellung/Zuordnung bleibt bei Fehlern atomar. Getrennte KI prüft Entdeckungsgrenzen und Modultransaktionen. Das Ergebnis erklärt den noch offenen umfangreichen V1-Tag-Anteil.

**Ergebnis:** Tagmodul nach DEC-068, auf Holgers Wahl „Beides“: ein Unternehmenskatalog für jede interne Anmeldung und je Projekt ein eigener Katalog nur für Mitglieder mit einer Projekt oder Ticketleseaktion. Migration V0013 (Tags, Ticket- und Projektzuordnungen, Audit), Aktion `tag.create`, Unternehmensrecht `tags.manage` bei der Ersteinrichtung, Anlegen, Umbenennen, Archivieren und Wiederherstellen mit Tagversion als ETag, Zuordnung zu Tickets über das Feld `tags` des Ressourcentyps `ticket` und zu Projekten mit den Projektrechten, Zuordnung über Kennung oder Namen mit Anlage in derselben Transaktion, Namen nach NFKC eindeutig je Katalog ohne Unterschied der Groß und Kleinschreibung, 503 `tag.busy` bei Sperrproblemen, Port `TicketAccess` im Ticketmodul. Vertrag `contracts/tags.openapi.yaml`, Identitätsvertrag mit `tags.manage`, backend/README.md Abschnitt „Tags (TASK-028)“ mit dem offenen V1 Anteil. Korrektur nach unabhängiger Prüfung (PR #121, Nachtrag (9) zu DEC-068, auf Holgers Auftrag „ja beheben“): F1 innerer Unicode Leerraum zählt als ein Leerzeichen, F2 der Vergleichsschlüssel faltet über Groß und danach Kleinschreibung (`STRASSE` gleich `Straße`), F3 Tags fremder Kataloge werden weder gesperrt noch abgewartet und antworten sofort 404; dazu H3 bis H5. H1 (Tags in der Tickethistorie) hat Holger mit „In Tickethistorie“ entschieden und als TASK-042 umsetzen lassen.

**Prüfungen:** Backend `verify` gegen lokale PostgreSQL 16.15 mit 181 Tests ohne Fehler nach PR #121, darunter `TagsApiTest` (Kataloge und Rechte, Namensprüfung, gleichzeitige Anlage, verborgene Projektkataloge, Ticket und Projektzuordnung mit Feldregeln, Unicode und Faltung, Archivieren gegen wartende Zuordnung, gesperrter fremder Tag ohne Warten) und `TagsContractTest`; Lifecycle Prüfung lokal bestanden. CI auf PostgreSQL 18.6 grün auf PR #119, PR #121 und auf main nach beiden Merges.

**Review:** Unabhängige Prüfung durch eine getrennte Claude Sitzung (claude-20261020-tags-review-01), von Holger gewählt (Bericht `docs/REVIEW_TASK-028_PR-119.md` in PR #120): Projektgrenzen, Rechteentzug, Feldregel `tags`, Archivieren und kombinierte Anlage mit Zuordnung halten; kein Befund P1 oder P2, drei Befunde P3 (F1 bis F3) und fünf Hinweise. F1 bis F3 sind mit PR #121 behoben, jeweils mit Regressionstest; H2 bleibt so und ist dokumentiert, H1 folgt als TASK-042. Eine Nachprüfung der Korrekturen durch eine getrennte KI hat nicht stattgefunden und war nicht Voraussetzung der Abnahme.

**Abnahme:** Holger, 2026-10-21, im Projektgespräch („abgenommen 029“ auf die Frage nach der Abnahme von TASK-028 und TASK-042); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** (1) Beschreibung und Farbe, Zusammenführen, Massenänderung, Filter, Autovervollständigung über Objekte, Suche (TASK-029), Oberfläche (TASK-030) und Portaltags (DEC-049) fehlen. (2) Projekte nehmen nur Tags des Unternehmenskatalogs. (3) `tag.create` und die Feldregeln für `tags` lassen sich bis TASK-030 nur direkt in den Tabellen vergeben. (4) Keine Obergrenze je Objekt, kein Trigrammindex für die Katalogsuche. (5) Wer nur `ticket.edit` mit den Feldregeln hat, ordnet Projekttags nur über eine bekannte Kennung zu (H2). (6) Entwicklungsdatenbanken aus dem Stand vor TASK-028 oder mit Tags aus PR #119 werden neu angelegt. (7) Prüfung zum Sperrzeitpunkt, nicht beim Commit.

**Referenz:** Reservierung #117, Ergebnis #119 (6ba4175), Prüfbericht #120, Korrektur #121 (d4eaf40), Folgeaufgabe TASK-042 (#122, #123); verknüpft mit TASK-027 und DEC-068.

## TASK-027 Ticketkern mit Historie und Konflikterkennung implementieren

**Bezug:** REQ-TKT-001, REQ-TKT-005, REQ-ACL-003, REQ-API-001. **Verantwortlich:** claude-20261020-tickets-01. **Abgeschlossen:** 2026-10-20.

**Abnahmekriterien:** Erfolgs- und Negativfälle, Feldfilterung, verbotene Übergänge, veraltete Versionen und vollständige Rückabwicklung geprüft. Aktuelle Rechte gelten auch bei konkurrierendem Entzug bis zur Schreibgrenze. Getrennte KI prüft Transaktion, Historie und API-Konfliktantworten.

**Ergebnis:** Ticketmodul nach DEC-067. Migration V0012 (Tickets, Nummernzähler je Projekt, Feldhistorie), Aktionen `ticket.read`, `ticket.create` und `ticket.edit` mit Mitgliedschaft im Projektkontext, Feldregeln des Ressourcentyps `ticket` für Lesen und Schreiben, Typ, Status, Übergänge und Pflichtfelder aus der aktuellen Projektkonfiguration, Zuständigkeit nur für aktive Mitglieder, Ticketversion als ETag mit `If-Match`, Historie je Feldänderung, 503 `ticket.busy` bei Sperrproblemen (P4). Endpunkte unter `/api/v1/projects/{projectId}/tickets` mit Vertrag `contracts/tickets.openapi.yaml`; der Projektport `ProjectAccess` liefert zusätzlich Mitgliedschaft und Projektschlüssel. Beschreibung und Grenzen in backend/README.md, Abschnitt „Tickets (TASK-027)“. Korrektur nach unabhängiger Prüfung: Die Prüfung durch eine getrennte Claude Sitzung (docs/REVIEW_TASK-027_PR-112.md, PR #115) meldet drei Befunde, alle behoben. F1 (P2): Wer nur `ticket.create` oder nur `ticket.edit` ohne `ticket.read` hatte, erhielt 404 und die Anlage oder Änderung wurde zurückgerollt; jetzt gelingt sie, und die Antwort zeigt das Ticket ohne Feldwerte. F2 (P3): Ein NUL Zeichen in Titel oder Beschreibung ergab 500; jetzt `title.invalid` beziehungsweise `description.invalid`. F3 (P3): Unbekannte Felder bei der Anlage wurden still ignoriert; jetzt `400 request.invalid` mit `fields.unknown` wie bei der Änderung. Der Befund F2 der Prüfung von TASK-026 wirkte auch hier (503 statt 404 bei gesperrtem fremdem Projekt) und ist mit derselben Korrektur behoben. Regressionen in `TicketsApiTest` schlagen ohne die Korrektur fehl; Backend `verify` lokal mit 170 Tests ohne Fehler. Zum Hinweis H1 (Version und letzte Änderung zeigen, dass sich ein verborgenes Feld geändert hat) hat Holger am 20. Oktober 2026 „Ja, so lassen“ gewählt; festgehalten als Nachtrag 9 zu DEC-067, Code unverändert.

**Prüfungen:** Backend `verify` gegen lokale PostgreSQL 16.15 mit 165 Tests ohne Fehler, darunter `TicketsApiTest` (Anlage und Nummern, gleichzeitige Anlage, Sichtbarkeit und Projektgrenzen, verborgene Felder in Antwort und Historie, Konfiguration und Übergänge, geänderte Konfiguration und Pflichtfelder, Versionen, Anmeldung mit offenem Passwortwechsel, Warten bei gleichzeitigem Entfernen des Mitglieds, 503 bei gehaltener Ticketsperre) und `TicketsContractTest`; Lifecycle-Prüfung lokal bestanden. Maßgeblich ist CI auf PostgreSQL 18.6. Eine unabhängige Prüfung nach DEC-040 steht aus. Eigenprüfung siehe Ergebnis und Korrektur. CI auf PostgreSQL 18.6 grün auf dem Ergebnis PR #112, auf PR #114 und auf main nach beiden Merges (Backend, Frontend, Qualifikation, Repository Prüfungen).

**Review:** Unabhängige Prüfung durch eine getrennte Claude Sitzung (claude-20261020-tickets-review-01), von Holger gewählt, weil Codex wegen eines Nutzungslimits nicht verfügbar war (Bericht `docs/REVIEW_TASK-027_PR-112.md` in PR #115). Befunde F1 (P2), F2 und F3 (P3) sind mit PR #114 behoben, jeweils mit Regressionstest, der auf dem alten Code scheitert; Hinweis H1 von Holger entschieden (Nachtrag 9 zu DEC-067, PR #116). Eine Nachprüfung der Korrekturen durch eine getrennte KI hat nicht stattgefunden und war nicht Voraussetzung der Abnahme.

**Abnahme:** Holger, 2026-10-20, im Projektgespräch („die offenen tasks 41, 26, 27 sind abgenommen“); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** (1) Rechte für Tickets lassen sich bis TASK-030 nur direkt in den Tabellen vergeben. (2) Ein Status, den eine neuere Konfiguration nicht mehr kennt, bleibt am Ticket und lässt sich nur über einen Übergang der aktuellen Fassung verlassen. (3) Eine Zuständigkeit bleibt nach Austritt aus dem Projekt bestehen. (4) Keine Löschung, keine Kommentare, Anhänge, Beziehungen, Benachrichtigungen, Oberfläche. (5) Version, `updatedAt` und `updatedBy` zeigen Änderungen verborgener Felder (so entschieden, DEC-067 Nachtrag 9). (6) Prüfung zum Sperrzeitpunkt, nicht beim Commit. Tags folgen mit TASK-028, Suche mit TASK-029.

**Referenz:** Reservierung #111, Ergebnis #112, Korrektur #114, Entscheidung H1 #116, Prüfbericht #115; verknüpft mit TASK-026 und DEC-067.

## TASK-026 Projekte und minimale Konfiguration implementieren

**Bezug:** REQ-ORG-001, REQ-ORG-003, REQ-ACL-001, REQ-API-001. **Verantwortlich:** claude-20261020-projects-01. **Abgeschlossen:** 2026-10-20.

**Abnahmekriterien:** Berechtigter Zugriff und Administration funktionieren; fremde Projekte bleiben über Listen und IDs geschützt. Konfigurationsversionen und ungültige Änderungen werden nach Fachvertrag behandelt. Getrennte KI prüft Datenhoheit, Projektgrenzen und administrativen Rechteentzug; ihre Prüfung ist angeboten, aber nicht Voraussetzung der Abnahme durch Holger.

**Ergebnis:** Projektmodul nach DEC-065. Migration V0011 (Projekt, Konfigurationsversionen, Mitglieder, Audit), Unternehmensrecht `projects.manage` beim ersten Start, Projektaktionen `project.read` und `project.manage` mit Mitgliedschaft, Projektadapter `ProjectAccess` mit Zeilensperre der Projekte, Endpunkte unter `/api/v1/projects` mit Vertrag `contracts/projects.openapi.yaml`, Ausgangskonfiguration Neu, In Arbeit, Erledigt mit den fünf festen Feldern, Konfigurationsänderung als neue Version, ETag und `If-Match` auf die Projektversion. Beschreibung und Grenzen in backend/README.md, Abschnitt „Projekte (TASK-026)“. Korrektur nach unabhängiger Prüfung: Codex hat in docs/REVIEW_TASK-026_PR-109.md (PR #113) zwei Befunde gemeldet, beide behoben. F1 (P2): Eine Statuskategorie `null` oder ohne Angabe ergab 500; sie antwortet jetzt `400 request.invalid` mit `statuses.category_invalid`. F2 (P3): Ein fremdes Projekt, dessen Zeile eine gleichzeitige Änderung hielt, wartete auf die Sperre und antwortete nach der Wartefrist mit 500 statt 404; der Projektadapter weist ein Konto ohne Mitgliedschaft jetzt vor der Zeilensperre ab, ohne zu warten, und prüft die Mitgliedschaft unter der Sperre erneut. Das gilt auch für die Ticketendpunkte aus TASK-027, die vorher 503 geantwortet hätten. Regressionen in `ProjectsApiTest` und `TicketsApiTest` schlagen ohne die Korrektur fehl; Backend `verify` lokal mit 168 Tests ohne Fehler.

**Prüfungen:** Backend `verify` gegen lokale PostgreSQL 16.15 mit 154 Tests ohne Fehler, darunter `ProjectConfigurationTest`, `ProjectsApiTest` (Rechte, Sichtbarkeit fremder Projekte über Liste und Kennung, Delegation per Projektrecht, Versionen, Konfiguration, Mitglieder, Wartesperre bei Entfernung) und `ProjectsContractTest`. Gegenprobe: ohne Zeilensperre im Projektadapter scheitert die Sperrprüfung. Maßgeblich ist CI auf PostgreSQL 18.6. Eine unabhängige Prüfung nach DEC-040 steht aus. Eigenprüfung siehe Ergebnis und Korrektur. CI auf PostgreSQL 18.6 grün auf PR #110 (Lifecycle Korrektur nach dem Merge von #109), auf PR #114 und auf main danach.

**Review:** Unabhängige Prüfung durch Codex (codex-20261020-projects-admin-review-01), von Holger angestoßen (Bericht `docs/REVIEW_TASK-026_PR-109.md` in PR #113). Befunde F1 (P2) und F2 (P3) sind mit PR #114 behoben, jeweils mit Regressionstest, der auf dem alten Code scheitert. Projektgrenzen, Delegation und Rechteentzug sind im Bericht mit echten Sperrwartebeziehungen positiv belegt. Eine Nachprüfung der Korrekturen durch eine getrennte KI hat nicht stattgefunden und war nicht Voraussetzung der Abnahme.

**Abnahme:** Holger, 2026-10-20, im Projektgespräch („die offenen tasks 41, 26, 27 sind abgenommen“); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** (1) Die Mitgliederliste nennt nur Kontokennungen. (2) Portalkonten erhalten keinen Projektzugriff. (3) Konfigurationsänderungen prüfen keine Nutzung durch Tickets; Tickets tragen dafür ihre Konfigurationsversion (TASK-027). (4) Kein Löschen oder Archivieren. (5) Ein berechtigtes Mitglied erhält bei einer Sperrzeitüberschreitung an Projektendpunkten 500. (6) Prüfung zum Sperrzeitpunkt, nicht beim Commit. Weiterhin nicht Teil: Projektoberfläche und Rechteendpunkte (TASK-030).

**Referenz:** Reservierung #104, Ergebnis #109, Lifecycle Korrektur #110, Korrektur der Prüfbefunde #114, Prüfbericht #113; verknüpft mit TASK-027 und DEC-065.

## TASK-041 Befunde F1 und F2 der Nachprüfung von TASK-040 beheben

**Bezug:** REQ-ACL-001, REQ-ACL-003, REQ-AUTH-001, REQ-SEC-001. **Verantwortlich:** claude-20261020-adminfix-01. **Abgeschlossen:** 2026-10-20.

**Abnahmekriterien:** Der Kreuzfall aus F1 läuft als Regressionstest mit echter PostgreSQL Wartebeziehung: beide Aufrufe enden ohne 500 und ohne Deadlock, das Ergebnis ist fachlich eindeutig. Bestehende Konkurrenz-, Entzugs- und Schutztests bleiben grün. Für F2 Tests mit keinem, genau einem, mehreren ohne und mehreren mit Primary Adapter an jedem Verbraucher; nur genau ein Adapter erlaubt. Alle Backendtests und CI auf PostgreSQL 18.6 grün. Getrennte KI prüft das Ergebnis; ihre Prüfung ist angeboten, aber nicht Voraussetzung der Abnahme durch Holger.

**Ergebnis:** DEC-066. (F1) Deaktivieren, Reaktivieren, Passwortzurücksetzen und die Änderung der Sitzungsdauer nehmen vor der Rechteprüfung eine gemeinsame transaktionsgebundene Advisory Sperre (`AccountRepository.serializeAdministration`); die Sitzungsdauer direkt nach ihrer Einstellungszeile, das Deaktivieren vor der Schranke der letzten Verwaltung, in der die bisherige Deaktivierungssperre aufgeht. Zwei Berechtigte, die gleichzeitig das Konto des anderen verwalten, laufen dadurch nacheinander: der erste gewinnt, der zweite sieht dessen Ergebnis (zum Beispiel 403, weil seine eigene Anmeldung durch das Zurücksetzen endete) statt Deadlock und 500. Endpunkte für Reaktivieren, Zurücksetzen und Sitzungsdauer prüfen vorher eine Momentaufnahme des Rechts, damit Anfragen ohne Recht die Serialisierung nicht belegen. (F2) `AdministrationRights.unique` zählt die Kandidaten; alle fünf Verwendungen in `AdministrationRequests`, `SessionController`, `AppearanceController` und `AppearanceService` nutzen es statt `getIfUnique`. Kein Vertrag, keine Migration, keine Oberflächenänderung.

**Prüfungen:** Backend `verify` mit Temurin 25.0.4.1+1 gegen eine lokale PostgreSQL 16.15 (Docker war in dieser Umgebung nicht verfügbar, daher Entwicklerweg über `-Dtaskmanager.test.jdbc-url`; maßgeblich ist der CI-Lauf auf 18.6): 138 Tests, 0 Fehler, 0 übersprungen. Neu: drei Konkurrenztests in `AdministrationRightsApiTest` (gegenseitiges Zurücksetzen; Deaktivieren und Reaktivieren gegen Zurücksetzen; Sitzungsdauer gegen Zurücksetzen des Anfragenden), die die Serialisierung festhalten, belegen, dass beide Anfragen dort ohne Identitätssperre warten, und danach eindeutige Ergebnisse ohne 500 prüfen; fünf Tests in `AdministrationRightsWiringTest` (kein, ein, zwei ohne und zwei mit Primary Adapter sowie Quelltextprüfung, dass kein Verbraucher `getIfUnique` für den Port nutzt). Gegenprobe: Mit wirkungsloser Serialisierung und mit `getIfUnique` in `unique` scheitern genau diese 5 neuen Prüfungen (3 + 2), danach Originale wiederhergestellt. Repository Validator, Übersichtsprüfung, Python Tests und git diff --check erfolgreich. Der ursprüngliche Prüfversuch von Codex wurde nicht unverändert wiederholt: Er erwartet beide Anfragen wartend an der Sitzungssperre, was die Serialisierung gerade verhindert. Eigenprüfung siehe oben. CI auf PostgreSQL 18.6 grün auf dem Ergebnis PR #108 ([Backend 39385815671](https://github.com/1uedev/task-manager/actions/runs/39385815671)); Codex hat zusätzlich `clean verify` mit 154 Tests auf PostgreSQL 18.6 ausgeführt.

**Review:** Unabhängige Nachprüfung durch Codex (codex-20261020-projects-admin-review-01), von Holger angestoßen (Bericht `docs/REVIEW_TASK-041_PR-108.md` in PR #113): technisch abnahmefähig, kein neuer Befund; F1 und F2 aus der Prüfung von TASK-040 behoben, die zusätzliche globale Wartebeziehung der Sitzungsdauer ist zyklusfrei.

**Abnahme:** Holger, 2026-10-20, im Projektgespräch („die offenen tasks 41, 26, 27 sind abgenommen“); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** (1) Selbstverwaltung gegen nicht serialisierte Wege wie Passwortwechsel bleibt wie in DEC-064 beschrieben. (2) Der Notbefehl `reset-admin-password` bleibt außerhalb der Serialisierung. (3) Eine wartende Änderung der Sitzungsdauer kann Anmeldungen kurz aufhalten. (4) Prüfung zum Sperrzeitpunkt, nicht beim Commit. Nicht Teil: Rechteendpunkte, P2 bis P6 aus TASK-025, F1 bis F3 aus PR #96.

**Referenz:** Reservierung #106, Ergebnis #108, Prüfbericht #113; verknüpft mit TASK-040 und DEC-066.

## TASK-040 Verwaltungsrechte statt Administratorkennzeichnung einführen

**Bezug:** REQ-ACL-001, REQ-ACL-003, REQ-AUTH-001, REQ-AUTH-003, REQ-BRAND-001, REQ-SEC-001. **Verantwortlich:** claude-20261019-rights-01. **Abgeschlossen:** 2026-10-19.

**Abnahmekriterien:** Jeder bisher durch die Kennzeichnung geschützte Endpunkt (Konten, Sitzungsdauer, Akzentfarbe, Logo) verlangt das jeweilige Recht: Ein Konto mit Kennzeichen, aber ohne Recht erhält 403; ein Konto mit Recht, aber ohne Kennzeichen, ist erfolgreich. Ohne Adapter, mit veraltetem Kontext, nach Entzug des Rechts oder der Mitgliedschaft, bei deaktiviertem Konto und bei abgelaufener Sitzung wird verweigert, mit Konkurrenztest auf echter PostgreSQL Sperrwartebeziehung für Rechteentzug gegen eine laufende Änderung. Das Audit der Änderungen bleibt vollständig; der Entzug eines der Rechte ändert die Rechteversion. `bootstrap-admin` legt Gruppe, Mitgliedschaft und alle Rechte atomar an. Der Notfallzugang und der Schutz der letzten Unternehmensverwaltung bleiben durch Tests belegt. Die Oberfläche blendet Verwaltung ohne Recht aus und zeigt sie mit Recht; Frontendtests und Browsertests angepasst und grün. Alle bestehenden Backendtests, Lifecycle-Prüfung und CI auf PostgreSQL 18.6 grün. Getrennte KI prüft das Ergebnis; ihre Prüfung ist angeboten, aber nicht Voraussetzung der Abnahme durch Holger.

**Ergebnis:** Before: Konten verwalten, die Sitzungsdauer ändern und Akzentfarbe und Logo ändern durfte jedes Konto mit der Kennzeichnung `administrator`. After: Diese drei Bereiche verlangen die Unternehmensrechte `accounts.manage`, `session_duration.manage` und `appearance.manage` des Berechtigungsmoduls (DEC-064). Die Module Identität und Erscheinungsbild prüfen sie über den Port `AdministrationRights` aus dem Plattformmodul, den der Anwendungseinstieg mit `Permissions.require` in der Transaktion der Änderung bedient; ohne Recht, mit veraltetem Kontext, deaktiviertem Konto oder abgelaufener Sitzung folgt `403 auth.forbidden`. Das Lesen des Erscheinungsbilds bleibt für jede vollständige Anmeldung offen. `GET /api/v1/session` liefert die gehaltenen Rechte als Liste `rights`; die Oberfläche nutzt sie nur zur Anzeige. `bootstrap-admin` ordnet der Gruppe „Unternehmensverwaltung“ neben `permissions.manage` die drei Rechte zu (sechs Versionen und Auditeinträge, atomar mit dem ersten Konto). Migration V0010 entfernt die Spalte `identity_account.administrator`; die Vertragsfelder entfallen, ein mitgesendetes `administrator` gewährt nichts. Der Notbefehl `reset-admin-password` und der Schutz der letzten Unternehmensverwaltung funktionieren weiter (Port `EmergencyResetPolicy` und Schranke aus DEC-063). Sperrreihenfolge: Beim Deaktivieren steht die Rechteprüfung nach der Schranke, bei der Sitzungsdauer wird zuerst die Einstellungszeile gesperrt; ohne diese Vorsperre ergibt der Test einen echten Deadlock mit Antwort 500 (Mutationsnachweis, Einzelheiten in DEC-064 und backend/README.md, Abschnitt „Verwaltungsrechte“).

**Prüfungen:** Backend `clean verify` mit 130 Tests grün (lokal Java 21 und PostgreSQL 16), darunter 7 neue API-Tests in `AdministrationRightsApiTest`: Rechtematrix je Endpunkt (Kennzeichen ohne Recht 403, Recht ohne Kennzeichen erfolgreich), Rechteliste der Sitzung, Anmeldung ohne Rechte, sofortiger Rechteentzug, Entzug während eine Änderung auf die Rechtesperre wartet (echte PostgreSQL Sperrwartebeziehung) und der deterministische Deadlocktest für die Sitzungsdauer. `lifecycle-check.sh` grün mit neun Migrationen und den vier Verwaltungsrechten nach dem ersten Start. Frontend `npm run verify` grün, Browserprüfungen 45 von 45 grün (lokal Node 22 und Chromium). Repository-Validator, Übersichtsprüfung, Python-Regressionstests und `git diff --check` erfolgreich. Maßgeblich ist CI mit PostgreSQL 18.6. CI auf dem Ergebnis PR #101 grün (Backend mit PostgreSQL 18.6, Frontend, Qualifikation und Repository Prüfungen).

**Review:** Eine getrennte KI-Prüfung des Ergebnisses (Rechteprüfung, Sperrreihenfolge, Notweg) hat nicht stattgefunden. Holger hat ohne sie abgenommen. Sie kann nachgeholt werden. Die Nachprüfung von TASK-039 durch Codex (F1 und F2 behoben) betrifft diese Aufgabe nicht.

**Abnahme:** Holger, 2026-10-19, im Projektgespräch („task 40 ist abgenommen“); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** (1) Ohne HTTP Endpunkte für Rechte (TASK-030) kann kein weiteres Konto Verwaltungsrechte erhalten; bisher setzte die Kontoanlage dafür die Kennzeichnung, dieser Weg entfällt. (2) Die Seite Erscheinungsbild bleibt für jede vollständige Anmeldung als Vorschau sichtbar, nur das Speichern verlangt das Recht; Seiten für Konten und Sitzungsdauer gibt es in der Oberfläche noch nicht. (3) Eine nach TASK-039 gestartete Entwicklungsdatenbank hat die Rechte nicht und wird neu angelegt; eine Datenmigration entfällt, weil sie Auditeinträge mit erfundenem Akteur bräuchte. (4) Die Prüfung gilt zum Sperrzeitpunkt, eine Abschlussprüfung beim Commit gibt es nicht. (5) Die Befunde F1 bis F3 aus PR #96 und P2 bis P6 sind nicht enthalten; der Appearance Controller kann mit deren Korrekturen zusammentreffen. Weiterhin nicht Teil: HTTP Endpunkte zum Verwalten von Gruppen und Rechten, Anmeldeseite (TASK-030), LDAP, Portalkonten, Projekt- und Objektadapter (TASK-026); TASK-026 bis TASK-031 bleiben blockiert.

**Referenz:** Reservierung #99 (68878ab), Ergebnis #101 (ef7dbbc); verknüpft mit TASK-036, TASK-039 und DEC-064.

## TASK-039 Adapter zwischen Identität und Berechtigungen implementieren

**Bezug:** REQ-ACL-001, REQ-ACL-003, REQ-AUTH-001, REQ-AUTH-003, REQ-ORG-001, REQ-SEC-001. **Verantwortlich:** claude-20261019-integration-01. **Abgeschlossen:** 2026-10-19.

**Abnahmekriterien:** Konkurrenztests mit echter PostgreSQL Sperrwartebeziehung in beiden Reihenfolgen: Rechteänderung oder Fachauftrag gegen Abmelden, Deaktivieren, Zurücksetzen, Passwortwechsel und Ablauf der Sitzung; nach dem Commit eines Entzugs greift kein alter Kontext mehr. Die letzte aktive Unternehmensverwaltung lässt sich über die Identität nicht deaktivieren, auch nicht gleichzeitig mit `setMember` oder `setAction`, die Schranke zählt nur aktive interne Konten. `bootstrap-admin` legt Unternehmen, Rechteversion, Gruppe und Mitgliedschaft atomar an und lehnt einen zweiten Aufruf ab. Ohne Adapter, bei mehr als einem Adapter, ohne Unternehmenskennung oder mit veraltetem Kontext wird verweigert; im Produktstart ist keine Testfixture registriert. Ein Test mit dem echten Adapter weist nach, dass ein deaktiviertes Konto und eine abgelaufene Sitzung keine Berechtigung mehr erhalten. Alle bestehenden Backendtests, Lifecycle-Prüfung und CI auf PostgreSQL 18.6 grün. Getrennte KI prüft den Adapter, die Sperrreihenfolge und die Schranke nach dem Ergebnis; ihre Prüfung ist angeboten, aber nicht Voraussetzung der Abnahme durch Holger.

**Ergebnis:** Alle fünf Punkte des Umfangs sind umgesetzt (DEC-063, Beschreibung in [backend/README.md](backend/README.md), Abschnitt „Adapter zwischen Identität und Berechtigungen“). (1) Neue Tabelle `platform_company` (Migration V0009, höchstens eine Zeile) und `CompanyContext` im Plattformmodul; die Firma wird nur von `bootstrap-admin` angelegt. (2) `IdentityVerification` im Identitätsmodul mit sperrenden Prüfungen (`FOR SHARE`, erst Konto, dann Sitzung, bis zum Commit des Aufrufers); `userExists` und `userActive` nutzen dieselbe Kontosperre. (3) Im Paket `taskmanager`: `IdentityPermissionsAdapter` als einzige `IdentityAccess` Implementierung, `RequestPermissionContexts` hinter dem neuen Port `PermissionContexts` und `AccountLifecyclePorts` für die beiden neuen Ports des Identitätsmoduls (`AccountDeactivationGuard`, `FirstAdministratorHandler`). (4) Deaktivieren fragt vor allen Identitätssperren die Schranke; `CompanyAdministration.remainsWithout` nimmt die exklusive Revisionssperre und verlangt ein anderes aktives Konto mit `permissions.manage`; Antwort `409 account.last_administrator` (Vertrag und erzeugte Typen im Text angepasst). (5) `bootstrap-admin` legt Firma, Rechteversion, die Gruppe „Unternehmensverwaltung“ mit `permissions.manage` und die Mitgliedschaft atomar an; kein Fachrecht, kein Auditrecht. Der Port `IdentityAccess` blieb unverändert; neu im Berechtigungsmodul sind nur die Ports `CompanyAdministration` und `PermissionContexts`. Das Rechtemodul selbst wurde nur um deren Umsetzung in `JdbcPermissions` erweitert (keine Regeländerung).

**Prüfungen:** Backend `mvn verify` mit 123 Tests grün (vorher 102; neu `IdentityPermissionsAdapterTest` mit 18, `PermissionContextsProbeTest` mit 1 und `RequestPermissionContextsTest` mit 2 Tests). Konkurrenztests mit echter PostgreSQL Wartebeziehung (`pg_stat_activity`, `pg_blocking_pids`) in beiden Reihenfolgen für Abmelden, Deaktivieren, Zurücksetzen, Passwortwechsel und Verkürzung der Sitzungsdauer gegen eine laufende Rechteprüfung, für Rechteänderung gegen laufende Prüfung und für Deaktivieren gegen `setMember` und gegen `setAction` der letzten Verwaltung. Ablauf der Sitzung nach 23 und 25 Stunden. Zwei Gegenproben, danach zurückgenommen: ohne `FOR SHARE` auf der Sitzung scheitern 2 dieser Tests, ohne `FOR UPDATE` der Schranke 4. Ein Test mit dem echten Adapter zeigt, dass ein deaktiviertes Konto, eine zurückgesetzte oder abgemeldete Sitzung und eine abgelaufene Sitzung keine Berechtigung mehr erhalten; weitere Tests prüfen fremde Firma, fremde Sitzung, Pflichtwechsel, externen und Organisationskontext, veraltete Rechteversion, fehlende Firma, genau einen Adapter im Produktstart und einen scheiternden Bootstrap ohne Konto, Firma und Rechte. Der HTTP Test belegt, dass der Kontext einer echten Anfrage aus Sitzung, Firma und Rechteversion entsteht und Angaben des Clients ignoriert. `AdminCommandTest` und `lifecycle-check.sh` (jetzt mit Firma und Gruppe nach `bootstrap-admin`) grün. Die Testverbindungsgruppe ist über `src/test/resources/application.properties` klein gehalten, sonst reichen 100 Verbindungen für die vielen Spring Kontexte nicht. Lokal mit Java 25.0.4 und PostgreSQL 16, nicht mit dem festgelegten PostgreSQL 18.6. CI auf PostgreSQL 18.6 grün für den Stand vor den Korrekturen der Codex Prüfung (Commit 18d6774, PR #97; die CI der Korrekturen steht am PR): [backend](https://github.com/1uedev/task-manager/actions/runs/39254743160), [repository-checks](https://github.com/1uedev/task-manager/actions/runs/39254742994), [frontend](https://github.com/1uedev/task-manager/actions/runs/39254742997), [qualification](https://github.com/1uedev/task-manager/actions/runs/39254743082). Repository-Validator, Übersichtsprüfung, Python-Regressionstests und `git diff --check` erfolgreich. Nach den Korrekturen der Codex Prüfung (Commit eadfb11): Backend `mvn verify` mit 123 Tests und `lifecycle-check.sh` lokal grün, [Backend-CI 39259170108](https://github.com/1uedev/task-manager/actions/runs/39259170108) und die drei weiteren Prüfungen des Commits grün (PostgreSQL 18.6).

**Review:** Unabhängige Gegenprüfung durch codex-20261019-adapter-review-01, von Holger angestoßen ([Bericht](docs/REVIEW_TASK-039_PR-97.md), PR #98). Befunde F1 (mittel, Uhr vor dem Sperrwarten gelesen) und F2 (niedrig, Vertrag des Kontextports) sind behoben, F1 mit einem Regressionstest, der auf dem alten Code scheitert. Sperrreihenfolge, Schranke und atomarer Start sind im Bericht positiv belegt. Eine Prüfung der Korrekturen selbst durch eine getrennte KI hat nicht stattgefunden und war nicht Voraussetzung der Abnahme.

**Abnahme:** Holger, 2026-10-19, im Projektgespräch („ist abgenommen“), nach der Codex Prüfung und der Meldung der Korrekturen samt der festgehaltenen Zeitsemantik (eine Prüfung gilt für den Zeitpunkt ihrer Sperren; eine Abschlussprüfung beim Commit hat er nicht beauftragt).

**Offen und Folgeaufgaben:** Die Kennzeichnung `administrator` (Konten, Sitzungsdauer, Erscheinungsbild) ist noch nicht durch Rechte abgelöst; das braucht einen neuen Auftrag, ebenso eine Abschlussprüfung beim Commit, falls sie gewünscht wird. Projekt- und Objektadapter (TASK-026), HTTP Endpunkte für Rechte, Anmeldeseite (TASK-030), LDAP, Portalkonten und P2 bis P6 bleiben unberührt; TASK-026 bis TASK-031 bleiben blockiert. (1) Eine Entwicklungsdatenbank mit Konten, aber ohne Firma wird nicht nachgerüstet und muss neu angelegt werden. (2) Das Ablaufen einer Sitzung ist eine Zeitbedingung ohne Sperre und wird nicht beim Commit erneut geprüft. (3) Jede Deaktivierung nimmt kurz die exklusive Revisionssperre der Firma. (4) Kein HTTP Endpunkt für Rechte, keine Anmeldeseite, kein LDAP, keine Portalkonten, kein zweiter Faktor, keine Dienstkontexte, keine Projekt- und Objektadapter (TASK-026), P2 bis P6 unberührt. (5) Die Kennzeichnung `administrator` gilt weiter für Kontenverwaltung, Sitzungsdauer und Erscheinungsbild. Der Wartehelfer der Tests bindet die Blockerliste nicht an die haltende Verbindung (Hinweis der Codex Prüfung); bei einer späteren Parallelisierung der Tests wäre das nachzuziehen.

**Referenz:** Reservierung #94 (b57a63f), Ergebnis #97 (Kopf eadfb11 und der Abschlusscommit dieses PR), Codex Bericht #98; verknüpft mit TASK-024, TASK-025 und TASK-038.

## TASK-038 Rechtemodul: aktive Administration und Herkunft von Feldverboten nachbessern

**Bezug:** REQ-ACL-001, REQ-ACL-003, REQ-ACL-004, REQ-ACL-005. **Verantwortlich:** claude-20261019-permissions-01. **Abgeschlossen:** 2026-10-19.

**Abnahmekriterien:** Je ein ablehnender Regressionstest für Entzug über `setMember` und über `setAction`, wenn das einzige weitere Mitglied deaktiviert ist (Aktivität des Testadapters, nicht bloße Existenz), plus ein Fall, in dem ein aktives Mitglied verbleibt. Für K1 ein Test des Rollenwechsels aus dem Bericht (Firmenverbot bleibt für die ehemalige Verwaltung geschützt) und ein Test, dass eigene Delegationsverbote weiter änderbar sind. Die neuen Tests scheitern auf dem Stand vor der Korrektur. Migrationstest vom Stand V0005 mit vorhandener Regel (Herkunft bleibt geschützt). Bestehende Backendtests, Lifecycle-Prüfung und CI auf PostgreSQL 18.6 grün. Eine gezielte Nachprüfung durch eine getrennte KI am Korrekturcommit wird angeboten, ist aber nicht Voraussetzung der Abnahme von TASK-025 durch Holger.

**Ergebnis:** Holger wählte am 2026-10-19 auf einer Entscheidungskarte „R1 und K1 streng“ (DEC-062). (R1) Der Port `IdentityAccess` hat den neuen Befehl `userActive(companyId, userId)` (Standard: verweigert); die Schranke für die letzte Unternehmensverwaltung zählt nur noch aktive Konten, `userExists` bleibt für das Hinzufügen von Mitgliedern. Das berichtigt das schwächere „bekannt“ aus DEC-059. (K1) Migration `V0007__permissions_rule_origin_role.sql` ergänzt `permissions_field.set_by_company`; eine Projektdelegation ändert nur Verbote, die sie selbst als Delegation gesetzt hat, Firmenverbote und alte Regeln ohne Angabe bleiben auch nach einem Rollenwechsel des Urhebers geschützt. Neue Tests in `PermissionsIntegrationTest` zu deaktiviertem Konto (beide Entzugswege mit Rollback von Revision und Audit), Rollenverlust bei erhaltener Delegation und Upgrade von V0005. V0006 ist für TASK-036 (PR #85) vorgesehen, die Testlisten enthalten daher V0007 neben V0005. Dokumentation in `backend/PERMISSIONS.md` und `backend/README.md`.

**Prüfungen:** Lokal mit OpenJDK 21 und PostgreSQL 16: `./mvnw clean verify` mit 92 Tests (bisher 89) ohne Fehler, `backend/scripts/lifecycle-check.sh` bestanden, Repository Prüfungen und `git diff --check` bestanden. Auf dem Stand vor der Korrektur scheitert der R1 Test an der erwarteten Ablehnung und der K1 Test an der fehlenden Herkunftsangabe; die Verhaltensprobe zu K1 liefert der Bericht aus PR #87. [Backend-CI 39241837469](https://github.com/1uedev/task-manager/actions/runs/39241837469) auf `9d2ac54` (PR #90) mit Temurin 25 und PostgreSQL 18.6 sowie Repository, Frontend und Qualifikation desselben Stands grün. Grenze: `userActive` ist nur gegen die Testfixture belegt.

**Review:** Die Korrektur beruht auf der gezielten Nachprüfung durch codex-20261019-permissions-followup-01 ([Bericht](https://github.com/1uedev/task-manager/blob/review/task-025-pr82-codex/docs/REVIEW_TASK-025_PR-82.md), [PR #87](https://github.com/1uedev/task-manager/pull/87)). Eine Prüfung der Korrekturen selbst durch eine getrennte KI hat nicht stattgefunden und war nicht Voraussetzung der Abnahme.

**Abnahme:** Holger, 2026-10-19, im Projektgespräch („task 25 und 38 sind abgenommen“); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** Der echte Identitätsadapter bleibt offen und unzugewiesen; er muss `userActive` unter Sperre und die Schranke für die letzte Administration auf seinem Entzugsweg liefern. P2 bis P6 aus dem Gegenreview zu TASK-025 sind weiter unentschieden. Bei einem Merge von PR #85 (V0006) sind die Migrationslisten und DECISIONS.md anzugleichen.

**Referenz:** Reservierung #89 (d837463), Ergebnis #90 (5dbe32e); verknüpft mit TASK-025.

## TASK-037 Sitzungsfrist bei gleichzeitigem Passwortwechsel absichern

**Bezug:** REQ-AUTH-001, REQ-AUTH-003, REQ-SEC-001. **Verantwortlich:** claude-20261019-identity-01. **Abgeschlossen:** 2026-10-19.

**Abnahmekriterien:** Regressionstest mit echter PostgreSQL Sperrwartebeziehung (beide Reihenfolgen von Passwortwechsel und Fristverkürzung): Nach Verkürzung auf eine Stunde und anschließender Verlängerung auf 24 Stunden bleibt das Token der Ersatzsitzung nach Ablauf der einen Stunde ungültig. Der Test scheitert auf dem Stand vor der Korrektur. Bestehende 87 Backendtests, Lifecycle-Prüfung und CI auf PostgreSQL 18.6 grün. N2 als Grenze dokumentiert. Eine gezielte Nachprüfung durch eine getrennte KI am Korrekturcommit wird angeboten, ist aber nicht Voraussetzung der Abnahme durch Holger.

**Ergebnis:** Folgeaufgabe zu TASK-024 nach der gezielten Nachprüfung der Korrekturen R1 bis R5 ([Bericht](https://github.com/1uedev/task-manager/blob/review/task-024-fixes-79-codex/docs/REVIEW_TASK-024_PR-79.md), [PR #83](https://github.com/1uedev/task-manager/pull/83)), die zwei Restlücken fand. Holger wählte am 2026-10-19 auf einer Entscheidungskarte „Nur N1“ (DEC-061). `SessionService.replacePassword` nimmt als erste Anweisung die Einstellung der Sitzungsdauer gemeinsam gesperrt (`hoursForShare`, wie schon die Anmeldung) und begrenzt das Ablaufdatum der Ersatzsitzung auf Beginn plus aktuelle Dauer; es gibt nur diese beiden Wege, die eine Sitzung anlegen. Eine gleichzeitige Verkürzung wartet dadurch auf den laufenden Wechsel und kürzt auch die Ersatzsitzung, oder sie ist schon festgeschrieben und der Wechsel liest den verkürzten Wert. Zwei neue Regressionstests in `IdentityHardeningTest` (`n1A`, `n1B`) erzwingen beide Reihenfolgen mit echter Sperrwartebeziehung (`pg_stat_activity`, `pg_blocking_pids`). N2 (ein vor V0004 verbrauchtes Einmalpasswort wird nach dem Update einer Datenbank, die zwischen V0003 und V0004 bestand, wieder gültig) wird bewusst nicht behoben, sondern in `backend/README.md` als Grenze für Altdatenbanken dokumentiert; keine neue Migration, keine echte Installation betroffen.

**Prüfungen:** Lokal mit OpenJDK 21 und PostgreSQL 16: `./mvnw clean verify` mit 89 Tests (bisher 87) ohne Fehler, `backend/scripts/lifecycle-check.sh` bestanden, Repository Prüfungen und `git diff --check` bestanden. Beide neuen Tests scheitern auf dem Stand vor der Korrektur an der Wartebehauptung. [Backend-CI 39231163886](https://github.com/1uedev/task-manager/actions/runs/39231163886) auf `5ef853c` (PR #88) mit Temurin 25 und PostgreSQL 18.6 sowie Repository, Frontend und Qualifikation desselben Stands grün.

**Review:** Unabhängige gezielte Nachprüfung nach DEC-040 durch codex-20261019-session-review-01 ([Bericht](docs/REVIEW_TASK-037_PR-88.md), PR #91, Nachweise unter `docs/review-evidence`): keine neuen Befunde, N1 für die geprüften Abläufe behoben. Eigene Läufe: 89 Tests bestanden; eine Sperrmutation (in `replacePassword` wieder `hours()` statt `hoursForShare()`) ließ beide N1 Tests gezielt an ihrer Wartebehauptung scheitern, der frische Rücklauf bestand. Grenzen des Berichts: kein eigener Docker- oder Lifecycle-Lauf, keine fachliche Abnahme, nicht der gesamte Sicherheitsumfang des Identitätsmoduls.

**Abnahme:** Holger, 2026-10-19, im Projektgespräch („task 37 ist abgenommen“); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** N2 bleibt als dokumentierte Einschränkung bestehen (Holgers Entscheidung in DEC-061). Der Anschluss des Identitätsmoduls an das Berechtigungsmodul (Identitätsadapter) bleibt offen und unzugewiesen, ebenso Anmeldeseite (TASK-030), LDAP, Portalkonten und zweiter Faktor.

**Referenz:** Reservierung #86 (2443582), Ergebnis #88 (421d4b8), unabhängige Nachprüfung #91 (24b9422), Prüfbericht zu TASK-024 #83 (offen); verknüpft mit TASK-024.

## TASK-036 Moderne Oberfläche mit Admin-Akzentfarbe und Drag and Drop umsetzen

**Bezug:** REQ-PROD-004, REQ-BRAND-001, REQ-UX-001, REQ-I18N-001. **Verantwortlich:** claude-20261019-design-01. **Abgeschlossen:** 2026-10-19.

**Abnahmekriterien:** Neue Gestaltung in Deutsch und Englisch, hell und dunkel sowie bei 320 Pixel Breite ohne horizontales Scrollen der Seite. Text auf der Akzentfarbe erreicht mindestens Kontrast 4,5, Rahmen und Fokus 3. Akzentfarbe und Logo sind nur mit dem passenden Recht änderbar; serverseitig abgelehnte Änderungen ohne Recht sind per Test belegt, ungültige Werte werden abgewiesen. Jede Drag-and-Drop-Aktion ist auch per Tastatur möglich und wird angesagt. Die Board-Vorschau ist als Beispieldaten gekennzeichnet und speichert nichts. Unit-, Backend- und Browserprüfungen grün; neue Screenshots im Ergebnis-PR. Getrennte KI prüft Barrierefreiheit und Rechtegrenzen.

**Ergebnis:** Neues Modul `appearance` im Backend mit Migration V0008 (eine Einstellungszeile mit Standard `#f97316`, Audittabelle), Vertrag [appearance.openapi.yaml](contracts/appearance.openapi.yaml) und Endpunkten zum Lesen und Ändern von Akzentfarbe und Logo mit Versionsprüfung (`If-Match`, 428 und 412), CSRF und Audit; Logos nur als PNG, JPEG oder WebP bis 512 KiB, am Inhalt erkannt, mit `nosniff` und Sandbox ausgeliefert. Frontend mit Seitenleiste, Hell, Dunkel oder System, Orange als Standard mit automatisch lesbarer Schrift, Seite Erscheinungsbild mit Vorlagen, freier Farbe, Live-Vorschau, Logoablage per Drag and Drop und Speichern über die API, verschiebbare Navigation und Startkarten (Reihenfolge je Browser gespeichert) und Board-Vorschau mit Beispielkarten. Jede Verschiebung geht mit Alt und Pfeiltasten, behält den Fokus und wird angesagt. DEC-060 ist eingetragen. Abweichung vom Umfang: Ändern dürfen vorläufig Konten mit der technischen Administratorkennzeichnung aus TASK-024, nicht ein eigenes Recht des Rechtemoduls. Der Identitätsadapter, der Konten an das Rechtemodul aus TASK-025 anbindet, existiert noch nicht; ein Recht „Unternehmensauftritt verwalten“ wäre ohne ihn nicht prüfbar. Das Rechtemodul wurde nicht verändert. Mit dem Adapter wird die Prüfung im Controller auf das neue Recht umgestellt. Holger hat diese Zwischenlösung am 19. Oktober 2026 im Projektgespräch mit „ja das passt“ bestätigt. Die Migration heißt V0008 statt der ursprünglich vorgesehenen V0006, weil V0007 aus TASK-038 vorher auf main kam und Flyway ohne `outOfOrder` keine niedrigere Version nach einer höheren anwendet; V0006 bleibt unbenutzt. Screenshots in [docs/screenshots/task-036](docs/screenshots/task-036/README.md).

**Prüfungen:** Backend `mvn verify` mit 102 Tests grün (nach Einbindung von main mit PR #82, #88, #90 und #92), darunter 9 API-Tests des Erscheinungsbilds (ohne Anmeldung 401, ohne Administratorkennzeichnung 403 bei allen Änderungen, ungültige Farben 400, fehlende oder veraltete Version 428 und 412, gefälschtes CSRF-Token 403, Logotyp am Inhalt geprüft 415, Größe 413, Auslieferungsköpfe, Audit) und der Vertragsabgleich; `lifecycle-check.sh` grün mit sieben Migrationen (V0005 aus PR #82, V0007 aus PR #90, V0008 dieses PRs; V0006 bleibt frei). Lokal mit Java 25.0.4 und PostgreSQL 16, nicht mit dem festgelegten PostgreSQL 18.6; maßgeblich ist CI. Frontend `npm run verify` mit 71 Unit-Tests und 45 Browserprüfungen grün (lokal Node 22 und Chromium statt Node 24 und Chrome), darunter Kontrast jedes sichtbaren Textes auf allen fünf Seiten in Hell und Dunkel, 320 Pixel ohne waagrechtes Scrollen auf allen Seiten, Tastaturverschiebung mit Ansage und Fokus, Speichern mit `If-Match` und CSRF, Konfliktanzeige, Logoablage und Ablehnung von SVG. Zusätzlich ein lokaler Durchlauf mit dem gebauten Backend und PostgreSQL hinter `vite preview`: Administrator speichert Farbe und Logo, ein zweites Konto sieht beides, sein direkter Schreibversuch wird vom Server mit 403 `auth.forbidden` abgewiesen, das Audit enthält drei Einträge. Die Screenshots im PR stammen aus diesem Durchlauf. Repository-Validator, Übersichtsprüfung, Python-Regressionstests und `git diff --check` erfolgreich. CI auf `74eebea` (PR #85) grün: [Backend 39249407530](https://github.com/1uedev/task-manager/actions/runs/39249407530) mit Temurin 25 und PostgreSQL 18.6, [Frontend 39249407758](https://github.com/1uedev/task-manager/actions/runs/39249407758), Qualifikation und Repository Prüfungen desselben Stands.

**Review:** Eine getrennte KI-Prüfung von Barrierefreiheit und Rechtegrenzen, wie im Abnahmekriterium vorgesehen, hat nicht stattgefunden. Holger hat ohne sie abgenommen.

**Abnahme:** Holger, 2026-10-19, im Projektgespräch („Task 36 ist abgenommen“); bestätigt durch Merge dieses Abschluss PR.

**Offen und Folgeaufgaben:** Keine Anmeldeseite (TASK-030); ohne Anmeldung zeigt die Oberfläche das Standardorange und eine Vorschau. Keine Leseschnittstelle für das Audit. Kein Screenreader- und kein Windows-Test. Der Identitätsadapter aus TASK-039 ist inzwischen abgeschlossen, lässt die Administratorkennzeichnung für das Erscheinungsbild aber bewusst bestehen; die Umstellung auf ein eigenes Recht „Unternehmensauftritt verwalten“ braucht einen neuen Auftrag. Die getrennte KI-Prüfung kann nachgeholt werden.

**Referenz:** Reservierung #84 (e18ceaa), Ergebnis #85 (078e102); verknüpft mit TASK-023 und DEC-060.
