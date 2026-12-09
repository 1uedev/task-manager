# Eigene Gegenprüfung von TASK-158 vor dem Ergebnis PR

Gegenprüfung gegen den fertigen Stand des Branches `claude/project-thread-1shuz2`, im Stil der Codex Berichte, gegen [REVIEW_TASK-157_PR-397.md](REVIEW_TASK-157_PR-397.md): Befunde F2.1, F2.2, F2.3, F3, F4 und F6, Hinweis H2. F7 war in dem Bericht erledigt, H3 der Vorprüfung ebenfalls.

Vorgehen nach Holgers Vorgabe vom 8. und 9. Dezember 2026 (es soll diesmal halten):

1. Jeder Befund wurde zuerst als Test geschrieben und gegen den Stand von main rot gesehen (Abschnitt „Rot auf main“). Wo main nur deshalb grün war, weil der Test fehlte oder zu schwach war, belegt eine ausgeführte Gegenprobe den Unterschied.
2. Je Befund ist die ganze Klasse aufgezählt, mit einem Beleg je Variante.
3. Die Gegenproben (`tools/mutations`) sind wirklich gelaufen, in einem sauberen Worktree des Commits: die 31 neuen `T158-*` und alle älteren Einträge, deren Test in einer geänderten Klasse oder Browserdatei liegt (Abschnitt „Gegenproben“, dort die Ergebnisliste mit allen IDs, Hinweis H2).
4. Die ganzen Klassen der berührten Bereiche und die Browserdateien sind einmal als Ganzes gelaufen (Abschnitt „Läufe“).
5. Danach prüft ein getrennter Claude Faden den Stand gegen den Codex Bericht (Abschnitt „Getrennte Prüfung“).

## Ergebnis

Alle Befunde und der Hinweis sind behoben. Vorab, was diese Aufgabe von der vorigen unterscheidet und was diese Gegenprüfung selbst gefunden hat:

- **S1, am Produktcode ändert sich fast nichts:** Alle Befunde des Berichts betreffen Nachweise, Prüfwerkzeuge, den Testersatz und Textaussagen, nicht das Verhalten der Anwendung. Im Hauptcode steht nur die Beschreibung von `AiStore.configurationVector` (Entwurf verwerfen). Verhalten und Antworten der Anwendung sind gegenüber main unverändert; das belegen die unveränderten Antworten der Rohfälle und der Routentests. Die rote Seite der Befunde sind deshalb die Werkzeuge (Leser, Aufzeichner, Testersatz) und die Gegenproben, nicht ein Produktfehler.
- **S2, Codex nennt das Verhalten von `before` am Server nicht ganz richtig (F6):** Der Bericht sagt, die Zeit werde am Server auf die gespeicherte Mikrosekunde „abgeschnitten“. Eine Messung am Treiber (pgjdbc 42.7.13) zeigt: Nanosekunden werden auf Mikrosekunden gerundet, ab 500 Nanosekunden nach oben (499 fällt, 500 steigt). Der Testersatz, der Vertrag und das README folgen dem Runden, der Katalog hat die Fälle +0, +1, +499, +500, +999 und +1000 Nanosekunden. Die Probe `T158-F6-before-truncate-server` belegt, dass der Servertest beide Richtungen unterscheidet.
- **S3, zwei Gegenproben überlebten im ersten Lauf (F2.2):** `T158-F2.2-takeover-wrong-content` und `T158-F2.2-wiki-wrong-content` (vorhandener, aber falscher Inhalt). Mein erster Vergleich stellte die späte Antwort der ungestörten Antwort desselben Codes gegenüber; ein falscher Inhalt ist mit sich selbst gleich. Jetzt wird der späte Inhalt zusätzlich gegen den Text des Modells verglichen, der im Test steht (Titelvorschlag, Original und neue Fassung des Abschnitts, jede auf der richtigen Seite). Danach sind beide Proben gefangen.
- **S4, die Gegenprobe am Planner:** Für den Lesebericht genügt es nicht, dass der Leser meine Formen versteht. `ReadsReport.againstThePlanner` plant jede aufgezeichnete Anweisung der echten Läufe mit `EXPLAIN (FORMAT JSON)` und vergleicht die Relationen des Plans mit der Lesung des Texts. Eine Anweisung, die der Server nicht planen kann, und eine, deren Plan eine Tabelle liest, die der Text nicht nennt, sind Fehler des Berichts. Die benannte Grenze bleibt der Inhalt einer Sicht oder Funktion (der Plan einer Sicht nennt die Tabelle dahinter, der Text nicht; das meldet die Gegenprobe als Fehler).

