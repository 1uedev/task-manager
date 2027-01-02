# Eigene Gegenprüfung von TASK-197 vor dem Ergebnis PR

Gegenprüfung im Stil der Codex Berichte gegen den fertigen Stand des Branches `claude/project-thread-0pnb1a`, je Klasse von Wegen, die einen Portalbeitrag lesen, zählen, anlegen oder markieren. Sie ersetzt keine getrennte Prüfung. Nur gezielte Tests liefen, keine vollständigen Suiten und keine Mutationsläufe.

## Ergebnis

Keine offenen Befunde im Umfang. Jede Klasse ist über die genannten Varianten durch einen Test belegt. Eine Gegenprobe (Beiträge ohne `joined_at` geschrieben) macht beide Listentests rot. Drei Abweichungen vom Wortlaut der Reservierung sind als Grenzen benannt und im Eintrag in TODO.md nachgezogen (Abschnitt 7).

## 1. Anlegen eines Beitrags

`PortalRepository.insert` ist die einzige Stelle, die `helpdesk_portal_post` füllt (nachgesehen: keine weitere `insert into`). Ein Beitrag mit `author_kind` `customer` erhält `joined_at` gleich `created_at`, jede Antwort des Supports nicht.

| Variante | Ergebnis | Beleg |
| --- | --- | --- |
| Beitrag an Ticket ohne zuständige Person | in der Liste, `kind` `post` | `PortalConversationApiTest.aPortalPostIsANewAnswerUntilSomeoneMarksItAsSeen` |
| Beitrag an Ticket mit zuständiger Person | ebenso | ebenda |
| Antwort des Supports über das Portal | nicht in der Liste, `newAnswer` false, 409 beim Markieren | ebenda, `postsOfAnEarlierCustomerStayNewAndPostsOfTheSupportNeverAre` |
| Kundenwechsel nach dem Beitrag | Beitrag bleibt neu, keine Antwort des Supports wird neu | `postsOfAnEarlierCustomerStayNewAndPostsOfTheSupportNeverAre` |
| Datenbank: Markierung ohne `joined_at`, halbe Markierung, `joined_at` an Antwort des Supports | verweigert | `PortalNewAnswersMigrationTest` |

## 2. Lesen der Liste

| Variante | Ergebnis | Beleg |
| --- | --- | --- |
| Mitglied mit allen Rechten | sieht Mails und Beiträge gemeinsam, neueste zuerst | `mailsAndPostsShareOneListInTheOrderOfTheirArrival` |
| ohne `helpdesk.reply`, ohne `ticket.read`, ohne Leseregel `mail` | leere Liste | `aPortalPostIsANewAnswerUntilSomeoneMarksItAsSeen` |
| Portalkonto | keine Liste | ebenda |
| Ticket in ein anderes Projekt verschoben | nicht in der Liste | `aPostWhoseTicketLeftTheProjectIsUnknown` |
| mehr als 100 Einträge (50 Mails, 50 Beiträge, gemischte Zeiten) | genau 100, geordnet, je 50 | `theListOfNewAnswersStopsAtOneHundredEntriesInAllKinds` |
| Gleichstand der Zeit | Kennung als Text wie in der Datenbank (ein Vergleich als `UUID` in Java ordnet anders und wurde ersetzt) | Code `AnswerService.list` |
| Text des Beitrags | steht nicht in der Liste | erster Test |

## 3. Markieren

Sperrfolge wie bei Mails: Rechte, Projektzeile, Beitragszeile `FOR UPDATE`, Ticketzeile `FOR SHARE`. Andere Schreiber der Beitragszeilen gibt es nicht (nur `insert` und die Markierung), daher keine gegenläufige Folge. Das Anlegen eines Beitrags hält die Ticketzeile und fügt nur eine neue Zeile ein.

