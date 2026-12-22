# Eigene Gegenprüfung TASK-169 (Behebung der Befunde der Schlussprüfung von TASK-168)

Stand 22. Dezember 2026 · Session claude-20261222-releasefix-02 · DEC-199 · Maßstab: [REVIEW_TASK-168_PR-428.md](REVIEW_TASK-168_PR-428.md) (F1 bis F5, H1 bis H8) und die Entscheidungen von Holger vom 22. Dezember 2026 (Ziele 120 Sekunden, Punkt 15 bleibt).

## Vorgehen

Für jede Änderung am Werkzeug wurde zuerst der Test geschrieben und gegen den alten Stand rot gesehen (Import oder Behauptung schlug fehl), dann behoben. Zu jedem Befund steht unten die Klasse, die ich aufgezählt habe, bevor ich ein „alle“ oder „nur“ schreibe, und der Beleg je Variante. Gelaufen sind nur gezielte Tests (`tests.test_demo_measurement`, `tests.test_demo_tool`, `tests.test_restore_script`, `tests.test_lan_script`, `frontend/tests/browserMeasureRules.test.ts`, `npx tsc --noEmit`) sowie `validate_repository.py`, `task_board.py --check` und `git diff --check origin/main...HEAD`; keine ganzen Suiten, kein Mutationswerkzeug. Die Gegenproben sind 19 einzelne, von Hand gesetzte Mutationen (Tabelle unten), alle erkannt. Auf GitHub lief der Volllauf (Label `measure-full`, Lauf 51003364804 auf dem Kopf 9c1910a) mit dem neuen Code; alle drei Aufträge waren beim ersten Versuch grün, ebenso die acht übrigen Prüfungen des Kopfes.

## Befunde

**F1 Roter Lauf ausgelassen.** `docs/RELEASE_V1.md`, Abschnitt „Grenzen der Messungen“, führt jetzt alle Läufe mit Mail und Eskalationswert in einer Tabelle (Lauf, Kopf, Profil, Werte, Ergebnis), darunter den roten Versuch 1 von Lauf 50862230176 (60,2 s gegen 60 s, „Ziel verfehlt“) und den wiederholten Versuch 2 (56,0 s), und sagt: sechs Versuche auf gleichwertigem Code (fünf Läufe der Fassungen vor TASK-169 und der Volllauf dieser Nachbesserung), einer rot, auf demselben Code wiederholt und dadurch grün. Die Zahlen habe ich aus den Protokollen der Aufträge gelesen (nicht aus der Erinnerung): 50756509071 (58,7 s und 60,0 s), 50790452160 (59,1 s und 49 s), 50828735717 (53,8 s und 59 s), 50862230176 Versuch 1 (60,2 s und 59 s) und Versuch 2 (56,0 s und 55 s). TODO.md nennt dasselbe. Klasse: jede Stelle, die ein Ergebnis nennt, ohne alle Läufe zu zeigen (Bericht, TODO.md, diese Selbstprüfung, Zusammenfassung oben im Bericht): alle vier durchgesehen.

**F2 Browserzahlen ohne Trefferregel.** Der Satz „Die gemessenen Zahlen ändern sich dadurch nicht“ ist auf die Messung der Anwendung (T15) beschränkt, der Browserabschnitt sagt, welcher Lauf mit welchem Stand der Regel gemessen wurde, und der Frage „Wiki ein Wort im Volllauf“ antwortet ein neuer Volllauf mit der Regel (Zahlen im Bericht). Klasse: jede Tabelle und jede Aussage im Bericht, die Browserzahlen nennt, hat den Lauf und die Regel am Lauf.

