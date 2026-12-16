# Getrennte Claude Prüfung von TASK-160 vor dem Ergebnis PR

**Prüfstand** 14. Dezember 2026. Claim Stand `origin/claude/project-thread-1shuz2` (110a884) mit `task-160/work160.patch` (Stand 45c1ebd der lokalen Arbeit). Maßstab: Codex Bericht `docs/REVIEW_TASK-159_PR-401.md` (Befunde F1, F2, Hinweise H1 bis H4), Selbstprüfung `docs/REVIEW_TASK-160_SELF.md` (S1 bis S9), Auftrag `task-160/REVIEW_BRIEF_CLAUDE.md`.

**Empfehlung: nachbessern, vor dem Ergebnis PR.** Ein Befund in der Sache (C1): Die Verweigerung eines vor der Aufzeichnung geöffneten Cursors hängt am Proxy und nicht an der Ergebnismenge. Über `Statement.getResultSet()` bekommt man für denselben Cursor einen neuen Proxy, der als „unter der laufenden Aufzeichnung geöffnet“ gilt, und setzt den Cursor mit einem `E` fort, das keine Aufzeichnung enthält. Das ist genau die Klasse von F1, auf einem zweiten Weg, und ich habe es am Draht gemessen. Dazu ein Textbefund (C2): H3 ist an der Stelle, die Codex genannt hat, und an zwei weiteren noch nicht korrigiert. Alles andere hält meiner Prüfung stand; vier Hinweise unten.

## Befunde

### C1 · Mittel · Ein vor der Aufzeichnung geöffneter Cursor lässt sich über einen neuen Proxy derselben Ergebnismenge fortsetzen

`HeldStatements.resultSet` bestimmt `openedUnder` und `cursor` beim **Anlegen des Proxys** (`HeldStatements.java`, `resultSet`, die beiden Zeilen vor `proxyOf`). Jeder Weg, der dieselbe Ergebnismenge des Treibers erneut herausgibt, legt einen neuen Proxy an, und der gilt dann als unter der laufenden Aufzeichnung geöffnet. pgjdbc gibt bei `getResultSet()` dasselbe `PgResultSet` zurück, das `executeQuery` geliefert hat. Wege, die ich gemessen habe (pgjdbc des Projekts, PostgreSQL 16.15, Messung mit `WireTap`, Datenquelle über `HeldStatements`, Transaktion, `setFetchSize(1)`, `select g from generate_series(1, 4) g`, erste Zeile vor `record()` gelesen):

| Weg nach `HeldStatements.record()` | Ergebnis | Draht | Aufzeichnung |
| --- | --- | --- | --- |
| derselbe Proxy, `rows.next()` | verweigert (richtig) | `[]` | `[]` |
| `statement.getResultSet().next()` | **erlaubt**, Wert 2 | `E` an Portal `C_1` mit dem Text der Abfrage | `[]` |
| `rows.getStatement().getResultSet().next()` | **erlaubt**, Wert 2 | `E` an `C_1` | `[]` |
| wie Zeile 2, aber vorher `rows.setFetchSize(0)` (S9) | **erlaubt**, Wert 2 | `E` an `C_1` | `[]` |
| `statement.execute(sql)` vor `record()`, danach `getResultSet()` und zweimal `next()` | **erlaubt**, Wert 2 | `E` an `C_1` | `[]` |

Die letzte Zeile zeigt, dass es nicht reicht, die Generation beim ersten Proxy festzuhalten: Nach `execute()` entsteht der erste Proxy erst mit `getResultSet()`, also unter der Aufzeichnung, obwohl der Cursor vorher geöffnet wurde. Die Fortsetzung ist dann weder verweigert noch aufgezeichnet; nur die Buchführung des Durchlaufs würde sie melden, und der Durchlauf erreicht diesen Weg nicht: Es gibt keine Familie „Statement mit vor der Aufzeichnung geöffnetem Cursor“ (`JdbcSurfaceTest`, Liste der `sweep` Aufrufe), und `navigate` folgt zwar `getStatement` und `getResultSet`, bewegt die herausgegebene Ergebnismenge aber nie. Die Gegenprobe `T160-F1-cursor-refusal-under-own-recording` und die Tests in `HeldStatementsRecordingTest` arbeiten alle mit dem Proxy, den `executeQuery` geliefert hat. Damit stimmen die Aussagen „Die Verweigerung … gilt für Ergebnismengen, die … unter einer früheren oder keiner Aufzeichnung geöffnet wurden“ (README, Selbstprüfung S2, S9, Benannte Grenzen) und Regel 3 von TASK-159 für diesen Weg nicht.

