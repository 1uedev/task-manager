# Eigene Gegenprüfung von TASK-157 vor dem Ergebnis PR

Gegenprüfung gegen den fertigen Stand des Branches `claude/project-thread-1shuz2`, im Stil der Codex Berichte, gegen [REVIEW_TASK-155_PR-393.md](REVIEW_TASK-155_PR-393.md): Befunde F2, F3, F4 und F6, Hinweise H2 und H3. F1 und F5 waren in dem Bericht erledigt, H1 von TASK-153 bleibt bei TASK-151.

Vorgehen nach Holgers Vorgabe vom 8. Dezember 2026 (es soll diesmal halten):

1. Jeder Befund wurde zuerst als automatisierter Test geschrieben und gegen den Stand von main rot gesehen (Abschnitt „Rot auf main“); wo main nur deshalb grün war, weil der Test fehlte, belegt eine ausgeführte Gegenprobe den Unterschied.
2. Je Befund ist die ganze Klasse aufgezählt, mit einem Beleg je Variante.
3. Die Gegenproben der berührten Bereiche (`tools/mutations`) sind wirklich gelaufen, in einem sauberen Worktree des Commits (Abschnitt „Gegenproben“).
4. Die ganzen Klassen der berührten Bereiche und die Browserdateien sind einmal als Ganzes gelaufen (Abschnitt „Läufe“).
5. Danach prüft ein getrennter Claude Faden den Stand gegen den Codex Bericht (Abschnitt „Getrennte Prüfung“).

## Ergebnis

Alle Befunde und Hinweise sind behoben. Zwei Dinge sind keine Befunde des Berichts, sondern Funde dieser Gegenprüfung, deshalb stehen sie vorn:

- **S1, eine Annahme des Berichts, die so nicht trägt (F3):** Der Bericht verlangt den technischen Fehler für ein `null` bei `version` einer aktuellen Prüfung „an beiden Routen“. An der Übernahme war der Zweig dafür zunächst nicht erreichbar, weil die Prüfung des Vorschlags (`stillValid`) im selben Schnappschuss davor läuft. Erreichbar ist er nur, wenn vorher schon ein anderer Grund den Vorschlag ungültig gemacht hat, der vor dem Wächter entschieden wird (Konfiguration geändert, nach der getrennten Prüfung H1 auch verlorenes `ai.use`): Dann beantwortet der Abruf den Grund und die Übernahme den technischen Fehler. Der Zweig ist dafür gedacht und mit eigenem Test für beide Gründe belegt (siehe F3). Eine gespeicherte Revision über der aktuellen bleibt dagegen `ai.source_changed` am Abruf und 412 an der Übernahme: Das ist als benannte Grenze stehen geblieben (die Klasse „kaputte Bezüge sind technisch“ gilt dort nicht).
- **S2, die Vektor-Lösung hat eine Voraussetzung (F2):** Die letzte Lesung der Konfiguration ist eine einzige Abfrage über Versionen und Zähler. Sie beweist „nichts geändert“ nur, wenn jede Änderung einen dieser Zähler erhöht. Das gilt für alle Wege des Moduls (Zuordnung, Modell, Zugang erhöhen `version`, die Auswahl der Skills zählt `selection`, jede Fassung hat `revision` und `state`); es ist im README genannt, und der Test ändert die Konfiguration auf alle fünf Arten.

## F2: Konfigurationsgrenze, Entzugsmatrix, Lesebericht

### Konfiguration

Der Eintrag eines Starts liest die Konfiguration jetzt in zwei Schritten: die bisherigen Einzellesungen (Stempel des Plans) und danach als letzte Lesung eine einzige Abfrage (`AiStore.configurationVector`), die Versionen und Zähler von Zuordnung, Modell, Zugang, Skill und Auswahl in einem Befehl, also aus einem Datenstand, liest und mit dem gleichen Wert aus dem Plan vergleicht. Eine Änderung bis zu dieser Abfrage ergibt 409 `ai.configuration_changed` an jeder Stelle des Vergleichs; eine danach bestätigte lässt den Start durch (202) und endet vor dem Senden als `failed`. Die Grenze zwischen 409 und 202 ist genau diese Abfrage; Vertrag und README sagen das.

