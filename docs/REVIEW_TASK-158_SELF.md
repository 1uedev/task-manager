# Eigene Gegenprüfung von TASK-158 vor dem Ergebnis PR

Gegenprüfung gegen den fertigen Stand des Branches `claude/project-thread-1shuz2`, im Stil der Codex Berichte, gegen [REVIEW_TASK-157_PR-397.md](REVIEW_TASK-157_PR-397.md): Befunde F2.1, F2.2, F2.3, F3, F4 und F6, Hinweis H2. F7 war in dem Bericht erledigt, H3 der Vorprüfung ebenfalls.

Vorgehen nach Holgers Vorgabe vom 8. und 9. Dezember 2026 (es soll diesmal halten):

1. Jeder Befund wurde zuerst als Test geschrieben und gegen den Stand von main rot gesehen (Abschnitt „Rot auf main“). Wo main nur deshalb grün war, weil der Test fehlte oder zu schwach war, belegt eine ausgeführte Gegenprobe den Unterschied.
2. Je Befund ist die ganze Klasse aufgezählt, mit einem Beleg je Variante.
3. Die Gegenproben (`tools/mutations`) sind wirklich gelaufen, in sauberen Worktrees des Commits: alle `T158-*` (nach der getrennten Prüfung 48, davon 17 neu) und alle älteren Einträge, deren Test in einer geänderten Klasse oder Browserdatei liegt (Abschnitt „Gegenproben“, dort die Ergebnisliste mit allen IDs, Hinweis H2).
4. Die ganzen Klassen der berührten Bereiche und die Browserdateien sind einmal als Ganzes gelaufen (Abschnitt „Läufe“).
5. Danach hat ein getrennter Claude Faden den Stand gegen den Codex Bericht geprüft; seine vier Befunde und sechs Hinweise sind behoben (Abschnitt „Getrennte Prüfung“).

## Ergebnis

Alle Befunde und der Hinweis sind behoben. Vorab, was diese Aufgabe von der vorigen unterscheidet und was diese Gegenprüfung selbst gefunden hat:

- **S1, am Produktcode ändert sich fast nichts:** Alle Befunde des Berichts betreffen Nachweise, Prüfwerkzeuge, den Testersatz und Textaussagen, nicht das Verhalten der Anwendung. Im Hauptcode steht nur die Beschreibung von `AiStore.configurationVector` (Entwurf verwerfen). Verhalten und Antworten der Anwendung sind gegenüber main unverändert; das belegen die unveränderten Antworten der Rohfälle und der Routentests. Die rote Seite der Befunde sind deshalb die Werkzeuge (Leser, Aufzeichner, Testersatz) und die Gegenproben, nicht ein Produktfehler.
- **S2, Codex nennt das Verhalten von `before` am Server nicht ganz richtig (F6):** Der Bericht sagt, die Zeit werde am Server auf die gespeicherte Mikrosekunde „abgeschnitten“. Eine Messung am Treiber (pgjdbc 42.7.13) zeigt: Nanosekunden werden auf Mikrosekunden gerundet, ab 500 Nanosekunden nach oben (499 fällt, 500 steigt). Der Testersatz, der Vertrag und das README folgen dem Runden, der Katalog hat die Fälle +0, +1, +499, +500, +999 und +1000 Nanosekunden. Die Probe `T158-F6-before-truncate-server` belegt, dass der Servertest beide Richtungen unterscheidet.
- **S3, zwei Gegenproben überlebten im ersten Lauf (F2.2):** `T158-F2.2-takeover-wrong-content` und `T158-F2.2-wiki-wrong-content` (vorhandener, aber falscher Inhalt). Mein erster Vergleich stellte die späte Antwort der ungestörten Antwort desselben Codes gegenüber; ein falscher Inhalt ist mit sich selbst gleich. Jetzt wird der späte Inhalt zusätzlich gegen den Text des Modells verglichen, der im Test steht (Titelvorschlag, Original und neue Fassung des Abschnitts, jede auf der richtigen Seite). Danach sind beide Proben gefangen.
- **S4, die Gegenprobe am Planner:** Für den Lesebericht genügt es nicht, dass der Leser meine Formen versteht. `ReadsReport.againstThePlanner` plant jede aufgezeichnete Anweisung der echten Läufe mit `EXPLAIN (FORMAT JSON)` und vergleicht die Relationen des Plans mit der Lesung des Texts. Eine Anweisung, die der Server nicht planen kann, und eine, deren Plan eine Tabelle liest, die der Text nicht nennt, sind Fehler des Berichts. Die benannte Grenze bleibt der Inhalt einer Sicht oder Funktion (der Plan einer Sicht nennt die Tabelle dahinter, der Text nicht; das meldet die Gegenprobe als Fehler).

- **S6, die getrennte Prüfung fand vier weitere Lücken (C1 bis C4):** die Ergebnisroute des Wikis weicht bei vorgezogener Entwertung genauso ab wie die Übernahme (meine Aussage „einzige Ausnahme“ war falsch), eine schreibende Funktion als `FROM` Eintrag blieb für Leser und Plan unsichtbar, die Aufzeichnung ließ drei Umwege über echte JDBC Objekte offen, und der späte Inhalt der übrigen fünf Pfade war nur mit sich selbst verglichen. Alle vier sind behoben und mit ausgeführten Gegenproben belegt (Abschnitt „Getrennte Prüfung“). Eine Lehre daraus: wo ich eine Klasse „vollständig“ nannte, hatte ich nur die im Bericht genannten Elemente aufgezählt; bei jeder Aussage „einzige“ oder „überall“ gehört eine Suche über alle Schreib und Lesestellen vor die Aussage.
- **S5, eine Abhängigkeit zwischen Tests (F4):** Der erste Lauf der ganzen Klasse `AiApiTest` hatte 20 Fehlschläge. Mein Test des Tageswechsels ließ eine Ausführung eine Mikrosekunde vor Tagesbeginn stehen; `limitsPlacesCancellingAndAConfigurationChangeDuringTheGeneration` zählt alle Ausführungen der Datenbank als die von heute und setzte das Tageslimit der Firma daneben, brach ab und ließ es stehen, worauf die späteren Tests 429 bekamen. Der Test stellt seine Ausführungen jetzt zurück. Einzelne Testläufe hatten das nicht gezeigt; deshalb laufen die Klassen als Ganzes.

## F2.1: Konfigurationsgrenze, Nachweis, Vertragswortlaut

| Teil des Berichts | Behebung | Beleg |
| --- | --- | --- |
| Dokumentklasse prüft zwei statt fünf Änderungsarten, ohne Zeilenzahl und Vorschlag | Die Katalogklasse `ConfigurationChanges` (fünf Änderungsarten: Zuordnung aus und an, ausgeschaltet, Modell, Zugang, Skill; sechs Haltepunkte) steht für Ticket und Dokumente gleichermaßen. Der Dokumenttest prüft an jedem Haltepunkt 409 oder 202, die Zahl der Ausführungen des Objekts, den Vorschlag und den Anbieteraufruf, 60 Fälle (zwei Wege mal sechs Haltepunkte mal fünf Arten) | `AssistDocumentsApiTest.aConfigurationChangeDuringTheRecordRefusesADocumentStartAtItsBoundary`; Gegenproben `T158-F2.1-vector-access-docs`, `-model-docs`, `-assignment-docs`, `-selection-docs` (je ein Bestandteil des Vektors entfernt: der Test wird rot) |
| Ticketklasse | gleicher Katalog, 90 Fälle (drei Wege mal sechs mal fünf) | `AssistApiTest.aConfigurationChangeBetweenTheSnapshotAndTheRecordRefusesTheStartAtItsBoundary`; Gegenprobe `T158-F2.1-vector-access-tickets` |
| Zeilenzahl nur als „keine Ausführung außer Verweigerungen“ (H4 der getrennten Prüfung) | Beide Klassen zählen zusätzlich alle Zeilen von `ai_run` des Objekts vor und nach dem Aufruf: eine 409 hinterlässt genau einen Eintrag (die Verweigerung), eine späte Verweigerung im Ausführer genau eine fehlgeschlagene Ausführung | beide Konfigurationstests (`runsBefore`) |
| Verwaltungstest ohne Entfernen des Zugangs und ohne Speichern einer bestehenden Entwurfsrevision | `everyAdministrationRouteThatChangesTheConfigurationMovesTheVectorAndNoReadDoes` ruft jetzt auch das Entfernen des Zugangs (mit seinen Modellen) und das erneute Speichern desselben Entwurfs auf (dieselbe Nummer, die Revision des Entwurfs um eins höher, kein neuer Entwurf; beides prüft der Test, H3 der getrennten Prüfung) und vergleicht den Vektor vor und nach jedem Aufruf; jeder Lesezugriff ändert ihn nicht | derselbe Test; Gegenproben `T158-F2.1-remove-access`, `T158-F2.1-draft-save-again` |
| „Jede Änderung erhöht einen Zähler“ ist für Verwerfen zu wörtlich | Das Verwerfen eines Entwurfs wird über den Zustand der Zeile getragen, nicht über einen Zähler (die Nummer eines Entwurfs wird nie wieder vergeben); das steht in der Beschreibung von `AiStore.configurationVector`, im README und im Test (der Test behauptet beides: höchste Nummer bleibt, Vektor bewegt sich) | Test, README, Beschreibung |
| Vertragswortlaut reicht über die belegte Zeitspanne hinaus | `assist.openapi.yaml` nennt die Grenze bis zur letzten Prüfung im Ausführer unmittelbar vor dem Aufruf des Anbieters; was danach bestätigt wird, bricht im selben Prozess die laufende Anfrage ab, in einem anderen Prozess kann die Anfrage nach der alten Konfiguration schon abgegangen sein, und das Ergebnis wird beim Speichern verworfen | Vertragstext, README |

