# Eigene Gegenprüfung von TASK-162 vor dem Ergebnis PR

Gegenprüfung gegen den fertigen Stand, im Stil der Codex Berichte, gegen [REVIEW_TASK-161_PR-405.md](REVIEW_TASK-161_PR-405.md). Holgers Auftrag: alles beheben (F1 bis F3, H1 bis H5; H3 verlangt keine Änderung). Der Produktcode ändert sich nicht, es gibt keine Migration.

Vorgehen nach Regel 1 (berichtigt durch TASK-163): Auf dem Stand von main rot gesehen sind die Tests zu F3 (vier rote Tests mit Ausgaben in [REVIEW_TASK-162_RED_RUNS.md](REVIEW_TASK-162_RED_RUNS.md)); zu F1 steht dort ein grüner alter Test nach ausgelassenem `isLast` und ein roter auf dem neuen Stand, ein unmittelbarer roter Lauf auf main fehlte (die Reichweite der Zellen auf main misst TASK-163); zu F2 gab es keinen roten Lauf, weil das Verhalten schon stimmte (benannte Abweichung von Regel 1). Je Befund ist die Klasse aufgezählt, bevor ein Satz mit „alle“, „nur“ oder „jede“ geschrieben wurde, und jede Aussage über den Treiber ist an einer Messung am Draht (PostgreSQL 16.15, pgjdbc 42.7.13) belegt, nicht aus der Erinnerung. Die Gegenproben sind in sauberen Arbeitsbäumen gelaufen.

## Ergebnis

F1 bis F3 und H1 bis H5 sind behoben, ebenso die Befunde C1 bis C5 und die Hinweise N1 bis N10 der getrennten Prüfung (Abschnitt „Getrennte Prüfung“). Was diese Prüfung selbst fand und behob:

- **S1, die Selbstprüfung von TASK-161 behauptete „über `getGeneratedKeys` allein nicht erreichbar“, und das war falsch.** Der Austausch der Öffnung allein über `getGeneratedKeys()` nach einem fehlschlagenden Stapel mit Schlüsseln ist erreichbar (gemessen: SQLSTATE 23505, danach liefert `getGeneratedKeys()` ein neues, leeres Ergebnisobjekt, das alte ist geschlossen). Der Fall steht jetzt als Test (`theKeysOfAFailedBatchAreANewObjectAndTheEarlierOneIsClosed`) und in der Tabelle von F2; die Aussage in README und Kommentaren ist berichtigt.
- **S2, der erste Lauf der Gegenproben ließ drei Einträge überleben.** (a) `T162-F1-positioning-without-isLast`: die verweigerte erste `next()` Abfrage verdeckte `isLast`; der Test hat jetzt einen dritten Zug „`isLast` ohne vorheriges `next`“ mit eigener Erwartung. (b) `T162-F3-close-keeps-the-statement`: der Fall `P(S_1), C(S_1), D(S_1)` fehlte (Beschreibung eines geschlossenen Namens ohne erneutes Parse); er steht jetzt in `aNameClosedAndParsedAgainIsAnotherStatement` mit der Verletzung „whose text the tap never saw“. (c) `T161-F1-opening-before-the-driver`: der Eintrag erwartete einen Test, den die neue Matrix ersetzt; er erwartet jetzt den Test der Matrix `everyOverloadOfEveryExecutionMethod...`.
- **S3, acht ältere Einträge hatten nach der Umschreibung von `WireTap` ihren Ersatztext verloren** (`T159-F2-wire-*`, `T160-F1-wire-*`, `T161-F2-model-first-parse-wins`); die Prüfung `tools/mutations/run.py --check` meldete sie, sie sind auf den neuen Code umgeschrieben. Drei ausgemusterte Einträge von TASK-160 tragen jetzt ihre vollständigen ursprünglichen Änderungstexte im Feld `retired_texts` des Manifests (H4).
- **S4, die Zählung der Beschreibung zählt Teile, nicht Parse Nachrichten.** Ein Semikolon in einem Literal teilt den Text der Nachricht und den vorbereiteten Text an derselben Stelle; die Beschreibung bleibt eine Beschreibung und `describes` zählt zwei. Das ist gemessen, im README genannt und getestet (`aSemicolonInsideALiteralOfThePreparedTextSplitsBothSidesAlikeAndTheCountIsPerPart`); ein Vorentwurf des README sagte hier fälschlich „Verletzung“.
- **S5, die Sichtbarkeit der Abläufe:** `JdbcSurfaceTest.account` und `Accounted` sind jetzt paketweit sichtbar, damit `DescribeFlowTest` echte Abläufe aus `WireTap.Session` Nachrichten durch dieselbe Buchführung schickt wie der Durchlauf.

