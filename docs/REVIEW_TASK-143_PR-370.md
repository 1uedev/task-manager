# Unabhängige technische Nachprüfung von TASK-143, PR #370

Geprüft am 30. November 2026 durch Codex, Sitzung `codex-20261130-task143-pr370`. Ergebnisbranch `claude/project-thread-av1na6`, Head `8bb569eb146fd30656ed98f0300dda6dde4b9c47`, Basis `66b15e543d56bddc1847ee9f13b10b5dfcafb607`, Merge auf main `bb24faeaf9ada638281280c317836dc605eff010`. Die Zeilenangaben beziehen sich auf den PR-Head.

Maßstab waren die vier Regeln, drei Abnahmekriterien und die Übergabe von [TASK-143](../TODO.md#task-143-befunde-f1-bis-f3-und-hinweis-h1-der-codex-nachprüfung-von-task-142-beheben), DEC-175 in [DECISIONS.md](../DECISIONS.md), die [Nachprüfung von TASK-142](REVIEW_TASK-142_PR-368.md), [AGENTS.md](../AGENTS.md) und [DEVELOPMENT_REVIEW.md](DEVELOPMENT_REVIEW.md). Der Diff enthält ausschließlich Dokumentation, Frontend und Browsertests einschließlich ihres Testersatzes. Alle eigenen Prüfungen nutzten synthetische Daten. Es gab keine Aufrufe echter KI-Anbieter.

## Befunde vor der Abnahme

### F1 – „Gesehen“ fragt die angezeigte Zusammenfassung zweimal ab (mittel)

**Datei und Zeile** · `frontend/src/pages/TicketHelpdesk.tsx` 75–93 und 219–223, `frontend/src/pages/TicketPage.tsx` 321–325, `frontend/src/pages/TicketAi.tsx` 112–118.

**Szenario und Nachweis.** Ben erstellt eine Zusammenfassung und markiert eine bereits darin berücksichtigte Kundenmail als „Gesehen“. Der Browser lädt die Helpdesk-Daten einmal neu und fragt den KI-Lauf zweimal zusätzlich ab. Die Zusammenfassung bleibt gültig, weil der Gesehen-Status ihren Quelleninhalt nicht ändert. Die erste Abfrage kommt aus `onChanged()`, das die Änderungsrunde sofort erhöht. Die zweite kommt aus `onReloaded()`, sobald der Helpdesk neu geladen ist. Portalantwort und Mailversand kombinieren dieselben beiden Rückrufe. Die PR-Tests zur abgelehnten Änderung laufen nur über `reload()` und decken diesen Doppelpfad nicht ab.

**Vorschlag.** Das Neuladen der Historie von der Gültigkeitsprüfung trennen. Bei Aktionen mit anschließendem Helpdesk-Neuladen die Zusammenfassung einmal beim erfolgreichen Abschluss prüfen. Einen eigenen Pfad für direkt übernommene Speichervorgänge beibehalten und „Gesehen“ als Regression mit gültig bleibender Zusammenfassung prüfen.

### F2 – Ein erfolgreicher Ladevorgang kann neue Quellen anzeigen, während die alte Zusammenfassung sichtbar bleibt (mittel)

**Datei und Zeile** · `frontend/src/app/hooks.ts` 17–29 und 36–48, `frontend/src/pages/TicketHelpdesk.tsx` 33–34 und 82–104, `frontend/src/pages/TicketSla.tsx` 32–33, `frontend/src/pages/TicketPage.tsx` 64–69 und 321–325.

**Szenario und Nachweis.** Ben ändert die Zuständigkeit eines Tickets. Die Zuständigkeit gehört zu keiner Quelle der Zusammenfassung. Die Seite erhöht `round`, der erste Laufabruf bestätigt die bestehende Vorschau. Die Browsertests halten die parallel gestartete Quellenabfrage bis nach dieser Bestätigung zurück. Danach kommt in separaten Durchläufen eine neue Mail, ein neuer Portalbeitrag oder eine neue SLA-Priorität hinzu, oder eine bislang wartende Mailantwort erhält den Status „Gesendet“. Die verzögerte Abfrage liefert die neue Quelle und die Ticketseite zeigt sie an. Die direkte Laufabfrage liefert in allen vier Fällen bereits `ai.source_changed`. Der Browser hat weiterhin nur den einen zusätzlichen Laufabruf aus dem Speichern ausgeführt und zeigt die alte Vorschau.

**Ursache.** `useLoad` lädt bei einer neuen Abhängigkeit wie `round` erfolgreich neu. `useReloadNotice` wartet ausschließlich nach einem Aufruf seiner eigenen `reload()`-Funktion auf ein Ergebnis. Der Portalverlauf hat einen weiteren eigenen Ladevorgang ohne Meldung. Gesendete Antworten kommen über die Helpdesk-Daten herein und gehören erst mit Status `sent` zur Zusammenfassung. Anhänge sind keine eigene Zusammenfassungsquelle (Quellenbildung im Server).

**Vorschlag.** Den erfolgreich übernommenen Antwortstand von Helpdesk, SLA und Portalverlauf als Auslöser verwenden. Die Meldung am aktuellen Ladevorgang festmachen, damit Fehler, überholte Antworten und `replace()` nicht als erfolgreiche Neuladungen zählen. Die Gültigkeitsabfrage an den Eingang der neuen Quellen koppeln und mit der Korrektur von F1 Doppelabfragen vermeiden.

### F3 – Ein älterer Zwischenablagezugriff kann nach einer neueren Prüfung noch die Anzeige ändern (mittel)

**Datei und Zeile** · `frontend/src/pages/TicketAi.tsx` 138–149, `frontend/src/pages/assistRun.ts` 93–107 und 116–119.

**Szenario und Nachweis.** Zwei Gültigkeitsprüfungen antworten nacheinander. Die erste ist beim Aufruf von `writeText()` aktuell, ihr Promise bleibt aber offen. Die zweite ist ebenfalls gültig, ihr Schreibvorgang endet erfolgreich und die Oberfläche meldet „Die Zusammenfassung ist in der Zwischenablage“. Schlägt der erste Schreibvorgang danach fehl, überschreibt sein `catch` die aktuelle Erfolgsmeldung. Die Browserprobe mit steuerbarem Clipboard-Ersatz beobachtet genau diesen Wechsel. Eine zweite Probe erzeugt inzwischen einen neuen KI-Lauf und gibt die beiden Schreibvorgänge in umgekehrter Reihenfolge frei. Im Ersatz überschreibt dann der alte Text den neuen. Das Verhalten der Systemzwischenablage bei dieser Reihenfolge wurde nicht gemessen. `writeText()` liefert ein Promise und bietet dem Aufrufer keinen Abbruchparameter (Clipboard API, writeText).

**Vorschlag.** Den Prüfbeleg bis zum Abschluss des Schreibvorgangs behalten. Vor der Erfolgs- und Fehlermeldung erneut `valid()` auswerten. Gleichzeitig laufende Clipboard-Schreibvorgänge verhindern. Die verspätete Ablehnung mit zwei getrennten Zusagen prüfen. Ein Schutz nur um die Meldung löst den überlappenden Schreibzugriff nicht.

## Hinweise für später

### H1 – Eine automatische Gültigkeitsprüfung kann einen einzelnen Kopierklick still ablösen (niedrig)

**Datei und Zeile** · `frontend/src/pages/TicketAi.tsx` 112–118 und 138–143, `frontend/src/pages/assistRun.ts` 93–107.

**Szenario und Vorschlag.** Während „Kopieren“ auf den Server wartet, beginnt nach einer Quellenmeldung eine neue automatische Prüfung. Sie kann die Vorschau unverändert bestätigen. Der einzelne Kopierklick endet dann ohne sichtbare Rückmeldung und ohne Zwischenablagezugriff. Bei zwei absichtlich ausgelösten Kopier- oder Übernahmeaktionen ist das stille Ende der älteren Aktion vertretbar, weil die neuere Aktion die Anzeige bestimmt. Für einen einzelnen Klick, den eine automatische Prüfung ablöst, kann die Oberfläche später einen kurzen Hinweis zum erneuten Auslösen geben.

## Abgleich mit TASK-142 und TASK-143

| Prüfpunkt | Ergebnis |
| --- | --- |
| F1 · Erfolgreiches und gescheitertes Neuladen | Die abgelehnte Kundenänderung und die abgelehnte Prioritätsänderung mit anschließendem erfolgreichen Neuladen lösen jeweils genau eine weitere Laufabfrage aus. Zwei zusätzliche Browserproben mit 503 beim Neuladen lösen keine aus. Beim „Gesehen“-Ablauf folgen zwei Abfragen. Abhängigkeitsgetriebene Ladevorgänge können einen neuen Quellenstand ohne nachgelagerte Abfrage anzeigen. Siehe F1 und F2. |
| F2 · Überholte Antwort und synchrone Wirkung | Beide Antwortreihenfolgen mit zwei gültigen Prüfungen bestehen. Eine verspätete Prüfung nach neuem Start, nach „Verwerfen“ mit `reset()` oder nach Navigation führt die alte Aktion nicht aus. Bei späterer Antwort prüft `recheck()` sowohl Lauf- als auch Prüfnummer und liefert `overtaken`. Liegt das Ergebnis bereits als `checked` vor, prüft `valid()` denselben Stand unmittelbar vor der Wirkung. Bei Textübernahme und Editorübergabe liegt zwischen Prüfung und Wirkung kein asynchroner Schritt. Im Kopierpfad bleibt die Fortsetzung nach `await` offen. Siehe F3. |
| F3 · Eigene Felder | Bestanden. `customFieldReadable` in `frontend/tests/browser/backend.mjs` 408–410 nutzt `field()` 209–213. Genau wie `Policy.field` 27–31 und `matches` 50 verlangt es einen passenden Lese-Allow und behandelt jedes passende Deny als vorrangig. Die direkte Prüfreihe bestätigt neun Kombinationen, darunter globaler Allow mit Projekt-Deny, Projekt-Allow mit globalem Deny und Deny aus einem anderen Projekt. Schreibregeln und gleichnamige Anforderungsfelder geben keine Ticketfelder frei. |
| H1 · Wiki-Übernahme | Behoben. Die Übergabe in TODO.md 175 benennt `readWikiAiResult()` und die eigene Nummer `round` in `WikiAi.tsx` 102–119 zutreffend. Die beiden zusätzlichen Wiki-Proben mit überholter gültiger und neuerer ablehnender Antwort sind grün. |
| A11 · Serverbestätigung | Serverseitige Idempotenz bleibt gemäß DEC-175 eine benannte Grenze. |

## Gegenproben ohne die jeweilige Korrektur

| Gezielt veränderter Stand | Ergebnis |
| --- | --- |
| Meldung des erfolgreichen Neuladens unterdrückt | Beide neuen Tests zur abgelehnten Kunden- und Prioritätsänderung scheitern an der erwarteten Ungültigkeitsanzeige. |
| Verhalten von TASK-142 im neuen Rückgabetyp nachgebildet | Alle sechs neuen Tests zu überholten Aktionen scheitern am erwarteten Effekt. Betroffen sind zweimal Kopieren, zweimal Entwurf ersetzen und zweimal Vorschlag übernehmen. |
| Alte Rückfallregel auf das Titelfeld wiederhergestellt | Die Probe ohne eigene Regel und die Probe nach Entfernen des letzten Allow scheitern. Der nachträgliche Deny besteht weiterhin, weil bereits die alte Regel Deny ausgewertet hat. |
| Deny-Auswertung entfernt oder Einbeziehen erlaubter Felder unterdrückt | Die jeweils zugehörigen Assertions scheitern. Damit sichert auch der ältere Test „Deny nachträglich hinzufügen“ seine eigene Regel ab. |
| Übernommene Proben von TASK-142 | Versionskonflikt 412, beide Antwortreihenfolgen mit neuerer Ablehnung, Portal-403 vor der Objektsuche sowie Sprache, Standardpriorität und Kontakt ohne Adresse bestehen im PR-Stand. Die Feldproben wurden erweitert und auf die passenden Regeln geprüft. |

## Ausgeführte Prüfungen

| Prüfung | Ergebnis |
| --- | --- |
| `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check` | Lokal bestanden. |
| `python3 -m unittest discover -s tests -v` | Lokal ausgeführt. Unter Windows 112 Tests, 25 Fehlschläge, 67 Fehler und 1 übersprungener Test, unter anderem bei Shellaktionen, lokalen Sockets und temporären Git-Operationen. Dieselbe Suite besteht mit 112 Tests im Linux-Job des PRs (Repository-CI). |
| `npm run verify` | Lokal bestanden. Vertragsgenerierung, Typprüfung, 107 Unit-Tests und Produktionsbuild. |
| `ai-assist.test.mjs`, `ai-documents.test.mjs`, `ai.test.mjs`, `helpdesk.test.mjs`, `portal.test.mjs`, `sla.test.mjs`, `requirements.test.mjs`, `app.test.mjs` und `wiki.test.mjs` | Lokal 197 bestanden (29, 10, 9, 23, 21, 8, 24, 31, 42). Die erste lokale Chromium-Navigation scheiterte mit `ERR_NETWORK_ACCESS_DENIED`. Für den Wiederholungslauf hat Playwright die unveränderten Build-Dateien direkt ausgeliefert. Der Frontend-Job meldet 358 bestandene Browsertests mit regulärem Transport (Frontend-CI). |
| Zusätzliche Prüfproben | Sieben gezielte Fehlerproben belegen F1 bis F3 dieses Berichts. Die zwei fehlgeschlagenen Neuladungen, die Feldregelmatrix, Verwerfen, Seitenwechsel und beide Wiki-Antwortreihenfolgen bestehen ihre jeweiligen Sollprüfungen. |
| Backend | Kein eigener lokaler Lauf. Der Backend-Job des PRs meldet 803 bestandene Tests mit PostgreSQL (Backend-CI). |
| Prüfstand und `git diff --check` | Der GitHub-Host war per lokalem Git nicht erreichbar. Die isolierte Prüfkopie wurde aus dem verifizierten Vorgänger und den GitHub-Patches für #369 und #370 rekonstruiert. Alle 16 betroffenen Dateien wurden gegen die Blob-Hashes des PR-Heads abgeglichen. Der Ergebnis-Diff ist frei von Whitespace-Fehlern. |

## Empfehlung

**Nachbessern.** Die Zusammenfassung muss nach tatsächlich übernommenen Quellenständen genau einmal geprüft werden. Gleichzeitig laufende Kopiervorgänge brauchen eine eindeutige Reihenfolge, und die Rückmeldung muss zur aktuellen Aktion gehören. Die eigenen Feldregeln und die korrigierte Wiki-Übergabe erfüllen den Prüfauftrag. Holger entscheidet über die fachliche Abnahme.
