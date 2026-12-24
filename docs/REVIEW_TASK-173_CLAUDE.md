# Claude Prüfung · TASK-173 vor dem Ergebnis PR

**Empfehlung: nachbessern, klein.** Ein Befund (F1, ein Nachweis fehlt, der Code ist richtig) und fünf Hinweise (H1 bis H5). Der Produktcode von F1 bis F3 des Codex Berichts ist nach meiner Prüfung richtig und schließt die Klasse. Es gibt keinen weiteren Sperrkreis der Anmeldung gegen Sammelwiderrufe oder Verwaltungswege. Offen ist nur, dass Umfang 3 für den Nachlauf bei anderen Fehlern als einer gehaltenen Zeile auch einen Test verlangt und dort eine Mutation überlebt.

Geprüft: Branch `claude/project-thread-wawjf8` auf `a471220` gegen `origin/main` auf `1c2a27f`. Grundlage sind `docs/REVIEW_TASK-172_PR-439.md` (F1 bis F3, H1 bis H4), der Umfang und die Abnahmekriterien von TASK-173 in `TODO.md` und `docs/REVIEW_TASK-173_SELF.md`. Am Branch wurde nichts geändert; Mutationen liefen als Wegwerfänderung am Arbeitsbaum und wurden jeweils mit `git checkout` zurückgenommen.

## Was lief

Lokal mit PostgreSQL 16.16 (kein Nachweis für die gepinnte Version), nur gezielte Klassen, kein Mutationswerkzeug, keine Vollläufe:

* `IdentityBusyApiTest` (27), `IdentityBusyConcurrencyTest` (3), `LdapLoginTest` (36), `SessionServiceRaceTest` (1), `BusyResponsesTest` (4): alle grün. Die Zahlen der Selbstprüfung stimmen.
* `validate_repository.py`, `task_board.py --check`, `git diff --check origin/main...HEAD`: in Ordnung.
* Die erzeugten Typen `frontend/src/api/generated/identity.d.ts` habe ich nicht neu erzeugt (kein `node_modules`), aber Zeile für Zeile mit der Änderung in `contracts/identity.openapi.yaml` verglichen: gleich.
* `EXPLAIN (ANALYZE)` des neuen `delete ... where id in (select ... for update skip locked)` auf einer Tabelle mit 60 000 Zeilen, bei 5 und bei 30 000 abgelaufenen Zeilen: Die Unterabfrage läuft genau einmal (HashAggregate bzw. Hash Semi Join), kein Nested Loop mit wiederholtem Sperren, Index auf `expires_at` wird genutzt.

Nicht gelaufen, bewusst: Vollläufe, die Browser Suite, die gepinnte PostgreSQL Version.

## Rote Läufe auf main

Ich habe nur `SessionService.java` auf den Stand von main gesetzt und die neuen Tests laufen lassen.

| Test | Stand auf main | Selbstprüfung |
| --- | --- | --- |
| `aLoginNeverWaitsForAnExpiredSessionRowThatAnotherTransactionHolds` (F1) | rot, 503 statt 200 | stimmt |
| `aMassRevokeThatHoldsAnExpiredSessionRowOfTheOldSessionAccountNeverMakesALoginWaitForIt` (F1, feste Warteschlange) | rot, 503 `auth.busy` statt 200 | stimmt |
| `aFailureAfterTheFirstWritesOfALoginWithTheOneTimePasswordRollsBackEverything`, `aFailureAfterTheFirstWritesOfALoginWithThePasswordLeavesTheOldSessionOpen`, `LdapLoginTest.aFailureAfterAccountAndAuditOfAFirstDirectoryLoginRollsBackAllOfIt`, `theSecondAttemptOfADirectoryLoginAnswersByWhatItMeets`, `aCommittedDirectoryLoginStaysCommittedWhenTheCounterRowIsHeld` (F3) | alle fünf grün | stimmt; der Code war richtig, es fehlte der Nachweis |

Die feste Warteschlange ist ein echter Kreis, kein Zufall: Der Halter der abgelaufenen Zeile E gibt erst frei, wenn der Widerruf in der Schlange steht, und die Anmeldung hält dann die alte Sitzung S. Das entspricht dem Kreis aus dem Codex Befund F1.

## Mutationen, nachgespielt

