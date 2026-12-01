# Unabhängige technische Nachprüfung von TASK-145, PR #374

Geprüft am 1. Dezember 2026 in der Sitzung `codex-20261201-task145-pr374`. Ergebnisbranch `claude/project-thread-av1na6`, Head `2573b1ec1c6b21af385b987f87a0be3452d53185`, Basis `979a9f2e87b59924ada1cdd3f982559abf4f5cd6`. Der PR war bereits gemergt. Der Merge-Commit `24026794ea8b16807bba1446dc4e86df620fadcc` enthält denselben Ergebnis-Diff. Die Zeilenangaben beziehen sich auf den PR-Head. [PR #374](https://github.com/1uedev/task-manager/pull/374)

Maßstab waren die Repository-Vorgaben, die vier Regeln und Abnahmekriterien in TASK-145, DEC-177 und der Prüfbericht zu TASK-144. Der Code-Diff betrifft das Frontend. Im Backend ist nur der Absatz „Zusammenfassung (Regel 1)“ im README geändert. Alle Browserproben liefen mit dem synthetischen Test-Backend und der simulierten Zwischenablage in den entsprechenden Kopierfällen. Echte KI-Anbieter wurden bei der Prüfung nicht aufgerufen. [AGENTS.md](../AGENTS.md) · [DEVELOPMENT_REVIEW.md](DEVELOPMENT_REVIEW.md) · [TASK-145](../TODO.md#task-145-befunde-f1-bis-f3-und-hinweis-h1-der-codex-nachprüfung-von-task-144-beheben) · [DEC-177](../DECISIONS.md) · [Bericht zu TASK-144](REVIEW_TASK-144_PR-372.md)

## Befunde vor der Abnahme

### F1 – Eine späte Kopie erhält nach einer Ablehnung doch den Hinweis zum erneuten Kopieren

**Datei und Zeile.** `frontend/src/pages/TicketAi.tsx` 141–144, 192–216 und 251–266. Die vorhandenen Tests in `frontend/tests/browser/ai-assist.test.mjs` 1165–1214 beenden die ursprüngliche Kopie vor der erneuten Bestätigung.

**Szenario und Nachweis.** Ben klickt „Kopieren“. Die Prüfantwort dieses Kopierens bleibt offen. Ben setzt die Priorität von „Normal“ auf „Hoch“. Die automatische Prüfung lehnt die Zusammenfassung mit `ai.source_changed` ab. Ben setzt die Priorität auf „Normal“ zurück. Eine weitere Prüfung bestätigt denselben Lauf, die Vorschau erscheint wieder. Erst jetzt trifft die alte Kopierprüfantwort ein. Die Seite zeigt „Bitte noch einmal kopieren“, obwohl die Ablehnung für diesen Kopierversuch laut Regel 3 endgültig sein soll. In der Browserprobe erfolgte dabei kein Clipboard-Schreibzugriff. Eine zweite Browserprobe zeigt denselben Hinweis, wenn zuerst die Kopierprüfung erfolgreich endet, stattdessen der gestartete Clipboard-Schreibvorgang offen bleibt und erst nach Ablehnung und späterer Bestätigung scheitert.

Die Ablehnung leert `hintFor` und blendet einen vorhandenen Hinweis aus. Danach kann die Bestätigung `newest` wieder auf `usable` setzen. Wenn der alte Kopiervorgang anschließend fortgesetzt wird, liest `hintAfterNewest` diesen aktuellen Wert. Der Code speichert für diesen Kopierversuch keine Ablehnung, die über weitere Prüfungen hinweg gilt.

**Vorschlag.** Die Ablehnung bei Verarbeitung der jeweils aktuellen Prüfantwort für den betroffenen Kopierversuch desselben Laufs festhalten. Jede spätere Fortsetzung dieses Kopierversuchs muss die Ablehnung berücksichtigen. Neue Kopierversuche und neue Läufe bekommen einen eigenen Zustand. Beide Reihenfolgen mit erst nach der erneuten Bestätigung endender Kopie als Regressionstests ergänzen.

## Hinweise für später

### H1 – Die Browsertests sichern die Obergrenze von fünf Sekunden nur grob ab

**Datei und Zeile.** `frontend/tests/browser/ai-assist.test.mjs` 268–274 und 1138–1151. Der Produktwert steht in `frontend/src/pages/TicketAi.tsx` 101.

**Szenario und Nachweis.** Die Tests erwarten nach drei Sekunden noch keinen Abruf und warten anschließend bis zu etwa fünf weitere Sekunden. Die zusätzliche Zeitprüfung verlangt lediglich mindestens vier Sekunden. Eine Verlängerung der Wartezeit von 5.000 auf 6.500 Millisekunden lässt beide Tests bestehen. Die Gegenprobe mit vollständig entfernter Prüfung am Fristende lässt beide Tests scheitern.

**Vorschlag.** Den Browserzeitgeber kontrollieren und den Zeitpunkt an der ersten ungeprüften Änderung messen. Direkt vor Ablauf darf keine Gültigkeitsabfrage begonnen haben. Bei 5.000 Millisekunden muss genau eine beginnen, während die Portalanfrage weiter offen bleibt.

## Abgleich mit den Regeln, Kriterien und der Übergabe

| Übergabe | Ergebnis |
| --- | --- |
| 1–2 · Regel 1 und TASK-144 F1 | Die Seitensperre in `clipboard.ts` greift synchron unmittelbar vor `writeText` und reicht bis zur Auflösung oder Ablehnung des Schreib-Promises. Fehler und eine fehlende Clipboard-API geben sie frei. Die Browserfälle mit 403, Ticketwechsel und wartender Prüfung beim Neuaufbau bestehen. Eine eigene Probe wechselt bei offenem Ticket-Schreiben zur Anforderung, hält deren Kopierknopf bis zur Ablehnung des alten Schreibens gesperrt und schreibt anschließend den Vorschlag. Das gemessene Maximum ist ein gleichzeitig offenes Schreiben. Die Sperre nur für das Schreiben entspricht Regel 1. Die Kopierprüfung sperrt lokal, ohne die neue Ansicht zu blockieren. |
| 3–4 · Regel 2 und TASK-144 F2 | Eine festhängende Portalanfrage hindert die Prüfung nach der Fünf-Sekunden-Frist nicht. Die verspätete Übernahme löst genau eine weitere Prüfung aus. Nach 503 bleibt sie aus. Normal endende Quellenabfragen bleiben im Prüffall „Gesehen“ und bei den vier übernommenen Fällen zur Zuständigkeitsänderung gebündelt. Die Kennzeichnung steht in DE und EN bereit. Eine eigene Probe mit weiterhin gültiger Vorschau bestätigt, dass die Markierung bis zur Antwort der aktuellen Prüfung sichtbar bleibt und nach deren Antwort auch bei weiter offener Portalanfrage endet. Bei einer verspätet übernommenen Antwort erscheint sie bis zu deren neuer Prüfung erneut. Das entspricht Regel 2 und dem Backend-README. Übergabepunkt 3 formuliert hier mit „keine Quelle mehr erwartet“ strenger. Verlassen der Seite, Neustart, Abbruch des neuen Laufs und 503 beim Lesen des Laufs hinterlassen in den zusätzlichen Browserproben keine alte Markierung. |
| 5–6 · Regel 3 und TASK-144 F3 | Beide gelieferten Antwortreihenfolgen mit Ablehnung bestehen. Die gültig bleibenden Fälle zeigen den Hinweis erst nach Bestätigung und verbergen ihn bei einer weiteren laufenden Prüfung. Erfolgt die Ablehnung und danach die erneute Bestätigung, während die ursprüngliche Kopie weiter wartet, kann der Hinweis wieder auftauchen. Siehe F1 dieses Berichts. |
| 7 · Regel 4 und TASK-144 H1 | Der Test ruft zweimal `button.click()` im selben `evaluate` auf. Ein zusätzlicher Ereignislistener misst bei beiden Klicks `disabled === false`. Mit Kopiersperre gibt es genau einen Laufabruf und einen Schreibvorgang. Ohne die Prüfung von `copyingNow` gibt es zwei Laufabrufe, und der Test scheitert. Der ältere Test „a new summary while the old one is written …“ wartet jetzt per `click({ trial: true })` auf den Kopierknopf selbst. Ohne Prüfung nach Ende des Schreibens scheitert er an der alten Kopiermeldung. Auch der Nachbartest zur verspäteten Schreibablehnung reagiert auf diese Gegenprobe. |
| 8 · Gegenproben und Abnahmekriterium 1 | Die neuen PR-Tests reagieren auf die gezielte Entfernung ihrer jeweiligen Korrektur. Die vorhandenen F3-Tests beenden die Erstkopie in beiden Reihenfolgen vor der Wiederbestätigung. Für die spätere Erstkopie zeigen beide unabhängigen Proben F1. Abnahmekriterium 1 bleibt deshalb offen. |
| 9 · Abnahmekriterien 2 und 3 | Die Vorgängertests zu Versionskonflikt 412, überholten Antworten, Feldrechten im Testersatz, Quellübernahme, Text ersetzen, Anforderung übernehmen und Wiki sind grün. Die ausgeführten Frontend-Läufe und die Repository-Prüfungen sind unten aufgeführt. Der Linux-CI-Job des PRs ist grün. |
| 10 · Grenzen | Die serverseitige Idempotenz der Bestätigung bleibt die dokumentierte Grenze von A11. Die Seitensperre umfasst Schreibvorgänge der KI-Unterstützung innerhalb derselben Anwendungsseite. Browser-eigenes Kopieren liegt außerhalb dieses Mechanismus. Die Wartefrist der Oberfläche ist fest. |

## Gegenproben ohne die jeweilige Korrektur

| Gezielte Änderung | Beobachtung |
| --- | --- |
| Seitensperre für die Zusammenfassung bzw. Anforderung umgangen | Die Fälle mit 403 und Ticketwechsel scheitern an der erwarteten Sperre. Der Vorschlagstest scheitert an der erwarteten Sperre der Kopierknöpfe. |
| Zweites Schreiben zugelassen bzw. Freigabe bei Fehler entfernt | Der jeweilige Unit-Test scheitert. |
| Prüfung am Fristende entfernt | Beide Portaltests scheitern am ausbleibenden Laufabruf. |
| Kennzeichnung entfernt | Neun von elf ausgewählten Tests scheitern. Die Fälle prüfen die Kennzeichnung beim Warten auf die Quelle, bei den vier Zuständigkeitsänderungen, bei den zwei Fällen zum erneuten Kopierhinweis und beim Eintreffen der älteren Antwort vor der Ablehnung. |
| Sofortigen Hinweis zugelassen bzw. Anzeige während der Kennzeichnung zugelassen | Die sofortige Meldung lässt den Ablehnungsfall „neu dann alt“ scheitern. Die sichtbare Meldung während des Wartens lässt beide übernommenen Fälle mit gültiger Zusammenfassung scheitern. Wenn beide Teile der F3-Korrektur entfernt sind, scheitern beide neuen Ablehnungsfälle. |
| Eigene Kopiersperre entfernt bzw. Überholen beim Verlassen entfernt | Der Doppelklicktest bzw. der Test der beim Neuaufbau wartenden Kopierprüfung scheitert. |
| Ablehnung für den betreffenden Kopierversuch in einer isolierten Testvariante festgehalten | Beide unabhängigen Proben zu F1 bestehen. |

## Ausgeführte Prüfungen

| Prüfung | Ergebnis |
| --- | --- |
| `python3 scripts/validate_repository.py`, `python3 scripts/task_board.py --check` | Lokal bestanden. |
| `python3 -m unittest discover -s tests -v` | Lokal unter Windows ausgeführt. 112 Tests, 25 Fehlschläge, 67 Fehler und ein übersprungener Test. Der lokale Lauf scheitert unter anderem an blockierten Bash-Aufrufen, temporären Git-Operationen und lokalen Sockets. Der entsprechende Schritt im Linux-Job zum geprüften PR war erfolgreich. [Repository-CI](https://github.com/1uedev/task-manager/actions/runs/46492818750/job/142109663258) |
| `npm run verify` | Lokal bestanden, einschließlich Vertragsgenerierung, Typprüfung, 109 Unit-Tests und Produktionsbuild. |
| Browsertests `ai-assist`, `ai-documents`, `ai`, `helpdesk`, `portal`, `sla`, `requirements`, `app`, `wiki` | Lokal 213 bestanden (44, 11, 9, 23, 21, 8, 24, 31, 42). Die reguläre Chromium-Navigation zu localhost wurde lokal mit `ERR_NETWORK_ACCESS_DENIED` blockiert. Playwright hat die unveränderten Build-Dateien deshalb direkt ausgeliefert. Der reguläre Browser-Schritt in GitHub CI war erfolgreich. [Frontend-CI](https://github.com/1uedev/task-manager/actions/runs/46492818779/job/142109661061) |
| Unabhängige Browserproben | Fünf zusätzliche Proben zu Sperre, Frist, Seitenwechsel, Lesefehler, Neustart und Abbruch bestanden. Zwei zusätzliche Antwortreihenfolgen reproduzieren F1. |
| Prüfstand und Whitespace | Isolierte Kopie aus dem geprüften Vorgänger und GitHub-Blobs. Die Hashes der 19 übernommenen Head-Dateien und der acht betroffenen Dateien der PR-Basis stimmen mit GitHub überein. Der PR-Patch lässt sich vorwärts und rückwärts prüfen. `git apply --check --whitespace=error` ist grün. |

## Empfehlung

**Nachbessern.** Eine Ablehnung muss den Hinweis für denselben Kopierversuch auch dann ausschließen, wenn der Lauf später wieder gültig ist und die ursprüngliche Kopie erst danach endet. Beide Reihenfolgen sind reproduzierbar. Die fachliche Abnahme liegt bei Holger.
