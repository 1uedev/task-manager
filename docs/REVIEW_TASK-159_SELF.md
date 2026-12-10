# Eigene Gegenprüfung von TASK-159 vor dem Ergebnis PR

Gegenprüfung gegen den fertigen Stand des Branches `claude/project-thread-1shuz2`, im Stil der Codex Berichte, gegen [REVIEW_TASK-158_PR-399.md](REVIEW_TASK-158_PR-399.md): Befunde F1, F2 und F3, Hinweise H1, H2 und H3.

Vorgehen nach Holgers Vorgabe vom 8. bis 10. Dezember 2026 (es soll diesmal halten) und der Prüfregel dieser Aufgabe: Eine Aussage mit „alle“, „nur“ oder „jede“ wird erst geschrieben, wenn die Klasse aus der Quelle aufgezählt ist (alle JDBC Methoden aus den Schnittstellen, alle JSON Typen, alle Schreibweisen eines Namens), nicht aus den Fällen, die der Bericht nannte.

1. Jeder Befund wurde zuerst als Test geschrieben und gegen den vorigen Stand rot gesehen (Abschnitt „Rot auf dem vorigen Stand“).
2. Je Befund ist die ganze Klasse aufgezählt, mit einem Beleg je Variante (Abschnitte F1, F2, F3).
3. Die neuen Gegenproben `T159-*` (`tools/mutations`) sind wirklich gelaufen, in einem sauberen Worktree des Commits: 18 Einträge, alle gefangen (Abschnitt „Gegenproben“). Eine überlebte beim ersten Lauf und führte zu einem zusätzlichen Test.
4. Die ganzen Klassen der berührten Bereiche sind einmal als Ganzes gelaufen (Abschnitt „Läufe“). Ältere Gegenproben und Browserdateien blieben unberührt und laufen in der CI und in der Codex Prüfung.
5. Danach prüft ein getrennter Claude Faden den Stand gegen den Codex Bericht (Abschnitt „Getrennte Prüfung“).

## Ergebnis

Alle Befunde und Hinweise sind behoben. Was diese Gegenprüfung selbst gefunden hat, über die Fälle des Berichts hinaus:

- **S1, F2 war größer als der genannte Fall:** Der Bericht nannte `getTables` und `createArrayOf`. Weil ich die Klasse aus den Schnittstellen aufgezählt habe (jede öffentliche Methode von `DataSource`, `Connection`, `DatabaseMetaData`, `Statement`, `PreparedStatement`, `CallableStatement`, `ResultSet`, `ResultSetMetaData`, `ParameterMetaData`, `Array`, `Blob`, `Clob`, mit je drei Argumentsätzen, am Backend gemessen), fand der Lauf gegen den vorigen Stand 560 Abweichungen. Darunter Wege, die der Bericht nicht nannte: die `execute` Überladungen mit Text auf `PreparedStatement` und `CallableStatement` (liefen ohne Aufzeichnung), alle `update*` Methoden einer aktualisierbaren Ergebnismenge (der Treiber sucht den Primärschlüssel im Katalog und baut eigene Anweisungen), `getTableName` und `isNullable` der Spaltenmetadaten, `getObject` eines Cursors (`FETCH ALL`), Blob und Clob über den Funktionsaufruf des Treibers, `setNull` mit Typname, `createSQLXML`, nicht umhüllte Metadaten und Parametermetadaten.
- **S2, eine Grenze lässt sich nicht verweigern:** Der Typcache des Treibers liest bei der ersten Verwendung eines ihm unbekannten Typs (zum Beispiel einer Enum Spalte) aus `pg_catalog.pg_type`. Das geschieht im normalen Betrieb und kann nicht verweigert werden, ohne die Anwendung zu brechen. Es liest keine Tabelle und ruft keine Funktion der Anwendung auf. Die Klasse ist als einzige durchgelassene benannt (`JdbcSurface`, `JdbcSurfaceTest.TYPE_LOOKUP`, README), und die Messung erreicht nur die Zustände, die sie aufbaut.
- **S3, F1 hatte eine zweite Hälfte:** Der Bericht nannte den fehlenden Schlüssel `references`. Die Klasse sind alle Zustände des ganzen Datensatzes: der Schlüssel fehlt, ist JSON null oder hat jeden anderen JSON Typ, oder `sources` ist selbst null, ein Wahrheitswert, eine Zahl, eine Zeichenkette, eine Liste oder ein Objekt ohne den Schlüssel (19 Zustände). Alle waren vorher 409 und sind jetzt 500.
- **S4, die eine Gegenprobe, die überlebte (F2):** `T159-F2-arity-refusal` (die Verweigerung von `setNull` mit Typname) überlebte, weil die Messung die Typabfrage als durchgelassene Klasse zählt. Die Verweigerung ist strenger als nötig, aber gewollt und jetzt durch einen eigenen Test belegt (`setNullWithATypeNameIsRefusedWhileRecordingAndTheFormOfTwoArgumentsIsNot`).
- **S5, F3 betraf mehr als `U&"..."`:** Der Leser konnte `U&'...'` (Zeichenkette) nicht richtig abgrenzen: er übersprang das Zeichen hinter einem Rückstrich und verschluckte folgenden Text. Namen über 63 Byte wurden nicht wie vom Server gekürzt. Beides ist Teil der Klasse und behoben.