**Vorschlag zur Behebung:** Generation und Cursor an der **Ausführung** festmachen, nicht am Proxy. Der Hook in `statementOf` kennt die Ausführung (`EXECUTIONS`, `BATCHES`) und kann für die Ergebnismengen dieser Ausführung festhalten: Generation der Aufzeichnung zur Zeit der Ausführung (oder −1) und ob ein Cursor entsteht (`getFetchSize() > 0` der Anweisung zur Zeit der Ausführung, konservativ auch ohne Blick auf Autocommit). Jeder Proxy derselben Ergebnismenge des Treibers liest diesen Eintrag (Identität der Ergebnismenge, zum Beispiel eine schwache Identitätstabelle, oder der Eintrag in der Anweisung, die die Ergebnismenge herausgibt). Eine Ergebnismenge ohne Eintrag (nicht aus einer beobachteten Ausführung) gilt als vor der Aufzeichnung geöffnet. Rote Tests vorher: die fünf Zeilen der Tabelle (die Probe liegt als `task-160/ProbeC1CursorRewrapTest.java` bereit, Paket `taskmanager.assist`, sie druckt je Weg Ergebnis, Draht und Aufzeichnung). Für den Durchlauf: eine Familie `Statement(cursor opened before recording)` (Ausführung mit `execute` und mit `executeQuery` vor `record()`), deren herausgegebene Ergebnismengen der Durchlauf auch mit den Positionsmethoden bewegt, und die Familie in der Liste der erwarteten Familien. Gegenprobe: Proxy wieder mit der Generation beim Anlegen.

Gleiche Klasse prüfen, nicht nur `getResultSet`: `getGeneratedKeys`, `CallableStatement` (`execute` mit Cursor), `ResultSet.getStatement()` jeder Ergebnismenge, die Metadaten und Arrays herausgeben (dort gibt es keine Ausführung der Anwendung, also gelten sie nach dem Vorschlag als vor der Aufzeichnung geöffnet; das ist streng, aber diese Ergebnismengen haben keinen Cursor mit `fetchSize`).

### C2 · Niedrig · H3 ist nicht an allen Stellen korrigiert

Codex H3 verweist auf Abnahmekriterium 2 von TASK-159. Dessen Wortlaut ist unverändert: „die Vollsuiten, Browserdateien und der volle Lauf der Gegenproben laufen in der CI und in der Codex Prüfung“ (`TODO.md`, TASK-159, Abnahmekriterien, Nummer 2). Der Patch ändert in TASK-159 nur Regel 2. Dieselbe Aussage steht neu in Regel 1 von TASK-160 („Vollsuiten und der volle Lauf der Gegenproben laufen in der CI und in der Codex Prüfung“) und zweimal in der Selbstprüfung (Vorgehen Punkt 4: „Ältere Gegenproben … laufen in der CI und in der Codex Prüfung“; Abschnitt „Läufe“: „der volle Lauf der Gegenproben; sie laufen in der CI und in der Codex Prüfung“). Das widerspricht Regel 7 und Abnahmekriterium 2 von TASK-160, dem README (H3) und dem Codex Bericht selbst (CI prüft nur das Manifest, Codex wendet nach Auftrag keine Mutationen an). Ältere Einträge sagen es ebenfalls (`TODO.md`, Abnahmekriterien 2 der Aufgaben vor TASK-159 mit „die Gegenproben laufen in der CI und in der Codex Prüfung“); dort reicht ein Nachtrag, wenn sie mit dieser Kette abgenommen werden. Vorschlag: alle Stellen gleich formulieren wie Abnahmekriterium 2 von TASK-160 (Suche nach „Gegenproben laufen“ und „Lauf der Gegenproben“ in TODO.md, Selbstprüfung, README).

## Hinweise

### H1 · `B` und `X` Zeichenketten kennen kein verdoppeltes Anführungszeichen