| Mutation | Erwartung der Selbstprüfung | Mein Ergebnis |
| --- | --- | --- |
| nur `skip locked` aus `purgeOld` entfernt | API Test rot, Warteschlangentest grün | bestätigt (503, bzw. grün) |
| Reihenfolge wie vorher (`purgeOld` nach der alten Sitzung), `skip locked` behalten | in der Selbstprüfung „nicht gemessen“ | **beide Tests grün**: Die Reihenfolge ist für die Kreisfreiheit nicht nötig und durch keinen Test belegt (H1) |
| Schreibschritte der lokalen Anmeldung ohne gemeinsame Transaktion (`startSession` ohne `transaction.execute`) | beide lokalen F3 Tests rot | bestätigt (Einmalpasswort verbraucht, alte Sitzung beendet) |
| `endLeftover` fängt nur `PessimisticLockingFailureException` | nicht aufgeführt | rot in `aLoginOverASessionWhoseRowIsHeldDoesNotWaitForItAndSucceeds` und `LdapLoginTest.aDirectoryLoginOverASessionWhoseRowIsHeldDoesNotWaitForItAndSucceeds`: Der Sperrfehler des Nachlaufs kommt nicht als diese Klasse an, der weite Fang von `DataAccessException` ist also nötig und getragen |
| `endLeftover` fängt nur `DataAccessException` (ohne `TransactionException`) | nicht aufgeführt | **alle grün**: siehe F1 |

Die Mutationen „zweiter Versuch entfernt“ und „Sperrfehler des zweiten Versuchs zählt als Fehlversuch“ habe ich nicht wiederholt; die Tests sind nach dem Lesen aussagekräftig (drei Fälle mit je einem Eintrag im Skript, geprüft werden Status, Code, Header, Cookies, Konto und Zähler).

## Befund

### F1 · Niedrig bis mittel · Der Nachlauf bei anderen Fehlern als einer gehaltenen Zeile hat keinen Test

Umfang 3 von TASK-173 sagt wörtlich: „dem Fall, in dem der Nachlauf auch an anderen Datenzugriffsfehlern scheitert, und der Wartezeit des Nachlaufs bis zur Sperrfrist sind Text und Test gewidmet.“ Der Text steht in README, Vertrag und Javadoc (`DataAccessException | TransactionException`, „kann auf jedem Fehler der Datenbank scheitern“). Ein Test existiert nur für die gehaltene Zeile (Sperrfrist, 503 bleibt aus, alte Sitzung offen) und für die Freigabe innerhalb der Frist.

Beleg: Streicht man `TransactionException` aus dem Fang von `endLeftover`, bleiben alle 38 Tests von `IdentityBusyApiTest` und `LdapLoginTest` grün, die den Nachlauf berühren. Ein Fehler beim Öffnen oder Festschreiben der Nachlauf Transaktion, oder ein Fehler der Datenbank, der kein Sperrfehler ist (zum Beispiel Verbindungsabbruch, Klasse 08), würde nach einer Änderung als 500 an die Person gehen, deren Anmeldung längst festgeschrieben ist, und die neuen Cookies gingen verloren. Das ist genau das Fehlerbild, das TASK-172 für den Zähler geschlossen hat; für den Nachlauf ist es nur durch den Fang im Code geschützt, nicht durch einen Test.

Vorschlag: Ein Test, in dem die alte Sitzung gehalten wird und der Nachlauf an einem Nicht Sperrfehler scheitert, mit Erwartung 200, neue Sitzung und Cookies vorhanden, alte Sitzung offen, Logzeile mit der Klasse. Der einfachste Weg ist ein Trigger `before update on identity_session`, der mit einem anderen SQLSTATE als 55P03 (zum Beispiel `XX000` oder `08006`) scheitert; der Nachlauf ist bei gehaltener alter Zeile das einzige Update auf `identity_session` in dieser Anmeldung. Für `TransactionException` genügt ein Testersatz des Transaktionsmanagers für genau diesen Aufruf, wie er im Zählertest (`CannotCreateTransactionException`, `TransactionSystemException`) schon benutzt wird. Beides lokal mit je einer Mutation zu prüfen ist ein kleiner Aufwand.

## Hinweise

### H1 · Die Reihenfolge von `purgeOld` vor der alten Sitzung ist unnötig und ungetestet

Der Umfang verlangt `skip locked` und die Reihenfolge. Gemessen: Mit `skip locked` allein sind beide F1 Tests grün, auch wenn `purgeOld` wieder nach der alten Sitzung läuft. Die Reihenfolge ist also harmlos, aber keine Bedingung der Kreisfreiheit und kein Test fällt, wenn sie jemand zurückdreht. Die Selbstprüfung beschreibt sie als „zusätzlich nützlich“ und hat die Umkehrung „nicht gemessen“; sie ist jetzt gemessen. Entweder den Satz in Selbstprüfung und README („läuft vor der alten Sitzung“) als reine Vorsicht kennzeichnen oder einen Test ergänzen, der die Anweisungsfolge der Anmeldung festhält. Ich würde den Text anpassen, kein Test ist dafür nötig.

### H2 · Die Statistik wartet weiter mit einer festen Pause