## F1: ganzes Bezugsobjekt fehlt oder ist null

| Teil des Berichts | Behebung | Beleg |
| --- | --- | --- |
| Fehlt der Schlüssel `references` im gespeicherten Datensatz, antwortet die Übernahme der Anforderung und das Wiki Ergebnis 409 `ai.suggestion_expired` statt 500 | `StoredReferences.absent(node)` ist nur noch `node == null` (keine Vorschlagszeile). Ein fehlender Schlüssel, JSON null und jeder andere Typ gehen durch `shape` und sind ein technischer Fehler (500). `RequirementAssist.references` und `WikiAssist.references` rufen nur `absent`. | `AssistDocumentsApiTest.storedReferencesOfADocumentThatCannotBeReadAreATechnicalError`: je Lauf (Anforderungsprüfung, Wiki Abschnitt, Wiki ganze Fassung) alle Einzelbrüche und die 19 Zustände aus `StoredReferencesSql.WHOLE_STATES`, an Laufabruf und zweiter Route, ungestört, mit geänderter Konfiguration und mit verlorenem `ai.use`; Gegenproben `T159-F1-absent-missing`, `-requirement-absent`, `-wiki-absent` |
| Die Klasse: jeder Zustand des ganzen Datensatzes | 12 Zustände von `references` (fehlt, null, wahr, falsch, 0, 1, 1,5, leere und nicht leere Zeichenkette, leere und nicht leere Liste, leeres Objekt) und 7 Zustände von `sources` (null, wahr, 0, Zeichenkette, Liste, leeres Objekt, Objekt ohne den Schlüssel) | `StoredReferencesSqlTest` (3 Tests: jeder JSON Typ ist vertreten, jeder Zustand wird zu genau einer Anweisung der richtigen Art); `StoredReferencesTest.onlyAMissingSuggestionRowIsNothingStoredAndAnEmptyRecordIsBroken` |
| Ein Vorschlag, der nicht mehr da ist, bleibt 409 `ai.suggestion_expired`, egal was sonst am Datensatz falsch ist | gelöschte Zeile, abgelaufen mit leerem Datensatz, abgelaufen mit `sources` null; je mit und ohne geänderte Konfiguration; für alle drei Läufe | `AssistDocumentsApiTest.aSuggestionThatIsGoneAnswersExpiredWhateverElseIsWrongWithItsRecord` (18 Kombinationen, Laufabruf 200 mit Grund und zweite Route 409) |
| Ticketklasse | dieselben Zustände an der Ticketzusammenfassung und dem Antwortentwurf | `AssistApiTest` (Matrix der gebrochenen Bezüge um `WHOLE_STATES` erweitert) |
| Aussage „einzige Ausnahme“ in Vertrag und README | `assist.openapi.yaml` und `backend/README.md` nennen den ganzen Zustand des Bezugsobjekts ausdrücklich; die einzigen Leser von `suggestion.references()` sind `RequirementAssist.takeoverIn` und `WikiAssist.resultIn` (per Suche belegt) | Text von Vertrag und README |

