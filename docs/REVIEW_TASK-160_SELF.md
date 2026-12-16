# Eigene Gegenprüfung von TASK-160 vor dem Ergebnis PR

Gegenprüfung gegen den fertigen Stand des Branches `claude/project-thread-1shuz2`, im Stil der Codex Berichte, gegen [REVIEW_TASK-159_PR-401.md](REVIEW_TASK-159_PR-401.md): Befunde F1 und F2, Hinweise H1, H2, H3 und H4.

Vorgehen nach Holgers Vorgabe vom 8. bis 14. Dezember 2026 (es soll diesmal halten) und der Prüfregel dieser Aufgabe: Eine Aussage mit „alle“, „nur“ oder „jede“ wird erst geschrieben, wenn die Klasse aus der Quelle aufgezählt ist (alle Nachrichtentypen des Protokolls, alle Zustände eines Portals, alle Arten der Zeichenkette, alle Trenntexte des Scanners, alle volatilen Systemfunktionen des Katalogs), nicht aus den Fällen, die der Bericht nannte.

1. Jeder Befund wurde zuerst als Test geschrieben und gegen main (e584e98) rot gesehen (Abschnitt „Rot auf dem vorigen Stand“; die roten Tests liegen als Diff in `red-on-main-tests.diff` (liegt nicht im Repository, nur im Projektordner der Aufgabe)).
2. Je Befund ist die ganze Klasse aufgezählt, mit einem Beleg je Variante (Abschnitte F1, F2, H1 bis H4).
3. Die Gegenproben `T160-*` (`tools/mutations`) sind wirklich gelaufen, in sauberen Worktrees des Commits (Abschnitt „Gegenproben“). Beim ersten Lauf überlebten sechs Einträge, einer scheiterte beim Übersetzen; daraus sind vier Tests nachgeschärft, ein Eintrag korrigiert und zwei als gleichwertig ausgemustert, dazu ist ein Eintrag ersetzt, weil die Plan Gegenprobe verallgemeinert wurde (Abschnitt „Gegenproben“, `retired` im Manifest).
4. Die ganzen Klassen der berührten Bereiche sind einmal als Ganzes gelaufen (Abschnitt „Läufe“). Vollsuiten und Browserdateien, die diesen Stand nicht berühren, laufen in der CI und in der Codex Prüfung. Die Gegenproben laufen dort nicht: die CI prüft nur das Manifest (`run.py --check`) und Codex wendet nach dem Auftrag keine Änderungen an Quelldateien an. Von den älteren Einträgen sind deshalb die 76 hier gelaufen, deren Datei diese Aufgabe verändert hat; die übrigen älteren Einträge sind nicht neu gelaufen.
5. Danach prüft ein getrennter Claude Faden den Stand gegen den Codex Bericht (Abschnitt „Getrennte Prüfung“).

## Ergebnis

Alle Befunde und Hinweise sind behoben. Was diese Gegenprüfung selbst gefunden hat, über die Fälle des Berichts hinaus:

- **S1, F1 war größer als das Portal von `fetchSize`:** Der Bericht nannte die Fortsetzung eines Cursors. Die Klasse ist das ganze Frontend Protokoll: Die Messung kannte nur `Q`, `P`, `B` und `F`, ein `Execute` (`E`) mit dem Portal, ein `Describe` (`D`), ein `Close` (`C`), die Steuerung (`H`, `S`, `X`), den Datenkanal (`d`, `c`, `f`) und die Anmeldung (`p`) kannte sie nicht. Jetzt steht jeder Nachrichtentyp mit seiner Klasse in `WireTap.FRONTEND`, ein Test prüft die Tabelle gegen die dokumentierte Liste (`BCfDEFHPQSXdcp`), und ein Typ außerhalb der Tabelle ist das sichtbare Ereignis `?` und eine Verletzung der Buchführung. Die Messung führt dazu pro Verbindung Buch über Anweisungen und Portale (benannte und unbenannte, `Close` einer Anweisung schließt ihre Portale, eine einfache Abfrage verwirft das Unbenannte), damit jedes `E` den Text seiner Anweisung trägt.
- **S2, die Messung allein hätte den Cursor nicht geschützt:** Ein Cursor, der vor der Aufzeichnung geöffnet wurde, wird mit `E` Nachrichten fortgesetzt, deren Text niemand aufgezeichnet hat. Die Buchführung kann das nur melden, nicht verhindern. `HeldStatements` verweigert deshalb während der Aufzeichnung jede Positionsmethode (`JdbcSurface.POSITIONING`: `next`, `previous`, `first`, `last`, `absolute`, `relative`, `beforeFirst`, `afterLast`, `isFirst`, `isLast`, `isBeforeFirst`, `isAfterLast`) einer Ergebnismenge mit `fetchSize` über 0, die unter keiner oder einer früheren Aufzeichnung geöffnet wurde (eine laufende Zählung `generation`). Welche dieser Methoden wirklich `E` senden, ist gemessen (`next`, `isLast`); die Liste ist trotzdem die ganze Gruppe, weil der Durchlauf über alle Methoden mit offenem Cursor jede fehlende Methode als nicht aufgezeichnete Fortsetzung meldet (die Gegenproben `T160-F1-positioning-without-*`).
- **S3, die Beschreibung (H4) hing nicht nur am Flag:** Der Befund nannte `Q` mit gleichem Text. Dieselbe Lücke hatten `B` und `E`: Die Ausnahme verlangt jetzt ein `P` mit dem Text der vorbereiteten Anweisung und ein `D` dieser Anweisung, und im Aufruf darf kein `Q`, `B` oder `E` denselben Text ausführen; ein Aufruf mit Beschreibung und Bind desselben Textes hat genau zwei Verletzungen (das `P` ist dann keine Beschreibung mehr, der Bind ist eine eigene Verletzung).
- **S4, F2 betraf jede Art der Zeichenkette und jeden Trenntext:** Der Bericht zeigte `UESCAPE '!'<Zeilenwechsel>''`. Die Regel des Servers (`quotecontinue` in `scan.l`) gilt für einfache, `E`, `B`, `X`, `N` und `U&` Zeichenketten und für jede Folge von Leerzeichen, Tabulator, Seitenvorschub, vertikalem Tabulator, einem Zeilenwechsel (`\n` oder `\r`), weiterem Leerraum und Zeilenkommentaren. `ReadsSql.continuation` bildet die Regel nach und ein Test vergleicht sie für alle 11111 Trenntexte aus bis zu vier Teilen der zehn Formen mit dem Server (mehr als 1000 setzen fort, mehr als 1000 nicht); die Messung am Server fand dabei, dass PostgreSQL 16 den vertikalen Tabulator nicht als Leerraum kennt und 18 (die CI) ihn kennt: der Leser folgt 18, ein serverunabhängiger Test hält die Stellen fest, und die Gleichheitsprobe lässt die Formen mit vertikalem Tabulator auf einem älteren Server aus.
- **S5, die Plan Gegenprobe war eine Liste statt der Klasse:** Eine erste Fassung meldete nur die zwölf Funktionen der Liste des Lesers. Die Klasse ist „jede volatile Funktion der Systemschemas“ (auf PostgreSQL 16 sind es 259 Einträge von `pg_proc` in `pg_catalog`, darunter `set_config`, `query_to_xml`, `random`): `ReadsReport.volatileSystemFunctions` fragt den Katalog (`pg_proc.provolatile`), und jede, die der Plan aufruft und der Text nicht nennt, ist ein Fehler. Gegenfälle: eine stabile Funktion (`now()`) und eine volatile, die der Text selbst nennt. Die echten Aufzeichnungen aller Pfade (`AssistApiTest`, `AssistDocumentsApiTest`) bleiben dabei grün.
- **S6, zwei Gegenproben überlebten, weil ein Test die Gruppe nicht festhielt:** Der Durchlauf verlangte nur „mindestens sechs Fortsetzungen“, die Familie mit dem vor der Aufzeichnung geöffneten Cursor hätte fehlen können, ohne dass ein Test rot wurde (`T160-F1-sweep-cursor-family-dropped`); beide Cursorfamilien stehen jetzt je mit `next` und `isLast` in der Liste der erwarteten Familien. Und der Rückstrich in einem `U&` Literal war nur für einfache Literale und `E` getestet (`T160-F2-backslash-in-plain-literal`): ein `U&'a'<Zeilenwechsel>'\' UESCAPE '!'` ist jetzt in jedem Trenntext Teil der Gleichheitsprobe.
- **S7, eine benannte Grenze fehlte:** Der Leser nimmt die Voreinstellungen des Servers für Zeichenketten an (`standard_conforming_strings = on`, `backslash_quote`). Die Anwendung ändert sie nirgends (Suche in Quelltext, Tests und `deploy/`), die Grenze steht jetzt im README.
- **S8, H1 hatte eine nicht belegte Hälfte:** Die Aussage „ein Lauf, der zu einer anderen Anforderung, Seite oder Sprachfassung gehört, antwortet 404 in jedem Zustand“ war nur für die Sprachfassung (Wiki) und für den erfolgreichen Lauf belegt. `AssistDocumentsApiTest.aRunOfAnotherObjectAnswersNotFoundInEveryStateAlsoWithABrokenRecord` belegt sie jetzt für Prüfung und Wiki Abschnitt in allen sechs nicht erfolgreichen Zuständen, mit unversehrtem und beschädigtem Bezug und mit abgelaufener Zeile (fremde Anforderung, fremde Seite, fremde Sprachfassung).
- **S9, die Verweigerung des Cursors hing an einer Größe, die man danach ändern kann:** Die Verweigerung entschied bei jedem Aufruf neu aus `getFetchSize() > 0`. `ResultSet.setFetchSize(0)` ändert aber nur die Größe des nächsten Blocks, der Cursor bleibt offen und der Treiber setzt ihn am Blockübergang mit `E` fort (er entscheidet nach dem Cursor, nicht nach der Größe). Mit `setFetchSize(0)` nach dem Start der Aufzeichnung wäre die Fortsetzung weder verweigert noch aufgezeichnet gewesen. Jetzt wird der Cursor einmal beim Anlegen der Ergebnismenge bestimmt (`HeldStatements.resultSet`), und `HeldStatementsRecordingTest.whetherAResultSetHoldsACursorIsDecidedWhenItIsMadeAndNotByALaterFetchSize` belegt beides: der Cursor wird trotz `setFetchSize(0)` weiter verweigert, und eine Ergebnismenge ohne Cursor wird durch ein späteres `setFetchSize(1)` nicht zum Cursor (`T160-F1-cursor-fetchsize-live`).

## F1: die Messung am Draht (Portal, Execute, Cursor)

Klasse und Beleg je Variante:

| Variante | Beleg |
| --- | --- |
| alle 14 Nachrichtentypen des Frontend Protokolls, die ein Client sendet, haben eine Klasse; ein anderer Typ ist ein Ereignis `?` | `WireTapTest.everyFrontendMessageTypeOfTheProtocolHasAClassAndTheTableHoldsNothingElse`, `everyTypeThatCarriesSqlOrCallsAFunctionIsNotedAndNoOtherTypeIsNotedAndAnUnknownTypeIsNotedAsSuch`; `T160-F1-frontend-table-incomplete`, `T160-F1-wire-unknown-type-dropped` |
| Execute des ersten Blocks und jeder weiteren Fortsetzung auf der echten Verbindung, mit Portal und Text der Anweisung | `WireTapTest.theContinuationOfACursorIsSeenAsAnExecuteOfItsPortalWithTheTextOfItsStatement` (`next` und `isLast`); `T160-F1-wire-execute-unnoted`, `T160-F1-wire-execute-without-text` |
| benanntes und unbenanntes Portal, Bind einer benannten und einer unbenannten Anweisung | `anExecuteIsBoundToThePortalAndTheTextOfTheStatementThePortalWasBoundTo`; `T160-F1-wire-portal-unkept` |
| Regeln des Protokolls: eine einfache Abfrage verwirft das Unbenannte; `Close` einer Anweisung schließt ihre Portale; `Close` eines Portals vergisst es | `theUnnamedStatementAndPortalFollowTheRulesOfTheProtocol`, `closingAPortalOrAStatementForgetsItAndClosingAStatementClosesItsPortals`; `T160-F1-wire-simple-query-keeps-unnamed`, `T160-F1-wire-close-statement-keeps-portals`, `T160-F1-wire-close-portal-keeps` |
| ein Portal, das die Messung nie gebunden sah | Text `UNKNOWN`, immer eine Verletzung der Buchführung: `anExecuteOfAPortalTheTapNeverSawBoundIsNotedAsUnknownAndNeverAsKnownSql`, `JdbcSurfaceTest.theAccountingSortsEveryKindOfMessageAndNamesWhatNoRecordingHolds` |
| Describe nennt Anweisung oder Portal | `aDescribeNamesTheStatementOrPortalItDescribes`; `T160-F1-wire-describe-unresolved` |
| Buchführung: Fortsetzung eines früher gebundenen Portals wird gezählt und über den Text der Anweisung verbucht | `JdbcSurfaceTest.everyExecuteOfAPortalIsAccountedForByTheTextItsPortalWasBoundTo`; `T160-F1-account-continuation-uncounted` |
| Buchführung: unbekannter Nachrichtentyp ist eine Verletzung | `theAccountingSortsEveryKindOfMessageAndNamesWhatNoRecordingHolds` (neu: Typ `?` und ein Execute eines nie gesehenen Portals); `T160-F1-account-unknown-type-accepted` |
| Durchlauf über alle Methoden mit offenem Cursor, in beiden Stufen (unter der Aufzeichnung geöffnet, vor der Aufzeichnung geöffnet) | `JdbcSurfaceTest.noMethodOfAnyJdbcInterfaceRunsSqlUnseenOrHandsOutAnUnobservedObject` (Familien `ResultSet(cursor opened while recording)` und `…before recording`, Fortsetzungen gezählt, Familien mit `next` und `isLast` festgehalten); `T160-F1-sweep-cursor-family-dropped`, `T160-F1-positioning-without-next`, `T160-F1-positioning-without-islast` |
| Verweigerung der Positionsmethoden bei Cursor aus früherer Aufzeichnung, Erlaubnis für Cursor unter laufender Aufzeichnung, Ergebnismenge ohne Cursor bleibt nutzbar | `HeldStatementsRecordingTest.aCursorOpenedBeforeTheRecordingIsRefusedAtEveryCallThatMovesItsPosition`, `aCursorOpenedUnderTheRunningRecordingMayBeReadOnAndItsStatementIsRecordedOnce`, `aCursorOpenedUnderAnEarlierRecordingIsRefusedUnderALaterOneAndAResultWithoutACursorIsNot`; `T160-F1-cursor-refusal-off`, `T160-F1-cursor-generation-never-bumped`, `T160-F1-cursor-refusal-without-cursor`, `T160-F1-cursor-refusal-under-own-recording`; `whetherAResultSetHoldsACursorIsDecidedWhenItIsMadeAndNotByALaterFetchSize` (späteres `setFetchSize`), `T160-F1-cursor-fetchsize-live` |
| Die Öffnung gehört zur Ausführung der Anweisung und nicht zum Proxy: jede Ergebnismenge, die sie danach herausgibt (`getResultSet` auf Anweisung, `PreparedStatement`, `CallableStatement`, über `rows.getStatement()`, nach `setFetchSize(0)` an Ergebnismenge oder Anweisung, nach `execute` vor der Aufzeichnung, `getGeneratedKeys`), ist dieselbe Öffnung; eine neue Ausführung unter der Aufzeichnung hat eine eigene | `HeldStatementsRecordingTest.theCursorOfAnExecutionBeforeTheRecordingIsRefusedOnEveryResultSetItsStatementHandsOutAgain`, `theCursorOfAnExecuteBeforeTheRecordingIsRefusedWhenItsResultSetIsFirstFetchedUnderTheRecording`, `theCursorOfEveryKindOfStatementOpenedBeforeTheRecordingIsRefusedThroughItsGetResultSet`, `aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable`, `aCursorOpenedUnderTheRunningRecordingStaysReadableThroughItsStatementToo`; Durchlauf mit Familie `Statement(cursor opened before recording)`, in dem jede herausgegebene Ergebnismenge mit `next` und `isLast` bewegt und die Nachrichten dabei zugeordnet werden; `T160-F1-c1-opening-at-proxy`, `-opening-set-once`, `-opening-never-set`, `-opening-cursor-always`, `-getresultset-without-opening` |

## H4: Beschreibung nach dem Ablauf des Protokolls

`JdbcSurfaceTest.aDescribeIsGrantedFromTheFlowOfTheProtocolAndNeverFromTheFlagAndTheTextAlone`: erlaubt nur mit `P` und `D` derselben Anweisung ohne Ausführung ihres Textes im Aufruf; Negativfälle: nur ein `P`, ein `Q` mit gleichem Text (allein und neben einem `D`), ein Bind und ein Execute des Textes (je zwei Verletzungen), ein `D` einer anderen Anweisung, ein `D` eines Portals, eine Methode ohne Beschreibung, ein `D` einer nie gesehenen Anweisung. Gegenproben `T160-H4-describe-without-flow`, `T160-H4-describe-ignores-bind`.

## F2: fortgesetzte Literale und die Plan Gegenprobe

| Variante | Beleg |
| --- | --- |
| 11111 Trenntexte aus bis zu vier von zehn Teilen (Leerzeichen, Tabulator, Seitenvorschub, vertikaler Tabulator, `\n`, `\r`, drei Zeilenkommentare, Blockkommentar): der Server setzt fort genau dort, wo der Leser es tut, mit der Stelle hinter dem Anführungszeichen | `ReadsContinuedLiteralsTest.theReadingContinuesALiteralForExactlyTheSeparatingTextsTheServerContinuesItFor`; `T160-F2-continuation-no-line-break-needed`, `-block-comment`, `T160-F2-lineend-without-cr`, `-space-after-break`, `-comment-after-break` |
| der vertikale Tabulator unabhängig vom Server (16 ohne, 18 mit) | `theVerticalTabIsWhiteSpaceOfTheContinuationAsInPostgres18`; `T160-F2-continuation-vtab-before-break` |
| jede Art der Zeichenkette (einfach, `E`, `e`, `B`, `X`, `N`, `U&`), Rückstrich nur im `E` Literal, auch im zweiten Teil | `everyKindOfLiteralThatContinuesIsOneTokenAndTheBackslashRuleOfItsPiecesIsTheOneOfItsKind` (7 Arten und 3 Rückstrichfälle je Trenntext); `T160-F2-scan-continuation-unused`, `T160-F2-backslash-in-plain-literal` |
| das Fluchtzeichen der `UESCAPE` Klausel aus allen Teilen, fünf Anordnungen (`'!'` und `''`, `''` und `'!'`, drei Teile, `'!'` mit zwei leeren Teilen), an drei Stellen des Aufrufs, in jedem Trenntext, gegen den Server | `aEscapeCharacterWrittenInPiecesIsTheOneTheServerResolvesInEveryOrderEveryShapeAndEveryPlace`; `T160-F2-uescape-first-piece-only` |
| `pg_notify` über ein fortgesetztes Fluchtliteral in beiden Reihenfolgen ist ein Schreibzugriff | `aSystemFunctionThatWritesIsSeenAsAWriteThroughAContinuedEscapeLiteralInBothOrders`; `T160-F2-pgnotify-not-a-side-effect` |
| vom Server abgewiesene Fluchtzeichen bleiben sichtbare Fehler, auch in Teilen | `anEscapeValueTheServerRefusesIsRefusedVisiblyAlsoWhenWrittenInPieces` |
| lineare Laufzeit | `theContinuationIsReadInLinearTime` |
| Plan Gegenprobe: jede volatile Systemfunktion im Plan, die der Text nicht nennt, ist ein Fehler (sieben Sichten: `pg_notify`, `nextval`, `setval`, `lo_creat`, `random`, `query_to_xml`, `set_config`); stabile Funktion und im Text genannte volatile Funktion sind keine | `thePlanCheckNamesEveryVolatileSystemFunctionInsideAViewTheTextDoesNotShow`; `T160-F2-plan-volatile-unchecked`, `T160-F2-plan-volatile-also-stable`, `T160-F2-plan-volatile-named-also-hidden` |

