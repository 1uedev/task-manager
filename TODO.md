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
| Durch eine KI reserviert (IN ARBEIT) | 0 | Für andere Sitzungen gesperrt; eingetragene Sitzung bearbeitet die Aufgabe. |
| Blockiert (BLOCKIERT) | 2 | Nicht beginnen; Freigabe oder Voraussetzung fehlt. Ein vorhandener Besitzer bleibt zuständig. |
| Zur Prüfung bereit (BEREIT ZUR PRÜFUNG) | 2 | Ergebnis liegt vor; keine freie Entwicklungsaufgabe und noch nicht abgenommen. |

Eine Reservierung gilt nach dem Merge des Claim-PRs. Sie ist eine koordinierte Zuständigkeit, keine technische Dateisperre und kein Nachweis, dass eine KI gerade läuft. Sie verfällt nicht automatisch. [Verfahren](docs/AI_WORKFLOW.md).

### Frei und bearbeitbar – OFFEN

Derzeit keine Aufgaben in dieser Kategorie.

### Durch eine KI reserviert – IN ARBEIT

Derzeit keine Aufgaben in dieser Kategorie.

### Blockiert – BLOCKIERT

| Aufgabe | Titel | Zuständige Sitzung | Aktualisiert |
|---|---|---|---|
| [TASK-128](#task-128-ki-prüfsatz-demo-lauf-gegen-echte-anbieter-und-betriebsdokumentation-a16-teil-4) | KI Prüfsatz, Demo, Lauf gegen echte Anbieter und Betriebsdokumentation (A16 Teil 4) | claude-20261117-ai-01 | 2026-11-17 |
| [TASK-151](#task-151-laufzeit-der-suchprojektion-bei-langen-folgen-großer-sigma-begrenzen) | Laufzeit der Suchprojektion bei langen Folgen großer Sigma begrenzen | — | 2026-12-03 |

### Zur Prüfung bereit – BEREIT ZUR PRÜFUNG

| Aufgabe | Titel | Zuständige Sitzung | Aktualisiert |
|---|---|---|---|
| [TASK-192](#task-192-kommentare-und-interne-notizen-an-tickets) | Kommentare und interne Notizen an Tickets | claude-20261228-comments-01 | 2026-12-29 |
| [TASK-193](#task-193-beziehungen-zwischen-tickets-und-verknüpfung-mit-wikiseiten) | Beziehungen zwischen Tickets und Verknüpfung mit Wikiseiten | claude-20261228-relations-01 | 2026-12-29 |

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

## TASK-193 Beziehungen zwischen Tickets und Verknüpfung mit Wikiseiten

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261228-relations-01 · **Aktualisiert:** 2026-12-29

**Bezug:** REQ-TKT-002, REQ-ACL-004; DEC-205, DEC-207. **Abhängigkeiten:** keine; TASK-097 und TASK-112 sind die Vorbilder für Feld, Historie und Rechte, die gleichzeitige Aufgabe „Kommentare an Tickets“ (DEC-205) läuft parallel und teilt sich nur TODO.md, AGENTS.md, CLAUDE.md und die Nummer der Migration. **Arbeitsstand:** Branch claude/project-thread-o3bome. Der schnelle Ablauf gilt nicht (neues fachliches Verhalten, Migration, Vertrag).

**Umfang:**
1. Beziehungen zwischen Tickets der Arten „verwandt mit“ (gegenseitig), „blockiert“ mit der Gegenseite „blockiert durch“ und „Duplikat von“ mit der Gegenseite „hat Duplikate“, beidseitig am Ticket sichtbar und von beiden Seiten lösbar. Ein Ticket kann mit Tickets anderer Projekte desselben Unternehmens verbunden werden, jede Kombination aus Paar und Art einmal, höchstens 50 Beziehungen je Ticket.
2. Die Verknüpfung eines Tickets mit Wikiseiten desselben Projekts; die Wikiseite zeigt die lesbaren verknüpften Tickets in einem Abschnitt „Tickets“.
3. Das Ticketfeld `relations` mit eigenen Feldrechten (Ressourcentyp `ticket`), Einträge in der Historie beider Tickets ohne Änderung ihrer Version, Abschnitt „Beziehungen“ an der Ticketseite mit Suche und Verknüpfen, die Marke „blockiert“ an der Ticketseite und in der Ticketliste, solange ein lesbares blockierendes Ticket nicht erledigt ist.
4. Der Dienst `Relations` in einem Modul `relations` mit Migration, Vertrag `contracts/relations.openapi.yaml`, Oberfläche und Demodaten.

**Nicht Teil:** Unteraufgaben und Hierarchien (Abweichung, DEC-205), Beziehungen zu Anforderungen, Zeitbuchungen und Git Objekten (bestehen bereits), Beziehungen zwischen Wikiseiten, Suche und Filter nach Beziehungen, Massenänderung, Sperren von Statusübergängen durch „blockiert“, automatisches Schließen von Duplikaten, Benachrichtigungen, Beziehungen im Kundenportal.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. DEV-1 blockiert DEV-2: DEV-2 zeigt „blockiert durch DEV-1“, DEV-1 zeigt „blockiert DEV-2“; beide Historien zeigen den Eintrag, die Versionen beider Tickets bleiben unverändert; Lösen ist von beiden Seiten möglich.
2. Verknüpfen und Lösen verlangen `ticket.edit` am bearbeiteten Ticket, die Schreibregel des Feldes `relations` und `ticket.read` am Gegenstück; eine Wikiseite verlangt `wiki.read`. Ein nicht lesbares Gegenstück wird weder gezeigt noch gezählt und beim Verknüpfen wie ein unbekanntes behandelt; eine nicht lesbare Wikiseite erscheint nur als „Seite nicht verfügbar“ ohne Titel.
3. Zyklen werden abgelehnt: „blockiert“ bildet auch über Ketten (A blockiert B, B blockiert C, C blockiert A) und über nicht lesbare Tickets hinweg keinen Kreis, ohne in der Antwort etwas über nicht lesbare Tickets zu verraten; ein Ticket ist höchstens von einem anderen das Duplikat, nie von sich selbst und nie im Kreis.
4. Das Verhalten bei Archivierung ist festgelegt: Beziehungen bleiben bestehen; eine archivierte Wikiseite erscheint mit Marke „archiviert“ für Personen mit `wiki.read`.
5. Gleichzeitige Änderungen derselben Tickets sperren in fester Reihenfolge und antworten bei einem Sperrfehler wiederholbar (503) statt 500; Migration, Vertrag gegen Routen, Backend Tests, Browsertests an Ticketseite, Liste und Wikiseite, Demodaten.

**Übergabe:** Das Ergebnis liegt im Ergebnis PR dieser Aufgabe vor: Modul `relations` mit Migration V0076, Vertrag `contracts/relations.openapi.yaml`, Ticketfeld `relations` mit Feldrechten, Historie in beiden Tickets ohne Versionsänderung, Zählung `blocked` in der Ticketliste, Abschnitt „Beziehungen“ an der Ticketseite, Abschnitt „Tickets“ an der Wikiseite, Demodaten (HELP-1 blockiert HELP-2, verwandt mit HELP-3, Wikiseite verknüpft), README und DEMO. Eigene Gegenprüfung: docs/REVIEW_TASK-193_SELF.md mit gedeckten Varianten und benannten Grenzen. Ausgeführt wurden nur gezielte Tests (Backend: RelationsApiTest 10, Vertrags und Strukturtests, TicketsApiTest; Frontend: tsc, 187 Unit Tests, Browsertests relations, ticket-list, ticket-page, wiki, requirementLinks); Gesamtläufe, Lifecycle Prüfung und Mutationen laufen in CI und bei Codex.

**Nächster Schritt:** Holger wartet auf grüne CI, setzt den Ergebnis PR auf bereit und führt ihn zusammen; danach unabhängige Prüfung und Abnahme.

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
