# Eigene Gegenprüfung von TASK-148 vor dem Ergebnis PR

Gegenprüfung im Stil der Codex Berichte gegen den fertigen Stand des Branches `claude/project-thread-av1na6` (Commits 666ec24 bis zum Ergebnis PR), nach Abnahmekriterium 5 von TASK-148. Geprüft wurden ausdrücklich die vier Bereiche, die TASK-147 übersehen hatte oder nur teilweise abdeckte: Nebenläufigkeit beim Lesen in der Datenbank, Laufzeit und Stapeltiefe bei langen Eingaben, Zeitfenster der Oberfläche ab dem Klick und der Abgleich des Testersatzes über die gemeinsamen Kataloge. Jede Schutzschicht wurde durch gezieltes Zurückdrehen (Mutation) gegen ihre Tests geprüft.

**Hinweis zu H2.** Alle in diesem Bericht genannten Gegenproben hat nur der Autor ausgeführt, keine ist unabhängig wiederholt. Die Befehle stehen unter „Ausgeführt“, damit die Prüfung sie nachstellen kann.

## Befunde dieser Gegenprüfung, alle behoben

### S1: Der Testersatz nannte Titel und Kriterien der Anforderungsprüfung ohne `text`

Im Testersatz verdeckte eine ältere lokale Funktion `javaStrip` (gibt eine Zeichenkette zurück) den neuen gemeinsamen Import (gibt `{text, start}` zurück). `reviewContext` las daher `javaStrip(titel).text`, also `undefined`; die Startantwort nannte Titel und Kriterien ohne Text, und die Oberfläche konnte keinen Befund mehr darstellen. Die Routentests des Katalogs prüften nur Status, Code und Bezeichnungen, nicht die Texte. Behoben: Der Testersatz hat nur noch eine Implementierung von `String.strip`, die gemeinsame aus `visibleText.ts`; die Prüfung der Startantwort in `product.ts` verlangt `text` an jeder Quelle wie der Vertrag; der Katalogtest des Testersatzes vergleicht bei jedem Start mit 202 die Texte der Antwort mit den Texten, die das Modell erhielt. Gegenprobe S1 in der Tabelle unten.

### S2: Die Prüfung „Beschreibung gibt noch genau den Text der Quelle“ war durch keinen Test belegt

Die Gegenprobe, die diesen Vergleich in `proposalFor` entfernt, ließ alle Tests bestehen: Der vorhandene Test benutzte nur eine Textstelle, die in der gezeigten Beschreibung gar nicht vorkam. Ergänzt: dieselbe Textstelle in Quelle und gezeigtem Feld an derselben Stelle, aber mit geändertem Feld, für Titel, Kriterium und Beschreibung, dazu der Gegenfall mit unverändertem Feld.

### S3: Die Bindung der Zusammenfassung war nicht belegt

Für Ticketzusammenfassung fehlte ein Test, dass der Start ab dem Klick gesperrt ist und ein Wechsel der Sprache während der Startantwort die Ausführung verwirft. Ergänzt in `ai-assist`; die Gegenprobe ohne das Verwerfen lässt ihn scheitern.

### S4: Eine Meldung nach einer Antwort erschien in der Sprache des Klicks

Nach einem Sprachwechsel während der Prüfung einer Übernahme nannte die Anforderung den Grund in der alten Sprache, weil die Übersetzungsfunktion aus dem Klick stammte. Behoben: Die Meldungen nach einer Antwort nehmen die Übersetzung der aktuellen Anzeige.

### S5: Zwei Vergleiche in der Wiki Übernahme waren unerreichbar

Die Gegenprobe M5 entfernte den Vergleich der gebundenen Eingaben vor und nach dem Abruf der Übernahme; kein Test scheiterte, weil jede Änderung einer gebundenen Eingabe die Ausführung schon vorher verwirft. Beide Vergleiche sind entfernt. Der Vergleich unmittelbar vor dem Einsetzen bleibt als zweite Schicht nach Regel 1 (siehe M6).

### S6: Die Suche nach einer Textstelle hatte keine Obergrenze der Laufzeit

`starts` zählte jedes Vorkommen. Eine Textstelle aus einem Zeichen in einer Beschreibung nahe 1 MiB legte eine Liste mit einer Million Einträgen an. Die Suche endet jetzt nach zwei Vorkommen je Quelle, weil zwei schon entscheiden, dass die Stelle nicht eindeutig ist. Test mit 1 000 000 Zeichen in begrenzter Zeit.