## F2: JDBC Aufzeichnung

| Teil des Berichts | Behebung | Beleg |
| --- | --- | --- |
| `getTables` und andere Metadaten laufen unbeobachtet, `createArrayOf` und Array Ergebnismengen ebenso | `JdbcSurface.refusal(type, method)` nennt vor dem Aufruf des Treibers jede Methode, die eigenes SQL des Treibers ausführt, mit Grund: 30 Metadatenabfragen (`METADATA_QUERIES`), `getCatalog`, `getSchema`, `createArrayOf`, `setSchema`, `setClientInfo`, `createBlob`, `createClob`, `createNClob`, `createStruct`, `setNull` mit Typname, die `get*` Methoden eines `CallableStatement` für Objekte (`getObject`, `getArray`, `getBlob`, `getClob`, `getNClob`, `getRef`, `getRowId`, `getSQLXML`), jede `update*` Methode, `insertRow`, `deleteRow`, `refreshRow`, `moveToInsertRow`, `moveToCurrentRow`, `cancelRowUpdates`, `getBlob`, `getClob`, `getNClob`, die Spaltenmetadaten `getColumnTypeName`, `getTableName`, `isAutoIncrement`, `isNullable`, alles an Blob und Clob und `unwrap` überall. Der Beobachter prüft das, solange aufgezeichnet wird. | `HeldStatements.Observed.invoke`; `JdbcSurfaceTest` |
| Die Klasse: jede Methode jeder Schnittstelle | `JdbcSurfaceTest.noMethodOfAnyJdbcInterfaceRunsSqlUnseenOrHandsOutAnUnobservedObject` ruft jede öffentliche Methode jeder Schnittstelle, die die Datenquelle ausgeben kann, mit drei Argumentsätzen auf (leer oder null, kleine Werte, Namen), liest am Backend (`pg_stat_activity`), welche Anweisung die bedienende Verbindung zuletzt lief, und meldet jede Methode, die SQL ausführte, das weder aufgezeichnet noch verweigert noch als Haushalt oder Beschreibung benannt ist, und jedes ausgegebene Treiberobjekt, das nicht beobachtet ist. Der Lauf ist nicht leer: mehr als 2000 Aufrufe, mehr als 50 Verweigerungen, mehr als 30 aufgezeichnete Ausführungen, mehr als 8 Haushaltsaufrufe und mehr als 20 Typabfragen, jeweils behauptet. | `JdbcSurfaceTest` (8 Tests); Gegenproben `T159-F2-unwrap-allowed`, `-arity-refusal` |
| Jedes ausgegebene Objekt ist beobachtet oder verweigert | `handedOut` umhüllt Verbindung, Connection Builder, `DatabaseMetaData`, `ResultSet`, `ResultSetMetaData`, `ParameterMetaData`, `Array`, `NClob`, `Clob`, `Blob`, `SQLXML`, `Struct`, `Ref`, `RowId` und Anweisungen ohne bekannten SQL Text (sie verweigern die Ausführung während der Aufzeichnung) | `aMetadataCallThatRunsAQueryIsRefusedBeforeTheDriverIsCalled`, `anArrayOfTheDriverLeadsToNoUnobservedStatement`; Gegenproben `T159-F2-metadata-unobserved`, `-metadata-list`, `-array-unobserved` |
| Jede Ausführung ist aufgezeichnet | `statementOf` zeichnet jeden Text einer `execute` Überladung auf jeder Anweisungsart auf, auch auf `PreparedStatement` und `CallableStatement`, und Batches | `everyExecuteOverloadThatTakesATextIsRecordedOnEveryKindOfStatement` (mindestens 30 Überladungen); Gegenprobe `T159-F2-text-unrecorded` |
| Schreibwege einer Ergebnismenge und Cursor | alle `update*` Methoden aus der Schnittstelle abgeleitet (neue werden mitgenommen), Zeilenoperationen, `getObject` einer Cursor Spalte | `theWritePathsOfAResultSetAndTheFetchOfACursorAreRefused`; Gegenproben `T159-F2-cursor-unrefused`, `-update-methods` |
| Große Objekte | Verbindung (`createBlob` und andere), Blob und Clob ganz | `largeObjectsAreRefusedWhileRecording`; Gegenprobe `T159-F2-large-objects` |
| `setNull` mit Typname | verweigert, die Form mit zwei Argumenten bleibt benutzbar, für Prepared und Callable | `setNullWithATypeNameIsRefusedWhileRecordingAndTheFormOfTwoArgumentsIsNot`; Gegenprobe `T159-F2-arity-refusal` |
| Haushalt einer Transaktion bleibt benutzbar | `commit`, `rollback`, `setAutoCommit`, `setSavepoint`, `releaseSavepoint`, `setTransactionIsolation`, `getTransactionIsolation`, `isValid`, `setReadOnly` mit ihren festen Texten benannt durchgelassen | `theHousekeepingOfATransactionStaysUsable` |
| Benannte Grenzen | Typcache des Treibers (S2) und die Reichweite der Messung (nur die aufgebauten Zustände) stehen im Javadoc von `JdbcSurface`, in `JdbcSurfaceTest` und im README | Text |