Nicht gelesen und benannt (README): Inhalt von Funktionen der Anwendung, Aufrufe über Operatoren, Typumwandlungen, Vorgaben und Trigger (der Plan zeigt sie nicht als Funktionsnamen), `UESCAPE` mit `E'!'` oder Dollar Zeichenkette (sichtbarer Fehler), abweichende Einstellungen für Zeichenketten.

## H1: Zusage des technischen Fehlers

Vertrag (`assist.openapi.yaml`, mit nachgeführter `assist.d.ts`), README und Regel 2 von TASK-159 sagen jetzt: das 500 gilt für eine vorhandene und noch nicht abgelaufene Zeile; nach Ablauf (an der Uhr des Laufabrufs, auch vor der Bereinigung) gilt die Zeile als nicht vorhanden und antwortet 409 `ai.suggestion_expired` an Übernahme und Wiki Ergebnis (nach dem Abgleich des Laufs, also 404 für einen fremden) und 200 mit diesem Grund am Laufabruf; ein nicht erfolgreicher Lauf antwortet seinen eigenen Grund nur an dem Objekt und der Sprachfassung, zu denen er gehört, sonst 404. Belege: `aSuggestionThatIsGoneAnswersExpiredWhateverElseIsWrongWithItsRecord` und `anExpiredSuggestionAnswersExpiredAlsoWhenAiUseWasLost` (abgelaufen mit beschädigtem Bezug, beide Routen und Laufabruf), `aRunThatDidNotSucceedAnswersItsOwnReasonBeforeABrokenRecord` (eigener Grund), neu `aRunOfAnotherObjectAnswersNotFoundInEveryStateAlsoWithABrokenRecord` (fremdes Objekt, sechs Zustände, zwei Beschädigungen, abgelaufen). Der Produktcode ändert sich nicht.

## H2: Typabfrage

`TypeLookup.normalize` macht `$n` nur dann zu `?`, wenn die Nummern `$1` bis `$n` lückenlos in dieser Reihenfolge stehen; sonst bleibt der Text, wie er ist, und passt auf keine Vorlage. Javadoc und README sprechen von „normalisierten Vorlagen für den gebundenen Treiber“ und sagen nichts über die Herkunft des SQL. `TypeLookupTest.theNumbersOfTheParametersRunFromOneInOrderOrTheTextIsNoLookup`: für jede der acht Vorlagen von `$1` an in Ordnung, ab `$0`, `$2`, `$10`, mit führender Null, alle `$1`, umgekehrt, mit Lücke; Gegenproben `T160-H2-numbers-unchecked`, `-ascending-only`, `-leading-zero`.

## H3: Gegenproben im Abnahmekriterium

Abnahmekriterium 2 nennt den Lauf und seine Quelle: die `T160` Einträge sind in sauberen Arbeitsbäumen ausgeführt (Ergebnisliste unten); in der CI läuft nur die Manifestprüfung (`tests/test_mutations.py`, `run.py --check`); der volle Lauf der älteren aktiven Einträge steht aus und ist kein Teil der Abnahme. Zu Portalfortsetzung und fortgesetztem Fluchtliteral gibt es je mehrere Einträge (siehe die Tabellen).

## Rot auf dem vorigen Stand

Sechs Tests, gegen main (e584e98) in einem sauberen Arbeitsbaum rot und auf dem Stand dieser Aufgabe grün (Diff in `red-on-main-tests.diff` (liegt nicht im Repository, nur im Projektordner der Aufgabe), Klasse `RedOnMainSqlTest.java` dort ebenfalls):

| Test (auf main angehängt) | Befund | Rot auf main |
| --- | --- | --- |
| `WireTapTest.redF1ContinuationOfACursorIsNoted` | F1 | „no Execute for the next block: []“ |
| `HeldStatementsRecordingTest.redF1CursorOpenedBeforeTheRecordingIsRefused` | F1 | „Expected IllegalStateException to be thrown, but nothing was thrown“ |
| `JdbcSurfaceTest.redH4ASimpleQueryIsNoDescribe` | H4 | erwartet 1 Verletzung, war 0 |
| `RedOnMainSqlTest.redF2UescapeBeforeTheContinuation` | F2 | `calls=[] writes=false` (das Beispiel des Berichts) |
| `RedOnMainSqlTest.redF2UescapeAfterTheContinuation` | F2 | Fehler „UnknownForm an invalid Unicode escape character“ statt `pg_notify` als Schreibzugriff |
| `TypeLookupTest.redH2NumbersOfTheParametersAreKept` | H2 | die erste Vorlage mit `$2` wird als Typabfrage angenommen |

Für C1 der getrennten Prüfung (nach dem Stand von oben): drei neue Tests der Klasse `HeldStatementsRecordingTest` rot („Expected IllegalStateException to be thrown, but nothing was thrown“) und der Durchlauf `JdbcSurfaceTest` mit 42 Verletzungen, die ein echtes `E` an das Portal des alten Cursors zeigen (Ausgabe in `red-c1.txt` (liegt nicht im Repository)); für H1 der getrennten Prüfung ist die Gegenprobe `T160-F2-doubled-quote-in-bit-and-hex` der rote Lauf (sie stellt das alte Verhalten wieder her und der neue Test scheitert).

