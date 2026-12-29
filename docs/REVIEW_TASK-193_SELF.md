# Eigene Gegenprüfung von TASK-193 vor dem Ergebnis PR

Gegenprüfung im Stil der Codex Berichte gegen den fertigen Stand des Branches `claude/project-thread-o3bome`: lesend über alle Wege, Reihenfolgen und Randfälle der Abnahmekriterien 1 bis 5. Es wurden nur gezielte Tests ausgeführt (siehe Ende), keine Gesamtläufe und keine Mutationsläufe; die übernehmen CI und Codex.

## Ergebnis

Keine offenen Befunde. Die Gegenprüfung fand beim Schreiben der Tests vier Stellen, die nachgebessert wurden (S1 bis S4, unten). Offen bleiben die benannten Grenzen am Ende.

## Klassen und gedeckte Varianten

### K1: Sicht auf beide Seiten (Kriterien 1 und 2)

Jede Stelle, die Tickets der Gegenseite zeigt oder zählt, geht durch `Relations.Readers.counterpart`, das `ticket.read` im Projekt der Gegenseite und für Titel und Status deren Leseregeln prüft.

| Weg | Regel | Beleg |
| --- | --- | --- |
| Beziehungen eines Tickets lesen | `ticket.read` am Ticket, Leseregel `relations`, Gegenseite lesbar | `RelationsApiTest` Rechte beider Seiten |
| Zählung `blocked` am Ticket | nur lesbare, nicht erledigte Blocker; Status ohne Leseregel zählt als offen | `RelationsApiTest` Titel und Status nach Leseregeln |
| `blocked` in der Ticketliste | nur mit Leseregel `relations`, nur intern | `RelationsApiTest` (Liste), Browser „Liste markiert“ |
| Historie | Eintrag nur mit Leseregel `relations`, Einträge über nicht lesbare Tickets entfallen, Seitentitel ohne `wiki.read` leer | `RelationsApiTest`, Browser „nicht lesbares Ticket“ |
| Seite zeigt Tickets | nur Tickets mit gelesener Regel `relations` im selben Projekt | `RelationsApiTest` Wiki Verknüpfungen, Browser „Wikiseite“ |
| Anlegen, Lösen | `ticket.edit` und Schreibregel am bearbeiteten, `ticket.read` am anderen Ticket | `RelationsApiTest` Rechte beider Seiten |
| Fremdes oder unbekanntes Ticket beim Anlegen | gleiche Antwort 400 `ticketId.unknown`, auch bei Grenze und Kreis | `RelationsApiTest` Eingaben, Kreise |
| Portalkonto | 403 vor jedem Ticketzugriff an allen vier Routen | `RelationsApiTest.portalAccountsAreRefused` |
| Gruppen ohne Regel `relations` | sehen und ändern nichts, das Feld hat keine Regel für bestehende Gruppen | `RelationsApiTest`, Browser „Schreibregel“ |

### K2: Struktur der Beziehungen (Kriterium 3)

| Fall | Ergebnis | Beleg |
| --- | --- | --- |
| Ticket mit sich selbst | 400 `ticketId.self`, zusätzlich Check Constraint | API Test Eingaben |
| gleiche Beziehung zweimal, auch von der anderen Seite | 409 `relation.exists` (verwandt in kanonischer Reihenfolge) | API Test |
| „blockiert“ A nach B, dann B nach A | 409 `relation.cycle` | API Test, Browser „Kreis“ |
| Kette A blockiert B, B blockiert C, C blockiert A | 409 `relation.cycle` (rekursive Prüfung) | API Test Kreise |
| gleiche Kette für „Duplikat von“ | 409 `relation.cycle` | API Test |
| zweites Original | 409 `relation.has_original`, zusätzlich teilweiser Unique Index | API Test |
| „verwandt“ und „blockiert“ am selben Paar | erlaubt, getrennte Zeilen | API Test jede Art |
| 51. Beziehung, gezählt von beiden Seiten | 409 `relation.too_many`; Wikilinks getrennt mit eigener Grenze 50 | API Test Grenze |