## F3: Namen wie der Server lesen

| Teil des Berichts | Behebung | Beleg |
| --- | --- | --- |
| `U&"app\005fwrite"()` blieb unaufgelöst | `ReadsSql.unicodeName` löst `U&"..."` wie der Server: Standardfluchtzeichen, `UESCAPE 'c'` (mit Leerraum und Kommentaren dazwischen, in jeder Schreibweise), vier und sechs stellige Folgen (`\XXXX`, `\+XXXXXX`), das doppelte Fluchtzeichen, Ersatzpaare, das doppelte Anführungszeichen; ein ungültiger Name (unvollständige Folge, einzelne Hälfte eines Ersatzpaars, Zeichen null, über U+10FFFF, leerer Name, Fluchtzeichen aus Hexziffer, `+`, Anführungszeichen, Leerraum oder mehr als einem Zeichen, `UESCAPE` ohne Zeichen) ist `UnknownForm` und im Bericht ein sichtbarer Fehler | `ReadsReportNamesTest` (7 Tests); Gegenproben `T159-F3-unicode-name`, `-uescape-hex`, `-unknown-skip` |
| Die Klasse: jede Schreibweise an jeder Stelle | neun Funktionen (einfach, Groß und Kleinschreibung, nicht ASCII, 70 Zeichen, 80 Byte mit Mehrbytezeichen, Zeichen außerhalb der BMP, Rückstrich, Anführungszeichen, Leerzeichen im Namen) in mehreren Schreibweisen (einfach, quotiert, mit Schema in drei Formen, alle vier Formen der Fluchtfolgen, `UESCAPE` mit Kommentar und Zeilenumbruch, voller Text eines zu langen Namens) an neun Stellen eines Aufrufs (Select Liste, `FROM` Eintrag, `ROWS FROM`, `WHERE`, Unterabfrage, CTE, `ORDER BY`, `LATERAL`, `CASE`); je Kombination wird geprüft, dass der Server die Funktion aufruft (Marker), der Plan sie nennt, der Leser denselben Namen liest und `againstThePlanner` genau diese flüchtige Funktion meldet | `everySpellingOfEveryFunctionInEveryPlaceIsTheFunctionTheServerCalls` (über tausend Kombinationen, die erwartete Zahl ist als Wert festgeschrieben) |
| Abgewiesene Schreibweisen | 21 Schreibweisen, die der Server ablehnt; der Server lehnt sie ab, der Leser lehnt sie mit benannter Form ab, `againstThePlanner` meldet genau einen Fehler | `aSpellingTheServerRefusesIsRefusedVisiblyByTheReading` |
| Zeichenketten `U&'...'` | der Rückstrich hat keine lexikalische Bedeutung, die Zeichenkette endet am nächsten nicht verdoppelten Anführungszeichen | `aUnicodeStringThatEndsInABackslashDoesNotSwallowTheText`; Gegenprobe `T159-F3-u-string` |
| Kürzung auf 63 Byte | an einer Zeichengrenze, für Wörter und quotierte Namen, für Funktionen und Tabellen | `theCutOfALongNameIsTheCutOfTheServer`; Gegenprobe `T159-F3-name-cut` |
| Tabellennamen in allen Schreibweisen | die Tabellennamen aller Formen in den neuen Schreibweisen (`U&` mit Schema, `u&` mit `uescape` ohne Schema) | `ReadsReportFormsTest` (82 Formen mal acht Schreibweisen, 656 Kombinationen, die Zahl ist als Wert festgeschrieben), `aTableNameInEverySpellingIsTheRelationThePlanNames` |
| Plan Gegenprobe für flüchtige Funktionen in Ausdrücken und `FROM` Einträgen | `PlannerTables` liest `Function Name` und die Aufrufe im Ausgabetext (`EXPLAIN (VERBOSE, FORMAT JSON)`, auch als allgemeiner Plan), `againstThePlanner` meldet jede flüchtige Funktion der Anwendung, die der Plan aufruft und der Text nicht nennt (Sichten `v_write` und `v_write_deep`); eine stabile Funktion ist kein Befund | `aVolatileFunctionTheTextDoesNotNameButThePlanCallsIsAFailure`, `theNamesOfDeparsedPlanTextAreRead`; Gegenprobe `T159-F3-plan-functions` |
| Reichweite der Funktionsprüfung | benannt: syntaktisch erkannte Aufrufe (ein Name vor einer Klammer) und die Aufrufe, die der Plan zeigt; nicht erkannt werden Operatoren, implizite Umwandlungen, Trigger, Regeln, Standardwerte und eingesetzte Funktionskörper, soweit der Plan sie nicht als Aufruf zeigt | Javadoc von `ReadsReport`, README |

