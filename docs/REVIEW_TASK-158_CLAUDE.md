# Getrennte Claude Prüfung von TASK-158 · vor dem Ergebnis PR

Stand: Branch `claude/project-thread-1shuz2`, Commit 191443c, 9. Dezember 2026. Lesend gegen docs/REVIEW_TASK-157_PR-397.md (F2.1, F2.2, F2.3, F3, F4, F6, H2) und TASK-158 in TODO.md (Regeln 1 bis 8). docs/REVIEW_TASK-158_SELF.md wurde gegengelesen, nicht als Beleg übernommen. Am Branch wurde nichts geändert. Gezielt gelaufen sind nur die Klassen der neuen Werkzeuge, drei Browserfälle und eigene Proben in einem getrennten Arbeitsbaum gegen PostgreSQL 16 (Abschnitt „Proben“). Keine Vollsuiten, keine Mutationsläufe.

## Ergebnis

Nachbessern vor dem Ergebnis PR. Die Hauptteile tragen: die Konfigurationsmatrix (fünf Arten, sechs Haltepunkte, beide Klassen), der an die Aktion gebundene Sperrbeweis, der neue SQL Leser für alle im Codex Bericht genannten Formen, das Runden von `before` und die exakte Übergabe großer `long`. Vier Befunde bleiben, zwei davon mit ausgeführter Probe belegt:

- **C1 (F3):** Die Ergebnisroute des Wikis hat dieselbe Abweichung wie die Übernahme der Anforderung. Die Aussage „die einzige Ausnahme“ in Vertrag, README, Selbstprüfung und Regel 5 stimmt nicht. Probe belegt.
- **C2 (F2.3):** Eine schreibende Funktion als Eintrag der `FROM` Liste (`select * from nextval('s')`) erkennt der Leser nicht als Schreiben, und der Plan zeigt keinen `ModifyTable`. Die Lücke ist still. Probe belegt.
- **C3 (F2.3):** Die Aufzeichnung lässt drei Umwege über echte JDBC Objekte offen und zeichnet fehlgeschlagene Ausführungen nicht auf. Probe belegt.
- **C4 (F2.2):** Die Schwäche aus S3 (ein falscher Inhalt ist mit sich selbst gleich) ist nur an Übernahme und Wiki Ergebnis behoben, nicht an den späten Laufabrufen der fünf übrigen Pfade.

## Befunde

### C1 · Mittel · F3: Auch das Wiki Ergebnis weicht bei kombinierter Entwertung vom Laufabruf ab, die Regel nennt nur die Übernahme

`WikiAssist.resultIn` liest die gespeicherten Bezüge streng (`references(suggestion.references())`, Zeile 170), bevor es `suggestion.content() == null` prüft. `RunService.load` gibt bei geänderter Konfiguration (Zeile 650) und bei verlorenem `ai.use` (Zeile 655) früh zurück, bevor ein Wächter läuft. Damit gilt für das Wiki dasselbe wie für die Anforderung: Laufabruf 200 mit Grund, Ergebnisroute 500.

Probe (eigener Test im getrennten Arbeitsbaum, Wiki Lauf und Anforderungsprüfung fertig, danach Zuordnungsversion beider Anwendungsfälle erhöht, je Bruch der Bezüge Laufabruf und zweite Route):

| Lauf | Bruch | Laufabruf | Zweite Route |
| --- | --- | --- | --- |
| Wiki | `fingerprint` = 7 | 200 `ai.configuration_changed` | Ergebnis 500 |
| Wiki | `placeholders` entfernt | 200 `ai.configuration_changed` | Ergebnis 500 |
| Wiki | `language` = "fr" | 200 `ai.configuration_changed` | Ergebnis 500 |
| Anforderung | `digest` = "abc" | 200 `ai.configuration_changed` | Übernahme 500 |
| Anforderung | `revision` entfernt | 200 `ai.configuration_changed` | Übernahme 500 |
| Anforderung | `revision` = 0 | 200 `ai.configuration_changed` | Übernahme 500 |
| Anforderung | `revision` = 2 (über der aktuellen) | 200 `ai.configuration_changed` | Übernahme 412 `requirement.version_conflict` |

