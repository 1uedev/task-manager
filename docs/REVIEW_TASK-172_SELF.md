# Eigene Gegenprüfung von TASK-172 vor dem Ergebnis PR

Gegenprüfung gegen den fertigen Stand (DEC-201) in der Form der Codex Berichte. Gegenstand sind die Befunde und Hinweise von `docs/REVIEW_TASK-170_CODEX_PR-436.md` und `docs/REVIEW_TASK-170_PR-436.md`. Dies ist kein Bericht einer getrennten Prüfung; sie folgt vor dem Ergebnis PR.

## Ergebnis

Die Anmeldung beendet die Sitzung, mit der die Anfrage kam, in derselben Transaktion, die die neue Sitzung anlegt und ein Einmalpasswort verbraucht (lokal und über das Verzeichnis). Der Aufruf von `sessions.logout` im Controller entfällt. Damit gibt es nach einem 503 keine festgeschriebene unzugestellte Sitzung und kein verbrauchtes Einmalpasswort mehr. `forgetFailures` fängt zusätzlich `TransactionException`. `AuthenticationFilter` beantwortet einen wiederholbaren Datenbankfehler der Sitzungssuche mit 503 `auth.busy`. Vertrag, erzeugte Typen, README, Meldung der Oberfläche und Testersatz sind angeglichen. Keine Migration, keine Änderung der Sperrfrist oder der Sperrfolge der Rechteprüfung.

## Rote Läufe auf main

Die neuen und verschärften Tests wurden vor der Behebung gegen den Stand von main ausgeführt (Auszüge: `/tmp/red-main-172-busy.txt`, `/tmp/red-main-172-ldap.txt` der Sitzung):

| Test | Stand auf main |
| --- | --- |
| `IdentityBusyApiTest.aBusyReplacementOfASessionLeavesTheOneTimePasswordOfTheNewAccountUnused` | rot: `one_time_used_at` gesetzt (F1) |
| `IdentityBusyApiTest.aLoginThatCannotEndTheSessionItReplacesInTimeIsBusy` (verschärft) | rot: Sitzungszahl 3 statt 2, eine Sitzung ohne Empfänger (F1) |
| `IdentityBusyApiTest.aCommittedLoginAndPasswordChangeStayCommittedWhenTheCounterTransactionFails` | rot: 500 bei `CannotCreateTransactionException` (F3) |
| `IdentityBusyApiTest.aSessionLookupThatWaitsForATableLockIsBusyBeforeAnyRouteRuns` | rot: 500 an `/api/v1/directory/accounts` (Filter, Codex H1) |
| `LdapLoginTest.aDirectoryLoginThatCannotEndTheSessionItReplacesLeavesNothingAndSucceedsWhenRepeated` | rot: Konto der ersten Anmeldung war angelegt und festgeschrieben (F1, Verzeichnis) |
| `LdapLoginTest.aCommittedDirectoryLoginStaysCommittedWhenTheCounterTransactionFails` | rot: 500 (F3, Verzeichnis) |

Auf main schon grün und deshalb ausdrücklich **Nachweise, keine Behebungen**: `everyRouteThatChecksARightIsBusyWhileTheAccountRowOfTheRequesterIsHeld` (acht Wege: `GET /session` als Verwaltung und als Person ohne Rechte, Audit Liste, Sitzungsdauer lesen und ändern, LDAP lesen, speichern, prüfen; dazu 200 an der Verzeichnisliste bei gehaltenen Zeilen), `aLogoutWaitingForTheSessionRowIsBusyAndKeepsTheCookies`, `aFailedAttemptThatCannotBeCountedAtTheSourceLeavesNoCounterOfTheNameEither`, `theReplacedSessionEndsWithTheNewOneAndNotBefore` (Verhalten nach außen gleich), `SessionServiceRaceTest` (zweiter Versuch nach `DuplicateKeyException`: Sperrfehler läuft durch, kein Fehlversuch gezählt, `assign` zweimal), `IdentityBusyConcurrencyTest` (beide Fälle). Die Wegetabelle von TASK-170 hatte `GET /session` und `DELETE /session` als sperrfrei geführt; das war falsch (Rechteprüfung, Sitzungszeile) und ist unten berichtigt.

