# Eigene Gegenprüfung zu TASK-156

Gegenprüfung der Sitzung claude-20261208-opsfix-07 vor dem Ergebnis PR, gegen den Codex Bericht docs/REVIEW_TASK-146_PR-377.md. Sie ersetzt keine getrennte Prüfung: eine getrennte Claude Prüfung und die Codex Prüfung folgen.

## Vorgehen

Je Befund zuerst ein Test, der auf dem Stand von main (d1778bb) rot ist, dann die Behebung. Danach 20 gezielte Mutationen der Behebung gegen die betroffenen Tests. Lokal liefen nur die betroffenen Testklassen; Vollsuiten, die Updateprüfung mit Docker, die Rücksicherungsprobe und die Datenbanktests von SchemaGuard laufen in CI.

## Rote Läufe auf main und grüne Läufe nach der Behebung

| Befund | Rot auf main | Grün danach |
|---|---|---|
| F1 | `tests.test_return_blocks`: 18 Fehlschläge (17 Kombinationen aus Uhr und Fehlerstelle, ein kopierter Versuch) | 20 Tests grün |
| F3 | `CheckTagTest` und `PrePushBlockTest`: 19 Fehlschläge (13 Schreibweisen mit Escape, Anker, Typangabe, Blockwert und Zweifel, 2 Positivfälle der Baumlesung, 4 Fälle des Prüfers vor dem Push) | 20 Tests grün |
| F7 | `tests.test_backup_service`: 18 Fehlschläge (Snapshotliste, Kandidaten, Zusammenfassung der Sicherung, Punkte der Rücksicherung) | 19 Tests grün mit `test_backup_names` |
| F4 | `ReleaseFlowTest`: 4 Fehlschläge (Tagwechsel bei der Anmeldung, Entwurf auf Seite 2, Release Nummer, Push ohne Digest) | 5 Tests grün |
| F5 | `SchemaGuardSettingsTest.onlyTheTwoNamedCacheGettersAreLeftOutNeverAnotherWithTheSamePrefix`: NoSuchMethodException | grün; drei Tests derselben Klasse brauchen Docker und laufen in CI |
| F2 | nur mit Docker in `tools/update/update-check.sh`, läuft im Workflow Update | in CI |

## Klassen und ihre Wege

**F1, wer der jüngste Versuch ist.** Der Löschblock liest nicht mehr den Namen, sondern die Eintragung `sicherung-neueste`. Wege: Uhr fällt aus, Zufallsteil fehlt oder ist zu kurz (der Status von `od` geht in der Pipe verloren, deshalb entscheidet die Länge), `mkdir` scheitert vor oder nach dem Anlegen, erstes oder zweites Archiv scheitert oder ist beschädigt, jeweils mit fortlaufender Uhr, in derselben Sekunde und mit zurückgestellter Uhr; ein vorhandenes Verzeichnis gleichen Namens wird nie zum neuen Versuch; eine beschädigte Eintragung (anderes Projekt, zwei Zeilen, weiteres Wort, Pfad, fremder Name, leer, nur Präfix) löscht nicht; ein kopierter Versuch unter anderem Namen löscht nicht; ein Abbruch an den Prüfungen lässt die Eintragung stehen; ein späterer vollständiger Versuch mit zurückgestellter Uhr gibt frei. Gefunden in der Gegenprüfung: `attempt=x-$(date)-$(od)` verschluckt einen Fehler von `date`, weil eine Zuweisung den Status der letzten Ersetzung trägt; deshalb getrennte Zuweisungen.

**F3, Prüfer vor dem Push.** Fehlt der Prüfer auf main, ist er leer, schweigt er oder meldet er etwas anderes, entsteht kein gepushtes Tag. Gepusht wird nur, wenn er genau `VERSION COMMIT` dieses Tags meldet.