`ReadsSql.scan` liest `''` in jeder Art der Zeichenkette als ein Anführungszeichen. Der Scanner des Servers tut das nur in `xq`, `xe` und `xus` (einfach, `E`, `U&`, über `N` auch einfach); in `xb` und `xh` endet das Literal am ersten Anführungszeichen. Auf PostgreSQL 16.15: `select B'0''1'` und `select X'0''1'` sind `syntax error at or near "'1'"`, `select N'0''1'` ergibt `0'1`. Der Leser hält dort mehr Text für ein Literal als der Server. Einen Weg, darüber einen Aufruf zu verstecken, sehe ich nicht: Beim Server folgt dann direkt auf `BCONST` oder `XCONST` ein `SCONST`, und das ist an keiner Stelle der Grammatik gültig, die Anweisung läuft also nie. Die Aussage „jede Art der Zeichenkette“ in Selbstprüfung und README sollte trotzdem stimmen: entweder `''` in `B` und `X` als Ende behandeln (mit Fall im Serververgleich `everyKindOfLiteral…`) oder die Abweichung benennen.

### H2 · README zu H1: „in jedem Zustand 404“ steht neben „dann auch 500“

Im Abschnitt „Der ganze Zustand des Bezugsobjekts (TASK-159, F1)“ steht jetzt am Ende „ein Lauf einer anderen Anforderung, Seite oder Sprachfassung in jedem Zustand 404“, im selben Absatz weiter oben „(ein Lauf einer anderen Anforderung oder Sprachfassung ist dann auch 500)“ für den erfolgreichen Lauf mit beschädigtem Bezug, wenn die Prüfung der Quellen erreicht wird. Vertrag und Regel 2 beschränken die 404 Aussage richtig auf den nicht erfolgreichen Lauf; das README sollte das auch tun („ein nicht erfolgreicher Lauf einer anderen …“). In der Klammer mit dem 500 fehlt „Seite“ (der Abgleich mit der Seite liegt am Wiki ebenfalls hinter dem 500). Der neue Test `aRunOfAnotherObjectAnswersNotFoundInEveryStateAlsoWithABrokenRecord` belegt am Wiki nur den Lauf eines Abschnitts; der Lauf der ganzen Fassung geht über dieselbe Route, ein Durchgang mit ihm würde die Aussage für „Wiki Ergebnis“ ganz belegen.

### H3 · Die Liste der schreibenden Systemfunktionen ist eine Handliste

Die Plan Gegenprobe ist jetzt aus dem Katalog abgeleitet (gut, und die Gegenfälle `now()` und die im Text genannte Funktion sind belegt). Ob ein im Text **genannter** Aufruf als Schreibzugriff zählt, entscheidet weiter die Liste `SIDE_EFFECTS` mit zwölf Namen. Gelesen mit dem Stand des Patches: `select pg_logical_emit_message(true, 'a', 'b')`, `select lo_export(1, '/tmp/x')`, `select lo_open(1, 131072)` und `select pg_replication_origin_create('x')` ergeben jeweils den Aufruf und `writes=false`; die Plan Gegenprobe meldet sie nicht, weil der Text sie nennt. Das liegt außerhalb der Klasse von F2 (versteckter Aufruf), und das README sagt, dass die Liste nur die gemeldeten Schreibzugriffe bestimmt. Ich würde dort ausdrücklich ergänzen, dass weitere schreibende Systemfunktionen, die der Text nennt, nicht als Schreibzugriff gelten, oder die Liste nennen, gegen die sie geprüft wurde.

### H4 · Bestätigt, ohne Änderungsbedarf

