# Screenshots der aktuellen Oberfläche (TASK-152)

Aufgenommen am 7. Dezember 2026 in Chromium bei 1280 mal 860 Pixeln (mobil 320 Pixel breit) gegen den Stand von main nach TASK-150 (Commit 68bffb8 und dieser Aufgabe), gebaut wie im Vorführimage (Oberfläche in das Backend gepackt) mit Java 21 statt 25 und PostgreSQL 16 statt 18.6 auf der Maschine, die Hintergrundaufträge im selben Prozess. Die Daten stammen aus `demo seed --profile demo` mit dem Beispiellogo, tools/demo/git-examples.sql und den Ergänzungen von [tools/screenshots/prepare.py](../../../tools/screenshots/prepare.py). Alle Konten, Kunden, Texte und Buchungen sind synthetisch; Passwörter stehen nirgends im Repository. Die Bilder sind auf 256 Farben reduziert. Die Aufnahmen 01-anmeldung und 36-anmeldung-englisch stammen vom 8. Dezember 2026 (TASK-154) aus derselben Umgebung. Sie ersetzen nicht die älteren Bilder aus [TASK-030](../task-030/README.md) und [TASK-036](../task-036/README.md), die die damaligen Prüfabläufe belegen, sondern zeigen den heutigen Stand aller Bereiche.

## Was über die Demodaten hinaus eingerichtet wurde

Die Demodaten bringen keine Zeitrechte und keine KI Einrichtung mit (die KI Demo gehört zu TASK-128). Für die Bilder hat `prepare.py` deshalb nur in dieser Aufnahme:

- den Gruppen Verwaltung Demo und Projektleitung `time.book`, `time.read`, `time.manage` und `ai.use`, der Gruppe Entwicklung `time.book` und `ai.use` gegeben,
- sechs Zeitbuchungen von `admin` in der laufenden Woche angelegt,
- einen Ollama Zugang „Ollama lokal“ mit dem Modell „Demo Modell“ für alle vier Anwendungsfälle eingetragen. Dahinter lief kein Modell, sondern der Testersatz [tools/screenshots/ai_standin.py](../../../tools/screenshots/ai_standin.py) auf 127.0.0.1, mit `TASK_MANAGER_AI_PLAIN_HTTP_HOSTS=127.0.0.1`. Er antwortet je Anwendungsfall mit einem festen Vorschlag. Die Bilder 06, 07, 15 und 18 zeigen deshalb die Oberfläche der KI Unterstützung, nicht die Qualität eines Modells; ihre Texte stammen nicht aus den Quellen.

Die Prüfwarteschlange und die SLA Eskalationen sind leer: Die Demodaten haben kein Postfach, und die erste Eskalationsstufe wird erst 96 Minuten Bürozeit nach dem Anlegen erreicht.

## Wiederholen

```sh
# Anwendung mit Demodaten wie in docs/DEMO.md, dazu für die KI Bilder TASK_MANAGER_AI_PLAIN_HTTP_HOSTS=127.0.0.1
# (in der Vorführumgebung über compose.override.yaml) und eine Anwendung, die 127.0.0.1:11434 des Testersatzes erreicht.
python3 -I tools/screenshots/prepare.py               # TASK_MANAGER_URL, TASK_MANAGER_DEMO_PASSWORD
python3 -I tools/screenshots/ai_standin.py &          # Testersatz für Ollama auf 127.0.0.1:11434
node tools/screenshots/take.cjs AUSGABEORDNER          # Playwright mit Chromium
python3 tools/screenshots/reduce.py AUSGABEORDNER     # 256 Farben, braucht Pillow
```

`take.cjs` sucht Projekte, Wikiseite und Anforderung über die API und öffnet jedes Bild in einem frischen Reiter derselben Sitzung, damit eine ungespeicherte Eingabe des vorigen Bilds das nächste nicht aufhält. Vor jedem Bild ohne Anmeldung wartet es, bis das Logo geladen ist, und bricht nach 10 Sekunden ohne Logo mit Fehler ab (TASK-154): Die Anmeldeseite lädt den öffentlichen Auftritt erst nach dem ersten Zeichnen, und die erste Aufnahme von 01-anmeldung am 7. Dezember 2026 zeigte deshalb noch den Platzhalter. `demo verify` gehört danach, nicht davor: es ändert einen Tickettitel und hängt eine Datei an.

## Bilder

