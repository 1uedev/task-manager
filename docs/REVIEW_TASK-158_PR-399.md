# Codex-Prüfung von TASK-158 · PR #399

**Prüfstand** · 10. Dezember 2026, PR-Commit `002729b9443e6ac9ec8d70669866bb31a5765756` gegen `99e8d23`. GitHub führt PR #399 als übernommen. Der Baum des Squash-Commits `e8dc320` entspricht dem geprüften PR-Baum. Der einzige Diff unter `backend/src/main` ist der Kommentar zu `AiStore.configurationVector`. [PR #399](https://github.com/1uedev/task-manager/pull/399) · [Prüfauftrag im Aufgabenboard](../TODO.md#task-158-befunde-der-codex-prüfung-von-task-157-beheben) · [Vorprüfung TASK-157](REVIEW_TASK-157_PR-397.md)

**Empfehlung · Vor der fachlichen Abnahme nachbessern.** Die Fehlerpriorität bei fehlendem Bezugsobjekt bleibt offen. SQL-Aufzeichnung und Erkennung volatiler Funktionsaufrufe sind weiterhin lückenhaft. Die Konfigurations- und Entzugsmatrizen, der UTC-Tageswechsel und die geprüften Grenzen der Cursor- und Zahlenbindung tragen.

## Befunde

### F1 · Mittel · F3 und C1 lassen den vollständigen Ausfall der gespeicherten Bezüge aus

