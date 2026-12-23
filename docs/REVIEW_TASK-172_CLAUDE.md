# Claude Prüfung · TASK-172 vor dem Ergebnis PR

**Empfehlung: nachbessern, klein.** Ein neuer Befund (F1) und drei Hinweise (H1 bis H3). Alle Befunde und Hinweise der beiden Berichte zu TASK-170 sind geschlossen, mit einer Ausnahme: Die neue Sperrfolge der Anmeldung erzeugt einen Sperrkreis, den die Selbstprüfung ausdrücklich ausschließt. Er endet als 503, nie als 500, ist aber mit Sonde belegt und gegen die Aussagen in README und Selbstprüfung.

Geprüft: Branch `claude/project-thread-wawjf8` auf `7d05735` gegen `origin/main` auf `ed0e9f1`. Grundlage sind `docs/REVIEW_TASK-170_CODEX_PR-436.md` (F1 bis F4, H1 bis H3, H4 gehört nicht dazu), `docs/REVIEW_TASK-170_PR-436.md` (F1, F2, H1 bis H4) und `docs/REVIEW_TASK-172_SELF.md`. Am Branch wurde nichts geändert.

## Was lief

Lokal mit PostgreSQL 16.16, kein Nachweis für die gepinnte Version, nur gezielt:

* `BusyResponsesTest` (4), `SessionServiceRaceTest` (1), `IdentityBusyApiTest` (21), `IdentityBusyConcurrencyTest` (2), `LdapLoginTest` (32): alle grün.
* `app.test.mjs` mit den drei Busy Fällen (Anmeldung, Passwortwechsel, Sitzungszustand) gegen den gebauten `dist`: grün.
* Die neuen Tests von `IdentityBusyApiTest` und `LdapLoginTest` gegen den Produktionscode von main: 6 rot (F1 lokal mit Einmalpasswort, F1 lokal mit Sitzungszahl 3 statt 2, F1 Verzeichnis, F3 lokal, F3 Verzeichnis, Filter). Die Zahl und die Gründe der Selbstprüfung stimmen.
* `validate_repository.py`, `task_board.py --check`, `git diff --check origin/main...HEAD`: in Ordnung.
* Drei eigene Sonden (Quelle als Anhang `ProbeT172CrossAccount.java.txt`, nicht im Repository): Mischlast mit Histogramm, Passwortwechsel bei gehaltener Fremdsitzung, Anmeldung über fremde Sitzung gegen Verwaltungsaktion.

Nicht gelaufen, bewusst: Vollläufe, Mutationswerkzeug, die Browser Gesamtsuite.

## Befund

### F1 · Mittel · Die Anmeldung über eine fremde Sitzung bildet mit jeder Aktion dieser Sitzung, die danach ein anderes Konto sperrt, einen Sperrkreis

Die Selbstprüfung und das README sagen: „kein Weg nimmt eine Sitzungszeile vor einer Kontozeile, es entsteht also kein Kreis“. Das stimmt nicht. Jede Anfrage mit Rechteprüfung hält die Sitzungszeile ihrer Person (`for share`, aus `currentFullSessionEnd`) bis zum Commit und nimmt danach weitere Zeilen. Die Verwaltung der Konten sperrt dann das Zielkonto (`for update`). Die neue Anmeldung nimmt umgekehrt zuerst das Konto, bei dem sich die Person anmeldet, und dann die Sitzungszeile, mit der die Anfrage kam.

Kreis: Eine Person A hat eine Sitzung. Mit demselben Cookie (zweiter Tab) meldet jemand das Konto B an, während A eine Verwaltungsaktion mit Ziel B ausführt.

* Anmeldung: hält Konto B (update), wartet auf Sitzung A (update).
* Verwaltungsaktion: hält Sitzung A (share), wartet auf Konto B (update).

Vorher gab es das nicht, weil die alte Sitzung erst nach dem Commit in einer eigenen Transaktion beendet wurde.

