# Rote Läufe und Gegenproben von TASK-165

Alle Läufe gegen PostgreSQL 16.15 mit pgjdbc 42.7.13, in einem sauberen Arbeitsbaum des jeweiligen Stands, nur die Tests der berührten Klassen. Die Gegenproben liefen mit `python3 tools/mutations/run.py --ids ...` im Vordergrund, in Blöcken von höchstens elf Einträgen. Die vollen Ausgaben stehen unten, nicht gekürzt auf die Zusammenfassung.

## F1: der Fall, den keine Gruppe ausführte (roter Lauf auf main)

Stand main dcdfdf8 (nach TASK-163) mit dem neuen Partitionstest und den sechs Filtern der Gruppen wie in TASK-163 (die Gruppen nur als `enum Group` ausgedrückt):

```
Stand: main dcdfdf8 mit dem neuen Test und den Filtern der sechs Gruppen wie in TASK-163 (Gruppen als enum Group nur hinzugefügt)
Test: everyCaseOfTheTableBelongsToExactlyOneExecutingGroupAndEveryGroupHasItsTest
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0
org.opentest4j.AssertionFailedError: expected: <[]> but was: <[PreparedStatement.executeQuery(String) after keys belongs to 0 groups: []]>
```

Der Test ordnet jeden Fall aus `cases()` genau einer Gruppe zu. Auf dem alten Stand gehörte `PreparedStatement.executeQuery(String) after keys` zu keiner Gruppe; auf dem Stand von TASK-163 waren das 28 von 29 Fällen, 105 Lagen und 4620 Zellen ausgeführt, 176 Zellen nie. Mit der Behebung (der Filter `PREPARED_TEXT` wählt den Fall) ist der Test grün: 30 Fälle, 112 Lagen, 14 Wege, 4 Züge, 6272 Zellen, jede Gruppe vergleicht ihre ausgeführten Zellen mit der Sollzahl.

## F2: vollständige Aufschlüsselung der Reichweitenmessung auf main (bb61cc8)

Die Tabelle steht jetzt vollständig in [REVIEW_TASK-163_RED_RUNS.md](REVIEW_TASK-163_RED_RUNS.md) (20 Fälle, 115 Zeilen je Zug, 230 insgesamt) und die 230 Rohzeilen in [REVIEW_TASK-163_UNREACHED_MAIN.txt](REVIEW_TASK-163_UNREACHED_MAIN.txt). Die erste Fassung hatte nur die acht größten Fälle genannt (158 Zeilen).

Die zugehörigen Läufe der Gegenproben von TASK-163 stehen im Abschnitt „Alle Gegenproben von TASK-163 an den berührten Dateien“ dieser Datei. Die ausgegebenen Zeilen von `T163-F3-pairs-by-count-only` und der anderen vierzehn Einträge sind dort in voller Länge enthalten.

## F3 und H1: Auswerter und Sprung (Läufe der neuen Gegenproben)

Erster Lauf der zwölf `T165` Einträge (Stand der Zwischenversion, sieben davon in diesem Block, der Rest im zweiten Lauf):

```
T165-F1-case-without-group: caught (HeldStatementsRejectionOnTheWireTest#everyCaseOfTheTableBelongsToExactlyOneExecutingGroupAndEveryGroupHasItsTest)
T165-F1-group-cells-not-compared-with-the-width: other first failure (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T165-F1-first-statement-taken-after-the-jump: survived
T165-F1-empty-result-without-first-row-read-as-consumed: other first failure (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T165-H1-jump-one-result-too-far-with-three-results: caught (HeldStatementsRejectionOnTheWireTest#getMoreResultsReachesTheSecondResultOfTheExecutionAndItsCursorIsRefusedOrRecorded)
T165-H1-keep-closes-the-first-result: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T165-H1-unreached-cell-unnamed: caught (HeldStatementsRejectionOnTheWireTest#theTableHasTheNamedWidthAndOnlyTheNamedCellsDoNotReachTheMoveAfterTheFirstRow)
```

Auswertung des ersten Laufs:

- `T165-F1-first-statement-taken-after-the-jump` überlebte. Der Eintrag war ein äquivalenter Mutant: Das Ergebnis `first.getStatement()` gibt dieselbe beobachtete Anweisung zurück wie `subject.statement()`; wer die Anweisung erst nach dem Sprung holt, fällt bei einem geschlossenen ersten Ergebnis auf dieselbe Anweisung zurück. Der Eintrag wurde entfernt und durch `T165-F1-getstatement-of-a-result-set-returns-the-raw-statement` ersetzt, der den Aufzeichner ändert (`getStatement` gibt die unbeobachtete Anweisung zurück) und damit den Weg über `first.getStatement()` unterscheidet.
- Zwei Einträge waren erkannt, aber von einem anderen ersten Test als erwartet (der Test der Gruppe `PREPARED_TEXT` läuft vor den anderen); die Erwartung im Manifest wurde angepasst und der Eintrag danach neu ausgeführt.

Zweiter Lauf (Stand mit dem ersetzten Eintrag):

```
T165-F1-case-without-group: caught (HeldStatementsRejectionOnTheWireTest#everyCaseOfTheTableBelongsToExactlyOneExecutingGroupAndEveryGroupHasItsTest)
T165-F1-group-cells-not-compared-with-the-width: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T165-F1-empty-result-without-first-row-read-as-consumed: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T165-F1-getstatement-of-a-result-set-returns-the-raw-statement: other first failure (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T165-F3-readable-row-without-the-wire-read-as-empty: caught (HeldStatementsRejectionOnTheWireTest#aReadableRowWithoutTheWireIsNotAnEmptyResult)
T165-F3-end-of-rows-without-the-wire-read-as-empty: caught (HeldStatementsRejectionOnTheWireTest#aReadableRowWithoutTheWireIsNotAnEmptyResult)
T165-H2-pair-order-not-checked: caught (DescribeFlowTest#theProofOfPairsRefusesAnOutOfOrderDescribeADescribeOfAnotherSessionAndOneOfAnotherParseInstanceEachOnItsOwn)
T165-H2-pair-session-not-checked: caught (DescribeFlowTest#theProofOfPairsRefusesAnOutOfOrderDescribeADescribeOfAnotherSessionAndOneOfAnotherParseInstanceEachOnItsOwn)
T165-H2-pair-instance-not-checked: caught (DescribeFlowTest#theProofOfPairsRefusesAnOutOfOrderDescribeADescribeOfAnotherSessionAndOneOfAnotherParseInstanceEachOnItsOwn)
```

Letzter Lauf der angepassten Erwartungen (vier ältere Einträge, deren erster roter Test sich ändert, und der ersetzte Eintrag; alle erkannt, mit der Erwartung als erstem Test):

```
T162-F1-refusal-after-the-driver-call: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T162-F1-unrecorded-phase-records-early: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-keys-closed-by-close-current: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-keys-rewrite-unnamed: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T165-F1-getstatement-of-a-result-set-returns-the-raw-statement: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
```

## Alle Gegenproben von TASK-163 und älterer Aufgaben an den berührten Dateien

Die Einträge von `T157` bis `T163`, deren Datei oder Test `HeldStatementsRejectionOnTheWireTest`, `DescribeFlowTest` oder `HeldStatements` ist (68), dazu die zwei `T163-F2` an `HeldStatementsRejectedExecutionTest`. Alle 70 sind erkannt. Das sind die Ausgaben der Läufe (die vier Einträge mit anderem ersten Test hatten vor der Anpassung der Erwartung „other first failure“ und stehen im letzten Lauf oben als erkannt):