## Wege der Klasse mit Nachweis

| Weg | Sperre | Nachweis |
| --- | --- | --- |
| Anmeldung lokal, Konto gehalten | Konto `for update` | `aLoginThatWaitsLongerThanTheLockTimeoutForTheAccountRowIsBusyAndLeavesNothing` |
| Anmeldung lokal, Einstellung der Dauer gehalten | Einstellung `for share` | `aLoginWaitingForTheSettingRowOfTheSessionDurationIsBusy` |
| Anmeldung mit Einmalpasswort | Konto | `aBusyLoginWithTheOneTimePasswordDoesNotConsumeIt` |
| Anmeldung mit Einmalpasswort über fremde Sitzung, alte Sitzungszeile gehalten | Sitzung `for update` | `aBusyReplacementOfASessionLeavesTheOneTimePasswordOfTheNewAccountUnused` (503, kein Cookie, Passwort unverbraucht, alte Sitzung unberührt, Wiederholung 200, alte Sitzung beendet) |
| Anmeldung über eigene Sitzung, Zeile gehalten | Sitzung | `aLoginThatCannotEndTheSessionItReplacesInTimeIsBusy` (Sitzungszahl unverändert, kein Cookie, danach 200 und genau eine Sitzung mehr) |
| Ende der alten Sitzung gehört zur neuen | Sitzung | `theReplacedSessionEndsWithTheNewOneAndNotBefore` (falsches Passwort lässt die alte Sitzung offen) |
| Falsches Passwort, Zähler gehalten | Zähler | `aWrongPasswordThatCannotBeCountedInTimeIsBusyNotAnInternalError` |
| Falsches Passwort, Zähler der Quelle gehalten | Zähler (eine Transaktion für Name und Quelle) | `aFailedAttemptThatCannotBeCountedAtTheSourceLeavesNoCounterOfTheNameEither` |
| Gelungene Anmeldung, Zähler nicht zu löschen | Zähler nach Commit | `aSuccessfulLoginIsNotLostWhenItsCounterCannotBeClearedInTime` und bei Transaktionsfehlern (`CannotCreateTransactionException`, `TransactionSystemException` mit 55P03 und mit 08006) `aCommittedLoginAndPasswordChangeStayCommittedWhenTheCounterTransactionFails` (Anmeldung und Passwortwechsel 200) |
| Verzeichnisanmeldung, Konto gehalten | Konto | `LdapLoginTest.aDirectoryLoginWaitingForALockLongerThanTheTimeoutIsBusyAndLeavesNothing` |
| Verzeichnisanmeldung, Einstellung gehalten, erste Anmeldung | Einstellung | derselbe Test (kein Konto, danach 200 mit genau einem Konto) |
| Verzeichnisanmeldung über fremde Sitzung, erste Anmeldung, alte Sitzungszeile gehalten | Sitzung | `aDirectoryLoginThatCannotEndTheSessionItReplacesLeavesNothingAndSucceedsWhenRepeated` (kein Konto, kein Audit Eintrag, danach 200) |
| Verzeichnisanmeldung, Zählerfehler nach dem Commit | Zähler | `aCommittedDirectoryLoginStaysCommittedWhenTheCounterTransactionFails` |
| Zweiter Versuch nach verlorenem Wettlauf der ersten Anmeldung | Konto im zweiten Versuch | `SessionServiceRaceTest` (Klassenebene, weil zwei Ausnahmen an derselben Stelle über HTTP nicht herstellbar sind) |
| Passwortänderung | Konto | `aPasswordChangeWaitingForTheAccountRowIsBusyAndChangesNothing` |
| Verwaltung der Konten (sechs Aufrufe), Anlegen, Verwaltungssperre, Dauer ändern, LDAP speichern | Konto, Sperre 7_240_001, Einstellung, LDAP Zeile | die Tests aus TASK-170 (unverändert grün) |
| `GET /session` mit Sitzung | Rechteprüfung: Konto, Sitzung `for share` (eigene Frist) | `everyRouteThatChecksARightIsBusyWhileTheAccountRowOfTheRequesterIsHeld` (Verwaltung und Person ohne Rechte), Vertrag nennt 503, Browsertest „session state that waited too long“ |
| `GET /accounts/audit`, `GET`/`PUT /settings/session-duration`, `GET`/`PUT /settings/ldap`, `POST /settings/ldap/test` | Rechteprüfung | derselbe Test, je ein Aufruf mit 503 und danach 200 |
| `DELETE /session` | Sitzung `for update` | `aLogoutWaitingForTheSessionRowIsBusyAndKeepsTheCookies` (503, keine Cookie Änderung, Sitzung offen, danach 204) |
| Suche der Sitzung im Filter, vor jedem Weg | Tabellensperre `access exclusive` | `aSessionLookupThatWaitsForATableLockIsBusyBeforeAnyRouteRuns` (Verzeichnisliste, Sitzungszustand, unbekannter Pfad) |
| `GET /directory/accounts` | keine eigene Sperre | im selben Test: 200 bei gehaltenen Konten, `grep` über `identity` zeigt `for update`/`for share`/`pg_advisory` nur in `AccountRepository`, `JdbcIdentityVerification`, `SessionDuration` |
| Acht Anmeldungen eines Kontos zugleich | Konto | `IdentityBusyConcurrencyTest.eight…` (alle acht warten gleichzeitig, belegt über `pg_stat_activity`, zwei Wellen, je Status, Code, `Retry-After`, kein Cookie, keine neue Sitzung) |
| Mischlast: Anmeldung über eigene Sitzung, Zustand, Abmelden, Verwaltungslesen | alle | `IdentityBusyConcurrencyTest.loginsOverOwnSessions…` (kein 500, `pg_stat_database.deadlocks` unverändert) |

