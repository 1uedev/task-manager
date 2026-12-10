# Nachprüfung TASK-159 (Claude), Befunde C1, C2, H1 bis H5

Stand: work159.patch (Autorcommit 407ceb9) auf origin/main e8dc320, Worktree nur lokal, nichts gepusht.
Gezielte Läufe gegen PostgreSQL 16: JdbcSurfaceTest (11), JdbcSurfaceParametersTest (2), WireTapTest (6), TypeLookupTest (2), ReadsReportNamesTest (10), StoredReferencesSqlTest (3), alle grün. Dazu eine eigene Probe mit fünf Texten gegen `TypeLookup.is` und ein psql Gegenversuch zum Kommentarende; die Probe ist wieder gelöscht.

## Ergebnis je Befund

| Befund | Stand |
|---|---|
| C1 setBlob/LO Wege | geschlossen |
| C2 blinde Stellen der Messung | teilweise: Draht und Argumente geschlossen, TypeLookup offen (N1) |
| H1 Schreibweisen des Servers | geschlossen bis auf das Kommentarende (N2) |
| H2 Zeichenklassen am Tokenanfang | geschlossen |
| H3 Wortlaut größere Kennung bei `before` | geschlossen |
| H4 Lage der 500 in der Routenreihenfolge | geschlossen |
| H5 Javadoc WHOLE_STATES, abgelaufener Fall, Kürzung | geschlossen |

**C1.** `JdbcSurface` lehnt `setBlob`, `setClob`, `setNClob` in allen Überladungen ab, dazu `setObject` mit Blob oder Clob als Wert oder mit BLOB, CLOB, NCLOB als Ziel (int und SQLType). Gegen die pgjdbc Pfade gelesen gibt es keinen weiteren Weg zu einem Large Object: Streams und Reader gehen als bytea oder Text, `getLargeObjectAPI` und `unwrap` sind abgelehnt. Der neue LO Test über 22 Setter prüft Drahtnachrichten F und die Zahl in `pg_largeobject_metadata`.

**C2.** `WireTap` liest Q, P, B und F am Draht, damit sind Fastpath und die letzte Abfrage je Sitzung kein blinder Fleck mehr. Nicht gelesene Nachrichten (E, D, C, S, H, Kopierdaten) führen kein neues SQL aus, das ist vertretbar. Die Argumente des Sweeps tragen echte Werte je Typ. Kleinigkeiten ohne eigenen Befund: in `values()` werden Stream und Reader eines Typs über mehrere Setter wiederverwendet (nach dem ersten Lesen leer); `OBSERVATION` wird mit `startsWith` statt Gleichheit erkannt; `TRANSACTION_CONTROL` lässt beliebigen Rest nach dem Schlüsselwort zu, was praktisch harmlos ist, weil PostgreSQL solchen Rest nicht als Lesen einer Tabelle ausführt.

## Neue Befunde

**N1 (mittel): `TypeLookup.is` lässt sich täuschen.** Die Javadoc von TypeLookup und JdbcSurface sagt, ein Text, der auch eine Tabelle der Anwendung liest, sei kein Typlesen. Die Probe ergab `true` für:

1. `select t.oid from pg_catalog.pg_type t --\r join surf_probe s on true` (Kommentar endet beim Server an \r, der Leser liest bis \n, siehe N2)
2. `select query_to_xml('select x from surf_probe', true, true, '') from pg_catalog.pg_type limit 1` (Tabelle der Anwendung über eine Systemfunktion)
3. `select set_config('search_path', 'x', false) from pg_catalog.pg_type limit 1` (ändert die Sitzung)
4. `select pg_read_file('postgresql.conf') from pg_catalog.pg_type limit 1`
5. `select * from public.pg_type` (Tabelle der Anwendung namens pg_type, der Leser verwirft das Schema)

Die Ausnahme ist damit weiter als behauptet: ein Produktpfad mit so einem Text würde in der Abrechnung als Treiberlesen durchgehen. Vorschlag: an die festen Texte des pgjdbc `TypeInfoCache` binden (eine Handvoll Formen mit Parametern) oder die Relationen nach Schema und OID über den Planer prüfen und nur eine Positivliste von pg_catalog Funktionen erlauben; Testfälle 1 bis 5 aufnehmen.

**N2 (niedrig bis mittel): Kommentar `--` endet beim Server auch an \r.** `ReadsSql` beendet ihn nur an \n (Tokenizer und `blank()`). Mit psql geprüft: `select 1 --c\r, 2 as two` liefert zwei Spalten. Die Textseite des Leseberichts übersieht so Tabellen und Funktionen hinter dem Kommentar; der Planervergleich fängt das, `decided` und `TypeLookup` nicht. Behebung: \r als Ende zulassen wie `scan.l` (`newline [\n\r]`), Fälle mit \r und \r\n in den Katalog.

## Empfehlung

Nachbessern, aber klein: N1 und N2, beides nur Testwerkzeug, kein Produktcode. C1 und H1 bis H5 sind aus meiner Sicht erledigt. Nach N1 und N2 reicht ein gezielter Lauf von TypeLookupTest, ReadsReportNamesTest und JdbcSurfaceTest.
