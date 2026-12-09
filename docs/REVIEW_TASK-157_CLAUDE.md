# Getrennte Claude Prüfung von TASK-157 · PR #397

Stand: Branch `claude/project-thread-1shuz2`, Commit 014ea5b, 9. Dezember 2026. Rein lesend gegen docs/REVIEW_TASK-155_PR-393.md (F2, F3, F4, F6, H2, H3), mit docs/REVIEW_TASK-157_SELF.md und dem Prüfauftrag /mnt/project-files/a16/codex-pruefauftrag-task-157.md. Am PR wurde nichts geändert. Zwei gezielte Proben liefen in einem getrennten Arbeitsbaum gegen PostgreSQL 16 (Abschnitt „Proben“), sonst keine Tests.

## Ergebnis

Nachbessern vor der Übergabe an Codex. Zwei Befunde sind mit ausgeführten Proben belegt (C1, C2), ein dritter betrifft die Belege der Uhrenklasse (C3). Die Konfigurationsgrenze (F2) trägt: Ich habe keinen Weg der Verwaltung gefunden, der die Konfiguration ohne Zähler ändert. Die Aussage S1 ist im Kern richtig, aber zu eng (H1).

## Befunde

### C1 · Mittel · Die Zuordnung der Authentifizierung über den Aufrufer unterscheidet nichts (F2 Lesebericht)

`HeldStatements.caller()` meldet `filter`, sobald `AuthenticationFilter` irgendwo auf dem Stapel steht. `AuthenticationFilter.doFilterInternal` ruft aber `chain.doFilter(...)` selbst auf (Zeile 57 und 77), der Controller und jede Abfrage der Route laufen also unterhalb dieses Rahmens. Damit trägt jede Abfrage einer Anfrage den Aufrufer `filter`, auch der Schnappschuss der Route.

Probe: im echten Lauf `AssistApiTest#everyReadOfTheSourcesOfATicketRunsInOneRepeatableReadTransaction` die aufgezeichneten Lesungen ausgegeben. Ergebnis: 398 Lesungen mit `filter`, 12 mit `route`. Die `filter` Lesungen umfassen die Lesungen im REPEATABLE READ Schnappschuss der Route (`ticket`, `project`, `project_configuration`, `permissions_action`, `project_member`). Die 12 `route` Lesungen sind solche ohne Anfrage auf dem Stapel (Ausführung im Hintergrund).

Folge: Die Bedingung in `ReadsReport` Zeile 387 (`transaction.stream().allMatch(one -> one.caller().equals("filter"))`) ist bei jeder echten Aufzeichnung wahr. Eine Transaktion der Route, die vor dem Schnappschuss nur Anmeldetabellen liest, würde wieder als Authentifizierung durchgehen, genau die Lücke, die der Codex Bericht benannte. Der neue Test `aTransactionOfTheRouteThatReadsOnlyAuthenticationTablesBeforeTheSnapshotIsNoAuthentication` belegt das nur mit von Hand gebauten Lesungen, deren Aufrufer der Test selbst setzt; die Gegenprobe `T157-F2-reads-caller` sichert damit eine Unterscheidung, die in echten Läufen nie entsteht. Übergabe und eigene Gegenprüfung („die Authentifizierung dort ist wirklich unter dem Filter“) sagen mehr, als belegt ist.

Vorschlag: den Aufrufer nicht am Filter auf dem Stapel erkennen, sondern daran, ob die Ausführung schon im Dispatcher oder Controller ist (zum Beispiel `DispatcherServlet` oder die Klasse des Controllers auf dem Stapel heißt `route`, nur der Filter ohne diese heißt `filter`), oder den Filter beim Aufzeichnen ein eigenes Merkmal setzen lassen, das er vor `chain.doFilter` wieder entfernt. Dazu ein Test am echten Lauf, der für die Lesungen im Schnappschuss `route` verlangt, und eine Gegenprobe, die diesen echten Test rot macht.

### C2 · Mittel · Die Startzeit vom Prozess macht das Alter weiter von seiner Uhr abhängig, und der Vertrag sagt das Gegenteil (F4)

Alle Leser und Schreiber, die das Alter beurteilen, nehmen jetzt die Uhr der Datenbank (`lockLive`, Laufabruf, Abbruch, Liste, `failStale`, `failOpenOf`). `started_at` schreibt aber `admit` mit `clock.instant()` des Prozesses (`RunService.java` Zeile 327 und 345), ebenso `recordRefused` (Zeile 282). Das Alter ist Datenbankzeit minus Prozesszeit und hängt damit wieder von der Uhr des Prozesses ab.