## H1 bis H3

| Hinweis | Behebung |
| --- | --- |
| H1: Regeln 7 und 8 von TASK-158 | Regel 7 sagt Runden statt Abschneiden (die Messung am Treiber belegt es), Regel 8 nennt 167 ältere aktive Einträge, davon 116 in der Laufliste der berührten Bereiche, und sieben `T157-C2-*`, wie das Manifest zum Stand von TASK-158 |
| H2: Richtung der roten Cursorfälle und Vertrag | In `REVIEW_TASK-158_SELF.md` steht jetzt: Der alte Testersatz verglich den ungerundeten Zeitpunkt und schloss die Zeile bei `+1` und `+499` Nanosekunden mit derselben Kennung ein, wo der Server sie ausschließt. `ai.openapi.yaml` setzt für das Beispiel dieselbe Kennung voraus und nennt den Fall einer größeren Kennung (die Zeile bleibt für jede Position ab 500 Nanosekunden vor ihr in der Seite, auch ab 500 Nanosekunden danach, und fällt erst bei 501 Nanosekunden davor heraus, so nach H3 der getrennten Prüfung berichtigt); das README nennt dasselbe und die Fälle −1, −500, −501 |
| H3: Zählungen und Aussagen der Selbstprüfung von TASK-158 | 82 Formen mal sechs Schreibweisen (492 Kombinationen, mit TASK-159 acht Schreibweisen und 656), neun Aufzeichnungstests (die Zeile nannte fünf), und `Statement.getConnection()` liefert eine erneut umhüllte, beobachtete Verbindung statt eines Fehlers |

## Rot auf dem vorigen Stand