**F3, Rechte der Workflows.** Ein eigener strenger YAML Leser nur mit der Standardbibliothek (die Prüfung läuft auch auf dem Rechner der Person, die das Tag setzt). Er entschlüsselt Schlüssel und Werte und lehnt ab, was er nicht sicher deuten kann. Seine Bäume wurden mit PyYAML (BaseLoader) über alle Workflows von main und vom frühesten veröffentlichbaren Stand sowie über rund 21.000 zufällig erzeugte Dokumente verglichen, ohne Abweichung bei angenommenen Dokumenten (Blockwerte ausgenommen, die nie als Recht gelten). Diese Aussage ging weiter als ihr Beleg: der Generator kannte nur druckbare ASCII Zeichen und Zeilenvorschub, nicht NEL, die Unicode Trennzeichen, Tabulatoren oder andere Leerräume; die getrennte Prüfung fand darüber K1 (siehe unten). Wege: Escape in Schlüssel und Wert (`\x`, `\u`, `\U`, Zeilenfortsetzung), `write-all` mit Escape, Jobebene, Blockwert, Anker und Verweis, Typangabe, doppelte Schlüssel auf allen Ebenen auch mit harmlosem späteren Wert, unbekannte Rechte, Werte und Escapes, leere Rechte, Merge und komplexe Schlüssel, zweites Dokument, Wert auf der nächsten Zeile, Flow über Zeilen, Workflow ohne Jobs, Job ohne eigene Rechte neben fehlenden Workflowrechten. Positiv: Rechte nur je Job, Schreibworte außerhalb von `permissions`, andere Schreibrechte, escaped `read`.

**F7, JSON von restic.** Nicht nur `take_over_names`: jede Stelle, die JSON von restic liest, also Snapshotliste, Kandidaten vor dem Vergessen, Zusammenfassung nach `restic backup`, Punkte und Basis der Rücksicherung und das Manifest. Wege: abgeschnittenes letztes Objekt mit wieder geschlossener Liste, zwei Werte, leere Liste vor der echten, Kennung nur verschachtelt, Schlüssel doppelt, Tags keine Liste, Tag kein Text oder mit Leerzeichen, Eintrag kein Objekt, Kennung nicht hex, keine Liste, Müll danach, leer; Kandidatenliste mit einem Punkt darin; zwei Zusammenfassungen, zwei Objekte auf einer Zeile, Zusammenfassung fehlt, Kennung doppelt; Punkt mit zwei, ohne oder mit kaputtem Namen. Ein mit Escape geschriebener Name zählt jetzt mit seinem Wert. Gefunden in der Gegenprüfung: die Prüfung auf doppelte Schlüssel über die ganze Ausgabe von `restic backup --json` hätte jede echte Sicherung abgelehnt, weil die vielen Statuszeilen dieselben Schlüssel tragen. Sie gilt jetzt je Zeile, mit einem Test aus 50 Statuszeilen und einer Zusammenfassung.

**F4.** Vergleich vor der Anmeldung und vor jedem Push; Tagwechsel bei der Anmeldung pusht nichts, Tagwechsel nach dem ersten Push pusht das zweite Image nicht. Der Rückweg nennt Paketversionen mit Nummer, über den Digest oder ohne Digest über das Tag, und sagt, wenn die Registry keine hat; das Release mit Nummer über alle Seiten, auch als stehen gebliebener Entwurf, den das Löschen nicht entfernen konnte.

**F2.** Alle zehn Blöcke in einem Verzeichnis ohne Vorlage mit dem richtigen Namen; jeder bricht an `no configuration file provided` ab, Container mit Zustand und Volumes bleiben gleich, im Arbeitsverzeichnis entsteht nichts.

**F5.** Ausgenommen sind genau `getCachedDataSources` und `getCachedResolvedEnvironments` nach Methodenname; ein weiterer Getter mit `getCached` oder `isCached` bleibt verglichen, und der Test schlägt fehl, sobald Flyway einen hat.

## Getrennte Claude Prüfung

Die getrennte Prüfung von 7e11d78 (Bericht `REVIEW_TASK-156_CLAUDE.md` in den Projektdateien) fand K1 bis K3 und H1 bis H4. Jeder Befund bekam zuerst einen Test, der auf 7e11d78 rot war.

