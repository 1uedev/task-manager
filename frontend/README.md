# React Oberfläche

Oberfläche des Task Managers mit React und TypeScript. TASK-023 legte Rahmen, Navigation, Sprachumschaltung, erzeugten API Client und gemeinsame Zustände an, TASK-036 die Gestaltung mit Seitenleiste, Hell und Dunkel, Drag and Drop und dem Erscheinungsbild. TASK-030 macht daraus die durchgängige Oberfläche: Anmeldung mit Pflichtwechsel, Konten, Projekte mit Mitgliedern und Tags, Tickets mit Feldrechten, Historie und Konfliktbehandlung, Suche sowie Gruppen und Rechte, alles gegen die echten Endpunkte. Seitdem kamen mit jedem Paket die Seiten der Fachmodule dazu (Abschnitt Fachseiten seit TASK-030 unten); Screenshots aller Bereiche mit dem Beispiellogo stehen in [docs/screenshots/task-152](../docs/screenshots/task-152/README.md). Nur das Board ist weiterhin eine Vorschau mit Beispieldaten (Kanban folgt nach V1, DEC-041). Versionen stammen aus [TECHNICAL_BASELINE.md](../docs/TECHNICAL_BASELINE.md).

## Voraussetzungen und Befehle

Node.js 24.22.0 mit npm 11.19.1 (`engines` und `packageManager` legen das fest) und für die Browserprüfung ein Chromium basierter Browser. Vom Repository-Stamm:

```sh
cd frontend
npm ci --ignore-scripts
npm run verify        # Typen erzeugen, Typprüfung, Unit-Tests, Build
npm run test:browser  # echter Browser, Deutsch und Englisch, Tastatur (braucht den Build)
npm run dev           # lokaler Entwicklungsserver, leitet /api an http://127.0.0.1:8080 weiter
```

`npm run dev` und `npm run preview` leiten `/api` an ein lokal laufendes Backend weiter (Ziel änderbar mit `TASKMANAGER_API`), damit Sitzungs- und CSRF-Cookie auf derselben Herkunft bleiben. Ohne Backend zeigt die Oberfläche das Standardorange und die Seite Erscheinungsbild nur eine Vorschau.

Die Browserprüfung startet einen kleinen Server für `dist/` und nutzt das installierte Chrome; der Server liefert nur Dateien innerhalb von `dist/` aus. Dateipfade der Tests werden mit `fileURLToPath` gebildet. Linux, auch mit Leerzeichen und Umlauten im Verzeichnisnamen, ist geprüft; Windows nicht (die Korrektur nach dem Befund F4 ist dort ungeprüft). Mit `TASKMANAGER_BROWSER=/Pfad/zum/chrome` lässt sich eine andere Chromium Datei angeben. Der Workflow [frontend.yml](../.github/workflows/frontend.yml) führt beides auf einem frischen Runner aus, lehnt übersprungene Tests ab und prüft, dass die erzeugten Typen nicht von Hand abweichen.

Als Browserziel gelten aktuelle Chromium basierte Browser (Entscheidung DEC-056). Andere Browser und feste mobile Mindestansichten sind noch nicht festgelegt; die Prüfung stellt nur sicher, dass bei 320 Pixel Breite nichts horizontal gescrollt werden muss.

## Aufbau