Probe: in `AiApiTest` eine Probe, die die Uhr des Prozesses vor dem Start um zehn Minuten zurückstellt und eine Probe der Verwaltung startet. Ergebnis: die neue Ausführung endet sofort als `failed` mit `ai.interrupted`, gespeichert `failed:ai.interrupted`, `started_at` 07:32:16, Datenbankzeit 07:42:16. Jede neue Ausführung eines Prozesses, dessen Uhr um mehr als die längste Dauer nachgeht, wird also nie gesendet; geht die Uhr vor, bleiben alte Läufe um die Abweichung länger offen.

Die Grenze ist im README genannt, aber zu schwach („legt entsprechend verschobene Startzeiten an“, ohne die Folge), und im selben Absatz steht „die Uhren der Prozesse gehen nicht ein“. Der Vertrag `contracts/ai.openapi.yaml` sagt ohne Einschränkung „hängt von der Uhr keines Prozesses ab“. Regel 6 lässt eine Grenze nur zu, wenn sie „genau in Vertrag, README und Übergabe“ steht; das ist im Vertrag nicht der Fall.

Die Grenze ist vermeidbar: `started_at` im Eintrag mit `clock_timestamp()` schreiben (oder `databaseNow()` in `admit` lesen und auch für den Tagesbeginn der Tagesgrenzen verwenden, damit Zählung und Startzeit dieselbe Uhr haben). Derselben Klasse gehören die übrigen Zeitwerte von `ai_run` an: `finished_at` junger Ausführungen kommt von der Prozessuhr (`finish`, `deliver`, Abbruch einer wartenden), bei der Deaktivierung aber von der Datenbank (`t.now`); bei abweichender Uhr kann `finished_at` vor `started_at` liegen. Empfehlung: alle Zeitwerte von `ai_run` aus der Datenbank, oder Vertrag und README nennen Folge und Reichweite genau.

### C3 · Niedrig · Die Uhr der Datenbank ist nur an Laufabruf, Liste, Aufräumen und Deaktivierung belegt (F4, H2)

`theAgeOfAnOpenExecutionFollowsTheClockOfTheDatabaseAndNeverTheClockOfTheProcess` stellt die Prozessuhr nur für Laufabruf, Liste und Aufräumen um. `lockLive` (Zeile 568, Start einer wartenden, Ergebnis, Fehler) und der Abbruch (Zeilen 698 und 715) lesen ebenfalls `databaseNow()`, aber kein Test variiert dort die Prozessuhr. Eine Gegenprobe, die an diesen drei Stellen `store.databaseNow()` durch `clock.instant()` ersetzt, würde nach meinem Lesen von keinem Test gefangen, weil alle übrigen Tests das Alter über `started_at` relativ zur Datenbank setzen und die Prozessuhr dabei gleich bleibt. Die Gegenproben `T157-F4-*` decken nur Laufabruf, Aufräumen und Deaktivierung ab. Für den Anspruch „jeder Schreibweg“ fehlt je Stelle ein Fall mit verstellter Prozessuhr und eine Gegenprobe.

## Hinweise

### H1 · S1 ist im Kern richtig, aber zu eng beschrieben (F3)

Richtig: Bei einem sonst gültigen Vorschlag mit `version: null` an der aktuellen Revision wirft schon die Prüfung des Vorschlags in `runs.suggestion` (über `stillValid`) den technischen Fehler, bevor `takeoverIn` den eigenen Zweig erreicht. Laufabruf und Übernahme antworten dann beide 500, so wie Regel 5 es verlangt.

