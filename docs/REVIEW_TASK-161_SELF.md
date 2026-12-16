# Eigene Gegenprüfung von TASK-161 vor dem Ergebnis PR

Gegenprüfung gegen den fertigen Stand, im Stil der Codex Berichte, gegen [REVIEW_TASK-160_PR-403.md](REVIEW_TASK-160_PR-403.md). Holger hat entschieden: F1 und F3 beheben, F2 und F4 als benannte Grenzen mit je einem Test festhalten, H1 bis H4 als Textkorrekturen und Nachweise mitnehmen. Der Produktcode ändert sich nicht, es gibt keine Migration.

Vorgehen: Jeder behobene Befund wurde zuerst als Test geschrieben und auf dem Stand von main rot gesehen (F1: [docs/REVIEW_TASK-161_RED_RUNS.md](REVIEW_TASK-161_RED_RUNS.md), F3: zwei rote Fälle der Buchführung vor der Änderung). Je Befund ist die Klasse aus der Quelle aufgezählt, bevor ein Satz mit „alle“, „nur“ oder „jede“ geschrieben wurde. Die Gegenproben sind wirklich gelaufen, in einem sauberen Arbeitsbaum des Commits.

## Ergebnis

F1 und F3 sind behoben, F2 und F4 stehen als benannte Grenzen in README, Regel und Test, H1 bis H3 sind Textkorrekturen, H4 ist mit Gegenproben und Ergebnisliste belegt. Was diese Prüfung selbst fand:

- **S1, der Durchlauf allein fängt F1 nicht.** Die neue Familie `PreparedStatement(cursor opened before recording)` lief auch auf der alten Fassung von `HeldStatements` grün (geprüft mit der Fassung von main). Der Nachweis liegt deshalb in der eigenen Klasse `HeldStatementsRejectedExecutionTest`, die Familie bleibt als Abdeckung der Methoden und ist durch `T161-F1-sweep-prepared-family-dropped` festgehalten.
- **S2, drei Gegenproben überlebten beim ersten Lauf.** (a) `T161-F1-opening-not-taken-after-batch`: kein Test prüfte, dass ein angenommener `executeBatch` die ausstehende Öffnung übernimmt; neuer Test `anAcceptedBatchUnderTheRecordingTakesTheOpeningOfItsOwnAndNotTheOneOfTheEarlierCursor`. (b) `T161-F3-describe-text-unchecked`: der Namensvergleich machte den Textvergleich unsichtbar, solange kein Name mit zwei Texten vorkam; neuer Fall `P(S_1, Text), P(S_1, anderer), D(S_1, anderer)`. (c) `T161-F3-describe-unknown-skipped`: der Eintrag ersetzte zuerst die falsche Zeile (die allgemeine Prüfung auf `UNKNOWN`, die ein `D` nie erreicht, also ein gleichwertiger Eintrag); er ersetzt jetzt die eigene Prüfung des `D`, und der Test verlangt zusätzlich den Wortlaut der Verletzung.
- **S3, vier ältere Einträge verloren ihren Ersatztext** durch die Umschreibung (`T160-H4-describe-without-flow`, `T160-H4-describe-ignores-bind`, `T160-F1-c1-opening-set-once`, `T160-F1-c1-opening-never-set`). Sie sind auf den neuen Code mit derselben Absicht umgestellt und mit gelaufen; `run.py --check` meldet nichts mehr.
- **S4, die Aussage „der Treiber benennt Anweisungen nur einmal“ ist nicht belegt.** Die Tests sahen keine Wiederverwendung eines benannten Anweisungsnamens, ein Beweis aus dem Treiber liegt nicht vor. Sie steht deshalb als Teil der benannten Grenze F2, nicht als Zusage.
- **S5, die erste Behebung von F1 war eine Regression (C1 der getrennten Prüfung).** Die Öffnung wurde nur nach einem Aufruf ohne Ausnahme übernommen. pgjdbc führt aber manche Aufrufe aus und wirft danach (zwei Anweisungen in einem Text, 0100E) und lässt das neue Ergebnis mit offenem Cursor stehen; es trug dann die Öffnung der vorigen Ausführung, und ein späteres `next()` lief unverweigert und unaufgezeichnet über den Draht (auf main war es verweigert). Die Behebung vergleicht nach einer Ausnahme die Ergebnisse des echten Objekts vor und nach dem Aufruf (`getResultSet`, `getGeneratedKeys` mit Spalten) und übernimmt die Öffnung nur, wenn der Treiber sie ersetzt hat. Roter Test zuerst: [docs/REVIEW_TASK-161_RED_RUNS.md](REVIEW_TASK-161_RED_RUNS.md). Ungetestet bleibt ein Ersatz allein von `getGeneratedKeys` mit Spalten nach einer Ausnahme (kein Weg dahin über den Treiber gefunden); die Prüfung ist dafür gebaut, belegt ist sie nur für `getResultSet`.
- **S6, der Nachweis zu F1 deckte die Klasse nicht (C2).** Die Matrix hatte nur `getResultSet`, nur `PreparedStatement` und `CallableStatement`, und keinen Draht. Neu: `HeldStatementsRejectionOnTheWireTest` (Draht, `Statement`, `PreparedStatement`, `CallableStatement`, alle Wege: `getResultSet`, `getGeneratedKeys`, das erste Ergebnis, `getStatement().getResultSet`, `getMoreResults`, die Ablehnungsarten 42809, 0A000, 0100E und ein Serverfehler). Die Matrix kennt jetzt auch Überladungen, die der Treiber ausführt und dann abweist, und prüft sie am Draht.
- **S7, README und Manifest waren an drei Stellen überholt (C3 bis C5).** Der TASK-160 Satz „ein veralteter Eintrag macht keine falsche Aussage“ ist ersetzt, die Richtung je Fall der Grenze F2 steht im README (Close sicher, zweites `Parse` und `DECLARE` unsicher), die drei ausgemusterten Einträge von TASK-160 tragen den Satz zur nicht bewiesenen Gleichwertigkeit in `retired_note`, und der lokale Pfad ist durch ein Dokument im Repository ersetzt.

