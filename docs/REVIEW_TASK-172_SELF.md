# Eigene Gegenprüfung von TASK-172 vor dem Ergebnis PR

Gegenprüfung gegen den fertigen Stand (DEC-201) in der Form der Codex Berichte. Gegenstand sind die Befunde und Hinweise von `docs/REVIEW_TASK-170_CODEX_PR-436.md` und `docs/REVIEW_TASK-170_PR-436.md`. Dies ist kein Bericht einer getrennten Prüfung; sie folgt vor dem Ergebnis PR.

## Ergebnis

Die Anmeldung beendet die Sitzung, mit der die Anfrage kam, in derselben Transaktion, die die neue Sitzung anlegt und ein Einmalpasswort verbraucht (lokal und über das Verzeichnis), **ohne auf deren Zeile zu warten** (`for update skip locked`); eine gehaltene Zeile wird nach dem Festschreiben einmal bestmöglich beendet. Der Aufruf von `sessions.logout` im Controller entfällt. Damit gibt es an dieser Stelle kein 503 mehr, keine festgeschriebene unzugestellte Sitzung und kein verbrauchtes Einmalpasswort ohne Sitzung. Die erste Fassung wartete auf die Zeile und bildete damit einen Sperrkreis mit Aktionen der alten Sitzung (Befund F1 der getrennten Prüfung, `docs/REVIEW_TASK-172_CLAUDE.md`, mit Sonde belegt); sie ist durch diese Fassung ersetzt. `forgetFailures` fängt zusätzlich `TransactionException`. `AuthenticationFilter` beantwortet einen wiederholbaren Datenbankfehler der Sitzungssuche mit 503 `auth.busy`. Vertrag, erzeugte Typen, README, Meldung der Oberfläche und Testersatz sind angeglichen. Keine Migration, keine Änderung der Sperrfrist oder der Sperrfolge der Rechteprüfung.

## Rote Läufe auf main

Die neuen und verschärften Tests wurden vor der Behebung gegen den Stand von main ausgeführt (Auszüge: `/tmp/red-main-172-busy.txt`, `/tmp/red-main-172-ldap.txt` der Sitzung):

| Test | Stand auf main |
| --- | --- |
| `IdentityBusyApiTest.aReplacementOverAHeldSessionDeliversTheSessionOfTheNewAccountAndConsumesItsOneTimePasswordWithIt` (erste Fassung als 503 Test) | rot: `one_time_used_at` gesetzt bei 503 und ohne Cookie (F1); in der jetzigen Fassung 200 mit Sitzung |
| `IdentityBusyApiTest.aLoginOverASessionWhoseRowIsHeldDoesNotWaitForItAndSucceeds` (erste Fassung `aLoginThatCannotEndTheSessionItReplacesInTimeIsBusy`, verschärft) | rot: Sitzungszahl 3 statt 2, eine Sitzung ohne Empfänger (F1) |
| `IdentityBusyApiTest.aCommittedLoginAndPasswordChangeStayCommittedWhenTheCounterTransactionFails` | rot: 500 bei `CannotCreateTransactionException` (F3) |
| `IdentityBusyApiTest.aSessionLookupThatWaitsForATableLockIsBusyBeforeAnyRouteRuns` | rot: 500 an `/api/v1/directory/accounts` (Filter, Codex H1) |
| `LdapLoginTest.aDirectoryLoginOverASessionWhoseRowIsHeldDoesNotWaitForItAndSucceeds` (erste Fassung als 503 Test) | rot: Konto der ersten Anmeldung war angelegt und festgeschrieben (F1, Verzeichnis) |
| `LdapLoginTest.aCommittedDirectoryLoginStaysCommittedWhenTheCounterTransactionFails` | rot: 500 (F3, Verzeichnis) |

Auf main schon grün und deshalb ausdrücklich **Nachweise, keine Behebungen**: `everyRouteThatChecksARightIsBusyWhileTheAccountRowOfTheRequesterIsHeld` (acht Wege: `GET /session` als Verwaltung und als Person ohne Rechte, Audit Liste, Sitzungsdauer lesen und ändern, LDAP lesen, speichern, prüfen; dazu 200 an der Verzeichnisliste bei gehaltenen Zeilen), `aLogoutWaitingForTheSessionRowIsBusyAndKeepsTheCookies`, `aFailedAttemptThatCannotBeCountedAtTheSourceLeavesNoCounterOfTheNameEither`, `theReplacedSessionEndsWithTheNewOneAndNotBefore` (Verhalten nach außen gleich), `SessionServiceRaceTest` (zweiter Versuch nach `DuplicateKeyException`: Sperrfehler läuft durch, kein Fehlversuch gezählt, `assign` zweimal), `IdentityBusyConcurrencyTest` (beide Fälle). Die Wegetabelle von TASK-170 hatte `GET /session` und `DELETE /session` als sperrfrei geführt; das war falsch (Rechteprüfung, Sitzungszeile) und ist unten berichtigt.

