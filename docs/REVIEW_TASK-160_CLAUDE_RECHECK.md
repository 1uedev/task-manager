# Nachprüfung der Behebungen der getrennten Claude Prüfung von TASK-160

**Prüfstand** 14. Dezember 2026. Claim Stand `origin/claude/project-thread-1shuz2` (110a884) mit dem neuen `/mnt/project-files/a16/task-160/work160.patch` (Stand 6aad04e der lokalen Arbeit). Maßstab: `/mnt/project-files/a16/REVIEW_TASK-160_CLAUDE.md` (C1, C2, H1 bis H3) und der Auftrag `REVIEW_BRIEF_CLAUDE_RECHECK.md`.

**Ergebnis: C1, C2 und H1 bis H3 sind behoben. Ich habe keinen neuen Befund. Empfehlung: Ergebnis PR stellen.** Eine benannte Grenze steht am Ende; sie gehört nicht zu C1.

## C1: Cursor, der vor der Aufzeichnung geöffnet wurde

Die Öffnung (`Opening`) hängt jetzt an der Ausführung. `statementOf` setzt sie vor jeder Ausführung und jeder Batchausführung (`EXECUTIONS`, `BATCHES`) aus der Generation der laufenden Aufzeichnung und der Abrufgröße der Anweisung zu diesem Zeitpunkt. Jede Ergebnismenge, die die Anweisung danach herausgibt (`executeQuery`, `getResultSet`, `getGeneratedKeys`, `getMoreResults` mit `getResultSet`), liest diesen Eintrag, ganz gleich über welchen Proxy. Ergebnismengen ohne beobachtete Ausführung (Metadaten, Array) gelten als vor jeder Aufzeichnung geöffnet und haben einen Cursor, wenn ihre eigene Abrufgröße das sagt.

Gegenprobe mit meiner Probe `ProbeC1CursorRewrapTest` auf dem neuen Stand: **alle fünf Wege sind jetzt verweigert** (derselbe Proxy, `statement.getResultSet()`, `rows.getStatement().getResultSet()`, `getResultSet()` nach `setFetchSize(0)`, `execute()` vor der Aufzeichnung mit `getResultSet()` danach). Die Probe ist in `HeldStatementsRecordingTest` als eigene Tests aufgegangen.

Weitere Wege der Klasse, die ich zusätzlich geprüft habe (eigene Probe mit `defaultRowFetchSize=1` an der Verbindung, Transaktion, PostgreSQL 16.15):

| Weg | Ergebnis |
| --- | --- |
| Ergebnismenge aus `DatabaseMetaData.getTypeInfo()` vor der Aufzeichnung, `next()` unter der Aufzeichnung | verweigert |
| deren `getStatement()` vor der Aufzeichnung geholt, danach `getResultSet()` | der Treiber gibt `null` zurück, es gibt keinen zweiten Weg zum Cursor |
| dasselbe mit `setFetchSize(0)` vorher | ebenso `null` |
| Standard Abrufgröße der Verbindung, `executeQuery` vor der Aufzeichnung, dann `setFetchSize(0)` an Anweisung und Ergebnismenge, `getResultSet().next()` unter der Aufzeichnung | verweigert (die Öffnung ist bei der Ausführung festgehalten) |

Gelesen: Die Öffnung wird im `before` Hook gesetzt, also auch dann, wenn die Ausführung danach beim Treiber scheitert. Dann hat pgjdbc die vorigen Ergebnismengen der Anweisung schon geschlossen, und es entsteht keine falsche Erlaubnis. Eine Ausführung, die `JdbcSurface` oder `requireKnown` verweigert, setzt keine Öffnung. Das ist ebenfalls richtig, weil der Treiber nichts geöffnet hat. Rufaufrufe mit Cursor (`CallableStatement.getObject` und Verwandte) bleiben wie bisher verweigert.

Durchlauf: `navigate` bewegt jetzt jede herausgegebene Ergebnismenge mit `next` und `isLast` und hält das Fenster jeder Bewegung in `MOVES` fest. `sweep` verbucht diese Fenster wie den Aufruf selbst, und eine Fortsetzung ohne Aufzeichnung ist dort eine Verletzung. Die neue Familie `Statement(cursor opened before recording)` steht in der Liste der erwarteten Familien, mit `getResultSet`, `getGeneratedKeys` und `getMoreResults`.