```
T157-C1-entry-check: caught (AssistApiTest#everyReadOfTheSourcesOfATicketRunsInOneRepeatableReadTransaction)
T157-C1-filter-only: caught (AssistApiTest#everyReadOfTheSourcesOfATicketRunsInOneRepeatableReadTransaction)
T157-F2-lock-proof: caught (AssistApiTest#aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt)
T158-F2.2-chain: caught (HeldStatementsLockTest#onlyTheLabelledBackendOfTheActionCountsAsWaiting)
T158-F2.2-pid-binding: caught (HeldStatementsLockTest#onlyTheLabelledBackendOfTheActionCountsAsWaiting)
T158-F2.3-batch-recording: caught (HeldStatementsRecordingTest#aBatchIsRecordedWithEveryStatementItRuns)
T158-F2.3-builder-observed: caught (HeldStatementsRecordingTest#aConnectionFromAConnectionBuilderIsObserved)
T158-F2.3-metadata-observed: caught (HeldStatementsRecordingTest#everyWayFromAResultSetOrTheMetadataBackToAStatementIsObserved)
T158-F2.3-metadata-result-set-refused: caught (HeldStatementsRecordingTest#whatCannotBeObservedFailsWhileRecording)
T158-F2.3-prepared-batch: caught (HeldStatementsRecordingTest#aBatchIsRecordedWithEveryStatementItRuns)
T158-F2.3-record-after-call: caught (HeldStatementsRecordingTest#aStatementTheServerRefusesIsRecordedToo)
T158-F2.3-result-set-statement: caught (HeldStatementsRecordingTest#everyWayFromAResultSetOrTheMetadataBackToAStatementIsObserved)
T158-F2.3-statement-recording: caught (HeldStatementsRecordingTest#aPlainStatementIsRecordedForEveryWayToRunIt)
T159-F2-array-unobserved: caught (JdbcSurfaceTest#anArrayOfTheDriverLeadsToNoUnobservedStatement)
T159-F2-cursor-unrefused: caught (JdbcSurfaceTest#theWritePathsOfAResultSetAndTheFetchOfACursorAreRefused)
T159-F2-metadata-unobserved: caught (JdbcSurfaceTest#aMetadataCallThatRunsAQueryIsRefusedBeforeTheDriverIsCalled)
T159-F2-text-unrecorded: caught (JdbcSurfaceTest#everyExecuteOverloadThatTakesATextIsRecordedOnEveryKindOfStatement)
T160-F1-c1-getresultset-without-opening: caught (HeldStatementsRecordingTest#aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable)
T160-F1-c1-opening-at-proxy: caught (HeldStatementsRecordingTest#theCursorOfAnExecutionBeforeTheRecordingIsRefusedOnEveryResultSetItsStatementHandsOutAgain)
T160-F1-c1-opening-cursor-always: caught (HeldStatementsRecordingTest#whetherAResultSetHoldsACursorIsDecidedWhenItIsMadeAndNotByALaterFetchSize)
T160-F1-c1-opening-never-set: caught (HeldStatementsRecordingTest#aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable)
T160-F1-c1-opening-set-once: caught (HeldStatementsRecordingTest#aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable)
T160-F1-cursor-fetchsize-live: caught (HeldStatementsRecordingTest#whetherAResultSetHoldsACursorIsDecidedWhenItIsMadeAndNotByALaterFetchSize)
T160-F1-cursor-generation-never-bumped: caught (HeldStatementsRecordingTest#aCursorOpenedUnderAnEarlierRecordingIsRefusedUnderALaterOneAndAResultWithoutACursorIsNot)
T160-F1-cursor-refusal-off: caught (HeldStatementsRecordingTest#aCursorOpenedBeforeTheRecordingIsRefusedAtEveryCallThatMovesItsPosition)
T160-F1-cursor-refusal-under-own-recording: caught (HeldStatementsRecordingTest#aCursorOpenedUnderTheRunningRecordingMayBeReadOnAndItsStatementIsRecordedOnce)
T160-F1-cursor-refusal-without-cursor: caught (HeldStatementsRecordingTest#aCursorOpenedUnderAnEarlierRecordingIsRefusedUnderALaterOneAndAResultWithoutACursorIsNot)
T161-F1-c1-failed-hook-not-called: caught (HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution)
T161-F1-c1-failure-always-replaces: caught (HeldStatementsRejectedExecutionTest#theCursorOfAPreparedStatementSurvivesTheRejectionOfExecuteQueryWithAText)
T161-F1-c1-failure-never-replaces: caught (HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution)
T161-F1-c1-held-results-not-captured: caught (HeldStatementsRejectedExecutionTest#theCursorOfAPreparedStatementSurvivesTheRejectionOfExecuteQueryWithAText)
T161-F1-opening-before-the-driver: caught (HeldStatementsRejectedExecutionTest#everyOverloadOfEveryExecutionMethodLeavesTheOpeningOfTheCursorAsTheDriverLeftTheResult)
T161-F1-opening-not-taken-after-batch: caught (HeldStatementsRejectedExecutionTest#anAcceptedBatchUnderTheRecordingTakesTheOpeningOfItsOwnAndNotTheOneOfTheEarlierCursor)
T161-F1-opening-taken-only-once: caught (HeldStatementsRecordingTest#aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable)
T162-F1-check-ends-the-recording: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T162-F1-getmoreresults-not-called: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T162-F1-getresultset-opening-dropped: caught (HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution)
T162-F1-positioning-without-isLast: caught (HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution)
T162-F1-positioning-without-next: caught (HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution)
T162-F1-readable-control-is-any-move: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T162-F1-refusal-after-the-driver-call: other first failure (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T162-F1-unheld-accepts-any-execute: caught (HeldStatementsRejectionOnTheWireTest#theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly)
T162-F1-unheld-any-recording-suffices: caught (HeldStatementsRejectionOnTheWireTest#theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly)
T162-F1-unheld-rewrite-unnamed: caught (HeldStatementsRejectionOnTheWireTest#theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly)
T162-F1-unrecorded-phase-records-early: other first failure (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T162-F1-wire-execute-text-unresolved: caught (HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution)
T162-F2-accepted-call-keeps-the-earlier-opening: caught (HeldStatementsRejectedExecutionTest#everyOverloadOfEveryExecutionMethodLeavesTheOpeningOfTheCursorAsTheDriverLeftTheResult)
T162-F2-callable-rewrite-unrecorded: caught (HeldStatementsRejectionOnTheWireTest#aFailingBatchWithKeysAndACallableWithAChangedOutTypeAreSafeToo)
T162-F3-close-keeps-the-statement: caught (DescribeFlowTest#aNameClosedAndParsedAgainIsAnotherStatement)
T162-F3-describe-against-the-whole-text: caught (DescribeFlowTest#theDriverParsesAndDescribesEachStatementOfATextWithSeveralStatementsAsTwoPairsWithTheirOwnTexts)
T162-F3-describe-ignores-connection: caught (DescribeFlowTest#theSameNameAndTextOnAnotherConnectionIsNotTheSameStatement)
T162-F3-describe-ignores-instance: caught (DescribeFlowTest#theUnnamedStatementTheNextParseReplacedIsNotTheOneTheDescribeResolvesTo)
T162-F3-describe-instance-unresolved: caught (DescribeFlowTest#theFlowThatIsADescribeIsGrantedOnceAndNothingElseInThatConnectionIsNeeded)
T162-F3-instance-not-counted: caught (DescribeFlowTest#theUnnamedStatementTheNextParseReplacedIsNotTheOneTheDescribeResolvesTo)
T162-F3-simple-query-keeps-the-unnamed-statement: caught (DescribeFlowTest#aSimpleQueryDestroysTheUnnamedStatementSoALaterDescribeResolvesToNothing)
T163-F1-first-after-close-all-read-as-open: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-first-row-after-the-recording-switch: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-getmoreresults-mode-not-called: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-getmoreresults-stops-too-far: caught (HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution)
T163-F1-keys-closed-by-close-current: other first failure (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-keys-opening-dropped: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-keys-rewrite-unnamed: other first failure (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-measured-move-after-refused-prep: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-prep-refusal-read-as-readable: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-window-starts-after-the-way: caught (HeldStatementsRejectionOnTheWireTest#aWayThatSendsAnExecuteBeforeItReturnsIsReportedBecauseTheWindowOpensBeforeTheWay)
T163-F2-null-int-array-unified: caught (HeldStatementsRejectedExecutionTest#theOutcomeTableIsLimitedToTheTextSignaturesOfPreparedAndCallableAndTheCallsItLeavesOutAreMeasured)
T163-F2-outcome-table-widened-to-plain-statement: caught (HeldStatementsRejectedExecutionTest#theOutcomeTableIsLimitedToTheTextSignaturesOfPreparedAndCallableAndTheCallsItLeavesOutAreMeasured)
T163-F3-literal-not-split-per-part: caught (DescribeFlowTest#aSemicolonInsideALiteralOfThePreparedTextSplitsBothSidesAlikeAndTheCountIsPerPart)
T163-F3-pairs-by-count-only: caught (DescribeFlowTest#theProofOfTwoPairsRefusesAnEmptyWindowASinglePairAndTwoPairsOfTheSameText)
T163-F3-parts-not-stripped: caught (DescribeFlowTest#theDriverParsesAndDescribesEachStatementOfATextWithSeveralStatementsAsTwoPairsWithTheirOwnTexts)
```