## F1: Drahtnachweis der Verweigerung

Ursache: `moveIsSafe` ließ jedes `E` passieren, solange irgendeine Aufzeichnung bestand, leerte und beendete dabei die Aufzeichnung für die folgenden Rückwege, kehrte im 0100E Fall vor der Drahtabfrage zurück und prüfte keinen Rückgabewert. Neu: `HeldStatementsRejectionOnTheWireTest` ist eine Tabelle aus Fällen, Phasen, Rückwegen und Zügen; jede Zelle bekommt einen frischen Cursor an der Blockgrenze, der aufgelöste Text jedes `E` wird mit der Aufzeichnung verglichen (genau dieser Text, mit der benannten Umschreibung des Treibers für Callable Aufrufe und `UNKNOWN` immer als fremd, auch bei einem gleichlautenden Eintrag der Aufzeichnung; Berichtigung durch TASK-163), und bei Verweigerung sind es null `E`.

| Variante der Klasse | Beleg |
| --- | --- |
| Fälle: 22 (zwei Anweisungen in einem Text 0100E als `Statement` und `PreparedStatement`; `executeUpdate` und `executeLargeUpdate` einer einfachen Anweisung mit einem Text, der Zeilen liefert, 0100E; Serverfehler 22012 nach der ersten Anweisung, ohne und mit einem früher offenen Cursor; `Statement.execute`, `executeUpdate`, `executeLargeUpdate` je mit `int[]` (0A000), mit `String[]` (nimmt den Ausführungsweg) und mit ungültigem `int` (22023); `PreparedStatement.executeQuery(String)` 42809; fehlschlagender Stapel mit Schlüsseln 23505 für `executeBatch` und `executeLargeBatch`; `CallableStatement` mit geändertem OUT Typ 42821; `PreparedStatement` mit zwei Ergebnissen, mit und ohne abgewiesenen Aufruf; `Statement` mit zwei Ergebnissen, dessen erstes offen gehalten wird) | `cases()` in `HeldStatementsRejectionOnTheWireTest` |
| Lagen der Aufzeichnung: BEFORE (die frühere Ausführung lief vor ihr, der abgewiesene Aufruf unter ihr), UNRECORDED (beides lief vor ihr), SAME (beides unter der laufenden), LATER (beides unter einer beendeten, eine spätere läuft); wo eine Lage nur die Schritte einer anderen wiederholen würde, gibt es sie für den Fall nicht | `Phase {BEFORE, UNRECORDED, SAME, LATER}`, `recordAt(phase, 0 bis 2)`: 81 Lagen über die 22 Fälle |
| Rückwege: `getResultSet`, `getGeneratedKeys`, erstes Ergebnis, `getStatement().getResultSet`, `getMoreResults()`, `getMoreResults(CLOSE_CURRENT_RESULT)`, `getMoreResults(KEEP_CURRENT_RESULT)` | sieben `WAYS`; `getMoreResults` erst nach nachweislich erreichtem zweiten Ergebnis |
| Züge je Zelle: `next`, `isLast` nach der ersten Zeile, `isLast` ohne die erste Zeile (direkte Erwartung R, n oder bei geschlossenem Ergebnis „xR“) | drei Züge; 81 Lagen × 7 Wege × 3 Züge = 1701 Zellen, jede mit Erwartungsbuchstabe (R verweigert, r lesbar mit Wert der zweiten Zeile, s lesbar bis zum Ende einer Ein Zeilen Menge, e leer, n null, x geschlossen 55000) |
| Die Prüfung eines Rückwegs verändert die Aufzeichnung der folgenden nicht | die Aufzeichnung wird je Zelle neu begonnen, `recordedSoFar()` liest ohne zu beenden; jede Zelle vergleicht die aufgezeichneten Anweisungen und `isRecording()` vor und nach Bewegung und Abgleich und meldet eine Änderung |
| Der Vergleich selbst: fremder Text, der benannte Callable Umschreibung, nicht benannte Umschreibung | `theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly` |
| Gegenproben | `T162-F1-positioning-without-isLast`, `-without-next`, `-getresultset-opening-dropped`, `-wire-execute-text-unresolved`, `-unheld-accepts-any-execute`, `-unheld-any-recording-suffices`, `-unheld-rewrite-unnamed`, `-refusal-after-the-driver-call` (null `E` bei Verweigerung), `-check-ends-the-recording`, `-readable-control-is-any-move`, `-getmoreresults-not-called`, `-unrecorded-phase-records-early` |