## F1: abgewiesene Ausführung ersetzt die Öffnung des alten Ergebnisses

Ursache: `HeldStatements` setzte die neue Öffnung (Aufzeichnung und Cursor) vor dem Aufruf des Treibers. Eine vom Treiber abgewiesene Ausführung (SQLSTATE 42809 bei `executeQuery(String)` an einer vorbereiteten Anweisung) stand dann für die Ausführung, die den Cursor geöffnet hatte. Behebung: Die Öffnung wird zuerst ausstehend gemerkt und erst nach dem fehlerfreien Aufruf übernommen.

| Variante der Klasse | Beleg |
| --- | --- |
| Reproduktion des Berichts: `executeQuery(String)` an `PreparedStatement`, danach `getResultSet`, `getStatement().getResultSet`, das erste Ergebnis | `HeldStatementsRejectedExecutionTest.theCursorOfAPreparedStatementSurvivesTheRejectionOfExecuteQueryWithAText`; `T161-F1-opening-before-the-driver` |
| jede Überladung jeder Ausführungsmethode mit Text (`execute`, `executeQuery`, `executeUpdate`, `executeLargeUpdate`, mit Schlüsselwahl) an `PreparedStatement` und `CallableStatement`, per Reflexion aufgezählt | `everyRejectedOverloadOfEveryExecutionMethodLeavesTheOpeningOfTheCursorAsItWas` (Prüfung, dass die vier Textüberladungen wirklich abgewiesen wurden) |
| Cursor vor jeder Aufzeichnung, unter einer früheren, unter der laufenden | dieselbe Methode, drei Lagen; unter der laufenden bleibt der Cursor lesbar, sonst verweigert |
| Weg, auf dem das alte Ergebnis wieder herausgegeben wird: `getResultSet`, `getGeneratedKeys`, `getStatement().getResultSet`, das erste Ergebnis selbst | die drei Tests der Klasse; das Durchlaufen der Wege in `navigate` des Durchlaufs |
| Schlüssel einer Ausführung vor der Aufzeichnung (`getGeneratedKeys`) | `theKeysOfAnExecutionBeforeTheRecordingSurviveTheRejectionToo` |
| Fehler des Servers nach dem Schließen des alten Ergebnisses: nichts mehr fortzusetzen | `aRejectionAfterTheDriverClosedTheOldResultLeavesNothingToContinue` |
| ein Aufruf, den der Treiber ausführt und danach abweist (zwei Anweisungen in einem Text, 0100E), für `Statement` und `PreparedStatement`, unter der laufenden und unter einer späteren Aufzeichnung | `HeldStatementsRejectionOnTheWireTest.aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution`, `thePreparedStatementOfTwoStatementsDoesTheSame` (am Draht); `T161-F1-c1-failure-never-replaces`, `T161-F1-c1-failed-hook-not-called` |
| Serverfehler nach der ersten Anweisung, plain `Statement` mit `int[]` und `String[]` (0A000), `getMoreResults` nach Abweisung, `CallableStatement` | die übrigen Tests von `HeldStatementsRejectionOnTheWireTest`; Abgrenzung nach beiden Seiten: `T161-F1-c1-failure-always-replaces`, `T161-F1-c1-held-results-not-captured` |
| die Gegenseite: ein angenommener Aufruf (Ausführung, Batch) übernimmt die Öffnung | `HeldStatementsRecordingTest.aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable`, `anAcceptedBatchUnderTheRecordingTakesTheOpeningOfItsOwnAndNotTheOneOfTheEarlierCursor`; `T161-F1-opening-taken-only-once`, `T161-F1-opening-not-taken-after-batch` |
| die Familie im Durchlauf über alle JDBC Methoden | `JdbcSurfaceTest.noMethodOfAnyJdbcInterfaceRunsSqlUnseenOrHandsOutAnUnobservedObject`; `T161-F1-sweep-prepared-family-dropped` (siehe S1: fängt F1 nicht allein) |