## Wege der Klasse mit Nachweis

| Weg | Sperre | Nachweis |
| --- | --- | --- |
| Anmeldung lokal, Konto gehalten | Konto `for update` | `aLoginThatWaitsLongerThanTheLockTimeoutForTheAccountRowIsBusyAndLeavesNothing` |
| Anmeldung lokal, Einstellung der Dauer gehalten | Einstellung `for share` | `aLoginWaitingForTheSettingRowOfTheSessionDurationIsBusy` |
| Anmeldung mit Einmalpasswort | Konto | `aBusyLoginWithTheOneTimePasswordDoesNotConsumeIt` |
| Anmeldung mit Einmalpasswort über fremde Sitzung, alte Sitzungszeile gehalten | Sitzung, nicht abgewartet (`skip locked`) | `aReplacementOverAHeldSessionDeliversTheSessionOfTheNewAccountAndConsumesItsOneTimePasswordWithIt` (200, Cookies, Passwort verbraucht mit ausgelieferter Sitzung) |
| Anmeldung über eigene Sitzung, Zeile gehalten | Sitzung, nicht abgewartet | `aLoginOverASessionWhoseRowIsHeldDoesNotWaitForItAndSucceeds` (200, neue Sitzung, alte bleibt offen: bekannte Grenze) |
| Alte Sitzung nach dem Festschreiben beenden, Zeile nur kurz gehalten | Sitzung nach Commit | `aSkippedOldSessionIsEndedAfterTheCommitWhenItsRowIsFreedInTime` (Warten belegt über `pg_stat_activity`, danach alte Sitzung beendet) |
| Anmeldung in ein Konto, das eine Aktion der alten Sitzung auch sperrt | Konto B, Sitzung A | `aLoginIntoAnAccountThatAnActionOfTheOldSessionAlsoWantsNeitherDeadlocksNorFails` (feste Warteschlange wie die Sonde der Prüfung; beide 200, `deadlocks` unverändert; rot bei `for update` ohne `skip locked`, belegt durch Mutation) |
| Passwortwechsel bei gehaltener Sitzungszeile eines anderen Browsers | Sitzungen des Kontos | `aPasswordChangeWaitingForAnotherSessionRowOfTheSameAccountIsBusyAndChangesNothing` (503, Hash unverändert, Wiederholung 200) |
| Erste Verzeichnisanmeldung wartet am Einfügen auf offenes Konto gleichen Namens | eindeutiger Index | `LdapLoginTest.aFirstDirectoryLoginWaitingForAnOpenAccountOfTheSameNameIsBusyAndLeavesNothing` (503, nichts angelegt, nach Rücknahme 200 mit einem Konto) |
| Ende der alten Sitzung gehört zur neuen | Sitzung | `theReplacedSessionEndsWithTheNewOneAndNotBefore` (falsches Passwort lässt die alte Sitzung offen) |
| Falsches Passwort, Zähler gehalten | Zähler | `aWrongPasswordThatCannotBeCountedInTimeIsBusyNotAnInternalError` |
| Falsches Passwort, Zähler der Quelle gehalten | Zähler (eine Transaktion für Name und Quelle) | `aFailedAttemptThatCannotBeCountedAtTheSourceLeavesNoCounterOfTheNameEither` |
| Gelungene Anmeldung, Zähler nicht zu löschen | Zähler nach Commit | `aSuccessfulLoginIsNotLostWhenItsCounterCannotBeClearedInTime` und bei Transaktionsfehlern (`CannotCreateTransactionException`, `TransactionSystemException` mit 55P03 und mit 08006) `aCommittedLoginAndPasswordChangeStayCommittedWhenTheCounterTransactionFails` (Anmeldung und Passwortwechsel 200) |
| Verzeichnisanmeldung, Konto gehalten | Konto | `LdapLoginTest.aDirectoryLoginWaitingForALockLongerThanTheTimeoutIsBusyAndLeavesNothing` |
| Verzeichnisanmeldung, Einstellung gehalten, erste Anmeldung | Einstellung | derselbe Test (kein Konto, danach 200 mit genau einem Konto) |
| Verzeichnisanmeldung über fremde Sitzung, erste Anmeldung, alte Sitzungszeile gehalten | Sitzung, nicht abgewartet | `aDirectoryLoginOverASessionWhoseRowIsHeldDoesNotWaitForItAndSucceeds` (200, Konto angelegt; ohne Halten wird die alte Sitzung beendet) |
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
| Mischlast: Anmeldung über eigene Sitzung, Zustand, Abmelden, Verwaltungslesen und Verwaltungsaktionen auf die Konten der Anmeldenden | alle | `IdentityBusyConcurrencyTest.loginsOverOwnSessions…` (nur 200 und 204 zugelassen, `deadlocks` nach 1,5 s Wartezeit der Statistik unverändert) |