Zum Hinweis des Berichts („Aus und an“ erhöht allein den Zähler): Das stimmt und ist so gewollt. „Zuordnung aus und an“ erhöht nur die Version, der Zustand ist danach wie vorher; „Zuordnung ausgeschaltet“ ändert Version und Zustand. Beide stehen als eigene Arten im Katalog und laufen an jedem Haltepunkt; README und Katalog nennen den Unterschied jetzt (`ConfigurationChanges.changes()`).

## F2.2: Sperrgraph bindet an die Aktion, später Inhalt konkret

| Teil des Berichts | Behebung | Beleg |
| --- | --- | --- |
| Die blockierte PID wird der geprüften Aktion nicht zugeordnet, ein anderer Vorgang am selben Halter zählt mit | Die Rücknahme läuft mit einer eigenen Bezeichnung (`application_name`, `HeldStatements.labelled`), `waitsForALockOrFinishes(future, jdbc, label)` verfolgt die Kette der Wartenden (`pg_blocking_pids`, rekursiv) nur für das Backend mit dieser Bezeichnung. Ein fremdes Warten am selben Halter, auch hinter einem anderen Wartenden, belegt nichts | `HeldStatementsLockTest.onlyTheLabelledBackendOfTheActionCountsAsWaiting` (eine unbeteiligte Sitzung wartet an einem anderen Halter, ein anderer Vorgang wartet auf denselben Halter, eine Aktion, die ohne Warten endet, wird nicht als wartend gemeldet, eine Aktion, die auf den Halter wartet, auch hinter dem früher wartenden anderen Vorgang); Gegenproben `T158-F2.2-pid-binding`, `T158-F2.2-chain`; der Weg der Matrizen selbst (die Bezeichnung mit `set_config(…, true)` von `HeldStatements.labelled`) ist zusätzlich in `HeldStatementsLockTest.theLabelOfTheWrapperNamesTheBackendOfTheActionForTheWholeTransaction` belegt (H5 der getrennten Prüfung: das Backend der Aktion erscheint während des Wartens unter dieser Bezeichnung, nach der Transaktion nicht mehr) |
| Alle Entzugsmatrizen verwenden den Nachweis | Ticket und Dokumentmatrix rufen die Aktion mit der Bezeichnung des Entzugs auf: je 54 Fälle (Sitzung, Konto, Gruppe, frühe, mittlere, späte Phase) | `AssistApiTest`, `AssistDocumentsApiTest.aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt` |
| Späte Übernahme und spätes Wiki Ergebnis nur auf Vorhandensein | Der späte Inhalt wird zweifach verglichen: gleich der ungestörten Antwort und gleich dem Text des Modells, der im Test steht (`knownContent`: Feld `title` und Titelvorschlag „innerhalb von 5 Minuten“ der Übernahme; Original mit „Erst die Anfrage öffnen“ und neue Fassung mit „Anfrage öffnen und prüfen“ beim Wiki, jede auf ihrer Seite) | derselbe Test; Gegenproben `T158-F2.2-takeover-wrong-content` (leerer Inhalt), `T158-F2.2-wiki-wrong-content` (Vorher und Nachher vertauscht); beide waren im ersten Lauf nicht gefangen (S3) |
| Die späten Laufabrufe der übrigen Pfade nur mit sich selbst verglichen (C4 der getrennten Prüfung) | `knownContent` gilt jetzt für alle sieben späten Pfade: in `AssistDocumentsApiTest` auch für den Laufabruf der Anforderungsprüfung (Befund aus `REVIEW`) und des Wiki (Text der Antwort), in `AssistApiTest` für Zusammenfassung (Zustand „Export bricht ab“, offener Punkt „Version fehlt“), Mail- und Portalentwurf (Text, Frage und Hinweis des Entwurfs); ein leerer oder veränderter Inhalt im Laufabruf wird in beiden Matrizen rot | beide Matrizen; Gegenproben `T158-F2.2-check-empty-tickets`, `-check-empty-documents`, `-check-swapped-tickets`, `-check-swapped-documents` |

## F2.3: Lesebericht und Aufzeichnung

Der Lesebericht liest den aufgezeichneten Text nicht mehr mit Mustern, sondern mit einem Zerleger (`ReadsSql`, Testcode): Kommentare (verschachtelt), Zeichenketten, quotierte Bezeichner, Dollar Quoting, `WITH` mit Geltungsbereich (ein CTE Name verdeckt nur unqualifizierte Namen, keine schemagebundene Basistabelle), `FROM` Listen mit Joins, Aliasen, `ONLY`, `LATERAL`, Kommalisten auch hinter `JOIN … ON`, Unterabfragen auf jeder Ebene, Funktionen mit `FROM` im Aufruf (`extract`, `substring`, `trim`, `overlay`), `TABLE`, `VALUES`, Schreibformen (`INSERT`, `UPDATE`, `DELETE`, `MERGE`, `SELECT INTO` auch hinter `WITH`, `CREATE TABLE AS`, `CALL`, `nextval`, `setval`, `pg_notify`). Eine Form, die er nicht einordnen kann, ist ein Fehler des Berichts (`UnknownForm`) und nie eine ausgelassene Lesung.

