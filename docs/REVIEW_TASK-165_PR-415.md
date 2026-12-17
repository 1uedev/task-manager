# Claude Schlussprüfung · TASK-165 · PR #415

**Empfehlung · Annehmen**, sobald die fünf Checks des PR grün sind (beim Prüfstand liefen sie noch). Die Befunde F1 bis F3 und die Hinweise H1 bis H3 meines Berichts [REVIEW_TASK-165_CLAUDE.md](REVIEW_TASK-165_CLAUDE.md) sind behoben, die Hinweise H4 und H5 sind richtig als Grenzen benannt. Ich habe keinen neuen Befund. Diese Prüfung ersetzt den Codex Lauf, weil Holger kein Codex Guthaben hat; sie ist eine getrennte Claude Prüfung, keine unabhängige zweite Instanz im Sinn von DEC-040.

Geprüft am 17. Dezember 2026 auf Stand `29fd140` (Branch `claude/project-thread-1shuz2`, Entwurf PR #415, Merge von main eingeschlossen) gegen meinen Bericht, den Brief `codex-pruefauftrag-task-165.md`, TODO.md TASK-165 und `docs/REVIEW_TASK-165_RED_RUNS.md`. Der Produktcode ist unverändert, keine Migration.

## Behebungen im Einzelnen

**F1 (Mittel), Verdrahtung Gruppe zu Testmethode: behoben.** Drei Schutzschichten: `runGroup` prüft per `StackWalker`, dass sie in der Methode läuft, die die Gruppe nennt; ein `@AfterEach` prüft nach jedem Test unter dessen Namen, dass seine Gruppe zu Ende gelaufen ist (leere Methode); der Partitionstest schließt `@Disabled` aus. Ich habe die Wirkung unabhängig geprüft: der Eingriff aus meinem Bericht (`runGroup(Group.PLAIN_OVERLOADS)` durch `runGroup(Group.SERVER_ERROR)`) ist jetzt rot unter dem Namen des Tests der Gruppe, die leere Methode ist rot, und eine eigene Probe mit `@Disabled` an einem Gruppentest macht den Partitionstest rot (`… is disabled ==> expected: <null> but was: <@org.junit.jupiter.api.Disabled("")>`, danach zurückgesetzt). Die Wahl gegen `@ParameterizedTest` ist begründet (rund 70 ältere Manifest Einträge tragen die sechs Methodennamen als erwarteten ersten roten Test) und ist als Abweichung von meinem Vorschlag in der Selbstprüfung genannt; sie ist gleichwertig, weil Zuordnung und Ausführung jetzt beide geprüft werden. Der Rückweg des Statements ist in der Selbstprüfung mit den Zahlen belegt (744 von 1344 Zellen über `first.getStatement()`, 408 ohne erstes Ergebnis, 192 geschlossen); die Begründung, dass das Holen des Statements nach dem Sprung kein eigener Weg ist (ein Schließmodus schließt das erste Ergebnis, bei `KEEP` gleichwertig), stimmt mit dem überein, was die Fälle zeigen.

**F2, Reichweite der Wege über `first`: behoben** (Zahlen in README, Javadoc und Selbstprüfung, Weg nach dem Sprung begründet statt ergänzt; das war eine der beiden Möglichkeiten meines Berichts).

**F3, Ausgabe des roten Laufs von `T163-F3-pairs-by-count-only`: behoben.** In RED_RUNS steht die Assertion (`an empty window proves nothing ==> expected: <false> but was: <true>`, Zeile 237), sie stimmt mit meinem eigenen Lauf überein.

**H1, `e` bei `next:2` nach `z`: behoben.** `outcomeOfMove` ist eine reine Funktion mit einer Wahrheitstabelle (`theLetterOfAMoveFollowsTheWireAndTheStateOfTheFirstResultInEveryCombination`); `next:2` nach `z` ist `?` und ein Problem, `isLast:false` nach `z` ist `e`. Die Selbstprüfung erklärt, warum `isLast()` eines leeren Ergebnisses `false` ist (die Prüfung zeigte es beim ersten Versuch an 16 Fällen). Die Tabelle deckt alle Kombinationen von Wire, `k`, `z` und `-` für die vier Buchstaben der Züge ab, ich habe sie gelesen.

**H2 (Javadocs `WAYS`, `OWN_WAYS`, `Case.expected`) und H3 (BEFORE für `PreparedStatement.executeQuery() with two statements`): behoben,** die Texte sagen jetzt vierzehn, sieben und sieben und nennen den `execute()` des Zweier Textes. **H4** steht als Satz in README und Selbstprüfung (unabhängig ist nur `PHASES = 112`), **H5** unverändert in „Grenzen der Beweise“.

## Läufe (selbst, gezielt)

- Backend gezielt auf PostgreSQL 16.15, Java 21, pgjdbc 42.7.13: `HeldStatementsRejectionOnTheWireTest` 14 Tests (vorher 13, dazu die Wahrheitstabelle), `DescribeFlowTest` 9, `HeldStatementsRejectedExecutionTest` 6, `HeldStatementsRecordingTest` 18, `JdbcSurfaceTest` 14, `WireTapTest` 17, alle grün.
- Gegenproben in einem sauberen Arbeitsbaum von `29fd140`, im Vordergrund: `T165-F1`, `T165-F3` (8 Einträge) und `T165-H1`, `T165-H2` (7 Einträge) alle erkannt, jeweils vom erwarteten Test als erstem, einschließlich der neuen `T165-F1-group-test-runs-another-group`, `T165-F1-group-test-runs-nothing` und `T165-H1-row-after-an-empty-result-read-as-empty`. Die erste Form von `…-runs-nothing` (`@AfterAll`, „other first failure“ mit leerem Namen) ist in RED_RUNS offen als ersetzt benannt.
- Repository: `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `python3 -m unittest tests.test_mutations` und `git diff --check origin/main...HEAD` ohne Befund; vorher auf `43b2147` `python3 -m unittest discover -s tests` mit 191 Tests grün.
- Nicht von mir gelaufen: Vollsuite des Backends (Docker basierte Tests gehen in dieser Umgebung nicht), Frontend und Browser (nicht berührt), die älteren Gegenproben außerhalb von `T165`. Die Wiederholung von 25 älteren Einträgen steht in RED_RUNS und ist von mir nicht wiederholt worden. Das übernimmt die CI.

## Hinweise ohne Pflicht

- Der `@AfterEach` und die Stack Prüfung sind nur für Gruppenmethoden dieser Klasse zuständig; wird die Klasse später um eine siebte Gruppe erweitert, schützt der Partitionstest (jeder Fall in genau einer Gruppe) und `getDeclaredMethod` die Verdrahtung weiter. Mehr ist nicht nötig.
- Das Javadoc von `WAYS` ist durch die Ergänzung etwas lang geraten, inhaltlich stimmt es.