| Pfad | Inhalt |
|---|---|
| `src/app` | Rahmen mit Sprunglink, Seitenleiste, Navigation, Hauptbereich; Anmeldezustand (`session.tsx`); Seitenwahl über den URL-Anker mit Schutz ungespeicherter Eingaben (`route.ts`, `hooks.ts`); kleine Bausteine (`ui.tsx`); Symbole; `useReorder` für Drag and Drop mit Tastatur; `preferences.ts` als einziger Browserspeicher |
| `src/i18n` | Übersetzungskern, Kataloge `de.ts` und `en.ts`, Formatierung |
| `src/brand` | Unternehmensauftritt: Akzentfarbe, Schrift auf dem Akzent, abgeleitete Farben, Hell und Dunkel, Laden vom Server |
| `src/api` | Erzeugte Typen aller Verträge, Client mit CSRF-Token und Sitzungsende, Fachaufrufe mit Laufzeitprüfung (`product.ts`), Fehlerabbildung, synthetische Antworten für Unit-Tests |
| `src/states` | Gemeinsame Zustandsansichten (Laden, leer, Fehler, Erfolg) |
| `src/pages` | Anmeldung und Passwortwechsel, Start, Projekte, Projekt mit Konfiguration, Rechten und Git, Ticket mit Anhängen, Helpdesk, Fristen, Zeiten, Anforderungen, Git und KI, Suche, Prüfwarteschlange, SLA Eskalationen, Zeiten, Wiki, Anforderungen, Konten mit LDAP und Portalkonten, Gruppen und Rechte, Helpdesk, Servicefristen, Hintergrundaufträge, Benachrichtigungen, Tags, Erscheinungsbild mit Mailvorlage, Git, KI, Kundenportal, Board-Vorschau; dazu die Hilfen der KI Unterstützung (`assistRun.ts`, `clickState.ts`, `copyAttempt.ts` und weitere) |
| `tests` | Unit-Tests (`node --test`), `tests/browser` für die Browserprüfung mit einem Testbackend nach den Verträgen (`backend.mjs`) |

Es gibt bewusst nur drei Laufzeitabhängigkeiten: React, React DOM und openapi-fetch. Eine Routing-, Übersetzungs- oder Komponentenbibliothek ist nicht gewählt; das bleibt eine spätere Entscheidung (TECHNICAL_CONTRACTS.md).

## Sprachen

- Texte stehen ausschließlich in den Katalogen. Komponenten übergeben nur Schlüssel; ein Test weist Text zwischen Tags und in Attributen in Komponenten ab.
- Deutsch ist der Quellkatalog, Englisch muss dieselben Schlüssel und Platzhalter haben. Der Typ `Record<MessageKey, Message>` und ein Test erzwingen das.
- **Rückfallregel:** gewählte Sprache, dann Englisch, dann der Schlüssel selbst. Jede Lücke wird gemeldet (Konsole), sodass sie auffällt.
- **Mehrzahl:** Einträge können Formen nach `Intl.PluralRules` haben (`one`, `few`, `many`, `other`). Zahlen in Texten werden in der Schreibweise der Sprache gesetzt.
- **Neue Sprache:** ein Katalog in `src/i18n` und ein Eintrag in `src/i18n/index.ts`, dazu der Anzeigename in allen Katalogen. Der Test `an additional test language works through the registry` belegt den Weg mit Polnisch als Testsprache, ohne Änderung an Komponenten.
- **Wahl:** gespeicherte Wahl, sonst Browsersprache, sonst Deutsch. `localStorage` wird nur in `src/app/preferences.ts` verwendet, und zwar für persönliche Anzeigeeinstellungen dieses Browsers: Sprache (`taskmanager.language`), Hell oder Dunkel (`taskmanager.theme`) und die eigene Reihenfolge von Navigation und Startkarten (`taskmanager.order.navigation`, `taskmanager.order.cards`) sowie die Kennungen der zuletzt geöffneten Tickets der angemeldeten Person (`taskmanager.recent`, TASK-183; nur Projektkennung, Nummer und Anmeldename, beim Abmelden gelöscht). Ein Test hält diese Liste fest und stellt sicher, dass kein anderer Code Browserspeicher nutzt. Sitzungsdaten gehören nicht dorthin (DEVELOPMENT_START.md).
- **Darstellung:** Datum, Zeit und Zahlen nutzen `Intl` mit der gewählten Sprache. Ausgetauschte Werte bleiben ISO 8601 beziehungsweise reine Zahlen. Dezimaleingaben werden in der Schreibweise der Sprache gelesen: nur die Trennzeichen dieser Sprache, Gruppen nur zu genau drei Ziffern, nur äußere Leerzeichen werden ignoriert. Mehrdeutige oder fehlerhafte Eingaben wie `1.5` im Deutschen oder `1 5` in jeder Sprache werden abgewiesen statt als 15 gelesen. Sprachen mit Leerzeichen als Gruppentrenner (zum Beispiel Französisch) akzeptieren dafür normale, geschützte und schmale geschützte Leerzeichen. Die Zeitzone der Beispieldarstellung ist fest (`Europe/Berlin`); die Benutzereinstellung folgt mit den Konten.