Zum Wert der lesbaren Kontrolle (`next:2`): ein Fehler des Aufzeichners, der eine lesbare Zelle mit falschem Wert liefert, ohne dass sich der Draht ändert, ist nicht möglich (der Aufzeichner wirft oder reicht an den Treiber durch); die Bedingung ist deshalb eine Prüfung des Prüfstands und hat keinen eigenen Eintrag. Die Bedingung `executes > 0` dieser Kontrolle ist durch `T162-F1-readable-control-is-any-move` gestützt.

Rot vorher: die alte Klasse bleibt mit der Mutation „`isLast` aus `POSITIONING`“ grün (6 Tests, 0 Fehler, siehe RED_RUNS); die neue Tabelle scheitert daran.

## F2: Ablehnungs- und Rückwege

| Variante der Klasse | Beleg |
| --- | --- |
| Fehlschlagender Stapel mit Schlüsseln, 23505, `executeBatch` und `executeLargeBatch`; die erste Anweisung wurde gesendet, aber nicht am Draht gemessen (das Fenster des Aufrufs wird in der Tabelle verworfen; berichtigt durch TASK-163, siehe dort zu F2) | zwei Fälle der Tabelle von F1; `theKeysOfAFailedBatchAreANewObjectAndTheEarlierOneIsClosed` (Identitätswechsel von `getGeneratedKeys`, zwei Spalten) |
| Callable mit OUT Ergebnis und nachträglichem Treiberfehler 42821 | Fall „CallableStatement.execute with a changed OUT type“; Umschreibung des Treibers im Vergleich |
| `getMoreResults` mit Schließmodus | drei Rückwege `getMoreResults()`, `(CLOSE_CURRENT_RESULT)`, `(KEEP_CURRENT_RESULT)` im Fall mit zwei Ergebnissen |
| `Statement` Überladungen: `int[]` 0A000, `String[]` nimmt den Ausführungsweg, ungültiges `int` 22023 | je für `execute`, `executeUpdate`, `executeLargeUpdate`; die Ausführungsfenster der drei `String[]` Aufrufe (die Aufrufe laufen, kein Fehler) werden in der Tabelle verworfen, gemessen ist der Rückweg danach (berichtigt durch TASK-165, F3) |
| `executeUpdate` und `executeLargeUpdate` einer einfachen Anweisung mit einem Text, der Zeilen liefert (0100E, vom Treiber ausgeführt und danach abgewiesen) | zwei Fälle der Tabelle |
| Serverfehler mit einem früher offenen Cursor | Fall „… and an earlier open cursor“ |
| Durchlauf über alle JDBC Methoden mit gezielten Folgen (Regel 3) | **nicht umgesetzt, benannte Abweichung**: die Folgen stehen in der Drahttabelle; ein Durchlauf mit einem Aufruf je Methode stellt die Zustände der Folgen (Fehlerzustand, zweites Ergebnis, Cursor an der Blockgrenze) nicht her; Begründung im README |
| Serverfehler mit SQLSTATE und Nachweis der ersten Ausführung am Draht | der erste der beiden 22012 Aufbauten („… with a server error after the first statement“, ohne früheren offenen Cursor): sein Ausführungsfenster verlangt ein `E` der ersten Anweisung. Der zweite Aufbau (mit früher offenem Cursor) hat dieses Fenster nicht, es wird verworfen; belegt ist dort nur der Rückweg danach (berichtigt durch TASK-165, F3) |
| Alle Überladungen aller Ausführungsmethoden mit ihrem Ausgang (abgewiesen, ausgeführt, angenommen) als Tabelle, als Ganzes verglichen | `everyOverloadOfEveryExecutionMethodLeavesTheOpeningOfTheCursorAsTheDriverLeftTheResult` (`OUTCOMES`) |
| Aussagen in README, Kommentaren und Javadoc des Hooks | README: 0A000 nur für `int[]`, Formen ohne Text gemessen, Austausch über `getGeneratedKeys` erreichbar; Javadoc von `HeldStatements.failed` nennt die vier Wege, auf denen der Treiber einen Aufruf nimmt, und rechnet eine neue offene Öffnung dem späten Treiberfehler zu |
| Gegenproben | `T162-F2-accepted-call-keeps-the-earlier-opening`, `T162-F2-callable-rewrite-unrecorded` und die geänderten `T161-F1-*` |

## F3: Beschreibung an die Parse Instanz

