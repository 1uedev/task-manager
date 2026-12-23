# Eigene Gegenprüfung von TASK-173 vor dem Ergebnis PR

Gegenprüfung gegen den fertigen Stand (DEC-202) in der Form der Codex Berichte. Gegenstand sind F1 bis F3 und H1 bis H4 von `docs/REVIEW_TASK-172_PR-439.md`. Dies ist kein Bericht einer getrennten Prüfung; sie folgt vor dem Ergebnis PR.

## Ergebnis

Die Anmeldung wartet ab dem Sperren der alten Sitzung auf keine Zeile mehr. Die Bereinigung abgelaufener Sitzungen (`purgeOld`) läuft vor der alten Sitzung und überspringt Zeilen, die eine andere Transaktion hält (`for update skip locked` in der Unterabfrage des `delete`). Damit gibt es keine Wartekante zwischen einer Anmeldung, die die alte Sitzung hält, und einem Sammelwiderruf, der eine abgelaufene Zeile desselben Kontos hält (F1). Die Grenze der alten Sitzung (F2) ist in `SessionService`, `SessionController`, Vertrag und README einheitlich gefasst; Holger hat sie am 23. Dezember 2026 im Thread bestätigt („F2 ist OK so wie beschrieben“). Die Nachweise von F3 sind gebaut: Fehler nach den ersten erfolgreichen Writes lokal (mit Einmalpasswort) und bei der ersten Verzeichnisanmeldung (Konto und Audit), der zweite Versuch der Verzeichnisanmeldung über HTTP mit einem kontrollierten Doppel, und die Tests der Hinweise H3 sind festgezogen. Keine Migration, keine Änderung der Sperrfrist oder der Sperrfolge der Rechteprüfung, kein neues Verhalten der Anmeldung nach außen.

## Rote Läufe auf main und Nachweise

Alle neuen Tests wurden vor der Behebung gegen den Stand von main (`1c2a27f`) ausgeführt.

| Test | Stand auf main | Nachweis |
| --- | --- | --- |
| `IdentityBusyApiTest.aLoginNeverWaitsForAnExpiredSessionRowThatAnotherTransactionHolds` (F1, Klasse: die Bereinigung wartet nie) | **rot**: 503 `auth.busy` statt 200, die Anmeldung wartete beim `delete` auf die gehaltene abgelaufene Zeile | Lauf auf main |
| `IdentityBusyConcurrencyTest.aMassRevokeThatHoldsAnExpiredSessionRowOfTheOldSessionAccountNeverMakesALoginWaitForIt` (F1, feste Warteschlange mit echtem Sammelwiderruf durch Deaktivierung) | **rot**: Anmeldung 503. Im PostgreSQL Log steht `deadlock detected`: `delete from identity_session where expires_at < $1` wartet auf den Widerruf, `update identity_session set revoked_at = $1, revoke_reason = $2 where account_id = $3 and revoked_at is null` wartet auf die Anmeldung. Der Kreis aus dem Befund ist damit am echten Code belegt | Lauf und Log auf main |
| `IdentityBusyApiTest.aFailureAfterTheFirstWritesOfALoginWithTheOneTimePasswordRollsBackEverything` (F3) | grün auf main | Der Code war schon richtig, der Nachweis fehlte. Mutation: Schreibschritte ohne gemeinsame Transaktion, dann rot (`one_time_used_at` gesetzt) |
| `IdentityBusyApiTest.aFailureAfterTheFirstWritesOfALoginWithThePasswordLeavesTheOldSessionOpen` (F3) | grün auf main | Dieselbe Mutation: rot (alte Sitzung beendet) |
| `LdapLoginTest.aFailureAfterAccountAndAuditOfAFirstDirectoryLoginRollsBackAllOfIt` (F3, Konto und Audit schon geschrieben, Einfügen der Sitzung scheitert per Trigger mit 55P03) | grün auf main | Mutation (keine Transaktion, `assign` ohne `MANDATORY`): rot (`no account` 1 statt 0) |
| `LdapLoginTest.theSecondAttemptOfADirectoryLoginAnswersByWhatItMeets` (F3, drei Fälle: Erfolg, Sperrfehler 503 ohne Fehlversuch, zweiter Doppelschlüssel 401 mit Fehlversuch) | grün auf main | Mutationen: zweiter Versuch entfernt, rot (401 statt 200); Sperrfehler des zweiten Versuchs zählt als Fehlversuch, rot (Zähler 1 statt 0) |
| `LdapLoginTest.aCommittedDirectoryLoginStaysCommittedWhenTheCounterRowIsHeld` (H3, Zähler wirklich gehalten) | grün auf main | Nachweis, kein roter Fall |

