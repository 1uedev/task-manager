# Eigene Gegenprüfung von TASK-150 vor dem Ergebnis PR

Gegenprüfung im Stil der Codex Berichte gegen den fertigen Stand des Branches `claude/project-thread-1shuz2` (Abnahmekriterium 4), lesend über alle Wege, Reihenfolgen und Randfälle der Befunde F1 bis F6 und der Hinweise H1 bis H3 aus [REVIEW_TASK-149_PR-382.md](REVIEW_TASK-149_PR-382.md). Gezielt gelaufen sind nur die Tests der geänderten Klassen und Browserdateien und die Repository Prüfungen (Holgers Vorgabe vom 2. Dezember 2026); die Vollsuiten, alle Browserdateien und die Gegenproben (`python3 tools/mutations/run.py`) laufen in der CI und in der Codex Prüfung. Die Gegenproben hat der Autor diesmal nicht ausgeführt; `run.py --check` bestätigt nur, dass jeder der 85 Einträge genau eine wirksame Ersetzung nennt.

## Ergebnis

Alle Befunde und Hinweise sind nach den Regeln 1 bis 9 behoben. Die Gegenprüfung fand fünf weitere Stellen derselben Klassen (S1 bis S5), alle behoben. Offen bleiben die benannten Grenzen am Ende; sie sind in backend/README.md beschrieben.

## F1: Automatisches Einsetzen des Antwortentwurfs

Behoben: Beim Klick auf „Entwurf erstellen“ hält `AiDraft.draft` in `TicketAi.tsx` den Rohtext des Antwortfelds fest (`fieldAtClick`). Beim Eintreffen entscheidet die reine Funktion `draftArrival(atClick, now)` in `clickState.ts`: `insert` nur, wenn das Feld beim Klick leer oder Leerraum nach `isBlank` war und jetzt zeichengenau gleich ist; `keep_own_text` bei eigenem Text beim Klick; `keep_changed` bei jeder Änderung während der Generierung, mit der Meldung `assist.draftFieldChanged`. In beiden Fällen liegt der Entwurf mit „Text ersetzen“ bereit, gebunden an den Text beim Klick auf diese Schaltfläche.

Wege der Klasse (jede Schreibstelle vergleicht mit dem Rohzustand des auslösenden Klicks):

| Weg | Festgehaltener Zustand | Beleg |
| --- | --- | --- |
| Mail, automatisches Einsetzen | Rohtext des Felds beim Klick, Ticket, Kanal, Ziel | ai-assist.test.mjs „mail: … (TASK-150, F1)“ in drei Fassungen (unverändert, geleert, Leerraum ergänzt); clickState.test.ts Wahrheitstafel |
| Portal, automatisches Einsetzen | dasselbe | ai-assist.test.mjs „portal: … (TASK-150, F1)“ in drei Fassungen |
| Mail und Portal, „Text ersetzen“ | Rohtext beim Klick auf die Schaltfläche | bestehende Tests aus TASK-149 F1 |
| Zusammenfassung kopieren | Ausführung und Eingaben des Klicks | bestehende Tests aus TASK-145, TASK-147 |
| Anforderung, Vorschlag übernehmen und kopieren | Feldwert und Revision beim Klick | bestehende Tests aus TASK-147, TASK-148 |
| Wiki, Übernahme in den Editor | Editordokument und Eingaben beim Klick (`takeOverVerdict`) | bestehende Tests aus TASK-147, TASK-149 |

`frontend/tests/writeSites.test.ts` findet jede Schreibstelle über den TypeScript Compiler (Aufrufe von Setzern, Editorbefehlen einschließlich `editor.commands.setContent` und Zwischenablage), verlangt für jede einen Eintrag mit Art, Wächter und festgehaltenem Zustand und prüft syntaktisch, dass der Wächter vor dem Schreiben steht.

Wahrheitstafel `draftArrival`: Feld beim Klick leer, nur Leerraum (auch U+001C und U+2003), eigener Text (auch nur U+00A0, das für Java kein Leerraum ist) mal beim Eintreffen unverändert, geleert, Leerraum ergänzt, Zeilenumbruch ergänzt, anderer Text. Nur „leer oder Leerraum“ mal „unverändert“ ergibt `insert`.

## F2: Ein Datenbankstand je Lesen