## Gestaltung und Unternehmensauftritt (TASK-036)

**Rahmen.** Seitenleiste mit Marke, Hauptnavigation und einklappbarer Verwaltung (Menschen, Service, System); oben rechts neben der Schnellsuche das Konto Menü mit Name, Sprache, Darstellung und Abmelden. Unter 48rem liegt die Navigation hinter einem Menüknopf (TASK-187). Die Schnellsuche zeigt ab dem zweiten Zeichen die ersten Treffer je Bereich, so wie die Suche der Person sie liefert; die Pfeiltasten wählen, die Eingabetaste öffnet, Esc schließt. Ohne gewählten Treffer führt die Eingabetaste wie bisher zum Objekt mit genau dieser Kennung oder zur Übersicht. Auf der Suchseite sind die Bereiche Reiter (TASK-188). Wiki und Anforderungen sind Bereiche eines Projekts und stehen in dessen Unternavigation (`pages/ProjectNav.tsx`); ihre Adressen und die Listen aller Projekte bleiben erhalten, erreichbar über die Seite Projekte. Hell, Dunkel oder wie das System; die Wahl gilt je Browser.

**Akzentfarbe.** Standard ist ein sattes Orange `#F97316`. Die Schrift auf dem Akzent wählt `textOn` (warmes Dunkel oder Weiß, notfalls Schwarz), damit sie immer mindestens 4,5 erreicht; Weiß auf dem Orange käme nur auf 2,8. Verweise und Akzenttexte nutzen eine aus dem Akzent abgeleitete Farbe, die gegen die Seitenfläche 4,5 erreicht. Ein Test prüft das für 4096 Farben in Hell und Dunkel, ein Browsertest misst jeden sichtbaren Text auf allen Seiten in beiden Darstellungen.

**Erscheinungsbild.** Beim Start fragt die Oberfläche `GET /api/v1/session` und mit vollständiger Anmeldung `GET /api/v1/appearance` ([Vertrag](../contracts/appearance.openapi.yaml)). Antworten werden zur Laufzeit geprüft; das Logo muss ein Pfad auf dem eigenen Server sein. Auf der Seite Erscheinungsbild zeigt die ganze Oberfläche die gewählte Farbe schon vor dem Speichern; beim Verlassen gilt wieder die gespeicherte. Speichern sendet `If-Match` mit der zuletzt gelesenen Version und das CSRF-Token aus dem Cookie `__Host-tm-csrf` (das einzige Cookie, das die Oberfläche liest, `src/api/csrf.ts`). Ein Logo wird per Ablegen oder Dateiauswahl als PNG, JPEG oder WebP bis 512 KiB sofort hochgeladen. Wer das Recht `appearance.manage` nicht hält (die Liste `rights` aus `GET /api/v1/session`), bekommt eine Vorschau mit Hinweis, und nichts wird gesendet; die eigentliche Prüfung macht der Server. Angemeldet wird über die Anmeldeseite (TASK-030).

**Drag and Drop.** Navigation (ohne Verwaltungsbereich), Startkarten, Logoablage und die Board-Vorschau (diese steht nicht in der Navigation und ist nur unter `#/board` erreichbar, bis das echte Board nach V1 folgt). Jede Verschiebung geht auch mit der Tastatur: Alt und Pfeiltasten auf dem Eintrag, bei Startkarten auf dem Griff, im Board auf der Karte (links und rechts wechseln die Spalte). Der Fokus bleibt auf dem verschobenen Element, und eine Live-Region sagt die neue Position an. Die Board-Vorschau ist als Beispieldaten gekennzeichnet und speichert nichts; Kanban selbst ist nach V1 geplant (DEC-041).