| Klasse | Beleg |
| --- | --- |
| 82 Formen mal sechs Schreibweisen der Tabellennamen (einfach, quotiert, mit Schema, quotiert mit Schema, Großschreibung, gemischt), 492 Kombinationen (Berichtigung nach H3 der Codex Prüfung: der erste Stand dieser Zeile nannte 60 Formen und 360 Anweisungen; mit TASK-159 gibt es acht Schreibweisen und 656 Kombinationen): die Tabellen der Lesung müssen den Relationen entsprechen, die PostgreSQL im Plan nennt, und was der Plan als schreibend zeigt, muss als Schreiben erkannt sein | `ReadsReportFormsTest.everyFormInEverySpellingReadsTheTablesThePlannerReads`. Darunter alle im Bericht genannten Formen: quotierte Bezeichner, Kommaliste nach `JOIN … ON`, CTE Name gleich Basistabelle (`with t1 as (…) select * from {q1}`), `WITH … SELECT … INTO`, `UPDATE` auf quotierten Namen, `MERGE`, `delete using`, `insert select` |
| Der Bericht selbst scheitert sichtbar bei einer unbekannten Form | `ReadsReportTest.aFormTheReadingDoesNotKnowIsAFailureAndNeverSilentlyEmpty`; Gegenprobe `T158-F2.3-unknown-form` |
| Die Gegenprobe am Planner trägt (einig, nicht planbar, Sicht) | `ReadsReportFormsTest.theCheckAgainstThePlannerFailsWhereTheReadingAndThePlanDiffer`; Gegenproben `T158-F2.3-planner-missing`, `T158-F2.3-planner-unplannable` |
| Schreibzugriff, gleich auf welchem Weg aufgezeichnet | `ReadsReportTest.aStatementThatWritesIsFoundWhicheverWayItWasRecorded` |
| Aufzeichnung: jede Ausführung eines `Statement` (`executeQuery`, `execute` auch mit Schlüsselangabe, `executeUpdate`, `executeLargeUpdate`, Batch mit `executeBatch` und `executeLargeBatch`), eines `PreparedStatement` (Batch und `executeLargeUpdate`) und eines `CallableStatement`; Umwege über `getConnection()` eines Statements liefern eine erneut umhüllte, beobachtete Verbindung (kein Fehler, aber jede Ausführung darüber ist aufgezeichnet; Berichtigung nach H3 der Codex Prüfung) | `HeldStatementsRecordingTest` (die Klasse hat neun Tests, hier die ersten fünf: `aPlainStatementIsRecordedForEveryWayToRunIt`, `aBatchIsRecordedWithEveryStatementItRuns`, `aCallableStatementIsRecorded`, `theWaysAroundTheRecordingFailWhileRecording`, `nothingIsRecordedWhenNotRecording`); Gegenproben `T158-F2.3-statement-recording`, `T158-F2.3-batch-recording`, `T158-F2.3-prepared-batch` |
| Eine schreibende Funktion als Eintrag der `FROM` Liste (`select * from nextval('s')`, auch `lateral`, mit Spaltenaliasen, mit Schema, quotiert) und die Funktionen der großen Objekte (C2 der getrennten Prüfung) | `ReadsSql` zählt jede Funktion mit Nebenwirkung als Schreiben, wo immer der Text sie nennt; die Gegenprobe am Plan meldet außerdem jede aufgerufene volatile Funktion der Anwendung (außerhalb von `pg_catalog` und `information_schema`), weil nur sie in PostgreSQL schreiben kann und ihr Inhalt nicht gelesen wird | `ReadsReportFormsTest.everyFormInEverySpellingReadsTheTablesThePlannerReads` (neue Schreibformen), `aCallOfAVolatileFunctionOfTheApplicationIsNamedByTheCheckAgainstThePlanner`; Gegenproben `T158-F2.3-from-function`, `-large-objects`, `-volatile-function`, `-calls-scan` |
| Umwege der Aufzeichnung über echte JDBC Objekte und nicht aufgezeichnete fehlgeschlagene Ausführungen (C3) | Jedes Objekt, das die umhüllte Datenquelle ausgibt, ist beobachtet oder wird verweigert: Verbindung aus Datenquelle und Connection Builder, Statement jeder Art, Ergebnismenge mit `getStatement` auf das beobachtete Statement, Metadaten mit ihren Ergebnismengen, Arrays; `unwrap` ist während der Aufzeichnung ein Fehler; der Wrapper zeichnet vor dem echten Aufruf auf, eine vom Server verweigerte Anweisung steht im Bericht | `HeldStatementsRecordingTest` (neun Tests, darunter `everyWayFromAResultSetOrTheMetadataBackToAStatementIsObserved`, `whatCannotBeObservedFailsWhileRecording`, `aStatementTheServerRefusesIsRecordedToo`, `aConnectionFromAConnectionBuilderIsObserved`); Gegenproben `T158-F2.3-unwrap-allowed`, `-result-set-statement`, `-metadata-observed`, `-record-after-call`, `-builder-observed`, `-metadata-result-set-refused` |
| Weitere Formen und benannte Grenzen (H1) | Der Formenkatalog hat zusätzlich primärschlüsselgebundene Tabellen, Sequenzen und Funktionen; die laut gelesenen Formen sind benannt (README): `substring((select …) from 2)` und `order by x using <` sind `UnknownForm`, `WITH RECURSIVE … CYCLE … SET c USING path` und `U&"t1"` liest der Leser falsch und der Plan widerspricht sichtbar | `ReadsReportFormsTest` (drei Tests), README |
| Die echten Läufe aller Pfade planen jede aufgezeichnete Anweisung gegen den Planner | `AssistApiTest.everyReadOfTheSourcesOfATicketRunsInOneRepeatableReadTransaction`, `AssistDocumentsApiTest.everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement` (bleiben grün) |

Die Vermutung des Berichts, dass die globale Entfernung der CTE Namen eine gleichnamige schemagebundene Basistabelle verdeckt, ist als eigene Form belegt (`with name shadows only unqualified names`; Gegenprobe `T158-F2.3-cte-hides-base`). Ebenso die einzelnen Gegenproben der Leserformen: `T158-F2.3-quoted-names`, `T158-F2.3-comma-after-join-on`, `T158-F2.3-select-into`, `T158-F2.3-update-target`.

Benannte Reichweite: Was eine Datenbankfunktion oder eine Sicht in der Datenbank selbst liest oder schreibt, sieht weder der Text noch ohne Weiteres der Plan (der Plan einer Sicht nennt die Tabelle dahinter, ein Funktionsaufruf nicht den Inhalt). Der Bericht meldet eine Sicht, deren Tabelle der Text nicht nennt, als Fehler; es gibt keine schreibende Funktion im Pfad.

## F3: Fehlerpriorität bei kombinierter Entwertung, Revision über der aktuellen

Das Verhalten ist unverändert (Hauptcode ohne Änderung); neu sind Regel, Vertrag, README und die Belege je Fall. Die Fälle sind getrennt benannt:

| Fall | Laufabruf | Übernahme | Beleg |
| --- | --- | --- | --- |
| `version: null` bei der aktuellen Revision | 500 | 500 | `AssistDocumentsApiTest.storedReferencesOfADocumentThatCannotBeReadAreATechnicalError`, Schleife über alle Brüche |
| `version: null` bei der aktuellen Revision nach Konfigurationswechsel oder verlorenem `ai.use` (Entwertung vor der Prüfung der Quellen) | 200 mit Grund (`ai.configuration_changed`, `ai.rights_changed`) | 500 | derselbe Test, die beiden kombinierten Fälle; **Abweichung der zweiten Route vom Laufabruf**, in `assist.openapi.yaml`, README und Aufgabenregel 5 für Übernahme **und** Wiki Ergebnis genannt (C1) |
| **jeder** Bruch der Liste (alle Schlüssel aller drei Läufe: Anforderungsprüfung, Wiki Abschnitt, Wiki ganze Fassung) nach Konfigurationswechsel und nach verlorenem `ai.use` (C1 der getrennten Prüfung) | 200 mit Grund | Übernahme 500, Wiki Ergebnis 500, nur die wohlgeformte Revision 999 an der Übernahme 412 | `AssistDocumentsApiTest.storedReferencesOfADocumentThatCannotBeReadAreATechnicalError`, Hilfsmethode `brokenAfterEarlierInvalidation`; Gegenproben `T158-F3-wiki-result-order`, `T158-F3-takeover-order` |
| Revision über der aktuellen (Beispiel 999), Prüfung der Quellen erreicht | 500 (der Revisionsport meldet die fehlende Revision, `REQUIREMENT_REFUSALS` führt sie nicht als erwartete Ablehnung) | 500 | derselbe Test (`'{references,revision}', '999'` in der Schleife); Gegenprobe `T158-F3-above-current-fetch` |
| Revision über der aktuellen, Prüfung der Quellen übersprungen (Konfiguration geändert) | 200 mit `ai.configuration_changed` | 412 `requirement.version_conflict` (als geänderte Revision eingeordnet, weil der Wächter nicht erreicht wird) | derselbe Test; Gegenprobe `T158-F3-above-current-takeover` |
| dasselbe nach verlorenem `ai.use` | 200 mit `ai.rights_changed` | 412 `requirement.version_conflict` | derselbe Test |
| fehlende oder anders beschädigte Schlüssel | 500 | 500 | Schleife (alle Schlüssel aller drei Anwendungsfälle, bleiben grün) |

Die Aufzählung der zweiten Routen ist durch eine Suche belegt (nach der getrennten Prüfung, C1): `grep -rn "suggestion.references()"` über den Hauptcode findet genau zwei Stellen, `RequirementAssist.takeoverIn` und `WikiAssist.resultIn`; `TicketAssist` hat keine zweite Route (Zusammenfassung und Entwurf werden nur angezeigt), und der Laufabruf liest die Bezüge über die Wächter (`stillValid`) erst nach den vorgezogenen Entwertungen. Damit gilt die frühere Aussage „eine Revision über der aktuellen ist immer `ai.source_changed` und 412“ nicht mehr; sie ist durch diese Tabelle ersetzt. Der Bericht hatte recht: Der Fall 999 ergibt am Laufabruf 500, und 412 gibt es nur dort, wo der Wächter übersprungen wird.

## F4: UTC Tageswechsel, Aussage zu `lockLive`

- **Tageswechsel in `usage` und `countToday`:** `AiApiTest.theUtcDayOfTheStatisticsAndTheLimitsIsTheDayOfTheDatabaseNotOfTheProcess` legt zwei Ausführungen der Person genau an den Tageswechsel (Datenbankzeit): eine genau zu Beginn des aktuellen UTC Tags (zählt heute) und eine Mikrosekunde davor (zählt für gestern, nie für heute). Die Uhr des Prozesses steht 23 Stunden vor und 23 Stunden zurück (die Sitzungen dauern 24 Stunden, deshalb nicht mehr), wovon zu jeder Tageszeit mindestens eine einen anderen UTC Tag ergibt. Anzeige der Grenzen (`countToday` und Statusroute), Statistik für einen und für zwei Tage (`usage`) und die Grenze beim Start (`admit`) ziehen die Linie am Tag der Datenbank. Gegenproben `T158-F4-usage-day-clock`, `T158-F4-count-today-clock`, `T158-F4-admit-day-clock`, je eine Stelle, die den Tag aus der Uhr des Prozesses nimmt.
- **`lockLive`:** Die Aussage im Test und in der Übergabe ist auf den Nachweis des gemeinsamen Helfers begrenzt (`aSlowClockOfTheProcessDoesNotKeepAnOldExecutionAliveAtTheResultOrTheCancel` beweist den Helfer über seine Aufrufer Ergebnis und Abbruch; die übrigen Aufrufer des Helfers, Start einer wartenden Ausführung und Fehler, sind durch ihre eigenen Gegenproben `T155-H3-lock-live-*` gebunden, die Schreiber einer Zeit außerhalb des Helfers durch `T157-C2-*`). Der Kommentar des Tests sagt das jetzt so.