Behoben: `assist.internal.Snapshot` führt jedes Lesen von Start, Prüfung eines Vorschlags und Übernahme in einer eigenen Transaktion mit REPEATABLE READ aus; `JdbcPermissions.admitted` lässt READ COMMITTED und REPEATABLE READ zu, SERIALIZABLE und READ UNCOMMITTED weiter nicht. `TicketAssist.stable`, `Retryable` und 503 `assist.busy` aus TASK-149 sind entfernt. Der Kontakt wird mit Name, Sprache und Adressen in einer Abfrage gelesen (`HelpdeskRepository.CONTACT_SELECT`). Die Abweichung von TASK-043 (P5) steht in backend/PERMISSIONS.md zur Prüfung.

Warum die Rechteprüfung im Schnappschuss nie einen Stand vor einem Entzug liefert: Jede Sperre der Prüfung liegt auf einer Zeile, die jeder Entzug ändert (Rechteversion, Konto, Sitzung). Unter REPEATABLE READ bricht PostgreSQL das Sperren einer nach dem Schnappschuss geänderten Zeile mit 40001 ab. Beide Reihenfolgen sind belegt: Entzug vor der Prüfung bestätigt, und Prüfung wartet auf die Sperre, während der Entzug bestätigt wird; je für Rechteversion, Konto und Sitzung (`PermissionsIntegrationTest.aSnapshotChecksOnlyTheCurrentRightsOrFailsRetryably`).

Belege in den Ticketläufen (`AssistApiTest`), jeweils nach jeder einzeln angehaltenen Abfrage, für Zusammenfassung, Mail und Portalentwurf:
- `aChangeAfterAnyReadOfAStartStaysOutsideTheSnapshot` und `aChangeAfterEveryReadOfAStartStillGivesTheStateOfBefore`: bestätigte Änderung von Titel, Priorität, Mail, Portalbeitrag und Kundenzuordnung (zu Südtechnik verschoben) nach jeder Abfrage; der Testanbieter erhält nur den Stand von vorher mit dessen Version.
- `theContactOfADraftComesFromOneStateAtTheStartAndTheCheck`: das Gegenbeispiel des Berichts, Kontakt A und B mit verschiedenen Namen und Adressen, an Start und Prüfung.
- `aChangeAfterAnyReadOfTheCheckStaysOutsideTheSnapshot`: dasselbe für die Prüfung eines Vorschlags.
- `everyReadOfTheSourcesOfATicketRunsInOneRepeatableReadTransaction`: alle Quellen in genau einer Transaktion mit `repeatable read`, aus der Verbindung gelesen.
- Gegenprobe: mit READ COMMITTED scheitern die strengen Tests (vom Autor einmal nachgesehen, nicht als Lauf der Gegenproben).

Anforderung und Wiki: `AssistDocumentsApiTest.everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement` zählt je Weg die Transaktionen, die Inhalt lesen, und verlangt REPEATABLE READ für jede (Übernahme 3, Wiki Ergebnis 2, sonst 1).

### Tabelle der Lesewege (erzeugt aus den ausgeführten Abfragen)

Erzeugt von `ReadsReport` aus `HeldStatements.recordedReads` (Isolation aus `current_setting('transaction_isolation')`, Transaktion aus `pg_locks`), Stand dieses Branches. Transaktionen ohne gelesene Tabelle von Interesse sind ausgelassen. Die Transaktionen mit `read committed` lesen nur Rechte und Identität des Aufrufs (Anmeldung, Sitzung) oder Ausführung und Vorschlag (`ai_run`, `ai_suggestion`), nie Quellen.

Ticketläufe:

| Weg | Transaktionen mit Isolation und Abfragen je Tabelle |
| --- | --- |
| Ticket, Start summary | T1 (read committed): identity_account 1; <br>T2 (read committed): permissions_revision 1; <br>T3 (repeatable read): helpdesk_contact 1; helpdesk_contact_address 1; helpdesk_message 2; helpdesk_portal_post 1; helpdesk_reply 1; helpdesk_ticket_customer 1; identity_account 16; permissions_action 8; permissions_field 8; permissions_membership 16; permissions_revision 8; sla_ticket 1; ticket 4; <br>T4 (read committed): ai_run 2; identity_account 4; permissions_action 2; permissions_field 2; permissions_membership 4; permissions_revision 2; <br> |
| Ticket, Prüfung des Vorschlags nach summary | T1 (read committed): identity_account 1; <br>T2 (read committed): permissions_revision 1; <br>T3 (read committed): ai_run 1; ai_suggestion 1; identity_account 2; permissions_action 1; permissions_field 1; permissions_membership 2; permissions_revision 1; <br>T4 (repeatable read): helpdesk_contact 1; helpdesk_contact_address 1; helpdesk_message 2; helpdesk_portal_post 1; helpdesk_reply 1; helpdesk_ticket_customer 1; identity_account 16; permissions_action 8; permissions_field 8; permissions_membership 16; permissions_revision 8; sla_ticket 1; ticket 4; <br> |
| Ticket, Start reply-draft:mail | T1 (read committed): identity_account 1; <br>T2 (read committed): permissions_revision 1; <br>T3 (repeatable read): helpdesk_contact 1; helpdesk_contact_address 1; helpdesk_message 1; helpdesk_portal_post 1; helpdesk_reply 1; helpdesk_ticket_customer 2; identity_account 10; permissions_action 5; permissions_field 5; permissions_membership 10; permissions_revision 5; ticket 2; <br>T4 (read committed): ai_run 2; identity_account 4; permissions_action 2; permissions_field 2; permissions_membership 4; permissions_revision 2; <br> |
| Ticket, Prüfung des Vorschlags nach reply-draft:mail | T1 (read committed): identity_account 1; <br>T2 (read committed): permissions_revision 1; <br>T3 (read committed): ai_run 1; ai_suggestion 1; identity_account 2; permissions_action 1; permissions_field 1; permissions_membership 2; permissions_revision 1; <br>T4 (repeatable read): helpdesk_contact 1; helpdesk_contact_address 1; helpdesk_message 1; helpdesk_portal_post 1; helpdesk_reply 1; helpdesk_ticket_customer 2; identity_account 10; permissions_action 5; permissions_field 5; permissions_membership 10; permissions_revision 5; ticket 2; <br> |
| Ticket, Start reply-draft:portal | T1 (read committed): identity_account 1; <br>T2 (read committed): permissions_revision 1; <br>T3 (repeatable read): helpdesk_contact 1; helpdesk_contact_address 1; helpdesk_message 1; helpdesk_portal_post 1; helpdesk_reply 1; helpdesk_ticket_customer 1; identity_account 10; permissions_action 5; permissions_field 5; permissions_membership 10; permissions_revision 5; ticket 2; <br>T4 (read committed): ai_run 2; identity_account 4; permissions_action 2; permissions_field 2; permissions_membership 4; permissions_revision 2; <br> |
| Ticket, Prüfung des Vorschlags nach reply-draft:portal | T1 (read committed): identity_account 1; <br>T2 (read committed): permissions_revision 1; <br>T3 (read committed): ai_run 1; ai_suggestion 1; identity_account 2; permissions_action 1; permissions_field 1; permissions_membership 2; permissions_revision 1; <br>T4 (repeatable read): helpdesk_contact 1; helpdesk_contact_address 1; helpdesk_message 1; helpdesk_portal_post 1; helpdesk_reply 1; helpdesk_ticket_customer 1; identity_account 10; permissions_action 5; permissions_field 5; permissions_membership 10; permissions_revision 5; ticket 2; <br> |

Anforderung und Wiki:

| Weg | Transaktionen mit Isolation und Abfragen je Tabelle |
| --- | --- |
| Anforderungsprüfung, Start | T1 (read committed): permissions_revision 1; <br>T2 (repeatable read): permissions_revision 3; requirement 1; requirement_revision 1; <br>T3 (read committed): ai_run 2; permissions_revision 2; <br> |
| Anforderungsprüfung, Prüfung des Vorschlags | T1 (read committed): permissions_revision 1; <br>T2 (read committed): ai_run 1; ai_suggestion 1; permissions_revision 1; <br>T3 (repeatable read): permissions_revision 3; requirement 1; requirement_revision 1; <br> |
| Anforderungsprüfung, Übernahme | T1 (read committed): permissions_revision 1; <br>T2 (repeatable read): permissions_revision 6; requirement 1; <br>T3 (read committed): ai_run 1; ai_suggestion 1; permissions_revision 1; <br>T4 (repeatable read): permissions_revision 3; requirement 1; requirement_revision 1; <br>T5 (repeatable read): permissions_revision 6; requirement 1; <br> |
| Wiki Überarbeitung, Start | T1 (read committed): permissions_revision 1; <br>T2 (repeatable read): permissions_revision 7; wiki_revision 1; wiki_variant 1; <br>T3 (read committed): ai_run 2; permissions_revision 2; <br> |
| Wiki Überarbeitung, Prüfung des Vorschlags | T1 (read committed): permissions_revision 1; <br>T2 (read committed): ai_run 1; ai_suggestion 1; permissions_revision 1; <br>T3 (repeatable read): permissions_revision 7; wiki_revision 1; wiki_variant 1; <br> |
| Wiki Überarbeitung, Ergebnis | T1 (read committed): permissions_revision 1; <br>T2 (repeatable read): permissions_revision 3; <br>T3 (read committed): ai_run 1; ai_suggestion 1; permissions_revision 1; <br>T4 (repeatable read): permissions_revision 7; wiki_revision 1; wiki_variant 1; <br>T5 (repeatable read): permissions_revision 14; wiki_revision 2; wiki_variant 2; <br> |

