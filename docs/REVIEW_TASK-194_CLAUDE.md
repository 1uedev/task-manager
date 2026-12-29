# Claude Prüfung · TASK-194 · PR #477

**Empfehlung · Nachbessern, danach annehmen.** Der Schutz vor einer doppelten Mail im laufenden Betrieb trägt. Offen sind die Befunde unten und die aus dem Codex Bericht ([REVIEW_TASK-194_PR-477.md](REVIEW_TASK-194_PR-477.md)). Der Abschnitt „Abgleich mit dem Codex Bericht“ führt beide zusammen und korrigiert zwei Aussagen meiner ersten Fassung: Die Rechte der Eskalationsmail passen nicht zur SLA Ansicht, und ein hängender SMTP Server kann `sla.watch` und den Mailabruf aufschieben.

Geprüft am 29. Dezember 2026 auf Stand `f5c79e1` von main (Merge von PR #477, Branch `claude/project-thread-ro84n4`). Maßstab sind TODO.md TASK-194 mit Umfang, „Nicht Teil“ und den Abnahmekriterien 1 bis 6, DEC-208 und die Regeln der Rücksicherung in docs/BACKUP_RESTORE.md. Am Produktcode habe ich nichts geändert. Die Gegenproben (Proben 1 bis 9) liegen als Testklasse unter `/mnt/project-files/a19/task-194/NotificationProbeTest.java` und sind nicht Teil dieses PR.

## Was lief und was nicht

Lokal gelaufen (PostgreSQL 16.16, Java 21, nur gezielte Klassen): `NotificationApiTest` (17) und `NotificationContractTest` (1), alle grün. Dazu eigene Gegenproben in einer Kopie der Testklasse und im Browser (Proben 1 bis 9, Ergebnisse bei den Befunden). Die CI auf dem Merge Commit war bei meiner letzten Abfrage grün bis auf den Job `backend`, der noch lief; ich stütze mich nicht auf ihn.

Nicht gelaufen, bewusst: die ganzen Backend und Browser Suiten, Mutationsläufe, `lifecycle-check.sh`, `ApplicationLifecycleTest`, der Lauf des Demowerkzeugs gegen einen laufenden Server und ein Lauf gegen echte IMAP und SMTP Server. Wo ich etwas nur gelesen und nicht ausgeführt habe, steht das dabei.

## Abgleich mit dem Codex Bericht

Der Codex Bericht entstand unabhängig auf dem Kopf von PR #477 (Commit `1b3ea26`, in `backend/` und `frontend/` gleich dem Merge Commit `f5c79e1`). Ich habe seine Befunde am Code nachgeprüft.

| Codex | Ergebnis meiner Nachprüfung |
|---|---|
| F1 Eskalationsmail und SLA Leseregeln | Bestätigt (gelesen): `TicketSla.view` und `escalations` verlangen die Leseregeln für `customer` und `priority`, der Versand nur `title`. Meine erste Aussage, die Eskalation passe, war falsch. |
| F2 Veraltete Adresse, Zuständigkeit, Gruppe | Bestätigt (gelesen) als schmales Fenster. War bei mir nur für die Adresse als H7 genannt. Lesen nach den Sperren verkleinert es; ganz schließen lässt es sich nicht, weil erst nach dem Commit gesendet wird. |
| F3 500 bei gehaltener Rechtezeile | Bestätigt (ausgeführt, Probe 9): `GET /settings` und `GET /items` antworten 500 `server.internal_error`, SQLSTATE 55P03. Dieselbe Vorprüfung steht auch in anderen Verwaltungscontrollern (gelesen, nicht ausgeführt). |
| F4 SMTP Ausfall und Auftragsausführer | Bestätigt (gelesen): zwei Ausführungsstränge, Reservierung nach Fälligkeit, bis zu zehn Minuten Wartezeit je SMTP Antwort. Meine erste Aussage zu Kriterium 4 war falsch, der Test prüft nur einen geschlossenen Port. Nicht mit einem hängenden Server ausgeführt. Mailantworten haben dieselbe Eigenschaft schon länger. |
| F5 Handelnde Person | Bestätigt (gelesen). War bei mir H3, ist wegen Auslegung 4 („erhalten nie eine Mail“) ein Befund und gilt auch für die Eskalation. |
| F6 Grenze von 200 Empfängern | Bestätigt. War bei mir H4, ist als Abweichung vom Umfang ein Befund. |
| F7 Klärung unklarer Zeilen | Das Argument trägt: Ein Vermerk „geklärt“ ohne erneutes Senden hat kein Risiko einer doppelten Mail. Ich ändere meine Empfehlung zu Abweichung 1: in die Nachbesserung aufnehmen. |
| F8 Konfliktmeldung | Gleich meinem F4. Bei Codex lief der Browsertest in den Timeout, bei mir bestand er. Er ist also unzuverlässig. |
| F9 Portalbeiträge ohne Zuständigkeit | Bestätigt (gelesen): Die Liste „Neue Kundenantworten“ liest nur Mails. Die Auslegung 4 setzte das Gegenteil voraus. Der Beitrag steht nur im Ticket. |
| H1 bis H5 | Keine Einwände. H1 entspricht meiner Abweichung 2, H2 gehört zur Adressbehebung. |

Nur in meinem Bericht: F1 (Rücksicherung, die größte Wirkung), F2 (Rechte der Kundenantwort), F3 (Adresse mit langem Namensteil), H1 (Kennung „automatisch gesendet“), H2 (offener Passwortwechsel).

**Vorschlag für eine gemeinsame Nachbesserung, nach Klassen:**

1. Rücksicherung hält offene Benachrichtigungen (Claude F1).
2. Je Ereignisart genau die Rechte, mit denen die Anwendung dieselbe Auskunft zeigt (Codex F1, Claude F2).
3. Empfängerauswahl: handelnde Person, keine Kappung vor der Rechteprüfung, Lesen nach den Sperren (Codex F5, F6, F2).
4. Ein hängender SMTP Server darf andere Aufträge nicht aufhalten (Codex F4).
5. 503 statt 500 bei gehaltener Rechtezeile (Codex F3).
6. Eine Adressregel für Konto, Datenbank und Versand (Claude F3, Codex H2).
7. Seite: Hinweis und Fokus je Ausgang, zuverlässiger Browsertest (Claude F4, Codex F8).
8. „Als geklärt vermerken“ ohne Versand (Codex F7).

Gesondert zu entscheiden: Sollen Portalbeiträge in „Neue Kundenantworten“ erscheinen (Codex F9)? Das ist neues Verhalten.

## Urteil zu den Abweichungen

**Abweichung 1: keine Aktion „klären“ oder „erneut senden“ für unklare Zeilen. Sie verfehlt den Wortlaut.** (Empfehlung seit dem Abgleich: nachholen, ohne erneutes Senden.) Umfang 4 nennt „Klärung unklarer Zeilen“, Kriterium 4 sagt „die Verwaltung kann ihn klären“. Beides ist nicht umgesetzt; die Zeilen stehen mit Zustand und Grund in der Liste und werden nie von selbst gesendet. Sachlich trägt die Begründung der Selbstprüfung: Eine Antwort an einen Kunden hat ein Gegenüber und eine Unterhaltung, deshalb gibt es dort „erneut senden“ und „als gesendet vermerken“ (`ReplyService` ab Zeile 210). Eine Benachrichtigung hat beides nicht, ihr Inhalt veraltet in Minuten („wurde Ihnen zugewiesen“), und ein erneutes Senden brächte genau das Risiko einer doppelten Mail, das die Aufgabe ausschließen will. Es gibt außerdem keine Stelle, die offene unklare Benachrichtigungen zählt oder anmahnt, die Aktion würde also nichts abräumen. Gegen ein erneutes Senden spricht das Risiko einer doppelten Mail. Gegen einen Vermerk „geklärt“ ohne Versand spricht das nicht, deshalb empfehle ich, ihn in die Nachbesserung aufzunehmen.

**Abweichung 2: kein Beispielabsender in den Demodaten. Vertretbar.** Das Vorführimage hat keinen SMTP Server (docs/DEMO.md), ein Absender ohne Server brächte nur Fehlschläge in die Liste. Die Kriterien 1 bis 6 berühren die Demodaten nicht, nur Umfang 5. Die Folge ist, dass die Seite in der Demo keinen wählbaren Absender zeigt und das Verhalten dort nicht vorführbar ist. Ich empfehle, das in docs/DEMO.md in zwei Sätzen zu erklären (Postfach mit SMTP Zugang anlegen, dann wählen; siehe H9), im Schnellablauf.

## Die Abnahmekriterien

| Nr. | Urteil | Anmerkung |
|---|---|---|
| 1 | erfüllt im laufenden Betrieb | Genau eine Mail je Ereignis und Person, nachgewiesen je Ereignisart und bei zwei gleichzeitigen Läufen. Nach einer Rücksicherung nicht (F1). |
| 2 | teilweise | Titel und Entzug zwischen Ereignis und Versand sind in Ordnung. Die Mails zu Kundenantwort (F2) und Eskalation (Codex F1) prüfen weniger als die Anwendung selbst für dieselbe Auskunft. |
| 3 | erfüllt | Portalkonten, deaktivierte Konten, Konten ohne Adresse und die handelnde Person erhalten nichts; die Liste nennt nur Namen, nie Adressen oder Tickets. Siehe H2 und H3 für zwei Randfälle. |
| 4 | teilweise | Begrenzte Wiederholung und nie automatische Wiederholung bei „unklar“. „Klären“ fehlt, und ein hängender SMTP Server kann `sla.watch` aufschieben (Codex F4). |
| 5 | teilweise | 428, 412 und 503 `notifications.busy` bei gehaltener Einstellungszeile belegt, 500 bei gehaltener Rechtezeile (Codex F3); Form und Länge der Adresse sind weicher als die des Versands (F3). |
| 6 | erfüllt | Gezielte Backend und Browser Tests mit Stand in des SMTP Servers sind da. |

## Was in Ordnung ist

**Genau eine Mail je Ereignis.** Der Schlüssel `(kind, event_key, recipient_id)` ist in V0078 eindeutig, `insert … on conflict do nothing` meldet, ob die Zeile neu ist, und der Auftrag trägt die Kennung der Zeile als Dedup Schlüssel. Der Versand schreibt `sending` in einer eigenen, festgeschriebenen Transaktion vor dem SMTP Aufruf (`NotificationSender.prepare`, Zeile 128 ff.); wer `sending` findet, setzt `uncertain` und sendet nicht (Zeile 135 ff.). Ein Ergebnis wird nur geschrieben, solange die Zeile noch `sending` ist und dem Auftrag gehört (`finish`, Zeile 194). Ich habe die Wege einzeln durchgespielt: zwei Ausführungen gleichzeitig (eine sendet, die andere setzt `uncertain` oder findet `sent`), Ausführung, nachdem die Sperre des Auftrags abgelaufen ist (die zweite findet `sending`), Wiederholung nach sicherem Fehlschlag (`pending`, dann ein Versuch), Wiederholung nach Absturz zwischen Senden und Ergebnis (`sending`, dann `uncertain`), verwaister Auftrag (die Überwachung setzt `failed` oder `uncertain`). Keiner führt zu einer zweiten Mail. Der Preis ist ein „unklar“, wo die Mail tatsächlich ankam (H6).

**Alle Stellen, die ein Ereignis auslösen.** Zuweisung: `TicketService.create` und `update` sind die einzigen Stellen mit `insert into ticket` und `update ticket set` für die Zuständigkeit; `JdbcTicketAccess.create` (Mail Eingang) legt ohne Zuständige an, und `TicketUsageAdapter.migrate` (Umstellung nach Konfigurationsänderung) schreibt `ticket.assignee()` unverändert zurück. Kundenantwort: `new CustomerAnswered(` kommt in Hauptcode nur in `TicketOpener.append` (Mail Eingang und Prüfwarteschlange) und `PortalConversation` vor, beide mit der Kennung des Eintrags; der Konstruktor ohne Kennung wird nur in `SlaApiTest` verwendet. `TicketOpener.append` sperrt die Ticketzeile (`lockForHelpdeskChange`) vor dem Lesen der Zuständigkeit, es gibt also kein Fenster zwischen „Antwort gespeichert“ und „Zuständige gelesen“. Eskalation: `TicketSla.record` ist die einzige Stelle mit `insert into sla_escalation`, das Ereignis kommt nur für eine wirklich erreichte, nicht für eine übersprungene Stufe.

**Ausfall des Mailservers und Änderungen.** (Zum Auftragsausführer siehe Codex F4.) Die Zuhörer in `NotificationEvents` schreiben nur Zeilen und einen Auftrag und rufen den Mailserver nie (nur `Jobs`, `TicketAccess`, `GroupDirectory`, `AccountMails` als Abhängigkeiten); `aMailServerThatIsDownKeepsTheChangeAndRetriesThenFailsForGood` belegt die Änderung bei geschlossenem Port. Zur Kopplung der Zuhörer an die Transaktion siehe H11.

**Sperren.** Reihenfolge im Versand: Zeile der Benachrichtigung `FOR UPDATE`, dann gemeinsame Rechteversion (`FOR SHARE`), dann Konto, dann Projektzeile; das ist dieselbe Reihenfolge wie bei jeder Anfrage (Rechte, Konto, Projekt), und kein anderer Schreiber nimmt die Zeile der Benachrichtigung vor diesen Sperren. Die Überwachung nimmt Zeile, dann Auftragszeile `FOR SHARE`; der Ausführer schreibt den Auftrag nie unter einer Benachrichtigungssperre. In `NotificationService.change` kommt die Rechteprüfung vor der Zeile der Einstellungen, danach nichts mehr, was eine fremde Sperre braucht. Ich finde keinen Kreis. Gehaltene Sperren: `PUT /settings` mit gehaltener Zeile antwortet 503 `notifications.busy` mit `Retry-After: 1` und speichert nichts (Test, und der Mechanismus fängt jede `DataAccessException` mit wiederholbarem Zustand ab); `PUT /accounts/{id}/email` bei gehaltener Kontozeile antwortet 503 `auth.busy` (Probe 3, siehe H8).

**Konto und Migration.** V0077 ist rein additiv (nullbare Spalte, zwei Prüfungen, die auf bestehenden Zeilen wahr sind), V0078 legt nur neue Tabellen an. Das Protokoll der Kontenverwaltung nennt nur `account.email_changed` und `account.email_removed`, nie die Adresse; die Adresse steht nur in `GET /accounts` für Inhaber von `accounts.manage` (kein anderer Weg gibt `AccountRecord.email()` aus). Portalkonten sind im Dienst (400 `email.not_for_portal`) und in der Datenbank (`identity_account_email_internal`) ausgeschlossen.

## Befunde

### F1. Nach einer Rücksicherung versendet der Ausführer die offenen Benachrichtigungen ein zweites Mal

**Fundstelle.** `RestoreCommandRunner.release` (Zeile 139 bis 170) hält nur die Mailantworten (`helpdesk.holdOpenReplies`, Zeile 151). Kein Teil von TASK-194 berührt `operations/` oder bietet einen Anschluss wie `HelpdeskRestore` an; `grep` nach „notification“ in `operations/`, `HelpdeskRestore` und `ReplyRestore` ist leer.

**Ablauf.** Eine Benachrichtigung ist beim Sicherungspunkt `pending`, ihr Auftrag `queued`. Danach wird sie gesendet. Es folgt ein Ausfall, die Datenbank wird auf den Punkt zurückgesichert, `after-restore` läuft, der Ausführer startet. Zeile und Auftrag sind wieder offen, `prepare` findet `pending` und sendet die Mail erneut. Für Mailantworten schließt docs/BACKUP_RESTORE.md genau das aus (Regel „Mailantworten in ‚wartet‘ oder ‚wird gesendet‘“, Prüffall O09; Rücksicherungsprobe Schritt 8: „Mailserver nimmt jetzt alles an, und es kommt keine Mail“). Für Benachrichtigungen gilt das nicht. Zeilen im Zustand `sending` sind sicher (der Versuch setzt `uncertain`), alle anderen Zustände senden nie.

**Folge.** Jede zum Punkt offene Benachrichtigung geht ein zweites Mal hinaus, auch auf einer Kopie, die nur zur Probe zurückgesichert wurde (Rücksicherungsprobe mit eingeschaltetem Schalter und einer offenen Zeile). Das verletzt Kriterium 1 („keine zweite Mail“) und die Regel der Rücksicherung. Die Menge ist klein (nur was im Augenblick des Punkts offen war), die Wirkung aber genau die, die die Regel verhindern soll.

**Ganze Klasse.** Jeder Zustand und jeder Weg einer Zeile nach der Rücksicherung: `pending` mit Auftrag `queued` (zu halten), `pending` mit Auftrag `running` oder mit Wiederholungsverzögerung (zu halten), `sending` (schon sicher, soll aber in der Zählung stehen), `sent`, `skipped`, `failed`, `uncertain` (unverändert). Dazu die Wege, auf denen nach der Rücksicherung neue Ereignisse für alte Vorgänge entstehen: Der Mailabruf holt, was nach dem Punkt ankam, erneut (docs/BACKUP_RESTORE.md, Zeile „Mailabruf“), die Mails bekommen dabei neue Kennungen, und `CustomerAnswered` erzeugt für dieselbe Kundenantwort eine zweite Benachrichtigung an die zuständige Person. Das ist keine Fehlfunktion der Zeile, gehört aber in die Dokumentation neben den Punkt „Mailabruf“.

**Behebung.** Ein Anschluss wie `HelpdeskRestore`, den `RestoreCommandRunner` in derselben Transaktion aufruft: `pending` und `sending` werden `uncertain` mit dem Grund `notifications.restored`, die Aufträge finden sie nicht mehr wartend (wie bei den Antworten), der Bericht des Befehls und der Eintrag `restore.released` nennen die Zahl, die Oberfläche kennt den Grund (Texte `notifications.reason.…`). Tests: eine Zeile je Zustand (`pending` mit `queued`, `pending` mit `running`, `sending`, die vier übrigen) vor und nach `after-restore`, danach läuft der Auftrag und der Mailserver bekommt nichts; die Zeile `docs/BACKUP_RESTORE.md` (Tabelle „Was `after-restore` abfängt“, Prüffall O09 und die Probe) und die Beschreibung im Kopf von `RestoreCommandRunner` nennen die Benachrichtigungen.

**Nachweis.** Gelesen, nicht ausgeführt: Es gibt keinen Anschluss, den man aufrufen könnte; der Nachweis ist die Liste der Schritte in `release` und die leere Suche. Ein Lauf des Befehls mit einer offenen Benachrichtigung wäre nach der Behebung der erste rote Test.

### F2. Die Mail „neue Kundenantwort“ prüft weniger als die Anwendung für dieselbe Auskunft verlangt

**Fundstelle.** `NotificationSender.prepare`, Zeile 162 bis 164: `inspectAccount(…, "ticket.read", Set.of("title"))` für alle drei Arten. Die Anwendung zeigt das Eintreffen einer neuen Kundenantwort nur mit Mitgliedschaft, der Projektaktion `helpdesk.reply`, `ticket.read` und den Leseregeln für `mail` und `contact` (`AnswerService`, Kopfkommentar; Vertrag `helpdesk.openapi.yaml` bei `GET /helpdesk/answers`).

**Ablauf (ausgeführt, Probe 8).** Person Lea ist Mitglied mit `ticket.read` und der Leseregel für `title`, ohne `helpdesk.reply`, ohne Leseregel für `mail` und `contact`. Ein Ticket ist ihr zugewiesen, der Schalter „neue Kundenantwort“ ist an, `CustomerAnswered` wird veröffentlicht. Der Auftrag endet in `sent`, Lea erhält „Neue Kundenantwort an Ticket NT…“. Ihr eigener Aufruf von `GET /helpdesk/answers` antwortet 200 mit leerer Liste: Die Anwendung zeigt ihr diese Antwort nicht, die Mail sagt sie ihr.

**Folge.** Kriterium 2: „Kein Empfänger erhält Inhalt, den er nicht lesen darf“. Die Mail enthält keinen Text der Kundenantwort, aber sie verrät die Tatsache und den Zeitpunkt einer Kundenmail am Ticket, die aus dem Feld `mail` folgt. Kleine Wirkung, aber die Aussage in Kriterium 2 gilt nach dem Wortlaut nicht, und die Selbstprüfung (Abschnitt K2) nennt genau diesen Fall nicht.

**Ganze Klasse.** Eine Rechteprofil je Art, nicht eines für alle. Zuweisung: `ticket.read` und `title` für den Titel; ich habe keine Regel gefunden, die die Auskunft „Ihnen wurde das Ticket zugewiesen“ enger fasst, das ist vertretbar und sollte in einem Satz im README stehen. Eskalation: Die Anwendung zeigt den Hinweis am Ticket Mitgliedern der Gruppe, die das Ticket lesen dürfen (TASK-070); die Mail prüft das (`stillTheirs` plus `ticket.read`), das passt. Kundenantwort: zu eng geprüft, siehe oben. Für jede der drei Arten und jede Abweichung vom Profil (nur Lesen, Lesen und Antworten ohne `mail`, Antworten und `mail` ohne `contact`, alles) gehört ein Test.

**Behebung.** Dieselbe Regel wie `AnswerService` für die Art `answer` (am besten dieselbe Methode, damit sie nicht wieder auseinanderläuft); bei Verfehlung `skipped` mit einem eigenen Grund (etwa `no_answer_right`). Dazu den Satz in `NotificationText` und im Vertrag, der sagt, dass die Mail „nur mit den Rechten der Antworten“ geht.

### F3. Das Konto nimmt Adressen an, die der Versand dauerhaft ablehnt

**Fundstelle.** Zwei verschiedene Prüfungen derselben Adresse: `MailAddresses.PLAIN` (`identity/account`, Zeile 13) prüft Teile des Namens hinter dem `@` ohne Längengrenze je Teil; `DirectoryService.PLAIN_ADDRESS` (`helpdesk/internal`, Zeile 31) und `normalizedAddress` (Zeile 238) erlauben höchstens 63 Zeichen je Teil und prüfen zusätzlich mit `InternetAddress`. Der Versand verlangt Gleichheit mit der zweiten (`NotificationMailAdapter.send`, Zeile 59: `notifications.mail_invalid`, sicher und endgültig).

**Ablauf (ausgeführt, Probe 1).** `PUT /accounts/{id}/email` mit `lea@` plus 64 mal `a` plus `.example` antwortet 200. Danach erzeugt jede Zuweisung an Lea eine Zeile `pending` mit Auftrag; der Auftrag endet in `failed` mit `notifications.mail_invalid`. Die Person gilt bis dahin als erreichbar (`AccountMails.recipient` prüft nur „nicht leer“).

**Folge.** Kriterium 5 verlangt „Format und Länge der Adresse werden geprüft (400 mit benannten Gründen)“; die Prüfung am Konto ist weicher als die, die später entscheidet. Die Verwaltung erfährt es erst aus einer endgültig fehlgeschlagenen Zeile in der Liste.

**Ganze Klasse.** Jede Adresse, die die eine Prüfung annimmt und die andere ablehnt. Ich habe das gemessen: 400 000 zufällige Zeichenketten aus 27 Zeichen (Länge 3 bis 16) und 13 gezielte Fälle (Teile mit 63 und 64 Zeichen, Teile am Rand, Punkte am Anfang, Ende und doppelt, Zeichen am Rand der Namensteile, Länge des lokalen Teils mit 64 und 65). Abweichungen in diese Richtung gab es nur bei Teilen des Namens hinter dem `@` mit mehr als 63 Zeichen. In die andere Richtung ist `MailAddresses` strenger (kein einteiliger Name, höchstens 64 Zeichen vor dem `@`); das ist unschädlich. Die Zufallsprobe erreicht keine langen Teile, deshalb die gezielten Fälle; über andere Längen sage ich nichts.

**Behebung.** Eine einzige Regel. Entweder bietet der Anschluss `NotificationMail` (oder ein gemeinsamer Baustein der Plattform) die Prüfung an, und `AccountService.changeEmail` benutzt sie; oder die beiden Muster werden gleich. Ein Test an der Grenze 63 und 64 am Konto, und derselbe Satz im Vertrag (`identity.openapi.yaml`, Beschreibung des Wegs), der heute „einfache Adresse `name@domain`“ sagt. Besser noch: eine Prüfung in der Datenbank wie `identity_account_email_form`, die dieselbe Grenze kennt, braucht es nicht, solange Dienst und Versand dieselbe Funktion rufen.

### F4. Die Seite „Benachrichtigungen“ bestätigt das Speichern nicht und verliert den Hinweis beim Konflikt

**Fundstelle.** `frontend/src/pages/NotificationsPage.tsx`: `SettingsForm` hat `key={settings.version}` (Zeile 36), also wird das Formular mit jeder neuen Version neu aufgebaut. Nach `onSaved` (Zeile 86) ist die Schaltfläche weg, die den Fokus hatte, und es gibt keinen Erfolgshinweis; im Konflikt (Zeile 77 bis 78) wird der Hinweis gesetzt und gleich darauf neu geladen, der Aufbau des neuen Formulars löscht ihn.

**Ablauf (ausgeführt, Proben 6 und 7).** Sprache ändern, Speichern: Der Fokus liegt danach auf `BODY`, es gibt keinen Text mit `role="status"` oder `aria-live`. Konflikt (der Server hat Version 5): Der Hinweis „Die Einstellungen wurden inzwischen geändert …“ erscheint kurz, nach 1,5 Sekunden ist er weg (0 Treffer), das Feld zeigt die Sprache des Servers. Der vorhandene Browsertest „a concurrent change reloads the settings and says so“ besteht, weil `waitFor` den Hinweis im Augenblick des Erscheinens erwischt; er fordert nicht, dass er bleibt.

**Folge.** Die Regel des Projekts seit TASK-087 („Fokus nach dem Speichern“, Hinweis bleibt, Eingaben nicht stillschweigend verloren) gilt hier nicht; `AppearancePage` setzt den Fokus nach dem Speichern auf den Hinweis (Zeile 82, `savedNotice`). Wer ungespeicherte Eingaben hat und in einen Konflikt läuft, verliert sie, und die Erklärung steht nur einen Augenblick da. Alle anderen Fehler laufen in dieselbe Meldung mit der Art `info` statt `problem` (Zeile 77 und 80).

**Ganze Klasse.** Jeder Ausgang des Speicherns: gespeichert (Änderung), gespeichert ohne Änderung, Versionskonflikt (412), Postfach unbrauchbar (400), 503 `notifications.busy`, Netzfehler, 403. Für jeden: Hinweis sichtbar und bleibt, Fokus auf dem Hinweis, Eingaben bei Fehlern erhalten (nur beim Konflikt gilt der neue Stand, aber sichtbar benannt). Dasselbe gilt für das Neuladen mit „Aktualisieren“ (Zeile 29 bis 31), das die Liste und das Formular zugleich lädt.

**Behebung.** Den Hinweis außerhalb des Formulars halten (im `NotificationsPage`, nicht im `SettingsForm`), oder den Schlüssel nicht an die Version binden und den Zustand beim Eintreffen eines neuen Stands abgleichen; den Fokus nach jedem Ausgang auf den Hinweis; die Art `problem` für Fehler. Tests: je Ausgang warten, 1,5 Sekunden warten und dann prüfen, dass der Hinweis noch da ist und den Fokus hat; beim Konflikt die Eingaben des Servers und der Person benennen.

## Hinweise (keine Pflicht)

**H1. Die Mail trägt keine Kennung „automatisch gesendet“.** `ParsedMail.automatic` (Zeile 196 bis 210) erkennt beim Eingang `Auto-Submitted`, `Precedence` und die üblichen Kopfzeilen der Abwesenheitsantworten; `SmtpMailSender.message` setzt für Benachrichtigungen keine davon. Die Mail kommt von der Adresse des Helpdesk Postfachs. Eine Abwesenheitsantwort oder eine Antwort der Person geht an dieses Postfach und landet in der Prüfwarteschlange (unbekannter Absender). Empfehlung: `Auto-Submitted: auto-generated` und `X-Auto-Response-Suppress: All` setzen. Nicht ausgeführt.

**H2. Ein Konto, das sich noch nie angemeldet hat, erhält die Mail.** `JdbcPermissions.lock` verweigert jede Entscheidung bei offenem Passwortwechsel (`passwordChangeRequired`); `inspectAccount` kennt diese Regel nicht. Ausgeführt (Probe 2): Ein Konto mit Einmalpasswort, Mitglied, mit Leserecht und Adresse, bekommt die Zuweisung samt Titel (Zustand `sent`). Das ist plausibel (die Person soll es erfahren), steht aber im Widerspruch zu „ein Konto ohne abgeschlossene Anmeldung darf nichts“ und sollte entschieden und im README benannt werden.

**H3. Wer eine Kundenmail aus der Prüfwarteschlange zuordnet und selbst zuständig ist, erhält die Mail darüber.** `CustomerAnswered` trägt keine handelnde Person, nur `assigned` kennt sie. Gelesen, nicht ausgeführt. Kriterium 3 nimmt „die handelnde Person“ aus; der Ausschluss sollte für alle drei Arten gelten, sofern es eine handelnde Person gibt.

**H4. Die Grenze von 200 Empfängern gilt vor der Leseprüfung.** `NotificationEvents.escalated` nimmt die ersten 200 Mitglieder nach Kennung (`limit`, Zeile 81) und legt für jede Zeile an, auch für Mitglieder ohne Adresse. Bei einer Gruppe von mehr als 200 Mitgliedern können Leser hinter der Grenze nie eine Mail bekommen, während Nichtleser die Plätze belegen. Die Selbstprüfung nennt die Grenze, nicht diese Reihenfolge. Besser zuerst Adresse und Leseprüfung am Ereignis, dann begrenzen, oder die Grenze und den Grund in der Liste sichtbar machen.

**H5. Das Zeitlimit des Auftrags ist fest zehn Minuten.** `NotificationSender.timeout` (Zeile 86) gibt zehn Minuten, `ReplySender` rechnet `smtpTimeout` plus fünf Minuten, aus dem Grund, den der Kommentar dort nennt: Der SMTP Server darf auf jede Antwort bis zu `smtpTimeout` (Standard zehn Minuten) warten. Ein Server, der die volle Zeit braucht, trifft die Uhr des Ausführers; der Versuch wird unterbrochen, die Zeile wird „unklar“ statt „gesendet“. Keine doppelte Mail. Dieselbe Rechnung wie bei den Antworten wäre ein Einzeiler.

**H6. Der Ausgang des Versands wird ohne eigene Wiederholung geschrieben.** Scheitert `finish` (Sperre, Verbindung) nach einer angenommenen Mail, bleibt die Zeile `sending`; der Auftrag wiederholt sich, findet `sending` und setzt `uncertain`, obwohl die Mail ankam. Das gilt für alle vier Ausgänge (`sent`, `pending`, `failed`, `uncertain`) und ist die sichere Seite, hat aber keinen Test. Ein Test mit künstlichem Fehler in der dritten Transaktion würde den Zustand festschreiben.

**H7. Die Reihenfolge der Lesezugriffe in `prepare`.** Adresse und Name (Zeile 150), Zuständigkeit (Zeile 159) werden vor den Sperren von `inspectAccount` (Zeile 162) gelesen, nicht danach. Ein Adresswechsel genau in diesem Fenster geht an die alte Adresse. Das Fenster ist Mikrosekunden klein und die Wirkung gering; das Muster des Projekts ist aber „erst sperren, dann lesen“, und es kostet nichts, `recipient` nach der Entscheidung zu lesen.

**H8. Der neue Weg `PUT /accounts/{id}/email` steht nicht in der Tabelle von `IdentityBusyApiTest`.** TASK-172 hat die Regel gesetzt, dass jeder sperrende Weg des Identitätsmoduls dort aufgezählt ist. Die Selbstprüfung nennt die Lücke selbst. Ausgeführt (Probe 3): bei gehaltener Kontozeile antwortet er 503 `auth.busy`; ein Eintrag in `everyAdministrationCallOnAHeldAccountIsBusyAndKeepsTheAccount` (Zeile 580 ff.) macht das dauerhaft.

**H9. Betrieb und Demo.** Zeilen in `notifications_item` und Einträge des Protokolls werden nie gelöscht (für Aufträge gibt es `JobsRetention`). Die Seite „Betrieb“ und `diagnostics` zählen offene Mailantworten, aber keine fehlgeschlagenen oder unklaren Benachrichtigungen; ein kaputter Absender fällt erst auf, wenn jemand die Seite „Benachrichtigungen“ öffnet. Jede Kundenantwort, auch jeder Beitrag im Portal, erzeugt eine eigene Mail an die zuständige Person ohne Obergrenze je Person (Zusammenfassungen sind laut Umfang Stufe 2). Die Auswahl „Absender“ nennt Name und Adresse aller sendefähigen Postfächer auch Personen mit nur `notifications.manage`; das sind Betriebsangaben, keine Tickets, es sollte aber in PERMISSIONS stehen. docs/FUNCTION_INVENTORY.md, das Umfang 5 nennt, wurde nicht angefasst (es ist ein Planungsdokument vom 17. Oktober und wird auch von den Aufgaben davor nicht nachgeführt, die Nennung im Umfang ist also wohl überholt).

**H10. Der Vertrag von `PUT /accounts/{id}/email` ist knapper als die Prüfung.** Er nennt nicht die Grenze von 64 Zeichen für den Teil vor dem `@` und keine Regel für Teile mit Bindestrich am Rand; gehört zur Behebung von F3.

**H11. Die Zuhörer laufen in der Transaktion der Änderung.** Das ist der Kern des Entwurfs (Ausgangskorb) und für den Ausfall des Mailservers richtig. Es heißt aber auch: Ein Fehler eines Zuhörers (Datenbank, Sperre) bricht die Ticketänderung ab, und eine Eskalationsstufe, die bei einer Statusänderung gespeichert wird (`TicketSla.change`), reißt dann die Statusänderung mit. `SlaWatch.watch` fängt keinen Fehler je Ticket ab, ein hartnäckiger Fehler an einem Ticket hält also den ganzen Lauf auf. Das ist in der Struktur nicht neu, aber ein neuer Fehlerweg; es gibt keinen Test mit einem werfenden Zuhörer. Bis zu 200 Zeilen und 200 Aufträge je Eskalation laufen außerdem in der Transaktion eines Agenten, wenn dessen Statusänderung die Stufe speichert.

## Zusammenfassung

Kriterien 1, 3 und 6 sind im Kern erfüllt, 2, 4 und 5 teilweise. Schlüssel, `sending` vor dem Senden und „unklar ohne Wiederholung“ tragen. Die Nachbesserung steht als Liste im Abschnitt „Abgleich mit dem Codex Bericht“. Die Abnahme von TASK-194 und ihre Verschiebung nach DONE.md sollten danach geschehen.
