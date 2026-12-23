# Eigene Gegenprüfung von TASK-170 vor dem Ergebnis PR

Gegenprüfung gegen den fertigen Stand (DEC-200). Gegenstand ist der Befund aus den Läufen von TASK-168: Wartet eine zweite Anmeldung desselben Kontos an der Kontozeile länger als die Sperrfrist der Datenbank (`lock_timeout` 5 s), endete sie mit 500 `server.internal_error`. Dies ist kein Bericht einer getrennten Prüfung.

## Ergebnis

Alle HTTP Wege des Identitätsmoduls, die Kontozeilen, die Zeile der Sitzungsdauer, die Zeile der LDAP Einstellungen oder die Verwaltungssperre nehmen, beantworten 55P03, 40P01 und 40001 (auch als `PessimisticLockingFailureException` oder an beliebiger Stelle der Ursachenkette) mit 503 `auth.busy` und `Retry-After: 1`. Ein Fehlversuch wird dabei nicht gezählt, ein Einmalpasswort nicht verbraucht, keine Sitzung ausgeliefert. Eine Änderung der Sperrfrist, der Sperrfolge oder eine Migration gibt es nicht.

## Rote Läufe auf main

Der Test `IdentityBusyApiTest` (14 Fälle) wurde vor der Behebung gegen den Stand von main ausgeführt: 14 von 14 Fällen rot, jeweils mit 500 statt 503 (Lauf lokal, PostgreSQL 16, `Tests run: 14, Failures: 14`). Nach der Behebung: 14 von 14 grün. `LdapLoginTest.aDirectoryLoginWaitingForALockLongerThanTheTimeoutIsBusyAndLeavesNothing` war ohne `BusyResponses` rot (500).

## Wege der Klasse mit Nachweis

| Weg | Sperre | Nachweis |
| --- | --- | --- |
| Anmeldung lokal, Kontozeile gehalten | Konto `for update` | `aLoginThatWaitsLongerThanTheLockTimeoutForTheAccountRowIsBusyAndLeavesNothing` (503, keine neue Sitzung, keine Zählerzeile, danach 200) |
| Anmeldung lokal, Zeile der Sitzungsdauer gehalten | Einstellung `for share` | `aLoginWaitingForTheSettingRowOfTheSessionDurationIsBusy` |
| Anmeldung mit Einmalpasswort | Konto `for update` | `aBusyLoginWithTheOneTimePasswordDoesNotConsumeIt` (`one_time_used_at` bleibt leer) |
| Falsches Passwort, Zählerzeile gehalten | Zähler (eigene Transaktion) | `aWrongPasswordThatCannotBeCountedInTimeIsBusyNotAnInternalError` (503, danach 401) |
| Gelungene Anmeldung, Zähler nicht zu löschen | Zähler nach dem Commit | `aSuccessfulLoginIsNotLostWhenItsCounterCannotBeClearedInTime` (200); ohne `forgetFailures` rot |
| Anmeldung über bestehende Sitzung, alte Sitzungszeile gehalten | Sitzung | `aLoginThatCannotEndTheSessionItReplacesInTimeIsBusy` |
| Acht gleichzeitige Anmeldungen eines Kontos | Konto | `severalLoginsOfOneAccountAtOnceNeverEndInAnInternalError` (alle 503, danach 200 und 503 je Wiederholung) |
| Passwortänderung | Konto | `aPasswordChangeWaitingForTheAccountRowIsBusyAndChangesNothing` (Hash unverändert) |
| Konten: umbenennen, Wartezeit aufheben, deaktivieren, aktivieren, auf lokal umstellen, Passwort zurücksetzen | Konto, Verwaltungssperre | `everyAdministrationCallOnAHeldAccountIsBusyAndKeepsTheAccount` (Audit und Hash unverändert) |
| Konto anlegen | eindeutiger Index | `creatingAnAccountWhoseNameIsBeingTakenByASlowRequestIsBusy` |
| Verwaltungssperre gehalten | Beratungssperre 7_240_001 | `anAdministrationRequestWaitingForTheAdministrationLockIsBusy` |
| Rechteprüfung hinter den Verwaltungsrouten | eigene Konto- und Sitzungszeile `for share` | `anAdministrationRequestWhoseOwnAccountRowIsHeldIsBusy` (Liste der Konten) |
| Sitzungsdauer ändern | Einstellung `for update` | `changingTheSessionDurationWhileItsSettingRowIsHeldIsBusy` |
| LDAP Einstellungen speichern | Zeile `identity_ldap_setting` | `changingTheLdapSettingsWhileTheirRowIsHeldIsBusy` |
| Verzeichnisanmeldung, bestehendes Konto gehalten | Konto | `LdapLoginTest` (503, keine neue Sitzung, danach 200) |
| Verzeichnisanmeldung, erste Anmeldung, Einstellungszeile gehalten | Einstellung | `LdapLoginTest` (503, kein Konto angelegt, danach 200 mit genau einem Konto) |
| Zweiter Versuch der Verzeichnisanmeldung nach `DuplicateKeyException` | Konto | durch Lesen belegt, nicht einzeln ausgeführt: der zweite Aufruf von `transaction.execute` liegt in keinem eigenen `catch` für Datenbankfehler, ein 55P03 läuft ungefangen zum Advice |
| Verzeichnisliste, Abmelden, `GET /session` | keine Sperre (lesen) | Filter und Routen lesen ohne `for update`; geprüft mit `grep` über `identity` (nur `AccountRepository`, `JdbcIdentityVerification`, `SessionDuration`) |

