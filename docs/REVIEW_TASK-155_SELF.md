# Eigene Gegenprüfung von TASK-155 vor dem Ergebnis PR

Gegenprüfung gegen den fertigen Stand des Branches `claude/project-thread-1shuz2`, im Stil der Codex Berichte, gegen [REVIEW_TASK-153_PR-391.md](REVIEW_TASK-153_PR-391.md): Befunde F2 bis F6, Hinweise H2 und H3 und der fehlende Browserfall zu F1. H1 bleibt bei TASK-151.

Vorgehen nach dem Handoff von TASK-155 (Holgers Vorgabe vom 8. Dezember 2026: es soll diesmal halten):

1. Jeder Befund und jede wirkungslose Gegenprobe wurde zuerst als automatisierter Test geschrieben und gegen den Stand von main rot gesehen (Abschnitt „Rot auf main“), dann behoben.
2. Je Befund ist die ganze Klasse aufgezählt, mit einem Beleg je Variante.
3. Die Gegenproben der berührten Bereiche (`tools/mutations`) sind wirklich gelaufen, in einem sauberen Worktree des Commits (Abschnitt „Gegenproben der Aufgabe“). Das gilt als Ausnahme von der Testkostenregel und ist von Holgers Vorgabe für diese Aufgabe gedeckt.
4. Die ganzen Klassen `AssistApiTest`, `AssistDocumentsApiTest`, `AiApiTest` und die kleinen Klassen der Aufgabe sind einmal als Ganzes gelaufen (Einzelläufe verdecken Lecks zwischen Tests), ebenso `npm run verify` und die Browserdateien `ai`, `ai-assist`, `assist-cases`, `ai-documents`.
5. Danach prüft ein getrennter Claude Faden den Stand gegen den Codex Bericht, bevor Holger das Ergebnis bekommt (Abschnitt „Getrennte Prüfung“).

## Ergebnis

Alle Befunde und Hinweise sind behoben, soweit sie lösbar sind. Zwei Dinge sind kein Befund aus dem Bericht, sondern Funde dieser Gegenprüfung und stehen deshalb vorn:

- **S1, ein echter Fehler im Produktcode (aus H2 gefunden):** Wird nach einem Entwurf der Kontakt oder Kunde am Ticket entfernt, eine Anforderung für die Person unsichtbar oder eine Wikiseite archiviert oder verborgen, antwortete der Abruf des Vorschlags mit 500 statt mit „Vorschlag ungültig“. Ursache: Die Quellprüfung läuft im Schnappschuss des Abrufs; ein Anschluss, der selbst eine Transaktion ist, markiert diese beim Werfen als nur zurückrollbar, auch wenn die Prüfung die erwartete Ablehnung abfängt, und der Abschluss scheitert mit `UnexpectedRollbackException`. Die vorhandenen Tests bildeten keinen Fall mit einer Ablehnung eines Anschlusses unter diesem Schnappschuss ab. Behoben in `Snapshots.execute`: Ein Schnappschuss liest nur und endet im Rollback, wenn er nach dem Rumpf als nur zurückrollbar markiert ist. Zusätzlich entwerten `helpdesk.reply_no_contact` und `helpdesk.portal_no_customer` einen Entwurf (eigene erlaubte Menge `DRAFT_REFUSALS`). Drei Tests rot auf main, grün jetzt; eine eigene Transaktion für die Prüfung wurde verworfen (zweiter Schnappschuss, mögliche Wartezeit hinter einem wartenden Entzug).
- **S2, ein Fehler am Server, den der Katalog fand (F6):** `GET /api/v1/ai/admin/runs?before=` mit einem Jahr außerhalb von -4712 bis 294276 antwortete mit 500, weil PostgreSQL den Wert nicht hält. Jetzt 400 `request.invalid` mit `before.invalid`. Das liegt über den reinen Testersatz hinaus; benannt, weil es den Rahmen von F6 verlässt.

## F1: der fehlende Browserfall