### S7: Ein Browsertest von TASK-147 erwartete nach F3 den alten Code

„a save of someone else after the review …“ erwartete 409 `ai.source_changed`; nach F3 antwortet die Übernahmeroute 412 `requirement.version_conflict`, und die Seite liest die Anforderung neu. Der Test prüft jetzt Meldung und erneutes Lesen.

## Prüfbereiche

### Nebenläufigkeit beim Lesen in der Datenbank

| Lesen | Abfragen | Ergebnis |
| --- | --- | --- |
| Start der Anforderungsprüfung | `RequirementRepository.withRevision`: Anforderung und Revision in einer Abfrage; Rechte aus eigenen Abfragen | Version, aktuelle Revision, Inhalt, Quellen und Fingerabdruck aus einem Stand. Test `aSaveBetweenTheReadingsOfAStartNeverPairsTheNamedVersionWithNewerContent` hält die Abfrage mit `HeldStatements` an und bestätigt ein Speichern dazwischen; der Testanbieter erhält nur Quellen der genannten Version |
| Start der Wiki Überarbeitung | `WikiRepository.draft`: Fassung und Entwurfsrevision in einer Abfrage | Basisrevision und Inhalt aus einem Stand; Test `aSaveOfTheDraftBetweenTheReadingsOfAStartNeverPairsTheBaseRevisionWithNewerContent` |
| Übernahme der Anforderung | Lauf, dann `requirements.editing` (Version, Revision, Status, Rechte) in einer Lesetransaktion | Eine Änderung der Rechte zwischen den Abfragen entspricht einer Übernahme kurz vor dieser Änderung; gespeichert wird weiter nur mit If-Match |
| Ergebnis der Wiki Überarbeitung | `drafting` für Rechte und Archiv, dann `revise` mit einem Lesen von Fassung und Entwurf und dem Fingerabdruck | Ein Speichern dazwischen ergibt 409 über den Fingerabdruck, nie eine Mischung |
| Zusammenfassung, Antwortentwurf | mehrere Abfragen (Ticket, Mails, Antworten, Beiträge) | Ohne genannte Version (Regel 2). Der Prüfer bildet beim Lesen den Fingerabdruck neu; ein Speichern zwischen den Abfragen führt höchstens zu einem entwerteten Vorschlag. Belegt durch die Tests von TASK-141 bis TASK-147 zur Entwertung nach Änderungen |

### Laufzeit und Stapeltiefe bei langen Eingaben

- `WikiMarkdown`: Überschrift, Trennlinie und Codezaun werden durch Zeichenvergleiche erkannt (F5). Die übrigen Muster (`ITEM`, `QUOTE`, `BLOCK_LINE`, `NUMBERED`, `PLACEHOLDER`, `RESERVED`, `CODE_LANGUAGE`) haben keine wiederholte Gruppe und damit keine Rekursion je Wiederholung; jedes hat höchstens eine offene Wiederholung vor einem festen Ende. Tests je Zeilenform mit einer gültigen Zeile nahe der Grenze des Dokuments in Schreib und Leserichtung.
- Sichtbarer Text auf Server und Oberfläche: rekursiv über die Tiefe des Dokuments, die der Server auf 30 begrenzt; jede Ebene einmal.
- Suche einer Textstelle in der Oberfläche: endet nach zwei Vorkommen je Quelle (S6); die Textstelle hat höchstens 2000 Zeichen, eine Prüfung höchstens 30 Befunde.

### Zeitfenster der Oberfläche ab dem Klick