**Vorgänger.** `parseBrand` prüft weiterhin vollständige Auftritte (Name, Logo als Pfad der gleichen Herkunft oder `https`, vier Farben, Kontrast 4,5) und bleibt Grundlage für `brandToCssVariables`. Die synthetischen Beispielauftritte der Startseite aus TASK-023 sind durch die Seite Erscheinungsbild ersetzt.

## API Client und Fehler

Die Typen werden mit `npm run generate` aus [qualification.openapi.yaml](../contracts/qualification.openapi.yaml) (synthetischer Vertrag aus TASK-021, nur noch für Unit-Tests des Clients), [identity](../contracts/identity.openapi.yaml), [appearance](../contracts/appearance.openapi.yaml), [projects](../contracts/projects.openapi.yaml), [tickets](../contracts/tickets.openapi.yaml), [tags](../contracts/tags.openapi.yaml), [search](../contracts/search.openapi.yaml), [permissions](../contracts/permissions.openapi.yaml), [files](../contracts/files.openapi.yaml), [jobs](../contracts/jobs.openapi.yaml), [operations](../contracts/operations.openapi.yaml), [helpdesk](../contracts/helpdesk.openapi.yaml), [sla](../contracts/sla.openapi.yaml), [portal](../contracts/portal.openapi.yaml), [time](../contracts/time.openapi.yaml), [wiki](../contracts/wiki.openapi.yaml), [requirements](../contracts/requirements.openapi.yaml), [git](../contracts/git.openapi.yaml), [ai](../contracts/ai.openapi.yaml) und [assist](../contracts/assist.openapi.yaml) erzeugt und nie von Hand geändert; CI weist Abweichungen und fehlende Dateien ab.

- Antworten werden zur Laufzeit zusätzlich geprüft; erzeugte Typen sind nur Übersetzungszeitprüfung.
- `ETag` (Darstellungsversion, wird als `If-Match` gesendet) und `version` (Fachversion) bleiben getrennt.
- Die Fehlerbehandlung richtet sich nach HTTP-Status und stabilem `code`, nie nach Servertexten. Server `title` und `detail` werden nicht angezeigt. Statusbezogene Meldungen (kein Zugriff, nicht gefunden, Konflikt, Vorbedingung fehlt, nicht erreichbar, Netzwerkfehler) haben Vorrang; bei sonstigen 4xx und 5xx wird der bekannte Code übersetzt, unbekannte Codes fallen auf die Art zurück. Die Kennung `correlationId` wird als Referenz für den Support angezeigt.
- Das Problemformat der Backendgrundlage (`code`, `correlationId`, `instance` als `urn:uuid:`) wird verstanden. **Hinweis für die Produktverträge:** `Problem` im synthetischen Vertrag kennt `correlationId` und `instance` noch nicht und ist mit `additionalProperties: false` geschlossen. Der Produktvertrag muss beide Felder aufnehmen und das Schema für Erweiterungsfelder öffnen (Befund Q5 aus der Gegenprüfung von TASK-021).
- Abbruch: ein älterer Aufruf überschreibt nie eine neuere Auswahl.

## Bedienung und Zugänglichkeit

Umgesetzt und im Browser geprüft: Sprunglink als erster Tabulatorstopp, Landmarken (Seitenleiste als Kopfbereich, Navigation, Hauptbereich, Fußbereich), Drag and Drop mit Tastatur und Ansage, Kontrast aller sichtbaren Texte in Hell und Dunkel, aktuelle Seite per `aria-current`, Fokus auf die Seitenüberschrift nach einem Seitenwechsel, sichtbarer Fokusrahmen, Seitentitel je Seite und Sprache, Dokumentsprache, Beschriftungen mit Pflichtangabe, Hinweise und Fehler per `aria-describedby`, Fehlerzusammenfassung mit Fokus und Sprungverweisen, Fehler nie nur durch Farbe (Symbol, Wort „Fehler“, Rahmen), Statusmeldungen als Live-Regionen, reduzierte Bewegung und erzwungene Farben berücksichtigt.