**F3 Begründung der Budgetregel.** Meldung von `sla_budget_problem` und Text im Bericht berichtigt: Der Abstand verhindert gleiche Verzüge, die Abhängigkeit bleibt (`d2 = (d1 − 24) mod 60`), eine Probe ist eine Beobachtung; mehr Proben statt eines anderen Abstands. Der Standard ist 20 Proben (passt in das Fenster des Volllaufs, ein Test hält die Zeitplanung fest). Tests: die Rechnung des festen Rasters für fünf Phasen, der Text beider Meldungen, der Standard der Optionen, die Planung mit 20 Proben. Klasse: jede Stelle, die Beobachtungen zählt (Meldung, Bericht, Grenzen, Hintergrundabsatz, DEMO.md, Standard): alle fünf angepasst.

**F4 Fünf Texte.** (a) RELEASE.md nennt 600 Dateien mit 600 MiB und erklärt die 4 bis 5 GB des wiederhergestellten Verzeichnisses, (b) die Dauer ist 70 und 45 Minuten, parallel, mit den Zeitgrenzen des Workflows, (c) die Reihenfolge der Beweise stimmt mit `browser-check.sh` (vorher, `linkproof.py`; nachher, einfache Anfragen der Seite), (d) DEMO.md ruft `lan.sh up CONTAINER 2 100 both` auf, (e) der Kopf trägt den heutigen Stand. Klasse: Texte, die Zahlen oder Abläufe der Werkzeuge nennen; ich habe RELEASE.md und DEMO.md auf alle Zahlen und Befehle gegen Workflow, Skripte und Protokolle gelesen, soweit sie in diesem Auftrag berührt werden; was ich dabei nicht geprüft habe, steht unter „Grenzen“.

**F5 `--max-empty-share`.** `emptyShareOf` (rules.ts) nimmt nur eine endliche Zahl in Dezimalschreibweise über 0 und unter 0,5; abgelehnt und im Test einzeln belegt sind leer, Leerzeichen, `abc`, `NaN`, `Infinity`, `-Infinity`, `0`, `-0.1`, `0.5`, `0.51`, `1`, `5`, `1e400`, `0x10`, `0.1abc`, `undefined`, `null`. Das Skript ruft sie vor der ersten Messung auf. Zusätzlich verweigert `judgeClass` selbst eine solche Grenze (NaN, ±Infinity, −1, 0, 0,5, 2), damit ein anderer Aufrufer sie nicht lockert. Der Workflow nutzt für smoke 0,49 statt 0,5 (0,5 ist jetzt unzulässig, die Anforderung an gültige Werte ist 46 Prozent der Wiederholungen).

## Hinweise

**H1 Feste Klassenlisten.** Browserlauf: `BROWSER_CLASSES` in `rules.ts`, `problemsOf` vergleicht Namen (fehlende, nicht erwartete und doppelte Klassen werden mit Namen genannt). Anwendung: `ClassListTests` hält die Klassen mit Ziel, die der Mixe und die der Sichtprüfungen als Liste im Test fest. Varianten: Klasse gestrichen, umbenannt, doppelt, zusätzlich.

**H2 Getrennte Grenzen.** `FAILURE_LIMIT` (5 Prozent) wird von keinem Profil gelockert, `emptyLimit` ist die Regel des Profils; der Anteil gültiger Werte ist `1 − 0,05 − emptyLimit` (bei 0,49 also 46 Prozent statt bisher 2). Tests: viele leere Antworten erlaubt, kein Ausfall mehr, ein Wert reicht nicht.