Das wörtliche Kriterium „jeder Test auf main rot“ trifft damit nur dort zu, wo sich das Verhalten ändert (F1). Die Fälle von F3 waren auf main richtig und sind jetzt Nachweise, deren Wirksamkeit je durch eine Mutation gezeigt ist.

## Sperrfolge aller Schreibschritte der Anmeldung

Reihenfolge nach der Änderung (lokal und Verzeichnis, gleiche Folge, `startSession`):

1. Einstellung der Sitzungsdauer, geteilt (`hoursForShare`)
2. Konto, `for update` (nur dieses Konto; beim Verzeichnis zuvor `assign`: Konto per Kennung, Konto per Name, Einfügen von Konto und Audit)
3. Einmalpasswort verbrauchen (Update auf die schon gesperrte Kontozeile)
4. Bereinigung abgelaufener Sitzungen, `for update skip locked`: wartet nie, hält die gelöschten Zeilen bis zum Commit
5. Alte Sitzung, `for update skip locked`: wartet nie; beenden, wenn frei, sonst nach dem Commit einmal
6. Neue Sitzung einfügen: Primärschlüssel und Hash des Tokens sind Zufallswerte (kein Warten auf eine andere Transaktion), die Fremdschlüsselprüfung nimmt `key share` auf die Kontozeile, die diese Transaktion schon `for update` hält

Ab Schritt 5 wartet die Transaktion auf keine Zeile mehr, ab Schritt 4 nie mehr auf eine Zeile der Sitzungen. Davor wartet sie nur auf Zeilen, die zu keiner Kante zu den Sitzungszeilen führen können: Einstellung, Konto. Begründung gegen jeden Sammelwiderruf: Ein Sammelwiderruf hält höchstens einige Sitzungszeilen und wartet auf andere Sitzungszeilen; die Anmeldung hält nie eine Sitzungszeile, auf die sie wartet, weil sie keine erwartet. Eine Anmeldung kann deshalb in keinem Kreis eine Kante ausgehend von Sitzungszeilen haben.

Hinweis zur Reihenfolge: Schritt 4 vor Schritt 5 ist die Vorgabe des Umfangs. Allein der Zusatz `skip locked` in Schritt 4 macht die Anmeldung kreisfrei; die Reihenfolge ist Vorsicht und von keinem Test festgehalten (die getrennte Prüfung hat die Umkehrung gemessen: beide F1 Tests bleiben grün). Beide Mittel wirken einzeln: Gemessen: Mutation „nur `skip locked` entfernt“ ist rot im API Test (503) und grün im Warteschlangentest, weil die Anmeldung dort vor dem Sperren der alten Sitzung wartet und deshalb keine Kante bildet. Die Umkehrung (Reihenfolge wie vorher, `skip locked` behalten) hat die getrennte Prüfung gemessen: beide Tests bleiben grün, die Reihenfolge ist also nicht nötig.

## Wege der Klasse (H1, ergänzt und berichtigt)

Wer hält oder erwartet Zeilen der Sitzungen, und was folgt daraus für die Anmeldung. Die Anmeldung wird gegen jeden Weg nur durch das eigene Warten gefährdet, nicht durch das Halten anderer; deshalb ist ein Test je Klasse (Halter gehalten, Anmeldung wartet nicht) ausreichend, die Wege werden der Reihe nach benannt.