## F2.1: Konfigurationsgrenze, Nachweis, Vertragswortlaut

| Teil des Berichts | Behebung | Beleg |
| --- | --- | --- |
| Dokumentklasse prüft zwei statt fünf Änderungsarten, ohne Zeilenzahl und Vorschlag | Die Katalogklasse `ConfigurationChanges` (fünf Änderungsarten: Zuordnung aus und an, ausgeschaltet, Modell, Zugang, Skill; sechs Haltepunkte) steht für Ticket und Dokumente gleichermaßen. Der Dokumenttest prüft an jedem Haltepunkt 409 oder 202, die Zahl der Ausführungen des Objekts, den Vorschlag und den Anbieteraufruf, 60 Fälle (zwei Wege mal sechs Haltepunkte mal fünf Arten) | `AssistDocumentsApiTest.aConfigurationChangeDuringTheRecordRefusesADocumentStartAtItsBoundary`; Gegenproben `T158-F2.1-vector-access-docs`, `-model-docs`, `-assignment-docs`, `-selection-docs` (je ein Bestandteil des Vektors entfernt: der Test wird rot) |
| Ticketklasse | gleicher Katalog, 90 Fälle (drei Wege mal sechs mal fünf) | `AssistApiTest.aConfigurationChangeBetweenTheSnapshotAndTheRecordRefusesTheStartAtItsBoundary`; Gegenprobe `T158-F2.1-vector-access-tickets` |
| Verwaltungstest ohne Entfernen des Zugangs und ohne Speichern einer bestehenden Entwurfsrevision | `everyAdministrationRouteThatChangesTheConfigurationMovesTheVectorAndNoReadDoes` ruft jetzt auch das Entfernen des Zugangs (mit seinen Modellen) und das erneute Speichern desselben Entwurfs auf (nächste Revision, kein neuer Entwurf) und vergleicht den Vektor vor und nach jedem Aufruf; jeder Lesezugriff ändert ihn nicht | derselbe Test; Gegenproben `T158-F2.1-remove-access`, `T158-F2.1-draft-save-again` |
| „Jede Änderung erhöht einen Zähler“ ist für Verwerfen zu wörtlich | Das Verwerfen eines Entwurfs wird über den Zustand der Zeile getragen, nicht über einen Zähler (die Nummer eines Entwurfs wird nie wieder vergeben); das steht in der Beschreibung von `AiStore.configurationVector`, im README und im Test (der Test behauptet beides: höchste Nummer bleibt, Vektor bewegt sich) | Test, README, Beschreibung |
| Vertragswortlaut reicht über die belegte Zeitspanne hinaus | `assist.openapi.yaml` nennt die Grenze bis zur letzten Prüfung im Ausführer unmittelbar vor dem Aufruf des Anbieters; was danach bestätigt wird, bricht im selben Prozess die laufende Anfrage ab, in einem anderen Prozess kann die Anfrage nach der alten Konfiguration schon abgegangen sein, und das Ergebnis wird beim Speichern verworfen | Vertragstext, README |

Wegen des Berichts („Aus und an erhöht allein den Zähler“): Die Änderungsart „Zuordnung aus und an“ steht im Katalog als eigene Art neben „ausgeschaltet“; beide laufen an jedem Haltepunkt.

## F2.2: Sperrgraph bindet an die Aktion, später Inhalt konkret

