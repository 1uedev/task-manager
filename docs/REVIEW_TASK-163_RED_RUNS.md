# Rote Läufe und Gegenproben von TASK-163

Alle Läufe gegen PostgreSQL 16.15 mit pgjdbc 42.7.13, in einem sauberen Arbeitsbaum des jeweiligen Standes, nur die Tests der berührten Klassen.

## F1: Reichweite der Drahttabelle auf main (bb61cc8)

Der Test von TASK-162 fängt die Verweigerung des vorbereitenden `rows.next()` und des gemessenen Zuges im selben `try`. Gemessen wurde mit einer Zeile Instrumentierung auf main (in der `next` Strecke der Zelle: der vorbereitende `next` wird in einen eigenen `try` gelegt und gibt `UNREACHED <Zug> <Zelle>` aus, wenn er verweigert wird, danach wird die Ausnahme unverändert weitergeworfen; der Lauf bleibt ansonsten gleich und ändert kein Ergebnis).

Ergebnis des Laufs (`HeldStatementsRejectionOnTheWireTest`, 8 Tests grün wie zuvor): Von 567 Zellen je Zug (81 Lagen mal sieben Wege) erreichten **115 Zellen für `next` und 115 für `isLast`** den Zug nach der ersten Zeile nie, weil schon der vorbereitende Zug verweigert wurde. Die Tabelle war für diese Zellen grün, weil „verweigert“ auch dort erwartet wurde, wo die Verweigerung vom vorbereitenden Zug kam. Die Zellen nach Fall:

| Fall | nicht erreichte Zellen (beide Züge) |
| --- | --- |
| PreparedStatement with two results and a rejected call | 30 |
| Statement with two results and the first kept | 28 |
| PreparedStatement.executeQuery(String) | 24 |
| PreparedStatement with two results | 20 |
| PreparedStatement.executeQuery() with two statements | 20 |
| Statement.executeQuery with two statements | 20 |
| Statement.execute(sql, String[]) | 8 |
| Statement.executeLargeUpdate of a text that returns rows | 8 |

Die vollständige Liste der 230 Zeilen hat die Form `UNREACHED isLast Statement.executeQuery with two statements / SAME / getResultSet / isLast`.

Im Stand von TASK-163 gibt es dafür zwei Fenster je Zelle (Weg mit vorbereitendem Zug, dann nur der Messzug), die erste Zeile wird vor dem Umschalten der Aufzeichnung geholt, wo der Fall es erlaubt, und nur 12 (Weg, Lage, Fall) Zellen (24 Zug Zellen) können den Messzug nach der ersten Zeile nicht erreichen, weil das Ergebnis schon vor der Aufzeichnung offen war und bei Zeile 0 den vorbereitenden Zug nicht übersteht. Sie tragen den Buchstaben `P`, die Zahl steht in `theTableHasTheNamedWidthAndOnlyTheNamedCellsDoNotReachTheMoveAfterTheFirstRow`.

Zwei Versuche, die Lücke durch eine Veränderung des Aufzeichners rot zu bekommen, schlugen fehl und sind keine Belege: „`next` wird bei Zeile 0 nicht verweigert“ ließ den alten Test (8 Tests, 6 Fehler) wie den neuen (9 Tests, 6 Fehler) rot werden, und „`isLast` nur bei Zeile 0 verweigert“ ebenso. Der Aufzeichner ist an den nicht erreichten Zellen richtig (nach der Messung auch in allen neuen Zellen); F1 ist darum ein Befund zur Reichweite des Nachweises. Nach Regel 1 stehen hier die benannte Begründung und die Gegenproben `T163-F1-*` in der Tabelle unten.

## F3: der alte Mehrteiler Test akzeptiert, was er nicht darf

Der alte Test verlangte gleiche Zahlen von `P`, `D` und gewährten Teilen. Die Gegenprobe `T163-F3-pairs-by-count-only` setzt diese Prüfung in `pairProblems` wieder ein: die Negativfälle (leeres Fenster, einzelnes Paar, zwei Paare gleichen Textes, Paar ohne eigenes `D`, dritter Text) werden dann nicht mehr beanstandet, `theProofOfTwoPairsRefusesAnEmptyWindowASinglePairAndTwoPairsOfTheSameText` ist rot.