| Weg | Test | Haltepunkte |
| --- | --- | --- |
| Zusammenfassung, Mailentwurf, Portalentwurf | `AssistApiTest.aConfigurationChangeBetweenTheSnapshotAndTheRecordRefusesTheStartAtItsBoundary` | nach jeder der fünf Einzellesungen und nach der einen Abfrage, mal fünf Arten der Änderung (Zuordnung aus und an, ausgeschaltet, Modell, Zugang, Skill), 90 Fälle |
| Anforderungsprüfung, Wiki Überarbeitung | `AssistDocumentsApiTest.aConfigurationChangeDuringTheRecordRefusesADocumentStartAtItsBoundary` | dieselben Stellen und Arten an beiden Dokumentstarts |

Rot auf main: der Ticket Test (202 nach der Lesung der Zuordnung statt 409). Der Dokumenttest war auf main nicht rot, weil er dort nicht stand; die Gegenproben `T157-F2-config-vector` und `T157-F2-config-vector-docs` (Entfernen des Vergleichs der Abfrage) belegen, dass er den Unterschied sieht.

### Entzugsmatrix

| Lücke des Berichts | Behebung | Beleg |
| --- | --- | --- |
| Wartenachweis nur über 700 ms | `HeldStatements.waitsForALockOrFinishes` liest den Sperrgraphen (`pg_blocking_pids`) und meldet „wartet“ oder „fertig“, nie nach einer Zeit | Gegenprobe `T157-F2-lock-proof`: meldet die Funktion nie ein Warten, fallen die späten Fälle |
| Zeilenzahl bei verweigerten Dokumentstarts | `AssistDocumentsApiTest.aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt` zählt die Ausführungen des Objekts vor und nach jedem Aufruf: früh und mitten keine neue, spät eine, alle anderen Wege nie | derselbe Test, 54 Fälle |
| Inhalt der späten Übernahme und des späten Ergebnisses | der späte Durchgang liefert den Inhalt seines einen Standes (`content` und `field` der Übernahme, `revised` des Ergebnisses) | Gegenprobe `T157-F2-takeover-content` |
| Wortlaut der frühen Phase | Die Beschreibung nennt den Halt als Lesung der Rechterevision in der Authentifizierung der Anfrage, nicht in der Entscheidung | Text im Test; die Authentifizierung ist jetzt nach Aufrufer belegt (nächster Abschnitt) |

### Lesebericht

`ReadsReport` liest SQL jetzt als Text ohne Kommentare und Zeichenketten und findet: jede Tabelle hinter `FROM` samt Kommaliste, Aliassen, `ONLY`, `LATERAL`, Schemanamen, jede nach `JOIN`, Tabellen von Unterabfragen auf jeder Ebene, und nimmt Funktionsaufrufe und Namen aus `WITH` aus. Ein Schreibzugriff wird an jeder Stelle des Statements erkannt (`INSERT INTO`, `DELETE FROM`, `UPDATE x SET`, `MERGE`, `TRUNCATE`, `CALL`, `COPY`, Schemabefehle, `SELECT INTO`, `nextval`, `setval`, `pg_notify`), auch in einer schreibenden CTE; `FOR UPDATE` ist keiner. Die Authentifizierung ist nicht mehr nur an Tabellen und Anzahl erkannt: `HeldStatements.Read` trägt den Aufrufer (`authentication` oder `route`, aus dem Stapel), und eine Transaktion vor dem Schnappschuss zählt nur dann als Authentifizierung, wenn sie vom Filter selbst oder vom Eintrag der Rechterevision im Controller (`RequestPermissionContexts`) stammt. Die erste Fassung dieser Zuordnung unterschied in echten Läufen nichts (der Filter ruft die Kette selbst auf, jede Abfrage lief „unter“ ihm); das fand die getrennte Prüfung (C1), die jetzige Fassung ist am echten Lauf bewiesen.

| Form | Test |
| --- | --- |
| Tabellen in jeder Form (16 Formen, auch Kommentare und Zeichenketten) | `ReadsReportTest.theTablesOfAStatementAreFoundInEveryFormThatReadsOne` |
| nicht deklarierte Tabelle in Kommaliste, Join, Unterabfrage, `WITH` | `ReadsReportTest.aTableInACommaListAJoinOrASubqueryIsReportedAsUndeclared` |
| Schreibzugriff in CTE, Unterabfrage, `MERGE`, `SELECT INTO`, Funktion; kein Schreiben bei `FOR UPDATE`, Text in Zeichenketten | `ReadsReportTest.aWriteIsFoundInACteASubqueryAndEveryOtherPlace` |
| Transaktion der Route, die vor dem Schnappschuss nur Anmeldetabellen liest | `ReadsReportTest.aTransactionOfTheRouteThatReadsOnlyAuthenticationTablesBeforeTheSnapshotIsNoAuthentication` |