## Grenzen der Beweise

- Ein Eintrag zählt als erkannt, wenn der Baum ohne Änderung grün, der geänderte rot und der erwartete Test der erste rote ist. Die vier angepassten Erwartungen nennen den Test der Gruppe `PREPARED_TEXT`, weil die Gruppen jetzt in der Klasse stehen und JUnit die Methoden in einer festen, aber nicht der Quelltext Reihenfolge ausführt; der Test dieser Gruppe läuft deshalb vor den anderen, die dieselbe Zelle prüfen.
- Auf dem Stand von main (ohne die Gruppen) sind die Einträge `T165-F1-case-without-group` und die `T165-F3` nicht sinnvoll ausführbar, weil die Tests, die sie nennen, dort nicht existieren; der rote Nachweis auf main steht oben im Partitionstest, für F3 im Auswertertest `aReadableRowWithoutTheWireIsNotAnEmptyResult`, dessen alter Auswerter `q` und `b` als `e` führte (die zwei Gegenproben erzeugen genau diesen alten Wortlaut).
- Die Vollsuiten, die Browserdateien und die übrigen Gegenproben sind nicht ausgeführt; sie laufen in der CI und in der Codex Prüfung.

## Nachbesserung nach der getrennten Claude Prüfung (Läufe auf dem geänderten Stand)