## F2: benannte Grenze

Kein roter Lauf, weil das Verhalten stimmt; die Grenze steht als Test (`theOutcomeTableIsLimitedToTheTextSignaturesOfPreparedAndCallableAndTheCallsItLeavesOutAreMeasured`), die Gegenproben `T163-F2-*` machen ihn rot.

## Gegenproben

Selektor: `python3 tools/mutations/run.py --ids T163-` wählt die 15 Einträge der Tabelle; gelaufen in mehreren Läufen in sauberen Arbeitsbäumen (7d5d224, die zwei Einträge nach der getrennten Prüfung in f0ab7f6) (der erste durch den Neustart der Arbeitsumgebung unterbrochen und wiederholt). Ältere Einträge, die der Umbau berührt: `T162-F1-readable-control-is-any-move`, `T162-F1-getmoreresults-not-called` (jetzt nur die parameterlose Form), `T162-F2-callable-rewrite-unrecorded`, `T162-F3-describe-against-the-whole-text`, alle erkannt.

| ID | erster roter Test |
| --- | --- |
| `T163-F1-prep-refusal-read-as-readable` | `aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused` |
| `T163-F1-measured-move-after-refused-prep` | `aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused` |
| `T163-F1-first-row-after-the-recording-switch` | `aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused` |
| `T163-F1-getmoreresults-stops-too-far` | `aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution` |
| `T163-F1-first-after-close-all-read-as-open` | `aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused` |
| `T163-F1-keys-closed-by-close-current` | `theOverloadsOfAPlainStatementThatTheDriverRejectsBeforeItTouchesTheStatementLeaveTheEarlierCursorRefused` |
| `T163-F1-keys-rewrite-unnamed` | `theOverloadsOfAPlainStatementThatTheDriverRejectsBeforeItTouchesTheStatementLeaveTheEarlierCursorRefused` |
| `T163-F1-keys-opening-dropped` | `aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused` |
| `T163-F3-pairs-by-count-only` | `theProofOfTwoPairsRefusesAnEmptyWindowASinglePairAndTwoPairsOfTheSameText` |
| `T163-F3-parts-not-stripped` | `theDriverParsesAndDescribesEachStatementOfATextWithSeveralStatementsAsTwoPairsWithTheirOwnTexts` |
| `T163-F3-literal-not-split-per-part` | `aSemicolonInsideALiteralOfThePreparedTextSplitsBothSidesAlikeAndTheCountIsPerPart` |
| `T163-F2-outcome-table-widened-to-plain-statement` | `theOutcomeTableIsLimitedToTheTextSignaturesOfPreparedAndCallableAndTheCallsItLeavesOutAreMeasured` |
| `T163-F2-null-int-array-unified` | `theOutcomeTableIsLimitedToTheTextSignaturesOfPreparedAndCallableAndTheCallsItLeavesOutAreMeasured` |
| `T163-F1-window-starts-after-the-way` | `aWayThatSendsAnExecuteBeforeItReturnsIsReportedBecauseTheWindowOpensBeforeTheWay` |
| `T163-F1-getmoreresults-mode-not-called` | `aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused` |

Alle 15 Einträge werden erkannt, ebenso die vier älteren (`T162-F1-getmoreresults-not-called` zuletzt in f0ab7f6). Nach der getrennten Prüfung kamen `T163-F1-window-starts-after-the-way` und `T163-F1-getmoreresults-mode-not-called` dazu (die Probemutanten M1 und M3 der Prüfung blieben ohne Eintrag). `T163-F1-close-all-read-as-keep` überlebte beim ersten Lauf (die Buchstaben der beiden Wege sind in allen Fällen gleich, die Probe war gleichwertig) und wurde durch `T163-F1-first-after-close-all-read-as-open` ersetzt. Beim ersten Eintrag wich der erste rote Test dreimal von der Erwartung ab (die Erwartung im Manifest ist berichtigt). Der Lauf der älteren Einträge wurde einmal durch den Neustart der Arbeitsumgebung unterbrochen, ein Zwischenstand der Mutation im Arbeitsbaum wurde mit `git checkout` zurückgenommen und der Lauf wiederholt.