| Test | Befund | Lauf |
| --- | --- | --- |
| `AssistDocumentsApiTest.storedReferencesOfADocumentThatCannotBeReadAreATechnicalError` (mit `WHOLE_STATES`) | F1 | rot: `ai.configuration_changed second route whole:remove expected 500 but was 409` (6 Tests der Auswahl, 1 Fehlschlag) |
| `JdbcSurfaceTest` gegen den alten `HeldStatements` | F2 | rot: 5 von 7 Tests und 560 Abweichungen des Durchlaufs, zum Beispiel `DatabaseMetaData.getTables` führte SQL aus ohne Aufzeichnung, `PreparedStatement.executeUpdate[x, 1]` unaufgezeichnet, `ResultSet.updateRow` auf einer wartenden Änderung führte ein UPDATE aus, `ResultSetMetaData.getTableName` fragte den Katalog, ein Cursor wurde mit `FETCH ALL IN` gelesen, `Blob` rief Funktionen des Katalogs auf, viele unbeobachtete Metadaten und Array Ergebnismengen |
| `ReadsReportNamesTest` gegen den alten Leser | F3 | rot: 6 von 7 Tests (5 Fehlschläge und ein Fehler): `U&`-Tabellen als `[u]` gelesen, `U&"app\00"()` ohne `UnknownForm`, 64 Zeichen Namen nicht gekürzt, die Sicht mit flüchtiger Funktion nicht erkannt, `U&'a\' UESCAPE '!'` als „a string that is not closed“ |

## Gegenproben

Die Gegenproben liefen in einem sauberen Worktree des Commits mit dem Werkzeug `tools/mutations/run.py --ids T159`. Jede wird nur als gefangen gezählt, wenn der Stand ohne Änderung für denselben Test grün ist, der Stand mit Änderung rot ist und der genannte Test der erste scheiternde ist.

| ID | Befund | Ergebnis | Test |
| --- | --- | --- | --- |
| `T159-F1-absent-missing` | F1 | caught | StoredReferencesTest ▸ onlyAMissingSuggestionRowIsNothingStoredAndAnEmptyRecordIsBroken |
| `T159-F1-requirement-absent` | F1 | caught | AssistDocumentsApiTest ▸ storedReferencesOfADocumentThatCannotBeReadAreATechnicalError |
| `T159-F1-wiki-absent` | F1 | caught | AssistDocumentsApiTest ▸ storedReferencesOfADocumentThatCannotBeReadAreATechnicalError |
| `T159-F2-unwrap-allowed` | F2 | caught | JdbcSurfaceTest ▸ noMethodOfAnyJdbcInterfaceRunsSqlUnseenOrHandsOutAnUnobservedObject |
| `T159-F2-metadata-unobserved` | F2 | caught | JdbcSurfaceTest ▸ aMetadataCallThatRunsAQueryIsRefusedBeforeTheDriverIsCalled |
| `T159-F2-metadata-list` | F2 | caught | JdbcSurfaceTest ▸ aMetadataCallThatRunsAQueryIsRefusedBeforeTheDriverIsCalled |
| `T159-F2-array-unobserved` | F2 | caught | JdbcSurfaceTest ▸ anArrayOfTheDriverLeadsToNoUnobservedStatement |
| `T159-F2-text-unrecorded` | F2 | caught | JdbcSurfaceTest ▸ everyExecuteOverloadThatTakesATextIsRecordedOnEveryKindOfStatement |
| `T159-F2-cursor-unrefused` | F2 | caught | JdbcSurfaceTest ▸ theWritePathsOfAResultSetAndTheFetchOfACursorAreRefused |
| `T159-F2-update-methods` | F2 | caught | JdbcSurfaceTest ▸ theWritePathsOfAResultSetAndTheFetchOfACursorAreRefused |
| `T159-F2-large-objects` | F2 | caught | JdbcSurfaceTest ▸ largeObjectsAreRefusedWhileRecording |
| `T159-F2-arity-refusal` | F2 | caught (nach dem eigenen Test; vorher überlebt) | JdbcSurfaceTest ▸ setNullWithATypeNameIsRefusedWhileRecordingAndTheFormOfTwoArgumentsIsNot |
| `T159-F3-unicode-name` | F3 | caught | ReadsReportNamesTest ▸ everySpellingOfEveryFunctionInEveryPlaceIsTheFunctionTheServerCalls |
| `T159-F3-name-cut` | F3 | caught | ReadsReportNamesTest ▸ theCutOfALongNameIsTheCutOfTheServer |
| `T159-F3-uescape-hex` | F3 | caught | ReadsReportNamesTest ▸ aSpellingTheServerRefusesIsRefusedVisiblyByTheReading |
| `T159-F3-u-string` | F3 | caught | ReadsReportNamesTest ▸ aUnicodeStringThatEndsInABackslashDoesNotSwallowTheText |
| `T159-F3-plan-functions` | F3 | caught | ReadsReportNamesTest ▸ aVolatileFunctionTheTextDoesNotNameButThePlanCallsIsAFailure |
| `T159-F3-unknown-skip` | F3 | caught | ReadsReportNamesTest ▸ aSpellingTheServerRefusesIsRefusedVisiblyByTheReading |

