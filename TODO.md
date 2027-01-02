# Zentrale offene Aufgaben

Stand 18. Oktober 2026 · Planung, Repository-Infrastruktur und Frontend-Grundfläche (TASK-023)

Diese Datei enthält den gemeinsamen Arbeitsstand aller beauftragten KI-Sitzungen. Status und Zuständigkeit werden gemäß [AGENTS.md](AGENTS.md) koordiniert. Eine Aufgabe kann mehrere Anforderungen konkretisieren. Ein offener Entwurf gilt nicht als fachlich abgenommen.

Repository: [1uedev/task-manager](https://github.com/1uedev/task-manager). Maßgeblich ist diese Datei auf main. TASK-013 richtet die Arbeitsumgebung ein. Die übergreifende Koordination liegt bei Holger oder einer ausdrücklich von ihm benannten Sitzung. Aufgaben werden über einen reservierenden Pull Request vergeben; siehe docs/AI_WORKFLOW.md. GitHub Issues sind Diskussions- und Einstiegspunkte, keine zweite Aufgabenquelle.

Am 28. Oktober 2026 hat Holger alle bis dahin zur Prüfung stehenden Aufgaben abgenommen, darunter TASK-001 bis TASK-021; sie stehen in [DONE.md](DONE.md). Neue Aufgaben brauchen weiterhin einen eigenen Auftrag und eine Reservierung.

<!-- TASK-BOARD:START -->
## Aufgabenübersicht

Automatisch aus den Aufgabeneinträgen weiter unten erzeugt. Maßgeblich ist TODO.md auf main; eine lokale Kopie kann veraltet sein. Aktualisieren: `python3 scripts/task_board.py --write`.

| Kategorie | Anzahl | Bedeutung |
|---|---:|---|
| Frei und bearbeitbar (OFFEN) | 0 | Zur Reservierung verfügbar; Auftrag und Abhängigkeiten im Detail prüfen. |
| Durch eine KI reserviert (IN ARBEIT) | 0 | Für andere Sitzungen gesperrt; eingetragene Sitzung bearbeitet die Aufgabe. |
| Blockiert (BLOCKIERT) | 2 | Nicht beginnen; Freigabe oder Voraussetzung fehlt. Ein vorhandener Besitzer bleibt zuständig. |
| Zur Prüfung bereit (BEREIT ZUR PRÜFUNG) | 2 | Ergebnis liegt vor; keine freie Entwicklungsaufgabe und noch nicht abgenommen. |

Eine Reservierung gilt nach dem Merge des Claim-PRs. Sie ist eine koordinierte Zuständigkeit, keine technische Dateisperre und kein Nachweis, dass eine KI gerade läuft. Sie verfällt nicht automatisch. [Verfahren](docs/AI_WORKFLOW.md).

### Frei und bearbeitbar – OFFEN

Derzeit keine Aufgaben in dieser Kategorie.

### Durch eine KI reserviert – IN ARBEIT

Derzeit keine Aufgaben in dieser Kategorie.

### Blockiert – BLOCKIERT

| Aufgabe | Titel | Zuständige Sitzung | Aktualisiert |
|---|---|---|---|
| [TASK-128](#task-128-ki-prüfsatz-demo-lauf-gegen-echte-anbieter-und-betriebsdokumentation-a16-teil-4) | KI Prüfsatz, Demo, Lauf gegen echte Anbieter und Betriebsdokumentation (A16 Teil 4) | claude-20261117-ai-01 | 2026-11-17 |
| [TASK-151](#task-151-laufzeit-der-suchprojektion-bei-langen-folgen-großer-sigma-begrenzen) | Laufzeit der Suchprojektion bei langen Folgen großer Sigma begrenzen | — | 2026-12-03 |

### Zur Prüfung bereit – BEREIT ZUR PRÜFUNG

| Aufgabe | Titel | Zuständige Sitzung | Aktualisiert |
|---|---|---|---|
| [TASK-197](#task-197-portalbeiträge-ohne-zuständigkeit-in-neue-kundenantworten-zeigen) | Portalbeiträge ohne Zuständigkeit in „Neue Kundenantworten“ zeigen | claude-20261231-portalanswers-01 | 2027-01-01 |
| [TASK-200](#task-200-titel-archivierter-wikiseiten-im-ticket-nur-mit-veröffentlichungsrecht-zeigen) | Titel archivierter Wikiseiten im Ticket nur mit Veröffentlichungsrecht zeigen | claude-20261231-wikititle-01 | 2026-12-31 |

Abhängigkeiten, Arbeitsstand und nächster Schritt stehen im verlinkten Aufgabeneintrag. Abgenommene Ergebnisse stehen in [DONE.md](DONE.md).
<!-- TASK-BOARD:END -->

## Neue Aufgaben und Übergaben

Neue Aufgaben verwenden die nächste freie TASK-ID. Pflichtangaben sind Status, verantwortliche Sitzung oder unbesetzt, Aktualisierungsdatum, REQ-Bezug, Abhängigkeiten, Arbeitsstand oder Branch, Umfang, Abnahmekriterien und nächster Schritt. Bei Blockaden Ursache und benötigte Entscheidung ergänzen. Statusänderungen dürfen keine ausgeführten Prüfungen oder Freigaben erfinden.

## Vorgemerkte Entwicklung nach gesonderter Beauftragung

Die folgenden Aufgaben wurden in TASK-020 vorgemerkt. DEC-054 beauftragte TASK-021 als isolierten Nachweis, DEC-055 die Backendgrundlage aus TASK-022, DEC-056 die React-Grundfläche aus TASK-023 und DEC-057 das Berechtigungsmodul aus TASK-025; die weiteren Implementierungsaufgaben bleiben Vorschläge, keine laufenden Aufträge. **BLOCKIERT** bedeutet: Implementierung noch nicht beauftragt und jeweils genannte Entscheidungen/Abhängigkeiten noch nicht erfüllt. TASK-024 ist inzwischen durch Claim-PR #73 für claude-20261018-identity-01 reserviert; TASK-026 bis TASK-031 haben weiterhin keinen Besitzer oder Arbeitsbranch. Nach ausdrücklicher Freigabe hebt die Koordination den passenden Blocker auf; dann gilt die normale Claim-PR-Regel. Umfang, Detailverträge und Folgeabhängigkeiten sind vor der Reservierung gegen die tatsächliche Entscheidung zu prüfen. Ein Merge allein ersetzt keine Abnahme.

## TASK-200 Titel archivierter Wikiseiten im Ticket nur mit Veröffentlichungsrecht zeigen

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261231-wikititle-01 · **Aktualisiert:** 2026-12-31

**Bezug:** TASK-193; REQ-TKT-002, REQ-ACL-004; DEC-207, DEC-210. **Abhängigkeiten:** keine, TASK-193 ist auf main. **Arbeitsstand:** Branch claude/project-thread-8d73za. Der schnelle Ablauf gilt nicht (ändert, wer etwas sieht). Das Ergebnis liegt im Ergebnis PR dieser Aufgabe vor.

**Anlass:** Hinweis H2 der [Claude Schlussprüfung von TASK-193](docs/REVIEW_TASK-193_PR-474.md): Das Wikimodul zeigt eine archivierte Seite, ihre Bilder und ihren Pfad nur mit `wiki.publish`. Die Beziehungen zeigen dagegen den veröffentlichten Titel einer archivierten Seite jeder Person mit `wiki.read`. Holger entscheidet am 31. Dezember 2026 mit „ja“, dass der Titel nur mit `wiki.publish` erscheint.

**Umfang:** Ein Ticket nennt den Titel einer archivierten Wikiseite nur Personen mit `wiki.publish` im Projekt der Seite. Alle anderen sehen die Verknüpfung mit der Marke „archiviert“ und ohne Titel, und das Lösen bleibt für jede Person mit Schreibrecht am Feld möglich. Dasselbe gilt für den Titel im Historieneintrag. Die Liste der Tickets einer archivierten Seite (`GET /relations/pages/{id}/tickets`) antwortet ohne `wiki.publish` wie bei einer unbekannten Seite. README, Vertragstext und Tests ziehen mit. Keine Migration, keine neuen Endpunkte, keine Rechteänderung am Wikimodul.

**Nicht Teil:** die übrigen Hinweise H1, H3, H4 und H5 des Berichts, Änderungen an nicht archivierten Seiten, das Verknüpfen archivierter Seiten (bleibt abgelehnt).

**Abnahmekriterien:**
1. Ohne `wiki.publish` zeigt die Ansicht des Tickets für eine archivierte Seite die Marke und keinen Titel, mit `wiki.publish` den veröffentlichten Titel; nicht archivierte Seiten sind unverändert.
2. Der Historieneintrag zeigt den Titel einer archivierten Seite nur mit `wiki.publish`.
3. `GET /relations/pages/{id}/tickets` einer archivierten Seite antwortet ohne `wiki.publish` wie bei einer unbekannten Seite (404), mit `wiki.publish` unverändert.
4. Das Lösen der Verknüpfung einer archivierten Seite bleibt ohne Recht an der Seite möglich.

**Übergabe:** `WikiService.pages` nennt den Titel einer archivierten Seite nur mit `wiki.publish` im Projekt der Seite (sonst `PageInfo(null, true)`, die Marke bleibt), `WikiService.readableProject` lässt eine archivierte Seite nur mit `wiki.publish` zu. Daraus folgen ohne weiteren Code: Ansicht des Tickets ohne Titel mit Marke, Historieneintrag ohne Titel (`historyValue`), 404 für die Liste der Tickets der Seite, Lösen unverändert ohne Recht an der Seite. Der Test `RelationsApiTest.wikiLinksFollowTheRightsOfTicketAndPage` prüft Leserin, Person mit `wiki.publish` und den Bearbeiter vor und nach dem Archivieren; ohne die Änderung ist er rot (gelaufen gegen main). Vertragstext, README und Javadoc der Ports sind angeglichen, das Schema des Vertrags und die Oberfläche bleiben unverändert (die Ansicht zeigte ohne Titel schon „Seite nicht verfügbar“). Lokal gelaufen: `RelationsApiTest` (10 von 10, PostgreSQL 16, Java 21), `validate_repository.py`, `task_board.py --check`, `git diff --check`; nicht gelaufen: die übrigen Suiten (CI).

**Nächster Schritt:** Holger: grüne CI abwarten, Ergebnis PR auf bereit setzen und zusammenführen; danach Abnahme.

## TASK-197 Portalbeiträge ohne Zuständigkeit in „Neue Kundenantworten“ zeigen

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261231-portalanswers-01 · **Aktualisiert:** 2027-01-01

**Bezug:** TASK-067, TASK-076, TASK-194; REQ-HD-005; DEC-097, DEC-106, DEC-211. **Abhängigkeiten:** TASK-196 auf main (PR #481), erfüllt. **Arbeitsstand:** Branch claude/project-thread-0pnb1a. Der schnelle Ablauf gilt nicht (Migration, Vertragsänderung).

**Anlass:** Ein Beitrag im Portalgespräch erzeugt bei einem Ticket ohne zuständige Person keine Mail und steht nicht in „Neue Kundenantworten“, weil die Liste nur Mails liest. Dasselbe gilt für Tickets mit Zuständigkeit: Die Liste kennt Portalbeiträge nicht. Der Entwurf von TASK-194 hatte das Gegenteil angenommen (Codex F9 in [REVIEW_TASK-194_PR-477.md](docs/REVIEW_TASK-194_PR-477.md), Abgleich in [REVIEW_TASK-194_CLAUDE.md](docs/REVIEW_TASK-194_CLAUDE.md)). Die Koordination hat Holgers „Ja“ vom 29. Dezember 2026 so gelesen, dass diese Aufgabe mit vorgemerkt wird; Holger kann bei der Abnahme widersprechen (DEC-211).

**Umfang:**
1. Migration V0080: `helpdesk_portal_post` erhält `joined_at`, `seen_at`, `seen_by` und `version` wie `helpdesk_message` in V0052. Beiträge vor der Migration und Antworten des Supports bleiben ohne `joined_at` und zählen nie als neue Antwort; jeder neue Beitrag eines Portalkontos trägt `joined_at`, bis eine Person ihn als gesehen markiert.
2. `GET /helpdesk/answers` liefert Mails und Portalbeiträge gemeinsam, neueste zuerst, höchstens 100 insgesamt, mit dem neuen Feld `kind` (`mail` oder `post`). Bei einem Beitrag sind `fromAddress`, `fromName` und `subject` `null` (ein Anzeigename des Portalkontos wird nicht gelesen: das Helpdesk Modul hat keinen Zugriff darauf, ohne dass eine eigene Schnittstelle der Kontenverwaltung entsteht; so gilt es als benannte Grenze, Stand der Umsetzung). Es gelten die Rechte der Mails: Mitgliedschaft, `helpdesk.reply`, `ticket.read` und die Leseregeln von `mail` und `contact` (das ist mehr, als die Ticketansicht für die Beiträge verlangt: `ticket.read` mit der Leseregel von `mail`), und das Ticket liegt noch im Projekt des Beitrags.
3. `POST /helpdesk/answers/{id}/seen` nimmt die Kennung einer Mail oder eines Beitrags an, mit denselben Rechten, If-Match, Fehlerantworten, Sperrreihenfolge (Rechte, Projektzeile, Eintrag, Ticketzeile) und dem Audit `answer.seen`.
4. `GET …/helpdesk/portal-posts` liefert je Beitrag `newAnswer` und `version`; die Ticketseite zeigt die Marke „Neu“ und den Knopf „Als gesehen markieren“ am Beitrag mit demselben Recht wie bei Mails (`answerSeenAllowed`).
5. Die Liste der Eingangsseite und die Karte der Startseite zeigen Beiträge mit dem Text „Beitrag im Kundenportal“ statt Betreff und ohne Absender. Das Feld `newAnswers` der Ticketansicht bleibt bei Mails.
6. Vertrag, generierte Typen, README, Testersatz der Oberfläche und die Tests unten.

**Nicht Teil:** Wiederöffnen von Tickets, Benachrichtigungen (die Mail der Stufe 1 aus TASK-194 bleibt unverändert), SLA, die Anzeige im Portal (das Portal führt seinen eigenen Lesestand), Beiträge des Supports, ein nachträgliches Markieren alter Beiträge, Demodaten.

**Abnahmekriterien:**
1. Ein Beitrag eines Portalkontos an einem Ticket mit und ohne zuständige Person erscheint in `GET /helpdesk/answers` als `kind` `post` mit Ticketnummer und Zeit, bis eine berechtigte Person ihn als gesehen markiert; danach erscheint er für niemanden mehr.
2. Ohne Mitgliedschaft, `helpdesk.reply`, `ticket.read` oder eine der Leseregeln von `mail` und `contact` erscheint der Beitrag nicht, und das Markieren antwortet 404 oder 403 wie bei Mails; ein Beitrag, dessen Ticket das Projekt verlassen hat, erscheint nicht und lässt sich nicht markieren.
3. Das Markieren braucht If-Match (428), antwortet 412 bei fremder Version, 409 `helpdesk.answer_not_new` beim zweiten Mal und bei Antworten des Supports und alten Beiträgen, 503 `helpdesk.busy` bei Sperrzeit; zwei gleichzeitige Markierungen markieren genau einmal. Das Audit nennt Person und Ticket.
4. Beiträge vor V0080 und Antworten des Supports erscheinen nie (Test der Migration mit alten Beiträgen; die Datenbank verweigert ein Markieren ohne `joined_at`).
5. Ticketansicht: neue Beiträge tragen die Marke und lassen sich mit dem Recht der Antwort markieren; Mails bleiben unverändert; die Liste mit Mails und Beiträgen ist nach Zeit geordnet und nach 100 Einträgen gekappt.
6. Der Beitrag ändert weder Status noch Zuständigkeit, Fristen oder Benachrichtigungen (kein neuer Versandauftrag).
7. Browsertests der Eingangsseite, des Tickets und der Startseite mit Beitrag und Mail gemischt.

**Übergabe:** Umgesetzt mit Migration V0080, Vertrag, Oberfläche und Tests; eigene Gegenprüfung in [REVIEW_TASK-197_SELF.md](docs/REVIEW_TASK-197_SELF.md). Benannte Grenzen: kein Anzeigename des Portalkontos in der Liste, `newAnswers` der Ticketansicht bleibt bei Mails. Nicht geprüft: vollständige Suiten und CI Lauf.

**Nächster Schritt:** Holger: Ergebnis PR nach grünen Prüfungen zusammenführen, danach getrennte Prüfung (Claude oder Codex) und Abnahme.

## TASK-151 Laufzeit der Suchprojektion bei langen Folgen großer Sigma begrenzen

**Status:** BLOCKIERT · **Verantwortlich:** unbesetzt · **Aktualisiert:** 2026-12-03

**Bezug:** REQ-SRCH-001, REQ-PERF-001; DEC-069, DEC-132; Hinweis H1 der Codex Prüfung von TASK-149 (docs/REVIEW_TASK-149_PR-382.md); S7 der eigenen Prüfung von TASK-149 (docs/REVIEW_TASK-149_SELF.md). **Abhängigkeiten:** ein Auftrag von Holger. **Arbeitsstand:** Mit TASK-150 (Regel 7) als Folgeaufgabe eingetragen, ohne Besitzer und blockiert bis zu einem Auftrag. Beleg der Laufzeit aus TASK-149: Das Speichern eines Wikientwurfs mit etwa 524.000 großen griechischen Sigma (Σ) hielt die Suchprojektion über elf Minuten an, weil `SearchText.terms` (`Nfkc.of(text).toLowerCase(Locale.ROOT)`) für die kontextabhängige Kleinschreibung des Schluss Sigma quadratische Zeit braucht. Die Tests von TASK-149 und TASK-150 benutzen deshalb „é“ als Füllzeichen.

**Umfang:** Die Wörter der Suchprojektion (`SearchText.terms`, `SearchText.indexTerms`) mit begrenzter Laufzeit für jede Eingabe, die eine Route annimmt (Ticket, Projekt, Tag, Wikiseite, Anforderung), ohne die gefundenen Wörter zu ändern; Laufzeitbeleg und Tests. Nicht Teil: eine neue Suchsprache, eine Migration oder ein Neuaufbau des Index, außer der Beleg verlangt ihn.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Ein Laufzeitbeleg vor und nach der Änderung für lange Folgen von Σ, für gemischte Folgen mit Wortgrenzen und für die größte zulässige Wikifassung, mit gemessener Dauer auf demselben Rechner.
2. Ein Test des normalen Schreibwegs: das Speichern eines Wikientwurfs und einer Anforderung mit einer langen Folge von Σ endet in begrenzter Zeit, und die Suche findet die Wörter wie zuvor (Schluss Sigma, Großbuchstaben, zusammengesetzte Zeichen).
3. Die Marken der Fundstellen (TASK-106 bis TASK-109) bleiben unverändert und linear.

**Nächster Schritt:** Holger entscheidet, ob und wann die Aufgabe beauftragt wird.

## TASK-128 KI Prüfsatz, Demo, Lauf gegen echte Anbieter und Betriebsdokumentation (A16 Teil 4)

**Status:** BLOCKIERT · **Verantwortlich:** claude-20261117-ai-01 · **Aktualisiert:** 2026-11-17

**Bezug:** REQ-AI-007, REQ-AI-008, REQ-AI-009, REQ-PERF-004; DEC-034, DEC-035; OPEN-003, OPEN-019; ACC-010; docs/AI_USE_CASES.md (Prüffälle und Qualitätsnachweis), docs/DEMO.md, README.md. **Abhängigkeiten:** TASK-127 auf main; TASK-031. **Arbeitsstand:** Mit TASK-125 von Holger am 17. November 2026 beauftragt und mit den Vorschlägen bestätigt; blockiert, bis das Ergebnis von TASK-127 auf main ist. Geplanter Branch claude/project-thread-av1na6, Entscheidung DEC-159.

**Umfang:** Synthetischer Prüfsatz mit Auswertung, Lauf gegen ein lokales Ollama im Container, Demodaten und Compose Profil `ki` im Vorführimage, Betriebsdokumentation und Fortschreibung von OPEN-003 und OPEN-019. Nicht Teil: dauerhafte Zugangsdaten im Repository, Modell im Anwendungsimage.

**Fachliche Regeln** (von Holger am 17. November 2026 bestätigt):
1. Automatische Tests laufen gegen nachgebaute Anbieterserver ohne Abrufe ins Internet und ohne Kosten mit den Prüffällen A01 bis A16. Dazu ein synthetischer Prüfsatz mit zehn Fällen je Funktion und Sprache, den ein eigener Lauf gegen ein eingetragenes Modell ausführt und auswertet; Zielwert 80 Prozent brauchbar, alle Sicherheitsfälle bestanden.
2. Für die Abnahme läuft der Prüfsatz gegen ein lokales Ollama im Container ohne Kosten; gegen OpenAI oder Anthropic nur, wenn Holger einen Schlüssel einträgt.
3. Das Vorführimage bringt einen Ollama Zugang ohne Modell, die eingebauten Skills, die Zuordnungen und `ai.use` für die Demogruppen mit. Ein optionales Compose Profil `ki` startet Ollama mit einem kleinen Modell (einige GB Download beim ersten Start).
4. README und docs/AI_USE_CASES.md beschreiben Einrichtung, Datenwege, Grenzen und Speicherung; OPEN-003 und OPEN-019 werden mit dem Ergebnis als entschieden geführt.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Der Prüfsatz läuft gegen Ollama im Container mit Auswertung; alle Sicherheitsfälle bestehen (ACC-010).
2. Das Vorführimage startet mit den Demodaten; mit dem Profil `ki` funktionieren die vier Funktionen ohne Internetanbieter.
3. Dokumentation liegt vor; OPEN-003 und OPEN-019 sind fortgeschrieben.

**Nächster Schritt:** Nach dem Ergebnis von TASK-127 auf main die Blockade aufheben und umsetzen.
