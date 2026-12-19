# Claude Schlussprüfung · TASK-133 · PR #422

**Empfehlung · Annehmen, mit fünf Hinweisen ohne Pflicht (H1 bis H5).** Ich habe keinen Befund gefunden, der dem Schlüssel oder dem Bericht mehr öffnet, als Regel 2 und die Abnahmekriterien 1 bis 3 erlauben. Die einzige neue Öffnung der Standardverweigerung, die Ausnahme im `AuthenticationFilter`, habe ich mit rohen Anfragezeilen gegen den laufenden Server geprüft (siehe Abschnitt 1). Diese Prüfung ersetzt den Codex Lauf, weil Codex zurzeit kein Guthaben hat; sie ist eine getrennte Claude Prüfung, keine unabhängige zweite Instanz im Sinn von DEC-040.

Geprüft am 19. Dezember 2026 auf Stand `50606ab` von main (Merge von PR #422). Maßstab sind der Brief `codex-pruefauftrag-task-133.md`, TODO.md TASK-133 mit den Regeln 1 bis 3 und den Abnahmekriterien 1 bis 4, DEC-163 und `docs/REVIEW_TASK-133_SELF.md`. Am Produktcode habe ich nichts geändert. Meine Gegenprobe (eine Wegwerf Testklasse) habe ich nach dem Lauf wieder gelöscht, sie gehört nicht zum Ergebnis.

## Was lief und was nicht

Lokal gelaufen (PostgreSQL 16, Java 21, nur gezielte Klassen): `OperationsStatusApiTest` (14), `DiagnosticsCommandTest` (3), `DiagnosticsAddressTest` (2), `OperationsContractTest` (1), `FileSystemStorageTest` (15), `AttachmentServiceTest` (8), `ImageStoreServiceTest` (2), `DatabaseRolesTest` (4), alle grün; Python `tests.test_backup_status` und `tests.test_backup_service` (25 Tests) grün; `validate_repository.py` und `task_board.py --check` sauber. Zusätzlich die Wegwerf Probe der Pfadschreibweisen (Abschnitt 1, 50 Anfragen).

Nicht gelaufen, bewusst: die ganzen Backend und Browser Suiten, Mutationsläufe, `lifecycle-check.sh`, der Docker Aufbau des Sicherungsdienstes, `status.sh` gegen ein echtes restic Ziel (gehört in die Probe von TASK-134). Zur Bewertung nehme ich die CI des Merge Commits `50606ab`: alle sieben Prüfungen grün (backend, frontend, image, update, restore, qualification, repository-checks). Das deckt die Liste und den Zähler von V0074 in `lifecycle-check.sh` und die Browser Tests ab.

## Prüfpunkte des Briefs

**1. Rechte und Schlüssel, Ausnahme im Filter: in Ordnung.**
Der Filter ermittelt den Pfad mit denselben Spring Klassen wie die Zuordnung zum Handler (`ServletRequestPathUtils`, Segmente ohne Pfadparameter, dekodiert, leere Segmente verworfen). Die Entscheidung des Filters und das Routing können dadurch nicht auseinanderlaufen, und die Ausnahme gilt nur für GET und HEAD des einen kanonischen Pfads. Ich habe es nicht beim Lesen belassen und 50 rohe Anfragen per Socket gegen den gestarteten Server gesendet, je mit und ohne Schlüssel:

* Schreibweisen von `/status` (`;a=b`, `;` an `operations`, `%6F`, `%73`, `?x=1`): mit Schlüssel 200, ohne 401 `operations.monitoring_key_invalid`. Sie landen alle am selben Handler, der selbst entscheidet.
* Doppelte Schrägstriche (`/api/v1//operations/status`, `//api/...`), nachgestellter Schrägstrich, `/API/...`: 404, kein Handler, kein Schlüssel nötig und keiner nutzbar.
* `status.json`, `Status`, `/./status`, `/status/../overview`, `/status/%2e%2e/overview`, `overview;x=/../status`, `/status/../../jobs/summary`: 401 `auth.required`, also keine Ausnahme und kein Handler. `%2f..%2f` und `#` lehnt der Server mit 400 ab.
* `/overview` und `/api/v1/jobs/summary` mit dem Schlüssel: 401. Der Schlüssel öffnet nichts anderes.
* Methoden: HEAD 200; POST, PUT, DELETE, PATCH, OPTIONS 401; TRACE 405 (vom Server, vor dem Filter).
* Schlüssel: doppelter `Authorization` Header, falscher Schlüssel, Schlüssel mit einem Zeichen zu viel: 401. Ein Session Cookie mit Müll ändert nichts, mit Schlüssel 200, ohne 401.

`MonitoringKey` vergleicht die SHA-256 Werte mit `MessageDigest.isEqual`, schneidet das Schema ohne Rücksicht auf Groß und Kleinschreibung ab und kürzt Leerraum nur am Rand; weil der Schlüssel nach `OperationsProperties` keinen Leerraum enthalten darf, verändert das Kürzen keinen gültigen Vergleich. `OperationsProperties.toString()` und die Fehlertexte nennen den Wert nicht. `StatusService.overview()` prüft `operations.read` selbst, nicht nur der Controller; ein Konto mit einem von vier anderen Unternehmensrechten wird abgewiesen.

**2. Bericht ohne Fachinhalt: in Ordnung.** `StatusReport` trägt Zähler, Zeiten, Stufen, Version, Revision und Schema; die Postfachnamen stehen nur in der Seitenantwort (`items`), `forMonitoring()` lässt sie weg. `HelpdeskStatusService` liest Namen nur für die Seite und keine Textspalte einer Mail, `JobStatusService` und `JobRepository.failedSince` lesen nie die Nutzlast. `collect()` läuft im Überwachungsweg ohne eigene Transaktion; der Ausfall der Datenbank (`DataAccessException`, `TransactionException`) ergibt einen Bericht mit `critical` und HTTP 503, nie 500. Der Test mit toter Datenbank läuft grün. Kein Pfad, kein Hostname und kein Postfachname im Endpunkt.

**3. Stufen: in Ordnung.** Dateispeicher 70 und 85 und „nicht lesbar“ kritisch, Sicherung 30 und 45 Minuten mit Grenzwerten beidseitig, Aufträge, Antworten und Postfächer wie in den Regeln; KI und Git sind nicht Teil des Berichts und können nichts senken. Die Grenze 90 hat eine einzige Quelle (`FileStoreStatus.REFUSE_FROM_PERCENT`, an `FileSystemStorage` und an die Seite gegeben), kein Auseinanderlaufen von Anzeige und Ablehnung.

**4. Sicherung: in Ordnung.** `status.sh`: nur Snapshots mit dem Etikett `point` zählen, ein Datensatz ohne dieses Etikett, ohne oder mit mehr als einem gültigen Namen, beschädigte oder mehrdeutige JSON Antwort, ein nicht lesbares Ziel, fehlende Einstellungen und ein Name aus der Zukunft (mehr als 60 Sekunden) ergeben `UNKNOWN` (3), ein Ziel ohne Punkt `CRITICAL` (2), nie 0 bei Zweifel. Die Antwort wird mit demselben strengen Leser wie der Sicherungsdienst gelesen (`snapshot_records`, TASK-156). `report_point` läuft erst nach dem vollständigen Punkt, ist best effort und lässt den Punkt unberührt. V0074: `security definer` mit festem `search_path = pg_catalog, public`, Namensform und Zukunftsgrenze von 5 Minuten werden geprüft, ersetzt wird nur durch eine neuere Zeit, `execute` für `public` entzogen und nur an `taskmanager_backup` vergeben, die Laufzeitrolle liest nur (`DatabaseRolesTest` grün). `deploy/db-roles.sql` zieht dasselbe für Installationen mit den drei Rollen nach.

**5. 507 ab 90 Prozent: in Ordnung.** `FileSystemStorage.stage` prüft die Belegung vor dem Anlegen der Staging Datei und vor dem Lesen des Bodys, `percentUsed` rundet auf, ein Lesefehler der Belegung bleibt 503 und wird nie als „voll“ gemeldet. Anhang am Ticket, im Portal und Wikibild antworten 507 mit eigenem Code (`attachment.storage_full`, `image.storage_full`), Verträge und Typen sind nachgezogen. Es gibt keinen weiteren Aufrufer von `stage` im Produktcode. Die Mail wird nicht verworfen: `attachFromMail` wirft, die Transaktion rollt zurück (siehe H4).

**6. Diagnosepaket: in Ordnung.** Geheimnisse (acht Einstellungen) nur als `configured`, die Datenbankadresse wird auf Host, Port, Name und Benutzer reduziert, bei unlesbarer Adresse steht nur „not readable“, die letzten gescheiterten Aufträge tragen Art, Fehlercode und Kennung, die Postfächer nur Fehlercodes. Fehlerfall und Exitcodes sind getestet (`DiagnosticsCommandTest`, `DiagnosticsAddressTest` grün). Siehe H3 zur Frage, was „Konfiguration ohne Geheimnisse“ noch zeigt.

**7. Vertrag und Oberfläche: in Ordnung, ein benannter Rest.** `OperationsContractTest` vergleicht beide Routen, die Typen sind erzeugt, die Seite zeigt Rechte, Stufen in Worten, Englisch und Aktualisieren (Browser Test, CI grün). Der von der Selbstprüfung genannte fehlende Fall (späte ältere Antwort) ist im Code durch den Zähler `request` abgedeckt; ich habe die Logik gelesen und finde sie richtig. Der Test fehlt weiterhin (H5).

**8. Betrieb: in Ordnung.** INSTALL.md nennt Schlüssel erzeugen, Neustart bei Wechsel, 404 ohne Schlüssel, die Stufen und dass Bestandsgruppen `operations.read` nicht automatisch erhalten. `deploy/compose.yaml` reicht den Schlüssel durch, `.env.example` hat den leeren Eintrag, der Dockerfile setzt `TASK_MANAGER_REVISION`. Das Caddy Log löscht den Header `Authorization` (wie Cookie und Referer) ausdrücklich und schneidet die Query ab, der Schlüssel erscheint dort nicht.

## Hinweise ohne Pflicht

**H1 (niedrig), `HEAD` ist ausgenommen, steht aber nicht im Vertrag.** Der Filter und der Test kennen HEAD, `contracts/operations.openapi.yaml` beschreibt nur GET. Viele einfache Prüfer nutzen HEAD. Vorschlag: im Vertrag in einem Satz sagen, dass HEAD wie GET antwortet und keinen Rumpf hat.

**H2 (niedrig), 404 gegen 401 verrät, ob der Endpunkt eingeschaltet ist.** Wer keinen Schlüssel hat, erfährt aus 404 `operations.monitoring_disabled`, dass die Überwachung aus ist. Für den Betreiber ist die klare Meldung hilfreich, und die Information ist unkritisch; es ist die bewusste Wahl, die ich nicht beanstande. Es sollte in der Betriebsanleitung nur nicht als Verbergen verstanden werden.

**H3 (niedrig), das Diagnosepaket nennt Einstellungen, die der Betreiber vor dem Weitergeben lesen sollte.** Es zeigt `taskmanager.files.directory` (Pfad im Container), Host und Benutzer der Datenbank und `taskmanager.ai.plain-http-hosts`. Das sind keine Geheimnisse und kein Fachinhalt, aber Angaben über die Umgebung. INSTALL.md nennt den Pfad und die Hosts nicht ausdrücklich. Vorschlag: in der Beschreibung des Pakets diese drei Angaben aufzählen; „der Betreiber prüft es vorher durch Lesen“ steht schon dort.

**H4 (niedrig bis mittel), eine volle Ablage bremst alle späteren Mails eines Postfachs, nicht nur die mit Anhang.** Aus dem Code gelesen, nicht ausgeführt: `TicketOpener` ruft `attach` in der Transaktion des Abrufs, `UncheckedIOException` rollt zurück, `MailIntake.run` fängt sie je Postfach, vermerkt `helpdesk.intake_failed` und die Abrufposition bleibt vor dieser Mail. Die folgenden Mails des Postfachs, auch ohne Anhang, werden erst nach Platz wieder gelesen. Das entspricht dem bisherigen Verhalten bei einem Fehler der Ablage und nimmt keine Mail weg, INSTALL.md sagt aber nur „Mails mit Anhang bleiben unverarbeitet“. Vorschlag: den Satz um „und halten spätere Mails desselben Postfachs auf, bis wieder Platz ist“ ergänzen. Ob die Seite „Betrieb“ den Zustand zeigt: ja, das Postfach steht dann als Warnung (aktueller Fehler).

**H5 (niedrig), Seite „Betrieb“: Testlücke und alter Bericht neben der Fehlermeldung.** (a) Der Test einer späten älteren Antwort fehlt (die Selbstprüfung nennt es); die Logik ist wie auf der Seite der Aufträge richtig. (b) Schlägt ein Aktualisieren fehl, bleibt der zuletzt gezeigte Bericht neben der Fehlermeldung stehen, ohne dass er als veraltet markiert ist; `checkedAt` steht allerdings sichtbar dabei. Für eine Betriebsseite wäre es klarer, den alten Bericht mit dem Hinweis „Stand vom …“ zu zeigen oder auszublenden. Beides ist kein Fehler im Sinn der Abnahmekriterien.

## Abnahmekriterien

1. Seite nur mit `operations.read`, sonst abgewiesen: erfüllt (Dienst und Controller, Tests mit vier anderen Rechten, Browser Test).
2. Endpunkt nur mit gültigem Schlüssel und ohne Fachinhalt, `backup-status` mit den Stufen 30 und 45: erfüllt.
3. Uploads ab 90 Prozent mit 507 ohne falschen Erfolg, Diagnosepaket ohne Geheimnisse und Fachinhalt: erfüllt.
4. Migration, Vertrag gegen Routen, Backend Tests, Browser Tests: vorhanden, alle Prüfungen der CI auf `50606ab` grün.

Nach meiner Prüfung steht der Abnahme durch Holger nichts im Weg. Die Hinweise H1 bis H5 sind Textänderungen oder kleine Ergänzungen und können, wenn Holger sie will, als kleine Änderung im Schnellablauf nachgezogen werden; keiner betrifft die Sicherheit oder die Datenintegrität.
