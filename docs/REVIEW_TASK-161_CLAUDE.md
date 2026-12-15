# Getrennte Claude Prüfung von TASK-161 vor dem Ergebnis PR

**Prüfstand** · 15. Dezember 2026. Patch `/mnt/project-files/a16/task-161/work161.patch` (12 Dateien) auf `origin/main` a3acef0 (Claim PR #404 gemergt, Basis 2d11fe9) in einem eigenen Arbeitsbaum angewendet. Geprüft gegen den Codex Bericht `docs/REVIEW_TASK-160_PR-403.md`, die Regeln 1 bis 8 von TASK-161 in TODO.md und die eigene Gegenprüfung `docs/REVIEW_TASK-161_SELF.md`. Am Quelltext der Arbeit wurde nichts geändert; zwei Proben liefen als eigene, danach wieder entfernte Testdatei (Kopie: `/mnt/project-files/a16/task-161/ProbeT161ReviewTest.java`).

**Ergebnis · Nachbessern vor dem Ergebnis PR.** F3 ist als Klasse behoben. F1 ist für Ablehnungen vor dem Treiberzugriff behoben, die Behebung öffnet aber eine neue Lücke derselben Klasse: Ein Aufruf, den der Treiber **ausführt und danach** mit einer Ausnahme beendet, hinterlässt ein neues Ergebnis mit offenem Cursor, das jetzt die Öffnung der vorigen Ausführung trägt. Auf main wurde dieser Fall verweigert, mit dem Patch läuft er unverweigert und unaufgezeichnet (C1, belegt am Draht). Dazu Lücken im Nachweis gegenüber Regel 1, 2 und 7 und ein überholter README Satz zu F2.

## Befunde

### C1 · Hoch · F1 nicht als Klasse geschlossen: ein vom Treiber ausgeführter und danach abgewiesener Aufruf erbt die alte Öffnung (Regression gegenüber main)

`HeldStatements.java:480` merkt die Öffnung als ausstehend, `HeldStatements.java:499` übernimmt sie nur, wenn `after` läuft, also nur ohne Ausnahme. pgjdbc wirft aber auch **nach** der Ausführung, ohne das neue Ergebnis zu verwerfen: `PgStatement.executeQuery` ruft nach der Ausführung `getSingleResultSet`, das bei zwei Ergebnissen „Multiple ResultSets were returned by the query.“ (SQLSTATE 0100E) wirft und `this.result` stehen lässt. `getResultSet()` gibt dann das neue Ergebnis mit seinem Cursor heraus, versehen mit der Öffnung der **vorigen** angenommenen Ausführung.

Gemessen auf PostgreSQL 16 mit `WireTap` (Probe `multipleResultsThenLaterRecording` und `preparedEarlierNoCursor`):

1. `Statement`, Transaktion offen, `executeQuery("select 1")` ohne Abrufgröße (Öffnung: keine Aufzeichnung, kein Cursor), dann `setFetchSize(1)`, `record()`, `executeQuery("select g from generate_series(1, 4) g; select 1")` wird mit 0100E abgewiesen. `getResultSet().next()` unter dieser Aufzeichnung: lesbar (in Ordnung). Dann `recordedReads()`, neue Aufzeichnung `record()`, erneut `next()`: **nicht verweigert**, Draht `E` für `C_1` mit `select g from generate_series(1, 4) g`, Aufzeichnung leer.
2. Dasselbe mit `PreparedStatement` aus zwei Anweisungen (erste Ausführung ohne Abrufgröße, dann mit): gleicher Ablauf, gleiches `E` ohne Aufzeichnung.
3. Gegenprobe auf main (`HeldStatements.java` von main eingesetzt, sonst unverändert): Fall 1 wird unter der späteren Aufzeichnung **verweigert**. Der Patch macht den Fall also schlechter.

Bedingung der Lücke: die vorige angenommene Ausführung lief ohne Cursor (Abrufgröße 0), der abgewiesene Aufruf lief mit Abrufgröße und wurde vom Treiber nach der Ausführung abgewiesen, das Ergebnis wird unter einer späteren Aufzeichnung bewegt. Regel 2 („ein Ergebnis, das der Treiber danach noch herausgibt, trägt seine eigene Öffnung“) und der README Absatz `backend/README.md:832` sind damit für diesen Fall falsch. Regel 1 nennt „nach einem Serverfehler“ und „nach dem Schließen des alten Ergebnisses“, aber nicht die vierte Stelle „nach der Ausführung, ohne das neue Ergebnis zu verwerfen“; der Test `HeldStatementsRejectedExecutionTest` benutzt nur einen einzelnen `SELECT` als Text, der Fall kommt dort nie vor.

Vorschlag: bei einer Ausnahme nicht pauschal die alte Öffnung behalten, sondern feststellen, ob der Treiber das Ergebnis ersetzt hat (etwa die Identität von `real.getResultSet()` und `real.getGeneratedKeys()` vor und nach dem Aufruf vergleichen, beides führt kein SQL aus; dafür braucht `Observed.invoke` einen Haken für den Fehlerfall). Ersetzt: die ausstehende Öffnung übernehmen; unverändert: die alte behalten. Ersatzweise streng: bei Ausnahme eine Öffnung, die verweigert, sobald einer der beiden Werte einen Cursor hatte. Roter Test vorher: die beiden Proben oben als Fälle der Klasse, für `Statement`, `PreparedStatement` und `CallableStatement`, mit Draht.

**Als Klasse gedeckt:** nein.

### C2 · Mittel · Der Nachweis zu F1 deckt die in Regel 1 und 2 verlangte Klasse nicht ab

`HeldStatementsRejectedExecutionTest.java`:

* Zeile 63: die Matrix kennt nur den Rückweg `getResultSet`. Regel 1 verlangt `getResultSet`, `getGeneratedKeys`, `getMoreResults`, `getStatement`. `getGeneratedKeys` steht nur in einem Einzeltest (`executeUpdate(String)` an `PreparedStatement`), `getStatement().getResultSet` nur in der Reproduktion, `getMoreResults` gar nicht. (Meine Probe `moreResultsAfterRejection` zeigt, dass `getMoreResults` nach einer Abweisung korrekt verweigert; es fehlt der Test, nicht das Verhalten.)
* Die Matrix läuft nur über `PreparedStatement` und `CallableStatement`. Regel 1 nennt auch `Statement`. pgjdbc weist dort `execute`, `executeUpdate` und `executeLargeUpdate` mit `int[]` vor jedem Zugriff ab (SQLSTATE 0A000, „Returning autogenerated keys by column index is not supported.“). Probe `plainStatementIndexOverload`: der Patch verweigert danach korrekt; ungetestet, und die Ablehnungsart 0A000 kommt im Test nicht vor.
* Stapel (`executeBatch`, `executeLargeBatch`) und die Formen ohne Text kommen nur als angenommene Gegenseite vor. Für die Formen ohne Text ist das sachlich richtig (pgjdbc schließt das alte Ergebnis vor `checkAllParametersSet`), die Begründung fehlt aber in Selbstprüfung und README.
* Regel 2 verlangt den Beleg „am Draht“, und die Klassendoku (Zeile 37) sagt „with the wire as the evidence“. Der Test benutzt `WireTap` nicht; er prüft nur die `IllegalStateException` des Aufzeichners. Codex hatte die gemeinsame Prüfung von Abweisung, erneuter Ausgabe und Draht empfohlen.

**Als Klasse gedeckt:** nein (Verhalten für die genannten Fälle richtig, Nachweis unvollständig, Klassendoku unzutreffend).

### C3 · Mittel · README widerspricht dem Codex Befund F2 an der alten Stelle

`backend/README.md:823` (Absatz TASK-160) sagt weiter: „`Close` einer Anweisung schließt ihre Portale“ und „ein veralteter Eintrag macht aber keine falsche Aussage über eine Lesung, weil der Server das zerstörte Portal ablehnt“. Codex hat auf 18.6 gemessen, dass ein per SQL `DECLARE` eröffnetes gleichnamiges Portal nach einem Transaktionswechsel die Zeile der **neuen** Abfrage liefert, während der Tap den alten Text meldet, also eine falsche Aussage über eine Lesung. Auch das abgewiesene zweite `Parse` beschreibt eine echte Lesung mit falschem Text. Der neue Absatz `README.md:834` nennt beide Fälle, aber nur der Close Fall ist dort ausdrücklich als „sichere Richtung“ markiert; dass die beiden anderen die unsichere Richtung sind, steht nicht da, und der alte Satz bleibt stehen. Dasselbe gilt für `docs/REVIEW_TASK-160_SELF.md:178` (dort als historischer Bericht vertretbar, im README nicht). Regel 4 verlangt die Benennung auch in **Regel 2 von TASK-160**; TODO.md ist nicht Teil des Patches (siehe C5).

Vorschlag: den alten Satz in 823 streichen oder auf TASK-161 verweisen und im neuen Absatz die Richtung je Fall nennen (Close: Verletzung; zweites `Parse` und `DECLARE`: veralteter Text, falsche Beschreibung möglich).

**Als Klasse gedeckt:** nein (Text).

### C4 · Niedrig · Regel 7 nicht erfüllt: Satz zur unbewiesenen Gleichwertigkeit fehlt an den ausgemusterten Einträgen

Regel 7 verlangt, dass die drei ausgemusterten Einträge von TASK-160 ihre Begründung behalten, „ergänzt um den ausdrücklichen Satz, dass ihre Gleichwertigkeit für die Zusage ‚immer‘ nicht bewiesen ist“. `tools/mutations/manifest.json`, `retired_note` (Abschnitt TASK-160) ist unverändert. Die Selbstprüfung (Abschnitt H4) nennt den Satz nur für zwei der drei Einträge (`T160-F1-account-unknown-accepted`, `T160-H4-describe-by-simple-query`), nicht für `T160-F2-plan-sideeffects-dropped`, und schreibt ihn in den Bericht statt an die Einträge.

**Als Klasse gedeckt:** nein (Text).

### C5 · Niedrig · Lokaler Pfad im öffentlichen README und offene Übergabe in TODO.md

`backend/README.md:832` und `docs/REVIEW_TASK-161_SELF.md` nennen `/mnt/project-files/a16/task-161/red-f1.txt`. AGENTS.md (Boundaries) schließt lokale Maschinenpfade im öffentlichen Repository aus, und der Pfad ist für Leser des Repos nicht erreichbar. Vorschlag: den roten Lauf als Datei unter `docs/` ablegen oder im PR Text zitieren.

Außerdem fehlen im Patch die TODO.md Änderungen, die die Regeln selbst verlangen: Regel 4 und 5 sollen die Grenzen F2 und F4 auch in Regel 2 und Regel 4 von TASK-160 benennen, die Selbstprüfung verweist in H4 auf „Regel 7 und Abnahmekriterium 2“, und die Übergabe (BEREIT ZUR PRÜFUNG, `task_board.py --write`) steht aus. Vermutlich für den Ergebnis PR geplant; bitte dort mitnehmen.

## Hinweise

* **N1 · F3, eine Beschreibung für zwei Parse desselben Namens.** `describedAfter` (`JdbcSurfaceTest.java`, neue Methode) gewährt für `P(S_1, t), P(S_1, t), D(S_1, t)` beiden `P` die Ausnahme. Unschädlich, weil ein `P` nichts ausführt und `runTexts` jede Ausführung des Textes ausschließt; wer „jedes `P` braucht sein eigenes `D`“ sagen will, müsste ein `D` nur einmal vergeben. Die README Formulierung („nur wenn nach dem `P` ein `D` folgt“) ist so korrekt.
* **N2 · F2, gemessener Ablauf.** Regel 4 verlangt je einen Test des auf 18.6 gemessenen Ablaufs, „soweit er sich ohne Treiberumgehung herstellen lässt“. Der Patch hält nur das synthetische Sitzungsmodell fest. Wenn sich keiner der drei Abläufe über pgjdbc herstellen lässt, sollte das mit Grund in README oder Selbstprüfung stehen.
* **N3 · README 823, Describe Regel.** Der TASK-160 Satz „gilt nur für ein `P` mit dem Text der vorbereiteten Anweisung und einem `D` dieser Anweisung“ ist durch TASK-161 genauer gefasst; ein Verweis auf den neuen Absatz vermeidet zwei unterschiedliche Fassungen der Regel.
* **N4 · Gegenprobe `T161-F1-sweep-prepared-family-dropped`.** Sie fängt nur über die Anwesenheitsliste der Familien, nicht über eine Verletzung; die Selbstprüfung sagt das unter S1 offen. Für C1 braucht es eine Gegenprobe, die den Vergleich von vorher und nachher (oder die gewählte strenge Regel) abschaltet.

## Was ohne Befund ist

* **F3 als Klasse:** Reihenfolge (`D` vor `P` in beiden Namensvarianten), gleicher Text bei verschiedenem Namen, derselbe Name mit zwei Texten, mehrere Beschreibungen und gekreuzte Reihenfolge, Portal Describe `P:`, `D` mit `UNKNOWN` allein und neben einem `P`, alles getestet in `aDescribeIsGrantedOnlyForTheStatementItsParseNamesAndOnlyWhenTheDescribeFollowsTheParse`. Ziel und Text im `D` kommen aus dem Sitzungsmodell (`WireTap.java`, Fall `'D'`, Ziel `S:` plus Name), der Vergleich `"S:" + parse.target()` passt zu dem, was `P` als Ziel notiert. Der volle Durchlauf `noMethodOfAnyJdbcInterfaceRunsSqlUnseenOrHandsOutAnUnobservedObject` bleibt mit der strengeren Regel grün. Die vier T161 F3 Gegenproben ersetzen je eine Teilregel (Name, Text, Reihenfolge, `UNKNOWN`) und sind nach Lesen nicht gleichwertig zum Original.
* **F1 für Ablehnungen vor dem Treiberzugriff:** jede Textüberladung an `PreparedStatement` und `CallableStatement` (42809) in drei Lagen, dazu meine Proben für `Statement` mit `int[]` (0A000) und `getMoreResults`: korrekt verweigert.
* **F4, H1 bis H3:** Test der Namenskollision (Sicht allein gemeldet, mit `random()` der Anwendung still), Vertragssatz und erzeugte Typen, README zu Vorgaben und `VOLATILE`, Javadoc von `TypeLookup.is` entsprechen dem Codex Bericht.
* **Manifest und `tests/test_mutations.py`:** 10 neue T161 Einträge, Präfixe und Befundnamen passend zur neuen Menge `FINDINGS_161`.

## Läufe

Lokal, PostgreSQL 16.15, System JDK 21 (`./mvnw -Djava.version=21`, Datenbank über `taskmanager.test.jdbc-url`), nur gezielt: `HeldStatementsRejectedExecutionTest` (5), `HeldStatementsRecordingTest` (18), `JdbcSurfaceTest` (14), `WireTapTest` (15), `ReadsContinuedLiteralsTest` (10), `TypeLookupTest` (6), alle grün. Dazu die eigenen Proben (`ProbeT161ReviewTest`, sechs Fälle) mit dem Patch und für C1 einmal mit `HeldStatements.java` von main. Keine Vollsuite, kein Gegenprobenlauf, keine Änderung am Quelltext der Arbeit.
