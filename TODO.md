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
| Blockiert (BLOCKIERT) | 4 | Nicht beginnen; Freigabe oder Voraussetzung fehlt. Ein vorhandener Besitzer bleibt zuständig. |
| Zur Prüfung bereit (BEREIT ZUR PRÜFUNG) | 1 | Ergebnis liegt vor; keine freie Entwicklungsaufgabe und noch nicht abgenommen. |

Eine Reservierung gilt nach dem Merge des Claim-PRs. Sie ist eine koordinierte Zuständigkeit, keine technische Dateisperre und kein Nachweis, dass eine KI gerade läuft. Sie verfällt nicht automatisch. [Verfahren](docs/AI_WORKFLOW.md).

### Frei und bearbeitbar – OFFEN

Derzeit keine Aufgaben in dieser Kategorie.

### Durch eine KI reserviert – IN ARBEIT

Derzeit keine Aufgaben in dieser Kategorie.

### Blockiert – BLOCKIERT

| Aufgabe | Titel | Zuständige Sitzung | Aktualisiert |
|---|---|---|---|
| [TASK-128](#task-128-ki-prüfsatz-demo-lauf-gegen-echte-anbieter-und-betriebsdokumentation-a16-teil-4) | KI Prüfsatz, Demo, Lauf gegen echte Anbieter und Betriebsdokumentation (A16 Teil 4) | claude-20261117-ai-01 | 2026-11-17 |
| [TASK-133](#task-133-betriebszustand-und-überwachung-a18-teil-3) | Betriebszustand und Überwachung (A18 Teil 3) | claude-20261123-ops-01 | 2026-11-23 |
| [TASK-134](#task-134-referenzmessung-und-v1-freigabeprüfung-a18-teil-4) | Referenzmessung und V1 Freigabeprüfung (A18 Teil 4) | claude-20261123-ops-01 | 2026-11-23 |
| [TASK-151](#task-151-laufzeit-der-suchprojektion-bei-langen-folgen-großer-sigma-begrenzen) | Laufzeit der Suchprojektion bei langen Folgen großer Sigma begrenzen | — | 2026-12-03 |

### Zur Prüfung bereit – BEREIT ZUR PRÜFUNG

| Aufgabe | Titel | Zuständige Sitzung | Aktualisiert |
|---|---|---|---|
| [TASK-156](#task-156-befunde-f1-f3-f4-und-f7-der-codex-nachprüfung-von-task-146-beheben) | Befunde F1, F3, F4 und F7 der Codex Nachprüfung von TASK-146 beheben | claude-20261208-opsfix-07 | 2026-12-08 |

Abhängigkeiten, Arbeitsstand und nächster Schritt stehen im verlinkten Aufgabeneintrag. Abgenommene Ergebnisse stehen in [DONE.md](DONE.md).
<!-- TASK-BOARD:END -->

## Neue Aufgaben und Übergaben

Neue Aufgaben verwenden die nächste freie TASK-ID. Pflichtangaben sind Status, verantwortliche Sitzung oder unbesetzt, Aktualisierungsdatum, REQ-Bezug, Abhängigkeiten, Arbeitsstand oder Branch, Umfang, Abnahmekriterien und nächster Schritt. Bei Blockaden Ursache und benötigte Entscheidung ergänzen. Statusänderungen dürfen keine ausgeführten Prüfungen oder Freigaben erfinden.

## Vorgemerkte Entwicklung nach gesonderter Beauftragung

Die folgenden Aufgaben wurden in TASK-020 vorgemerkt. DEC-054 beauftragte TASK-021 als isolierten Nachweis, DEC-055 die Backendgrundlage aus TASK-022, DEC-056 die React-Grundfläche aus TASK-023 und DEC-057 das Berechtigungsmodul aus TASK-025; die weiteren Implementierungsaufgaben bleiben Vorschläge, keine laufenden Aufträge. **BLOCKIERT** bedeutet: Implementierung noch nicht beauftragt und jeweils genannte Entscheidungen/Abhängigkeiten noch nicht erfüllt. TASK-024 ist inzwischen durch Claim-PR #73 für claude-20261018-identity-01 reserviert; TASK-026 bis TASK-031 haben weiterhin keinen Besitzer oder Arbeitsbranch. Nach ausdrücklicher Freigabe hebt die Koordination den passenden Blocker auf; dann gilt die normale Claim-PR-Regel. Umfang, Detailverträge und Folgeabhängigkeiten sind vor der Reservierung gegen die tatsächliche Entscheidung zu prüfen. Ein Merge allein ersetzt keine Abnahme.

## TASK-156 Befunde F1, F3, F4 und F7 der Codex Nachprüfung von TASK-146 beheben

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261208-opsfix-07 · **Aktualisiert:** 2026-12-08

**Bezug:** REQ-OPS-004, REQ-OPS-005, REQ-OPS-006, REQ-SEC-001; ACC-008; DEC-162, DEC-166, DEC-167, DEC-170, DEC-171, DEC-178, DEC-187; docs/REVIEW_TASK-146_PR-377.md; docs/REVIEW_TASK-140_PR-364.md; docs/OPERATIONS.md (Prüffälle O01 und O11). **Abhängigkeiten:** TASK-146 auf main (PR #377). **Arbeitsstand:** Die Codex Nachprüfung von TASK-146 (docs/REVIEW_TASK-146_PR-377.md) empfiehlt am 8. Dezember 2026 nachbessern: F1, F3, F4 und F7 sind als Fehlerklassen offen, F2 fehlt der Lauf ohne Compose Vorlage in der Updateprüfung, F5 hat einen Hinweis zu `isCached`, F6 ist behoben. Holger beauftragt die Behebung am selben Tag und verlangt, dass sie diesmal hält. Geplanter Branch claude/project-thread-elfpvq, Entscheidung DEC-187, ohne Migration.

**Umfang:** Rückkehr der Anleitung (docs/INSTALL.md) mit tests/test_return_blocks.py und tools/update/update-check.sh, Tagprüfung (tools/release/check-tag.sh) und der Block vor dem Tag Push, Workflow „Release“ mit tests/test_release_tools.py, Sicherungsdienst (deploy/backup/backup.sh, lib.sh) mit tests/test_backup_service.py und tests/test_backup_names.py, SchemaGuard und SchemaGuardSettingsTest, docs/BACKUP_RESTORE.md, die eigene Gegenprüfung. Nicht Teil: Betriebsübersicht (TASK-133), Messung und Freigabe (TASK-134), die Einrichtung der Release Einstellungen durch Holger.

**Fachliche Regeln** (Vorschlag mit dem Auftrag bestätigt):
1. Arbeitsweise (Holgers Vorgabe vom 8. Dezember 2026): Jeder Befund und jede im Bericht beschriebene Gegenprobe wird zuerst als automatisierter Test umgesetzt, der auf dem Stand von main nachweislich rot ist (der rote Lauf steht in der Übergabe); erst danach wird behoben. Je Befund wird die ganze Klasse aufgezählt und je Variante belegt. Lokal laufen nur gezielte Tests; Vollsuiten laufen in CI und in der Codex Prüfung. Vor dem Ergebnis PR stehen eine eigene Gegenprüfung (docs/REVIEW_TASK-156_SELF.md) und eine getrennte Claude Prüfung gegen den Codex Bericht.
2. F1: Jeder Sicherungsversuch wird nach der Projektprüfung und vor jeder Änderung eindeutig registriert, und diese Registrierung entzieht jede ältere Löschfreigabe sofort. Der Löschblock gibt nur den Satz des registrierten jüngsten Versuchs frei, wenn genau dieser vollständig und geprüft ist; Verzeichnisname und Uhr entscheiden nichts. Gegenproben über den Löschblock mit null Löschaufrufen: Fehler in derselben Sekunde, zurückgestellte Uhr, Fehler vor dem Anlegen des Verzeichnisses, Fehler vor und nach dem ersten Archiv.
3. F3: Der Block vor dem Tag Push liest den Prüfer aus `origin/main` in eine Datei, verlangt den erfolgreichen Abruf und einen nicht leeren Inhalt, führt ihn erst dann aus und pusht nur nach dessen Erfolg; ein Lesefehler ist ein eigener Negativfall. Die Tagprüfung liest jede Workflow Datei als YAML, verweigert bei Lesefehler, doppelten Schlüsseln oder Mehrdeutigkeit und prüft `permissions` auf Workflow und Jobebene am dekodierten Baum, auch mit Escapes in quotierten Skalaren.
4. F4: Der Workflow vergleicht das Tag nach der Anmeldung bei GHCR unmittelbar vor den Pushes erneut. Der Fehlerschritt und der Rückweg in docs/INSTALL.md finden die Registry Version auch ohne Digest über den aufgezeichneten Tag und Releases einschließlich Entwürfen über die paginierte Liste mit Release ID. Gegenproben: Tagwechsel beim Login, stehen gebliebener Entwurf, Push Abbruch ohne lokal bekannten Digest.
5. F7: `backup.sh` liest die Snapshotliste als vollständiges JSON Array, validiert je Objekt ID und Tagliste und leitet ID Abgleich und höchsten Namen nur aus validierten Objekten ab. Eine beschädigte Antwort mit weiterhin passenden IDs bricht über `backup.sh once` vor `forget`, Namensvergabe und Übernahmemarke ab.
6. F2: Die Updateprüfung führt alle Blöcke der Rückkehr auch ohne Compose Vorlage aus und belegt, dass nichts angehalten oder geändert wird.
7. F5: Die Ausnahme der Cache Getter gilt genau für die benannten Methoden; ein neuer Getter mit Präfix `isCached` oder `getCached` lässt den Test fehlschlagen.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Jeder Befund ist nach seiner Regel behoben; zu jedem steht in der Übergabe der vorher rote und jetzt grüne Lauf.
2. Die Workflows Backend, Update, Restore und Repository Prüfungen sind grün.
3. Die Übergabe listet je Befund alle Wege der Klasse mit Beleg; die eigene Gegenprüfung und die getrennte Claude Prüfung liegen vor, ihre Befunde sind behoben.
4. docs/INSTALL.md, docs/BACKUP_RESTORE.md, TODO.md und DEC-187 entsprechen dem Code.

**Übergabe (2026-12-08):** Umgesetzt ohne Migration, je Befund zuerst rot auf main (d1778bb), dann grün; Läufe, Klassen und Mutationen in docs/REVIEW_TASK-156_SELF.md.
- F1: Der Sicherungsblock entfernt nach den Prüfungen die Eintragung `sicherung-neueste`, legt ein neues Verzeichnis `gescheitert-ZEIT-ZUFALL` an und trägt nur dieses ein; der Löschblock gibt nur den eingetragenen Versuch frei. Rot: 18 Fälle in tests/test_return_blocks.py (jede Fehlerstelle mit fortlaufender, gleicher und zurückgestellter Uhr, kopierter Versuch); grün: 20 Tests. Die Updateprüfung lässt den gescheiterten Versuch unter zurückgestellter Uhr laufen.
- F3: Der Block vor dem Tag Push liest den Prüfer in eine Datei, bricht bei Lesefehler oder leerer Datei vor dem Tag ab und pusht nur, wenn der Prüfer genau Version und Commit meldet. check-tag.sh liest die Rechte aller anderen Workflows mit einem strengen YAML Leser (nur Standardbibliothek) als Baum auf Workflow und Jobebene. Rot: 19 Fälle; grün: 20 Tests; Abgleich mit PyYAML über die Workflows und erzeugte Dokumente, nach K1 auch mit Sonderzeichen, ohne Abweichung bei angenommenen Dokumenten.
- F7: Jede JSON Antwort von restic (Snapshotliste, Kandidaten, Zusammenfassung der Sicherung, Punkte und Basis der Rücksicherung) und das Manifest werden mit `jq` als ein vollständiger Wert ohne doppelte Schlüssel gelesen und je Sicherung geprüft; das Image enthält dafür `jq`. Rot: 18 Fälle über `backup.sh once` und `restore.sh points`; grün: 19 Tests mit tests/test_backup_names.py.
- F4: Tagvergleich nach der Anmeldung vor jedem Push; der Rückweg nennt Paketversionen mit Nummer über Digest oder Tag und Releases mit Nummer über alle Seiten, auch als Entwurf; docs/INSTALL.md entsprechend. Rot: 4 Fälle in ReleaseFlowTest; grün: 5 Tests.
- F2: tools/update/update-check.sh führt alle zehn Blöcke ohne Vorlage aus und vergleicht Container und Volumes; Beleg im Workflow Update.
- Getrennte Claude Prüfung (K1 bis K3, H1 bis H4), je zuerst rot auf 7e11d78: check-tag.sh lehnt vor beiden Lesern jedes Zeichen ab, das andere YAML Parser als Zeilenende, Leerraum oder gar nicht lesen (K1, 44 Teilfälle); `unique_keys` erkennt doppelte Schlüssel auch mit Liste oder Objekt als Wert (K2, 7 Fälle); die Löschfreigabe wird gleich nach der Projektprüfung entzogen (K3, 3 Fälle); das Manifest braucht Basis und Rücksicherungspunkt in genau ihrer Form (H3, 4 Fälle); der Rückweg fragt zuerst `users/` (H2); die Eintragung gilt je Verzeichnis (H1, dokumentiert); die zu weite Aussage zum PyYAML Abgleich ist berichtigt (H4).
- F5: SchemaGuard nimmt genau `getCachedDataSources` und `getCachedResolvedEnvironments` nach Namen aus. Rot: NoSuchMethodException; grün.
- Gegenprüfung: 20 Mutationen, 18 erkannt, 2 gleichwertig; dabei gefunden und behoben: die Prüfung doppelter Schlüssel hätte jede echte Ausgabe von `restic backup --json` abgelehnt, und eine Zuweisung aus zwei Ersetzungen verschluckte einen Fehler der Uhr.
- Nicht lokal gelaufen: Updateprüfung, Rücksicherungsprobe, Image Bau und die Datenbanktests von SchemaGuard (CI).

**Nächster Schritt:** getrennte Claude Prüfung gegen den Codex Bericht, dann Codex Nachprüfung und Abnahme durch Holger.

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

## TASK-133 Betriebszustand und Überwachung (A18 Teil 3)

**Status:** BLOCKIERT · **Verantwortlich:** claude-20261123-ops-01 · **Aktualisiert:** 2026-11-23

**Bezug:** REQ-OPS-006, REQ-SEC-001; OPEN-012; docs/OPERATIONS.md (Betriebsverantwortung, Ressourcen und Speicherrechnung, Prüffälle O03, O04, O12, O16). **Abhängigkeiten:** TASK-132 auf main. **Arbeitsstand:** Mit TASK-131 von Holger am 23. November 2026 beauftragt und mit den Vorschlägen bestätigt; blockiert, bis das Ergebnis von TASK-132 auf main ist. Geplanter Branch claude/project-thread-elfpvq, Entscheidung DEC-163.

**Umfang:** Unternehmensrecht `operations.read`, Seite „Betrieb“, Endpunkt für externe Überwachung mit eigenem Schlüssel, Befehle `backup-status` und `diagnostics`, die Speichergrenze für Uploads, Migration, Vertrag, Oberfläche und Tests. Nicht Teil: Alarmversand durch das Produkt, Telemetrie, Fernwartungszugang.

**Fachliche Regeln** (von Holger am 23. November 2026 bestätigt):
1. Neues Unternehmensrecht `operations.read` und eine Seite „Betrieb“ mit Version und Schema, Erreichbarkeit der Datenbank, freiem Platz des Dateispeichers mit den Stufen 70 und 85 Prozent, Rückstand und gescheiterten Hintergrundaufträgen, gescheiterten und unsicheren Mailantworten, Postfächern mit letztem erfolgreichen Abruf und dem Alter des letzten vollständigen Sicherungspunkts. Ein Ausfall von KI oder Git macht die Anwendung nicht unbereit.
2. Endpunkt `GET /api/v1/operations/status` mit eigenem Überwachungsschlüssel, nicht an ein Konto gebunden, nur lesend und ohne Fachinhalte. Der Befehl `backup-status` prüft direkt am Sicherungsziel das Alter des letzten Punkts und bemerkt so auch einen ausgefallenen Host. Ab 90 Prozent belegtem Dateispeicher werden neue Uploads mit 507 abgelehnt.
3. Der Befehl `diagnostics` schreibt ein Paket mit Version, Konfiguration ohne Geheimnisse, Zustand und den letzten Fehlerkennungen, ohne Tickettexte, Mails oder Schlüssel.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Die Seite „Betrieb“ zeigt alle Angaben nur mit `operations.read`; ohne das Recht wird abgewiesen.
2. Der Überwachungsendpunkt antwortet nur mit gültigem Schlüssel und ohne Fachinhalte; `backup-status` meldet Warnung und kritisch nach den Stufen aus TASK-131.
3. Uploads ab 90 Prozent werden mit 507 abgelehnt, ohne falschen Erfolg (O12); das Diagnosepaket enthält keine Geheimnisse und Fachinhalte (O16).
4. Migration, Vertrag gegen Routen, Backend Tests, Browser Tests für die Seite.

**Nächster Schritt:** Nach dem Ergebnis von TASK-132 auf main die Blockade aufheben und umsetzen.

## TASK-134 Referenzmessung und V1 Freigabeprüfung (A18 Teil 4)

**Status:** BLOCKIERT · **Verantwortlich:** claude-20261123-ops-01 · **Aktualisiert:** 2026-11-23

**Bezug:** REQ-PERF-001 bis REQ-PERF-004, REQ-OPS-004, REQ-DEV-004, REQ-DEV-005; DEC-038, DEC-040, DEC-047; OPEN-014, OPEN-017; docs/OPERATIONS.md (Lastprofil und Messziele, Prüffälle O14, O15), docs/TAGS_SEARCH.md (T15), F8 der Prüfung von TASK-104. **Abhängigkeiten:** TASK-133 auf main. **Arbeitsstand:** Mit TASK-131 von Holger am 23. November 2026 beauftragt und mit den Vorschlägen bestätigt; blockiert, bis das Ergebnis von TASK-133 auf main ist. Geplanter Branch claude/project-thread-elfpvq, Entscheidung DEC-164.

**Umfang:** Messung des vollständigen T15 Profils und des Browserlaufs über eine nachgebildete LAN Strecke auf einem Rechner mit 4 vCPU und 16 GB, der Wiederherstellungsnachweis mit vollem Ticketbestand, die Freigaberegel docs/RELEASE.md und der Bericht docs/RELEASE_V1.md. Nicht Teil: das Schließen der im Bericht gefundenen Lücken, der Nachweis mit vollem Dateibestand auf Kundenhardware, eine zusätzliche menschliche technische Prüfung.

**Fachliche Regeln** (von Holger am 23. November 2026 bestätigt):
1. Gemessen wird auf den Standardrechnern von GitHub Actions für öffentliche Repositories (4 vCPU, 16 GB, SSD): das vollständige T15 Profil mit 15 Sitzungen inklusive Portalkonten und Hintergrundlast (Mailabruf, SLA, Sicherung) über 30 Minuten nach 10 Minuten Aufwärmen, dazu der Browserlauf über eine mit `tc` nachgebildete LAN Strecke mit fester Verzögerung und Bandbreite, dokumentiert als Nachbildung. Damit ist F8 der Prüfung von TASK-104 erledigt.
2. Wiederherstellung und Messung laufen mit vollem Ticketbestand (90.000) und verkleinertem Dateibestand; der Bericht rechnet aus dem gemessenen Durchsatz die Zeit für den vollen Dateibestand hoch. Der Nachweis mit vollem Daten und Dateibestand auf echter Hardware bleibt nach DEC-038 Pflicht vor der ersten Kundenzusage und steht als Bedingung in der Freigaberegel.
3. docs/RELEASE.md: V1 ist freigabefähig, wenn alle V1 Anforderungen umgesetzt oder als bewusste Abweichung von Holger bestätigt sind, alle Aufgaben abgenommen in DONE.md stehen, keine offenen Befunde aus Prüfungen ohne Holgers Entscheidung bleiben, CI auf dem Freigabestand grün ist, Wiederherstellung, Update und Messung auf genau diesem Stand bestanden haben, die Schwachstellenprüfung keine offenen kritischen oder hohen Funde zeigt und Holger fachlich abnimmt. Eine zusätzliche menschliche technische Prüfung ist keine Bedingung, steht aber als bekanntes Risiko im Bericht.
4. docs/RELEASE_V1.md führt jede V1 Anforderung mit Stand, Nachweis und Lücke. Der Bericht schließt keine Lücke selbst; Holger entscheidet je Punkt über Nachholen oder Abweichung.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Der Messbericht weist je Klasse p50, p95, p99 und Ziel für das vollständige T15 Profil und den Browserlauf mit nachgebildeter LAN Strecke aus (O14, O15).
2. Der Wiederherstellungsnachweis mit vollem Ticketbestand und hochgerechneter Dateizeit liegt vor.
3. docs/RELEASE.md und docs/RELEASE_V1.md liegen vor; jede V1 Anforderung hat Stand, Nachweis und Lücke.

**Nächster Schritt:** Nach dem Ergebnis von TASK-133 auf main die Blockade aufheben und umsetzen.