## F6: Mikrosekunden von `before`, Vertragstext, exakte `long`

| Teil des Berichts | Behebung | Beleg |
| --- | --- | --- |
| Der Testersatz vergleicht die vollen Nanosekunden, der Server Mikrosekunden | Der Testersatz rundet die Position `before` wie der Treiber auf Mikrosekunden (ab 500 Nanosekunden nach oben, S2); der Katalog hat die Zeilenvergleiche bei +0, +1, +499, +500, +999 und +1000 Nanosekunden nach der Zeile der Position (`runs_before_row_exact`, `_plus_1ns`, `_plus_499ns`, `_plus_500ns`, `_plus_999ns`, `_plus_1000ns`, Platzhalter `{newestPlusNns}` und Feld `firstIsNewest`); H6 der getrennten Prüfung: die Gegenrichtung mit `runs_before_row_minus_1ns`, `_minus_500ns`, `_minus_501ns` (Platzhalter `{newestMinusNns}`, Kennung am Höchstwert, sodass die Zeile selbst genau dann davor liegt, wenn der Zeitpunkt auf ihre eigene Mikrosekunde oder später rundet; Gegenprobe `T158-F6-before-equal-instant-stand-in`) | Server: `AssistApiTest.theAiAdministrationRoutesAnswerEveryRawCaseOfTheSharedCatalog`; Testersatz: `assist-cases.test.mjs`; rot auf main für +1 und +499 Nanosekunden am Testersatz (Zeile eingeschlossen statt ausgeschlossen, bei derselben Kennung wie die Zeile; hat die Position eine größere Kennung als die Zeile, bleibt die Zeile in der Seite, und das Beispiel gilt nur für dieselbe Kennung, Berichtigung nach H2 der Codex Prüfung); Gegenproben `T158-F6-before-rounding-stand-in`, `T158-F6-before-truncate-server` |
| `ai.openapi.yaml` nennt für `before` nur den vorherigen `next` Wert, für `limit` nicht die Klemmung | beide Parameter sind im Vertrag beschrieben wie im README: Form `<Zeitpunkt>_<Kennung>`, Bereich der Zeit, Rundung auf Mikrosekunden, strikt davor, neueste zuerst; `limit` Standard 50, ganze Zahl wird auf 1 bis 200 geklemmt, keine ganze Zahl im Bereich von int ist 400 | Vertragstext, `contracts/ai.openapi.yaml`, erzeugte Typen nachgeführt |
| Der Binder wandelt `long` bei der Übergabe an die Route wieder in `Number` | Eine ganze Zahl, die ein double genau hält, geht als Zahl an die Route, eine größere `long` als exaktes `BigInt`; der Testersatz vergleicht die Version des Starts der Anforderungsprüfung mit `BigInt` wie der Server als `long` (9007199254740992 und 9007199254740993 bleiben zwei Werte) | `assist-cases.test.mjs`: `a number token is bound by its text …` (übergebener Wert) und `a version beyond what a double holds is compared exactly at the review start, as the server compares a long` (Ausgang des Starts); rot auf main (beide Werte fielen zusammen); Gegenproben `T158-F6-long-handover`, `T158-F6-long-compare` |
| README: „genaues Lesen“ nur für die Bereichsprüfung | Die Aussage im README ist jetzt vollständig: genau gelesen und genau übergeben, mit dem Test, der den übergebenen Wert vergleicht | README |

## H2: Ergebnisliste der Gegenproben

Die Liste mit allen IDs und Ergebnissen steht im nächsten Abschnitt. Die Zählungen aus dem Manifest, das `python3 tools/mutations/run.py --check` gegen den Baum prüft:

- Aktive Einträge im Manifest: 215, davon 48 `T158-*` (17 neu nach der getrennten Prüfung, 31 aus dem ersten Stand) und 167 ältere; ersetzte Einträge in `retired`: 14.
- Ältere aktive Einträge nach Familie: F1 22, F3 2, F4 7, F5 6, F6 19, H1 4, H2 2, T150 18, T153 19, T155 36, T157 32.
- Davon sieben `T157-C2-*` (je Schreibstelle einer Zeit von `ai_run`): `T157-C2-start-clock`, `T157-C2-refused-clock`, `T157-C2-success-end`, `T157-C2-cancel-late-end`, `T157-C2-changed-end`, `T157-C2-failure-end`, `T157-C2-queued-cancel-end`.
- In dieser Aufgabe ersetzt (in `retired`): `T157-F2-reads-write-cte` und `T157-F2-reads-comma-list` (durch den SQL Leser, `T158-F2.3-*`) und `T157-H3-waiting-anyone` (durch die an die Aktion gebundene Wartebeweisführung, `T158-F2.2-pid-binding` und `-chain`). Die vorige Gegenprüfung nannte acht `T157-C2-*`; das Manifest enthält sieben (Start, abgelehnter Start, Erfolg, späten Abbruch, geänderte Konfiguration, Fehler, wartenden Abbruch). Die Zahl ihrer „68 Wiederholungen“ ist durch die Familienzahlen oben ersetzt, die Einzelergebnisse stehen in der Liste der älteren Einträge.
- Zwei Einträge des ersten Stands wurden an die neue Aufzeichnung angepasst, weil ihre Ersetzungsstelle mit der Umschreibung (C3) wegfiel: `T158-F2.3-statement-recording` (jetzt `statementOf(Statement.class, …)` im Verbindungszweig) und `T158-F2.3-batch-recording` (`seen(one, real)`).

## Gegenproben

### Einträge `T158-*` (48)

Alle liefen nach der Behebung der getrennten Prüfung in einem sauberen Worktree des Commits mit `python3 tools/mutations/run.py --root … --ids T158-` (Lauf 3, Spalte „Stand nach C1 bis C4“). Die Spalten „Lauf 1“ und „Lauf 2“ sind die Läufe des ersten Stands (die 31 älteren Einträge; Lauf 2 nur, wo ein Eintrag überlebte). Ein Eintrag gilt als gefangen, wenn der Baum für denselben Test grün ist, der veränderte Baum rot und der genannte Test der erste rote.

