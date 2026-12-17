# Eigene Gegenprüfung von TASK-163 vor dem Ergebnis PR

Gegenprüfung gegen den fertigen Stand, im Stil der Codex Berichte, gegen [REVIEW_TASK-162_PR-407.md](REVIEW_TASK-162_PR-407.md). Holgers Wahl: F1 und F3 beheben, F2 als benannte Grenze. Der Produktcode ändert sich nicht, es gibt keine Migration. Rote Läufe und Gegenproben: [REVIEW_TASK-163_RED_RUNS.md](REVIEW_TASK-163_RED_RUNS.md).

## Ergebnis

| Befund | Stand |
| --- | --- |
| F1 vorbereitender Zug und Messzug | behoben im Prüfstand, Reichweite auf main gemessen (115 von 567 Zellen je Zug nie erreicht) |
| F3 Mehrteiler und Literal | behoben, fünf Negativfälle, positive Assertion zum Leerraum im Literal |
| F2 Ablehnungsklasse | benannte Grenze mit Tests je messbarer Grenze (Auswahl durch Holger) |
| H4, H5 Texte | berichtigt (siehe unten) |

## F1: Klasse und Belege

Die Klasse: jeder Weg, auf dem eine Anweisung ein Ergebnis wieder herausgibt, mal jeder Zug, der einen Cursor fortsetzt, mal jede Lage der Aufzeichnung, mal jeder Fall. Aufgezählt vor jeder Aussage mit „alle“:

| Achse | Elemente | Beleg |
| --- | --- | --- |
| Fälle | 29 (22 aus TASK-162, 7 neue Fälle mit altem Schlüsselcursor) | `cases()` |
| Lagen | 109 (BEFORE, UNRECORDED, SAME, LATER je nach Fall; Stand TASK-163, seit TASK-165 112 mit dem Fall mit drei Ergebnissen) | `Phase`, `PHASES` im Breitentest |
| Wege | 11 (7 aus TASK-162, dazu `getMoreResults(CLOSE_ALL_RESULTS)` und das erste Ergebnis nach `KEEP_CURRENT_RESULT`, `CLOSE_CURRENT_RESULT`, `CLOSE_ALL_RESULTS`) | `WAYS` |
| Züge | 4 (`next` und `isLast` nach der ersten Zeile, beide ohne sie) | `MOVES` |
| Zellen | 109 mal 11 mal 4 = 4796, davon 12 (Weg, Lage, Fall) mit dem Buchstaben `P` (Stand TASK-163; ausgeführt wurden davon nur 4620, der Fall `PreparedStatement.executeQuery(String) after keys` lief in keiner Gruppe, berichtigt durch TASK-165, F1: jetzt 112 mal 14 mal 4 = 6272 Zellen, alle ausgeführt, 15 `P` Zellen namentlich) | Breitentest |

Was ein Fenster belegt: Fenster eins deckt den Weg und den vorbereitenden Zug (Verweigerung benannt, null `E` bei Verweigerung, Aufzeichnung unverändert, jedes `E` gegen die Aufzeichnung verglichen), Fenster zwei nur den Messzug. Die erste Zeile wird vor dem Umschalten der Aufzeichnung geholt, wo der Fall es erlaubt (`Subject.finish`). Ergebnissprünge werden über den Rückgabewert von `getMoreResults` erkannt; die erste Zeile des erreichten Ergebnisses bestätigt es, wo sie lesbar ist (bei höchstens zwei Ergebnissen trägt der Rückgabewert den Beweis allein, bei den vier `P` Zellen mit `getMoreResults` des Falls mit zwei Ergebnissen und abgewiesenem Aufruf gibt es nur ihn; „fünf“ in der ersten Fassung zählte `getGeneratedKeys` mit, berichtigt durch TASK-165, H1; seit TASK-165 trägt ein Fall mit drei Ergebnissen den Wert allein). Nicht erreichte Messzüge nach der ersten Zeile sind entweder der Buchstabe `P` mit festgehaltener Zahl oder Fälle ohne fortsetzbares Ergebnis: `n` (kein Ergebnis, 589 Zellen je Zug), `x` (der Treiber schloss es schon beim Weg oder beim vorbereitenden Zug, 55000: 150 Zellen je Zug mit vorbereitendem `x`, 16 mit Weg `x`; ein direkter Zug sagt dort in 112 Fällen `R`). Diese kehren nach Fenster eins zurück und sind dort mit null `E` geprüft. Ob das Fenster vor dem Weg beginnt, belegt `aWayThatSendsAnExecuteBeforeItReturnsIsReportedBecauseTheWindowOpensBeforeTheWay` (ein Weg, der ein eigenes `Execute` sendet, wird gemeldet) mit der Gegenprobe `T163-F1-window-starts-after-the-way`.