Ursache: Die Buchführung verglich Namen und Text, nicht die Instanz eines Parse. `WireTap.Message` trägt jetzt Sitzung (`session`) und Instanz (`instance`); die Instanz zählt je Verbindung (jede Verbindung beginnt bei 1, sonst wäre die Sitzung in der Bedingung überflüssig), ein zweites `P` desselben Namens, auch des unbenannten, ersetzt sie, `C` einer Anweisung und `Q` (für die unbenannte) beenden sie, `D` und `C` tragen die aktuelle Instanz (0, wenn die Anweisung nicht bekannt ist).

| Variante der Klasse | Beleg |
| --- | --- |
| Beschreibung nach dem eigenen Parse: genau eine, keine Verletzung | `theFlowThatIsADescribeIsGrantedOnceAndNothingElseInThatConnectionIsNeeded` |
| `P("",A), P("",A), D("S:")`: eine Beschreibung für die noch gültige Instanz, nicht zwei | `theUnnamedStatementTheNextParseReplacedIsNotTheOneTheDescribeResolvesTo` |
| `P(S_1), C(S_1), P(S_1), D(S_1)` und `P(S_1), C(S_1), D(S_1)` | `aNameClosedAndParsedAgainIsAnotherStatement` (eine Beschreibung; und die Verletzung für den geschlossenen Namen) |
| einfache Anfrage zerstört die unbenannte Anweisung | `aSimpleQueryDestroysTheUnnamedStatementSoALaterDescribeResolvesToNothing` |
| gleicher Name und Text auf zwei Verbindungen (beide Instanz 1, nur die Sitzung unterscheidet) | `theSameNameAndTextOnAnotherConnectionIsNotTheSameStatement` |
| mehrere Anweisungen in einem vorbereiteten Text (der Treiber parst und beschreibt jeden Teil für sich, der zweite Teil trägt ein führendes Leerzeichen) | `theDriverParsesAndDescribesEachStatementOfATextWithSeveralStatementsOnItsOwn` (gemessen) |
| Semikolon im Literal | `aSemicolonInsideALiteralOfThePreparedTextSplitsBothSidesAlikeAndTheCountIsPerPart` (Grenze der Zählung, benannt) |
| Echte Nachrichten statt Handarbeit | Instanzen und Sitzungen: `WireTapTest.everyMessageNamesItsConnectionAndEveryParseMakesANewInstanceThatADescribeAndACloseResolve` |
| Kommentar zur gekreuzten Reihenfolge nennt die Namen richtig | `JdbcSurfaceTest`, Kommentar korrigiert |
| Gegenproben | `T162-F3-instance-not-counted`, `-describe-instance-unresolved`, `-close-keeps-the-statement`, `-simple-query-keeps-the-unnamed-statement`, `-describe-ignores-instance`, `-describe-ignores-connection`, `-describe-against-the-whole-text` |

Rot vorher (nur F3): vier von sechs Tests der neuen Klasse scheitern auf dem Stand von main (RED_RUNS). Für F1 und F2 siehe die Berichtigung im Vorgehen oben.

## Hinweise

| Hinweis | Behebung | Beleg |
| --- | --- | --- |
| H1 Sitzungsmodell und Treiber | README bezieht „Close einer Anweisung schließt ihre Portale“ auf das Modell des Taps; die Namensvergabe des Treibers ist mit der Quelle von pgjdbc 42.7.13 (`QueryExecutorImpl.sendParse`) belegt und als Beobachtung gekennzeichnet; Modelltest für abgewiesenes Parse und gleichnamigen SQL `DECLARE` nach Transaktionsende | `WireTapTest.aPortalNameThatSqlMakesAgainAfterTheTransactionEndedKeepsTheStaleTextInTheModel` (benannte Grenze), README |
| H2 Plan | Die stabile Anwendungsfunktion erscheint im Plan als `'0.5'::double precision`, die Systemfunktion als `random()`; die Kollision entsteht aus Anwendungsname im Text und Systemname im Plan; „meldet jede volatile Funktion“ ist an Sichtbarkeit und Namenskollision gebunden | Planwortlaut in `ReadsContinuedLiteralsTest` geprüft (auch gegen 16.15), README an zwei Stellen |
| H3 Vertrag und Typvorlagen | keine Änderung nötig (Bericht) | unverändert |
| H4 Zählung, Selektor, Texte | 14 statt 17 Einträge (8 `T161-F1`, 1 `T158-F2.3-record-after-call`, 5 `T160-F1-c1`) in TODO und Selbstprüfung von TASK-161 berichtigt; F4 Beschreibung nennt die verdeckte Systemfunktion; drei ausgemusterte Einträge mit vollen Texten; die Schlusszeile von TASK-161 schreibt den älteren vollen Lauf nicht mehr der CI oder Codex zu | `retired_texts`, `tests/test_mutations.py` |
| H5 lokale Projektpfade | Alle Pfade `/mnt/project-files/...` in TODO.md, DECISIONS.md und den Berichten sind auf den Namen der Datei gekürzt; die Berichte im Repository enthalten nur noch Namen | `grep` über das Repository ohne Treffer |