**H3 Früh endende Leser.** Die Klasse „Pipeline, deren letzte Stufe früh aufhört (`grep -q`, `grep -m`, `head`, `sed … q`, `awk … exit`), hinter einem Schreiber unter `pipefail`“ ist in allen `tools/**/*.sh` aufgezählt (der Scanner des Tests zählt nach der Behebung 15 Zeilen in 6 Dateien, 13 Einträge in `KNOWN_SAFE`; die frühere Zahl von 29 Stellen war nicht nachvollziehbar). Behoben, weil der Schreiber lang sein kann: `restore-check.sh` (die Zeile der Prüfung und `ready()`), `update-check.sh` (`dc logs … | grep -q` in der Warteschleife, die Liste der Fehlversuche), `lan.sh` (`tc … | awk … exit`). Als sicher mit Grund geführt (`KNOWN_SAFE` im Test, jede Zeile mit dem Grund, ein Eintrag, der keine Zeile mehr trifft, lässt den Test scheitern): ein kurzer Schreiber in einem Schreibvorgang (`curl` mit der Gesundheitsantwort, `printf`, `docker inspect`), die Pipes innerhalb von `restic_in` (die innere Bash hat kein `pipefail`) und `check-log.sh` (`set -eu`, kein `pipefail`). Der Test zeigt den Mechanismus für jede der fünf Formen (direkte Pipe scheitert, Variable gelingt) und dass ein kurzer Schreiber harmlos ist. **Nicht angefasst:** `deploy/backup/restore.sh` (`find … | head -n 1`, Betriebsskript des Produkts, außerhalb dieses Auftrags) und Skripte unter `.github/` und `deploy/`; sie sind im Test nicht erfasst. Das ist eine benannte Grenze (siehe unten).

**H4 Ausgabedatei.** `results/reference-content.json` entfernt, `/results/` in `.gitignore`.

**H5 Reste.** TODO.md (TASK-168, „Ursache unbekannt“) berichtigt, der Bericht nennt „drei von fünf Läufen“ an beiden Stellen, die Notiz „lower bound“ der Rohdatei ist als überholt benannt, die gleichzeitigen Anmeldungen der Messung selbst stehen in den Grenzen und bei den Hinweisen.

**H6 Reichweite der Beweise.** Der Browserabschnitt nennt fünf Grenzen (a) bis (e) der Beweise der Strecke.

**H7 Leere Sichten und Identität.** `classify_view` kennt `wanted` (gesuchte Kennung): „Suche Kennung“ (Eintrag mit dieser Kennung), „Anforderung Kennung“ (Projekt und Kennung) und „Schnellsuche mit Kennung“ (`direct.key`); ein Aufruf ohne `wanted` ist ein Fehler (`ValueError`), damit keine Klasse ungeprüft durchrutscht. „Portal Aktivität“: eine Liste von Zeilen mit ganzzahligem `number` und boolschem `unread`; ab dem ersten Eintrag der Organisation (beim Start gelesen oder von der Sitzung geschrieben) mindestens eine Zeile. Vorher darf die Liste leer sein (das ist ein gültiger Zustand, den das Werkzeug nicht erzwingen kann). „Tagvorschlag“: eine nicht leere Liste benannter Tags; die Suchtexte `TAG_QUERIES` passen alle auf den Referenzbestand (der alte Text „the“ konnte nie passen).

**H8 Bedingung 6.** Entscheidung 13 nennt beide Wege (anheben, oder Bedingung 6 so fassen, dass eine bestätigte Entwicklungsabhängigkeit sie nicht verletzt).

## Der Volllauf mit der Trefferregel (zu F2)

Alle fünf Klassen des Browserlaufs hatten in allen drei Strecken 0 Antworten ohne Treffer (je 210 Versuche), auch „Wiki ein Wort“ beim vollen Bestand (2.000 Wikiseiten); die Sorge aus dem Lauf mit 200 Seiten (5 von 52) bestätigt sich nicht. Die Tabellen des Berichts sind die dieses Laufs. Mail: 59,5 s p95 (größter Wert 61,3 s), SLA Eskalation: 51 s (40 Werte aus 20 Proben, alle 40 Stufen im Fenster gespeichert); beides gegen 120 Sekunden. Mix 45,14 / 24,42 / 15,37 / 10,40 / 4,67, 5.529 Aktionen, Fehler 0, Wiederherstellung 224 s bei 77 s Datenverlust. Das alte Ziel von 60 Sekunden hätte der p95 mit 59,5 s knapp eingehalten, der größte Wert lag darüber: auch dieser Lauf zeigt die Lage am Takt.