`ai-documents.test.mjs`, „a reload in place between the confirmation and the editor takes nothing over (F1)“. Die Anforderung wird genau zwischen dem Klick auf „Übernehmen“ und dem Öffnen des Editors an Ort und Stelle neu gelesen (ein anderer speichert, die Person löst „Zur Prüfung“ aus, der Server antwortet 412, die Seite liest neu), und die Antwort des Klicks wird erst danach zugestellt (`holdTakeoverDeliveries`). Erwartet: kein Text des Vorschlags im Editor oder irgendwo auf der Seite, kein Speichern.

Die Mehrschichtprobe (dieselbe Datei, Quelltext im Worktree verändert, neu gebaut):

| Entfernt | Ergebnis des Falls |
| --- | --- |
| nichts | grün |
| `adoptable` | grün (die anderen Schichten halten) |
| `adoptable` und `stillBound` | grün (die Prüfung gegen den neueren Klick hält) |
| `adoptable`, `stillBound` und die Prüfung gegen den neueren Klick | **rot** |
| Prüfung gegen den neueren Klick und `stillBound` (nur `adoptable` bleibt) | grün |
| Prüfung gegen den neueren Klick und `adoptable` (nur `stillBound` bleibt) | **rot** |

Der Fall hält also genau dann, wenn eine der beiden Schichten „Prüfung gegen den neueren Klick“ oder `adoptable` steht, und wird rot, wenn beide fehlen. `stillBound` allein genügt für diese Reihenfolge nicht; es gehört zu anderen Reihenfolgen (TASK-148, F1), die ihre eigenen Fälle haben. Eine Variante mit Navigation statt Neulesen an Ort und Stelle trennte nichts (die Seite wird abgebaut, die Antwort trifft nichts mehr) und wurde verworfen.

## F2: Schnappschuss, Konfigurationsgrenze, Entzug

| Teil des Befunds | Behebung | Beleg |
| --- | --- | --- |
| Grenze der Konfigurationsprüfung zu weit formuliert | Die Spanne ist eine Lesung lang und benannt (README, Vertrag, Übergabe); die 409 Grenze liegt genau am erneuten Vergleich | `aConfigurationChangeBetweenTheSnapshotAndTheRecordRefusesTheStartAtItsBoundary`: beide Enden, fünf Arten der Änderung (Zuordnung aus und an, ausgeschaltet, Modell, Zugang, Skill), beide Routen |
| Entzug von Sitzung und Konto, beide Reihenfolgen | Früh (vor der Sperre, die Antwort ist die eine Verweigerung), mitten (nach Beginn des Schnappschusses, 503 zum Wiederholen, siehe P2) und spät (hinter der Sperre, der Entzug muss auf das Ende des Aufrufs warten) | `aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt`: Ticketzusammenfassung, Mail, Portal, mal Sitzung, Konto, Gruppe, mal Start und Prüfung, mal früh, mitten und spät, 54 Fälle mit je eigener festgeschriebener Antwort |
| Haltepunkte zwischen Authentifizierung und Entscheidung unterscheiden | `disturbEveryIn(isolation, …)` greift nur in der Transaktion mit der geforderten Isolation | `HeldStatements`, genutzt vom Entzugstest |
| Lesebericht: `wiki_page`, `ai_limit`, unbekannte Tabelle, späte Transaktion nur mit Authentifizierungstabellen | `ReadsReport` erfasst jede beobachtete Entscheidungstabelle samt Ausnahmen, eine nicht deklarierte Tabelle und eine zweite Transaktion lassen den Bericht scheitern | `ReadsReportTest`: sechs Fälle (vollständig, nicht deklarierte Tabelle auch im Schnappschuss, späte Transaktion mit nur Authentifizierungstabellen, zweiter Schnappschuss, Entscheidungstabelle außerhalb, Schnappschuss ohne Rechte); `everyReadOfTheSourcesOfATicketRunsInOneRepeatableReadTransaction` und `everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement` mit `wiki_page` |