Folgen:

1. `assist.openapi.yaml` („Das ist die einzige Ausnahme von der Gleichheit beider Routen“), README F3 („Die einzige Ausnahme … die Übernahme liest die Bezüge zuerst streng“), Selbstprüfung („einzige Ausnahme von der Gleichheit beider Routen“) und Regel 5 nennen nur die Übernahme. Die Ergebnisroute des Wikis ist eine zweite Stelle derselben Klasse.
2. Belegt sind die kombinierten Fälle nur für zwei Brüche (`version: null`, `revision: 999`) und nur an der Anforderung. Die übrigen etwa zwanzig Brüche der Schleife in `storedReferencesOfADocumentThatCannotBeReadAreATechnicalError` und alle Brüche des Wikis laufen nicht mit vorgezogener Entwertung. Das Verhalten stimmt heute mit der Aussage „die Übernahme liest streng“ überein, ist aber ungesichert.
3. Der Vertragssatz „fehlende oder anders beschädigte Schlüssel sind überall 500“ ist für den Laufabruf falsch, sobald eine Entwertung vorgezogen ist (dort 200 mit Grund, siehe Tabelle). Gemeint ist „an der Übernahme und am Wiki Ergebnis immer 500, am Laufabruf 500, sobald die Prüfung der Quellen erreicht wird“.

Vorschlag: Regel, Vertrag und README nennen beide Routen. Die Schleife der Brüche läuft für Anforderung und Wiki zusätzlich mit vorgezogener Entwertung (Konfiguration und `ai.use`), mit erwarteter Antwort je Bruch und Route. Dazu eine Gegenprobe, die in `WikiAssist.resultIn` die strenge Lesung hinter die Prüfung von `content` schiebt.

### C2 · Mittel · F2.3: Eine schreibende Funktion als Eintrag der FROM Liste ist für Leser und Plan unsichtbar

`ReadsSql.scan` setzt `writes` für `nextval`, `setval` und `pg_notify` nur, wenn das Wort im durchsuchten Bereich vor einer Klammer steht. Steht die Funktion als Tabelleneintrag, liest `primary` den Namen über `nameParts` und durchsucht danach nur die Argumente. Das Wort selbst prüft niemand.

Probe (`ReadsSql.safely` und `PlannerTables.of` gegen PostgreSQL 16):

| Anweisung | Lesung | Plan |
| --- | --- | --- |
| `select * from nextval('sq')` | QUERY [], writes=false | [], kein ModifyTable |
| `select * from t1, setval('sq', 5) v` | QUERY [t1], writes=false | [t1], kein ModifyTable |
| `select * from t1 where id = nextval('sq')` | writes=true | (zum Vergleich richtig) |

Weil der Plan kein Schreiben zeigt, fangen weder `ReadsReportFormsTest` noch `againstThePlanner` noch die Regel „a snapshot writes“ in `decided` diese Form. Das ist genau die stille Lücke, die Regel 4 ausschließen soll („oder machen jede nicht erkannte Form im Bericht als Fehler sichtbar“). Die Formenliste enthält keine Funktion mit Nebenwirkung, weder im Ausdruck noch in `FROM`. Den Fall im Ausdruck deckt nur `ReadsReportTest` ab.

Zur benannten Grenze („Inhalt von Funktionen“): In der Datenbank gibt es schreibende Funktionen (`files_purge_hold_begin` und `files_purge_hold_end` aus V0071). Ein `select files_purge_hold_begin('x')` läse der Bericht als reine Abfrage ohne Schreiben. Der Satz der Selbstprüfung „es gibt keine schreibende Funktion im Pfad“ ist nicht durch einen Test belegt. Das README sagt, die Gegenprobe am Plan melde Funktionen dort, wo der Plan eine Tabelle zeigt. Bei Funktionen zeigt der Plan aber nie eine Tabelle.