1. **Protokolltabelle:** `WireTap.FRONTEND` enthält genau die 14 Typen mit Typbyte (`B C f D E F H P Q S X d c p`); die Nachrichten ohne Typbyte (StartupMessage, SSLRequest, GSSENCRequest, CancelRequest) kommen mit `sslmode=disable` und `gssEncMode=disable` nur als erstes Paket vor, das die Messung ungelesen weiterreicht. `Session.note` folgt den Regeln des Protokolls: `Q` verwirft unbenannte Anweisung und unbenanntes Portal, `Close` einer Anweisung schließt ihre Portale, `Bind` ohne `Parse` und `Execute` eines nie gebundenen Portals werden `UNKNOWN` und sind immer Verletzungen. Wo die Messung vom Server abweicht (fehlgeschlagenes `Parse`, Nachrichten nach einem Fehler bis `Sync`, Ende der Transaktion, Portale aus `DECLARE`), ist sie strenger, nie nachsichtiger.
2. **H4:** Die Beschreibung wird nur für ein `P` mit dem Text der vorbereiteten Anweisung, ein `D` einer Anweisung mit diesem Text und kein `Q`, `B` oder `E` desselben Textes gewährt. Die Ausmusterung `T160-H4-describe-by-simple-query` ist wirklich gleichwertig: `Q`, `B` und `E` stehen selbst in `runTexts`, ohne die Bedingung `type == 'P'` kommt also keine weitere Nachricht durch. Ebenso `T160-F1-account-unknown-accepted`: ohne den eigenen Zweig landet ein `UNKNOWN` Text im allgemeinen Zweig und ist dort eine Verletzung (er ist nie aufgezeichnet, keine Transaktionssteuerung, keine Typabfrage und kein `P`).
3. **F2 Leser:** `ReadsSql.continuation` entspricht `quotecontinue` von PostgreSQL 18 (vor dem Zeilenwechsel nur Leerzeichen, Tabulator, Seitenvorschub, vertikaler Tabulator und Zeilenkommentare; danach `space+` oder Kommentar mit Zeilenwechsel; kein Blockkommentar). `quotecontinuefail` kann nie länger passen als `quotecontinue`, weil es kein Anführungszeichen enthält; die längste Übereinstimmung ergibt also dieselbe Entscheidung. Eigene Proben mit dem Leser: `UESCAPE '!'` mit `\n''`, mit `''\n'!'`, mit `\r` und mit Kommentaren zwischen den Teilen lösen alle `pg_notify` als Schreibzugriff auf; mit `/*x*/\n''` liefert der Leser keinen Aufruf, der Server meldet dort einen Syntaxfehler (gemessen), es läuft also nichts.
4. **H2:** `TypeLookup.normalize` ersetzt nur bei `$1` bis `$n` lückenlos in Reihenfolge; `$10` nach `$1`, führende Null und Wiederholung bleiben Text. README und Javadoc sprechen gleich von normalisierten Vorlagen ohne Herkunftsnachweis.
5. **H1 Leser:** In `backend/src/main/java` lesen nur `RequirementAssist` (Zeile 193) und `WikiAssist` (Zeile 174) `suggestion.references()`; `RunService.load` filtert die abgelaufene Zeile vor dem Lesen der Bezüge.
6. **Manifest:** 305 aktive und 24 ausgemusterte Einträge, 37 `T160` (F1 19, F2 13, H2 3, H4 2), ausgemustert `T160-F1-account-unknown-accepted`, `T160-F2-plan-sideeffects-dropped`, `T160-H4-describe-by-simple-query`; `python3 tools/mutations/run.py --check` meldet 305 geprüfte Einträge. Die Zuordnung Eintrag zu Test habe ich für alle 37 gelesen; jede Änderung trifft eine Bedingung, die der genannte Test mit einem konkreten Fall verlangt. Für C1 fehlt naturgemäß eine Gegenprobe.

## Läufe

Gezielt, auf PostgreSQL 16.15, pgjdbc des Projekts, Stand Claim plus Patch:

| Klasse | Tests | Ergebnis |
| --- | --- | --- |
| `WireTapTest` | 14 | grün |
| `HeldStatementsRecordingTest` | 13 | grün |
| `TypeLookupTest` | 6 | grün |
| `ReadsContinuedLiteralsTest` | 8 | grün (Formen mit vertikalem Tabulator auf 16 ausgelassen, wie beschrieben) |
| `JdbcSurfaceTest` | 13 | grün |
| `ReadsReportNamesTest` | 11 | grün |

Dazu zwei Probeklassen, die nur hier liefen und wieder entfernt sind: die Cursorprobe zu C1 (Tabelle oben) und eine Leserprobe zu H3 und F2. `psql` gegen 16.15 für `B'0''1'`, `X'0''1'`, `N'0''1'` und die Fortsetzung mit Blockkommentar. Nicht gelaufen: Vollsuiten, `AssistDocumentsApiTest`, `AssistApiTest`, Browserdateien und das Mutationswerkzeug (Holgers Vorgabe vom 2. Dezember 2026).