### Ausgabe des roten Tests von `T163-F3-pairs-by-count-only` (F3 der Claude Prüfung, Regel 5)

Eintrag in einem sauberen Arbeitsbaum angewendet, `DescribeFlowTest` ausgeführt (PostgreSQL 16.15):

```
org.opentest4j.AssertionFailedError: an empty window proves nothing ==> expected: <false> but was: <true>
  DescribeFlowTest.theProofOfTwoPairsRefusesAnEmptyWindowASinglePairAndTwoPairsOfTheSameText:237
```

Dieselbe Ausgabe nannte die getrennte Prüfung unabhängig. Mit dem neuen Test der Paarprüfung scheitert der Lauf zusätzlich bei `theProofOfPairsRefusesAnOutOfOrderDescribeADescribeOfAnotherSessionAndOneOfAnotherParseInstanceEachOnItsOwn` (`[] ==> expected: <1> but was: <0>`).

### Gegenprobe der Gruppenverdrahtung (F1 der Claude Prüfung)

Probe der Prüfung, ohne den neuen Schutz: `runGroup(Group.PLAIN_OVERLOADS)` ersetzt durch `runGroup(Group.SERVER_ERROR)`, 13 Tests grün bei 3360 nicht ausgeführten Zellen. Mit dem Schutz (Stack Prüfung und Haken) ist derselbe Eingriff (`T165-F1-group-test-runs-another-group`) und die leere Methode (`T165-F1-group-test-runs-nothing`) rot, unter dem Namen des Tests der Gruppe.

### Läufe

Lauf der neuen und geänderten `T165` Einträge in zwei Teilen (15 Einträge in allen; der erste Teil wurde bei der Zeitgrenze von 590 Sekunden abgebrochen, die drei dort nicht mehr erreichten und der Eintrag `T165-F1-group-test-runs-nothing` mit seiner neuen Form des Hakens laufen im zweiten Teil; der Lauf `T165-F1-group-test-runs-nothing` des ersten Teils zeigt „other first failure“ mit leerem Testnamen, das war die erste Form des Hakens als `@AfterAll` und ist durch die Form unter dem Namen des Tests ersetzt):

```
T162-F1-readable-control-is-any-move: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T165-F1-case-without-group: caught (HeldStatementsRejectionOnTheWireTest#everyCaseOfTheTableBelongsToExactlyOneExecutingGroupAndEveryGroupHasItsTest)
T165-F1-group-test-runs-another-group: caught (HeldStatementsRejectionOnTheWireTest#theOverloadsOfAPlainStatementThatTheDriverRejectsBeforeItTouchesTheStatementLeaveTheEarlierCursorRefused)
T165-F1-group-test-runs-nothing: other first failure (HeldStatementsRejectionOnTheWireTest#)
T165-F1-group-cells-not-compared-with-the-width: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T165-F1-empty-result-without-first-row-read-as-consumed: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T165-F1-getstatement-of-a-result-set-returns-the-raw-statement: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T165-H1-jump-one-result-too-far-with-three-results: caught (HeldStatementsRejectionOnTheWireTest#getMoreResultsReachesTheSecondResultOfTheExecutionAndItsCursorIsRefusedOrRecorded)
```

Zweiter Teil:

```
T165-F1-group-test-runs-nothing: caught (HeldStatementsRejectionOnTheWireTest#aFailingBatchWithKeysAndACallableWithAChangedOutTypeAreSafeToo)
T165-H1-keep-closes-the-first-result: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T165-H1-unreached-cell-unnamed: caught (HeldStatementsRejectionOnTheWireTest#theTableHasTheNamedWidthAndOnlyTheNamedCellsDoNotReachTheMoveAfterTheFirstRow)
T165-F3-readable-row-without-the-wire-read-as-empty: caught (HeldStatementsRejectionOnTheWireTest#theLetterOfAMoveFollowsTheWireAndTheStateOfTheFirstResultInEveryCombination)
T165-F3-end-of-rows-without-the-wire-read-as-empty: caught (HeldStatementsRejectionOnTheWireTest#theLetterOfAMoveFollowsTheWireAndTheStateOfTheFirstResultInEveryCombination)
T165-H1-row-after-an-empty-result-read-as-empty: caught (HeldStatementsRejectionOnTheWireTest#theLetterOfAMoveFollowsTheWireAndTheStateOfTheFirstResultInEveryCombination)
T165-H2-pair-order-not-checked: caught (DescribeFlowTest#theProofOfPairsRefusesAnOutOfOrderDescribeADescribeOfAnotherSessionAndOneOfAnotherParseInstanceEachOnItsOwn)
T165-H2-pair-session-not-checked: caught (DescribeFlowTest#theProofOfPairsRefusesAnOutOfOrderDescribeADescribeOfAnotherSessionAndOneOfAnotherParseInstanceEachOnItsOwn)
T165-H2-pair-instance-not-checked: caught (DescribeFlowTest#theProofOfPairsRefusesAnOutOfOrderDescribeADescribeOfAnotherSessionAndOneOfAnotherParseInstanceEachOnItsOwn)
```

Wiederholung der älteren Einträge am geänderten Prüfstand (`T161-F1-c1`, `T162-F1`, `T163-F1`, `T163-F3-pairs`; 25 Einträge in 26 Zeilen, einer lief in zwei Blöcken, alle erkannt, drei Blöcke):

```
T163-F1-prep-refusal-read-as-readable: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-measured-move-after-refused-prep: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-first-row-after-the-recording-switch: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-getmoreresults-stops-too-far: caught (HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution)
T163-F1-first-after-close-all-read-as-open: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-keys-closed-by-close-current: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-keys-rewrite-unnamed: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-keys-opening-dropped: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-window-starts-after-the-way: caught (HeldStatementsRejectionOnTheWireTest#aWayThatSendsAnExecuteBeforeItReturnsIsReportedBecauseTheWindowOpensBeforeTheWay)
T162-F1-positioning-without-isLast: caught (HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution)
T162-F1-positioning-without-next: caught (HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution)
T162-F1-getresultset-opening-dropped: caught (HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution)
T162-F1-wire-execute-text-unresolved: caught (HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution)
T162-F1-unheld-accepts-any-execute: caught (HeldStatementsRejectionOnTheWireTest#theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly)
T162-F1-unheld-any-recording-suffices: caught (HeldStatementsRejectionOnTheWireTest#theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly)
T162-F1-unheld-rewrite-unnamed: caught (HeldStatementsRejectionOnTheWireTest#theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly)
T162-F1-refusal-after-the-driver-call: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-getmoreresults-mode-not-called: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T161-F1-c1-failure-never-replaces: caught (HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution)
T161-F1-c1-failed-hook-not-called: caught (HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution)
T162-F1-check-ends-the-recording: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T162-F1-readable-control-is-any-move: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T162-F1-getmoreresults-not-called: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T162-F1-unrecorded-phase-records-early: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F1-first-after-close-all-read-as-open: caught (HeldStatementsRejectionOnTheWireTest#aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused)
T163-F3-pairs-by-count-only: caught (DescribeFlowTest#theProofOfTwoPairsRefusesAnEmptyWindowASinglePairAndTwoPairsOfTheSameText)
```

Die übrigen älteren Einträge (`T157` bis `T160`, `T161` an anderen Klassen, `T162-F2`, `T162-F3`, `T163-F2`) berühren Dateien, die dieser Schritt nicht geändert hat; ihr Lauf steht im Abschnitt davor und wurde nicht wiederholt.
