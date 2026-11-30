# Unabhängige technische Nachprüfung von TASK-142, PR #368

Geprüft am 30. November 2026 durch Codex, Sitzung `codex-20261130-task142-pr368`. PR #368 auf `claude/project-thread-av1na6`, Head `b01c8b6d54270824a30a1489b0cc5770cf41eb91` gegen Basis `5d361eae50634a2c0153bc1ae5f4743e1206c540`. Der bereits integrierte Stand `6fd9eaec41d9d68bd01a9361a7cd1922380ebdae` enthält denselben Diff. Zeilenangaben beziehen sich auf den PR-Head.

Maßstab sind [AGENTS.md](../AGENTS.md), [DEVELOPMENT_REVIEW.md](DEVELOPMENT_REVIEW.md), [TASK-142](../TODO.md#task-142-befunde-f1-bis-f4-und-hinweis-h1-der-codex-nachprüfung-von-task-141-beheben), DEC-174 in [DECISIONS.md](../DECISIONS.md) und die [Nachprüfung von TASK-141](REVIEW_TASK-141_PR-363.md). Der Ergebnis-Diff umfasst vier Frontend-Dateien und die Übergabe in TODO.md. Backend und Migrationen sind außerhalb dieses Diffs. Die Prüfung verwendete synthetische Daten ohne Aufrufe echter KI-Anbieter.

## Befunde vor der Abnahme

### F1 – Nach dem Neuladen von Helpdesk oder SLA kann eine veraltete Zusammenfassung sichtbar bleiben (mittel)

**Dateien und Zeilen** · `frontend/src/pages/TicketAi.tsx` 109–117, `frontend/src/pages/TicketPage.tsx` 318–320, `frontend/src/pages/TicketHelpdesk.tsx` 31 und 59–75, `frontend/src/pages/TicketSla.tsx` 30 und 43–56.

**Szenario und Nachweis.** Ben erzeugt eine Zusammenfassung und öffnet „Kunde ändern“. Inzwischen geht eine neue Mail am Ticket ein und das Schreibrecht für Kunde und Kontakt wird entzogen. „Übernehmen“ liefert 403. Der Helpdesk lädt erfolgreich neu und zeigt die neue Mail. Die übergeordnete Ticketinstanz und die Änderungsrunde bleiben gleich. Die Browserprobe beobachtet weiterhin die alte Zusammenfassung und genau einen Laufabruf insgesamt, den Abruf für die Erzeugung. Die direkte Gültigkeitsabfrage beim selben Testersatz liefert bereits `ai.source_changed`. Die Mail gehört auch beim Produktserver zum lesbaren Zusammenfassungskontext. Der 412-Pfad des Ticketformulars besteht nach der PR-Korrektur.

**SLA-Gegenprobe.** Ben erzeugt bei Priorität „Normal“ eine Zusammenfassung. Während die Auswahl geöffnet ist, setzt Anna die Priorität auf „Hoch“ und Ben verliert sein Schreibrecht. Der Änderungsversuch liefert 403. Das nachfolgende SLA-Neuladen liefert 200 und zeigt „Hoch“. Die direkte Gültigkeitsabfrage beim Testersatz meldet bereits den Code `ai.source_changed`. Die alte Zusammenfassung bleibt sichtbar, und die Zahl der Laufabrufe im Browser bleibt bei eins. Im Kontrollfall mit erfolgreicher eigener Prioritätsänderung löst der Browser genau einen zusätzlichen Laufabruf aus und entfernt die alte Zusammenfassung.

**Vorschlag.** Nach einem erfolgreichen lokalen Neuladen von Helpdesk oder SLA die Ticketseite informieren und die angezeigte Zusammenfassung einmal neu prüfen. Beide Fehlerpfade mit Browserproben abdecken.

### F2 – Überholte Prüfungen können weiterhin kopieren, Entwürfe verändern oder den falschen Vorschlag übernehmen (hoch)

**Dateien und Zeilen** · `frontend/src/pages/assistRun.ts` 87–105, `frontend/src/pages/TicketAi.tsx` 137–146 und 228–235, `frontend/src/pages/RequirementAi.tsx` 76–84.

**Szenario und Nachweis.** Die Sequenz schützt die vom Hook gesetzte Phase. Zeile 95 gibt dem überholten Aufrufer jedoch das Promise der neuesten Prüfung. Bei einer gültigen neuesten Antwort führen beide Aufrufer ihre Wirkung aus. Zudem prüft der alte Aufrufer die Generation nach dem Warten auf das fremde Promise kein zweites Mal. Browserproben zeigen die Folgen in vier Bedienabläufen.

- **Kopieren.** Zwei Klicks, zwei gültige Prüfungen. In beiden Antwortreihenfolgen erfolgen zwei Zwischenablage-Schreibvorgänge. Der ältere Aufruf führt seine Aktion erneut aus.
- **Text ersetzen.** Zwei Klicks, die neuere gültige Antwort trifft zuerst ein. Die Person korrigiert anschließend den eingefügten Text. Die alte Antwort trifft ein und überschreibt diese Korrektur wieder mit dem KI-Entwurf.
- **Späterer Start.** Ein altes „Text ersetzen“ wartet. Ein späterer Entwurf erscheint bereits als neues Angebot. Die alte Antwort wird durch die Generationsprüfung zu null, aber `setPending(null)` läuft trotzdem und blendet das neue Angebot aus.
- **Übernehmen an der Anforderung.** Zuerst wird der Titelvorschlag gewählt, danach ein neues Abnahmekriterium. Die ältere Antwort erreicht den Browser zuerst und wartet auf die neuere. Beide Prüfungen sind gültig. Am Ende steht der ältere Titelvorschlag im Editor, bei zwei statt drei Kriterien. Damit ist auch ein Aufrufer aus TASK-127 betroffen.

Zwei weitere Browserproben bestätigen, dass das explizite Verwerfen eines wartenden Entwurfs und das Verlassen des Tickets während einer einzelnen wartenden Kopierprüfung die Textübernahme beziehungsweise den Zwischenablagezugriff verhindern. Bei der Wiki-Übernahme bleibt die eigene, unabhängige Sequenz in `WikiAi.tsx` 100–126 wirksam. In beiden geprüften Antwortreihenfolgen setzt sich dort die neuere Ablehnung durch, ohne den Editor zu ändern.

**Vorschlag.** Eine überholte Prüfung mit einem eigenen Abbruchergebnis beenden. Aufrufer müssen vor Anzeigeänderungen und Seiteneffekten zwischen Abbruch und einer aktuellen Ablehnung unterscheiden. Ein abgebrochener Aufruf darf auch den Ersetzungszustand nicht räumen. Generation und Prüfnummer unmittelbar vor der Wirkung absichern. Gültig/gültig, neuer Start während Ersetzen und zwei verschiedene Anforderungsvorschläge als dauerhafte Browserfälle aufnehmen. Die bestehende Wiki-Sequenz kann dabei erhalten bleiben.

### F3 – Ohne eigene Leseerlaubnis übernimmt der Testersatz eigene Felder (mittel)

**Dateien und Zeilen** · `frontend/tests/browser/backend.mjs` 408–415 und 3946–3948, `frontend/tests/browser/ai-assist.test.mjs` 543–573. Vergleich mit `backend/src/main/java/taskmanager/permissions/internal/Policy.java` 27–31 und `backend/src/main/java/taskmanager/tickets/internal/TicketReaderAdapter.java` 20–29.

**Szenario und Nachweis.** Der Titel bleibt lesbar. Für `custom.location` gibt es zunächst eine ausdrückliche Erlaubnis, später wird der letzte passende Allow-Eintrag entfernt. Die direkte Probe bestätigt zuerst das Feld im Kontext. Nach dem Entzug bleibt es in einem neu gebildeten Kontext und der alte Lauf meldet `invalid: null`. Damit gilt ein nicht mehr lesbares Feld im Testersatz weiter als Quelle. Der Produktserver verlangt einen passenden Allow-Eintrag und lässt ein Deny vorgehen. Die Rückfallregel des Titels widerspricht hier Regel 4 und Abnahmekriterium 2. Das vorhandene Beispiel für den Entzug fügt ein Deny hinzu und besteht. Es erfasst den Entzug durch Entfernen einer Erlaubnis nicht.

**Vorschlag.** Im Assist-Kontext die vorhandene `field(..., 'read')`-Auswertung mit `custom.<key>` verwenden. Die positive Test-Fixture braucht eine ausdrückliche Feldregel. Fälle ohne Regel, mit Allow, mit gleichzeitigem Deny und mit entferntem letztem Allow prüfen. Die grobe Abbildung an anderen Stellen des Testersatzes kann außerhalb dieser Nachbesserung bleiben.

## Hinweise für später

### H1 – Die Übergabe beschreibt den Wiki-Aufrufweg ungenau (niedrig)

**Dateien und Zeilen** · `TODO.md` 145, `frontend/src/pages/WikiAi.tsx` 60 und 100–126.

**Szenario und Vorschlag.** Wer die Übernahme der Wiki-Überarbeitung nach der Übergabe nachvollzieht, findet dort keine Nutzung von `recheck()`. Die Komponente nutzt die gemeinsame Laufsteuerung für Start und Abbruch. „Übernehmen“ liest ein aus dem aktuellen Wiki-Entwurf zusammengesetztes Ergebnis über `readWikiAiResult()` und prüft eine eigene Nummer. Dies in der Übergabe explizit benennen, damit die passende Sequenz bei späteren Änderungen mitgeprüft wird.

## Abgleich mit TASK-141 und den fünf Regeln

| Prüfpunkt | Ergebnis |
|---|---|
| F1 · Erfolgreiches Ticket-Neuladen | Der eigene 412-Konflikt lädt das Ticket neu und löst die Prüfung aus. `useLoad` liefert beim erfolgreichen Ticketabruf ein neues Ticketobjekt. Die unabhängigen Neuladewege von Helpdesk und SLA bleiben offen, siehe F1 dieses Berichts. |
| F2 · Überlappende Prüfung und TASK-127 | Die beiden mitgelieferten Reihenfolgen mit neuerer Ablehnung bestehen. Bei gültiger neuerer Prüfung und überholten Benutzeraktionen bleiben Seiteneffekte bestehen, siehe F2. Der Wiki-Übernahmeweg bestand beide zusätzlichen Reihenfolgen. |
| F3 · Portal im Testersatz | Behoben. Die Ablehnung steht in `backend.mjs` 912–918 vor der Projektsuche und damit auch vor der Ticketsuche. Alle drei Routen liefern mit Portalkonto für vorhandenes Ticket, unbekanntes Ticket und unbekanntes Projekt je 403 `auth.forbidden`. Für interne Konten bleiben die sechs 404 mit den erwarteten Codes erhalten. |
| F4 · Leseregel und Fingerabdruck | Explizites Deny filtert das Feld heraus und ändert nachträglich den Fingerabdruck. Ohne eigene Erlaubnis greift noch der Titel, siehe F3 dieses Berichts. |
| H1 · Dauerhafte Proben | Die vier geforderten Varianten sind vorhanden und reagieren einzeln auf das Entfernen der jeweiligen Regel. Die Feldprobe prüft eine bestehende oder per Deny entzogene Sichtbarkeit. Für das Entfernen des letzten Allow siehe F3 dieses Berichts. |

## Gegenproben ohne die jeweilige Korrektur

| Gezielt zurückgenommene Änderung | Beobachtung |
|---|---|
| Auswertung des neu geladenen Ticketobjekts | Die neue 412-Probe erreicht den neuen Titel und scheitert beim Warten auf die Ungültigkeitsanzeige. |
| Nummerierung der Prüfungen | „Alt, dann neu“ scheitert beim Warten auf die neuere Ablehnung. „Neu, dann alt“ bleibt grün, da die ältere Implementierung die zuerst eintreffende Antwort beibehält. Der zweite Test sichert diese Reihenfolge ab und unterscheidet den alten Stand nicht vom PR. |
| Frühe Portalablehnung | Die Portalprobe scheitert an 404 statt 403. |
| Eigene Feldregel entfernt, anschließend Aufnahme aller eigenen Felder separat abgeschaltet | Derselbe neue Test scheitert jeweils gezielt, einmal am mitgegebenen gesperrten Feld und einmal am fehlenden lesbaren Feld. |
| Fehlende Sprache abgelehnt | Die neue Sprachprobe scheitert am erwarteten Start mit 202. |
| Vorgabe normal entfernt | Die neue Prioritätsprobe scheitert an der fehlenden Quellenzeile. |
| Prüfung des Kontakts auf eine Adresse entfernt | Die neue Kontaktprobe scheitert an der erwarteten Ablehnung mit 409. |

## Ausgeführte Prüfungen

| Prüfung | Ergebnis |
|---|---|
| `python3 scripts/validate_repository.py` und `python3 scripts/task_board.py --check` | Lokal bestanden. Die Aufgabenübersicht ist aktuell. |
| `python3 -m unittest discover -s tests -v` | Lokal ausgeführt, 112 Tests, 25 Fehlschläge, 67 Fehler, 1 übersprungen. Unter Windows scheiterten unter anderem POSIX-Shellaufrufe, fehlende ausführbare Programme, lokale Sockets und temporäre Git-Operationen. Das Jobprotokoll des geprüften Merge-Stands weist unter Linux 112 bestandene Tests aus (Repository-CI). |
| `npm run verify` | Lokal bestanden, Vertragsgenerierung, Typprüfung, 107 Unit-Tests und Produktionsbuild. |
| `ai-assist.test.mjs`, `ai-documents.test.mjs`, `ai.test.mjs`, `helpdesk.test.mjs`, `portal.test.mjs` | 82 bestanden, aufgeteilt in 21, 8, 9, 23 und 21. Der erste lokale Lauf scheiterte bei der Chromium-Navigation mit `ERR_NETWORK_ACCESS_DENIED`. Für den erfolgreichen Wiederholungslauf lieferte Playwright die unveränderten Build-Dateien direkt aus. Die Testfälle und der Anwendungscode liefen unverändert. Die Frontend-CI weist zusätzlich 348 bestandene Browsertests mit regulärem Transport aus. |
| Eigene Prüfproben | Acht gezielt scheiternde Proben belegen F1 bis F3 dieses Berichts. Fünf zusätzliche Proben für Wiki, Verwerfen, Verlassen und die erfolgreiche SLA-Prioritätsänderung bestehen. |
| Backend | Kein eigener lokaler Lauf. Das Jobprotokoll des geprüften Merge-Stands weist 803 Tests ohne Fehler, Fehlschläge oder übersprungene Tests aus (Backend-CI). |
| `git diff --check` und Prüfstand | Sauber. Die isolierte Prüfkopie wurde aus dem vorhandenen Vorgänger und den GitHub-Diffs rekonstruiert. Die Hashes der betroffenen Dateien wurden gegen den PR-Head abgeglichen. Die temporären Mutationen und die Anpassung des Browsertransports wurden zurückgenommen. |

## Empfehlung

**Nachbessern.** Vor der fachlichen Abnahme die Neuladekette für weitere Zusammenfassungsquellen schließen, überholte Aktionen vor jeder Wirkung abbrechen und eigene Felder im Assist-Testersatz nur mit passender Leseerlaubnis einbeziehen. Der bekannte Umfangsausschluss der serverseitigen Idempotenz der Bestätigung gilt gemäß DEC-174 weiter. Die fachliche Abnahme liegt bei Holger.
