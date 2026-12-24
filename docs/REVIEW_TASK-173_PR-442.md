# Getrennte Claude Prüfung · TASK-173 · PR #442

**Empfehlung: annehmen.** Der Sperrkreis aus F1 des Codex Berichts zu TASK-172 ist geschlossen und am echten Code belegt. Ich habe in der Anmeldung und in den Wegen, die Sitzungs oder Kontozeilen halten, keinen weiteren Kreis gefunden. F2 ist als bestätigte Grenze einheitlich beschrieben, F3 ist durch ausgeführte Nachweise gedeckt. Es bleiben sieben Hinweise (H1 bis H7), keiner davon hindert die Abnahme. Dieser Bericht ersetzt die Codex Prüfung und ist keine unabhängige technische Prüfung im Sinn von DEC-040.

Geprüft wurde [PR #442](https://github.com/1uedev/task-manager/pull/442) auf `main` (Merge Commit `a1ed441`, Kopf vor dem Merge `3141450`) gegen den Stand davor (`6472bc2` für den Produktcode, `1c2a27f` für die Reservierung). Grundlage sind TASK-173 in `TODO.md` (Umfang 1 bis 5, Abnahmekriterien 1 bis 4), DEC-202, `docs/REVIEW_TASK-172_PR-439.md` (F1 bis F3, H1 bis H4), `docs/REVIEW_TASK-173_SELF.md` und der Prüfauftrag zu TASK-173. Ich habe zuerst Code, Tests und Texte gelesen und gemessen und erst danach `docs/REVIEW_TASK-173_CLAUDE.md` (die getrennte Prüfung vor dem Ergebnis PR) gelesen. Am Repository wurde nichts geändert. Das Wegwerfexperiment auf dem alten Produktcode lief in einem eigenen Worktree und ist wieder entfernt.

## Befunde

Keine. Die Begründung steht in den folgenden Abschnitten.

### Zu F1 des Codex Berichts (Sperrkreis über `purgeOld`): geschlossen

**Der Kreis war echt.** Ich habe `SessionService.java` im Worktree auf den Stand `6472bc2` zurückgesetzt und die beiden neuen F1 Tests laufen lassen. Beide sind rot: `IdentityBusyApiTest.aLoginNeverWaitsForAnExpiredSessionRowThatAnotherTransactionHolds` (503 `auth.busy` statt 200) und `IdentityBusyConcurrencyTest.aMassRevokeThatHoldsAnExpiredSessionRowOfTheOldSessionAccountNeverMakesALoginWaitForIt` (Anmeldung 503 statt 200). Im PostgreSQL Log meines Laufs steht derselbe Kreis wie im Codex Befund, wörtlich:

```
ERROR:  deadlock detected
Process 3262: delete from identity_session where expires_at < $1
Process 3261: update identity_session set revoked_at = $1, revoke_reason = $2 where account_id = $3 and revoked_at is null
```

Die Aussage der Selbstprüfung, nur diese zwei Tests seien auf main rot, stimmt. Ich habe alle vier betroffenen Klassen (`IdentityBusyApiTest` 29, `IdentityBusyConcurrencyTest` 3, `IdentityBusyTransactionTest` 1, `LdapLoginTest` 37) gegen den alten Produktcode gefahren: genau diese zwei Tests schlagen fehl, alle 68 anderen sind grün.

**Die Sperrfolge nach der Änderung** habe ich gegen den Code gelesen (`SessionService.startSession`, `endSessionWithoutWaiting`, `purgeOld`, `insertSession`, `DirectoryAccounts.assign`, `SessionDuration`, `AccountRepository`, `AccountService.revokeSessions`, `SessionRestore`, `JdbcIdentityVerification`):

1. Einstellung der Sitzungsdauer `for share`.
2. Konto `for update` (beim Verzeichnis zuvor `assign`: Konto per Kennung `for update`, sonst Einfügen von Konto und Audit).
3. Einmalpasswort verbrauchen, Verzeichnisname setzen: Updates auf die eigene, schon gesperrte Kontozeile.
4. `purgeOld`: `delete ... where id in (select id ... for update skip locked)`.
5. Alte Sitzung `for update skip locked`, bei Erfolg Update der eigenen Zeile.
6. Neue Sitzung einfügen: Primärschlüssel und Tokenhash sind Zufallswerte, die Fremdschlüsselprüfung greift auf die Kontozeile, die diese Transaktion schon hält. Auf `identity_session` gibt es keinen Fremdschlüssel von anderen Tabellen und keinen Trigger. Der einzige Trigger der Identität liegt auf `identity_account` (Portalfelder, V0034) und sperrt keine weitere Zeile.

Ab Schritt 4 wartet die Anmeldung auf keine Zeile mehr. Ein Kreis braucht eine Wartekante aus der Anmeldung heraus. Davor wartet sie nur auf die Einstellung und auf das Konto, und zwar ohne selbst etwas zu halten, das ein Halter dieser beiden Zeilen erwarten könnte:

* Wer die Einstellung exklusiv hält, ist nur `SessionDuration.change`. Sie nimmt die Einstellung vor allen Konten und Sitzungen, kann also nicht eine Kontozeile halten und dann auf die Einstellung warten.
* Wer eine Kontozeile hält und auf etwas wartet, das die Anmeldung hält, müsste auf die geteilte Einstellung oder auf eine vom ersten Verzeichnislogin neu eingefügte, noch nicht festgeschriebene Kontozeile warten. Die Einstellung ist geteilt kompatibel. Die neu eingefügte Zeile erwartet nur, wer denselben Namen oder dieselbe Kennung einfügt (`POST /accounts`, ein zweiter Erstlogin). Auch diese Wartenden halten keine Zeile, auf die die Anmeldung danach noch wartet.

**`skip locked` allein genügt.** Die Anweisung `purgeOld` kann auf keine Zeilensperre warten und bildet deshalb keine Wartekante. `EXPLAIN` zeigt, dass die Unterabfrage mit `LockRows` einmal in einen Hash läuft (Hash Semi Join, kein wiederholtes Sperren), der Löschlauf fasst nur diese gesperrten Zeilen an. Übersprungene Zeilen bleiben bis zur nächsten Anmeldung liegen und sammeln sich nicht an: Jede Anmeldung räumt alle dann freien abgelaufenen Zeilen auf, und gehalten werden die Zeilen nur für die Dauer einer fremden Transaktion. Dass nichts anderes sie aufräumt, ist der Zustand vor dieser Änderung. Die Reihenfolge von `purgeOld` vor der alten Sitzung ist Vorsorge, wie die Texte jetzt sagen (siehe H1).

**Die Wege anderer Module.** Außerhalb der Identität schreibt kein Java Code auf `identity_session`. Andere Module erreichen Konten und Sitzungen nur über `IdentityVerification` und `JdbcPermissions`: Konto `for share`, dann Sitzung `for share`, danach Zielkonten. Diese Wege halten Sitzungszeilen, erwarten aber nie eine Zeile, die eine Anmeldung nach ihrem Warten hält. Ihre eigenen Sperrfolgen untereinander gehören nicht zu TASK-173.

### Zu F2 (Grenze der alten Sitzung): einheitlich und genau gefasst

Ich habe die vier Stellen gegeneinander gelesen: Javadoc von `SessionService.login`, Kommentar in `SessionController`, `contracts/identity.openapi.yaml` (Beschreibung der Operation `login`) und `backend/README.md`. Sie sagen dasselbe: Eine von einer anderen Transaktion gehaltene Zeile der alten Sitzung wird übersprungen, die Anmeldung gelingt, die alte Sitzung wird nach dem Festschreiben einmal beendet, das wartet höchstens bis zur Sperrfrist und kann die Antwort so lange verzögern, scheitert es an einem Datenbankfehler, bleibt die alte Sitzung bis zu ihrem eigenen Ende gültig, das ihr Beginn plus die feste Sitzungsdauer nie übersteigt. Das letzte stimmt mit `resolve` überein (Minimum aus gespeichertem Ende und Beginn plus aktueller Dauer). Die Aussage, der Nachlauf verzögere die Antwort, stimmt: `endLeftover` läuft synchron in `login(...)` vor der Rückgabe, mit der Sperrfrist der Verbindung (5 s im Betrieb, `application.yaml`). Die erzeugten Typen `identity.d.ts` tragen denselben Text wie der Vertrag. Holgers Bestätigung vom 23. Dezember 2026 ist in TODO, Vertrag und Selbstprüfung als Grundlage genannt.

### Zu F3 (Nachweise): erfüllt, mit einer Abweichung vom Wortlaut des Kriteriums

Die Tests der drei Nachweisklassen sind vorhanden und grün (siehe Abschnitt Ausgeführt): Rollback nach den ersten Writes lokal mit Einmalpasswort und bei der ersten Verzeichnisanmeldung (Konto und Audit, Trigger mit `55P03` am Einfügen der Sitzung), der zweite Versuch der Verzeichnisanmeldung über HTTP in drei Ausgängen (Erfolg, Sperrfehler ohne Fehlversuch, zweiter Doppelschlüssel mit Fehlversuch), der Nachlauf bei Fehlern ohne Sperrfehler, beim Festschreiben und bei nicht öffenbarer Transaktion. Das wörtliche Kriterium „jeder Nachweis auf main rot“ ist nur für F1 erfüllbar, weil der Code bei F3 schon richtig war. Die Selbstprüfung sagt das offen, und die Wirksamkeit der übrigen Tests ist über Mutationen belegt, die ich lesend beurteile (siehe H5).

## Hinweise

### H1 · Die feste Warteschlange prüft nicht, dass die Zeilen in der angenommenen Reihenfolge liegen

`aMassRevokeThatHolds...` baut den Kreis über die körperliche Reihenfolge der Zeilen im Sammelwiderruf auf: Die abgelaufene Zeile E wird eingefügt, die offene Sitzung S gelöscht und wieder eingefügt, damit der Widerruf zuerst E und dann S erreicht. Das ist eine Annahme über die Zeilenablage und die Wahl des Plans, die der Test nicht feststellt. In meinem Lauf mit frischer Datenbank hat sie getragen (Test auf altem Code rot, Kreis im Log). Liegt S später einmal vor E, bleibt der Test grün, auch auf altem Code, und wäre für F1 leer. Vorschlag: als Vorbedingung im Test festhalten, dass E vor S liegt (zum Beispiel `ctid` der beiden Zeilen vergleichen), sonst fehlschlagen. Gemessen habe ich nur den Normalfall, nicht den Fall mit wiederverwendetem Platz nach einem Vacuum.

### H2 · Ein Zeitfenster von 400 ms im Nachlauftest

`aSkippedOldSessionIsEndedAfterTheCommitWhenItsRowIsFreedInTime` läuft in einer Klasse mit `lock_timeout = 400ms`. Der Test sieht den Wartenden des Nachlaufs, prüft dann zwei Zustände mit drei Abfragen und gibt erst danach die Zeile frei. Bei einem sehr langsamen Rechner kann die Frist des Nachlaufs vor der Freigabe ablaufen. Dann bleibt die alte Sitzung offen und die spätere Behauptung, sie sei beendet, schlägt fehl. Das ist unwahrscheinlich, in meinen Läufen trat es nicht auf, aber es ist das einzige Fenster dieser Art in den neuen Tests. Eine Frist von 2 bis 3 Sekunden in dieser Klasse würde es schließen, ohne die anderen Tests der Klasse zu ändern, die 400 ms nur als Beschleuniger der 503 Fälle brauchen.

### H3 · „Ab dem Sperren der alten Sitzung“ gilt auch ohne alte Sitzung

Javadoc, README und Vertrag sagen, die Anmeldung warte ab dem Sperren der alten Sitzung auf keine Zeile mehr. Bei einer Anmeldung ohne Sitzungscookie gibt es dieses Sperren nicht. Die Aussage stimmt trotzdem, aber genauer ist: ab der Bereinigung wartet die Anmeldung auf keine Zeile mehr, mit oder ohne alte Sitzung. Das ist eine Frage der Formulierung, keine des Verhaltens.

### H4 · Interne Begründungen im Vertrag und in den erzeugten Typen

Die Beschreibung der Operation `login` im öffentlichen Vertrag nennt jetzt Aufgabennummern, „allein das macht sie kreisfrei“ und „bekannte und bestätigte Grenze“. Für Clients sind der Ablauf (Sitzungswechsel, Nachlauf, 503 nur vor dem Festschreiben) und die Grenze der alten Sitzung maßgeblich, die Begründung der Sperrfolge gehört in README und Javadoc. Die erzeugten Typen übernehmen den Text. Das ist ein Stilpunkt, keine Abweichung von der Aufgabe.

### H5 · Mutationen und Zahlen der Selbstprüfung nur lesend beurteilt

Ich habe kein Mutationswerkzeug laufen lassen. Nach dem Lesen sind die genannten Mutationen aussagekräftig: Ohne gemeinsame Transaktion müssen die F3 Tests rot werden (Verbrauch des Einmalpassworts, alte Sitzung beendet, Konto angelegt), ohne `skip locked` der API Test mit 503. Der Warteschlangentest ist bei dieser Mutation grün, weil die Anmeldung mit der neuen Reihenfolge vor dem Sperren der alten Sitzung wartet und deshalb keine Kante bildet; er trägt damit die Reihenfolge, der API Test das `skip locked`. Beide Mittel genügen also einzeln, und die Selbstprüfung beschreibt das ohne Widerspruch. Die Zahlen der Tests (29, 3, 1, 37) stimmen mit meinen Läufen überein.

### H6 · Der skriptierte Doppelschlüssel des zweiten Versuchs ist kein echtes Rennen

`PausableAccountRepository.script` wirft den Doppelschlüssel schon beim Nachschlagen der Kennung, also vor jedem Write des ersten Versuchs. Er prüft deshalb die Antwort der Anmeldung nach dem zweiten Versuch, nicht dass der erste Versuch nichts zurückgelassen hat. Das echte Rennen (zwei erste Anmeldungen derselben Person) hat die Klasse `LdapLoginTest` schon aus früheren Aufgaben. Der Rollback nach den ersten Writes ist durch den Trigger Test abgedeckt. Es entsteht keine Lücke, nur eine Sorgfaltsgrenze der Beschreibung „beide Fehler nacheinander“, die man als Skript statt als Rennen lesen sollte.

### H7 · Hinweis H4 des Codex Berichts zu TASK-170 bestätigt, bleibt außerhalb

Zwölf Controller anderer Module bilden Sperrfehler mit `Set.of("55P03", "40P01", "40001").contains(sql.getSQLState())` ab: `PortalAccountsController`, `PermissionsController`, `AiRequests`, `RequirementRequests`, `ProjectController`, `WikiRequests`, `SearchController`, `GitRequests`, `AttachmentController`, `AssistRequests`, `TimeRequests` und `TicketController`. `Set.of(...).contains(null)` wirft eine `NullPointerException`. Der Identitätsclassifier (`BusyResponses.retryable`) prüft den SQLSTATE vorher auf `null`. Das ist weiter nicht Teil von TASK-173. Wenn Holger es behoben haben will, ist es ein eigener, kleiner und gleichförmiger Auftrag (eine gemeinsame Klassifikation statt zwölf Kopien, mit je einem Test mit SQLSTATE `null`).

## Abnahmekriterien

| Kriterium | Bewertung |
| --- | --- |
| 1 · Nach dem Sperren der alten Sitzung wartet die Anmeldung auf keine Zeile mehr, kein Sammelwiderruf, keine Verwaltungsaktion und kein Passwortwechsel bildet mit ihr einen Sperrkreis, die Sonde ist ein Test | Erfüllt. Zwei Tests, auf altem Code rot (503, Deadlock im Log), mit der Änderung grün. Lesend kein weiterer Kreis (siehe F1). Vorbehalt H1 zur Vorbedingung des Warteschlangentests. |
| 2 · Rollback nach den ersten Writes lokal und beim ersten Verzeichnislogin, HTTP Nachweis des zweiten Versuchs | Erfüllt. Die Nachweise sind grün, die Selbstprüfung nennt je eine Mutation. H6 zur Art des skriptierten Doppelschlüssels. |
| 3 · Fortbestand einer alten Sitzung genau und einheitlich beschrieben | Erfüllt. Javadoc, Controller, Vertrag, erzeugte Typen und README stimmen überein und mit `resolve`. |
| 4 · Wegetabelle, Texte und Tests stimmen mit dem Code überein, gezielte Tests laufen | Erfüllt. Jede Zeile der Wegetabelle der Selbstprüfung entspricht dem Code, auch die als „auf main schon grün“ bezeichneten Nachweise (gemessen). Abweichungen nur in H3 und H4 (Wortlaut). |

Die benannte Abweichung der Selbstprüfung, eine feste Pause von 2,5 Sekunden vor dem Lesen des Verklemmungszählers statt des Wartens auf den Zähler, nehme ich an. Ein Fortschrittssignal für die Statistik eines anderen Backends gibt es nicht, und der Zähler ist nur die zweite Linie: Ein Kreis endet als 503 und fällt den Statusprüfungen auf. Holger sollte die Abweichung vom Wortlaut des Umfangs 4 bei der Abnahme sehen.

## Ausgeführt

Lokal mit PostgreSQL 16.16 (nicht die gepinnte Version 18.6, also kein Nachweis für diese). Nur gezielte Klassen, kein Mutationswerkzeug, keine Vollläufe, keine Frontend und Browser Prüfungen.

* `IdentityBusyApiTest` (29), `IdentityBusyConcurrencyTest` (3), `LdapLoginTest` (37): alle 69 Tests grün.
* `IdentityBusyTransactionTest`, `SessionServiceRaceTest`, `BusyResponsesTest`: ohne Fehler (stiller Lauf, ohne Zählung ausgegeben).
* Dieselben vier Identitätsklassen gegen den alten `SessionService` (`6472bc2`) im Worktree: 70 Tests, zwei rot (die zwei F1 Tests), 68 grün.
* `EXPLAIN` des neuen `delete` auf der Datenbank eines Testlaufs: Hash Semi Join über `LockRows`, ein Durchlauf der Unterabfrage.
* `python3 scripts/validate_repository.py` und `python3 scripts/task_board.py --check`: grün.
* CI auf `a1ed441` zum Zeitpunkt der Prüfung: `frontend`, `repository-checks`, `image` und `qualification` erfolgreich, `backend` noch in Arbeit. Der Prüfauftrag nennt alle sechs Prüfungen auf dem PR Kopf `3141450` als grün. Das Ergebnis des `backend` Laufs auf dem Merge Commit habe ich nicht abgewartet.
* Das Maven Wrapper Skript konnte im Container keine Maven Distribution laden (Host `repo.maven.apache.org` nicht erreichbar), deshalb lief `mvn` aus dem System.

Nicht ausgeführt: die Vollsuiten, die Browser Suite, ein Mutationswerkzeug, die erneute Erzeugung der Typen mit `openapi-typescript` (ich habe den Text in `identity.d.ts` mit dem Vertrag verglichen: gleich).

## Empfehlung

Annehmen. H1 und H2 sind kleine, sinnvolle Härtungen der Tests, H3 und H4 Formulierungen, H5 bis H7 Feststellungen. Wenn Holger sie umgesetzt haben will, passen H1 bis H4 in eine kleine Nacharbeit, H7 gehört in einen eigenen Auftrag.