| ID | Befund | Lauf 1 | Lauf 2 | Stand nach C1 bis C4 | Test, der als erster rot wird |
| --- | --- | --- | --- | --- | --- |
| `T158-F2.1-vector-access-docs` | F2.1 | caught | nicht nötig | caught | AssistDocumentsApiTest ▸ aConfigurationChangeDuringTheRecordRefusesADocumentStartAtItsBoundary |
| `T158-F2.1-vector-model-docs` | F2.1 | caught | nicht nötig | caught | AssistDocumentsApiTest ▸ aConfigurationChangeDuringTheRecordRefusesADocumentStartAtItsBoundary |
| `T158-F2.1-vector-assignment-docs` | F2.1 | caught | nicht nötig | caught | AssistDocumentsApiTest ▸ aConfigurationChangeDuringTheRecordRefusesADocumentStartAtItsBoundary |
| `T158-F2.1-vector-selection-docs` | F2.1 | caught | nicht nötig | caught | AssistDocumentsApiTest ▸ aConfigurationChangeDuringTheRecordRefusesADocumentStartAtItsBoundary |
| `T158-F2.1-vector-access-tickets` | F2.1 | caught | nicht nötig | caught | AssistApiTest ▸ aConfigurationChangeBetweenTheSnapshotAndTheRecordRefusesTheStartAtItsBoundary |
| `T158-F2.1-remove-access` | F2.1 | caught | nicht nötig | caught | AiApiTest ▸ everyAdministrationRouteThatChangesTheConfigurationMovesTheVectorAndNoReadDoes |
| `T158-F2.1-draft-save-again` | F2.1 | caught | nicht nötig | caught | AiApiTest ▸ everyAdministrationRouteThatChangesTheConfigurationMovesTheVectorAndNoReadDoes |
| `T158-F2.2-pid-binding` | F2.2 | caught | nicht nötig | caught | HeldStatementsLockTest ▸ onlyTheLabelledBackendOfTheActionCountsAsWaiting |
| `T158-F2.2-chain` | F2.2 | caught | nicht nötig | caught | HeldStatementsLockTest ▸ onlyTheLabelledBackendOfTheActionCountsAsWaiting |
| `T158-F2.2-takeover-wrong-content` | F2.2 | survived | caught | caught | AssistDocumentsApiTest ▸ aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt |
| `T158-F2.2-wiki-wrong-content` | F2.2 | survived | caught | caught | AssistDocumentsApiTest ▸ aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt |
| `T158-F2.3-quoted-names` | F2.3 | caught | nicht nötig | caught | ReadsReportFormsTest ▸ everyFormInEverySpellingReadsTheTablesThePlannerReads |
| `T158-F2.3-comma-after-join-on` | F2.3 | caught | nicht nötig | caught | ReadsReportFormsTest ▸ everyFormInEverySpellingReadsTheTablesThePlannerReads |
| `T158-F2.3-cte-hides-base` | F2.3 | caught | nicht nötig | caught | ReadsReportFormsTest ▸ everyFormInEverySpellingReadsTheTablesThePlannerReads |
| `T158-F2.3-select-into` | F2.3 | caught | nicht nötig | caught | ReadsReportFormsTest ▸ everyFormInEverySpellingReadsTheTablesThePlannerReads |
| `T158-F2.3-update-target` | F2.3 | caught | nicht nötig | caught | ReadsReportFormsTest ▸ everyFormInEverySpellingReadsTheTablesThePlannerReads |
| `T158-F2.3-unknown-form` | F2.3 | caught | nicht nötig | caught | ReadsReportTest ▸ aFormTheReadingDoesNotKnowIsAFailureAndNeverSilentlyEmpty |
| `T158-F2.3-planner-missing` | F2.3 | caught | nicht nötig | caught | ReadsReportFormsTest ▸ theCheckAgainstThePlannerFailsWhereTheReadingAndThePlanDiffer |
| `T158-F2.3-planner-unplannable` | F2.3 | caught | nicht nötig | caught | ReadsReportFormsTest ▸ theCheckAgainstThePlannerFailsWhereTheReadingAndThePlanDiffer |
| `T158-F2.3-statement-recording` | F2.3 | caught | nicht nötig | caught | HeldStatementsRecordingTest ▸ aPlainStatementIsRecordedForEveryWayToRunIt |
| `T158-F2.3-batch-recording` | F2.3 | caught | nicht nötig | caught | HeldStatementsRecordingTest ▸ aBatchIsRecordedWithEveryStatementItRuns |
| `T158-F2.3-prepared-batch` | F2.3 | caught | nicht nötig | caught | HeldStatementsRecordingTest ▸ aBatchIsRecordedWithEveryStatementItRuns |
| `T158-F3-above-current-takeover` | F3 | caught | nicht nötig | caught | AssistDocumentsApiTest ▸ storedReferencesOfADocumentThatCannotBeReadAreATechnicalError |
| `T158-F3-above-current-fetch` | F3 | caught | nicht nötig | caught | AssistDocumentsApiTest ▸ storedReferencesOfADocumentThatCannotBeReadAreATechnicalError |
| `T158-F4-usage-day-clock` | F4 | caught | nicht nötig | caught | AiApiTest ▸ theUtcDayOfTheStatisticsAndTheLimitsIsTheDayOfTheDatabaseNotOfTheProcess |
| `T158-F4-count-today-clock` | F4 | caught | nicht nötig | caught | AiApiTest ▸ theUtcDayOfTheStatisticsAndTheLimitsIsTheDayOfTheDatabaseNotOfTheProcess |
| `T158-F4-admit-day-clock` | F4 | caught | nicht nötig | caught | AiApiTest ▸ theUtcDayOfTheStatisticsAndTheLimitsIsTheDayOfTheDatabaseNotOfTheProcess |
| `T158-F6-before-rounding-stand-in` | F6 | caught | nicht nötig | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T158-F6-before-truncate-server` | F6 | caught | nicht nötig | caught | AssistApiTest ▸ theAiAdministrationRoutesAnswerEveryRawCaseOfTheSharedCatalog |
| `T158-F6-long-handover` | F6 | caught | nicht nötig | caught | assist-cases.test.mjs ▸ a number token is bound by its text as Jackson binds it: exact integers, doubles by their value, any size for a truth value |
| `T158-F6-long-compare` | F6 | caught | nicht nötig | caught | assist-cases.test.mjs ▸ a version beyond what a double holds is compared exactly at the review start, as the server compares a long |
| `T158-F3-wiki-result-order` | F3 (C/H) | neu | neu | caught | AssistDocumentsApiTest ▸ storedReferencesOfADocumentThatCannotBeReadAreATechnicalError |
| `T158-F3-takeover-order` | F3 (C/H) | neu | neu | caught | AssistDocumentsApiTest ▸ storedReferencesOfADocumentThatCannotBeReadAreATechnicalError |
| `T158-F2.3-from-function` | F2.3 (C/H) | neu | neu | caught | ReadsReportFormsTest ▸ everyFormInEverySpellingReadsTheTablesThePlannerReads |
| `T158-F2.3-large-objects` | F2.3 (C/H) | neu | neu | caught | ReadsReportFormsTest ▸ everyFormInEverySpellingReadsTheTablesThePlannerReads |
| `T158-F2.3-volatile-function` | F2.3 (C/H) | neu | neu | caught | ReadsReportFormsTest ▸ aCallOfAVolatileFunctionOfTheApplicationIsNamedByTheCheckAgainstThePlanner |
| `T158-F2.3-calls-scan` | F2.3 (C/H) | neu | neu | caught | ReadsReportFormsTest ▸ aCallOfAVolatileFunctionOfTheApplicationIsNamedByTheCheckAgainstThePlanner |
| `T158-F2.3-unwrap-allowed` | F2.3 (C/H) | neu | neu | caught | HeldStatementsRecordingTest ▸ theWaysAroundTheRecordingFailWhileRecording |
| `T158-F2.3-result-set-statement` | F2.3 (C/H) | neu | neu | caught | HeldStatementsRecordingTest ▸ everyWayFromAResultSetOrTheMetadataBackToAStatementIsObserved |
| `T158-F2.3-metadata-observed` | F2.3 (C/H) | neu | neu | caught | HeldStatementsRecordingTest ▸ everyWayFromAResultSetOrTheMetadataBackToAStatementIsObserved |
| `T158-F2.3-record-after-call` | F2.3 (C/H) | neu | neu | caught | HeldStatementsRecordingTest ▸ aStatementTheServerRefusesIsRecordedToo |
| `T158-F2.3-builder-observed` | F2.3 (C/H) | neu | neu | caught | HeldStatementsRecordingTest ▸ aConnectionFromAConnectionBuilderIsObserved |
| `T158-F2.3-metadata-result-set-refused` | F2.3 (C/H) | neu | neu | caught | HeldStatementsRecordingTest ▸ whatCannotBeObservedFailsWhileRecording |
| `T158-F2.2-check-empty-tickets` | F2.2 (C/H) | neu | neu | caught | AssistApiTest ▸ aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt |
| `T158-F2.2-check-empty-documents` | F2.2 (C/H) | neu | neu | caught | AssistDocumentsApiTest ▸ aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt |
| `T158-F2.2-check-swapped-tickets` | F2.2 (C/H) | neu | neu | caught | AssistApiTest ▸ aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt |
| `T158-F2.2-check-swapped-documents` | F2.2 (C/H) | neu | neu | caught | AssistDocumentsApiTest ▸ aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt |
| `T158-F6-before-equal-instant-stand-in` | F6 (C/H) | neu | neu | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |

Ergebnis: caught 48 von 48.

### Ältere Einträge der berührten Bereiche (116)

Alle älteren Einträge, deren Test in einer geänderten Klasse (`AiApiTest`, `AssistApiTest`, `AssistDocumentsApiTest`, `ReadsReportTest`, `HeldStatementsLockTest`, `HeldStatementsRecordingTest`) oder in `assist-cases.test.mjs` liegt, im selben Verfahren am selben Commit (nach der Behebung der getrennten Prüfung erneut gelaufen, weil Aufzeichnung, Lesebericht, Matrizen und Katalog sich geändert haben).

| ID | Ergebnis | Test, der als erster rot wird |
| --- | --- | --- |
| `F3-expiry-by-time` | caught | AssistDocumentsApiTest ▸ theTakeOverOfTheRequirementAnswersEveryCaseOfTheSharedCatalog |
| `F3-expiry-wiki` | caught | AssistDocumentsApiTest ▸ theResultRouteOfTheWikiAnswersEveryCaseOfTheSharedCatalog |
| `F4-server-draft-goal` | caught | AssistApiTest ▸ theTicketRoutesAnswerEveryCaseOfTheSharedCatalog |
| `F4-server-ticket-entry` | caught | AssistApiTest ▸ theTicketSourcesAreStrippedLikeJavaForEveryCaseOfTheSharedCatalog |
| `F4-server-ticket-line` | caught | AssistApiTest ▸ theTicketSourcesAreStrippedLikeJavaForEveryCaseOfTheSharedCatalog |
| `F4-stand-in-ticket-line` | caught | assist-cases.test.mjs ▸ the sources of a ticket are stripped like Java for every case of the shared catalog |
| `F6-binding-before-portal` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `F6-binding-fraction` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `F6-binding-method` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `F6-binding-repeated-text` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `F6-binding-required-parameter` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `F6-binding-text-coercion` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `F6-binding-text-null` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `F6-binding-ticket-number` | caught | assist-cases.test.mjs ▸ the ticket routes answer every input class of the shared catalog like the server |
| `F6-binding-trim` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `F6-binding-unicode-digits` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `F6-binding-unmapped-tail` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `F6-binding-uuid-length` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `F6-binding-whitespace` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `F6-server-body-required` | caught | AssistDocumentsApiTest ▸ everyInputClassOfTheDocumentRoutesIsAnsweredAsTheSharedCatalogSays |
| `F6-server-required-revision` | caught | AssistDocumentsApiTest ▸ theOptionRoutesAnswerEveryCaseOfTheSharedCatalog |
| `F6-server-ticket-number-type` | caught | AssistApiTest ▸ everyInputClassOfTheTicketRoutesIsAnsweredAsTheSharedCatalogSays |
| `H1-limit-characters` | caught | AssistDocumentsApiTest ▸ theMergedVersionAnswersEverySizeCaseOfTheSharedCatalog |
| `H1-limit-exactly` | caught | AssistDocumentsApiTest ▸ theMergedVersionAnswersEverySizeCaseOfTheSharedCatalog |
| `H1-merged-valid-but-changed` | caught | AssistDocumentsApiTest ▸ theMergedVersionAnswersEverySizeCaseOfTheSharedCatalog |
| `H1-stand-in-limit-bytes` | caught | assist-cases.test.mjs ▸ the merged version answers every size case of the shared catalog like the server |
| `H2-requirement-split-select` | caught | AssistDocumentsApiTest ▸ everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement |
| `H2-wiki-split-select` | caught | AssistDocumentsApiTest ▸ everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement |
| `T150-F2-snapshot` | caught | AssistApiTest ▸ aChangeAfterAnyReadOfAStartStaysOutsideTheSnapshot |
| `T150-F3-ticket-references` | caught | AssistApiTest ▸ storedReferencesThatCannotBeReadAreATechnicalErrorAndNeverAChangedSource |
| `T150-F4-clock-order` | caught | AssistDocumentsApiTest ▸ theAnswerAtTheExpiryDoesNotDependOnWhenTheCleanUpRuns |
| `T150-F4-grace` | caught | AiApiTest ▸ aUseNeedsAiUseAndStaysWithItsPersonUntilItExpires |
| `T150-F5-admin-strip` | caught | assist-cases.test.mjs ▸ the inputs of the AI administration follow the shared catalog in the stand in |
| `T150-F6-bracket-name` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `T150-F6-csrf-safe` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T150-F6-head` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `T150-F6-hex-minimum` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `T150-F6-media-type` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `T150-F6-options` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `T150-F6-run-route` | caught | assist-cases.test.mjs ▸ the document routes answer every input class of the shared catalog like the server |
| `T150-F6-strict-utf8` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T153-F2-admit-compare` | caught | AssistApiTest ▸ aConfigurationChangeBetweenTheSnapshotAndTheRecordRefusesTheStartAtItsBoundary |
| `T153-F2-join` | caught | AssistApiTest ▸ theSnapshotHelperJoinsASnapshotAndNeverAWeakerTransaction |
| `T153-F2-weaker` | caught | AssistApiTest ▸ theSnapshotHelperJoinsASnapshotAndNeverAWeakerTransaction |
| `T153-F3-requirement-catch` | caught | AssistDocumentsApiTest ▸ storedReferencesOfADocumentThatCannotBeReadAreATechnicalError |
| `T153-F4-cancel` | caught | AiApiTest ▸ anOldOpenExecutionReadsAsInterruptedBeforeAndAfterTheCleanUp |
| `T153-F4-effective-load` | caught | AiApiTest ▸ anOldOpenExecutionReadsAsInterruptedBeforeAndAfterTheCleanUp |
| `T153-F4-end` | caught | AiApiTest ▸ theCleanUpStoresTheEndEveryReadShowsForAnOldOpenExecution |
| `T153-F5-ca-form` | caught | assist-cases.test.mjs ▸ the inputs of the AI administration follow the shared catalog in the stand in |
| `T153-F5-ca-strip` | caught | assist-cases.test.mjs ▸ the inputs of the AI administration follow the shared catalog in the stand in |
| `T153-F6-bool-fraction` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T153-F6-infinite` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T153-F6-required-body` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T153-F6-unmapped` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T155-F2-account-lock` | caught | AssistApiTest ▸ aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt |
| `T155-F2-config-compare` | caught | AssistApiTest ▸ aConfigurationChangeBetweenTheSnapshotAndTheRecordRefusesTheStartAtItsBoundary |
| `T155-F2-group-lock` | caught | AssistApiTest ▸ aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt |
| `T155-F2-reads-late-auth` | caught | ReadsReportTest ▸ aLateTransactionThatReadsOnlyTheAuthenticationTablesFails |
| `T155-F2-reads-second-snapshot` | caught | ReadsReportTest ▸ aSecondSnapshotFails |
| `T155-F2-reads-undeclared` | caught | ReadsReportTest ▸ aTableNobodyDeclaredFailsEvenInsideTheSnapshot |
| `T155-F2-session-lock` | caught | AssistApiTest ▸ aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt |
| `T155-F4-lock-live` | caught | AiApiTest ▸ anOldExecutionWithARunningRequestEndsInterruptedWhateverItsProcessReports |
| `T155-F6-before-day` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T155-F6-before-month` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T155-F6-charset-unknown` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T155-F6-decimal-token` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T155-F6-limit` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T155-F6-required-limits` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T155-F6-server-range` | caught | AssistApiTest ▸ theAiAdministrationRoutesAnswerEveryRawCaseOfTheSharedCatalog |
| `T155-F6-unmapped-member` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T155-F6-year-range` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T155-H1-snapshot-write` | caught | ReadsReportTest ▸ aWriteInsideTheSnapshotFailsButASetLocalAndALockingReadDoNot |
| `T155-H2-draft-refusals` | caught | AssistApiTest ▸ aRemovedContactOrCustomerMakesADraftInvalidAndNeverATechnicalError |
| `T155-H2-isolated-rollback` | caught | AssistDocumentsApiTest ▸ aRequirementThePersonCanNoLongerSeeMakesItsReviewInvalidAndNeverATechnicalError |
| `T155-H3-lock-live-deliver` | caught | AiApiTest ▸ anOldExecutionWithARunningRequestEndsInterruptedWhateverItsProcessReports |
| `T155-H3-lock-live-execute` | caught | AiApiTest ▸ aWaitingExecutionThatBecameOldIsNeverStartedAndEndsInterrupted |
| `T155-H3-lock-live-finish` | caught | AiApiTest ▸ anOldExecutionWithARunningRequestEndsInterruptedWhateverItsProcessReports |
| `T155-H3-shape-requirement` | caught | AssistDocumentsApiTest ▸ storedReferencesOfADocumentThatCannotBeReadAreATechnicalError |
| `T155-H3-shape-ticket` | caught | AssistApiTest ▸ storedReferencesThatCannotBeReadAreATechnicalErrorAndNeverAChangedSource |
| `T155-H3-shape-wiki` | caught | AssistDocumentsApiTest ▸ storedReferencesOfADocumentThatCannotBeReadAreATechnicalError |
| `T155-H3-wiki-pair` | caught | AssistDocumentsApiTest ▸ storedReferencesOfADocumentThatCannotBeReadAreATechnicalError |
| `T155-P1-deactivation-age` | caught | AiApiTest ▸ aDeactivationEndsAnOldOpenExecutionAsInterruptedAndARecentOneAsDeactivated |
| `T155-P2-ai-40001` | caught | AssistDocumentsApiTest ▸ aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt |
| `T155-P2-assist-40001` | caught | AssistApiTest ▸ aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt |
| `T157-C1-entry-check` | caught | AssistApiTest ▸ everyReadOfTheSourcesOfATicketRunsInOneRepeatableReadTransaction |
| `T157-C1-filter-only` | caught | AssistApiTest ▸ everyReadOfTheSourcesOfATicketRunsInOneRepeatableReadTransaction |
| `T157-C2-cancel-late-end` | caught | AiApiTest ▸ noClockOfTheProcessEntersTheTimesOfAnExecution |
| `T157-C2-changed-end` | caught | AiApiTest ▸ noClockOfTheProcessEntersTheTimesOfAnExecution |
| `T157-C2-failure-end` | caught | AiApiTest ▸ noClockOfTheProcessEntersTheTimesOfAnExecution |
| `T157-C2-queued-cancel-end` | caught | AiApiTest ▸ noClockOfTheProcessEntersTheTimesOfAnExecution |
| `T157-C2-refused-clock` | caught | AiApiTest ▸ noClockOfTheProcessEntersTheTimesOfAnExecution |
| `T157-C2-start-clock` | caught | AiApiTest ▸ noClockOfTheProcessEntersTheTimesOfAnExecution |
| `T157-C2-success-end` | caught | AiApiTest ▸ noClockOfTheProcessEntersTheTimesOfAnExecution |
| `T157-C3-cancel-age` | caught | AiApiTest ▸ aSlowClockOfTheProcessDoesNotKeepAnOldExecutionAliveAtTheResultOrTheCancel |
| `T157-C3-lock-live-age` | caught | AiApiTest ▸ aSlowClockOfTheProcessDoesNotKeepAnOldExecutionAliveAtTheResultOrTheCancel |
| `T157-F2-config-vector` | caught | AssistApiTest ▸ aConfigurationChangeBetweenTheSnapshotAndTheRecordRefusesTheStartAtItsBoundary |
| `T157-F2-config-vector-docs` | caught | AssistDocumentsApiTest ▸ aConfigurationChangeDuringTheRecordRefusesADocumentStartAtItsBoundary |
| `T157-F2-config-vector-selection` | caught | AssistApiTest ▸ aConfigurationChangeBetweenTheSnapshotAndTheRecordRefusesTheStartAtItsBoundary |
| `T157-F2-lock-proof` | caught | AssistApiTest ▸ aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt |
| `T157-F2-reads-caller` | caught | ReadsReportTest ▸ aTransactionOfTheRouteThatReadsOnlyAuthenticationTablesBeforeTheSnapshotIsNoAuthentication |
| `T157-F2-takeover-content` | caught | AssistDocumentsApiTest ▸ aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt |
| `T157-F3-null-takeover` | caught | AssistDocumentsApiTest ▸ storedReferencesOfADocumentThatCannotBeReadAreATechnicalError |
| `T157-F3-null-valid` | caught | AssistDocumentsApiTest ▸ storedReferencesOfADocumentThatCannotBeReadAreATechnicalError |
| `T157-F4-age-process-clock` | caught | AiApiTest ▸ theAgeOfAnOpenExecutionFollowsTheClockOfTheDatabaseAndNeverTheClockOfTheProcess |
| `T157-F4-cancel-end` | caught | AiApiTest ▸ cancellingAnOldWaitingExecutionClosesItsRowAsInterrupted |
| `T157-F4-cleanup-fast-clock` | caught | AiApiTest ▸ theAgeOfAnOpenExecutionFollowsTheClockOfTheDatabaseAndNeverTheClockOfTheProcess |
| `T157-F4-deactivation-time` | caught | AiApiTest ▸ aDeactivationJudgesTheAgeOfARunOnlyAfterItHoldsItsRow |
| `T157-F6-cursor-value` | caught | AssistApiTest ▸ theAiAdministrationRoutesAnswerEveryRawCaseOfTheSharedCatalog |
| `T157-F6-cursor-value-stand-in` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T157-F6-double-range` | caught | assist-cases.test.mjs ▸ a number token is bound by its text as Jackson binds it: exact integers, doubles by their value, any size for a truth value |
| `T157-F6-exact-integer` | caught | assist-cases.test.mjs ▸ a number token is bound by its text as Jackson binds it: exact integers, doubles by their value, any size for a truth value |
| `T157-F6-huge-bool` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T157-F6-instant-year-zero` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T157-F6-limit-bound` | caught | AssistApiTest ▸ theAiAdministrationRoutesAnswerEveryRawCaseOfTheSharedCatalog |
| `T157-F6-limit-bound-stand-in` | caught | assist-cases.test.mjs ▸ the status and administration routes of the AI answer every raw case of the shared catalog like the server |
| `T157-H2-model-version` | caught | AiApiTest ▸ everyAdministrationRouteThatChangesTheConfigurationMovesTheVectorAndNoReadDoes |

