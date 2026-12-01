# Eigene Gegenprüfung von TASK-147 vor dem Ergebnis PR

Geprüft am 1. Dezember 2026 in der Sitzung `claude-20261201-aifix-09` gegen den fertigen Stand des Branches `claude/project-thread-av1na6` (Basis `3aa2418`, Reservierung #376). Es ist keine unabhängige Prüfung im Sinn von DEC-040: Abnahmekriterium 5 verlangt sie als Selbstkontrolle der Umsetzung, bevor der PR zur Prüfung geht. Echte KI Anbieter wurden nicht aufgerufen; das Backend lief gegen PostgreSQL 16 und ein nachgebautes Ollama im Test, die Browsertests gegen den Testersatz.

Maßstab waren die 13 Regeln und 5 Abnahmekriterien von TASK-147, die Berichte [REVIEW_TASK-127_PR-366.md](REVIEW_TASK-127_PR-366.md) und [REVIEW_TASK-145_PR-374.md](REVIEW_TASK-145_PR-374.md) und die Frage, ob jede Befundklasse auf allen Wegen geschlossen ist und nicht nur im genannten Szenario.

## Befunde dieser Gegenprüfung, alle behoben

### S1: Die Übernahmeroute der Anforderung nannte den Zustand einer Ausführung vor der Lesbarkeit der Anforderung

**Klasse.** Dieselbe wie F7 der Codex Prüfung: Eine Route eines Dokuments prüft das Objekt und den Laufdatensatz, bevor sie etwas über den Zustand sagt. F7 war an der Ergebnisroute des Wikis behoben, die neue Übernahmeroute `GET /requirements/{id}/ai/review/{runId}` aus F3 folgte der Regel noch nicht.

**Szenario.** Ben beginnt die Prüfung und verliert danach `requirement.read`. Die Übernahmeroute antwortete 409 `ai.rights_changed` statt 404 `requirement.not_found`. Der Testersatz antwortete schon 404, prüfte aber umgekehrt die Form der Anfrage erst nach der Sichtbarkeit: Eine Person ohne Leserecht mit unbekanntem `field` oder ungültigem Startkörper bekam dort 404, vom Server 400.

**Behebung.** `RequirementAssist.takeover` liest die Anforderung mit `requirements.editing` vor der Ausführung (404 `requirement.not_found`); da eine Version nur wächst, gehört ein danach noch gültiger Vorschlag, der diese Version nennt, genau zu diesem Stand. Der Testersatz prüft an Start und Übernahme zuerst die Form der Anfrage, dann die Sichtbarkeit, dann die Ausführung. Vertrag und README nennen die Reihenfolge.

**Tests und Gegenprobe.** `AssistDocumentsApiTest.aTakeOverChecksTheCurrentStateAndTheRightsOnTheServer` (Außenstehende Person, Besitzer der Ausführung nach Entzug des Leserechts, unbekanntes Feld zuerst) scheitert mit der alten Reihenfolge an `ai.run_not_found` statt `requirement.not_found`. `ai-documents.test.mjs` „F3 and H1: the take over route of the stand in checks in the order of the server“ scheitert mit dem alten Testersatz. Ergänzend prüfen jetzt beide Seiten an der Ergebnisroute des Wikis auch den Besitzer der Ausführung, der die Seite nicht mehr sehen darf (404 `wiki.page_not_found`).

### S2: Die Laufzeit der verlustfreien Umwandlung war nicht belegt

**Klasse.** F5. `WikiMarkdown.write` prüft jeden Block allein, neben seinem Nachbarn und im ganzen Text; die Schleife über den ganzen Text kann im schlechtesten Fall einmal je Block laufen.

**Behebung.** Kein Codefehler; die Prüfungen allein und in Paaren erledigen praktisch alle Blöcke, die Schleife läuft danach nur wenige Male. `WikiMarkdownTest.aLargeVersionIsWrittenExactlyInBoundedTime` schreibt eine Fassung aus 1500 zufälligen Blöcken (Saat 1471) und liest sie genau zurück; lokal 85 ms, Grenze im Test 15 s.

### S3: Vertrag und README beschrieben die neuen Regeln von F5 bis F8 nicht

**Behebung.** [contracts/assist.openapi.yaml](../contracts/assist.openapi.yaml) beschreibt die verlustfreie Umwandlung, Platzhalterform in der ganzen Antwort, die Schemaprüfung beim Laufende, die Prüfung wie beim Speichern beim Abruf, die Reihenfolge der Ergebnisroute und der Übernahmeroute und die Bedeutung von `assist.no_sources`; die Typen in `frontend/src/api/generated/assist.d.ts` sind neu erzeugt. [backend/README.md](../backend/README.md) hat einen Abschnitt „Nachbesserung (TASK-147, DEC-179)“.

### S4: Der Testersatz speicherte Wikidokumente ohne die Normalisierung des Servers

**Klasse.** H1, der Testersatz wie der Server. Gefunden, weil der Browsertest „a late result of the take over leaves the editor as it is when the person types and saves meanwhile (F1)“ in der CI einmal scheiterte; lokal scheiterte er in vier von sechs Läufen.

**Szenario.** Der Editor schreibt an einen Link `target`, `rel`, `class` und `title`. Der Server speichert ein geprüftes Dokument (`WikiDocument.check`: nur `href`, feste Reihenfolge der Attribute), der Testersatz speicherte den Körper unverändert. Speicherte die Person einen anderen Abschnitt, änderte sich im Testersatz der Fingerabdruck des unberührten Abschnitts mit dem Link, und die Ergebnisroute antwortete `ai.source_changed` statt eines Ergebnisses der neuen Revision. Auf dem Server tritt das nicht auf (`AssistDocumentsApiTest.theRevisionNeedsWikiEditAndTheShownDraft`: eine Änderung in einem anderen Abschnitt entwertet nichts).

**Behebung.** `wikiNormalize` im Testersatz bildet die Normalisierung von `WikiDocument.check` nach (bekannte Attribute je Typ in fester Reihenfolge, jede Markierung einmal, Link nur mit `href`, Bild mit kanonischem Pfad und `alt`, leeres Dokument mit einem Absatz) und gilt beim Speichern des Entwurfs und beim Anlegen einer Seite.

**Tests und Gegenprobe.** Der genannte Browsertest besteht danach in acht von acht Läufen; ohne `wikiNormalize` scheitert er in der Mehrzahl der Läufe mit der Meldung „Die Quelle hat sich geändert.“. Die Browsertests wiki (42), ai-documents (30) und app (31) bleiben grün.

## Befundklassen, Wege, Tests und Gegenproben

Gegenprobe heißt: die jeweilige Korrektur am fertigen Stand entfernt oder verändert, dann den genannten Test laufen lassen. Alle aufgeführten Gegenproben ließen die Tests scheitern; die Korrektur ist danach wiederhergestellt.

| Befund | Wege dieser Klasse | Tests | Gegenprobe |
| --- | --- | --- | --- |
| F1 (Ergebnis in den Editor) | Wiki „Übernehmen“: Eingabe im Editor, im Titel, Speichern während des Abrufs; Anforderung „Übernehmen“ (Editor ist dabei geschlossen, die Ansicht wird bei jeder neuen Version neu aufgebaut und verwirft späte Antworten); Ticket und Portal Antwortentwurf (TASK-141, nur in ein leeres Feld) | `ai-documents`: „a late result of the take over leaves the editor as it is …“ (drei Fälle), „… is inserted (F1, counter case)“ | Prüfung direkt vor dem Einsetzen entfernt: Eingabe im Editor und im Titel scheitern; beim Speichern greift zusätzlich die Revisionsprüfung der Antwort |
| F2 (Version beim Start) | Start der aktuellen Revision ohne, mit alter und mit erfundener Version; Speichern derselben Revision; neue Revision; ältere Revision aus der Historie nur lesend | `AssistDocumentsApiTest.theStartOfTheCurrentRevisionNamesTheShownVersion`; `ai-documents`: 412 beim Start, Speichern eines anderen, ältere Revision im Verlauf | 412 Prüfung entfernt: Servertest scheitert; Fingerabdruck ohne Version: Übernahmetest scheitert (412 statt `ai.source_changed`) |
| F3 (Rechte vor dem Editor) | `requirement.edit`, Schreibregel des Zielfelds, verworfene Anforderung, ältere Revision, geänderte Version, fremde Ausführung, andere Anforderung, unbekanntes Feld, fehlendes Leserecht | `AssistDocumentsApiTest.aTakeOverChecksTheCurrentStateAndTheRightsOnTheServer`; `ai-documents`: „after … was withdrawn behind the preview …“ (zwei Fälle), „F3 and H1: the take over route of the stand in …“ | Schreibregel des Felds entfernt: Servertest scheitert; Oberfläche ohne Serverabfrage: beide Browsertests scheitern |
| F4 (eindeutige Stelle) | Titel, jedes Kriterium, Beschreibung über Markierungen, Textknoten, harte Umbrüche, Listen; überlappende Vorkommen; Quelle nennt anderes Feld, kein oder unbekanntes Feld, eigene Felder; unlesbares Feld | `requirementProposal.test.ts` (alle Tests ab „overlapping occurrences“) | Je einzeln: Zählung ohne Überlappung, ohne Bindung an Titel, an genau dieses Kriterium oder an die Beschreibung, harter Umbruch ohne Zeilenwechsel, „mindestens einmal“ statt „genau einmal“: jeweils scheitern Einheitentests |
| F5 (verlustfrei) | Jede Blockart, leere Absätze, harte Umbrüche mit Randleerraum, `#` am Ende einer Überschrift, benachbarte Listen, Markierungsreihenfolgen, Zufallsdokumente, große Fassung; Fingerabdruck mit Blöcken | `WikiMarkdownTest` (alle 12), `AssistDocumentsApiTest.anUnchangedAnswerGivesExactlyTheSection`, `…anEmptyParagraphInsertedIntoTheSectionMakesTheRevisionInvalid` | Ohne Rücklesen, Umbruch als bloßer Zeilenwechsel, ohne Maskierung von `#`, alte Markierungsreihenfolge, alter Schreiber: Tests scheitern. Fingerabdruck ohne Blöcke allein besteht, weil der Schreiber verlustfrei ist; beide Schutzschichten sind je für sich ausreichend, alter Schreiber und Fingerabdruck ohne Blöcke zusammen scheitern |
| F6 (Platzhalterform) | Text, Codespanne, Codeblock, Linkziel, Bildtext der Quelle in Platzhalterform; fehlend, doppelt, neu, falsch stehend; Laufende und Abruf | `WikiMarkdownTest.textOfTheSourceThatLooksLikeAPlaceholderNeverCountsAsOne`, `…theEndAndTheFetchJudgeEveryAnswerAlike` (gemeinsamer Katalog), `…randomDocumentsComeBackExactly` | Ohne Zählung der rohen Platzhalterform: Tests scheitern |
| F7 (Sprachfassung vor Zustand) | Laufend, abgebrochen, fehlgeschlagen, erfolgreich, entwertet, `ai.use` verloren; gleiche, andere, fehlende und ungültige Sprache; andere Seite; fremde Person; Besitzer ohne Sicht; dieselbe Regel an der Übernahmeroute (S1) | `AssistDocumentsApiTest.theResultRouteMatchesTheLanguageVersionBeforeTheState`; `ai-documents`: „F7 and H1: the result route of the stand in …“ | Alter `WikiAssist`: Servertest scheitert; alter Testersatz: Browsertest scheitert |
| F8 (Dokumentprüfung) | Laufende mit Schema und erlaubten Adressen; Abruf mit Bildern der Seite und Seitenlinks im Projekt | `AssistDocumentsApiTest.theEndChecksTheSchemaAndTheFetchChecksLikeASave`, `WikiMarkdownTest.theEndAndTheFetchJudgeEveryAnswerAlike` | Abruf nur mit Schema, Laufende ohne Schema: Tests scheitern |
| F9 (an Auswahl gebunden) | Abschnitt, Ziel, eigenes Ziel; jeweils bei sichtbarem Vergleich und bei zurückgehaltenem Abruf | `ai-documents`: „a changed … drops the shown comparison …“, „a changed … while the result is read …“ (je drei Fälle) | Verwerfen bei Wechsel entfernt: alle sechs Tests scheitern |
| H1 (Testersatz) | Quellnamen, eigene Felder, leere Kriterien, Abschnitt nur aus Bild, Abschnitt ohne Text, Ergebnisroute, Übernahmeroute, Startroute, gespeichertes Dokument normalisiert wie auf dem Server (S4) | `ai-documents`: „H1: the stand in names sources …“, „H1: … only an image …“, „F7 and H1 …“, „F3 and H1 …“; gleichlautende Fälle in `AssistDocumentsApiTest` | Testersatz von main beziehungsweise vor S1: Browsertests scheitern |
| H2 (A04 Test) | Speichern einer freigegebenen Anforderung nach Übernahme | `ai-documents`: „rule 1: the findings of the shown revision …“ wartet auf die Erfolgsmeldung und prüft If-Match, Revision 2, Entwurf, freigegebene Revision 1 | Der Hinweis „Revision 2“ steht schon vor dem Speichern; der alte Test wartete daher unspezifisch |
| Regel 12 (Kopierversuch) | Eigene Prüfantwort, Ende des Schreibens, automatische Prüfung mit Ablehnung oder Bestätigung, neues Kopieren, neuer Lauf, Verlassen der Seite in allen Reihenfolgen bis Länge sieben | `copyAttempt.test.ts` (6 Tests, unabhängiges Modell über den ganzen Verlauf); `ai-assist`: „the … of a copy held over a refusal …“ (gehaltene Prüfung, gehaltenes Schreiben) | Ablehnung nicht endgültig: vier Einheitentests scheitern |
| Regel 13 (Wartezeit) | Hängende Portalanfrage, später antwortend oder scheiternd, mit kontrollierter Uhr | `ai-assist`: „a hanging portal request holds the check … exactly for the wait on a controlled clock …“ (zwei Fälle) | Wartezeit 6500 statt 5000 ms: beide Tests scheitern |

## Randfälle ohne Änderung

- Vorschläge aus Ausführungen, die vor TASK-147 begonnen wurden, tragen keine Version und einen anderen Fingerabdruck; sie gelten als `ai.source_changed`. Vorschläge leben ohnehin nur 24 Stunden.
- `requirement.discarded` und 412 an der Übernahmeroute sind zweite Schutzschichten: Verwerfen und jedes Speichern ändern die Version und entwerten den Vorschlag schon vorher. Beide bleiben bewusst, für den Fall, dass ein Weg den Fingerabdruck nicht ändert.
- Das Kopieren eines Befunds an der Anforderung schreibt nur den angezeigten Text und fragt nicht erneut ab; die Ansicht wird bei jeder neuen Version neu aufgebaut. Das liegt außerhalb der Befunde von TASK-147 und ist hier nur festgehalten.
- Ein Knoten mit gleichem Inhalt, aber anderem JSON Zahlentyp käme als Platzhalter statt als Text zum Modell; das verliert nichts. Die Tests zeigen, dass Überschriften, nummerierte Listen mit Startwert und die übrigen Blöcke als Text bleiben.

## Ausgeführt

Siehe Übergabe in TODO.md und PR Beschreibung für die vollständigen Läufe. Für diese Gegenprüfung zusätzlich: die genannten Gegenproben einzeln mit `vite build` und den betroffenen Browsertests, die Backendmutationen einzeln mit `AssistDocumentsApiTest` gegen PostgreSQL 16.
