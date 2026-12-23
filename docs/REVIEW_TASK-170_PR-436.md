# Claude Prüfung · TASK-170 · PR #436 (Schlussprüfung statt Codex)

**Empfehlung: nachbessern, klein.** Zwei Befunde (F1, F2) und vier Hinweise (H1 bis H4). Die Behebung der Hauptklasse trägt: Jeder gesperrte Weg des Identitätsmoduls antwortet mit 503 `auth.busy` statt 500, ein Fehlversuch wird dadurch nie gezählt, die Anmeldung mit Einmalpasswort, Passwortänderung und die Verwaltungswege lassen nichts zurück. Eine Stelle der Klasse „Einmalpasswort verbraucht, Sitzung nicht ausgeliefert“ ist offen (F1) und stimmt mit der genannten Grenze nicht überein, und ein Weg mit 503 steht weder im Vertrag noch im Test noch in der Wegetabelle der Selbstprüfung (F2).

Geprüft: `main` bei `37bb074` (Merge von PR #436), Auftrag und Abnahmekriterien aus TODO.md, `docs/REVIEW_TASK-170_SELF.md`.

## Was lief und was nicht

Gelaufen, nur gezielt, lokal mit PostgreSQL 16 (`-Dtaskmanager.test.jdbc-url`, kein Nachweis für die gepinnte Version 18.6):

* `IdentityBusyApiTest`, `BusyResponsesTest`, `LdapLoginTest`: 14, 4 und 30 Fälle, alle grün.
* `IdentityBusyApiTest` gegen den Stand vor der Behebung (`cdfdce0`, Testdatei hineinkopiert): 14 von 14 rot, 26 Treffer „expected 503 but was 500“. Die Aussage der Selbstprüfung „auf main alle rot“ stimmt.
* Zwei eigene Sonden (`/mnt/project-files/a18/task-170/ProbeT170ReviewTest.java`, nicht im Repository): P1 und P2 unten.

Nicht gelaufen, bewusst: ganze Suiten, Browser und Mutationswerkzeug (CI), `retryable()` der anderen Module, das Verhalten der Oberfläche beim Laden des Sitzungszustands mit 503.

## Bestätigt (in Ordnung)

* **Klasse der Sperren.** Eine Suche nach `for update`, `for share` und `pg_advisory` über `identity` findet Kontozeile, Zeile der Sitzungsdauer, Zeile der LDAP Einstellungen, Zähler, Sitzungszeile und Verwaltungssperre. Jede liegt hinter einem Weg der Tabelle der Selbstprüfung. Die Rechteprüfung hinter den Verwaltungswegen (`AdministrationRightsAdapter`, `JdbcPermissions.lock`) nimmt zusätzlich Zeile der Rechteversion, Konto und Sitzung mit `for share`; auch dieser Fall liegt im Advice.
* **Reichweite des Advice.** `BusyResponses` gilt für alle Controller unter `taskmanager.identity.web` (Session, Konten, Verzeichnis, Sitzungsdauer, LDAP). Das Prinzip „Ausnahme an beliebiger Stelle der Ursachenkette“ ist durch `BusyResponsesTest` belegt, auch die Ausnahme ohne SQLSTATE. Der Filter `AuthenticationFilter` liest nur (`resolve`, keine Sperre), liegt also außerhalb der Klasse zu Recht.
* **Kein Fehlversuch, kein verbrauchtes Einmalpasswort, keine halbe Sitzung** für die Wege Anmeldung (Konto, Einstellung, Einmalpasswort), Passwortänderung, Konten und Einstellungen: die Transaktion rollt zurück; der Zähler läuft in eigener Transaktion; `forgetFailures` macht das Löschen des Zählers nach Erfolg nicht mehr fatal. Der Fall „falsches Passwort, Zähler gehalten“ liefert 503 statt 401 und zählt nichts: das ist kein Orakel, die Antwort sagt nichts über die Richtigkeit des Passworts.
* **Verzeichnisanmeldung.** Der zweite Versuch nach `DuplicateKeyException` liegt in keinem eigenen `catch` für Datenbankfehler (gelesen, wie von der Selbstprüfung angegeben); eine 55P03 dort läuft zum Advice.
* **Umfang.** Keine Migration, keine Änderung der Sperrfrist oder Sperrfolge, keine Wiederholung auf dem Server, Vertrag, erzeugte Typen, Meldung und README ändern sich; die Oberfläche ordnet `auth.busy` auf Anmelde- und Passwortseite zu. Die Kopien von `retryable()` anderer Module sind als Hinweis ohne Auftrag aufgenommen.

## Befunde

**F1 · Eine Anmeldung mit Einmalpasswort über eine offene Sitzung verbraucht das Einmalpasswort und endet mit 503.** Das verletzt Abnahmekriterium 3 („ein verbrauchtes Einmalpasswort oder eine halbe Sitzung entstehen durch den 503 nie“) und Umfang 2.

Ursache: `SessionController.login` ruft erst `sessions.login(...)` (die Transaktion mit neuer Sitzung und `markOneTimeUsed` ist damit festgeschrieben) und danach `sessions.logout(previous.sessionId())` in einer weiteren Transaktion. Wartet diese zweite Anweisung auf die Zeile der alten Sitzung länger als die Sperrfrist, kommt 503 `auth.busy`. Die neue Sitzung und der Verbrauch bleiben bestehen, die Person bekommt aber kein Cookie. Die Wiederholung scheitert mit 401 `auth.one_time_password_used`; nur noch die Verwaltung kann helfen.

Beleg (Sonde P1, lokal): eine angemeldete Person sendet die Anmeldung für ein Konto mit Einmalpasswort, die Zeile ihrer eigenen Sitzung ist `for update` gehalten:

```
PROBE P1 status=503 code=auth.busy
PROBE P1 one_time_used_at=2026-12-23 07:20:08.151959
PROBE P1 sessions of new account=1
PROBE P1 retry status=401 code=auth.one_time_password_used
```

Der vorhandene Test `aLoginThatCannotEndTheSessionItReplacesInTimeIsBusy` meldet ein normales Passwort an und prüft weder Sitzungszahl noch Einmalpasswort. Die Selbstprüfung nennt als Grenze nur eine unbenutzt ablaufende Sitzung; das Einmalpasswort kommt in der Grenze nicht vor. Der Vertragstext widerspricht sich selbst: „lässt keine Sitzung zurück“ und „die neu angelegte Sitzung … läuft ungenutzt ab“ stehen im selben Absatz.

Praxis: nicht häufig (angemeldete Person meldet ein anderes Konto mit Einmalpasswort an, und die alte Sitzung wird gerade von einer langen Verwaltungsabfrage mit `for share` gehalten), aber genau die Klasse, die der Auftrag schließen sollte, und vorher mit 500 derselbe Schaden.

Vorschlag: das Beenden der vorherigen Sitzung in die Transaktion des Anmeldens ziehen (Sitzungskennung an `login` geben, in `startSession` nach der Kontozeile beenden). Dann entsteht bei 503 nichts, das Einmalpasswort bleibt frei, und die Grenze entfällt samt Vertragssatz. Sperrfolge Einstellung, Konto, Sitzung gleicht der der Rechteprüfung (Rechteversion, Konto, Sitzung), einen Gegenlauf mit einer Verwaltungsabfrage derselben Person prüfen. Dazu der Test mit Einmalpasswort und mit Zählung der Sitzungen des Zielkontos.

**F2 · `GET /api/v1/session` kann 503 `auth.busy` antworten, steht aber nicht im Vertrag, nicht im Test und gilt in der Selbstprüfung als sperrfrei.** Die Tabelle der Selbstprüfung nennt „`GET /session`: keine Sperre (lesen)“. Für eine Person mit Verwaltungsrechten stimmt das nicht: `SessionController.state` ruft `heldRights()`, das über `AdministrationRightsAdapter.held()` und `JdbcPermissions.inspect` die Rechteprüfung mit `for share` auf Rechteversion, Konto und Sitzung ausführt.

Beleg (Sonde P2, lokal, Person mit `accounts.manage`, Kontozeile von einer zweiten Transaktion gehalten):

```
PROBE P2 status=503 body={"title":"Service Unavailable","status":503, ... "code":"auth.busy" ...} retry=1
PROBE P2 after=200
```

Das Verhalten ist richtig (503 statt 500, danach 200). Es fehlt: die Antwort `503` bei `getSession` in `contracts/identity.openapi.yaml` (heute nur `200`), der Test, die Berichtigung der Tabelle der Selbstprüfung, und die Aussage in README und Vertrag, dass die Klasse auch den Zustand der Sitzung umfasst. Der Browserstand von `GET /session` wird heute nicht geprüft (siehe H4).

## Hinweise

* **H1 · Abmelden.** Der Vertrag verspricht 503 für `DELETE /session`; kein Test führt es aus (Suche nach `delete(` und `logout` in `IdentityBusyApiTest` ohne Treffer). Ein Fall mit gehaltener Sitzungszeile reicht, und die Cookies werden bei 503 nicht gelöscht, was richtig ist.
* **H2 · Wortlaut.** `login.error.busy` sagt „Anmeldung konnte nicht abgeschlossen werden“, wird aber auch auf der Seite der Passwortänderung gezeigt (gemeinsame Tabelle `LOGIN_CODES`). Ein Satz ohne „Anmeldung“ passt zu beiden.
* **H3 · Wege je Verwaltungsroute.** Aus den sechs Konten Aktionen und der Liste der Konten folgt die Klasse durch das gemeinsame `AdministrationRequests`; Prüfungen, Audit und die Listen (`GET /accounts/audit`, Verzeichnisliste, Sitzungsdauer lesen, LDAP lesen) sind durch denselben Mechanismus gedeckt, einzeln aber nicht ausgeführt. Es genügt, sie in der Wegetabelle als „durch den gemeinsamen Mechanismus“ zu führen oder im Test der Liste der Konten als Schleife zu belegen.
* **H4 · Oberfläche beim Laden des Sitzungszustands.** Nicht geprüft, wie die Oberfläche beim Start mit 503 von `GET /session` weiterverfährt (sie ordnet nur Anmelde- und Passwortantworten zu). Mit F2 mitlesen und bei Bedarf als eigene Aufgabe führen.

## Bewertung der genannten Grenze

Die genannte Grenze (ersetzte Sitzung bei langer Sperre) ist **nicht als Grenze tragbar**. Für eine gewöhnliche Anmeldung bleibt eine nie ausgelieferte Sitzung zurück, die nach der festen Frist abläuft: harmlos. Mit Einmalpasswort verliert die Person aber ihre einzige Anmeldung, und die Selbstprüfung hat das nicht benannt. Die Behebung von F1 ist klein und beseitigt die Grenze, statt sie zu beschreiben.

## Empfehlung

Nachbessern, klein: F1 (Beenden der alten Sitzung in die Transaktion der Anmeldung, Test mit Einmalpasswort), F2 (Vertrag, Typen, Test, Wegetabelle), H1 bis H3 mitnehmen. Keine Migration, keine Änderung der Rechte. Danach ist TASK-170 aus meiner Sicht annehmbar; TASK-171 (vite) und die anderen Aufgaben sind nicht betroffen.
