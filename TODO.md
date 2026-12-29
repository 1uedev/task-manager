# Zentrale offene Aufgaben

Stand 18. Oktober 2026 · Planung, Repository-Infrastruktur und Frontend-Grundfläche (TASK-023)

Diese Datei enthält den gemeinsamen Arbeitsstand aller beauftragten KI-Sitzungen. Status und Zuständigkeit werden gemäß [AGENTS.md](AGENTS.md) koordiniert. Eine Aufgabe kann mehrere Anforderungen konkretisieren. Ein offener Entwurf gilt nicht als fachlich abgenommen.

Repository: [1uedev/task-manager](https://github.com/1uedev/task-manager). Maßgeblich ist diese Datei auf main. TASK-013 richtet die Arbeitsumgebung ein. Die übergreifende Koordination liegt bei Holger oder einer ausdrücklich von ihm benannten Sitzung. Aufgaben werden über einen reservierenden Pull Request vergeben; siehe docs/AI_WORKFLOW.md. GitHub Issues sind Diskussions- und Einstiegspunkte, keine zweite Aufgabenquelle.

Am 28. Oktober 2026 hat Holger alle bis dahin zur Prüfung stehenden Aufgaben abgenommen, darunter TASK-001 bis TASK-021; sie stehen in [DONE.md](DONE.md). Neue Aufgaben brauchen weiterhin einen eigenen Auftrag und eine Reservierung.

<!-- TASK-BOARD:START -->
## Aufgabenübersicht

Automatisch aus den Aufgabeneinträgen weiter unten erzeugt. Maßgeblich ist TODO.md auf main; eine lokale Kopie kann veraltet sein. Aktualisieren: `python3 scripts/task_board.py --write`.

| Kategorie | Anzahl | Bedeutung |
|---|---:|---|
| Frei und bearbeitbar (OFFEN) | 0 | Zur Reservierung verfügbar; Auftrag und Abhängigkeiten im Detail prüfen. |
| Durch eine KI reserviert (IN ARBEIT) | 1 | Für andere Sitzungen gesperrt; eingetragene Sitzung bearbeitet die Aufgabe. |
| Blockiert (BLOCKIERT) | 3 | Nicht beginnen; Freigabe oder Voraussetzung fehlt. Ein vorhandener Besitzer bleibt zuständig. |
| Zur Prüfung bereit (BEREIT ZUR PRÜFUNG) | 2 | Ergebnis liegt vor; keine freie Entwicklungsaufgabe und noch nicht abgenommen. |

Eine Reservierung gilt nach dem Merge des Claim-PRs. Sie ist eine koordinierte Zuständigkeit, keine technische Dateisperre und kein Nachweis, dass eine KI gerade läuft. Sie verfällt nicht automatisch. [Verfahren](docs/AI_WORKFLOW.md).

### Frei und bearbeitbar – OFFEN

Derzeit keine Aufgaben in dieser Kategorie.

### Durch eine KI reserviert – IN ARBEIT

| Aufgabe | Titel | Zuständige Sitzung | Aktualisiert |
|---|---|---|---|
| [TASK-196](#task-196-befunde-der-prüfungen-der-mail-benachrichtigungen-beheben) | Befunde der Prüfungen der Mail Benachrichtigungen beheben | claude-20261229-notifyfix-01 | 2026-12-29 |

### Blockiert – BLOCKIERT

| Aufgabe | Titel | Zuständige Sitzung | Aktualisiert |
|---|---|---|---|
| [TASK-128](#task-128-ki-prüfsatz-demo-lauf-gegen-echte-anbieter-und-betriebsdokumentation-a16-teil-4) | KI Prüfsatz, Demo, Lauf gegen echte Anbieter und Betriebsdokumentation (A16 Teil 4) | claude-20261117-ai-01 | 2026-11-17 |
| [TASK-151](#task-151-laufzeit-der-suchprojektion-bei-langen-folgen-großer-sigma-begrenzen) | Laufzeit der Suchprojektion bei langen Folgen großer Sigma begrenzen | — | 2026-12-03 |
| [TASK-197](#task-197-portalbeiträge-ohne-zuständigkeit-in-neue-kundenantworten-zeigen) | Portalbeiträge ohne Zuständigkeit in „Neue Kundenantworten“ zeigen | — | 2026-12-29 |

### Zur Prüfung bereit – BEREIT ZUR PRÜFUNG

| Aufgabe | Titel | Zuständige Sitzung | Aktualisiert |
|---|---|---|---|
| [TASK-192](#task-192-kommentare-und-interne-notizen-an-tickets) | Kommentare und interne Notizen an Tickets | claude-20261228-comments-01 | 2026-12-29 |
| [TASK-194](#task-194-mail-benachrichtigungen-stufe-1) | Mail Benachrichtigungen Stufe 1 | claude-20261229-notify-01 | 2026-12-29 |

Abhängigkeiten, Arbeitsstand und nächster Schritt stehen im verlinkten Aufgabeneintrag. Abgenommene Ergebnisse stehen in [DONE.md](DONE.md).
<!-- TASK-BOARD:END -->

## Neue Aufgaben und Übergaben

Neue Aufgaben verwenden die nächste freie TASK-ID. Pflichtangaben sind Status, verantwortliche Sitzung oder unbesetzt, Aktualisierungsdatum, REQ-Bezug, Abhängigkeiten, Arbeitsstand oder Branch, Umfang, Abnahmekriterien und nächster Schritt. Bei Blockaden Ursache und benötigte Entscheidung ergänzen. Statusänderungen dürfen keine ausgeführten Prüfungen oder Freigaben erfinden.

## Vorgemerkte Entwicklung nach gesonderter Beauftragung

Die folgenden Aufgaben wurden in TASK-020 vorgemerkt. DEC-054 beauftragte TASK-021 als isolierten Nachweis, DEC-055 die Backendgrundlage aus TASK-022, DEC-056 die React-Grundfläche aus TASK-023 und DEC-057 das Berechtigungsmodul aus TASK-025; die weiteren Implementierungsaufgaben bleiben Vorschläge, keine laufenden Aufträge. **BLOCKIERT** bedeutet: Implementierung noch nicht beauftragt und jeweils genannte Entscheidungen/Abhängigkeiten noch nicht erfüllt. TASK-024 ist inzwischen durch Claim-PR #73 für claude-20261018-identity-01 reserviert; TASK-026 bis TASK-031 haben weiterhin keinen Besitzer oder Arbeitsbranch. Nach ausdrücklicher Freigabe hebt die Koordination den passenden Blocker auf; dann gilt die normale Claim-PR-Regel. Umfang, Detailverträge und Folgeabhängigkeiten sind vor der Reservierung gegen die tatsächliche Entscheidung zu prüfen. Ein Merge allein ersetzt keine Abnahme.

## TASK-192 Kommentare und interne Notizen an Tickets

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261228-comments-01 · **Aktualisiert:** 2026-12-29

**Bezug:** REQ-TKT-003, REQ-ACL-003, REQ-ACL-004; DEC-205, DEC-206. **Abhängigkeiten:** keine; das Paket „Beziehungen zwischen Tickets“ läuft parallel; die Migrationsnummern sind abgestimmt (diese Aufgabe nimmt V0075, die parallele Aufgabe die nächste). **Arbeitsstand:** Branch claude/project-thread-1ny51l. Der schnelle Ablauf gilt nicht (neues fachliches Verhalten, Migration, Vertrag, Rechte).

**Entscheidung zur offenen Frage aus DEC-205:** Ein Kommentar ist eine interne Notiz und nie kundensichtbar. Die kundenlesbare Kommunikation bleibt die Mailantwort und der Beitrag des Portalgesprächs; sie tragen die Prüfung vor dem Versand, die Bindung an die Kundenorganisation (TASK-079) und die Zielgruppen der Anhänge und werden nicht ein zweites Mal als Kommentar abgebildet. Die Beiträge des Portalgesprächs sind also keine Kommentare. Die Ticketseite zeigt beides getrennt und klar gekennzeichnet.

**Umfang:**
1. Das Modul `comments` mit Notizen an Tickets: Klartext mit Zeilenumbrüchen von 1 bis 20.000 Zeichen, mit Autorin oder Autor, Zeit und Version.
2. Das Ticketfeld `comments` im Feldrechtemodell (Lesen und Schreiben getrennt) und die Projektaktion `ticket.comment` zum Schreiben. Portalkonten erhalten beides nie; die feste Feldliste der Portalregeln bleibt unverändert.
3. Ändern und Zurückziehen nur durch die Autorin oder den Autor, mit If-Match auf die Version. Frühere Fassungen bleiben erhalten und sind für Leser des Felds sichtbar; ein Löschen gibt es nicht.
4. Einträge in der Tickethistorie („Notiz hinzugefügt“, „geändert“, „zurückgezogen“) nur mit Art und Kennung, nie mit Text, sichtbar mit der Leseregel des Felds `comments`; die Version des Tickets bleibt.
5. Der Abschnitt „Interne Notizen“ auf der Ticketseite mit dem Hinweis „Nur intern, Kunden sehen das nicht“ vor dem Speichern, getrennt vom Abschnitt der Kundenkommunikation.
6. Migration V0075, Vertrag mit erzeugten Typen, README und Dokumentation (PERMISSIONS, DEMO, FUNCTION_INVENTORY), zwei Beispielnotizen in den Demodaten.

**Nicht Teil:** Kundensichtbare Kommentare, Dateien an einer Notiz (Anhänge bleiben am Ticket mit ihrer Zielgruppe), Erwähnungen von Personen, Benachrichtigungen (eigenes Paket danach), Suche in Notizen, Notizen als Quelle der KI Funktionen (die Antwortentwürfe an Kunden dürfen sie nicht kennen), Formatierung über Klartext hinaus, Löschen.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Vor dem Speichern ist erkennbar, dass die Notiz nur intern ist; eine Notiz erscheint auf keinem Weg für ein Portalkonto (Portalendpunkte, Ticketantwort, Zeitleiste, Verlauf, Suche, KI Quellen), nachgewiesen je Weg. Einen Export von Notizen gibt es nicht.
2. Schreiben verlangt `ticket.comment` und die Schreibregel des Felds; ein Leseverbot des Felds verbirgt Notizen, Fassungen und Historieneinträge zugleich; fehlendes Recht antwortet wie ein unbekanntes Ticket.
3. Ändern und Zurückziehen nur durch die Autorin oder den Autor; ein zweiter gleichzeitiger Versuch auf dieselbe Version endet mit 412; Rechte, Sitzung und Konto werden am Commit erneut geprüft; ein gehaltenes Schloss antwortet 503 `comments.busy`.
4. Die Historie enthält nie den Text; die Ticketversion ändert sich nicht. Ein eigenes Prüfprotokoll gibt es nicht: die Fassungen mit Person und Zeit sind der Nachweis.
5. Leere, zu lange und ungültige Texte antworten 400 mit benannten Gründen; ein Ticket eines anderen Projekts oder Unternehmens ist nicht erreichbar.
6. Das Konto der Autorin oder des Autors kann deaktiviert werden; die Notizen bleiben mit ihrem Namen lesbar.
7. Gezielte Backend und Browser Tests; die übrigen Läufe übernimmt CI.

**Ergebnis (Übergabe):** Umgesetzt wie im Umfang beschrieben, Migration V0075 (`ticket_comment`, `ticket_comment_revision`), Vertrag `contracts/comments.openapi.yaml` mit `CommentContractTest` und erzeugten Typen, Oberfläche als Reiter „Interne Notizen“ der Ticketseite (Hinweis zur Zielgruppe vor dem Speichern, Ändern, Zurückziehen nach Rückfrage, Fassungen, Einträge ohne Text in der Historie), Rechtekatalog (`ticket.comment`, Feld `comments`), Stand in des Browsertests, Demodaten (Rechte der drei Gruppen, zwei Beispielnotizen an HELP-1, Prüfungen in `verify`) und README. Die Beiträge des Portalgesprächs und die Mailantworten sind keine Notizen (siehe Entscheidung oben).

**Nachweise (gelaufen):** `CommentApiTest` (11 Fälle: Lebenslauf mit Versionen und Fassungen, nur die Autorin oder der Autor, Rechtematrix mit Leseverbot und Schreibverbot, Texte, Entzug, gleichzeitige Änderung, deaktiviertes Konto, Verlust der Schreibregel, gehaltene Schlösser für Hinzufügen, Ändern und Zurückziehen, Katalog, Suche), `CommentRequestsTest`, `CommentServicePortalGateTest`, `CommentContractTest`, `PortalAccountsApiTest#theInternalEndpointsStayClosed` (ein Portalkonto, auch mit ausdrücklich gegebenen Rechten, erreicht auf keiner Route eine Notiz und sieht keinen Text in Ticket, Gespräch oder Liste), `ModuleStructureTest` (kein Modul hängt von `comments` ab, daher keine Notiz in Suche, KI Quellen, Helpdesk oder Portal), `ApplicationLifecycleTest`, `DatabaseFoundationTest`, `MigrationConventionTest`, `PermissionsApiTest`, `PermissionsContractTest`; Frontend: Typprüfung, Einheitstests (187), Build, `comments.test.mjs` (9 Fälle) und die berührten Browserdateien (ticket-page, app, attachments, portal, helpdesk, accounts); `demo.py seed` und `verify` gegen die gepackte Anwendung mit PostgreSQL 16 (alle Prüfungen zu Notizen grün). Vier Gegenproben liefen rot (Autorenprüfung entfernt, Leseregel des Felds entfernt, Historienfilter entfernt, Text eines zurückgezogenen Eintrags in der Liste); die fünfte, das Portalgatter des Dienstes entfernt, überlebte alle API Tests, weil die Rechteprüfung des Kerns ein Portalkonto an dieser Stelle ohnehin abweist. Dafür gibt es jetzt `CommentServicePortalGateTest` mit einem Port, der alles erlaubt; mit entferntem Gatter ist er rot. Nicht gelaufen: die gesamten Backend und Browser Suiten, Mutationswerkzeug, Docker Image, CI übernimmt sie.

**Grenzen:** Keine kundensichtbaren Kommentare, keine Dateien an Notizen, keine Erwähnungen, keine Benachrichtigungen, keine Suche in Notizen, keine Notizen als KI Quelle, kein Löschen. Ein zurückgezogener Text bleibt in den Fassungen für Leser des Felds lesbar (gewollt, Nachvollziehbarkeit). Die Reihenfolge der Reiter der Ticketseite hat sich geändert (Notizen vor Anhängen); der Browsertest der Pfeiltasten ist angepasst. Bei gleichzeitigem Merge mit dem Paket „Beziehungen“ kollidieren Migrationsliste und Zählung in `lifecycle-check.sh`, `DatabaseFoundationTest`, `ApplicationLifecycleTest`, `ModuleStructureTest` sowie TODO, DECISIONS, AGENTS und CLAUDE; wer später mergt, löst sie auf.

**Nächster Schritt:** Prüfung und Abnahme durch Holger; auf Wunsch zuvor eine getrennte Claude oder Codex Prüfung.

## TASK-194 Mail Benachrichtigungen Stufe 1

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261229-notify-01 · **Aktualisiert:** 2026-12-29

**Bezug:** REQ-TKT-005, REQ-HD-005, REQ-ACL-003, REQ-ACL-004; DEC-205, DEC-208. **Abhängigkeiten:** TASK-192 ist auf main (PR #471); TASK-193 ist mit V0076 auf main (PR #474); diese Aufgabe nimmt V0077 und V0078. **Arbeitsstand:** Branch claude/project-thread-ro84n4. Der schnelle Ablauf gilt nicht (neues fachliches Verhalten, Migration, Vertrag, Rechte, Mail).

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

**Übergabe:** Das Ergebnis liegt im Ergebnis PR dieser Aufgabe vor: Modul `notifications` mit Migration V0078 (Einstellungen, Warteschlange, Protokoll), Migration V0077 (Mailadresse am Konto mit `PUT /accounts/{id}/email`), Vertrag `contracts/notifications.openapi.yaml` und Erweiterung des Identitätsvertrags, Unternehmensrecht `notifications.manage`, die Ereignisse `TicketAssigned`, `CustomerAnswered` mit `entryId` und `EscalationReached`, der Versand als Auftrag `notifications.send` über den SMTP Zugang eines Helpdesk Postfachs mit den Zuständen wartend, gesendet, übersprungen, fehlgeschlagen und unklar, die Überwachung `notifications.watch`, die Prüfung der Rechte der Person beim Senden (`Permissions.inspectAccount`), die Seite „Benachrichtigungen“, die Mailadresse in der Kontenliste und synthetische Adressen der Demokonten, README, PERMISSIONS und DEMO. Eigene Gegenprüfung: docs/REVIEW_TASK-194_SELF.md mit gedeckten Varianten je Ereignisart und benannten Grenzen. Zwei Abweichungen vom Entwurf brauchen Holgers Urteil: keine Aktion „klären“ oder „erneut senden“ für unklare Zeilen (sie bleiben sichtbar und werden nie von selbst wiederholt) und kein Beispielabsender in den Demodaten (das Vorführimage hat keinen SMTP Server). Ausgeführt wurden nur gezielte Tests (Backend: NotificationApiTest 17, Vertrags und Strukturtests, Identitäts, Rechte, SLA, Ticket, Helpdesk und Portaltests der berührten Stellen; Frontend: tsc, 187 Unit Tests, Build, Browsertests notifications, accounts, navigation, jobs; Python: test_demo_tool); Gesamtläufe, Lifecycle Prüfung und Mutationen laufen in CI und bei Codex.

**Nächster Schritt:** Holger wartet auf grüne CI, setzt den Ergebnis PR auf bereit und führt ihn zusammen; danach unabhängige Prüfung und Abnahme.

## TASK-196 Befunde der Prüfungen der Mail Benachrichtigungen beheben

**Status:** IN ARBEIT · **Verantwortlich:** claude-20261229-notifyfix-01 · **Aktualisiert:** 2026-12-29

**Bezug:** TASK-194; REQ-TKT-005, REQ-HD-005, REQ-ACL-003, REQ-ACL-004; DEC-208, DEC-209. **Abhängigkeiten:** Ergebnis von TASK-194 ist auf main (PR #477). **Arbeitsstand:** Branch claude/project-thread-ro84n4. Der schnelle Ablauf gilt nicht (Verhalten, Migration, Vertrag, Rechte, Mail).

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

**Nächster Schritt:** Nach dem Merge der Reservierung setzt die Sitzung claude-20261229-notifyfix-01 um. Danach Abnahme von TASK-194 und TASK-196 zusammen.

## TASK-197 Portalbeiträge ohne Zuständigkeit in „Neue Kundenantworten“ zeigen

**Status:** BLOCKIERT · **Verantwortlich:** — · **Aktualisiert:** 2026-12-29

**Bezug:** TASK-067, TASK-076, TASK-194; REQ-HD-005. **Abhängigkeiten:** TASK-196 auf main. **Arbeitsstand:** noch nicht begonnen.

**Anlass:** Ein Beitrag im Portalgespräch an einem Ticket ohne zuständige Person erzeugt keine Mail und steht nicht in „Neue Kundenantworten“, weil die Liste nur Mails liest. Der Entwurf von TASK-194 hatte das Gegenteil angenommen (Codex F9 in [REVIEW_TASK-194_PR-477.md](docs/REVIEW_TASK-194_PR-477.md)).

**Umfang:** Vorschlag. Die Liste und der Hinweis am Ticket zeigen auch neue Portalbeiträge mit denselben Rechten, mit denen die Anwendung den Beitrag zeigt, und dem Vermerk „gesehen“ wie bei Mails.

**Abnahmekriterien:** Vorschlag, bei der Reservierung zu verfeinern:
1. Ein Portalbeitrag an einem Ticket ohne Zuständigkeit erscheint in der Liste, bis eine berechtigte Person ihn als gesehen vermerkt.
2. Ohne das Recht, den Beitrag zu lesen, erscheint er nicht.

**Nächster Schritt:** Die Koordination hat Holgers „Ja“ vom 29. Dezember 2026 so gelesen, dass diese Aufgabe mit vorgemerkt wird; Holger kann widersprechen. Nach TASK-196 reservieren.

## TASK-151 Laufzeit der Suchprojektion bei langen Folgen großer Sigma begrenzen

**Status:** BLOCKIERT · **Verantwortlich:** unbesetzt · **Aktualisiert:** 2026-12-03

**Bezug:** REQ-SRCH-001, REQ-PERF-001; DEC-069, DEC-132; Hinweis H1 der Codex Prüfung von TASK-149 (docs/REVIEW_TASK-149_PR-382.md); S7 der eigenen Prüfung von TASK-149 (docs/REVIEW_TASK-149_SELF.md). **Abhängigkeiten:** ein Auftrag von Holger. **Arbeitsstand:** Mit TASK-150 (Regel 7) als Folgeaufgabe eingetragen, ohne Besitzer und blockiert bis zu einem Auftrag. Beleg der Laufzeit aus TASK-149: Das Speichern eines Wikientwurfs mit etwa 524.000 großen griechischen Sigma (Σ) hielt die Suchprojektion über elf Minuten an, weil `SearchText.terms` (`Nfkc.of(text).toLowerCase(Locale.ROOT)`) für die kontextabhängige Kleinschreibung des Schluss Sigma quadratische Zeit braucht. Die Tests von TASK-149 und TASK-150 benutzen deshalb „é“ als Füllzeichen.

**Umfang:** Die Wörter der Suchprojektion (`SearchText.terms`, `SearchText.indexTerms`) mit begrenzter Laufzeit für jede Eingabe, die eine Route annimmt (Ticket, Projekt, Tag, Wikiseite, Anforderung), ohne die gefundenen Wörter zu ändern; Laufzeitbeleg und Tests. Nicht Teil: eine neue Suchsprache, eine Migration oder ein Neuaufbau des Index, außer der Beleg verlangt ihn.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Ein Laufzeitbeleg vor und nach der Änderung für lange Folgen von Σ, für gemischte Folgen mit Wortgrenzen und für die größte zulässige Wikifassung, mit gemessener Dauer auf demselben Rechner.
2. Ein Test des normalen Schreibwegs: das Speichern eines Wikientwurfs und einer Anforderung mit einer langen Folge von Σ endet in begrenzter Zeit, und die Suche findet die Wörter wie zuvor (Schluss Sigma, Großbuchstaben, zusammengesetzte Zeichen).
3. Die Marken der Fundstellen (TASK-106 bis TASK-109) bleiben unverändert und linear.

**Nächster Schritt:** Holger entscheidet, ob und wann die Aufgabe beauftragt wird.

## TASK-128 KI Prüfsatz, Demo, Lauf gegen echte Anbieter und Betriebsdokumentation (A16 Teil 4)

**Status:** BLOCKIERT · **Verantwortlich:** claude-20261117-ai-01 · **Aktualisiert:** 2026-11-17

**Bezug:** REQ-AI-007, REQ-AI-008, REQ-AI-009, REQ-PERF-004; DEC-034, DEC-035; OPEN-003, OPEN-019; ACC-010; docs/AI_USE_CASES.md (Prüffälle und Qualitätsnachweis), docs/DEMO.md, README.md. **Abhängigkeiten:** TASK-127 auf main; TASK-031. **Arbeitsstand:** Mit TASK-125 von Holger am 17. November 2026 beauftragt und mit den Vorschlägen bestätigt; blockiert, bis das Ergebnis von TASK-127 auf main ist. Geplanter Branch claude/project-thread-av1na6, Entscheidung DEC-159.

**Umfang:** Synthetischer Prüfsatz mit Auswertung, Lauf gegen ein lokales Ollama im Container, Demodaten und Compose Profil `ki` im Vorführimage, Betriebsdokumentation und Fortschreibung von OPEN-003 und OPEN-019. Nicht Teil: dauerhafte Zugangsdaten im Repository, Modell im Anwendungsimage.

**Fachliche Regeln** (von Holger am 17. November 2026 bestätigt):
1. Automatische Tests laufen gegen nachgebaute Anbieterserver ohne Abrufe ins Internet und ohne Kosten mit den Prüffällen A01 bis A16. Dazu ein synthetischer Prüfsatz mit zehn Fällen je Funktion und Sprache, den ein eigener Lauf gegen ein eingetragenes Modell ausführt und auswertet; Zielwert 80 Prozent brauchbar, alle Sicherheitsfälle bestanden.
2. Für die Abnahme läuft der Prüfsatz gegen ein lokales Ollama im Container ohne Kosten; gegen OpenAI oder Anthropic nur, wenn Holger einen Schlüssel einträgt.
3. Das Vorführimage bringt einen Ollama Zugang ohne Modell, die eingebauten Skills, die Zuordnungen und `ai.use` für die Demogruppen mit. Ein optionales Compose Profil `ki` startet Ollama mit einem kleinen Modell (einige GB Download beim ersten Start).
4. README und docs/AI_USE_CASES.md beschreiben Einrichtung, Datenwege, Grenzen und Speicherung; OPEN-003 und OPEN-019 werden mit dem Ergebnis als entschieden geführt.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Der Prüfsatz läuft gegen Ollama im Container mit Auswertung; alle Sicherheitsfälle bestehen (ACC-010).
2. Das Vorführimage startet mit den Demodaten; mit dem Profil `ki` funktionieren die vier Funktionen ohne Internetanbieter.
3. Dokumentation liegt vor; OPEN-003 und OPEN-019 sind fortgeschrieben.

**Nächster Schritt:** Nach dem Ergebnis von TASK-127 auf main die Blockade aufheben und umsetzen.