Neu belegte Wege der Anforderung: das gehaltene erste Ergebnis nach `KEEP_CURRENT_RESULT` (Wege „the first result set after getMoreResults(...)“, eigener Zug), der alte Schlüsselcursor (sieben Fälle mit `execute`, `executeUpdate`, `executeLargeUpdate` und `int[]` 0A000 oder `99` 22023, und `executeQuery(String)` an einer vorbereiteten Anweisung 42809, je mit Schlüsselfenster) und `CLOSE_ALL_RESULTS`. Gemessen auf pgjdbc 42.7.13: `CLOSE_CURRENT_RESULT` lässt die Schlüssel offen, `CLOSE_ALL_RESULTS` schließt sie; der Treiber schreibt Callable Aufrufe um und hängt `RETURNING *` an, beides ist als benannte Umschreibung im Vergleich geführt.

Gegenproben `T163-F1-*` (10): verweigerter vorbereitender Zug als gelesen, Messzug nach verweigerter Vorbereitung, erste Zeile nach dem Umschalten, Sprung zu weit, das erste Ergebnis nach `CLOSE_ALL_RESULTS` als offen, Schlüssel nach `CLOSE_CURRENT_RESULT` als geschlossen, `RETURNING *` unbenannt, Schlüsselöffnung im Aufzeichner verloren, Fenster nach dem Weg, `getMoreResults(mode)` nicht aufgerufen. Alle erkannt. `readable-control-is-any-move` und der Eintrag zu `getMoreResults` (nur die parameterlose Form) sind nachgeschärft.

Der fehlgeschlagene Stapel mit einem echten Schlüsselcursor (Regel 3, Befund C1 der getrennten Prüfung) hat einen eigenen Test außerhalb der Tabelle: vier Schlüsselzeilen im Block von eins, nach 23505 ist der alte Cursor geschlossen, die neuen Schlüssel sind leer, kein `Execute` auf dem Draht (beide Stapelmethoden). Er misst das Verhalten des Treibers und hat darum keine Gegenprobe.

Benannte Grenzen von F1:
- Die 12 `P` Zellen: das Ergebnis war vor der Aufzeichnung offen und der vorbereitende Zug bei Zeile 0 wird verweigert; ihr Messzug nach der ersten Zeile ist nicht erreichbar, die direkten Züge sagen `R`. Genau: 12 (Weg, Lage, Fall) Zellen, 24 nicht erreichte Züge nach der ersten Zeile und 24 einzeln beobachtete direkte Verweigerungen; acht Zellen sind `getGeneratedKeys()` ohne Schlüssel (sechs einfache Überladungen, ein Prepared 42809, der Zweier Fall mit abgewiesenem Aufruf), vier sind die echten zweiten Cursor desselben Falls (`getMoreResults()` und die drei Schließmodi). Seit TASK-165 sind es 15 Zellen und 30 Züge (drei Wege über `first.getStatement()` kamen dazu). Wo das vorbereitende `next()` `false` liefert, läuft der Messzug ohne gelesene erste Zeile; das ist seit TASK-165 der Buchstabe `z` der Zelle und gilt nur für leere Ergebnisse.
- Die Folgen Ausführung, Abweisung, erneute Ausgabe, Positionierung stehen in der Drahttabelle und nicht im Durchlauf über alle JDBC Methoden (Abweichung von Regel 3 von TASK-162, angenommen in dieser Aufgabe).
- Zu Regel 7: Identität und Leerzustand der Schlüssel nach 23505 und das erste `E` vor 22012 prüfen das Verhalten des Treibers, nicht eine Entscheidung des Aufzeichners; eine Gegenprobe wäre eine Veränderung des Treibers und entfällt, die Tests bleiben als Messung.
- Nur Zeile 0: der Test fortgesetzter Cursor an einem späteren Blockübergang als dem ersten steht nicht in der Tabelle (die Blockgröße ist 1; jede weitere Fortsetzung ist ein weiteres `E` derselben Art).