Ergebnis: caught 116 von 116.

## Läufe

Gelaufen sind jeweils als Ganzes, ohne Auswahl einzelner Fälle, gegen PostgreSQL 16:

- Backend, erster Stand (Commit 191443c): `AiApiTest` 44, `AssistApiTest` 26, `AssistDocumentsApiTest` 34, `ReadsReportTest` 15, `StoredReferencesTest` 8, `PortAnswersAtTheCheckTest` 3, `AiRecordsPageTest` 1. Der erste Lauf aller Klassen zeigte die Testabhängigkeit S5 in `AiApiTest` (20 Fehlschläge, ausgelöst durch meinen Test des Tageswechsels); nach der Behebung ist `AiApiTest` als Ganzes erneut gelaufen und grün.
- Backend, nach der getrennten Prüfung (Commit f847980 und davor, Testcode dieser Runde): `AiApiTest` 44, `AssistApiTest` 26, `AssistDocumentsApiTest` 34, `HeldStatementsRecordingTest` 9, `HeldStatementsLockTest` 2, `ReadsReportFormsTest` 3, `ReadsReportTest` 15, alle grün; `StoredReferencesTest`, `PortAnswersAtTheCheckTest` und `AiRecordsPageTest` sind unverändert gegenüber dem ersten Stand und wurden in dieser Runde nicht erneut gestartet. Im Hauptcode ändert sich nichts.
- Frontend: `npm run verify` (Prüfung, Bau, erzeugte Typen nach der Vertragsänderung nachgeführt) und die Browserdatei `assist-cases` (14 Tests, alle grün, mit den neuen Fällen −1, −500 und −501 Nanosekunden); die Browserdateien `ai`, `ai-assist` und `ai-documents` sind seit dem ersten Stand (125 Tests, grün) unverändert.
- Gegenproben: alle `T158-*` Einträge (48 Einträge, alle gefangen) und die älteren Einträge der berührten Bereiche (116 Einträge, alle gefangen), jeweils in sauberen Worktrees des Commits f847980 (Abschnitt „Gegenproben“).
- Repository: `validate_repository.py`, `task_board.py --check`, `tools/mutations/run.py --check` (215 Einträge), `python3 -m unittest discover -s tests`, `git diff --check origin/main...HEAD`.