| Datei | Inhalt | Konto |
|---|---|---|
| [01-anmeldung.png](01-anmeldung.png) | Anmeldeseite mit Beispiellogo, Name und Akzentfarbe vor der Anmeldung (TASK-081) | ohne |
| [02-start.png](02-start.png) | Startseite mit Seitenleiste, Schnellsuche und verschiebbaren Karten | admin |
| [03-projekte.png](03-projekte.png) | Projektliste | admin |
| [04-ticketliste.png](04-ticketliste.png) | Ticketliste von HELP mit Tagfiltern (TASK-073) | admin |
| [05-ticket.png](05-ticket.png) | Ticket HELP-1, ganze Seite: Felder, KI Zusammenfassung, Priorität und Fristen, Kunde und Portalgespräch, Zeiten, Tags, Anforderungen mit Hinweis auf eine neuere Revision, Anhänge, Git, Historie | admin |
| [06-ki-zusammenfassung.png](06-ki-zusammenfassung.png) | KI Zusammenfassung mit Sachstand, offenen Punkten und Quellenverweisen (TASK-126) | admin |
| [07-portalantwort-ki-entwurf.png](07-portalantwort-ki-entwurf.png) | Antwort im Portal mit Entwurf der KI im Textfeld, ganze Seite (TASK-126) | admin |
| [08-projekt-konfiguration.png](08-projekt-konfiguration.png) | Projekteinstellungen mit Tickettypen, Status, Abläufen und eigenen Feldern (TASK-044) | admin |
| [09-projekt-rechte.png](09-projekt-rechte.png) | Rechte des Projekts für die Gruppe Projektleitung | admin |
| [10-projekt-git.png](10-projekt-git.png) | Freigegebene Repositories von WEB (TASK-111) | admin |
| [11-suche.png](11-suche.png) | Suche „Alle“ nach „Drucker“ über Tickets, Projekte, Wiki und Anforderungen (TASK-104) | admin |
| [12-board.png](12-board.png) | Board Vorschau mit Beispieldaten (Kanban nach V1) | admin |
| [13-zeiten.png](13-zeiten.png) | Meine Zeiten mit Wochensumme, Korrigieren und Stornieren (TASK-069) | admin |
| [14-wiki.png](14-wiki.png) | Wikiseite „Helpdesk Handbuch“ mit Seitenbaum und Sprachleiste (TASK-093, TASK-094) | admin |
| [15-wiki-ki-ueberarbeitung.png](15-wiki-ki-ueberarbeitung.png) | Editor mit KI Überarbeitung, Vergleich und Übernahme in den Editor (TASK-127) | admin |
| [16-anforderungen.png](16-anforderungen.png) | Anforderungsliste von HELP mit Filtern (TASK-096) | admin |
| [17-anforderung.png](17-anforderung.png) | ANF-1 mit Kriterien, eigenen Feldern, Revisionen und Verknüpfungen (TASK-096 bis TASK-098) | admin |
| [18-anforderung-ki-pruefung.png](18-anforderung-ki-pruefung.png) | KI Prüfung der gezeigten Revision mit Befunden (TASK-127) | admin |
| [19-konten.png](19-konten.png) | Konten mit Einmalpasswort, LDAP, Portalkonten und Protokoll (TASK-045 bis TASK-047, TASK-075) | admin |
| [20-gruppen.png](20-gruppen.png) | Gruppen und Rechte | admin |
| [21-helpdesk.png](21-helpdesk.png) | Helpdesk mit Postfächern, Kunden, Kontakten und Mailvorlage (TASK-057, TASK-082) | admin |
| [22-pruefwarteschlange.png](22-pruefwarteschlange.png) | Prüfwarteschlange, hier leer | admin |
| [23-servicefristen.png](23-servicefristen.png) | Geschäftszeitenkalender und SLA Regeln mit Eskalationsstufen (TASK-068, TASK-070) | admin |
| [24-sla-eskalationen.png](24-sla-eskalationen.png) | Liste „SLA Eskalationen“, hier leer | admin |
| [25-hintergrundauftraege.png](25-hintergrundauftraege.png) | Hintergrundaufträge mit Zustand und Liste (TASK-054) | admin |
| [26-tags.png](26-tags.png) | Tagkatalog des Unternehmens mit Pflege und Zusammenführen (TASK-072) | admin |
| [27-erscheinungsbild.png](27-erscheinungsbild.png) | Erscheinungsbild mit Name, Akzentfarbe, Beispiellogo und Vorschau von Anwendung, Anmeldung, Portal und Mail | admin |
| [28-git.png](28-git.png) | Eigene Git Verbindungen und Verwaltung der Instanzen (TASK-111) | admin |
| [29-ki.png](29-ki.png) | KI Verwaltung mit Anwendungsfällen, Anbietern, Modellen, Skills und Grenzen (TASK-125) | admin |
| [30-englisch-ticket.png](30-englisch-ticket.png) | Ticket auf Englisch | anna |
| [31-dunkel-projekt.png](31-dunkel-projekt.png) | Projekt WEB in dunkler Darstellung | anna |
| [32-mobil-ticket.png](32-mobil-ticket.png) | Ticket bei 320 Pixel Breite | ben |
| [33-portal-liste.png](33-portal-liste.png) | Kundenportal mit den Anfragen von Nordwerk, ganze Seite (TASK-075, TASK-076) | lea.nordwerk |
| [34-portal-anfrage.png](34-portal-anfrage.png) | Anfrage HELP-1 im Portal mit Verlauf und Antwortfeld | lea.nordwerk |
| [35-portal-englisch.png](35-portal-englisch.png) | Kundenportal auf Englisch | tom.suedtechnik |
| [36-anmeldung-englisch.png](36-anmeldung-englisch.png) | Anmeldeseite auf Englisch mit Beispiellogo (TASK-154) | ohne |

## Grenzen

Ein Browser (Chromium), keine Prüfung mit Screenreader. Bilder ohne Mailabruf und ohne erreichte Eskalation. Die Aufnahme lief nicht im Vorführimage, sondern mit derselben Anwendung für Java 21 gebaut und PostgreSQL 16; die Oberfläche ist dieselbe.