Beleg (Sonde, `lock_timeout` der Testklasse auf 4 s, damit die Verklemmungserkennung von PostgreSQL vor der Sperrfrist greift; Konto B ist vorher gehalten, damit die Reihenfolge der Warteschlange fest ist):

```
Branch 7d05735:  login=200  deactivate=503 auth.busy  pg_stat_database.deadlocks +1
main  ed0e9f1:   login=200  deactivate=200            deadlocks +0
```

Die Antwort ist also richtig behandelt (503 statt 500, nichts halb geschrieben, Wiederholung möglich), aber es ist eine echte Verklemmung und eine Verschlechterung gegenüber main. Gelesen, nicht ausgeführt: dasselbe gilt für jede Route eines anderen Moduls, die nach der Rechteprüfung eine Kontozeile mit `for share` nimmt (`accountIsActive`, `accountExists` für Zuständige, Mitglieder, Portalkontakt), gegen eine Anmeldung desselben Kontos über die Sitzung der Person. Die Mischlast (`loginsOverOwnSessions…`) enthält keine Verwaltungsaktion mit Zielkonto und bemerkt den Kreis deshalb nicht; ihre Aussage „keine Verklemmung“ gilt nur für das, was sie mischt.

Die umgekehrte Reihenfolge (Sitzung vor Konto) ist keine Lösung: Sie bildet dann in demselben Konto einen Kreis mit der Rechteprüfung, die Konto vor Sitzung nimmt.

Vorschlag, klein: Die Anmeldung wartet nie auf die alte Sitzung. In der Transaktion beenden, was ohne Wartezeit gesperrt werden kann (`… where id = ? and revoked_at is null and id in (select id from identity_session where id = ? for update skip locked)`), und eine übersprungene Zeile nach dem Commit einmal bestmöglich beenden, mit Fang von `DataAccessException` und `TransactionException` und Log, wie bei `forgetFailures`. Dann gibt es keine Warteflanke auf die Sitzungszeile, 503 entsteht aus dieser Stelle nicht mehr, ein Einmalpasswort bleibt unberührt, und die Person bekommt ihre neue Sitzung. Die alte Sitzung kann in diesem seltenen Fall bis zum Ablauf offen bleiben; das ist ein Wechsel der Zusage (heute: 503 und alte Sitzung unverändert) und gehört in Vertrag, README und die Tests `aLoginThatCannotEndTheSessionItReplacesInTimeIsBusy`, `aBusyReplacementOfASession…` und den Verzeichnisfall. Gleichwertig ist, den Kreis als bekannte, wiederholbare Grenze zu führen: Aussagen in README und Selbstprüfung berichtigen, die Sonde als Test festhalten (Erwartung: eine der beiden Anfragen 503, nie 500, keine halbe Wirkung) und die Wahl Holger überlassen. Ich empfehle die erste Lösung, weil Codex die falsche Aussage sonst als Befund wiederfindet und die zweite Lösung nur die Aussage ändert.

In beiden Fällen die Sonde als dauerhaften Test mit fester Warteschlange aufnehmen, auch für die Anmeldung über die eigene Sitzung gegen eine Aktion derselben Person.

## Hinweise

### H1 · Mischlast und Nachweis der Verklemmungsfreiheit

`loginsOverOwnSessionsAndAdministrativeReadsNeverEndInAnInternalErrorOrADeadlock` erlaubt 401 und 503. Meine Sonde mit dem Histogramm lief zweimal mit 40 statt 15 Runden: ausschließlich 200 (1080) und 204 (240), kein 401, kein 503. Die Erlaubnis ist zu weit und würde eine Verklemmung (503 mit 40P01) oder einen Fehler der Anmeldung verdecken. Dazu liest der Test den Zähler `pg_stat_database.deadlocks` sofort nach dem Lauf; PostgreSQL meldet Statistik mit bis zu einer Sekunde Verzögerung. Vorschlag: nur 200 und 204 zulassen, vor dem Lesen des Zählers kurz warten, und eine Verwaltungsaktion mit Zielkonto in die Mischung nehmen (siehe F1).