## Getrennte Prüfung

Die getrennte Claude Prüfung (docs/REVIEW_TASK-162_CLAUDE.md) ergab nachbessern ohne Eingriff am Aufzeichner; das Verhalten stimmte in allen gemessenen Varianten, offen waren Nachweis und Text. Alle Punkte sind bearbeitet:

| Punkt | Behebung |
| --- | --- |
| C1 Lage BEFORE in drei Fällen nur ein Duplikat | Die Tabelle hat vier Lagen. `recordAt(phase, 0 bis 2)` legt fest, vor welchem Schritt die Aufzeichnung beginnt; UNRECORDED lässt den abgewiesenen Aufruf vor der Aufzeichnung laufen. Ein Fall hat nur die Lagen, die sich unterscheiden: BEFORE fehlt, wenn die frühere Ausführung keinen für die geprüfte Bewegung relevanten Cursor hinterlässt (fünf Fälle haben eine frühere Anweisung oder Ausführung im Aufbau und trotzdem kein BEFORE; die Begründung „keine frühere Ausführung“ war zu grob, berichtigt durch TASK-163). 22 Fälle, 81 Lagen, 1701 Zellen; die Zahlen in README, TODO und Klassendoku sind berichtigt. Gegenprobe `T162-F1-unrecorded-phase-records-early`. Gemessen: ohne Aufzeichnung abgewiesen, dann `record()`, ergibt `R` ohne `Execute` (so auch die Probe der Prüfung). |
| C2 Fall `executeUpdate` fehlte | Zwei Fälle (`executeUpdate`, `executeLargeUpdate`, 0100E); Javadoc von `HeldStatements.failed` und Klassendoku nennen beide gleich. |
| C3 Regel 3, Durchlauf | Benannte Abweichung vom Wortlaut (README, TODO, oben): die Folgen stehen in der Drahttabelle. |
| C4 Teilregeln ohne Gegenprobe | Fünf neue Einträge (siehe F1); die Schicht von `T162-F2-callable-rewrite-unrecorded` heißt jetzt „Prüfstand“. Der Wert der lesbaren Kontrolle hat keinen Eintrag, Begründung bei F1. |
| C5 ID Liste und Zeitpunkte | Siehe „Gegenproben“ unten. Zeitpunkte: S3 (acht umgeschriebene ältere Einträge) lag vor Lauf 1 und diese Einträge liefen in Lauf 1 mit; die Behebung der drei Überlebenden von Lauf 1 (S2) lag vor Lauf 2; der Semikolon Test (S4) und der Test zu `isLast` ohne erste Zeile sind in Lauf 3 enthalten; Lauf 3 und 4 laufen auf dem Stand nach der getrennten Prüfung. |
| N1 | Fall „Statement with two results and the first kept“. |
| N2 | Fall „… server error … and an earlier open cursor“. |
| N3 | Die Spaltenzahl der Schlüssel wird aus der Tabelle gelesen (`select * from pr_k`), nicht mehr als 2 festgelegt. Offen bleibt der grüne Lauf der CI auf PostgreSQL 18 (Codex maß dort eine Spalte). |
| N4 | README: fünf Arten, vier mit Ausnahme, die fünfte ist der angenommene Aufruf; `PreparedStatement.executeQuery()` steht nicht mehr bei den angenommenen; Javadoc von `failed` ebenso. |
| N5 | `DescribeFlowTest`: genau zwei Verletzungen, mit Begründung. |
| N6 | README: der Abgleich ist je Teil; der Fall `select ' ; '::text` gegen `select ';'::text` ist als benannte Grenze genannt (unschädlich). |
| N7 | `RESULTS` und `Again` in `HeldStatementsRejectedExecutionTest` entfernt. |
| N8 | Die Verweise in der Selbstprüfung von TASK-160 sagen, dass die Dateien nicht im Repository liegen. |
| N9 | Der Bericht liegt als docs/REVIEW_TASK-162_CLAUDE.md im Ergebnis PR. |
| N10 | Abweichung von Regel 1 bei F2 (kein roter Lauf, weil das Verhalten schon stimmte) steht in der Übergabe. |

