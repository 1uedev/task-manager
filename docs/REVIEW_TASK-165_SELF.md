# Eigene Gegenprüfung von TASK-165 vor dem Ergebnis PR

Gegenprüfung gegen den fertigen Stand, im Stil der Codex Berichte, gegen [REVIEW_TASK-163_PR-409.md](REVIEW_TASK-163_PR-409.md). Holgers Wahl: alles beheben als TASK-165. Der Produktcode ist nicht berührt; alle Befunde betreffen die Reichweite der Beweise im Prüfstand und die Texte. Die Läufe stehen in [REVIEW_TASK-165_RED_RUNS.md](REVIEW_TASK-165_RED_RUNS.md).

## Ergebnis

| Befund | Stand |
| --- | --- |
| F1 Fall ohne Gruppe, Rückweg über `first.getStatement()` | behoben: Partitionstest, Gruppe läuft nur in ihrer Testmethode (Prüfung des Stack und Haken nach jedem Test), drei neue Wege, alle 6272 Zellen ausgeführt; Reichweite der Wege über `first` benannt (744 von 1344) |
| F2 Aufschlüsselung 158 statt 230 | behoben im Text: volle Tabelle (20 Fälle, 115 je Zug) und die 230 Rohzeilen im Repository, tatsächliche Ausgaben der Gegenproben |
| F3 Reichweite der Aussagen zur Grenze F2 | behoben: Auswerter unterscheidet `z`, `q`, `b`, die Aussagen sind auf die gemessenen Fenster begrenzt |
| H1 Texte und Sprungidentität | behoben: Wortlaut berichtigt, Fall mit drei Ergebnissen, zwei Gegenproben |
| H2 Paarprüfung | behoben: drei isolierte Negativfälle mit je einer Gegenprobe |
| H3 Texte und Proben | behoben: Lauf 3 erklärt, Proben versioniert |

## F1: Klasse und Belege

Die Klasse: jeder Fall der Drahttabelle mal jede ausführende Gruppe, und jeder Rückweg, auf dem eine Anweisung ein Ergebnis wieder herausgibt. Aufgezählt vor jeder Aussage:

| Achse | Elemente | Beleg |
| --- | --- | --- |
| Fälle | 30 (die 29 von TASK-163 und der Fall mit drei Ergebnissen) | `cases()`, Breitentest |
| Gruppen | 6 (`TWO_STATEMENTS`, `SERVER_ERROR`, `PLAIN_OVERLOADS`, `PREPARED_TEXT`, `BATCH_AND_CALL`, `TWO_RESULTS`), jede mit ihrem Test und ihrem Filter | `enum Group`, `everyCaseOfTheTableBelongsToExactlyOneExecutingGroupAndEveryGroupHasItsTest` |
| Lagen | 112 | `PHASES` |
| Wege | 14 (die elf von TASK-163 und `getMoreResults(Modus)` über `first.getStatement()` je Modus) | `WAYS` |
| Züge | 4 | `MOVES` |
| Zellen | 112 mal 14 mal 4 = 6272, jede Gruppe vergleicht ihre ausgeführten Zellen mit der Sollzahl | `runGroup` |

Warum der Fall nicht lief: der Filter der Gruppe `PREPARED_TEXT` verlangte einen Text der Namen der Fälle und wählte `PreparedStatement.executeQuery(String) after keys` nicht. Der Partitionstest (erste Fassung: Gruppe zu Methode nur über Reflexion) zeigt auf main (roter Lauf in der RED_RUNS Datei) „belongs to 0 groups“. Er prüft außerdem, dass jede Gruppe nicht leer ist, ihre Testmethode mit `@Test` existiert (Reflexion) und die Summe der Sollzellen die Breite der Tabelle ergibt. Gegenproben: `T165-F1-case-without-group` (der Filter wählt den Fall wieder nicht), `T165-F1-group-cells-not-compared-with-the-width` (eine Gruppe überspringt die Lage `LATER`, die Zählung meldet es), `T165-F1-empty-result-without-first-row-read-as-consumed` und `T165-F1-getstatement-of-a-result-set-returns-the-raw-statement`.

Rückweg `first.getStatement().getResultSet()` nach `getMoreResults(int)`: drei neue Wege (`CLOSE_CURRENT_RESULT`, `KEEP_CURRENT_RESULT`, `CLOSE_ALL_RESULTS` je über das Statement des ersten Ergebnisses, das vor dem Sprung geholt wird, weil ein Schließmodus das erste Ergebnis schließt). Die Erwartung je Modus ist gemessen. Reichweite (Messung der getrennten Claude Prüfung mit einer Zählzeile, zurückgesetzt): von 1344 Zellen dieser Wege (112 Lagen, 4 Züge, 3 Modi) laufen 744 über `first.getStatement()` (248 je Modus); in 408 hat der Fall kein erstes Ergebnis (136 je Modus) und in 192 hat der Treiber es schon geschlossen (64 je Modus), dort ist der Weg derselbe wie `getMoreResults(Modus)` über das Statement des Falls und beweist nichts Neues. Der Weg, das Statement erst nach dem Sprung über `first` zu holen, ist kein eigener Weg: ein Schließmodus schließt das erste Ergebnis (`getStatement()` wirft dann 55000), bei `KEEP` ist er gleichwertig, solange der Aufzeichner dasselbe beobachtete Objekt herausgibt; das belegt die Gegenprobe am Aufzeichner. Eine Probe, die das Statement erst nach dem Sprung holt, ist ein äquivalenter Mutant (die beiden Anweisungen sind dasselbe beobachtete Objekt), der Eintrag wurde entfernt; der Weg ist über die Probe am Aufzeichner belegt (`getStatement` gibt die unbeobachtete Anweisung heraus, Fall wird rot).