Nicht erfasst: ein Treiberobjekt, das vor der Aufzeichnung ausgepackt wurde (bleibt die benannte Ausnahme aus TASK-160).

## F3: Describe nur für die Anweisung, die das `P` benennt

Ursache: Die Ausnahme verglich nur den Text. Behebung: `describedAfter` verlangt ein späteres `D`, dessen Ziel genau `S:` und der Name des `P` ist und dessen Text der des `P` ist; ein `D` mit `UNKNOWN` ist immer eine eigene Verletzung.

| Variante | Beleg |
| --- | --- |
| Kontrolle: `P(S_2), D(S_2)` | `aDescribeIsGrantedOnlyForTheStatementItsParseNamesAndOnlyWhenTheDescribeFollowsTheParse` |
| gleicher Text, anderer Name: `P(S_2), D(S_1)` | derselbe Test; `T161-F3-describe-of-any-statement` |
| `D` vor dem `P`: `D(S_1), P(S_2)` und `D(S_2), P(S_2)` | derselbe Test; `T161-F3-describe-before-the-parse` |
| mehrere Describes in einem Aufruf, gekreuzte Reihenfolge | derselbe Test |
| derselbe Name mit zwei Texten | derselbe Test (neuer Fall); `T161-F3-describe-text-unchecked` |
| ein einzelnes `D` mit `UNKNOWN`, auch neben einem `P` | derselbe Test (Wortlaut der Verletzung); `T161-F3-describe-unknown-skipped` |
| Portal Describe `P:` ist kein Describe einer Anweisung | derselbe Test |
| ältere Fälle (Flag allein, `Q`, `B`, `E` mit gleichem Text, Methode ohne Describe) | `aDescribeIsGrantedFromTheFlowOfTheProtocolAndNeverFromTheFlagAndTheTextAlone`; `T160-H4-describe-without-flow`, `T160-H4-describe-ignores-bind` |
| der Durchlauf über alle Methoden mit der neuen Regel | `JdbcSurfaceTest.noMethodOfAnyJdbcInterfaceRunsSqlUnseenOrHandsOutAnUnobservedObject` (grün, kein neuer Verstoß) |

## F2 und F4: benannte Grenzen, nach Holgers Entscheidung