Die Matrix beschädigt einzelne Felder in `sources.references` oder ergänzt ein Feld. Sie lässt den Schlüssel `references` selbst sowie `"references": null` aus. Eine vorhandene, unverfallene Vorschlagszeile eines erfolgreichen Dokumentlaufs kann beide Zustände enthalten. Das Schema erzwingt `sources jsonb not null`, das innere Bezugsobjekt bleibt unbeschränkt. [Testmatrix](../backend/src/test/java/taskmanager/assist/AssistDocumentsApiTest.java#L2585) · [Vorschlagsschema](../backend/src/main/resources/db/migration/V0067__ai_baseline.sql#L130)

`RunService.load` extrahiert den Knoten, bevor es Konfiguration und `ai.use` prüft. Bei erreichter Quellenprüfung werfen beide Dokumentwächter für den fehlenden oder explizit leeren Knoten einen technischen Fehler. Bei vorgezogener Entwertung läuft der Wächter nicht. Die Leser der Übernahme und des Wiki-Ergebnisses geben für denselben Knoten `null` zurück. Dann fällt die Übernahme auf 409 mit dem Entwertungsgrund. Die Wiki-Route liefert bei weiterhin bearbeitbarem Wiki ebenfalls 409 mit diesem Grund. Die Zusage von 500 bei jedem Bruch gilt für diese Zustände daher nicht. [Laufabruf](../backend/src/main/java/taskmanager/ai/internal/RunService.java#L637) · [Übernahme](../backend/src/main/java/taskmanager/assist/internal/RequirementAssist.java#L178) · [Wiki-Ergebnis](../backend/src/main/java/taskmanager/assist/internal/WikiAssist.java#L156) · [Behandlung fehlender Knoten](../backend/src/main/java/taskmanager/assist/internal/StoredReferences.java#L22)

| Bezugsobjekt fehlt oder ist JSON-`null` | Laufabruf | Übernahme und Wiki-Ergebnis |
| --- | --- | --- |
| Ohne vorgezogene Entwertung | 500 | 500 |
| Konfiguration geändert, Objekt weiter lesbar und bearbeitbar | 200 `ai.configuration_changed` | 409 `ai.configuration_changed` |
| `ai.use` entzogen, Objekt weiter lesbar und bearbeitbar | 200 `ai.rights_changed` | 409 `ai.rights_changed` |

Die jeweils vier Kombinationen pro Dokumentdienst wurden mit den kompilierten PR-Klassen und einem nachgebildeten `AiRuns`-Anschluss geprüft. Mit fehlendem und mit explizit leerem Bezugsobjekt lieferten beide Dienste jeweils 409 mit dem vorgegebenen Entwertungsgrund. Die Werte für den allgemeinen Laufabruf folgen aus der Reihenfolge in `RunService.load`.

Beide Zustände für Anforderung, Wiki-Abschnitt und ganze Wiki-Fassung in die drei Durchläufe der Matrix aufnehmen. Die Behandlung einer vorhandenen Vorschlagszeile mit fehlenden Bezügen muss den in Regel 5 zugesagten technischen Fehler liefern. Den regulären Ablauf ohne Vorschlagszeile bei abgelaufenem Vorschlag separat belegen. [Vertragsaussage](../contracts/assist.openapi.yaml#L312) · [README](../backend/README.md#L782) · [Regel 5](../TODO.md#L473)

### F2 · Mittel · F2.3 und C3 lassen JDBC-Metadaten und Arrays SQL unbeobachtet ausführen

Der Metadaten-Proxy führt den eigentlichen Methodenaufruf aus und umhüllt erst danach sein Ergebnis. `DatabaseMetaData.getTables` ist im Test ausdrücklich erlaubt. Der im Prüfstand gebundene Treiber pgjdbc 42.7.13 ruft dabei `executeMetadataStatement` auf der unüberwachten Treiberverbindung auf. Erst `getStatement()` auf der fertigen Ergebnismenge wirft den erwarteten Fehler. Der Test und die zugeordnete Gegenprobe belegen damit die Kapselung des zurückgegebenen Statements. Eine Entscheidungsroute könnte die bereits gelesenen Metadaten verwenden, ohne dass der Lesebericht die ausgeführte Abfrage sieht. [Metadaten-Proxy](../backend/src/test/java/taskmanager/assist/HeldStatements.java#L291) · [Reihenfolge der Delegation](../backend/src/test/java/taskmanager/assist/HeldStatements.java#L495) · [Test](../backend/src/test/java/taskmanager/assist/HeldStatementsRecordingTest.java#L159)

`Connection.createArrayOf` gibt zusätzlich das echte JDBC-Array zurück. In einer lesenden Probe mit der unveränderten Aufzeichnung und pgjdbc 42.7.13 lieferte seine Ergebnismenge ein echtes `PgStatement`. Eine konstante Leseabfrage über dessen Verbindung lieferte 42. `HeldStatements.recordedReads()` blieb leer. Die Selbstprüfung führt Arrays ausdrücklich unter den erfassten Objekten. [Verbindungs-Proxy](../backend/src/test/java/taskmanager/assist/HeldStatements.java#L278) · [Selbstprüfung F2.3](REVIEW_TASK-158_SELF.md#f23-lesebericht-und-aufzeichnung)

SQL-ausführende Methoden ohne beobachtbare Delegation müssen vor dem Treiberaufruf scheitern, oder ihr SQL muss in derselben Aufzeichnung landen. JDBC-Arrays und ihre Ergebnismengen in denselben Schutz einbeziehen. Die fehlenden Nachweise am Aufruf von `getTables` selbst und am Rückweg über das Array festmachen.

### F3 · Mittel · F2.3 und C2 melden volatile Anwendungsfunktionen nur bei erfasster Namensschreibweise

Der Leser sammelt den Text direkt vor `(` und der Bericht sucht diesen Text in `pg_proc.proname`. Für einen Unicode-quotierten Funktionsnamen wie `U&"app\005fwrite"()` bleibt im Leser die Escape-Folge stehen. PostgreSQL löst sie zu `app_write` auf. Der JSON-Plan einer reinen Funktionsabfrage liefert weder eine Relation noch einen `ModifyTable`-Knoten, der die Lücke aufdeckt. Der für Tabellennamen benannte Unicode-Grenzfall kann bei Funktionen somit auch ohne Fehlerbericht durchlaufen. Gewöhnliche direkte volatile Funktionsaufrufe und `FROM`-Aufrufe deckt der neue Test ab. Die Prüfung signalisierter Funktionsaufrufe ist unabhängig von der bewusst ausgeklammerten Analyse ihres Funktionsrumpfs. [Tokenizer](../backend/src/test/java/taskmanager/assist/ReadsSql.java#L150) · [Funktionsnamen](../backend/src/test/java/taskmanager/assist/ReadsSql.java#L330) · [Katalogabfrage](../backend/src/test/java/taskmanager/assist/ReadsReport.java#L111) · [Funktionsproben](../backend/src/test/java/taskmanager/assist/ReadsReportFormsTest.java#L218)

Lesend bestätigt mit dem kompilierten Parser und PostgreSQL 18.6. Beim gewöhnlichen Namen `pg_notify` meldet der Parser `writes=true`, beim gleichbedeutenden Unicode-Namen `writes=false` und keine unbekannte Form. `EXPLAIN (FORMAT JSON)` meldet für diese Schreibweise nur einen `Result`-Knoten. Im Katalog steht der aufgelöste Name `pg_notify`. Die Funktion wurde dabei lediglich geplant.

Unicode-quotierte Namen servergleich auflösen oder als nicht unterstützte Form sichtbar ablehnen. Die Plan-Gegenprobe dafür mit einer volatilen Funktion im Ausdruck und als `FROM`-Eintrag absichern. Beim Ausweis der Reichweite zwischen syntaktisch erfassten Aufrufen und weiterer Funktionsauflösung, etwa über SQL-Operatoren, präzisieren.

## Hinweise

### H1 · Regel 7 und Regel 8 widersprechen der übergebenen Evidenz

Regel 7 verlangt noch Abschneiden, während Vertrag, Implementierung, Rohfälle und Übergabe übereinstimmend Rundung belegen. Regel 8 nennt 65 ältere Einträge. Das Manifest enthält 167 ältere aktive Einträge, 116 davon stehen in der Laufliste der berührten Bereiche. Die sieben `T157-C2-*` stimmen. Die beiden Regeltexte auf die tatsächlich geprüfte Bedeutung und die Zählungen der Übergabe bringen. [Regeln im Aufgabenboard](../TODO.md#L475) · [Selbstprüfung](REVIEW_TASK-158_SELF.md#h2-ergebnisliste-der-gegenproben)

### H2 · Die Vorzeichenrichtung des roten Cursorfalls und den UUID-Gleichstand präzisieren

Die Selbstprüfung beschreibt die roten Fälle `+1 ns` und `+499 ns` umgekehrt. Der alte Testersatz verglich den ungerundeten Cursor und schloss die neueste Zeile deshalb ein. Der Katalog erwartet bei derselben UUID nach der Rundung `firstIsNewest: false`. Die OpenAPI-Erklärung sollte für ihr Beispiel mit bis zu 499 Nanosekunden ausdrücklich dieselbe UUID voraussetzen. Bei gleich gerundeter Zeit und größerer Cursor-UUID bleibt die Zeile in der Seite. Das zeigt dieselbe Matrix mit maximaler UUID und den negativen Abständen bis einschließlich −500 ns. [Alter Tupelvergleich](https://github.com/1uedev/task-manager/blob/99e8d23a39581729cecd08dcc2bb279fe07a6cfe/frontend/tests/browser/backend.mjs#L3982) · [Rohfälle](../contracts/cases/assist-inputs.json#L801) · [Selbstprüfung](REVIEW_TASK-158_SELF.md#rot-auf-main) · [OpenAPI](../contracts/ai.openapi.yaml#L585)

### H3 · Der Formenkatalog und zwei Aussagen zur Aufzeichnung sind im Autorbericht veraltet

Der finale Katalog enthält 82 Formen mit je sechs Varianten, also 492 Kombinationen. Die Angabe von 60 Formen und 360 Anweisungen beschreibt den Stand vor den 22 zusätzlichen Formen. Die Tabelle nennt im früheren Aufzeichnungsabschnitt außerdem fünf Tests und eine Verweigerung von `Statement.getConnection()`. Am PR-Stand umfasst die Klasse neun Tests, und `getConnection()` liefert eine erneut umhüllte Verbindung. Die Selbstprüfung sollte den Stand der Aussagen in diesen Tabellenzeilen ankoppeln. [Formenkatalog](../backend/src/test/java/taskmanager/assist/ReadsReportFormsTest.java#L65) · [Aufzeichnung](../backend/src/test/java/taskmanager/assist/HeldStatements.java#L379) · [Selbstprüfung F2.3](REVIEW_TASK-158_SELF.md#f23-lesebericht-und-aufzeichnung)

## Gegenprüfung der Regeln und Nachweise

### Regel 2 und F2.1 · Konfigurationsvektor

Beide Klassen verwenden `ConfigurationChanges` mit fünf Änderungen an sechs Haltepunkten. Ticketzusammenfassung, Mail- und Portalentwurf ergeben 90 Kombinationen. Anforderung und Wiki ergeben 60. Der Test erwartet bis zur letzten Vektorabfrage 409 und nach ihr 202 mit gespeichertem Fehler. Er kontrolliert jeweils eine zusätzliche Laufzeile des Objekts, einen fehlenden Vorschlag und einen unveränderten Aufrufzähler des Anbieters. Die Gleichzustandsprobe erhöht gezielt nur die Zuordnungsversion. Der Verwaltungstest bindet das Entfernen eines zugeordneten Zugangs und beim erneuten Speichern die gleiche Entwurfsnummer mit um eins höherer Revision. Beim Verwerfen bleibt die höchste Nummer gleich. Die SQL-Abfrage lässt den verworfenen Entwurf durch den Zustandsfilter aus dem Vektor für den Probelauf fallen. Der Vertrag nennt die letzte Prüfung im Ausführer als Grenze für die Aussage zum Anbieteraufruf. [Katalog](../backend/src/test/java/taskmanager/assist/ConfigurationChanges.java#L13) · [Ticketmatrix](../backend/src/test/java/taskmanager/assist/AssistApiTest.java#L1476) · [Dokumentmatrix](../backend/src/test/java/taskmanager/assist/AssistDocumentsApiTest.java#L2347) · [Verwaltungsrouten](../backend/src/test/java/taskmanager/ai/AiApiTest.java#L1383) · [Vertragsgrenze](../contracts/assist.openapi.yaml#L122)

### Regel 3 und F2.2 · Sperrgraph und konkrete Inhalte

`labelled` setzt `application_name` in der Transaktion der Aktion. Die Abfrage beginnt bei dieser Bezeichnung in derselben Datenbank und folgt rekursiv `pg_blocking_pids` bis zur PID des Halters. Der Sperrgraphtest unterscheidet den unbeteiligten Wartenden von der eigentlichen Aktion und belegt die indirekte Wartekette. Der zweite Test benutzt `labelled` und beobachtet das Rücksetzen nach Ende der Transaktion. Die späten Fälle prüfen den Modelltext zusätzlich zur ungestörten Antwort. Das umfasst Ticketzusammenfassung, Mail- und Portalentwurf, beide Dokument-Laufabrufe, den Titelvorschlag der Anforderungsübernahme und beim Wiki-Ergebnis die erwarteten Textpassagen auf der ursprünglichen und der überarbeiteten Seite. Die gesamte Wiki-Fassung geht in den Vergleich mit der ungestörten Antwort ein. [Sperrgraph](../backend/src/test/java/taskmanager/assist/HeldStatements.java#L114) · [Sperrgraphtests](../backend/src/test/java/taskmanager/assist/HeldStatementsLockTest.java) · [Dokumentinhalte](../backend/src/test/java/taskmanager/assist/AssistDocumentsApiTest.java#L2273) · [Ticketinhalte](../backend/src/test/java/taskmanager/assist/AssistApiTest.java#L1312)

### Regel 4 und F2.3 · Lesebericht, Plan und Aufzeichnung

Die 82 Formfälle in sechs Schreibweisen erfassen die vom Vorbericht benannten Formen, einschließlich Kommalisten nach `JOIN … ON`, schemagebundener Tabellen mit gleichnamigem CTE und `WITH … SELECT … INTO`. Hinzu kommen unter anderem `MERGE`, Unterabfragen, `LATERAL`, `ONLY`, Funktionen in `FROM` sowie Sequenz- und Large-Object-Funktionen. `decided` meldet `UnknownForm` als Fehler. Der unabhängige PostgreSQL-Plan deckt fehlende Relationen und unplannbare Abfragen auf, einschließlich separat getesteter Abweichungen. Die Planprüfung akzeptiert zusätzliche Textrelationen, weil der Optimierer Planrelationen entfernen kann. Inhalte von Funktionen und Sichten bilden die erklärte Grenze. [Formenkatalog](../backend/src/test/java/taskmanager/assist/ReadsReportFormsTest.java#L65) · [Plangegenprobe](../backend/src/test/java/taskmanager/assist/ReadsReport.java#L65) · [Planleser](../backend/src/test/java/taskmanager/assist/PlannerTables.java)

Die neun Aufzeichnungstests tragen für direkte, vorbereitete und aufrufbare Statements, beide Batchpfade, serverseitig abgelehnte Statements, Builder-Verbindungen, Rückwege über Ergebnismengen und Metadaten sowie das Verbot von `unwrap` während der Aufzeichnung. F2 und F3 oben begrenzen die weitergehenden Aussagen aus C2 und C3. [Aufzeichnungstests](../backend/src/test/java/taskmanager/assist/HeldStatementsRecordingTest.java)

### Regel 5 und F3 des Vorberichts · Fehlerpriorität und weitere Routen

Für die in der Matrix aufgeführten Brüche stimmen Vertrag, README und Selbstprüfung. `version: null` an der aktuellen Revision ergibt an der Anforderung auch nach Konfigurationswechsel oder Verlust von `ai.use` bei der Übernahme 500. Der allgemeine Laufabruf liefert in diesen kombinierten Fällen 200 mit dem Grund. Die wohlgeformte Revision 999 liefert bei erreichter Quellenprüfung 500, weil `requirement.revision_not_found` außerhalb von `REQUIREMENT_REFUSALS` liegt. Wird der Wächter wegen der vorgezogenen Entwertung übersprungen, liefert die Übernahme 412 `requirement.version_conflict`. Beide Wiki-Varianten sind unter beiden Entwertungen mit den aufgelisteten Brüchen geprüft. F1 oben benennt die fehlende Variante. [Dokumentmatrix](../backend/src/test/java/taskmanager/assist/AssistDocumentsApiTest.java#L2572) · [Anforderungswächter](../backend/src/main/java/taskmanager/assist/internal/RequirementAssist.java#L222) · [Vertrag](../contracts/assist.openapi.yaml#L312)

Die Quersuche über die HTTP-Routen, `AiRuns.suggestion`, `AiStore.suggestion` und die Wächter ergibt keine dritte Route mit strenger Bezugsprüfung vor der Ausgabe der Entwertung. `GET /ai/runs/{id}` liest das gespeicherte JSON und extrahiert `references` bereits vorher, ruft die fachlich strenge Prüfung aber erst nach Konfiguration und `ai.use` auf. Die einzigen Aufrufer von `AiRuns.suggestion` sind Übernahme und Wiki-Ergebnis. Abbruch und Admin-Protokoll arbeiten mit Laufzeilen. Die Prüfung im Wiki-Worker verwendet die Bezüge des Ausführungsplans und ist keine Leseroute für den gespeicherten Vorschlag. [Allgemeiner Abruf und Abbruch](../backend/src/main/java/taskmanager/ai/internal/RunService.java#L618) · [Übernahme](../backend/src/main/java/taskmanager/assist/internal/RequirementAssist.java#L176) · [Wiki-Ergebnis](../backend/src/main/java/taskmanager/assist/internal/WikiAssist.java#L154)

### Regel 6 und F4 · UTC-Tageswechsel und `lockLive`

Die Testdaten liegen am UTC-Tagesbeginn und eine Mikrosekunde davor. Die beiden Prozessuhrverschiebungen um −23 und +23 Stunden decken den jeweils möglichen anderen UTC-Tag ab. Der Test prüft Eintages- und Zweitagesstatistik, persönliche und betriebliche Anzeige in `countToday` sowie die Ablehnung eines weiteren Starts an der Tagesgrenze. Die Zeitwerte der Testläufe werden in `finally` zurückgesetzt. Der `lockLive`-Nachweis im Testkommentar gilt dem gemeinsamen Helfer über Ergebnis und Abbruch. Die weiteren Aufrufer und Schreibstellen sind separat in den älteren Gegenproben benannt. [UTC-Test](../backend/src/test/java/taskmanager/ai/AiApiTest.java#L1187) · [`lockLive`-Test](../backend/src/test/java/taskmanager/ai/AiApiTest.java#L1343)

### Regel 7 und F6 · `before`, `limit` und große `long`

Der Server vergleicht `(started_at, id)` strikt vor der Position und bindet `Timestamp.from(beforeAt)`. Katalog und Testersatz stimmen für +0, +1, +499, +500, +999 und +1000 Nanosekunden sowie −1, −500 und −501 Nanosekunden überein. Die negativen Offsets und die maximale UUID prüfen zusätzlich die Gleichheitsseite des Tupelvergleichs. Vertrag und README nennen dieselbe Cursorform, denselben Zeitraum und die Rundung auf Mikrosekunden sowie Standard 50 und Klemmung auf 1 bis 200 im `int`-Wertebereich. Der Binder liest und übergibt 9007199254740992 und 9007199254740993 als verschiedene `BigInt`-Werte. Der Routentest belegt für dieselbe gespeicherte Version einen akzeptierten Start und für den Nachbarwert 412. [Serververgleich](../backend/src/main/java/taskmanager/ai/internal/AiStore.java#L370) · [Rohfallkatalog](../contracts/cases/assist-inputs.json) · [Testersatz](../frontend/tests/browser/backend.mjs#L3982) · [Binder](../frontend/tests/browser/springBinding.mjs#L485) · [Browsertest](../frontend/tests/browser/assist-cases.test.mjs#L724) · [Vertrag](../contracts/ai.openapi.yaml#L579)

### Regeln 1 und 8 und H2 des Vorberichts · Autorennachweise und Gegenproben

Das Manifest enthält 215 aktive Einträge, darunter 48 `T158-*` und 167 ältere. Am Stand `191443c` waren es 31 `T158-*`. Die 17 weiteren passen zur getrennten Prüfung. In `retired` stehen 14 IDs insgesamt, darunter die drei durch TASK-158 ersetzten `T157-F2-reads-comma-list`, `T157-F2-reads-write-cte` und `T157-H3-waiting-anyone`. Die drei sind aus den aktiven Einträgen entfernt. Alle 48 neuen und 116 älteren vom Autor gemeldeten IDs samt zuerst fehlgeschlagenem Test passen zum Manifest. Die 116 entsprechen den aktiven Alteinträgen mit Selektor für die in der Selbstprüfung genannten Klassen und `assist-cases.test.mjs`. Sieben Einträge gehören zu `T157-C2-*`. Der Bericht weist rote Läufe auf dem früheren Stand sowie auf `191443c` aus und benennt die Klassen, die nach der getrennten Prüfung wiederholt wurden. Die roten Läufe und die Mutationsausführungen sind Autorennachweise. [Manifest](../tools/mutations/manifest.json) · [Ergebnislisten](REVIEW_TASK-158_SELF.md#gegenproben) · [Rote Läufe](REVIEW_TASK-158_SELF.md#rot-auf-main)

Die Gegenproben wurden im Review lesend geprüft. Die 48 Ersetzungen greifen an den benannten Pfaden an. Die ausgewählten Tests haben jeweils eine passende Beobachtung, etwa die Grenze der Konfigurationsprüfung, die PID und Kette, gelesene Relationen oder Fehlermeldungen, den konkreten Modelltext, Status und Entwertungsgrund, Datenbanktag oder Cursorposition. Insbesondere führt `{}` in der Anforderungsübernahme trotz vorhandener Antwort zum Inhaltsfehler, und beim Wiki fällt die Vertauschung von `original` und `revised` auf dem Vergleich mit dem Modelltext auf. `T158-F2.3-metadata-result-set-refused` prüft gezielt die Verweigerung von `getStatement`. Die unbeobachtete Metadatenabfrage selbst sowie die Varianten in F1 und F3 liegen außerhalb der getesteten Ersetzungen. [Manifest](../tools/mutations/manifest.json) · [Modellinhalt im Dokumenttest](../backend/src/test/java/taskmanager/assist/AssistDocumentsApiTest.java#L2273)

### Getrennte Claude-Prüfung · C1 bis C4 und H1 bis H6

C1 schließt die zuvor ausgelassene Wiki-Route und die Kombinationen für die aufgelisteten Feldbrüche ein. F1 zeigt den fehlenden Fall des ganzen Bezugsobjekts. C2 erkennt die aufgeführten schreibenden Funktionen als `FROM`-Einträge und gewöhnliche volatile Anwendungsfunktionen. F3 zeigt die Grenze der behaupteten Erkennung. C3 schließt die bis dahin fehlenden Objekt-Rückwege und verweigerte SQL-Ausführungen ein. F2 zeigt die Lücke vor Rückgabe der Metadaten-Ergebnismenge. C4 ist mit den erwarteten Modellinhalten über alle sieben Pfade belegt. H1 erweitert den Formenkatalog und benennt Parsergrenzen. H2 dokumentiert die nachgewiesenen roten Werkzeugläufe. H3 prüft Nummer und Revision des Entwurfs, H4 die Laufzeilenzahl, H5 die transaktionslokale Kennung und H6 die negativen Nanosekundenabstände. [Claude-Prüfung](REVIEW_TASK-158_CLAUDE.md) · [Nacharbeit](REVIEW_TASK-158_SELF.md#getrennte-prüfung)

## Prüfungen

### Backend-Vollsuite

Die Maven-Vollsuite lief auf `002729b` mit Java 25.0.4.1 und einer frischen lokalen PostgreSQL-18.6-Testinstanz. Unter Windows bestanden 926 von 927 Tests, ohne übersprungene Tests. `FileSystemStorageTest.storedContentIsReadableForTheGroupOfTheApplicationOnly` endete bei der Abfrage der POSIX-Dateirechte mit `UnsupportedOperationException`. Die separat auf dem POSIX-Dateisystem in Debian-WSL ausgeführte Klasse bestand mit 10 von 10 Tests. Der erste Backend-Anlauf wurde wegen des fehlenden nichtleeren Testpassworts abgebrochen und mit einer frischen Instanz und korrigierter Testkonfiguration wiederholt. [Dateirechteprüfung](../backend/src/test/java/taskmanager/files/internal/FileSystemStorageTest.java#L65)

Die zehn im Prüfauftrag genannten Klassen bestanden vollständig mit zusammen 145 Tests. `AiApiTest` 44, `AssistApiTest` 26, `AssistDocumentsApiTest` 34, `ReadsReportTest` 15, `ReadsReportFormsTest` 3, `HeldStatementsRecordingTest` 9, `HeldStatementsLockTest` 2, `StoredReferencesTest` 8, `PortAnswersAtTheCheckTest` 3 und `AiRecordsPageTest` 1.

### Frontend-Verify

`npm run verify` erfolgreich. 163 Tests bestanden. Typgenerierung, Typprüfung und Produktionsbuild waren erfolgreich.

### Browser-Vollsuite

`npm run test:browser` erfolgreich mit Chrome. 435 Tests in 65 Suiten bestanden, keine übersprungen.

### Repository-Prüfung

`python3 scripts/validate_repository.py` und `git diff --check 99e8d23...HEAD` erfolgreich. `python3 tools/mutations/run.py --check` hat 215 Einträge validiert.

### Aufgabenboard-Prüfung

`python3 scripts/task_board.py --check` erfolgreich. Die erzeugte Aufgabenübersicht ist aktuell. Inhaltliche Abweichungen der Regeltexte stehen in H1.

### Python-Vollsuite

`python3 -m unittest discover -s tests -v` in Debian-WSL mit `jq` und Compose-CLI erfolgreich. Alle 191 Tests bestanden, einschließlich der zwei Compose-Fälle, die im ersten Lauf übersprungen wurden.

### GitHub CI

Am geprüften Commit sind Backend, Frontend, Repository-Checks, Qualification und Image erfolgreich. [Backend](https://github.com/1uedev/task-manager/actions/runs/48404328329/job/148662291074) · [Frontend](https://github.com/1uedev/task-manager/actions/runs/48404328456/job/148662291730) · [Repository-Checks](https://github.com/1uedev/task-manager/actions/runs/48404328533/job/148662292936) · [Qualification](https://github.com/1uedev/task-manager/actions/runs/48404328572/job/148662292270) · [Image](https://github.com/1uedev/task-manager/actions/runs/48404328365/job/148662292619)

## Abnahmekriterien

| Kriterium | Ergebnis |
| --- | --- |
| 1 · Behebung nach Regel und Vorher-/Nachher-Nachweis | Für die belegten Fälle nachvollziehbar. F1 bis F3 bleiben offen, die Hinweise H1 bis H3 präzisieren die Übergabe. |
| 2 · Klassen, Browser, Repository und Gegenproben | CI erfolgreich. Die zehn auftragsrelevanten Backend-Klassen, Frontend, Browser und Repository bestanden lokal. In der Windows-Backend-Vollsuite scheiterte die POSIX-Dateirechteabfrage. Die betreffende Klasse bestand unter WSL. Die Mutationsläufe sind durch den Autor dokumentiert und wurden für dieses Review lesend geprüft. |
| 3 · Jede Befundklasse mit allen Wegen und Varianten geschlossen | Offen. Die vollständige Abwesenheit des Bezugsobjekts, interne Metadatenabfragen und der Array-Rückweg sowie die volatile Funktionsauflösung fehlen. |
| 4 · Selbstprüfung und getrennte Claude-Prüfung samt Behebungen | Beide Berichte vorhanden. Die Abdeckung der Nacharbeit zu C1, C2 und C3 bleibt unvollständig. |