| Anwendungsfall | Gebundene Eingaben | Fenster | Schutz | Test |
| --- | --- | --- | --- | --- |
| Wiki Überarbeitung | Seite, Sprachfassung, Abschnitt, Ziel, eigenes Ziel, Basisrevision | Startantwort, Lauf, Ergebnisabruf, Übernahmeabruf, Einsetzen | Sperre von Start und Auswahl bei `starting` und `running`; Speichern ändert die Basisrevision und verwirft; jede Auswahl verwirft; Vergleich vor dem Einsetzen | „from the click until the start answered …“, „while the run is under way …“, „a save of the draft while the execution is starting/running …“, F9 Tests (je drei), F1 Tests von TASK-147 |
| Anforderungsprüfung | Anforderung, Revision, Version, Sprache der Oberfläche | Startantwort, Lauf, Übernahmeabruf | Sperre des Starts; jede neue Version baut die Ansicht neu (Schlüssel mit Version); Sprachwechsel verwirft; Vergleich vor dem Einsetzen | „the start is locked from the click on, and a switch of the language …“, „a switch of the language while the take over is checked …“ |
| Antwortentwurf (Mail und Portal) | Ticket, Kanal, Ziel | Startantwort, Lauf, bereitliegender Entwurf, Prüfung von „Text ersetzen“ | Sperre von Ziel und Start, auch für Enter; Zieländerung verwirft samt bereitliegendem Entwurf; Vergleich vor dem Einsetzen | „from the click until the draft ended …“, „a changed goal while the draft is offered / while "Text ersetzen" is checked …“ |
| Zusammenfassung | Ticket, Sprache der Oberfläche | Startantwort, Lauf | Sperre des Starts; Sprachwechsel verwirft; spätere Änderungen am Ticket prüft die Zusammenfassung wie bisher (TASK-141 bis TASK-147) | „the start of the summary is locked from the click on …“ |

Eine während der Startantwort verworfene Ausführung läuft auf dem Server zu Ende; ihr Vorschlag bleibt 24 Stunden nur für die Person lesbar und wird nie angezeigt. Abbrechen kann die Oberfläche sie nicht, weil sie die Kennung erst mit der Startantwort kennt. Das ist eine benannte Grenze, keine Lücke der Bindung.

### Testersatz über die gemeinsamen Kataloge

- `contracts/cases/assist-routes.json`: 26 Fälle der Übernahme der Anforderung, 21 der Ergebnisroute des Wikis, 9 Starts der Anforderung, 14 Starts des Wikis. `AssistDocumentsApiTest` und `assist-cases.test.mjs` führen jeden Fall mit eigenen Schritten aus; ein unbekannter Fall lässt die Seite scheitern.
- `contracts/cases/visible-text.json`: 20 Dokumente mit ihrem sichtbaren Text; `WikiPlainTextTest`, `visibleText.test.ts` und der Katalogtest des Testersatzes.
- Der Testersatz verwendet für `String.strip` und den sichtbaren Text dieselbe Implementierung wie die Oberfläche (S1).

## Befundklassen, Wege, Tests und Gegenproben (H2)

Jede Zeile nennt eine Schutzschicht, die Mutation und welche Tests daran scheitern. „Oberfläche“ heißt: `dist` mit der Mutation gebaut, Browsertest dagegen, danach Original wiederhergestellt und neu gebaut.