Grenzen: Die Konfigurationsprüfung ist eine Lesung breit (benannt, weil jede Sperre die Verwaltung gegen den Start verklemmen könnte). Der Entzugstest hängt an der Wartezeit von 700 ms; er verlangt in jedem späten Fall, dass der Entzug blockiert war, und fällt nicht auf eine Zeitgrenze, sondern auf das tatsächliche Warten an der Sperre.

## F3: fehlende Schlüssel gegen explizites `null`

`StoredReferences.shape` verlangt genau die Schlüssel, die der Start schreibt; ein fehlender Schlüssel ist kein explizites `null`, ein fremder Schlüssel ist kaputt. Nur `version` der Anforderungsprüfung sowie `section` und `heading` des Wiki (gemeinsam) dürfen explizit `null` sein.

| Art | Beleg |
| --- | --- |
| Form des Bausteins (fehlend, überzählig, `null`, Feld mit anderem Typ) | `StoredReferencesTest.aRecordHasExactlyTheKeysTheStartWrote` |
| Ticket (Zusammenfassung, Mail, Portal): jeder der vier Schlüssel entfernt, Zusatzschlüssel | `storedReferencesThatCannotBeReadAreATechnicalErrorAndNeverAChangedSource` (500, nach Wiederherstellung wieder gültig) |
| Anforderung: jeder Schlüssel entfernt, `version` entfernt ist keine ältere Revision | `storedReferencesOfADocumentThatCannotBeReadAreATechnicalError` |
| Wiki: jeder Schlüssel entfernt, `section` allein oder `heading` allein | dasselbe |

## F4: Stabilität alter Läufe

Eine Altersgrenze für jede Antwort und jeden Schreibweg, nicht abhängig davon, ob das Aufräumen schon lief; Ende immer Start plus Dauer. Wo die Anwendung, die den Lauf gestartet hat, noch eine Anfrage hält, schließt jeder Schreibweg (`RunService.lockLive`: Ergebnis, Fehler, Abbruch, Start einer wartenden) die Zeile mit `ai.interrupted` und diesem Ende. Belegt durch `anOldExecutionWithARunningRequestEndsInterruptedWhateverItsProcessReports` in vier Reihenfolgen (Abbruch durch die Person, Antwort des Anbieters, Fehler des Anbieters, Abbruch und danach Antwort); der Test räumt seine Zeile am Ende auf, weil sie sonst in der Zählung eines anderen Tests (`limits…`) blieb (S3). Grenze benannt: verschiedene Uhren zweier Prozesse weichen genau in der Spanne der Abweichung ab.

## F5: Zertifizierungsstelle im Testersatz

Der Ersatz behandelt die CA wie `ConfigService` (Leerraum nach Java, gekürzt, höchstens 20.000 Zeichen, ein bis fünf Blöcke, Schlüssel bleibt nur bei gleicher CA). Die Grenze Form gegen Zertifikat ist im README genannt (ein Block mit gültigem Base64, das kein Zertifikat ist, wird am Server mit 400 abgelehnt, der Ersatz prüft die Form) und mit `aBlockOfValidBase64ThatIsNoCertificateIsRefusedByTheServer` am Server festgeschrieben.

## F6: Rohfälle je Route

Der Katalog `contracts/cases/assist-inputs.json` hat in der Gruppe `ai` jetzt 165 Rohfälle (vorher 89), der Vergleich prüft zusätzlich den Medientyp der Antwort und bei der Liste der Läufe die Zahl der Zeilen und die Folgeseite. Der Server (`AssistApiTest.theAiAdministrationRoutesAnswerEveryRawCaseOfTheSharedCatalog`) und der Testersatz (`assist-cases.test.mjs`) beantworten jeden Fall gleich. Unterschiede, die die neuen Fälle fanden und die behoben sind: `limit=0` und negative Werte (eine Zeile), Monat 99, 30. Februar, Versatz von Zeitstempeln, Schaltsekunde nur um 23:59:60, kurze UUID, Zeichensatz ISO 8859 1 und UTF 16 mit nicht ASCII Bytes, unbekannter Zeichensatz (415), `1.0` als Wahrheitswert. Das README nennt je Methode die Binderregeln (Medientyp und Zeichensatz nur bei gebundenem Körper, Zahlen, UUID, Abfrageparameter) und, was kein Fall belegt, ausdrücklich als nicht belegt.