## Sperrfolge der Anmeldung über eine Sitzung

Neu ist die Reihenfolge Einstellung (shared), Konto (update), alte Sitzung (update). Die Rechteprüfung nimmt Revision, Konto, Sitzung (je shared), der Passwortwechsel Konto, dann alle Sitzungen des Kontos, das Abmelden nur die Sitzungszeile. Ein Kreis bräuchte einen Weg, der eine Sitzungszeile hält und danach eine Kontozeile verlangt; so einen Weg gibt es nicht (`purgeOld` löscht Sitzungen und hält schon die Kontozeile). Die Mischlast mit zwei Konten, die sich gegenseitig über Sitzungen ersetzen, und die Zählung der Verklemmungen der Datenbank bestätigen das (`deadlocks` blieb unverändert). Grenze: Das ist ein Lauf mit sechs Personen und 60 Runden, kein Beweis.

## Mutationen

- Lokaler Pfad ohne `replaced` (`startSession(verified, now, null)`): `theReplacedSessionEndsWithTheNewOneAndNotBefore` und `aBusyReplacementOfASessionLeavesTheOneTimePasswordOfTheNewAccountUnused` rot.
- Verzeichnispfad ohne `replaced`: `aDirectoryLoginThatCannotEndTheSessionItReplacesLeavesNothingAndSucceedsWhenRepeated` rot.
- Die Behebungen von F3 und des Filters sind durch den Lauf auf main rot belegt (die Testfälle sind dieselben, die Gegenprobe ist der Stand ohne die Änderung). Weitere Mutationsläufe unterbleiben auf Anweisung (gezielte Tests, die CI führt den Rest aus).

## Grenzen

- Der erste Versuch des Filters bei einem Datenbankfehler ohne SQLSTATE einer Sperre bleibt 500 (kein Sperrfehler).
- Die Rechteprüfung behält ihre Frist von 5 Sekunden; die Tests der Verwaltungswege laufen deshalb parallel und dauern bis zu 5 Sekunden.
- Hinweis H4 des Codex Berichts (`retryable()` anderer Module bei SQLSTATE `null`) ist nicht Teil dieser Aufgabe.
- Der Browsertest für `GET /session` mit 503 zeigt die vorhandene Ansicht „Server nicht erreichbar“ mit „Erneut versuchen“; eine eigene Meldung für `auth.busy` an dieser Stelle gibt es nicht und ist nicht beauftragt.