Nicht gelaufen: die Vollsuiten des Backends und der Browsertests (CI und Codex Prüfung), der Lauf gegen echte Anbieter (TASK-128).

## Rot auf main

| Test | Befund | Auf main |
| --- | --- | --- |
| `ReadsReportFormsTest.everyFormInEverySpellingReadsTheTablesThePlannerReads` | F2.3 | rot gegen den alten Leser: 274 Abweichungen (quotierte Namen, Kommaliste nach `JOIN … ON`, CTE Namen, `SELECT INTO` hinter `WITH`, `UPDATE` auf quotierten Namen und andere) |
| `HeldStatementsRecordingTest` (fünf Tests) | F2.3 | vier von fünf rot auf main (`Statement` Ausführungen, Batch, `CallableStatement`, Umgehungen); der fünfte (nichts wird außerhalb der Aufzeichnung aufgezeichnet) war dort schon grün und bleibt es |
| `assist-cases.test.mjs` (Rohfälle `runs_before_row_plus_1ns`, `_plus_499ns`) | F6 | rot (Zeile eingeschlossen, wo der Server sie ausschließt: der alte Testersatz verglich den ungerundeten Zeitpunkt, die Zeile lag damit strikt davor und blieb in der Seite; der Server rundet auf dieselbe Mikrosekunde und schließt sie bei gleicher Kennung aus; Berichtigung nach H2 der Codex Prüfung) |
| `assist-cases.test.mjs` (Binder: Wert großer `long`, Version des Starts) | F6 | rot (9007199254740992 und 9007199254740993 fallen zusammen) |
| `HeldStatementsLockTest.onlyTheLabelledBackendOfTheActionCountsAsWaiting` | F2.2 | auf main nicht vorhanden (die Bezeichnung des Backends der Aktion gab es nicht); Gegenproben `T158-F2.2-pid-binding`, `T158-F2.2-chain` |
| `ReadsReportFormsTest` (zwei von drei) und `HeldStatementsRecordingTest` (vier von neun), auf 191443c gelaufen | F2.3 (C2, C3 der getrennten Prüfung) | rot: 48 Abweichungen des Lesers (Funktionen mit Nebenwirkung als `FROM` Eintrag und große Objekte), die volatile Funktion nicht gemeldet, vier Umwege der Aufzeichnung (Builder, verweigerte Anweisung, `getStatement`, `unwrap` der Metadaten) |
| Konfigurationsmatrix der Dokumente, Verwaltungstest, Test des späten Inhalts, Tageswechsel, Fälle über der aktuellen Revision | F2.1, F2.2, F3, F4 | auf main grün, weil der Hauptcode richtig war und nur der Nachweis fehlte; die Gegenproben `T158-F2.1-*`, `T158-F2.2-*-content`, `T158-F3-*`, `T158-F4-*` belegen, dass die Tests den Unterschied sehen |