- **F2.** Die Messung liest nur Nachrichten des Clients. Ein abgelehntes `Parse` (42P05) lässt im Modell den gesendeten Text, `Close` einer Anweisung vergisst im Modell Portale, die der Server in einer offenen Transaktion behält (dann `UNKNOWN`, eine Verletzung, also die sichere Richtung), ein gleichnamiges SQL Portal aus `DECLARE` nach einem Transaktionswechsel ist nicht nachgebildet. Festgehalten in `WireTapTest.theSessionModelFollowsWhatTheClientSentAndNeverWhatTheServerAnswered`; `T161-F2-model-first-parse-wins` fängt eine Änderung des Modells. Nicht geschlossen: ob der Treiber einen benannten Anweisungsnamen je wiederverwendet.
- **F4.** Der Plan Vergleich arbeitet mit dem einfachen Namen. Eine stabile Anwendungsfunktion `random()`, im Text genannt, verdeckt `pg_catalog.random()` hinter einer Sicht. Festgehalten in `ReadsContinuedLiteralsTest.aStableApplicationFunctionWithTheNameOfAVolatileSystemFunctionHidesItFromThePlanCheckWhichIsANamedLimit` (die Sicht allein wird gemeldet); `T161-F4-plan-check-removes-nothing`.

## H1 bis H4

- **H1.** Der Satz „antwortet in jedem Zustand 404“ gilt im Vertrag nur noch für einen nicht erfolgreich beendeten Lauf eines anderen Objekts; für einen erfolgreichen Lauf mit beschädigtem, noch gültigem Vorschlag verweist er auf die Reihenfolge (500 oder 404). Am Wiki Ergebnis dasselbe. `frontend/src/api/generated/assist.d.ts` ist mit `openapi-typescript` neu erzeugt, `AssistContractTest` ist grün.
- **H2.** README: Aufrufe aus Vorgaben sind sichtbar, wenn der Plan den Namen zeigt (`nextval` einer ausgelassenen Identity Spalte); `VOLATILE` ist eine Katalogklasse und keine Zusage eines Schreibzugriffs (`random()`).
- **H3.** Javadoc von `TypeLookup.is`: „normalisierte Vorlagen für den gebundenen Treiber“, ohne Aussage zur Herkunft des SQL.
- **H4.** Die Nummern in Regel 7 und Abnahmekriterium 2 nennen den Lauf und seine Quelle: diese Datei. Zur Gleichwertigkeit der ausgemusterten Einträge von TASK-160 (`T160-F1-account-unknown-accepted`, `T160-H4-describe-by-simple-query`): Die Selbstprüfung von TASK-160 nannte die vollständigen Änderungstexte nicht, die Gleichwertigkeit für die Zusage „immer“ ist damit nicht bewiesen und bleibt für Codex offen. Der Eintrag `T161-F3-describe-unknown-skipped` deckt die Verzweigung für `UNKNOWN` bei `D` jetzt ab; die Ausmusterung selbst bleibt unverändert.

## Gegenproben

Läufe: `tools/mutations/run.py --ids T161- T160-H4-describe-without-flow T160-H4-describe-ignores-bind T160-F1-c1-opening-set-once T160-F1-c1-opening-never-set` in einem sauberen Arbeitsbaum, PostgreSQL 16.15, danach die drei überlebenden Einträge mit nachgeschärften Tests einzeln; nach der getrennten Prüfung `--ids T161-F1 T158-F2.3-record-after-call T160-F1-c1` (alle Einträge der Öffnung, 14 Einträge: 8 `T161-F1`, 1 `T158-F2.3-record-after-call`, 5 `T160-F1-c1`). Manifest: **326 aktive, 24 ausgemusterte** Einträge (14 neue `T161-`, keine neu ausgemustert; vier ältere Einträge von TASK-160 und `T158-F2.3-record-after-call` sind auf den umgeschriebenen Code umgestellt). Quelle der Ergebnisse: dieser Lauf, kein CI Lauf (die CI prüft nur das Manifest).