Umfang 4 nennt „Wartezeit der Statistik bis zum Fortschritt des Zählers statt fester Pause“. Umgesetzt ist eine Pause von 2,5 Sekunden mit Begründung (kein Fortschrittssignal für den Statistik Flush eines anderen Backends). Die Begründung stimmt nach meiner Kenntnis von PostgreSQL 15 und höher (`pg_stat_force_next_flush()` wirkt nur im eigenen Backend). Die Abweichung ist benannt, der Zähler ist zudem die zweite Linie hinter den Statusprüfungen, die einen Kreis ohnehin als 503 fangen. Ich nehme sie als benannte Grenze an; Holger sollte sie bei der Abnahme als Abweichung vom wörtlichen Umfang sehen.

### H3 · „Spätestens nach der festen Sitzungsdauer“ ist mehrdeutig

Vertrag und README sagen, die alte Sitzung bleibe „bis zu ihrem Ablauf (spätestens nach der festen Sitzungsdauer) gültig“. Gemeint ist das Ende der alten Sitzung, also höchstens ihr Beginn plus Dauer (im Code: das Minimum aus gespeichertem Ende und Beginn plus aktueller Dauer). Gelesen als „nach der Anmeldung plus Dauer“ wäre die Aussage zu großzügig. Vorschlag: „spätestens zu ihrem eigenen Ende, das ihr Beginn plus die feste Sitzungsdauer nie übersteigt“.

### H4 · Zweiter Versuch der Verzeichnisanmeldung zusammen mit einer gehaltenen alten Sitzung ist nur durch Lesen belegt

`left` wird im zweiten Versuch neu gesetzt (`left.set(!endSessionWithoutWaiting(...))` bei `replaced != null`), und bei einem Fehler des zweiten Versuchs wird `left` nicht ausgewertet. Beides ist nach dem Code richtig (ich habe alle Reihenfolgen durchgesehen: Duplikat, dann Erfolg mit freier oder gehaltener alter Sitzung; Duplikat, dann Sperrfehler; Duplikat, dann Duplikat). Ein Test der Kombination „erster Versuch Duplikat, alte Sitzung beim zweiten Mal gehalten“ fehlt. Das Skript `PausableAccountRepository.script` würde ihn erlauben. Kein Befund, weil der Code die Reihenfolgen deckt.

### H5 · Texte der Selbstprüfung

Die Wegetabelle, die Sperrfolge und die Zahlen der Tests stimmen mit dem Code überein. Zwei Kleinigkeiten: In der Zeile „Anmeldung“ steht „wartet nach Schritt 3 auf keine Sitzungszeile“, die Sperrfolge darunter sagt „ab Schritt 4 nie mehr auf eine Zeile der Sitzungen“; gemeint ist dasselbe, die Zeile sollte „ab Schritt 4“ sagen. Und die Zeile „Wiederherstellung“ nennt als Nachweis nur die Gleichheit der Klasse, der Sammelwiderruf Test deckt sie über denselben Update Ausdruck ab (`account_id = ? and revoked_at is null` gegen `revoked_at is null`): Die Wiederherstellung hält mehr Zeilen, aber dieselbe Art Kante. Ein eigener Test lohnt nicht.

## Geprüft ohne Befund

* **Sperrfolge.** Einstellung (shared), Konto (update), Einmalpasswort (eigene Zeile), Bereinigung (`skip locked`), alte Sitzung (`skip locked`), neues Einfügen (Zufallswerte, Fremdschlüsselprüfung auf der selbst gehaltenen Kontozeile). Nach der Sperre der alten Sitzung wartet die Anmeldung auf keine Zeile mehr; vorher wartet sie nur auf Einstellung und Konto, die zu keiner Kante über Sitzungszeilen führen. Das gilt für lokale und Verzeichnisanmeldung gleich, `assign` liegt vor allem davon.
* **Sammelwiderrufe aller Wege.** Passwortwechsel, Deaktivieren, Zurücksetzen, Umstellen halten Konto, dann Sitzungen des Kontos; Notreset und Wiederherstellung laufen nur über die Befehlszeile. Jede Wartekante eines Sammelwiderrufs geht auf Zeilen, die eine Anmeldung nur hält, ohne danach zu warten. Die Anmeldung beendet eine gehaltene alte Sitzung nie in der Transaktion, sondern danach einmal ohne weitere Sperren (`endLeftover`).
* **Rechteprüfung.** Sie nimmt Konto vor Sitzung (`currentFullSessionEnd`), ihre Kanten zu Sitzungszeilen sind `for share` und kommen nie hinter einer Zeile, die eine Anmeldung hält und auf die sie wartet.
* **Änderung der Sitzungsdauer.** Die Anmeldung hält die Einstellung geteilt; die Änderung wartet davor, nicht danach.
* **Der `delete ... in (select ... for update skip locked)`** löscht und sperrt genau die erreichbaren Zeilen, übersprungene bleiben für die nächste Anmeldung, ein Löschen mit Wartezeit ist ausgeschlossen. Fremdschlüssel auf `identity_session` gibt es nicht, es entstehen keine zusätzlichen Kanten.
* **Texte.** Vertrag, README, Javadoc und Kommentar des Controllers sagen dasselbe: Bereinigung ohne Warten und vor der alten Sitzung, gehaltene alte Zeile übersprungen und einmal nach dem Commit beendet, Wartezeit bis zur Sperrfrist, bei Fehler bleibt die alte Sitzung bis zu ihrem Ablauf gültig, von Holger am 23. Dezember 2026 bestätigt. „Bei vorhandenem Sitzungscookie“ steht an der Sitzungssuche (H4 des Codex Berichts).
* **Keine Migration, keine Änderung der Sperrfrist oder der Sperrfolge der Rechteprüfung, keine anderen Module.**