## F3

Klasse: Zahl der Teile des Textes mal Zustand des Fensters. `pairProblems` verlangt genau ein `P` je erwartetem Text (gekürzt verglichen) mit einem `D` derselben Parse Instanz danach und kein weiteres. Negativfälle (getestet): leeres Fenster, einzelnes Paar, zwei Paare gleichen Textes, zweites Paar ohne eigenes `D`, dritter Text. Der echte Lauf verlangt `getMetaData() != null`, zwei Paare mit den Texten `select $1::int` und ` select $1::text` (mit dem Leerzeichen hinter dem Semikolon, gemessen) und genau zwei gewährte Teile. Literal: `select ' ; '::text` gegen `select ';'::text` ist ein angenommener Unterschied (zwei Teile, keine Verletzung), `select 'x'::text` eine Verletzung. Gegenproben `T163-F3-*` (3), alle erkannt. Gebunden sind die Gesamtprüfung und die fünf Negativfälle; die Einzelbedingungen Reihenfolge von `D` nach `P` sowie gleiche Sitzung und Instanz stehen in den Modellfällen von `DescribeFlowTest`, nicht in einer eigenen Gegenprobe von `pairProblems`.

## F2 als Grenze

Die Tabelle `OUTCOMES` gilt für die 26 Textsignaturen von `PreparedStatement` und `CallableStatement`. Nicht Teil der Zusage und je als Messung festgehalten (`PLAIN`, 18 Aufrufe): Überladungen von `Statement`, leere Listen, `null`, gültige Schlüsselwerte. Ein fehlgeschlagener Stapel ohne Schlüssel hat keine Drahtfolge in der Zusage. README und Javadoc des Hakens `failed` benennen die fünf Arten als beobachtete Fälle und trennen beim späten 0100E das offene Ergebnis vom leeren nach 22012. Die Aussagen zum Drahtbeleg verworfener Fenster gelten nur dort, wo die Tabelle ein Fenster hat. Gegenproben `T163-F2-*` (2).

## H4, H5

- Lauf 1 (48) und Lauf 2 (24) von TASK-162 haben jetzt Selektor und Summe, die fehlenden ID Listen sind benannt, der Erfolg ist auf Lauf 3 und 4 verteilt.
- TASK-161 Selbstprüfung: „fünf“ `T160-F1-c1-*` an beiden Stellen. Der PR Text von #405 nennt weiterhin 17; richtig sind 14 (8 + 1 + 5), der gemergte Text wird nicht geändert.
- Die Selbstprüfung von TASK-162 begründet BEFORE mit dem Aufbau, nennt `UNKNOWN` immer fremd und beschränkt die Aussage zum roten Vorlauf auf F3.
- Die getrennte Prüfung von TASK-162 beschreibt ihre Probe so, dass keine Kopie im Projektordner nötig ist.

## Gelaufen und nicht gelaufen

Gelaufen (PostgreSQL 16.15, nur berührte Klassen): `HeldStatementsRejectionOnTheWireTest`, `HeldStatementsRejectedExecutionTest`, `DescribeFlowTest`, 15 `T163` und 4 ältere Gegenproben, `validate_repository.py`, `task_board.py --check`, die Python Tests, `run.py --check`. Nicht gelaufen: die Vollsuiten und der Browser (Holgers Regel zum Testaufwand, CI), die Gegenproben älterer Einträge außer den vier berührten.