Gegenproben `T160-F1-c1-*` (fünf Einträge), gelesen:

1. `opening-at-proxy` setzt die alte Bindung an den Proxy zurück. `theCursorOfAnExecutionBeforeTheRecordingIsRefusedOnEveryResultSetItsStatementHandsOutAgain` verlangt genau diese Verweigerung und fängt die Änderung.
2. `opening-set-once` und `opening-never-set` werden von `aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable` gefangen. Der Test verlangt, dass der Cursor einer neuen Ausführung unter der Aufzeichnung lesbar ist.
3. `opening-cursor-always` wird von `whetherAResultSetHoldsACursor…` gefangen, weil der Test eine Ergebnismenge ohne Cursor verlangt, die lesbar bleibt.
4. `getresultset-without-opening` lässt `getResultSet` ohne Öffnung arbeiten. Dann wird ein Cursor, der unter der Aufzeichnung geöffnet wurde, fälschlich verweigert, und Test 2 fängt das.

Die gefährliche Richtung, also eine neue Erlaubnis, deckt Eintrag 1 ab.

## C2: Satz über den Lauf der Gegenproben

TASK-159 Regel 1 und Abnahmekriterium 2 sind richtig gestellt: Die CI prüft nur das Manifest, und Codex wendet keine Änderungen an. Das gilt ebenso für `docs/REVIEW_TASK-159_SELF.md` und `docs/REVIEW_TASK-160_SELF.md` (Punkt 4 und Abschnitt „Läufe“). Regel 1 von TASK-160 trägt auf dem Claim Stand noch den alten Satz. `todo160_result.py` ersetzt ihn für den Ergebnis PR und ergänzt den Nachtrag für ältere Abnahmekriterien bis TASK-159. Bitte beim Ergebnis PR prüfen, dass das Skript wirklich gelaufen ist (Suche nach „der volle Lauf der Gegenproben laufen in der CI“ ergibt dann null Treffer).

## H1 bis H3

1. **H1:** `ReadsSql.scan` hat `doubled`, das für `B` und `X` falsch ist. Der neue Test `aDoubledQuoteIsOneQuoteInEveryKindOfStringButBAndXWhereTheFirstQuoteEndsTheLiteral` vergleicht mit dem Server, und die Gegenproben `T160-F2-doubled-quote-in-bit-and-hex` und `-never-one` fangen beide Richtungen.
2. **H2:** Das README beschränkt die 404 Aussage auf den nicht erfolgreichen Lauf, und die Klammer mit dem 500 nennt jetzt Anforderung, Seite und Sprachfassung. Der Test läuft die Ausführungen von Prüfung, Abschnitt und ganzer Fassung.
3. **H3:** Das README nennt die vier gemessenen Funktionen als genannte Aufrufe ohne Schreibzugriff. `ReadsReportTest.aSystemFunctionThatWritesIsAWriteOnlyWhenTheListOfSideEffectsHoldsItAndOthersAreNamedButNoWrite` hält das fest.

## Benannte Grenze (kein Befund zu C1)

`unwrap` ist nur während der Aufzeichnung verweigert. Wer vor der Aufzeichnung ein echtes Treiberobjekt auspackt und damit während der Aufzeichnung arbeitet, ist ganz außerhalb der Beobachtung. Das ist die seit TASK-159 bekannte Regel der JDBC Hülle und kein Weg, der über einen beobachteten Proxy läuft. Ein Satz dazu im README würde die Reichweite vollständig machen, nötig ist er für die Abnahme von F1 nicht.

## Läufe

Gezielte Läufe auf PostgreSQL 16.15, Claim Stand plus neuer Patch:

| Klasse | Tests | Ergebnis |
| --- | --- | --- |
| `HeldStatementsRecordingTest` | 18 | grün |
| `JdbcSurfaceTest` | 13 | grün |
| `ReadsContinuedLiteralsTest` | 9 | grün |
| `ReadsReportTest` | 16 | grün |
| `WireTapTest` | 14 | grün |

Dazu liefen meine Probe zu C1 (fünf Wege verweigert) und eine Probe zu den Metadaten (Tabelle oben). Beide habe ich danach wieder entfernt. Nicht gelaufen sind die Vollsuiten, `AssistDocumentsApiTest` (gelesen) und das Mutationswerkzeug.