## Abnahmekriterien

| Kriterium | Bewertung |
| --- | --- |
| 1 · Anmeldung wartet nach dem Sperren der alten Sitzung auf keine Zeile, kein Sperrkreis, Sonde als Test | erfüllt; auf main rot, mit dem Fix grün (H1: die Reihenfolge ist nicht getragen, aber nicht nötig) |
| 2 · Rollback nach den ersten Writes, lokal und beim ersten Verzeichnislogin, HTTP Nachweis des zweiten Versuchs | erfüllt; Mutationen tragen die Nachweise |
| 3 · Fortbestand einer alten Sitzung genau und einheitlich beschrieben | Text erfüllt (H3 zur Formulierung); der Test für Fehler außer gehaltener Zeile fehlt (F1) |
| 4 · Wegetabelle, Texte und Tests stimmen mit dem Code überein, gezielte Tests laufen | erfüllt, mit H2 und H5 |

## Was zu tun ist

1. F1 beheben: ein Test für den Nachlauf bei einem Nicht Sperrfehler (200, Cookies, alte Sitzung offen, Logzeile) und einer für einen Fehler der Transaktion des Nachlaufs, je mit der Mutation „Fang verengt“ rot.
2. H1 und H3 als Textänderungen mitnehmen (README, Vertrag und erzeugte Typen gemeinsam, `npx openapi-typescript` für `identity.d.ts`), H5 in der Selbstprüfung berichtigen.
3. H2 und H4 als benannte Grenzen oder kleine Tests, wie es dem Umsetzer passt.

Danach kann das Ergebnis PR geöffnet werden. Eine zweite getrennte Prüfung halte ich für diese Änderungen nicht für nötig, wenn F1 mit seiner Mutation belegt ist.

## Behebung der Befunde (Umsetzer)

* **F1** behoben mit je einem Test und einer Mutation je Fehlerklasse des Nachlaufs: `anErrorThatIsNoLockFailureWhenTheOldSessionIsEndedAfterTheCommitKeepsTheLogin` (Fehler der Datenbank ohne Sperrfehler, Trigger mit `XX000`), `aFailureAtTheCommitWhenTheOldSessionIsEndedAfterTheCommitKeepsTheLogin` (Fehler beim Festschreiben, von Spring als `DataAccessException` übersetzt) und `IdentityBusyTransactionTest.aTransactionThatCannotBeOpenedWhenTheOldSessionIsEndedAfterTheCommitKeepsTheLogin` (`CannotCreateTransactionException`, eine `TransactionException`; eigene Klasse, weil ein Spion auf dem Transaktionsmanager die Stubs anderer Spione in `IdentityBusyApiTest` stört). Jeweils 200, Cookies, neue Sitzung, alte offen, Logzeile mit der Klasse. Mutation „Fang nur `DataAccessException`“: der Test der nicht öffenbaren Transaktion ist rot (500). Mutation „Fang nur `TransactionException`“: die Datenbankfehler Tests und der Sperrfrist Test sind rot.
* **H1**: Kommentar im Code, README, Vertrag und Selbstprüfung nennen die Reihenfolge jetzt Vorsorge, die kein Test festhält; `skip locked` allein macht die Bereinigung kreisfrei (von der Prüfung gemessen).
* **H2**: als benannte Abweichung vom Wortlaut des Umfangs in der Selbstprüfung und im TODO Eintrag; Holger sieht sie mit der Abnahme.
* **H3**: Formulierung in Vertrag (und erzeugten Typen), README und Javadoc: „bis zu ihrem eigenen Ende, das ihr Beginn plus die feste Sitzungsdauer nie übersteigt“.
* **H4**: `LdapLoginTest.aSecondAttemptOverASessionWhoseRowIsHeldSucceedsAndSkipsIt` (erster Versuch Doppelschlüssel, zweiter über gehaltene alte Sitzung: 200, Konto einmal, alte Sitzung offen).
* **H5**: Selbstprüfung berichtigt („ab Schritt 4“, Zeile der Wiederherstellung).