Die echten Läufe (`everyReadOfTheSourcesOfATicketRunsInOneRepeatableReadTransaction`, `everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement`) bleiben grün; der Ticket Lauf verlangt jetzt selbst, dass die Authentifizierung aufgezeichnet ist und jede Lesung des Schnappschusses zur Route gehört. Verbleibende Reichweite, benannt: Der Bericht prüft Text und Stapel der Statements, die der Treiber sieht, nicht das, was eine Funktion in der Datenbank selbst schreibt (ein Aufruf einer eigenen SQL Funktion, die schreibt, bliebe unerkannt; es gibt keine im Pfad).

## F3: `null` bei `version`

`RequirementAssist.stillValid` und die Übernahme behandeln einen expliziten `null` bei `version` gleich: gültig nur für eine Revision, die älter als die aktuelle ist; bei der aktuellen ist er ein kaputter Eintrag (technischer Fehler 500, nie ein Wechsel der Quelle). Die Nullmatrix ist vollständig: je Schlüssel eine Variante mit `null`.

| Anwendungsfall | `null` je Schlüssel | Wege |
| --- | --- | --- |
| Ticket (Zusammenfassung, Mail, Portal) | `purpose`, `number`, `language`, `digest` | Laufabruf (`storedReferencesThatCannotBeReadAreATechnicalErrorAndNeverAChangedSource`) |
| Anforderung | `purpose`, `revision`, `version` (aktuell), `language`, `digest` | Laufabruf und Übernahme (`storedReferencesOfADocumentThatCannotBeReadAreATechnicalError`: jetzt an der Übernahme für jede Zerstörung außer einer nicht vorhandenen Revision, die dort 412 ist) |
| Wiki | `purpose`, `language`, `fingerprint`, `placeholders`, `section` und `heading` einzeln | Laufabruf und Ergebnisroute |

Rot auf main: der `version: null` Fall (200 statt 500). Der Zweig an der Übernahme ist erst erreichbar, wenn zuvor die Konfiguration wechselte; dafür der Fall am Ende desselben Tests (erst Konfigurationswechsel, dann `null`: der Abruf nennt den Grund, die Übernahme 500). Gegenproben `T157-F3-null-valid` und `T157-F3-null-takeover`.

## F4: Altersregel, Zeit, Abbruch, Statistik

| Teil | Behebung | Beleg |
| --- | --- | --- |
| Antwort für alte Läufe hängt von der Uhr des Bereinigungsprozesses ab | Das Alter wird an der Uhr der Datenbank (`clock_timestamp()`) gemessen: `AiStore.databaseNow()` für jede Lesung und jeden Schreibweg, `failStale` und `failOpenOf` rechnen im Befehl | `AiApiTest.theAgeOfAnOpenExecutionFollowsTheClockOfTheDatabaseAndNeverTheClockOfTheProcess` (Uhr des Prozesses zehn Minuten vor und zurück); Gegenproben `T157-F4-age-process-clock`, `T157-F4-cleanup-fast-clock` |
| `failOpenOf` liest die Zeit vor der Sperre | die Zeit steht im schreibenden Befehl, nach dem Sperren der Zeilen | `AiApiTest.aDeactivationJudgesTheAgeOfARunOnlyAfterItHoldsItsRow` (die Sperre hält eine andere Transaktion, das Warten wird am Sperrzustand gesehen, der Lauf wird alt, während die Deaktivierung wartet); Gegenprobe `T157-F4-deactivation-time`; dazu `aDeactivationJudgesTheAgeByTheClockOfTheDatabase` |
| Abbruch eines alten wartenden Laufs schreibt kein Ende | `RunService.cancel` schließt die Zeile mit `ai.interrupted` und Start plus Dauer, wenn sie noch offen gespeichert ist | `AiApiTest.cancellingAnOldWaitingExecutionClosesItsRowAsInterrupted`; Gegenprobe `T157-F4-cancel-end`; ein Lesen schreibt nichts (derselbe Test und `anOldOpenExecutionReadsAsInterruptedBeforeAndAfterTheCleanUp`) |
| Aussage zur Statistik | README: sie zählt gespeicherte Zeilen; der Wechsel offen zu `failed` ändert keine Zahl | `anOldOpenExecutionReadsAsInterruptedBeforeAndAfterTheCleanUp` vergleicht die Statistik vor und nach Abbruch und Aufräumen |

