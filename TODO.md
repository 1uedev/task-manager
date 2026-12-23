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
| Zur Prüfung bereit (BEREIT ZUR PRÜFUNG) | 3 | Ergebnis liegt vor; keine freie Entwicklungsaufgabe und noch nicht abgenommen. |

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
| [TASK-170](#task-170-gleichzeitige-anmeldung-eines-kontos-wiederholbare-antwort-statt-500) | Gleichzeitige Anmeldung eines Kontos: wiederholbare Antwort statt 500 | claude-20261222-loginlock-01 | 2026-12-22 |
| [TASK-172](#task-172-befunde-der-prüfungen-von-task-170-beheben) | Befunde der Prüfungen von TASK-170 beheben | claude-20261223-busyfix-01 | 2026-12-23 |
| [TASK-173](#task-173-befunde-der-codex-prüfung-von-task-172-beheben) | Befunde der Codex Prüfung von TASK-172 beheben | claude-20261223-busyfix-02 | 2026-12-23 |

Abhängigkeiten, Arbeitsstand und nächster Schritt stehen im verlinkten Aufgabeneintrag. Abgenommene Ergebnisse stehen in [DONE.md](DONE.md).
<!-- TASK-BOARD:END -->

## Neue Aufgaben und Übergaben

Neue Aufgaben verwenden die nächste freie TASK-ID. Pflichtangaben sind Status, verantwortliche Sitzung oder unbesetzt, Aktualisierungsdatum, REQ-Bezug, Abhängigkeiten, Arbeitsstand oder Branch, Umfang, Abnahmekriterien und nächster Schritt. Bei Blockaden Ursache und benötigte Entscheidung ergänzen. Statusänderungen dürfen keine ausgeführten Prüfungen oder Freigaben erfinden.

## Vorgemerkte Entwicklung nach gesonderter Beauftragung

Die folgenden Aufgaben wurden in TASK-020 vorgemerkt. DEC-054 beauftragte TASK-021 als isolierten Nachweis, DEC-055 die Backendgrundlage aus TASK-022, DEC-056 die React-Grundfläche aus TASK-023 und DEC-057 das Berechtigungsmodul aus TASK-025; die weiteren Implementierungsaufgaben bleiben Vorschläge, keine laufenden Aufträge. **BLOCKIERT** bedeutet: Implementierung noch nicht beauftragt und jeweils genannte Entscheidungen/Abhängigkeiten noch nicht erfüllt. TASK-024 ist inzwischen durch Claim-PR #73 für claude-20261018-identity-01 reserviert; TASK-026 bis TASK-031 haben weiterhin keinen Besitzer oder Arbeitsbranch. Nach ausdrücklicher Freigabe hebt die Koordination den passenden Blocker auf; dann gilt die normale Claim-PR-Regel. Umfang, Detailverträge und Folgeabhängigkeiten sind vor der Reservierung gegen die tatsächliche Entscheidung zu prüfen. Ein Merge allein ersetzt keine Abnahme.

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

## TASK-170 Gleichzeitige Anmeldung eines Kontos: wiederholbare Antwort statt 500

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261222-loginlock-01 · **Aktualisiert:** 2026-12-22

**Bezug:** REQ-AUTH-001, REQ-OPS-004; DEC-200, DEC-058, DEC-064; Befund aus den Läufen von TASK-168 (docs/REVIEW_TASK-168_SELF.md, docs/RELEASE_V1.md, Abschnitt „Hinweise ohne Auftrag“). **Abhängigkeiten:** TASK-168 und TASK-169 auf main (PR #433). **Arbeitsstand:** Holger bestätigt am 22. Dezember 2026 „ja“ zur Anlage einer Aufgabe für den Befund. Branch claude/project-thread-wawjf8, Entscheidung DEC-200. Der schnelle Ablauf gilt nicht (Anmeldung und Sitzungen, Vertrag).

**Befund:** `SessionService.startSession` sperrt die Kontozeile mit `select ... for update` (`AccountRepository.findByIdForUpdate`). Wartet eine zweite Anmeldung desselben Kontos länger als die Sperrfrist der Datenbank (`lock_timeout` 5 s), endet sie mit `PSQLException` (SQLSTATE 55P03) und wird vom allgemeinen Handler als 500 `server.internal_error` beantwortet, statt wiederholbar mit 503 und `Retry-After` wie in den anderen Modulen. Sichtbar wurde es im Browserauftrag mit acht gleichzeitigen Anmeldungen derselben Verwaltung (drei von fünf Läufen), betroffen sind auch Mail Poller und Eskalationsprobe der Messung.

**Umfang:**
1. Roter Test zuerst: eine Anmeldung, die auf eine gehaltene Sperre der Kontozeile länger wartet als die Sperrfrist, endet auf `main` mit 500 (Lauf mit der Sperre aus einer zweiten Verbindung); dazu der Test mit mehreren gleichzeitigen Anmeldungen desselben Kontos.
2. Ganze Klasse: jeder HTTP Weg des Identitätsmoduls, der Kontozeilen, die Einstellungszeile der Sitzungsdauer oder die Verwaltungssperre nimmt, beantwortet einen wiederholbaren Datenbankfehler (55P03, 40P01, 40001, `PessimisticLockingFailureException`, an jeder Stelle der Ursachenkette) mit 503 `auth.busy` und `Retry-After`: Anmeldung mit lokalem Konto, Anmeldung über das Verzeichnis (auch der zweite Versuch nach `DuplicateKeyException`), Passwortänderung, Konten (anlegen, umbenennen, deaktivieren, wieder aktivieren, auf lokal umstellen, Passwort zurücksetzen, Wartezeit aufheben), Sitzungsdauer, LDAP Einstellungen und Verzeichnisliste. Der Weg der Anmeldung zählt einen solchen Fehler weder als Fehlversuch noch verbraucht er ein Einmalpasswort; die Transaktion macht keine halbe Sitzung.
3. Vertrag `contracts/identity.openapi.yaml` (503 `auth.busy` mit `Retry-After`), erzeugte Typen, Meldung auf Anmeldeseite und Passwortänderung, Testersatz der Oberfläche, README und Zuordnung der 503 Codes.
4. Eigene Gegenprüfung: alle Reihenfolgen (Sperre vor der Anmeldung, während des Einfügens, beim zweiten Versuch des Verzeichnisses, Wiederholung nach dem 503 gelingt), alle Wege der Klasse aufgezählt mit Nachweis je Weg.

**Nicht Teil:** Migration, Änderung der Sperrfrist oder der Sperrreihenfolge der Rechte, andere Module (haben ihre eigene Abbildung), neues Verhalten der Anmeldung, serverseitige Wiederholung.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Eine Anmeldung, die eine Sperre nicht rechtzeitig bekommt, endet nie mit 500, sondern mit 503 `auth.busy` und `Retry-After`; die Wiederholung gelingt, sobald die Sperre frei ist.
2. Jeder Weg der Klasse nach Umfang 2 hat einen Test, der vor der Behebung rot war.
3. Ein verlorener Fehlversuch, ein verbrauchtes Einmalpasswort oder eine halbe Sitzung entstehen durch den 503 nie.
4. Vertrag, Oberfläche und README stimmen mit dem Verhalten überein; gezielte Tests laufen, die übrigen Prüfungen übernimmt die CI.

**Ergebnis (zur Prüfung):** `identity.web.BusyResponses` beantwortet 55P03, 40P01 und 40001 (auch als `PessimisticLockingFailureException`, an jeder Stelle der Ursachenkette) an jeder Route des Identitätsmoduls mit 503 `auth.busy` und `Retry-After: 1`. Das Löschen des Fehlversuchszählers nach einer gelungenen Anmeldung ist nicht mehr fatal (`SessionService.forgetFailures`). `IdentityBusyApiTest` (14 Fälle mit gehaltenen Zeilen, auf main alle rot mit 500), ein Fall in `LdapLoginTest`, `BusyResponsesTest` und ein Browsertest; Vertrag mit 503 `Busy` an 18 Operationen, erzeugte Typen, Meldung `login.error.busy`, Testersatz und README. Gegenprüfung mit Weg für Weg Nachweis, Mutationen und Grenzen: docs/REVIEW_TASK-170_SELF.md. Keine Migration. Gezielt gelaufen: die genannten Klassen sowie `IdentityApiTest`, `IdentityContractTest`, `IdentityHardeningTest` und `AdministrationRightsWiringTest`; den Rest übernimmt die CI.

**Nächster Schritt:** Prüfung und Abnahme durch Holger; getrennte Prüfung auf Wunsch.

## TASK-172 Befunde der Prüfungen von TASK-170 beheben

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261223-busyfix-01 · **Aktualisiert:** 2026-12-23

**Bezug:** REQ-AUTH-001, REQ-OPS-004; DEC-201, DEC-200; docs/REVIEW_TASK-170_CODEX_PR-436.md (Codex, F1 bis F4, H1 bis H4) und docs/REVIEW_TASK-170_PR-436.md (Claude, F1, F2, H1 bis H4, PR #437). **Abhängigkeiten:** TASK-170 auf main (PR #436). **Arbeitsstand:** Beide Berichte lauten „nachbessern“. Holger bestätigt am 23. Dezember 2026 mit „ja“ den Vorschlag, alle Befunde und Hinweise beider Berichte als eine Aufgabe zu beheben. Branch claude/project-thread-wawjf8, Entscheidung DEC-201. Der schnelle Ablauf gilt nicht (Anmeldung und Sitzungen, Vertrag).

**Befund (Kurzfassung):** Die Behebung der Hauptklasse trägt, aber: (F1, beide Berichte) Beim Ersetzen einer Sitzung wird die neue Sitzung samt verbrauchtem Einmalpasswort festgeschrieben, bevor die alte Sitzung beendet wird; wartet deren Zeile zu lange, antwortet der Server 503, die Person erhält kein Cookie und die Wiederholung scheitert mit 401 `auth.one_time_password_used`. (Codex F2, Claude F2 und H1, H3) `GET /session` und `DELETE /session` nehmen Sperren und können `auth.busy` liefern, sind in der Eigenprüfung aber als sperrfrei geführt, im Vertrag fehlt der 503 bei `GET /session`, und für mehrere Wege (Audit Liste, Sitzungsdauer lesen, LDAP Einstellungen lesen und prüfen, zweiter LDAP Versuch, Warten beim Einfügen der ersten Verzeichnisanmeldung) gibt es keinen HTTP Nachweis. (Codex F3) `forgetFailures` fängt nur `DataAccessException`; ein Transaktionsfehler der eigenen Zählertransaktion kann nach dem Commit die gelungene Anmeldung noch kippen. (Codex F4, Claude H2) Vertrag, README und Meldung der Oberfläche versprechen mehr als der Ablauf, die Meldung nennt auf der Seite der Passwortänderung die Anmeldung, der Testersatz hat weder `Retry-After` noch einen Fall beim Passwortwechsel.

**Umfang:**
1. Rote Tests zuerst, jeweils auf main rot: F1 (Wechsel von Konto A auf neu angelegtes Konto B mit Einmalpasswort, alte Sitzungszeile gehalten: 503, danach Sitzungszahl, `one_time_used_at`, kein Cookie, unveränderte Wiederholung gelingt), F2 (je ein HTTP Fall für `GET /session`, `DELETE /session`, `GET /accounts/audit`, `GET` und `PUT /settings/session-duration`, `GET /settings/ldap`, `POST /settings/ldap/test`; der zweite Versuch der ersten Verzeichnisanmeldung mit erzwungener `DuplicateKeyException` und gehaltener Kontozeile; Warten beim Einfügen der ersten Verzeichnisanmeldung mit Rollback aller schon begonnenen Schreibvorgänge), F3 (Transaktionsfehler beim Öffnen und beim Festschreiben der Zählertransaktion, bei Anmeldung, Verzeichnisanmeldung und Passwortwechsel).
2. F1 ganz schließen: Das Beenden der vorherigen Sitzung gehört in die Transaktion der Anmeldung (Anlage, Verbrauch des Einmalpassworts und Beenden der alten Sitzung gemeinsam, Sperrfolge wie die der Rechteprüfung geprüft, Gegenlauf mit einer Verwaltungsabfrage derselben Person), für lokale Anmeldung, Verzeichnisanmeldung und Passwortänderung; die genannte Grenze der unbenutzt ablaufenden Sitzung entfällt samt Vertragssatz und README.
3. F3: Transaktionsfehler der nachgelagerten Zählerbereinigung (`TransactionException`) werden wie `DataAccessException` behandelt und lassen die gelungene Anmeldung und den Passwortwechsel bei 200; Test für den 200 Pfad.
4. F2 und F4: Vertrag und erzeugte Typen (503 bei `GET /session`, Text der gemeinsamen Antwort `Busy` mit den betroffenen Rechte- und Sitzungszeilen, `Retry-After` bei `auth.directory_unavailable` geprüft und beschrieben), README und die Wegetabelle der Eigenprüfung (`GET /session` und `DELETE /session` nicht mehr als sperrfrei, Audit Liste, LDAP lesen und prüfen), Meldung `login.error.busy` ohne das Wort „Anmeldung“ und ohne das Konto als alleinigen Grund auf beiden Seiten, Testersatz mit `Retry-After` und einem Fall beim Passwortwechsel, Browsertest für den Passwortwechsel.
5. Hinweise: der Filter `AuthenticationFilter` löst die Sitzung vor dem Dispatcher auf; ein wiederholbarer Datenbankfehler dort (zum Beispiel Tabellensperre bei Wartung) wird beantwortet wie im Advice (503 `auth.busy`) oder, wo das nicht sauber geht, als benannte Grenze mit Test beschrieben (Codex H1); Rollback der Zähler für Name und Quelle bei einem Fehler während der Zählung direkt geprüft (Codex H2); der Acht Anfragen Test belegt über `pg_stat_activity` oder `pg_locks`, dass alle Anfragen warten, und prüft in beiden Wellen Status, Code und Header (Codex H3); die Oberfläche beim Laden des Sitzungszustands mit 503 von `GET /session` geprüft und bei Bedarf geführt (Claude H4); die Rechteprüfung `JdbcPermissions` mit ihren 5 s bleibt unverändert.
6. Eigene Gegenprüfung mit Weg für Weg Tabelle (alle Wege, auch die der beiden Berichte, je mit Nachweis), getrennte Claude Prüfung vor dem Ergebnis PR.

**Nicht Teil:** Migration, Änderung der Sperrfrist oder der Sperrfolge der Rechteprüfung, andere Module, serverseitige Wiederholung, neues Anmeldeverhalten. Hinweis H4 des Codex Berichts (`retryable()` anderer Module wirft bei SQLSTATE `null` eine `NullPointerException`) ist nicht Teil dieser Aufgabe.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Eine Anmeldung, die eine Sperre nicht rechtzeitig bekommt, endet nie mit 500 und hinterlässt nie ein verbrauchtes Einmalpasswort, eine festgeschriebene unzugestellte Sitzung oder eine halb beendete alte Sitzung; die unveränderte Wiederholung gelingt, sobald die Sperre frei ist, auch beim Wechsel auf ein Konto mit Einmalpasswort.
2. Jeder HTTP Weg der Klasse nach TASK-170 und nach beiden Berichten hat einen Test, der auf main rot war; die Tabelle der Wege stimmt mit dem Code überein.
3. Die gelungene Anmeldung und der Passwortwechsel bleiben nach einem Fehler der Zählerbereinigung bei 200, auch bei einem Transaktionsfehler.
4. Vertrag, erzeugte Typen, README, Meldung und Testersatz stimmen mit dem Verhalten überein; gezielte Tests laufen, die übrigen Prüfungen übernimmt die CI.

**Ergebnis (zur Prüfung):** Das Beenden der Sitzung, mit der eine Anfrage kommt, liegt in der Transaktion der Anmeldung (lokal und Verzeichnis, nach Konto und vor dem Einfügen), wartet aber nie auf deren Zeile (`skip locked`, sonst Sperrkreis mit Aktionen der alten Sitzung, Befund F1 der getrennten Prüfung); eine gehaltene Zeile wird nach dem Commit einmal bestmöglich beendet und bleibt sonst bis zum Ablauf offen (benannte Grenze), ein Einmalpasswort wird nur mit einer ausgelieferten Sitzung verbraucht. `forgetFailures` fängt auch `TransactionException`. `AuthenticationFilter` beantwortet wiederholbare Fehler der Sitzungssuche mit 503 `auth.busy` und `Retry-After`. Vertrag (503 bei `GET /session`, Texte von Login, Abmelden und `Busy`), erzeugte Typen, README, Meldung `login.error.busy` (ohne „Anmeldung“ und ohne das Konto als alleinigen Grund), Testersatz mit `Retry-After` und Fällen für Passwortwechsel und Sitzungszustand sowie zwei Browsertests sind angeglichen. Rote Tests auf main: 6 (F1 lokal und Verzeichnis, F3 lokal und Verzeichnis, Filter, verschärfter Altfall); weitere Wege und die Fälle H3 der Prüfung sind Nachweise, die auf main schon grün waren und so benannt sind. Eigene Gegenprüfung mit Weg für Weg Tabelle und Berichtigung der Wegetabelle von TASK-170: docs/REVIEW_TASK-172_SELF.md. Keine Migration. Getrennte Claude Prüfung (docs/REVIEW_TASK-172_CLAUDE.md): F1 und H1 bis H3 behoben.

**Nächster Schritt:** Prüfung und Abnahme durch Holger (Codex oder getrennte Claude Prüfung nach Holgers Wahl).

## TASK-173 Befunde der Codex Prüfung von TASK-172 beheben

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261223-busyfix-02 · **Aktualisiert:** 2026-12-23

**Bezug:** REQ-AUTH-001, REQ-OPS-004; DEC-202, DEC-201; docs/REVIEW_TASK-172_PR-439.md (Codex, F1 bis F3, H1 bis H4). **Abhängigkeiten:** TASK-172 auf main (PR #439). **Arbeitsstand:** Der Bericht lautet „nachbessern“. Holger wählt am 23. Dezember 2026 auf der Entscheidungskarte „Alles beheben als TASK-173“. Branch claude/project-thread-wawjf8, Entscheidung DEC-202. Der schnelle Ablauf gilt nicht (Anmeldung und Sitzungen, Vertrag).

**Befund (Kurzfassung):** (F1) Die Anmeldung hält die frei vorgefundene alte Sitzung bis zum Commit und löscht danach mit `purgeOld` abgelaufene Sitzungen; ein gleichzeitiger Sammelwiderruf (Passwortwechsel, Deaktivieren, Zurücksetzen, Konvertieren, Notreset) kann eine solche Zeile halten und auf die alte Sitzung warten: ein weiterer Sperrkreis. (F2) Die neue Grenze, dass eine übersprungene alte Sitzung bis zu ihrem Ablauf gültig bleiben kann, steht noch im Widerspruch zum Umfang 2 und zur Abnahme von TASK-172 und braucht eine ausdrückliche Fassung. (F3) Mehrere Nachweise waren auf main schon grün; es fehlen ein Fehler nach den ersten erfolgreichen Writes (lokal mit Einmalpasswort und bei der ersten Verzeichnisanmeldung samt Konto und Audit), der zweite Versuch der Verzeichnisanmeldung als HTTP Test und ein Test, der den Rollback eines schon eingefügten Kontos belegt. Hinweise: H1 Wegetabelle ergänzen (Sammelwiderrufe, Kontoanlage, Betriebswege, genaue Verweise), H2 Aussagen zum Zustand nach 503 und zur Diagnose, H3 festere Tests (konkreter Wartender, Commit vor Freigabe, getrennte Clients, vorbereitete Clients mit gemeinsamer Startfreigabe, Statistik und Verklemmungszähler), H4 Texte in Vertrag, README, Javadoc und Controller Kommentar (Reichweite der Sitzungssuche, Halter der Zeile, Wartezeit des Nachlaufs).

**Umfang:**
1. Rote Tests zuerst, jeweils auf main rot: F1 (Sammelwiderruf einer abgelaufenen, noch nicht widerrufenen Sitzung von A gehalten, der wartet auf die alte Sitzung S, die Anmeldung in B über S wartet beim Löschen auf diese Zeile; feste Warteschlange, kein Kreis, kein 503), F3 (Fehler nach den ersten erfolgreichen Writes, lokal mit Einmalpasswort und bei der ersten Verzeichnisanmeldung: Rollback von Verbrauch, Konto, Audit und Sitzung; zweiter Versuch der Verzeichnisanmeldung über HTTP mit kontrolliertem Dienst Doppel, das beide Fehler nacheinander auslöst).
2. F1 ganz schließen: Nach dem Sperren der alten Sitzung wartet die Anmeldung auf keine weitere Zeile; das Löschen abgelaufener Sitzungen läuft ohne Warten (`skip locked`) und vor dem Sperren der alten Sitzung; die Sperrfolge aller Schreibschritte der Anmeldung ist aufgezählt und geprüft, auch gegen die Sammelwiderrufe aller Wege.
3. F2: Die Grenze der verbleibenden alten Sitzung wird in Umfang, Abnahme, Vertrag und README ausdrücklich so gefasst, dass der Fortbestand eines zuvor gültigen Tokens nur bei einer zum Zeitpunkt der Anmeldung gehaltenen Zeile und dem Scheitern des Nachlaufs möglich ist; dem Fall, in dem der Nachlauf auch an anderen Datenzugriffsfehlern scheitert, und der Wartezeit des Nachlaufs bis zur Sperrfrist sind Text und Test gewidmet. Die Entscheidung, den Fortbestand zuzulassen, trifft Holger mit der Abnahme.
4. F3 und H1 bis H4: Wegetabelle ergänzt und berichtigt, Aussagen zum Zustand nach 503 und zur Diagnose bei verschlucktem Fehler (Logzeile mit Klasse), Tests mit festem Warter und Commit vor der Freigabe, getrennten Clients und gemeinsamer Startfreigabe, Wartezeit der Statistik bis zum Fortschritt des Zählers statt fester Pause, Texte in Vertrag (Reichweite der Sitzungssuche „bei vorhandenem Sitzungscookie, vor dem Dispatcher unter /api“, Halter der Zeile), README, Javadoc und Kommentar des Controllers.
5. Eigene Gegenprüfung mit Weg für Weg Tabelle und Sperrfolge aller Schreibschritte, getrennte Claude Prüfung vor dem Ergebnis PR.

**Nicht Teil:** Migration, Änderung der Sperrfrist oder der Sperrfolge der Rechteprüfung, andere Module, serverseitige Wiederholung, neues Anmeldeverhalten. Hinweis H4 des Codex Berichts zu TASK-170 (`retryable()` anderer Module bei SQLSTATE `null`) ist weiter nicht Teil.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Nach dem Sperren der alten Sitzung wartet die Anmeldung auf keine Zeile mehr; kein Sammelwiderruf, keine Verwaltungsaktion und kein Passwortwechsel bildet mit ihr einen Sperrkreis; die Sonde dazu ist ein Test.
2. Ein Fehler nach den ersten erfolgreichen Writes rollt Verbrauch, Konto, Audit und Sitzung zurück, lokal und bei der ersten Verzeichnisanmeldung; der zweite Versuch der Verzeichnisanmeldung hat einen HTTP Nachweis.
3. Der Fortbestand einer alten Sitzung ist in Umfang, Vertrag und README genau und einheitlich beschrieben.
4. Wegetabelle, Texte und Tests stimmen mit dem Code überein; gezielte Tests laufen, die übrigen Prüfungen übernimmt die CI.

**Ergebnis (zur Prüfung):** Die Bereinigung abgelaufener Sitzungen (`purgeOld`) überspringt Zeilen, die eine andere Transaktion hält (`skip locked`), und läuft vorsorglich vor der alten Sitzung; ab dem Sperren der alten Sitzung wartet die Anmeldung auf keine Zeile mehr (F1). Der Kreis war am echten Code belegt (`deadlock detected` zwischen `delete from identity_session` und dem Sammelwiderruf, Test mit fester Warteschlange auf main rot). Die Grenze der alten Sitzung (Zeile gehalten und Nachlauf gescheitert: gültig bis zu ihrem eigenen Ende, Beginn plus feste Dauer höchstens) ist in Vertrag, README, Javadoc und Kommentar einheitlich gefasst; Holger hat sie am 23. Dezember 2026 im Thread bestätigt (F2). F3: Fehler nach den ersten Writes lokal (Einmalpasswort) und bei der ersten Verzeichnisanmeldung (Konto, Audit), zweiter Versuch der Verzeichnisanmeldung über HTTP mit skriptbarem Testersatz des Kontospeichers (drei Ausgänge), Nachlauf bei Fehlern ohne Sperrfehler, beim Festschreiben und bei nicht öffenbarer Transaktion, zweiter Versuch über gehaltene alte Sitzung. Rot auf main sind nur die zwei Tests von F1; alle anderen waren auf main grün und sind Nachweise, deren Wirksamkeit je durch eine Mutation gezeigt ist. H1 bis H4 des Codex Berichts: Wegetabelle und Sperrfolge, Aussagen zum Zustand nach 503, festere Tests (konkrete Wartende, Commit vor Freigabe, getrennte Clients, gemeinsame Startfreigabe), Texte. Benannte Abweichung: Die Statistik des Verklemmungszählers wartet mit einer festen Pause von 2,5 Sekunden statt bis zum Fortschritt des Zählers (kein Signal dafür; zweite Linie hinter den Statusprüfungen). Eigene Gegenprüfung: docs/REVIEW_TASK-173_SELF.md. Getrennte Claude Prüfung: docs/REVIEW_TASK-173_CLAUDE.md (nachbessern, klein: F1, H1 bis H5 behoben). Keine Migration.

**Nächster Schritt:** Merge des Ergebnis PR durch Holger nach grüner CI, danach Prüfung (Codex oder getrennte Claude Prüfung) und Abnahme durch Holger; er sieht dabei die Grenze der alten Sitzung (bestätigt am 23. Dezember 2026) und die Abweichung der festen Statistikpause.