**Grenzen:** Es gibt keine automatische Barrierefreiheitsprüfung (kein axe oder Lighthouse) und keine Prüfung mit einem Screenreader. Der verbindliche Standard, unterstützte Browser außerhalb von Chromium und mobile Mindestansichten sind laut REQ-UX-001 noch festzulegen. Die Kontrastmessung im Browser nimmt die Hintergrundfarbe der Vorfahren; Verläufe und Bilder misst sie nicht.

## Fachseiten (TASK-030)

**Anmeldung.** Vor der vollständigen Anmeldung zeigt die Oberfläche nur die Anmeldung, den Pflichtwechsel des Passworts oder den Hinweis, dass der Server nicht erreichbar ist. Fehlercodes der Identität werden übersetzt, die Wartezeit nach zu vielen Versuchen genannt. Jede 401 Antwort außerhalb der Sitzungsabfrage, etwa nach Deaktivierung oder Ablauf, führt zurück zur Anmeldung mit Hinweis. Abmelden beendet die Sitzung am Server.

**Rechte.** Welche Bereiche erscheinen, folgt der Rechteliste der Sitzung (unter anderem `accounts.manage`, `permissions.manage`, `projects.manage`, `appearance.manage`, `tags.manage`, `helpdesk.manage`, `sla.manage`, `jobs.manage`, `notifications.manage`, `git.manage`, `ai.manage`), den Zugriffsangaben der Fachantworten (etwa `access` bei Wiki und Anforderungen) und bei Tickets `writableFields`. Das ist nur Bedienhilfe; jede Prüfung macht der Server. Projektaktionen nennt die Projektantwort nicht, deshalb wird die Ticketanlage angeboten und eine Ablehnung verständlich gemeldet.

**Ticketliste (TASK-181).** `src/pages/TicketList.tsx` zeigt die Tickets eines Projekts mit den Ansichten Alle, Meine offenen und Überfällige, Filtern, Textsuche und sortierbaren Spalten; der Zustand steht in der Adresse (`ticketListState.ts`). Der Server filtert und sortiert über alle Tickets des Projekts und lehnt Felder ohne Leserecht ab. Neue Tickets entstehen in einem Dialog.

**Kundenportal (TASK-184).** `src/pages/PortalPage.tsx` zeigt am Kopf einer Anfrage das Statusband Eingegangen, In Bearbeitung, Erledigt nach der Kategorie des sichtbaren Status, das Gespräch als Sprechblasen mit Absender und Zeit (eigene rechts) und eine Dateiablage zum Ziehen oder Auswählen; Dateien werden erst mit der Nachricht gesendet. Die Filter stehen auf breiten Fenstern in einer Zeile.

**Startseite (TASK-183).** `src/pages/StartPage.tsx` zeigt die Karten Mir zugewiesen, Fristen in Gefahr, Neue Kundenantworten, Zuletzt angesehen, Meine Woche und Meine Projekte; sie lassen sich weiter anordnen. Die ersten beiden kommen aus `GET /tickets/work`, die Antworten aus der Liste der neuen Antworten (Mails und Beiträge aus dem Portal, TASK-197), die Woche aus den eigenen Buchungen. Jede Karte zeigt Laden, Leer und Fehler; ohne Projekt mit Zeitrecht fehlt die Woche. Zuletzt angesehene Tickets werden mit den heutigen Rechten neu gelesen.

**Ticketseite (TASK-182).** `src/pages/TicketPage.tsx` zeigt im Kopf Status, Zuständigkeit, Priorität und die nächste Frist, in der Hauptspalte Titel und Beschreibung und darunter die Reiter Aktivität (Zusammenfassung, Kundengespräch, Historie), Zeiten und Anhänge, daneben die Eigenschaften. Reiter ohne Leserecht fehlen. Alle Reiter bleiben geladen, Eingaben gehen beim Wechsel nicht verloren. Ungespeicherte Felder nennt eine Leiste am unteren Rand mit Speichern und Verwerfen (`src/app/tabs.tsx` für die Reiter). Auf schmalen Geräten stehen Beschreibung und Gespräch vor den Eigenschaften.