Benannt und nicht erreicht: 15 Zellen nach der ersten Zeile (`UNREACHED`, acht `getGeneratedKeys()` ohne Schlüssel und sieben Sprünge des Falls mit zwei Ergebnissen und abgewiesenem Aufruf), 30 Züge, 30 einzeln beobachtete direkte Verweigerungen; der Breitentest vergleicht die Liste, nicht nur eine Zahl.

## F2: Aufschlüsselung

Die Tabelle der ersten Fassung hatte acht Fälle mit 158 Zeilen und las sich wie die Summe. Die vollständige Tabelle steht jetzt in REVIEW_TASK-163_RED_RUNS.md (20 Fälle, jeder Zug 115, beide 230), die Rohzeilen in REVIEW_TASK-163_UNREACHED_MAIN.txt (230 verschiedene Zeilen, geprüft mit `sort -u`). Die ausgegebenen Zeilen der Gegenproben von TASK-163 (15 Einträge, darunter `T163-F3-pairs-by-count-only` mit seinem erkannten Test `theProofOfTwoPairsRefusesAnEmptyWindowASinglePairAndTwoPairsOfTheSameText`) stehen in REVIEW_TASK-165_RED_RUNS.md im Abschnitt „Alle Gegenproben“. Ihre ursprünglichen Läufe (mut163.log, mut163b.log) waren nur gekürzt wiedergegeben; die neuen Läufe sind vollständig.

## F3: Reichweite der Aussagen

Gemessen wurde das Fenster jedes Falls, nicht nur seine Überschrift. Ergebnis je Aussage:

| Aussage | Reichweite nach der Messung |
| --- | --- |
| Der späte `0100E` liefert einen wirklich offenen Cursor | nur bei `executeQuery` mit zwei Anweisungen (Buchstabe `r`); bei `executeUpdate` und `executeLargeUpdate` eines Textes, der Zeilen liefert, ist das Ergebnis leer (`z`, Buchstabe `e`), es wird keine Fortsetzung behauptet |
| 22012 hat ein Ausführungsfenster | nur im ersten Aufbau; im zweiten (mit früherem offenem Cursor) ist das Fenster verworfen, belegt ist der Rückweg danach |
| `String[]` Überladungen | die drei Ausführungsfenster sind verworfen (die Aufrufe laufen, es gibt keinen Fehler), gemessen ist der Rückweg danach |
| 23505 | Ausführungsfenster verworfen, `next` danach gemessen |

Der Auswerter hat jetzt vier Buchstaben für den Ausgang eines Zugs: `r`, `s` (Zeile oder Ende kam vom Draht), `q` (lesbare Zeile ohne Draht), `b` (im Speicher gehaltenes Ende ohne Draht) und `e` nur für ein Ergebnis, das nie eine Zeile hatte (das vorbereitende `next()` lieferte `false`, die Zelle trägt `z`). Vorher stand `e` auch für „kein Draht“ und konnte `q` nicht von einem leeren Ergebnis trennen; ein Fall mit gepufferten Zeilen hätte als leer gegolten. Probiert an acht Mustern (`aReadableRowWithoutTheWireIsNotAnEmptyResult`: gepufferte drei Zeilen, `select 1`, `select 1 where false`, echter Cursor). Die Auswertung aller 112 Lagen bleibt unverändert grün, die Update Methoden sind also wirklich leere Ergebnisse. Gegenproben: `T165-F3-readable-row-without-the-wire-read-as-empty` und `T165-F3-end-of-rows-without-the-wire-read-as-empty`.

## H1 bis H3