## Entscheidungen von Holger (22. Dezember 2026)

Ziele von Mailverarbeitung und SLA Eskalation sind 120 Sekunden p95 in `TARGETS_T15`, `docs/OPERATIONS.md`, den Berichten und `docs/DEMO.md`; die Abrufzeit bleibt bei 60 Sekunden. Punkt 15 steht als entschieden im Bericht. Tests: der Test des Profils fordert 120000 für beide Klassen.

## Gegenproben (Mutationen von Hand, jeweils ein Test rot)

M01 Grenze 0,5 zugelassen · M02 Prüfung der Grenze in `judgeClass` entfernt · M03 Ausfälle an die Grenze für leere Antworten gebunden · M04 Anteil gültiger Werte wieder `1 − 2·Grenze` · M05 fehlende Klasse nicht genannt · M06 unerwartete Klasse nicht genannt · M07 Klassenliste verkürzt · M08 Identität ignoriert `wanted` · M09 leere Aktivität nach dem ersten Eintrag gültig · M10 Zeilen der Aktivität ungeprüft · M11 Tagvorschlag immer gültig · M12 und M13 Ziele wieder 60 Sekunden · M14 Standard wieder 10 Proben · M15 Meldung verspricht zwei Beobachtungen · M16 Suchtext der Tagvorschläge ohne Treffer · M17 die alte Pipe in `restore-check.sh` · M18 die alte Pipe in `update-check.sh` · M19 die alte Pipe in `lan.sh`. Alle 19 erkannt.

## Grenzen und was nicht gelaufen ist

- Kein Mutationswerkzeug, keine ganzen Suiten (Absprache mit Holger vom 2. Dezember 2026); CI und die getrennte Prüfung laufen sie.
- `.github/workflows` und `deploy/` sind bei H3 nicht erfasst; `deploy/backup/restore.sh` hat `find … | head -n 1` hinter Schreibern mit meist einer Zeile und läuft ohne `pipefail`, kann den Fehler also nicht zeigen (Prüfung vom 22. Dezember 2026); die übrigen Workflows laufen ohne `pipefail`. Das ist ein Hinweis für eine eigene Aufgabe, nicht Teil dieses Auftrags (kein Produktverhalten).
- Die Prüfung der Portal Aktivität lässt vor dem ersten Eintrag eine leere Liste zu; ein Bestand ohne Gespräch bliebe unentdeckt, bis eine Sitzung antwortet.
- Das Skript `search-browser.mjs` selbst (Aufruf von `emptyShareOf`, `BROWSER_CLASSES`) ist durch Lesen, den Typecheck und den Lauf auf GitHub belegt, nicht durch einen Test mit Browser.
- Der Fehler der Anwendung bei gleichzeitiger Anmeldung eines Kontos (55P03 als 500) ist nicht behoben und nicht beauftragt.

## Getrennte Claude Prüfung (22. Dezember 2026)

Empfehlung annehmen (Bericht docs/REVIEW_TASK-169_CLAUDE.md). Befund F1 (nur Text) berichtigt: Verweis in DEMO.md auf `docs/measurements/task-169/`, Dauer des Auftrags „browser“ in DEMO.md und RELEASE.md als „25 bis 45 Minuten (zuletzt rund 25)“, Zählung „sechs Versuche“ in F1 oben. Hinweise: H1 (Aussage zu `deploy/` und die Zahl 29 in H3 berichtigt) und H4 (Satz zu den gleichen Paketzahlen im Container) in die Texte übernommen; H2 (Grenze 0,49 des Smoke Profils stammt aus der neuen Pflicht unter 0,5, nicht aus einer Messung), H3 (zwei Klassen mit Filtern ohne Trefferpflicht) und H5 bleiben benannte Grenzen ohne Auftrag.