### H2 · Wortlaut in Vertrag und README

* Vertrag `Busy`: „Das gilt für jeden Weg unter `/api`“ liest sich, als fange der Server jeden Sperrfehler jedes Moduls ab. Es gilt nur für die Wege des Identitätsmoduls und für die Suche der Sitzung im Filter. Ebenso das README („an jedem Weg unter `/api`“).
* Vertrag `login`: „ein Einmalpasswort des angemeldeten Kontos ist nicht verbraucht“ ist doppeldeutig (die Person ist bereits mit einem anderen Konto angemeldet). Gemeint ist das Konto, bei dem sich die Person anmeldet.
* README: „Ohne Sperre bleiben nur die Verzeichnisliste und die öffentlichen Lesewege“. Die Suche der Sitzung im Filter läuft auch dort, wenn ein Cookie mitkommt; „ohne Zeilensperre“ trifft es.
* Nach F1 die Aussage zur Sperrfolge neu fassen.

### H3 · Zwei Wege nur durch Klassenschluss belegt

* Passwortwechsel bei gehaltener Sitzungszeile eines anderen Browsers desselben Kontos (das Widerrufen der Sitzungen sperrt diese Zeile): Sonde 503 `auth.busy`, Kennwort unverändert, Wiederholung 200. Das Verhalten ist richtig; es fehlt der Test, und die Wegetabelle nennt für den Passwortwechsel nur das Konto.
* Erste Verzeichnisanmeldung, die am Einfügen des Kontos auf einen offenen Eintrag mit demselben Namen wartet (55P03 statt `DuplicateKeyException`): nur als Klassentest des zweiten Versuchs (`SessionServiceRaceTest`) belegt. Der Bericht von Codex nennt das Warten beim Einfügen der Anmeldung ausdrücklich; ein HTTP Test mit gehaltenem, nicht festgeschriebenem Konto gleichen Namens fehlt.

## Bestätigt

Codex:

* **F1** (Einmalpasswort und unzugestellte Sitzung): Das Beenden der alten Sitzung liegt in `startSession`, nach Konto und Einmalpasswort, vor `purgeOld` und Einfügen, für lokale und Verzeichniskonten; der Aufruf im Controller ist entfallen, die Zählerbereinigung folgt erst nach dem Commit. Test mit Kontowechsel prüft 503, kein Cookie, Einmalpasswort frei, keine Sitzung des Zielkontos, alte Sitzung offen und die unveränderte Wiederholung. Rot auf main (belegt). Der Rest nur über F1 meiner Sonde.
* **F2** (Wege ohne Nachweis): `GET /session` (mit und ohne Rechte), Audit Liste, Sitzungsdauer lesen und ändern, LDAP lesen, speichern und prüfen, `DELETE /session` (Cookies bleiben), Filter bei Tabellensperre, Verzeichnisliste ohne Sperre sind je mit HTTP Test belegt; sie sind auf main schon grün und in der Selbstprüfung richtig als Nachweis, nicht als Behebung benannt. Ein 503 Erwartung beweist, dass der Weg die Sperre wirklich erreicht, ein leerer Test ist hier nicht möglich. Zweiter Versuch der Verzeichnisanmeldung: `SessionServiceRaceTest` belegt Durchlauf des Sperrfehlers, keine Zählung, zweimal `assign`. Rollback nach begonnenen Schreibvorgängen: Test mit Konto und Audit Eintrag der ersten Anmeldung.
* **F3** (Zählerbereinigung): `forgetFailures` fängt `DataAccessException` und `TransactionException`. Tests für `CannotCreateTransactionException` und zwei `TransactionSystemException` an Anmeldung und Passwortwechsel (lokal) und an der Verzeichnisanmeldung, rot auf main.
* **F4** (Vertrag, README, Meldung): `GET /session` hat 503, 19 Operationen, 18 mit `Busy` plus der eigene 503 der Anmeldung; erzeugte Typen stimmen mit dem Vertrag überein. Meldung `login.error.busy` ohne „Anmeldung“ und ohne das Konto als alleinigen Grund (de und en). Browserersatz liefert `Retry-After` und Fälle für Passwortwechsel und Sitzungszustand; zwei neue Browsertests grün. Offen nur H2.
* **H1** (Reichweite): `AuthenticationFilter` fängt wiederholbare Fehler der Sitzungssuche (`retryable`, sonst unverändert weitergereicht) und antwortet 503 mit `Retry-After`. Außer Filter und Controllern greift keine Stelle vor dem Dispatcher auf die Datenbank (`OncePerRequestFilter` gibt es nur noch für Korrelation und Header).
* **H2, H3** (Zähler, rote Fälle): Der Test für das Zählen am Namen und an der Quelle in einer Transaktion ist gültig: `count` nimmt zuerst den Namen, dann die Quelle. Die sechs roten Fälle sind belegt.