## Gegenproben

Alle Läufe in einem sauberen Arbeitsbaum des jeweiligen Commits, gegen PostgreSQL 16.15 lokal. Der Selektor von Lauf 3 ist `python3 tools/mutations/run.py --ids T162- T161-F1 T161-F2 T161-F3 T160-F1-wire T160-F1-c1 T160-H4 T159-F2-wire T158-F2.3-record-after-call`; er wählt 53 Einträge (die 21 `T162-`, die 8 `T161-F1`, 1 `T161-F2`, 4 `T161-F3`, die berührten `T160-F1-wire`, `T160-F1-c1`, `T160-H4`, `T159-F2-wire` und `T158-F2.3-record-after-call`).

- Lauf 1 (Stand 56ea00b): derselbe Selektor mit den damals 16 `T162` Einträgen, 48 Einträge (16 + 8 + 1 + 4 + 8 + 5 + 2 + 3 + 1). Eine ausgegebene ID Liste von Lauf 1 und 2 liegt nicht mehr vor und lässt sich aus dem Verlauf nicht rekonstruieren; der Erfolg steht in Lauf 3 (53 Einträge: 49 erkannt wie erwartet, 3 erkannt mit einem anderen ersten roten Test, 1 mit Kompilierfehler, nämlich `T162-F1-check-ends-the-recording`, also 52 erkannt und kein „alle 53“) und Lauf 4 (die zwölf `T162-F1`, darunter der eine, der in Lauf 3 nicht kompilierte, jetzt erkannt), nicht in Lauf 1 und 2 allein (berichtigt durch TASK-165, H3). Drei nicht erkannt (`T161-F1-opening-before-the-driver`, `T162-F1-positioning-without-isLast`, `T162-F3-close-keeps-the-statement`), Behebung siehe S2.
- Lauf 2 (Stand 711f012): `--ids T162- T161-F1`, 24 Einträge (16 + 8), alle erkannt.
- Lauf 3 (Stand 4cb8c96, nach der getrennten Prüfung): 53 Einträge. Von den fünf neuen Einträgen waren vier beim ersten Lauf nicht in Ordnung: drei wurden von einem anderen als dem erwarteten ersten Test erkannt (Erwartung im Manifest korrigiert), einer (`check-ends-the-recording`) ließ sich nicht kompilieren (falscher Rückgabetyp der Mutation). Dabei zeigte sich außerdem, dass die Prüfung „die Aufzeichnung endet nicht“ nur die Liste verglich, nicht den Zustand der Aufzeichnung; `HeldStatements.isRecording()` und der Vergleich des Zustands vor und nach jeder Zelle kamen dazu.
- Lauf 4 (Stand c0206c6, letzter Stand der Tests): `--ids T162-F1`, 12 Einträge, alle erkannt.

Die Stände der Läufe sind lokale Zwischenstände vor dem Zusammenfassen zu einem Commit; die Tests und der Code entsprechen dem Endstand (nach Lauf 4 änderten sich nur Kommentare, die Erwartung zweier Manifesteinträge und Texte).

Ausgegebene ID Liste von Lauf 3:

| ID | Ergebnis | Erster roter Test |
| --- | --- | --- |
| `T158-F2.3-record-after-call` | erkannt | `aStatementTheServerRefusesIsRecordedToo` |
| `T159-F2-wire-fastpath-unnoted` | erkannt | `theFunctionCallsOfALargeObjectAreSeenWhichNoStatementShows` |
| `T159-F2-wire-bind-unnoted` | erkannt | `theExecutionOfAStatementParsedEarlierUnderANameIsSeenWithItsText` |
| `T159-F2-wire-name-unkept` | erkannt | `theExecutionOfAStatementParsedEarlierUnderANameIsSeenWithItsText` |
| `T160-F1-wire-execute-unnoted` | erkannt | `theContinuationOfACursorIsSeenAsAnExecuteOfItsPortalWithTheTextOfItsStatement` |
| `T160-F1-wire-execute-without-text` | erkannt | `anExecuteIsBoundToThePortalAndTheTextOfTheStatementThePortalWasBoundTo` |
| `T160-F1-wire-portal-unkept` | erkannt | `anExecuteIsBoundToThePortalAndTheTextOfTheStatementThePortalWasBoundTo` |
| `T160-F1-wire-close-statement-keeps-portals` | erkannt | `closingAPortalOrAStatementForgetsItAndClosingAStatementClosesItsPortals` |
| `T160-F1-wire-close-portal-keeps` | erkannt | `closingAPortalOrAStatementForgetsItAndClosingAStatementClosesItsPortals` |
| `T160-F1-wire-simple-query-keeps-unnamed` | erkannt | `theUnnamedStatementAndPortalFollowTheRulesOfTheProtocol` |
| `T160-F1-wire-unknown-type-dropped` | erkannt | `everyTypeThatCarriesSqlOrCallsAFunctionIsNotedAndNoOtherTypeIsNotedAndAnUnknownTypeIsNotedAsSuch` |
| `T160-F1-wire-describe-unresolved` | erkannt | `aDescribeNamesTheStatementOrPortalItDescribes` |
| `T160-H4-describe-without-flow` | erkannt | `aDescribeIsGrantedFromTheFlowOfTheProtocolAndNeverFromTheFlagAndTheTextAlone` |
| `T160-H4-describe-ignores-bind` | erkannt | `aDescribeIsGrantedFromTheFlowOfTheProtocolAndNeverFromTheFlagAndTheTextAlone` |
| `T160-F1-c1-opening-at-proxy` | erkannt | `theCursorOfAnExecutionBeforeTheRecordingIsRefusedOnEveryResultSetItsStatementHandsOutAgain` |
| `T160-F1-c1-opening-set-once` | erkannt | `aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable` |
| `T160-F1-c1-opening-never-set` | erkannt | `aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable` |
| `T160-F1-c1-opening-cursor-always` | erkannt | `whetherAResultSetHoldsACursorIsDecidedWhenItIsMadeAndNotByALaterFetchSize` |
| `T160-F1-c1-getresultset-without-opening` | erkannt | `aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable` |
| `T161-F1-opening-before-the-driver` | erkannt | `everyOverloadOfEveryExecutionMethodLeavesTheOpeningOfTheCursorAsTheDriverLeftTheResult` |
| `T161-F1-opening-taken-only-once` | erkannt | `aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable` |
| `T161-F1-opening-not-taken-after-batch` | erkannt | `anAcceptedBatchUnderTheRecordingTakesTheOpeningOfItsOwnAndNotTheOneOfTheEarlierCursor` |
| `T161-F1-sweep-prepared-family-dropped` | erkannt | `noMethodOfAnyJdbcInterfaceRunsSqlUnseenOrHandsOutAnUnobservedObject` |
| `T161-F3-describe-of-any-statement` | erkannt | `aDescribeIsGrantedOnlyForTheStatementItsParseNamesAndOnlyWhenTheDescribeFollowsTheParse` |
| `T161-F3-describe-text-unchecked` | erkannt | `aDescribeIsGrantedOnlyForTheStatementItsParseNamesAndOnlyWhenTheDescribeFollowsTheParse` |
| `T161-F3-describe-before-the-parse` | erkannt | `aDescribeIsGrantedOnlyForTheStatementItsParseNamesAndOnlyWhenTheDescribeFollowsTheParse` |
| `T161-F3-describe-unknown-skipped` | erkannt | `aDescribeIsGrantedOnlyForTheStatementItsParseNamesAndOnlyWhenTheDescribeFollowsTheParse` |
| `T161-F2-model-first-parse-wins` | erkannt | `theSessionModelFollowsWhatTheClientSentAndNeverWhatTheServerAnswered` |
| `T161-F1-c1-failure-never-replaces` | erkannt | `aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution` |
| `T161-F1-c1-failure-always-replaces` | erkannt | `theCursorOfAPreparedStatementSurvivesTheRejectionOfExecuteQueryWithAText` |
| `T161-F1-c1-failed-hook-not-called` | erkannt | `aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution` |
| `T161-F1-c1-held-results-not-captured` | erkannt | `theCursorOfAPreparedStatementSurvivesTheRejectionOfExecuteQueryWithAText` |
| `T162-F1-positioning-without-isLast` | erkannt | `aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution` |
| `T162-F1-positioning-without-next` | erkannt | `aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution` |
| `T162-F1-getresultset-opening-dropped` | erkannt | `aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution` |
| `T162-F1-wire-execute-text-unresolved` | erkannt | `aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution` |
| `T162-F1-unheld-accepts-any-execute` | erkannt | `theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly` |
| `T162-F1-unheld-any-recording-suffices` | erkannt | `theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly` |
| `T162-F1-unheld-rewrite-unnamed` | erkannt | `theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly` |
| `T162-F1-refusal-after-the-driver-call` | erkannt, anderer erster Test (Erwartung im Manifest angepasst) | `theOverloadsOfAPlainStatementThatTheDriverRejectsBeforeItTouchesTheStatementLeaveTheEarlierCursorRefused` |
| `T162-F1-check-ends-the-recording` | error | `` |
| `T162-F1-readable-control-is-any-move` | erkannt, anderer erster Test (Erwartung im Manifest angepasst) | `aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused` |
| `T162-F1-getmoreresults-not-called` | erkannt, anderer erster Test (Erwartung im Manifest angepasst) | `aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused` |
| `T162-F1-unrecorded-phase-records-early` | erkannt | `aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution` |
| `T162-F2-accepted-call-keeps-the-earlier-opening` | erkannt | `everyOverloadOfEveryExecutionMethodLeavesTheOpeningOfTheCursorAsTheDriverLeftTheResult` |
| `T162-F2-callable-rewrite-unrecorded` | erkannt | `aFailingBatchWithKeysAndACallableWithAChangedOutTypeAreSafeToo` |
| `T162-F3-instance-not-counted` | erkannt | `theUnnamedStatementTheNextParseReplacedIsNotTheOneTheDescribeResolvesTo` |
| `T162-F3-describe-instance-unresolved` | erkannt | `theFlowThatIsADescribeIsGrantedOnceAndNothingElseInThatConnectionIsNeeded` |
| `T162-F3-close-keeps-the-statement` | erkannt | `aNameClosedAndParsedAgainIsAnotherStatement` |
| `T162-F3-simple-query-keeps-the-unnamed-statement` | erkannt | `aSimpleQueryDestroysTheUnnamedStatementSoALaterDescribeResolvesToNothing` |
| `T162-F3-describe-ignores-instance` | erkannt | `theUnnamedStatementTheNextParseReplacedIsNotTheOneTheDescribeResolvesTo` |
| `T162-F3-describe-ignores-connection` | erkannt | `theSameNameAndTextOnAnotherConnectionIsNotTheSameStatement` |
| `T162-F3-describe-against-the-whole-text` | erkannt | `theDriverParsesAndDescribesEachStatementOfATextWithSeveralStatementsOnItsOwn` |