| Teil des Berichts | Behebung | Beleg |
| --- | --- | --- |
| Die blockierte PID wird der geprüften Aktion nicht zugeordnet, ein anderer Vorgang am selben Halter zählt mit | Die Rücknahme läuft mit einer eigenen Bezeichnung (`application_name`, `HeldStatements.labelled`), `waitsForALockOrFinishes(future, jdbc, label)` verfolgt die Kette der Wartenden (`pg_blocking_pids`, rekursiv) nur für das Backend mit dieser Bezeichnung. Ein fremdes Warten am selben Halter, auch hinter einem anderen Wartenden, belegt nichts | `HeldStatementsLockTest.onlyTheLabelledBackendOfTheActionCountsAsWaiting` (eine unbeteiligte Sitzung wartet an einem anderen Halter, ein anderer Vorgang wartet auf denselben Halter, eine Aktion, die ohne Warten endet, wird nicht als wartend gemeldet, eine Aktion, die auf den Halter wartet, auch hinter dem früher wartenden anderen Vorgang); Gegenproben `T158-F2.2-pid-binding`, `T158-F2.2-chain` |
| Alle Entzugsmatrizen verwenden den Nachweis | Ticket und Dokumentmatrix rufen die Aktion mit der Bezeichnung des Entzugs auf: je 54 Fälle (Sitzung, Konto, Gruppe, frühe, mittlere, späte Phase) | `AssistApiTest`, `AssistDocumentsApiTest.aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt` |
| Späte Übernahme und spätes Wiki Ergebnis nur auf Vorhandensein | Der späte Inhalt wird zweifach verglichen: gleich der ungestörten Antwort und gleich dem Text des Modells, der im Test steht (`knownContent`: Feld `title` und Titelvorschlag „innerhalb von 5 Minuten“ der Übernahme; Original mit „Erst die Anfrage öffnen“ und neue Fassung mit „Anfrage öffnen und prüfen“ beim Wiki, jede auf ihrer Seite) | derselbe Test; Gegenproben `T158-F2.2-takeover-wrong-content` (leerer Inhalt), `T158-F2.2-wiki-wrong-content` (Vorher und Nachher vertauscht); beide waren im ersten Lauf nicht gefangen (S3) |

## F2.3: Lesebericht und Aufzeichnung

Der Lesebericht liest den aufgezeichneten Text nicht mehr mit Mustern, sondern mit einem Zerleger (`ReadsSql`, Testcode): Kommentare (verschachtelt), Zeichenketten, quotierte Bezeichner, Dollar Quoting, `WITH` mit Geltungsbereich (ein CTE Name verdeckt nur unqualifizierte Namen, keine schemagebundene Basistabelle), `FROM` Listen mit Joins, Aliasen, `ONLY`, `LATERAL`, Kommalisten auch hinter `JOIN … ON`, Unterabfragen auf jeder Ebene, Funktionen mit `FROM` im Aufruf (`extract`, `substring`, `trim`, `overlay`), `TABLE`, `VALUES`, Schreibformen (`INSERT`, `UPDATE`, `DELETE`, `MERGE`, `SELECT INTO` auch hinter `WITH`, `CREATE TABLE AS`, `CALL`, `nextval`, `setval`, `pg_notify`). Eine Form, die er nicht einordnen kann, ist ein Fehler des Berichts (`UnknownForm`) und nie eine ausgelassene Lesung.

| Klasse | Beleg |
| --- | --- |
| 60 Formen mal sechs Schreibweisen der Tabellennamen (einfach, quotiert, mit Schema, quotiert mit Schema, Großschreibung, gemischt), 360 Anweisungen: die Tabellen der Lesung müssen den Relationen entsprechen, die PostgreSQL im Plan nennt, und was der Plan als schreibend zeigt, muss als Schreiben erkannt sein | `ReadsReportFormsTest.everyFormInEverySpellingReadsTheTablesThePlannerReads`. Darunter alle im Bericht genannten Formen: quotierte Bezeichner, Kommaliste nach `JOIN … ON`, CTE Name gleich Basistabelle (`with t1 as (…) select * from {q1}`), `WITH … SELECT … INTO`, `UPDATE` auf quotierten Namen, `MERGE`, `delete using`, `insert select` |
| Der Bericht selbst scheitert sichtbar bei einer unbekannten Form | `ReadsReportTest.aFormTheReadingDoesNotKnowIsAFailureAndNeverSilentlyEmpty`; Gegenprobe `T158-F2.3-unknown-form` |
| Die Gegenprobe am Planner trägt (einig, nicht planbar, Sicht) | `ReadsReportFormsTest.theCheckAgainstThePlannerFailsWhereTheReadingAndThePlanDiffer`; Gegenproben `T158-F2.3-planner-missing`, `T158-F2.3-planner-unplannable` |
| Schreibzugriff, gleich auf welchem Weg aufgezeichnet | `ReadsReportTest.aStatementThatWritesIsFoundWhicheverWayItWasRecorded` |
| Aufzeichnung: jede Ausführung eines `Statement` (`executeQuery`, `execute` auch mit Schlüsselangabe, `executeUpdate`, `executeLargeUpdate`, Batch mit `executeBatch` und `executeLargeBatch`), eines `PreparedStatement` (Batch und `executeLargeUpdate`) und eines `CallableStatement`; Umwege über `getConnection()` eines Statements sind während der Aufzeichnung ein sichtbarer Fehler | `HeldStatementsRecordingTest` (fünf Tests: `aPlainStatementIsRecordedForEveryWayToRunIt`, `aBatchIsRecordedWithEveryStatementItRuns`, `aCallableStatementIsRecorded`, `theWaysAroundTheRecordingFailWhileRecording`, `nothingIsRecordedWhenNotRecording`); Gegenproben `T158-F2.3-statement-recording`, `T158-F2.3-batch-recording`, `T158-F2.3-prepared-batch` |
| Die echten Läufe aller Pfade planen jede aufgezeichnete Anweisung gegen den Planner | `AssistApiTest.everyReadOfTheSourcesOfATicketRunsInOneRepeatableReadTransaction`, `AssistDocumentsApiTest.everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement` (bleiben grün) |