Claude (PR #437):

* **F1**: wie Codex F1, `aBusyReplacementOfASessionLeavesTheOneTimePasswordOfTheNewAccountUnused`.
* **F2**: Vertrag, erzeugte Typen, Test (alle acht Wege) und berichtigte Wegetabelle.
* **H1 bis H4**: Abmelden getestet, Meldung ohne „Anmeldung“, Wege je Verwaltungsroute im Test aufgezählt, Oberfläche beim Laden mit 503 mit Browsertest („Erneut versuchen“).

Umfang: keine Migration, keine Änderung der Sperrfrist, keine Wiederholung auf dem Server, H4 von Codex (andere Module) nicht angefasst.

## Hinweis zur Selbstprüfung

Die Tabelle „Sperrfolge der Anmeldung über eine Sitzung“ und der Absatz „Grenze: sechs Personen und 60 Runden, kein Beweis“ sind ehrlich benannt, aber der Satz „Ein Kreis bräuchte … so einen Weg gibt es nicht“ ist falsch (F1). Die Mutationsangaben stützen sich auf Läufe, deren Auszüge in `/tmp` der Sitzung liegen und nicht im Repository; für die Abnahme genügt mein Lauf auf main, der dieselben sechs roten Fälle zeigt.

## Empfehlung

Nachbessern, klein: F1 (Auswahl der Lösung, Sonde als Test), H1 bis H3 mitnehmen, README und Selbstprüfung berichtigen. Keine Migration, keine Rechteänderung. Danach sehe ich keinen offenen Punkt der beiden Berichte.

## Behebung der Befunde (Stand der Behebung)

* **F1:** Die Anmeldung wartet nie auf die Zeile der alten Sitzung (`for update skip locked` in der Transaktion, eine übersprungene Zeile wird nach dem Commit einmal bestmöglich beendet, sonst läuft sie ab). Die Sonde ist als Test mit fester Warteschlange aufgenommen (`aLoginIntoAnAccountThatAnActionOfTheOldSessionAlsoWantsNeitherDeadlocksNorFails`, rot bei `for update` ohne `skip locked`). Zusage in Vertrag, README, Selbstprüfung und den drei Tests angepasst.
* **H1:** Mischlast lässt nur 200 und 204 zu, wartet 1,5 s vor dem Lesen des Zählers und enthält Verwaltungsaktionen mit Zielkonto.
* **H2:** Wortlaut in Vertrag (`Busy`, `login`) und README berichtigt.
* **H3:** Tests für den Passwortwechsel bei gehaltener Sitzungszeile eines anderen Browsers und die erste Verzeichnisanmeldung, die am Einfügen wartet.