H1 und H3 sind Texte; der Test zu H1 (`aRunOfAnotherObjectAnswers…`) war auf main schon grün, weil das Verhalten stimmte und nur die Aussage zu weit ging.

## Gegenproben

Manifest nach dieser Aufgabe: 312 aktive Einträge, 24 ausgemusterte. Neu sind 44 Einträge `T160-*` (F1 24, F2 15 mit den drei Einträgen der Plan Gegenprobe, H2 3, H4 2), dazu sind fünf ältere Einträge von `T159` auf den umgebauten Code gerichtet (`T159-F2-wire-fastpath-unnoted`, `-wire-bind-unnoted`, `-wire-name-unkept`, `-accounting-split`, `-lookup-normalize-parameters`: der ersetzte Text stand im alten `WireTap`, im alten Durchlauf oder in der alten Normalisierung).

**Lauf:** je Eintrag ein Maven Lauf der genannten Testmethode in einem sauberen Arbeitsbaum, der Eintrag gilt nur als gefangen, wenn der unveränderte Baum für denselben Test grün, der veränderte rot und der genannte Test der erste scheiternde ist; ein Eintrag, der nicht übersetzt, ist ein Fehler und kein Fang. Der erste Lauf (Commit a194331, zwei Arbeitsbäume) umfasste die 36 neuen und die fünf umgerichteten Einträge; sechs überlebten und einer war ein Übersetzungsfehler:

| Eintrag | Ursache | Behebung |
| --- | --- | --- |
| `T160-F1-account-unknown-accepted` | gleichwertig: der ausdrückliche Zweig für einen unbekannten Text ändert nur die Meldung, der allgemeine Zweig meldet den nie aufgezeichneten Text ebenfalls | ausgemustert |
| `T160-H4-describe-by-simple-query` | gleichwertig: die Bedingung `type == 'P'` und die Bedingung, dass der Aufruf den Text nicht ausführt, sichern dieselben Fälle, eine allein ändert nichts | ausgemustert |
| `T160-F1-account-unknown-type-accepted` | der Durchlauf prüfte die Meldung `?` nicht einzeln | Test: eine Nachricht `?` ist genau eine Verletzung mit ihrem Text, dazu ein Execute eines nie gesehenen Portals |
| `T160-H4-describe-ignores-bind` | der Test verlangte „mindestens eine“ Verletzung, und der Bind meldet sich selbst | Test: genau zwei Verletzungen für Beschreibung mit Bind und mit Execute |
| `T160-F1-sweep-cursor-family-dropped` | „mindestens sechs Fortsetzungen“ erfüllte die Familie mit dem unter der Aufzeichnung geöffneten Cursor allein | die erwarteten Familien nennen beide Cursorfamilien mit `next` und `isLast` |
| `T160-F2-backslash-in-plain-literal` | kein Fall für `U&` mit Rückstrich im zweiten Teil | Test: `U&'a'<Trenntext>'\' UESCAPE '!'` in jedem Trenntext |
| `T160-F1-cursor-refusal-off` | `return false;` ließ den `catch` unerreichbar werden (Übersetzungsfehler) | Ersatz so, dass der Text übersetzt (`getFetchSize() > 1000000`) |

Dazu wurde der Eintrag `T160-F2-plan-sideeffects-dropped` ausgemustert und durch die drei Einträge `T160-F2-plan-volatile-*` ersetzt, weil die Plan Gegenprobe von der Liste des Lesers auf die Klasse „volatile Systemfunktion“ des Katalogs verallgemeinert wurde (S5).

Der zweite Lauf (Commit d900dfc, zwei Arbeitsbäume) umfasste die neun geänderten `T160` Einträge und alle 76 älteren aktiven Einträge, deren Datei diese Aufgabe verändert hat (`ReadsReport`, `ReadsSql`, `WireTap`, `JdbcSurface`, `JdbcSurfaceTest`, `HeldStatements`, `TypeLookup`: 39 Einträge von `T157`, `T158` und `T159-F2` und 37 weitere von `T155`, `T158-F2.3` und `T159-F3`): **alle gefangen**. Ergebnis aller 37 Einträge `T160` (der Eintrag `T160-F1-cursor-fetchsize-live` kam mit S9 im dritten Lauf, Commit 9d883de, dazu die beiden Nachbareinträge `T160-F1-cursor-refusal-off` und `T160-F1-cursor-refusal-without-cursor`, die noch einmal liefen, weil sich ihr ersetzter Text mit der Änderung verschob: alle drei gefangen):