Zu eng: Der Zweig in `takeoverIn` ist nicht nur nach einem Konfigurationswechsel erreichbar, sondern bei jeder Entwertung, die `load` vor dem Wächter entscheidet. Nach meinem Lesen von `RunService.load` gilt das auch für `ai.rights_changed`, wenn die Person `ai.use` im Projekt verliert, die Anforderung aber weiter lesen darf: Dann ist `requirements.editing` erfolgreich, `load` liefert die gespeicherten Bezüge mit `ai.rights_changed`, und die Übernahme antwortet 500, der Laufabruf 200 mit `ai.rights_changed`. Das ist kein falsches Verhalten (unbrauchbar in beiden Fällen, der Fehler ist der kaputte Eintrag), aber Gegenprüfung und Test nennen nur den Konfigurationswechsel. Vorschlag: den Rechtefall als zweite Variante in `storedReferencesOfADocumentThatCannotBeReadAreATechnicalError` und die Aussage in S1 auf „jede Entwertung vor dem Wächter (Konfiguration, Rechte der KI)“ erweitern, dazu den bewussten Unterschied zwischen Laufabruf (Grund) und Übernahme (500) bei einem entwerteten, kaputten Eintrag in einem Satz benennen. Ob das ein Befund ist: nein, solange es so benannt ist.

Daneben, schon in der Gegenprüfung erwähnt: Eine gespeicherte Revision über der aktuellen ist immer ein kaputter Eintrag (Revisionen wachsen nur), antwortet aber am Laufabruf `ai.source_changed` und an der Übernahme 412. Das gehört zur Klasse „kaputte Bezüge sind technisch“; mindestens als benannte Grenze aufnehmen.

### H2 · Der Konfigurationstest belegt die Zähler, nicht die Wege der Verwaltung (F2, S2)

Ich habe alle Schreiber von `ai_assignment`, `ai_model`, `ai_provider`, `ai_skill_version` und `ai_skill_selection` gelesen: `ConfigService.updateProvider`, `removeProvider`, `updateModel`, `removeModel`, die Zuordnung (`saveAssignment`, `clearAssignments`), `removeModelsOfProvider` und `SkillService` (Entwurf speichern und verwerfen, aktivieren, zurücksetzen). Jeder erhöht `version`, `revision`, `selection` oder ändert `state` beziehungsweise `number`, die der Vektor liest. Schlüssel, CA, Datenweg und `enabled` laufen über die Version des Zugangs. Die Freigabe von Klartext Hosts und die Regeln des Datenwegs kommen aus der Umgebung und ändern sich nicht zur Laufzeit. Einen Weg ohne Zähler habe ich nicht gefunden; S2 trägt damit für den heutigen Code.

Der Test ändert aber nur die Zähler direkt per SQL. Ob ein künftiger Verwaltungsweg die Zähler mitzieht, belegt nichts. Vorschlag: ein kurzer Test, der für jeden Verwaltungsweg den Vektor vor und nach dem Aufruf vergleicht (Ungleichheit verlangt), damit die Voraussetzung von S2 selbst geprüft ist.

### H3 · `waitsForALockOrFinishes` sieht jede wartende Sitzung der Datenbank (F2 Entzug)

Die Abfrage zählt alle Sitzungen mit `pg_blocking_pids` ungleich leer, nicht die Sitzung der geprüften Aktion und nicht nur ein Warten auf den Halter. Wartet gleichzeitig eine andere Sitzung (Hintergrundausführung, Aufräumen), meldet die Funktion „wartet“, obwohl die Aktion vielleicht schon durchgelaufen ist. Vorschlag: auf `pg_backend_pid()` des Halters einschränken (`holderPid = any(pg_blocking_pids(pid))`).

### H4 · Nicht nachgeprüft

F6 (Testersatz und Katalog), H2 und H3 des Codex Berichts habe ich nur gelesen: Die Schichtbezeichnung von `T155-P2-ai-40001` und die Zuordnung `assist.busy` und `ai.db_busy` im README stimmen mit dem Code überein. Den Testersatz und die Browserfälle habe ich nicht laufen lassen.

## Proben

Getrennter Arbeitsbaum des Commits 014ea5b, PostgreSQL 16 lokal, `mvn test -Dtest=…` je eine Methode, ohne Änderung am PR:

1. Ausgabe von `caller()` aller Lesungen in `AssistApiTest#everyReadOfTheSourcesOfATicketRunsInOneRepeatableReadTransaction`: 398 `filter`, 12 `route`, Lesungen des Schnappschusses der Route mit `filter` (C1).
2. Neue Probe in `AiApiTest`: Prozessuhr minus zehn Minuten, Probe starten, Ergebnis abwarten: `failed` mit `ai.interrupted`, gespeichert ebenso, Startzeit zehn Minuten vor der Datenbankzeit (C2).

Beide Läufe grün beendet (die Proben prüfen nichts, sie geben aus). Keine Vollsuite, keine Gegenproben mit dem Mutationswerkzeug.