| Variante | Ergebnis | Beleg |
| --- | --- | --- |
| ohne If-Match, falsche Version | 428, 412 | erster Test |
| zweites Markieren, Antwort des Supports | 409 `helpdesk.answer_not_new` | ebenda |
| unbekannte Kennung, ohne Mitgliedschaft, ohne `ticket.read` | 404 `helpdesk.message_not_found` | ebenda |
| ohne Recht einer Antwort, ohne Leseregel | 403 | ebenda |
| Ticket aus dem Projekt verschoben | 404, nichts geändert, danach nach Rückkehr 200 | `aPostWhoseTicketLeftTheProjectIsUnknown` |
| zwei gleichzeitige Markierungen | 200 und 412, eine Versionsstufe, ein Audit | `twoPeopleWhoMarkAPostAtOnceLeaveOneMarking` |
| gehaltene Sperre | 503 `helpdesk.busy`, nichts geändert, danach 200 | `aHeldPostAnswersBusyAndIsNotMarked` |
| Mail | unverändert (Tests von TASK-067 und TASK-088 liefen gezielt mit) | `HelpdeskApiTest` |
| Audit, Person, Zieltyp `post`, Ticket unverändert | geprüft | erster Test |

Offen nicht geprüft: eine Sperre der Ticketzeile, die beim Markieren eines Beitrags während einer Verschiebung wartet (für Mails gibt es den Test `aTicketThatLeavesTheProjectWhileTheMarkingWaitsMakesTheAnswerUnknown`). Der Code für Beiträge ist derselbe Ablauf mit denselben zwei Prüfungen vor und nach der Sperre.

## 4. Ticketansicht

`GET …/helpdesk/portal-posts` nennt `newAnswer` und `version` je Beitrag, die Oberfläche zeigt Marke und Knopf nur mit `answerSeenAllowed`. Belege: erster Test (Flags), Browsertests `a new post is marked in the ticket…` (Marke, Knopf, Hinweis, Fokus, Konflikt) und `a person without the rights of a reply…` (Marke ohne Knopf).

Nachtrag nach dem ersten CI Lauf: `PortalConversation.posts` las die Tabelle zuerst dreimal (Beiträge, Marken, Versionen). Der Lesebericht der KI Assistenz (`AssistApiTest.everyReadOfTheSourcesOfATicketRunsInOneRepeatableReadTransaction`) verlangt, dass jede Quelltabelle je Aufbau genau einmal gelesen wird, und wurde rot. Jetzt liest `PortalRepository.postsWithAnswerState` Beiträge, Version und Zustand in einer Anweisung; der Test ist wieder grün. Klasse: jeder Weg, der Portalbeiträge für die Assistenz oder die Ticketansicht liest, geht durch diese eine Methode (nachgesehen: `PortalConversation.posts` ist der einzige Aufrufer, auch für `ConversationReader`).

## 5. Migration

V0080 lässt bestehende Beiträge ohne `joined_at`, `seen_at` und `seen_by`, die Version steht auf 1: `PortalNewAnswersMigrationTest` (Migration bis V0079, Beiträge anlegen, weiter migrieren, Zeilen prüfen). Die Listen der Migrationen (`lifecycle-check.sh`, `DatabaseFoundationTest`, `ApplicationLifecycleTest`) sind nachgeführt. `MigrationConventionTest`, `ModuleStructureTest` und `DatabaseFoundationTest` liefen.

## 6. Oberfläche und Testersatz

Eingangsseite und Startseite zeigen „Beitrag im Kundenportal“ ohne Absender und ohne Text; der Testersatz kennt Beiträge wie der Server (Liste, Markieren, Flags, Reihenfolge, Kappung, Rechte). Browsertests: `helpdesk.test.mjs` (drei neue Fälle), `start.test.mjs` (Karte). Gezielt liefen außerdem die Dateien `helpdesk`, `start`, `portal`, `ticket-page` und die Portalfälle der Assistenz, alle grün.

## 7. Abweichungen vom Wortlaut der Reservierung

1. **Kein Anzeigename des Portalkontos.** Das Helpdesk Modul hat keinen Zugriff auf Anzeigenamen; eine neue Schnittstelle der Kontenverwaltung läge außerhalb dieses Auftrags. Bei einem Beitrag sind `fromAddress`, `fromName` und `subject` `null`, die Liste nennt das Ticket. Benannte Grenze.
2. **`newAnswers` der Ticketansicht** bleibt bei Mails; die Beiträge tragen ihre Marke in `portal-posts` (Umfang 4 angepasst).
3. **Die Markierung eines Beitrags erzeugt keine eigene Antwortform:** `POST …/seen` liefert wie bei Mails nur `id` und `version`.

## 8. Nicht geprüft

Vollständige Suiten, Mutationsläufe und der Lauf der CI. Die Migrationsliste im Lauf `lifecycle-check.sh` (Docker) lief lokal nicht.
