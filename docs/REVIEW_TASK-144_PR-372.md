# Unabhängige technische Nachprüfung von TASK-144, PR #372

Geprüft am 30. November 2026 durch Codex, Sitzung `codex-20261130-task144-pr372`. Branch `claude/project-thread-av1na6`, Head `ce84f005fd8d1fe2a3642abd39525c9aaa0b8111`, Basis `a2179b33ebc9cda77ab743fe7938e84e5e7b5403`. Der PR war bei der Prüfung offen. Die Zeilenangaben beziehen sich auf den Head.

Maßstab waren [AGENTS.md](../AGENTS.md), [DEVELOPMENT_REVIEW.md](DEVELOPMENT_REVIEW.md), [TASK-144](../TODO.md#task-144-befunde-f1-bis-f3-und-hinweis-h1-der-codex-nachprüfung-von-task-143-beheben) mit Regeln, Kriterien und Übergabe, DEC-176 in [DECISIONS.md](../DECISIONS.md) und der [Prüfbericht zu TASK-143](REVIEW_TASK-143_PR-370.md). Der Diff betrifft Frontend, Browsertests und Dokumentation. Die serverseitige Idempotenz beim Bestätigen bleibt gemäß DEC-176 eine benannte Grenze. Alle eigenen Tests nutzten synthetische Daten ohne Aufrufe echter KI-Anbieter.

## Befunde vor der Abnahme

### F1 – Die Kopiersperre geht beim Neuaufbau der Ticketansicht verloren (mittel)

**Datei und Zeile** · `frontend/src/pages/TicketAi.tsx` 123–125 und 155–187, `frontend/src/pages/TicketPage.tsx` 67, 73–75 und 324–325.

**Szenario und Nachweis.** Ben kopiert eine Zusammenfassung. Der erste Aufruf von `writeText()` ist gestartet und wartet auf sein Ergebnis. Beim Speichern einer Ticketänderung liefert der Server 403, weil das Schreibrecht inzwischen entzogen wurde. Das lesbare Ticket bleibt offen. Der mit `refusals` gebildete React-Schlüssel erzeugt eine neue Instanz der Zusammenfassung. Ben lässt sie erneut erstellen und kann sofort wieder kopieren. In der Browserprobe sind dabei zwei Schreibvorgänge gleichzeitig offen. Derselbe Befund tritt beim Wechsel zu einem zweiten Ticket auf, weil dabei auch `TicketView` mit einem neuen Schlüssel aufgebaut wird.

Die Sperre besteht aus Zustand und Ref der jeweiligen Zusammenfassungsinstanz. Im bestehenden PR-Test „Neu zusammenfassen“ bleibt diese Instanz erhalten und der Test besteht. Die zusätzliche Probe kontrolliert zwei gleichzeitig aufgerufene Schreibvorgänge mit einem Clipboard-Ersatz. Eine umgekehrte Abschlussreihenfolge der Systemzwischenablage wurde nicht gemessen.

**Vorschlag.** Die Kopiersperre oberhalb der neu aufgebauten Ticketansicht halten und erst nach Abschluss des laufenden Schreibvorgangs freigeben. Die Gültigkeit und Meldung bleiben an den jeweiligen Lauf gebunden. Die beiden Wege über 403 und Ticketwechsel bei ausstehendem Clipboard-Promise dauerhaft prüfen.

### F2 – Eine ausstehende Anfrage kann die Prüfung bereits übernommener Quellen blockieren (mittel)

**Datei und Zeile** · `frontend/src/pages/TicketAi.tsx` 126–135 und 190–221, `frontend/src/app/hooks.ts` 26–41 und 60–68, `frontend/src/pages/TicketHelpdesk.tsx` 82 und 102–110, `frontend/src/api/client.ts` 120–141.

**Szenario und Nachweis.** Nach dem Speichern einer neuen Zuständigkeit laden Helpdesk, SLA und Portalverlauf. Der Helpdesk zeigt eine neue eingegangene Mail. Die Portalanfrage bleibt offen. Der aktuelle Lauf liefert bei direkter Abfrage bereits `ai.source_changed`. In der Browserprobe hat die Oberfläche bis zur Freigabe der Portalanfrage keine weitere Laufabfrage gestartet und zeigt die alte Vorschau unverändert. Nach Freigabe folgt genau eine Abfrage und die Vorschau verschwindet.

Die Sammelprüfung wartet auf alle drei Quellen. Für die ausstehende Anfrage gibt es in diesem Ladepfad keine Anwendungsfrist. Solange der Browser auf eine Antwort wartet und der Portalteil eingebunden bleibt, kann auch eine erfolgreich übernommene andere Quelle keine erneute Gültigkeitsprüfung auslösen. Die Vorschau trägt dabei keinen Hinweis auf die ausstehende Prüfung. Ein tatsächlicher Fehler und das Ausblenden des Portalteils räumen das Warten dagegen korrekt auf.

**Vorschlag.** Die Wartezeit für eine Gruppe von Quellenabfragen begrenzen und die Vorschau bei ausstehender Gültigkeitsprüfung entsprechend kennzeichnen. Ein festhängender Aufruf muss die Prüfung bereits übernommener Quellen freigeben. Gezielte Gegenprobe mit dauerhaft offener Portalanfrage und erfolgreicher Helpdesk-Antwort aufnehmen. Normal endende Abfragen derselben Benutzeraktion weiterhin zu einer Prüfung bündeln.

### F3 – Der Hinweis zum erneuten Kopieren erscheint vor der Gültigkeitsbestätigung (niedrig)

**Datei und Zeile** · `frontend/src/pages/TicketAi.tsx` 100–101, 164–184 und 204–221, `frontend/src/pages/assistRun.ts` 97–111, `frontend/src/i18n/de.ts` und `en.ts` je 2157.

**Szenario und Nachweis.** Der Benutzer klickt „Kopieren“. Eine Prioritätsänderung löst danach eine automatische Prüfung desselben Laufs aus. Sie wird serverseitig wegen `ai.source_changed` abgelehnt. Die Browserprobe hält diese neuere Antwort zurück und liefert zuerst das ältere Kopierergebnis. Die weiterhin sichtbare alte Vorschau zeigt bereits „Die Zusammenfassung wurde zwischendurch erneut geprüft. Bitte noch einmal kopieren.“ Der Hinweis erscheint also, bevor die Oberfläche die neuere Ablehnung verarbeitet hat. Sobald diese eintrifft, verschwinden Vorschau und Hinweis. Es erfolgt kein Clipboard-Schreibzugriff.

**Vorschlag.** Die Ablösung für den betroffenen Lauf merken und den Hinweis erst anzeigen, wenn die neueste Prüfung dieses Laufs verwendbaren Inhalt bestätigt hat. Den Fall „ältere Antwort zuerst, neuere Prüfung lehnt ab“ gezielt ergänzen. Die zwei vorhandenen Tests prüfen erst nach beiden Antworten und verwenden jeweils eine gültig bleibende Zusammenfassung.

## Hinweise für später

### H1 – Der Sperrtest prüft den deaktivierten Knopf, löst aber keinen zweiten Klick aus (niedrig)

**Datei und Zeile** · `frontend/tests/browser/ai-assist.test.mjs` 447–467.

**Szenario und Vorschlag.** Der Test löst einen Kopiervorgang aus, hält seine Prüfung zurück und prüft `isDisabled()`. Danach prüft er einen Abruf und einen Schreibvorgang. Damit belegt er die sichtbare Sperre während der Prüfung. Die zusätzliche Ref-Sperre für zwei schnell aufeinanderfolgende Ereignisse wird nicht getrennt ausgeübt. Beim nächsten Testausbau zwei unmittelbare Klickereignisse auslösen und konkret einen einzigen Laufabruf sowie einen Schreibvorgang erwarten.

## Abgleich mit den Regeln und den vorherigen Prüfungen

| Prüfpunkt | Ergebnis |
| --- | --- |
| TASK-143 F1 · Eine Prüfung nach der Aktion | „Gesehen“, Portalantwort und bestätigter Mailversand liefern je eine zusätzliche Laufabfrage. „Gesehen“ und eine erst zum Versand eingereihte Mail lassen die Zusammenfassung gültig. Die Portalantwort entwertet die Vorschau. Direkt gespeicherte Priorität mit einer bereits wartenden alten SLA-Abfrage führt ebenfalls zu einer Prüfung. |
| TASK-143 F2 · Angenommene Quellantworten und Abbruch | Die vier regressionsgeprüften Änderungen nach dem Speichern einer Zuständigkeit entwerten die Vorschau nach einer erfolgreichen Antwort. Die unabhängigen 503-Proben für Helpdesk und SLA erzeugen keine Laufabfrage. Wenn der Helpdesk fehlschlägt oder Leserechte auf Mail entfallen, wird der wartende Portalteil abgebaut. Seine später eintreffende Antwort löst keine weitere Prüfung aus. Ein erfolgreicher Prioritäts-PUT mit `replace()` zählt nicht als Ladeabschluss und die überholte SLA-Antwort bleibt wirkungslos. Eine dauerhaft ausstehende Quelle bleibt offen, siehe F2 dieses Berichts. |
| TASK-143 F2 · Beginn in der Layoutphase | Die Layoutmeldung ist im geprüften Ablauf erforderlich. Mit passivem Effekt sehen alle vier Gegenproben zur Zuständigkeitsänderung eine vorzeitige Prüfung. Die Layoutphase schreibt den Wartezustand vor der passiven Zusammenfassungsprüfung. Der Ref-Zähler liefert den aktuellen Wert bei ihrer Ausführung. |
| TASK-143 F3 · Zwischenablage und aktuelle Meldung | Innerhalb derselben Instanz greift die Sperre vom Klick über die Gültigkeitsprüfung bis zum Ende des Schreibens. Die verspätete Ablehnung nach einer jüngeren Prüfung zeigt keine alte Fehlermeldung. Ein neuer Lauf in derselben Instanz übernimmt keine alte Erfolgs- oder Fehlermeldung. Ausstehende Schreibvorgänge können über Instanzwechsel hinweg überlappen, siehe F1. |
| TASK-143 H1 · Hinweis für denselben Lauf | Beide Antwortreihenfolgen mit gültig bleibender Vorschau bestehen. Die Texte sind in DE und EN hinterlegt. Nach neuem Start oder beim Seitenwechsel erscheint kein Hinweis zum alten Lauf. „Verwerfen“ setzt den Entwurfszustand zurück und eine wartende alte Ersetzung bleibt wirkungslos. Der Hinweis während noch ausstehender Ablehnung bleibt offen, siehe F3. |
| Abnahmekriterium 2 · Ältere Tests | Die zwei alten Kopier-Reihenfolgen sinnvoll durch Sperrtest und zwei Reihenfolgen mit automatischer Ablösung ersetzt. Der Versionskonflikt 412, die überholten Antworten mit aktueller Ablehnung, Text ersetzen, Anforderung übernehmen und die Wiki-Gegenproben bestehen. Die bisherigen Rechte- und Quelltests im Testersatz bleiben grün. |

## Gegenproben ohne die jeweilige Korrektur

| Gezielte Änderung | Ergebnis |
| --- | --- |
| Warten auf ruhende Quellen entfernt | „Gesehen“ scheitert an der Zahl der Abrufe. Alle vier Fälle nach Zuständigkeitsänderung scheitern am vorzeitigen Abruf. |
| Zählen übernommener Antworten entfernt | Die zwei übernommenen Tests zu verweigerter Kunden- und Prioritätsänderung scheitern an der ausbleibenden Ungültigkeitsanzeige. |
| Beginn der Quellenabfrage passiv statt in der Layoutphase gemeldet | Alle vier Fälle nach Zuständigkeitsänderung scheitern am vorzeitigen Abruf. |
| Kopiersperre entfernt | Der Test scheitert an der erwarteten deaktivierten Schaltfläche. |
| Prüfung nach abgeschlossenem Schreiben entfernt | Der Test der verspäteten Ablehnung scheitert am fehlenden Hinweis. Der Test mit neuem Lauf scheitert an der veralteten Erfolgsmeldung. |
| Hinweis ausgeblendet | Beide Tests zur Ablösung durch eine automatische Prüfung scheitern am fehlenden Hinweis. |

## Ausgeführte Prüfungen

| Prüfung | Ergebnis |
| --- | --- |
| `python3 scripts/validate_repository.py` und `python3 scripts/task_board.py --check` | Lokal bestanden. |
| `python3 -m unittest discover -s tests -v` | Lokal unter Windows ausgeführt, 112 Tests, 25 Fehlschläge, 67 Fehler und ein übersprungener Test, unter anderem bei POSIX-Shellwerkzeugen, lokalen Sockets und temporären Git-Vorgängen. Der Linux-Job des PRs meldet 112 bestandene Tests (Repository-CI). |
| `npm run verify` | Lokal bestanden, inklusive Vertragsgenerierung, Typprüfung, 107 Unit-Tests und Produktionsbuild. |
| ai-assist, ai-documents, ai, helpdesk, portal, sla, requirements, app, wiki | Lokal 205 bestanden (37, 10, 9, 23, 21, 8, 24, 31, 42). Die direkte Chromium-Navigation wurde lokal mit `ERR_NETWORK_ACCESS_DENIED` blockiert. Für die Wiederholung hat Playwright die unveränderten Build-Dateien direkt ausgeliefert. Der Frontend-Job meldet 366 bestandene Browsertests mit regulärem Transport (Frontend-CI). |
| Zusätzliche Proben und Mutationen | Vier gezielte Fehlerproben belegen F1 bis F3. Elf weitere Nachprüfungen bestehen. Zehn neue PR-Tests und zwei übernommene Tests von TASK-143 reagieren auf das gezielte Entfernen der jeweiligen Korrektur. |
| Backend | Kein eigener lokaler Lauf. Der PR-Job meldet 803 bestandene Tests mit PostgreSQL (Backend-CI). |
| Prüfstand und `git diff --check` | Isolierte Kopie aus dem geprüften Vorgänger und den GitHub-Patches zu #371 und #372. Alle 15 berührten Dateien stimmen mit den Blob-Hashes am PR-Head überein. Der Ergebnis-Diff ist frei von Whitespace-Fehlern. |

## Empfehlung

**Nachbessern.** Die Kopiersperre muss über den Neuaufbau der Ticketansicht hinweg gelten. Eine ausstehende Quellenanfrage braucht einen begrenzten Wartezustand, und der Hinweis zum erneuten Kopieren braucht eine erfolgreiche Bestätigung des aktuellen Laufs. Die fachliche Abnahme liegt bei Holger.
