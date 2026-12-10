# Getrennte Claude Prüfung von TASK-159 vor dem Ergebnis PR

**Prüfstand** · 10. Dezember 2026, Patch `/mnt/project-files/a16/task-159/work159.patch` auf origin/main `e8dc320` (TASK-158), gegen den Codex Bericht `docs/REVIEW_TASK-158_PR-399.md` (F1 bis F3, H1 bis H3), die Regeln 1 bis 7 von TASK-159 und `docs/REVIEW_TASK-159_SELF.md`. Gelesen: Hauptcode (`StoredReferences`, `RequirementAssist`, `WikiAssist`, `TicketAssist`, `RunService`, `AiRuns`), Testwerkzeuge (`HeldStatements`, `JdbcSurface`, `ReadsSql`, `ReadsReport`, `PlannerTables`), neue und geänderte Tests, Vertrag, README, TODO.md, Selbstprüfungen, die 18 `T159-*` Gegenproben im Manifest.

**Empfehlung · Vor dem Ergebnis PR nachbessern (C1, C2).** F1 ist als Klasse geschlossen. F3 ist geschlossen, mit sichtbaren Ablehnungen statt stiller Fehllesungen an den Rändern. F2 ist nicht geschlossen: es gibt einen schreibenden JDBC Weg, den die Aufzeichnung weder aufzeichnet noch verweigert, und der Vollständigkeitstest kann ihn aus drei methodischen Gründen nicht finden.

## Befunde

### C1 · Hoch · `setBlob` mit Datenstrom schreibt während der Aufzeichnung große Objekte, unaufgezeichnet und unverweigert

`PreparedStatement.setBlob(int, InputStream)` und `setBlob(int, InputStream, long)` legen in pgjdbc 42.7.13 sofort ein Large Object an (`lo_creat`, `lo_open`, `lowrite` über die Funktionsschnittstelle des Treibers), also ein Schreiben in `pg_largeobject`. `JdbcSurface` verweigert bei `PreparedStatement` nur `setNull/3`; die Aufzeichnung lässt beide Aufrufe durch.

Probe (temporärer Test, wieder entfernt) über die umhüllte Datenquelle, in einer Transaktion, während `HeldStatements.record()`:

| Aufruf | Ergebnis | aufgezeichnet | `pg_largeobject_metadata` |
| --- | --- | --- | --- |
| `setBlob(1, InputStream)` | erlaubt | 0 | 0 → 1 |
| `setBlob(1, InputStream, 3)` | erlaubt | 0 | 1 → 2 |
| `setClob(1, Reader)` | Treiber: nicht implementiert | 0 | 2 |

Nach demselben Treiberweg betroffen, nicht eigens geprobt: `setBlob(int, Blob)` und `setObject(int, Blob)` mit einem Blob, der kein Treiberobjekt ist (etwa `SerialBlob`; der Treiber kopiert ihn in ein neues Large Object), und dieselben Methoden auf `CallableStatement`. Das widerspricht Regel 3 („jede JDBC Methode …, die SQL auf der Treiberverbindung ausführt …, scheitert vor dem Treiberaufruf oder landet in der Aufzeichnung“) und der README Aussage, die Aufzeichnung verweigere „jede Methode, mit der der Treiber eigenes SQL ausführen würde“.

Vorschlag: In `JdbcSurface` für `PreparedStatement` (und damit `CallableStatement`) `setBlob`, `setClob`, `setNClob` in allen Überladungen und `setObject` mit einem `Blob`, `Clob` oder `NClob` als Wert verweigern; Gegenprobe und Test mit echtem Datenstrom und Zählung von `pg_largeobject_metadata`.

### C2 · Mittel · `JdbcSurfaceTest` kann diese Klasse nicht finden: drei Lücken der Messung

Die Selbstprüfung und das README stützen „was nicht verweigert wird, ist gemessen“ auf den Durchlauf über alle Methoden. Er findet C1 nicht, und zwar aus Gründen, die über C1 hinausreichen:

1. **Nur die letzte Anweisung des Backends.** Gemessen wird `pg_stat_activity.query` nach dem Aufruf. Aufrufe über die Funktionsschnittstelle (Fastpath, alle Large Object Operationen nach der ersten) ändern dieses Feld nicht: in der Probe stand nach dem zweiten `setBlob` weiter `select 'marker-…'`, obwohl ein Large Object geschrieben wurde. Führt ein Aufruf mehrere Anweisungen aus, sieht die Messung nur die letzte; eine frühere unaufgezeichnete wird verdeckt, wenn die letzte aufgezeichnet oder eine Typabfrage ist.
2. **Argumentsätze ohne echte Werte für die meisten Typen.** `value()` gibt für jeden Parametertyp außer Grundtypen, `String`, `Object`, drei Arraytypen, `Properties`, `Map`, `Executor` und `Class` `null` zurück. `InputStream`, `Reader`, `Blob`, `Clob`, `Array`, `SQLXML`, `BigDecimal`, `Calendar`, `SQLType` und andere werden also nie mit einem Wert aufgerufen; der Treiber nimmt bei `null` den Weg über `setNull`. Der schreibende Zweig von `setBlob` wird so nie erreicht.
3. **Die durchgelassene Typabfrage ist breiter als benannt.** `TYPE_LOOKUP` lässt jeden Text durch, dessen erstes `FROM` `pg_catalog.pg_type` ist. In der Probe passt die Katalogabfrage von `DatabaseMetaData.getTypeInfo` darauf (`matchesTypeLookup=true`), ebenso ein beliebiger Text wie `select 1 from pg_catalog.pg_type t join public.some_app_table x on true`. Die Aussage „lässt genau diese Klasse durch und nichts anderes“ (Javadoc von `JdbcSurface`, `JdbcSurfaceTest`, README, Selbstprüfung S2) gilt damit nicht. Dass `getTypeInfo` verweigert bleibt, belegt nur der Einzeltest, nicht der Durchlauf; dasselbe Muster hat bereits `T159-F2-arity-refusal` überleben lassen (S4).

Vorschlag: die Typabfragen an die festen Texte des `TypeInfoCache` von pgjdbc binden (oder am Plan prüfen, dass nur `pg_catalog` Relationen gelesen werden); je Parametertyp einen echten Wert in die Argumentsätze aufnehmen (Datenstrom, Leser, `SerialBlob`, `SerialClob`, Array, Zahl, Kalender); für die Messung neben `query` ein Zeichen nutzen, das auch Fastpath und mehrere Anweisungen erfasst, etwa die Zahl der Large Objects und `pg_stat_xact_*` beziehungsweise das Serverprotokoll mit `log_statement=all` und `log_min_messages` für Funktionsaufrufe, oder Fastpath als Klasse benennen und jede Methode, die ihn erreicht, verweigern. Danach die Aussagen in Javadoc, README und Selbstprüfung auf das Belegte bringen.

## Hinweise

### H1 · F3: zwei Schreibweisen, die der Server annimmt, lehnt der Leser ab (sichtbar)

Gegen PostgreSQL 16.15 geprüft: `U&"\+00D83D\+00DE00"`, `U&"\D83D\+00DE00"` und `U&"\+00D83D\DE00"` (Ersatzpaar in sechsstelliger Form) sowie `UESCAPE E'!'` und `UESCAPE $$!$$` nimmt der Server an. `ReadsSql.unescape` lehnt jede sechsstellige Hälfte eines Ersatzpaars ab, `unicodeName` verlangt nach `UESCAPE` ein einfaches `'…'`. Beides endet als `UnknownForm`, also sichtbar und nach Regel 4 zulässig. README („wie der Server: … Ersatzpaare“) und Selbstprüfung („jede Schreibweise“) sollten diese zwei Formen als sichtbar abgelehnt nennen, oder der Leser nimmt sie wie der Server an; `spellings()` im Test enthält sie nicht.

### H2 · F3: Ränder des Lesers, die nur die Plan Gegenprobe abfängt

Der Leser prüft am Tokenanfang `Character.isWhitespace` und `Character.isDigit` vor `identifierStart`. Der Server zählt jedes Byte ab 0x80 zum Bezeichner. Ein Name, der mit einer nicht ASCII Ziffer (U+0660) oder einem Unicode Leerzeichen (U+3000) beginnt, wird damit anders gelesen. Das ist auf der Textseite still; die Plan Gegenprobe meldet es, solange der Plan den Aufruf zeigt. Sie zeigt ihn nicht, wenn eine SQL Funktion eingesetzt wird oder wenn `PlannerTables` beim Rückfall `$n` durch `null` ersetzt und der Planer einen strikten Aufruf mit `NULL` wegfaltet. Sehr fern vom Code; als benannte Grenze aufnehmen oder die zwei Prüfungen an den Bezeichnerregeln des Servers ausrichten.