Auf dem alten Testersatz rot: 76 der 165 Fälle weichen ab. Ein Teil davon ist der neue Vergleich des Medientyps der Antwort, sachlich fallen vor allem `runs_limit_zero`, `runs_before_month_99`, `runs_before_feb_30` und `runs_before_offset` auf.

## H2: Gegenproben

Neue Einträge in `tools/mutations/manifest.json` mit TASK-155 im Namen: 24 (15 Backend, 8 Browser, 1 Node). Die zwei überlebenden Einträge des ersten Laufs (`T155-F2-reads-late-auth`, `T155-F2-reads-second-snapshot`) prüfen jetzt die Meldungstexte des Lesenberichts und sind gefangen. Die Prüfung der Schreibstellen (`writeSites.test.ts`) leitet den Wert von `adopted` aus dem Vergleich ab, statt Zeichen zu vergleichen (`T155-H2-adopted-derivation`). Die Fänger der Prüfer (`T155-H2-ticket-catch`, `T155-H2-wiki-catch`) laufen als Test ohne Datenbank mit Anschlussattrappen (`PortAnswersAtTheCheckTest`), weil kein Zustand der Daten eine unerwartete Antwort der Anschlüsse erzeugt.

Lauf aller 24 Einträge mit `python3 tools/mutations/run.py --ids T155-` in einem sauberen Worktree des Commits dieses Standes (Backend gegen eine lokale PostgreSQL 16, Browser gegen Chromium): **24 von 24 gefangen**, jeweils mit dem erwarteten Test als erstem Fehlschlag. Eine Mutation gilt nur als gefangen, wenn der unveränderte Baum für denselben Test grün ist, der veränderte rot und der erwartete Test der erste ist, der fällt. Dazu die älteren Einträge, die dieselben Dateien berühren und neu liefen: `T153-F2-join`, `T153-F2-weaker`.

Nach der getrennten Prüfung kamen zwölf Einträge dazu (`T155-P1-`, `T155-P2-`, `T155-H1-`, `T155-H3-`), zusammen 36 mit TASK-155 im Namen. Die zwölf neuen liefen im sauberen Worktree des Commits und sind **12 von 12 gefangen** (`lock-live-execute` erst nach dem eigenen Test für den Start einer alten wartenden Ausführung, `P2-*-40001` erst nach Umstellung auf die Abbildung selbst, `derived-exact` erst nach einem Beispiel, das die schwache Prüfung wirklich täuscht). Die Einträge zu F2, F4 und H2 sowie `T150-F2-*` und `T153-F2-*` liefen nach den Änderungen am Stand neu: alle gefangen; dabei fiel ein Eintrag auf (`T153-F2-admit-compare`), der einen umbenannten Test nannte und deshalb als Fehler endete, er nennt jetzt den Test mit dem neuen Namen. Die Browser Einträge `T155-F6-*` liefen vor den Änderungen (Testersatz und Katalog sind danach nur im `exchange` des Testersatzes verändert, dessen Browsersuite grün war).

## Gegenproben der Aufgabe