Vorschlag: In `primary` den letzten Namensteil einer Funktion gegen `SIDE_EFFECTS` prüfen. Die Formen `from nextval(...)`, `from t, setval(...) v` und `from lateral nextval(...)` als `write` in `ReadsReportFormsTest` aufnehmen, dazu eine Gegenprobe. Für die Grenze eignet sich die Regel, dass jeder Aufruf einer Funktion außerhalb von `pg_catalog` (Nachschlagen in `pg_proc` über die Verbindung des Plans) im Bericht als unbekannte Form gilt, oder ein Test, der die Abwesenheit solcher Aufrufe in den echten Läufen belegt.

### C3 · Mittel bis niedrig · F2.3: Die Aufzeichnung lässt Umwege offen und zeichnet fehlgeschlagene Ausführungen nicht auf

`HeldStatements` umhüllt Datenquelle, Verbindung und Statements. `ResultSet` und `DatabaseMetaData` bleiben die echten Objekte, und über sie kommt man an die echte Verbindung und das echte Statement. Probe (die Datenquelle durch `postProcessAfterInitialization` umhüllt, Aufzeichnung an):

```
r.getStatement().getConnection().createStatement().execute("select 'via resultset'")
c.getMetaData().getConnection().createStatement().execute("select 'via metadata'")
s.getResultSet().getStatement().execute("select 'via getResultSet'")
c.prepareStatement("select 1/0").executeQuery()   // wirft
aufgezeichnet: [select 1, select 2]
```

Alle drei Umwege laufen ungesehen, ohne die Ablehnung, die `unwrap` erhält. Die Ausführung, die mit einem Fehler endet, fehlt ebenfalls, weil `proxy` die Ausnahme vor `after.apply` weiterwirft. Ein abgelehnter Schreibversuch im Schnappschuss stünde damit nicht im Bericht. README („erfasst jede Ausführung“) und die Klassenbeschreibung („every way a statement can run is seen while recording“) sagen mehr, als gilt. Dieselbe Klasse wurde für den Testwrapper der Git Prüfung in TASK-122 bis TASK-124 grundsätzlich geschlossen (jedes ausgegebene JDBC Objekt beobachtet oder abgelehnt).

Kleinigkeit in der Selbstprüfung, Tabelle F2.3: „Umwege über `getConnection()` eines Statements sind während der Aufzeichnung ein sichtbarer Fehler“. Der Code umhüllt die Verbindung erneut und zeichnet auf, abgelehnt wird nur `unwrap`. Das README beschreibt es richtig.

Vorschlag: `ResultSet` (aus `executeQuery`, `getResultSet`, `getGeneratedKeys`) und `DatabaseMetaData` ebenfalls umhüllen, sodass `getStatement` und `getConnection` die beobachteten Objekte liefern. Die Ausführung vor dem Aufruf des echten Objekts aufzeichnen, damit auch die fehlgeschlagene im Bericht steht. Je Weg ein Fall in `HeldStatementsRecordingTest` mit Gegenprobe.

### C4 · Mittel bis niedrig · F2.2: Der späte Inhalt der Laufabrufe ist nur mit sich selbst verglichen

S3 der Selbstprüfung hat richtig erkannt, dass ein falscher Inhalt mit der ungestörten Antwort desselben Codes gleich ist. Deshalb vergleicht `knownContent` den späten Inhalt zusätzlich mit dem Text des Modells. Das gilt aber nur für `review takeover` und `wiki result`. Für `review check` und `wiki check` gibt `knownContent` `null` zurück. In der Ticketklasse (`AssistApiTest.withdrawn`, Zusammenfassung, Mail- und Portalentwurf mit Laufabruf in der späten Phase) zählt allein `content.equals(undisturbed)`. Damit belegen fünf von sieben späten Pfaden die Aussage „der Inhalt seines einen Standes“ weiterhin nur durch Gleichheit mit sich selbst. Eine Änderung, die im Laufabruf etwa einen leeren oder vertauschten Inhalt liefert, bliebe in der Entzugsmatrix grün. Andere Tests würden sie möglicherweise fangen, aber nicht die Matrix, die diese Aussage trägt. Codex nannte nur die beiden Routen, die Klasse sind aber alle späten Antworten.