Anforderungsübernahme und Wiki Ergebnis lesen den Inhalt in mehreren Schnappschüssen: einer für die Rechte und das Objekt der Route, einer für die Prüfung des Vorschlags (`stillValid`), einer für Einordnung und Ergebnis. Jeder ist in sich ein Stand; eine Änderung zwischen ihnen wird in der Einordnung (412 oder 409 nach Vertrag) oder durch den Vergleich der Prüfsumme erkannt, nie still übernommen.

## F3: Technische Fehler bleiben technisch

Behoben: `stillValid` von `TicketAssist`, `RequirementAssist` und `WikiAssist` entwertet nur bei `PermissionDenied`, bei `ApiProblemException` mit Status unter 500 oder bei abweichender Prüfsumme. Gespeicherte Bezüge, die sich nicht lesen lassen, werfen `IllegalStateException` (500).

Jede Stelle im Modul `ai` und `assist`, an der ein Fehler zu einer Entwertung werden kann:

| Stelle | Verhalten | Beleg |
| --- | --- | --- |
| `RunService.load`, Konfiguration (`configurationChanged`) | kein Abfangen, Fehler gehen weiter | Lesen ohne catch |
| `RunService.load`, `AiAccess.mayUse` | kein Abfangen; `inspect` wirft Datenbankfehler weiter | Lesen ohne catch |
| `RunService.load`, `holdsManage` | kein Abfangen | Lesen ohne catch |
| `RunService.load`, `JSON.readTree` der Bezüge | wirft, 500 | storedReferences Tests |
| `TicketAssist.stillValid` | 4xx und `PermissionDenied` entwerten; 5xx, Datenbankfehler, unlesbare Bezüge werfen | `aDatabaseFailureWhileTheSourcesAreReadIsNeverReadAsAChangedSource`, `storedReferencesThatCannotBeReadAreATechnicalErrorAndNeverAChangedSource` |
| `RequirementAssist.stillValid` | dasselbe | `aLockConflictWhileASuggestionOfADocumentIsCheckedAnswers503AndNeverReadsItAsAChangedSource` (Laufroute und Übernahme, 55P03, 40P01, 40001, XX000), `storedReferencesOfADocumentThatCannotBeReadAreATechnicalError` |
| `WikiAssist.stillValid` | dasselbe | dieselben Tests (Laufroute und Ergebnisroute) |
| `WikiAssist.usable` (Optionen) | 403 und 409 heißen „nicht nutzbar“, alles andere wirft | unverändert |
| `AiFormats` (Ausgabe des Modells) | ungültige Ausgabe ist `ai.invalid_output` der Ausführung, keine Entwertung eines Vorschlags | unverändert |

## F4: Antwort am Ablauf unabhängig von der Bereinigung

Behoben: `RunService.load` liest die Uhr nach der Vorschlagszeile; `cleanUp` löscht nur Vorschläge, die seit mindestens 60 Sekunden abgelaufen sind (`CLEAN_UP_GRACE`).

Beide Reihenfolgen: `AssistDocumentsApiTest.theAnswerAtTheExpiryDoesNotDependOnWhenTheCleanUpRuns` hält Übernahme und Ergebnis direkt nach dem Lesen der Zeile an, schiebt die Uhr über Ablauf und Frist, lässt die Bereinigung löschen und setzt fort; `AiApiTest` prüft die Frist (20 Sekunden abgelaufen bleibt, 2 Minuten wird gelöscht, beide antworten abgelaufen).

Jede Antwort der KI Routen, die von einer Uhrzeit oder der Bereinigung abhängt:

| Antwort | Uhr | Verhalten |
| --- | --- | --- |
| Laufroute `GET /api/v1/ai/runs/{id}` | Ablauf des Vorschlags | 200 mit `invalid: ai.suggestion_expired`, ohne Inhalt, gleich ob die Zeile noch da ist |
| Anforderungsübernahme | Ablauf | 409 `ai.suggestion_expired` vor der Einordnung von Revision und Version |
| Wiki Ergebnis | Ablauf | 409 `ai.suggestion_expired`, nach Bearbeitungsrecht (403) und Archivstatus (409 nach Vertrag) |
| Bereinigung `ai.cleanup` | Ablauf plus 60 Sekunden | löscht nur, was jede Route ohnehin abgelaufen nennt |
| Tagesgrenzen (`ai.daily_limit_person`, `ai.daily_limit_company`) | Tag in UTC | unverändert aus TASK-125, nicht Teil des Befunds |

## F5: Leerraum wie Java

Behoben: Kein `trim`, `trimStart` oder `trimEnd` mehr in der Oberfläche und im Testersatz; `stripWhitespace.test.ts` sucht über den Syntaxbaum aller Dateien unter `frontend/src` und der Testersatzdateien. Ausnahmen mit Grund: Cookie Kopfzeile (2), ETag Kopfzeile (1), Eingabe einer Dezimalzahl mit dem Gruppenzeichen von Intl (2). Wo der Server `String.trim` benutzt, steht `javaTrim` (Anmeldung, Konten, Portalkonten, LDAP, Medientyp des Logos). Die KI Verwaltung des Testersatzes prüft in der Reihenfolge der Java Eingabeprüfung: Namen ohne Steuer und Formatzeichen, dann `strip`, dann Länge; Skillinhalt ohne Steuerzeichen außer Zeilenumbruch und Tabulator, dann `strip`, dann Länge; Probelauf `strip`, dann Länge; Schlüssel `strip` mit leerem Rest als Fehler.

Katalog [contracts/cases/ai-admin-inputs.json](../contracts/cases/ai-admin-inputs.json), 31 Fälle mit U+00A0, U+001C, U+2003, U+200B, U+FEFF, Steuerzeichen und Längen an der Grenze nach führendem Leerraum (Probelauf und Skill 20.000, Name 80, Schlüssel 500, Modellschlüssel 200), gelaufen gegen Server (`AiApiTest.theInputsOfTheAiAdministrationFollowTheSharedCatalog`) und Testersatz (`assist-cases.test.mjs`, „the inputs of the AI administration follow the shared catalog in the stand in“).

## F6: Rohe Anfragen

Behoben: Abschnitt `raw` in [contracts/cases/assist-inputs.json](../contracts/cases/assist-inputs.json), 110 Anfragen mit Methode, Kopfzeilen und Körperbytes, am echten Server gemessen (`AssistDocumentsApiTest` und `AssistApiTest`, `AssistCatalog.rawFailures`) und über die Funktion des Playwright Adapters gegen den Testersatz geschickt (`backend.exchange`, `runRaw` in `assist-cases.test.mjs`). Abgedeckt: jede der neun Routen und die Laufroute `/api/v1/ai/runs/{id}` mit HEAD, OPTIONS, PUT, PATCH, GET an POST Routen; ungültige, großgeschriebene und umrandete UUID der Laufroute, unbekannter Lauf, Schrägstrich am Ende, DELETE mit ungültiger UUID; `revision%5B%5D` allein, neben `revision` und leer, unkodierte Klammern (400 von Tomcat ohne Code); Hex Minima und Maxima von `int` und `long` mit `0x`, `0X` und `#`, je eins darüber hinaus; kaputtes JSON (abgeschnitten, Komma am Ende, Text nach dem Wert), ungültiges UTF-8, kein Medientyp, `text/plain`, Formular, `application/json; charset=UTF-8`, `application/problem+json`, leerer Körper mit und ohne Medientyp.

Gemessen am Server und nachgebildet: HEAD an GET Routen 200 ohne Körper und ohne `Allow`; HEAD an POST Routen 405 ohne Körper mit `Allow: POST`; OPTIONS 200 ohne Körper mit `Allow` (GET Routen `GET,HEAD,OPTIONS`, POST Routen `OPTIONS,POST`, Laufroute `DELETE,GET,HEAD,OPTIONS`); andere Methoden 405 `request.method_not_allowed` mit den abgebildeten Methoden; Körper ohne JSON Medientyp 415 `request.unsupported_media_type`; leerer Körper ist kein Körper (Zusammenfassung 202, die übrigen Routen 400 aus ihrer eigenen Prüfung).

## H1, H2, H3