Alle Schreiber von `ai_run` sind wieder aufgezählt (Start, Übergang zu `running`, Ergebnis, Fehler, Abbruch, Aufräumen, Deaktivierung): jeder, der die Zeit braucht, nimmt die der Datenbank. Nach der getrennten Prüfung (C2) gibt es dafür keine Grenze mehr: auch `started_at` und `finished_at` jeder Ausführung (Start, abgelehnter Start, Ergebnis, Fehler, Abbruch, Ergebnis nach Abbruch oder Konfigurationswechsel) und der Tagesbeginn kommen aus der Uhr der Datenbank. Nur die Ablaufzeit eines Vorschlags bleibt bei der Uhr des Prozesses, mit eigener Regel und 60 Sekunden Nachfrist.

## F6: Cursor, Grenzen, Zeichensätze, Zahlen

| Teil | Behebung | Beleg |
| --- | --- | --- |
| `before` mit Jahr null und Minus | der Testersatz liest `-0000` und `-00000` nicht (wie `Instant.parse` in strengem Modus, am JDK geprüft) | Rohfälle `runs_before_negative_zero_year*`; Gegenprobe `T157-F6-instant-year-zero` |
| Endpunkte des Bereichs | Fälle für `0000`, `-4712`, `-4713`, `+294276-12-31T23:59:59Z`, `.999999Z` und `+294277`; README nennt die Endpunkte | Rohfälle `runs_before_*` an Server und Testersatz |
| Untergrenze, Obergrenze, Wert von `next` | Fälle `runs_limit_negative`, `_int_min`, `_200`, `_201`, `_1000`, `_int_max`, `runs_default_page` und das Feld `nextIsLast` (die Folgeseite ist Startzeit und Kennung der letzten Zeile); beide Seiten legen 205 Läufe an | `theAiAdministrationRoutesAnswerEveryRawCaseOfTheSharedCatalog`, `assist-cases.test.mjs`; Gegenproben `T157-F6-cursor-value*`, `T157-F6-limit-bound*` |
| README: 412 nur bei gültigen Bytes | 400 für nicht passende Bytes, 415 für unbekannten Zeichensatz | Text |
| 310 Neunen | der Testersatz liest den Quelltext der Zahl: ganze Zahl beliebiger Größe, für einen Wahrheitswert nicht null gleich wahr | Fälle `provider_put_enabled_310_nines`, `_minus_`; Gegenprobe `T157-F6-huge-bool` |
| `2147483647.9` | ein Wert mit Bruch wird als double gegen die Grenzen geprüft, vor dem Abschneiden | Fälle `limits_put_int_max_fraction` und fünf weitere; Gegenprobe `T157-F6-double-range` |
| zusätzlich gefunden: Ganzzahlen jenseits von 2^53 verloren Stellen | exakte Prüfung über den Quelltext | `a number token is bound by its text …` (Long Grenzen exakt); Gegenprobe `T157-F6-exact-integer` |
| zusätzlich gefunden: eine Zahl für ein Textfeld | der Quelltext der Zahl | derselbe Test |

Die Fälle sind zuerst am echten Server gelaufen: Er bestätigte meine Annahmen über Jackson (die Fälle waren am Server grün), der Testersatz wich ab und wurde angeglichen.

## H2: Schichtbezeichnung und Läufe

`T155-P2-ai-40001` nennt jetzt den Abruf eines Laufs (die Prüfung des Vorschlags über diese Route) und verweist für Start, Übernahme und Wiki Ergebnis auf `T155-P2-assist-40001`. Die Läufe zu Fällen, die auf main grün waren, stehen im nächsten Abschnitt.

## H3: 503 Codes im README

Beide Absätze nennen jetzt `assist.busy` für jeden Start, die Übernahme der Anforderungsprüfung und das Ergebnis der Wiki Überarbeitung und `ai.db_busy` nur für den Abruf eines Laufs (und damit die Prüfung des Vorschlags über diese Route). Die Dokumentmatrix pinnt diese Zuordnung.

## Gegenproben

Alle Gegenproben laufen mit `tools/mutations/run.py` in einem sauberen Worktree des Commits (ein Eintrag ersetzt eine Stelle des Quelltexts genau einmal, die genannten Tests müssen danach rot sein). Zwei Läufe:

- **Neue Einträge `T157-*`:** 22 Einträge, 21 im ersten Lauf gefangen, einer überlebte (`T157-F3-null-takeover`: die Prüfung des Vorschlags wirft vor dem Zweig der Übernahme). Daraufhin kam der Fall mit vorherigem Konfigurationswechsel in den Test (S1 oben); im zweiten Lauf ist der Eintrag gefangen.
- **Nachgeführte Einträge `T155-*`, `T153-F2/F4/F6`, `F6-*` und `T157-F3`:** 68 Einträge. 65 gefangen, drei überlebten und wurden behoben, bevor das Ergebnis weitergeht: `T153-F4-end` (der Test schloss die Zeile vorher über den Abbruch, das Ende des Aufräumens war ungeprüft; neuer Test `theCleanUpStoresTheEndEveryReadShowsForAnOldOpenExecution`), `T153-F6-infinite` (die Streichung war gleichwertig, weil die Bereichsprüfung dieselbe Antwort gibt; die Probe wirft jetzt wie der frühere Fehler des Testersatzes) und `T155-F2-reads-late-auth` (der Test benutzte den Aufrufer „route“ und wurde schon dadurch abgelehnt; jetzt prüfen zwei Fälle Lage und Aufrufer einzeln). Alle drei sind danach in einem frischen Worktree gefangen.

- **Einträge zur getrennten Prüfung (`T157-C1` bis `T157-H3`, `T157-F2-reads-caller` nachgeführt):** 14 Einträge. 13 im ersten Lauf gefangen, einer überlebte (`T157-C2-cancel-late-end`: mein Test unterbrach den Arbeiter durch den Abbruch, sodass das Ergebnis nie ankam; jetzt setzt er nur die Marke in der Datenbank). Danach gefangen.

`python3 tools/mutations/run.py --check` bestätigt 170 Einträge mit vorhandenen Tests.

## Läufe

Gelaufen sind jeweils als Ganzes, ohne Auswahl einzelner Fälle, gegen PostgreSQL 16:

- Backend: `AiApiTest` 43, `AssistDocumentsApiTest` 34, `AssistApiTest` 26, `ReadsReportTest` 12, `HeldStatementsLockTest` 1, `StoredReferencesTest` 8, `PortAnswersAtTheCheckTest` 3 Tests, alle grün.
- Frontend: `npm run verify` (Prüfung, Bau), Browserdateien `assist-cases`, `ai`, `ai-assist`, `ai-documents` mit 124 Tests, alle grün.
- Repository: `validate_repository.py`, `task_board.py --check`, `python3 -m unittest discover -s tests` (172 Tests), `git diff --check origin/main...HEAD`.

Nicht gelaufen: die Vollsuiten des Backends und der Browsertests (CI und Codex Prüfung), der Lauf gegen echte Anbieter (TASK-128).

## Rot auf main

| Test | Befund | Auf main |
| --- | --- | --- |
| `AssistApiTest.aConfigurationChangeBetweenTheSnapshotAndTheRecordRefusesTheStartAtItsBoundary` | F2 Konfiguration | rot (202 statt 409 nach der Lesung der Zuordnung) |
| `AssistDocumentsApiTest.aConfigurationChangeDuringTheRecordRefusesADocumentStartAtItsBoundary` | F2 Konfiguration, Dokumentstarts | auf main nicht vorhanden; Gegenprobe `T157-F2-config-vector-docs` |
| `AssistDocumentsApiTest.storedReferencesOfADocumentThatCannotBeReadAreATechnicalError` | F3 | rot (200 statt 500 bei `version: null`) |
| `AiApiTest.aDeactivationJudgesTheAgeOfARunOnlyAfterItHoldsItsRow` | F4 | rot (`ai.account_deactivated` statt `ai.interrupted`) |
| `AiApiTest.aDeactivationJudgesTheAgeByTheClockOfTheDatabase` | F4 | rot (`ai.interrupted` statt `ai.account_deactivated`) |
| `AiApiTest.cancellingAnOldWaitingExecutionClosesItsRowAsInterrupted` | F4 | rot (Zeile bleibt `queued`) |
| `AiApiTest.theAgeOfAnOpenExecutionFollowsTheClockOfTheDatabaseAndNeverTheClockOfTheProcess` | F4 | auf main nicht vorhanden; Gegenproben `T157-F4-age-process-clock`, `T157-F4-cleanup-fast-clock` |
| `assist-cases.test.mjs`, Rohfälle `runs_before_negative_zero_year*` | F6 | rot (200 statt 400) |
| `ReadsReportTest` (vier neue Tests) | F2 Lesebericht | auf main nicht vorhanden; Gegenproben `T157-F2-reads-*` |