| Eintrag | Befund | erster scheiternder Test | Ergebnis |
| --- | --- | --- | --- |
| `T160-F1-wire-execute-unnoted` | F1 | `theContinuationOfACursorIsSeenAsAnExecuteOfItsPortalWithTheTextOfItsStatement` | gefangen (erster Lauf) |
| `T160-F1-wire-execute-without-text` | F1 | `anExecuteIsBoundToThePortalAndTheTextOfTheStatementThePortalWasBoundTo` | gefangen (erster Lauf) |
| `T160-F1-wire-portal-unkept` | F1 | `anExecuteIsBoundToThePortalAndTheTextOfTheStatementThePortalWasBoundTo` | gefangen (erster Lauf) |
| `T160-F1-wire-close-statement-keeps-portals` | F1 | `closingAPortalOrAStatementForgetsItAndClosingAStatementClosesItsPortals` | gefangen (erster Lauf) |
| `T160-F1-wire-close-portal-keeps` | F1 | `closingAPortalOrAStatementForgetsItAndClosingAStatementClosesItsPortals` | gefangen (erster Lauf) |
| `T160-F1-wire-simple-query-keeps-unnamed` | F1 | `theUnnamedStatementAndPortalFollowTheRulesOfTheProtocol` | gefangen (erster Lauf) |
| `T160-F1-wire-unknown-type-dropped` | F1 | `everyTypeThatCarriesSqlOrCallsAFunctionIsNotedAndNoOtherTypeIsNotedAndAnUnknownTypeIsNotedAsSuch` | gefangen (erster Lauf) |
| `T160-F1-frontend-table-incomplete` | F1 | `everyFrontendMessageTypeOfTheProtocolHasAClassAndTheTableHoldsNothingElse` | gefangen (erster Lauf) |
| `T160-F1-wire-describe-unresolved` | F1 | `aDescribeNamesTheStatementOrPortalItDescribes` | gefangen (erster Lauf) |
| `T160-F1-account-continuation-uncounted` | F1 | `everyExecuteOfAPortalIsAccountedForByTheTextItsPortalWasBoundTo` | gefangen (erster Lauf) |
| `T160-F1-account-unknown-type-accepted` | F1 | `theAccountingSortsEveryKindOfMessageAndNamesWhatNoRecordingHolds` | gefangen (zweiter Lauf) |
| `T160-H4-describe-without-flow` | H4 | `aDescribeIsGrantedFromTheFlowOfTheProtocolAndNeverFromTheFlagAndTheTextAlone` | gefangen (erster Lauf) |
| `T160-H4-describe-ignores-bind` | H4 | `aDescribeIsGrantedFromTheFlowOfTheProtocolAndNeverFromTheFlagAndTheTextAlone` | gefangen (zweiter Lauf) |
| `T160-F1-cursor-refusal-off` | F1 | `aCursorOpenedBeforeTheRecordingIsRefusedAtEveryCallThatMovesItsPosition` | gefangen (zweiter und dritter Lauf) |
| `T160-F1-cursor-generation-never-bumped` | F1 | `aCursorOpenedUnderAnEarlierRecordingIsRefusedUnderALaterOneAndAResultWithoutACursorIsNot` | gefangen (erster Lauf) |
| `T160-F1-cursor-refusal-without-cursor` | F1 | `aCursorOpenedUnderAnEarlierRecordingIsRefusedUnderALaterOneAndAResultWithoutACursorIsNot` | gefangen (erster und dritter Lauf) |
| `T160-F1-cursor-fetchsize-live` | F1 | `whetherAResultSetHoldsACursorIsDecidedWhenItIsMadeAndNotByALaterFetchSize` | gefangen (dritter Lauf) |
| `T160-F1-cursor-refusal-under-own-recording` | F1 | `aCursorOpenedUnderTheRunningRecordingMayBeReadOnAndItsStatementIsRecordedOnce` | gefangen (erster Lauf) |
| `T160-F1-positioning-without-next` | F1 | `noMethodOfAnyJdbcInterfaceRunsSqlUnseenOrHandsOutAnUnobservedObject` | gefangen (erster Lauf) |
| `T160-F1-positioning-without-islast` | F1 | `noMethodOfAnyJdbcInterfaceRunsSqlUnseenOrHandsOutAnUnobservedObject` | gefangen (erster Lauf) |
| `T160-F1-sweep-cursor-family-dropped` | F1 | `noMethodOfAnyJdbcInterfaceRunsSqlUnseenOrHandsOutAnUnobservedObject` | gefangen (zweiter Lauf) |
| `T160-F2-continuation-no-line-break-needed` | F2 | `theReadingContinuesALiteralForExactlyTheSeparatingTextsTheServerContinuesItFor` | gefangen (erster Lauf) |
| `T160-F2-continuation-block-comment` | F2 | `theReadingContinuesALiteralForExactlyTheSeparatingTextsTheServerContinuesItFor` | gefangen (erster Lauf) |
| `T160-F2-lineend-without-cr` | F2 | `theReadingContinuesALiteralForExactlyTheSeparatingTextsTheServerContinuesItFor` | gefangen (erster Lauf) |
| `T160-F2-continuation-vtab-before-break` | F2 | `theVerticalTabIsWhiteSpaceOfTheContinuationAsInPostgres18` | gefangen (erster Lauf) |
| `T160-F2-continuation-space-after-break` | F2 | `theReadingContinuesALiteralForExactlyTheSeparatingTextsTheServerContinuesItFor` | gefangen (erster Lauf) |
| `T160-F2-continuation-comment-after-break` | F2 | `theReadingContinuesALiteralForExactlyTheSeparatingTextsTheServerContinuesItFor` | gefangen (erster Lauf) |
| `T160-F2-scan-continuation-unused` | F2 | `everyKindOfLiteralThatContinuesIsOneTokenAndTheBackslashRuleOfItsPiecesIsTheOneOfItsKind` | gefangen (erster Lauf) |
| `T160-F2-uescape-first-piece-only` | F2 | `aEscapeCharacterWrittenInPiecesIsTheOneTheServerResolvesInEveryOrderEveryShapeAndEveryPlace` | gefangen (erster Lauf) |
| `T160-F2-backslash-in-plain-literal` | F2 | `everyKindOfLiteralThatContinuesIsOneTokenAndTheBackslashRuleOfItsPiecesIsTheOneOfItsKind` | gefangen (zweiter Lauf) |
| `T160-F2-pgnotify-not-a-side-effect` | F2 | `aSystemFunctionThatWritesIsSeenAsAWriteThroughAContinuedEscapeLiteralInBothOrders` | gefangen (zweiter Lauf) |
| `T160-H2-numbers-unchecked` | H2 | `theNumbersOfTheParametersRunFromOneInOrderOrTheTextIsNoLookup` | gefangen (erster Lauf) |
| `T160-H2-numbers-ascending-only` | H2 | `theNumbersOfTheParametersRunFromOneInOrderOrTheTextIsNoLookup` | gefangen (erster Lauf) |
| `T160-H2-numbers-leading-zero` | H2 | `theNumbersOfTheParametersRunFromOneInOrderOrTheTextIsNoLookup` | gefangen (erster Lauf) |
| `T160-F2-plan-volatile-unchecked` | F2 | `thePlanCheckNamesEveryVolatileSystemFunctionInsideAViewTheTextDoesNotShow` | gefangen (zweiter Lauf) |
| `T160-F2-plan-volatile-also-stable` | F2 | `thePlanCheckNamesEveryVolatileSystemFunctionInsideAViewTheTextDoesNotShow` | gefangen (zweiter Lauf) |
| `T160-F2-plan-volatile-named-also-hidden` | F2 | `thePlanCheckNamesEveryVolatileSystemFunctionInsideAViewTheTextDoesNotShow` | gefangen (zweiter Lauf) |

Nicht gelaufen: die übrigen älteren aktiven Einträge, deren Dateien diese Aufgabe nicht berührt (Haupt­code der Anwendung, Browserdateien); die Manifestprüfung (`python3 tools/mutations/run.py --check`, `tests/test_mutations.py`) läuft in der CI.

