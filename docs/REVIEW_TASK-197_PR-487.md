# Claude Schlussprüfung · TASK-197 · PR #487

**Empfehlung · Annehmen, mit einer Entscheidung für Holger (F1) und fünf Hinweisen ohne Pflicht (H1 bis H5).** Ich habe keinen Weg gefunden, auf dem ein Portalbeitrag Personen ohne die Rechte einer Antwort in die Liste, auf die Startseite oder in die Markierung bringt, keine Doppelmarkierung, keine Sperrfolge gegen eine andere Schreibstelle und keinen Bestandsbeitrag, der durch V0080 neu wird. Der Lesebericht der KI Assistenz ist nach dem Nachtrag grün. Der einzige Befund betrifft eine der zwei benannten Abweichungen: Ihre Begründung stimmt nicht.

Geprüft am 2. Januar 2027 auf Stand `8eafb8f` von main (Merge von PR #487). Maßstab sind TODO.md TASK-197 mit Umfang, „Nicht Teil“ und den Abnahmekriterien 1 bis 7, DEC-211, DEC-097 und REQ-HD-005. Am Produktcode habe ich nichts geändert. TODO.md habe ich nicht angefasst, weil PR #488 sie ändert.

## Was lief und was nicht

Lokal gelaufen (PostgreSQL 16.13, Java 21, nur gezielte Tests, kein Beleg für die angehefteten PostgreSQL 18.6 der CI):

| Test | Ergebnis |
| --- | --- |
| `PortalNewAnswersMigrationTest` (1) | grün |
| `PortalConversationApiTest`, die sieben Methoden von TASK-197 (1 Rechte und Markieren, 2 gemischte Liste, 3 Kappung bei 100, 4 Ticket im anderen Projekt, 5 zwei gleichzeitige Markierungen, 6 gehaltene Sperre, 7 früherer Kunde und Support) | grün |
| `AssistApiTest#everyReadOfTheSourcesOfATicketRunsInOneRepeatableReadTransaction` und `#aChangedCustomerMakesAPortalDraftFromTheTitleInvalid` | grün |

Nicht gelaufen: die ganzen Suiten und Mutationsläufe (Holgers Regel), `lifecycle-check.sh` (braucht Docker und die gepackte Anwendung). Die Browsertests von TASK-197 konnte ich hier nicht ausführen: der Node Testlauf von `start.test.mjs` bleibt vor dem ersten Test hängen, obwohl Chromium und ein einfacher Seitenaufruf über `localhost` funktionieren. Ich habe sie gelesen und den Testersatz `backend.mjs` gegen den Server verglichen (Prüfpunkt 7). CI: Der Kopf des PR (`a9f36f9`) ist in allen sieben Jobs grün. Der erste Lauf (`6c10554`) war im Job backend rot, das war der Lesebericht der Assistenz, im Nachtrag behoben. Beim Merge Commit `8eafb8f` standen sechs von sieben Jobs grün, backend lief noch (Stand der Abfrage); das Ergebnis ist vor der Abnahme nachzusehen.

## Prüfpunkte

**1. Rechte und Sichtbarkeit: in Ordnung.** Die Liste (`AnswerService.list`) verwendet dieselbe Prüfung wie für Mails, `ReplyService.mayReply`: Mitgliedschaft, `ticket.read`, Leseregeln von `mail` und `contact` und `helpdesk.reply`. Ein Portalkonto kommt nicht an die Liste und nicht an die Markierung (im Test 1 geprüft). Die Liste nennt bei einem Beitrag nur Kennung, Projekt, Ticketnummer, Zeit und Version, nie den Text (Test 1 prüft, dass der Text nicht im Antworttext steht). In der Ticketansicht zeigt `portal-posts` die Marke allen, die die Leseregel von `mail` haben, den Knopf nur mit `answerSeenAllowed`. Das ist so viel, wie die Mails dort auch zeigen. Das Markieren nimmt dieselben Antworten wie bei Mails: 404 ohne `ticket.read` oder unbekannt, 403 ohne Recht einer Antwort, 428, 412, 409. Der Weg ist dieselbe Folge wie bei Mails (zuerst Rechte am Projekt des Beitrags, dann Zeile sperren, dann Ort des Tickets prüfen).

**2. Tickets ohne zuständige Person: in Ordnung.** `PortalRepository.insert` setzt `joined_at` für jeden Beitrag mit `author_kind` `customer`, ohne das Ticket zu befragen. Test 1 legt Beiträge an einem Ticket mit und einem ohne zuständige Person an, beide stehen in der Liste. Die Zuständigkeit wird nirgends gelesen.

**3. Gleichzeitigkeit: in Ordnung.** Sperrfolge: Rechte, Projektzeile, Beitragszeile `FOR UPDATE`, Ticketzeile `FOR SHARE`. Ich habe alle Schreibstellen der Tabelle gesucht: `helpdesk_portal_post` wird nur von `insert` (neue Zeile) und `answerSeen` (`update … where id = ?` unter der Zeilensperre) geschrieben, die Verknüpfungszeilen der Anhänge nur für neue Beiträge. Eine gegenläufige Folge gibt es also nicht. Die Version wird nach dem Sperren gelesen und verglichen, daher bekommt der Zweite beim gleichzeitigen Markieren 412 (Test 5 hält die Zeile, wartet über `pg_stat_activity`, bis beide Anfragen warten, und erwartet genau 200 und 412, eine Versionsstufe, ein Audit). Gehaltene Sperre gibt 503 `helpdesk.busy` ohne Änderung (Test 6). Nicht getestet ist das Warten auf die Ticketzeile bei einer Änderung; der Code ist derselbe Ablauf wie bei Mails und dort getestet (siehe H2).

**4. Migration V0080 und Bestandsdaten: in Ordnung.** Vier Spalten, `version` mit Vorgabe 1, eine Prüfung (Markierung nur als Paar, Markierung nur mit `joined_at`, `joined_at` nur bei `customer`), ein Teilindex. Die Prüfung passt zu `author_kind in ('customer','support')` aus V0038. Bestandszeilen bekommen kein `joined_at`, also zählt kein alter Beitrag (Test der Migration mit Beiträgen unter V0079 und Prüfung aller drei Zeilen danach). Die Datenbank verweigert ein Markieren ohne `joined_at`, eine halbe Markierung und `joined_at` an einer Antwort des Supports (drei Fälle im selben Test). Dass Beiträge vor dem Update nie erscheinen, ist in DEC-211 so festgelegt und in README und TODO genannt; ein Teammitglied, das unbeantwortete Beiträge von vor dem Update sucht, findet sie nur im Ticket (siehe H5).

**5. Zusammenspiel mit Mailantworten: in Ordnung.** Mails und Beiträge haben getrennte Kennungen. `seen` sucht erst die Mail, dann den Beitrag; ein Eintrag, den es nicht gibt, ist 404 mit demselben Code. Die gemeinsame Liste liest je Art 100 Einträge nach Zeit und Kennung absteigend, mischt und kappt wieder bei 100. Das ist richtig: die ersten 100 der Gesamtordnung liegen immer in den ersten 100 jeder Art. Gleichstand der Zeit wird über die Kennung als Text entschieden wie in der Datenbank (ein Vergleich als `UUID` in Java hätte anders geordnet, im Code bemerkt). Test 2 mischt Mails und Beiträge und markiert je einzeln, Test 3 prüft 60 Mails und 60 Beiträge mit gemischten Zeiten gegen die Kappung. Der Versand der Benachrichtigung bei einem Beitrag (TASK-194) ist nicht berührt: kein Code im Modul `notifications` hat sich geändert, die Markierung legt keinen Auftrag an (Abnahmekriterium 6, im Code nachgesehen; `answerSeen` und `audit` sind die einzigen Schreibstellen).

**6. Lesewege der KI Assistenz: in Ordnung.** Der Fehler im ersten CI Lauf kam daher, dass `PortalConversation.posts` Beiträge, Marken und Versionen in drei Lesungen holte, der Lesebericht aber eine Lesung je Quelltabelle und Aufbau verlangt. Jetzt liest `postsWithAnswerState` alles in einer Anweisung (`select *, version as post_version … where ticket_id = ?`), und die Schablone des Lesebericht Tests (`from helpdesk_portal_post where ticket_id`) trifft genau diese Lesung. Aufrufer von `PortalConversation.posts` sind nur die Ticketansicht und `ConversationReader`; der Entwurf für die Kundensicht liest weiter `postsFor` und damit nichts von Marke oder Version. Die Marke und die Version gehen weder in den Eintrag der Assistenz noch in den Fingerabdruck ein (`Entry` nimmt Kennung, Zeit, Art, Text), eine Markierung ändert also keine Zusammenfassung. Die beiden Assistenztests laufen grün.

**7. Oberfläche und Testersatz: in Ordnung.** Eingangsseite und Startseite unterscheiden nach `kind` und zeigen „Beitrag im Kundenportal“ ohne Absender und Betreff, beide Sprachen sind gepflegt. Die Ticketseite zeigt die Marke „Neu“ am Beitrag und den Knopf nur mit `answerSeenAllowed`; nach dem Markieren geht der Fokus auf die Überschrift der Beiträge, die Meldung bleibt stehen, die Überschrift bleibt beim Neuladen eingehängt (`useLoad` behält den Zustand `ok`), wie bei Mails nach TASK-088. Der Testersatz folgt dem Server in Reihenfolge, Kappung je Art vor der Mischung, Ticketort, Version und Fehlerfolge (428, 404, 403, danach die Versions und Statusfälle). Lokal nicht ausgeführt, siehe oben.

## Die zwei benannten Abweichungen

**A. Kein Name des Portalkontos in der Liste: Begründung falsch, Wirkung tragbar (F1).**

**B. Die Marke am Beitrag kommt aus `portal-posts` statt aus `newAnswers`: in Ordnung.** `newAnswers` liefert in der Ticketansicht die Kennungen neuer Mails. Die Beiträge haben ohnehin eigene Lesung mit eigener Version, sie bei `newAnswers` einzutragen, würde zwei Quellen für dasselbe schaffen. Der Vertrag nennt beides (`PortalPost.newAnswer` und `version`), die README stellt klar, dass `newAnswers` bei Mails bleibt, und die Oberfläche braucht für die Marke nichts anderes als die Beitragsliste. Dass das Ticket kurz zwei Lesungen auseinanderlaufen lassen kann (Mails aus der Ticketansicht, Beiträge aus der eigenen Liste), ist bei der Anzeige harmlos, weil jedes Markieren seine Version gegen die Zeile prüft.

## Befunde

**F1 · Mittel · Die Begründung „keine Schnittstelle für Anzeigenamen“ ist falsch.** TODO.md (Umfang 2), die README (Abschnitt „Beiträge aus dem Portal“, „das Modul hat dafür keinen Zugriff auf die Konten“), das Javadoc von `AnswerService.NewAnswer` und die eigene Gegenprüfung (Abschnitt 7.1, „eine neue Schnittstelle der Kontenverwaltung läge außerhalb dieses Auftrags“) behaupten, das Helpdesk Modul komme nicht an Anzeigenamen. Das Modul benutzt seit TASK-082 die Schnittstelle `taskmanager.identity.AccountNames` (`ReplyService` Zeile 19 und 204, `accounts.shownName(id)`); sie ist in `allowedDependencies` abgedeckt und liefert den Anzeigenamen oder, wenn keiner gesetzt ist, den Anmeldenamen. Der Name der Kundenorganisation steht außerdem im Modul selbst (`organization_id` des Beitrags zeigt auf `helpdesk_customer`). Folge: Die Liste kann die Person nicht nennen, obwohl es nichts kostet, und die Dokumente behaupten etwas Unwahres. Bei mehreren Portalkonten einer Organisation weiß das Team erst im Ticket, wer geschrieben hat.

Zwei Wege, Holgers Wahl: (1) `fromName` mit `AccountNames.shownName(post.authorId())` füllen und die Aussage in Vertrag, README und TODO anpassen. Zu bedenken: ohne Anzeigename käme der Anmeldename in die Liste, den Personen mit `helpdesk.reply`, aber ohne `accounts.manage` sonst nicht sehen; das wäre zu entscheiden, oder der Name nur bei gesetztem Anzeigenamen. (2) Es bei „null“ belassen und nur die Begründung berichtigen („bewusst knapp: Person und Organisation stehen im Ticket“). Das ist ein Textfix ohne Vertragsänderung. Meine Empfehlung ist (2) jetzt, (1) nur wenn das Team die Person in der Liste vermisst; beides gehört nicht in den Schnellablauf, wenn der Vertrag berührt wird, (2) schon.

## Hinweise (keine Pflicht)

**H1. Verborgene Einträge zählen gegen die Kappung.** Die Liste liest je Art die ersten 100 und filtert danach die Einträge weg, deren Ticket nicht mehr im Projekt liegt. Läge ein Projekt mit 100 verborgenen neueren Einträgen vor sichtbaren älteren, bliebe die Liste leer. Das gilt seit TASK-088 für Mails genauso und betrifft Beiträge jetzt ebenfalls. Praktisch nicht erreichbar, solange die Anwendung Tickets nicht zwischen Projekten verschiebt (TASK-044 schließt das aus); nur direkte Datenbankeingriffe führen dorthin. Beim Einführen des Verschiebens mitbedenken.

**H2. Zwei Lücken in den Tests, beide im Code durch dieselbe Stelle gedeckt.** (a) Für Beiträge fehlt ein Fall mit nur fehlender Leseregel von `contact` bei vorhandenem `mail` (es gibt nur den Fall ohne `mail`); beide laufen durch `mayReply` mit `FIELDS`. (b) Das Warten auf die Ticketzeile beim Markieren eines Beitrags während einer Änderung ist nicht getestet (für Mails gibt es `aTicketThatLeavesTheProjectWhileTheMarkingWaitsMakesTheAnswerUnknown`). Die eigene Gegenprüfung nennt (b) selbst.

**H3. Die Umschaltung `seen` erkennt die Art über eine Datenbankabfrage.** `repository.message` wird zuerst gefragt, danach der Beitrag. Bei einem Beitrag kostet das eine vergebliche Abfrage je Markierung; unbedenklich, die Kennungen sind UUIDs.

**H4. Die Aussagen in `docs/RELEASE_V1.md` (Zeile zu REQ-HD-002) sind älter als TASK-194 und TASK-197.** Sie sagen, neue Kundenantworten lösten keine Benachrichtigung aus und nennen keine Portalbeiträge. Gehört nicht in diese Aufgabe; dieselbe Art offener Punkt wie H1 der Prüfung von TASK-192 (FUNCTION_INVENTORY und RELEASE_V1 nachführen).

**H5. Beiträge vor dem Update tauchen nie auf.** Das ist so beschlossen (DEC-211) und dokumentiert. Für die Einführung sinnvoll zu sagen: Wer offene Kundenbeiträge aus der Zeit vor V0080 sucht, findet sie nur am Ticket. Ein nachträgliches Markieren alter Beiträge ist ausdrücklich „Nicht Teil“.

## Abdeckung nach Fehlerklassen

| Klasse | Wege geprüft | Beleg |
| --- | --- | --- |
| Anlegen | Beitrag Kunde mit und ohne Zuständigkeit, Antwort des Supports, Kundenwechsel danach, Bestand vor V0080 | Tests 1, 7, Migrationstest, `PortalRepository.insert` als einzige Schreibstelle |
| Lesen der Liste | alle Rechtekombinationen außer „nur ohne `contact`“, Portalkonto, fremdes Projekt, Kappung, gemischte Reihenfolge, Text nicht enthalten | Tests 1, 2, 3, 4 |
| Markieren | ohne If-Match, falsche Version, Support Beitrag, fremde oder unbekannte Kennung, ohne Recht, Ticket aus dem Projekt, zweimal, gleichzeitig, Sperre gehalten | Tests 1, 4, 5, 6 |
| Lesen am Ticket | Marke, Version, Knopf nur mit Recht, Fokus und Meldung | Test 1, Browsertests (nicht ausgeführt, gelesen) |
| Bestandsdaten | Migration mit drei Zeilen, drei verweigerte Schreibweisen, ein erlaubter Weg | Migrationstest |
| Assistenz | Lesebericht je Quelltabelle, Kundensicht ohne Marke | zwei Assistenztests |

## Urteil

**Annehmen.** Es gibt keinen Befund an Rechten, Gleichzeitigkeit, Migration oder Lesewegen. F1 ist eine falsche Begründung für eine vertretbare Abweichung und braucht eine Entscheidung, keine Nachbesserung des Verhaltens. Vor der Abnahme sollte der Job backend auf dem Merge Commit grün sein.
