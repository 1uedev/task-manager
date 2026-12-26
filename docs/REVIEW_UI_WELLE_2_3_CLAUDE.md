# Prüfbericht: UI Umbau Welle 2 und 3 (TASK-180 bis TASK-185)

Getrennte Claude Prüfung im Auftrag von Holger vom 26. Dezember 2026, Sitzung ohne Beteiligung an der Umsetzung. Geprüfter Stand: main bei 514248b (PR #451 bis #456). Geprüft wurde nur, am Produkt wurde nichts geändert.

## Ergebnis

**Nachbessern, klein.** Rechte und Servergrenzen sind ohne Befund. Es bleiben zwei Befunde in der Oberfläche (F1, F2), beide klein und ohne Auswirkung auf Rechte oder Daten, und acht Hinweise. Die Befunde fallen unter den schnellen Ablauf (DEC-197), wenn Holger sie so beheben lassen will.

## Was ich ausgeführt habe

Alles lokal, mit Chromium aus `/opt/pw-browsers`, Java 21 und PostgreSQL 16 (Abweichung vom gepinnten PostgreSQL 18.6, kein Nachweis für die gepinnte Version).

1. Frontend: Typprüfung, `npm test` (187 Tests), `npm run generate` ohne Abweichung der erzeugten Typen, Build.
2. Browsertests der Wellen: `ticket-list`, `ticket-page`, `start`, `components`, `portal` (55 Tests) sowie `accounts`, `ldap`, `app`, `design`, `attachments`, `helpdesk`, `time`, `ai-assist`, `tags-bulk` (236 Tests), alle grün.
3. Backend: `TicketsApiTest#theListFiltersAndSortsAllTicketsOfTheProjectAndRefusesHiddenFields` und `TagsApiTest#theTicketListShowsAndFiltersByTagsOnlyWithTheirReadRule`, beide grün.
4. Eigene Nachstellungen (zeitweilig, wieder entfernt): ein Portalkonto gegen `GET /api/v1/tickets/work` und gegen die Ticketliste mit den neuen Parametern; eine Zeitmessung der Liste mit 60.000 Tickets in einem Projekt; Browserproben für Nachladen, Escape im Dialog, die Speicherleiste und den Fokus.

Nicht ausgeführt: volle Suiten, Mutationsläufe, das Lastprofil T15, ein Lauf des Frontends gegen den echten Server (die Browsertests laufen gegen das Modell im Speicher, wie im Eintrag von TASK-182 schon genannt), andere Browser als Chromium, Screenreader.

## Befunde

### F1 Doppelklick auf „Weitere Tickets laden“ verdoppelt Zeilen

`frontend/src/pages/TicketList.tsx` Zeile 148 bis 152 und 168. Die Taste hat keinen Zustand „lädt“. Zwei schnelle Klicks starten zwei Abrufe mit demselben `offset`; beide Seiten werden angehängt. Der Schutz gegen doppelte Zeilen in Zeile 168 prüft nur gegen die erste Seite, nicht gegen die schon angehängten.

Nachgestellt: Liste mit 120 Tickets, die zweite Seite um 700 ms verzögert, Doppelklick. Ergebnis 150 Zeilen, davon 100 verschiedene. Die doppelten Zeilen haben denselben React Schlüssel und je eine eigene Auswahlbox.

Vorschlag: Taste sperren, solange ein Nachladen läuft, und beim Anhängen gegen alle angezeigten Zeilen prüfen. Ein Browsertest mit verzögerter zweiter Seite und `dblclick` hält es fest (der vorhandene Test klickt einmal).

### F2 Die Speicherleiste verdeckt den Fokus

`frontend/src/styles.css` Zeile 506 (`.save-bar` ist unten angeheftet), `frontend/src/pages/TicketPage.tsx` Zeile 405. Sobald es ungespeicherte Änderungen gibt, bleibt die Leiste am unteren Rand stehen. Es gibt kein `scroll-padding-bottom`, der Browser schiebt ein fokussiertes Feld nur gerade eben in den sichtbaren Bereich, also unter die Leiste.

Nachgestellt mit Tabulator bei geändertem Titel: bei 360 mal 640 Pixel liegen der Reiter „Aktivität“ und die Auswahl des Typs vollständig und ein Eingabefeld zu 72 Prozent unter der Leiste; bei 1400 mal 700 Pixel liegt die Auswahl des Typs zu 89 Prozent darunter. Das verletzt WCAG 2.2, Erfolgskriterium 2.4.11 (Fokus nicht verdeckt, Stufe AA), und trifft genau die Tastaturbedienung, die der Prüfauftrag nennt.

Vorschlag: `scroll-padding-bottom` in Höhe der Leiste, solange sie steht, und ein Browsertest, der die Tabulatorfolge gegen das Rechteck der Leiste prüft.

## Hinweise

**H1 Laufzeit der Liste bei sehr großen Projekten.** `TicketService.java` Zeile 271 bis 276 und `TicketListing.java` Zeile 108: Jede Anfrage mit Filter oder Sortierung liest alle Zeilen des Projekts und sortiert im Speicher. Das Abnahmekriterium 3 von TASK-181 (Antwortzeitziel mit der Referenzlast) ist nur mit 4.501 Tickets nachgewiesen, die Eintragung nennt das offen. Meine Messung mit 60.000 Tickets in einem Projekt, je acht Aufrufe, ein Nutzer, lokaler Rechner, mit HTTP, Median in Millisekunden: einfache Liste 63, Sortierung nach Status 125, Filter „offen“ 69, Filter „mir zugewiesen“ 65, Textsuche 195, Sortierung nach Titel 500 (Ziel in OPERATIONS.md: p95 höchstens 500 ms). Der Referenzbestand hat 24 Projekte mit rund 3.750 Tickets je Projekt, dort ist die Größenordnung unkritisch. Ein einzelnes Projekt über etwa 50.000 Tickets mit Titelsortierung erreicht das Ziel aber nicht mehr, und die Startseite liest je Projekt mit überfälliger Frist dieselbe Liste. Vorschlag: einmal mit dem Referenzbestand messen und die Projektgröße als Grenze nennen, oder die Sortierung später in die Datenbank legen.

**H2 Dialog und Escape.** `frontend/src/app/dialog.tsx` Zeile 29: Der Baustein hört nur auf `cancel`, nicht auf `close`. Chromium schließt einen Dialog nach wiederholtem Escape ohne Zwischenklick ohne `cancel`. Nachgestellt im Dialog „Neues Ticket“ mit getipptem Titel und fünfmal Escape: Der Dialog ist geschlossen, bleibt aber eingebunden, „Neues Ticket“ öffnet nichts mehr, die Eingabe ist unsichtbar verloren, bis die Seite neu geladen wird. Der Baustein steht auf Konten, Erscheinungsbild, Ticketliste und Mailvorlage. Vorschlag: auf `close` hören und den Zustand der Seite nachführen.

**H3 Erfolgsmeldung nach dem Speichern außerhalb des Bildes.** `TicketPage.tsx` Zeile 329: Nach dem Speichern verschwindet die Leiste und „Gespeichert.“ erscheint oben auf der Seite. Wer unten gespeichert hat, sieht sie nicht (gemessen: 1.062 Pixel über dem Bild bei 500 Pixel Fensterhöhe). Der Versionskonflikt holt seine Meldung ins Bild (`scrollIntoView`), der Erfolg nicht.

**H4 Leerer Titel am bestehenden Ticket nicht am Feld.** `TicketPage.tsx` Zeile 194: Die Meldung steht in der Leiste, nicht unter dem Titelfeld, anders als im Dialog für ein neues Ticket (TASK-179). Das Feld bekommt weder Markierung noch Fokus.

**H5 Fehler beim Nachladen der Liste bleibt stumm.** `TicketList.tsx` Zeile 149 und 150: Bei einem Fehler kehrt `loadMore` ohne Meldung zurück. Nachgestellt mit Antwort 500: keine Meldung, die Taste bleibt, es sieht aus, als täte der Klick nichts.

**H6 „Zuletzt angesehen“ bleibt nach Ablauf der Sitzung.** `session.tsx` Zeile 57 gegenüber Zeile 90: Gelöscht wird nur beim Abmelden, nicht wenn die Sitzung abläuft oder ein 401 kommt. Das ist im Eintrag von TASK-183 als Grenze genannt, der Prüfauftrag erwartet aber auch das Ende der Sitzung. Gespeichert sind nur Projektkennung und Nummer, und angezeigt wird es nur derselben Anmeldung mit den heutigen Rechten, ein Leck von Inhalten ist es nicht. Vorschlag: auch im Handler für `onSessionLost` löschen.

**H7 Dateien, die während des Sendens abgelegt werden, gehen verloren.** `PortalPage.tsx` Zeile 279 bis 283 und 643 bis 658 (beide Formulare): Nach dem Senden setzt `setFiles([])` die Liste zurück, Dateien, die in der Zwischenzeit hinzukamen, werden weder gesendet noch gemeldet; im Fehlerfall verwendet `files.slice(...)` den alten Stand. Die neue Ablagefläche macht das wahrscheinlicher als die alte Dateiauswahl. Aus dem Code gelesen, nicht nachgestellt. Vorschlag: Ablage und Auswahl sperren, solange `busy` gilt.

**H8 Kleinigkeiten.** (a) Die Startseite zeigt bei neuen Antworten „-12 · Betreff“, solange die Projektliste nicht geladen ist oder fehlschlägt (`StartPage.tsx` Zeile 168). (b) Der Kopf der Ticketseite entscheidet „überfällig“ mit der Uhr des Browsers (`TicketSla.tsx` Zeile 87 und 88), die Liste mit der des Servers; bei abweichender Uhr zeigen beide Orte Verschiedenes. (c) Der eingeklappte Tagfilter der Liste hat kein sichtbares Zeichen zum Aufklappen (`TicketList.tsx` Zeile 100, Sichtprobe bei 1400 Pixel). (d) Der Dialog für ein neues Konto verwirft getippte Eingabe bei Escape ohne Nachfrage, der Dialog für ein neues Ticket fragt; das ist als Auslegung eingetragen, bleibt aber uneinheitlich. (e) Zwei neue Tests warten auf ein Ausbleiben mit festen 300 ms (`components.test.mjs` Zeile 234, vorhanden schon in `portal.test.mjs`); sie können nur zu spät rot werden, nicht zu früh grün.

## Antworten auf die fünf Schwerpunkte

1. **Rechte.** Kein Befund. Jeder Filter und jede Sortierung nach status, type, assignee, title, priority, due und tags verlangt die Leseregel des Feldes und antwortet sonst mit 400 und `<feld>.not_readable` (`TicketService.requireReadable`); Priorität, Fristen und Tags kommen nur mit ihren Regeln in die Antwort. Die Textsuche sucht nur in lesbaren Feldern, die Nummer bleibt als Treffer erlaubt, weil sie immer sichtbar ist. Es gibt keine Trefferzahl. Die Startseite liest je Projekt über dieselbe Liste und lässt ein Projekt ohne Leseregeln ganz aus. Portalkonten: nachgestellt, `GET /api/v1/tickets/work` antwortet 403, die Ticketliste mit `sort=title`, `tagMatch=untagged` und `overdue=true` je 404, `planning` und `tags` sind für externe Konten ohnehin abgeschaltet. Die Wellen fügen keinen Schreibweg und kein Recht hinzu (Durchsicht der Diffs von Server und Vertrag). Der Vertrag, die erzeugten Typen und der Testersatz stimmen überein; der Testersatz folgt dem Server in Filtern, Reihenfolge und Fehlercodes, bis auf die letzte Ordnung der Startseite, die im Testersatz bei gleicher Frist nach Kennung, im Server zusätzlich nach Nummer absteigend ordnet (kleiner Unterschied). Lücke im Test: `/tickets/work` ist mit Portalkonto in keinem Backendtest abgedeckt, das Ergebnis oben stammt aus meiner Nachstellung.
2. **Verhalten.** Ungespeicherte Eingaben bleiben über Reiterwechsel (alle Tafeln bleiben eingebunden), Navigation (Nachfrage) und Versionskonflikt (Eingabe bleibt, aktueller Stand wird geladen) erhalten; Speichern sendet If-Match mit dem Etag; der Dialog gibt den Fokus an den Auslöser zurück und fängt Escape ab (mit H2). Befunde in diesem Punkt sind F2, H3 und H4. Deutsch und Englisch sind vollständig (Test auf Schlüsselgleichheit grün), Hell und Dunkel sowie 320 und 360 Pixel Breite ohne Überlauf in den Proben.
3. **Lokaler Speicher.** Je Person getrennt über den Anmeldenamen im Eintrag, ungültige oder fremde Einträge zählen als leer (`restoreRecent`), es werden nur Kennungen gespeichert und die Titel mit den heutigen Rechten neu gelesen; ein nicht mehr lesbares Ticket fällt weg. Löschen beim Abmelden ja, beim Ende der Sitzung nein (H6).
4. **Portal.** Das Statusband erscheint nur, wenn das Feld `status` gelesen werden darf und der Status zum Projekt gehört; Beiträge und Anhänge sind unverändert nach Zielgruppe; Ablegen lädt erst beim Senden (Test vorhanden, `portal.test.mjs` Zeile 255). Befund dazu: H7.
5. **Tests.** Neue Tests warten auf geladene Daten über `until` und `waitFor`, kein festes Warten für Positives. Die zwei Zeiten aus #456 sind behoben; ähnliche Muster fand ich nur als Warten auf ein Ausbleiben (H8 e). Es fehlen Tests für F1, F2, H2, H5 und H7.

## Vorschlag

F1 und F2 sowie H3 bis H5 in einer kleinen Nachbesserung beheben, H2 und H7 dazu nehmen, weil sie im selben Code liegen. H1 mit einer Messung am Referenzbestand klären, bevor die Ticketliste als Zielwert zugesagt wird. Die Entscheidung liegt bei Holger.