Die Vermutung des Berichts, dass die globale Entfernung der CTE Namen eine gleichnamige schemagebundene Basistabelle verdeckt, ist als eigene Form belegt (`with name shadows only unqualified names`; Gegenprobe `T158-F2.3-cte-hides-base`). Ebenso die einzelnen Gegenproben der Leserformen: `T158-F2.3-quoted-names`, `T158-F2.3-comma-after-join-on`, `T158-F2.3-select-into`, `T158-F2.3-update-target`.

Benannte Reichweite: Was eine Datenbankfunktion oder eine Sicht in der Datenbank selbst liest oder schreibt, sieht weder der Text noch ohne Weiteres der Plan (der Plan einer Sicht nennt die Tabelle dahinter, ein Funktionsaufruf nicht den Inhalt). Der Bericht meldet eine Sicht, deren Tabelle der Text nicht nennt, als Fehler; es gibt keine schreibende Funktion im Pfad.

## F3: Fehlerpriorität bei kombinierter Entwertung, Revision über der aktuellen

Das Verhalten ist unverändert (Hauptcode ohne Änderung); neu sind Regel, Vertrag, README und die Belege je Fall. Die Fälle sind getrennt benannt:

| Fall | Laufabruf | Übernahme | Beleg |
| --- | --- | --- | --- |
| `version: null` bei der aktuellen Revision | 500 | 500 | `AssistDocumentsApiTest.storedReferencesOfADocumentThatCannotBeReadAreATechnicalError`, Schleife über alle Brüche |
| `version: null` bei der aktuellen Revision nach Konfigurationswechsel oder verlorenem `ai.use` (Entwertung vor der Prüfung der Quellen) | 200 mit Grund (`ai.configuration_changed`, `ai.rights_changed`) | 500 | derselbe Test, die beiden kombinierten Fälle; **einzige Ausnahme von der Gleichheit beider Routen**, jetzt in `assist.openapi.yaml`, README und Aufgabenregel 5 ausdrücklich genannt |
| Revision über der aktuellen (Beispiel 999), Prüfung der Quellen erreicht | 500 (der Revisionsport meldet die fehlende Revision, `REQUIREMENT_REFUSALS` führt sie nicht als erwartete Ablehnung) | 500 | derselbe Test (`'{references,revision}', '999'` in der Schleife); Gegenprobe `T158-F3-above-current-fetch` |
| Revision über der aktuellen, Prüfung der Quellen übersprungen (Konfiguration geändert) | 200 mit `ai.configuration_changed` | 412 `requirement.version_conflict` (als geänderte Revision eingeordnet, weil der Wächter nicht erreicht wird) | derselbe Test; Gegenprobe `T158-F3-above-current-takeover` |
| dasselbe nach verlorenem `ai.use` | 200 mit `ai.rights_changed` | 412 `requirement.version_conflict` | derselbe Test |
| fehlende oder anders beschädigte Schlüssel | 500 | 500 | Schleife (alle Schlüssel aller drei Anwendungsfälle, bleiben grün) |