### H3 · H2 der Codex Prüfung: der Fall der größeren Kennung ist ungenau formuliert

`ai.openapi.yaml`, README und Selbstprüfung sagen, bei größerer Cursor UUID bleibe die Zeile in der Seite, „solange die Position von 500 Nanosekunden vor bis 499 Nanosekunden nach der Zeile liegt“. Nach `(started_at, id) < (gerundet, Kennung)` bleibt sie für jeden Abstand ab −500 ns in der Seite, auch ab +500 ns (dann ist der gerundete Zeitpunkt größer). Richtig ist: sie fällt erst bei −501 ns heraus. Vorschlag: „bleibt in der Seite für jede Position ab 500 Nanosekunden vor der Zeile und fällt erst bei 501 Nanosekunden davor heraus“.

### H4 · F1: „in jedem Zustand“ und die Stelle von 500 in der Reihenfolge der Routen

Vertrag und Regel 2 sagen „in jedem Zustand 500“. Vorher kommen weiterhin 400 (Sprache), 404 (Objekt nicht lesbar, fremde oder andere Ausführung) und 409 für eine nicht erfolgreiche Ausführung; nachher stehen die Prüfungen, die der Bruch überholt: am Wiki `wiki.edit` (403) und Archiv (409), an der Anforderung `requirement.edit`, verworfene Anforderung und Feldregel. Das Verhalten ist folgerichtig und gleich wie bei den Feldbrüchen von TASK-158, aber die Reihenfolge in den Beschreibungen von `takeover` und `result` (Javadoc und Vertrag) nennt die Stelle des technischen Fehlers nicht. Vorschlag: „für eine erfolgreiche Ausführung mit vorhandener Vorschlagszeile an einem lesbaren Objekt“ und die Stelle von 500 in beiden Reihenfolgen nennen.

### H5 · Kleinigkeiten

- Javadoc von `StoredReferencesSql.WHOLE_STATES` nennt als Vollständigkeitstest `StoredReferencesTest`; es ist `StoredReferencesSqlTest`.
- `aSuggestionThatIsGoneAnswersExpiredWhateverElseIsWrongWithItsRecord` läuft mit geänderter Konfiguration, nicht mit verlorenem `ai.use`. Der Code prüft den Ablauf vor beiden, die Aussage im README („unabhängig davon“) trägt also; ein zweiter Durchlauf würde sie auch belegen.
- `pg_stat_activity.query` ist auf `track_activity_query_size` (1024 Byte) gekürzt; ein langer aufgezeichneter Text vergleicht dann nicht mehr und würde fälschlich als Verstoß gemeldet (laut, nicht still).

## Gegenprüfung je Befund

### F1 · geschlossen

- Leser: Die einzigen Leser von `AiRuns.Suggestion.references()` sind `RequirementAssist.takeoverIn` und `WikiAssist.resultIn` (Suche über `backend/src/main`); `TicketAssist` und beide Dokumentwächter lesen den Text über `stillValid` und `shape`. `RunService.load` liefert Java `null` nur ohne lesbare Zeile (nicht erfolgreich, gelöscht, abgelaufen); sonst `path("references")`, also `MissingNode` für fehlenden Schlüssel und für jedes `sources`, das kein Objekt ist. `absent` ist nur noch `node == null`, `shape` weist `MissingNode` und JSON null mit `none` ab. `contentProblem` des Wikis liest die Bezüge des Plans, nicht der Zeile, und behält `ai.invalid_output`.
- Zustände: `WHOLE_STATES` deckt fehlenden Schlüssel und alle sechs JSON Typen für `references` sowie alle fünf Nicht Objekt Typen und ein Objekt ohne Schlüssel für `sources` ab; `StoredReferencesSqlTest` prüft das gegen `JsonNodeType`. Die drei Läufe (Anforderung, Wiki Abschnitt, Wiki ganze Fassung) laufen alle Zustände ungestört, mit geänderter Konfiguration und mit verlorenem `ai.use`; die Ticketklasse ebenso.
- Gegenproben `T159-F1-*`: gelesen, jede stellt genau den alten Zweig wieder her und fällt im genannten Test auf.
- Lauf: `AssistDocumentsApiTest#storedReferencesOfADocumentThatCannotBeReadAreATechnicalError+aSuggestionThatIsGoneAnswersExpiredWhateverElseIsWrongWithItsRecord` 2 von 2, `StoredReferencesTest` 8 von 8, `StoredReferencesSqlTest` 3 von 3 grün.