## Getrennte Prüfung

Die getrennte Claude Prüfung (Stand 014ea5b, docs/REVIEW_TASK-157_CLAUDE.md) empfahl nachbessern. Jeder Punkt ist nach demselben Verfahren (Test zuerst, Gegenprobe) behoben:

| Punkt | Behebung | Beleg |
| --- | --- | --- |
| C1 Aufrufer im Lesebericht unterschied nichts | `HeldStatements.callerOf`: Authentifizierung ist der Filter selbst (ohne Dispatcher auf dem Stapel) oder der Eintrag der Rechterevision im Controller; der echte Lauf deckte dabei auf, dass dieser Eintrag eine eigene Transaktion vor dem Schnappschuss ist | `ReadsReportTest.theCallerIsTheFilterOnlyWhereTheDispatcherIsNotBelowIt`, im echten Lauf `AssistApiTest.everyReadOfTheSourcesOfATicketRunsInOneRepeatableReadTransaction` (rot, solange die Zuordnung nur den Filter ansah); Gegenproben `T157-C1-*` |
| C2 Startzeit von der Prozessuhr | alle Zeiten von `ai_run` und der Tagesbeginn aus `store.databaseNow()`; Vertrag und README ohne die frühere Einschränkung | `AiApiTest.noClockOfTheProcessEntersTheTimesOfAnExecution` (Uhr zehn Minuten vor und zurück: Erfolg, Fehler, wartender Abbruch, Abbruch nach Ergebnis, Konfigurationswechsel, abgelehnter Start); auf dem alten Stand rot (`ai.interrupted` sofort); Gegenproben `T157-C2-*` (acht Einträge, je Schreibstelle) |
| C3 `lockLive` und Abbruch ohne Test mit verstellter Uhr | zwei Fälle mit der Prozessuhr zehn Minuten nach | `AiApiTest.aSlowClockOfTheProcessDoesNotKeepAnOldExecutionAliveAtTheResultOrTheCancel`; Gegenproben `T157-C3-*` |
| H1 Nullzweig der Übernahme auch nach verlorenem `ai.use` | zweite Variante im Test, Aussage S1 erweitert, Revision über der aktuellen als Grenze benannt | `AssistDocumentsApiTest.storedReferencesOfADocumentThatCannotBeReadAreATechnicalError` |
| H2 Zähler nur per SQL geändert | jeder Verwaltungsweg (Zugang, Modell ändern und entfernen, Zuordnung aus und an, Entwurf speichern und verwerfen, aktivieren, zurücksetzen) ruft den Vektor vor und nach dem Aufruf ab, Lesen ändert ihn nicht | `AiApiTest.everyAdministrationRouteThatChangesTheConfigurationMovesTheVectorAndNoReadDoes`; Gegenprobe `T157-H2-model-version` |
| H3 Wartenachweis zählte jede wartende Sitzung | der Nachweis fragt nur nach Sitzungen, die auf den Halter (das Backend des gehaltenen Aufrufs) warten | `HeldStatementsLockTest`; Gegenprobe `T157-H3-waiting-anyone` |

H4 der Prüfung (F6, H2, H3 des Codex Berichts nur gelesen) ist kein Befund; der Testersatz ist von diesen Punkten nicht berührt.

## Grenzen

- Die Konfigurationsgrenze setzt voraus, dass jede Änderung einen der gelesenen Zähler erhöht (S2). Wer die Tabellen von Hand ändert, ohne einen Zähler zu erhöhen, wird von diesem Vergleich nicht gesehen, wohl aber von der Prüfung vor dem Senden.
- Die Ablaufzeit eines Vorschlags kommt aus der Uhr des Prozesses (eigene Regel mit 60 Sekunden Nachfrist); alle Zeiten von `ai_run` kommen aus der Datenbank.
- Eine gespeicherte Revision über der aktuellen bleibt `ai.source_changed` und 412 statt technisch (F3, benannt).
- Der Lesebericht prüft Text und Stapel der Statements, nicht den Inhalt einer Datenbankfunktion (F2, benannt).
- Der Testersatz bildet Jackson für Zahlen auf oberster Ebene des Körpers nach; verschachtelte Zahlen kommen in diesen Körpern nicht vor.