| ID | erster fehlgeschlagener Test | Ergebnis |
| --- | --- | --- |
| T161-F1-opening-before-the-driver | HeldStatementsRejectedExecutionTest#theCursorOfAPreparedStatementSurvivesTheRejectionOfExecuteQueryWithAText | gefangen |
| T161-F1-opening-taken-only-once | HeldStatementsRecordingTest#aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable | gefangen |
| T161-F1-opening-not-taken-after-batch | HeldStatementsRejectedExecutionTest#anAcceptedBatchUnderTheRecordingTakesTheOpeningOfItsOwnAndNotTheOneOfTheEarlierCursor | gefangen (nach S2) |
| T161-F1-sweep-prepared-family-dropped | JdbcSurfaceTest#noMethodOfAnyJdbcInterfaceRunsSqlUnseenOrHandsOutAnUnobservedObject | gefangen |
| T161-F3-describe-of-any-statement | JdbcSurfaceTest#aDescribeIsGrantedOnlyForTheStatementItsParseNamesAndOnlyWhenTheDescribeFollowsTheParse | gefangen |
| T161-F3-describe-text-unchecked | derselbe Test | gefangen (nach S2) |
| T161-F3-describe-before-the-parse | derselbe Test | gefangen |
| T161-F3-describe-unknown-skipped | derselbe Test | gefangen (nach S2) |
| T161-F2-model-first-parse-wins | WireTapTest#theSessionModelFollowsWhatTheClientSentAndNeverWhatTheServerAnswered | gefangen |
| T161-F4-plan-check-removes-nothing | ReadsContinuedLiteralsTest#aStableApplicationFunctionWithTheNameOfAVolatileSystemFunctionHidesItFromThePlanCheckWhichIsANamedLimit | gefangen |
| T161-F1-c1-failure-never-replaces | HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution | gefangen |
| T161-F1-c1-failure-always-replaces | HeldStatementsRejectedExecutionTest#theCursorOfAPreparedStatementSurvivesTheRejectionOfExecuteQueryWithAText | gefangen |
| T161-F1-c1-failed-hook-not-called | derselbe Test wie `failure-never-replaces` | gefangen |
| T161-F1-c1-held-results-not-captured | HeldStatementsRejectedExecutionTest#theCursorOfAPreparedStatementSurvivesTheRejectionOfExecuteQueryWithAText | gefangen |
| T158-F2.3-record-after-call (umgestellt) | HeldStatementsRecordingTest#aStatementTheServerRefusesIsRecordedToo | gefangen |
| T160-H4-describe-without-flow (umgestellt) | JdbcSurfaceTest#aDescribeIsGrantedFromTheFlowOfTheProtocolAndNeverFromTheFlagAndTheTextAlone | gefangen |
| T160-H4-describe-ignores-bind (umgestellt) | derselbe Test | gefangen |
| T160-F1-c1-opening-set-once (umgestellt) | HeldStatementsRecordingTest#aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable | gefangen |
| T160-F1-c1-opening-never-set (umgestellt) | derselbe Test | gefangen |

Von den älteren Einträgen sind alle sechs `T160-F1-c1-*` der Öffnung mit gelaufen und gefangen; die übrigen wurden nicht neu gelaufen; sie berühren die geänderten Zeilen nicht (`run.py --check` findet alle Ersatztexte genau einmal).

## Läufe

Als Ganzes gelaufen (PostgreSQL 16.15): `HeldStatements*Test`, `JdbcSurface*Test`, `WireTapTest`, `TypeLookupTest`, `ReadsReport*Test`, `ReadsContinuedLiteralsTest`, `AssistContractTest`, alle grün. Dazu `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `python3 -m unittest discover -s tests`, `tools/mutations/run.py --check` und `git diff --check origin/main...HEAD`. Die Vollsuiten laufen in der CI. Ein voller Lauf aller älteren Gegenproben ist nicht Teil dieses Nachweises und wurde für diese Aufgabe nicht ausgeführt; der Nachweis beschränkt sich auf die oben benannten Selektoren mit ihrer Ergebnisliste.

## Getrennte Prüfung

Die getrennte Claude Prüfung (`REVIEW_TASK-161_CLAUDE.md`, als `docs/REVIEW_TASK-161_CLAUDE.md` im Repository) ergab nachbessern: C1 (hoch, Regression der ersten Behebung), C2, C3, C4, C5 und Hinweise N1 bis N4. Alle sind behoben (S5 bis S7; N1 unschädlich und in der README Formulierung korrekt, N2 im README Absatz zu F2 beantwortet, N3 durch den Verweis im TASK-160 Absatz, N4 durch die Gegenproben `T161-F1-c1-*`). Die TODO Änderungen, die Regel 4 und 5 verlangen, stehen im Ergebnis PR.