### F2 · offen (C1, C2)

Geschlossen sind die Wege des Berichts: Metadaten mit Katalogabfrage werden vor dem Treiber verweigert (`getTables` selbst, nicht erst `getStatement`), Arrays und ihre Ergebnismengen sind umhüllt, `createArrayOf` ist verweigert, jede `execute` Überladung mit Text wird auf jeder Anweisungsart aufgezeichnet, Schreibwege und Cursor einer Ergebnismenge, Blob und Clob sind verweigert. `ConnectionBuilder`, `SQLXML`, `Struct`, `Ref`, `RowId` werden umhüllt; `Savepoint` bleibt ein Wertobjekt ohne SQL Methode; `PooledConnection` und `XAConnection` gibt eine `DataSource` nicht aus. `getGeneratedKeys`, `getResultSet`, `getMoreResults` und die `prepareStatement` Überladungen mit Schlüsselangaben laufen im Durchlauf und werden aufgezeichnet (der Treiber hängt `RETURNING` an, der Vergleich über `startsWith` trägt das). Offen bleiben C1 und die Messlücken in C2.

Lauf: `JdbcSurfaceTest` 8 von 8 grün. Gegenproben `T159-F2-*` gelesen: jede fällt im genannten Test auf; `T159-F2-unwrap-allowed` über die Navigation im Durchlauf (`unwrap(Object.class)` gibt dann ein unbeobachtetes Objekt aus).

### F3 · geschlossen, mit H1 und H2

`unicodeName` und `unescape` folgen `str_udeescape` des Servers (doppeltes Fluchtzeichen, vier und sechs Stellen, Ersatzpaare in vierstelliger Form, Null und Werte über U+10FFFF abgelehnt, Prüfung des Fluchtzeichens wie `check_uescapechar`), Kürzung auf 63 Byte an einer Zeichengrenze auch für quotierte und `U&` Namen, `U&'…'` ohne Rückstrichbedeutung. Groß und Kleinschreibung faltet nur ASCII, wie der Server. Die Plan Gegenprobe liest `Function Name` und jeden deparsten Ausdruck mit Klammer im ganzen Plan (auch Filter, Bedingungen, Unterpläne) und meldet unlesbare Teile; sie läuft für jede Anweisung, die nicht `NEUTRAL` oder `UTILITY` ist, und `UTILITY` zählt als Schreiben. Eine vom Leser abgelehnte Form ist jetzt auch in `againstThePlanner` ein Fehler. Die Reichweite (Operatoren, implizite Umwandlungen, Trigger, Regeln, Standardwerte, eingesetzte Körper) steht gleich in Javadoc, README und Selbstprüfung.

Lauf: `ReadsReportNamesTest` 7 von 7 grün. Gegenproben `T159-F3-*` gelesen und plausibel.

### H1 bis H3 der Codex Prüfung · erledigt (bis auf H3 oben)

Regel 7 von TASK-158 sagt Runden, Regel 8 nennt 167, 116 und sieben `T157-C2-*`; die Selbstprüfung von TASK-158 nennt 82 Formen mal sechs (492), neun Aufzeichnungstests, die erneut umhüllte Verbindung und die richtige Richtung der roten Cursorfälle. `ai.openapi.yaml` setzt für das Beispiel dieselbe Kennung voraus; zur Formulierung des Falls der größeren Kennung siehe H3.

## Gelaufen

Lokal gegen PostgreSQL 16.15, nur gezielt: `JdbcSurfaceTest`, `ReadsReportNamesTest`, `StoredReferencesSqlTest`, `StoredReferencesTest` und zwei Methoden von `AssistDocumentsApiTest`, alle grün; eine temporäre Probe für C1 und C2 (nicht im Stand); Schreibweisen von H1 direkt mit `psql`. Nicht gelaufen: Vollsuiten, Browserdateien, Gegenproben (Vorgabe vom 2. Dezember 2026).

## Nachprüfung 2026-12-10

Bericht: /mnt/project-files/a16/REVIEW_TASK-159_CLAUDE_RECHECK.md. C1 und H1 bis H5 geschlossen, C2 teilweise. Neu: N1 `TypeLookup.is` lässt sich mit fünf Texten täuschen (Kommentar mit \r, query_to_xml, set_config, pg_read_file, public.pg_type), N2 `--` Kommentar endet beim Server auch an \r. Empfehlung: kleines Nachbessern im Testwerkzeug.
