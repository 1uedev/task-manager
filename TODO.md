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
| Zur Prüfung bereit (BEREIT ZUR PRÜFUNG) | 5 | Ergebnis liegt vor; keine freie Entwicklungsaufgabe und noch nicht abgenommen. |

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
| [TASK-180](#task-180-gemeinsame-bausteine-der-oberfläche-welle-2) | Gemeinsame Bausteine der Oberfläche (Welle 2) | claude-20261225-uiwave2-01 | 2026-12-25 |
| [TASK-181](#task-181-ticketliste-mit-filtern-sortierung-und-ansichten-welle-3-teil-1) | Ticketliste mit Filtern, Sortierung und Ansichten (Welle 3 Teil 1) | claude-20261225-uiwave2-01 | 2026-12-25 |
| [TASK-182](#task-182-neue-ticketseite-welle-3-teil-2) | Neue Ticketseite (Welle 3 Teil 2) | claude-20261225-uiwave2-01 | 2026-12-25 |
| [TASK-183](#task-183-start-als-persönlicher-arbeitsplatz-welle-3-teil-3) | Start als persönlicher Arbeitsplatz (Welle 3 Teil 3) | claude-20261225-uiwave2-01 | 2026-12-25 |
| [TASK-184](#task-184-kundenportal-mit-gesprächsansicht-und-statusband-welle-3-teil-4) | Kundenportal mit Gesprächsansicht und Statusband (Welle 3 Teil 4) | claude-20261225-uiwave2-01 | 2026-12-25 |

Abhängigkeiten, Arbeitsstand und nächster Schritt stehen im verlinkten Aufgabeneintrag. Abgenommene Ergebnisse stehen in [DONE.md](DONE.md).
<!-- TASK-BOARD:END -->

## Neue Aufgaben und Übergaben

Neue Aufgaben verwenden die nächste freie TASK-ID. Pflichtangaben sind Status, verantwortliche Sitzung oder unbesetzt, Aktualisierungsdatum, REQ-Bezug, Abhängigkeiten, Arbeitsstand oder Branch, Umfang, Abnahmekriterien und nächster Schritt. Bei Blockaden Ursache und benötigte Entscheidung ergänzen. Statusänderungen dürfen keine ausgeführten Prüfungen oder Freigaben erfinden.

## Vorgemerkte Entwicklung nach gesonderter Beauftragung

Die folgenden Aufgaben wurden in TASK-020 vorgemerkt. DEC-054 beauftragte TASK-021 als isolierten Nachweis, DEC-055 die Backendgrundlage aus TASK-022, DEC-056 die React-Grundfläche aus TASK-023 und DEC-057 das Berechtigungsmodul aus TASK-025; die weiteren Implementierungsaufgaben bleiben Vorschläge, keine laufenden Aufträge. **BLOCKIERT** bedeutet: Implementierung noch nicht beauftragt und jeweils genannte Entscheidungen/Abhängigkeiten noch nicht erfüllt. TASK-024 ist inzwischen durch Claim-PR #73 für claude-20261018-identity-01 reserviert; TASK-026 bis TASK-031 haben weiterhin keinen Besitzer oder Arbeitsbranch. Nach ausdrücklicher Freigabe hebt die Koordination den passenden Blocker auf; dann gilt die normale Claim-PR-Regel. Umfang, Detailverträge und Folgeabhängigkeiten sind vor der Reservierung gegen die tatsächliche Entscheidung zu prüfen. Ein Merge allein ersetzt keine Abnahme.

## TASK-180 Gemeinsame Bausteine der Oberfläche (Welle 2)

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261225-uiwave2-01 · **Aktualisiert:** 2026-12-25

**Bezug:** REQ-UX-001; Befunde B2, B3, B4, B8 und B23 des UI und UX Reviews vom 24. Dezember 2026; DEC-203. **Abhängigkeiten:** Welle 1 (TASK-176 bis TASK-179) auf main. **Arbeitsstand:** Branch claude/project-thread-cgczv6. Der schnelle Ablauf gilt nicht (gemeinsame Bausteine und größere Umbauten).

**Umfang:**
1. Vier Stufen für Aktionen (primär höchstens einmal je Ansicht, sekundär, tertiär, destruktiv) und ein Menü für Zeilenaktionen, mit Tastatur bedienbar.
2. Ein eigener Bestätigungsdialog mit Titel, Folge und beschrifteten Knöpfen; er ersetzt die bestehenden Nachfragen der erprobten Seiten.
3. Eine Tabelle mit Sortierung im Browser und fester Kopfzeile, ein Seitenkopf mit Hauptaktion, Fehler am Feld mit Fokus.
4. Erprobung an den Seiten „Konten“ und „Erscheinungsbild“.

**Nicht Teil:** Andere Seiten, Navigation, Backend, Vertrag, Migration, Rechte, neue Nachfragen vor Aktionen, die heute ohne Nachfrage laufen, und die Kennzeichnung der Pflichtfelder.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Auf beiden Seiten gibt es höchstens eine primäre Aktion; jede Zeile der Kontenliste ist eine Zeile hoch, alle Zeilenaktionen sind über ein Menü mit vollem Namen für Screenreader erreichbar.
2. Menü und Dialog sind nur mit der Tastatur bedienbar, Escape bricht ab, der Fokus kehrt an den Auslöser zurück.
3. Die Kontenliste lässt sich nach Anmeldename, Anzeigename und Status sortieren, die Richtung ist für Screenreader erkennbar.
4. Jede Aktion der beiden Seiten tut dasselbe wie vorher; Browsertests halten das fest.

**Ergebnis:** Menü für Zeilenaktionen, Bestätigungsdialog, Dialog für ein neues Konto, sortierbare Tabelle mit fester Kopfzeile und die vier Stufen für Aktionen als gemeinsame Bausteine unter frontend/src/app (menu.tsx, dialog.tsx, sort.tsx) und in styles.css. Auf „Konten“ ist „Neues Konto anlegen“ die einzige Hauptaktion und öffnet einen Dialog, die Liste steht in einer Zeile je Konto mit Menü. Die Nachfragen zum Umstellen eines Verzeichniskontos, zu „Alles zurücksetzen“ und zur Mailvorlage sind Dialoge. Browsertests: tests/browser/components.test.mjs, accounts, ldap, app, portal und design lokal grün.

**Grenzen und Auslegungen:** Auf „Erscheinungsbild“ gibt es je Abschnitt eine Speichertaste; hervorgehoben ist nur, was gerade Änderungen hat, bei zwei geänderten Abschnitten also zwei. Die Tabelle der Portalkonten ist unverändert. Ein Abbrechen oder Escape im Dialog für ein neues Konto verwirft die Eingabe (vorher behielt der zugeklappte Bereich sie). Der Zusatz beim Verzeichniskonto steht jetzt in der Einleitung der Seite statt in jeder Zeile.

**Nächster Schritt:** Abnahme durch Holger, danach TASK-181.

## TASK-181 Ticketliste mit Filtern, Sortierung und Ansichten (Welle 3 Teil 1)

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261225-uiwave2-01 · **Aktualisiert:** 2026-12-25

**Bezug:** REQ-TKT-004, REQ-UX-001, REQ-PERF-003; Befunde B8 und B10 des Reviews; DEC-203. **Abhängigkeiten:** TASK-180 auf main. **Arbeitsstand:** Branch claude/project-thread-cgczv6. Der schnelle Ablauf gilt nicht (gemeinsame Bausteine und größere Umbauten).

**Umfang:**
1. Werkzeugleiste mit Textsuche, Filtern für Status, Zuständigkeit (mit „Ich“), Typ, Priorität und Tags; Filter stehen in der Adresse.
2. Feste Ansichten „Alle“, „Meine offenen“ und „Überfällig“; Sortierung in den Spaltenköpfen; Spalten für Priorität, Tags und Frist; ganze Zeile als Verweis.
3. „Neues Ticket“ als Hauptaktion mit Dialog; die Mehrfachauswahl zeigt eine schmale Leiste statt eines großen Felds.
4. Lesende Erweiterung der Ticketliste im Vertrag um Filter, Sortierung und die neuen Spalten mit denselben Feldrechten wie heute; Migration nur, falls für die Laufzeit nötig.

**Nicht Teil:** Eigene gespeicherte Ansichten, Massenänderung von Status oder Zuständigkeit, neue Schreibwege, neue Rechte.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Filtern, Sortieren und Spalten zeigen nichts, was die Person heute nicht lesen darf, auch nicht durch Reihenfolge oder Trefferzahl; Tests decken verborgene Felder ab.
2. Filter und Sortierung wirken auf alle Tickets des Projekts, nicht nur auf die geladene Seite.
3. Die Liste bleibt mit dem Datenbestand der Referenzlast innerhalb der Antwortzeitziele.
4. Vertrag, erzeugte Typen, Testersatz und Server stimmen überein.

**Ergebnis:** `GET /projects/{projectId}/tickets` nimmt Filter für Status, offen oder erledigt, Typ, Zuständigkeit (mit „me“ und „none“), Priorität, Tags, Text und überschrittene Fristen an, sortiert nach Kennung, Titel, Status, Zuständigkeit, Typ, Priorität oder Frist und blättert mit `offset`; die Antwort trägt zusätzlich Priorität, Tags, nächste Frist und „überfällig“, je nach Leserecht. Priorität, Fristen und Tags kommen über zwei neue lesende Ports aus den Modulen SLA und Tags; keine Migration. Die Oberfläche (pages/TicketList.tsx) zeigt die Ansichten Alle, Meine offenen und Überfällige, die Filterleiste, sortierbare Spaltenköpfe, anklickbare Zeilen, „Neues Ticket“ als Dialog mit Nachfrage vor dem Verwerfen und eine schmale Auswahlleiste; der Zustand steht in der Adresse. Prüfungen lokal mit PostgreSQL 16 und Java 21: TicketsApiTest, SlaApiTest, TagsApiTest, die Vertragstests und ModuleStructureTest grün; 187 Unit Tests, Typprüfung und die Browsertests ticket-list, app, design, tags-bulk und portal grün. Zeitmessung lokal mit einem Projekt mit 4501 Tickets und je 20 Aufrufen: p95 unter 90 ms für die gemessenen Sortierungen und Filter; die volle Referenzlast T15 wurde nicht gemessen.

**Grenzen und Auslegungen:** Die Oberfläche wählt je Filter einen Wert, der Server nimmt mehrere. Filter und Sortierungen ohne Leserecht bleiben wählbar; die Liste nennt dann den Grund und bietet „Filter zurücksetzen“. Die Textsuche der Liste sucht Teiltext in Titel und Beschreibung und die Kennung, sie ist nicht die Volltextsuche der Seite „Suche“. Tags und Änderungsdatum sind nicht sortierbar. Der Tagfilter ist eingeklappt und die Massenänderung öffnet sich erst mit „Tags ändern“. Die Projektseite mit Ticketliste nutzt die volle Breite.

**Nächster Schritt:** Abnahme durch Holger, danach TASK-182.

## TASK-182 Neue Ticketseite (Welle 3 Teil 2)

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261225-uiwave2-01 · **Aktualisiert:** 2026-12-25

**Bezug:** REQ-TKT-001, REQ-UX-001; Befunde B7 und B11 des Reviews; DEC-203. **Abhängigkeiten:** TASK-181 auf main. **Arbeitsstand:** Ergebnis auf Branch claude/project-thread-cgczv6, TASK-181 ist auf main. Der schnelle Ablauf gilt nicht (gemeinsame Bausteine und größere Umbauten).

**Umfang:**
1. Kopf mit Kennung, Titel, Status, Zuständigkeit, Priorität und Frist.
2. Hauptspalte mit Beschreibung und den Reitern „Aktivität“ (Kundengespräch und Historie), „Zeiten“ und „Anhänge“; Randspalte nur mit Eigenschaften.
3. Ungespeicherte Änderungen mit einer sichtbaren Leiste zum Speichern.

**Nicht Teil:** Interne Notizen oder Kommentare, neue Fachfunktionen, Vertrag, Migration, Rechte.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Alle heutigen Aktionen der Ticketseite sind weiter erreichbar und verhalten sich gleich, einschließlich Versionskonflikt und Feldrechten.
2. Auf dem Telefon stehen Gespräch und Beschreibung vor den Eigenschaften.

**Ergebnis:** Kopf mit Status, Zuständigkeit, Priorität und nächster Frist (dieselbe Regel wie in der Ticketliste); Hauptspalte mit Titel und Beschreibung und den Reitern Aktivität (KI Zusammenfassung, Kundengespräch, Historie), Zeiten und Anhänge; Randspalte mit Status, Zuständigkeit, Typ, eigenen Feldern, Priorität und Fristen, Kunde und Kontakt, Tags, Anforderungen und Git; Leiste mit den ungespeicherten Feldern, Speichern und Verwerfen mit Nachfrage. Speichern, Versionskonflikt, Feldrechte, KI Zusammenfassung und Antworten arbeiten wie bisher, ohne neuen Vertrag, Migration oder Rechte.

**Grenzen:** Titel, Status und Zuständigkeit lassen sich nicht direkt im Kopf ändern, sondern in Inhalt und Eigenschaften. Git, Anhänge und Anforderungen sind nicht einklappbar (B7 nur teilweise). Die Reiter stehen nicht in der Adresse. Browsertests laufen gegen das Modell im Speicher, nicht gegen den echten Server.

**Nächster Schritt:** Abnahme durch Holger, danach TASK-183.

## TASK-183 Start als persönlicher Arbeitsplatz (Welle 3 Teil 3)

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261225-uiwave2-01 · **Aktualisiert:** 2026-12-25

**Bezug:** REQ-UX-001; Befund B9 des Reviews; DEC-203. **Abhängigkeiten:** TASK-181 auf main. **Arbeitsstand:** Ergebnis auf Branch claude/project-thread-cgczv6. Branch claude/project-thread-cgczv6. Der schnelle Ablauf gilt nicht (gemeinsame Bausteine und größere Umbauten).

**Umfang:**
1. Karten „Mir zugewiesen“, „Fristen in Gefahr“, „Zuletzt angesehen“, „Neue Kundenantworten“ und „Meine Woche“, jeweils nur mit dem, was die Person heute lesen darf.
2. Kurze Begrüßung; die Karte zum Unternehmensauftritt entfällt; das Anordnen der Karten bleibt.

**Nicht Teil:** Benachrichtigungen, serverseitig gespeicherte Vorlieben, neue Rechte; eine Vertragsergänzung nur lesend, falls die vorhandenen Endpunkte nicht reichen.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Jede Karte hat Lade, Leer und Fehlerzustand und zeigt ohne Recht nichts.
2. „Zuletzt angesehen“ liegt nur im Browser und enthält nach dem Abmelden nichts für die nächste Person.

**Ergebnis:** Startseite mit den Karten Mir zugewiesen, Fristen in Gefahr, Neue Kundenantworten, Zuletzt angesehen, Meine Woche und Meine Projekte; die Karten zur Suche und zum Auftritt entfallen. Dazu der lesende Endpunkt `GET /api/v1/tickets/work` (Vertrag ergänzt, ohne Migration und neue Rechte), weil kein vorhandener Endpunkt die eigenen offenen und die fristgefährdeten Tickets über alle Projekte liefert. „Zuletzt angesehen“ speichert im Browser nur Anmeldenamen, Projektkennung und Nummer, liest die Tickets mit den heutigen Rechten neu und wird beim Abmelden gelöscht. Prüfungen: `SlaApiTest` (neuer Fall zu Rechten und Fristen), `TicketsContractTest`, `TicketsApiTest`, `ModuleStructureTest`, `SlaContractTest` gegen PostgreSQL 16; Browsertests `start` (neu), `design`, `app`, `components`, `ticket-page`; Typprüfung, Testdateien, Build.

**Grenzen:** Der neue Endpunkt liest je Projekt die Ticketliste und ist nicht mit dem Lastprofil T15 gemessen. Je Karte höchstens zehn Tickets (fünf Antworten und zuletzt angesehene), ohne Seite für alle eigenen Tickets über Projekte. Zuletzt angesehen gilt nur für diesen Browser; läuft eine Sitzung ohne Abmelden ab, bleiben die Kennungen gespeichert und werden nur derselben Anmeldung wieder gezeigt. Ein Projekt, in dem die Person Status oder Zuständigkeit nicht lesen darf, erscheint in den beiden Ticketkarten nicht. Die Browsertests laufen gegen das Modell im Speicher.

**Nächster Schritt:** Abnahme durch Holger, danach TASK-184.

## TASK-184 Kundenportal mit Gesprächsansicht und Statusband (Welle 3 Teil 4)

**Status:** BEREIT ZUR PRÜFUNG · **Verantwortlich:** claude-20261225-uiwave2-01 · **Aktualisiert:** 2026-12-25

**Bezug:** REQ-PORTAL-001, REQ-UX-001; Befund B20 des Reviews; DEC-203. **Abhängigkeiten:** TASK-180 auf main. **Arbeitsstand:** Ergebnis auf Branch claude/project-thread-cgczv6. Branch claude/project-thread-cgczv6. Der schnelle Ablauf gilt nicht (gemeinsame Bausteine und größere Umbauten).

**Umfang:**
1. Gespräch als Sprechblasen mit Absender und Zeit, Antwortfeld am Ende mit sichtbarer Dateiablage.
2. Statusband am Kopf der Anfrage (Eingegangen, In Bearbeitung, Erledigt); Filter in einer Zeile.

**Nicht Teil:** Neue Rechte oder Sichtbarkeiten; interne Angaben; eine Vertragsergänzung nur lesend, falls das Statusband sie braucht.

**Abnahmekriterien:** Vorschlag, zur Prüfung:
1. Das Portal zeigt keine Angabe, die es heute nicht zeigt, außer der Einordnung des sichtbaren Status in die drei Stufen.
2. Antworten und Anhängen verhalten sich wie bisher.

**Ergebnis:** Statusband Eingegangen, In Bearbeitung, Erledigt am Kopf der Anfrage aus der Kategorie des sichtbaren Status (ohne Leserecht auf den Status oder bei einem nicht mehr angebotenen Status fehlt es), Gespräch als Sprechblasen mit Absender und Zeit, Dateiablage zum Ziehen oder Auswählen bei Antwort und neuer Anfrage, Filter auf breiten Fenstern in einer Zeile, Portal bis 64 rem breit. Ohne Vertrag, Migration und Rechte. Prüfungen: Browsertest `portal` (23 Fälle, einer neu), Typprüfung, Testdateien, Build.

**Grenzen:** Ein wieder geöffnetes Ticket erscheint je nach Status erneut als Eingegangen oder In Bearbeitung. Die Absender bleiben Support, Sie und Ihre Organisation; Namen zeigt das Portal weiterhin nicht. Die Browsertests laufen gegen das Modell im Speicher.

**Nächster Schritt:** Abnahme durch Holger.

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
