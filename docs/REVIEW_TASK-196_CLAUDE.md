# Prüfung von TASK-196 (Claude, getrennte Prüfung vor dem Ergebnis PR)

Geprüft: Branch `claude/project-thread-ro84n4`, Stand `b97a5bf` (enthält auch TASK-198 aus PR 480, das nicht geprüft wurde).
Maßstab: TODO.md TASK-196 (Punkte 1 bis 8, Abnahmekriterien 1 bis 9), die Berichte `docs/REVIEW_TASK-194_PR-477.md` und `docs/REVIEW_TASK-194_CLAUDE.md`, `docs/REVIEW_TASK-196_SELF.md`, der Codex Auftrag.
Art der Prüfung: nur lesend, kein Produktcode geändert, nur gezielte Tests, keine Mutationsläufe.

## Empfehlung

**Nachbessern, klein.** Die Umsetzung ist in den meisten Klassen sauber und breiter als der Fehlerfall im Bericht. Rücksicherung, Sperrreihenfolge, Klären, 503 an allen Endpunkten, Adressregel und Seitenhinweise halten meiner Prüfung stand. Es bleiben ein echter Befund in der Klasse „Rechte je Art“ (F1, mit Probe belegt), eine zugesagte, aber nicht getestete Lücke bei der Prüfung nach den Sperren (F2) und eine zu absolute Zusage zu den Arbeitsfäden (F3). Dazu kommen Hinweise. Keiner der Befunde erzeugt falsche Mails an Kunden; F1 sendet eine Zuweisungsmail an eine Person, die das Feld Zuständigkeit nicht lesen darf.

## Was lief

Gezielt, gegen lokales PostgreSQL 16.16 mit Java 21:

| Lauf | Ergebnis |
| --- | --- |
| `NotificationApiTest` | 28 Tests grün |
| `AfterRestoreCommandTest` | 8 grün |
| `JobExecutorTest` | 27 grün |
| `NotificationAddressMigrationTest` | 2 grün |
| `NotificationContractTest` | 1 grün |
| `ModuleStructureTest`, `DatabaseFoundationTest`, `IdentityContractTest` | grün (Exit 0) |
| `npm run verify` (Frontend: Typen, Lint, Build) | grün |
| Browsertest `notifications.test.mjs` (Chromium) | 21 von 21 grün |
| eigene Probe `NotificationProbeTest` (zwei Tests, nicht im Repo) | siehe F1 und F2 |

Nicht gelaufen: volle Backend und Browser Suiten, Mutationsläufe, der Probelauf `tools/restore/drill.py`, ein echter SMTP Server, der hängt. Die Probe liegt unter `/mnt/project-files/a19/task-196/NotificationProbeTest.java` und gehört nicht in den Baum.

## Befunde

### F1 (Klasse 2, Rechte je Art): Zuweisungsmail ohne Leserecht auf das Feld Zuständigkeit

`RecipientRights` prüft bei der Zuweisung nur `ticket.read` und für den Titel die Leseregel von `title`. Das Feld `assignee` kommt in keiner Regel vor. Der Inhalt der Mail ist aber gerade „Dir wurde ein Ticket zugewiesen“. In der Anwendung sieht eine Person, die das Feld Zuständigkeit nicht lesen darf, diese Information nicht. Die Aussage in TASK-194, Claude Bericht und im SELF Bericht, es gebe keine engere Regel, stimmt für die Eskalation und die Antworten, aber nicht für die Zuweisung.

Beleg (Probe `probeAssignmentWithoutReadRuleOfTheAssigneeField`): Empfänger mit `ticket.read` und nur `READ:title`, ohne Leseregel für `assignee`, bekommt die Zuweisungsmail. Ergebnis `sent`, eine Mail, kein Grund. Erwartet nach dem Maßstab „wie die Anwendung es zeigt“: `skipped` mit `no_read_right`.

Hinweis zur Einordnung: Wer zugewiesen wird, kennt die Zuweisung meist schon aus der Aktion der anderen Person. Der Befund ist deshalb von der Wirkung her klein, gehört aber zur benannten Klasse (Punkt 2, Abnahmekriterium 2) und schließt eine Lücke, die der SELF Bericht ausdrücklich als nicht vorhanden bezeichnet.

Zu beheben: Leseregel `assignee` (und die bestehende für `title`) in `RecipientRights` für die Art Zuweisung prüfen, im Sender und, bei mehr als 200 Kandidaten, im Ereignis; Test je Kombination (kein `assignee`, kein `title`, beide, keines von beiden).