| Weg | Hält oder erwartet | Zusammenhang mit der Anmeldung | Nachweis |
| --- | --- | --- | --- |
| Anmeldung (lokal, Verzeichnis) | siehe Sperrfolge | wartet ab Schritt 4 auf keine Sitzungszeile | `aLoginNeverWaitsForAnExpiredSessionRowThatAnotherTransactionHolds`, `aLoginOverASessionWhoseRowIsHeldDoesNotWaitForItAndSucceeds`, `LdapLoginTest.aDirectoryLoginOverASessionWhoseRowIsHeldDoesNotWaitForItAndSucceeds` |
| Abmelden | nur die eigene Sitzungszeile, wartet darauf | keine Kante aus der Anmeldung | `aLogoutWaitingForTheSessionRowIsBusyAndKeepsTheCookies` |
| Rechteprüfung | Konto vor Sitzung (geteilt), danach weitere Zeilen | hält die Sitzung geteilt, kann die Anmeldung nicht warten lassen (`skip locked`) | `aLoginIntoAnAccountThatAnActionOfTheOldSessionAlsoWantsNeitherDeadlocksNorFails`, `everyRouteThatChecksARightIsBusyWhileTheAccountRowOfTheRequesterIsHeld` |
| Passwortwechsel | Konto, dann alle offenen Sitzungen des Kontos (Sammel-Update) | wartet bei gehaltener Zeile bis zur Sperrfrist (503), hält Zeilen nur kurz | `aPasswordChangeWaitingForAnotherSessionRowOfTheSameAccountIsBusyAndChangesNothing`, dazu der echte Fall mit abgelaufener Zeile im Warteschlangentest (Deaktivierung, gleicher Sammelschritt `account_id = ? and revoked_at is null`) |
| Sammelwiderruf Deaktivieren, Zurücksetzen, Umstellen, Notreset (`AccountService.revokeSessions`) | Konto, dann Sitzungen des Kontos | wie der Passwortwechsel; Notreset und `bootstrapAdministrator` laufen nur über die Befehlszeile, ohne HTTP Antwort (ein Sperrfehler beendet den Befehl mit Fehler, wiederholbar) | `aMassRevokeThatHoldsAnExpiredSessionRowOfTheOldSessionAccountNeverMakesALoginWaitForIt` |
| Wiederherstellung (`SessionRestore.revokeAllSessions`) | alle offenen Sitzungen (`revoked_at is null`) | Betriebsweg ohne HTTP Antwort; hält mehr Zeilen als der Sammelwiderruf eines Kontos, aber dieselbe Art Kante (Zeilen nur halten, die die Anmeldung nie erwartet) | durch den Sammelwiderruf Test mit abgedeckt, kein eigener Test |
| Änderung der Sitzungsdauer (`SessionDuration.change`) | Einstellung `for update`, dann alle offenen Sitzungen | die Anmeldung hält die Einstellung geteilt und wartet deshalb davor, nicht danach | `aLoginWaitingForTheSettingRowOfTheSessionDurationIsBusy`, `changingTheSessionDurationWhileItsSettingRowIsHeldIsBusy` |
| Kontoanlage (`AccountService.create`) | Einfügen, eindeutiger Index des Namens | wartet auf eine offene Transaktion mit gleichem Namen (503); die erste Verzeichnisanmeldung ebenso | `creatingAnAccountWhoseNameIsBeingTakenByASlowRequestIsBusy`, `aFirstDirectoryLoginWaitingForAnOpenAccountOfTheSameNameIsBusyAndLeavesNothing` |
| Sitzungssuche (`resolve`, Filter) | nur lesend, `readOnly` | wartet auf keine Zeile außer bei einer Tabellensperre (503) | `aSessionLookupThatWaitsForATableLockIsBusyBeforeAnyRouteRuns` |
| Nachlauf der alten Sitzung (`endLeftover`) | die alte Sitzungszeile, wartet bis zur Sperrfrist | läuft nach dem Commit, hält keine andere Zeile, kann die Antwort bis zur Sperrfrist verzögern | `aSkippedOldSessionIsEndedAfterTheCommitWhenItsRowIsFreedInTime` |

## Nach dem 503 und Diagnose (H2)

Nach einem 503 `auth.busy` der Anmeldung ist nichts festgeschrieben: kein Verbrauch des Einmalpasswort, keine Sitzung, kein Konto und kein Audit der ersten Verzeichnisanmeldung, kein Fehlversuch, die Sitzung der Anfrage bleibt offen (belegt durch die drei Tests von F3). Ein verschluckter Fehler des Nachlaufs oder des Löschens des Zählers bleibt im Log als Warnung mit der Klasse des Fehlers (`The session a login replaced stays open until it expires: …`, `The counter of failed logins could not be cleared …`). Beim Nachlauf ist der gesamte Fehlerbereich `DataAccessException | TransactionException` gemeint (Sperrfehler, Verbindungsfehler, Fehler beim Öffnen oder Festschreiben), nicht nur die gehaltene Zeile.

## Festere Tests (H3)

- `aSkippedOldSessionIsEndedAfterTheCommitWhenItsRowIsFreedInTime` gibt die Zeile erst frei, wenn das konkrete Update des Nachlaufs wartet, und prüft vorher, dass die neue Sitzung festgeschrieben und die alte noch offen ist.
- Die Warteschlange `aLoginIntoAnAccountThatAnActionOfTheOldSessionAlsoWantsNeitherDeadlocksNorFails` zählt nur die Wartenden auf die Kontozeile (Text des Statements in `pg_stat_activity`) und nutzt zwei Clients derselben Sitzung (`ApiClient.sameSession`, zwei Tabs).
- `severalLoginsOfOneAccountAtOnceNeverEndInAnInternalError` bereitet alle acht Clients vor und gibt die Anfragen gemeinsam frei, in beiden Wellen.
- Der Verklemmungszähler wird in einer Hilfsmethode mit fester Wartezeit gelesen und im Javadoc als zweite Linie bezeichnet: Eine Verklemmung endet immer in einer Antwort 503, die die Statusprüfungen zuerst fangen. Die Wartezeit der Statistik bleibt eine Pause von 2,5 Sekunden (benannte Grenze: PostgreSQL meldet den Zähler bis zu einer Sekunde später, ein Fortschrittssignal gibt es dafür nicht).
- `LdapLoginTest` hält den Zähler jetzt wirklich (`aCommittedDirectoryLoginStaysCommittedWhenTheCounterRowIsHeld`), nicht nur über eine eingespritzte Ausnahme. Der zweite Versuch läuft über ein Skript im Testersatz des Kontospeichers (`PausableAccountRepository.script`), ein Eintrag je Versuch.
- `SessionServiceRaceTest` bleibt als Klassentest; der HTTP Weg und der Commit sind durch die Tests in `LdapLoginTest` belegt.