## Läufe

Lokal, auf PostgreSQL 16.15, jede berührte Klasse einmal als Ganzes (nicht nur die neuen Methoden), nach den letzten Änderungen am Code:

| Klasse | Tests | Ergebnis |
| --- | --- | --- |
| `WireTapTest` | 14 | grün |
| `JdbcSurfaceTest` | 13 | grün (der Durchlauf bewegt jetzt die herausgegebenen Ergebnismengen und hat die Familie `Statement(cursor opened before recording)`) |
| `JdbcSurfaceParametersTest` | 2 | grün |
| `HeldStatementsLockTest` | 2 | grün |
| `HeldStatementsRecordingTest` | 18 | grün (enthält die Tests zu C1) |
| `TypeLookupTest` | 6 | grün |
| `ReadsReportTest` | 16 | grün (enthält den Test zur Grenze H3) |
| `ReadsReportNamesTest` | 11 | grün |
| `ReadsReportFormsTest` | 3 | grün |
| `ReadsContinuedLiteralsTest` | 9 | grün (enthält den Test zu H1) |
| `AssistDocumentsApiTest` | 39 | grün (enthält den neuen Test zu H1 und die Plan Gegenprobe an den echten Aufzeichnungen der Dokumentpfade) |
| `AssistApiTest` | 26 | grün (Plan Gegenprobe an den echten Aufzeichnungen der Ticketpfade) |

Das sind 159 Tests. Dazu `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check`, `python3 -m unittest discover -s tests` (191 Tests), `python3 tools/mutations/run.py --check` (312 Einträge) und `git diff --check origin/main...HEAD`: grün. Die generierte `frontend/src/api/generated/assist.d.ts` ist nach der Änderung des Vertrags mit `npx openapi-typescript` neu erzeugt. Nicht lokal gelaufen: Vollsuiten und Browserdateien; sie laufen in der CI und in der Codex Prüfung (Holgers Vorgabe vom 2. Dezember 2026). Der volle Lauf der Gegenproben läuft nirgends: die CI prüft nur das Manifest, Codex wendet keine Änderungen an Quelldateien an, hier sind die `T160` Einträge und die 76 älteren Einträge der berührten Dateien gelaufen. Der PostgreSQL Server hier ist 16.15, die CI nutzt 18.6; Unterschied und seine Behandlung im Test stehen unter F2.

## Benannte Grenzen

- Ein Portal, das auf einer Verbindung gebunden wurde, deren Startnachricht nicht über die Messung lief, ist unbekannt; sein `E` ist ein Ereignis mit dem Text `UNKNOWN` und immer eine Verletzung. Das Ende einer Transaktion, das benannte Portale zerstört, wird nicht verfolgt; ein veralteter Eintrag macht keine falsche Aussage über eine Lesung, weil der Server das zerstörte Portal ablehnt.
- Die Verweigerung der Positionsmethoden gilt für Ergebnismengen, die mit `fetchSize` über 0 ausgeführt wurden (bestimmt beim Anlegen, nicht aus einer späteren Änderung der Größe); sie ist auch dann streng, wenn das Ergebnis in einen Block passt und der Treiber gar keinen Cursor offen hält. Eine Ergebnismenge ohne Cursor liest ihre Zeilen schon beim Ausführen.
- Der Leser folgt PostgreSQL 18 für den vertikalen Tabulator; auf einem 16er Server lässt die Gleichheitsprobe diese Formen aus, ein serverunabhängiger Test hält ihre Stellen fest.
- Aufrufe, die der Plan nicht als Funktionsname zeigt (Operatoren, Typumwandlungen, Vorgaben, Trigger), und der Inhalt von Funktionen der Anwendung bleiben ungelesen. Abweichende Einstellungen für Zeichenketten sind nicht gelesen.
- Die älteren aktiven Einträge, deren Datei diese Aufgabe nicht berührt, sind nicht neu gelaufen.

## Getrennte Prüfung

Die getrennte Claude Prüfung gegen den Codex Bericht (`docs/REVIEW_TASK-160_CLAUDE.md`, Stand 45c1ebd) empfahl „nachbessern“: ein Befund in der Sache (C1), ein Textbefund (C2) und drei Hinweise (H1 bis H3); die Bestätigungen (Protokolltabelle, Regeln der Sitzung, H4, die beiden ausgemusterten Einträge, `continuation` gegen `quotecontinue`, H2, die Zahlen des Manifests) bleiben stehen. Jeder Befund ist behoben, mit rotem Test oder roter Gegenprobe vorab.