| Befund | Rot auf 7e11d78 | Behebung |
|---|---|---|
| K1, Zeichen, die andere YAML Parser anders lesen | 44 Teilfälle (23 Zeichen in Kommentar, Ereignisliste und Wert) | `text()` lehnt vor beiden Lesern jedes Steuerzeichen außer dem Zeilenvorschub und dem CR einer CRLF Zeile ab, dazu Tabulator, DEL, den C1 Block mit NEL, jeden Leerraum außer U+0020, U+2028, U+2029, Formatzeichen wie BOM und Breite null, private und nicht vergebene Codepunkte. Umlaute in Kommentaren und CRLF bleiben erlaubt (eigener Positivtest). |
| K2, doppelte Schlüssel mit Liste oder Objekt als Wert | 5 Fälle der Snapshotliste, 2 der Sicherungsantwort | `unique_keys` verfolgt je Objekt die Reihenfolge der Schlüssel im Strom von jq; ein Schlüssel, der nach seinem Ende im selben Objekt wieder beginnt, war doppelt, gleich welcher Art seine Werte sind, auch leere Listen und Objekte. |
| K3, Entzug der Löschfreigabe | 3 Fälle (fremdes Volume, laufender Container, Volume benutzt) | `rm -f sicherung-neueste` steht gleich nach der Projektprüfung. Nur ein falsches Projekt oder eine fehlende Vorlage lässt die Eintragung stehen. |
| H1, Eintragung je Verzeichnis | dokumentiert | INSTALL.md nennt, dass Sichern und Löschen im selben Verzeichnis laufen. |
| H2, persönliches Konto | Test des Rückwegs antwortet nur noch unter `users/` | Workflow und Anleitung fragen zuerst `users/1uedev`, `orgs/` nur als zweiter Versuch. |
| H3, Form des Manifests | 4 Fälle (Komma in der Basis, Basis kein Name, Rücksicherungspunkt eines anderen Punkts, Objekt doppelt) | Basis genau `JJJJMMTTTHHMMSSZ`, Rücksicherungspunkt genau `tm-` und der Punkt. |
| H4, zu weite Aussagen | korrigiert | Aussage zum Vergleich mit PyYAML oben eingeschränkt; der Kommentar von `unique_keys` stimmt jetzt mit K2. |

Der Zufallsvergleich mit PyYAML lief danach noch einmal mit einem Generator, der zusätzlich NEL, U+2028, U+2029, BOM, Breite null, VT, FF, CR, NUL, DEL, U+009F, U+00A0, U+3000, Tabulator, U+061C und U+E0001 an zufälliger Stelle einsetzt: vier Läufe mit je 30.000 Dokumenten, rund 10.600 angenommen, keine Abweichung. Im ersten Lauf nach K1 nahm der Leser noch Tabulatoren und U+3000 an, die PyYAML ablehnt; deshalb gehören sie jetzt zu den abgelehnten Zeichen.

## Mutationen

20 Mutationen, 18 erkannt, dazu 8 Mutationen der Behebungen aus der getrennten Prüfung (Erkennung der Wiederkehr, Schließen eines Behälters, Schließen eines Blatts, Form der Basis, Rücksicherungspunkt, Leerräume, CRLF, C1 Block), alle erkannt. Zwei überleben als gleichwertig, weil eine zweite Schicht dasselbe abdeckt: `-d "$attempt"` neben `-f "$attempt/satz"` im Löschblock und `[ -s "$checker" ]` neben dem Vergleich der Antwort des Prüfers. Beide bleiben als ausdrückliche Regel stehen. Vier Mutationen überlebten im ersten Durchgang und führten zu neuen Tests: Prüfung des Zufallsteils, doppelte Schlüssel mit harmlosem späteren Wert, unbekanntes Escape, leere Liste vor der echten Liste.

## Grenzen

- Schlägt im Sicherungsblock schon das Entfernen der alten Eintragung fehl, hat der Versuch nichts geändert, und die ältere Freigabe bleibt; das entspricht einem Versuch, der nicht begonnen hat. Zwei gleichzeitig laufende Sicherungsblöcke im selben Verzeichnis ordnet die Eintragung nach dem Zeitpunkt ihres Eintrags, nicht ihres Starts; die Anleitung sieht keine gleichzeitigen Läufe vor.
- Der YAML Leser belegt nicht, wie GitHub selbst auswertet; er lässt nur Formen zu, deren Lesart eindeutig ist.
- Die Suche der Paketversionen im Rückweg braucht Leserechte des Tokens an den Paketen; fehlen sie, nennt der Schritt das und verweist auf die Anleitung.
- Das Image des Sicherungsdienstes enthält zusätzlich `jq` aus den Debian Quellen.