**Tickets.** Lesbare Felder werden gezeigt, schreibbare als Eingabe, verborgene als „für Sie verborgen“. Gesendet werden nur geänderte Felder mit `If-Match`. Bei einem Versionskonflikt lädt die Seite den aktuellen Stand und behält die eigenen Änderungen; bei einer Ablehnung (zum Beispiel weil ein Recht inzwischen entzogen wurde) lädt sie Ticket und Rechte neu. Statuswechsel bietet sie nur entlang der Übergänge an. Historie mit Namen, Werten in der Sprache der Konfiguration und Tagänderungen.

**Ungespeicherte Eingaben.** Ein Seitenwechsel über Navigation oder Adresse fragt nach, Ablehnen lässt Seite und Eingabe stehen; das Schließen des Fensters fragt über den Browser. Nach erfolgreichem Speichern wird nicht gefragt.

**Gemeinsame Bausteine (TASK-180).** `src/app/menu.tsx` (Zeilenaktionen), `src/app/dialog.tsx` (Dialog und Nachfrage) und `src/app/sort.tsx` (sortierbare Tabelle). Stufen für Aktionen: Knopf ohne Klasse (primär, höchstens einer je Ansicht), `secondary`, `tertiary` und `destructive`.

**Anlegen im Dialog (TASK-190).** `FormDialog` in `src/app/dialog.tsx` zeigt ein Anlegeformular im Dialog: Esc und Abbrechen fragen nur bei Eingaben nach und wirken nicht, während gesendet wird. So entstehen Tickets, Anforderungen („Neue Anforderung“ im Seitenkopf), Wikiseiten („Neue Seite“ am Baum, „Unterseite anlegen“ an der Seite) und gebuchte Zeiten („Zeit buchen“ im Seitenkopf, der Dialog bleibt für die nächste Buchung offen). Ohne gewählte Seite zeigt das Wiki die zuletzt geänderten Seiten. Die Detailseite einer Anforderung trägt Kennung und Titel als Seitenkopf. Konten und Kunden zeigen Zustände als Marken, die Tabellen des Helpdesks führen ihre Aktionen im Zeilenmenü.

**Verwaltung.** Konten anlegen, deaktivieren, wieder aktivieren und neues Einmalpasswort ausstellen; das Einmalpasswort erscheint nur einmal. Gruppen anlegen, Mitglieder, Aktionen je Unternehmen oder Projekt und Feldregeln Lesen und Schreiben setzen; jede Änderung gilt sofort. Wer sich selbst das Recht zur Gruppenverwaltung nimmt, landet auf der Startseite.

**Prüfung.** `tests/browser/app.test.mjs` prüft die Abläufe mit zwei unterschiedlich berechtigten Konten in mehreren Browserkontexten auf einem gemeinsamen Testbackend, `design.test.mjs` Kontrast aller Seiten in Hell und Dunkel, Erscheinungsbild und Drag and Drop; je Fachmodul gibt es eine eigene Datei unter `tests/browser` (zum Beispiel `helpdesk.test.mjs`, `portal.test.mjs`, `wiki.test.mjs`, `requirements.test.mjs`, `time.test.mjs`, `git.test.mjs`, `ai-assist.test.mjs`) gegen dasselbe Testbackend `backend.mjs`. Die echte Browserprüfung gegen Backend und PostgreSQL ist in [docs/screenshots/task-030](../docs/screenshots/task-030/README.md) beschrieben.

**Grenzen.** Diese Grenzen galten für den Stand von TASK-030; Typen, Status, Übergänge und eigene Felder sind seit TASK-044 je Projekt konfigurierbar, Anhänge kamen mit TASK-051, Tagfilter mit TASK-073. Weiterhin gilt: Gruppen lassen sich nicht umbenennen oder löschen, es gibt keine Kommentare und keine Projektarchivierung. Ein Screenreader und andere Browser als Chromium sind nicht geprüft.

## Fachseiten seit TASK-030

Kurzer Wegweiser; die Regeln stehen in der jeweiligen Aufgabe in DONE.md oder TODO.md und im Vertrag unter contracts/, die Bilder in [docs/screenshots/task-152](../docs/screenshots/task-152/README.md).