Vorschlag: `knownContent` auch für die beiden Laufabrufe der Dokumente (Befund und Abschnitt aus `REVIEW` und der Wiki Antwort) und in der Ticketklasse gegen `SUMMARY` und `DRAFT` des Testmodells. Dazu je eine Gegenprobe, die im Laufabruf den Inhalt leert oder vertauscht.

## Hinweise

- **H1 · Formenkatalog.** Meine Probe mit 59 weiteren Formen ergab außer C2 keine stille Lücke. `ON CONFLICT … DO UPDATE SET x = (select …)`, `RETURNING (select …)`, `MERGE` mit `update` und `insert`, Fensterfunktionen mit `WINDOW`, `IS DISTINCT FROM` in einer Joinbedingung vor einer Kommaliste, `VALUES` mit Unterabfrage, `EXISTS (TABLE t)`, `ROWS FROM`, `FOR NO KEY UPDATE`, `E'…\'…'` und `overriding system value` liest der Leser wie der Plan. Laut, aber falsch: `WITH RECURSIVE … CYCLE id SET c USING path` liest `path` als Tabelle (der Plan widerspricht), `U&"t1"` wird als `u` gelesen, `substring((select …) from 2)` und `order by x using <` sind `UnknownForm`. Nichts davon kommt im Code vor. Die korrekt gelesenen Formen fehlen aber im festen Katalog von `ReadsReportFormsTest` und sind damit gegen spätere Änderungen am Leser nicht gesichert. Empfehlung: aufnehmen, die lauten Fehlformen als benannte Grenze nennen.
- **H2 · Rot auf main für F2.3.** Regel 1 verlangt den roten Lauf in der Übergabe. Die Tabelle „Rot auf main“ nennt F2.1 bis F4 und F6 steht in seinem Abschnitt, aber für F2.3 (Formentest gegen den alten Musterleser, Aufzeichnungstests gegen den alten Wrapper) steht kein roter Lauf.
- **H3 · Entwurf erneut speichern.** `everyAdministrationRouteThatChangesTheConfigurationMovesTheVectorAndNoReadDoes` behauptet „nächste Revision, kein neuer Entwurf“, prüft aber weder die gleiche Nummer noch die erhöhte Revision. Zwei Assertions würden das festhalten.
- **H4 · Zeilenzahl der Konfigurationsmatrix.** Beide Klassen prüfen `count(*) … state <> 'refused'` gleich 0 oder 1. Dass eine 409 genau einen Verweigerungseintrag hinterlässt, prüfen sie nicht. Für „die Zahl der Ausführungen des Objekts“ wäre der Vergleich der Gesamtzahl vorher und nachher genauer.
- **H5 · Bezeichnung im Sperrtest.** `HeldStatementsLockTest` setzt die Bezeichnung mit `set application_name` für die Sitzung, `HeldStatements.labelled` dagegen mit `set_config(…, true)` nur für die Transaktion. Dass auch diese Form in `pg_stat_activity` erscheint, belegen nur die späten Fälle der Matrizen. Ein Fall im Sperrtest mit `labelled` selbst würde den Weg der Matrizen direkt beweisen.
- **H6 · `before` in Gegenrichtung.** Der Katalog hat +0 bis +1000 Nanosekunden. Die Formel des Testersatzes stimmt auch für negative Abstände und vor 1970 (siehe Proben), aber Fälle mit −1, −500 und −501 Nanosekunden fehlen.

## Was trägt (geprüft)