| Eintrag | Erster Fehlschlag |
| --- | --- |
| `T155-F3-shape-size` | `StoredReferencesTest#aRecordHasExactlyTheKeysTheStartWrote` |
| `T155-F3-shape-present` | `StoredReferencesTest#aRecordHasExactlyTheKeysTheStartWrote` |
| `T155-F4-lock-live` | `AiApiTest#anOldExecutionWithARunningRequestEndsInterruptedWhateverItsProcessReports` |
| `T155-F2-config-compare` | `AssistApiTest#aConfigurationChangeBetweenTheSnapshotAndTheRecordRefusesTheStartAtItsBoundary` |
| `T155-F2-session-lock` | `AssistApiTest#aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt` |
| `T155-F2-account-lock` | `AssistApiTest#aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt` |
| `T155-F2-group-lock` | `AssistApiTest#aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt` |
| `T155-F2-reads-undeclared` | `ReadsReportTest#aTableNobodyDeclaredFailsEvenInsideTheSnapshot` |
| `T155-F2-reads-late-auth` | `ReadsReportTest#aLateTransactionThatReadsOnlyTheAuthenticationTablesFails` |
| `T155-F2-reads-second-snapshot` | `ReadsReportTest#aSecondSnapshotFails` |
| `T155-F6-limit` | `assist-cases.test.mjs#the status and administration routes of the AI answer every raw case of the shared catalog like the server` |
| `T155-F6-before-day` | `assist-cases.test.mjs#the status and administration routes of the AI answer every raw case of the shared catalog like the server` |
| `T155-F6-before-month` | `assist-cases.test.mjs#the status and administration routes of the AI answer every raw case of the shared catalog like the server` |
| `T155-F6-year-range` | `assist-cases.test.mjs#the status and administration routes of the AI answer every raw case of the shared catalog like the server` |
| `T155-F6-server-range` | `AssistApiTest#theAiAdministrationRoutesAnswerEveryRawCaseOfTheSharedCatalog` |
| `T155-F6-charset-unknown` | `assist-cases.test.mjs#the status and administration routes of the AI answer every raw case of the shared catalog like the server` |
| `T155-F6-decimal-token` | `assist-cases.test.mjs#the status and administration routes of the AI answer every raw case of the shared catalog like the server` |
| `T155-F6-required-limits` | `assist-cases.test.mjs#the status and administration routes of the AI answer every raw case of the shared catalog like the server` |
| `T155-F6-unmapped-member` | `assist-cases.test.mjs#the status and administration routes of the AI answer every raw case of the shared catalog like the server` |
| `T155-H2-adopted-derivation` | `writeSites.test.ts#each AI write compares the held state of the click right before it, in its own function, and its browser tests exist` |
| `T155-H2-ticket-catch` | `PortAnswersAtTheCheckTest#anExpectedRefusalOfAPortMakesATicketSuggestionInvalidAndAnyOtherAnswerIsATechnicalError` |
| `T155-H2-wiki-catch` | `PortAnswersAtTheCheckTest#anExpectedRefusalOfThePortMakesAWikiSuggestionInvalidAndAnyOtherAnswerIsATechnicalError` |
| `T155-H2-draft-refusals` | `AssistApiTest#aRemovedContactOrCustomerMakesADraftInvalidAndNeverATechnicalError` |
| `T155-H2-isolated-rollback` | `AssistDocumentsApiTest#aRequirementThePersonCanNoLongerSeeMakesItsReviewInvalidAndNeverATechnicalError` |

## H3: Kommentar und README

Der überholte Satz in der Beschreibung von TASK-150 im Backend README (`assist.busy` entfalle) ist an die geprüften Codes angeglichen (Start `assist.busy`, Prüfung `ai.db_busy`).

## Getrennte Prüfung: Punkte P1, P2 und H1 bis H4

Ein getrennter Claude Faden hat den Stand (Kopf 3f8a204) gegen den Codex Bericht geprüft (Bericht `/mnt/project-files/a16/REVIEW_TASK-155_CLAUDE.md`). Er fand zwei offene Punkte und vier Hinweise; alle sind behoben und mit einem Test belegt, der vor der Behebung rot war, oder, wo es um Dokumentation geht, am Text.