Ergebnis: caught 18 von 18.

Zählungen des Manifests nach dieser Aufgabe: 232 aktive Einträge (18 `T159-*`, 47 `T158-*`, 167 ältere, davon sieben `T157-C2-*`), 15 Einträge in `retired`. `T158-F2.3-unwrap-allowed` ist ersetzt durch `T159-F2-unwrap-allowed` (die Verweigerung von `unwrap` wanderte vom Proxy in `JdbcSurface`); `T158-F2.3-statement-recording` und `T158-F2.3-result-set-statement` behalten ID und Test, ihre ersetzte Stelle folgt der Umschreibung. Die älteren Einträge wurden in dieser Aufgabe nicht erneut ausgeführt, ihre Tests liegen in den hier gelaufenen Klassen (alle grün); der volle Lauf aller Gegenproben ist Sache der CI und der Codex Prüfung, `run.py --check` bestätigt, dass jeder ersetzte Text genau einmal vorkommt.

## Läufe

Gelaufen sind jeweils als Ganzes, ohne Auswahl einzelner Fälle, gegen PostgreSQL 16:

- Werkzeug und Bezüge: `JdbcSurfaceTest` 8, `HeldStatementsRecordingTest` 9, `HeldStatementsLockTest` 2, `ReadsReportTest` 15, `ReadsReportFormsTest` 3, `ReadsReportNamesTest` 7, `StoredReferencesTest` 8, `StoredReferencesSqlTest` 3: 55 Tests, alle grün.
- Anwendung: `AiApiTest` 44, `AssistDocumentsApiTest` 35, `AssistApiTest` 26, `PortAnswersAtTheCheckTest` 3, `AiRecordsPageTest` 1, `HelpdeskApiTest` 51 (liest Array Spalten durch die umhüllte Datenquelle): 160 Tests, alle grün; Hauptcode berührt `StoredReferences`, `RequirementAssist`, `WikiAssist`, `TicketAssist`, `RunService` und `AiRuns`.
- Repository: `validate_repository.py`, `task_board.py --check`, `tools/mutations/run.py --check` (232 Einträge), `python3 -m unittest discover -s tests`, `git diff --check origin/main...HEAD`.
- Nicht gelaufen: die Browserdateien (am Frontend änderte sich nur ein Kommentar der erzeugten Typen nach der Vertragsänderung; die Typen sind mit `openapi-typescript` neu erzeugt), die Vollsuiten und der volle Lauf der Gegenproben; sie laufen in der CI und in der Codex Prüfung.

## Benannte Grenzen

1. Die Messung von `JdbcSurfaceTest` erreicht nur die Zustände, die sie aufbaut (frische und benutzte Objekte jeder Schnittstelle, eingebaute und selbst definierte Typen, aktualisierbare und schreibgeschützte Ergebnismengen). Ein Treiber, der in einem anderen Zustand SQL ausführt, wird dort nicht gefunden. Ein neuer Treiber oder eine neue JDBC Version, die eine Methode hinzufügt oder ihr Verhalten ändert, wird dagegen vom Durchlauf über alle Methoden gefunden.
2. Das Nachschlagen eines Typs im Typcache des Treibers (Lesen von `pg_catalog.pg_type`) ist die einzige durchgelassene Klasse von Treiber SQL, die weder aufgezeichnet noch verweigert wird (S2).
3. Die Funktionsprüfung ist auf syntaktisch erkannte Aufrufe und die Aufrufe im Plan begrenzt (Abschnitt F3); der Inhalt von Funktionen und Sichten wird nicht gelesen.

## Getrennte Prüfung

Ausstehend: Die Prüfung durch einen getrennten Claude Faden gegen den Codex Bericht läuft nach diesem Stand; ihre Befunde und deren Behebung werden hier ergänzt.