## Sperrfolge der Anmeldung über eine Sitzung

Die Anmeldung nimmt Einstellung (shared), Konto (update) und wartet auf keine Sitzungszeile (`for update skip locked`, danach einmal bestmöglich nach dem Commit). Die Rechteprüfung nimmt Revision, Konto, Sitzung (je shared) und danach weitere Zeilen (Zielkonten der Verwaltung, Zuständige, Mitglieder), der Passwortwechsel Konto, dann alle Sitzungen des Kontos, das Abmelden nur die Sitzungszeile. Die erste Fassung wartete mit gehaltenem Konto B auf die Sitzungszeile von A; eine Verwaltungsaktion von A mit Ziel B hält diese Zeile und wartet auf B: ein Kreis, den meine erste Fassung der Tabelle („so einen Weg gibt es nicht“) übersehen hatte, weil sie nur Wege der Anmeldung selbst verglich. Jetzt wartet keine Anmeldung auf eine Sitzungszeile, es gibt also keine Kante von einer Anmeldung zu einer Sitzung; die übrigen Wege nehmen Konto vor Sitzung oder nur eine Sitzung. Die Umkehr (Sitzung vor Konto) wäre ein Kreis mit der Rechteprüfung und wurde deshalb nicht gewählt. Nachweis: die Sonde der Prüfung als Test mit fester Warteschlange, Mutation (`skip locked` entfernt, beide Tests rot) und die Mischlast mit Verwaltungsaktionen. Grenze: Läufe sind keine Beweise; die Aussage stützt sich auf die Aufzählung der Sperren in `AccountRepository`, `JdbcIdentityVerification`, `SessionDuration` und die Wege oben.

## Mutationen

- Lokaler Pfad ohne `replaced` (`startSession(verified, now, null)`, erste Fassung): `theReplacedSessionEndsWithTheNewOneAndNotBefore` und der Test mit Einmalpasswort rot.
- Verzeichnispfad ohne `replaced` (erste Fassung): der Verzeichnisfall rot.
- `for update skip locked` zu `for update` (jetzige Fassung): `aLoginIntoAnAccountThatAnActionOfTheOldSessionAlsoWantsNeitherDeadlocksNorFails` und `aLoginOverASessionWhoseRowIsHeldDoesNotWaitForItAndSucceeds` rot (503).
- Die Behebungen von F3 und des Filters sind durch den Lauf auf main rot belegt (die Testfälle sind dieselben, die Gegenprobe ist der Stand ohne die Änderung). Weitere Mutationsläufe unterbleiben auf Anweisung (gezielte Tests, die CI führt den Rest aus).

## Grenzen

- Die alte Sitzung bleibt bis zu ihrem Ablauf offen, wenn ihre Zeile bei der Anmeldung gehalten ist und auch der Versuch nach dem Commit (Sperrfrist) nicht gelingt. Das Cookie der Person wird mit der Anmeldung ersetzt; offen bleibt sie nur für eine Anfrage, die dasselbe Cookie schon mitbringt.
- Ein Datenbankfehler ohne SQLSTATE einer Sperre bleibt im Filter 500 (kein Sperrfehler).
- Die Rechteprüfung behält ihre Frist von 5 Sekunden; die Tests der Verwaltungswege laufen deshalb parallel und dauern bis zu 5 Sekunden.
- Hinweis H4 des Codex Berichts (`retryable()` anderer Module bei SQLSTATE `null`) ist nicht Teil dieser Aufgabe.
- Der Browsertest für `GET /session` mit 503 zeigt die vorhandene Ansicht „Server nicht erreichbar“ mit „Erneut versuchen“; eine eigene Meldung für `auth.busy` an dieser Stelle gibt es nicht und ist nicht beauftragt.