| Punkt | Behebung | Beleg |
| --- | --- | --- |
| P1: `AiStore.failOpenOf` (Deaktivierung eines Kontos) schrieb alte offene Läufe ohne Altersgrenze als `ai.account_deactivated` neu (Klasse F4: ein Schreibweg ohne Altersregel) | Die Abfrage unterscheidet nach dem Alter: ein alter Lauf endet als `ai.interrupted` mit Start plus längste Dauer, ein junger als deaktiviert | `AiApiTest.aDeactivationEndsAnOldOpenExecutionAsInterruptedAndARecentOneAsDeactivated`; Gegenprobe `T155-P1-deactivation-age`. Alle Schreiber von `ai_run` wurden aufgezählt: Start, Ergebnis, Fehler, Abbruch, Aufräumen, Deaktivierung, Wiederholung der Verwaltung, jeder liest über `lockLive`, `effective` oder die Altersgrenze |
| P2: ein Entzug zwischen Beginn des Schnappschusses und Sperre (40001) war an den echten Anschlüssen nicht getestet, die dritte Reihenfolge von F2 | Die Entzugstests haben drei Phasen: früh, mitten (der Entzug wird bestätigt, nachdem der Schnappschuss besteht), spät | `AssistApiTest.aWithdrawalBeforeTheLockRefusesTheCallAndAWithdrawalBehindTheLockWaitsForIt` jetzt 54 Fälle (3 Arten x 3 Wege x 2 Schritte x 3 Phasen) und `AssistDocumentsApiTest` mit 54 Fällen: mitten ist überall 503 (Start `assist.busy`, Prüfung `ai.db_busy`, Übernahme und Ergebnis `assist.busy`), ohne Inhalt, ohne Ausführung, die Person danach draußen. Gegenproben `T155-P2-assist-40001` und `T155-P2-ai-40001` (die Abbildung auf 503 entfällt). Die erste Fassung dieser Gegenprobe entfernte nur die Zustandsliste und überlebte, weil Spring 40001 schon in eine Ausnahme der Sperrfehler übersetzt: aufgefallen und auf die Abbildung selbst umgestellt |
| H1: nichts prüfte, dass ein Schnappschuss nichts schreibt | `ReadsReport.decided` meldet jedes Statement außer `select`, `with` und `set local` in einer Transaktion mit REPEATABLE READ | `ReadsReportTest.aWriteInsideTheSnapshotFailsButASetLocalAndALockingReadDoNot`, Gegenprobe `T155-H1-snapshot-write`; die echten Läufe der drei Klassen bleiben grün |
| H2: drei veraltete Kommentare ("Transaktion für sich") und ein verwaister Javadoc | in `TicketAssist`, `RequirementAssist`, `WikiAssist` angepasst | Text |
| H3: Gegenproben fehlten je Aufrufstelle | je ein Eintrag für `StoredReferences.shape` bei Ticket, Anforderung und Wiki, die Paarbedingung von Abschnitt und Überschrift, `lockLive` bei Start, Ergebnis und Fehler, die Herleitung der Schreibstellen (`derivesExactly`, jetzt genau statt `includes`) | `T155-H3-*`; der Start einer alten wartenden Ausführung bekam dafür einen eigenen Test (`aWaitingExecutionThatBecameOldIsNeverStartedAndEndsInterrupted`), weil die Gegenprobe zu `lockLive` im Start zuerst überlebte |
| H4: die Zeichensatzfälle belegen Annahme, nicht Dekodierung | README zurückgenommen: sie belegen, ob Bytes unter dem Zeichensatz angenommen oder abgewiesen werden, nicht den dekodierten Wert | Text (`backend/README.md`) |

Außerdem behoben: Der Ausfall des Frontend Jobs der CI (Testersatz `exchange`: ein Versprechen wurde wie ein Objekt gespreizt) in `frontend/tests/browser/backend.mjs`, mit der Browsersuite danach grün.

## Rot auf main

Produktcode von main (`backend/src/main`), Tests und Kataloge dieses Stands. Die Klassen `AssistApiTest`, `AssistDocumentsApiTest`, `AiApiTest` laufen im Ganzen; die übrigen Fehlschläge der Klasse `AiApiTest` sind Folgen eines Tests, der auf main rot ist und sein Leck nicht aufräumt (Tageslimit des Unternehmens), und deshalb nicht einzeln gezählt.