## Getrennte Prüfung

Die getrennte Claude Prüfung (`docs/REVIEW_TASK-158_CLAUDE.md`, Stand 191443c, Nachweise außerhalb des Repositorys gegen PostgreSQL 16) empfahl nachbessern: vier Befunde (C1 bis C4) und sechs Hinweise (H1 bis H6). Behoben im Commit f847980 und in den folgenden, jeweils zuerst als Test und mit ausgeführter Gegenprobe (die 17 neuen `T158-*` Einträge, Abschnitt „Gegenproben“):

| Punkt | Inhalt | Behebung | Beleg |
| --- | --- | --- | --- |
| C1, F3 | Die Ergebnisroute des Wikis weicht bei vorgezogener Entwertung genauso vom Laufabruf ab wie die Übernahme; „einzige Ausnahme“ in Vertrag, README, SELF und Regel 5 stimmte nicht; die kombinierten Fälle waren nur für zwei Brüche an der Anforderung belegt | Vertrag (Übernahme und Wiki Ergebnis), README, Regel 5 und der F3 Abschnitt nennen beide Routen und die Formulierung „an Übernahme und Wiki Ergebnis immer 500, am Laufabruf 500, sobald die Prüfung der Quellen erreicht wird“; `storedReferencesOfADocumentThatCannotBeReadAreATechnicalError` läuft die ganze Liste der Brüche aller drei Läufe zusätzlich mit geänderter Konfiguration und mit verlorenem `ai.use` (je Bruch Laufabruf 200 mit Grund, zweite Route 500, nur die wohlgeformte Revision 999 an der Übernahme 412, danach wieder gültig) | Test, Hilfsmethode `brokenAfterEarlierInvalidation`; `T158-F3-wiki-result-order`, `T158-F3-takeover-order` |
| C2, F2.3 | Eine schreibende Funktion als Eintrag der `FROM` Liste (`select * from nextval('s')`) erkannte der Leser nicht als Schreiben, der Plan zeigt keinen `ModifyTable` | `ReadsSql` sammelt jeden Namen vor einer Klammer und zählt jede Funktion mit Nebenwirkung als Schreiben (auch die Funktionen der großen Objekte); `ReadsReport.againstThePlanner` meldet zusätzlich jede aufgerufene volatile Funktion der Anwendung | `ReadsReportFormsTest` (neue Schreibformen, `aCallOfAVolatileFunctionOfTheApplicationIsNamedByTheCheckAgainstThePlanner`); `T158-F2.3-from-function`, `-large-objects`, `-volatile-function`, `-calls-scan` |
| C3, F2.3 | Drei Umwege über echte JDBC Objekte (Metadaten und ihre Ergebnismengen, Ergebnismenge mit `getStatement`, Verbindung aus dem Connection Builder) und fehlgeschlagene Ausführungen wurden nicht aufgezeichnet | `HeldStatements` gibt jedes Objekt der umhüllten Datenquelle beobachtet oder verweigert aus und zeichnet vor dem echten Aufruf auf | `HeldStatementsRecordingTest` (neun Tests); `T158-F2.3-unwrap-allowed`, `-result-set-statement`, `-metadata-observed`, `-record-after-call`, `-builder-observed`, `-metadata-result-set-refused` |
| C4, F2.2 | Der späte Inhalt der Laufabrufe der übrigen fünf Pfade war nur mit der ungestörten Antwort desselben Codes verglichen | `knownContent` gilt für alle sieben späten Pfade, auch Ticketklasse (Zusammenfassung, Mail, Portalentwurf) und die beiden Laufabrufe der Dokumente | beide Matrizen; `T158-F2.2-check-empty-tickets`, `-check-empty-documents`, `-check-swapped-tickets`, `-check-swapped-documents` |
| H1 | Der Formenkatalog enthielt die korrekt gelesenen Formen der Probe nicht, die laut falsch gelesenen waren nicht als Grenze benannt | weitere Formen im Katalog, die Grenzen im README (`UnknownForm` für `substring((select …) from 2)` und `order by x using <`, sichtbar falsch gelesen: `CYCLE … USING path`, `U&"t1"`) | `ReadsReportFormsTest`, README |
| H2 | Kein roter Lauf für F2.3 in der Übergabe | Der Abschnitt „Rot auf main“ nennt F2.3 mit den gemessenen Zahlen (274 Abweichungen des alten Lesers, vier von fünf Aufzeichnungstests rot) und die Gegenproben der Klasse mit ihren Ergebnissen; für C2 und C3 läuft die Datei der neuen Tests gegen den geprüften Stand 191443c (Worktree, nur die beiden Testdateien kopiert): `ReadsReportFormsTest` zwei von drei rot (48 Abweichungen: die Schreibformen als `FROM` Eintrag und die großen Objekte als „kein Schreiben“ gelesen, die volatile Funktion der Anwendung nicht gemeldet), `HeldStatementsRecordingTest` vier von neun rot (Verbindung aus dem Builder, verweigerte Anweisung nicht aufgezeichnet, `getStatement` der Ergebnismenge nennt das echte Statement, `unwrap` der Metadaten erlaubt) | dieser Bericht, TODO Übergabe |
| H3 | „Nächste Revision, kein neuer Entwurf“ wurde nicht geprüft | der Test vergleicht Nummer (gleich) und Revision (um eins höher) des Entwurfs | `everyAdministrationRouteThatChangesTheConfigurationMovesTheVectorAndNoReadDoes` |
| H4 | Zeilenzahl der Konfigurationsmatrix nur als „keine Ausführung außer Verweigerungen“ | Gesamtzahl der Zeilen des Objekts vor und nach dem Aufruf: genau eine zusätzliche Zeile | beide Konfigurationstests |
| H5 | Der Sperrtest setzte die Bezeichnung für die Sitzung, die Matrizen für die Transaktion | zusätzlicher Test mit `HeldStatements.labelled` selbst: das Backend der Aktion erscheint während des Wartens unter der Bezeichnung und sie endet mit der Transaktion | `HeldStatementsLockTest.theLabelOfTheWrapperNamesTheBackendOfTheActionForTheWholeTransaction` |
| H6 | `before` nur in Richtung +0 bis +1000 Nanosekunden | Fälle −1, −500 und −501 Nanosekunden (Platzhalter `{newestMinusNns}`, Kennung am Höchstwert); Server und Testersatz laufen sie | Katalog, `AssistCatalog`, `assist-cases.test.mjs`; `T158-F6-before-equal-instant-stand-in` |

## Grenzen

- Die Konfigurationsgrenze setzt voraus, dass jede Änderung einen der gelesenen Zähler erhöht oder (beim Verwerfen eines Entwurfs) den Zustand der Zeile ändert. Wer Tabellen von Hand ändert, ohne einen Zähler oder den Zustand zu ändern, wird von diesem Vergleich nicht gesehen, wohl aber von der Prüfung vor dem Senden.
- Eine Änderung, die ein anderer Prozess nach der letzten Prüfung des Ausführers bestätigt, kann den Aufruf nach der alten Konfiguration noch abgehen lassen; das Ergebnis wird beim Speichern verworfen (Vertrag, README).
- Der Lesebericht prüft Text und Plan der Statements, nicht den Inhalt einer Datenbankfunktion; eine Sicht, deren Tabelle der Text nicht nennt, meldet er als Fehler (S4).
- Der Testersatz bildet Jackson für Zahlen auf oberster Ebene des Körpers nach; verschachtelte Zahlen kommen in diesen Körpern nicht vor.
- Ein Teil der Gegenproben ändert eine Stelle, die ein anderer Schutz ebenfalls abdeckt (gleichwertige Mutanten): sie sind in der Ergebnisliste als gefangen geführt, wenn der genannte Test als erster rot wird; gleichwertige Streichungen sind in den Einträgen vermieden (siehe die Auflösung von `T153-F6-infinite` in der vorigen Gegenprüfung).