- H1: TASK-151 (BLOCKIERT, ohne Besitzer) mit dem Laufzeitbeleg aus TASK-149 und den Abnahmekriterien Laufzeitbeleg vor und nach, Test des normalen Schreibwegs, unveränderte Marken.
- H2: `run.py` wertet eine Gegenprobe nur als gefangen, wenn der erwartete Test der erste scheiternde ist; `F1-click-state-live` wählt seinen Test über ein Muster; `H1-merged-valid-but-changed` ergänzt den Größentest mit veränderter, weiterhin gültiger Rückgabe; neue Einträge T150-F1 bis T150-F6 und T150-H2. Die Schreibstellen erfasst `writeSites.test.ts` syntaktisch (siehe F1).
- H3: TODO.md (Übergabe von TASK-149, F3), Java Kommentare in `RequirementAssist`, `WikiAssist` und `AiController` und der Vertrag `ai.openapi.yaml` nennen die Reihenfolge Laufroute 200 mit `invalid`, Anforderung und Wiki 409, Bearbeitungsrecht und Archivstatus des Wikis zuerst.

## Befunde dieser Gegenprüfung, alle behoben

### S1: Eine 5xx Ablehnung eines Ports hätte als geänderte Quelle gegolten (Klasse F3)

`stillValid` fing `ApiProblemException` ohne Blick auf den Status ab. Heute wirft kein Lesepfad der Prüfung eine 5xx `ApiProblemException` (`ticket.busy` entsteht in der Webschicht), aber ein Port, der künftig etwa `image.storage_unavailable` wirft, hätte einen gültigen Vorschlag entwertet. Behoben: 5xx wird weitergeworfen. Kein Test kann diesen Weg heute auslösen; der Zweig ist eine Absicherung und in der Liste der Gegenproben nicht belegt.

### S2: Die Umstellung von `trim` hätte die Eingabe französischer Dezimalzahlen gebrochen (Klasse F5)

`parseDecimal` erkennt Sprachen, die mit Leerraum gruppieren, an `group.trim() === ''`; das Gruppenzeichen des Französischen ist U+202F, für Java kein Leerraum. Mit `strip` wäre „1 234,5“ nicht mehr lesbar gewesen (format.test.ts schlug fehl). Diese Stelle liest eine Eingabe im Browser und schickt dem Server eine Zahl; sie bleibt bei `trim` und steht mit Grund in der Liste der Ausnahmen.

### S3: Der Adapter des Testersatzes warf bei kaputtem JSON an jeder anderen Route (Klasse F6)

Außerhalb der KI Routen parste der Adapter einen JSON Körper ungeschützt; ein kaputter Körper brach die Anfrage im Adapter ab, statt 400 zu antworten. Behoben: 400 `request.invalid` wie der Konverter des Servers.

### S4: OPTIONS galt im Testersatz als unsichere Methode (Klasse F6)

Der Adapter verlangte für alles außer GET und HEAD das CSRF Token; `AuthenticationFilter` zählt OPTIONS und TRACE zu den sicheren Methoden. Behoben.

### S5: Eine 5xx oder Sperrkonflikt an Übernahme und Ergebnisroute war nicht belegt (Klasse F3)

Regel 3 nennt neben der Laufroute auch Übernahme und Ergebnisroute. Der Test der Dokumente prüft jetzt beide Routen mit 55P03, 40P01, 40001 (503) und XX000 (500) und danach die weiter gültige Antwort.

## Benannte Grenzen

- JSON Zahlen jenseits von 2^53 verlieren im Testersatz ihren genauen Wert; der Server liest sie exakt.
- Ziffern anderer Schriften folgen im Testersatz der Unicode Version von Node.js, auf dem Server der des JDK.
- Tomcat lehnt unkodierte eckige Klammern vor der Anmeldung ab, der Testersatz erst nach der Prüfung der Sitzung; mit Sitzung sind beide gleich.
- Der Testersatz bildet Methode, Medientyp und Körperbytes für die neun Routen der KI Unterstützung und die Laufroute nach. Die Routen der KI Verwaltung (`/api/v1/ai/admin/...`) und `/api/v1/ai/status` haben ihre Eingabewerte im Katalog aus F5, aber keine Transportfälle (HEAD, OPTIONS, Medientyp); ihr Körper wird wie bei allen übrigen Routen gelesen, kaputtes JSON ist 400.
- Die Absicherung gegen 5xx Ablehnungen in `stillValid` (S1) ist durch keinen Test auslösbar.