| Test | Befund | Auf main |
| --- | --- | --- |
| `StoredReferencesTest.aRecordHasExactlyTheKeysTheStartWrote` | F3 | rot (die Funktion `shape` fehlt) |
| `AssistApiTest.storedReferencesThatCannotBeReadAreATechnicalErrorAndNeverAChangedSource` | F3 | rot |
| `AssistDocumentsApiTest.storedReferencesOfADocumentThatCannotBeReadAreATechnicalError` | F3 | rot |
| `AiApiTest.anOldExecutionWithARunningRequestEndsInterruptedWhateverItsProcessReports` | F4 | rot |
| `AssistApiTest.theAiAdministrationRoutesAnswerEveryRawCaseOfTheSharedCatalog` | F6 (Server: `before` mit Jahr außerhalb des Bereichs) | rot |
| `assist-cases.test.mjs`, Rohfälle (alter Testersatz) | F6 | rot, 76 Fälle |
| `AssistApiTest.aRemovedContactOrCustomerMakesADraftInvalidAndNeverATechnicalError` | H2 / S1 | rot |
| `AssistDocumentsApiTest.aRequirementThePersonCanNoLongerSeeMakesItsReviewInvalidAndNeverATechnicalError` | H2 / S1 | rot |
| `AssistDocumentsApiTest.anArchivedOrHiddenPageMakesItsRevisionInvalidAndNeverATechnicalError` | H2 / S1 | rot |
| `PortAnswersAtTheCheckTest.theStatesOfTheCustomerContextMakeADraftInvalidAndAreNoExpectedAnswerOfASummary` | H2 / S1 | rot |

Nicht rot auf main und das ist richtig: F2 (Entzug beide Reihenfolgen, Konfigurationsgrenze, Lesebericht), der Browserfall zu F1, F5 und H3. Dort war der Produktcode schon richtig und die Tests waren zu schwach oder fehlten; der Beweis, dass sie jetzt etwas unterscheiden, sind die Gegenproben (Abschnitt „Gegenproben der Aufgabe“) und die Mehrschichtprobe zu F1.

## Benannte Grenzen

1. Konfiguration beim Start: Zwischen dem Schnappschuss und dem Eintrag liegt eine Lesung; eine Änderung, die erst danach bestätigt wird, lässt den Start 202 liefern, die Ausführung endet dann vor dem Senden mit `ai.configuration_changed`.
2. Uhren mehrerer Prozesse (F4): keine gemeinsame Zeitgrundlage; Abweichung nur in der Spanne der Uhrendifferenz.
3. CA im Testersatz (F5): Form, nicht Zertifikat (README, am Server festgeschrieben).
4. Rohfälle (F6): Was kein Fall nennt, ist nicht belegt (mehr als ein `charset` Parameter, mehrere Typen, Zahlen jenseits von long).
5. Zeitpunkte im Browser: ein Zwischenzeitpunkt, der nur am Server entsteht, ist im Browser nicht erreichbar; der Server Test deckt ihn.
6. Entzugstest: Wartezeit von 700 ms als Nachweis des Wartens an der Sperre; auf sehr langsamer Hardware kann ein früher Fall länger als 700 ms dauern, ein später aber nie kürzer blockieren, ohne dass die Sperre gehalten wird.
7. Schnappschuss: Der Rollback nach einer abgefangenen Ablehnung setzt voraus, dass ein Schnappschuss nichts schreibt (Aufzeichnung und Verweigerungen laufen in Transaktionen für sich); ein Schreiben im Schnappschuss ginge in diesem Fall verloren. Seit H1 prüft der Lesebericht das an den echten Pfaden, soweit die Pfade des Berichts reichen.
8. Phase mitten (P2): Der Entzug wird an der ersten Anweisung im Schnappschuss bestätigt; Entzüge an anderen Stellen zwischen Beginn und Sperre laufen auf dasselbe Sperren hinaus (40001), sind aber nicht einzeln gehalten.

## Nicht gelaufen

Die Vollsuiten von Backend und Browser und die CI Jobs laufen in der CI und in der Codex Prüfung. Gelaufen sind die oben genannten Klassen und Dateien, `validate_repository.py`, `task_board.py --check`, `python3 -m unittest discover -s tests -v` und `git diff --check origin/main...HEAD`.