| Befund | Ursache | Behebung und Beleg |
| --- | --- | --- |
| C1 (mittel, Klasse von F1) | Die Öffnung des Cursors (Generation der Aufzeichnung, Cursor ja oder nein) wurde beim Anlegen des Proxys der Ergebnismenge bestimmt. Der Treiber gibt bei `getResultSet()` dieselbe Ergebnismenge erneut heraus, der neue Proxy galt als unter der laufenden Aufzeichnung geöffnet, `next()` setzte den alten Cursor mit `E` fort, ohne Verweigerung und ohne Aufzeichnung (gemessen am Draht von der Prüfung, fünf Wege) | Die Öffnung gehört zur **Ausführung**: `statementOf` hält sie bei jedem `execute*` und jeder Batchausführung der Anweisung fest (Generation oder −1, `getFetchSize() > 0` zur Zeit der Ausführung), jede Ergebnismenge, die die Anweisung danach herausgibt, liest diesen Eintrag; eine Ergebnismenge ohne beobachtete Ausführung (Metadaten, Array) gilt als vor jeder Aufzeichnung geöffnet. Rot vorab: drei neue Tests und der Durchlauf mit 42 Verletzungen (`red-c1.txt` (liegt nicht im Repository)); neu die Tests aus der F1 Tabelle (alle Wege der Probe, alle drei Arten von Anweisung, `getGeneratedKeys`, zweite Ausführung unter der Aufzeichnung, Cursor unter der Aufzeichnung über `getResultSet`) und im Durchlauf die Familie `Statement(cursor opened before recording)` mit Bewegung jeder herausgegebenen Ergebnismenge (`MOVES`, die Nachrichten der Bewegung werden wie die des Aufrufs zugeordnet); fünf Gegenproben `T160-F1-c1-*` |
| C2 (niedrig, H3) | Der Satz „der volle Lauf der Gegenproben laufe in der CI und in der Codex Prüfung“ stand noch in Abnahmekriterium 2 und Regel 1 von TASK-159, in Regel 1 von TASK-160 und zweimal in dieser Selbstprüfung (und in der von TASK-159) | An allen Stellen gleich formuliert wie Abnahmekriterium 2 von TASK-160: die CI prüft nur das Manifest, Codex wendet keine Änderungen an Quelldateien an, gelaufen sind die Einträge der Aufgabe und die älteren der berührten Dateien. Die Sätze in den Kriterien älterer, angenommener Aufgaben bleiben als Verlauf stehen; Abnahmekriterium 2 von TASK-160 sagt ausdrücklich, dass sie so zu lesen sind |
| H1 | `B` und `X` Zeichenketten kennen kein verdoppeltes Anführungszeichen (`xb` und `xh` haben kein `xqdouble`), der Leser las `''` überall als ein Anführungszeichen | `ReadsSql.scan` hat den Parameter `doubled`, `false` für `B` und `X`; `ReadsContinuedLiteralsTest.aDoubledQuoteIsOneQuoteInEveryKindOfStringButBAndXWhereTheFirstQuoteEndsTheLiteral` vergleicht je Art die Entscheidung des Servers (akzeptiert oder Syntaxfehler) mit der Zahl der Literale des Lesers (`ReadsSql.literals`); Gegenproben `T160-F2-doubled-quote-in-bit-and-hex`, `T160-F2-doubled-quote-never-one`. Nicht ausnutzbar war es nie (nach `BCONST` folgt kein `SCONST` in der Grammatik), die Aussage „jede Art der Zeichenkette“ stimmt jetzt |
| H2 | README: „in jedem Zustand 404“ stand neben „dann auch 500“, das 500 nannte die Seite nicht, und der Test belegte am Wiki nur den Lauf eines Abschnitts | Die Sätze sagen „nicht erfolgreicher Lauf einer anderen Anforderung, Seite oder Sprachfassung in jedem seiner Zustände 404“ und für den erfolgreichen Lauf die beschriebene Reihenfolge; `aRunOfAnotherObjectAnswersNotFoundInEveryStateAlsoWithABrokenRecord` läuft jetzt auch mit dem Lauf der ganzen Fassung (dieselbe Route) |
| H3 | `SIDE_EFFECTS` ist eine Handliste: `pg_logical_emit_message`, `lo_export`, `lo_open`, `pg_replication_origin_create`, vom Text genannt, ergeben `writes=false` | Als benannte Grenze im README und im Test `ReadsReportTest.aSystemFunctionThatWritesIsAWriteOnlyWhenTheListOfSideEffectsHoldsItAndOthersAreNamedButNoWrite` festgehalten (die zwölf der Liste sind ein Schreibzugriff, die vier anderen genannt und kein Schreibzugriff); die Aufzeichnungen der Anwendung rufen keine davon auf. Warum keine Ableitung aus dem Katalog: `provolatile` unterscheidet nicht zwischen „schreibt“ und „ändert den Zustand der Sitzung oder liefert Zufall“ (`random`, `clock_timestamp`, `set_config`), eine Klasse „volatil, also Schreiben“ würde Lesungen der Anwendung als Schreiben melden |

**Läufe nach der getrennten Prüfung** (zwei saubere Arbeitsbäume, Commit 255c47a): Vierter Lauf (Commit fc5b898, ein Arbeitsbaum) mit den fünf neuen Einträgen `T160-F1-c1-*`, den fünf `T160-F1-cursor-*` und `T159-F2-array-unobserved` (deren ersetzter Text sich verschob): alle gefangen, bis auf `T160-F1-c1-opening-cursor-always`, der nicht übersetzte (`cursor = true;` machte den `catch` unerreichbar, ein Fehler und kein Fang); der Ersatz ist `cursor = statement.getFetchSize() >= 0;` und der Eintrag ist im fünften Lauf gefangen. Fünfter Lauf (Commit 255c47a, zwei Arbeitsbäume): alle 31 Einträge, deren Datei `ReadsSql.java` ist (die Signatur von `scan` und `string` änderte sich), dazu `T160-F1-c1-opening-cursor-always`, also 32 Einträge, darunter die beiden neuen `T160-F2-doubled-quote-*` und die beiden auf die neue Signatur gerichteten `T159-F3-u-string` und `T160-F2-backslash-in-plain-literal`: **alle 32 gefangen, keiner überlebt.** `HeldStatements.java` blieb zwischen den Läufen vier und fünf unverändert, die Einträge dieser Datei gelten für den Stand 255c47a. Ergebnis der neuen Einträge:

| Eintrag | Befund | erster scheiternder Test | Ergebnis |
| --- | --- | --- | --- |
| `T160-F1-c1-opening-at-proxy` | C1 | `theCursorOfAnExecutionBeforeTheRecordingIsRefusedOnEveryResultSetItsStatementHandsOutAgain` | gefangen (vierter Lauf) |
| `T160-F1-c1-opening-set-once` | C1 | `aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable` | gefangen (vierter Lauf) |
| `T160-F1-c1-opening-never-set` | C1 | `aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable` | gefangen (vierter Lauf) |
| `T160-F1-c1-opening-cursor-always` | C1 | `whetherAResultSetHoldsACursorIsDecidedWhenItIsMadeAndNotByALaterFetchSize` | gefangen (fünfter Lauf, im vierten Übersetzungsfehler) |
| `T160-F1-c1-getresultset-without-opening` | C1 | `aStatementThatRunsAgainUnderTheRecordingHoldsAnOpeningOfItsOwnAndItsCursorIsReadable` | gefangen (vierter Lauf) |
| `T160-F2-doubled-quote-in-bit-and-hex` | H1 | `aDoubledQuoteIsOneQuoteInEveryKindOfStringButBAndXWhereTheFirstQuoteEndsTheLiteral` | gefangen (fünfter Lauf) |
| `T160-F2-doubled-quote-never-one` | H1 | `aDoubledQuoteIsOneQuoteInEveryKindOfStringButBAndXWhereTheFirstQuoteEndsTheLiteral` | gefangen (fünfter Lauf) |

Die erste dieser Gegenproben (`opening-at-proxy`) stellt das alte Verhalten von C1 wieder her, die zweite von H1 (`doubled-quote-in-bit-and-hex`) das alte Verhalten von H1; sie sind der rote Lauf zur Behebung.