### F2 (Klasse 3, Prüfung nach den Sperren): zugesagter Test fehlt für Zuständigkeit und Schalter

TODO Punkt 3 und der SELF Bericht sagen, dass alles, worüber die Vorbereitung entscheidet, nach den Sperren gelesen wird. Der Code tut das (Zuständigkeit, Schalter, Adresse, Gruppenmitgliedschaft werden nach `rights.check` gelesen). Ich habe es für Zuständigkeit und Schalter mit der Probe `probeAssigneeAndSwitchChangeWhilePreparationWaits` geprüft: Wechsel der Zuständigkeit während der gehaltenen Vorbereitung ergibt `skipped/no_longer_assigned`, Abschalten ergibt `skipped/switched_off`, jeweils null Mails. Das Verhalten ist also richtig.

Der Test `everythingThePreparationDecidesOnIsReadAfterItsLocksWereTaken` deckt aber nur Adressänderung, Adressentfernung und Gruppenaustritt ab. Zuständigkeit und Schalter sind nur durch die Leserichtung im Code gesichert. Ein späterer Umbau, der einen der beiden Werte wieder vor die Sperren zieht, bliebe grün. Das ist genau die Klasse, in der der Bericht von TASK-194 den Befund hatte.

Zu beheben: Die zwei Fälle der Probe als Tests in `NotificationApiTest` übernehmen (Vorlage liegt im Probedatei Ordner), je mit einem gehaltenen Auftrag und Wechsel vor Freigabe.

### F3 (Klasse 4, Ausführer): Zusage „belegen nie alle Arbeitsfäden“ ist absolut, gilt aber nicht in jedem erlaubten Betrieb

`JobExecutor.groupLimit(workerThreads)` ist `max(1, Fäden − 1)`. Mit dem erlaubten Minimum `taskmanager.jobs.worker-threads=1` ergibt das 1: Mailaufträge dürfen dann den einzigen Faden belegen, ein hängender SMTP Server hält `sla.watch` und Mailabruf auf. Beim Standard von 2 Fäden gilt die Zusage; bei 1 nicht. Außerdem teilen Antworten an Kunden und Benachrichtigungen dieselbe Gruppe: Hängt eine Postfach Strecke, blockiert sie bei Standardeinstellung (Grenze 1) alle Mailaufträge, auch Kundenantworten. Das ist ein bewusster Preis der gemeinsamen Gruppe, steht aber so nicht im README.

Der Text in `backend/README.md` Punkt 4 (Zeile 640) („ein hängender SMTP Server hält damit `sla.watch`, Mailabruf und andere Aufträge nicht auf“) und der Vertragstext sind ohne diese Einschränkung geschrieben. Die Nachweise des Kriteriums 4 laufen mit Testhandlern in einem echten Ausführer, nicht mit einem hängenden SMTP Server und nicht mit dem echten `sla.watch`.

Zu beheben (eine der zwei Möglichkeiten, bitte offen benennen): entweder bei einem Faden die Gruppe auf 0 setzen und Mailaufträge dort auf einen eigenen Weg legen, oder die Zusage auf „ab 2 Arbeitsfäden“ einschränken, in README, Vertrag und Betriebsdoku, und den Test für genau diese Aussage um den Fall mit einem Faden ergänzen. Die zweite Lösung ist die kleinere.

## Hinweise

