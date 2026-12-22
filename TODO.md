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
| [TASK-134](#task-134-referenzmessung-und-v1-freigabeprüfung-a18-teil-4) | Referenzmessung und V1 Freigabeprüfung (A18 Teil 4) | claude-20261219-release-01 | 2026-12-19 |
| [TASK-168](#task-168-behebung-der-befunde-der-prüfungen-von-task-134) | Behebung der Befunde der Prüfungen von TASK-134 | claude-20261220-releasefix-01 | 2026-12-21 |
| [TASK-169](#task-169-behebung-der-befunde-der-schlussprüfung-von-task-168) | Behebung der Befunde der Schlussprüfung von TASK-168 | claude-20261222-releasefix-02 | 2026-12-22 |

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

## TASK-134 Referenzmessung und V1 Freigabeprüfung (A18 Teil 4)

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261219-release-01 · **Aktualisiert:** 2026-12-19

**Bezug:** REQ-PERF-001 bis REQ-PERF-004, REQ-OPS-004, REQ-DEV-004, REQ-DEV-005; DEC-038, DEC-040, DEC-047; OPEN-014, OPEN-017; docs/OPERATIONS.md (Lastprofil und Messziele, Prüffälle O14, O15), docs/TAGS_SEARCH.md (T15), F8 der Prüfung von TASK-104. **Abhängigkeiten:** TASK-133 auf main. **Arbeitsstand:** Mit TASK-131 von Holger am 23. November 2026 beauftragt und mit den Vorschlägen bestätigt; TASK-133 ist abgenommen (PR #423). Holger schreibt am 19. Dezember 2026 „ja bitte“ auf die Frage, ob TASK-134 jetzt starten soll; die Aufgabe geht von claude-20261123-ops-01 ausdrücklich an claude-20261219-release-01 über. Branch claude/project-thread-kad1ku, Entscheidung DEC-164. Der Nachweis von Verbinden, Verknüpfen und Anzeigen gegen GitHub.com und GitLab.com mit registrierten Anwendungen (DEC-169) braucht Holgers registrierte Anwendungen und steht bis dahin als offener Punkt im Bericht.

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

**Ergebnis (zur Prüfung):** Messwerkzeug erweitert (`tools/demo/demo.py`: T15 Profil mit Portalsitzungen, Zeitbuchung, Wiki bearbeiten, Mailzufuhr über GreenMail, Hintergrundzustand, `t15-setup`, `fill-files`), Workflow „Reference measurement“ mit den Aufträgen `reference`, `browser` und `vulnerabilities` (Profile smoke, medium, full über Labels), Nachbildung der Strecke mit `tc netem` (`tools/measure/lan.sh`, `browser-check.sh`: Loopback, LAN 2 ms und 100 Mbit/s, langsam 15 ms und 20 Mbit/s mit Wirkungsnachweis), `tools/restore/restore-check.sh` auf dem Referenzbestand mit Messung und Hochrechnung, `docs/RELEASE.md`, `docs/RELEASE_V1.md` (73 V1 Anforderungen mit Stand, Beleg und Lücke, 14 Entscheidungen für Holger), Rohdaten unter `docs/measurements/task-134/`, Abschnitt in `docs/DEMO.md`, eigene Gegenprüfung [docs/REVIEW_TASK-134_SELF.md](docs/REVIEW_TASK-134_SELF.md). Volllauf auf GitHub Standardrechnern (Lauf 50494016128, Stand f23e073): T15 mit 15 Sitzungen, Portal, Mailzufuhr, Servicefristen und Sicherungsschleife auf 90.043 Tickets, 5.444 Aktionen, Fehlerquote 0, alle 28 Klassen mit Ziel im Ziel (Mailverarbeitung 48,7 s p95 gegen 60 s); Browserlauf höchstens 322 ms p95 auf allen drei Strecken (F8 der Prüfung von TASK-104 erledigt); Wiederherstellung mit 90.123 Tickets 217 s bei 77 s Datenverlust, hochgerechnet 1,47 h für 234 GB Dateien; Update von v0.1.0 auf diesen Stand bestanden; alle elf Prüfungen grün. Ergebnis des Berichts: Version 1 ist nach der Regel noch nicht freigabefähig (Bedingungen 1, 2, 3, 6 und 7 offen oder nicht erfüllt, 4 und 5 auf dem Stand des Pull Requests belegt). Neu gefunden: ein kritischer Fund in `vite` (Entwicklungsabhängigkeit, nur Entwicklungsserver). Bekannte Grenzen: ein Lauf ohne Streuung, geteilte Rechner, synthetischer Bestand ohne vorab erzeugte Zeitbuchungen und Kommentare, Dateibestand nur hochgerechnet, Nachbildung ohne Verlust und Jitter, kein Git Nachweis gegen die echten Dienste, Maven Abhängigkeiten und Images ohne Schwachstellenprüfung. Keine Migration, kein Produktverhalten.

**Nächster Schritt:** Prüfung durch Codex oder eine getrennte Claude Prüfung und Abnahme durch Holger; Holger entscheidet je Punkt des Berichts (nachholen, Abweichung bestätigen oder aus V1 nehmen). Danach entsteht der Freigabestand, auf dem Messung, Update und Wiederherstellung zu wiederholen sind.
## TASK-168 Behebung der Befunde der Prüfungen von TASK-134

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261220-releasefix-01 · **Aktualisiert:** 2026-12-21

**Bezug:** REQ-PERF-001 bis REQ-PERF-004, REQ-OPS-004, REQ-DEV-004, REQ-DEV-005; DEC-198, DEC-164; docs/REVIEW_TASK-134_PR-425.md (Codex), docs/REVIEW_TASK-134_CLAUDE.md (Claude). **Abhängigkeiten:** TASK-134 auf main (PR #425). **Arbeitsstand:** Holger wählt am 20. Dezember 2026 auf der Entscheidungskarte „Alles beheben als TASK-168“ nach der Codex Prüfung von TASK-134 (Empfehlung nachbessern, F1 bis F7, H1 bis H3) und der Claude Schlussprüfung von PR #425 (Empfehlung nachbessern, F1 bis F6, H1 bis H8). Branch claude/project-thread-kad1ku, Entscheidung DEC-198.

**Umfang:** Alle Befunde und Hinweise beider Berichte, getrennt nach Werkzeug und Bericht:
1. Messwerkzeug und Messlauf (rote Tests zuerst): im Messfenster fällige SLA Stufen deterministisch erzeugen, ihre Anzahl und die Zeit bis zur dauerhaften Anlage als Klasse ausweisen (Codex F1, Claude F3); erreichter Lastmix je Klasse ausweisen und gegen Toleranzen prüfen, auch mit Portal (Codex F1, Claude F2); Erfolgsregel von `summarize` mit Mindestzahl gültiger Werte je Klasse, getrennte Zählung von Fehlern, Fachablehnungen und leeren Sichten, Abbruch eines Threads und verfehltes Ziel im Ergebnis sichtbar (Codex F2, Claude F4); Mailmessung mit zufälligen Sendezeiten, Rohwerten, tatsächlichem Annahmezeitpunkt und Abgleich geplanter, angenommener, verarbeiteter und fehlender Mails (Codex F3, Claude F1); Nachweise der Strecke für Richtung, Bandbreite und Isolation, nur eigene Qdisc ersetzen und entfernen, Rückbau prüfen, laufbezogenes Compose Projekt (Codex F4, Claude H1); Rohdateien und Lauf, SHA und Stand der Messung in den Belegen (Claude H6, Codex H2); Auslöser und Gleichzeitigkeit des Workflows (Claude H4, Codex H1).
2. Berichte (Texte und Tabellen): Hochrechnung als Szenario ausweisen (Codex F5, Claude H2); V1 Tabelle mit REQ-MIG-002, den Ständen von REQ-SEC-001, REQ-OPS-001, REQ-OPS-006, REQ-AI-001, REQ-I18N-002, REQ-DATA-004 und den Leistungszeilen, Zählung nachziehen (Codex F6, Claude F5); falscher Satz zum Faktor zehn entfällt (Claude F6); Regel in RELEASE.md mit Pflicht des Nachweises auf echter Hardware vor der ersten Kundenzusage, eindeutigem Messstand je Bedingung, Nachweis der Image Digests mit Syft und Grype und der Erweiterung von Regel 3 als Vorschlag für Holger (Codex F7, Claude H5); Einordnung von `vite` mit der Bindung an 127.0.0.1 (Claude H8, Codex H3); Hinweise zu Portalklassen, Bestandsangaben und Browserwerten (Claude H3, H7).
3. Neuer Volllauf auf dem Stand nach den Behebungen mit ausgewiesenen Ergebnissen in Messbericht und V1 Bericht.

**Nicht Teil:** Schließen der Lücken des Berichts, neues Produktverhalten, Migration, Entscheidungen für Holger (Abrufintervall oder Ziel der Mailverarbeitung, Ziel für den SLA Eskalationsauftrag; sie kommen auf die Liste des Berichts), Git Nachweis gegen die echten Dienste, Nachweis auf echter Hardware.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Jeder Befund und jeder Hinweis beider Berichte ist behoben, als benannte Grenze begründet oder ausdrücklich Holger vorgelegt; je Befund sind die abgedeckten Varianten der ganzen Klasse aufgeführt.
2. Die Änderungen am Messwerkzeug haben Tests, die vor der Behebung rot waren, und eigene Gegenproben.
3. Ein neuer Volllauf liegt vor, mit SLA Klasse, ausgewiesenem Mix, Rohwerten der Mailmessung und geprüften Nachweisen der Strecke; die Berichte nennen die Zahlen dieses Laufs.
4. Eine getrennte Claude Prüfung liegt vor dem Ergebnis PR vor.

**Ergebnis (zur Prüfung):** Alle Befunde und Hinweise beider Berichte behoben oder als Grenze beziehungsweise Entscheidung für Holger geführt, je Befund mit den Varianten der Klasse in [docs/REVIEW_TASK-168_SELF.md](docs/REVIEW_TASK-168_SELF.md). Messwerkzeug (`tools/demo/demo.py`): SLA Eskalation als Klasse mit im Fenster fälligen Stufen (Budget mindestens 6 Minuten, weil `sla.watch` bei mehreren fälligen Stufen nur die höchste speichert), erreichter Mix mit Toleranz, Erfolgsregel je Klasse (Mindestzahl gültiger Werte, Fehler, Abweisungen und leere Sichten getrennt, fehlgeschlagene Fäden im Exit Status), Portal Detail mit Konversation, Mailmessung mit zufälligen Sendezeiten, Rohwerten und Abgleich; Strecke (`tools/measure/lan.sh`, `linkproof.py`, `browser-check.sh`, `restore-check.sh`): nur eigene Qdisc, Rollback, Richtungen, Zähler, Bandbreite, Isolation, laufbezogenes Compose Projekt; Workflow `measure.yml`: Gleichzeitigkeit, Stand und Läufer im Protokoll. Rote Tests vor der Behebung: 61 Tests der Messlogik (81 Fehlschläge und 64 Fehler gegen `main`), 18 von 21 Tests von `lan.sh`; dazu 31 eigene Mutationen, alle erkannt. Neuer Volllauf auf GitHub Standardrechnern (Lauf 50790452160, Merge Stand 21a432e): 5.533 Aktionen ohne Fehler auf 90.132 Tickets, Mix 45,0 / 25,0 / 15,1 / 10,3 / 4,7 Prozent, alle 29 Klassen mit Ziel im Ziel, aber Mail (59,1 s p95 gegen 60 s) und SLA Eskalation (49 s gegen 60 s) am Takt; Browser höchstens 318 ms p95, Strecken in drei Richtungen bewiesen; Wiederherstellung 219 s bei 67 s Datenverlust, Hochrechnung als Szenario (1,23 h). Berichte: docs/RELEASE_V1.md (74 Anforderungen: 41 umgesetzt, 8 mit Grenze, 9 Nachweis offen, 13 teilweise, 3 nicht umgesetzt; 17 Entscheidungen für Holger, neu 15 bis 17), docs/RELEASE.md (Nachweis auf echter Hardware, Zustand je Bedingung, Syft und Grype als Vorschlag), Rohdaten unter `docs/measurements/task-168/`. Getrennte Claude Prüfung ([docs/REVIEW_TASK-168_CLAUDE.md](docs/REVIEW_TASK-168_CLAUDE.md), nachbessern, klein: F1 bis F4, H1 bis H8) eingearbeitet (Abschnitt „Nachbesserung“ der Selbstprüfung): Browserlauf mit Erfolgsregel und Exit Status, getrennte und getestete Auswertung `evaluate()` und `finish()`, Budgetregel ohne Vielfaches des Takts (Standard 7 Minuten), Texte zur Hochrechnung berichtigt; der Volllauf hat den Code von aba48f1 gemessen, die Änderungen danach belegt der Lauf `measure-medium` auf dem Kopf dda5907 (Lauf 50828735717, grün). Nicht gelaufen: das Profil smoke auf GitHub, Mailpfad und Docker Abläufe lokal; ein Serverfehler 500 beim Anlegen des Bestands im Browserauftrag (in drei von fünf Läufen mit acht gleichzeitigen Anmeldungen desselben Kontos; Ursache gefunden: Sperrfrist der Kontozeile beim Anmelden, ein Fehler der Anwendung, im Werkzeug durch nacheinander geöffnete Sitzungen vermieden, nicht behoben, siehe docs/RELEASE_V1.md „Hinweise ohne Auftrag“). Auf dem Endstand war außerdem ein Versuch des Profils medium rot (Lauf 50862230176, Versuch 1, Mailverarbeitung 60,2 s gegen das damalige Ziel von 60 s), der auf demselben Code wiederholt grün wurde (56,0 s); alle Läufe stehen in docs/RELEASE_V1.md. Keine Migration, kein Produktverhalten.

**Nächster Schritt:** getrennte Claude Prüfung (Auftrag über die Koordination), danach Ergebnis PR, Abnahme durch Holger und Entscheidung zu den Punkten 15 bis 17 des Berichts.

## TASK-169 Behebung der Befunde der Schlussprüfung von TASK-168

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261222-releasefix-02 · **Aktualisiert:** 2026-12-22

**Bezug:** REQ-PERF-001 bis REQ-PERF-004, REQ-OPS-004, REQ-DEV-004, REQ-DEV-005; DEC-199, DEC-198; docs/REVIEW_TASK-168_PR-428.md (Claude Schlussprüfung). **Abhängigkeiten:** TASK-168 auf main (PR #428, #429). **Arbeitsstand:** Holger wählt am 22. Dezember 2026 auf der Entscheidungskarte „Alles beheben als TASK-169“ nach der Claude Schlussprüfung von PR #428 (Empfehlung nachbessern, klein, F1 bis F5, H1 bis H8). Branch claude/project-thread-kad1ku, Entscheidung DEC-199. Der schnelle Ablauf gilt nicht (das Skript der Wiederherstellung wird berührt).

**Umfang:** Alle Befunde und Hinweise des Berichts:
1. Berichte: alle Läufe des Profils medium und des Volllaufs mit Mail und Eskalationswert samt rotem Versuch (Lauf 50862230176, Versuch 1) in `docs/RELEASE_V1.md`, TODO.md und der Selbstprüfung, mit der Zahl der Versuche und Fehlschläge (F1); Browserteil mit dem Vermerk, dass der Volllauf ohne die Trefferregel gemessen wurde, Aussage „ändern sich dadurch nicht“ auf T15 beschränkt, und die offene Frage zu „Wiki ein Wort“ im Volllauf entweder durch einen Volllauf mit der Regel beantwortet oder als Grenze geführt (F2); Begründung der Budgetregel und Meldung von `sla_budget_problem` berichtigt, keine Zusage von 20 Beobachtungen, Empfehlung von mehr Proben (F3); fünf Texte in RELEASE.md und DEMO.md (Dateibestand 600 MiB statt „4 GB“, Dauer, Zeitpunkt der Prüfungen im Browser, `lan.sh` mit ganzer Zahl, Stand im Kopf) (F4); Reste im Handoff, Notiz in `restore-full.json`, Fehler der gleichzeitigen Anmeldung in der Messung selbst (H5); Beweise der Strecke genau benannt (H6); Entscheidung 13 und Bedingung 6 mit beiden Wegen (H8).
2. Werkzeug (rote Tests zuerst): Wert von `--max-empty-share` prüfen (F5); feste Liste der Klassen des Browserlaufs und der Klassen mit Ziel statt Zählung derselben Liste (H1); getrennte Grenzen für Ausfälle und leere Antworten (H2); verbleibende Pipe unter `pipefail` in `restore-check.sh` und ein Test für alle Formen eines früh endenden Lesers hinter einem Schreiber (H3); Identität der Treffer und leere Sichten der Klassen „Portal Aktivität“, „Tagvorschlag“, „Suche Kennung“ und „Anforderung Kennung“ (H7).
3. Aufräumen: `results/reference-content.json` entfernen oder ausschließen (H4).
4. Entscheidungen für Holger vom 22. Dezember 2026 (DEC-199): Ziele von Mailverarbeitung (Entscheidung 16) und SLA Eskalationsauftrag (Entscheidung 17) von 60 auf 120 Sekunden p95 anheben (docs/OPERATIONS.md, `TARGETS_MS` in `tools/demo/demo.py` samt Tests, docs/RELEASE_V1.md, docs/RELEASE.md, docs/DEMO.md), das Abrufintervall von 60 Sekunden bleibt; Entscheidung 15 (REQ-MIG-002) bleibt für V1 wie dargestellt; die Entscheidungsliste des Berichts führt 15 bis 17 als entschieden. Die Aussagen zur Streuung der Mailmessung (F1) bleiben als Beleg, dass das alte Ziel nur zufällig erreicht wurde. Der Nachweis des neuen Ziels ist der Lauf nach F2.

**Nicht Teil:** Schließen der Lücken des Berichts, neues Produktverhalten, Migration, Behebung des Fehlers der gleichzeitigen Anmeldung der Anwendung, Entscheidungen für Holger (die Frage zu Bedingung 6; 15 bis 17 sind am 22. Dezember 2026 entschieden), Git Nachweis gegen die echten Dienste, Nachweis auf echter Hardware.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Jeder Befund und jeder Hinweis des Berichts ist behoben, als benannte Grenze begründet oder ausdrücklich Holger vorgelegt; je Befund sind die abgedeckten Varianten der ganzen Klasse aufgeführt.
2. Änderungen am Werkzeug haben Tests, die vor der Behebung rot waren, und eigene Gegenproben.
3. Die Berichte nennen alle Läufe mit Zahl und Ausgang, auch den roten, und stützen keine Aussage mit einem Lauf, den sie nicht zeigen.
4. Eine getrennte Claude Prüfung liegt vor dem Ergebnis PR vor.

**Nächster Schritt:** Reservierung durch Holger (Claim PR), danach Umsetzung.

**Ergebnis (zur Prüfung):** Alle Befunde (F1 bis F5) und Hinweise (H1 bis H8) behoben oder als benannte Grenze beziehungsweise Frage an Holger geführt, je Befund mit den Varianten der Klasse in [docs/REVIEW_TASK-169_SELF.md](docs/REVIEW_TASK-169_SELF.md). Werkzeug mit zuerst roten Tests: `--max-empty-share` geprüft (F5), feste Klassenlisten für Browserlauf und Messklassen (H1), getrennte Grenzen für Ausfälle und leere Antworten (H2), früh endende Leser hinter Schreibern in `restore-check.sh`, `update-check.sh` und `lan.sh` mit einem Test über alle fünf Formen und alle Werkzeugskripte (H3), Kennungssuchen prüfen das gesuchte Objekt und Portal Aktivität und Tagvorschlag sind keine leeren Sichten (H7), Meldung der Budgetregel berichtigt und 20 Proben als Standard (F3), Ziele von Mail und SLA Eskalation auf 120 Sekunden (Entscheidung von Holger vom 22. Dezember 2026), `results/` ausgeschlossen (H4). 19 Gegenproben von Hand, alle erkannt. Berichte: alle Läufe mit Mail und Eskalation samt rotem Versuch (F1), Browserteil mit der Trefferregel (F2), fünf Texte in RELEASE.md und DEMO.md (F4), Reste im Handoff, Reichweite der Beweise der Strecke, Entscheidung 13 mit beiden Wegen (H5, H6, H8). Neuer Volllauf mit der Trefferregel (Lauf 51003364804 auf Kopf 9c1910a, alle Aufträge beim ersten Versuch grün, alle zehn Prüfungen grün): 5.529 Aktionen ohne Fehler, alle 29 Klassen im Ziel, Mail 59,5 s und SLA Eskalation 51 s gegen 120 s, Browser höchstens 311 ms p95 und keine einzige Antwort ohne Treffer, Wiederherstellung 224 s bei 77 s Datenverlust. Rohdaten unter `docs/measurements/task-169/`. Nicht gelaufen: ganze Suiten und Mutationswerkzeug (Absprache), `.github/` und `deploy/` bei der Klasse der früh endenden Leser (benannte Grenze), ein Test des Browserskripts selbst. Keine Migration, kein Produktverhalten.

**Nächster Schritt:** getrennte Claude Prüfung (Auftrag über die Koordination), danach Ergebnis PR bereit, Abnahme durch Holger; offen für ihn die Frage zu Bedingung 6 und `vite` (Entscheidung 13) und die Frage nach einer Aufgabe für den Fehler der gleichzeitigen Anmeldung.
