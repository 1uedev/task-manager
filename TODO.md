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
| Durch eine KI reserviert (IN ARBEIT) | 1 | Für andere Sitzungen gesperrt; eingetragene Sitzung bearbeitet die Aufgabe. |
| Blockiert (BLOCKIERT) | 2 | Nicht beginnen; Freigabe oder Voraussetzung fehlt. Ein vorhandener Besitzer bleibt zuständig. |
| Zur Prüfung bereit (BEREIT ZUR PRÜFUNG) | 4 | Ergebnis liegt vor; keine freie Entwicklungsaufgabe und noch nicht abgenommen. |

Eine Reservierung gilt nach dem Merge des Claim-PRs. Sie ist eine koordinierte Zuständigkeit, keine technische Dateisperre und kein Nachweis, dass eine KI gerade läuft. Sie verfällt nicht automatisch. [Verfahren](docs/AI_WORKFLOW.md).

### Frei und bearbeitbar – OFFEN

Derzeit keine Aufgaben in dieser Kategorie.

### Durch eine KI reserviert – IN ARBEIT

| Aufgabe | Titel | Zuständige Sitzung | Aktualisiert |
|---|---|---|---|
| [TASK-192](#task-192-kommentare-und-interne-notizen-an-tickets) | Kommentare und interne Notizen an Tickets | claude-20261228-comments-01 | 2026-12-28 |

### Blockiert – BLOCKIERT

| Aufgabe | Titel | Zuständige Sitzung | Aktualisiert |
|---|---|---|---|
| [TASK-128](#task-128-ki-prüfsatz-demo-lauf-gegen-echte-anbieter-und-betriebsdokumentation-a16-teil-4) | KI Prüfsatz, Demo, Lauf gegen echte Anbieter und Betriebsdokumentation (A16 Teil 4) | claude-20261117-ai-01 | 2026-11-17 |
| [TASK-151](#task-151-laufzeit-der-suchprojektion-bei-langen-folgen-großer-sigma-begrenzen) | Laufzeit der Suchprojektion bei langen Folgen großer Sigma begrenzen | — | 2026-12-03 |

### Zur Prüfung bereit – BEREIT ZUR PRÜFUNG

| Aufgabe | Titel | Zuständige Sitzung | Aktualisiert |
|---|---|---|---|
| [TASK-187](#task-187-navigation-mit-projektkontext-und-konto-menü-welle-4-teil-1) | Navigation mit Projektkontext und Konto Menü (Welle 4 Teil 1) | claude-20261226-uiwave4-01 | 2026-12-26 |
| [TASK-188](#task-188-kopfleiste-schnellsuche-mit-treffern-und-suchseite-welle-4-teil-2) | Kopfleiste, Schnellsuche mit Treffern und Suchseite (Welle 4 Teil 2) | claude-20261226-uiwave4-01 | 2026-12-27 |
| [TASK-189](#task-189-projekteinstellungen-in-reitern-welle-4-teil-3) | Projekteinstellungen in Reitern (Welle 4 Teil 3) | claude-20261226-uiwave4-01 | 2026-12-27 |
| [TASK-190](#task-190-anforderungen-wiki-zeiten-und-verwaltung-angleichen-welle-4-teil-4) | Anforderungen, Wiki, Zeiten und Verwaltung angleichen (Welle 4 Teil 4) | claude-20261226-uiwave4-01 | 2026-12-27 |

Abhängigkeiten, Arbeitsstand und nächster Schritt stehen im verlinkten Aufgabeneintrag. Abgenommene Ergebnisse stehen in [DONE.md](DONE.md).
<!-- TASK-BOARD:END -->

## Neue Aufgaben und Übergaben

Neue Aufgaben verwenden die nächste freie TASK-ID. Pflichtangaben sind Status, verantwortliche Sitzung oder unbesetzt, Aktualisierungsdatum, REQ-Bezug, Abhängigkeiten, Arbeitsstand oder Branch, Umfang, Abnahmekriterien und nächster Schritt. Bei Blockaden Ursache und benötigte Entscheidung ergänzen. Statusänderungen dürfen keine ausgeführten Prüfungen oder Freigaben erfinden.

## Vorgemerkte Entwicklung nach gesonderter Beauftragung

Die folgenden Aufgaben wurden in TASK-020 vorgemerkt. DEC-054 beauftragte TASK-021 als isolierten Nachweis, DEC-055 die Backendgrundlage aus TASK-022, DEC-056 die React-Grundfläche aus TASK-023 und DEC-057 das Berechtigungsmodul aus TASK-025; die weiteren Implementierungsaufgaben bleiben Vorschläge, keine laufenden Aufträge. **BLOCKIERT** bedeutet: Implementierung noch nicht beauftragt und jeweils genannte Entscheidungen/Abhängigkeiten noch nicht erfüllt. TASK-024 ist inzwischen durch Claim-PR #73 für claude-20261018-identity-01 reserviert; TASK-026 bis TASK-031 haben weiterhin keinen Besitzer oder Arbeitsbranch. Nach ausdrücklicher Freigabe hebt die Koordination den passenden Blocker auf; dann gilt die normale Claim-PR-Regel. Umfang, Detailverträge und Folgeabhängigkeiten sind vor der Reservierung gegen die tatsächliche Entscheidung zu prüfen. Ein Merge allein ersetzt keine Abnahme.

## TASK-192 Kommentare und interne Notizen an Tickets

**Status:** IN ARBEIT · **Verantwortlich:** claude-20261228-comments-01 · **Aktualisiert:** 2026-12-28

**Bezug:** REQ-TKT-003, REQ-ACL-003, REQ-ACL-004; DEC-205, DEC-206. **Abhängigkeiten:** keine; das Paket „Beziehungen zwischen Tickets“ läuft parallel; die Migrationsnummern sind abgestimmt (diese Aufgabe nimmt V0075, die parallele Aufgabe die nächste). **Arbeitsstand:** Branch claude/project-thread-1ny51l. Der schnelle Ablauf gilt nicht (neues fachliches Verhalten, Migration, Vertrag, Rechte).

**Entscheidung zur offenen Frage aus DEC-205:** Ein Kommentar ist eine interne Notiz und nie kundensichtbar. Die kundenlesbare Kommunikation bleibt die Mailantwort und der Beitrag des Portalgesprächs; sie tragen die Prüfung vor dem Versand, die Bindung an die Kundenorganisation (TASK-079) und die Zielgruppen der Anhänge und werden nicht ein zweites Mal als Kommentar abgebildet. Die Beiträge des Portalgesprächs sind also keine Kommentare. Die Ticketseite zeigt beides getrennt und klar gekennzeichnet.

**Umfang:**
1. Das Modul `comments` mit Notizen an Tickets: Klartext mit Zeilenumbrüchen von 1 bis 20.000 Zeichen, mit Autorin oder Autor, Zeit und Version.
2. Das Ticketfeld `comments` im Feldrechtemodell (Lesen und Schreiben getrennt) und die Projektaktion `ticket.comment` zum Schreiben. Portalkonten erhalten beides nie; die feste Feldliste der Portalregeln bleibt unverändert.
3. Ändern und Zurückziehen nur durch die Autorin oder den Autor, mit If-Match auf die Version. Frühere Fassungen bleiben erhalten und sind für Leser des Felds sichtbar; ein Löschen gibt es nicht.
4. Einträge in der Tickethistorie („Notiz hinzugefügt“, „geändert“, „zurückgezogen“) nur mit Art und Kennung, nie mit Text, sichtbar mit der Leseregel des Felds `comments`; die Version des Tickets bleibt.
5. Der Abschnitt „Interne Notizen“ auf der Ticketseite mit dem Hinweis „Nur intern, Kunden sehen das nicht“ vor dem Speichern, getrennt vom Abschnitt der Kundenkommunikation.
6. Migration V0075, Audit, Vertrag mit erzeugten Typen, README und Dokumentation (PERMISSIONS, DEMO, FUNCTION_INVENTORY), zwei Beispielnotizen in den Demodaten.

**Nicht Teil:** Kundensichtbare Kommentare, Dateien an einer Notiz (Anhänge bleiben am Ticket mit ihrer Zielgruppe), Erwähnungen von Personen, Benachrichtigungen (eigenes Paket danach), Suche in Notizen, Notizen als Quelle der KI Funktionen (die Antwortentwürfe an Kunden dürfen sie nicht kennen), Formatierung über Klartext hinaus, Löschen.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Vor dem Speichern ist erkennbar, dass die Notiz nur intern ist; eine Notiz erscheint in keiner Ansicht und auf keinem Weg für ein Portalkonto (Portalendpunkte, Ticketantwort, Zeitleiste, Verlauf, Suche, Export, KI Quellen), nachgewiesen je Weg.
2. Schreiben verlangt `ticket.comment` und das Lesen des Felds; ein Leseverbot des Felds verbirgt Notizen, Fassungen und Historieneinträge zugleich; fehlendes Recht antwortet wie ein unbekanntes Ticket.
3. Ändern und Zurückziehen nur durch die Autorin oder den Autor; ein zweiter gleichzeitiger Versuch auf dieselbe Version endet mit 412; Rechte, Sitzung und Konto werden am Commit erneut geprüft.
4. Historie und Audit enthalten nie den Text; die Ticketversion ändert sich nicht.
5. Leere, zu lange und ungültige Texte antworten 400 mit benannten Gründen; ein Ticket eines anderen Projekts oder Unternehmens ist nicht erreichbar.
6. Das Konto der Autorin oder des Autors kann deaktiviert werden; die Notizen bleiben mit ihrem Namen lesbar.
7. Gezielte Backend und Browser Tests; die übrigen Läufe übernimmt CI.

**Nächster Schritt:** Umsetzung nach dem Merge der Reservierung.

## TASK-187 Navigation mit Projektkontext und Konto Menü (Welle 4 Teil 1)

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261226-uiwave4-01 · **Aktualisiert:** 2026-12-26

**Bezug:** REQ-UX-001; Befunde B1 und B2 des UI und UX Reviews vom 24. Dezember 2026; DEC-204. **Abhängigkeiten:** Welle 2 und 3 (TASK-180 bis TASK-186) auf main. **Arbeitsstand:** Branch claude/project-thread-cgczv6. Der schnelle Ablauf gilt nicht (größerer Umbau).

**Umfang:**
1. Die Hauptnavigation zeigt Start, Projekte, Suche, Zeiten, Prüfwarteschlange und SLA Eskalationen; Wiki und Anforderungen wandern in den Projektkontext.
2. Ein geöffnetes Projekt hat eine gemeinsame Unternavigation mit Tickets, Wiki, Anforderungen und den bisherigen Projektbereichen.
3. Die Verwaltung ist eine einklappbare Gruppe mit den Untergruppen Menschen, Service und System.
4. Name, Sprache, Anzeige und Abmelden stehen in einem Konto Menü oben rechts; auf dem Telefon liegt die Navigation hinter einem Menüknopf.

**Nicht Teil:** Neue Fachfunktionen, Backend, Vertrag, Migration, Rechte, das Kundenportal.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Alle bisherigen Adressen (auch zu Wikiseiten und Anforderungen) funktionieren weiter.
2. Jede Person erreicht genau die Bereiche, die sie heute erreicht; Verborgenes bleibt verborgen.
3. Navigation und Menüs sind vollständig mit der Tastatur bedienbar, der Fokus ist sichtbar, das Menü schließt mit Escape.
4. Auf 360 Pixel Breite wird kein Eintrag abgeschnitten.

**Ergebnis:** Die Hauptnavigation zeigt Start, Projekte, Suche, Prüfwarteschlange, SLA Eskalationen und Zeiten. Projekt, Wiki und Anforderungen eines Projekts teilen eine Unternavigation; sie bietet Tickets, Mitglieder, Tags und Git nur bei lesbarem Projekt, Einstellungen und Rechte wie bisher, Wiki und Anforderungen nur, wenn die jeweilige Liste der Person das Projekt enthält. Die Listen aller Projekte bleiben unter `#/wiki` und `#/requirements` und sind auf der Seite Projekte verlinkt, damit auch Personen ohne Zugriff auf das Projekt selbst ihr Wiki erreichen. Die Verwaltung ist zugeklappt, öffnet sich auf ihren eigenen Seiten und gliedert sich in Menschen, Service und System. Name, Sprache, Anzeige und Abmelden stehen im Konto Menü oben rechts; unter 48rem liegt die Navigation hinter einem Menüknopf, die Bereiche eines Projekts brechen um. Das Feld der Schnellsuche steht ohne Kartenrahmen bündig neben dem Konto Menü.

**Grenzen:** Die Ticketseite behält ihre Brotkrumen und hat keine Unternavigation. Eine untere Leiste auf dem Telefon, wie im Review angeregt, ist nicht gebaut. Der Zustand der Verwaltungsgruppe wird nicht gespeichert. Wiki und Anforderungen laden für die Unternavigation zusätzlich Projekt, Rechte und die beiden Projektlisten.

**Prüfungen:** `npm run typecheck`, Unit Tests (187) und die Browsertests (Stellvertreter des Servers, kein echtes Backend) mit sechs neuen Fällen in `navigation.test.mjs`; bestehende Tests an Konto Menü, Verwaltungsgruppe und Sektion der Wiki und Anforderungen angeglichen. Kein Lauf gegen ein echtes Backend, kein Screenreader.

**Nächster Schritt:** Merge und Abnahme durch Holger; danach TASK-188.

## TASK-188 Kopfleiste, Schnellsuche mit Treffern und Suchseite (Welle 4 Teil 2)

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261226-uiwave4-01 · **Aktualisiert:** 2026-12-27

**Bezug:** REQ-SRCH-001, REQ-UX-001; Befunde B6 und B12 des Reviews; DEC-204. **Abhängigkeiten:** TASK-187 auf main (PR #461). **Arbeitsstand:** Branch claude/project-thread-cgczv6. Der schnelle Ablauf gilt nicht (größerer Umbau).

**Umfang:**
1. Schmale Kopfleiste; die Schnellsuche zeigt beim Tippen die besten Treffer je Bereich und ist mit Pfeiltasten bedienbar.
2. Die Suchseite übernimmt den Text der Kopfleiste, zeigt Bereiche als Reiter und Treffer mit dem, was die Schnittstelle heute liefert.

**Nicht Teil:** Änderungen an der Suche im Server, neue Filter, die die Schnittstelle nicht kennt.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Vorschläge zeigen nur, was die Suche der Person heute zeigt; späte Antworten älterer Eingaben werden verworfen.
2. Die Eingabetaste führt wie bisher zur Suchseite; ungespeicherte Eingaben werden vor dem Verlassen erfragt.

**Ergebnis:** Die Kopfleiste ist schmal und ohne Karte, die Schnellsuche links, das Konto Menü rechts. Ab dem zweiten Zeichen und 250 ms nach der letzten Eingabe zeigt die Schnellsuche die ersten Treffer je Bereich aus `/search/all`, also nur das, was die Suche der Person zeigt; Entwürfe erscheinen nicht. Die Pfeiltasten wählen (der Fokus bleibt im Feld), die Eingabetaste oder ein Klick öffnet, Esc und das Verlassen des Felds schließen, ungespeicherte Eingaben werden vor dem Wechsel erfragt. Antworten zu älteren Eingaben, anderer Sprache oder einer verlassenen Seite werden verworfen. Ohne gewählten Treffer bleibt die Eingabetaste wie bisher (exakte Kennung direkt, sonst „Alle“). Auf der Suchseite sind die Bereiche Reiter, mit Pfeiltasten, Pos1 und Ende bedienbar. Das Messwerkzeug für die Suche im Browser sucht das Feld jetzt als Auswahlfeld.

**Grenzen:** Keine letzten Suchbegriffe (im Browser werden nur Anzeigeeinstellungen und zuletzt geöffnete Tickets gespeichert) und keine Zahlen in den Reitern, wie im Review angeregt. Keine neuen Filter. Jede Eingabepause löst eine zusätzliche Suchanfrage über alle vier Bereiche aus. Bei einer Ablehnung oder einem Fehler der Anfrage zeigt sich keine Liste; die Eingabetaste führt wie bisher zur Suchseite, die den Fall erklärt.

**Prüfungen:** `npm run typecheck`, Unit Tests (187), `vite build` und alle Browsertests (500, Stellvertreter des Servers, kein echtes Backend) mit sechs neuen Fällen in `search-overview.test.mjs`; bestehende Tests an Auswahlfeld und Reiter angeglichen. Kein Lauf gegen ein echtes Backend, kein Lauf des Messwerkzeugs, kein Screenreader.

**Nächster Schritt:** Merge und Abnahme durch Holger; danach TASK-189. Die gemeinsame Claude Prüfung der ganzen Welle 4 folgt nach TASK-190.

## TASK-189 Projekteinstellungen in Reitern (Welle 4 Teil 3)

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261226-uiwave4-01 · **Aktualisiert:** 2026-12-27

**Bezug:** REQ-UX-001; Befunde B7 und B14 des Reviews; DEC-204. **Abhängigkeiten:** TASK-188 auf main (PR #462). **Arbeitsstand:** Branch claude/project-thread-cgczv6. Der schnelle Ablauf gilt nicht (größerer Umbau).

**Umfang:**
1. Reiter für Tickettypen, Status und Abläufe, eigene Felder und Anforderungen mit einer sichtbaren Leiste zum Speichern und Veröffentlichen.
2. Interne Schlüssel stehen nicht mehr in den Beschriftungen, Erklärtexte einmal statt je Zeile.

**Nicht Teil:** Neue Konfigurationsmöglichkeiten, Vertrag, Migration, Rechte.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Entwurf, Veröffentlichung, Versionskonflikt und Zuordnung beim Entfernen verhalten sich wie bisher; Eingaben gehen beim Reiterwechsel nicht verloren.
2. Ein Fehler in einem verdeckten Reiter wird sichtbar gemacht.

**Ergebnis:** Die Einstellungen haben die Reiter Allgemein, Tickettypen, Status und Abläufe, Felder (Pflichtfelder bei der Anlage und eigene Felder) und Anforderungen. Alle Reiter bleiben geladen, sodass Eingaben beim Wechsel erhalten bleiben. „Entwurf speichern“, „Veröffentlichen“ und „Entwurf verwerfen“ stehen in einer Leiste, die unten sichtbar bleibt; auf „Allgemein“ erscheint sie nur bei Änderungen, einem Entwurf oder einer Meldung. Lehnt der Server ab, stehen die Gründe über den Reitern und jeder betroffene Reiter zeigt die Zahl der Fehler; die Zuordnung beim Entfernen steht ebenfalls darüber und wird in den sichtbaren Bereich geholt. Die Beschriftungen heißen „Name“ und „Entfernen“, die Schaltflächen behalten für Screenreader den vollen Namen, die technischen Schlüssel stehen eingeklappt je Liste, der Hinweis zu den Servicefristen und zum festen Typ steht einmal.

**Grenzen:** Kein Ablauf als Matrix oder Diagramm und kein Ziehen zur Statusreihenfolge (Empfehlung B14, nicht im Umfang). Der gewählte Reiter steht nicht in der Adresse; nach einem Neuladen beginnt „Allgemein“.

**Prüfungen:** `npm run typecheck`, Unit Tests (187), `vite build` und alle Browsertests (502, Stellvertreter des Servers, kein echtes Backend) mit zwei neuen Fällen in `configuration.test.mjs`; bestehende Fälle wählen ihren Reiter. Die Fehlermarke ist gegen eine nachgestellte Ablehnung geprüft, weil der Stellvertreter Entwürfe nicht prüft. Kein Lauf gegen ein echtes Backend, kein Screenreader, das Aufnahmewerkzeug `take.cjs` ist angepasst, aber nicht ausgeführt.

**Nächster Schritt:** Merge und Abnahme durch Holger; danach TASK-190. Die gemeinsame Claude Prüfung der ganzen Welle 4 folgt nach TASK-190.

## TASK-190 Anforderungen, Wiki, Zeiten und Verwaltung angleichen (Welle 4 Teil 4)

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261226-uiwave4-01 · **Aktualisiert:** 2026-12-27

**Bezug:** REQ-UX-001; Befunde B15 bis B19 des Reviews; DEC-204. **Abhängigkeiten:** TASK-189 auf main (PR #463). **Arbeitsstand:** Branch claude/project-thread-cgczv6. Der schnelle Ablauf gilt nicht (größerer Umbau).

**Umfang:**
1. Anforderungen mit Filterleiste, Dialog zum Anlegen und Seitenkopf mit dem Titel der Anforderung.
2. Wiki zeigt ohne gewählte Seite einen Einstieg und „Neue Seite“ als Knopf mit Dialog.
3. Zeiten mit „Zeit buchen“ als Hauptaktion und Auswertung in einer Zeile; Konten und Helpdesk mit Zustandsmarken und Zeilenmenüs.

**Nicht Teil:** Neue Fachfunktionen, Vertrag, Migration, Rechte.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Jede bisherige Aktion bleibt erreichbar und verhält sich gleich, einschließlich Versionskonflikt und Feldrechten.

**Ergebnis:** Anforderungen haben „Neue Anforderung“ im Seitenkopf mit Dialog, die Filter stehen in einer Zeile, Revision und Freigabe sind zwei Marken, die Detailseite trägt Kennung und Titel als Seitenkopf mit einem Rückweg zur Liste und nur eine Hauptaktion (Einreichen oder Freigeben vor Bearbeiten). Das Wiki zeigt ohne gewählte Seite die zuletzt geänderten Seiten; „Neue Seite“ am Baum und „Unterseite anlegen“ öffnen denselben Dialog, der Archivfilter steht am Baumkopf. „Zeit buchen“ ist die Hauptaktion im Seitenkopf der Zeiten und öffnet einen Dialog, der für die nächste Buchung offen bleibt; die Filter der Auswertung stehen in einer Zeile. Konten zeigen ihren Zustand als Marken, die Kunden stehen in einer Tabelle wie die Kontakte, Postfächer, Kunden und Kontakte haben Zeilenmenüs. Alle Dialoge fragen nur bei Eingaben nach (gemeinsamer Baustein `FormDialog`, auch für neue Tickets). Verknüpfte Schaltflächen wie „Alle Projekte“ sehen jetzt als zweite Aktion aus.

**Grenzen:** Aus den Befunden B15 bis B19 nicht umgesetzt, weil außerhalb des Umfangs: Abschnitte der Anforderung als Reiter, die Woche als Tabelle, gemerkte Zeiträume, Suche und Filter der Kontenliste, das Protokoll als eigener Reiter und ein Leerzustand mit Einrichtungsknopf im Helpdesk. Die Zeitbuchung am Ticket bleibt aufklappbar.

**Prüfungen:** `npm run typecheck`, Unit Tests (187), `vite build` und alle Browsertests (504, Stellvertreter des Servers, kein echtes Backend) mit neuen Fällen für den Dialog der Anforderungen, den Einstieg und die Dialoge des Wiki und das Schließen der Zeitbuchung; bestehende Fälle nutzen die neuen Knöpfe. Bildschirmfotos mit dem Stellvertreter. Kein Lauf gegen ein echtes Backend, kein Screenreader, das Aufnahmewerkzeug `take.cjs` ist nicht ausgeführt.

**Nächster Schritt:** Merge und Abnahme durch Holger; danach die gemeinsame Claude Prüfung der ganzen Welle 4.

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