- H1, Wortlaut: „fünf `P` Zellen mit `getMoreResults`“ ist berichtigt (vier, „fünf“ zählte `getGeneratedKeys` mit); wo das vorbereitende `next()` `false` liefert, trägt die Zelle `z` und der Messzug wird als Zug ohne gelesene erste Zeile benannt; die Sprungidentität trägt allein der Fall mit drei Ergebnissen (`T165-H1-jump-one-result-too-far-with-three-results`); das offen bleibende erste Ergebnis nach `KEEP_CURRENT_RESULT` hat eine eigene Gegenprobe (`T165-H1-keep-closes-the-first-result`); eine unbenannte nicht erreichte Zelle meldet der Breitentest (`T165-H1-unreached-cell-unnamed`); das Javadoc der Klasse sagt „BEFORE fehlt in 8 Fällen“ (3 ohne frühere Ausführung, 5 mit einem früheren Lesen bis zum Ende) statt der alten Allgemeinaussage.
- H2: `DescribeFlowTest.theProofOfPairsRefusesAnOutOfOrderDescribeADescribeOfAnotherSessionAndOneOfAnotherParseInstanceEachOnItsOwn` mit je einer Gegenprobe (`T165-H2-pair-order-not-checked`, `-pair-session-not-checked`, `-pair-instance-not-checked`).
- H3: Lauf 3 von TASK-162 ist in `REVIEW_TASK-162_SELF.md` erklärt (53 Einträge: 49 erkannt wie erwartet, 3 mit anderem ersten Test, 1 Kompilierfehler `T162-F1-check-ends-the-recording`, der erst in Lauf 4 erkannt wurde); die Läufe 1 und 2 sind benannt, ihre ID Listen liegen nicht mehr vor und werden nicht rekonstruiert; die Proben des Claude Teils (`ProbeT161ReviewTest`, `ProbeT162ReviewTest`) sind in `docs/probes/` versioniert (Dateiendung `.txt`, damit sie nicht gebaut werden).

## Benannte Grenzen

1. Die Bedingung „Reihenfolge“ der Paarprüfung ist nur über die Listenreihenfolge erreichbar, denn gleiche Parse Instanz bedingt sie schon; die Gegenprobe vertauscht daher die Liste.
2. In den `P` Zellen wird die Identität des Sprungs nicht allein geprüft; sie trägt nur der Fall mit drei Ergebnissen.
3. Es gibt keine eigene Zählprobe für `getStatement` des Aufzeichners außerhalb der Drahttabelle; belegt ist sie über die Gegenprobe `T165-F1-getstatement-of-a-result-set-returns-the-raw-statement`.
4. Die Vollsuiten und Browserdateien laufen nur in der CI und in der Codex Prüfung. Lokal liefen die berührten Klassen (`HeldStatementsRejectionOnTheWireTest` 13 Tests, `DescribeFlowTest` 9, `HeldStatementsRejectedExecutionTest` 6, `HeldStatementsRecordingTest` 18, `JdbcSurfaceTest` 14, `WireTapTest` 17).
5. Der Produktcode ist unverändert; keine Migration.

## Nachbesserung nach der getrennten Claude Prüfung

Die getrennte Prüfung ([REVIEW_TASK-165_CLAUDE.md](REVIEW_TASK-165_CLAUDE.md), Empfehlung nachbessern) fand F1 (Mittel), F2 und F3 (niedrig) und H1 bis H5. Behebung:

| Befund | Behebung |
| --- | --- |
| F1 Verdrahtung Gruppe zu Methode | `runGroup` prüft über den Stack, dass sie in der Methode läuft, die die Gruppe nennt (`group.test`); ein Haken nach jedem Test prüft unter dem Namen des Tests, dass seine Gruppe zu Ende gelaufen ist (leere Methode); `@Disabled` ist im Partitionstest ausgeschlossen. Gegenproben `T165-F1-group-test-runs-another-group` und `T165-F1-group-test-runs-nothing`. Die Sonderform „ein @ParameterizedTest“ wurde nicht gewählt, weil rund 70 ältere Einträge die sechs Methodennamen als erwarteten ersten roten Test tragen |
| F2 Rückfall der Wege über `first` | Zahlen genannt (744 von 1344, 408 ohne erstes Ergebnis, 192 geschlossen) in README, Javadoc und Selbstprüfung; der Weg nach dem Sprung ist als gleichwertig begründet, kein vierter Weg |
| F3 Ausgabe des roten Laufs | in REVIEW_TASK-165_RED_RUNS.md im Abschnitt „Ausgabe des roten Tests von T163-F3-pairs-by-count-only“ |
| H1 `e` mit `next:2` | `outcomeOfMove` ist eine reine Funktion mit Wahrheitstabelle (`theLetterOfAMoveFollowsTheWireAndTheStateOfTheFirstResultInEveryCombination`); `next:2` nach `z` ist `?` und ein Fehler, `isLast:false` nach `z` ist `e` (der `isLast()` eines leeren Ergebnisses ist `false`, die Prüfung hat das beim ersten Versuch gezeigt: sonst scheiterten 16 Fälle). Gegenprobe `T165-H1-row-after-an-empty-result-read-as-empty` |
| H2 Javadocs `WAYS`, `OWN_WAYS`, `Case.expected` | berichtigt (vierzehn Wege, sieben eigene und sieben abgeleitete) |
| H3 BEFORE Begründung | Javadoc nennt für `PreparedStatement.executeQuery() with two statements` den `execute()` des Zweier Textes mit ungelesenen Ergebnissen |
| H4 Zählung gegen Sollbreite | als nur gegen eine Änderung der Schleife wirksam benannt (README, Javadoc); unabhängig ist `PHASES = 112` |
| H5 alte Tests | wie im Abschnitt „Grenzen der Beweise“ der RED_RUNS Datei |

Die Gegenproben `T165-F3-*` ersetzen jetzt die Zeilen von `outcomeOfMove` und werden von der Wahrheitstabelle gefangen. Der Eintrag `T162-F1-readable-control-is-any-move` wurde auf die neue Stelle angepasst.