- **H1 (Klasse 7, Seite):** Ladefehler der Einstellungen zeigen nur die Problemansicht, keinen Hinweis mit Fokus. Der Konflikthinweis sagt „die aktuelle Fassung ist geladen“ auch dann, wenn das anschließende Neuladen fehlschlägt. Der Fokus auf den Hinweis oben kann beim Klären einer Zeile weit unten die Seite wegspringen lassen. Der Teststand `backend.mjs` zählt 503 nur bei Einstellungen und Klären, nicht bei der Liste; der Ladefehler der Liste ist deshalb im Browsertest nicht belegt.
- **H2 (Klasse 1, Rücksicherung):** Nach einer Rücksicherung kann `sla.watch` Stufen, die nach dem Sicherungspunkt erreicht wurden, mit neuen Eskalations Kennungen neu speichern und die Gruppe erneut benachrichtigen. Bei der Mailabruf Wiederholung ist das in `BACKUP_RESTORE.md` beschrieben, hier nicht. Das ist keine Verletzung von TASK-196 (die offenen Zeilen werden gehalten), aber dieselbe Klasse „Mail nach Rücksicherung“; ein Satz in der Doku reicht.
- **H3 (Klasse 3, Obergrenze):** Mehr als 200 berechtigte Personen: der Rest bekommt weder Zeile noch Spur außer im Log. Das ist als benannte Grenze zulässig. Bei über 200 Kandidaten läuft die Rechteprüfung im Ereignis in der Transaktion des auslösenden Vorgangs und nimmt Sperren (bis 5 Sekunden Wartezeit); ein Fehlschlag dort würde die Änderung des Aufrufers zurückrollen. Das sollte im SELF oder README als Grenze stehen.
- **H4 (Klasse 6, Adresse):** V0079 setzt verletzende Kontoadressen still auf leer (nur `raise notice`, kein Audit, keine Versionserhöhung). `DirectoryService.normalizedAddress` erzwingt jetzt höchstens 64 Zeichen vor dem `@`; bestehende Kontaktadressen darüber würden neu abgelehnt. Die Java Regel lässt Hostnamen mit nur einem Teil zu, die Kontoregel vorher verlangte einen Punkt. Alles verträglich, aber eine Zeile im Migrationsabschnitt der Betriebsdoku („zu löschende Adressen vor dem Update zählen“) würde helfen.
- **H5 (Aktualisierung):** Wartende Antwortzeilen aus TASK-194 haben `detail` leer. Eine bei der Aktualisierung noch ausstehende Portalantwort wird nach dem Mailprofil beurteilt (`helpdesk.reply`), nicht nach dem Portalprofil. Einmaliger Randfall beim Update.

## Prüfung je Abnahmekriterium

| Nr. | Kriterium | Urteil |
| --- | --- | --- |
| 1 | Rücksicherung hält offene Zeilen | erfüllt. `holdOpen` ist in der einen Transaktion von `after-restore`, deckt `pending` und `sending`, Aufträge senden danach nichts, Audit je Unternehmen, `AfterRestoreCommandTest` 8 grün. |
| 2 | Rechte je Art wie in der Anwendung | **teilweise.** Eskalation und beide Antwortarten stimmen mit `TicketSla.escalations`, `ReplyService.mayReply` und `AnswerService` überein; Zuweisung ohne Leseregel `assignee` (F1). |
| 3 | Empfängerauswahl, Handelnde, Obergrenze, Lesen nach Sperren | erfüllt mit Testlücke (F2) und Grenze H3. Ausnahme der handelnden Person für alle Arten bestätigt. Sperrreihenfolge Zeile, Rechte `FOR SHARE`, Konto `FOR SHARE` ohne Zyklus gefunden. |
| 4 | Mailaufträge belegen nie alle Ausführer | **teilweise.** Gilt ab 2 Fäden, `reserve()` atomar, Freigabe im `finally`; Zusage zu absolut (F3), kein Test mit hängendem SMTP. |
| 5 | 503 statt 500 | erfüllt. Alle Endpunkte laufen durch `busy`, auch die Vorprüfung `port::held` der Verwaltungsrechte. Der Teststand zählt die Liste nicht (H1). |
| 6 | Eine Adressregel | erfüllt, Hinweis H4. Eine Klasse `platform.MailAddress`, Constraint `identity_account_email_form`, Migrationstest 2 grün. |
| 7 | Hinweise und Fokus der Seite | erfüllt für Speichern, Klären, Konflikt und 503; Lücken in H1. Browsertest 21 von 21 grün. |
| 8 | „Geklärt“ ohne erneutes Senden | erfüllt. Nur `uncertain`, idempotent, gesperrt, Unternehmensprüfung, Audit `notification.cleared`, kein Auftrag wird neu angelegt. |
| 9 | Verträge, Typen, Tests, Doku | erfüllt, mit den Anpassungen aus F1 bis F3. |

## Benannte Grenzen des Autors

Die im SELF Bericht genannten Grenzen (kein erneutes Senden, keine Portalbeiträge in „Neue Kundenantworten“, kein Eingriff in Verwaltungsendpunkte anderer Module) sind mit dem Auftrag vereinbar. Die Grenze der 200 Empfänger (H3) und die Abhängigkeit von zwei Fäden (F3) sollten ausdrücklich dort stehen.

## Reihenfolge der Behebung

1. F1 mit rotem Test zuerst (Probe als Vorlage), danach die Regel.
2. F2 als zwei Tests, kein Produktcode.
3. F3 entscheiden und Texte angleichen, bei der kleineren Lösung ein Test mit einem Faden.
4. H1 bis H5 nach Ermessen; H2 und H4 sind je ein Satz in der Doku.