- **F2.1:** `ConfigurationChanges` mit fünf Arten und sechs Haltepunkten läuft in beiden Klassen mit denselben Assertions (409 oder 202 mit spätem `failed`, keine Ausführung außer Verweigerungen, kein Vorschlag, Modell sieht nichts). Der Verwaltungstest enthält „remove access“ (zweites Setup mit zugeordnetem Modell) und „save the existing draft again“. Der Vertragswortlaut begrenzt die Garantie auf die letzte Prüfung im Ausführer. Das Verwerfen über den Zustand ist in README, Test und Beschreibung genannt.
- **F2.2 Sperrgraph:** Die rekursive Kette über `pg_blocking_pids` ab dem Backend mit der Bezeichnung der Aktion trifft nur die Aktion. Der Sperrtest deckt den fremden Halter, einen anderen Wartenden am selben Halter, die Aktion ohne Warten und die Aktion hinter einem anderen Wartenden ab. Lokal grün.
- **F2.3 Leser:** Alle im Codex Bericht genannten Formen sind im Katalog und lokal grün (`ReadsReportFormsTest` 2, `ReadsReportTest` 15, `HeldStatementsRecordingTest` 5, `HeldStatementsLockTest` 1, PostgreSQL 16). `againstThePlanner` läuft an beiden echten Lesetests. `decided` scheitert bei einer unbekannten Form, bevor der Rest gezählt wird.
- **F3:** Das Verhalten an der Anforderung stimmt mit der neuen Tabelle überein, auch Fall 999 mit 500 am Laufabruf und 412 nur bei übersprungenem Wächter (Probe, Zeile `revision = 2`). Offen ist nur C1.
- **F4:** Der Test mit ±23 Stunden trifft zu jeder Tageszeit mindestens einmal einen anderen UTC Tag. Die beiden verschobenen Läufe werden zurückgesetzt (S5).
- **F6:** pgjdbc rundet ab 500 Nanosekunden nach oben, direkt gemessen: 1,499 µs ergibt 1 µs, 1,500 µs ergibt 2 µs, 23:59:59,9999995 wird zur nächsten Sekunde, auch vor 1970. Das entspricht `floor((at + 500) / 1000)` im Testersatz. Die Obergrenze `…23:59:59Z` schließt einen Überlauf durch das Runden aus. Einziges `long` im Körper ist `version` des Starts der Anforderungsprüfung. Pfadvariablen über 2^53 bildet der Testersatz auf eine Nummer ohne Ticket ab, wie der Server mit 404. Die drei Browserfälle (Katalog, Bindung, Versionsvergleich) laufen lokal grün (Node 22).
- **H2:** Manifest gezählt: 198 aktive Einträge, 31 `T158-*`, 167 ältere (F1 22, F3 2, F4 7, F5 6, F6 19, H1 4, H2 2, T150 18, T153 19, T155 36, T157 32), sieben `T157-C2-*`, 14 in `retired`. Die Ergebnisliste nennt 31 und 116 Einträge, alle gefangen. Die Gegenproben treffen die jeweils behauptete Stelle. Für C2, C4 und die Umwege aus C3 gibt es keine, weil die Tests dazu fehlen.

## Proben

Alle in `/tmp`, außerhalb des Repositorys, gegen PostgreSQL 16 und die kompilierten Testklassen des Commits:

1. `Probe.java`: 59 SQL Formen durch `ReadsSql.safely` und `PlannerTables.of`, Abweichungen markiert (C2, H1).
2. `Round.java`: `Timestamp.from(Instant)` über pgjdbc gebunden und als Text zurückgelesen (F6).
3. `Bypass.java`: `HeldStatements` um eine `DriverManagerDataSource`, drei Umwege und eine fehlschlagende Ausführung (C3).
4. Test `zzProbeCombinedPriority` in einem getrennten Arbeitsbaum, der danach entfernt wurde: Wiki und Anforderung mit Brüchen der Bezüge nach Erhöhung der Zuordnungsversion (C1).