### K3: Gleichzeitigkeit (Kriterium 5)

Reihenfolge der Sperren: Rechte (bis zum Commit), Unternehmenssperre `pg_advisory_xact_lock`, Ticketzeilen `FOR SHARE` in der Reihenfolge der Textform der Bezeichner. Dieselbe Reihenfolge gilt für Anlegen, Lösen und Wikilinks. Gegenläufiges „blockiert“ zweier Aufrufe: eine Antwort 200, eine 409 (`concurrentChangesLockInOrderAndNeverFormACycle`); gehaltene Ticketzeile: 503 `relation.busy` mit `Retry-After`. Die Sperrzeit von 5 Sekunden steht in `application.yaml`.

### K4: Wikiseiten (Kriterium 4)

Verknüpfbar: veröffentlicht, nicht archiviert, selbes Projekt, `wiki.read`. Entwurf, fremdes Projekt, unbekannte Seite: 400 `pageId.unknown`. Archivierung später: Verknüpfung bleibt, Kennzeichnung „archiviert“, Lösen bleibt möglich (ohne Recht an der Seite). Seite ohne `wiki.read` des Betrachters: „Seite nicht verfügbar“ ohne Titel, auch in der Historie.

## Gefunden beim Schreiben der Tests (alle behoben)

- S1: Java vergleicht `UUID` vorzeichenbehaftet, PostgreSQL unsigned; das verletzte den Check Constraint der Paarreihenfolge von „verwandt“. Behoben durch `Relations.compare` (Textform) für Constraint und Sperrreihenfolge.
- S2: `blockersOf` mischte benannte und nummerierte Parameter. Alle benannt.
- S3: Die Seite zeigte Tickets ohne Leseregel `relations`. Parameter `relationsRule` in `Readers.counterpart`.
- S4: Der Testersatz des Browsers nahm in der Seitenzuordnung nur die Regel am Ticket; er prüft jetzt wie der Server die Regel `relations` und `wiki.read`. Außerdem fehlte `relations` im Feldkatalog der Rechteverwaltung (Beschriftung in `GroupsPage`, Katalog in `PermissionsController`, Vertrag 0.7.0).

## Benannte Grenzen

1. Die Kreisprüfung läuft über alle Beziehungen, nicht nur über die lesbaren. Wer eine Beziehung anlegt, kann dadurch aus 409 `relation.cycle` schließen, dass über nicht lesbare Tickets ein Pfad besteht. Preisgegeben wird kein Ticket, kein Titel und keine Zahl.
2. Eine Beziehung zählt für die Grenze 50 auch dann, wenn ihre Gegenseite nicht lesbar ist.
3. Ein Blocker, dessen Status die Person nicht lesen darf, gilt als offen.
4. Wird eine Seite zwischen Prüfung und Einfügen archiviert, entsteht der Link auf eine archivierte Seite; er wird wie jeder andere archivierte Link angezeigt und lässt sich lösen.
5. Der Testersatz des Browsers bildet die Regeln nach, ersetzt aber nicht den API Test gegen PostgreSQL.

## Ausgeführt

- Backend: `RelationsApiTest` (10 Tests), `RelationsContractTest`, `TicketsApiTest` (14), `DatabaseFoundationTest`, `ModuleStructureTest`, `MigrationConventionTest`, `PermissionsContractTest`, `TicketsContractTest`, alle grün gegen PostgreSQL 16.
- Frontend: `tsc --noEmit`, `npm test` (187), Browser `relations`, `ticket-list`, `ticket-page`, `wiki`, `requirementLinks`.
- Repository: `validate_repository.py`, `task_board.py --check`, `git diff --check origin/main...HEAD`.
- Nicht ausgeführt: Gesamtläufe von Backend und Browser, `ApplicationLifecycleTest` und `lifecycle-check.sh` (brauchen Docker bzw. das Paket), Mutationsläufe. CI und Codex übernehmen sie.