Damit gilt die frühere Aussage „eine Revision über der aktuellen ist immer `ai.source_changed` und 412“ nicht mehr; sie ist durch diese Tabelle ersetzt. Der Bericht hatte recht: Der Fall 999 ergibt am Laufabruf 500, und 412 gibt es nur dort, wo der Wächter übersprungen wird.

## F4: UTC Tageswechsel, Aussage zu `lockLive`

- **Tageswechsel in `usage` und `countToday`:** `AiApiTest.theUtcDayOfTheStatisticsAndTheLimitsIsTheDayOfTheDatabaseNotOfTheProcess` legt zwei Ausführungen der Person genau an den Tageswechsel (Datenbankzeit): eine genau zu Beginn des aktuellen UTC Tags (zählt heute) und eine Mikrosekunde davor (zählt für gestern, nie für heute). Die Uhr des Prozesses steht 23 Stunden vor und 23 Stunden zurück (die Sitzungen dauern 24 Stunden, deshalb nicht mehr), wovon zu jeder Tageszeit mindestens eine einen anderen UTC Tag ergibt. Anzeige der Grenzen (`countToday` und Statusroute), Statistik für einen und für zwei Tage (`usage`) und die Grenze beim Start (`admit`) ziehen die Linie am Tag der Datenbank. Gegenproben `T158-F4-usage-day-clock`, `T158-F4-count-today-clock`, `T158-F4-admit-day-clock`, je eine Stelle, die den Tag aus der Uhr des Prozesses nimmt.
- **`lockLive`:** Die Aussage im Test und in der Übergabe ist auf den Nachweis des gemeinsamen Helfers begrenzt (`aSlowClockOfTheProcessDoesNotKeepAnOldExecutionAliveAtTheResultOrTheCancel` beweist den Helfer über seine Aufrufer Ergebnis und Abbruch; die übrigen Aufrufer des Helfers, Start einer wartenden Ausführung und Fehler, sind durch ihre eigenen Gegenproben `T155-H3-lock-live-*` gebunden, die Schreiber einer Zeit außerhalb des Helfers durch `T157-C2-*`). Der Kommentar des Tests sagt das jetzt so.

## F6: Mikrosekunden von `before`, Vertragstext, exakte `long`

| Teil des Berichts | Behebung | Beleg |
| --- | --- | --- |
| Der Testersatz vergleicht die vollen Nanosekunden, der Server Mikrosekunden | Der Testersatz rundet die Position `before` wie der Treiber auf Mikrosekunden (ab 500 Nanosekunden nach oben, S2); der Katalog hat die Zeilenvergleiche bei +0, +1, +499, +500, +999 und +1000 Nanosekunden nach der Zeile der Position (`runs_before_row_exact`, `_plus_1ns`, `_plus_499ns`, `_plus_500ns`, `_plus_999ns`, `_plus_1000ns`, Platzhalter `{newestPlusNns}` und Feld `firstIsNewest`) | Server: `AssistApiTest.theAiAdministrationRoutesAnswerEveryRawCaseOfTheSharedCatalog`; Testersatz: `assist-cases.test.mjs`; rot auf main für +1 und +499 Nanosekunden am Testersatz (Zeile ausgeschlossen statt zugelassen); Gegenproben `T158-F6-before-rounding-stand-in`, `T158-F6-before-truncate-server` |
| `ai.openapi.yaml` nennt für `before` nur den vorherigen `next` Wert, für `limit` nicht die Klemmung | beide Parameter sind im Vertrag beschrieben wie im README: Form `<Zeitpunkt>_<Kennung>`, Bereich der Zeit, Rundung auf Mikrosekunden, strikt davor, neueste zuerst; `limit` Standard 50, ganze Zahl wird auf 1 bis 200 geklemmt, keine ganze Zahl im Bereich von int ist 400 | Vertragstext, `contracts/ai.openapi.yaml`, erzeugte Typen nachgeführt |
| Der Binder wandelt `long` bei der Übergabe an die Route wieder in `Number` | Eine ganze Zahl, die ein double genau hält, geht als Zahl an die Route, eine größere `long` als exaktes `BigInt`; der Testersatz vergleicht die Version des Starts der Anforderungsprüfung mit `BigInt` wie der Server als `long` (9007199254740992 und 9007199254740993 bleiben zwei Werte) | `assist-cases.test.mjs`: `a number token is bound by its text …` (übergebener Wert) und `a version beyond what a double holds is compared exactly at the review start, as the server compares a long` (Ausgang des Starts); rot auf main (beide Werte fielen zusammen); Gegenproben `T158-F6-long-handover`, `T158-F6-long-compare` |
| README: „genaues Lesen“ nur für die Bereichsprüfung | Die Aussage im README ist jetzt vollständig: genau gelesen und genau übergeben, mit dem Test, der den übergebenen Wert vergleicht | README |