Die Sperren des Moduls sind durch eine Suche nach `for update`, `for share` und `pg_advisory` über `identity` aufgezählt; jede Fundstelle liegt hinter einer der Zeilen der Tabelle.

## Reihenfolgen

Sperre vor der Anmeldung (Kontozeile, Einstellungszeile), Sperre während des Einfügens (eindeutiger Index beim Anlegen), Sperre am Zähler bei Fehlversuch und bei Erfolg, Sperre an der alten Sitzung beim Ersetzen, mehrere gleiche Anmeldungen zugleich und Wiederholung nach der Freigabe sind je ein Fall.

## Mutationen

- `BusyResponses` entfernt: `LdapLoginTest` und `IdentityBusyApiTest` rot (500).
- `try/catch` in `forgetFailures` entfernt: `aSuccessfulLoginIsNotLostWhenItsCounterCannotBeClearedInTime` bekommt 503 statt 200 und ist rot.
- Zuordnung `'auth.busy'` in `LoginPage.tsx` entfernt: neuer Browsertest rot (`pass 0 fail 1`), danach wiederhergestellt.

## Befunde der Prüfung selbst

- **S1, `retryable` mit SQLSTATE `null`.** `Set.of(...).contains(null)` wirft eine `NullPointerException`; der Fall (Ausnahme ohne SQLSTATE in der Kette) wurde durch `BusyResponsesTest` gefunden und in `BusyResponses.retryable` behoben. Die Kopien von `retryable()` in anderen Modulen haben denselben Fehler; sie liegen außerhalb des Auftrags und sind als Hinweis unten festgehalten.

## Grenzen

- Beendet die Anmeldung über eine bestehende Sitzung deren alte Sitzung und wartet diese Zeile zu lange, ist die neue Sitzung bereits festgeschrieben, wird aber nicht ausgeliefert. Sie läuft unbenutzt ab (fester Zeitraum seit der Anmeldung). Die Antwort ist trotzdem 503, die Wiederholung gelingt.
- Wird der Zähler nach gelungener Anmeldung nicht gelöscht, bleibt er bis zum Ablauf nach einer Stunde stehen.
- Der Server wiederholt nie selbst; die Wiederholung ist Sache des Aufrufers.
- Andere Module behalten ihre eigene Abbildung (`account.busy` und andere).

## Hinweis ohne Auftrag

Die Kopien von `retryable()` der übrigen Module prüfen `Set.of("55P03","40P01","40001").contains(sqlState)` und werfen bei einer Ausnahme ohne SQLSTATE eine `NullPointerException`. Es braucht eine eigene Aufgabe, falls Holger es will.

## Was lief und was nicht

Gezielt gelaufen: `IdentityBusyApiTest`, der neue Fall in `LdapLoginTest`, `BusyResponsesTest`, Typprüfung, Einheitentests der Oberfläche (`i18n`, `problem`) und der neue Browsertest. Nicht gelaufen: die volle Backend Suite, die volle Browser Suite und Mutationswerkzeuge; das übernimmt die CI.