## Mutationen (gezielte Läufe, nicht das Werkzeug)

| Mutation | Erwartung | Ergebnis |
| --- | --- | --- |
| `skip locked` aus der Bereinigung entfernt | F1 Klassentest rot | rot (503); Warteschlangentest grün, weil die Reihenfolge schon trägt |
| Schreibschritte der Anmeldung ohne gemeinsame Transaktion (lokal, Verzeichnis, `assign` ohne `MANDATORY`) | alle drei F3 Tests rot | rot (Passwort verbraucht, alte Sitzung beendet, Konto angelegt) |
| zweiter Versuch der Verzeichnisanmeldung entfernt | Erfolgsfall rot | rot (401) |
| Sperrfehler des zweiten Versuchs zählt als Fehlversuch | Zählerfall rot | rot (1 statt 0) |

## Nachlauf bei anderen Fehlern (Prüfung F1) und weitere Hinweise

- Der Nachlauf (`endLeftover`) fängt `DataAccessException | TransactionException`. Je Klasse ein Test mit Mutation: Fehler der Datenbank ohne Sperrfehler (Trigger `before update`, SQLSTATE `XX000`): `anErrorThatIsNoLockFailureWhenTheOldSessionIsEndedAfterTheCommitKeepsTheLogin`; Fehler beim Festschreiben (aufgeschobener Constraint Trigger; Spring übersetzt ihn in eine `DataAccessException`): `aFailureAtTheCommitWhenTheOldSessionIsEndedAfterTheCommitKeepsTheLogin`; Transaktion lässt sich nicht öffnen (`CannotCreateTransactionException`, eine `TransactionException`, in `IdentityBusyTransactionTest`, weil ein Spion auf dem Transaktionsmanager in einer Klasse mit anderen Spionen die Stubs stört): `aTransactionThatCannotBeOpenedWhenTheOldSessionIsEndedAfterTheCommitKeepsTheLogin`. Alle drei: 200, Cookies, neue Sitzung, alte offen, Logzeile mit Klasse. Mutationen: Fang nur `DataAccessException` macht den Test der nicht öffenbaren Transaktion rot (500); Fang nur `TransactionException` macht die beiden Datenbankfehler Tests und den Sperrfrist Test rot.
- H4: `LdapLoginTest.aSecondAttemptOverASessionWhoseRowIsHeldSucceedsAndSkipsIt` belegt den zweiten Versuch (erster Doppelschlüssel) über eine gehaltene alte Sitzung: 200, Konto einmal, alte Sitzung offen.
- H2 (Prüfung): Die feste Pause der Statistik von 2,5 Sekunden ist eine benannte Abweichung vom Wortlaut „bis zum Fortschritt des Zählers“, weil ein Fortschrittssignal des Statistik Flush eines anderen Backends fehlt; der Zähler ist die zweite Linie hinter den Statusprüfungen.
- H3 (Prüfung): Die Grenze der alten Sitzung heißt „bis zu ihrem eigenen Ende, das ihr Beginn plus die feste Sitzungsdauer nie übersteigt“.

## Grenzen

- Die Grenze der alten Sitzung (Zeile gehalten und Nachlauf gescheitert: bis zum Ablauf gültig, höchstens die feste Sitzungsdauer) ist bestätigt, aber nicht beseitigt.
- Der Nachlauf wartet bis zur Sperrfrist (5 Sekunden im Betrieb) und kann die Antwort so lange verzögern.
- Notreset, `bootstrapAdministrator` und Wiederherstellung haben keinen HTTP Weg; ein Sperrfehler beendet den Befehl, er wird wiederholt.
- Andere Module behalten ihre Abbildung von Sperrfehlern (Hinweis H4 des Codex Berichts zu TASK-170, weiter nicht Teil).
- Gelaufen sind nur gezielte Klassen: `IdentityBusyApiTest` (29), `IdentityBusyConcurrencyTest` (3), `IdentityBusyTransactionTest` (1), `LdapLoginTest` (37), `SessionServiceRaceTest`, `BusyResponsesTest`, `IdentityApiTest`, `IdentityHardeningTest`. Die übrigen Suiten laufen in der CI.