## H2: Ergebnisliste der Gegenproben

Die Liste mit allen IDs und Ergebnissen steht im nächsten Abschnitt. Die Zählungen aus dem Manifest, das `python3 tools/mutations/run.py --check` gegen den Baum prüft:

@@COUNTS@@

## Gegenproben

@@PROBES@@

## Läufe

@@RUNS@@

## Rot auf main

| Test | Befund | Auf main |
| --- | --- | --- |
| `ReadsReportFormsTest.everyFormInEverySpellingReadsTheTablesThePlannerReads` | F2.3 | rot gegen den alten Leser: 274 Abweichungen (quotierte Namen, Kommaliste nach `JOIN … ON`, CTE Namen, `SELECT INTO` hinter `WITH`, `UPDATE` auf quotierten Namen und andere) |
| `HeldStatementsRecordingTest` (fünf Tests) | F2.3 | vier von fünf rot auf main (`Statement` Ausführungen, Batch, `CallableStatement`, Umgehungen); der fünfte (nichts wird außerhalb der Aufzeichnung aufgezeichnet) war dort schon grün und bleibt es |
| `assist-cases.test.mjs` (Rohfälle `runs_before_row_plus_1ns`, `_plus_499ns`) | F6 | rot (Zeile ausgeschlossen, wo der Server sie zulässt) |
| `assist-cases.test.mjs` (Binder: Wert großer `long`, Version des Starts) | F6 | rot (9007199254740992 und 9007199254740993 fallen zusammen) |
| `HeldStatementsLockTest.onlyTheLabelledBackendOfTheActionCountsAsWaiting` | F2.2 | auf main nicht vorhanden (die Bezeichnung des Backends der Aktion gab es nicht); Gegenproben `T158-F2.2-pid-binding`, `T158-F2.2-chain` |
| Konfigurationsmatrix der Dokumente, Verwaltungstest, Test des späten Inhalts, Tageswechsel, Fälle über der aktuellen Revision | F2.1, F2.2, F3, F4 | auf main grün, weil der Hauptcode richtig war und nur der Nachweis fehlte; die Gegenproben `T158-F2.1-*`, `T158-F2.2-*-content`, `T158-F3-*`, `T158-F4-*` belegen, dass die Tests den Unterschied sehen |

## Getrennte Prüfung

@@CLAUDE@@

## Grenzen

- Die Konfigurationsgrenze setzt voraus, dass jede Änderung einen der gelesenen Zähler erhöht oder (beim Verwerfen eines Entwurfs) den Zustand der Zeile ändert. Wer Tabellen von Hand ändert, ohne einen Zähler oder den Zustand zu ändern, wird von diesem Vergleich nicht gesehen, wohl aber von der Prüfung vor dem Senden.
- Eine Änderung, die ein anderer Prozess nach der letzten Prüfung des Ausführers bestätigt, kann den Aufruf nach der alten Konfiguration noch abgehen lassen; das Ergebnis wird beim Speichern verworfen (Vertrag, README).
- Der Lesebericht prüft Text und Plan der Statements, nicht den Inhalt einer Datenbankfunktion; eine Sicht, deren Tabelle der Text nicht nennt, meldet er als Fehler (S4).
- Der Testersatz bildet Jackson für Zahlen auf oberster Ebene des Körpers nach; verschachtelte Zahlen kommen in diesen Körpern nicht vor.
- Ein Teil der Gegenproben ändert eine Stelle, die ein anderer Schutz ebenfalls abdeckt (gleichwertige Mutanten): sie sind in der Ergebnisliste als gefangen geführt, wenn der genannte Test als erster rot wird; gleichwertige Streichungen sind in den Einträgen vermieden (siehe die Auflösung von `T153-F6-infinite` in der vorigen Gegenprüfung).