| Befund | Schutzschicht | Mutation | Scheiternde Tests |
| --- | --- | --- | --- |
| F1 | Eigene Phase `starting` | M1: `busy` nur bei `running` | ai-documents: „the start is locked from the click on …“, „from the click until the start answered …“, „a save of the draft while the execution is starting …“ |
| F1 | Verwerfen bei geänderter Basisrevision, Seite, Sprachfassung (Wiki) | M2: Effekt entfernt | ai-documents: „a save of the draft while the execution is starting …“ und „… running …“ |
| F1 | Vergleich vor dem Einsetzen (Anforderung) | M3: Vergleich entfernt | ai-documents: „a switch of the language while the take over is checked …“ |
| F1 | Verwerfen bei geändertem Ziel (Antwortentwurf) | M4: Effekt entfernt | ai-assist: „a changed goal while the draft is offered …“, „… while "Text ersetzen" is checked …“ |
| F1 | Vergleich vor und nach dem Übernahmeabruf (Wiki) | M5: entfernt | keiner, daher entfernt (S5) |
| F1 | Verwerfen bei Auswahl (Wiki) | M6: `choose` ohne Verwerfen | alle sechs F9 Tests. Der Vergleich unmittelbar vor dem Einsetzen ist die zweite Schicht dahinter; über die Oberfläche ist er allein nicht erreichbar, weil jede mögliche Änderung zuerst verwirft |
| F1 | Verwerfen beim Sprachwechsel (Zusammenfassung) | M7: Effekt entfernt | ai-assist: „the start of the summary is locked from the click on …“ |
| F2 | Ein Lesen von Anforderung und Revision | B1: Revision getrennt gelesen | `aSaveBetweenTheReadingsOfAStartNeverPairsTheNamedVersionWithNewerContent` |
| F2 | Ein Lesen von Fassung und Entwurf | B2: Inhalt getrennt gelesen | `aSaveOfTheDraftBetweenTheReadingsOfAStartNeverPairsTheBaseRevisionWithNewerContent` |
| F3 | Revision und Version vor der Entwertung (Anforderung) | B3: Entwertung zuerst | `theTakeOverOfTheRequirementAnswersEveryCaseOfTheSharedCatalog` (unter anderem `title_saved` 409 statt 412) |
| F3 | Rechte und Archiv vor der Entwertung (Wiki) | B4: Entwertung zuerst | `theResultRouteOfTheWikiAnswersEveryCaseOfTheSharedCatalog` (unter anderem `edit_lost` 409 statt 403) |
| F4 | Zählung über alle Quellen | Zählung nur in der Fundquelle | requirementProposal: „an unclear place, a read only field …“, „an occurrence in a custom field counts …“ |
| F4 | Quelle des Befunds | Prüfung entfernt | „the one occurrence must lie in a field a source of the finding names“ |
| F4 | Titel und Kriterium geben den Text der Quelle | Vergleich entfernt | „a field that no longer gives the text of its source is no place“ |
| F4 | Beschreibung gibt den Text der Quelle | Vergleich entfernt | vor S2 keiner; jetzt „a field that no longer gives the text of its source is no place“ |
| F4 | Ersetzen nur in einem Textknoten | Prüfung auf Anfang gelockert | „occurrences across marks and text nodes count …“, „a description with a left out link …“ |
| F5 | Trennlinie durch Zeichenvergleich | B6: Muster mit wiederholter Gruppe | `longAnswersOfEveryFormAreReadInBoundedTimeWithoutAnotherError`, `longValidLinesOfEveryFormAreWrittenExactlyInBoundedTime` |
| F5 | Überschrift durch Zeichenvergleich | B9: altes träges Muster | dieselben zwei Tests (Zeitgrenze 20 Sekunden überschritten) |
| F6 | Sichtbarer Text des Servers | B8: harter Umbruch als Leerzeichen | `theVisibleTextOfEveryDocumentOfTheSharedCatalog`, `blocksBecomeLinesWithoutImagesAndTextsOfLinksToWikiPages` |
| F6 | Sichtbarer Text der Oberfläche und des Testersatzes | harter Umbruch als Leerzeichen | visibleText: Katalogtest; requirementProposal: „text over paragraphs, table cells and hard breaks …“; assist-cases: „the description source of the stand in …“ |
| F6 | Zeilenwechsel nach Listeneintrag (Server) und Tabellenzelle (Oberfläche) | entfernt | keiner: gleichwertige Mutation, weil der enthaltene Absatz die Zeile schon beendet; das Schema erlaubt dort nur Blöcke |
| F6 | Texte der Quellen in der Startantwort des Testersatzes | S1: ohne `text` | assist-cases: Startrouten und Beschreibungsquelle |
| F6 | Reihenfolge des Testersatzes | Testersatz vor TASK-148 | assist-cases: alle Katalogtests (beim Commit 752a56b) |
| H1 | Prüfung der zusammengeführten Fassung beim Abruf | B5: entfernt | `theMergedVersionCanExceedTheSizeLimitAtTheFetchOnly` |

## Grenzen

- Serverseitige Idempotenz der Bestätigung (A11) und das erneute Abfragen beim Kopieren eines Befunds an der Anforderung bleiben benannte Grenzen von TASK-147.
- Eine während der Startantwort verworfene Ausführung läuft auf dem Server zu Ende, ohne Wirkung (siehe oben).

## Ausgeführt

- Backend mit lokalem PostgreSQL 16: alle Testklassen der Pakete `ai`, `assist`, `wiki`, `requirements` mit Vertragstests und `ModuleStructureTest`, 133 Tests, alle grün. Dazu `AssistDocumentsApiTest#theMergedVersionCanExceedTheSizeLimitAtTheFetchOnly` einzeln.
- Frontend: `npx tsc --noEmit`, `node --test tests/*.test.ts` (129 Tests), `npm run verify`.
- Browsertests gegen `frontend/dist`: ai-documents 36, ai-assist 51, ai 9, wiki 42, requirements 24, requirementLinks 4, app 31, helpdesk 23, portal 21, sla 8, assist-cases 4, alle grün; ai-documents nach S6 erneut 36 grün.
- Gegenproben: Skripte, die genau eine Ersetzung vornehmen, den betroffenen Test ausführen und das Original wiederherstellen; bei Browsertests mit Neubau von `dist` vorher und nachher.