Ausgegebene ID Liste von Lauf 4:

| ID | Ergebnis | Erster roter Test |
| --- | --- | --- |
| `T162-F1-positioning-without-isLast` | erkannt | `aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution` |
| `T162-F1-positioning-without-next` | erkannt | `aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution` |
| `T162-F1-getresultset-opening-dropped` | erkannt | `aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution` |
| `T162-F1-wire-execute-text-unresolved` | erkannt | `aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution` |
| `T162-F1-unheld-accepts-any-execute` | erkannt | `theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly` |
| `T162-F1-unheld-any-recording-suffices` | erkannt | `theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly` |
| `T162-F1-unheld-rewrite-unnamed` | erkannt | `theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly` |
| `T162-F1-refusal-after-the-driver-call` | erkannt | `theOverloadsOfAPlainStatementThatTheDriverRejectsBeforeItTouchesTheStatementLeaveTheEarlierCursorRefused` |
| `T162-F1-check-ends-the-recording` | erkannt, anderer erster Test (Erwartung im Manifest angepasst) | `aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused` |
| `T162-F1-readable-control-is-any-move` | erkannt | `aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused` |
| `T162-F1-getmoreresults-not-called` | erkannt | `aPreparedStatementThatRejectsATextOverloadKeepsItsEarlierCursorRefused` |
| `T162-F1-unrecorded-phase-records-early` | erkannt | `aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution` |

Das Manifest hat 347 aktive und 24 ausgemusterte Einträge, davon 21 neu (`T162-`); `tools/mutations/run.py --check` meldet keinen Eintrag, dessen Text fehlt oder doppelt vorkommt. Ein voller Lauf aller älteren Einträge ist nicht Teil dieses Nachweises und wurde nicht ausgeführt (Kriterium 2).

## Läufe

Ganze Klassen, lokal, PostgreSQL 16.15: `DescribeFlowTest` (7), `HeldStatementsRejectionOnTheWireTest` (8), `HeldStatementsRejectedExecutionTest` (5), `WireTapTest` (17), `ReadsContinuedLiteralsTest` (10) und die übrigen berührten Klassen (siehe Übergabe). Dazu `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `python3 -m unittest discover -s tests`, `tools/mutations/run.py --check` und `git diff --check origin/main...HEAD`. Die Vollsuiten laufen in der CI.