| Bereich | Seiten und Teile | Aufgaben |
|---|---|---|
| Projektkonfiguration | Reiter Einstellungen mit den Reitern Allgemein, Tickettypen, Status und Abläufe (auch Abläufe je Typ und Pflichtfelder je Übergang), Felder und Anforderungen; Leiste zum Speichern, Veröffentlichen und Verwerfen | TASK-044, TASK-052, TASK-189 |
| Konten | Einmalpasswort, Anzeigename, Protokoll, Wartezeit beenden, LDAP Anbindung, Umstellen auf lokal, Portalkonten | TASK-045 bis TASK-050, TASK-075 |
| Anhänge | Bereich Anhänge im Ticket mit Ablegen, Herunterladen und Entfernen, Sichtbarkeit für Kunden | TASK-051, TASK-053, TASK-076 |
| Hintergrundaufträge | Zustand der Warteschlange, Liste, Wiederholen und Abbrechen | TASK-054 bis TASK-056, TASK-065, TASK-066 |
| Benachrichtigungen | Absenderpostfach, Sprache, Schalter je Anlass und Liste der letzten Benachrichtigungen; jeder Ausgang des Speicherns hat einen bleibenden Hinweis mit Fokus, unsichere Benachrichtigungen lassen sich als geklärt vermerken; nur mit `notifications.manage`; die Mailadresse einer Person steht in der Kontenliste | TASK-194, TASK-196 |
| Betrieb | Betriebszustand mit Stufen für Datenbank, Dateispeicher, Aufträge, Antworten, Postfächer und Sicherung; nur mit `operations.read` | TASK-133 |
| Helpdesk | Postfächer, Kunden, Kontakte, Prüfwarteschlange, neue Kundenantworten, Antwort per Mail mit Prüfung und Bestätigung | TASK-057 bis TASK-067, TASK-088, TASK-091 |
| Servicefristen | Kalender, Regeln mit Eskalationsstufen, Priorität und Fristen am Ticket, Liste SLA Eskalationen | TASK-068, TASK-070, TASK-071 |
| Tags | Seite Tags und Projektreiter mit Farbe, Beschreibung und Zusammenführen, Massenänderung und Tagfilter in Ticketliste und Suche | TASK-072, TASK-073, TASK-086 |
| Kundenportal | eigene Oberfläche für Portalkonten mit Anfragen, Gespräch, Anhängen und Tags; Portalantwort im Ticket | TASK-075 bis TASK-080, TASK-083, TASK-084 |
| Unternehmensauftritt | Name, Farbe und Logo auf Anmeldeseite und im Portal, Vorschau, Mailvorlage „Antwort an Kunden“ | TASK-081, TASK-082, TASK-085, TASK-087, TASK-089, TASK-090 |
| Zeiten | Bereich Zeiten im Ticket, Seite Zeiten mit eigener Woche, Auswertung und CSV Export | TASK-069, TASK-092 |
| Wiki | Seitenbaum, Tiptap Editor, Entwurf, Veröffentlichung, Historie, Archiv, Sprachfassungen | TASK-093 bis TASK-095 |
| Anforderungen | Liste mit Filtern, Kriterien, Revisionen, Freigabe, Vergleich, Verknüpfungen, eigene Felder | TASK-096 bis TASK-101 |
| Suche | Übersicht „Alle“ und Reiter je Bereich, Schnellsuche oben mit Kennung und Treffern beim Tippen | TASK-102 bis TASK-110, TASK-188 |
| Git | eigene Verbindungen, Verwaltung der Instanzen, Freigabe je Projekt, Verknüpfungen an Ticket und Anforderung | TASK-111 bis TASK-124 |
| KI | Verwaltung von Anbietern, Modellen, Skills und Grenzen; Zusammenfassung und Antwortentwurf am Ticket, Prüfung der Anforderung, Überarbeitung im Wiki | TASK-125 bis TASK-127, TASK-129, TASK-130, TASK-138, TASK-141 bis TASK-150 |
